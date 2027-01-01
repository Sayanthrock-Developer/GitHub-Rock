package com.sayanthrock.githubrock.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.ui.theme.LocalReduceMotion

/**
 * Skeleton placeholder rows shown while a list is loading, so the screen
 * keeps the shape of the coming content instead of a lone spinner on a
 * blank page. Behaviour studied from komi-store list loading; written in
 * GitHub-Rock's own design. Animation stops when reduce motion is on.
 */
@Composable
fun RockSkeletonList(
    label: String,
    modifier: Modifier = Modifier,
    rows: Int = 4,
) {
    val reduceMotion = LocalReduceMotion.current
    val alpha = if (reduceMotion) {
        0.55f
    } else {
        val transition = rememberInfiniteTransition(label = "rock-skeleton")
        val animated by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.75f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 750),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "rock-skeleton-alpha",
        )
        animated
    }
    val block = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { stateDescription = label },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        repeat(rows.coerceIn(1, 8)) { index ->
            Row(
                modifier = Modifier.fillMaxWidth().alpha(alpha),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(block)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(if (index % 2 == 0) 0.72f else 0.55f)
                            .height(14.dp)
                            .clip(CircleShape)
                            .background(block)
                    )
                    Box(
                        Modifier
                            .fillMaxWidth(if (index % 2 == 0) 0.45f else 0.62f)
                            .height(11.dp)
                            .clip(CircleShape)
                            .background(block)
                    )
                }
            }
        }
    }
}
