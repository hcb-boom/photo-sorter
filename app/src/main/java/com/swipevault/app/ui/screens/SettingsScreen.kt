package com.swipevault.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.swipevault.app.data.model.AccentPreset
import com.swipevault.app.data.model.AppSettings
import com.swipevault.app.data.model.BackgroundStyle
import com.swipevault.app.data.model.SwipeAction
import com.swipevault.app.data.model.SwipeDirection
import com.swipevault.app.data.model.ThemeMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    hasAllFilesAccess: Boolean,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetBackgroundStyle: (BackgroundStyle) -> Unit,
    onPickCustomBackground: () -> Unit,
    onClearCustomBackground: () -> Unit,
    onSetBackgroundDim: (Float) -> Unit,
    onSetAccentPreset: (AccentPreset) -> Unit,
    onSetCardCornerRadius: (Int) -> Unit,
    onSetSwipeAction: (SwipeDirection, SwipeAction) -> Unit,
    onSetSwipeSensitivity: (Float) -> Unit,
    onSetHapticsEnabled: (Boolean) -> Unit,
    onSetShowMetadata: (Boolean) -> Unit,
    onSetAutoPlayVideos: (Boolean) -> Unit,
    onSetScreenshotAgeDays: (Int) -> Unit,
    onSetLargeVideoMb: (Int) -> Unit,
    onSetPreferAllFilesAccess: (Boolean) -> Unit,
    onOpenAllFilesSettings: () -> Unit,
    onResetReviewedHistory: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Settings & Customization",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "100% offline · Customize gestures, backgrounds & rules",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Theme & Accent
        item {
            SettingsCard("Appearance & Theme") {
                Text("Theme Mode", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text("Accent Color", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AccentPreset.entries.forEach { preset ->
                        val selected = settings.accentPreset == preset
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(preset.primaryHex))
                                .border(
                                    width = if (selected) 3.dp else 0.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onBackground else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { onSetAccentPreset(preset) }
                        )
                    }
                }
            }
        }

        // Customizable Backgrounds
        item {
            SettingsCard("Customizable Backgrounds") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BackgroundStyle.entries.forEach { style ->
                        FilterChip(
                            selected = settings.backgroundStyle == style,
                            onClick = { onSetBackgroundStyle(style) },
                            label = { Text(style.label) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = onPickCustomBackground) {
                        Text("Pick Wallpaper Photo")
                    }
                    if (!settings.customBackgroundUri.isNullOrBlank()) {
                        OutlinedButton(onClick = onClearCustomBackground) {
                            Text("Clear")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Background Dim: ${(settings.customBackgroundDim * 100).toInt()}%")
                Slider(
                    value = settings.customBackgroundDim,
                    onValueChange = onSetBackgroundDim,
                    valueRange = 0.2f..0.88f
                )
                Text("Card Corner Radius: ${settings.cardCornerRadiusDp} dp")
                Slider(
                    value = settings.cardCornerRadiusDp.toFloat(),
                    onValueChange = { onSetCardCornerRadius(it.toInt()) },
                    valueRange = 0f..36f
                )
            }
        }

        // Swipe Gesture Mapping
        item {
            SettingsCard("Swipe Gesture Customization") {
                SwipeDirection.entries.forEach { dir ->
                    SwipeMappingRow(
                        direction = dir,
                        selectedAction = settings.actionFor(dir),
                        onSelect = { onSetSwipeAction(dir, it) }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text("Swipe Threshold Sensitivity: ${String.format("%.1fx", settings.swipeSensitivity)}")
                Slider(
                    value = settings.swipeSensitivity,
                    onValueChange = onSetSwipeSensitivity,
                    valueRange = 0.6f..1.4f
                )
                ToggleRow("Haptic Feedback", settings.hapticsEnabled, onSetHapticsEnabled)
                ToggleRow("Show Photo Metadata Overlay", settings.showMetadataOverlay, onSetShowMetadata)
                ToggleRow("Auto-Play Videos (Muted)", settings.autoPlayVideos, onSetAutoPlayVideos)
            }
        }

        // Smart Rules
        item {
            SettingsCard("Smart Deck Rules") {
                Text("Old Screenshots Threshold: ${settings.screenshotAgeDays} days")
                Slider(
                    value = settings.screenshotAgeDays.toFloat(),
                    onValueChange = { onSetScreenshotAgeDays(it.toInt()) },
                    valueRange = 7f..180f
                )
                Text("Large Video Threshold: ${settings.largeVideoMb} MB")
                Slider(
                    value = settings.largeVideoMb.toFloat(),
                    onValueChange = { onSetLargeVideoMb(it.toInt()) },
                    valueRange = 10f..500f
                )
            }
        }

        // Storage & Permissions
        item {
            SettingsCard("Storage Permissions & History") {
                ToggleRow(
                    label = "Prefer All Files Access (Zero-popup batch delete & instant album moves)",
                    checked = settings.preferAllFilesAccess,
                    onCheckedChange = {
                        onSetPreferAllFilesAccess(it)
                        if (it && !hasAllFilesAccess) onOpenAllFilesSettings()
                    }
                )
                Text(
                    text = if (hasAllFilesAccess) {
                        "All Files Access: Granted"
                    } else {
                        "All Files Access: Not granted (using standard Android MediaStore prompts)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!hasAllFilesAccess) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onOpenAllFilesSettings) {
                        Text("Grant All Files Access in System Settings")
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = onResetReviewedHistory) {
                    Text("Reset Reviewed & Skipped History")
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SwipeMappingRow(
    direction: SwipeDirection,
    selectedAction: SwipeAction,
    onSelect: (SwipeAction) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(direction.label, style = MaterialTheme.typography.bodyMedium)
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(selectedAction.label)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                SwipeAction.entries.forEach { action ->
                    DropdownMenuItem(
                        text = { Text(action.label) },
                        onClick = {
                            expanded = false
                            onSelect(action)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
