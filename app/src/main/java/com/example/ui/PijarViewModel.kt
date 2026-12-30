package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AngsuranEntity
import com.example.data.local.ConnectionSettings
import com.example.data.local.KaryawanEntity
import com.example.data.local.NewsEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.PengambilanEntity
import com.example.data.local.PinjamanEntity
import com.example.data.local.SimpananEntity
import com.example.data.local.SyncLogEntity
import com.example.data.local.ThemeMode
import com.example.data.local.UserSessionEntity
import com.example.data.repository.ConnectionFormData
import com.example.data.repository.DashboardSummary
import com.example.data.repository.PijarRepository
import com.example.data.sync.SyncState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class DashboardModule(val title: String) {
    KARYAWAN("Karyawan"),
    SIMPANAN("Simpanan"),
    PINJAMAN("Pinjaman"),
    ANGSURAN("Angsuran"),
    PENGAMBILAN("Pengambilan"),
    LAPORAN("Laporan"),
    SETTING("Setting")
}

data class UiFeedback(
    val message: String,
    val isError: Boolean = false
)

class PijarViewModel(private val repository: PijarRepository) : ViewModel() {

    val session: StateFlow<UserSessionEntity?> = repository.sessionFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val settings: StateFlow<ConnectionSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ConnectionSettings())

    val syncState: StateFlow<SyncState> = repository.syncStateFlow

    val dashboardSummary: StateFlow<DashboardSummary> = repository.dashboardSummaryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardSummary())

    val karyawanList: StateFlow<List<KaryawanEntity>> = repository.karyawanFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val simpananList: StateFlow<List<SimpananEntity>> = repository.simpananFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pinjamanList: StateFlow<List<PinjamanEntity>> = repository.pinjamanFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activePinjamanList: StateFlow<List<PinjamanEntity>> = repository.activePinjamanFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val angsuranList: StateFlow<List<AngsuranEntity>> = repository.angsuranFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pengambilanList: StateFlow<List<PengambilanEntity>> = repository.pengambilanFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notifications: StateFlow<List<NotificationEntity>> = repository.notificationsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadNotificationsCount: StateFlow<Int> = repository.unreadNotificationsCountFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val syncLogs: StateFlow<List<SyncLogEntity>> = repository.syncLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val newsList: StateFlow<List<NewsEntity>> = repository.newsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val simpananPokokTotal: StateFlow<Long> = repository.simpananPokokTotalFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val simpananWajibTotal: StateFlow<Long> = repository.simpananWajibTotalFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val simpananSukarelaTotal: StateFlow<Long> = repository.simpananSukarelaTotalFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    private val _isLoggingIn = MutableStateFlow(false)
    val isLoggingIn: StateFlow<Boolean> = _isLoggingIn.asStateFlow()

    private val _isTestingConnection = MutableStateFlow(false)
    val isTestingConnection: StateFlow<Boolean> = _isTestingConnection.asStateFlow()

    private val _isRefreshingNews = MutableStateFlow(false)
    val isRefreshingNews: StateFlow<Boolean> = _isRefreshingNews.asStateFlow()

    private val _isRefreshingKaryawan = MutableStateFlow(false)
    val isRefreshingKaryawan: StateFlow<Boolean> = _isRefreshingKaryawan.asStateFlow()

    private val _connectionTestStatus = MutableStateFlow<String?>(null)
    val connectionTestStatus: StateFlow<String?> = _connectionTestStatus.asStateFlow()

    private val _feedback = MutableStateFlow<UiFeedback?>(null)
    val feedback: StateFlow<UiFeedback?> = _feedback.asStateFlow()

    fun clearFeedback() {
        _feedback.value = null
    }

    fun clearConnectionTestStatus() {
        _connectionTestStatus.value = null
    }

    fun showFeedback(message: String, isError: Boolean = false) {
        _feedback.value = UiFeedback(message = message, isError = isError)
    }

    fun loginOnline(username: String, password: String) {
        viewModelScope.launch {
            _isLoggingIn.value = true
            val result = repository.loginOnline(username, password)
            _isLoggingIn.value = false
            result.onSuccess { session ->
                showFeedback("Selamat datang, ${session.fullName}!")
            }.onFailure { err ->
                showFeedback(err.message ?: "Login gagal.", isError = true)
            }
        }
    }

    fun enterOfflineMode(username: String) {
        viewModelScope.launch {
            val result = repository.enterOfflineMode(username)
            result.onSuccess {
                showFeedback("Masuk mode offline (SQLite bddhrd).")
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            repository.logout()
            showFeedback("Anda telah keluar dari akun.")
        }
    }

    fun saveConnectionSettings(form: ConnectionFormData, resyncAfterSave: Boolean = true) {
        viewModelScope.launch {
            repository.saveConnectionSettings(form)
            _connectionTestStatus.value = "Koneksi ${form.mode.label} disimpan. Menyinkronkan ulang ${form.databaseName}..."
            if (resyncAfterSave && form.cleanHost.isNotBlank()) {
                val syncResult = repository.triggerSyncNow()
                syncResult.onSuccess { msg ->
                    _connectionTestStatus.value = "Disimpan & tersinkron: $msg"
                    showFeedback("Koneksi ${form.mode.label} disimpan & database disinkronkan ulang.")
                }.onFailure { err ->
                    _connectionTestStatus.value = "Koneksi disimpan, sinkronisasi tertunda: ${err.message}"
                    showFeedback("Koneksi disimpan. ${err.message ?: "Sinkronisasi ulang tertunda."}", isError = true)
                }
            } else {
                showFeedback("Pengaturan koneksi ${form.mode.label} disimpan.")
            }
        }
    }

    fun testConnection(form: ConnectionFormData) {
        viewModelScope.launch {
            _isTestingConnection.value = true
            _connectionTestStatus.value = if (form.mode == com.example.data.local.ConnectionMode.ONLINE && form.knockEnabled && form.knockPorts.isNotBlank()) {
                "Menyiapkan port knock ke ${form.cleanHost}..."
            } else if (form.serverProtocol == com.example.data.local.ServerProtocol.MYSQL) {
                "Menguji MySQL jdbc:mysql://${form.cleanHost}:${form.activePort}/${form.databaseName.ifBlank { "bddhrd" }}..."
            } else {
                "Menguji koneksi ke ${form.buildBaseUrl()}..."
            }
            val result = repository.testServerConnection(form) { stepStatus ->
                _connectionTestStatus.value = stepStatus
            }
            _isTestingConnection.value = false
            result.onSuccess { msg ->
                _connectionTestStatus.value = "✓ $msg"
                showFeedback(msg)
            }.onFailure { err ->
                val errMsg = err.message ?: "Uji koneksi gagal."
                _connectionTestStatus.value = "✗ $errMsg"
                showFeedback(errMsg, isError = true)
            }
        }
    }

    fun saveAutoSyncSettings(enabled: Boolean, intervalMinutes: Int) {
        viewModelScope.launch {
            repository.saveAutoSyncSettings(enabled, intervalMinutes)
            val msg = if (enabled) {
                "Sinkronisasi otomatis aktif setiap $intervalMinutes menit."
            } else {
                "Sinkronisasi otomatis dinonaktifkan."
            }
            showFeedback(msg)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDarkTheme(enabled)
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            val result = repository.triggerSyncNow()
            result.onSuccess { msg ->
                showFeedback(msg)
            }.onFailure { err ->
                showFeedback(err.message ?: "Sinkronisasi tertunda.", isError = true)
            }
        }
    }

    fun refreshNews(showFeedbackMessage: Boolean = false) {
        if (_isRefreshingNews.value) return
        viewModelScope.launch {
            _isRefreshingNews.value = true
            val result = repository.refreshNews()
            _isRefreshingNews.value = false
            result.onSuccess { count ->
                if (showFeedbackMessage) {
                    val msg = if (count > 0) "$count berita terbaru dimuat." else "Belum ada berita aktif."
                    showFeedback(msg)
                }
            }.onFailure { err ->
                if (showFeedbackMessage) {
                    showFeedback(err.message ?: "Gagal memuat berita.", isError = true)
                }
            }
        }
    }

    fun refreshKaryawan(showFeedbackMessage: Boolean = false) {
        if (_isRefreshingKaryawan.value) return
        viewModelScope.launch {
            _isRefreshingKaryawan.value = true
            val result = repository.refreshKaryawan()
            _isRefreshingKaryawan.value = false
            result.onSuccess { count ->
                if (showFeedbackMessage) {
                    showFeedback("$count data karyawan aktif dimuat dari bddhrd.")
                }
            }.onFailure { err ->
                if (showFeedbackMessage) {
                    showFeedback(err.message ?: "Gagal memuat data karyawan.", isError = true)
                }
            }
        }
    }

    suspend fun loadKaryawanFoto(karyawan: KaryawanEntity): Result<String> =
        repository.loadKaryawanFoto(karyawan)

    // --- Karyawan ---
    fun saveKaryawan(entity: KaryawanEntity) {
        viewModelScope.launch {
            repository.saveKaryawan(entity)
            showFeedback("Data karyawan '${entity.nama}' disimpan ke bddhrd.")
        }
    }

    fun deleteKaryawan(entity: KaryawanEntity) {
        viewModelScope.launch {
            repository.deleteKaryawan(entity)
            showFeedback("Karyawan '${entity.nama}' dihapus.")
        }
    }

    // --- Simpanan ---
    fun saveSimpanan(entity: SimpananEntity) {
        viewModelScope.launch {
            repository.saveSimpanan(entity)
            showFeedback("Setoran simpanan ${entity.jenis} disimpan.")
        }
    }

    fun deleteSimpanan(entity: SimpananEntity) {
        viewModelScope.launch {
            repository.deleteSimpanan(entity)
            showFeedback("Data simpanan dihapus.")
        }
    }

    // --- Pinjaman ---
    fun savePinjaman(
        karyawan: KaryawanEntity,
        nominalPokok: Long,
        bungaPersen: Double,
        tenorBulan: Int,
        keterangan: String
    ) {
        viewModelScope.launch {
            repository.savePinjaman(karyawan, nominalPokok, bungaPersen, tenorBulan, keterangan)
            showFeedback("Pinjaman untuk ${karyawan.nama} disimpan.")
        }
    }

    fun deletePinjaman(entity: PinjamanEntity) {
        viewModelScope.launch {
            repository.deletePinjaman(entity)
            showFeedback("Data pinjaman dihapus.")
        }
    }

    // --- Angsuran ---
    fun saveAngsuran(pinjaman: PinjamanEntity, nominalBayar: Long, keterangan: String) {
        viewModelScope.launch {
            val res = repository.saveAngsuran(pinjaman, nominalBayar, keterangan)
            res.onSuccess {
                showFeedback("Angsuran untuk ${pinjaman.namaKaryawan} berhasil dicatat.")
            }.onFailure { err ->
                showFeedback(err.message ?: "Gagal menyimpan angsuran.", isError = true)
            }
        }
    }

    fun deleteAngsuran(entity: AngsuranEntity) {
        viewModelScope.launch {
            repository.deleteAngsuran(entity)
            showFeedback("Angsuran dihapus dan sisa pinjaman diperbarui.")
        }
    }

    // --- Pengambilan ---
    fun savePengambilan(
        karyawan: KaryawanEntity,
        jenisSimpanan: String,
        nominal: Long,
        keterangan: String
    ) {
        viewModelScope.launch {
            val res = repository.savePengambilan(karyawan, jenisSimpanan, nominal, keterangan)
            res.onSuccess {
                showFeedback("Pengambilan simpanan berhasil dicatat.")
            }.onFailure { err ->
                showFeedback(err.message ?: "Saldo tidak mencukupi.", isError = true)
            }
        }
    }

    fun deletePengambilan(entity: PengambilanEntity) {
        viewModelScope.launch {
            repository.deletePengambilan(entity)
            showFeedback("Data pengambilan dihapus.")
        }
    }

    suspend fun getSaldoTersedia(karyawanId: Long): Long = repository.getSaldoTersedia(karyawanId)

    // --- Notifications & Logs ---
    fun markNotificationRead(id: Long) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch {
            repository.markAllNotificationsRead()
            showFeedback("Semua notifikasi ditandai dibaca.")
        }
    }

    fun clearNotifications() {
        viewModelScope.launch { repository.clearNotifications() }
    }

    fun clearSyncLogs() {
        viewModelScope.launch { repository.clearSyncLogs() }
    }

    class Factory(private val repository: PijarRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PijarViewModel(repository) as T
        }
    }
}
