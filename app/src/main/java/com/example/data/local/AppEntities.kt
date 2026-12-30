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
    val jenis: String, // Pokok, Wajib, Sukarela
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
    val updatedAt: Long = System.currentTimeMillis()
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
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "pengambilan")
data class PengambilanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val karyawanId: Long,
    val namaKaryawan: String,
    val jenisSimpanan: String, // Sukarela, Wajib, Pokok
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
    val hasKspFullAccess: Boolean = true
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

