package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

object SyncStatus {
    const val PENDING_UPLOAD = "PENDING"
    const val SYNCED = "SYNCED"
    const val ERROR = "ERROR"
}

@Entity(tableName = "karyawan")
data class KaryawanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nik: String,
    val nama: String,
    val jabatan: String,
    val departemen: String,
    val noHp: String = "",
    val tanggalMasuk: Long = 0L,
    val statusAktif: Boolean = true,
    val syncStatus: String = SyncStatus.PENDING_UPLOAD,
    val remoteId: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val divisi: String = "",
    val tipe: String = "",
    val statusHarian: String = "",
    val anggotaKsp: String = "Tidak",
    val fotoSource: String = "",
    val sortOrder: Int = Int.MAX_VALUE
)

@Entity(tableName = "simpanan")
data class SimpananEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val karyawanId: Long,
    val namaKaryawan: String,
    val jenis: String, // Pokok, Wajib, SHR (Hari Raya), Sukarela
    val nominal: Long,
    val tanggal: Long,
    val keterangan: String = "",
    val syncStatus: String = SyncStatus.PENDING_UPLOAD,
    val remoteId: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "pinjaman")
data class PinjamanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val karyawanId: Long,
    val namaKaryawan: String,
    val nominalPokok: Long,
    val bungaPersen: Double,
    val tenorBulan: Int,
    val totalKewajiban: Long,
    val sisaPinjaman: Long,
    val tanggalPengajuan: Long,
    val status: String = "Aktif", // Aktif, Lunas
    val keterangan: String = "",
    val syncStatus: String = SyncStatus.PENDING_UPLOAD,
    val remoteId: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val jenis: String = "Uang" // Uang, Toko, Sembako
)

@Entity(tableName = "angsuran")
data class AngsuranEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pinjamanId: Long,
    val karyawanId: Long,
    val namaKaryawan: String,
    val angsuranKe: Int,
    val nominalBayar: Long,
    val tanggalBayar: Long,
    val keterangan: String = "",
    val syncStatus: String = SyncStatus.PENDING_UPLOAD,
    val remoteId: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val jenisPinjaman: String = "Uang" // Uang, Toko, Sembako
)

@Entity(tableName = "pengambilan")
data class PengambilanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val karyawanId: Long,
    val namaKaryawan: String,
    val jenisSimpanan: String, // Pokok, Wajib, SHR (Hari Raya), Sukarela
    val nominal: Long,
    val tanggal: Long,
    val keterangan: String = "",
    val syncStatus: String = SyncStatus.PENDING_UPLOAD,
    val remoteId: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val message: String,
    val category: String, // SYNC, TRANSAKSI, SISTEM, AKUN
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false
)

@Entity(tableName = "sync_logs")
data class SyncLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val status: String, // SUKSES, GAGAL, INFO
    val uploadedCount: Int = 0,
    val downloadedCount: Int = 0,
    val message: String
)

@Entity(tableName = "user_session")
data class UserSessionEntity(
    @PrimaryKey val id: Int = 1,
    val username: String,
    val fullName: String,
    val role: String,
    val authMode: String, // ONLINE, OFFLINE
    val token: String = "",
    val loginSource: String = "login_app.mlebu",
    val loggedInAt: Long = System.currentTimeMillis(),
    val hasKspFullAccess: Boolean = true,
    val userId: String = ""
)

@Entity(tableName = "news")
data class NewsEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val content: String,
    val imageSource: String = "",
    val dateText: String = "",
    val dateSort: Long = 0L,
    val fetchedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_dashboard_summary")
data class UserDashboardSummaryEntity(
    @PrimaryKey val uidKry: String,
    val simpanan: Long = 0L,
    val ambil: Long = 0L,
    val pinjam: Long = 0L,
    val bayar: Long = 0L,
    val sisa: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val saldoBersih: Long
        get() = simpanan - ambil
}

@Entity(tableName = "simpanan_detail")
data class SimpananDetailEntity(
    @PrimaryKey val uid: String,
    val uidKry: String,
    val wk: String = "",
    val tanggal: String = "",
    val tanggalSort: Long = 0L,
    val bulan: String = "",
    val tipeSimpanan: Int = 0, // 0=POKOK, 1=WAJIB, 2=SHR, 3=SUKARELA, 4=SEMBAKO
    val tipe: String = "",
    val uidSembako: String = "",
    val nilaiSimpanan: Long = 0L,
    val periode: String = "", // a.ksp
    val inActivePeriode: Boolean = true, // matches bddhrd.periode_ksp (a.ksp = b.wk)
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "periode_ksp")
data class PeriodeKspEntity(
    @PrimaryKey val wk: String,
    val selesai: String = "",
    val selesaiSort: Long = 0L
)

@Entity(tableName = "pinjaman_detail")
data class PinjamanDetailEntity(
    @PrimaryKey val uid: String,
    val uidKry: String,
    val tanggal: String = "",
    val tanggalSort: Long = 0L,
    val bulan: String = "",
    val paket: Int = 0, // 0=UANG, 1=TOKO, 2=SEMBAKO
    val tipe: String = "",
    val termin: Int = 0,
    val totalPinjaman: Long = 0L,
    val totalSetoran: Long = 0L,
    val status: String = "Belum",
    val periode: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "angsuran_detail")
data class AngsuranDetailEntity(
    @PrimaryKey val uid: String,
    val uidKry: String,
    val uidPinjaman: String = "",
    val nilaiPinjaman: Long = 0L,
    val totalSetoranPinjaman: Long = 0L,
    val tanggal: String = "",
    val tanggalSort: Long = 0L,
    val wk: String = "", // a.wik
    val bulan: String = "",
    val paket: Int = 0, // 0=UANG, 1=TOKO, 2=SEMBAKO
    val tipe: String = "",
    val setoran: Long = 0L,
    val periode: String = "", // a.ksp
    val periodeWk: String = "", // b.wk from periode_ksp join
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "pengambilan_detail")
data class PengambilanDetailEntity(
    @PrimaryKey val uid: String,
    val uidKry: String,
    val tanggal: String = "",
    val tanggalSort: Long = 0L,
    val bulan: String = "",
    val uidSimpanan: String = "",
    val tipeSimpanan: Int = 0, // 0=POKOK, 1=WAJIB, 2=SHR, 3=SUKARELA, 4=SEMBAKO
    val tipe: String = "",
    val nilaiAmbil: Long = 0L,
    val periode: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val userId: String,
    val userName: String = "",
    val nik: String = "",
    val nama: String = "",
    val departement: String = "",
    val divisi: String = "",
    val jabatan: String = "",
    val anggotaKoperasi: String = "TIDAK",
    val updatedAt: Long = System.currentTimeMillis()
)
