package com.sayanthrock.githubrock.ui.components

import com.sayanthrock.githubrock.ui.theme.RockRadius

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.motion.LocalRockMotion
import com.sayanthrock.githubrock.ui.motion.RockMotion
import com.sayanthrock.githubrock.ui.motion.rockPressScale
import com.sayanthrock.githubrock.ui.theme.LocalReduceMotion
import com.sayanthrock.githubrock.ui.theme.RockShapes
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.ui.theme.RockSurfaceRole
import com.sayanthrock.githubrock.ui.theme.rockSurfaceBorder
import com.sayanthrock.githubrock.ui.theme.rockSurfaceColor
import com.sayanthrock.githubrock.ui.theme.tabular

/** TopAppBar colors that block scrolled-list bleed while matching theme tint. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rockTopAppBarColors(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
    containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.97f),
    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
    titleContentColor = MaterialTheme.colorScheme.onSurface,
    actionIconContentColor = MaterialTheme.colorScheme.onSurface,
)

/** State-change duration honouring both reduce-motion switches; 0 = instant. */
@Composable
private fun rockStateMillis(baseMillis: Int = RockMotion.Fast): Int =
    if (LocalReduceMotion.current || LocalRockMotion.current.reduceMotion) 0 else baseMillis

@Composable
fun StandardScreenHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    // Curved floating top bar: one Liquid Aurora glass header card on every
    // screen that uses the standard header, with room for large text and curved edges.
    val headerShape = RoundedCornerShape(RockRadius.xl)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassSpecular(shape = headerShape),
        shape = headerShape,
        color = rockSurfaceColor(RockSurfaceRole.Card),
        border = rockSurfaceBorder(RockSurfaceRole.Card),
        shadowElevation = 4.dp
    ) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = RockSpacing.md, vertical = RockSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
    ) {
        Box(
            Modifier
                .size(width = 40.dp, height = 4.dp)
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.tertiary
                        )
                    )
                )
        )
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        subtitle?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
    }
}

@Composable
fun StandardSectionHeader(
    title: String,
    supporting: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = RockSpacing.xxs),
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        )
        Text(
            title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        supporting?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StandardSettingsGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RockShapes.cardShape(),
        color = rockSurfaceColor(RockSurfaceRole.Card),
        border = rockSurfaceBorder(RockSurfaceRole.Card)
    ) {
        Column(
            modifier = Modifier.liquidGlassSpecular(RockShapes.cardShape()),
            content = content
        )
    }
}

@Composable
fun StandardSettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = RockSpacing.md + 40.dp + RockSpacing.sm),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    )
}

@Composable
fun StandardSettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
    destructive: Boolean = false,
    selected: Boolean = false,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null
) {
    val accent = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val stateMillis = rockStateMillis()
    val containerColor by animateColorAsState(
        targetValue = when {
            destructive -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
            selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
            else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        },
        animationSpec = tween(stateMillis),
        label = "settings row icon container",
    )
    val rowBackground by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(stateMillis),
        label = "settings row background",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 1f,
        animationSpec = tween(stateMillis),
        label = "settings row icon scale",
    )
    val isTv = (LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
    val focusedState = remember { mutableStateOf(false) }
    val interactionModifier = if (onClick == null) {
        Modifier
    } else {
        Modifier
            .onFocusChanged { focusedState.value = it.isFocused }
            .focusable(enabled = enabled)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(RockShapes.controlShape())
            .background(rowBackground)
            .then(interactionModifier)
            .graphicsLayer { alpha = if (enabled) 1f else 0.55f }
            .rockPressScale(
                enabled = onClick != null && enabled,
                pressedScale = 0.985f,
                shape = RoundedCornerShape(RockRadius.md),
                highlightColor = accent,
            )
            .then(
                when {
                    onClick != null && focusedState.value ->
                        Modifier.border(
                            BorderStroke(if (isTv) 3.dp else 2.dp, MaterialTheme.colorScheme.primary),
                            RockShapes.controlShape()
                        )
                    selected ->
                        Modifier.border(
                            BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                            RockShapes.controlShape()
                        )
                    else -> Modifier
                }
            )
            .padding(horizontal = RockSpacing.sm, vertical = RockSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(40.dp).graphicsLayer {
                scaleX = iconScale
                scaleY = iconScale
            },
            shape = RoundedCornerShape(RockRadius.md),
            color = containerColor,
            border = BorderStroke(1.dp, accent.copy(alpha = if (selected) 0.55f else 0.28f))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (destructive) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        when {
            trailing != null -> trailing()
            onClick != null -> Surface(
                modifier = Modifier.size(24.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        RockIcon.ChevronRight.vector(),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/** Screen padding whose bottom also clears the floating navigation bar, so
 * content scrolls under the transparent bar and the last item can scroll
 * fully above it. */
val StandardScreenPadding: PaddingValues
    @androidx.compose.runtime.Composable
    get() = PaddingValues(
        start = RockSpacing.screen,
        top = RockSpacing.sm,
        end = RockSpacing.screen,
        bottom = RockSpacing.xxl +
            com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current
    )

/** Expressive eyebrow accent strip paired with an uppercase section tag. */
@Composable
fun RockEyebrowLabel(
    label: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
    ) {
        Box(
            Modifier
                .size(width = 18.dp, height = 4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            maxLines = 1
        )
    }
}

/** Expressive screen header with optional tonal back pill, eyebrow tag, and trailing action. */
@Composable
fun RockScreenHeroHeader(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            Surface(
                onClick = onBack,
                modifier = Modifier.size(48.dp).rockPressScale(
                    pressedScale = 0.92f,
                    shape = RoundedCornerShape(RockRadius.md),
                ),
                shape = RoundedCornerShape(RockRadius.md),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        RockIcon.Back.vector(),
                        contentDescription = tr("Back"),
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            eyebrow?.let { RockEyebrowLabel(it) }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            subtitle?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailing?.invoke()
    }
}

/** Layered Material 3 Expressive hero surface with tonal gradient and subtle corner glow. */
@Composable
fun RockExpressiveHeroCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(RockSpacing.md),
    onClick: (() -> Unit)? = null,
    selected: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RockShapes.largeCardShape()
    val cardContent: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .liquidGlassSpecular(shape = shape, selected = selected)
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
                            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f),
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.56f)
                        )
                    )
                )
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
            )
            Box(
                modifier = Modifier.padding(contentPadding),
                content = content
            )
        }
    }
    val heroBorder = if (selected) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.85f))
    } else {
        rockSurfaceBorder(RockSurfaceRole.Elevated)
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth().rockPressScale(shape = shape),
            shape = shape,
            color = rockSurfaceColor(RockSurfaceRole.Elevated),
            border = heroBorder,
            shadowElevation = if (selected) 4.dp else 2.dp,
            content = cardContent
        )
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = rockSurfaceColor(RockSurfaceRole.Elevated),
            border = heroBorder,
            shadowElevation = if (selected) 4.dp else 2.dp,
            content = cardContent
        )
    }
}

/** Pill-shaped tonal search bar with leading icon and automatic clear action. */
@Composable
fun RockSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onSubmit: (() -> Unit)? = null,
    onClear: () -> Unit = { onQueryChange("") }
) {
    var focused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.primary.copy(alpha = if (focused) 0.95f else 0.34f),
        animationSpec = tween(rockStateMillis()),
        label = "search bar border",
    )
    val containerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (focused) 1f else 0.92f),
        animationSpec = tween(rockStateMillis()),
        label = "search bar container",
    )
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RockRadius.lg),
        color = containerColor,
        border = BorderStroke(if (focused) 2.dp else 1.2.dp, borderColor),
        shadowElevation = if (focused) 4.dp else 0.dp
    ) {
        val textFieldModifier = if (focusRequester != null) {
            Modifier.fillMaxWidth().focusRequester(focusRequester)
        } else {
            Modifier.fillMaxWidth()
        }.onFocusChanged { focused = it.isFocused }
        TextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = textFieldModifier,
            singleLine = true,
            leadingIcon = {
                Icon(
                    RockIcon.Search.vector(),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier.rockPressScale(pressedScale = 0.88f, shape = CircleShape)
                    ) {
                        Icon(
                            RockIcon.Close.vector(),
                            contentDescription = tr("Clear search"),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else null,
            placeholder = {
                Text(
                    placeholder,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            keyboardOptions = KeyboardOptions(
                imeAction = if (onSubmit != null) ImeAction.Search else ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onSearch = { onSubmit?.invoke() },
                onDone = { onSubmit?.invoke() }
            ),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent
            )
        )
    }
}

/** Pill-shaped filter chip aligned with Material 3 Expressive surface tokens. */
@Composable
fun RockFilterPill(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier.rockPressScale(
            pressedScale = 0.93f,
            shape = CircleShape,
            highlightColor = if (selected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.primary
            },
        ),
        shape = CircleShape,
        label = {
            Text(
                text = label,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
        },
        leadingIcon = leadingIcon?.let { icon ->
            {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
            selectedBorderColor = MaterialTheme.colorScheme.primary
        )
    )
}

/** Connected segmented pill switcher for 2-4 mutually exclusive modes. */
@Composable
fun <T> RockSegmentedBar(
    options: List<T>,
    selected: T,
    labelFor: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RockRadius.lg),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(4.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { option ->
                key(option) {
                    val isSelected = option == selected
                    val stateMillis = rockStateMillis(RockMotion.Standard)
                    val containerColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.Transparent
                        },
                        animationSpec = tween(stateMillis),
                        label = "segmented container",
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(stateMillis),
                        label = "segmented content",
                    )
                    val segmentScale by animateFloatAsState(
                        targetValue = if (isSelected) 1f else 0.97f,
                        animationSpec = tween(stateMillis),
                        label = "segmented scale",
                    )
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .graphicsLayer {
                                scaleX = segmentScale
                                scaleY = segmentScale
                            }
                            .clip(RoundedCornerShape(RockRadius.md))
                            .selectable(
                                selected = isSelected,
                                role = Role.Tab,
                                onClick = { onSelect(option) }
                            )
                            .rockPressScale(
                                pressedScale = 0.94f,
                                shape = RoundedCornerShape(RockRadius.md),
                                highlightColor = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            ),
                        shape = RoundedCornerShape(RockRadius.md),
                        color = containerColor,
                        contentColor = contentColor,
                        shadowElevation = if (isSelected) 3.dp else 0.dp
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = RockSpacing.xs)) {
                            Text(
                                text = labelFor(option),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Compact metric tile with tabular numerals for hero summaries. */
@Composable
fun RockStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    Surface(
        modifier = modifier,
        shape = RockShapes.smallCardShape(),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f))
    ) {
        Column(
            modifier = Modifier
                .liquidGlassSpecular(RockShapes.smallCardShape())
                .padding(horizontal = RockSpacing.sm, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.tabular,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Expressive empty/status card with tonal squircle icon and optional CTA button. */
@Composable
fun RockEmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RockShapes.cardShape(),
        color = rockSurfaceColor(RockSurfaceRole.Card),
        border = rockSurfaceBorder(RockSurfaceRole.Card)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSpecular(RockShapes.cardShape())
                .padding(horizontal = RockSpacing.md, vertical = RockSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(RockRadius.md),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                FilledTonalButton(
                    onClick = onAction,
                    shape = CircleShape,
                    modifier = Modifier.rockPressScale(pressedScale = 0.94f, shape = CircleShape)
                ) {
                    Text(actionLabel, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
