package com.swipevault.app.data.model

data class MonthSummary(
    val monthKey: String,
    val displayTitle: String,
    val totalCount: Int,
    val reviewedCount: Int,
    val totalBytes: Long,
    val coverItem: MediaItem?
) {
    val remainingCount: Int get() = (totalCount - reviewedCount).coerceAtLeast(0)
    val progress: Float get() = if (totalCount == 0) 1f else reviewedCount.toFloat() / totalCount.toFloat()
}

data class AlbumSummary(
    val bucketId: String,
    val name: String,
    val relativePath: String,
    val totalCount: Int,
    val reviewedCount: Int,
    val totalBytes: Long,
    val coverItem: MediaItem?
) {
    val remainingCount: Int get() = (totalCount - reviewedCount).coerceAtLeast(0)
    val progress: Float get() = if (totalCount == 0) 1f else reviewedCount.toFloat() / totalCount.toFloat()
}

data class DuplicateGroup(
    val groupId: String,
    val reason: String, // "Exact Duplicate", "Near Duplicate", "Burst Sequence"
    val items: List<MediaItem>,
    val recommendedKeepId: Long,
    val sharpnessById: Map<Long, Float>,
    val potentialSavingsBytes: Long
)

data class StorageStats(
    val lifetimeBytesFreed: Long,
    val lifetimeItemsDeleted: Int,
    val totalMediaCount: Int,
    val totalMediaBytes: Long,
    val totalReviewedCount: Int,
    val pendingTrashCount: Int,
    val pendingTrashBytes: Long,
    val videoBytes: Long,
    val photoBytes: Long,
    val topAlbumsBySize: List<AlbumSummary>
)

data class ExifDetails(
    val fileName: String,
    val filePath: String,
    val sizeFormatted: String,
    val resolution: String,
    val mimeType: String,
    val dateTaken: String,
    val cameraModel: String?,
    val aperture: String?,
    val shutterSpeed: String?,
    val iso: String?,
    val focalLength: String?,
    val gpsCoordinates: String?,
    val durationFormatted: String?
)

data class ScanProgress(
    val isScanning: Boolean = false,
    val scannedCount: Int = 0,
    val totalCount: Int = 0,
    val statusText: String = ""
) {
    val fraction: Float get() = if (totalCount <= 0) 0f else (scannedCount.toFloat() / totalCount).coerceIn(0f, 1f)
}
