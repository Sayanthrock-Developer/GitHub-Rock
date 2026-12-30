package com.sayanthrock.githubrock.ui.layout

/**
 * Pure layout maths for DPI scaling and curved-edge displays.
 *
 * Curved glass distorts and can clip the outermost few dp, and the system
 * does not always report that zone as a window inset. A small guard keeps
 * cards, text and touch targets on the flat, readable part of the panel
 * while the themed background still fills the whole screen.
 */
internal fun curvedEdgeGuardDp(screenWidthDp: Int, isTv: Boolean): Int = when {
    isTv -> 0
    screenWidthDp <= 0 -> 8
    screenWidthDp <= 320 -> 4
    screenWidthDp <= 360 -> 8
    screenWidthDp <= 430 -> 10
    screenWidthDp <= 600 -> 12
    else -> 0
}

/**
 * Cap the in-app display-size multiplier so the effective layout width never
 * drops below 340 dp. Without this, "Large" display size on a narrow or
 * high-DPI phone squeezes rows until labels truncate and controls collide.
 */
internal fun adaptiveDensityScale(requestedScale: Float, screenWidthDp: Int): Float {
    val safeRequested = if (requestedScale.isFinite()) requestedScale.coerceIn(0.80f, 1.20f) else 1f
    if (screenWidthDp <= 0) return safeRequested
    val maxScaleForFit = screenWidthDp / 340f
    // Very narrow / very high-DPI panels need a lower floor to still fit.
    return minOf(safeRequested, maxScaleForFit).coerceAtLeast(0.70f)
}

/**
 * Cap combined system + in-app font scaling to a level fixed-height
 * controls and navigation labels can still fit, scaled by screen width.
 * Smaller text choices are never raised.
 */
internal fun adaptiveFontScale(requestedScale: Float, screenWidthDp: Int): Float {
    val safeRequested = if (requestedScale.isFinite()) requestedScale.coerceAtLeast(0.70f) else 1f
    val cap = when {
        screenWidthDp in 1..320 -> 1.15f
        screenWidthDp in 321..360 -> 1.25f
        screenWidthDp in 361..430 -> 1.35f
        screenWidthDp in 431..600 -> 1.45f
        else -> 1.55f
    }
    return minOf(safeRequested, cap)
}

/** Centre phone-style content on tablets/foldables instead of stretching it edge to edge. */
internal fun contentMaxWidthDp(screenWidthDp: Int, isTv: Boolean): Int = when {
    isTv -> 10000
    screenWidthDp > 840 -> 840
    screenWidthDp > 600 -> 720
    else -> 10000
}
