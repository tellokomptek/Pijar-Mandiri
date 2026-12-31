package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface KaryawanDao {
    @Query("SELECT * FROM karyawan ORDER BY sortOrder ASC, nama ASC")
    fun observeAll(): Flow<List<KaryawanEntity>>

    @Query("SELECT * FROM karyawan")
    suspend fun getAllNow(): List<KaryawanEntity>

    @Query("SELECT COUNT(*) FROM karyawan WHERE statusAktif = 1")
    fun observeActiveCount(): Flow<Int>

    @Query("SELECT * FROM karyawan WHERE syncStatus != 'SYNCED'")
    suspend fun getUnsynced(): List<KaryawanEntity>

    @Query("SELECT * FROM karyawan WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): KaryawanEntity?

    @Query("SELECT * FROM karyawan WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteId(remoteId: String): KaryawanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: KaryawanEntity): Long

    @Update
    suspend fun update(entity: KaryawanEntity)

    @Delete
    suspend fun delete(entity: KaryawanEntity)

    @Query("UPDATE karyawan SET fotoSource = :fotoSource WHERE id = :id")
    suspend fun updateFotoSource(id: Long, fotoSource: String)

    @Query("DELETE FROM karyawan WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("UPDATE karyawan SET syncStatus = :status, remoteId = COALESCE(:remoteId, remoteId), updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateSyncStatus(id: Long, status: String, remoteId: String?, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT COUNT(*) FROM karyawan WHERE syncStatus != 'SYNCED'")
    fun observeUnsyncedCount(): Flow<Int>

    @Transaction
    suspend fun replaceSyncedFromRemote(remoteItems: List<KaryawanEntity>) {
        val existing = getAllNow()
        val existingByRemoteId = existing
            .filter { !it.remoteId.isNullOrBlank() }
            .associateBy { it.remoteId!! }
        val remoteIdsKept = mutableSetOf<String>()

        remoteItems.forEach { incoming ->
            val key = incoming.remoteId
            val old = if (!key.isNullOrBlank()) existingByRemoteId[key] else null
            if (!key.isNullOrBlank()) remoteIdsKept.add(key)

            if (old != null) {
                update(
                    incoming.copy(
                        id = old.id,
                        noHp = old.noHp,
                        tanggalMasuk = old.tanggalMasuk,
                        fotoSource = old.fotoSource,
                        syncStatus = SyncStatus.SYNCED
                    )
                )
            } else {
                insert(incoming.copy(id = 0L, syncStatus = SyncStatus.SYNCED))
            }
        }

        val staleSyncedIds = existing
            .filter { it.syncStatus == SyncStatus.SYNCED && (it.remoteId.isNullOrBlank() || it.remoteId !in remoteIdsKept) }
            .map { it.id }
        if (staleSyncedIds.isNotEmpty()) {
            deleteByIds(staleSyncedIds)
        }
    }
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

@Dao
interface NewsDao {
    @Query("SELECT * FROM news ORDER BY dateSort DESC, id DESC")
    fun observeAll(): Flow<List<NewsEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<NewsEntity>)

    @Query("DELETE FROM news")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(items: List<NewsEntity>) {
        clearAll()
        if (items.isNotEmpty()) {
            insertAll(items)
        }
    }
}

@Dao
interface UserDashboardSummaryDao {
    @Query("SELECT * FROM user_dashboard_summary WHERE uidKry = :uidKry LIMIT 1")
    fun observeByUser(uidKry: String): Flow<UserDashboardSummaryEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(entity: UserDashboardSummaryEntity)

    @Query("DELETE FROM user_dashboard_summary")
    suspend fun clearAll()
}

@Dao
interface SimpananDetailDao {
    @Query("SELECT * FROM simpanan_detail WHERE uidKry = :uidKry ORDER BY tipeSimpanan ASC, tanggalSort ASC, uid ASC")
    fun observeByUser(uidKry: String): Flow<List<SimpananDetailEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<SimpananDetailEntity>)

    @Query("DELETE FROM simpanan_detail WHERE uidKry = :uidKry")
    suspend fun deleteByUser(uidKry: String)

    @Transaction
    suspend fun replaceForUser(uidKry: String, items: List<SimpananDetailEntity>) {
        deleteByUser(uidKry)
        if (items.isNotEmpty()) {
            insertAll(items)
        }
    }
}

@Dao
interface PeriodeKspDao {
    @Query("SELECT * FROM periode_ksp ORDER BY wk DESC")
    fun observeAll(): Flow<List<PeriodeKspEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<PeriodeKspEntity>)

    @Query("DELETE FROM periode_ksp")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(items: List<PeriodeKspEntity>) {
        clearAll()
        if (items.isNotEmpty()) {
            insertAll(items)
        }
    }
}

@Dao
interface PinjamanDetailDao {
    @Query("SELECT * FROM pinjaman_detail WHERE uidKry = :uidKry ORDER BY paket ASC, tanggalSort ASC, uid ASC")
    fun observeByUser(uidKry: String): Flow<List<PinjamanDetailEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<PinjamanDetailEntity>)

    @Query("DELETE FROM pinjaman_detail WHERE uidKry = :uidKry")
    suspend fun deleteByUser(uidKry: String)

    @Transaction
    suspend fun replaceForUser(uidKry: String, items: List<PinjamanDetailEntity>) {
        deleteByUser(uidKry)
        if (items.isNotEmpty()) {
            insertAll(items)
        }
    }
}

@Dao
interface AngsuranDetailDao {
    @Query("SELECT * FROM angsuran_detail WHERE uidKry = :uidKry ORDER BY paket ASC, uidPinjaman ASC, tanggalSort ASC, uid ASC")
    fun observeByUser(uidKry: String): Flow<List<AngsuranDetailEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<AngsuranDetailEntity>)

    @Query("DELETE FROM angsuran_detail WHERE uidKry = :uidKry")
    suspend fun deleteByUser(uidKry: String)

    @Transaction
    suspend fun replaceForUser(uidKry: String, items: List<AngsuranDetailEntity>) {
        deleteByUser(uidKry)
        if (items.isNotEmpty()) {
            insertAll(items)
        }
    }
}

@Dao
interface PengambilanDetailDao {
    @Query("SELECT * FROM pengambilan_detail WHERE uidKry = :uidKry ORDER BY tipeSimpanan ASC, tanggalSort ASC, uid ASC")
    fun observeByUser(uidKry: String): Flow<List<PengambilanDetailEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<PengambilanDetailEntity>)

    @Query("DELETE FROM pengambilan_detail WHERE uidKry = :uidKry")
    suspend fun deleteByUser(uidKry: String)

    @Transaction
    suspend fun replaceForUser(uidKry: String, items: List<PengambilanDetailEntity>) {
        deleteByUser(uidKry)
        if (items.isNotEmpty()) {
            insertAll(items)
        }
    }
}

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile WHERE userId = :userId LIMIT 1")
    fun observeByUserId(userId: String): Flow<UserProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(entity: UserProfileEntity)

    @Query("DELETE FROM user_profile")
    suspend fun clearAll()
}
