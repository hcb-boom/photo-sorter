package com.swipevault.app.data.model

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.OLED,
    val backgroundStyle: BackgroundStyle = BackgroundStyle.AMBIENT_BLUR,
    val customBackgroundUri: String? = null,
    val customBackgroundDim: Float = 0.65f,
    val accentPreset: AccentPreset = AccentPreset.EMERALD,
    val cardCornerRadiusDp: Int = 24,
    val swipeLeftAction: SwipeAction = SwipeAction.TRASH,
    val swipeRightAction: SwipeAction = SwipeAction.KEEP,
    val swipeUpAction: SwipeAction = SwipeAction.MOVE_ALBUM,
    val swipeDownAction: SwipeAction = SwipeAction.SKIP,
    val swipeSensitivity: Float = 1.0f, // 0.6f (easy) to 1.4f (deliberate)
    val hapticsEnabled: Boolean = true,
    val showMetadataOverlay: Boolean = true,
    val autoPlayVideos: Boolean = true,
    val screenshotAgeDays: Int = 30,
    val largeVideoMb: Int = 50,
    val largeFileMb: Int = 15,
    val preferAllFilesAccess: Boolean = false
) {
    fun actionFor(direction: SwipeDirection): SwipeAction = when (direction) {
        SwipeDirection.LEFT -> swipeLeftAction
        SwipeDirection.RIGHT -> swipeRightAction
        SwipeDirection.UP -> swipeUpAction
        SwipeDirection.DOWN -> swipeDownAction
    }
}
