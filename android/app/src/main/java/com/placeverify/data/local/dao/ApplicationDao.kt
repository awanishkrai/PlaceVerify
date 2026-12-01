package com.placeverify.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.placeverify.data.local.entities.ApplicationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ApplicationDao {

    @Query("SELECT * FROM applications WHERE pendingAction != 'DELETE' ORDER BY updatedAt DESC")
    fun getAllVisibleFlow(): Flow<List<ApplicationEntity>>

    @Query("SELECT * FROM applications WHERE pendingAction != 'DELETE' ORDER BY updatedAt DESC")
    suspend fun getAllVisible(): List<ApplicationEntity>

    @Query("SELECT * FROM applications WHERE pendingAction != 'DELETE' AND status = :status ORDER BY updatedAt DESC")
    suspend fun getByStatusVisible(status: String): List<ApplicationEntity>

    @Query("SELECT * FROM applications WHERE postId = :postId AND pendingAction != 'DELETE' LIMIT 1")
    fun observeByPostIdFlow(postId: String): Flow<ApplicationEntity?>

    @Query("SELECT * FROM applications WHERE postId = :postId LIMIT 1")
    suspend fun getByPostId(postId: String): ApplicationEntity?

    @Query("SELECT * FROM applications WHERE pendingAction != 'NONE'")
    suspend fun getPendingSyncEntries(): List<ApplicationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ApplicationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ApplicationEntity>)

    @Query("DELETE FROM applications WHERE postId = :postId")
    suspend fun deleteByPostId(postId: String)

    @Query("DELETE FROM applications WHERE pendingAction = 'NONE' AND postId NOT IN (:activePostIds)")
    suspend fun deleteSyncedNotIn(activePostIds: List<String>)

    @Query("DELETE FROM applications WHERE pendingAction = 'NONE'")
    suspend fun deleteAllSynced()

    @Query("DELETE FROM applications WHERE pendingAction = 'NONE' AND status = :status AND postId NOT IN (:activePostIds)")
    suspend fun deleteSyncedForStatusNotIn(status: String, activePostIds: List<String>)

    @Query("DELETE FROM applications WHERE pendingAction = 'NONE' AND status = :status")
    suspend fun deleteAllSyncedForStatus(status: String)
}
