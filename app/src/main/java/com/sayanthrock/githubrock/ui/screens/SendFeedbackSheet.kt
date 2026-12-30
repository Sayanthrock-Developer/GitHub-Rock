package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sayanthrock.githubrock.core.diagnostics.FeedbackCategory
import com.sayanthrock.githubrock.core.diagnostics.FeedbackTopic
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.motion.LocalRockMotion
import com.sayanthrock.githubrock.ui.motion.RockMotion
import com.sayanthrock.githubrock.ui.motion.rockPressScale
import com.sayanthrock.githubrock.ui.theme.LocalReduceMotion
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import java.util.Locale

// GitHub caps issue titles at 256 chars; the longest category prefix "[Change request]: " adds 18.
private const val MAX_TITLE_LENGTH = 238

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun SendFeedbackSheet(
    title: String,
    onTitleChange: (String) -> Unit,
    description: String,
    onDescriptionChange: (String) -> Unit,
    selectedCategory: FeedbackCategory,
    onCategoryChange: (FeedbackCategory) -> Unit,
    selectedTopic: FeedbackTopic,
    onTopicChange: (FeedbackTopic) -> Unit,
    includeDeviceInfo: Boolean,
    onIncludeDeviceInfoChange: (Boolean) -> Unit,
    canSubmitDirectly: Boolean,
    submitting: Boolean,
    errorMessage: String?,
    onSubmit: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val canSend = !submitting && title.isNotBlank() && description.isNotBlank()

    ModalBottomSheet(
        onDismissRequest = { if (!submitting) onDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        scrimColor = Color.Black.copy(alpha = 0.55f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = RockSpacing.xl)
                .padding(bottom = RockSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(RockSpacing.lg)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr("Send feedback"),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    enabled = !submitting,
                    modifier = Modifier.rockPressScale(
                        enabled = !submitting,
                        pressedScale = 0.9f,
                        shape = CircleShape
                    )
                ) {
                    Icon(
                        imageVector = RockIcon.Close.vector(),
                        contentDescription = tr("Close"),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                FeedbackFieldLabel(label = tr("Title"), required = true)
                FeedbackTextField(
                    value = title,
                    onValueChange = { if (it.length <= MAX_TITLE_LENGTH) onTitleChange(it) },
                    placeholder = tr("Title"),
                    singleLine = true,
                    enabled = !submitting,
                    cornerRadius = 28.dp,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next
                    )
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                FeedbackFieldLabel(label = tr("Description"), required = true)
                FeedbackTextField(
                    value = description,
                    onValueChange = onDescriptionChange,
                    placeholder = tr("Description"),
                    singleLine = false,
                    minLines = 4,
                    maxLines = 8,
                    enabled = !submitting,
                    cornerRadius = 22.dp,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences
                    )
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                FeedbackSectionLabel(text = tr("Category"))
                FlowRow(
                    modifier = Modifier.fillMaxWidth().selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FeedbackCategory.entries.forEach { category ->
                        FeedbackOptionChip(
                            label = tr(category.label),
                            selected = category == selectedCategory,
                            enabled = !submitting,
                            onClick = { onCategoryChange(category) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                FeedbackSectionLabel(text = tr("Topic"))
                FlowRow(
                    modifier = Modifier.fillMaxWidth().selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FeedbackTopic.entries.forEach { topic ->
                        FeedbackOptionChip(
                            label = tr(topic.label),
                            selected = topic == selectedTopic,
                            enabled = !submitting,
                            onClick = { onTopicChange(topic) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(RockRadius.md))
                        .toggleable(
                            value = includeDeviceInfo,
                            enabled = !submitting,
                            role = Role.Checkbox,
                            onValueChange = onIncludeDeviceInfoChange
                        )
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = includeDeviceInfo,
                        onCheckedChange = null,
                        enabled = !submitting
                    )
                    Spacer(Modifier.width(RockSpacing.xs))
                    Text(
                        text = tr("Include app version & Android device info"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                errorMessage?.let { message ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(RockRadius.md),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = message,
                            modifier = Modifier.padding(RockSpacing.sm),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }

                Button(
                    onClick = if (canSubmitDirectly) onSubmit else onOpenInBrowser,
                    enabled = canSend,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .rockPressScale(enabled = canSend, pressedScale = 0.98f, shape = CircleShape),
                    shape = CircleShape
                ) {
                    if (submitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = LocalContentColor.current
                        )
                        Spacer(Modifier.width(RockSpacing.xs))
                        Text(tr("Sending…"), fontWeight = FontWeight.SemiBold)
                    } else {
                        Text(
                            text = if (canSubmitDirectly) tr("Submit issue") else tr("Open in GitHub"),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (canSubmitDirectly && title.isNotBlank() && description.isNotBlank()) {
                    OutlinedButton(
                        onClick = onOpenInBrowser,
                        enabled = !submitting,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = CircleShape
                    ) {
                        Text(tr("Open in browser"), fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackFieldLabel(label: String, required: Boolean = false) {
    Text(
        text = if (required) "$label *" else label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun FeedbackSectionLabel(text: String) {
    Text(
        text = text.uppercase(Locale.ROOT),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Medium,
        letterSpacing = 1.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun FeedbackTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    singleLine: Boolean,
    enabled: Boolean,
    cornerRadius: Dp,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    val shape = RoundedCornerShape(cornerRadius)
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        shape = shape,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
            )
        },
        keyboardOptions = keyboardOptions,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            errorIndicatorColor = Color.Transparent
        )
    )
}

@Composable
private fun FeedbackOptionChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(RockRadius.md)
    val duration = if (LocalReduceMotion.current || LocalRockMotion.current.reduceMotion) 0 else RockMotion.Fast
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(duration),
        label = "feedback chip container"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(duration),
        label = "feedback chip content"
    )

    Surface(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick
            )
            .rockPressScale(enabled = enabled, pressedScale = 0.94f, shape = shape),
        shape = shape,
        color = containerColor,
        contentColor = contentColor
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
