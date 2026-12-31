package com.sayanthrock.githubrock.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Material 3 Expressive spacing for the whole app.
 *
 * One generous, phone-scaled rhythm: screens breathe, cards separate clearly,
 * and every existing option keeps its place. Screens use these tokens instead
 * of inventing one-off padding, so the whole app changes together.
 */
object RockSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 22.dp
    val xl = 28.dp
    val xxl = 36.dp

    /** Expressive screen gutter; still compact enough for one-screen layouts. */
    val screen = 18.dp
}

/**
 * Material 3 Expressive corner scale for the whole app.
 *
 * Larger, friendlier radii on cards, controls, sheets and navigation.
 * Pill stays for fully round controls such as search and round avatars.
 */
object RockRadius {
    val xs = 8.dp
    val sm = 14.dp
    val md = 20.dp
    val lg = 28.dp
    val xl = 36.dp
    val pill = 999.dp
}

/** Tonal separation first; soft elevation only where a layer truly floats. */
object RockElevation {
    val flat = 0.dp
    val raised = 3.dp
    val overlay = 8.dp
}

/** The single border width used by cards, inputs and dividers. */
val RockBorderWidth = 1.dp
