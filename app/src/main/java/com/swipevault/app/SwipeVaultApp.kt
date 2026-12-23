package com.swipevault.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import com.swipevault.app.data.db.SwipeVaultDatabase
import com.swipevault.app.data.media.MediaStoreRepository
import com.swipevault.app.data.preferences.SettingsRepository
import com.swipevault.app.domain.ImageAnalyzer

class SwipeVaultApp : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }
}

class AppContainer(app: Application) {
    val database: SwipeVaultDatabase = SwipeVaultDatabase.build(app)
    val mediaRepository: MediaStoreRepository = MediaStoreRepository(app)
    val settingsRepository: SettingsRepository = SettingsRepository(app)
    val imageAnalyzer: ImageAnalyzer = ImageAnalyzer(app)
}
