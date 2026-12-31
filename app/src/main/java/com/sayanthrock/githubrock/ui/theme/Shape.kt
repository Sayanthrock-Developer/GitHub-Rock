package com.sayanthrock.githubrock.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Central Material 3 shape scale for GitHub Rock.
 *
 * [scale] preserves the existing Appearance shape-preset behaviour: the
 * default 0.72 scale gives the same radii the app already shipped with,
 * while other presets can tighten or loosen every component consistently.
 */
fun rockShapes(scale: Float = 0.72f): Shapes {
    val safe = if (scale.isFinite()) scale.coerceIn(0f, 1f) else 0.72f
    fun radius(max: Float) = (max * safe).dp
    return Shapes(
        extraSmall = RoundedCornerShape(radius(12f)),
        small = RoundedCornerShape(radius(20f)),
        medium = RoundedCornerShape(radius(28f)),
        large = RoundedCornerShape(radius(40f)),
        extraLarge = RoundedCornerShape(radius(56f))
    )
}

/** Default GitHub Rock Material 3 shapes. */
val RockShapes: Shapes = rockShapes()

/** Custom shape tokens for recurring GitHub Rock surfaces. */
object RockShapeTokens {
    val card = RoundedCornerShape(20.dp)
    val bottomSheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val outgoingMessageBubble = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = 18.dp,
        bottomEnd = 4.dp
    )
    val incomingMessageBubble = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = 4.dp,
        bottomEnd = 18.dp
    )
}
