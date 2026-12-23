package com.swipevault.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.swipevault.app.data.model.AppSettings
import com.swipevault.app.data.model.MediaItem
import com.swipevault.app.data.model.SwipeAction
import com.swipevault.app.data.model.SwipeDirection
import com.swipevault.app.ui.components.CompareShotsDialog
import com.swipevault.app.ui.components.VideoCardPlayer
import com.swipevault.app.ui.components.ZoomableMediaDialog
import com.swipevault.app.ui.theme.CustomizableBackground
import com.swipevault.app.ui.theme.SwipeVaultColors
import com.swipevault.app.util.FormatUtils
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun SwipeDeckScreen(
    deckTitle: String,
    items: List<MediaItem>,
    initialCount: Int,
    trashCount: Int,
    trashBytes: Long,
    canUndo: Boolean,
    settings: AppSettings,
    onSwipeDirection: (MediaItem, SwipeDirection) -> Unit,
    onAction: (MediaItem, SwipeAction) -> Unit,
    onUndo: () -> Unit,
    onOpenTrash: () -> Unit,
    onInspectExif: (MediaItem) -> Unit,
    onBack: () -> Unit
) {
    val currentItem = items.firstOrNull()
    val nextItem = items.getOrNull(1)

    var zoomItem by remember { mutableStateOf<MediaItem?>(null) }
    var showCompare by remember { mutableStateOf(false) }

    CustomizableBackground(
        settings = settings,
        ambientPhotoUri = currentItem?.uri
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 8.dp, bottom = 14.dp)
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = deckTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val sorted = (initialCount - items.size).coerceAtLeast(0)
                    Text(
                        text = "${items.size} left · $sorted sorted",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                }

                if (currentItem != null && nextItem != null && !currentItem.isVideo && !nextItem.isVideo) {
                    IconButton(onClick = { showCompare = true }) {
                        Icon(Icons.Rounded.Compare, contentDescription = "Compare", tint = Color.White)
                    }
                }

                if (currentItem != null) {
                    IconButton(onClick = { onInspectExif(currentItem) }) {
                        Icon(Icons.Rounded.Info, contentDescription = "Details", tint = Color.White)
                    }
                }

                IconButton(onClick = onOpenTrash) {
                    BadgedBox(
                        badge = {
                            if (trashCount > 0) {
                                Badge(containerColor = SwipeVaultColors.DeleteRed) {
                                    Text(trashCount.toString(), color = Color.White)
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Trash Bin", tint = Color.White)
                    }
                }
            }

            // Progress bar
            val progress = if (initialCount <= 0) 1f else {
                ((initialCount - items.size).toFloat() / initialCount.toFloat()).coerceIn(0f, 1f)
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.White.copy(alpha = 0.16f)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Card Stack
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                if (currentItem == null) {
                    EmptyDeckState(
                        trashCount = trashCount,
                        trashBytes = trashBytes,
                        onOpenTrash = onOpenTrash,
                        onBack = onBack
                    )
                } else {
                    if (nextItem != null) {
                        key(nextItem.id) {
                            StaticPreviewCard(
                                item = nextItem,
                                cornerRadiusDp = settings.cardCornerRadiusDp,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .scale(0.95f)
                                    .alpha(0.7f)
                            )
                        }
                    }

                    key(currentItem.id) {
                        SwipeableMediaCard(
                            item = currentItem,
                            settings = settings,
                            onSwiped = { direction -> onSwipeDirection(currentItem, direction) },
                            onZoomClick = { zoomItem = currentItem }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Bottom Action Controls
            if (currentItem != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ActionCircleButton(
                        icon = Icons.AutoMirrored.Rounded.Undo,
                        tint = Color.White,
                        bgColor = Color.White.copy(alpha = 0.12f),
                        enabled = canUndo,
                        sizeDp = 46,
                        contentDescription = "Undo",
                        onClick = onUndo
                    )
                    ActionCircleButton(
                        icon = Icons.Rounded.Close,
                        tint = SwipeVaultColors.DeleteRed,
                        bgColor = SwipeVaultColors.DeleteRed.copy(alpha = 0.18f),
                        enabled = true,
                        sizeDp = 62,
                        contentDescription = "Queue for Delete",
                        onClick = { onAction(currentItem, SwipeAction.TRASH) }
                    )
                    ActionCircleButton(
                        icon = Icons.Rounded.SkipNext,
                        tint = SwipeVaultColors.SkipSlate,
                        bgColor = Color.White.copy(alpha = 0.12f),
                        enabled = true,
                        sizeDp = 46,
                        contentDescription = "Skip",
                        onClick = { onAction(currentItem, SwipeAction.SKIP) }
                    )
                    ActionCircleButton(
                        icon = Icons.Rounded.DriveFileMove,
                        tint = SwipeVaultColors.AlbumIndigo,
                        bgColor = SwipeVaultColors.AlbumIndigo.copy(alpha = 0.2f),
                        enabled = true,
                        sizeDp = 48,
                        contentDescription = "Move to Album",
                        onClick = { onAction(currentItem, SwipeAction.MOVE_ALBUM) }
                    )
                    ActionCircleButton(
                        icon = Icons.Rounded.Favorite,
                        tint = SwipeVaultColors.FavoriteGold,
                        bgColor = SwipeVaultColors.FavoriteGold.copy(alpha = 0.18f),
                        enabled = true,
                        sizeDp = 46,
                        contentDescription = "Favorite",
                        onClick = { onAction(currentItem, SwipeAction.FAVORITE) }
                    )
                    ActionCircleButton(
                        icon = Icons.Rounded.Check,
                        tint = SwipeVaultColors.KeepGreen,
                        bgColor = SwipeVaultColors.KeepGreen.copy(alpha = 0.2f),
                        enabled = true,
                        sizeDp = 62,
                        contentDescription = "Keep",
                        onClick = { onAction(currentItem, SwipeAction.KEEP) }
                    )
                }
            }
        }
    }

    zoomItem?.let {
        ZoomableMediaDialog(item = it, onDismiss = { zoomItem = null })
    }

    if (showCompare && currentItem != null && nextItem != null) {
        CompareShotsDialog(
            first = currentItem,
            second = nextItem,
            onTrashItem = { onAction(it, SwipeAction.TRASH) },
            onDismiss = { showCompare = false }
        )
    }
}

@Composable
private fun StaticPreviewCard(
    item: MediaItem,
    cornerRadiusDp: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadiusDp.dp),
        color = Color(0xFF10131A)
    ) {
        AsyncImage(
            model = item.uri,
            contentDescription = item.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun SwipeableMediaCard(
    item: MediaItem,
    settings: AppSettings,
    onSwiped: (SwipeDirection) -> Unit,
    onZoomClick: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val thresholdPx = with(density) { (110.dp.toPx()) * settings.swipeSensitivity }

    val offset = remember(item.id) { Animatable(Offset.Zero, Offset.VectorConverter) }
    var triggeredThresholdHaptic by remember(item.id) { mutableStateOf(false) }

    val activeDirection = remember(offset.value) {
        val x = offset.value.x
        val y = offset.value.y
        if (abs(x) < 24f && abs(y) < 24f) null
        else if (abs(x) >= abs(y)) {
            if (x > 0) SwipeDirection.RIGHT else SwipeDirection.LEFT
        } else {
            if (y < 0) SwipeDirection.UP else SwipeDirection.DOWN
        }
    }

    val activeAction = activeDirection?.let { settings.actionFor(it) }
    val dragStrength = remember(offset.value, thresholdPx) {
        val maxAxis = maxOf(abs(offset.value.x), abs(offset.value.y))
        (maxAxis / thresholdPx).coerceIn(0f, 1f)
    }

    val borderColor = if (activeAction != null && dragStrength > 0.2f) {
        SwipeVaultColors.colorForAction(activeAction).copy(alpha = dragStrength)
    } else {
        Color.White.copy(alpha = 0.14f)
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(offset.value.x.roundToInt(), offset.value.y.roundToInt()) }
            .graphicsLayer {
                rotationZ = (offset.value.x / 38f).coerceIn(-18f, 18f)
            }
            .pointerInput(item.id, thresholdPx) {
                detectDragGestures(
                    onDrag = { change, dragAmount ->
                        change.consume()
                        scope.launch {
                            val next = offset.value + dragAmount
                            offset.snapTo(next)
                            val past = maxOf(abs(next.x), abs(next.y)) >= thresholdPx
                            if (past && !triggeredThresholdHaptic && settings.hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                triggeredThresholdHaptic = true
                            } else if (!past) {
                                triggeredThresholdHaptic = false
                            }
                        }
                    },
                    onDragEnd = {
                        scope.launch {
                            val cur = offset.value
                            val dir = when {
                                abs(cur.x) >= abs(cur.y) && abs(cur.x) >= thresholdPx ->
                                    if (cur.x > 0) SwipeDirection.RIGHT else SwipeDirection.LEFT
                                abs(cur.y) > abs(cur.x) && abs(cur.y) >= thresholdPx ->
                                    if (cur.y < 0) SwipeDirection.UP else SwipeDirection.DOWN
                                else -> null
                            }

                            if (dir != null) {
                                if (settings.hapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                                val target = when (dir) {
                                    SwipeDirection.LEFT -> Offset(-1400f, cur.y)
                                    SwipeDirection.RIGHT -> Offset(1400f, cur.y)
                                    SwipeDirection.UP -> Offset(cur.x, -1800f)
                                    SwipeDirection.DOWN -> Offset(cur.x, 1800f)
                                }
                                offset.animateTo(target, tween(190))
                                onSwiped(dir)
                            } else {
                                offset.animateTo(
                                    Offset.Zero,
                                    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                                )
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch { offset.animateTo(Offset.Zero, spring()) }
                    }
                )
            },
        shape = RoundedCornerShape(settings.cardCornerRadiusDp.dp),
        color = Color(0xFF0B0E14),
        border = BorderStroke(if (dragStrength > 0.25f) 3.dp else 1.dp, borderColor),
        shadowElevation = 12.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (item.isVideo) {
                VideoCardPlayer(
                    uri = item.uri,
                    autoPlay = settings.autoPlayVideos,
                    durationMs = item.durationMs
                )
            } else {
                AsyncImage(
                    model = item.uri,
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { onZoomClick() }
                )

                // Zoom hint button
                IconButton(
                    onClick = onZoomClick,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                ) {
                    Icon(
                        Icons.Rounded.ZoomIn,
                        contentDescription = "Zoom",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Metadata overlay
            if (settings.showMetadataOverlay) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))
                            )
                        )
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = 28.dp,
                            bottom = if (item.isVideo) 58.dp else 16.dp
                        )
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = item.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${FormatUtils.formatBytes(item.sizeBytes)} · ${item.bucketName} · ${FormatUtils.formatDateTime(item.effectiveTimestampMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Swipe direction stamp badge
            if (activeAction != null && dragStrength > 0.2f) {
                val stampColor = SwipeVaultColors.colorForAction(activeAction)
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(22.dp)
                        .alpha(dragStrength),
                    shape = RoundedCornerShape(10.dp),
                    color = stampColor.copy(alpha = 0.22f),
                    border = BorderStroke(2.dp, stampColor)
                ) {
                    Text(
                        text = activeAction.shortLabel,
                        color = stampColor,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    bgColor: Color,
    enabled: Boolean,
    sizeDp: Int,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.35f),
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size((sizeDp * 0.48f).dp)
            )
        }
    }
}

@Composable
private fun EmptyDeckState(
    trashCount: Int,
    trashBytes: Long,
    onOpenTrash: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "All Caught Up!",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = "No unsorted items left in this deck.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.75f)
        )
        if (trashCount > 0) {
            Button(onClick = onOpenTrash) {
                Text("Review $trashCount Queued (${FormatUtils.formatBytes(trashBytes)})")
            }
        }
        Surface(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onBack),
            color = Color.White.copy(alpha = 0.14f)
        ) {
            Text(
                text = "Back to Hub",
                color = Color.White,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
            )
        }
    }
}
