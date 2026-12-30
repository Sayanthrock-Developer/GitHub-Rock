package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.core.util.DisplayRefreshOption
import com.sayanthrock.githubrock.core.util.REFRESH_RATE_MATCH_TOLERANCE_HZ
import com.sayanthrock.githubrock.core.util.ResolvedDisplayRefreshSnapshot
import com.sayanthrock.githubrock.core.util.resolveActiveDisplay
import com.sayanthrock.githubrock.core.util.toRefreshSnapshot
import com.sayanthrock.githubrock.data.settings.DisplayRefreshRate
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.motion.rockPressScale
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun rememberDisplayRefreshSnapshot(selected: DisplayRefreshRate): ResolvedDisplayRefreshSnapshot {
    val context = LocalContext.current
    val view = LocalView.current
    var displayEpoch by remember { mutableIntStateOf(0) }

    val activeDisplay = remember(context, view.display, displayEpoch) {
        context.resolveActiveDisplay(view.display)
    }
    val activeDisplayId = activeDisplay?.displayId

    DisposableEffect(context, activeDisplayId) {
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) {
                displayEpoch++
            }

            override fun onDisplayRemoved(displayId: Int) {
                if (activeDisplayId == null || activeDisplayId == displayId) {
                    displayEpoch++
                }
            }

            override fun onDisplayChanged(displayId: Int) {
                if (activeDisplayId == null || activeDisplayId == displayId) {
                    displayEpoch++
                }
            }
        }
        displayManager?.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        onDispose {
            displayManager?.unregisterDisplayListener(listener)
        }
    }

    return remember(activeDisplay, selected, displayEpoch) {
        activeDisplay.toRefreshSnapshot(selected)
    }
}

@Composable
fun DisplayRefreshRateControl(
    selected: DisplayRefreshRate,
    onSelected: (DisplayRefreshRate) -> Unit,
    snapshot: ResolvedDisplayRefreshSnapshot? = null,
) {
    val resolvedSnapshot = snapshot ?: rememberDisplayRefreshSnapshot(selected)
    val currentMode = resolvedSnapshot.currentMode
    val currentHz = resolvedSnapshot.currentHz
    val highestHz = resolvedSnapshot.highestSupportedHz

    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = RockSpacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(RockRadius.md),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.13f),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.DisplaySettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = tr("Screen refresh rate"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    val headerSubtitle = buildString {
                        if (currentMode != null) {
                            append("${currentMode.physicalWidth}×${currentMode.physicalHeight} · ${currentMode.roundedHz} Hz")
                            if (highestHz != null && highestHz != currentMode.roundedHz) {
                                append(" · ")
                                append(tr("Up to $highestHz Hz"))
                            }
                        } else {
                            append(tr("Choose a refresh rate for this app"))
                        }
                    }
                    Text(
                        text = headerSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (currentHz != null) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    ) {
                        Text(
                            text = "$currentHz Hz",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                        )
                    }
                }
            }

            resolvedSnapshot.options.forEach { option ->
                val isSelected = isOptionSelected(option, selected)
                RefreshRateOptionRow(
                    option = option,
                    selected = isSelected,
                    currentHz = currentHz,
                    onClick = { onSelected(option.rate) },
                )
            }

            Text(
                text = tr("All refresh rates reported by this display are shown automatically. Android may adjust the final rate for battery saver, thermal limits, or system policy."),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = RockSpacing.xxs),
            )
        }
    }
}

@Composable
private fun RefreshRateOptionRow(
    option: DisplayRefreshOption,
    selected: Boolean,
    currentHz: Int?,
    onClick: () -> Unit,
) {
    val available = option.supported
    val containerColor = when {
        selected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f)
        available -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.62f)
        else -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.24f)
    }
    val border = if (selected) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.72f))
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (available) 0.45f else 0.22f))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                enabled = available,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .rockPressScale(enabled = available),
        shape = RoundedCornerShape(RockRadius.md),
        color = containerColor,
        border = border,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RadioButton(
                selected = selected,
                onClick = null,
                enabled = available,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = when (val rate = option.rate) {
                            is DisplayRefreshRate.Automatic -> tr("Automatic (System)")
                            is DisplayRefreshRate.Fixed -> "${rate.hz} Hz"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (available) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val tierLabel = refreshTierBadge(option)
                    if (tierLabel != null) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        ) {
                            Text(
                                text = tr(tierLabel),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                            )
                        }
                    }
                    if (option.isCurrent && available) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = tr("Active"),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                            )
                        }
                    }
                }

                val subtitle = when (option.rate) {
                    is DisplayRefreshRate.Automatic -> buildString {
                        append(tr("Adapts automatically to system smoothness & power"))
                        if (currentHz != null) {
                            append(" · $currentHz Hz")
                        }
                    }
                    is DisplayRefreshRate.Fixed -> {
                        val mode = option.matchedMode
                        when {
                            !available -> tr("Not supported on this display")
                            mode != null -> buildString {
                                append("${mode.physicalWidth}×${mode.physicalHeight} · ${option.actualHz.roundToInt()} Hz")
                                if (option.isSeamless) {
                                    append(" · ")
                                    append(tr("Seamless"))
                                }
                            }
                            else -> "${option.actualHz.roundToInt()} Hz"
                        }
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected) {
                Text(
                    text = tr("Selected"),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun isOptionSelected(option: DisplayRefreshOption, selected: DisplayRefreshRate): Boolean {
    if (option.rate == selected) return true
    if (option.rate is DisplayRefreshRate.Fixed && selected is DisplayRefreshRate.Fixed) {
        return option.rate.hz == selected.hz
    }
    return false
}

private fun refreshTierBadge(option: DisplayRefreshOption): String? {
    val hz = option.rate.hz ?: return null
    if (!option.supported) return null
    return when {
        hz >= 144 -> "Ultra"
        hz >= 90 -> "Smooth"
        hz >= 60 -> "Standard"
        else -> "Battery"
    }
}
