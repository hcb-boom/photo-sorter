package com.swipevault.app.data.model

import android.net.Uri
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val relativePath: String,
    val bucketId: String,
    val bucketName: String,
    val dateAddedSec: Long,
    val dateTakenMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val mimeType: String,
    val isVideo: Boolean,
    val isFavorite: Boolean,
    val filePath: String?
) {
    val effectiveTimestampMs: Long
        get() = if (dateTakenMs > 0L) dateTakenMs else dateAddedSec * 1000L

    val yearMonth: YearMonth
        get() = Instant.ofEpochMilli(effectiveTimestampMs)
            .atZone(ZoneId.systemDefault())
            .let { YearMonth.of(it.year, it.month) }

    val monthKey: String
        get() = yearMonth.toString() // e.g., "2026-12"

    val formattedMonth: String
        get() = yearMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))

    val isScreenshot: Boolean
        get() {
            val lowerBucket = bucketName.lowercase(Locale.getDefault())
            val lowerPath = relativePath.lowercase(Locale.getDefault())
            val lowerName = displayName.lowercase(Locale.getDefault())
            return lowerBucket.contains("screenshot") ||
                lowerPath.contains("screenshot") ||
                lowerName.startsWith("screenshot")
        }
}
