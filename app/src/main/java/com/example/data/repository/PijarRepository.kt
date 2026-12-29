package com.example.data.repository

import com.example.data.local.AngsuranEntity
import com.example.data.local.AppPreferences
import com.example.data.local.BddhrdDatabase
import com.example.data.local.ConnectionMode
import com.example.data.local.ConnectionSettings
import com.example.data.local.ThemeMode
import com.example.data.local.KaryawanEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.PengambilanEntity
import com.example.data.local.PinjamanEntity
import com.example.data.local.ServerProtocol
import com.example.data.local.SimpananEntity
import com.example.data.local.SyncLogEntity
import com.example.data.local.SyncStatus
import com.example.data.local.UserSessionEntity
import com.example.data.remote.ApiClientFactory
import com.example.data.remote.KnockProtocol
import com.example.data.remote.LoginRequest
import com.example.data.remote.MySqlDatabaseClient
import com.example.data.remote.PortKnocker
import com.example.data.sync.SyncManager
import com.example.data.sync.SyncState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlin.math.roundToLong

data class ConnectionFormData(
    val mode: ConnectionMode,
    val serverProtocol: ServerProtocol,
    val onlineHost: String,
    val onlinePort: String,
    val localHost: String,
    val localPort: String,
    val dbUser: String,
    val dbPassword: String,
    val basePath: String,
    val useHttps: Boolean,
    val knockEnabled: Boolean,
    val knockPorts: String,
    val knockProtocol: KnockProtocol,
    val knockDelayMs: Int,
    val loginEndpoint: String,
    val databaseName: String
) {
    val activeHost: String
        get() = (if (mode == ConnectionMode.ONLINE) onlineHost else localHost)
            .trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringBefore(":")

    val activePort: String
        get() = (if (mode == ConnectionMode.ONLINE) onlinePort else localPort)
            .trim()
            .filter { it.isDigit() }

    val activePortInt: Int?
        get() = activePort.toIntOrNull()?.takeIf { it in 1..65535 }

    val cleanHost: String
        get() = activeHost

    fun buildBaseUrl(): String {
        val h = activeHost
        if (h.isBlank()) return ""
        val scheme = if (useHttps) "https" else "http"
        val portPart = if (activePort.isNotBlank()) ":$activePort" else ""
        val cleanPath = basePath.trim().trim('/')
        return if (cleanPath.isNotBlank()) "$scheme://$h$portPart/$cleanPath/"
        else "$scheme://$h$portPart/"
    }
}

data class DashboardSummary(
    val activeEmployees: Int = 0,
    val totalSimpanan: Long = 0L,
    val totalPengambilan: Long = 0L,
    val saldoSimpananBersih: Long = 0L,
    val totalPinjamanPokok: Long = 0L,
    val totalSisaPinjaman: Long = 0L,
    val totalAngsuran: Long = 0L,
    val pendingSyncCount: Int = 0
)

class PijarRepository(
    private val db: BddhrdDatabase,
    private val preferences: AppPreferences,
    private val syncManager: SyncManager
) {
    val settingsFlow: Flow<ConnectionSettings> = preferences.settingsFlow
    val sessionFlow: Flow<UserSessionEntity?> = db.userSessionDao().observeSession()
    val syncStateFlow: StateFlow<SyncState> = syncManager.syncState

    val karyawanFlow: Flow<List<KaryawanEntity>> = db.karyawanDao().observeAll()
    val simpananFlow: Flow<List<SimpananEntity>> = db.simpananDao().observeAll()
    val pinjamanFlow: Flow<List<PinjamanEntity>> = db.pinjamanDao().observeAll()
    val activePinjamanFlow: Flow<List<PinjamanEntity>> = db.pinjamanDao().observeActiveLoans()
    val angsuranFlow: Flow<List<AngsuranEntity>> = db.angsuranDao().observeAll()
    val pengambilanFlow: Flow<List<PengambilanEntity>> = db.pengambilanDao().observeAll()
    val notificationsFlow: Flow<List<NotificationEntity>> = db.notificationDao().observeAll()
    val unreadNotificationsCountFlow: Flow<Int> = db.notificationDao().observeUnreadCount()
    val syncLogsFlow: Flow<List<SyncLogEntity>> = db.syncLogDao().observeRecent()

    val totalPendingSyncFlow: Flow<Int> = combine(
        db.karyawanDao().observeUnsyncedCount(),
        db.simpananDao().observeUnsyncedCount(),
        db.pinjamanDao().observeUnsyncedCount(),
        db.angsuranDao().observeUnsyncedCount(),
        db.pengambilanDao().observeUnsyncedCount()
    ) { k, s, p, a, w -> k + s + p + a + w }

    val dashboardSummaryFlow: Flow<DashboardSummary> = combine(
        combine(
            db.karyawanDao().observeActiveCount(),
            db.simpananDao().observeTotal(),
            db.pengambilanDao().observeTotal()
        ) { emp, simp, ambil -> Triple(emp, simp, ambil) },
        combine(
            db.pinjamanDao().observeTotalPrincipal(),
            db.pinjamanDao().observeTotalRemaining(),
            db.angsuranDao().observeTotal(),
            totalPendingSyncFlow
        ) { pokok, sisa, angs, pending -> listOf(pokok, sisa, angs, pending.toLong()) }
    ) { (emp, simp, ambil), rest ->
        DashboardSummary(
            activeEmployees = emp,
            totalSimpanan = simp,
            totalPengambilan = ambil,
            saldoSimpananBersih = (simp - ambil).coerceAtLeast(0L),
            totalPinjamanPokok = rest[0],
            totalSisaPinjaman = rest[1],
            totalAngsuran = rest[2],
            pendingSyncCount = rest[3].toInt()
        )
    }

    val simpananPokokTotalFlow: Flow<Long> = db.simpananDao().observeTotalByJenis("Pokok")
    val simpananWajibTotalFlow: Flow<Long> = db.simpananDao().observeTotalByJenis("Wajib")
    val simpananSukarelaTotalFlow: Flow<Long> = db.simpananDao().observeTotalByJenis("Sukarela")

    suspend fun loginOnline(username: String, password: String): Result<UserSessionEntity> {
        val cleanUser = username.trim()
        if (cleanUser.isBlank() || password.isBlank()) {
            return Result.failure(IllegalArgumentException("User dan password wajib diisi."))
        }
        val settings = preferences.getSettings()
        if (!settings.isServerConfigured) {
            return Result.failure(
                IllegalStateException(
                    "Alamat Server belum dikonfigurasi. Ketuk ikon Pengaturan Server untuk mengisi koneksi ${settings.loginEndpoint}."
                )
            )
        }
        if (settings.serverProtocol == ServerProtocol.HTTP && !ApiClientFactory.isValidBaseUrl(settings.serverBaseUrl)) {
            return Result.failure(
                IllegalStateException(
                    "URL Server HTTP tidak valid. Periksa alamat server di Pengaturan Server."
                )
            )
        }
        if (!syncManager.isOnline()) {
            return Result.failure(IllegalStateException("Perangkat tidak terhubung ke jaringan/internet."))
        }
        val shouldKnockNow = settings.shouldKnockBeforeConnect && !settings.isKnockTicketValid
        if (shouldKnockNow) {
            val knockResult = PortKnocker.knock(
                host = settings.activeHost,
                portsRaw = settings.knockPorts,
                protocol = settings.knockProtocol,
                delayMs = settings.knockDelayMs.toLong()
            )
            if (knockResult.isFailure) {
                return Result.failure(
                    knockResult.exceptionOrNull() ?: IllegalStateException("Knock gagal ke ${settings.activeHost}.")
                )
            }
            preferences.updateLastWanKnock(System.currentTimeMillis())
        }

        if (settings.serverProtocol == ServerProtocol.MYSQL) {
            val targetPort = settings.activePort.toIntOrNull()
                ?: if (settings.connectionMode == ConnectionMode.ONLINE) 12321 else 3307
            val isLocalServer = settings.connectionMode == ConnectionMode.LOKAL

            var mysqlRes = MySqlDatabaseClient.login(
                host = settings.activeHost,
                port = targetPort,
                database = settings.databaseName,
                dbUser = settings.dbUser,
                dbPassword = settings.dbPassword,
                loginTable = settings.loginEndpoint,
                isLocalServer = isLocalServer,
                appUsername = cleanUser,
                appPassword = password
            )

            // Retry 1x dengan force knock bila gagal koneksi (tiket Mikrotik mungkin kadaluarsa)
            if (mysqlRes.isFailure && settings.shouldKnockBeforeConnect &&
                MySqlDatabaseClient.isConnectionError(mysqlRes.exceptionOrNull())
            ) {
                val reknock = PortKnocker.knock(
                    host = settings.activeHost,
                    portsRaw = settings.knockPorts,
                    protocol = settings.knockProtocol,
                    delayMs = settings.knockDelayMs.toLong()
                )
                if (reknock.isSuccess) {
                    preferences.updateLastWanKnock(System.currentTimeMillis())
                    PortKnocker.waitForTcpConnection(
                        host = settings.activeHost,
                        port = targetPort,
                        maxAttempts = 3,
                        retryDelayMs = 500L,
                        timeoutMs = 3500
                    )
                    mysqlRes = MySqlDatabaseClient.login(
                        host = settings.activeHost,
                        port = targetPort,
                        database = settings.databaseName,
                        dbUser = settings.dbUser,
                        dbPassword = settings.dbPassword,
                        loginTable = settings.loginEndpoint,
                        isLocalServer = isLocalServer,
                        appUsername = cleanUser,
                        appPassword = password
                    )
                }
            }

            return mysqlRes.map { user ->
                val session = UserSessionEntity(
                    id = 1,
                    username = user.username,
                    fullName = user.fullName,
                    role = user.role,
                    authMode = "ONLINE",
                    token = "",
                    loginSource = "${settings.connectionMode.label} • MySQL ${settings.loginEndpoint}",
                    loggedInAt = System.currentTimeMillis(),
                    hasKspFullAccess = user.hasKspFullAccess
                )
                db.userSessionDao().saveSession(session)
                preferences.setRememberUsername(cleanUser)
                db.notificationDao().insert(
                    NotificationEntity(
                        title = "Login ${settings.connectionMode.label} Berhasil",
                        message = "Masuk sebagai ${session.fullName} via MySQL ${settings.loginEndpoint} (DB: ${settings.databaseName}).",
                        category = "AKUN"
                    )
                )
                session
            }
        }

        return try {
            val api = ApiClientFactory.create(settings.serverBaseUrl)
            val response = api.login(
                endpoint = settings.loginEndpoint,
                request = LoginRequest(
                    user = cleanUser,
                    password = password,
                    database = settings.databaseName
                )
            )
            val body = response.body()
            if (response.isSuccessful && body != null && body.isSuccessfulLogin) {
                val userData = body.data
                val session = UserSessionEntity(
                    id = 1,
                    username = userData?.user ?: userData?.username ?: cleanUser,
                    fullName = userData?.namaLengkap ?: userData?.nama ?: body.nama ?: cleanUser,
                    role = userData?.role ?: userData?.jabatan ?: body.role ?: body.jabatan ?: "Pengguna",
                    authMode = "ONLINE",
                    token = userData?.token ?: body.token ?: "",
                    loginSource = "${settings.connectionMode.label} • ${settings.loginEndpoint}",
                    loggedInAt = System.currentTimeMillis()
                )
                db.userSessionDao().saveSession(session)
                preferences.setRememberUsername(cleanUser)
                db.notificationDao().insert(
                    NotificationEntity(
                        title = "Login ${settings.connectionMode.label} Berhasil",
                        message = "Masuk sebagai ${session.fullName} via ${settings.loginEndpoint} (DB: ${settings.databaseName}).",
                        category = "AKUN"
                    )
                )
                Result.success(session)
            } else {
                val msg = body?.displayMessage ?: "Login gagal (HTTP ${response.code()}). Periksa user, password, atau endpoint ${settings.loginEndpoint}."
                Result.failure(IllegalStateException(msg))
            }
        } catch (e: Exception) {
            val rawErr = e.localizedMessage ?: "Kesalahan jaringan"
            val hint = if (rawErr.contains("Unexpected status line", ignoreCase = true)) {
                " Server merespons protokol MySQL (bukan HTTP). Ganti protokol ke MySQL di Koneksi Server."
            } else ""
            Result.failure(
                IllegalStateException(
                    "Gagal menghubungi ${settings.serverBaseUrl}${settings.loginEndpoint}: $rawErr.$hint"
                )
            )
        }
    }

    suspend fun enterOfflineMode(username: String): Result<UserSessionEntity> {
        val cleanUser = username.trim().ifBlank { "Operator Lokal" }
        val settings = preferences.getSettings()
        val session = UserSessionEntity(
            id = 1,
            username = cleanUser,
            fullName = cleanUser,
            role = "Mode Offline (SQLite)",
            authMode = "OFFLINE",
            token = "",
            loginSource = "SQLite ${settings.databaseName}",
            loggedInAt = System.currentTimeMillis()
        )
        db.userSessionDao().saveSession(session)
        preferences.setRememberUsername(cleanUser)
        db.notificationDao().insert(
            NotificationEntity(
                title = "Mode Offline Aktif",
                message = "Data disimpan ke SQLite lokal '${settings.databaseName}' dan akan tersinkronisasi saat server terhubung.",
                category = "SISTEM"
            )
        )
        return Result.success(session)
    }

    suspend fun logout() {
        db.userSessionDao().clearSession()
    }

    suspend fun testServerConnection(
        form: ConnectionFormData,
        onStatus: ((String) -> Unit)? = null
    ): Result<String> {
        val targetHost = form.activeHost
        val targetPort = form.activePortInt
            ?: if (form.serverProtocol == ServerProtocol.MYSQL) 3306
            else if (form.useHttps) 443 else 80
        val baseUrl = form.buildBaseUrl()
        if (targetHost.isBlank()) {
            return Result.failure(IllegalArgumentException("IP / Host server wajib diisi."))
        }
        if (!syncManager.isOnline()) {
            return Result.failure(IllegalStateException("Perangkat tidak terhubung ke jaringan."))
        }
        var knockedCount = 0
        val useWanKnock = form.mode == ConnectionMode.ONLINE && form.knockEnabled && form.knockPorts.isNotBlank()
        if (useWanKnock) {
            val knockRes = PortKnocker.knock(
                host = targetHost,
                portsRaw = form.knockPorts,
                protocol = form.knockProtocol,
                delayMs = form.knockDelayMs.toLong(),
                onProgress = { idx, total, port ->
                    onStatus?.invoke("Knock $targetHost:$port ($idx/$total) via ${form.knockProtocol.label}...")
                }
            )
            if (knockRes.isFailure) {
                return Result.failure(
                    knockRes.exceptionOrNull() ?: IllegalStateException("Port knocking gagal.")
                )
            }
            preferences.updateLastWanKnock(System.currentTimeMillis())
            knockedCount = knockRes.getOrDefault(0)
        }

        // Uji koneksi TCP ke target; ulangi 1x knock bila percobaan awal online gagal (sama seperti Kayu)
        var tcpRes = PortKnocker.waitForTcpConnection(
            host = targetHost,
            port = targetPort,
            maxAttempts = 3,
            retryDelayMs = 600L,
            timeoutMs = 3500,
            onAttempt = { attempt, max ->
                onStatus?.invoke("Menguji koneksi ${form.mode.label} $targetHost:$targetPort (percobaan $attempt/$max)...")
            }
        )
        if (tcpRes.isFailure && useWanKnock) {
            onStatus?.invoke("Mengulangi knock ke $targetHost...")
            val retryKnock = PortKnocker.knock(
                host = targetHost,
                portsRaw = form.knockPorts,
                protocol = form.knockProtocol,
                delayMs = form.knockDelayMs.toLong()
            )
            if (retryKnock.isSuccess) {
                preferences.updateLastWanKnock(System.currentTimeMillis())
                knockedCount = retryKnock.getOrDefault(knockedCount)
                tcpRes = PortKnocker.waitForTcpConnection(
                    host = targetHost,
                    port = targetPort,
                    maxAttempts = 3,
                    retryDelayMs = 600L,
                    timeoutMs = 3500,
                    onAttempt = { attempt, max ->
                        onStatus?.invoke("Uji ulang ${form.mode.label} $targetHost:$targetPort ($attempt/$max)...")
                    }
                )
            }
        }
        if (tcpRes.isFailure) {
            return Result.failure(
                tcpRes.exceptionOrNull() ?: IllegalStateException("Gagal terhubung ke $targetHost:$targetPort.")
            )
        }
        val latencyMs = tcpRes.getOrDefault(0L)
        val knockInfo = if (knockedCount > 0) " • Knock $knockedCount port OK" else ""

        if (form.serverProtocol == ServerProtocol.MYSQL) {
            onStatus?.invoke("Menguji login MySQL ke $targetHost:$targetPort...")
            val table = form.loginEndpoint.trim().removePrefix("/")
                .ifBlank { ConnectionSettings.DEFAULT_LOGIN_ENDPOINT }
            val dbName = form.databaseName.trim().ifBlank { BddhrdDatabase.DATABASE_NAME }
            if (form.dbUser.isBlank()) {
                return Result.success(
                    "Port MySQL $targetHost:$targetPort terbuka (${latencyMs}ms)$knockInfo. Lengkapi User & Password Database MySQL untuk login $table."
                )
            }
            return MySqlDatabaseClient.testConnection(
                host = targetHost,
                port = targetPort,
                database = dbName,
                dbUser = form.dbUser,
                dbPassword = form.dbPassword,
                loginTable = table
            ).map { mysqlMsg ->
                "$mysqlMsg (${latencyMs}ms)$knockInfo"
            }
        }

        // Check HTTP endpoint response when HTTP API protocol is selected
        return try {
            if (ApiClientFactory.isValidBaseUrl(baseUrl)) {
                val api = ApiClientFactory.create(baseUrl)
                val endpoint = form.loginEndpoint.trim().removePrefix("/")
                    .ifBlank { ConnectionSettings.DEFAULT_LOGIN_ENDPOINT }
                val response = api.ping(endpoint, form.databaseName.ifBlank { BddhrdDatabase.DATABASE_NAME })
                if (response.code() in 200..499) {
                    Result.success("Terhubung ${form.mode.label} ke $targetHost:$targetPort (${latencyMs}ms)$knockInfo • HTTP ${response.code()} • DB: ${form.databaseName}")
                } else {
                    Result.success("Port $targetHost:$targetPort terbuka (${latencyMs}ms)$knockInfo • HTTP ${response.code()} • DB: ${form.databaseName}")
                }
            } else {
                Result.success("Terhubung TCP ${form.mode.label} ke $targetHost:$targetPort (${latencyMs}ms)$knockInfo • DB: ${form.databaseName}")
            }
        } catch (_: Exception) {
            Result.success("Terhubung TCP ${form.mode.label} ke $targetHost:$targetPort (${latencyMs}ms)$knockInfo • DB: ${form.databaseName}")
        }
    }

    suspend fun saveConnectionSettings(form: ConnectionFormData) {
        preferences.updateConnection(
            mode = form.mode,
            serverProtocol = form.serverProtocol,
            onlineHost = form.onlineHost,
            onlinePort = form.onlinePort,
            localHost = form.localHost,
            localPort = form.localPort,
            dbUser = form.dbUser,
            dbPassword = form.dbPassword,
            basePath = form.basePath,
            useHttps = form.useHttps,
            knockEnabled = form.knockEnabled,
            knockPorts = form.knockPorts,
            knockProtocol = form.knockProtocol,
            knockDelayMs = form.knockDelayMs,
            loginEndpoint = form.loginEndpoint,
            databaseName = form.databaseName
        )
    }

    suspend fun saveAutoSyncSettings(enabled: Boolean, intervalMinutes: Int) {
        preferences.updateAutoSync(enabled, intervalMinutes)
        syncManager.restartScheduler()
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        preferences.setThemeMode(mode)
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        preferences.setDarkTheme(enabled)
    }

    suspend fun triggerSyncNow(): Result<String> = syncManager.syncNow(isAutomatic = false)

    // --- Karyawan CRUD ---
    suspend fun saveKaryawan(entity: KaryawanEntity) {
        val now = System.currentTimeMillis()
        val updated = entity.copy(syncStatus = SyncStatus.PENDING_UPLOAD, updatedAt = now)
        if (updated.id == 0L) {
            db.karyawanDao().insert(updated)
            addNotification("Karyawan Ditambahkan", "${updated.nama} (${updated.nik}) disimpan ke bddhrd.", "TRANSAKSI")
        } else {
            db.karyawanDao().update(updated)
            addNotification("Data Karyawan Diperbarui", "Perubahan pada ${updated.nama} menunggu sinkronisasi.", "TRANSAKSI")
        }
    }

    suspend fun deleteKaryawan(entity: KaryawanEntity) {
        db.karyawanDao().delete(entity)
    }

    // --- Simpanan CRUD ---
    suspend fun saveSimpanan(entity: SimpananEntity) {
        val now = System.currentTimeMillis()
        val updated = entity.copy(syncStatus = SyncStatus.PENDING_UPLOAD, updatedAt = now)
        db.simpananDao().insert(updated)
        addNotification(
            "Simpanan ${updated.jenis}",
            "Setoran dari ${updated.namaKaryawan} sebesar Rp ${updated.nominal} dicatat.",
            "TRANSAKSI"
        )
    }

    suspend fun deleteSimpanan(entity: SimpananEntity) {
        db.simpananDao().delete(entity)
    }

    // --- Pinjaman CRUD ---
    suspend fun savePinjaman(
        karyawan: KaryawanEntity,
        nominalPokok: Long,
        bungaPersen: Double,
        tenorBulan: Int,
        keterangan: String
    ) {
        val totalBunga = (nominalPokok * (bungaPersen / 100.0)).roundToLong()
        val totalKewajiban = nominalPokok + totalBunga
        val now = System.currentTimeMillis()
        val entity = PinjamanEntity(
            karyawanId = karyawan.id,
            namaKaryawan = karyawan.nama,
            nominalPokok = nominalPokok,
            bungaPersen = bungaPersen,
            tenorBulan = tenorBulan.coerceAtLeast(1),
            totalKewajiban = totalKewajiban,
            sisaPinjaman = totalKewajiban,
            tanggalPengajuan = now,
            status = "Aktif",
            keterangan = keterangan,
            syncStatus = SyncStatus.PENDING_UPLOAD,
            updatedAt = now
        )
        db.pinjamanDao().insert(entity)
        addNotification(
            "Pinjaman Baru Dicatat",
            "Pinjaman untuk ${karyawan.nama} sebesar Rp $nominalPokok (tenor $tenorBulan bln).",
            "TRANSAKSI"
        )
    }

    suspend fun deletePinjaman(entity: PinjamanEntity) {
        db.pinjamanDao().delete(entity)
    }

    // --- Angsuran CRUD ---
    suspend fun saveAngsuran(pinjaman: PinjamanEntity, nominalBayar: Long, keterangan: String): Result<Unit> {
        if (nominalBayar <= 0L) {
            return Result.failure(IllegalArgumentException("Nominal angsuran harus lebih dari 0."))
        }
        val count = db.angsuranDao().countByPinjaman(pinjaman.id)
        val now = System.currentTimeMillis()
        val entity = AngsuranEntity(
            pinjamanId = pinjaman.id,
            karyawanId = pinjaman.karyawanId,
            namaKaryawan = pinjaman.namaKaryawan,
            angsuranKe = count + 1,
            nominalBayar = nominalBayar,
            tanggalBayar = now,
            keterangan = keterangan,
            syncStatus = SyncStatus.PENDING_UPLOAD,
            updatedAt = now
        )
        db.angsuranDao().insert(entity)

        val newSisa = (pinjaman.sisaPinjaman - nominalBayar).coerceAtLeast(0L)
        val newStatus = if (newSisa == 0L) "Lunas" else "Aktif"
        db.pinjamanDao().update(
            pinjaman.copy(
                sisaPinjaman = newSisa,
                status = newStatus,
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = now
            )
        )
        addNotification(
            "Angsuran Ke-${count + 1}",
            "Pembayaran ${pinjaman.namaKaryawan} sebesar Rp $nominalBayar. Status: $newStatus.",
            "TRANSAKSI"
        )
        return Result.success(Unit)
    }

    suspend fun deleteAngsuran(entity: AngsuranEntity) {
        val pinjaman = db.pinjamanDao().getById(entity.pinjamanId)
        db.angsuranDao().delete(entity)
        if (pinjaman != null) {
            val restored = (pinjaman.sisaPinjaman + entity.nominalBayar).coerceAtMost(pinjaman.totalKewajiban)
            db.pinjamanDao().update(
                pinjaman.copy(
                    sisaPinjaman = restored,
                    status = if (restored == 0L) "Lunas" else "Aktif",
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    // --- Pengambilan CRUD ---
    suspend fun getSaldoTersedia(karyawanId: Long): Long {
        val totalSetor = db.simpananDao().getTotalByKaryawan(karyawanId)
        val totalAmbil = db.pengambilanDao().getTotalByKaryawan(karyawanId)
        return (totalSetor - totalAmbil).coerceAtLeast(0L)
    }

    suspend fun savePengambilan(
        karyawan: KaryawanEntity,
        jenisSimpanan: String,
        nominal: Long,
        keterangan: String
    ): Result<Unit> {
        if (nominal <= 0L) {
            return Result.failure(IllegalArgumentException("Nominal pengambilan harus lebih dari 0."))
        }
        val saldo = getSaldoTersedia(karyawan.id)
        if (nominal > saldo) {
            return Result.failure(IllegalArgumentException("Saldo simpanan ${karyawan.nama} tidak cukup (tersedia: Rp $saldo)."))
        }
        val now = System.currentTimeMillis()
        db.pengambilanDao().insert(
            PengambilanEntity(
                karyawanId = karyawan.id,
                namaKaryawan = karyawan.nama,
                jenisSimpanan = jenisSimpanan,
                nominal = nominal,
                tanggal = now,
                keterangan = keterangan,
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = now
            )
        )
        addNotification(
            "Pengambilan Simpanan",
            "${karyawan.nama} mengambil Rp $nominal dari simpanan $jenisSimpanan.",
            "TRANSAKSI"
        )
        return Result.success(Unit)
    }

    suspend fun deletePengambilan(entity: PengambilanEntity) {
        db.pengambilanDao().delete(entity)
    }

    // --- Notifications & Logs ---
    suspend fun markNotificationRead(id: Long) = db.notificationDao().markAsRead(id)
    suspend fun markAllNotificationsRead() = db.notificationDao().markAllRead()
    suspend fun clearNotifications() = db.notificationDao().clearAll()
    suspend fun clearSyncLogs() = db.syncLogDao().clearAll()

    private suspend fun addNotification(title: String, message: String, category: String) {
        db.notificationDao().insert(
            NotificationEntity(
                title = title,
                message = message,
                category = category,
                timestamp = System.currentTimeMillis()
            )
        )
    }
}
