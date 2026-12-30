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

    /** 20 dp — breathing room inside generous cards. */
    val lg = 20.dp

    /** 24 dp — separation between content groups. */
    val xl = 24.dp

    /** 32 dp — page-level section breaks and bottom breathing room. */
    val xxl = 32.dp

    /** The 16 dp gutter used by every top-level screen. */
    val screen = 16.dp
}

/**
 * One corner-radius scale for the whole app (Primer Material).
 *
 * Every card, button, sheet, chip and dialog picks one of these five
 * steps; screens never invent a radius. Pill is only for fully round
 * controls such as the search pill and avatars set to round.
 */
object RockRadius {
    /** 6 dp — tags, small chips, code blocks. */
    val xs = 6.dp

    /** 10 dp — buttons, inputs, small controls. */
    val sm = 10.dp

    /** 14 dp — cards and list rows. The default card radius. */
    val md = 14.dp

    /** 20 dp — large cards, navigation bar, dialogs. */
    val lg = 20.dp

    /** 28 dp — bottom sheets and hero surfaces. */
    val xl = 28.dp

    /** Fully round — search pill, round avatars, toggle tracks. */
    val pill = 999.dp
}

/** Flat Primer-style surfaces: separation comes from the 1 dp border, not shadow. */
object RockElevation {
    val flat = 0.dp
    val raised = 2.dp
    val overlay = 6.dp
}

/** The single border width used by cards, inputs and dividers. */
val RockBorderWidth = 1.dp
