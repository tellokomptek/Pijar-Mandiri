package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface KaryawanDao {
    @Query("SELECT * FROM karyawan ORDER BY nama ASC")
    fun observeAll(): Flow<List<KaryawanEntity>>

    @Query("SELECT COUNT(*) FROM karyawan WHERE statusAktif = 1")
    fun observeActiveCount(): Flow<Int>

    @Query("SELECT * FROM karyawan WHERE syncStatus != 'SYNCED'")
    suspend fun getUnsynced(): List<KaryawanEntity>

    @Query("SELECT * FROM karyawan WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): KaryawanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: KaryawanEntity): Long

    @Update
    suspend fun update(entity: KaryawanEntity)

    @Delete
    suspend fun delete(entity: KaryawanEntity)

    @Query("UPDATE karyawan SET syncStatus = :status, remoteId = COALESCE(:remoteId, remoteId), updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateSyncStatus(id: Long, status: String, remoteId: String?, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT COUNT(*) FROM karyawan WHERE syncStatus != 'SYNCED'")
    fun observeUnsyncedCount(): Flow<Int>
}

@Dao
interface SimpananDao {
    @Query("SELECT * FROM simpanan ORDER BY tanggal DESC, id DESC")
    fun observeAll(): Flow<List<SimpananEntity>>

    @Query("SELECT COALESCE(SUM(nominal), 0) FROM simpanan")
    fun observeTotal(): Flow<Long>

    @Query("SELECT COALESCE(SUM(nominal), 0) FROM simpanan WHERE karyawanId = :karyawanId")
    suspend fun getTotalByKaryawan(karyawanId: Long): Long

    @Query("SELECT COALESCE(SUM(nominal), 0) FROM simpanan WHERE jenis = :jenis")
    fun observeTotalByJenis(jenis: String): Flow<Long>

    @Query("SELECT * FROM simpanan WHERE syncStatus != 'SYNCED'")
    suspend fun getUnsynced(): List<SimpananEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SimpananEntity): Long

    @Update
    suspend fun update(entity: SimpananEntity)

    @Delete
    suspend fun delete(entity: SimpananEntity)

    @Query("UPDATE simpanan SET syncStatus = :status, remoteId = COALESCE(:remoteId, remoteId), updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateSyncStatus(id: Long, status: String, remoteId: String?, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT COUNT(*) FROM simpanan WHERE syncStatus != 'SYNCED'")
    fun observeUnsyncedCount(): Flow<Int>
}

@Dao
interface PinjamanDao {
    @Query("SELECT * FROM pinjaman ORDER BY tanggalPengajuan DESC, id DESC")
    fun observeAll(): Flow<List<PinjamanEntity>>

    @Query("SELECT * FROM pinjaman WHERE status = 'Aktif' ORDER BY tanggalPengajuan DESC")
    fun observeActiveLoans(): Flow<List<PinjamanEntity>>

    @Query("SELECT COALESCE(SUM(sisaPinjaman), 0) FROM pinjaman WHERE status = 'Aktif'")
    fun observeTotalRemaining(): Flow<Long>

    @Query("SELECT COALESCE(SUM(nominalPokok), 0) FROM pinjaman")
    fun observeTotalPrincipal(): Flow<Long>

    @Query("SELECT * FROM pinjaman WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PinjamanEntity?

    @Query("SELECT * FROM pinjaman WHERE syncStatus != 'SYNCED'")
    suspend fun getUnsynced(): List<PinjamanEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PinjamanEntity): Long

    @Update
    suspend fun update(entity: PinjamanEntity)

    @Delete
    suspend fun delete(entity: PinjamanEntity)

    @Query("UPDATE pinjaman SET syncStatus = :status, remoteId = COALESCE(:remoteId, remoteId), updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateSyncStatus(id: Long, status: String, remoteId: String?, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT COUNT(*) FROM pinjaman WHERE syncStatus != 'SYNCED'")
    fun observeUnsyncedCount(): Flow<Int>
}

@Dao
interface AngsuranDao {
    @Query("SELECT * FROM angsuran ORDER BY tanggalBayar DESC, id DESC")
    fun observeAll(): Flow<List<AngsuranEntity>>

    @Query("SELECT COALESCE(SUM(nominalBayar), 0) FROM angsuran")
    fun observeTotal(): Flow<Long>

    @Query("SELECT COUNT(*) FROM angsuran WHERE pinjamanId = :pinjamanId")
    suspend fun countByPinjaman(pinjamanId: Long): Int

    @Query("SELECT * FROM angsuran WHERE syncStatus != 'SYNCED'")
    suspend fun getUnsynced(): List<AngsuranEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: AngsuranEntity): Long

    @Update
    suspend fun update(entity: AngsuranEntity)

    @Delete
    suspend fun delete(entity: AngsuranEntity)

    @Query("UPDATE angsuran SET syncStatus = :status, remoteId = COALESCE(:remoteId, remoteId), updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateSyncStatus(id: Long, status: String, remoteId: String?, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT COUNT(*) FROM angsuran WHERE syncStatus != 'SYNCED'")
    fun observeUnsyncedCount(): Flow<Int>
}

@Dao
interface PengambilanDao {
    @Query("SELECT * FROM pengambilan ORDER BY tanggal DESC, id DESC")
    fun observeAll(): Flow<List<PengambilanEntity>>

    @Query("SELECT COALESCE(SUM(nominal), 0) FROM pengambilan")
    fun observeTotal(): Flow<Long>

    @Query("SELECT COALESCE(SUM(nominal), 0) FROM pengambilan WHERE karyawanId = :karyawanId")
    suspend fun getTotalByKaryawan(karyawanId: Long): Long

    @Query("SELECT * FROM pengambilan WHERE syncStatus != 'SYNCED'")
    suspend fun getUnsynced(): List<PengambilanEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PengambilanEntity): Long

    @Update
    suspend fun update(entity: PengambilanEntity)

    @Delete
    suspend fun delete(entity: PengambilanEntity)

    @Query("UPDATE pengambilan SET syncStatus = :status, remoteId = COALESCE(:remoteId, remoteId), updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateSyncStatus(id: Long, status: String, remoteId: String?, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT COUNT(*) FROM pengambilan WHERE syncStatus != 'SYNCED'")
    fun observeUnsyncedCount(): Flow<Int>
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM notifications WHERE isRead = 0")
    fun observeUnreadCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: NotificationEntity): Long

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :id")
    suspend fun markAsRead(id: Long)

    @Query("UPDATE notifications SET isRead = 1")
    suspend fun markAllRead()

    @Query("DELETE FROM notifications")
    suspend fun clearAll()
}

@Dao
interface SyncLogDao {
    @Query("SELECT * FROM sync_logs ORDER BY timestamp DESC LIMIT 50")
    fun observeRecent(): Flow<List<SyncLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SyncLogEntity): Long

    @Query("DELETE FROM sync_logs")
    suspend fun clearAll()
}

@Dao
interface UserSessionDao {
    @Query("SELECT * FROM user_session WHERE id = 1 LIMIT 1")
    fun observeSession(): Flow<UserSessionEntity?>

    @Query("SELECT * FROM user_session WHERE id = 1 LIMIT 1")
    suspend fun getSession(): UserSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSession(session: UserSessionEntity)

    @Query("DELETE FROM user_session")
    suspend fun clearSession()
}
