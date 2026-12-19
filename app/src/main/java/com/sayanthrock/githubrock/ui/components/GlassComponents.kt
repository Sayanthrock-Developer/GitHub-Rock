package com.sayanthrock.githubrock.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.foundation.BorderStroke
import com.sayanthrock.githubrock.data.settings.GlassBlur
import com.sayanthrock.githubrock.ui.theme.LocalGlassBlur
import com.sayanthrock.githubrock.ui.theme.LocalLiquidGlass
import com.sayanthrock.githubrock.data.settings.DisplayBackgroundStyle
import com.sayanthrock.githubrock.ui.theme.LocalDisplayBackgroundStyle
import com.sayanthrock.githubrock.ui.theme.LocalLiquidGlassBeta
import com.sayanthrock.githubrock.ui.theme.RockShapes
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.ui.theme.rockSurfaceBorder
import com.sayanthrock.githubrock.ui.theme.rockSurfaceColor
import com.sayanthrock.githubrock.ui.theme.RockSurfaceRole
import com.sayanthrock.githubrock.ui.theme.rockSurfaceTokens
import com.sayanthrock.githubrock.ui.motion.rockPressScale
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/**
 * GitHub Rock's primary content surface.
 *
 * The legacy GlassCard name is retained for source compatibility. Normally it
 * is a clean tonal surface; with the Liquid glass design style it becomes a
 * translucent glass surface with a diagonal sheen and refractive border.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(RockSpacing.md),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val isTv = (LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
    var focused = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val interactionModifier = if (onClick == null) {
        Modifier
    } else {
        Modifier
            .onFocusChanged { focused.value = it.isFocused }
            .focusable()
            .clickable(role = Role.Button, onClick = onClick)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(interactionModifier)
            .rockPressScale(enabled = onClick != null),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(RockShapes.Card),
        color = rockSurfaceColor(RockSurfaceRole.Card),
        border = if (isTv && onClick != null && focused.value) {
            BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
        } else {
            rockSurfaceBorder()
        },
        tonalElevation = rockSurfaceTokens(RockSurfaceRole.Card).elevation,
        shadowElevation = 3.dp
    ) {
        Box(
            modifier = Modifier
                .background(
                    // Rock 2.0 card wash: a soft accent-to-tertiary diagonal
                    // tint on every card, in every theme. Gradient only,
                    // never per-item blur, so lists stay smooth.
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.07f),
                            Color.Transparent,
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.05f)
                        )
                    )
                )
                .then(
                    if (LocalLiquidGlass.current) {
                        // Diagonal sheen: bright top-left highlight fading to a soft
                        // tint, giving the liquid-glass refraction feel without blur.
                        Modifier.background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = sheenAlpha()),
                                    MaterialTheme.colorScheme.primary.copy(alpha = sheenAlpha() * 0.45f),
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = sheenAlpha() * 0.4f)
                                )
                            )
                        )
                    } else Modifier
                )
                .padding(contentPadding)
        ) {
            // Accent keyline along the top edge of every card.
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth(0.42f)
                    .height(3.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f),
                                Color.Transparent
                            )
                        ),
                        androidx.compose.foundation.shape.RoundedCornerShape(50)
                    )
            )
            content()
        }
    }
}

/** Applies the standard Rock background used by every screen. */
@Composable
fun Modifier.rockBackground(): Modifier =
    if (!LocalLiquidGlass.current && LocalDisplayBackgroundStyle.current == DisplayBackgroundStyle.Auto ||
        LocalDisplayBackgroundStyle.current == DisplayBackgroundStyle.Plain
    ) this else this.background(
        Brush.verticalGradient(
            colors = listOf(
                MaterialTheme.colorScheme.background,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                MaterialTheme.colorScheme.background
            )
        )
    )

@Composable
private fun sheenAlpha(): Float {
    val betaBoost = if (LocalLiquidGlassBeta.current) 0.05f else 0f
    return when (LocalGlassBlur.current) {
        GlassBlur.Off -> 0.05f
        GlassBlur.Low -> 0.11f
        GlassBlur.Medium -> 0.16f
        GlassBlur.High -> 0.22f
    } + betaBoost
}
