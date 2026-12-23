package com.swipevault.app.ui.viewmodel

import android.app.PendingIntent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.swipevault.app.AppContainer
import com.swipevault.app.data.db.CleanupHistoryEntity
import com.swipevault.app.data.db.MediaAnalysisEntity
import com.swipevault.app.data.db.MediaDecisionEntity
import com.swipevault.app.data.media.DirectDeleteResult
import com.swipevault.app.data.media.MoveAlbumResult
import com.swipevault.app.data.model.AccentPreset
import com.swipevault.app.data.model.AlbumSummary
import com.swipevault.app.data.model.AppSettings
import com.swipevault.app.data.model.BackgroundStyle
import com.swipevault.app.data.model.DeckSource
import com.swipevault.app.data.model.DuplicateGroup
import com.swipevault.app.data.model.ExifDetails
import com.swipevault.app.data.model.MediaDecision
import com.swipevault.app.data.model.MediaItem
import com.swipevault.app.data.model.MonthSummary
import com.swipevault.app.data.model.ScanProgress
import com.swipevault.app.data.model.StorageStats
import com.swipevault.app.data.model.SwipeAction
import com.swipevault.app.data.model.SwipeDirection
import com.swipevault.app.data.model.ThemeMode
import com.swipevault.app.domain.SmartRulesEngine
import com.swipevault.app.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class UndoEntry(
    val item: MediaItem,
    val previousDecision: MediaDecisionEntity?
)

sealed class UiEvent {
    data class Snackbar(val message: String) : UiEvent()
    data class LaunchIntentSender(val pendingIntent: PendingIntent, val requestType: PendingRequestType) : UiEvent()
    data class OpenAlbumPickerForItem(val item: MediaItem) : UiEvent()
}

enum class PendingRequestType {
    BATCH_DELETE,
    FAVORITE,
    MOVE_DELETE_ORIGINAL
}

class MainViewModel(private val container: AppContainer) : ViewModel() {

    private val decisionDao = container.database.mediaDecisionDao()
    private val analysisDao = container.database.mediaAnalysisDao()
    private val historyDao = container.database.cleanupHistoryDao()
    private val mediaRepo = container.mediaRepository
    private val settingsRepo = container.settingsRepository
    private val analyzer = container.imageAnalyzer

    val settings: StateFlow<AppSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val _allMedia = MutableStateFlow<List<MediaItem>>(emptyList())
    val allMedia: StateFlow<List<MediaItem>> = _allMedia.asStateFlow()

    private val _isLoadingMedia = MutableStateFlow(false)
    val isLoadingMedia: StateFlow<Boolean> = _isLoadingMedia.asStateFlow()

    private val _hasAllFilesAccess = MutableStateFlow(mediaRepo.hasAllFilesAccess())
    val hasAllFilesAccess: StateFlow<Boolean> = _hasAllFilesAccess.asStateFlow()

    val decisionsMap: StateFlow<Map<Long, MediaDecisionEntity>> = decisionDao.observeAllDecisions()
        .combine(MutableStateFlow(Unit)) { list, _ -> list.associateBy { it.mediaId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val analysisMap: StateFlow<Map<Long, MediaAnalysisEntity>> = analysisDao.observeAllAnalysis()
        .combine(MutableStateFlow(Unit)) { list, _ -> list.associateBy { it.mediaId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _scanProgress = MutableStateFlow(ScanProgress())
    val scanProgress: StateFlow<ScanProgress> = _scanProgress.asStateFlow()

    private val _activeDeckSource = MutableStateFlow<DeckSource>(DeckSource.AllUnsorted)
    val activeDeckSource: StateFlow<DeckSource> = _activeDeckSource.asStateFlow()

    private val _deckItems = MutableStateFlow<List<MediaItem>>(emptyList())
    val deckItems: StateFlow<List<MediaItem>> = _deckItems.asStateFlow()

    private val _deckInitialCount = MutableStateFlow(0)
    val deckInitialCount: StateFlow<Int> = _deckInitialCount.asStateFlow()

    private val _undoStack = MutableStateFlow<List<UndoEntry>>(emptyList())
    val undoStack: StateFlow<List<UndoEntry>> = _undoStack.asStateFlow()

    private val _selectedExif = MutableStateFlow<ExifDetails?>(null)
    val selectedExif: StateFlow<ExifDetails?> = _selectedExif.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private var pendingDeleteItems: List<MediaItem> = emptyList()
    private var scanJob: Job? = null

    val trashQueue: StateFlow<List<MediaItem>> = combine(
        _allMedia,
        decisionsMap
    ) { media, decisions ->
        val trashIds = decisions.values
            .filter { it.decision == MediaDecision.TRASH_QUEUED.name }
            .sortedByDescending { it.updatedAtMs }
            .map { it.mediaId }
        val byId = media.associateBy { it.id }
        trashIds.mapNotNull { byId[it] }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val monthSummaries: StateFlow<List<MonthSummary>> = combine(
        _allMedia,
        decisionsMap
    ) { media, decisions ->
        media.groupBy { it.monthKey }
            .map { (monthKey, items) ->
                val reviewed = items.count { decisions.containsKey(it.id) }
                MonthSummary(
                    monthKey = monthKey,
                    displayTitle = items.first().formattedMonth,
                    totalCount = items.size,
                    reviewedCount = reviewed,
                    totalBytes = items.sumOf { it.sizeBytes },
                    coverItem = items.firstOrNull { !decisions.containsKey(it.id) } ?: items.firstOrNull()
                )
            }
            .sortedByDescending { it.monthKey }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val albumSummaries: StateFlow<List<AlbumSummary>> = combine(
        _allMedia,
        decisionsMap
    ) { media, decisions ->
        media.groupBy { it.bucketId }
            .map { (bucketId, items) ->
                val first = items.first()
                val reviewed = items.count { decisions.containsKey(it.id) }
                AlbumSummary(
                    bucketId = bucketId,
                    name = first.bucketName,
                    relativePath = first.relativePath,
                    totalCount = items.size,
                    reviewedCount = reviewed,
                    totalBytes = items.sumOf { it.sizeBytes },
                    coverItem = items.firstOrNull { !decisions.containsKey(it.id) } ?: first
                )
            }
            .sortedByDescending { it.totalBytes }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val duplicateGroups: StateFlow<List<DuplicateGroup>> = combine(
        _allMedia,
        decisionsMap,
        analysisMap
    ) { media, decisions, analysis ->
        val activeMedia = media.filter { decisions[it.id]?.decision != MediaDecision.TRASH_QUEUED.name }
        analyzer.buildDuplicateGroups(activeMedia, analysis)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val storageStats: StateFlow<StorageStats> = combine(
        _allMedia,
        decisionsMap,
        trashQueue,
        albumSummaries,
        combine(
            historyDao.observeTotalBytesFreed(),
            historyDao.observeTotalItemsDeleted()
        ) { bytes, items -> bytes to items }
    ) { media, decisions, trash, albums, history ->
        StorageStats(
            lifetimeBytesFreed = history.first,
            lifetimeItemsDeleted = history.second,
            totalMediaCount = media.size,
            totalMediaBytes = media.sumOf { it.sizeBytes },
            totalReviewedCount = decisions.size,
            pendingTrashCount = trash.size,
            pendingTrashBytes = trash.sumOf { it.sizeBytes },
            videoBytes = media.filter { it.isVideo }.sumOf { it.sizeBytes },
            photoBytes = media.filter { !it.isVideo }.sumOf { it.sizeBytes },
            topAlbumsBySize = albums.take(6)
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        StorageStats(0, 0, 0, 0, 0, 0, 0, 0, 0, emptyList())
    )

    fun refreshAllFilesAccessStatus() {
        _hasAllFilesAccess.value = mediaRepo.hasAllFilesAccess()
    }

    fun refreshMedia() {
        viewModelScope.launch {
            _isLoadingMedia.value = true
            _hasAllFilesAccess.value = mediaRepo.hasAllFilesAccess()
            val loaded = mediaRepo.loadAllMedia()
            _allMedia.value = loaded
            _isLoadingMedia.value = false
        }
    }

    fun openDeck(source: DeckSource) {
        _activeDeckSource.value = source
        val filtered = SmartRulesEngine.filterForDeck(
            allMedia = _allMedia.value,
            decisions = decisionsMap.value,
            analysis = analysisMap.value,
            source = source,
            settings = settings.value
        )
        _deckItems.value = filtered
        _deckInitialCount.value = filtered.size
        _undoStack.value = emptyList()
    }

    fun getSmartDeckCount(source: DeckSource): Int {
        return SmartRulesEngine.countForSmartDeck(
            allMedia = _allMedia.value,
            decisions = decisionsMap.value,
            analysis = analysisMap.value,
            source = source,
            settings = settings.value
        )
    }

    fun handleSwipeDirection(item: MediaItem, direction: SwipeDirection) {
        val action = settings.value.actionFor(direction)
        performSwipeAction(item, action)
    }

    fun performSwipeAction(item: MediaItem, action: SwipeAction) {
        when (action) {
            SwipeAction.TRASH -> recordDecision(item, MediaDecision.TRASH_QUEUED)
            SwipeAction.KEEP -> recordDecision(item, MediaDecision.KEPT)
            SwipeAction.SKIP -> recordDecision(item, MediaDecision.SKIPPED)
            SwipeAction.FAVORITE -> {
                recordDecision(item, MediaDecision.KEPT)
                val intent = mediaRepo.createFavoritePendingIntent(item, true)
                if (intent != null) {
                    _events.tryEmit(UiEvent.LaunchIntentSender(intent, PendingRequestType.FAVORITE))
                } else {
                    _events.tryEmit(UiEvent.Snackbar("Marked as kept & favorite"))
                }
            }
            SwipeAction.MOVE_ALBUM -> {
                _events.tryEmit(UiEvent.OpenAlbumPickerForItem(item))
            }
        }
    }

    private fun recordDecision(item: MediaItem, decision: MediaDecision) {
        val prev = decisionsMap.value[item.id]
        _undoStack.value = (_undoStack.value + UndoEntry(item, prev)).takeLast(30)
        _deckItems.value = _deckItems.value.filterNot { it.id == item.id }

        viewModelScope.launch {
            decisionDao.upsert(
                MediaDecisionEntity(
                    mediaId = item.id,
                    decision = decision.name,
                    updatedAtMs = System.currentTimeMillis(),
                    sizeBytes = item.sizeBytes
                )
            )
        }
    }

    fun undoLastSwipe() {
        val stack = _undoStack.value
        if (stack.isEmpty()) return
        val last = stack.last()
        _undoStack.value = stack.dropLast(1)
        _deckItems.value = listOf(last.item) + _deckItems.value

        viewModelScope.launch {
            if (last.previousDecision == null) {
                decisionDao.deleteById(last.item.id)
            } else {
                decisionDao.upsert(last.previousDecision)
            }
        }
    }

    fun moveItemToAlbum(item: MediaItem, albumName: String) {
        viewModelScope.launch {
            val result = mediaRepo.moveItemToAlbum(
                item = item,
                targetAlbumName = albumName,
                useAllFilesAccess = settings.value.preferAllFilesAccess
            )
            when (result) {
                is MoveAlbumResult.MovedInstantly -> {
                    _deckItems.value = _deckItems.value.filterNot { it.id == item.id }
                    decisionDao.upsert(
                        MediaDecisionEntity(
                            mediaId = item.id,
                            decision = MediaDecision.KEPT.name,
                            updatedAtMs = System.currentTimeMillis(),
                            sizeBytes = item.sizeBytes
                        )
                    )
                    _events.tryEmit(UiEvent.Snackbar("Moved to ${result.albumName}"))
                    refreshMedia()
                }
                is MoveAlbumResult.CopiedNeedsOriginalDelete -> {
                    _deckItems.value = _deckItems.value.filterNot { it.id == item.id }
                    decisionDao.upsert(
                        MediaDecisionEntity(
                            mediaId = item.id,
                            decision = MediaDecision.KEPT.name,
                            updatedAtMs = System.currentTimeMillis(),
                            sizeBytes = item.sizeBytes
                        )
                    )
                    _events.tryEmit(UiEvent.Snackbar("Copied to ${result.albumName}. Confirm removing original."))
                    _events.tryEmit(
                        UiEvent.LaunchIntentSender(
                            result.deleteOriginalIntent,
                            PendingRequestType.MOVE_DELETE_ORIGINAL
                        )
                    )
                }
                is MoveAlbumResult.Error -> {
                    _events.tryEmit(UiEvent.Snackbar("Move failed: ${result.message}"))
                }
            }
        }
    }

    fun rescueFromTrash(item: MediaItem) {
        viewModelScope.launch {
            decisionDao.deleteById(item.id)
            _events.tryEmit(UiEvent.Snackbar("Rescued ${item.displayName}"))
        }
    }

    fun clearTrashQueue() {
        viewModelScope.launch {
            decisionDao.clearTrashQueue()
            _events.tryEmit(UiEvent.Snackbar("Cleared delete queue"))
        }
    }

    fun queueItemsForTrash(items: List<MediaItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val entities = items.map {
                MediaDecisionEntity(
                    mediaId = it.id,
                    decision = MediaDecision.TRASH_QUEUED.name,
                    updatedAtMs = now,
                    sizeBytes = it.sizeBytes
                )
            }
            decisionDao.upsertAll(entities)
            _events.tryEmit(
                UiEvent.Snackbar(
                    "Queued ${items.size} items (${FormatUtils.formatBytes(items.sumOf { it.sizeBytes })}) for delete"
                )
            )
        }
    }

    fun requestPermanentBatchDelete() {
        val items = trashQueue.value
        if (items.isEmpty()) return
        pendingDeleteItems = items

        viewModelScope.launch {
            val result = mediaRepo.deleteItemsDirectlyIfPermitted(
                items = items,
                useAllFilesAccess = settings.value.preferAllFilesAccess
            )
            when (result) {
                is DirectDeleteResult.Completed -> {
                    finalizeDeletedIds(result.deletedIds)
                }
                is DirectDeleteResult.NeedsSystemConfirmation -> {
                    if (result.alreadyDeletedIds.isNotEmpty()) {
                        finalizeDeletedIds(result.alreadyDeletedIds)
                    }
                    _events.tryEmit(
                        UiEvent.LaunchIntentSender(
                            result.pendingIntent,
                            PendingRequestType.BATCH_DELETE
                        )
                    )
                }
            }
        }
    }

    fun onSystemRequestResult(requestType: PendingRequestType, success: Boolean) {
        when (requestType) {
            PendingRequestType.BATCH_DELETE -> {
                if (success) {
                    viewModelScope.launch {
                        finalizeDeletedIds(pendingDeleteItems.map { it.id })
                        pendingDeleteItems = emptyList()
                    }
                } else {
                    pendingDeleteItems = emptyList()
                    _events.tryEmit(UiEvent.Snackbar("Deletion cancelled"))
                }
            }
            PendingRequestType.MOVE_DELETE_ORIGINAL -> {
                refreshMedia()
            }
            PendingRequestType.FAVORITE -> {
                if (success) {
                    _events.tryEmit(UiEvent.Snackbar("Added to Favorites"))
                    refreshMedia()
                }
            }
        }
    }

    private suspend fun finalizeDeletedIds(deletedIds: List<Long>) {
        if (deletedIds.isEmpty()) return
        val deletedSet = deletedIds.toSet()
        val deletedItems = _allMedia.value.filter { it.id in deletedSet }
        val bytesFreed = deletedItems.sumOf { it.sizeBytes }

        decisionDao.deleteByIds(deletedIds)
        analysisDao.deleteByIds(deletedIds)
        historyDao.insert(
            CleanupHistoryEntity(
                timestampMs = System.currentTimeMillis(),
                itemsDeleted = deletedItems.size,
                bytesFreed = bytesFreed
            )
        )
        _allMedia.value = _allMedia.value.filterNot { it.id in deletedSet }
        _events.tryEmit(
            UiEvent.Snackbar(
                "Permanently deleted ${deletedItems.size} items · Freed ${FormatUtils.formatBytes(bytesFreed)}"
            )
        )
    }

    fun startOfflineLibraryScan() {
        if (_scanProgress.value.isScanning) return
        scanJob?.cancel()
        scanJob = viewModelScope.launch(Dispatchers.Default) {
            val photos = _allMedia.value.filter { !it.isVideo }
            val existing = analysisDao.getAllAnalysis().associateBy { it.mediaId }
            val toAnalyze = photos.filter { item ->
                val cached = existing[item.id]
                cached == null || cached.sizeBytes != item.sizeBytes
            }

            if (toAnalyze.isEmpty()) {
                _scanProgress.value = ScanProgress(
                    isScanning = false,
                    scannedCount = photos.size,
                    totalCount = photos.size,
                    statusText = "All ${photos.size} photos already analyzed offline"
                )
                _events.tryEmit(UiEvent.Snackbar("Library scan up to date"))
                return@launch
            }

            _scanProgress.value = ScanProgress(
                isScanning = true,
                scannedCount = 0,
                totalCount = toAnalyze.size,
                statusText = "Scanning photos offline..."
            )

            val batch = mutableListOf<MediaAnalysisEntity>()
            toAnalyze.forEachIndexed { idx, item ->
                val result = analyzer.analyzePhoto(item)
                if (result != null) batch.add(result)

                if (batch.size >= 25 || idx == toAnalyze.lastIndex) {
                    analysisDao.upsertAll(batch.toList())
                    batch.clear()
                }
                if (idx % 5 == 0 || idx == toAnalyze.lastIndex) {
                    _scanProgress.value = ScanProgress(
                        isScanning = true,
                        scannedCount = idx + 1,
                        totalCount = toAnalyze.size,
                        statusText = "Analyzed ${idx + 1} / ${toAnalyze.size} photos..."
                    )
                }
            }

            _scanProgress.value = ScanProgress(
                isScanning = false,
                scannedCount = toAnalyze.size,
                totalCount = toAnalyze.size,
                statusText = "Scan complete"
            )
            _events.tryEmit(UiEvent.Snackbar("Offline scan complete (${toAnalyze.size} photos analyzed)"))
        }
    }

    fun loadExifFor(item: MediaItem) {
        viewModelScope.launch {
            _selectedExif.value = mediaRepo.loadExifDetails(item)
        }
    }

    fun clearExif() {
        _selectedExif.value = null
    }

    // Settings updates
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsRepo.setThemeMode(mode) }
    fun setBackgroundStyle(style: BackgroundStyle) = viewModelScope.launch { settingsRepo.setBackgroundStyle(style) }
    fun setCustomBackgroundUri(uri: String?) = viewModelScope.launch {
        settingsRepo.setCustomBackgroundUri(uri)
        if (uri != null) settingsRepo.setBackgroundStyle(BackgroundStyle.CUSTOM_IMAGE)
    }
    fun setCustomBackgroundDim(dim: Float) = viewModelScope.launch { settingsRepo.setCustomBackgroundDim(dim) }
    fun setAccentPreset(preset: AccentPreset) = viewModelScope.launch { settingsRepo.setAccentPreset(preset) }
    fun setCardCornerRadius(dp: Int) = viewModelScope.launch { settingsRepo.setCardCornerRadius(dp) }
    fun setSwipeAction(dir: SwipeDirection, action: SwipeAction) = viewModelScope.launch { settingsRepo.setSwipeAction(dir, action) }
    fun setSwipeSensitivity(value: Float) = viewModelScope.launch { settingsRepo.setSwipeSensitivity(value) }
    fun setHapticsEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepo.setHapticsEnabled(enabled) }
    fun setShowMetadataOverlay(show: Boolean) = viewModelScope.launch { settingsRepo.setShowMetadataOverlay(show) }
    fun setAutoPlayVideos(enabled: Boolean) = viewModelScope.launch { settingsRepo.setAutoPlayVideos(enabled) }
    fun setScreenshotAgeDays(days: Int) = viewModelScope.launch { settingsRepo.setScreenshotAgeDays(days) }
    fun setLargeVideoMb(mb: Int) = viewModelScope.launch { settingsRepo.setLargeVideoMb(mb) }
    fun setLargeFileMb(mb: Int) = viewModelScope.launch { settingsRepo.setLargeFileMb(mb) }
    fun setPreferAllFilesAccess(prefer: Boolean) = viewModelScope.launch { settingsRepo.setPreferAllFilesAccess(prefer) }

    fun resetReviewedHistory() = viewModelScope.launch {
        decisionDao.resetReviewedHistory()
        _events.tryEmit(UiEvent.Snackbar("Reset reviewed & skipped history (Trash queue preserved)"))
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container) as T
        }
    }
}
