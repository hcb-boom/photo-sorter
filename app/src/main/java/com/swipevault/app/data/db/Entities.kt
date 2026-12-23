package com.swipevault.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "media_decisions")
data class MediaDecisionEntity(
    @PrimaryKey val mediaId: Long,
    val decision: String, // KEPT, TRASH_QUEUED, SKIPPED
    val updatedAtMs: Long,
    val sizeBytes: Long
)

@Entity(tableName = "media_analysis")
data class MediaAnalysisEntity(
    @PrimaryKey val mediaId: Long,
    val sizeBytes: Long,
    val dateModifiedSec: Long,
    val dHash: Long,
    val fastSha256: String,
    val sharpnessScore: Float,
    val brightnessScore: Float,
    val isBlurry: Boolean,
    val isTooDarkOrBright: Boolean,
    val analyzedAtMs: Long
)

@Entity(tableName = "cleanup_history")
data class CleanupHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val itemsDeleted: Int,
    val bytesFreed: Long
)
