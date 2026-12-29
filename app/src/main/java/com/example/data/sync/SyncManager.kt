package com.example.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.local.AppPreferences
import com.example.data.local.BddhrdDatabase
import com.example.data.local.ConnectionMode
import com.example.data.local.NotificationEntity
import com.example.data.local.ServerProtocol
import com.example.data.local.SyncLogEntity
import com.example.data.local.SyncStatus
import com.example.data.remote.ApiClientFactory
import com.example.data.remote.MySqlDatabaseClient
import com.example.data.remote.PortKnocker
import com.example.data.remote.SyncBatchRequest
import com.example.data.remote.SyncRecordPayload
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class SyncState(
    val isSyncing: Boolean = false,
    val isNetworkAvailable: Boolean = true,
    val lastResultMessage: String = "Siap sinkronisasi",
    val lastSyncTime: Long = 0L
)

class SyncManager(
    private val context: Context,
    private val database: BddhrdDatabase,
    private val preferences: AppPreferences
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var periodicJob: Job? = null

    private val _syncState = MutableStateFlow(SyncState())
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    fun startPeriodicSync() {
        periodicJob?.cancel()
        periodicJob = scope.launch {
            while (isActive) {
                val settings = preferences.getSettings()
                val intervalMs = settings.syncIntervalMinutes.coerceAtLeast(1) * 60_000L
                delay(intervalMs)
                if (settings.autoSyncEnabled && settings.isServerConfigured) {
                    syncNow(isAutomatic = true)
                }
            }
        }
    }

    fun restartScheduler() {
        startPeriodicSync()
    }

    fun isOnline(): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun syncNow(isAutomatic: Boolean = false): Result<String> {
        if (_syncState.value.isSyncing) {
            return Result.success("Sinkronisasi sedang berjalan")
        }

        val settings = preferences.getSettings()
        val networkOk = isOnline()
        val invalidAddress = !settings.isServerConfigured ||
            (settings.serverProtocol == ServerProtocol.HTTP && !ApiClientFactory.isValidBaseUrl(settings.serverBaseUrl))
        if (invalidAddress) {
            val msg = "Alamat server belum diatur. Data tersimpan aman di SQLite ${settings.databaseName}."
            _syncState.value = SyncState(
                isSyncing = false,
                isNetworkAvailable = networkOk,
                lastResultMessage = msg,
                lastSyncTime = settings.lastSyncAt
            )
            if (!isAutomatic) {
                database.syncLogDao().insert(
                    SyncLogEntity(
                        status = "INFO",
                        message = msg
                    )
                )
            }
            return Result.failure(IllegalStateException(msg))
        }

        if (!networkOk) {
            val msg = "Tidak ada koneksi internet. Perubahan masuk antrean lokal."
            _syncState.value = _syncState.value.copy(
                isSyncing = false,
                isNetworkAvailable = false,
                lastResultMessage = msg
            )
            database.syncLogDao().insert(
                SyncLogEntity(
                    status = "GAGAL",
                    message = msg
                )
            )
            return Result.failure(IllegalStateException(msg))
        }

        _syncState.value = _syncState.value.copy(
            isSyncing = true,
            isNetworkAvailable = true,
            lastResultMessage = if (settings.shouldKnockBeforeConnect) {
                "Melakukan knock ke ${settings.activeHost}..."
            } else {
                "Menyinkronkan ke ${settings.databaseName} (${settings.connectionMode.label})..."
            }
        )

        if (settings.shouldKnockBeforeConnect && !settings.isKnockTicketValid) {
            val knockRes = PortKnocker.knock(
                host = settings.activeHost,
                portsRaw = settings.knockPorts,
                protocol = settings.knockProtocol,
                delayMs = settings.knockDelayMs.toLong()
            )
            if (knockRes.isFailure) {
                val errMsg = knockRes.exceptionOrNull()?.message ?: "Port knock gagal."
                database.syncLogDao().insert(SyncLogEntity(status = "GAGAL", message = errMsg))
                _syncState.value = SyncState(
                    isSyncing = false,
                    isNetworkAvailable = networkOk,
                    lastResultMessage = errMsg,
                    lastSyncTime = settings.lastSyncAt
                )
                return Result.failure(IllegalStateException(errMsg))
            }
            preferences.updateLastWanKnock(System.currentTimeMillis())
            _syncState.value = _syncState.value.copy(
                lastResultMessage = "Knock selesai, menyinkronkan ${settings.databaseName}..."
            )
        }

        return try {
            val unsyncedKaryawan = database.karyawanDao().getUnsynced()
            val unsyncedSimpanan = database.simpananDao().getUnsynced()
            val unsyncedPinjaman = database.pinjamanDao().getUnsynced()
            val unsyncedAngsuran = database.angsuranDao().getUnsynced()
            val unsyncedPengambilan = database.pengambilanDao().getUnsynced()

            val totalPending = unsyncedKaryawan.size + unsyncedSimpanan.size +
                unsyncedPinjaman.size + unsyncedAngsuran.size + unsyncedPengambilan.size

            if (settings.serverProtocol == ServerProtocol.MYSQL) {
                val targetPort = settings.activePort.toIntOrNull()
                    ?: if (settings.connectionMode == ConnectionMode.ONLINE) 12321 else 3307
                var mysqlResult = MySqlDatabaseClient.syncPendingRecords(
                    host = settings.activeHost,
                    port = targetPort,
                    database = settings.databaseName,
                    dbUser = settings.dbUser,
                    dbPassword = settings.dbPassword,
                    karyawan = unsyncedKaryawan,
                    simpanan = unsyncedSimpanan,
                    pinjaman = unsyncedPinjaman,
                    angsuran = unsyncedAngsuran,
                    pengambilan = unsyncedPengambilan
                )
                if (mysqlResult.isFailure && settings.shouldKnockBeforeConnect &&
                    MySqlDatabaseClient.isConnectionError(mysqlResult.exceptionOrNull())
                ) {
                    val reknock = PortKnocker.knock(
                        host = settings.activeHost,
                        portsRaw = settings.knockPorts,
                        protocol = settings.knockProtocol,
                        delayMs = settings.knockDelayMs.toLong()
                    )
                    if (reknock.isSuccess) {
                        preferences.updateLastWanKnock(System.currentTimeMillis())
                        mysqlResult = MySqlDatabaseClient.syncPendingRecords(
                            host = settings.activeHost,
                            port = targetPort,
                            database = settings.databaseName,
                            dbUser = settings.dbUser,
                            dbPassword = settings.dbPassword,
                            karyawan = unsyncedKaryawan,
                            simpanan = unsyncedSimpanan,
                            pinjaman = unsyncedPinjaman,
                            angsuran = unsyncedAngsuran,
                            pengambilan = unsyncedPengambilan
                        )
                    }
                }
                val now = System.currentTimeMillis()
                return mysqlResult.fold(
                    onSuccess = { summary ->
                        summary.syncedKaryawanIds.forEach { id ->
                            val remoteId = unsyncedKaryawan.firstOrNull { it.id == id }?.remoteId
                            database.karyawanDao().updateSyncStatus(id, SyncStatus.SYNCED, remoteId, now)
                        }
                        summary.syncedSimpananIds.forEach { id ->
                            val remoteId = unsyncedSimpanan.firstOrNull { it.id == id }?.remoteId
                            database.simpananDao().updateSyncStatus(id, SyncStatus.SYNCED, remoteId, now)
                        }
                        summary.syncedPinjamanIds.forEach { id ->
                            val remoteId = unsyncedPinjaman.firstOrNull { it.id == id }?.remoteId
                            database.pinjamanDao().updateSyncStatus(id, SyncStatus.SYNCED, remoteId, now)
                        }
                        summary.syncedAngsuranIds.forEach { id ->
                            val remoteId = unsyncedAngsuran.firstOrNull { it.id == id }?.remoteId
                            database.angsuranDao().updateSyncStatus(id, SyncStatus.SYNCED, remoteId, now)
                        }
                        summary.syncedPengambilanIds.forEach { id ->
                            val remoteId = unsyncedPengambilan.firstOrNull { it.id == id }?.remoteId
                            database.pengambilanDao().updateSyncStatus(id, SyncStatus.SYNCED, remoteId, now)
                        }
                        val uploaded = summary.syncedKaryawanIds.size + summary.syncedSimpananIds.size +
                            summary.syncedPinjamanIds.size + summary.syncedAngsuranIds.size +
                            summary.syncedPengambilanIds.size
                        preferences.updateLastSync(now, summary.message)
                        database.syncLogDao().insert(
                            SyncLogEntity(
                                timestamp = now,
                                status = "SUKSES",
                                uploadedCount = uploaded,
                                downloadedCount = 0,
                                message = summary.message
                            )
                        )
                        if (!isAutomatic || uploaded > 0) {
                            database.notificationDao().insert(
                                NotificationEntity(
                                    title = "Sinkronisasi MySQL ${settings.databaseName}",
                                    message = summary.message,
                                    category = "SYNC",
                                    timestamp = now
                                )
                            )
                        }
                        _syncState.value = SyncState(
                            isSyncing = false,
                            isNetworkAvailable = true,
                            lastResultMessage = summary.message,
                            lastSyncTime = now
                        )
                        Result.success(summary.message)
                    },
                    onFailure = { err ->
                        val errMsg = err.message ?: "Sinkronisasi MySQL gagal."
                        database.syncLogDao().insert(
                            SyncLogEntity(
                                timestamp = now,
                                status = "GAGAL",
                                message = errMsg
                            )
                        )
                        _syncState.value = SyncState(
                            isSyncing = false,
                            isNetworkAvailable = true,
                            lastResultMessage = errMsg,
                            lastSyncTime = settings.lastSyncAt
                        )
                        Result.failure(err)
                    }
                )
            }

            val payload = SyncBatchRequest(
                database = settings.databaseName,
                karyawan = unsyncedKaryawan.map {
                    SyncRecordPayload(
                        localId = it.id,
                        remoteId = it.remoteId,
                        updatedAt = it.updatedAt,
                        fields = mapOf(
                            "nik" to it.nik,
                            "nama" to it.nama,
                            "jabatan" to it.jabatan,
                            "departemen" to it.departemen,
                            "no_hp" to it.noHp,
                            "tanggal_masuk" to it.tanggalMasuk.toString(),
                            "status_aktif" to if (it.statusAktif) "1" else "0"
                        )
                    )
                },
                simpanan = unsyncedSimpanan.map {
                    SyncRecordPayload(
                        localId = it.id,
                        remoteId = it.remoteId,
                        updatedAt = it.updatedAt,
                        fields = mapOf(
                            "karyawan_id" to it.karyawanId.toString(),
                            "nama_karyawan" to it.namaKaryawan,
                            "jenis" to it.jenis,
                            "nominal" to it.nominal.toString(),
                            "tanggal" to it.tanggal.toString(),
                            "keterangan" to it.keterangan
                        )
                    )
                },
                pinjaman = unsyncedPinjaman.map {
                    SyncRecordPayload(
                        localId = it.id,
                        remoteId = it.remoteId,
                        updatedAt = it.updatedAt,
                        fields = mapOf(
                            "karyawan_id" to it.karyawanId.toString(),
                            "nama_karyawan" to it.namaKaryawan,
                            "nominal_pokok" to it.nominalPokok.toString(),
                            "bunga_persen" to it.bungaPersen.toString(),
                            "tenor_bulan" to it.tenorBulan.toString(),
                            "total_kewajiban" to it.totalKewajiban.toString(),
                            "sisa_pinjaman" to it.sisaPinjaman.toString(),
                            "status" to it.status,
                            "tanggal_pengajuan" to it.tanggalPengajuan.toString()
                        )
                    )
                },
                angsuran = unsyncedAngsuran.map {
                    SyncRecordPayload(
                        localId = it.id,
                        remoteId = it.remoteId,
                        updatedAt = it.updatedAt,
                        fields = mapOf(
                            "pinjaman_id" to it.pinjamanId.toString(),
                            "karyawan_id" to it.karyawanId.toString(),
                            "nama_karyawan" to it.namaKaryawan,
                            "angsuran_ke" to it.angsuranKe.toString(),
                            "nominal_bayar" to it.nominalBayar.toString(),
                            "tanggal_bayar" to it.tanggalBayar.toString(),
                            "keterangan" to it.keterangan
                        )
                    )
                },
                pengambilan = unsyncedPengambilan.map {
                    SyncRecordPayload(
                        localId = it.id,
                        remoteId = it.remoteId,
                        updatedAt = it.updatedAt,
                        fields = mapOf(
                            "karyawan_id" to it.karyawanId.toString(),
                            "nama_karyawan" to it.namaKaryawan,
                            "jenis_simpanan" to it.jenisSimpanan,
                            "nominal" to it.nominal.toString(),
                            "tanggal" to it.tanggal.toString(),
                            "keterangan" to it.keterangan
                        )
                    )
                }
            )

            val session = database.userSessionDao().getSession()
            val bearer = session?.token?.takeIf { it.isNotBlank() }?.let { "Bearer $it" }
            val service = ApiClientFactory.create(settings.serverBaseUrl)
            val response = service.syncBatch(bearer, payload)

            val now = System.currentTimeMillis()
            if (response.isSuccessful && (response.body()?.isOk == true || response.code() in 200..299)) {
                unsyncedKaryawan.forEach { database.karyawanDao().updateSyncStatus(it.id, SyncStatus.SYNCED, it.remoteId, now) }
                unsyncedSimpanan.forEach { database.simpananDao().updateSyncStatus(it.id, SyncStatus.SYNCED, it.remoteId, now) }
                unsyncedPinjaman.forEach { database.pinjamanDao().updateSyncStatus(it.id, SyncStatus.SYNCED, it.remoteId, now) }
                unsyncedAngsuran.forEach { database.angsuranDao().updateSyncStatus(it.id, SyncStatus.SYNCED, it.remoteId, now) }
                unsyncedPengambilan.forEach { database.pengambilanDao().updateSyncStatus(it.id, SyncStatus.SYNCED, it.remoteId, now) }

                val downloaded = response.body()?.downloadedCount ?: 0
                val msg = if (totalPending > 0 || downloaded > 0) {
                    "Sinkron berhasil: $totalPending unggah, $downloaded unduh."
                } else {
                    "Data ${settings.databaseName} sudah terbaru."
                }
                preferences.updateLastSync(now, msg)
                database.syncLogDao().insert(
                    SyncLogEntity(
                        timestamp = now,
                        status = "SUKSES",
                        uploadedCount = totalPending,
                        downloadedCount = downloaded,
                        message = msg
                    )
                )
                if (!isAutomatic || totalPending > 0) {
                    database.notificationDao().insert(
                        NotificationEntity(
                            title = "Sinkronisasi ${settings.databaseName} Berhasil",
                            message = msg,
                            category = "SYNC",
                            timestamp = now
                        )
                    )
                }
                _syncState.value = SyncState(
                    isSyncing = false,
                    isNetworkAvailable = true,
                    lastResultMessage = msg,
                    lastSyncTime = now
                )
                Result.success(msg)
            } else {
                val errMsg = "Server menolak sinkronisasi (HTTP ${response.code()})."
                database.syncLogDao().insert(
                    SyncLogEntity(
                        timestamp = now,
                        status = "GAGAL",
                        message = errMsg
                    )
                )
                _syncState.value = SyncState(
                    isSyncing = false,
                    isNetworkAvailable = true,
                    lastResultMessage = errMsg,
                    lastSyncTime = settings.lastSyncAt
                )
                Result.failure(IllegalStateException(errMsg))
            }
        } catch (e: Exception) {
            val errMsg = "Gagal terhubung ke server: ${e.localizedMessage ?: "Kesalahan jaringan"}"
            database.syncLogDao().insert(
                SyncLogEntity(
                    status = "GAGAL",
                    message = errMsg
                )
            )
            _syncState.value = SyncState(
                isSyncing = false,
                isNetworkAvailable = networkOk,
                lastResultMessage = errMsg,
                lastSyncTime = settings.lastSyncAt
            )
            Result.failure(e)
        }
    }
}
