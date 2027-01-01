package com.sayanthrock.githubrock.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * GitHub Rock's semantic Material 3 Expressive shape vocabulary.
 * Components consume roles instead of inventing radii; the selected global
 * shape scale applies consistently to controls, cards, sheets and navigation.
 */
object RockShapes {
    @Composable
    private fun radius(max: Float): androidx.compose.ui.unit.Dp {
        val raw = LocalRockShapeScale.current
        val scale = if (raw.isFinite()) raw.coerceIn(0f, 1f) else 0.72f
        return (max * scale).dp
    }

    val Control: androidx.compose.ui.unit.Dp @Composable get() = radius(28f)
    val SmallCard: androidx.compose.ui.unit.Dp @Composable get() = radius(40f)
    val Card: androidx.compose.ui.unit.Dp @Composable get() = radius(40f)
    val LargeCard: androidx.compose.ui.unit.Dp @Composable get() = radius(56f)
    val Sheet: androidx.compose.ui.unit.Dp @Composable get() = radius(72f)
    val Navigation: androidx.compose.ui.unit.Dp @Composable get() = radius(56f)
    val Pill: androidx.compose.ui.unit.Dp @Composable get() = radius(999f)

    @Composable fun controlShape(): Shape = RoundedCornerShape(Control)
    @Composable fun smallCardShape(): Shape = RoundedCornerShape(SmallCard)
    @Composable fun cardShape(): Shape = RoundedCornerShape(Card)
    @Composable fun largeCardShape(): Shape = RoundedCornerShape(LargeCard)
    @Composable fun pillShape(): Shape = RoundedCornerShape(Pill)
}

object RockSurfaceAlpha {
    const val Background = 1f
    const val Low = 0.92f
    const val Medium = 0.96f
    const val High = 0.98f
    const val Interactive = 0.96f
    const val Selected = 1f
    const val Border = 0.55f
}

/** One semantic surface role for every major UI layer. */
sealed interface RockSurfaceRole {
    data object Background : RockSurfaceRole
    data object Card : RockSurfaceRole
    data object Elevated : RockSurfaceRole
    data object Interactive : RockSurfaceRole
    data object Selected : RockSurfaceRole
    data object Navigation : RockSurfaceRole
    data object Sheet : RockSurfaceRole
    data object Code : RockSurfaceRole
}

@Composable
fun rockSurfaceColor(role: RockSurfaceRole): Color {
    val tokens = rockSurfaceTokens(role)
    // Material 3 Expressive tonal layers: each role sits on its own
    // surface-container step so cards, controls and sheets read as a
    // clear hierarchy in light, dark, AMOLED and dynamic colour.
    val base = when (role) {
        RockSurfaceRole.Background -> MaterialTheme.colorScheme.background
        RockSurfaceRole.Card -> MaterialTheme.colorScheme.surfaceContainerLow
        RockSurfaceRole.Elevated -> MaterialTheme.colorScheme.surfaceContainerHigh
        RockSurfaceRole.Interactive -> MaterialTheme.colorScheme.surfaceContainer
        RockSurfaceRole.Selected -> MaterialTheme.colorScheme.primaryContainer
        RockSurfaceRole.Navigation -> MaterialTheme.colorScheme.surfaceContainerHigh
        RockSurfaceRole.Sheet -> MaterialTheme.colorScheme.surfaceContainerLow
        RockSurfaceRole.Code -> MaterialTheme.colorScheme.surfaceContainerLowest
    }
    return base.copy(alpha = tokens.opacity)
}

@Composable
fun rockSurfaceBorder(role: RockSurfaceRole = RockSurfaceRole.Card): BorderStroke {
    val tokens = rockSurfaceTokens(role)
    val liquid = LocalLiquidGlass.current
    return when {
        liquid -> BorderStroke(
            width = 1.4.dp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f * tokens.borderAlpha)
        )
        // Borderless tonal separation by default in 2027 Material 3 Expressive;
        // GitHub Primer (0.85 border pref), High Contrast, and raised user border
        // settings still render crisp outlines.
        tokens.borderAlpha < 0.25f -> BorderStroke(0.dp, Color.Transparent)
        else -> BorderStroke(
            width = RockBorderWidth,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = (tokens.borderAlpha * 2.2f).coerceIn(0.28f, 0.90f))
        )
    }
}

@Composable
fun rockContentColor(role: RockSurfaceRole): Color = when (role) {
    RockSurfaceRole.Selected -> MaterialTheme.colorScheme.onPrimaryContainer
    else -> MaterialTheme.colorScheme.onSurface
}
