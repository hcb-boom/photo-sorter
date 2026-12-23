package com.swipevault.app.domain

import com.swipevault.app.data.db.MediaAnalysisEntity
import com.swipevault.app.data.db.MediaDecisionEntity
import com.swipevault.app.data.model.AppSettings
import com.swipevault.app.data.model.DeckSource
import com.swipevault.app.data.model.MediaDecision
import com.swipevault.app.data.model.MediaItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object SmartRulesEngine {

    fun filterForDeck(
        allMedia: List<MediaItem>,
        decisions: Map<Long, MediaDecisionEntity>,
        analysis: Map<Long, MediaAnalysisEntity>,
        source: DeckSource,
        settings: AppSettings
    ): List<MediaItem> {
        fun isUnsorted(item: MediaItem): Boolean {
            val d = decisions[item.id]?.decision
            return d == null
        }

        val nowMs = System.currentTimeMillis()
        val screenshotCutoffMs = nowMs - TimeUnit.DAYS.toMillis(settings.screenshotAgeDays.toLong())
        val largeVideoBytes = settings.largeVideoMb.toLong() * 1024L * 1024L
        val largeFileBytes = settings.largeFileMb.toLong() * 1024L * 1024L

        return when (source) {
            is DeckSource.AllUnsorted -> {
                allMedia.filter(::isUnsorted)
            }

            is DeckSource.ByMonth -> {
                allMedia.filter { it.monthKey == source.monthKey && isUnsorted(it) }
            }

            is DeckSource.ByAlbum -> {
                allMedia.filter { it.bucketId == source.bucketId && isUnsorted(it) }
            }

            is DeckSource.LargestFiles -> {
                allMedia
                    .filter { isUnsorted(it) && it.sizeBytes >= largeFileBytes }
                    .ifEmpty { allMedia.filter(::isUnsorted) }
                    .sortedByDescending { it.sizeBytes }
            }

            is DeckSource.Screenshots -> {
                allMedia.filter { it.isScreenshot && isUnsorted(it) }
            }

            is DeckSource.OldScreenshots -> {
                allMedia.filter {
                    it.isScreenshot && it.effectiveTimestampMs <= screenshotCutoffMs && isUnsorted(it)
                }
            }

            is DeckSource.LargeVideos -> {
                allMedia
                    .filter { it.isVideo && it.sizeBytes >= largeVideoBytes && isUnsorted(it) }
                    .sortedByDescending { it.sizeBytes }
            }

            is DeckSource.BlurryShots -> {
                allMedia
                    .filter { item ->
                        isUnsorted(item) && analysis[item.id]?.let { it.isBlurry || it.isTooDarkOrBright } == true
                    }
                    .sortedBy { analysis[it.id]?.sharpnessScore ?: Float.MAX_VALUE }
            }

            is DeckSource.RandomShuffle -> {
                allMedia.filter(::isUnsorted).shuffled()
            }

            is DeckSource.OnThisDay -> {
                val today = LocalDate.now()
                allMedia.filter { item ->
                    val date = Instant.ofEpochMilli(item.effectiveTimestampMs)
                        .atZone(ZoneId.systemDefault())
                        .toLocalDate()
                    date.month == today.month && date.dayOfMonth == today.dayOfMonth && isUnsorted(item)
                }
            }

            is DeckSource.SkippedItems -> {
                allMedia.filter { decisions[it.id]?.decision == MediaDecision.SKIPPED.name }
            }
        }
    }

    fun countForSmartDeck(
        allMedia: List<MediaItem>,
        decisions: Map<Long, MediaDecisionEntity>,
        analysis: Map<Long, MediaAnalysisEntity>,
        source: DeckSource,
        settings: AppSettings
    ): Int = filterForDeck(allMedia, decisions, analysis, source, settings).size
}
