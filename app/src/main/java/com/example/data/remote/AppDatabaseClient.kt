package com.example.data.remote

import com.example.data.local.AngsuranEntity
import com.example.data.local.KaryawanEntity
import com.example.data.local.PengambilanEntity
import com.example.data.local.PinjamanEntity
import com.example.data.local.SimpananEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.sql.Connection
import java.sql.DriverManager
import java.sql.ResultSet
import java.sql.ResultSetMetaData
import java.sql.Timestamp
import java.sql.Types
import java.text.SimpleDateFormat
import java.util.Locale

data class MySqlLoginUser(
    val userId: String,
    val username: String,
    val fullName: String,
    val nik: String,
    val role: String,
    val hasKspFullAccess: Boolean
)

data class MySqlNewsItem(
    val id: Long,
    val title: String,
    val content: String,
    val imageBytes: ByteArray?,
    val imageText: String,
    val dateText: String,
    val dateSort: Long
)

data class MySqlKaryawanItem(
    val uid: String,
    val nik: String,
    val nama: String,
    val departemen: String,
    val divisi: String,
    val jabatan: String,
    val tipe: String,
    val statusHarian: String,
    val anggotaKsp: String,
    val sortOrder: Int
)

data class MySqlKaryawanFoto(
    val bytes: ByteArray?,
    val text: String
)

data class MySqlUserDashboardSummary(
    val uidKry: String,
    val simpanan: Long = 0L,
    val ambil: Long = 0L,
    val pinjam: Long = 0L,
    val bayar: Long = 0L,
    val sisa: Long = 0L
)

data class MySqlSimpananDetailItem(
    val uid: String,
    val uidKry: String,
    val wk: String,
    val tanggal: String,
    val tanggalSort: Long,
    val bulan: String,
    val tipeSimpanan: Int,
    val tipe: String,
    val uidSembako: String,
    val nilaiSimpanan: Long,
    val periode: String,
    val inActivePeriode: Boolean
)

data class MySqlPeriodeKspItem(
    val wk: String,
    val selesai: String,
    val selesaiSort: Long
)

data class MySqlSimpananBundle(
    val periodes: List<MySqlPeriodeKspItem>,
    val items: List<MySqlSimpananDetailItem>
)

data class MySqlPinjamanDetailItem(
    val uid: String,
    val uidKry: String,
    val tanggal: String,
    val tanggalSort: Long,
    val bulan: String,
    val paket: Int,
    val tipe: String,
    val termin: Int,
    val totalPinjaman: Long,
    val totalSetoran: Long,
    val status: String,
    val periode: String
)

data class MySqlPinjamanBundle(
    val periodes: List<MySqlPeriodeKspItem>,
    val items: List<MySqlPinjamanDetailItem>
)

data class MySqlAngsuranDetailItem(
    val uid: String,
    val uidKry: String,
    val uidPinjaman: String,
    val nilaiPinjaman: Long,
    val totalSetoranPinjaman: Long,
    val tanggal: String,
    val tanggalSort: Long,
    val wk: String,
    val bulan: String,
    val paket: Int,
    val tipe: String,
    val setoran: Long,
    val periode: String,
    val periodeWk: String = ""
)

data class MySqlAngsuranBundle(
    val periodes: List<MySqlPeriodeKspItem>,
    val items: List<MySqlAngsuranDetailItem>
)

data class MySqlPengambilanDetailItem(
    val uid: String,
    val uidKry: String,
    val tanggal: String,
    val tanggalSort: Long,
    val bulan: String,
    val uidSimpanan: String,
    val tipeSimpanan: Int,
    val tipe: String,
    val nilaiAmbil: Long,
    val periode: String
)

data class MySqlPengambilanBundle(
    val periodes: List<MySqlPeriodeKspItem>,
    val items: List<MySqlPengambilanDetailItem>
)

data class MySqlUserProfile(
    val userId: String,
    val userName: String,
    val nik: String,
    val nama: String,
    val departement: String,
    val divisi: String,
    val jabatan: String,
    val anggotaKoperasi: String
)

data class MySqlSyncSummary(
    val syncedKaryawanIds: List<Long>,
    val syncedSimpananIds: List<Long>,
    val syncedPinjamanIds: List<Long>,
    val syncedAngsuranIds: List<Long>,
    val syncedPengambilanIds: List<Long>,
    val message: String
)

object MySqlDatabaseClient {
    private val safeIdentifierRegex = Regex("^[a-zA-Z0-9_]+(\\.[a-zA-Z0-9_]+)?$")

    init {
        try {
            Class.forName("com.mysql.jdbc.Driver")
        } catch (_: ClassNotFoundException) {
            // Driver auto-registers if present on classpath
        }
        DriverManager.setLoginTimeout(8)
    }

    private fun buildJdbcUrl(host: String, port: Int, database: String): String {
        val cleanHost = host.trim()
        val cleanDb = database.trim().takeIf { it.matches(Regex("^[a-zA-Z0-9_]+$")) } ?: "bddhrd"
        return "jdbc:mysql://$cleanHost:$port/$cleanDb" +
            "?useSSL=false" +
            "&verifyServerCertificate=false" +
            "&zeroDateTimeBehavior=convertToNull" +
            "&connectTimeout=6000" +
            "&socketTimeout=10000" +
            "&useUnicode=true" +
            "&characterEncoding=UTF-8" +
            "&autoReconnect=false"
    }

    private fun openConnection(
        host: String,
        port: Int,
        database: String,
        dbUser: String,
        dbPassword: String
    ): Connection {
        val url = buildJdbcUrl(host, port, database)
        return DriverManager.getConnection(url, dbUser.trim(), dbPassword)
    }

    private fun formatSqlIdentifier(raw: String): String {
        val trimmed = raw.trim()
        require(trimmed.matches(safeIdentifierRegex)) {
            "Nama tabel/database tidak valid: $trimmed"
        }
        return trimmed.split(".").joinToString(".") { "`$it`" }
    }

    /**
     * Query login persis seperti aplikasi Kayu (`AuthAndSettingsRepository.buildMlebuLoginSql`):
     * - Server Online (MySQL 5): `passwd = password(?)`
     * - Server Lokal PC (MySQL 8): `passwd = concat('*', upper(sha1(unhex(sha1(?)))))`
     */
    internal fun buildMlebuLoginSql(safeTable: String, useMysql8Hash: Boolean): String {
        return if (useMysql8Hash) {
            "SELECT user_id, user_name FROM $safeTable WHERE (user_name = ? OR user_id = ?) AND passwd = concat('*', upper(sha1(unhex(sha1(?))))) LIMIT 1"
        } else {
            "SELECT user_id, user_name FROM $safeTable WHERE (user_name = ? OR user_id = ?) AND passwd = password(?) LIMIT 1"
        }
    }

    fun isConnectionError(err: Throwable?): Boolean {
        val msg = err?.message.orEmpty()
        return msg.contains("Communications link failure", ignoreCase = true) ||
            msg.contains("Connection refused", ignoreCase = true) ||
            msg.contains("Connection reset", ignoreCase = true) ||
            msg.contains("terputus", ignoreCase = true) ||
            msg.contains("timeout", ignoreCase = true) ||
            msg.contains("timed out", ignoreCase = true)
    }

    suspend fun testConnection(
        host: String,
        port: Int,
        database: String,
        dbUser: String,
        dbPassword: String,
        loginTable: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (dbUser.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("User Database MySQL belum diisi. Buka Koneksi Server dan isi User & Password DB yang sama dengan aplikasi Kayu.")
            )
        }
        try {
            openConnection(host, port, database, dbUser, dbPassword).use { conn ->
                val meta = conn.metaData
                val serverInfo = "${meta.databaseProductName} ${meta.databaseProductVersion.substringBefore('-')}"
                // Sama seperti DatabaseHelpers.verifyMysqlJdbcSelectOne di aplikasi Kayu
                conn.prepareStatement("SELECT 1").use { stmt ->
                    stmt.executeQuery().use { rs ->
                        if (!rs.next()) {
                            throw IllegalStateException("Server $host:$port tidak merespons SELECT 1.")
                        }
                    }
                }
                val tableStatus = try {
                    val safeTable = formatSqlIdentifier(loginTable)
                    conn.prepareStatement("SELECT 1 FROM $safeTable LIMIT 0").use { stmt ->
                        stmt.executeQuery().use { }
                    }
                    "$loginTable siap"
                } catch (e: Exception) {
                    "$loginTable belum siap (${e.message?.take(60) ?: "cek hak akses"})"
                }
                Result.success("Koneksi Berhasil ($serverInfo) • DB: $database • $tableStatus")
            }
        } catch (e: Exception) {
            val rawMsg = e.message ?: "Kesalahan koneksi MySQL"
            val friendly = when {
                rawMsg.contains("Access denied", ignoreCase = true) ->
                    "Akses MySQL ditolak untuk user '$dbUser'. Periksa User & Password Database."
                rawMsg.contains("Unknown database", ignoreCase = true) ->
                    "Database '$database' tidak ditemukan di server $host:$port."
                rawMsg.contains("Communications link failure", ignoreCase = true) ->
                    "Gagal membuka sesi MySQL ke $host:$port. Pastikan server aktif atau lakukan knock."
                else -> "Gagal konek MySQL: $rawMsg"
            }
            Result.failure(IllegalStateException(friendly))
        }
    }

    suspend fun login(
        host: String,
        port: Int,
        database: String,
        dbUser: String,
        dbPassword: String,
        loginTable: String,
        isLocalServer: Boolean,
        appUsername: String,
        appPassword: String
    ): Result<MySqlLoginUser> = withContext(Dispatchers.IO) {
        if (dbUser.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("User Database MySQL belum diisi. Ketuk ikon Pengaturan Server untuk mengisi User & Password Database MySQL dari aplikasi Kayu.")
            )
        }
        val cleanInput = appUsername.trim()
        val safeTable = try {
            formatSqlIdentifier(loginTable)
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        }
        val safeProfileDb = database.trim().takeIf { it.matches(Regex("^[a-zA-Z0-9_]+$")) } ?: "bddhrd"

        try {
            openConnection(host, port, "login_app", dbUser, dbPassword).use { conn ->
                // Query 1: verifikasi kredensial di login_app.mlebu sesuai versi MySQL (Kayu)
                val primarySql = buildMlebuLoginSql(safeTable, useMysql8Hash = isLocalServer)
                val matchedRow: Pair<String, String>? = try {
                    executeMlebuQuery(conn, primarySql, cleanInput, appPassword)
                } catch (sqlEx: Exception) {
                    val errText = sqlEx.message.orEmpty()
                    val passwordFuncUnsupported = !isLocalServer && (
                        errText.contains("password", ignoreCase = true) &&
                            (errText.contains("syntax", ignoreCase = true) ||
                                errText.contains("does not exist", ignoreCase = true) ||
                                errText.contains("FUNCTION", ignoreCase = true))
                        )
                    if (passwordFuncUnsupported) {
                        val fallbackSql = buildMlebuLoginSql(safeTable, useMysql8Hash = true)
                        executeMlebuQuery(conn, fallbackSql, cleanInput, appPassword)
                    } else {
                        throw sqlEx
                    }
                }

                val (validatedUserId, validatedUserName) = matchedRow
                    ?: return@withContext Result.failure(
                        IllegalArgumentException("Nama pengguna atau kata sandi tidak sesuai.")
                    )

                // Query 2: ambil profil karyawan dari bddhrd.karyawan (persis seperti Kayu)
                var nama = validatedUserName
                var nik = ""
                runCatching {
                    val profileSql = "SELECT nama, nomer NIK FROM `$safeProfileDb`.`karyawan` WHERE uid = ? LIMIT 1"
                    conn.prepareStatement(profileSql).use { stmt ->
                        stmt.setString(1, validatedUserId)
                        stmt.executeQuery().use { rs ->
                            if (rs.next()) {
                                rs.getString("nama")?.trim()?.takeIf { it.isNotBlank() }?.let { nama = it }
                                rs.getString("NIK")?.trim()?.let { nik = it }
                            }
                        }
                    }
                }

                // Query 3: cek hak akses menu dari bddhrd.user_login (grp_ksp = 1)
                val hasKspFullAccess = runCatching {
                    val accessSql = "SELECT uid FROM `$safeProfileDb`.`user_login` WHERE grp_ksp = 1 AND uid = ? LIMIT 1"
                    conn.prepareStatement(accessSql).use { stmt ->
                        stmt.setString(1, validatedUserId)
                        stmt.executeQuery().use { rs ->
                            rs.next()
                        }
                    }
                }.getOrDefault(false)

                val roleLabel = if (nik.isNotBlank()) "NIK: $nik" else "User ID: $validatedUserId"
                Result.success(
                    MySqlLoginUser(
                        userId = validatedUserId,
                        username = validatedUserName,
                        fullName = nama,
                        nik = nik,
                        role = roleLabel,
                        hasKspFullAccess = hasKspFullAccess
                    )
                )
            }
        } catch (e: Exception) {
            val rawMsg = e.message ?: "Kesalahan SQL"
            val friendly = when {
                rawMsg.contains("Access denied", ignoreCase = true) ->
                    "Akses MySQL ditolak untuk user DB '$dbUser'. Periksa User & Password Database di Koneksi Server."
                rawMsg.contains("doesn't exist", ignoreCase = true) ->
                    "Tabel $loginTable tidak ditemukan di server $host:$port."
                rawMsg.contains("Unknown database", ignoreCase = true) ->
                    "Database login_app tidak ditemukan di server $host:$port."
                rawMsg.contains("Communications link failure", ignoreCase = true) ->
                    "Koneksi MySQL terputus ke $host:$port. Pastikan server aktif dan knock sudah dijalankan."
                else -> "Login MySQL gagal: $rawMsg"
            }
            Result.failure(IllegalStateException(friendly))
        }
    }

    private fun executeMlebuQuery(
        conn: Connection,
        sql: String,
        userInput: String,
        passwordInput: String
    ): Pair<String, String>? {
        conn.prepareStatement(sql).use { stmt ->
            stmt.setString(1, userInput)
            stmt.setString(2, userInput)
            stmt.setString(3, passwordInput)
            stmt.executeQuery().use { rs ->
                if (!rs.next()) return null
                val userId = rs.getString("user_id")?.trim().orEmpty().ifBlank { userInput }
                val userName = rs.getString("user_name")?.trim().orEmpty().ifBlank { userInput }
                return userId to userName
            }
        }
    }

    suspend fun syncPendingRecords(
        host: String,
        port: Int,
        database: String,
        dbUser: String,
        dbPassword: String,
        karyawan: List<KaryawanEntity>,
        simpanan: List<SimpananEntity>,
        pinjaman: List<PinjamanEntity>,
        angsuran: List<AngsuranEntity>,
        pengambilan: List<PengambilanEntity>
    ): Result<MySqlSyncSummary> = withContext(Dispatchers.IO) {
        if (dbUser.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("User Database MySQL belum diisi di Pengaturan Koneksi.")
            )
        }
        try {
            openConnection(host, port, database, dbUser, dbPassword).use { conn ->
                val existingTables = mutableSetOf<String>()
                conn.metaData.getTables(database, null, "%", arrayOf("TABLE")).use { rs ->
                    while (rs.next()) {
                        rs.getString("TABLE_NAME")?.lowercase()?.let { existingTables.add(it) }
                    }
                }

                val syncedK = mutableListOf<Long>()
                val syncedS = mutableListOf<Long>()
                val syncedP = mutableListOf<Long>()
                val syncedA = mutableListOf<Long>()
                val syncedW = mutableListOf<Long>()
                val skipped = mutableListOf<String>()

                if (karyawan.isNotEmpty()) {
                    if ("karyawan" in existingTables) {
                        val sql = """
                            INSERT INTO karyawan (nik, nama, jabatan, departemen, no_hp, status_aktif, updated_at)
                            VALUES (?, ?, ?, ?, ?, ?, ?)
                            ON DUPLICATE KEY UPDATE
                              nama = VALUES(nama),
                              jabatan = VALUES(jabatan),
                              departemen = VALUES(departemen),
                              no_hp = VALUES(no_hp),
                              status_aktif = VALUES(status_aktif),
                              updated_at = VALUES(updated_at)
                        """.trimIndent()
                        try {
                            conn.prepareStatement(sql).use { stmt ->
                                karyawan.forEach { k ->
                                    stmt.setString(1, k.nik)
                                    stmt.setString(2, k.nama)
                                    stmt.setString(3, k.jabatan)
                                    stmt.setString(4, k.departemen)
                                    stmt.setString(5, k.noHp)
                                    stmt.setInt(6, if (k.statusAktif) 1 else 0)
                                    stmt.setTimestamp(7, Timestamp(k.updatedAt))
                                    stmt.executeUpdate()
                                    syncedK.add(k.id)
                                }
                            }
                        } catch (_: Exception) {
                            skipped.add("karyawan")
                        }
                    } else skipped.add("karyawan")
                }

                if (simpanan.isNotEmpty()) {
                    if ("simpanan" in existingTables) {
                        try {
                            conn.prepareStatement(
                                "INSERT INTO simpanan (karyawan_id, nama_karyawan, jenis, nominal, tanggal, keterangan) VALUES (?, ?, ?, ?, ?, ?)"
                            ).use { stmt ->
                                simpanan.forEach { s ->
                                    stmt.setLong(1, s.karyawanId)
                                    stmt.setString(2, s.namaKaryawan)
                                    stmt.setString(3, s.jenis)
                                    stmt.setLong(4, s.nominal)
                                    stmt.setTimestamp(5, Timestamp(s.tanggal))
                                    stmt.setString(6, s.keterangan)
                                    stmt.executeUpdate()
                                    syncedS.add(s.id)
                                }
                            }
                        } catch (_: Exception) {
                            skipped.add("simpanan")
                        }
                    } else skipped.add("simpanan")
                }

                if (pinjaman.isNotEmpty()) {
                    if ("pinjaman" in existingTables) {
                        try {
                            conn.prepareStatement(
                                "INSERT INTO pinjaman (karyawan_id, nama_karyawan, nominal_pokok, bunga_persen, tenor_bulan, total_kewajiban, sisa_pinjaman, status, tanggal_pengajuan) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)"
                            ).use { stmt ->
                                pinjaman.forEach { p ->
                                    stmt.setLong(1, p.karyawanId)
                                    stmt.setString(2, p.namaKaryawan)
                                    stmt.setLong(3, p.nominalPokok)
                                    stmt.setDouble(4, p.bungaPersen)
                                    stmt.setInt(5, p.tenorBulan)
                                    stmt.setLong(6, p.totalKewajiban)
                                    stmt.setLong(7, p.sisaPinjaman)
                                    stmt.setString(8, p.status)
                                    stmt.setTimestamp(9, Timestamp(p.tanggalPengajuan))
                                    stmt.executeUpdate()
                                    syncedP.add(p.id)
                                }
                            }
                        } catch (_: Exception) {
                            skipped.add("pinjaman")
                        }
                    } else skipped.add("pinjaman")
                }

                if (angsuran.isNotEmpty()) {
                    if ("angsuran" in existingTables) {
                        try {
                            conn.prepareStatement(
                                "INSERT INTO angsuran (pinjaman_id, karyawan_id, nama_karyawan, angsuran_ke, nominal_bayar, tanggal_bayar, keterangan) VALUES (?, ?, ?, ?, ?, ?, ?)"
                            ).use { stmt ->
                                angsuran.forEach { a ->
                                    stmt.setLong(1, a.pinjamanId)
                                    stmt.setLong(2, a.karyawanId)
                                    stmt.setString(3, a.namaKaryawan)
                                    stmt.setInt(4, a.angsuranKe)
                                    stmt.setLong(5, a.nominalBayar)
                                    stmt.setTimestamp(6, Timestamp(a.tanggalBayar))
                                    stmt.setString(7, a.keterangan)
                                    stmt.executeUpdate()
                                    syncedA.add(a.id)
                                }
                            }
                        } catch (_: Exception) {
                            skipped.add("angsuran")
                        }
                    } else skipped.add("angsuran")
                }

                if (pengambilan.isNotEmpty()) {
                    if ("pengambilan" in existingTables) {
                        try {
                            conn.prepareStatement(
                                "INSERT INTO pengambilan (karyawan_id, nama_karyawan, jenis_simpanan, nominal, tanggal, keterangan) VALUES (?, ?, ?, ?, ?, ?)"
                            ).use { stmt ->
                                pengambilan.forEach { w ->
                                    stmt.setLong(1, w.karyawanId)
                                    stmt.setString(2, w.namaKaryawan)
                                    stmt.setString(3, w.jenisSimpanan)
                                    stmt.setLong(4, w.nominal)
                                    stmt.setTimestamp(5, Timestamp(w.tanggal))
                                    stmt.setString(6, w.keterangan)
                                    stmt.executeUpdate()
                                    syncedW.add(w.id)
                                }
                            }
                        } catch (_: Exception) {
                            skipped.add("pengambilan")
                        }
                    } else skipped.add("pengambilan")
                }

                val uploaded = syncedK.size + syncedS.size + syncedP.size + syncedA.size + syncedW.size
                val msg = buildString {
                    if (uploaded > 0) append("MySQL $database: $uploaded data tersinkron.")
                    else append("MySQL $database terhubung (${existingTables.size} tabel ditemukan).")
                    if (skipped.isNotEmpty()) {
                        append(" Tabel belum sesuai: ${skipped.distinct().joinToString()}.")
                    }
                }
                Result.success(
                    MySqlSyncSummary(
                        syncedKaryawanIds = syncedK,
                        syncedSimpananIds = syncedS,
                        syncedPinjamanIds = syncedP,
                        syncedAngsuranIds = syncedA,
                        syncedPengambilanIds = syncedW,
                        message = msg
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("Sinkronisasi MySQL gagal: ${e.message ?: "Kesalahan koneksi"}")
            )
        }
    }

    suspend fun fetchActiveNews(
        host: String,
        port: Int,
        database: String,
        dbUser: String,
        dbPassword: String
    ): Result<List<MySqlNewsItem>> = withContext(Dispatchers.IO) {
        if (dbUser.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("User Database MySQL belum diisi di Koneksi Server.")
            )
        }
        val safeDb = database.trim().takeIf { it.matches(Regex("^[a-zA-Z0-9_]+$")) } ?: "bddhrd"
        val sql = "SELECT a.* FROM `$safeDb`.`news` a WHERE a.aktif = 1 ORDER BY a.date DESC"
        try {
            openConnection(host, port, safeDb, dbUser, dbPassword).use { conn ->
                conn.prepareStatement(sql).use { stmt ->
                    stmt.executeQuery().use { rs ->
                        val meta = rs.metaData
                        val columnMap = buildColumnIndexMap(meta)

                        val idIdx = findColumnIndex(columnMap, "id", "id_news", "news_id", "kode", "no")
                        val titleIdx = findColumnIndex(columnMap, "title", "judul", "subject", "headline")
                        val contentIdx = findColumnIndex(
                            columnMap,
                            "value",
                            "isi",
                            "content",
                            "konten",
                            "berita",
                            "body",
                            "deskripsi",
                            "keterangan"
                        )
                        val imageIdx = findColumnIndex(
                            columnMap,
                            "images",
                            "image",
                            "foto",
                            "gambar",
                            "img",
                            "photo",
                            "thumbnail"
                        )
                        val dateIdx = findColumnIndex(
                            columnMap,
                            "date",
                            "tanggal",
                            "tgl",
                            "created_at",
                            "updated_at"
                        )

                        val results = mutableListOf<MySqlNewsItem>()
                        var rowNum = 0L
                        while (rs.next()) {
                            rowNum++
                            val title = readTextColumn(rs, titleIdx).ifBlank { "Berita #$rowNum" }
                            val content = readTextColumn(rs, contentIdx)
                            val (dateText, dateSort) = readDateColumn(rs, dateIdx)
                            val (imageBytes, imageText) = readImageColumn(rs, meta, imageIdx)
                            val id = readIdColumn(rs, idIdx, fallback = generateStableId(title, dateSort, rowNum))

                            results.add(
                                MySqlNewsItem(
                                    id = id,
                                    title = title,
                                    content = content,
                                    imageBytes = imageBytes,
                                    imageText = imageText,
                                    dateText = dateText,
                                    dateSort = dateSort
                                )
                            )
                        }
                        Result.success(results)
                    }
                }
            }
        } catch (e: Exception) {
            val rawMsg = e.message ?: "Kesalahan SQL"
            val friendly = when {
                rawMsg.contains("doesn't exist", ignoreCase = true) ->
                    "Tabel $safeDb.news belum tersedia di server."
                rawMsg.contains("Access denied", ignoreCase = true) ->
                    "Akses MySQL ditolak saat memuat berita."
                rawMsg.contains("Communications link failure", ignoreCase = true) ->
                    "Koneksi MySQL terputus saat memuat berita."
                else -> "Gagal memuat berita: $rawMsg"
            }
            Result.failure(IllegalStateException(friendly, e))
        }
    }

    private fun buildColumnIndexMap(meta: ResultSetMetaData): Map<String, Int> {
        val map = LinkedHashMap<String, Int>()
        for (i in 1..meta.columnCount) {
            val label = meta.getColumnLabel(i)?.lowercase(Locale.ROOT).orEmpty()
            val name = meta.getColumnName(i)?.lowercase(Locale.ROOT).orEmpty()
            if (label.isNotBlank()) map.putIfAbsent(label, i)
            if (name.isNotBlank()) map.putIfAbsent(name, i)
        }
        return map
    }

    private fun findColumnIndex(map: Map<String, Int>, vararg candidates: String): Int? {
        for (candidate in candidates) {
            val idx = map[candidate.lowercase(Locale.ROOT)]
            if (idx != null) return idx
        }
        return null
    }

    private fun readIdColumn(rs: ResultSet, idx: Int?, fallback: Long): Long {
        if (idx == null) return fallback
        return runCatching {
            val raw = rs.getObject(idx) ?: return@runCatching fallback
            when (raw) {
                is Number -> raw.toLong()
                else -> raw.toString().trim().toLongOrNull() ?: fallback
            }
        }.getOrDefault(fallback)
    }

    private fun generateStableId(title: String, dateSort: Long, rowNum: Long): Long {
        val hash = ("$title|$dateSort|$rowNum").hashCode().toLong()
        return if (hash >= 0L) hash + 1L else -hash
    }

    private fun readTextColumn(rs: ResultSet, idx: Int?): String {
        if (idx == null) return ""
        return runCatching {
            val obj = rs.getObject(idx) ?: return@runCatching ""
            when (obj) {
                is ByteArray -> String(obj, Charsets.UTF_8).trim()
                else -> obj.toString().trim()
            }
        }.getOrDefault("")
    }

    private fun readDateColumn(rs: ResultSet, idx: Int?): Pair<String, Long> {
        if (idx == null) return "" to 0L
        return runCatching {
            val obj = rs.getObject(idx) ?: return@runCatching "" to 0L
            when (obj) {
                is Timestamp -> formatDateObj(obj.time)
                is java.sql.Date -> formatDateObj(obj.time)
                is java.util.Date -> formatDateObj(obj.time)
                else -> {
                    val raw = obj.toString().trim()
                    val parsed = parseSqlDateString(raw)
                    if (parsed > 0L) {
                        formatDateObj(parsed)
                    } else {
                        raw to 0L
                    }
                }
            }
        }.getOrDefault("" to 0L)
    }

    private fun formatDateObj(epochMs: Long): Pair<String, Long> {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID"))
        return sdf.format(java.util.Date(epochMs)) to epochMs
    }

    private fun parseSqlDateString(raw: String): Long {
        if (raw.isBlank() || raw.startsWith("0000-00-00")) return 0L
        val patterns = listOf(
            "yyyy-MM-dd HH:mm:ss.S",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd"
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.ROOT).parse(raw)?.time ?: 0L
            }.getOrDefault(0L)
            if (parsed > 0L) return parsed
        }
        return 0L
    }

    private fun readImageColumn(rs: ResultSet, meta: ResultSetMetaData, idx: Int?): Pair<ByteArray?, String> {
        if (idx == null) return null to ""
        return runCatching {
            val sqlType = meta.getColumnType(idx)
            val isBinaryType = sqlType == Types.BLOB ||
                sqlType == Types.BINARY ||
                sqlType == Types.VARBINARY ||
                sqlType == Types.LONGVARBINARY
            val obj = rs.getObject(idx) ?: return@runCatching null to ""
            if (obj is ByteArray) {
                if (obj.isEmpty()) return@runCatching null to ""
                // Some MySQL schemas store a URL/path string inside a BLOB/VARBINARY column
                val asText = if (!looksLikeImageBinary(obj)) {
                    String(obj, Charsets.UTF_8).trim()
                } else ""
                if (asText.startsWith("http://", ignoreCase = true) ||
                    asText.startsWith("https://", ignoreCase = true) ||
                    asText.startsWith("data:image/", ignoreCase = true)
                ) {
                    null to asText
                } else if (isBinaryType || looksLikeImageBinary(obj)) {
                    obj to ""
                } else {
                    null to asText
                }
            } else {
                null to obj.toString().trim()
            }
        }.getOrDefault(null to "")
    }

    private fun looksLikeImageBinary(bytes: ByteArray): Boolean {
        if (bytes.size < 4) return false
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF
        val b3 = bytes[3].toInt() and 0xFF
        // PNG
        if (b0 == 0x89 && b1 == 0x50 && b2 == 0x4E && b3 == 0x47) return true
        // JPEG
        if (b0 == 0xFF && b1 == 0xD8 && b2 == 0xFF) return true
        // GIF
        if (b0 == 0x47 && b1 == 0x49 && b2 == 0x46) return true
        // WEBP (RIFF)
        if (b0 == 0x52 && b1 == 0x49 && b2 == 0x46 && b3 == 0x46) return true
        // BMP
        if (b0 == 0x42 && b1 == 0x4D) return true
        return false
    }

    suspend fun fetchActiveKaryawan(
        host: String,
        port: Int,
        database: String,
        dbUser: String,
        dbPassword: String
    ): Result<List<MySqlKaryawanItem>> = withContext(Dispatchers.IO) {
        if (dbUser.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("User Database MySQL belum diisi di Koneksi Server.")
            )
        }
        val safeDb = database.trim().takeIf { it.matches(Regex("^[a-zA-Z0-9_]+$")) } ?: "bddhrd"
        // Foto dimuat on-demand saat dialog detail dibuka agar daftar karyawan tetap ringan & cepat
        val sql = """
            SELECT a.uid, a.nomer, a.nama, c.dept, b.dvs, d.jobs, a.tipe, a.status_harian,
                   IF(a.anggota_ksp = 1, 'Ya', 'Tidak') AS Anggota
            FROM `$safeDb`.`karyawan` a
            LEFT OUTER JOIN `$safeDb`.`divisi` b ON b.uid_div = a.uid_dvs
            LEFT OUTER JOIN `$safeDb`.`departement` c ON c.uid = b.uid_dpt
            LEFT OUTER JOIN `$safeDb`.`jobtitle` d ON d.uid = a.uid_job
            WHERE IFNULL(a.tgl_keluar, '') = ''
              AND a.status_harian NOT IN ('Sub Kontrak', 'Bule')
            ORDER BY a.tipe, IF(a.anggota_ksp = 1, 0, 1), c.dept, b.dvs, d.jobs, a.nama
        """.trimIndent()

        try {
            openConnection(host, port, safeDb, dbUser, dbPassword).use { conn ->
                conn.prepareStatement(sql).use { stmt ->
                    stmt.executeQuery().use { rs ->
                        val items = mutableListOf<MySqlKaryawanItem>()
                        var orderIdx = 0
                        while (rs.next()) {
                            val uid = rs.getString("uid")?.trim().orEmpty()
                            val nik = rs.getString("nomer")?.trim().orEmpty()
                            val nama = rs.getString("nama")?.trim().orEmpty()
                            val dept = rs.getString("dept")?.trim().orEmpty()
                            val dvs = rs.getString("dvs")?.trim().orEmpty()
                            val jobs = rs.getString("jobs")?.trim().orEmpty()
                            val tipe = rs.getString("tipe")?.trim().orEmpty()
                            val statusHarian = rs.getString("status_harian")?.trim().orEmpty()
                            val anggota = rs.getString("Anggota")?.trim().orEmpty().ifBlank { "Tidak" }

                            items.add(
                                MySqlKaryawanItem(
                                    uid = uid.ifBlank { nik },
                                    nik = nik,
                                    nama = nama,
                                    departemen = dept,
                                    divisi = dvs,
                                    jabatan = jobs,
                                    tipe = tipe,
                                    statusHarian = statusHarian,
                                    anggotaKsp = anggota,
                                    sortOrder = orderIdx++
                                )
                            )
                        }
                        Result.success(items)
                    }
                }
            }
        } catch (e: Exception) {
            val rawMsg = e.message ?: "Kesalahan SQL"
            val friendly = when {
                rawMsg.contains("doesn't exist", ignoreCase = true) ->
                    "Tabel karyawan/relasi di $safeDb belum tersedia."
                rawMsg.contains("Access denied", ignoreCase = true) ->
                    "Akses MySQL ditolak saat memuat data karyawan."
                rawMsg.contains("Communications link failure", ignoreCase = true) ->
                    "Koneksi MySQL terputus saat memuat data karyawan."
                else -> "Gagal memuat data karyawan: $rawMsg"
            }
            Result.failure(IllegalStateException(friendly, e))
        }
    }

    suspend fun fetchKaryawanFoto(
        host: String,
        port: Int,
        database: String,
        dbUser: String,
        dbPassword: String,
        uid: String
    ): Result<MySqlKaryawanFoto> = withContext(Dispatchers.IO) {
        if (dbUser.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("User Database MySQL belum diisi.")
            )
        }
        val cleanUid = uid.trim()
        if (cleanUid.isEmpty()) {
            return@withContext Result.success(MySqlKaryawanFoto(null, ""))
        }
        val safeDb = database.trim().takeIf { it.matches(Regex("^[a-zA-Z0-9_]+$")) } ?: "bddhrd"
        val sql = "SELECT a.foto FROM `$safeDb`.`karyawan` a WHERE a.uid = ? LIMIT 1"
        try {
            openConnection(host, port, safeDb, dbUser, dbPassword).use { conn ->
                conn.prepareStatement(sql).use { stmt ->
                    stmt.setString(1, cleanUid)
                    stmt.executeQuery().use { rs ->
                        if (!rs.next()) {
                            return@withContext Result.success(MySqlKaryawanFoto(null, ""))
                        }
                        val (bytes, text) = readImageColumn(rs, rs.metaData, 1)
                        Result.success(MySqlKaryawanFoto(bytes, text))
                    }
                }
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Gagal memuat foto: ${e.message ?: "Kesalahan SQL"}", e))
        }
    }

    suspend fun fetchUserDashboardSummary(
        host: String,
        port: Int,
        database: String,
        dbUser: String,
        dbPassword: String,
        uidKry: String
    ): Result<MySqlUserDashboardSummary> = withContext(Dispatchers.IO) {
        if (dbUser.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("User Database MySQL belum diisi di Koneksi Server.")
            )
        }
        val cleanUid = uidKry.trim()
        if (cleanUid.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("User ID login kosong.")
            )
        }
        val safeDb = database.trim().takeIf { it.matches(Regex("^[a-zA-Z0-9_]+$")) } ?: "bddhrd"
        val sql = """
            SELECT a.*
            FROM (
                SELECT a.uid_kry, CONVERT(0, UNSIGNED) AS paket, CONVERT('Simpanan', CHAR(20)) AS tipe, IFNULL(SUM(a.nilai), 0) AS Nilai
                FROM `$safeDb`.`simpanan` a WHERE a.uid_kry = ?
                UNION ALL
                SELECT a.uid_kry, CONVERT(1, UNSIGNED) AS paket, CONVERT('Ambil', CHAR(20)) AS tipe, IFNULL(SUM(a.nilai_ambil), 0) AS TotAmbil
                FROM `$safeDb`.`ambil_simpanan` a WHERE a.uid_kry = ?
                UNION ALL
                SELECT a.uid_kry, CONVERT(2, UNSIGNED) AS paket, CONVERT('Pinjam', CHAR(20)) AS tipe, IFNULL(SUM(IFNULL(a.nilai_pinjaman, 0)), 0) AS TotPinjaman
                FROM `$safeDb`.`pinjaman` a WHERE a.uid_kry = ?
                UNION ALL
                SELECT a.uid_kry, CONVERT(3, UNSIGNED) AS paket, CONVERT('Bayar', CHAR(20)) AS tipe, IFNULL(SUM(IFNULL(a.total_setoran, 0)), 0) AS TotBayar
                FROM `$safeDb`.`pinjaman` a WHERE a.uid_kry = ?
                UNION ALL
                SELECT a.uid_kry, CONVERT(4, UNSIGNED) AS paket, CONVERT('Sisa', CHAR(20)) AS tipe, IFNULL(SUM(IFNULL(a.nilai_pinjaman, 0)), 0) - IFNULL(SUM(IFNULL(a.total_setoran, 0)), 0) AS SisaBayar
                FROM `$safeDb`.`pinjaman` a WHERE a.uid_kry = ?
            ) a
        """.trimIndent()

        try {
            openConnection(host, port, safeDb, dbUser, dbPassword).use { conn ->
                conn.prepareStatement(sql).use { stmt ->
                    for (idx in 1..5) {
                        stmt.setString(idx, cleanUid)
                    }
                    stmt.executeQuery().use { rs ->
                        var simpanan = 0L
                        var ambil = 0L
                        var pinjam = 0L
                        var bayar = 0L
                        var sisa = 0L

                        while (rs.next()) {
                            val paket = (rs.getObject(2) as? Number)?.toInt()
                                ?: rs.getString(2)?.trim()?.toIntOrNull()
                                ?: -1
                            val rawValue = rs.getObject(4)
                            val amount = when (rawValue) {
                                null -> 0L
                                is Number -> rawValue.toDouble().toLong()
                                else -> rawValue.toString().trim().toDoubleOrNull()?.toLong() ?: 0L
                            }
                            when (paket) {
                                0 -> simpanan = amount
                                1 -> ambil = amount
                                2 -> pinjam = amount
                                3 -> bayar = amount
                                4 -> sisa = amount
                            }
                        }
                        Result.success(
                            MySqlUserDashboardSummary(
                                uidKry = cleanUid,
                                simpanan = simpanan,
                                ambil = ambil,
                                pinjam = pinjam,
                                bayar = bayar,
                                sisa = sisa
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            val rawMsg = e.message ?: "Kesalahan SQL"
            val friendly = when {
                rawMsg.contains("doesn't exist", ignoreCase = true) ->
                    "Tabel simpanan/pinjaman di $safeDb belum tersedia."
                rawMsg.contains("Access denied", ignoreCase = true) ->
                    "Akses MySQL ditolak saat memuat ringkasan dashboard."
                rawMsg.contains("Communications link failure", ignoreCase = true) ->
                    "Koneksi MySQL terputus saat memuat ringkasan dashboard."
                else -> "Gagal memuat ringkasan dashboard: $rawMsg"
            }
            Result.failure(IllegalStateException(friendly, e))
        }
    }

    suspend fun fetchUserSimpananDetails(
        host: String,
        port: Int,
        database: String,
        dbUser: String,
        dbPassword: String,
        uidKry: String
    ): Result<MySqlSimpananBundle> = withContext(Dispatchers.IO) {
        if (dbUser.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("User Database MySQL belum diisi di Koneksi Server.")
            )
        }
        val cleanUid = uidKry.trim()
        if (cleanUid.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("User ID login kosong.")
            )
        }
        val safeDb = database.trim().takeIf { it.matches(Regex("^[a-zA-Z0-9_]+$")) } ?: "bddhrd"
        val sql = """
            SELECT a.uid, a.uid_kry, a.wk, a.tanggal, c.bulan, a.tipe_simpanan,
                   a.uid_sembako, IFNULL(a.nilai_simpanan, 0) AS nilai_simpanan, a.ksp AS Periode,
                   CASE a.tipe_simpanan
                       WHEN 0 THEN 'POKOK'
                       WHEN 1 THEN 'WAJIB'
                       WHEN 2 THEN 'SHR'
                       WHEN 3 THEN 'SUKARELA'
                       WHEN 4 THEN 'SEMBAKO'
                       ELSE 'LAINNYA'
                   END AS tipe
            FROM `$safeDb`.`simpanan` a
            LEFT OUTER JOIN `$safeDb`.`tanggal` c ON c.tgl = a.tanggal
            WHERE a.uid_kry = ?
              AND (a.nilai_simpanan > 0 OR a.tipe_simpanan = 4)
            ORDER BY a.tipe_simpanan, a.tanggal
        """.trimIndent()

        val displayDateFmt = SimpleDateFormat("dd MMM yy", Locale.forLanguageTag("id-ID"))
        val parsePatterns = listOf(
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US),
            SimpleDateFormat("yyyy-MM-dd", Locale.US),
            SimpleDateFormat("dd-MM-yyyy", Locale.US),
            SimpleDateFormat("dd/MM/yyyy", Locale.US)
        )

        fun toEndOfDayMillis(rawDate: Any?): Pair<String, Long> {
            val date = when (rawDate) {
                is java.util.Date -> rawDate
                null -> return "" to 0L
                else -> {
                    val txt = rawDate.toString().trim().removeSuffix(".0")
                    parsePatterns.firstNotNullOfOrNull { fmt ->
                        runCatching { fmt.parse(txt) }.getOrNull()
                    } ?: return txt to 0L
                }
            }
            val cal = java.util.Calendar.getInstance().apply {
                time = date
                set(java.util.Calendar.HOUR_OF_DAY, 23)
                set(java.util.Calendar.MINUTE, 59)
                set(java.util.Calendar.SECOND, 59)
                set(java.util.Calendar.MILLISECOND, 999)
            }
            return displayDateFmt.format(date) to cal.timeInMillis
        }

        try {
            openConnection(host, port, safeDb, dbUser, dbPassword).use { conn ->
                val periodes = runCatching {
                    val list = mutableListOf<MySqlPeriodeKspItem>()
                    conn.prepareStatement(
                        "SELECT wk, selesai FROM `$safeDb`.`periode_ksp` ORDER BY wk DESC"
                    ).use { ps ->
                        ps.executeQuery().use { rs ->
                            while (rs.next()) {
                                val wk = rs.getString(1)?.trim().orEmpty()
                                if (wk.isNotEmpty()) {
                                    val (selesaiText, selesaiSort) = toEndOfDayMillis(rs.getObject(2))
                                    list.add(
                                        MySqlPeriodeKspItem(
                                            wk = wk,
                                            selesai = selesaiText,
                                            selesaiSort = selesaiSort
                                        )
                                    )
                                }
                            }
                        }
                    }
                    list
                }.getOrDefault(emptyList())

                val activePeriode = periodes.firstOrNull()?.wk ?: "2026"

                conn.prepareStatement(sql).use { stmt ->
                    stmt.setString(1, cleanUid)
                    stmt.executeQuery().use { rs ->
                        val items = mutableListOf<MySqlSimpananDetailItem>()
                        var rowIdx = 0
                        while (rs.next()) {
                            rowIdx++
                            val uid = rs.getString(1)?.trim().orEmpty().ifBlank { "${cleanUid}_$rowIdx" }
                            val rowUidKry = rs.getString(2)?.trim().orEmpty().ifBlank { cleanUid }
                            val wk = rs.getString(3)?.trim().orEmpty()

                            val rawDateObj = rs.getObject(4)
                            var dateSort = 0L
                            val dateDisplay = when (rawDateObj) {
                                is java.util.Date -> {
                                    dateSort = rawDateObj.time
                                    displayDateFmt.format(rawDateObj)
                                }
                                null -> "-"
                                else -> {
                                    val txt = rawDateObj.toString().trim().removeSuffix(".0")
                                    val parsed = parsePatterns.firstNotNullOfOrNull { fmt ->
                                        runCatching { fmt.parse(txt) }.getOrNull()
                                    }
                                    if (parsed != null) {
                                        dateSort = parsed.time
                                        displayDateFmt.format(parsed)
                                    } else {
                                        txt.ifBlank { "-" }
                                    }
                                }
                            }

                            val bulan = rs.getString(5)?.trim().orEmpty()
                            val tipeSimpanan = (rs.getObject(6) as? Number)?.toInt()
                                ?: rs.getString(6)?.trim()?.toIntOrNull()
                                ?: 0
                            val uidSembako = rs.getString(7)?.trim().orEmpty()
                            val rawNilai = rs.getObject(8)
                            val nilai = when (rawNilai) {
                                null -> 0L
                                is Number -> rawNilai.toDouble().toLong()
                                else -> rawNilai.toString().trim().toDoubleOrNull()?.toLong() ?: 0L
                            }
                            val periode = rs.getString(9)?.trim().orEmpty()
                            val tipe = rs.getString(10)?.trim().orEmpty().ifBlank {
                                when (tipeSimpanan) {
                                    0 -> "POKOK"
                                    1 -> "WAJIB"
                                    2 -> "SHR"
                                    3 -> "SUKARELA"
                                    4 -> "SEMBAKO"
                                    else -> "LAINNYA"
                                }
                            }
                            val inActivePeriode = periode.isBlank() || periode == activePeriode

                            items.add(
                                MySqlSimpananDetailItem(
                                    uid = uid,
                                    uidKry = rowUidKry,
                                    wk = wk,
                                    tanggal = dateDisplay,
                                    tanggalSort = dateSort,
                                    bulan = bulan,
                                    tipeSimpanan = tipeSimpanan,
                                    tipe = tipe,
                                    uidSembako = uidSembako,
                                    nilaiSimpanan = nilai,
                                    periode = periode,
                                    inActivePeriode = inActivePeriode
                                )
                            )
                        }
                        Result.success(MySqlSimpananBundle(periodes = periodes, items = items))
                    }
                }
            }
        } catch (e: Exception) {
            val rawMsg = e.message ?: "Kesalahan SQL"
            val friendly = when {
                rawMsg.contains("doesn't exist", ignoreCase = true) ->
                    "Tabel simpanan/tanggal/periode_ksp di $safeDb belum tersedia."
                rawMsg.contains("Access denied", ignoreCase = true) ->
                    "Akses MySQL ditolak saat memuat detail simpanan."
                rawMsg.contains("Communications link failure", ignoreCase = true) ->
                    "Koneksi MySQL terputus saat memuat detail simpanan."
                else -> "Gagal memuat detail simpanan: $rawMsg"
            }
            Result.failure(IllegalStateException(friendly, e))
        }
    }

    suspend fun fetchUserPinjamanDetails(
        host: String,
        port: Int,
        database: String,
        dbUser: String,
        dbPassword: String,
        uidKry: String
    ): Result<MySqlPinjamanBundle> = withContext(Dispatchers.IO) {
        if (dbUser.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("User Database MySQL belum diisi di Koneksi Server.")
            )
        }
        val cleanUid = uidKry.trim()
        if (cleanUid.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("User ID login kosong.")
            )
        }
        val safeDb = database.trim().takeIf { it.matches(Regex("^[a-zA-Z0-9_]+$")) } ?: "bddhrd"
        val sql = """
            SELECT a.uid, a.uid_kry, a.tanggal, c.bulan, a.paket,
                   IFNULL(a.total_termin, 0) AS termin,
                   IFNULL(a.nilai_pinjaman, 0) AS totalPinjaman,
                   IFNULL(a.total_setoran, 0) AS totalSetoran,
                   b.wk AS Periode,
                   IF(IFNULL(a.nilai_pinjaman, 0) = IFNULL(a.total_setoran, 0), 'Lunas', 'Belum') AS Stt,
                   CASE a.paket
                       WHEN 0 THEN 'UANG'
                       WHEN 1 THEN 'TOKO'
                       WHEN 2 THEN 'SEMBAKO'
                       ELSE 'LAINNYA'
                   END AS tipe
            FROM `$safeDb`.`pinjaman` a
            LEFT OUTER JOIN `$safeDb`.`periode_ksp` b
                ON DATE(a.tanggal) BETWEEN b.mulai AND b.selesai AND b.wk > 0
            LEFT OUTER JOIN `$safeDb`.`tanggal` c ON c.tgl = a.tanggal
            WHERE a.uid_kry = ?
              AND a.nilai_pinjaman > 0
              AND b.wk IS NOT NULL
            ORDER BY a.paket, a.tanggal
        """.trimIndent()

        val displayDateFmt = SimpleDateFormat("dd MMM yy", Locale.forLanguageTag("id-ID"))
        val parsePatterns = listOf(
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US),
            SimpleDateFormat("yyyy-MM-dd", Locale.US),
            SimpleDateFormat("dd-MM-yyyy", Locale.US),
            SimpleDateFormat("dd/MM/yyyy", Locale.US)
        )

        fun toEndOfDayMillis(rawDate: Any?): Pair<String, Long> {
            val date = when (rawDate) {
                is java.util.Date -> rawDate
                null -> return "" to 0L
                else -> {
                    val txt = rawDate.toString().trim().removeSuffix(".0")
                    parsePatterns.firstNotNullOfOrNull { fmt ->
                        runCatching { fmt.parse(txt) }.getOrNull()
                    } ?: return txt to 0L
                }
            }
            val cal = java.util.Calendar.getInstance().apply {
                time = date
                set(java.util.Calendar.HOUR_OF_DAY, 23)
                set(java.util.Calendar.MINUTE, 59)
                set(java.util.Calendar.SECOND, 59)
                set(java.util.Calendar.MILLISECOND, 999)
            }
            return displayDateFmt.format(date) to cal.timeInMillis
        }

        try {
            openConnection(host, port, safeDb, dbUser, dbPassword).use { conn ->
                val periodes = runCatching {
                    val list = mutableListOf<MySqlPeriodeKspItem>()
                    conn.prepareStatement(
                        "SELECT wk, selesai FROM `$safeDb`.`periode_ksp` WHERE wk > 0 ORDER BY wk DESC"
                    ).use { ps ->
                        ps.executeQuery().use { rs ->
                            while (rs.next()) {
                                val wk = rs.getString(1)?.trim().orEmpty()
                                if (wk.isNotEmpty()) {
                                    val (selesaiText, selesaiSort) = toEndOfDayMillis(rs.getObject(2))
                                    list.add(
                                        MySqlPeriodeKspItem(
                                            wk = wk,
                                            selesai = selesaiText,
                                            selesaiSort = selesaiSort
                                        )
                                    )
                                }
                            }
                        }
                    }
                    list
                }.getOrDefault(emptyList())

                val activePeriode = periodes.firstOrNull()?.wk ?: ""

                conn.prepareStatement(sql).use { stmt ->
                    stmt.setString(1, cleanUid)
                    stmt.executeQuery().use { rs ->
                        val items = mutableListOf<MySqlPinjamanDetailItem>()
                        var rowIdx = 0
                        while (rs.next()) {
                            rowIdx++
                            val uid = rs.getString(1)?.trim().orEmpty().ifBlank { "${cleanUid}_p_$rowIdx" }
                            val rowUidKry = rs.getString(2)?.trim().orEmpty().ifBlank { cleanUid }

                            val rawDateObj = rs.getObject(3)
                            var dateSort = 0L
                            val dateDisplay = when (rawDateObj) {
                                is java.util.Date -> {
                                    dateSort = rawDateObj.time
                                    displayDateFmt.format(rawDateObj)
                                }
                                null -> "-"
                                else -> {
                                    val txt = rawDateObj.toString().trim().removeSuffix(".0")
                                    val parsed = parsePatterns.firstNotNullOfOrNull { fmt ->
                                        runCatching { fmt.parse(txt) }.getOrNull()
                                    }
                                    if (parsed != null) {
                                        dateSort = parsed.time
                                        displayDateFmt.format(parsed)
                                    } else {
                                        txt.ifBlank { "-" }
                                    }
                                }
                            }

                            val bulan = rs.getString(4)?.trim().orEmpty()
                            val paket = (rs.getObject(5) as? Number)?.toInt()
                                ?: rs.getString(5)?.trim()?.toIntOrNull()
                                ?: 0
                            val termin = (rs.getObject(6) as? Number)?.toInt()
                                ?: rs.getString(6)?.trim()?.toIntOrNull()
                                ?: 0
                            val rawPinjaman = rs.getObject(7)
                            val totalPinjaman = when (rawPinjaman) {
                                null -> 0L
                                is Number -> rawPinjaman.toDouble().toLong()
                                else -> rawPinjaman.toString().trim().toDoubleOrNull()?.toLong() ?: 0L
                            }
                            val rawSetoran = rs.getObject(8)
                            val totalSetoran = when (rawSetoran) {
                                null -> 0L
                                is Number -> rawSetoran.toDouble().toLong()
                                else -> rawSetoran.toString().trim().toDoubleOrNull()?.toLong() ?: 0L
                            }
                            val rawPeriode = rs.getObject(9)
                            val rowPeriode = when (rawPeriode) {
                                null -> ""
                                is Number -> rawPeriode.toInt().toString()
                                else -> rawPeriode.toString().trim().removeSuffix(".0")
                            }
                            val status = rs.getString(10)?.trim().orEmpty().ifBlank {
                                if (totalPinjaman == totalSetoran) "Lunas" else "Belum"
                            }
                            val tipe = rs.getString(11)?.trim().orEmpty().ifBlank {
                                when (paket) {
                                    0 -> "UANG"
                                    1 -> "TOKO"
                                    2 -> "SEMBAKO"
                                    else -> "LAINNYA"
                                }
                            }

                            items.add(
                                MySqlPinjamanDetailItem(
                                    uid = uid,
                                    uidKry = rowUidKry,
                                    tanggal = dateDisplay,
                                    tanggalSort = dateSort,
                                    bulan = bulan,
                                    paket = paket,
                                    tipe = tipe,
                                    termin = termin,
                                    totalPinjaman = totalPinjaman,
                                    totalSetoran = totalSetoran,
                                    status = status,
                                    periode = rowPeriode.ifBlank { activePeriode }
                                )
                            )
                        }
                        Result.success(MySqlPinjamanBundle(periodes = periodes, items = items))
                    }
                }
            }
        } catch (e: Exception) {
            val rawMsg = e.message ?: "Kesalahan SQL"
            val friendly = when {
                rawMsg.contains("doesn't exist", ignoreCase = true) ->
                    "Tabel pinjaman/tanggal/periode_ksp di $safeDb belum tersedia."
                rawMsg.contains("Access denied", ignoreCase = true) ->
                    "Akses MySQL ditolak saat memuat detail pinjaman."
                rawMsg.contains("Communications link failure", ignoreCase = true) ->
                    "Koneksi MySQL terputus saat memuat detail pinjaman."
                else -> "Gagal memuat detail pinjaman: $rawMsg"
            }
            Result.failure(IllegalStateException(friendly, e))
        }
    }

    suspend fun fetchUserAngsuranDetails(
        host: String,
        port: Int,
        database: String,
        dbUser: String,
        dbPassword: String,
        uidKry: String
    ): Result<MySqlAngsuranBundle> = withContext(Dispatchers.IO) {
        if (dbUser.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("User Database MySQL belum diisi di Koneksi Server.")
            )
        }
        val cleanUid = uidKry.trim()
        if (cleanUid.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("User ID login kosong.")
            )
        }
        val safeDb = database.trim().takeIf { it.matches(Regex("^[a-zA-Z0-9_]+$")) } ?: "bddhrd"
        val sql = """
            SELECT a.uid, a.uid_kry, a.uid_pinjaman,
                   IFNULL(d.nilai_pinjaman, 0) AS nilai_pinjaman,
                   IFNULL(d.total_setoran, 0) AS total_setoran,
                   a.tgl, a.wik, c.bulan, a.paket,
                   IFNULL(a.setoran, 0) AS setoran,
                   a.ksp AS Periode,
                   b.wk AS PeriodeWk,
                   CASE a.paket
                       WHEN 0 THEN 'UANG'
                       WHEN 1 THEN 'TOKO'
                       WHEN 2 THEN 'SEMBAKO'
                       ELSE 'LAINNYA'
                   END AS tipe
            FROM `$safeDb`.`angsuran` a
            LEFT OUTER JOIN `$safeDb`.`periode_ksp` b
                ON DATE(a.tgl) BETWEEN b.mulai AND b.selesai AND b.wk > 0
            LEFT OUTER JOIN `$safeDb`.`tanggal` c ON c.tgl = a.tgl
            LEFT OUTER JOIN `$safeDb`.`pinjaman` d ON d.uid = a.uid_pinjaman
            WHERE a.uid_kry = ?
              AND a.setoran > 0
              AND b.wk IS NOT NULL
            ORDER BY a.paket, d.uid, a.tgl
        """.trimIndent()

        val displayDateFmt = SimpleDateFormat("dd MMM yy", Locale.forLanguageTag("id-ID"))
        val parsePatterns = listOf(
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US),
            SimpleDateFormat("yyyy-MM-dd", Locale.US),
            SimpleDateFormat("dd-MM-yyyy", Locale.US),
            SimpleDateFormat("dd/MM/yyyy", Locale.US)
        )

        fun toEndOfDayMillis(rawDate: Any?): Pair<String, Long> {
            val date = when (rawDate) {
                is java.util.Date -> rawDate
                null -> return "" to 0L
                else -> {
                    val txt = rawDate.toString().trim().removeSuffix(".0")
                    parsePatterns.firstNotNullOfOrNull { fmt ->
                        runCatching { fmt.parse(txt) }.getOrNull()
                    } ?: return txt to 0L
                }
            }
            val cal = java.util.Calendar.getInstance().apply {
                time = date
                set(java.util.Calendar.HOUR_OF_DAY, 23)
                set(java.util.Calendar.MINUTE, 59)
                set(java.util.Calendar.SECOND, 59)
                set(java.util.Calendar.MILLISECOND, 999)
            }
            return displayDateFmt.format(date) to cal.timeInMillis
        }

        try {
            openConnection(host, port, safeDb, dbUser, dbPassword).use { conn ->
                val periodes = runCatching {
                    val list = mutableListOf<MySqlPeriodeKspItem>()
                    conn.prepareStatement(
                        "SELECT wk, selesai FROM `$safeDb`.`periode_ksp` WHERE wk > 0 ORDER BY wk DESC"
                    ).use { ps ->
                        ps.executeQuery().use { rs ->
                            while (rs.next()) {
                                val wk = rs.getString(1)?.trim().orEmpty()
                                if (wk.isNotEmpty()) {
                                    val (selesaiText, selesaiSort) = toEndOfDayMillis(rs.getObject(2))
                                    list.add(
                                        MySqlPeriodeKspItem(
                                            wk = wk,
                                            selesai = selesaiText,
                                            selesaiSort = selesaiSort
                                        )
                                    )
                                }
                            }
                        }
                    }
                    list
                }.getOrDefault(emptyList())

                val activePeriode = periodes.firstOrNull()?.wk ?: ""

                conn.prepareStatement(sql).use { stmt ->
                    stmt.setString(1, cleanUid)
                    stmt.executeQuery().use { rs ->
                        val items = mutableListOf<MySqlAngsuranDetailItem>()
                        var rowIdx = 0
                        while (rs.next()) {
                            rowIdx++
                            val uid = rs.getString(1)?.trim().orEmpty().ifBlank { "${cleanUid}_a_$rowIdx" }
                            val rowUidKry = rs.getString(2)?.trim().orEmpty().ifBlank { cleanUid }
                            val uidPinjaman = rs.getString(3)?.trim().orEmpty().ifBlank { "-" }

                            val rawNilaiPinjaman = rs.getObject(4)
                            val nilaiPinjaman = when (rawNilaiPinjaman) {
                                null -> 0L
                                is Number -> rawNilaiPinjaman.toDouble().toLong()
                                else -> rawNilaiPinjaman.toString().trim().toDoubleOrNull()?.toLong() ?: 0L
                            }
                            val rawTotalSetoran = rs.getObject(5)
                            val totalSetoran = when (rawTotalSetoran) {
                                null -> 0L
                                is Number -> rawTotalSetoran.toDouble().toLong()
                                else -> rawTotalSetoran.toString().trim().toDoubleOrNull()?.toLong() ?: 0L
                            }

                            val rawDateObj = rs.getObject(6)
                            var dateSort = 0L
                            val dateDisplay = when (rawDateObj) {
                                is java.util.Date -> {
                                    dateSort = rawDateObj.time
                                    displayDateFmt.format(rawDateObj)
                                }
                                null -> "-"
                                else -> {
                                    val txt = rawDateObj.toString().trim().removeSuffix(".0")
                                    val parsed = parsePatterns.firstNotNullOfOrNull { fmt ->
                                        runCatching { fmt.parse(txt) }.getOrNull()
                                    }
                                    if (parsed != null) {
                                        dateSort = parsed.time
                                        displayDateFmt.format(parsed)
                                    } else {
                                        txt.ifBlank { "-" }
                                    }
                                }
                            }

                            val wk = rs.getString(7)?.trim().orEmpty()
                            val bulan = rs.getString(8)?.trim().orEmpty()
                            val paket = (rs.getObject(9) as? Number)?.toInt()
                                ?: rs.getString(9)?.trim()?.toIntOrNull()
                                ?: 0
                            val rawSetoran = rs.getObject(10)
                            val setoran = when (rawSetoran) {
                                null -> 0L
                                is Number -> rawSetoran.toDouble().toLong()
                                else -> rawSetoran.toString().trim().toDoubleOrNull()?.toLong() ?: 0L
                            }
                            val rawPeriode = rs.getObject(11)
                            val rowPeriode = when (rawPeriode) {
                                null -> ""
                                is Number -> rawPeriode.toInt().toString()
                                else -> rawPeriode.toString().trim().removeSuffix(".0")
                            }
                            val rawPeriodeWk = rs.getObject(12)
                            val rowPeriodeWk = when (rawPeriodeWk) {
                                null -> ""
                                is Number -> rawPeriodeWk.toInt().toString()
                                else -> rawPeriodeWk.toString().trim().removeSuffix(".0")
                            }
                            val tipe = rs.getString(13)?.trim().orEmpty().ifBlank {
                                when (paket) {
                                    0 -> "UANG"
                                    1 -> "TOKO"
                                    2 -> "SEMBAKO"
                                    else -> "LAINNYA"
                                }
                            }

                            items.add(
                                MySqlAngsuranDetailItem(
                                    uid = uid,
                                    uidKry = rowUidKry,
                                    uidPinjaman = uidPinjaman,
                                    nilaiPinjaman = nilaiPinjaman,
                                    totalSetoranPinjaman = totalSetoran,
                                    tanggal = dateDisplay,
                                    tanggalSort = dateSort,
                                    wk = wk,
                                    bulan = bulan,
                                    paket = paket,
                                    tipe = tipe,
                                    setoran = setoran,
                                    periode = rowPeriode.ifBlank { activePeriode },
                                    periodeWk = rowPeriodeWk
                                )
                            )
                        }
                        Result.success(MySqlAngsuranBundle(periodes = periodes, items = items))
                    }
                }
            }
        } catch (e: Exception) {
            val rawMsg = e.message ?: "Kesalahan SQL"
            val friendly = when {
                rawMsg.contains("doesn't exist", ignoreCase = true) ->
                    "Tabel angsuran/pinjaman/tanggal/periode_ksp di $safeDb belum tersedia."
                rawMsg.contains("Access denied", ignoreCase = true) ->
                    "Akses MySQL ditolak saat memuat detail angsuran."
                rawMsg.contains("Communications link failure", ignoreCase = true) ->
                    "Koneksi MySQL terputus saat memuat detail angsuran."
                else -> "Gagal memuat detail angsuran: $rawMsg"
            }
            Result.failure(IllegalStateException(friendly, e))
        }
    }

    suspend fun fetchUserPengambilanDetails(
        host: String,
        port: Int,
        database: String,
        dbUser: String,
        dbPassword: String,
        uidKry: String
    ): Result<MySqlPengambilanBundle> = withContext(Dispatchers.IO) {
        if (dbUser.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("User Database MySQL belum diisi di Koneksi Server.")
            )
        }
        val cleanUid = uidKry.trim()
        if (cleanUid.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("User ID login kosong.")
            )
        }
        val safeDb = database.trim().takeIf { it.matches(Regex("^[a-zA-Z0-9_]+$")) } ?: "bddhrd"
        val sql = """
            SELECT a.uid, a.uid_kry, a.tgl, c.bulan, a.uid_simpanan, a.tipe_simpanan,
                   IFNULL(a.nilai_ambil, 0) AS total,
                   b.wk AS Periode,
                   CASE a.tipe_simpanan
                       WHEN 0 THEN 'POKOK'
                       WHEN 1 THEN 'WAJIB'
                       WHEN 2 THEN 'SHR'
                       WHEN 3 THEN 'SUKARELA'
                       WHEN 4 THEN 'SEMBAKO'
                       ELSE 'LAINNYA'
                   END AS tipe
            FROM `$safeDb`.`ambil_simpanan` a
            LEFT OUTER JOIN `$safeDb`.`periode_ksp` b
                ON DATE(a.tgl) BETWEEN b.mulai AND b.selesai AND b.wk > 0
            LEFT OUTER JOIN `$safeDb`.`tanggal` c ON c.tgl = a.tgl
            WHERE a.uid_kry = ?
              AND a.nilai_ambil > 0
              AND b.wk IS NOT NULL
            ORDER BY a.tipe_simpanan, a.tgl
        """.trimIndent()

        val displayDateFmt = SimpleDateFormat("dd MMM yy", Locale.forLanguageTag("id-ID"))
        val parsePatterns = listOf(
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US),
            SimpleDateFormat("yyyy-MM-dd", Locale.US),
            SimpleDateFormat("dd-MM-yyyy", Locale.US),
            SimpleDateFormat("dd/MM/yyyy", Locale.US)
        )

        fun toEndOfDayMillis(rawDate: Any?): Pair<String, Long> {
            val date = when (rawDate) {
                is java.util.Date -> rawDate
                null -> return "" to 0L
                else -> {
                    val txt = rawDate.toString().trim().removeSuffix(".0")
                    parsePatterns.firstNotNullOfOrNull { fmt ->
                        runCatching { fmt.parse(txt) }.getOrNull()
                    } ?: return txt to 0L
                }
            }
            val cal = java.util.Calendar.getInstance().apply {
                time = date
                set(java.util.Calendar.HOUR_OF_DAY, 23)
                set(java.util.Calendar.MINUTE, 59)
                set(java.util.Calendar.SECOND, 59)
                set(java.util.Calendar.MILLISECOND, 999)
            }
            return displayDateFmt.format(date) to cal.timeInMillis
        }

        try {
            openConnection(host, port, safeDb, dbUser, dbPassword).use { conn ->
                val periodes = runCatching {
                    val list = mutableListOf<MySqlPeriodeKspItem>()
                    conn.prepareStatement(
                        "SELECT wk, selesai FROM `$safeDb`.`periode_ksp` WHERE wk > 0 ORDER BY wk DESC"
                    ).use { ps ->
                        ps.executeQuery().use { rs ->
                            while (rs.next()) {
                                val wk = rs.getString(1)?.trim().orEmpty()
                                if (wk.isNotEmpty()) {
                                    val (selesaiText, selesaiSort) = toEndOfDayMillis(rs.getObject(2))
                                    list.add(
                                        MySqlPeriodeKspItem(
                                            wk = wk,
                                            selesai = selesaiText,
                                            selesaiSort = selesaiSort
                                        )
                                    )
                                }
                            }
                        }
                    }
                    list
                }.getOrDefault(emptyList())

                val activePeriode = periodes.firstOrNull()?.wk ?: ""

                conn.prepareStatement(sql).use { stmt ->
                    stmt.setString(1, cleanUid)
                    stmt.executeQuery().use { rs ->
                        val items = mutableListOf<MySqlPengambilanDetailItem>()
                        var rowIdx = 0
                        while (rs.next()) {
                            rowIdx++
                            val uid = rs.getString(1)?.trim().orEmpty().ifBlank { "${cleanUid}_t_$rowIdx" }
                            val rowUidKry = rs.getString(2)?.trim().orEmpty().ifBlank { cleanUid }

                            val rawDateObj = rs.getObject(3)
                            var dateSort = 0L
                            val dateDisplay = when (rawDateObj) {
                                is java.util.Date -> {
                                    dateSort = rawDateObj.time
                                    displayDateFmt.format(rawDateObj)
                                }
                                null -> "-"
                                else -> {
                                    val txt = rawDateObj.toString().trim().removeSuffix(".0")
                                    val parsed = parsePatterns.firstNotNullOfOrNull { fmt ->
                                        runCatching { fmt.parse(txt) }.getOrNull()
                                    }
                                    if (parsed != null) {
                                        dateSort = parsed.time
                                        displayDateFmt.format(parsed)
                                    } else {
                                        txt.ifBlank { "-" }
                                    }
                                }
                            }

                            val bulan = rs.getString(4)?.trim().orEmpty()
                            val uidSimpanan = rs.getString(5)?.trim().orEmpty()
                            val tipeSimpanan = (rs.getObject(6) as? Number)?.toInt()
                                ?: rs.getString(6)?.trim()?.toIntOrNull()
                                ?: 0
                            val rawNilai = rs.getObject(7)
                            val nilaiAmbil = when (rawNilai) {
                                null -> 0L
                                is Number -> rawNilai.toDouble().toLong()
                                else -> rawNilai.toString().trim().toDoubleOrNull()?.toLong() ?: 0L
                            }
                            val rawPeriode = rs.getObject(8)
                            val rowPeriode = when (rawPeriode) {
                                null -> ""
                                is Number -> rawPeriode.toInt().toString()
                                else -> rawPeriode.toString().trim().removeSuffix(".0")
                            }
                            val tipe = rs.getString(9)?.trim().orEmpty().ifBlank {
                                when (tipeSimpanan) {
                                    0 -> "POKOK"
                                    1 -> "WAJIB"
                                    2 -> "SHR"
                                    3 -> "SUKARELA"
                                    4 -> "SEMBAKO"
                                    else -> "LAINNYA"
                                }
                            }

                            items.add(
                                MySqlPengambilanDetailItem(
                                    uid = uid,
                                    uidKry = rowUidKry,
                                    tanggal = dateDisplay,
                                    tanggalSort = dateSort,
                                    bulan = bulan,
                                    uidSimpanan = uidSimpanan,
                                    tipeSimpanan = tipeSimpanan,
                                    tipe = tipe,
                                    nilaiAmbil = nilaiAmbil,
                                    periode = rowPeriode
                                )
                            )
                        }
                        Result.success(MySqlPengambilanBundle(periodes = periodes, items = items))
                    }
                }
            }
        } catch (e: Exception) {
            val rawMsg = e.message ?: "Kesalahan SQL"
            val friendly = when {
                rawMsg.contains("doesn't exist", ignoreCase = true) ->
                    "Tabel ambil_simpanan/periode_ksp/tanggal di $safeDb belum tersedia."
                rawMsg.contains("Access denied", ignoreCase = true) ->
                    "Akses MySQL ditolak saat memuat detail pengambilan."
                rawMsg.contains("Communications link failure", ignoreCase = true) ->
                    "Koneksi MySQL terputus saat memuat detail pengambilan."
                else -> "Gagal memuat detail pengambilan: $rawMsg"
            }
            Result.failure(IllegalStateException(friendly, e))
        }
    }

    private fun passwordExpr(useMysql8Hash: Boolean): String {
        return if (useMysql8Hash) {
            "concat('*', upper(sha1(unhex(sha1(?)))))"
        } else {
            "password(?)"
        }
    }

    private fun isPasswordFuncUnsupported(sqlEx: Exception, isLocalServer: Boolean): Boolean {
        val errText = sqlEx.message.orEmpty()
        return !isLocalServer && (
            errText.contains("password", ignoreCase = true) &&
                (errText.contains("syntax", ignoreCase = true) ||
                    errText.contains("does not exist", ignoreCase = true) ||
                    errText.contains("FUNCTION", ignoreCase = true))
            )
    }

    suspend fun fetchUserProfile(
        host: String,
        port: Int,
        database: String,
        dbUser: String,
        dbPassword: String,
        loginTable: String,
        userId: String
    ): Result<MySqlUserProfile> = withContext(Dispatchers.IO) {
        if (dbUser.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("User Database MySQL belum diisi di Koneksi Server.")
            )
        }
        val cleanUid = userId.trim()
        if (cleanUid.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("User ID login kosong.")
            )
        }
        val safeTable = try {
            formatSqlIdentifier(loginTable)
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        }
        val safeDb = database.trim().takeIf { it.matches(Regex("^[a-zA-Z0-9_]+$")) } ?: "bddhrd"
        val sql = """
            SELECT a.user_id, a.user_name, b.nomer AS NIK, b.nama,
                   d.dept AS departement, c.dvs AS divisi, e.jobs AS Jabatan,
                   IF(b.anggota_ksp = 1, 'YA', 'TIDAK') AS Anggota
            FROM $safeTable a
            LEFT OUTER JOIN `$safeDb`.`karyawan` b ON b.uid = a.user_id
            LEFT OUTER JOIN `$safeDb`.`divisi` c ON c.uid_div = b.uid_dvs
            LEFT OUTER JOIN `$safeDb`.`departement` d ON d.uid = c.uid_dpt
            LEFT OUTER JOIN `$safeDb`.`jobtitle` e ON e.uid = b.uid_job
            WHERE a.user_id = ?
            LIMIT 1
        """.trimIndent()

        try {
            openConnection(host, port, "login_app", dbUser, dbPassword).use { conn ->
                conn.prepareStatement(sql).use { stmt ->
                    stmt.setString(1, cleanUid)
                    stmt.executeQuery().use { rs ->
                        if (!rs.next()) {
                            return@withContext Result.failure(
                                IllegalStateException("Data akun tidak ditemukan di server.")
                            )
                        }
                        Result.success(
                            MySqlUserProfile(
                                userId = rs.getString("user_id")?.trim().orEmpty().ifBlank { cleanUid },
                                userName = rs.getString("user_name")?.trim().orEmpty(),
                                nik = rs.getString("NIK")?.trim().orEmpty(),
                                nama = rs.getString("nama")?.trim().orEmpty(),
                                departement = rs.getString("departement")?.trim().orEmpty(),
                                divisi = rs.getString("divisi")?.trim().orEmpty(),
                                jabatan = rs.getString("Jabatan")?.trim().orEmpty(),
                                anggotaKoperasi = rs.getString("Anggota")?.trim().orEmpty().ifBlank { "TIDAK" }
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            val rawMsg = e.message ?: "Kesalahan SQL"
            val friendly = when {
                rawMsg.contains("doesn't exist", ignoreCase = true) ->
                    "Tabel profil user di server belum tersedia."
                rawMsg.contains("Access denied", ignoreCase = true) ->
                    "Akses MySQL ditolak saat memuat profil user."
                rawMsg.contains("Communications link failure", ignoreCase = true) ->
                    "Koneksi MySQL terputus saat memuat profil user."
                else -> "Gagal memuat informasi user: $rawMsg"
            }
            Result.failure(IllegalStateException(friendly, e))
        }
    }

    suspend fun verifyUserPassword(
        host: String,
        port: Int,
        dbUser: String,
        dbPassword: String,
        loginTable: String,
        isLocalServer: Boolean,
        userId: String,
        currentPassword: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (dbUser.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("User Database MySQL belum diisi di Koneksi Server.")
            )
        }
        val cleanUid = userId.trim()
        if (cleanUid.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("User ID login kosong."))
        }
        val safeTable = try {
            formatSqlIdentifier(loginTable)
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        }

        fun runVerify(conn: Connection, useMysql8Hash: Boolean): Boolean {
            val sql = "SELECT user_id FROM $safeTable WHERE user_id = ? AND passwd = ${passwordExpr(useMysql8Hash)} LIMIT 1"
            return conn.prepareStatement(sql).use { stmt ->
                stmt.setString(1, cleanUid)
                stmt.setString(2, currentPassword)
                stmt.executeQuery().use { rs -> rs.next() }
            }
        }

        try {
            openConnection(host, port, "login_app", dbUser, dbPassword).use { conn ->
                val matched = try {
                    runVerify(conn, useMysql8Hash = isLocalServer)
                } catch (sqlEx: Exception) {
                    if (isPasswordFuncUnsupported(sqlEx, isLocalServer)) {
                        runVerify(conn, useMysql8Hash = true)
                    } else {
                        throw sqlEx
                    }
                }
                if (matched) {
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalArgumentException("Password lama tidak sesuai."))
                }
            }
        } catch (e: Exception) {
            val rawMsg = e.message ?: "Kesalahan SQL"
            val friendly = when {
                rawMsg.contains("Communications link failure", ignoreCase = true) ->
                    "Koneksi MySQL terputus saat memeriksa password lama."
                rawMsg.contains("Access denied", ignoreCase = true) ->
                    "Akses MySQL ditolak saat memeriksa password."
                else -> "Gagal memeriksa password lama: $rawMsg"
            }
            Result.failure(IllegalStateException(friendly, e))
        }
    }

    suspend fun updateUserPassword(
        host: String,
        port: Int,
        dbUser: String,
        dbPassword: String,
        loginTable: String,
        isLocalServer: Boolean,
        userId: String,
        currentPassword: String,
        newPassword: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (dbUser.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("User Database MySQL belum diisi di Koneksi Server.")
            )
        }
        val cleanUid = userId.trim()
        if (cleanUid.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("User ID login kosong."))
        }
        val safeTable = try {
            formatSqlIdentifier(loginTable)
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        }

        fun runUpdate(conn: Connection, useMysql8Hash: Boolean): Int {
            val expr = passwordExpr(useMysql8Hash)
            val sql = "UPDATE $safeTable SET passwd = $expr WHERE user_id = ? AND passwd = $expr"
            return conn.prepareStatement(sql).use { stmt ->
                stmt.setString(1, newPassword)
                stmt.setString(2, cleanUid)
                stmt.setString(3, currentPassword)
                stmt.executeUpdate()
            }
        }

        try {
            openConnection(host, port, "login_app", dbUser, dbPassword).use { conn ->
                val updated = try {
                    runUpdate(conn, useMysql8Hash = isLocalServer)
                } catch (sqlEx: Exception) {
                    if (isPasswordFuncUnsupported(sqlEx, isLocalServer)) {
                        runUpdate(conn, useMysql8Hash = true)
                    } else {
                        throw sqlEx
                    }
                }
                if (updated > 0) {
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalArgumentException("Password lama tidak sesuai atau akun tidak ditemukan."))
                }
            }
        } catch (e: Exception) {
            val rawMsg = e.message ?: "Kesalahan SQL"
            val friendly = when {
                rawMsg.contains("Communications link failure", ignoreCase = true) ->
                    "Koneksi MySQL terputus saat mengganti password."
                rawMsg.contains("Access denied", ignoreCase = true) ->
                    "Akses MySQL ditolak saat memperbarui password."
                else -> "Gagal mengganti password: $rawMsg"
            }
            Result.failure(IllegalStateException(friendly, e))
        }
    }
}

