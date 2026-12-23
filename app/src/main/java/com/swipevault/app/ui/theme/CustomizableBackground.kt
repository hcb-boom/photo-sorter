package com.swipevault.app.ui.theme

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.swipevault.app.data.model.AppSettings
import com.swipevault.app.data.model.BackgroundStyle

@Composable
fun CustomizableBackground(
    settings: AppSettings,
    ambientPhotoUri: Uri? = null,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        when (settings.backgroundStyle) {
            BackgroundStyle.OLED_BLACK -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                )
            }

            BackgroundStyle.AMBIENT_BLUR -> {
                if (ambientPhotoUri != null) {
                    AsyncImage(
                        model = ambientPhotoUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(42.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = settings.customBackgroundDim.coerceIn(0.45f, 0.88f)))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0xFF0A0F1A), Color(0xFF000000))
                                )
                            )
                    )
                }
            }

            BackgroundStyle.GRADIENT_MIDNIGHT -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF0F172A), Color(0xFF1E1B4B), Color(0xFF05070B))
                            )
                        )
                )
            }

            BackgroundStyle.GRADIENT_AURORA -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF062820), Color(0xFF0B132B), Color(0xFF05070A))
                            )
                        )
                )
            }

            BackgroundStyle.GRADIENT_SUNSET -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF2D142C), Color(0xFF191024), Color(0xFF07070A))
                            )
                        )
                )
            }

            BackgroundStyle.SOLID_SLATE -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF12161E))
                )
            }

            BackgroundStyle.CUSTOM_IMAGE -> {
                val uriStr = settings.customBackgroundUri
                if (!uriStr.isNullOrBlank()) {
                    AsyncImage(
                        model = Uri.parse(uriStr),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = settings.customBackgroundDim))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    )
                }
            }
        }

        content()
    }
}
