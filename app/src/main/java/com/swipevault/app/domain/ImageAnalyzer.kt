package com.swipevault.app.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.swipevault.app.data.db.MediaAnalysisEntity
import com.swipevault.app.data.model.DuplicateGroup
import com.swipevault.app.data.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * 100% offline on-device image analyzer:
 * - Fast partial+size SHA-256 for exact duplicates
 * - 64-bit Difference Hash (dHash) for visually near-identical photos & bursts
 * - Laplacian variance sharpness metric for blurry photo detection & best-shot ranking
 * - Mean luminance metric for dark / pocket / overexposed shot detection
 */
class ImageAnalyzer(private val context: Context) {

    companion object {
        const val BLUR_THRESHOLD = 42f
        const val DARK_LUMINANCE_THRESHOLD = 28f
        const val OVEREXPOSED_LUMINANCE_THRESHOLD = 236f
        const val NEAR_DUPLICATE_HAMMING_MAX = 6
        const val BURST_HAMMING_MAX = 14
        const val BURST_WINDOW_MS = 4_500L
    }

    suspend fun analyzePhoto(item: MediaItem): MediaAnalysisEntity? = withContext(Dispatchers.Default) {
        if (item.isVideo) return@withContext null

        val fastHash = computeFastSha256(item)
        val bitmap = decodeSmallBitmap(item, maxDim = 160) ?: return@withContext null
        try {
            val dHash = computeDHash(bitmap)
            val (sharpness, brightness) = computeSharpnessAndBrightness(bitmap)
            val isBlurry = sharpness < BLUR_THRESHOLD
            val isTooDarkOrBright = brightness < DARK_LUMINANCE_THRESHOLD ||
                brightness > OVEREXPOSED_LUMINANCE_THRESHOLD

            MediaAnalysisEntity(
                mediaId = item.id,
                sizeBytes = item.sizeBytes,
                dateModifiedSec = item.dateAddedSec,
                dHash = dHash,
                fastSha256 = fastHash,
                sharpnessScore = sharpness,
                brightnessScore = brightness,
                isBlurry = isBlurry,
                isTooDarkOrBright = isTooDarkOrBright,
                analyzedAtMs = System.currentTimeMillis()
            )
        } finally {
            bitmap.recycle()
        }
    }

    fun buildDuplicateGroups(
        items: List<MediaItem>,
        analysisById: Map<Long, MediaAnalysisEntity>
    ): List<DuplicateGroup> {
        val photos = items.filter { !it.isVideo && analysisById.containsKey(it.id) }
        if (photos.size < 2) return emptyList()

        val parent = IntArray(photos.size) { it }
        val groupReason = HashMap<Int, String>()

        fun find(x: Int): Int {
            var cur = x
            while (parent[cur] != cur) {
                parent[cur] = parent[parent[cur]]
                cur = parent[cur]
            }
            return cur
        }

        fun union(a: Int, b: Int, reason: String) {
            val ra = find(a)
            val rb = find(b)
            if (ra != rb) {
                parent[rb] = ra
                if (groupReason[ra] != "Exact Duplicate") {
                    groupReason[ra] = reason
                }
            }
        }

        // 1) Exact duplicates via fast SHA-256 + identical size
        val byHash = photos.withIndex().groupBy { (_, item) ->
            val a = analysisById[item.id]!!
            "${a.sizeBytes}:${a.fastSha256}"
        }
        for ((_, bucket) in byHash) {
            if (bucket.size > 1) {
                val first = bucket.first().index
                for (i in 1 until bucket.size) {
                    union(first, bucket[i].index, "Exact Duplicate")
                }
            }
        }

        // 2) Burst sequences & near duplicates (sorted chronologically for O(N * W) speed)
        val sortedIndices = photos.indices.sortedByDescending { photos[it].effectiveTimestampMs }
        val windowSize = 35
        for (i in sortedIndices.indices) {
            val idxA = sortedIndices[i]
            val itemA = photos[idxA]
            val analA = analysisById[itemA.id]!!

            val end = min(sortedIndices.size, i + windowSize)
            for (j in (i + 1) until end) {
                val idxB = sortedIndices[j]
                val itemB = photos[idxB]
                val analB = analysisById[itemB.id]!!

                val dist = hammingDistance(analA.dHash, analB.dHash)
                val timeDiff = abs(itemA.effectiveTimestampMs - itemB.effectiveTimestampMs)

                when {
                    dist <= NEAR_DUPLICATE_HAMMING_MAX -> union(idxA, idxB, "Near Duplicate")
                    timeDiff <= BURST_WINDOW_MS && dist <= BURST_HAMMING_MAX -> union(idxA, idxB, "Burst Sequence")
                }
            }
        }

        // Collect clusters of size >= 2
        val clusters = photos.indices.groupBy { find(it) }.filterValues { it.size >= 2 }

        return clusters.map { (root, indices) ->
            val groupItems = indices.map { photos[it] }
                .sortedByDescending { item ->
                    val sharpness = analysisById[item.id]?.sharpnessScore ?: 0f
                    sharpness + (item.width.toLong() * item.height.toLong() / 1_000_000f) * 2f
                }

            val bestItem = groupItems.first()
            val sharpnessMap = groupItems.associate { it.id to (analysisById[it.id]?.sharpnessScore ?: 0f) }
            val savings = groupItems.drop(1).sumOf { it.sizeBytes }

            DuplicateGroup(
                groupId = "grp_${bestItem.id}_${groupItems.size}",
                reason = groupReason[root] ?: "Similar Shots",
                items = groupItems,
                recommendedKeepId = bestItem.id,
                sharpnessById = sharpnessMap,
                potentialSavingsBytes = savings
            )
        }.sortedByDescending { it.potentialSavingsBytes }
    }

    private fun computeFastSha256(item: MediaItem): String {
        return runCatching {
            val md = MessageDigest.getInstance("SHA-256")
            context.contentResolver.openInputStream(item.uri)?.use { stream ->
                val buffer = ByteArray(16 * 1024)
                val read = stream.read(buffer)
                if (read > 0) md.update(buffer, 0, read)
            }
            md.digest().joinToString("") { "%02x".format(it) }
        }.getOrDefault("${item.id}_${item.sizeBytes}")
    }

    private fun decodeSmallBitmap(item: MediaItem, maxDim: Int): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(item.uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) return null

            var sampleSize = 1
            while (max(srcW / sampleSize, srcH / sampleSize) > maxDim * 2) {
                sampleSize *= 2
            }

            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(item.uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return null

            val scale = maxDim.toFloat() / max(decoded.width, decoded.height).coerceAtLeast(1)
            if (scale < 1f) {
                val targetW = (decoded.width * scale).toInt().coerceAtLeast(16)
                val targetH = (decoded.height * scale).toInt().coerceAtLeast(16)
                val scaled = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
                if (scaled != decoded) decoded.recycle()
                scaled
            } else {
                decoded
            }
        }.getOrNull()
    }

    /**
     * 64-bit Difference Hash (dHash): scales to 9x8 grayscale and compares adjacent horizontal pixels.
     */
    private fun computeDHash(bitmap: Bitmap): Long {
        val small = Bitmap.createScaledBitmap(bitmap, 9, 8, true)
        var hash = 0L
        var bit = 0
        try {
            for (y in 0 until 8) {
                for (x in 0 until 8) {
                    val left = luminance(small.getPixel(x, y))
                    val right = luminance(small.getPixel(x + 1, y))
                    if (left > right) {
                        hash = hash or (1L shl bit)
                    }
                    bit++
                }
            }
        } finally {
            if (small != bitmap) small.recycle()
        }
        return hash
    }

    /**
     * Computes Laplacian variance (sharpness) and average luminance (brightness) in a single pass.
     */
    private fun computeSharpnessAndBrightness(bitmap: Bitmap): Pair<Float, Float> {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 4 || h < 4) return 100f to 128f

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val gray = FloatArray(w * h)

        var sumLum = 0.0
        for (i in pixels.indices) {
            val lum = luminance(pixels[i])
            gray[i] = lum
            sumLum += lum
        }
        val meanBrightness = (sumLum / pixels.size).toFloat()

        var lapSum = 0.0
        var lapSqSum = 0.0
        var count = 0
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val c = gray[row + x]
                val lap = (gray[row + x - 1] + gray[row + x + 1] +
                    gray[row - w + x] + gray[row + w + x] - 4f * c).toDouble()
                lapSum += lap
                lapSqSum += lap * lap
                count++
            }
        }
        if (count == 0) return 100f to meanBrightness
        val mean = lapSum / count
        val variance = (lapSqSum / count - mean * mean).coerceAtLeast(0.0)
        return variance.toFloat() to meanBrightness
    }

    private fun luminance(color: Int): Float {
        val r = Color.red(color)
        val g = Color.green(color)
        val b = Color.blue(color)
        return 0.299f * r + 0.587f * g + 0.114f * b
    }

    private fun hammingDistance(a: Long, b: Long): Int {
        return java.lang.Long.bitCount(a xor b)
    }
}
