package com.sayanthrock.githubrock.ui.theme

import androidx.compose.ui.unit.dp

/**
 * One spacing scale for the whole app.
 *
 * Screens and components should reach for these tokens instead of inventing
 * one-off padding values. The scale follows a 4 dp grid and is tuned for a
 * typical phone: compact enough that cards and headers do not take over
 * the screen, while related controls still stay clearly separated.
 */
object RockSpacing {
    /** 4 dp — icon-to-label gaps, tiny optical adjustments. */
    val xxs = 4.dp

    /** 8 dp — inline gaps inside a row. */
    val xs = 8.dp

    /** 12 dp — gaps between related controls. */
    val sm = 12.dp

    /** 16 dp — default screen gutter and card content padding. */
    val md = 16.dp

    /** 18 dp — breathing room inside generous cards. */
    val lg = 18.dp

    /** 20 dp — separation between content groups. */
    val xl = 20.dp

    /** 24 dp — page-level section breaks and bottom breathing room. */
    val xxl = 24.dp

    /** The 16 dp gutter used by every top-level screen. */
    val screen = 16.dp
}
