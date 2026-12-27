package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DocumentStats
import com.example.data.model.EditorTabState
import com.example.data.model.ToolbarKeyItem
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalEditorPalette

@Composable
fun ExtendedShortcutToolbar(
    keys: List<ToolbarKeyItem>,
    onKeyClick: (ToolbarKeyItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalEditorPalette.current
    HorizontalDivider(color = palette.divider)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.surface)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        keys.forEach { item ->
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.surfaceElevated)
                    .clickable { onKeyClick(item) }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("shortcut_key_${item.name.lowercase()}"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = item.label,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = when (item) {
                        ToolbarKeyItem.TAB, ToolbarKeyItem.COMMENT, ToolbarKeyItem.DUPLICATE -> palette.primary
                        ToolbarKeyItem.DELETE_LINE -> palette.error
                        ToolbarKeyItem.LEFT, ToolbarKeyItem.RIGHT, ToolbarKeyItem.UP, ToolbarKeyItem.DOWN -> palette.secondary
                        else -> palette.textPrimary
                    },
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun EditorStatusBar(
    tab: EditorTabState,
    stats: DocumentStats,
    wordWrap: Boolean,
    onTapPosition: () -> Unit,
    onTapEncoding: () -> Unit,
    onTapLineEnding: () -> Unit,
    onTapLanguage: () -> Unit,
    onTapStats: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalEditorPalette.current
    HorizontalDivider(color = palette.divider)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .background(palette.surface)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (tab.isReadOnly) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Read-only mode",
                    tint = palette.primary,
                    modifier = Modifier.size(12.dp),
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "RO",
                    fontFamily = JetBrainsMono,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.primary,
                )
            }
        }

        StatusPill(
            text = if (stats.selectionLength > 0) {
                "Ln ${stats.cursorLine}, Col ${stats.cursorColumn} (${stats.selectionLength} sel)"
            } else {
                "Ln ${stats.cursorLine}, Col ${stats.cursorColumn}"
            },
            color = palette.textPrimary,
            onClick = onTapPosition,
            tag = "status_position",
        )
        StatusPill(
            text = tab.encoding.label,
            color = palette.secondary,
            onClick = onTapEncoding,
            tag = "status_encoding",
        )
        StatusPill(
            text = tab.lineEnding.label,
            color = palette.textSecondary,
            onClick = onTapLineEnding,
            tag = "status_eol",
        )
        StatusPill(
            text = tab.language.shortCode,
            color = palette.primary,
            onClick = onTapLanguage,
            tag = "status_language",
        )
        StatusPill(
            text = if (wordWrap) "WRAP" else "NOWRAP",
            color = palette.textMuted,
            onClick = onTapStats,
            tag = "status_wrap",
        )
        StatusPill(
            text = "${stats.words}w · ${stats.characters}c",
            color = palette.textMuted,
            onClick = onTapStats,
            tag = "status_counts",
        )
    }
}

@Composable
private fun StatusPill(
    text: String,
    color: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    tag: String,
) {
    Text(
        text = text,
        fontFamily = JetBrainsMono,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Medium,
        color = color,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 5.dp, vertical = 4.dp)
            .testTag(tag),
    )
}
