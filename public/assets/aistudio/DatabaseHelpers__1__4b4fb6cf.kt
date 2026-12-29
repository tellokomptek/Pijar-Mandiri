package com.example.helpers

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.data.local.SessionDao
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.ConnectException
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Proxy
import java.net.Socket
import java.net.SocketTimeoutException
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.Statement

/**
 * ============================================================================
 * KATEGORI 1: HELPER DATABASE & KONEKSI SMART LAN/WAN + PORT KNOCKING
 * Seluruh fungsi koneksi, query tunggal (selQr), query multi-kolom (selQry),
 * eksekusi SQL (execSql), transaksi, dan manajemen tiket Mikrotik 8 jam
 * dikumpulkan di sini agar dapat dipakai bersama di seluruh modul project.
 * ============================================================================
 */
object DatabaseHelpers {

    private const val TAG = "DatabaseHelpers"

    // Kredensial & alamat server MySQL PT Pijar Sukma
    private const val DB_USER = "a1"
    private const val DB_PASS = "lorelab"

    private const val LAN_HOST = "192.168.0.1"
    private const val LAN_PORT = 3306
    private const val LAN_SUBNET_PREFIX = "192.168.0."

    const val DEFAULT_LOCAL_PC_HOST = "192.168.0.52"
    const val DEFAULT_LOCAL_PC_PORT = 3307
    const val ONLINE_WAN_HOST = "210.87.88.182"
    const val ONLINE_WAN_PORT = 12321

    private const val WAN_HOST = ONLINE_WAN_HOST
    private const val WAN_PORT = ONLINE_WAN_PORT
    private val KNOCK_PORTS = listOf(7000, 8000, 9000)

    // Masa berlaku tiket akses jaringan Mikrotik = 8 jam; diperbarui otomatis pada 7 jam 30 menit (30 menit sebelum habis)
    const val KNOCK_TICKET_VALIDITY_MS: Long = 8L * 60L * 60L * 1000L
    const val KNOCK_RENEWAL_THRESHOLD_MS: Long = (7L * 60L + 30L) * 60L * 1000L

    enum class NetworkRouteMode {
        LAN_DIRECT,
        WAN_KNOCKED,
        OFFLINE
    }

    data class ServerTargetConfig(
        val useCustomServer: Boolean = false,
        val customHost: String = DEFAULT_LOCAL_PC_HOST,
        val customPort: Int = DEFAULT_LOCAL_PC_PORT
    )

    data class ConnectionTestOutcome(
        val success: Boolean,
        val message: String,
        val detail: String = ""
    )

    data class ServerDiscoveryOutcome(
        val found: Boolean,
        val host: String = "",
        val port: Int = DEFAULT_LOCAL_PC_PORT,
        val message: String,
        val detail: String = ""
    )

    data class ConnectionProbeResult(
        val routeMode: NetworkRouteMode = NetworkRouteMode.OFFLINE,
        val activeIpAddress: String? = null,
        val knockTicketRemainingMs: Long = 0L,
        val detailMessage: String = "Offline",
        val knockDiagnosticLog: String = ""
    )

    data class DbOpenResult(
        val connection: Connection?,
        val routeMode: NetworkRouteMode,
        val errorMessage: String? = null
    )

    data class ExecResult(
        val success: Boolean,
        val affectedRows: Int = 0,
        val generatedId: Long? = null,
        val errorMessage: String? = null
    )

    // Mutex untuk menjamin port knocking 7000 -> 8000 -> 9000 selalu berjalan berurutan (tidak paralel)
    private val knockMutex = Mutex()

    @Volatile
    private var lastKnockDiagnosticLog: String = "Belum ada aktivitas Port Knocking."

    @Volatile
    private var activeServerConfig: ServerTargetConfig = ServerTargetConfig()

    fun getActiveServerConfig(): ServerTargetConfig = activeServerConfig

    fun updateActiveServerConfig(
        useCustomServer: Boolean,
        customHost: String,
        customPort: Int
    ) {
        val cleanHost = customHost.trim().ifBlank { DEFAULT_LOCAL_PC_HOST }
        val validPort = if (customPort in 1..65535) customPort else DEFAULT_LOCAL_PC_PORT
        activeServerConfig = ServerTargetConfig(
            useCustomServer = useCustomServer,
            customHost = cleanHost,
            customPort = validPort
        )
        if (useCustomServer) {
            lastKnockDiagnosticLog = "Mode Lokal ($cleanHost:$validPort)"
        }
    }

    /**
     * Memastikan `activeServerConfig` selalu sinkron dengan konfigurasi tersimpan di Room (`SessionDao`)
     * agar pemanggilan login maupun query tidak pernah memakai nilai default lama jika proses baru pulih.
     */
    private suspend fun resolveServerConfig(sessionDao: SessionDao?): ServerTargetConfig {
        val persisted = runCatching { sessionDao?.getConfig() }.getOrNull() ?: return activeServerConfig
        val cleanHost = persisted.customServerHost.trim().ifBlank { DEFAULT_LOCAL_PC_HOST }
        val validPort = if (persisted.customServerPort in 1..65535) persisted.customServerPort else DEFAULT_LOCAL_PC_PORT
        val synced = ServerTargetConfig(
            useCustomServer = persisted.useCustomServer,
            customHost = cleanHost,
            customPort = validPort
        )
        activeServerConfig = synced
        return synced
    }

    private fun isPrivateLanIp(host: String): Boolean {
        val h = host.trim()
        return h.startsWith("192.168.") ||
            h.startsWith("10.") ||
            h.startsWith("172.") ||
            h.equals("localhost", ignoreCase = true) ||
            h == "127.0.0.1"
    }

    /**
     * Memeriksa apakah perangkat memiliki akses internet / jaringan aktif.
     */
    fun hasActiveNetwork(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
    }

    /**
     * Mengambil IPv4 aktif perangkat saat ini untuk mendeteksi subnet lokal 192.168.0.x.
     */
    fun getDeviceIpv4Address(): String? {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            for (intf in interfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                val addrs = intf.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (ip.startsWith(LAN_SUBNET_PREFIX)) return ip
                    }
                }
            }
            // Fallback ke IPv4 non-loopback pertama jika bukan subnet 192.168.0.x
            val retryInterfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            for (intf in retryInterfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                val addrs = intf.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        return addr.hostAddress
                    }
                }
            }
            null
        } catch (e: Exception) {
            Log.w(TAG, "Gagal membaca IP perangkat: ${e.message}")
            null
        }
    }

    /**
     * Tahap 1 Pengujian LAN:
     * - Dalam Mode Lokal PC/Custom: uji langsung socket host:port yang dikonfigurasi (selama tidak hanya data seluler untuk IP privat).
     * - Dalam Mode Server Online: periksa socket 192.168.0.1:3306 apabila di subnet 192.168.0.x atau emulator 10.0.2.x.
     */
    suspend fun isLanDatabaseReachable(
        context: Context? = null,
        configOverride: ServerTargetConfig? = null
    ): Boolean = withContext(Dispatchers.IO) {
        val cfg = configOverride ?: activeServerConfig
        val isCellularOnly = context?.let { ctx ->
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
            caps != null &&
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) &&
                !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                !caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        } ?: false

        if (cfg.useCustomServer) {
            val shouldProbeCustomSocket = !isCellularOnly || !isPrivateLanIp(cfg.customHost)
            if (!shouldProbeCustomSocket) {
                return@withContext false
            }
            return@withContext try {
                Socket(Proxy.NO_PROXY).use { socket ->
                    socket.connect(InetSocketAddress(cfg.customHost, cfg.customPort), 700)
                    true
                }
            } catch (e: Exception) {
                Log.d(TAG, "LAN ${cfg.customHost}:${cfg.customPort} tidak terjangkau (${e.message}).")
                false
            }
        }

        val localIp = getDeviceIpv4Address()
        val shouldProbeLanSocket = localIp?.startsWith(LAN_SUBNET_PREFIX) == true ||
            (!isCellularOnly && localIp?.startsWith("10.0.2.") == true)

        if (!shouldProbeLanSocket) {
            return@withContext false
        }
        return@withContext try {
            Socket(Proxy.NO_PROXY).use { socket ->
                socket.connect(InetSocketAddress(LAN_HOST, LAN_PORT), 700)
                true
            }
        } catch (e: Exception) {
            Log.d(TAG, "LAN 192.168.0.1:3306 tidak terjangkau (${e.message}), failover ke WAN.")
            false
        }
    }

    /**
     * Mengeksekusi Mikrotik Port Knocking secara berurutan ke port 7000 -> 8000 -> 9000
     * menggunakan socket TCP langsung (Proxy.NO_PROXY) dengan timeout 1 detik per port
     * (setara `curl -m 1 http://210.87.88.182:7000` dst), plus jeda antar port agar rule Mikrotik
     * menerima urutan paket secara akurat. Tidak dijalankan pada Mode Lokal PC kecuali diuji online.
     */
    suspend fun performWanPortKnocking(
        forceExecuteForOnlineTest: Boolean = false,
        targetHost: String = WAN_HOST
    ): Boolean = knockMutex.withLock {
        withContext(Dispatchers.IO) {
            executeWanPortKnockingInternal(
                forceExecuteForOnlineTest = forceExecuteForOnlineTest,
                targetHost = targetHost
            )
        }
    }

    private suspend fun executeWanPortKnockingInternal(
        forceExecuteForOnlineTest: Boolean,
        targetHost: String = WAN_HOST
    ): Boolean {
        val cfg = activeServerConfig
        if (cfg.useCustomServer && !forceExecuteForOnlineTest) {
            lastKnockDiagnosticLog = "Mode Lokal (${cfg.customHost}:${cfg.customPort})"
            return false
        }

        val cleanTarget = targetHost.trim().ifBlank { WAN_HOST }
        val logBuilder = StringBuilder()
        var reachedNetwork = false

        for ((index, port) in KNOCK_PORTS.withIndex()) {
            val startMs = System.currentTimeMillis()
            try {
                Socket(Proxy.NO_PROXY).use { socket ->
                    socket.connect(InetSocketAddress(cleanTarget, port), 1000)
                    // Jika firewall/server merespons ACK, kirim HTTP GET ringan seperti curl
                    runCatching {
                        socket.soTimeout = 400
                        val req = "GET / HTTP/1.0\r\nHost: $cleanTarget:$port\r\nConnection: close\r\n\r\n"
                        socket.getOutputStream().write(req.toByteArray(Charsets.US_ASCII))
                        socket.getOutputStream().flush()
                    }
                }
                reachedNetwork = true
                logBuilder.append("Port $port: ACK (${System.currentTimeMillis() - startMs}ms)")
            } catch (e: SocketTimeoutException) {
                // Firewall Mikrotik umumnya DROP paket knock -> SYN terkirim dan timeout 1000ms adalah normal
                reachedNetwork = true
                logBuilder.append("Port $port: SYN terkirim / drop timeout (${System.currentTimeMillis() - startMs}ms)")
            } catch (e: ConnectException) {
                // RST dari router -> paket SYN tetap sampai ke tujuan
                reachedNetwork = true
                logBuilder.append("Port $port: SYN terkirim / RST (${System.currentTimeMillis() - startMs}ms)")
            } catch (e: IOException) {
                logBuilder.append("Port $port: GAGAL (${e.javaClass.simpleName}: ${e.message})")
            }
            if (index < KNOCK_PORTS.lastIndex) {
                logBuilder.append(" | ")
                delay(150L)
            }
        }

        if (reachedNetwork) {
            // Beri waktu Mikrotik menuliskan IP sumber ke address-list sebelum membuka port 12321
            delay(500L)
        }
        lastKnockDiagnosticLog = logBuilder.toString()
        Log.i(TAG, "Hasil Port Knocking ($cleanTarget): $lastKnockDiagnosticLog")
        return reachedNetwork
    }

    /**
     * Memastikan tiket komunikasi WAN MySQL (berlaku 8 jam) masih aktif.
     * Dijaga dengan `knockMutex` sehingga dua coroutine tidak pernah mengetuk port bersamaan.
     */
    suspend fun ensureWanKnockTicket(
        sessionDao: SessionDao,
        forceKnock: Boolean = false
    ): Long = knockMutex.withLock {
        withContext(Dispatchers.IO) {
            val cfg = resolveServerConfig(sessionDao)
            if (cfg.useCustomServer) {
                lastKnockDiagnosticLog = "Mode Lokal (${cfg.customHost}:${cfg.customPort})"
                return@withContext KNOCK_TICKET_VALIDITY_MS
            }

            val config = sessionDao.getConfig()
            val lastKnock = config?.lastWanKnockEpochMs ?: 0L
            val now = System.currentTimeMillis()
            val elapsed = now - lastKnock

            if (forceKnock || lastKnock == 0L || elapsed >= KNOCK_RENEWAL_THRESHOLD_MS) {
                Log.i(TAG, "Mengeksekusi Port Knocking 7000 -> 8000 -> 9000 (force=$forceKnock)...")
                val ok = executeWanPortKnockingInternal(forceExecuteForOnlineTest = false)
                if (ok) {
                    val finishedAt = System.currentTimeMillis()
                    sessionDao.updateWanKnockTimestamp(finishedAt)
                    return@withContext KNOCK_TICKET_VALIDITY_MS
                }
                return@withContext 0L
            }

            val remaining = (KNOCK_TICKET_VALIDITY_MS - elapsed).coerceAtLeast(0L)
            return@withContext remaining
        }
    }

    /**
     * Menghitung sisa waktu (ms) menuju jadwal perpanjangan akses otomatis sebelum batas 8 jam.
     * Jika <= 0, sistem wajib langsung menjalankan perpanjangan secara transparan di latar belakang.
     */
    suspend fun millisUntilNextWanRenewal(sessionDao: SessionDao): Long = withContext(Dispatchers.IO) {
        val cfg = resolveServerConfig(sessionDao)
        if (cfg.useCustomServer) {
            return@withContext KNOCK_RENEWAL_THRESHOLD_MS
        }
        val lastKnock = sessionDao.getConfig()?.lastWanKnockEpochMs ?: 0L
        if (lastKnock <= 0L) return@withContext 0L
        val elapsed = System.currentTimeMillis() - lastKnock
        (KNOCK_RENEWAL_THRESHOLD_MS - elapsed).coerceAtLeast(0L)
    }

    /**
     * Menguji jalur koneksi optimal dan mengembalikan status ramah pengguna (tanpa istilah teknis).
     */
    suspend fun probeNetworkRoute(
        context: Context,
        sessionDao: SessionDao
    ): ConnectionProbeResult = withContext(Dispatchers.IO) {
        val ip = getDeviceIpv4Address()
        val cfg = resolveServerConfig(sessionDao)
        if (!hasActiveNetwork(context)) {
            return@withContext ConnectionProbeResult(
                routeMode = NetworkRouteMode.OFFLINE,
                activeIpAddress = ip,
                knockTicketRemainingMs = 0L,
                detailMessage = "Offline",
                knockDiagnosticLog = lastKnockDiagnosticLog
            )
        }

        if (cfg.useCustomServer) {
            val reachable = isLanDatabaseReachable(context, cfg)
            return@withContext if (reachable) {
                ConnectionProbeResult(
                    routeMode = NetworkRouteMode.LAN_DIRECT,
                    activeIpAddress = ip,
                    knockTicketRemainingMs = KNOCK_TICKET_VALIDITY_MS,
                    detailMessage = "Server Lokal (${cfg.customHost}:${cfg.customPort})",
                    knockDiagnosticLog = "Mode Lokal (${cfg.customHost}:${cfg.customPort})"
                )
            } else {
                ConnectionProbeResult(
                    routeMode = NetworkRouteMode.OFFLINE,
                    activeIpAddress = ip,
                    knockTicketRemainingMs = 0L,
                    detailMessage = "Server Lokal Tidak Terjangkau (${cfg.customHost}:${cfg.customPort})",
                    knockDiagnosticLog = "Mode Lokal (${cfg.customHost}:${cfg.customPort}) gagal terhubung"
                )
            }
        }

        if (isLanDatabaseReachable(context)) {
            return@withContext ConnectionProbeResult(
                routeMode = NetworkRouteMode.LAN_DIRECT,
                activeIpAddress = ip,
                knockTicketRemainingMs = KNOCK_TICKET_VALIDITY_MS,
                detailMessage = "Jaringan Kantor",
                knockDiagnosticLog = "Jalur kantor aktif"
            )
        }

        val remaining = ensureWanKnockTicket(sessionDao, forceKnock = false)
        return@withContext ConnectionProbeResult(
            routeMode = NetworkRouteMode.WAN_KNOCKED,
            activeIpAddress = ip,
            knockTicketRemainingMs = remaining,
            detailMessage = "Terhubung Online",
            knockDiagnosticLog = lastKnockDiagnosticLog
        )
    }

    internal fun shouldUseWanKnockingForTest(host: String, useCustomServer: Boolean): Boolean {
        val cleanHost = host.trim()
        return !useCustomServer && cleanHost.isNotEmpty() && !isPrivateLanIp(cleanHost)
    }

    /**
     * Menguji koneksi database secara langsung ke IP & Port yang diinput user pada dialog Koneksi.
     * Jika menguji mode Server Online (non-LAN), menjalankan Port Knocking 7000 -> 8000 -> 9000 terlebih dahulu
     * seperti saat awal koneksi online, menyimpan tiket knocking bila berhasil, dan melakukan 1x retry jika perlu.
     * Mengembalikan pesan `"Koneksi Berhasil"` atau `"Koneksi Gagal"`.
     */
    suspend fun testDatabaseConnection(
        context: Context,
        hostInput: String,
        portInput: Int,
        useCustomServer: Boolean,
        sessionDao: SessionDao? = null
    ): ConnectionTestOutcome = withContext(Dispatchers.IO) {
        val cleanHost = hostInput.trim()
        if (cleanHost.isEmpty() || cleanHost.any { it.isWhitespace() } || portInput !in 1..65535) {
            return@withContext ConnectionTestOutcome(
                success = false,
                message = "Koneksi Gagal",
                detail = "No IP server atau Port server tidak valid."
            )
        }
        if (!hasActiveNetwork(context)) {
            return@withContext ConnectionTestOutcome(
                success = false,
                message = "Koneksi Gagal",
                detail = "Perangkat sedang offline."
            )
        }

        val useWanKnock = shouldUseWanKnockingForTest(cleanHost, useCustomServer)
        return@withContext try {
            val schemaWarning = if (useWanKnock) {
                val knocked = performWanPortKnocking(
                    forceExecuteForOnlineTest = true,
                    targetHost = cleanHost
                )
                if (knocked) {
                    sessionDao?.updateWanKnockTimestamp(System.currentTimeMillis())
                }
                try {
                    Socket(Proxy.NO_PROXY).use { socket ->
                        socket.connect(InetSocketAddress(cleanHost, portInput), 4000)
                    }
                    verifyMysqlJdbcSelectOne(cleanHost, portInput)
                } catch (firstEx: Exception) {
                    if (firstEx is CancellationException) throw firstEx
                    Log.w(TAG, "Percobaan awal uji online $cleanHost:$portInput gagal (${firstEx.message}), ulangi knocking 7000->8000->9000...")
                    delay(250L)
                    val retryKnocked = performWanPortKnocking(
                        forceExecuteForOnlineTest = true,
                        targetHost = cleanHost
                    )
                    if (retryKnocked) {
                        sessionDao?.updateWanKnockTimestamp(System.currentTimeMillis())
                    }
                    Socket(Proxy.NO_PROXY).use { socket ->
                        socket.connect(InetSocketAddress(cleanHost, portInput), 4000)
                    }
                    verifyMysqlJdbcSelectOne(cleanHost, portInput)
                }
            } else {
                Socket(Proxy.NO_PROXY).use { socket ->
                    socket.connect(InetSocketAddress(cleanHost, portInput), 3500)
                }
                verifyMysqlJdbcSelectOne(cleanHost, portInput)
            }

            val knockNote = if (useWanKnock) " • Knocking 7000-8000-9000 aktif" else ""
            val detailMsg = if (schemaWarning.isNullOrBlank()) {
                "Terhubung ke $cleanHost:$portInput$knockNote (database produksi & login_app siap)"
            } else {
                "Terhubung ke $cleanHost:$portInput$knockNote ($schemaWarning)"
            }
            ConnectionTestOutcome(
                success = true,
                message = "Koneksi Berhasil",
                detail = detailMsg
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "testDatabaseConnection gagal ke $cleanHost:$portInput -> ${e.message}")
            val deviceIp = getDeviceIpv4Address().orEmpty()
            val detailHint = if (useCustomServer && deviceIp.startsWith("10.0.2.") && isPrivateLanIp(cleanHost) && cleanHost != "10.0.2.2") {
                val hostBridgeReachable = runCatching {
                    Socket(Proxy.NO_PROXY).use { socket ->
                        socket.connect(InetSocketAddress("10.0.2.2", portInput), 600)
                        true
                    }
                }.getOrDefault(false)
                if (hostBridgeReachable) {
                    "Server lokal PC terdeteksi di IP emulator 10.0.2.2:$portInput. Tekan Lacak atau ubah IP ke 10.0.2.2."
                } else {
                    "Perangkat virtual ($deviceIp) terisolasi dari jaringan LAN $cleanHost:$portInput. Gunakan HP di Wi-Fi kantor, emulator Android Studio lokal (10.0.2.2), atau Port Forwarding/Tunnel."
                }
            } else {
                e.localizedMessage ?: "Tidak dapat terhubung ke $cleanHost:$portInput"
            }
            ConnectionTestOutcome(
                success = false,
                message = "Koneksi Gagal",
                detail = detailHint
            )
        }
    }

    /**
     * Melacak MySQL server lokal pada jaringan aktif maupun jembatan emulator (`10.0.2.2`).
     * Hanya mengembalikan server yang benar-benar merespons query MySQL `SELECT 1`.
     */
    suspend fun discoverLocalMysqlServer(
        context: Context,
        preferredHost: String,
        preferredPort: Int
    ): ServerDiscoveryOutcome = withContext(Dispatchers.IO) {
        if (!hasActiveNetwork(context)) {
            return@withContext ServerDiscoveryOutcome(
                found = false,
                message = "Koneksi Gagal",
                detail = "Perangkat sedang offline."
            )
        }

        val deviceIp = getDeviceIpv4Address().orEmpty()
        val targetPort = if (preferredPort in 1..65535) preferredPort else DEFAULT_LOCAL_PC_PORT
        val portsToCheck = linkedSetOf(targetPort, DEFAULT_LOCAL_PC_PORT, LAN_PORT).toList()

        val priorityTargets = linkedSetOf<Pair<String, Int>>()
        val cleanPreferred = preferredHost.trim()
        if (cleanPreferred.isNotEmpty() && !cleanPreferred.any { it.isWhitespace() }) {
            portsToCheck.forEach { p -> priorityTargets.add(cleanPreferred to p) }
        }
        if (deviceIp.startsWith("10.0.2.")) {
            portsToCheck.forEach { p -> priorityTargets.add("10.0.2.2" to p) }
        }
        portsToCheck.forEach { p ->
            priorityTargets.add(DEFAULT_LOCAL_PC_HOST to p)
            priorityTargets.add(LAN_HOST to p)
        }

        val priorityHit = probeMysqlCandidates(priorityTargets.toList(), timeoutMs = 800)
        if (priorityHit != null) {
            return@withContext ServerDiscoveryOutcome(
                found = true,
                host = priorityHit.first,
                port = priorityHit.second,
                message = "Koneksi Berhasil",
                detail = "Server MySQL lokal ditemukan di ${priorityHit.first}:${priorityHit.second}"
            )
        }

        // Jika perangkat berada di subnet LAN nyata (bukan NAT 10.0.2.x), scan /24
        if (deviceIp.count { it == '.' } == 3 && !deviceIp.startsWith("10.0.2.") && isPrivateLanIp(deviceIp)) {
            val subnetPrefix = deviceIp.substringBeforeLast('.') + "."
            val subnetTargets = ArrayList<Pair<String, Int>>(254 * 2)
            for (lastOctet in 1..254) {
                val ip = "$subnetPrefix$lastOctet"
                if (ip != deviceIp) {
                    subnetTargets.add(ip to targetPort)
                    if (targetPort != LAN_PORT) subnetTargets.add(ip to LAN_PORT)
                }
            }
            val subnetHit = probeMysqlCandidates(subnetTargets, timeoutMs = 450)
            if (subnetHit != null) {
                return@withContext ServerDiscoveryOutcome(
                    found = true,
                    host = subnetHit.first,
                    port = subnetHit.second,
                    message = "Koneksi Berhasil",
                    detail = "Server MySQL lokal ditemukan di ${subnetHit.first}:${subnetHit.second}"
                )
            }
        }

        val noServerHint = if (deviceIp.startsWith("10.0.2.")) {
            "Virtual emulator ($deviceIp) tidak terhubung ke LAN kantor. Gunakan HP di Wi-Fi kantor, Android Studio lokal, atau Port Forwarding/TCP Tunnel."
        } else {
            "Tidak ditemukan server MySQL aktif pada jaringan lokal ($deviceIp)."
        }
        ServerDiscoveryOutcome(
            found = false,
            message = "Koneksi Gagal",
            detail = noServerHint
        )
    }

    private suspend fun probeMysqlCandidates(
        candidates: List<Pair<String, Int>>,
        timeoutMs: Int
    ): Pair<String, Int>? = coroutineScope {
        val semaphore = Semaphore(40)
        val openSockets = candidates.map { (host, port) ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val isOpen = try {
                        Socket(Proxy.NO_PROXY).use { socket ->
                            socket.connect(InetSocketAddress(host, port), timeoutMs)
                            true
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        false
                    }
                    if (isOpen) host to port else null
                }
            }
        }.awaitAll().filterNotNull()

        for ((host, port) in openSockets) {
            try {
                verifyMysqlJdbcSelectOne(host, port)
                return@coroutineScope host to port
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                // Port terbuka tetapi bukan server MySQL atau kredensial tidak cocok
            }
        }
        null
    }

    private fun verifyMysqlJdbcSelectOne(host: String, port: Int): String? {
        Class.forName("com.mysql.jdbc.Driver")
        DriverManager.setLoginTimeout(4)
        val jdbcUrl =
            "jdbc:mysql://$host:$port/produksi" +
                "?useSSL=false&verifyServerCertificate=false&zeroDateTimeBehavior=convertToNull&connectTimeout=4000&socketTimeout=5000&useUnicode=true&characterEncoding=UTF-8&autoReconnect=false"
        DriverManager.getConnection(jdbcUrl, DB_USER, DB_PASS).use { conn ->
            conn.prepareStatement("SELECT 1").use { stmt ->
                stmt.executeQuery().use { rs ->
                    if (!rs.next()) {
                        throw IllegalStateException("Server $host:$port tidak merespons.")
                    }
                }
            }
            val loginCheck = runCatching {
                conn.prepareStatement("SELECT 1 FROM login_app.mlebu LIMIT 0").use { stmt ->
                    stmt.executeQuery().use { }
                }
            }
            return loginCheck.exceptionOrNull()?.localizedMessage?.let { err ->
                "Catatan: tabel login_app.mlebu belum siap ($err)"
            }
        }
    }

    /**
     * Helper `openDB`: Membuka koneksi database server sesuai mode aktif.
     * - Mode Lokal PC / Custom -> langsung ke host:port pilihan pengguna.
     * - Mode Online -> Prioritas 1 LAN kantor (`192.168.0.1:3306`), Prioritas 2 WAN + Port Knocking (`210.87.88.182:12321`).
     */
    suspend fun openDB(
        context: Context,
        sessionDao: SessionDao,
        databaseName: String = "produksi"
    ): DbOpenResult = withContext(Dispatchers.IO) {
        if (!hasActiveNetwork(context)) {
            return@withContext DbOpenResult(
                connection = null,
                routeMode = NetworkRouteMode.OFFLINE,
                errorMessage = "Perangkat sedang offline. Data tetap tersimpan aman di perangkat."
            )
        }

        val cfg = resolveServerConfig(sessionDao)
        return@withContext try {
            Class.forName("com.mysql.jdbc.Driver")
            DriverManager.setLoginTimeout(8)

            if (cfg.useCustomServer) {
                val host = cfg.customHost
                val port = cfg.customPort
                val jdbcUrl =
                    "jdbc:mysql://$host:$port/$databaseName" +
                        "?useSSL=false&verifyServerCertificate=false&zeroDateTimeBehavior=convertToNull&connectTimeout=5000&socketTimeout=10000&useUnicode=true&characterEncoding=UTF-8&autoReconnect=false"
                val conn = DriverManager.getConnection(jdbcUrl, DB_USER, DB_PASS)
                return@withContext DbOpenResult(connection = conn, routeMode = NetworkRouteMode.LAN_DIRECT)
            }

            val useLan = isLanDatabaseReachable(context, cfg)
            val routeMode = if (useLan) NetworkRouteMode.LAN_DIRECT else NetworkRouteMode.WAN_KNOCKED
            val host = if (useLan) LAN_HOST else WAN_HOST
            val port = if (useLan) LAN_PORT else WAN_PORT

            if (!useLan) {
                ensureWanKnockTicket(sessionDao, forceKnock = false)
            }

            val jdbcUrl =
                "jdbc:mysql://$host:$port/$databaseName" +
                    "?useSSL=false&verifyServerCertificate=false&zeroDateTimeBehavior=convertToNull&connectTimeout=6000&socketTimeout=10000&useUnicode=true&characterEncoding=UTF-8&autoReconnect=false"

            val conn = try {
                DriverManager.getConnection(jdbcUrl, DB_USER, DB_PASS)
            } catch (firstEx: Exception) {
                if (firstEx is CancellationException) throw firstEx
                if (!useLan) {
                    Log.w(TAG, "Koneksi gagal (${firstEx.message}), memperbarui akses jaringan secara otomatis.")
                    ensureWanKnockTicket(sessionDao, forceKnock = true)
                    DriverManager.getConnection(jdbcUrl, DB_USER, DB_PASS)
                } else {
                    throw firstEx
                }
            }

            DbOpenResult(connection = conn, routeMode = routeMode)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "openDB gagal untuk database=$databaseName: ${e.message} | Knock=$lastKnockDiagnosticLog", e)
            val rawReason = e.localizedMessage?.trim().orEmpty()
            val targetDesc = if (cfg.useCustomServer) {
                "server lokal ${cfg.customHost}:${cfg.customPort}"
            } else {
                "server perusahaan"
            }
            val friendlyMessage = when {
                rawReason.contains("Unknown database", ignoreCase = true) ->
                    "Database '$databaseName' tidak ditemukan di $targetDesc."
                rawReason.contains("Access denied", ignoreCase = true) ->
                    "Akses ke database '$databaseName' ditolak di $targetDesc."
                cfg.useCustomServer && rawReason.isNotEmpty() ->
                    "Tidak dapat terhubung ke $targetDesc ($rawReason)."
                cfg.useCustomServer ->
                    "Tidak dapat terhubung ke $targetDesc."
                rawReason.isNotEmpty() ->
                    "Tidak dapat terhubung ke server perusahaan ($rawReason)."
                else ->
                    "Tidak dapat terhubung ke server perusahaan. Periksa koneksi internet Anda."
            }
            DbOpenResult(
                connection = null,
                routeMode = NetworkRouteMode.OFFLINE,
                errorMessage = friendlyMessage
            )
        }
    }

    /**
     * Helper `selQr`: Menjalankan query SQL dan mengembalikan nilai kolom tunggal (baris 1 kolom 1)
     * sebagai String, atau null jika data tidak ditemukan / koneksi gagal.
     */
    suspend fun selQr(
        context: Context,
        sessionDao: SessionDao,
        databaseName: String,
        sql: String,
        params: List<Any?> = emptyList()
    ): String? = withContext(Dispatchers.IO) {
        val dbResult = openDB(context, sessionDao, databaseName)
        val conn = dbResult.connection ?: return@withContext null
        try {
            conn.use { c ->
                c.prepareStatement(sql).use { stmt ->
                    bindParameters(stmt, params)
                    stmt.executeQuery().use { rs ->
                        if (rs.next()) rs.getString(1) else null
                    }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "selQr error: ${e.message}", e)
            null
        }
    }

    /**
     * Helper `selQry`: Menjalankan query SQL dan mengembalikan daftar baris multi-kolom
     * dengan format `List<Map<String, String>>` berdasarkan alias kolom (`columnLabel`).
     */
    suspend fun selQry(
        context: Context,
        sessionDao: SessionDao,
        databaseName: String,
        sql: String,
        params: List<Any?> = emptyList()
    ): Result<List<Map<String, String>>> = withContext(Dispatchers.IO) {
        val dbResult = openDB(context, sessionDao, databaseName)
        val conn = dbResult.connection
            ?: return@withContext Result.failure(IllegalStateException(dbResult.errorMessage ?: "Offline"))

        return@withContext try {
            val rows = mutableListOf<Map<String, String>>()
            conn.use { c ->
                c.prepareStatement(sql).use { stmt ->
                    bindParameters(stmt, params)
                    stmt.executeQuery().use { rs ->
                        val meta = rs.metaData
                        val colCount = meta.columnCount
                        while (rs.next()) {
                            val row = LinkedHashMap<String, String>(colCount)
                            for (i in 1..colCount) {
                                val label = meta.getColumnLabel(i)
                                row[label] = runCatching { rs.getString(i) ?: "" }.getOrDefault("")
                            }
                            rows.add(row)
                        }
                    }
                }
            }
            Result.success(rows)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "selQry error: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Helper `execSql`: Mengeksekusi perintah INSERT, UPDATE, atau DELETE secara terparameterisasi.
     * Mengembalikan jumlah baris terdampak dan `generatedId` (jika AUTO_INCREMENT).
     */
    suspend fun execSql(
        context: Context,
        sessionDao: SessionDao,
        databaseName: String,
        sql: String,
        params: List<Any?> = emptyList()
    ): ExecResult = withContext(Dispatchers.IO) {
        val dbResult = openDB(context, sessionDao, databaseName)
        val conn = dbResult.connection
            ?: return@withContext ExecResult(false, errorMessage = dbResult.errorMessage ?: "Offline")

        return@withContext try {
            conn.use { c ->
                c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS).use { stmt ->
                    bindParameters(stmt, params)
                    val count = stmt.executeUpdate()
                    val genId = stmt.generatedKeys.use { keys ->
                        if (keys.next()) keys.getLong(1) else null
                    }
                    ExecResult(success = true, affectedRows = count, generatedId = genId)
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "execSql error: ${e.message}", e)
            ExecResult(success = false, errorMessage = e.localizedMessage ?: "Eksekusi SQL gagal")
        }
    }

    /**
     * Helper `execTransaction`: Membungkus rangkaian INSERT/DELETE master-detail dalam satu transaksi atomik.
     */
    suspend fun <T> execTransaction(
        context: Context,
        sessionDao: SessionDao,
        databaseName: String,
        block: (Connection) -> T
    ): Result<T> = withContext(Dispatchers.IO) {
        val dbResult = openDB(context, sessionDao, databaseName)
        val conn = dbResult.connection
            ?: return@withContext Result.failure(IllegalStateException(dbResult.errorMessage ?: "Offline"))

        return@withContext try {
            conn.use { c ->
                c.autoCommit = false
                try {
                    val result = block(c)
                    c.commit()
                    Result.success(result)
                } catch (inner: Exception) {
                    if (inner is CancellationException) throw inner
                    runCatching { c.rollback() }
                    throw inner
                } finally {
                    runCatching { c.autoCommit = true }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "execTransaction error: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Mengisi parameter PreparedStatement secara aman untuk mencegah SQL Injection.
     */
    fun bindParameters(stmt: PreparedStatement, params: List<Any?>) {
        params.forEachIndexed { index, value ->
            val pos = index + 1
            when (value) {
                null -> stmt.setObject(pos, null)
                is Int -> stmt.setInt(pos, value)
                is Long -> stmt.setLong(pos, value)
                is Double -> stmt.setDouble(pos, value)
                is Float -> stmt.setFloat(pos, value)
                is Boolean -> stmt.setBoolean(pos, value)
                else -> stmt.setString(pos, value.toString())
            }
        }
    }
}
