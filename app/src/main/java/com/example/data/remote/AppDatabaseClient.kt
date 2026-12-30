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
}

