package com.swipevault.app.data.media

import android.app.PendingIntent
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.swipevault.app.data.model.ExifDetails
import com.swipevault.app.data.model.MediaItem
import com.swipevault.app.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class MediaStoreRepository(private val context: Context) {

    fun hasAllFilesAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    suspend fun loadAllMedia(): List<MediaItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<MediaItem>()
        items.addAll(queryCollection(isVideo = false))
        items.addAll(queryCollection(isVideo = true))
        items.sortedByDescending { it.effectiveTimestampMs }
    }

    private fun queryCollection(isVideo: Boolean): List<MediaItem> {
        val result = mutableListOf<MediaItem>()
        val collection = if (isVideo) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
        }

        val projection = mutableListOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.BUCKET_ID,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.DATE_TAKEN,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.WIDTH,
            MediaStore.MediaColumns.HEIGHT,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.RELATIVE_PATH,
            @Suppress("DEPRECATION")
            MediaStore.MediaColumns.DATA
        )
        if (isVideo) {
            projection.add(MediaStore.Video.VideoColumns.DURATION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projection.add(MediaStore.MediaColumns.IS_FAVORITE)
        }

        val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            "${MediaStore.MediaColumns.SIZE} > 0 AND ${MediaStore.MediaColumns.IS_TRASHED} = 0"
        } else {
            "${MediaStore.MediaColumns.SIZE} > 0"
        }

        context.contentResolver.query(
            collection,
            projection.toTypedArray(),
            selection,
            null,
            "${MediaStore.MediaColumns.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val bucketIdCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.BUCKET_ID)
            val bucketNameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
            val dateTakenCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_TAKEN)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            val widthCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.WIDTH)
            val heightCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.HEIGHT)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
            val relPathCol = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
            @Suppress("DEPRECATION")
            val dataCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
            val durationCol = if (isVideo) cursor.getColumnIndex(MediaStore.Video.VideoColumns.DURATION) else -1
            val favCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                cursor.getColumnIndex(MediaStore.MediaColumns.IS_FAVORITE)
            } else -1

            val baseUri = if (isVideo) {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val uri = ContentUris.withAppendedId(baseUri, id)
                val displayName = cursor.getString(nameCol) ?: "media_$id"
                val bucketId = cursor.getString(bucketIdCol) ?: "unknown"
                val bucketName = cursor.getString(bucketNameCol) ?: "Other"
                val dateAdded = cursor.getLong(dateAddedCol)
                val dateTaken = cursor.getLong(dateTakenCol)
                val size = cursor.getLong(sizeCol)
                val width = cursor.getInt(widthCol)
                val height = cursor.getInt(heightCol)
                val mimeType = cursor.getString(mimeCol) ?: if (isVideo) "video/*" else "image/*"
                val relativePath = if (relPathCol >= 0) cursor.getString(relPathCol) ?: "" else ""
                val filePath = if (dataCol >= 0) cursor.getString(dataCol) else null
                val durationMs = if (durationCol >= 0) cursor.getLong(durationCol) else 0L
                val isFavorite = if (favCol >= 0) cursor.getInt(favCol) == 1 else false

                result.add(
                    MediaItem(
                        id = id,
                        uri = uri,
                        displayName = displayName,
                        relativePath = relativePath,
                        bucketId = bucketId,
                        bucketName = bucketName,
                        dateAddedSec = dateAdded,
                        dateTakenMs = dateTaken,
                        sizeBytes = size,
                        width = width,
                        height = height,
                        durationMs = durationMs,
                        mimeType = mimeType,
                        isVideo = isVideo,
                        isFavorite = isFavorite,
                        filePath = filePath
                    )
                )
            }
        }
        return result
    }

    /**
     * Permanently deletes items immediately via filesystem if All Files Access is granted,
     * or returns a MediaStore PendingIntent on Android 11+ for single-prompt batch delete.
     */
    suspend fun deleteItemsDirectlyIfPermitted(
        items: List<MediaItem>,
        useAllFilesAccess: Boolean
    ): DirectDeleteResult = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext DirectDeleteResult.Completed(emptyList())

        val canDirectDelete = (useAllFilesAccess && hasAllFilesAccess()) ||
            Build.VERSION.SDK_INT < Build.VERSION_CODES.R

        if (canDirectDelete) {
            val deletedIds = mutableListOf<Long>()
            val failedItems = mutableListOf<MediaItem>()
            for (item in items) {
                var removed = false
                if (!item.filePath.isNullOrBlank()) {
                    val file = File(item.filePath)
                    if (file.exists() && file.delete()) {
                        removed = true
                    }
                }
                val rows = runCatching { context.contentResolver.delete(item.uri, null, null) }.getOrDefault(0)
                if (removed || rows > 0) {
                    deletedIds.add(item.id)
                } else {
                    failedItems.add(item)
                }
            }
            if (failedItems.isEmpty() || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                return@withContext DirectDeleteResult.Completed(deletedIds)
            }
            val pendingIntent = MediaStore.createDeleteRequest(
                context.contentResolver,
                failedItems.map { it.uri }
            )
            return@withContext DirectDeleteResult.NeedsSystemConfirmation(pendingIntent, deletedIds)
        }

        val pendingIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            MediaStore.createDeleteRequest(context.contentResolver, items.map { it.uri })
        } else {
            null
        }
        if (pendingIntent != null) {
            DirectDeleteResult.NeedsSystemConfirmation(pendingIntent, emptyList())
        } else {
            DirectDeleteResult.Completed(emptyList())
        }
    }

    fun createFavoritePendingIntent(item: MediaItem, favorite: Boolean): PendingIntent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            MediaStore.createFavoriteRequest(context.contentResolver, listOf(item.uri), favorite)
        } else {
            null
        }
    }

    /**
     * Moves a photo or video to a target album folder under Pictures/<albumName> or Movies/<albumName>.
     * Uses instant filesystem move when All Files Access is granted; otherwise copies via MediaStore
     * and returns a PendingIntent to delete the original source item cleanly.
     */
    suspend fun moveItemToAlbum(
        item: MediaItem,
        targetAlbumName: String,
        useAllFilesAccess: Boolean
    ): MoveAlbumResult = withContext(Dispatchers.IO) {
        val sanitizedAlbum = targetAlbumName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
        if (sanitizedAlbum.isEmpty()) return@withContext MoveAlbumResult.Error("Invalid album name")

        val baseDirName = if (item.isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
        val targetRelativePath = "$baseDirName/$sanitizedAlbum/"

        // Fast path: All Files Access enables instant zero-popup filesystem move
        if (useAllFilesAccess && hasAllFilesAccess() && !item.filePath.isNullOrBlank()) {
            val sourceFile = File(item.filePath)
            if (sourceFile.exists()) {
                val targetDir = File(Environment.getExternalStoragePublicDirectory(baseDirName), sanitizedAlbum)
                if (!targetDir.exists()) targetDir.mkdirs()
                val destFile = resolveUniqueFile(targetDir, sourceFile.name)
                val moved = sourceFile.renameTo(destFile) || run {
                    sourceFile.copyTo(destFile, overwrite = false)
                    sourceFile.delete()
                }
                if (moved) {
                    runCatching { context.contentResolver.delete(item.uri, null, null) }
                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(destFile.absolutePath),
                        arrayOf(item.mimeType),
                        null
                    )
                    return@withContext MoveAlbumResult.MovedInstantly(sanitizedAlbum)
                }
            }
        }

        // Standard Scoped Storage path: copy into target album via MediaStore, then ask system to delete source
        val collection = if (item.isVideo) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, item.displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, targetRelativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val insertedUri = context.contentResolver.insert(collection, values)
            ?: return@withContext MoveAlbumResult.Error("Could not create destination entry")

        try {
            context.contentResolver.openInputStream(item.uri)?.use { input ->
                context.contentResolver.openOutputStream(insertedUri)?.use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext MoveAlbumResult.Error("Could not read original file")

            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            context.contentResolver.update(insertedUri, values, null, null)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val deleteOriginalIntent = MediaStore.createDeleteRequest(
                    context.contentResolver,
                    listOf(item.uri)
                )
                MoveAlbumResult.CopiedNeedsOriginalDelete(sanitizedAlbum, deleteOriginalIntent)
            } else {
                runCatching { context.contentResolver.delete(item.uri, null, null) }
                MoveAlbumResult.MovedInstantly(sanitizedAlbum)
            }
        } catch (e: Exception) {
            runCatching { context.contentResolver.delete(insertedUri, null, null) }
            MoveAlbumResult.Error(e.message ?: "Failed to move file")
        }
    }

    suspend fun loadExifDetails(item: MediaItem): ExifDetails = withContext(Dispatchers.IO) {
        var cameraModel: String? = null
        var aperture: String? = null
        var shutterSpeed: String? = null
        var iso: String? = null
        var focalLength: String? = null
        var gpsCoordinates: String? = null

        if (!item.isVideo) {
            runCatching {
                val queryUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    runCatching { MediaStore.setRequireOriginal(item.uri) }.getOrDefault(item.uri)
                } else {
                    item.uri
                }
                context.contentResolver.openInputStream(queryUri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim()
                    val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim()
                    cameraModel = listOfNotNull(make, model)
                        .distinct()
                        .joinToString(" ")
                        .ifBlank { null }

                    aperture = exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.let { "f/$it" }
                    shutterSpeed = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.toDoubleOrNull()?.let { sec ->
                        if (sec >= 1.0) "${sec}s" else "1/${(1.0 / sec).toInt()}s"
                    }
                    iso = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)?.let { "ISO $it" }
                    focalLength = exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, -1.0)
                        .takeIf { it > 0.0 }
                        ?.let { String.format("%.1f mm", it) }

                    val latLong = exif.latLong
                    if (latLong != null) {
                        gpsCoordinates = String.format("%.5f, %.5f", latLong[0], latLong[1])
                    }
                }
            }
        }

        val resolution = if (item.width > 0 && item.height > 0) {
            "${item.width} × ${item.height}"
        } else {
            "Unknown"
        }

        ExifDetails(
            fileName = item.displayName,
            filePath = item.filePath ?: "${item.relativePath}${item.displayName}",
            sizeFormatted = FormatUtils.formatBytes(item.sizeBytes),
            resolution = resolution,
            mimeType = item.mimeType,
            dateTaken = FormatUtils.formatDateTime(item.effectiveTimestampMs),
            cameraModel = cameraModel,
            aperture = aperture,
            shutterSpeed = shutterSpeed,
            iso = iso,
            focalLength = focalLength,
            gpsCoordinates = gpsCoordinates,
            durationFormatted = if (item.isVideo) FormatUtils.formatDuration(item.durationMs) else null
        )
    }

    private fun resolveUniqueFile(dir: File, originalName: String): File {
        var candidate = File(dir, originalName)
        if (!candidate.exists()) return candidate
        val base = originalName.substringBeforeLast('.', originalName)
        val ext = originalName.substringAfterLast('.', "")
        var index = 1
        while (candidate.exists()) {
            val name = if (ext.isEmpty()) "${base}_$index" else "${base}_$index.$ext"
            candidate = File(dir, name)
            index++
        }
        return candidate
    }
}

sealed class DirectDeleteResult {
    data class Completed(val deletedIds: List<Long>) : DirectDeleteResult()
    data class NeedsSystemConfirmation(
        val pendingIntent: PendingIntent,
        val alreadyDeletedIds: List<Long>
    ) : DirectDeleteResult()
}

sealed class MoveAlbumResult {
    data class MovedInstantly(val albumName: String) : MoveAlbumResult()
    data class CopiedNeedsOriginalDelete(
        val albumName: String,
        val deleteOriginalIntent: PendingIntent
    ) : MoveAlbumResult()
    data class Error(val message: String) : MoveAlbumResult()
}
