package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.ConnectException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.net.SocketTimeoutException

enum class KnockProtocol(val label: String) {
    TCP("TCP"),
    UDP("UDP")
}

object PortKnocker {
    // Masa berlaku tiket akses jaringan Mikrotik = 8 jam; diperbarui pada 7 jam 30 menit
    const val KNOCK_TICKET_VALIDITY_MS: Long = 8L * 60L * 60L * 1000L
    const val KNOCK_RENEWAL_THRESHOLD_MS: Long = (7L * 60L + 30L) * 60L * 1000L

    // Mutex menjamin urutan knock 7000 -> 8000 -> 9000 selalu sekuensial
    private val knockMutex = Mutex()

    @Volatile
    var lastDiagnosticLog: String = "Belum ada aktivitas Port Knocking."
        private set

    fun parsePorts(raw: String): List<Int> {
        if (raw.isBlank()) return emptyList()
        return raw.split(',', ';', ' ', '-', '>')
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..65535 }
    }

    /**
     * Mengeksekusi port knocking berurutan (default 7000 -> 8000 -> 9000) sama seperti aplikasi Kayu:
     * menggunakan Socket(Proxy.NO_PROXY), timeout 1000ms per port, mengirim HTTP GET ringan bila ACK,
     * serta menganggap timeout (DROP) atau RST sebagai paket SYN yang berhasil terkirim.
     */
    suspend fun knock(
        host: String,
        portsRaw: String,
        protocol: KnockProtocol = KnockProtocol.TCP,
        delayMs: Long = 150L,
        timeoutMs: Int = 1000,
        onProgress: ((current: Int, total: Int, port: Int) -> Unit)? = null
    ): Result<Int> = knockMutex.withLock {
        withContext(Dispatchers.IO) {
            val cleanHost = host.trim()
            val ports = parsePorts(portsRaw)
            if (cleanHost.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("IP / Host belum diisi untuk knock."))
            }
            if (ports.isEmpty()) {
                return@withContext Result.success(0)
            }

            val logBuilder = StringBuilder()
            var reachedNetwork = false
            val effectiveTimeout = timeoutMs.coerceAtLeast(500)
            val effectiveDelay = delayMs.coerceIn(50L, 2000L)

            try {
                val address = InetAddress.getByName(cleanHost)
                ports.forEachIndexed { index, port ->
                    onProgress?.invoke(index + 1, ports.size, port)
                    val startMs = System.currentTimeMillis()
                    when (protocol) {
                        KnockProtocol.TCP -> {
                            try {
                                Socket(Proxy.NO_PROXY).use { socket ->
                                    socket.connect(InetSocketAddress(address, port), effectiveTimeout)
                                    // Jika merespons ACK, kirim HTTP GET ringan seperti curl -m 1 di Kayu
                                    runCatching {
                                        socket.soTimeout = 400
                                        val req = "GET / HTTP/1.0\r\nHost: $cleanHost:$port\r\nConnection: close\r\n\r\n"
                                        socket.getOutputStream().write(req.toByteArray(Charsets.US_ASCII))
                                        socket.getOutputStream().flush()
                                    }
                                }
                                reachedNetwork = true
                                logBuilder.append("Port $port: ACK (${System.currentTimeMillis() - startMs}ms)")
                            } catch (_: SocketTimeoutException) {
                                // Firewall Mikrotik umumnya DROP paket knock -> normal
                                reachedNetwork = true
                                logBuilder.append("Port $port: SYN/drop (${System.currentTimeMillis() - startMs}ms)")
                            } catch (_: ConnectException) {
                                // RST dari router -> paket SYN tetap sampai ke tujuan
                                reachedNetwork = true
                                logBuilder.append("Port $port: SYN/RST (${System.currentTimeMillis() - startMs}ms)")
                            } catch (e: IOException) {
                                logBuilder.append("Port $port: GAGAL (${e.message})")
                            }
                        }
                        KnockProtocol.UDP -> {
                            try {
                                DatagramSocket().use { udpSocket ->
                                    val payload = byteArrayOf(0)
                                    val packet = DatagramPacket(payload, payload.size, address, port)
                                    udpSocket.send(packet)
                                }
                                reachedNetwork = true
                                logBuilder.append("Port $port: UDP OK")
                            } catch (e: Exception) {
                                logBuilder.append("Port $port: UDP GAGAL (${e.message})")
                            }
                        }
                    }
                    if (index < ports.lastIndex) {
                        logBuilder.append(" | ")
                        delay(effectiveDelay)
                    }
                }
                if (reachedNetwork) {
                    // Beri waktu Mikrotik menuliskan IP ke address-list sebelum membuka port server
                    delay(500L)
                }
                lastDiagnosticLog = logBuilder.toString()
                if (reachedNetwork) {
                    Result.success(ports.size)
                } else {
                    Result.failure(
                        IllegalStateException("Knock ke $cleanHost gagal menjangkau semua port ($lastDiagnosticLog).")
                    )
                }
            } catch (e: Exception) {
                lastDiagnosticLog = "Error: ${e.localizedMessage ?: "Host tidak dikenal"}"
                Result.failure(
                    IllegalStateException("Gagal melakukan knock ke $cleanHost: ${e.localizedMessage ?: "Host tidak dikenal"}")
                )
            }
        }
    }

    /**
     * Menguji konektivitas TCP ke [host]:[port] secara berulang sampai terbuka atau [maxAttempts] tercapai.
     */
    suspend fun waitForTcpConnection(
        host: String,
        port: Int,
        maxAttempts: Int = 5,
        retryDelayMs: Long = 650L,
        timeoutMs: Int = 3500,
        onAttempt: ((attempt: Int, maxAttempts: Int) -> Unit)? = null
    ): Result<Long> = withContext(Dispatchers.IO) {
        val cleanHost = host.trim()
        var lastError: Exception? = null
        val address = try {
            InetAddress.getByName(cleanHost)
        } catch (e: Exception) {
            return@withContext Result.failure(
                IllegalStateException("Host $cleanHost tidak ditemukan: ${e.localizedMessage ?: "DNS error"}")
            )
        }

        for (attempt in 1..maxAttempts) {
            onAttempt?.invoke(attempt, maxAttempts)
            val start = System.currentTimeMillis()
            try {
                Socket(Proxy.NO_PROXY).use { socket ->
                    socket.connect(InetSocketAddress(address, port), timeoutMs)
                }
                val latencyMs = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                return@withContext Result.success(latencyMs)
            } catch (e: Exception) {
                lastError = e
                if (attempt < maxAttempts) {
                    delay(retryDelayMs)
                }
            }
        }
        Result.failure(
            IllegalStateException(
                "Tidak dapat terhubung ke $cleanHost:$port setelah $maxAttempts percobaan (${lastError?.localizedMessage ?: "Timeout"})."
            )
        )
    }
}
