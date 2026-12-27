package com.example.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.TextOperations
import com.example.data.model.DocumentStats
import com.example.data.model.EditorTabState
import com.example.data.model.GrepLineResult
import com.example.data.model.LineEnding
import com.example.data.model.SyntaxLanguage
import com.example.data.model.TextEncoding
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalEditorPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EncodingSheet(
    current: TextEncoding,
    hasLinkedFile: Boolean,
    onReopen: (TextEncoding) -> Unit,
    onConvert: (TextEncoding) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalEditorPalette.current
    var convertMode by remember { mutableStateOf(!hasLinkedFile) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(
                text = "Character Encoding",
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            if (hasLinkedFile) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ModePill("Re-open as", !convertMode, Modifier.weight(1f)) { convertMode = false }
                    ModePill("Convert for Save", convertMode, Modifier.weight(1f)) { convertMode = true }
                }
            } else {
                Text(
                    text = "Select encoding used when saving this document.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
            HorizontalDivider(color = palette.divider)
            LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                items(TextEncoding.entries) { enc ->
                    val selected = enc == current
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (convertMode || !hasLinkedFile) onConvert(enc) else onReopen(enc)
                                onDismiss()
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = enc.label,
                                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMono),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) palette.primary else palette.textPrimary,
                            )
                            Text(
                                text = if (enc.writeBom) "${enc.charsetName} with Byte Order Mark" else enc.charsetName,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted,
                            )
                        }
                        if (selected) {
                            Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = palette.primary)
                        }
                    }
                    HorizontalDivider(color = palette.divider.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@Composable
private fun ModePill(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalEditorPalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) palette.primaryContainer else palette.surfaceElevated)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) palette.onPrimaryContainer else palette.textSecondary,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LineEndingSheet(
    current: LineEnding,
    onSelect: (LineEnding) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalEditorPalette.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(
                text = "Line Ending Format",
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            LineEnding.entries.forEach { ending ->
                val desc = when (ending) {
                    LineEnding.LF -> "Unix / Linux / macOS / Android (\\n)"
                    LineEnding.CRLF -> "Windows standard (\\r\\n)"
                    LineEnding.CR -> "Classic Mac OS (\\r)"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelect(ending)
                            onDismiss()
                        }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ending.label,
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                            color = if (ending == current) palette.primary else palette.textPrimary,
                        )
                        Text(text = desc, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                    }
                    if (ending == current) {
                        Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = palette.primary)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguageSheet(
    current: SyntaxLanguage,
    onSelect: (SyntaxLanguage) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalEditorPalette.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(
                text = "Syntax Highlighting",
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                items(SyntaxLanguage.entries) { lang ->
                    val selected = lang == current
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelect(lang)
                                onDismiss()
                            }
                            .padding(horizontal = 20.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(46.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (selected) palette.primaryContainer else palette.surfaceElevated)
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = lang.shortCode,
                                fontFamily = JetBrainsMono,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) palette.onPrimaryContainer else palette.textSecondary,
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = lang.displayName,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (selected) palette.primary else palette.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        if (selected) {
                            Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = palette.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GoToLineDialog(
    maxLines: Int,
    currentLine: Int,
    onJump: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var input by remember { mutableStateOf(currentLine.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Go to Line") },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { s -> input = s.filter { it.isDigit() } },
                label = { Text("Line number (1 – $maxLines)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth().testTag("goto_line_input"),
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val target = input.toIntOrNull()?.coerceIn(1, maxLines) ?: currentLine
                    onJump(target)
                    onDismiss()
                },
                modifier = Modifier.testTag("goto_line_confirm"),
            ) { Text("Jump") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun RenameTabDialog(
    currentTitle: String,
    onRename: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var input by remember { mutableStateOf(currentTitle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename Document") },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text("File name (e.g. notes.md)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("rename_tab_input"),
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (input.isNotBlank()) onRename(input.trim())
                    onDismiss()
                },
                enabled = input.isNotBlank(),
            ) { Text("Rename") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsSheet(
    tab: EditorTabState,
    stats: DocumentStats,
    onDismiss: () -> Unit,
) {
    val palette = LocalEditorPalette.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = "Document Statistics", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
            Text(text = "${tab.title} · ${tab.language.displayName}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Words", stats.words.toString(), Modifier.weight(1f))
                StatCard("Chars", stats.characters.toString(), Modifier.weight(1f))
                StatCard("Lines", stats.lines.toString(), Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("No Spaces", stats.charactersNoSpaces.toString(), Modifier.weight(1f))
                StatCard("Paragraphs", stats.paragraphs.toString(), Modifier.weight(1f))
                StatCard("Size", TextOperations.formatBytes(stats.byteSize.toLong()), Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Read Time", "${stats.readingTimeMinutes} min", Modifier.weight(1f))
                StatCard("Cursor", "Ln ${stats.cursorLine}:${stats.cursorColumn}", Modifier.weight(1f))
                StatCard("Selection", "${stats.selectionLength} ch", Modifier.weight(1f))
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = "Encoding: ${tab.encoding.label}  ·  Line Ending: ${tab.lineEnding.label}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = palette.textMuted,
            )
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    val palette = LocalEditorPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceElevated)
            .padding(12.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
            color = palette.primary,
            maxLines = 1,
        )
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksSheet(
    tab: EditorTabState,
    onJumpToLine: (Int) -> Unit,
    onToggleBookmarkLine: (Int) -> Unit,
    onToggleCurrentLine: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalEditorPalette.current
    val lines = remember(tab.value.text) { tab.value.text.split('\n') }
    val sorted = remember(tab.bookmarks) { tab.bookmarks.sorted() }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Bookmarks (${sorted.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onToggleCurrentLine) {
                    Text("Toggle Current")
                }
            }
            if (sorted.isEmpty()) {
                Text(
                    text = "No bookmarks yet. Tap any line number in the gutter to bookmark it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(sorted) { lineNum ->
                        val preview = lines.getOrNull(lineNum - 1)?.trim()?.ifEmpty { "(blank line)" } ?: ""
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onJumpToLine(lineNum)
                                    onDismiss()
                                }
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = palette.bookmarkColor, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "L$lineNum",
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                color = palette.primary,
                                fontSize = 12.sp,
                                modifier = Modifier.width(44.dp),
                            )
                            Text(
                                text = preview,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { onToggleBookmarkLine(lineNum) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove bookmark", tint = palette.textMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrepResultsSheet(
    query: String,
    results: List<GrepLineResult>,
    onJump: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalEditorPalette.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(
                text = "Grep Results (${results.size} lines)",
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Text(
                text = "Query: \"$query\"",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                color = palette.textSecondary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
            HorizontalDivider(color = palette.divider, modifier = Modifier.padding(top = 8.dp))
            if (results.isEmpty()) {
                Text(
                    text = "No matching lines found.",
                    color = palette.textMuted,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(results) { res ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onJump(res.startOffset)
                                    onDismiss()
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "L${res.lineNumber}",
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                color = palette.primary,
                                fontSize = 12.sp,
                                modifier = Modifier.width(48.dp),
                            )
                            Text(
                                text = res.lineText.trim().ifEmpty { "(blank)" },
                                fontFamily = JetBrainsMono,
                                fontSize = 12.sp,
                                color = palette.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(palette.primaryContainer)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text("${res.matchCount}×", fontSize = 10.sp, color = palette.onPrimaryContainer, fontFamily = JetBrainsMono)
                            }
                        }
                        HorizontalDivider(color = palette.divider.copy(alpha = 0.4f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabSwitcherSheet(
    tabs: List<EditorTabState>,
    activeTabId: String,
    onSelect: (String) -> Unit,
    onClose: (String) -> Unit,
    onSaveAll: () -> Unit,
    onCloseAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalEditorPalette.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Open Tabs (${tabs.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onSaveAll(); onDismiss() }) {
                    Icon(Icons.Rounded.Save, contentDescription = "Save all", tint = palette.primary)
                }
                OutlinedButton(onClick = { onCloseAll(); onDismiss() }) {
                    Text("Close All", fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = palette.divider)
            LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                items(tabs, key = { it.id }) { tab ->
                    val isActive = tab.id == activeTabId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isActive) palette.primaryContainer.copy(alpha = 0.35f) else palette.surface)
                            .clickable {
                                onSelect(tab.id)
                                onDismiss()
                            }
                            .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            tint = if (isActive) palette.primary else palette.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = tab.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isActive) palette.primary else palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (tab.isModified) {
                                    Box(Modifier.size(7.dp).clip(CircleShape).background(palette.modifiedDot))
                                }
                                if (tab.isReadOnly) {
                                    Icon(Icons.Rounded.Lock, contentDescription = "Read-only", tint = palette.textMuted, modifier = Modifier.size(13.dp))
                                }
                            }
                            Text(
                                text = "${tab.language.shortCode} · ${tab.encoding.label} · ${tab.value.text.length} chars",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                            )
                        }
                        IconButton(onClick = { onClose(tab.id) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close tab", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                    HorizontalDivider(color = palette.divider.copy(alpha = 0.4f))
                }
            }
        }
    }
}
