package com.example.ui.preview

import com.example.data.local.AngsuranEntity
import com.example.data.local.ConnectionMode
import com.example.data.local.ConnectionSettings
import com.example.data.local.KaryawanEntity
import com.example.data.local.NewsEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.PengambilanEntity
import com.example.data.local.PinjamanEntity
import com.example.data.local.SimpananEntity
import com.example.data.local.SyncLogEntity
import com.example.data.local.SyncStatus
import com.example.data.local.ThemeMode
import com.example.data.local.UserSessionEntity
import com.example.data.repository.DashboardSummary
import com.example.data.sync.SyncState

/**
 * Sample fixtures used exclusively by Android Studio @Preview composables.
 * Not referenced by runtime app logic.
 */
internal object PreviewFixtures {
    const val BASE_TIME = 1_735_500_000_000L

    val settings = ConnectionSettings(
        connectionMode = ConnectionMode.ONLINE,
        databaseName = "bddhrd",
        autoSyncEnabled = true,
        syncIntervalMinutes = 15,
        lastSyncAt = BASE_TIME,
        lastSyncMessage = "Tersinkron ke bddhrd",
        themeMode = ThemeMode.DARK
    )

    val syncState = SyncState(
        isSyncing = false,
        isNetworkAvailable = true,
        lastResultMessage = "Data bddhrd sudah terbaru.",
        lastSyncTime = BASE_TIME
    )

    val sessionFullAccess = UserSessionEntity(
        id = 1,
        username = "budi.santoso",
        fullName = "Budi Santoso",
        role = "NIK: 2024001",
        authMode = "ONLINE",
        loginSource = "Online • MySQL login_app.mlebu",
        loggedInAt = BASE_TIME,
        hasKspFullAccess = true
    )

    val summary = DashboardSummary(
        activeEmployees = 128,
        totalSimpanan = 185_500_000L,
        totalPengambilan = 24_000_000L,
        saldoSimpananBersih = 161_500_000L,
        totalPinjamanPokok = 92_000_000L,
        totalSisaPinjaman = 48_250_000L,
        totalAngsuran = 43_750_000L,
        pendingSyncCount = 2
    )

    val newsList = listOf(
        NewsEntity(
            id = 1L,
            title = "Pengumuman Rapat Anggota Tahunan Koperasi 2026",
            content = "Seluruh anggota KSP Pijar Mandiri diundang hadir pada Rapat Anggota Tahunan untuk membahas laporan pertanggungjawaban dan rencana kerja tahun mendatang.\n\nHarap membawa kartu anggota atau menunjukkan NIK melalui aplikasi Pijar Mandiri saat registrasi.",
            imageSource = "",
            dateText = "29 Des 2026",
            dateSort = BASE_TIME
        ),
        NewsEntity(
            id = 2L,
            title = "Jadwal Pencairan SHU Periode Akhir Tahun",
            content = "Pencairan Sisa Hasil Usaha akan dilakukan secara bertahap mulai awal bulan depan melalui rekening masing-masing anggota aktif.",
            imageSource = "",
            dateText = "22 Des 2026",
            dateSort = BASE_TIME - 604_800_000L
        )
    )

    val karyawanList = listOf(
        KaryawanEntity(
            id = 1L,
            nik = "PM-001",
            nama = "Budi Santoso",
            jabatan = "Supervisor Produksi",
            departemen = "Produksi",
            divisi = "Finishing",
            tipe = "Tetap",
            statusHarian = "Bulanan",
            anggotaKsp = "Ya",
            remoteId = "UID001",
            syncStatus = SyncStatus.SYNCED,
            sortOrder = 0
        ),
        KaryawanEntity(
            id = 2L,
            nik = "PM-002",
            nama = "Siti Aminah",
            jabatan = "Staf Administrasi",
            departemen = "HRD & GA",
            divisi = "Personalia",
            tipe = "Tetap",
            statusHarian = "Bulanan",
            anggotaKsp = "Ya",
            remoteId = "UID002",
            syncStatus = SyncStatus.SYNCED,
            sortOrder = 1
        ),
        KaryawanEntity(
            id = 3L,
            nik = "PM-003",
            nama = "Andi Wijaya",
            jabatan = "Operator Gudang",
            departemen = "Logistik",
            divisi = "Gudang Jadi",
            tipe = "Kontrak",
            statusHarian = "Harian",
            anggotaKsp = "Tidak",
            remoteId = "UID003",
            syncStatus = SyncStatus.SYNCED,
            sortOrder = 2
        )
    )

    val simpananList = listOf(
        SimpananEntity(
            id = 1L,
            karyawanId = 1L,
            namaKaryawan = "Budi Santoso",
            jenis = "Wajib",
            nominal = 250_000L,
            tanggal = BASE_TIME,
            keterangan = "Setoran bulan Desember",
            syncStatus = SyncStatus.SYNCED
        ),
        SimpananEntity(
            id = 2L,
            karyawanId = 2L,
            namaKaryawan = "Siti Aminah",
            jenis = "Sukarela",
            nominal = 500_000L,
            tanggal = BASE_TIME - 86_400_000L,
            keterangan = "Tabungan akhir tahun",
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
    )

    val pinjamanList = listOf(
        PinjamanEntity(
            id = 1L,
            karyawanId = 1L,
            namaKaryawan = "Budi Santoso",
            nominalPokok = 5_000_000L,
            bungaPersen = 5.0,
            tenorBulan = 10,
            totalKewajiban = 5_250_000L,
            sisaPinjaman = 3_150_000L,
            tanggalPengajuan = BASE_TIME - 2_592_000_000L,
            status = "Aktif",
            keterangan = "Biaya pendidikan",
            syncStatus = SyncStatus.SYNCED
        ),
        PinjamanEntity(
            id = 2L,
            karyawanId = 2L,
            namaKaryawan = "Siti Aminah",
            nominalPokok = 2_000_000L,
            bungaPersen = 3.0,
            tenorBulan = 5,
            totalKewajiban = 2_060_000L,
            sisaPinjaman = 0L,
            tanggalPengajuan = BASE_TIME - 10_000_000_000L,
            status = "Lunas",
            keterangan = "Renovasi rumah",
            syncStatus = SyncStatus.SYNCED
        )
    )

    val angsuranList = listOf(
        AngsuranEntity(
            id = 1L,
            pinjamanId = 1L,
            karyawanId = 1L,
            namaKaryawan = "Budi Santoso",
            angsuranKe = 4,
            nominalBayar = 525_000L,
            tanggalBayar = BASE_TIME,
            keterangan = "Potong gaji Desember",
            syncStatus = SyncStatus.SYNCED
        )
    )

    val pengambilanList = listOf(
        PengambilanEntity(
            id = 1L,
            karyawanId = 2L,
            namaKaryawan = "Siti Aminah",
            jenisSimpanan = "Sukarela",
            nominal = 300_000L,
            tanggal = BASE_TIME,
            keterangan = "Kebutuhan mendadak",
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
    )

    val notifications = listOf(
        NotificationEntity(
            id = 1L,
            title = "Sinkronisasi MySQL bddhrd",
            message = "Data karyawan dan berita terbaru berhasil diperbarui.",
            category = "SYNC",
            timestamp = BASE_TIME,
            isRead = false
        ),
        NotificationEntity(
            id = 2L,
            title = "Angsuran Ke-4",
            message = "Pembayaran Budi Santoso sebesar Rp 525.000 telah dicatat.",
            category = "TRANSAKSI",
            timestamp = BASE_TIME - 3_600_000L,
            isRead = true
        )
    )

    val syncLogs = listOf(
        SyncLogEntity(
            id = 1L,
            timestamp = BASE_TIME,
            status = "SUKSES",
            uploadedCount = 2,
            downloadedCount = 0,
            message = "MySQL bddhrd: 2 data tersinkron."
        ),
        SyncLogEntity(
            id = 2L,
            timestamp = BASE_TIME - 900_000L,
            status = "INFO",
            message = "Sinkronisasi otomatis dijadwalkan setiap 15 menit."
        )
    )
}
