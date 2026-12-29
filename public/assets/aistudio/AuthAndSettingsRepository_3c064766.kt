package com.example.data.repository

import android.content.Context
import com.example.data.local.SessionAndConfigEntity
import com.example.data.local.SessionDao
import com.example.helpers.DatabaseHelpers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * State sesi pengguna aktif yang disimpan EKSKLUSIF di memori (RAM) —
 * tidak pernah disimpan atau disalin ke SQLite lokal demi keamanan login_app.mlebu.
 */
data class ActiveUserSession(
    val isLoggedIn: Boolean = false,
    val userId: String = "",
    val userName: String = "",
    val nik: String = "",
    val nama: String = "",
    val permPenerimaan: Boolean = false,
    val permPenjualan: Boolean = false,
    val permAdmin: Boolean = false
)

/**
 * 3 informasi hasil pembuktian dari `produksi.kayu_log` per jenis kayu:
 * 1) kayu (jenis/spesies kayu log), 2) jml (jumlah batang), 3) cbm (total volume m3).
 */
data class TimberProofRow(
    val kayu: String,
    val jml: Int,
    val cbm: Double
)

data class TimberProofReport(
    val userId: String,
    val nama: String,
    val routeDetail: String,
    val queriedAt: String,
    val rows: List<TimberProofRow>
)

/**
 * Repository otentikasi murni MySQL (`login_app.mlebu`), ganti password langsung ke MySQL,
 * pemeriksaan hak akses (`produksi.config`), dan sinkronisasi pengaturan non-kredensial.
 */
class AuthAndSettingsRepository(
    private val context: Context,
    private val sessionDao: SessionDao
) {
    private val _activeSession = MutableStateFlow(ActiveUserSession())
    val activeSessionFlow: StateFlow<ActiveUserSession> = _activeSession.asStateFlow()

    val configFlow: Flow<SessionAndConfigEntity> = sessionDao.observeConfig().map {
        it ?: SessionAndConfigEntity()
    }

    /**
     * Memastikan tabel konfigurasi lokal tersedia dan sesi dimulai dalam kondisi Session-Off.
     * Tidak ada proses auto-login berbasis SQLite untuk menjaga keamanan kredensial.
     */
    suspend fun ensureInitialConfigReady() {
        val existing = sessionDao.getConfig()
        val activeConfig = if (existing == null) {
            SessionAndConfigEntity().also { sessionDao.upsertConfig(it) }
        } else {
            existing
        }
        DatabaseHelpers.updateActiveServerConfig(
            useCustomServer = activeConfig.useCustomServer,
            customHost = activeConfig.customServerHost,
            customPort = activeConfig.customServerPort
        )
        _activeSession.value = ActiveUserSession(isLoggedIn = false)
    }

    /**
     * Login WAJIB langsung ke server MySQL (dilarang keras menggunakan SQLite).
     * Menguji tabel `login_app.mlebu`:
     *   select user_id, user_name from login_app.mlebu where (user_name=? or user_id=?) and passwd=password(?) limit 1;
     * Kemudian mengambil referensi karyawan dari `bddhrd.karyawan` (berdasarkan `user_id`) dan hak akses dari `produksi.config`.
     */
    suspend fun loginDirectMySql(
        userIdInput: String,
        passwordInput: String,
        onStepProgress: (String) -> Unit = {}
    ): Result<ActiveUserSession> {
        val cleanInput = userIdInput.trim()
        if (cleanInput.isEmpty() || passwordInput.isEmpty()) {
            return Result.failure(IllegalArgumentException("Nama pengguna dan kata sandi wajib diisi."))
        }

        if (!DatabaseHelpers.hasActiveNetwork(context)) {
            return Result.failure(
                IllegalStateException("Perangkat tidak terhubung ke internet atau jaringan kantor.")
            )
        }

        onStepProgress("Menghubungkan ke server...")
        DatabaseHelpers.probeNetworkRoute(context, sessionDao)
        val cfg = DatabaseHelpers.getActiveServerConfig()

        onStepProgress("Memeriksa akun pengguna...")
        val isLocalServer = cfg.useCustomServer
        val mlebuSql = buildMlebuLoginSql(isLocalServer)
        val loginResult = DatabaseHelpers.selQry(
            context = context,
            sessionDao = sessionDao,
            databaseName = "login_app",
            sql = mlebuSql,
            params = listOf(cleanInput, cleanInput, passwordInput)
        )

        if (loginResult.isFailure) {
            val targetLabel = if (cfg.useCustomServer) {
                "server lokal (${cfg.customHost}:${cfg.customPort})"
            } else {
                "server perusahaan"
            }
            val rawReason = loginResult.exceptionOrNull()?.message?.trim().orEmpty()
            val errorMsg = if (rawReason.isNotEmpty()) {
                rawReason
            } else {
                "Tidak dapat terhubung ke $targetLabel. Silakan coba lagi."
            }
            return Result.failure(IllegalStateException(errorMsg))
        }

        val mlebuRow = loginResult.getOrDefault(emptyList()).firstOrNull()
            ?: return Result.failure(IllegalArgumentException("Nama pengguna atau kata sandi tidak sesuai."))

        val validatedUserId = mlebuRow["user_id"].orEmpty().ifBlank { cleanInput }
        val validatedUserName = mlebuRow["user_name"].orEmpty().ifBlank { cleanInput }

        onStepProgress("Menyiapkan profil & hak akses...")
        val profileSql = "select nama, nomer NIK from bddhrd.karyawan where uid=? limit 1"
        val profileRow = DatabaseHelpers.selQry(
            context = context,
            sessionDao = sessionDao,
            databaseName = "bddhrd",
            sql = profileSql,
            params = listOf(validatedUserId)
        ).getOrNull()?.firstOrNull()

        val nama = profileRow?.get("nama").orEmpty().ifBlank { validatedUserName }
        val nik = profileRow?.get("NIK").orEmpty()
        val perms = fetchPermissions(validatedUserId)

        val session = ActiveUserSession(
            isLoggedIn = true,
            userId = validatedUserId,
            userName = validatedUserName,
            nik = nik,
            nama = nama,
            permPenerimaan = perms.first,
            permPenjualan = perms.second,
            permAdmin = perms.third
        )
        _activeSession.value = session

        // Muat pengaturan operasional non-kredensial dari server
        loadSettingsFromServer()
        return Result.success(session)
    }

    /**
     * Ganti Password WAJIB langsung ke MySQL `login_app.mlebu` (dilarang keras menggunakan SQLite).
     * - Jika Server Online (MySQL 5): menggunakan fungsi `password(?)`.
     * - Jika Server Lokal PC (MySQL 8): menggunakan `concat('*', upper(sha1(unhex(sha1(?)))))`.
     */
    suspend fun changePasswordDirectMySql(
        oldPassword: String,
        newPassword: String,
        confirmPassword: String
    ): Result<String> {
        val currentUser = _activeSession.value
        if (!currentUser.isLoggedIn || currentUser.userId.isBlank()) {
            return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu."))
        }
        if (oldPassword.isEmpty() || newPassword.isEmpty()) {
            return Result.failure(IllegalArgumentException("Kata sandi lama dan baru wajib diisi."))
        }
        if (newPassword != confirmPassword) {
            return Result.failure(IllegalArgumentException("Konfirmasi kata sandi baru tidak cocok."))
        }
        if (!DatabaseHelpers.hasActiveNetwork(context)) {
            return Result.failure(
                IllegalStateException("Penggantian kata sandi memerlukan koneksi jaringan ke server.")
            )
        }

        val isLocalServer = sessionDao.getConfig()?.useCustomServer
            ?: DatabaseHelpers.getActiveServerConfig().useCustomServer

        // 1. Verifikasi password lama langsung pada login_app.mlebu
        val verifySql = buildMlebuVerifyPasswordSql(isLocalServer)
        val targetUserName = currentUser.userName.ifBlank { currentUser.userId }
        val verifyRes = DatabaseHelpers.selQry(
            context = context,
            sessionDao = sessionDao,
            databaseName = "login_app",
            sql = verifySql,
            params = listOf(currentUser.userId, targetUserName, oldPassword)
        )
        if (verifyRes.isFailure) {
            return Result.failure(
                IllegalStateException(
                    verifyRes.exceptionOrNull()?.message?.takeIf { it.isNotBlank() }
                        ?: "Tidak dapat terhubung ke server."
                )
            )
        }
        if (verifyRes.getOrDefault(emptyList()).isEmpty()) {
            return Result.failure(IllegalArgumentException("Kata sandi lama tidak sesuai."))
        }

        // 2. Perbarui password langsung pada login_app.mlebu
        val updateSql = buildMlebuUpdatePasswordSql(isLocalServer)
        val execRes = DatabaseHelpers.execSql(
            context = context,
            sessionDao = sessionDao,
            databaseName = "login_app",
            sql = updateSql,
            params = listOf(newPassword, currentUser.userId, targetUserName, oldPassword)
        )

        return if (execRes.success && execRes.affectedRows > 0) {
            Result.success("Kata sandi berhasil diperbarui.")
        } else {
            Result.failure(
                IllegalStateException(
                    execRes.errorMessage?.takeIf { it.isNotBlank() }
                        ?: "Gagal memperbarui kata sandi. Silakan coba lagi."
                )
            )
        }
    }

    internal fun buildMlebuLoginSql(isLocalServer: Boolean): String {
        return if (isLocalServer) {
            "select user_id, user_name from login_app.mlebu where (user_name=? or user_id=?) and passwd=concat('*', upper(sha1(unhex(sha1(?))))) limit 1"
        } else {
            "select user_id, user_name from login_app.mlebu where (user_name=? or user_id=?) and passwd=password(?) limit 1"
        }
    }

    internal fun buildMlebuVerifyPasswordSql(isLocalServer: Boolean): String {
        return if (isLocalServer) {
            "select user_id from login_app.mlebu where user_id=? and user_name=? and passwd=concat('*', upper(sha1(unhex(sha1(?))))) limit 1"
        } else {
            "select user_id from login_app.mlebu where user_id=? and user_name=? and passwd=password(?) limit 1"
        }
    }

    internal fun buildMlebuUpdatePasswordSql(isLocalServer: Boolean): String {
        return if (isLocalServer) {
            "update login_app.mlebu set passwd=concat('*', upper(sha1(unhex(sha1(?))))) where user_id=? and user_name=? and passwd=concat('*', upper(sha1(unhex(sha1(?)))))"
        } else {
            "update login_app.mlebu set passwd=password(?) where user_id=? and user_name=? and passwd=password(?)"
        }
    }

    /**
     * Mengambil pemetaan izin (`penerimaan`, `penjualan`, `admin`) dari `produksi.config`.
     */
    private suspend fun fetchPermissions(idKry: String): Triple<Boolean, Boolean, Boolean> {
        val permSql = """
            select
              exists(select id from produksi.config where left(nick,27)='user penerimaan karanganyar' and locate(?, value01)>0 limit 1) penerimaan,
              exists(select id from produksi.config where left(nick,26)='user penjualan karanganyar' and locate(?, value01)>0 limit 1) penjualan,
              exists(select id from produksi.config where nick='user admin karanganyar' and locate(?, value01)>0 limit 1) admin
            limit 1
        """.trimIndent()

        val result = DatabaseHelpers.selQry(
            context = context,
            sessionDao = sessionDao,
            databaseName = "produksi",
            sql = permSql,
            params = listOf(idKry, idKry, idKry)
        )
        val row = result.getOrNull()?.firstOrNull()
        return if (row != null) {
            Triple(
                row["penerimaan"] == "1" || row["penerimaan"].equals("true", true),
                row["penjualan"] == "1" || row["penjualan"].equals("true", true),
                row["admin"] == "1" || row["admin"].equals("true", true)
            )
        } else {
            Triple(false, false, false)
        }
    }

    /**
     * Mengakhiri sesi aktif di memori.
     */
    fun logout() {
        _activeSession.value = ActiveUserSession(isLoggedIn = false)
    }

    /**
     * Pembuktian koneksi live MySQL pasca-login pada tabel `produksi.kayu_log` (tanpa SQLite):
     * 1) `select distinct kayu from produksi.kayu_log ;`
     * 2) Loop untuk setiap `kayu`:
     *    `select kayu,count(id) jml,round(sum(cbm_log),2) cbm from produksi.kayu_log where kayu=?;`
     */
    suspend fun fetchTimberLogProofDirectMySql(): Result<TimberProofReport> = withContext(Dispatchers.IO) {
        val currentUser = _activeSession.value
        if (!currentUser.isLoggedIn) {
            return@withContext Result.failure(IllegalStateException("Sesi belum aktif. Silakan masuk terlebih dahulu."))
        }

        val probe = DatabaseHelpers.probeNetworkRoute(context, sessionDao)
        if (!DatabaseHelpers.hasActiveNetwork(context)) {
            return@withContext Result.failure(
                IllegalStateException("Perangkat sedang offline. Ringkasan stok membutuhkan koneksi ke server.")
            )
        }

        val dbOpen = DatabaseHelpers.openDB(context, sessionDao, "produksi")
        val conn = dbOpen.connection
            ?: return@withContext Result.failure(
                IllegalStateException(dbOpen.errorMessage ?: "Gagal terhubung ke server perusahaan.")
            )

        return@withContext try {
            val resultRows = mutableListOf<TimberProofRow>()
            conn.use { c ->
                // Query 1: Ambil seluruh jenis kayu unik secara dinamis dari produksi.kayu_log
                val distinctWoodTypes = mutableListOf<String>()
                val distinctSql = "select distinct kayu from produksi.kayu_log"
                c.prepareStatement(distinctSql).use { stmt ->
                    stmt.executeQuery().use { rs ->
                        while (rs.next()) {
                            val kayuVal = rs.getString(1)?.trim().orEmpty()
                            if (kayuVal.isNotEmpty() && !distinctWoodTypes.contains(kayuVal)) {
                                distinctWoodTypes.add(kayuVal)
                            }
                        }
                    }
                }

                // Query 2: Untuk setiap jenis kayu, ambil 3 informasi (kayu, jml, cbm)
                val summarySql = "select kayu,count(id) jml,round(sum(cbm_log),2) cbm from produksi.kayu_log where kayu=?"
                c.prepareStatement(summarySql).use { stmt ->
                    for (woodType in distinctWoodTypes) {
                        stmt.clearParameters()
                        stmt.setString(1, woodType)
                        stmt.executeQuery().use { rs ->
                            if (rs.next()) {
                                val kayuName = rs.getString("kayu")?.trim().orEmpty().ifBlank { woodType }
                                val jmlCount = rs.getInt("jml")
                                val totalCbm = rs.getDouble("cbm")
                                resultRows.add(
                                    TimberProofRow(
                                        kayu = kayuName,
                                        jml = jmlCount,
                                        cbm = totalCbm
                                    )
                                )
                            }
                        }
                    }
                }
            }

            val timestamp = SimpleDateFormat("dd MMM yyyy HH:mm:ss", Locale("in", "ID")).format(Date())
            Result.success(
                TimberProofReport(
                    userId = currentUser.userId,
                    nama = currentUser.nama,
                    routeDetail = probe.detailMessage,
                    queriedAt = timestamp,
                    rows = resultRows
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val detail = e.localizedMessage?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            Result.failure(
                IllegalStateException("Gagal memuat ringkasan data kayu dari server$detail.")
            )
        }
    }

    /**
     * Membaca pengaturan perusahaan & petugas admin dari `produksi.config` ke SQLite lokal.
     */
    suspend fun loadSettingsFromServer(): Result<SessionAndConfigEntity> {
        val sql = """
            select nick, value01, value02
            from produksi.config
            where nick in ('alamat karanganyar', 'admin penjualan kayu,mdf', 'admin teli kayu papan')
        """.trimIndent()

        val queryRes = DatabaseHelpers.selQry(context, sessionDao, "produksi", sql)
        val current = sessionDao.getConfig() ?: SessionAndConfigEntity()
        if (queryRes.isFailure) {
            return Result.success(current)
        }

        var alamat = current.alamatPerusahaan
        var adminPenjualan = current.adminPenjualan
        var adminTeliKayu = current.adminTeliKayu
        var adminTeliPapan = current.adminTeliPapan

        queryRes.getOrDefault(emptyList()).forEach { row ->
            when (row["nick"]) {
                "alamat karanganyar" -> alamat = row["value01"].orEmpty().ifBlank { alamat }
                "admin penjualan kayu,mdf" -> adminPenjualan = row["value01"].orEmpty()
                "admin teli kayu papan" -> {
                    adminTeliKayu = row["value01"].orEmpty()
                    adminTeliPapan = row["value02"].orEmpty()
                }
            }
        }

        val updated = current.copy(
            alamatPerusahaan = alamat,
            adminPenjualan = adminPenjualan,
            adminTeliKayu = adminTeliKayu,
            adminTeliPapan = adminTeliPapan
        )
        sessionDao.upsertConfig(updated)
        return Result.success(updated)
    }

    /**
     * Menyimpan pengaturan operasional ke MySQL `produksi.config` dan cache SQLite lokal.
     */
    suspend fun saveSettings(
        alamat: String,
        adminPenjualan: String,
        adminTeliKayu: String,
        adminTeliPapan: String
    ): Result<String> {
        val current = sessionDao.getConfig() ?: SessionAndConfigEntity()
        val updated = current.copy(
            alamatPerusahaan = alamat.trim(),
            adminPenjualan = adminPenjualan.trim(),
            adminTeliKayu = adminTeliKayu.trim(),
            adminTeliPapan = adminTeliPapan.trim()
        )
        sessionDao.upsertConfig(updated)

        if (!DatabaseHelpers.hasActiveNetwork(context)) {
            return Result.success("Pengaturan tersimpan di perangkat (offline).")
        }

        val txResult = DatabaseHelpers.execTransaction(context, sessionDao, "produksi") { conn ->
            conn.prepareStatement("update produksi.config set value01=? where nick='alamat karanganyar'")
                .use { it.setString(1, updated.alamatPerusahaan); it.executeUpdate() }
            conn.prepareStatement("update produksi.config set value01=? where nick='admin penjualan kayu,mdf'")
                .use { it.setString(1, updated.adminPenjualan); it.executeUpdate() }
            conn.prepareStatement("update produksi.config set value01=? where nick='admin teli kayu papan'")
                .use { it.setString(1, updated.adminTeliKayu); it.executeUpdate() }
            conn.prepareStatement("update produksi.config set value02=? where nick='admin teli kayu papan'")
                .use { it.setString(1, updated.adminTeliPapan); it.executeUpdate() }
        }

        return if (txResult.isSuccess) {
            Result.success("Pengaturan berhasil disimpan ke server perusahaan.")
        } else {
            Result.success("Pengaturan tersimpan di perangkat (belum terkirim ke server).")
        }
    }

    suspend fun probeConnection(): DatabaseHelpers.ConnectionProbeResult =
        DatabaseHelpers.probeNetworkRoute(context, sessionDao)

    suspend fun testServerConnection(
        host: String,
        port: Int,
        useCustomServer: Boolean
    ): DatabaseHelpers.ConnectionTestOutcome =
        DatabaseHelpers.testDatabaseConnection(context, host, port, useCustomServer, sessionDao)

    suspend fun discoverLocalServer(
        preferredHost: String,
        preferredPort: Int
    ): DatabaseHelpers.ServerDiscoveryOutcome =
        DatabaseHelpers.discoverLocalMysqlServer(context, preferredHost, preferredPort)

    suspend fun saveAndApplyServerConfig(
        host: String,
        port: Int,
        useCustomServer: Boolean
    ): DatabaseHelpers.ConnectionProbeResult {
        val cleanHost = host.trim().ifBlank { DatabaseHelpers.DEFAULT_LOCAL_PC_HOST }
        val validPort = if (port in 1..65535) port else DatabaseHelpers.DEFAULT_LOCAL_PC_PORT
        val current = sessionDao.getConfig() ?: SessionAndConfigEntity()
        val updated = current.copy(
            useCustomServer = useCustomServer,
            customServerHost = if (useCustomServer) cleanHost else current.customServerHost,
            customServerPort = if (useCustomServer) validPort else current.customServerPort
        )
        sessionDao.upsertConfig(updated)
        DatabaseHelpers.updateActiveServerConfig(
            useCustomServer = useCustomServer,
            customHost = updated.customServerHost,
            customPort = updated.customServerPort
        )
        return DatabaseHelpers.probeNetworkRoute(context, sessionDao)
    }

    suspend fun millisUntilNextWanRenewal(): Long =
        DatabaseHelpers.millisUntilNextWanRenewal(sessionDao)

    suspend fun ensureAutoRenewIfNeeded(): DatabaseHelpers.ConnectionProbeResult {
        if (DatabaseHelpers.hasActiveNetwork(context)) {
            return DatabaseHelpers.probeNetworkRoute(context, sessionDao)
        }
        return DatabaseHelpers.probeNetworkRoute(context, sessionDao)
    }
}
