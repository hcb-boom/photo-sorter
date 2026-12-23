package com.swipevault.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.swipevault.app.data.model.AccentPreset
import com.swipevault.app.data.model.AppSettings
import com.swipevault.app.data.model.BackgroundStyle
import com.swipevault.app.data.model.SwipeAction
import com.swipevault.app.data.model.SwipeDirection
import com.swipevault.app.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "swipevault_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val BACKGROUND_STYLE = stringPreferencesKey("background_style")
        val CUSTOM_BG_URI = stringPreferencesKey("custom_bg_uri")
        val CUSTOM_BG_DIM = floatPreferencesKey("custom_bg_dim")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val CARD_CORNER_RADIUS = intPreferencesKey("card_corner_radius")
        val SWIPE_LEFT = stringPreferencesKey("swipe_left")
        val SWIPE_RIGHT = stringPreferencesKey("swipe_right")
        val SWIPE_UP = stringPreferencesKey("swipe_up")
        val SWIPE_DOWN = stringPreferencesKey("swipe_down")
        val SWIPE_SENSITIVITY = floatPreferencesKey("swipe_sensitivity")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val SHOW_METADATA = booleanPreferencesKey("show_metadata")
        val AUTO_PLAY_VIDEOS = booleanPreferencesKey("auto_play_videos")
        val SCREENSHOT_AGE_DAYS = intPreferencesKey("screenshot_age_days")
        val LARGE_VIDEO_MB = intPreferencesKey("large_video_mb")
        val LARGE_FILE_MB = intPreferencesKey("large_file_mb")
        val PREFER_ALL_FILES = booleanPreferencesKey("prefer_all_files")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE].toEnumOrDefault(ThemeMode.OLED),
            backgroundStyle = prefs[Keys.BACKGROUND_STYLE].toEnumOrDefault(BackgroundStyle.AMBIENT_BLUR),
            customBackgroundUri = prefs[Keys.CUSTOM_BG_URI],
            customBackgroundDim = prefs[Keys.CUSTOM_BG_DIM] ?: 0.65f,
            accentPreset = prefs[Keys.ACCENT_PRESET].toEnumOrDefault(AccentPreset.EMERALD),
            cardCornerRadiusDp = prefs[Keys.CARD_CORNER_RADIUS] ?: 24,
            swipeLeftAction = prefs[Keys.SWIPE_LEFT].toEnumOrDefault(SwipeAction.TRASH),
            swipeRightAction = prefs[Keys.SWIPE_RIGHT].toEnumOrDefault(SwipeAction.KEEP),
            swipeUpAction = prefs[Keys.SWIPE_UP].toEnumOrDefault(SwipeAction.MOVE_ALBUM),
            swipeDownAction = prefs[Keys.SWIPE_DOWN].toEnumOrDefault(SwipeAction.SKIP),
            swipeSensitivity = prefs[Keys.SWIPE_SENSITIVITY] ?: 1.0f,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            showMetadataOverlay = prefs[Keys.SHOW_METADATA] ?: true,
            autoPlayVideos = prefs[Keys.AUTO_PLAY_VIDEOS] ?: true,
            screenshotAgeDays = prefs[Keys.SCREENSHOT_AGE_DAYS] ?: 30,
            largeVideoMb = prefs[Keys.LARGE_VIDEO_MB] ?: 50,
            largeFileMb = prefs[Keys.LARGE_FILE_MB] ?: 15,
            preferAllFilesAccess = prefs[Keys.PREFER_ALL_FILES] ?: false
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) = update { it[Keys.THEME_MODE] = mode.name }
    suspend fun setBackgroundStyle(style: BackgroundStyle) = update { it[Keys.BACKGROUND_STYLE] = style.name }
    suspend fun setCustomBackgroundUri(uri: String?) = update {
        if (uri == null) it.remove(Keys.CUSTOM_BG_URI) else it[Keys.CUSTOM_BG_URI] = uri
    }
    suspend fun setCustomBackgroundDim(dim: Float) = update { it[Keys.CUSTOM_BG_DIM] = dim.coerceIn(0.15f, 0.9f) }
    suspend fun setAccentPreset(preset: AccentPreset) = update { it[Keys.ACCENT_PRESET] = preset.name }
    suspend fun setCardCornerRadius(dp: Int) = update { it[Keys.CARD_CORNER_RADIUS] = dp.coerceIn(0, 36) }

    suspend fun setSwipeAction(direction: SwipeDirection, action: SwipeAction) = update {
        when (direction) {
            SwipeDirection.LEFT -> it[Keys.SWIPE_LEFT] = action.name
            SwipeDirection.RIGHT -> it[Keys.SWIPE_RIGHT] = action.name
            SwipeDirection.UP -> it[Keys.SWIPE_UP] = action.name
            SwipeDirection.DOWN -> it[Keys.SWIPE_DOWN] = action.name
        }
    }

    suspend fun setSwipeSensitivity(value: Float) = update { it[Keys.SWIPE_SENSITIVITY] = value.coerceIn(0.6f, 1.4f) }
    suspend fun setHapticsEnabled(enabled: Boolean) = update { it[Keys.HAPTICS_ENABLED] = enabled }
    suspend fun setShowMetadataOverlay(show: Boolean) = update { it[Keys.SHOW_METADATA] = show }
    suspend fun setAutoPlayVideos(enabled: Boolean) = update { it[Keys.AUTO_PLAY_VIDEOS] = enabled }
    suspend fun setScreenshotAgeDays(days: Int) = update { it[Keys.SCREENSHOT_AGE_DAYS] = days.coerceIn(1, 365) }
    suspend fun setLargeVideoMb(mb: Int) = update { it[Keys.LARGE_VIDEO_MB] = mb.coerceIn(5, 2000) }
    suspend fun setLargeFileMb(mb: Int) = update { it[Keys.LARGE_FILE_MB] = mb.coerceIn(1, 500) }
    suspend fun setPreferAllFilesAccess(prefer: Boolean) = update { it[Keys.PREFER_ALL_FILES] = prefer }

    private suspend fun update(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }

    private inline fun <reified T : Enum<T>> String?.toEnumOrDefault(default: T): T {
        if (this == null) return default
        return runCatching { enumValueOf<T>(this) }.getOrDefault(default)
    }
}
