package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.ui.theme.CockpitBackgroundScene

@DrawableRes
fun CockpitBackgroundScene.drawableRes(): Int = when (this) {
    CockpitBackgroundScene.SANDS -> R.drawable.bg_theme_sands
    CockpitBackgroundScene.DESERT -> R.drawable.bg_theme_desert
    CockpitBackgroundScene.CITY -> R.drawable.bg_theme_city
    CockpitBackgroundScene.SNOW -> R.drawable.bg_theme_snow
    CockpitBackgroundScene.FOREST -> R.drawable.bg_theme_forest
    CockpitBackgroundScene.BEACH -> R.drawable.bg_theme_beach
}

@Composable
fun ScenicBackgroundCanvas(
    scene: CockpitBackgroundScene,
    modifier: Modifier = Modifier,
    subtleScrimAlpha: Float = 0.34f,
    isThumbnail: Boolean = false
) {
    val context = LocalContext.current
    val imageRequest = remember(scene, context, isThumbnail) {
        ImageRequest.Builder(context)
            .data(scene.drawableRes())
            .precision(Precision.INEXACT)
            .allowRgb565(true)
            .crossfade(false)
            .apply {
                if (isThumbnail) {
                    size(240, 150)
                } else {
                    size(1280, 720)
                }
            }
            .build()
    }

    Box(modifier = modifier.fillMaxSize()) {
        AsyncImage(
            model = imageRequest,
            contentDescription = scene.titleAr,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle atmospheric vignette to keep dashboard HUD legible and eye-comfortable
        if (subtleScrimAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF05080F).copy(alpha = subtleScrimAlpha * 0.75f),
                                Color.Transparent,
                                Color(0xFF05080F).copy(alpha = subtleScrimAlpha)
                            )
                        )
                    )
            )
        }
    }
}
