package com.swipevault.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.swipevault.app.data.model.AccentPreset
import com.swipevault.app.data.model.SwipeAction
import com.swipevault.app.data.model.ThemeMode

object SwipeVaultColors {
    val KeepGreen = Color(0xFF22C55E)
    val DeleteRed = Color(0xFFEF4444)
    val FavoriteGold = Color(0xFFF59E0B)
    val AlbumIndigo = Color(0xFF6366F1)
    val SkipSlate = Color(0xFF94A3B8)

    fun colorForAction(action: SwipeAction): Color = when (action) {
        SwipeAction.KEEP -> KeepGreen
        SwipeAction.TRASH -> DeleteRed
        SwipeAction.FAVORITE -> FavoriteGold
        SwipeAction.MOVE_ALBUM -> AlbumIndigo
        SwipeAction.SKIP -> SkipSlate
    }
}

@Composable
fun SwipeVaultTheme(
    themeMode: ThemeMode,
    accentPreset: AccentPreset,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.OLED, ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }
    val isOled = themeMode == ThemeMode.OLED

    val primary = Color(accentPreset.primaryHex)
    val secondary = Color(accentPreset.secondaryHex)

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color.Black,
            primaryContainer = primary.copy(alpha = 0.18f),
            onPrimaryContainer = primary,
            secondary = secondary,
            onSecondary = Color.Black,
            background = if (isOled) Color(0xFF000000) else Color(0xFF0E1117),
            onBackground = Color(0xFFF3F4F6),
            surface = if (isOled) Color(0xFF0A0C10) else Color(0xFF161B22),
            onSurface = Color(0xFFF3F4F6),
            surfaceVariant = if (isOled) Color(0xFF141820) else Color(0xFF21262D),
            onSurfaceVariant = Color(0xFF9CA3AF),
            outline = Color(0xFF2A313C),
            error = SwipeVaultColors.DeleteRed,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.14f),
            onPrimaryContainer = primary,
            secondary = secondary,
            onSecondary = Color.White,
            background = Color(0xFFF6F8FA),
            onBackground = Color(0xFF111827),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF111827),
            surfaceVariant = Color(0xFFE5E7EB),
            onSurfaceVariant = Color(0xFF4B5563),
            outline = Color(0xFFD1D5DB),
            error = SwipeVaultColors.DeleteRed,
            onError = Color.White
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
