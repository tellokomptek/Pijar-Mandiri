package com.example.ui.preview

import com.example.data.local.AngsuranDetailEntity
import com.example.data.local.AngsuranEntity
import com.example.data.local.ConnectionMode
import com.example.data.local.ConnectionSettings
import com.example.data.local.KaryawanEntity
import com.example.data.local.NewsEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.PengambilanDetailEntity
import com.example.data.local.PengambilanEntity
import com.example.data.local.PeriodeKspEntity
import com.example.data.local.PinjamanDetailEntity
import com.example.data.local.PinjamanEntity
import com.example.data.local.SimpananDetailEntity
import com.example.data.local.SimpananEntity
import com.example.data.local.SyncLogEntity
import com.example.data.local.SyncStatus
import com.example.data.local.ThemeMode
import com.example.data.local.UserDashboardSummaryEntity
import com.example.data.local.UserProfileEntity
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
        hasKspFullAccess = true,
        userId = "3011"
    )

    val userDashboardSummary = UserDashboardSummaryEntity(
        uidKry = "3011",
        simpanan = 12_500_000L,
        ambil = 2_000_000L,
        pinjam = 5_000_000L,
        bayar = 1_850_000L,
        sisa = 3_150_000L,
        updatedAt = BASE_TIME
    )

    val userProfile = UserProfileEntity(
        userId = "3011",
        userName = "budi.santoso",
        nik = "2024001",
        nama = "Budi Santoso",
        departement = "Produksi",
        divisi = "Finishing",
        jabatan = "Supervisor Produksi",
        anggotaKoperasi = "YA",
        updatedAt = BASE_TIME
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
        ),
        SimpananEntity(
            id = 3L,
            karyawanId = 1L,
            namaKaryawan = "Budi Santoso",
            jenis = "SHR",
            nominal = 350_000L,
            tanggal = BASE_TIME - 172_800_000L,
            keterangan = "Simpanan Hari Raya",
            syncStatus = SyncStatus.SYNCED
        )
    )

    val periodeKspList = listOf(
        PeriodeKspEntity(wk = "2026", selesai = "31 Des 26", selesaiSort = BASE_TIME + 31_536_000_000L),
        PeriodeKspEntity(wk = "2025", selesai = "31 Des 25", selesaiSort = BASE_TIME),
        PeriodeKspEntity(wk = "2024", selesai = "31 Des 24", selesaiSort = BASE_TIME - 31_536_000_000L)
    )

    val simpananDetails = listOf(
        SimpananDetailEntity(
            uid = "1",
            uidKry = "3011",
            wk = "202601",
            tanggal = "05 Jan 26",
            tanggalSort = BASE_TIME - 400_000_000L,
            bulan = "Januari",
            tipeSimpanan = 0,
            tipe = "POKOK",
            nilaiSimpanan = 100_000L,
            periode = "2026",
            inActivePeriode = true
        ),
        SimpananDetailEntity(
            uid = "2",
            uidKry = "3011",
            wk = "202602",
            tanggal = "12 Jan 26",
            tanggalSort = BASE_TIME - 300_000_000L,
            bulan = "Januari",
            tipeSimpanan = 1,
            tipe = "WAJIB",
            nilaiSimpanan = 50_000L,
            periode = "2026",
            inActivePeriode = true
        ),
        SimpananDetailEntity(
            uid = "3",
            uidKry = "3011",
            wk = "202603",
            tanggal = "19 Jan 26",
            tanggalSort = BASE_TIME - 200_000_000L,
            bulan = "Januari",
            tipeSimpanan = 2,
            tipe = "SHR",
            nilaiSimpanan = 25_000L,
            periode = "2026",
            inActivePeriode = true
        ),
        SimpananDetailEntity(
            uid = "4",
            uidKry = "3011",
            wk = "202604",
            tanggal = "26 Jan 26",
            tanggalSort = BASE_TIME - 100_000_000L,
            bulan = "Januari",
            tipeSimpanan = 3,
            tipe = "SUKARELA",
            nilaiSimpanan = 150_000L,
            periode = "2026",
            inActivePeriode = true
        ),
        SimpananDetailEntity(
            uid = "5",
            uidKry = "3011",
            wk = "202605",
            tanggal = "02 Feb 26",
            tanggalSort = BASE_TIME - 50_000_000L,
            bulan = "Februari",
            tipeSimpanan = 4,
            tipe = "SEMBAKO",
            nilaiSimpanan = 10_000L,
            periode = "2026",
            inActivePeriode = true
        ),
        SimpananDetailEntity(
            uid = "6",
            uidKry = "3011",
            wk = "202606",
            tanggal = "09 Feb 26",
            tanggalSort = BASE_TIME,
            bulan = "Februari",
            tipeSimpanan = 4,
            tipe = "SEMBAKO",
            nilaiSimpanan = 20_000L,
            periode = "2026",
            inActivePeriode = true
        )
    )

    val pinjamanDetails = listOf(
        PinjamanDetailEntity(
            uid = "p1",
            uidKry = "3011",
            tanggal = "10 Jan 25",
            tanggalSort = BASE_TIME - 30_000_000_000L,
            bulan = "Januari",
            paket = 0,
            tipe = "UANG",
            termin = 10,
            totalPinjaman = 2_000_000L,
            totalSetoran = 2_000_000L,
            status = "Lunas",
            periode = "2025"
        ),
        PinjamanDetailEntity(
            uid = "p2",
            uidKry = "3011",
            tanggal = "08 Jan 26",
            tanggalSort = BASE_TIME + 1_000_000_000L,
            bulan = "Januari",
            paket = 0,
            tipe = "UANG",
            termin = 12,
            totalPinjaman = 3_000_000L,
            totalSetoran = 1_500_000L,
            status = "Belum",
            periode = "2026"
        ),
        PinjamanDetailEntity(
            uid = "p3",
            uidKry = "3011",
            tanggal = "15 Jan 26",
            tanggalSort = BASE_TIME + 2_000_000_000L,
            bulan = "Januari",
            paket = 1,
            tipe = "TOKO",
            termin = 4,
            totalPinjaman = 600_000L,
            totalSetoran = 450_000L,
            status = "Belum",
            periode = "2026"
        ),
        PinjamanDetailEntity(
            uid = "p4",
            uidKry = "3011",
            tanggal = "02 Feb 26",
            tanggalSort = BASE_TIME + 3_000_000_000L,
            bulan = "Februari",
            paket = 2,
            tipe = "SEMBAKO",
            termin = 5,
            totalPinjaman = 500_000L,
            totalSetoran = 500_000L,
            status = "Lunas",
            periode = "2026"
        )
    )

    val angsuranDetails = listOf(
        AngsuranDetailEntity(
            uid = "a1",
            uidKry = "3011",
            uidPinjaman = "101",
            nilaiPinjaman = 3_000_000L,
            totalSetoranPinjaman = 750_000L,
            tanggal = "10 Jan 25",
            tanggalSort = BASE_TIME - 30_000_000_000L,
            wk = "202502",
            bulan = "Januari",
            paket = 0,
            tipe = "UANG",
            setoran = 250_000L,
            periode = "2025",
            periodeWk = "2025"
        ),
        AngsuranDetailEntity(
            uid = "a2",
            uidKry = "3011",
            uidPinjaman = "101",
            nilaiPinjaman = 3_000_000L,
            totalSetoranPinjaman = 750_000L,
            tanggal = "12 Jan 26",
            tanggalSort = BASE_TIME + 1_000_000_000L,
            wk = "202602",
            bulan = "Januari",
            paket = 0,
            tipe = "UANG",
            setoran = 250_000L,
            periode = "2026",
            periodeWk = "2026"
        ),
        AngsuranDetailEntity(
            uid = "a3",
            uidKry = "3011",
            uidPinjaman = "101",
            nilaiPinjaman = 3_000_000L,
            totalSetoranPinjaman = 750_000L,
            tanggal = "19 Jan 26",
            tanggalSort = BASE_TIME + 2_000_000_000L,
            wk = "202603",
            bulan = "Januari",
            paket = 0,
            tipe = "UANG",
            setoran = 250_000L,
            periode = "2026",
            periodeWk = "2026"
        ),
        AngsuranDetailEntity(
            uid = "a4",
            uidKry = "3011",
            uidPinjaman = "205",
            nilaiPinjaman = 600_000L,
            totalSetoranPinjaman = 300_000L,
            tanggal = "22 Jan 26",
            tanggalSort = BASE_TIME + 2_500_000_000L,
            wk = "202604",
            bulan = "Januari",
            paket = 1,
            tipe = "TOKO",
            setoran = 150_000L,
            periode = "2026",
            periodeWk = "2026"
        ),
        AngsuranDetailEntity(
            uid = "a5",
            uidKry = "3011",
            uidPinjaman = "205",
            nilaiPinjaman = 600_000L,
            totalSetoranPinjaman = 300_000L,
            tanggal = "29 Jan 26",
            tanggalSort = BASE_TIME + 3_000_000_000L,
            wk = "202605",
            bulan = "Januari",
            paket = 1,
            tipe = "TOKO",
            setoran = 150_000L,
            periode = "2026",
            periodeWk = "2026"
        ),
        AngsuranDetailEntity(
            uid = "a6",
            uidKry = "3011",
            uidPinjaman = "309",
            nilaiPinjaman = 500_000L,
            totalSetoranPinjaman = 100_000L,
            tanggal = "05 Feb 26",
            tanggalSort = BASE_TIME + 3_500_000_000L,
            wk = "202606",
            bulan = "Februari",
            paket = 2,
            tipe = "SEMBAKO",
            setoran = 100_000L,
            periode = "2026",
            periodeWk = "2026"
        )
    )

    val pengambilanDetails = listOf(
        PengambilanDetailEntity(
            uid = "t1",
            uidKry = "3011",
            tanggal = "14 Jan 25",
            tanggalSort = BASE_TIME - 30_000_000_000L,
            bulan = "Januari",
            uidSimpanan = "501",
            tipeSimpanan = 3,
            tipe = "SUKARELA",
            nilaiAmbil = 500_000L,
            periode = "2025"
        ),
        PengambilanDetailEntity(
            uid = "t2",
            uidKry = "3011",
            tanggal = "10 Jan 26",
            tanggalSort = BASE_TIME + 1_000_000_000L,
            bulan = "Januari",
            uidSimpanan = "612",
            tipeSimpanan = 3,
            tipe = "SUKARELA",
            nilaiAmbil = 250_000L,
            periode = "2026"
        ),
        PengambilanDetailEntity(
            uid = "t3",
            uidKry = "3011",
            tanggal = "28 Jan 26",
            tanggalSort = BASE_TIME + 2_000_000_000L,
            bulan = "Januari",
            uidSimpanan = "618",
            tipeSimpanan = 3,
            tipe = "SUKARELA",
            nilaiAmbil = 250_000L,
            periode = "2026"
        ),
        PengambilanDetailEntity(
            uid = "t4",
            uidKry = "3011",
            tanggal = "04 Feb 26",
            tanggalSort = BASE_TIME + 3_000_000_000L,
            bulan = "Februari",
            uidSimpanan = "704",
            tipeSimpanan = 2,
            tipe = "SHR",
            nilaiAmbil = 350_000L,
            periode = "2026"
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
            syncStatus = SyncStatus.SYNCED,
            jenis = "Uang"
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
            keterangan = "Belanja koperasi",
            syncStatus = SyncStatus.SYNCED,
            jenis = "Toko"
        ),
        PinjamanEntity(
            id = 3L,
            karyawanId = 3L,
            namaKaryawan = "Andi Wijaya",
            nominalPokok = 450_000L,
            bungaPersen = 0.0,
            tenorBulan = 2,
            totalKewajiban = 450_000L,
            sisaPinjaman = 225_000L,
            tanggalPengajuan = BASE_TIME - 1_296_000_000L,
            status = "Aktif",
            keterangan = "Paket beras & minyak",
            syncStatus = SyncStatus.SYNCED,
            jenis = "Sembako"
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
            syncStatus = SyncStatus.SYNCED,
            jenisPinjaman = "Uang"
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
