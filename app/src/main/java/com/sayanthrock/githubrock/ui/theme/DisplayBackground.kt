package com.sayanthrock.githubrock.ui.theme

import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.data.settings.BackgroundImageFit
import com.sayanthrock.githubrock.data.settings.BackgroundImagePosition
import com.sayanthrock.githubrock.data.settings.DisplayBackgroundStyle
import com.sayanthrock.githubrock.data.settings.GlassBlur
import kotlin.math.sin
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal fun resolvedDisplayBackgroundStyle(
    style: DisplayBackgroundStyle,
    liquidGlass: Boolean
): DisplayBackgroundStyle = when (style) {
    DisplayBackgroundStyle.Auto, DisplayBackgroundStyle.Plain ->
        if (liquidGlass) DisplayBackgroundStyle.GlassCanvas else style
    else -> style
}

/**
 * App-wide display background. Glow and glass-canvas treatments are static
 * radial gradients (one root canvas, no per-item blur), so they stay smooth.
 * Animated glow only reads the phase inside the draw phase so the root tree
 * never recomposes each frame.
 */
@Composable
fun RockDisplayBackground(
    style: DisplayBackgroundStyle,
    glowAnimated: Boolean,
    reduceMotion: Boolean,
    liquidGlass: Boolean,
    liquidGlassBeta: Boolean,
    blur: GlassBlur,
    darkTheme: Boolean,
    backgroundImagePath: String? = null,
    backgroundImageDim: Float = 0.45f,
    backgroundImageBlur: Float = 0f,
    backgroundImageFit: BackgroundImageFit = BackgroundImageFit.Crop,
    backgroundImagePosition: BackgroundImagePosition = BackgroundImagePosition.Center,
    content: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val resolved = resolvedDisplayBackgroundStyle(style, liquidGlass)
    val animate = glowAnimated && !reduceMotion &&
        (resolved == DisplayBackgroundStyle.Glow || resolved == DisplayBackgroundStyle.GlassCanvas)
    // A slow glow does not need a new full-screen draw every display frame.
    // Ten updates per second keeps the drift smooth while leaving the main
    // thread and GPU free for scrolling, typing and download progress.
    var glowPhase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(animate) {
        if (!animate) {
            glowPhase = 0f
            return@LaunchedEffect
        }
        var direction = 1f
        while (true) {
            delay(100L)
            glowPhase += direction * (0.1f / 18f)
            if (glowPhase >= 1f || glowPhase <= 0f) {
                glowPhase = glowPhase.coerceIn(0f, 1f)
                direction = -direction
            }
        }
    }
    val blurBoost = when (blur) {
        GlassBlur.Off -> 0.55f
        GlassBlur.Low -> 0.8f
        GlassBlur.Medium -> 1f
        GlassBlur.High -> 1.25f
    }
    val radiusScale = when (blur) {
        GlassBlur.Off -> 0.7f
        GlassBlur.Low -> 0.85f
        GlassBlur.Medium -> 1f
        GlassBlur.High -> 1.15f
    }
    val betaBoost = if (liquidGlassBeta) 1.18f else 1f
    val baseGlowAlpha = (if (darkTheme) 0.36f else 0.28f) * blurBoost * betaBoost
    val showGradient = resolved == DisplayBackgroundStyle.Gradient ||
        resolved == DisplayBackgroundStyle.GlassCanvas
    val showGlow = resolved == DisplayBackgroundStyle.Glow ||
        resolved == DisplayBackgroundStyle.GlassCanvas
    val bgOpaque = remember(colors.background) { colors.background.copy(alpha = 1f) }
    val gradientBrush = remember(showGradient, colors.background, colors.primary, colors.tertiary, darkTheme, betaBoost) {
        if (showGradient) {
            Brush.verticalGradient(
                colors = listOf(
                    colors.background.copy(alpha = 1f),
                    colors.primary.copy(alpha = (if (darkTheme) 0.22f else 0.16f) * betaBoost),
                    colors.background.copy(alpha = 1f),
                    colors.tertiary.copy(alpha = (if (darkTheme) 0.18f else 0.12f) * betaBoost)
                )
            )
        } else {
            null
        }
    }

    val backgroundBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = null,
        backgroundImagePath
    ) {
        value = backgroundImagePath?.let { path ->
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(path)
                    if (!file.isFile) return@runCatching null
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, bounds)
                    var sample = 1
                    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1440) sample *= 2
                    BitmapFactory.decodeFile(
                        file.absolutePath,
                        BitmapFactory.Options().apply { inSampleSize = sample }
                    )?.asImageBitmap()
                }.getOrNull()
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(bgOpaque)
            .then(if (gradientBrush != null) Modifier.background(gradientBrush) else Modifier)
            .drawBehind {
                if (!showGlow) return@drawBehind
                val phase = glowPhase
                val drift = sin(phase * Math.PI.toFloat()) * 0.045f
                val pulse = 1f + sin(phase * Math.PI.toFloat() * 2f) * 0.12f
                val glowAlpha = (baseGlowAlpha * pulse).coerceIn(0f, 0.54f)
                fun glow(color: Color, x: Float, y: Float, radius: Float, alpha: Float) {
                    val center = Offset(size.width * x, size.height * y)
                    val r = (size.minDimension * radius * radiusScale).coerceAtLeast(1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(color.copy(alpha = alpha), Color.Transparent),
                            center = center,
                            radius = r
                        ),
                        radius = r,
                        center = center
                    )
                }
                glow(colors.secondary, 0.12f + drift, 0.08f, 0.62f, glowAlpha)
                glow(colors.tertiary, 0.92f - drift, 0.30f + drift / 2f, 0.58f, glowAlpha * 0.9f)
                glow(colors.primary, 0.55f + drift / 2f, 0.96f, 0.64f, glowAlpha * 0.85f)
            }
    ) {
        backgroundBitmap?.let { bitmap ->
            val alignment = when (backgroundImagePosition) {
                BackgroundImagePosition.Center -> Alignment.Center
                BackgroundImagePosition.Top -> Alignment.TopCenter
                BackgroundImagePosition.Bottom -> Alignment.BottomCenter
            }
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (backgroundImageBlur > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Modifier.blur(backgroundImageBlur.dp)
                        } else {
                            Modifier
                        }
                    ),
                contentScale = if (backgroundImageFit == BackgroundImageFit.Crop) {
                    ContentScale.Crop
                } else {
                    ContentScale.Fit
                },
                alignment = alignment
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(colors.background.copy(alpha = backgroundImageDim.coerceIn(0f, 0.85f)))
            )
        }
        content()
    }
}

/**
 * Alpha for screen/scaffold/header backgrounds. Translucent enough for the
 * root glow/gradient/glass canvas to show through every screen, while the
 * root canvas itself stays opaque and text contrast is validated in theme.
 */
internal fun displayBackgroundAlpha(
    style: DisplayBackgroundStyle,
    liquidGlass: Boolean,
    liquidGlassBeta: Boolean,
    blur: GlassBlur,
    hasBackgroundImage: Boolean = false
): Float {
    val resolved = resolvedDisplayBackgroundStyle(style, liquidGlass)
    if (resolved == DisplayBackgroundStyle.Plain && !hasBackgroundImage) return 1f
    if (hasBackgroundImage && resolved == DisplayBackgroundStyle.Plain) return 0.82f
    val base = when (blur) {
        GlassBlur.Off -> 0.92f
        GlassBlur.Low -> 0.84f
        GlassBlur.Medium -> 0.76f
        GlassBlur.High -> 0.68f
    }
    return (base - if (liquidGlassBeta) 0.06f else 0f).coerceIn(0.62f, 1f)
}

/** Surface alpha multiplier for cards, sheets, dialogs and navigation. */
internal fun glassSurfaceAlphaFactor(blur: GlassBlur, liquidGlassBeta: Boolean): Float {
    val blurFactor = when (blur) {
        GlassBlur.Off -> 1.18f
        GlassBlur.Low -> 1.08f
        GlassBlur.Medium -> 1f
        GlassBlur.High -> 0.92f
    }
    return blurFactor * if (liquidGlassBeta) 0.94f else 1f
}
