package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.SearchHistoryEntity
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalEditorPalette
import com.example.ui.viewmodel.SearchUiState

@Composable
fun SearchReplaceBar(
    state: SearchUiState,
    history: List<SearchHistoryEntity>,
    onQueryChange: (String) -> Unit,
    onReplacementChange: (String) -> Unit,
    onToggleIgnoreCase: () -> Unit,
    onToggleRegex: () -> Unit,
    onToggleWholeWord: () -> Unit,
    onFindPrev: () -> Unit,
    onFindNext: () -> Unit,
    onToggleReplaceRow: () -> Unit,
    onReplaceCurrent: () -> Unit,
    onReplaceAll: () -> Unit,
    onOpenGrep: () -> Unit,
    onClose: () -> Unit,
) {
    val palette = LocalEditorPalette.current

    AnimatedVisibility(visible = state.isVisible) {
        Surface(
            color = palette.surface,
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Find row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 4.dp, top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.surfaceElevated)
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                    ) {
                        BasicTextField(
                            value = state.query,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = palette.textPrimary,
                                fontFamily = JetBrainsMono,
                            ),
                            cursorBrush = SolidColor(palette.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_query_input"),
                        )
                        if (state.query.isEmpty()) {
                            Text(
                                text = "Find text or regex...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textMuted,
                            )
                        }
                    }

                    Spacer(Modifier.width(6.dp))

                    val counterText = when {
                        state.errorMessage != null -> "ERR"
                        state.query.isEmpty() -> ""
                        state.matches.isEmpty() -> "0/0"
                        else -> "${state.activeMatchIndex + 1}/${state.matches.size}"
                    }
                    if (counterText.isNotEmpty()) {
                        Text(
                            text = counterText,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = if (state.errorMessage != null || state.matches.isEmpty()) palette.error else palette.primary,
                            modifier = Modifier.padding(horizontal = 2.dp),
                        )
                    }

                    IconButton(onClick = onFindPrev, modifier = Modifier.testTag("search_prev_button")) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Previous match",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(onClick = onFindNext, modifier = Modifier.testTag("search_next_button")) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Next match",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(onClick = onClose, modifier = Modifier.testTag("search_close_button")) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close search",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // Replace row
                AnimatedVisibility(visible = state.showReplace) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 6.dp, top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.surfaceElevated)
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                        ) {
                            BasicTextField(
                                value = state.replacement,
                                onValueChange = onReplacementChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = palette.textPrimary,
                                    fontFamily = JetBrainsMono,
                                ),
                                cursorBrush = SolidColor(palette.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("replace_input"),
                            )
                            if (state.replacement.isEmpty()) {
                                Text(
                                    text = "Replace with...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textMuted,
                                )
                            }
                        }
                        TextButton(
                            onClick = onReplaceCurrent,
                            enabled = state.matches.isNotEmpty(),
                            modifier = Modifier.testTag("replace_one_button"),
                        ) {
                            Text("Replace", fontSize = 12.sp)
                        }
                        TextButton(
                            onClick = onReplaceAll,
                            enabled = state.query.isNotEmpty(),
                            modifier = Modifier.testTag("replace_all_button"),
                        ) {
                            Text("All", fontSize = 12.sp)
                        }
                    }
                }

                // Options row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SearchToggleChip(
                        label = "Aa",
                        selected = !state.ignoreCase,
                        onClick = onToggleIgnoreCase,
                        tag = "toggle_case_chip",
                    )
                    SearchToggleChip(
                        label = "\\b",
                        selected = state.wholeWord,
                        onClick = onToggleWholeWord,
                        tag = "toggle_word_chip",
                    )
                    SearchToggleChip(
                        label = ".*",
                        selected = state.useRegex,
                        onClick = onToggleRegex,
                        tag = "toggle_regex_chip",
                    )
                    SearchToggleChip(
                        label = "Replace",
                        selected = state.showReplace,
                        onClick = onToggleReplaceRow,
                        icon = Icons.Rounded.FindReplace,
                        tag = "toggle_replace_chip",
                    )
                    SearchToggleChip(
                        label = "Grep (${state.grepResults.size})",
                        selected = false,
                        onClick = onOpenGrep,
                        icon = Icons.Rounded.FormatListBulleted,
                        tag = "open_grep_chip",
                    )

                    if (state.query.isEmpty() && history.isNotEmpty()) {
                        Spacer(Modifier.width(4.dp))
                        history.take(5).forEach { entry ->
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.surfaceVariant)
                                    .clickable { onQueryChange(entry.query) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = entry.query,
                                    color = palette.textSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                if (state.errorMessage != null) {
                    Text(
                        text = state.errorMessage,
                        color = palette.error,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                    )
                }

                Spacer(Modifier.height(4.dp))
                HorizontalDivider(color = palette.divider)
            }
        }
    }
}

@Composable
private fun SearchToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    val palette = LocalEditorPalette.current
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) palette.primaryContainer else palette.surfaceElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) palette.onPrimaryContainer else palette.textSecondary,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) palette.onPrimaryContainer else palette.textSecondary,
                fontFamily = if (label.length <= 2) JetBrainsMono else MaterialTheme.typography.labelMedium.fontFamily,
            )
        }
    }
}
