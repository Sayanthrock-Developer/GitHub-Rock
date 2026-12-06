package com.sayanthrock.githubrock.ui.screens

import android.content.Context
import android.view.WindowManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.sayanthrock.githubrock.data.settings.DisplayRefreshRate
import com.sayanthrock.githubrock.ui.components.GlassCard

@Suppress("DEPRECATION")
@Composable
fun DisplayRefreshRateControl(
    selected: DisplayRefreshRate,
    onSelected: (DisplayRefreshRate) -> Unit,
) {
    val context = LocalContext.current
    val supportedRates = remember(context) {
        val display = (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay
        display.supportedModes
            .filter { mode ->
                minOf(mode.physicalWidth, mode.physicalHeight) == 1080 &&
                    maxOf(mode.physicalWidth, mode.physicalHeight) == 2400
            }
            .map { it.refreshRate.roundToInt() }
            .toSet()
    }

    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Default.DisplaySettings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column {
                    Text("Screen refresh rate", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Choose a display mode for this app",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            DisplayRefreshRate.entries.forEach { option ->
                val available = option == DisplayRefreshRate.Automatic || option.hz?.let { it in supportedRates } == true
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable(enabled = available) {
                        onSelected(option)
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected == option) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (available) 0.55f else 0.2f),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selected == option,
                            onClick = { if (available) onSelected(option) },
                            enabled = available,
                        )
                        Column(modifier = Modifier.weight(1f).padding(start = 6.dp)) {
                            Text(
                                when (option) {
                                    DisplayRefreshRate.Automatic -> "Automatic"
                                    else -> "1080 × 2400 · ${option.hz} Hz"
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (available) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (selected == option) FontWeight.SemiBold else FontWeight.Normal,
                            )
                            if (!available) {
                                Text(
                                    "Not supported by this display",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (selected == option) {
                            Text("Selected", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            Text(
                "Only modes reported by Android for this display can be selected. The setting affects GitHub Rock, not the whole device.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}
