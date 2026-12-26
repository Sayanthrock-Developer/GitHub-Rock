package com.sayanthrock.githubrock.core.util

import android.app.Activity
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.WindowManager
import com.sayanthrock.githubrock.data.settings.DisplayRefreshRate
import kotlin.math.abs
import kotlin.math.roundToInt

/** Tolerance in Hz to match fractional panel rates such as 59.94 Hz or 119.88 Hz. */
internal const val REFRESH_RATE_MATCH_TOLERANCE_HZ = 1.5f

data class DisplayModeInfo(
    val modeId: Int,
    val physicalWidth: Int,
    val physicalHeight: Int,
    val refreshRate: Float,
    val alternativeRefreshRates: List<Float> = emptyList(),
) {
    val roundedHz: Int get() = refreshRate.roundToInt()
    val pixelCount: Long get() = physicalWidth.toLong() * physicalHeight.toLong()
}

data class DisplayRefreshOption(
    val rate: DisplayRefreshRate,
    val supported: Boolean,
    val matchedMode: DisplayModeInfo?,
    val actualHz: Float,
    val isSeamless: Boolean,
    val isCurrent: Boolean,
)

data class ResolvedDisplayRefreshSnapshot(
    val currentMode: DisplayModeInfo?,
    val options: List<DisplayRefreshOption>,
    val highestSupportedHz: Int?,
    val currentHz: Int?,
)

data class AppliedRefreshRateTarget(
    val preferredDisplayModeId: Int,
    val preferredRefreshRate: Float,
    val powerSavingsBalanced: Boolean,
)

private data class CandidateRefreshRate(
    val roundedHz: Int,
    val actualHz: Float,
    val mode: DisplayModeInfo,
    val isDirect: Boolean,
)

/**
 * Builds the complete, deduplicated list of refresh-rate options supported by a display,
 * including both discrete [DisplayModeInfo] entries and Android 12+ LTPO
 * [DisplayModeInfo.alternativeRefreshRates], sorted from highest Hz to lowest.
 */
fun buildDisplayRefreshSnapshot(
    currentMode: DisplayModeInfo?,
    supportedModes: List<DisplayModeInfo>,
    selected: DisplayRefreshRate,
): ResolvedDisplayRefreshSnapshot {
    val effectiveModes = when {
        supportedModes.isNotEmpty() -> supportedModes
        currentMode != null -> listOf(currentMode)
        else -> emptyList()
    }

    val candidates = buildList {
        effectiveModes.forEach { mode ->
            if (mode.refreshRate.isFinite() && mode.refreshRate > 0f) {
                val rounded = mode.refreshRate.roundToInt()
                if (rounded > 0) {
                    add(CandidateRefreshRate(rounded, mode.refreshRate, mode, isDirect = true))
                }
            }
            mode.alternativeRefreshRates.forEach { altHz ->
                if (altHz.isFinite() && altHz > 0f) {
                    val rounded = altHz.roundToInt()
                    if (rounded > 0) {
                        add(CandidateRefreshRate(rounded, altHz, mode, isDirect = false))
                    }
                }
            }
        }
    }

    val bestByHz = candidates
        .groupBy { it.roundedHz }
        .mapValues { (bucketHz, group) ->
            group.minWith(
                compareBy<CandidateRefreshRate> { if (it.isDirect) 0 else 1 }
                    .thenBy { if (it.mode.matchesResolution(currentMode)) 0 else 1 }
                    .thenBy { abs(it.actualHz - bucketHz.toFloat()) }
                    .thenByDescending { it.mode.pixelCount },
            )
        }

    val currentRoundedHz = currentMode?.refreshRate
        ?.takeIf { it.isFinite() && it > 0f }
        ?.roundToInt()
        ?.takeIf { it > 0 }

    val discoveredFixed = bestByHz.values
        .sortedByDescending { it.roundedHz }
        .map { candidate ->
            DisplayRefreshOption(
                rate = DisplayRefreshRate.Fixed(candidate.roundedHz),
                supported = true,
                matchedMode = candidate.mode,
                actualHz = candidate.actualHz,
                isSeamless = !candidate.isDirect,
                isCurrent = currentRoundedHz == candidate.roundedHz,
            )
        }
        .toMutableList()

    if (selected is DisplayRefreshRate.Fixed) {
        val alreadyListed = discoveredFixed.any { option ->
            val optionHz = option.rate.hz ?: return@any false
            optionHz == selected.hz || abs(option.actualHz - selected.hz.toFloat()) <= REFRESH_RATE_MATCH_TOLERANCE_HZ
        }
        if (!alreadyListed) {
            val unsupportedOption = DisplayRefreshOption(
                rate = selected,
                supported = false,
                matchedMode = null,
                actualHz = selected.hz.toFloat(),
                isSeamless = false,
                isCurrent = false,
            )
            val insertIndex = discoveredFixed.indexOfFirst { (it.rate.hz ?: 0) < selected.hz }
            if (insertIndex >= 0) discoveredFixed.add(insertIndex, unsupportedOption)
            else discoveredFixed.add(unsupportedOption)
        }
    }

    val allOptions = buildList {
        add(
            DisplayRefreshOption(
                rate = DisplayRefreshRate.Automatic,
                supported = true,
                matchedMode = currentMode,
                actualHz = currentMode?.refreshRate ?: 0f,
                isSeamless = false,
                isCurrent = false,
            ),
        )
        addAll(discoveredFixed)
    }

    val highestHz = bestByHz.keys.maxOrNull() ?: currentRoundedHz
    return ResolvedDisplayRefreshSnapshot(
        currentMode = currentMode,
        options = allOptions,
        highestSupportedHz = highestHz,
        currentHz = currentRoundedHz,
    )
}

/**
 * Resolves the exact window layout target for [selection], preferring a discrete
 * [DisplayModeInfo] at [currentMode]'s physical resolution, falling back to a seamless
 * alternative refresh rate or a direct [preferredRefreshRate] hint.
 */
fun resolveAppliedRefreshRateTarget(
    selection: DisplayRefreshRate,
    currentMode: DisplayModeInfo?,
    supportedModes: List<DisplayModeInfo>,
): AppliedRefreshRateTarget {
    if (selection !is DisplayRefreshRate.Fixed) {
        return AppliedRefreshRateTarget(
            preferredDisplayModeId = 0,
            preferredRefreshRate = 0f,
            powerSavingsBalanced = true,
        )
    }

    val requestedHz = selection.hz.toFloat()
    val directMode = supportedModes
        .filter { it.refreshRate.isFinite() && abs(it.refreshRate - requestedHz) <= REFRESH_RATE_MATCH_TOLERANCE_HZ }
        .minWithOrNull(
            compareBy<DisplayModeInfo> { if (it.matchesResolution(currentMode)) 0 else 1 }
                .thenBy { abs(it.refreshRate - requestedHz) }
                .thenByDescending { it.pixelCount },
        )

    if (directMode != null) {
        return AppliedRefreshRateTarget(
            preferredDisplayModeId = directMode.modeId,
            preferredRefreshRate = 0f,
            powerSavingsBalanced = false,
        )
    }

    val seamlessRate = supportedModes
        .sortedBy { if (it.matchesResolution(currentMode)) 0 else 1 }
        .flatMap { it.alternativeRefreshRates }
        .filter { it.isFinite() && abs(it - requestedHz) <= REFRESH_RATE_MATCH_TOLERANCE_HZ }
        .minByOrNull { abs(it - requestedHz) }

    return AppliedRefreshRateTarget(
        preferredDisplayModeId = 0,
        preferredRefreshRate = seamlessRate ?: requestedHz,
        powerSavingsBalanced = false,
    )
}

private fun DisplayModeInfo.matchesResolution(other: DisplayModeInfo?): Boolean =
    other != null && physicalWidth == other.physicalWidth && physicalHeight == other.physicalHeight

fun Display.Mode.toDisplayModeInfo(): DisplayModeInfo = DisplayModeInfo(
    modeId = modeId,
    physicalWidth = physicalWidth,
    physicalHeight = physicalHeight,
    refreshRate = refreshRate,
    alternativeRefreshRates = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        alternativeRefreshRates.toList()
    } else {
        emptyList()
    },
)

fun Context.resolveActiveDisplay(viewDisplay: Display? = null): Display? {
    if (viewDisplay != null) return viewDisplay
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        runCatching { display }.getOrNull()?.let { return it }
    }
    runCatching {
        getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
    }.getOrNull()?.let { return it }
    @Suppress("DEPRECATION")
    return runCatching {
        (getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay
    }.getOrNull()
}

fun Display?.toRefreshSnapshot(selected: DisplayRefreshRate): ResolvedDisplayRefreshSnapshot {
    val current = runCatching { this?.mode?.toDisplayModeInfo() }.getOrNull()
    val modes = runCatching { this?.supportedModes?.map { it.toDisplayModeInfo() }.orEmpty() }.getOrDefault(emptyList())
    return buildDisplayRefreshSnapshot(
        currentMode = current,
        supportedModes = modes,
        selected = selected,
    )
}

private val appliedPowerSavingsWindows: MutableMap<android.view.Window, Boolean> =
    java.util.Collections.synchronizedMap(java.util.WeakHashMap())

/**
 * Applies [selection] to this activity window and returns the active display ID, if known.
 */
fun Activity.applyDisplayRefreshRate(selection: DisplayRefreshRate): Int? {
    val display = resolveActiveDisplay(window?.decorView?.display)
    val currentMode = runCatching { display?.mode?.toDisplayModeInfo() }.getOrNull()
    val supportedModes = runCatching { display?.supportedModes?.map { it.toDisplayModeInfo() }.orEmpty() }.getOrDefault(emptyList())
    val target = resolveAppliedRefreshRateTarget(selection, currentMode, supportedModes)

    val attrs = window.attributes
    if (attrs.preferredDisplayModeId != target.preferredDisplayModeId || attrs.preferredRefreshRate != target.preferredRefreshRate) {
        window.attributes = attrs.apply {
            preferredDisplayModeId = target.preferredDisplayModeId
            preferredRefreshRate = target.preferredRefreshRate
        }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        val currentWindow = window
        val previous = synchronized(appliedPowerSavingsWindows) {
            appliedPowerSavingsWindows[currentWindow]
        }
        if (previous != target.powerSavingsBalanced) {
            currentWindow.setFrameRatePowerSavingsBalanced(target.powerSavingsBalanced)
            if (previous == null) {
                currentWindow.setFrameRateBoostOnTouchEnabled(true)
            }
            synchronized(appliedPowerSavingsWindows) {
                appliedPowerSavingsWindows[currentWindow] = target.powerSavingsBalanced
            }
        }
    }
    return display?.displayId
}
