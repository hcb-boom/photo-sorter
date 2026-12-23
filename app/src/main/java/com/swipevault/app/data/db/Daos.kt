package com.swipevault.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaDecisionDao {
    @Query("SELECT * FROM media_decisions")
    fun observeAllDecisions(): Flow<List<MediaDecisionEntity>>

    @Query("SELECT * FROM media_decisions WHERE decision = 'TRASH_QUEUED' ORDER BY updatedAtMs DESC")
    fun observeTrashQueue(): Flow<List<MediaDecisionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(decision: MediaDecisionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(decisions: List<MediaDecisionEntity>)

    @Query("DELETE FROM media_decisions WHERE mediaId = :mediaId")
    suspend fun deleteById(mediaId: Long)

    @Query("DELETE FROM media_decisions WHERE mediaId IN (:mediaIds)")
    suspend fun deleteByIds(mediaIds: List<Long>)

    @Query("DELETE FROM media_decisions WHERE decision = 'TRASH_QUEUED'")
    suspend fun clearTrashQueue()

    @Query("DELETE FROM media_decisions WHERE decision = 'KEPT' OR decision = 'SKIPPED'")
    suspend fun resetReviewedHistory()

    @Query("DELETE FROM media_decisions")
    suspend fun clearAll()
}

@Dao
interface MediaAnalysisDao {
    @Query("SELECT * FROM media_analysis")
    fun observeAllAnalysis(): Flow<List<MediaAnalysisEntity>>

    @Query("SELECT * FROM media_analysis")
    suspend fun getAllAnalysis(): List<MediaAnalysisEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<MediaAnalysisEntity>)

    @Query("DELETE FROM media_analysis WHERE mediaId IN (:mediaIds)")
    suspend fun deleteByIds(mediaIds: List<Long>)

    @Query("DELETE FROM media_analysis")
    suspend fun clearAll()
}

@Dao
interface CleanupHistoryDao {
    @Query("SELECT COALESCE(SUM(bytesFreed), 0) FROM cleanup_history")
    fun observeTotalBytesFreed(): Flow<Long>

    @Query("SELECT COALESCE(SUM(itemsDeleted), 0) FROM cleanup_history")
    fun observeTotalItemsDeleted(): Flow<Int>

    @Insert
    suspend fun insert(entry: CleanupHistoryEntity)
}
