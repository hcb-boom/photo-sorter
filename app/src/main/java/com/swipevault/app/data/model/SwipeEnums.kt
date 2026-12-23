package com.swipevault.app.data.model

enum class SwipeDirection(val label: String) {
    LEFT("Swipe Left"),
    RIGHT("Swipe Right"),
    UP("Swipe Up"),
    DOWN("Swipe Down")
}

enum class SwipeAction(val label: String, val shortLabel: String) {
    TRASH("Queue for Delete", "DELETE"),
    KEEP("Keep", "KEEP"),
    FAVORITE("Favorite", "FAVORITE"),
    MOVE_ALBUM("Move to Album", "ALBUM"),
    SKIP("Skip for Later", "SKIP")
}

enum class MediaDecision {
    KEPT,
    TRASH_QUEUED,
    SKIPPED
}

enum class ThemeMode(val label: String) {
    OLED("OLED Pure Black"),
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System Default")
}

enum class BackgroundStyle(val label: String, val description: String) {
    OLED_BLACK("OLED Black", "Pure pitch-black background"),
    AMBIENT_BLUR("Ambient Photo Blur", "Soft blurred glow of the current photo"),
    GRADIENT_MIDNIGHT("Midnight Gradient", "Deep navy-to-indigo gradient"),
    GRADIENT_AURORA("Aurora Gradient", "Subtle emerald-to-slate gradient"),
    GRADIENT_SUNSET("Dusk Gradient", "Warm plum-to-charcoal gradient"),
    SOLID_SLATE("Charcoal Slate", "Soft matte dark slate"),
    CUSTOM_IMAGE("Custom Wallpaper", "Pick any photo from your gallery")
}

enum class AccentPreset(val label: String, val primaryHex: Long, val secondaryHex: Long) {
    EMERALD("Emerald", 0xFF22C55E, 0xFF10B981),
    ELECTRIC_BLUE("Electric Blue", 0xFF3B82F6, 0xFF60A5FA),
    VIOLET("Violet", 0xFF8B5CF6, 0xFFA78BFA),
    CORAL("Coral", 0xFFF97316, 0xFFFB923C),
    ROSE("Rose", 0xFFF43F5E, 0xFFFB7185),
    CYAN("Cyan", 0xFF06B6D4, 0xFF22D3EE)
}

sealed class DeckSource(val title: String) {
    data object AllUnsorted : DeckSource("All Unsorted")
    data class ByMonth(val monthKey: String, val displayTitle: String) : DeckSource(displayTitle)
    data class ByAlbum(val bucketId: String, val albumName: String) : DeckSource(albumName)
    data object LargestFiles : DeckSource("Largest Files")
    data object Screenshots : DeckSource("Screenshots")
    data object OldScreenshots : DeckSource("Old Screenshots")
    data object LargeVideos : DeckSource("Large Videos")
    data object BlurryShots : DeckSource("Blurry & Dark Shots")
    data object RandomShuffle : DeckSource("Random Shuffle")
    data object OnThisDay : DeckSource("On This Day")
    data object SkippedItems : DeckSource("Skipped for Later")
}
