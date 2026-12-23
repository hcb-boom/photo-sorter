package com.swipevault.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.swipevault.app.data.model.MediaItem
import com.swipevault.app.ui.components.AlbumPickerSheet
import com.swipevault.app.ui.components.ExifDetailsSheet
import com.swipevault.app.ui.screens.DuplicatesScreen
import com.swipevault.app.ui.screens.HubScreen
import com.swipevault.app.ui.screens.SettingsScreen
import com.swipevault.app.ui.screens.StatsScreen
import com.swipevault.app.ui.screens.SwipeDeckScreen
import com.swipevault.app.ui.screens.TrashScreen
import com.swipevault.app.ui.theme.CustomizableBackground
import com.swipevault.app.ui.theme.SwipeVaultTheme
import com.swipevault.app.ui.viewmodel.MainViewModel
import com.swipevault.app.ui.viewmodel.PendingRequestType
import com.swipevault.app.ui.viewmodel.UiEvent

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory((application as SwipeVaultApp).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SwipeVaultRoot(viewModel = viewModel)
        }
    }
}

private enum class TopRoute(val route: String, val label: String) {
    HUB("hub", "Hub"),
    TRASH("trash", "Trash"),
    DUPLICATES("duplicates", "Duplicates"),
    STATS("stats", "Stats"),
    SETTINGS("settings", "Settings"),
    DECK("deck", "Deck")
}

@Composable
private fun SwipeVaultRoot(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by viewModel.settings.collectAsState()
    val allMedia by viewModel.allMedia.collectAsState()
    val decisionsMap by viewModel.decisionsMap.collectAsState()
    val trashQueue by viewModel.trashQueue.collectAsState()
    val monthSummaries by viewModel.monthSummaries.collectAsState()
    val albumSummaries by viewModel.albumSummaries.collectAsState()
    val duplicateGroups by viewModel.duplicateGroups.collectAsState()
    val storageStats by viewModel.storageStats.collectAsState()
    val scanProgress by viewModel.scanProgress.collectAsState()
    val activeDeckSource by viewModel.activeDeckSource.collectAsState()
    val deckItems by viewModel.deckItems.collectAsState()
    val deckInitialCount by viewModel.deckInitialCount.collectAsState()
    val undoStack by viewModel.undoStack.collectAsState()
    val selectedExif by viewModel.selectedExif.collectAsState()
    val hasAllFilesAccess by viewModel.hasAllFilesAccess.collectAsState()

    val requiredPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    var hasMediaPermission by remember {
        mutableStateOf(
            requiredPermissions.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasMediaPermission = requiredPermissions.all { grants[it] == true }
        if (hasMediaPermission) viewModel.refreshMedia()
    }

    var pendingRequestType by remember { mutableStateOf<PendingRequestType?>(null) }
    val intentSenderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val type = pendingRequestType
        pendingRequestType = null
        if (type != null) {
            viewModel.onSystemRequestResult(type, result.resultCode == Activity.RESULT_OK)
        }
    }

    val bgPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.setCustomBackgroundUri(uri.toString())
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshAllFilesAccessStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(hasMediaPermission) {
        if (hasMediaPermission) {
            viewModel.refreshMedia()
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    var albumPickerTargetItem by remember { mutableStateOf<MediaItem?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.Snackbar -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.LaunchIntentSender -> {
                    pendingRequestType = event.requestType
                    intentSenderLauncher.launch(
                        IntentSenderRequest.Builder(event.pendingIntent.intentSender).build()
                    )
                }
                is UiEvent.OpenAlbumPickerForItem -> {
                    albumPickerTargetItem = event.item
                }
            }
        }
    }

    SwipeVaultTheme(
        themeMode = settings.themeMode,
        accentPreset = settings.accentPreset
    ) {
        if (!hasMediaPermission) {
            CustomizableBackground(settings = settings) {
                PermissionGateScreen(
                    onGrantClick = { permissionLauncher.launch(requiredPermissions) }
                )
            }
        } else {
            val navController = rememberNavController()
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route
            val showBottomBar = currentRoute != TopRoute.DECK.route

            CustomizableBackground(settings = settings) {
                Scaffold(
                    containerColor = Color.Transparent,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (showBottomBar) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                            ) {
                                val navItems = listOf(
                                    Triple(TopRoute.HUB, Icons.Rounded.PhotoLibrary, 0),
                                    Triple(TopRoute.TRASH, Icons.Rounded.DeleteSweep, trashQueue.size),
                                    Triple(TopRoute.DUPLICATES, Icons.Rounded.AutoAwesomeMosaic, duplicateGroups.size),
                                    Triple(TopRoute.STATS, Icons.Rounded.BarChart, 0),
                                    Triple(TopRoute.SETTINGS, Icons.Rounded.Settings, 0)
                                )
                                navItems.forEach { (route, icon, badgeCount) ->
                                    NavigationBarItem(
                                        selected = currentRoute == route.route,
                                        onClick = {
                                            navController.navigate(route.route) {
                                                popUpTo(TopRoute.HUB.route) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = {
                                            if (badgeCount > 0) {
                                                BadgedBox(
                                                    badge = { Badge { Text(badgeCount.toString()) } }
                                                ) {
                                                    Icon(icon, contentDescription = route.label)
                                                }
                                            } else {
                                                Icon(icon, contentDescription = route.label)
                                            }
                                        },
                                        label = { Text(route.label, maxLines = 1) }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = TopRoute.HUB.route,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        composable(TopRoute.HUB.route) {
                            val unsortedCount = remember(allMedia, decisionsMap) {
                                allMedia.count { !decisionsMap.containsKey(it.id) }
                            }
                            HubScreen(
                                months = monthSummaries,
                                albums = albumSummaries,
                                totalUnsortedCount = unsortedCount,
                                scanProgress = scanProgress,
                                settings = settings,
                                smartCountProvider = { viewModel.getSmartDeckCount(it) },
                                onOpenDeck = { source ->
                                    viewModel.openDeck(source)
                                    navController.navigate(TopRoute.DECK.route)
                                },
                                onStartScan = { viewModel.startOfflineLibraryScan() },
                                onRefreshMedia = { viewModel.refreshMedia() }
                            )
                        }

                        composable(TopRoute.DECK.route) {
                            SwipeDeckScreen(
                                deckTitle = activeDeckSource.title,
                                items = deckItems,
                                initialCount = deckInitialCount,
                                trashCount = trashQueue.size,
                                trashBytes = trashQueue.sumOf { it.sizeBytes },
                                canUndo = undoStack.isNotEmpty(),
                                settings = settings,
                                onSwipeDirection = { item, dir -> viewModel.handleSwipeDirection(item, dir) },
                                onAction = { item, action -> viewModel.performSwipeAction(item, action) },
                                onUndo = { viewModel.undoLastSwipe() },
                                onOpenTrash = { navController.navigate(TopRoute.TRASH.route) },
                                onInspectExif = { viewModel.loadExifFor(it) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(TopRoute.TRASH.route) {
                            TrashScreen(
                                trashItems = trashQueue,
                                onRescueItem = { viewModel.rescueFromTrash(it) },
                                onClearQueue = { viewModel.clearTrashQueue() },
                                onConfirmPermanentDelete = { viewModel.requestPermanentBatchDelete() }
                            )
                        }

                        composable(TopRoute.DUPLICATES.route) {
                            DuplicatesScreen(
                                groups = duplicateGroups,
                                scanProgress = scanProgress,
                                onStartScan = { viewModel.startOfflineLibraryScan() },
                                onKeepBestTrashRest = { group ->
                                    val toTrash = group.items.filter { it.id != group.recommendedKeepId }
                                    viewModel.queueItemsForTrash(toTrash)
                                },
                                onTrashSingle = { item -> viewModel.queueItemsForTrash(listOf(item)) }
                            )
                        }

                        composable(TopRoute.STATS.route) {
                            StatsScreen(stats = storageStats)
                        }

                        composable(TopRoute.SETTINGS.route) {
                            SettingsScreen(
                                settings = settings,
                                hasAllFilesAccess = hasAllFilesAccess,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetBackgroundStyle = viewModel::setBackgroundStyle,
                                onPickCustomBackground = {
                                    bgPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onClearCustomBackground = { viewModel.setCustomBackgroundUri(null) },
                                onSetBackgroundDim = viewModel::setCustomBackgroundDim,
                                onSetAccentPreset = viewModel::setAccentPreset,
                                onSetCardCornerRadius = viewModel::setCardCornerRadius,
                                onSetSwipeAction = viewModel::setSwipeAction,
                                onSetSwipeSensitivity = viewModel::setSwipeSensitivity,
                                onSetHapticsEnabled = viewModel::setHapticsEnabled,
                                onSetShowMetadata = viewModel::setShowMetadataOverlay,
                                onSetAutoPlayVideos = viewModel::setAutoPlayVideos,
                                onSetScreenshotAgeDays = viewModel::setScreenshotAgeDays,
                                onSetLargeVideoMb = viewModel::setLargeVideoMb,
                                onSetPreferAllFilesAccess = viewModel::setPreferAllFilesAccess,
                                onOpenAllFilesSettings = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                        val intent = Intent(
                                            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                            Uri.parse("package:${context.packageName}")
                                        )
                                        context.startActivity(intent)
                                    }
                                },
                                onResetReviewedHistory = viewModel::resetReviewedHistory
                            )
                        }
                    }
                }
            }

            selectedExif?.let { exif ->
                ExifDetailsSheet(
                    exif = exif,
                    onDismiss = { viewModel.clearExif() }
                )
            }

            albumPickerTargetItem?.let { target ->
                AlbumPickerSheet(
                    item = target,
                    albums = albumSummaries,
                    onSelectAlbum = { albumName ->
                        albumPickerTargetItem = null
                        viewModel.moveItemToAlbum(target, albumName)
                    },
                    onDismiss = { albumPickerTargetItem = null }
                )
            }
        }
    }
}

@Composable
private fun PermissionGateScreen(onGrantClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "SwipeVault",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "100% offline photo & video cleaner. Grant media access to browse and sort your gallery locally — zero data ever leaves your phone.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Button(onClick = onGrantClick) {
                Text("Grant Photo & Video Access")
            }
        }
    }
}
