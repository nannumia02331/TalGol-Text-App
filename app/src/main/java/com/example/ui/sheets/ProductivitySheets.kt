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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ClipboardEntryEntity
import com.example.data.local.MacroEntity
import com.example.data.local.SnippetEntity
import com.example.data.model.MacroActionType
import com.example.data.model.TextTransform
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalEditorPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SnippetsSheet(
    snippets: List<SnippetEntity>,
    onInsert: (SnippetEntity) -> Unit,
    onSave: (title: String, category: String, content: String) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalEditorPalette.current
    var showAddDialog by remember { mutableStateOf(false) }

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
                Column(modifier = Modifier.weight(1f)) {
                    Text("Snippets & Fixed Phrases", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    Text(
                        "Placeholders: {{DATE}}, {{TIME}}, {{FILENAME}}, {{LINE}}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                    )
                }
                IconButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add snippet", tint = palette.primary)
                }
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = palette.divider)
            LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                items(snippets, key = { it.id }) { snippet ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onInsert(snippet)
                                onDismiss()
                            }
                            .padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(snippet.title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(palette.surfaceVariant)
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                ) {
                                    Text(snippet.category, fontSize = 10.sp, color = palette.secondary)
                                }
                            }
                            Text(
                                text = snippet.content.replace("\n", " ↵ "),
                                fontFamily = JetBrainsMono,
                                fontSize = 11.5.sp,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { onDelete(snippet.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete snippet", tint = palette.textMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                    HorizontalDivider(color = palette.divider.copy(alpha = 0.4f))
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("General") }
        var content by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("New Snippet") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true)
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Phrase / Code") },
                        minLines = 3,
                        maxLines = 6,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSave(title, category, content)
                        showAddDialog = false
                    },
                    enabled = title.isNotBlank() && content.isNotBlank(),
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClipboardHistorySheet(
    itemsList: List<ClipboardEntryEntity>,
    onCaptureSystem: () -> Unit,
    onInsert: (String) -> Unit,
    onTogglePin: (ClipboardEntryEntity) -> Unit,
    onDelete: (Long) -> Unit,
    onClearUnpinned: () -> Unit,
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
                Text("Clipboard History", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary, modifier = Modifier.weight(1f))
                TextButton(onClick = onClearUnpinned) { Text("Clear") }
            }
            Row(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                OutlinedButton(onClick = onCaptureSystem, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save Current System Clipboard")
                }
            }
            HorizontalDivider(color = palette.divider)
            if (itemsList.isEmpty()) {
                Text(
                    "Copy or paste text in the editor to build your clipboard history.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                    items(itemsList, key = { it.id }) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onInsert(entry.content)
                                    onDismiss()
                                }
                                .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = entry.content.replace("\n", " ↵ "),
                                fontFamily = JetBrainsMono,
                                fontSize = 12.sp,
                                color = palette.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { onTogglePin(entry) }) {
                                Icon(
                                    imageVector = if (entry.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = if (entry.isPinned) "Unpin" else "Pin",
                                    tint = if (entry.isPinned) palette.primary else palette.textMuted,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(onClick = { onDelete(entry.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = palette.textMuted, modifier = Modifier.size(18.dp))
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
fun MacrosSheet(
    macros: List<MacroEntity>,
    onRun: (MacroEntity) -> Unit,
    onCreate: (name: String, desc: String, type: MacroActionType, find: String, replace: String, ignoreCase: Boolean, tx: TextTransform?) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalEditorPalette.current
    var showCreate by remember { mutableStateOf(false) }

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
                Column(modifier = Modifier.weight(1f)) {
                    Text("Macros & Automation", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    Text("One-tap find/replace rules and text transforms", style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                }
                IconButton(onClick = { showCreate = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = "New macro", tint = palette.primary)
                }
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = palette.divider)
            LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                items(macros, key = { it.id }) { macro ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onRun(macro)
                                onDismiss()
                            }
                            .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Run macro", tint = palette.primary, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(macro.name, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text(
                                text = macro.description.ifBlank { macro.actionType },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { onDelete(macro.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete macro", tint = palette.textMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                    HorizontalDivider(color = palette.divider.copy(alpha = 0.4f))
                }
            }
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        var find by remember { mutableStateOf("") }
        var replace by remember { mutableStateOf("") }
        var isRegex by remember { mutableStateOf(false) }
        var ignoreCase by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Create Replace Macro") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Macro Name") }, singleLine = true)
                    OutlinedTextField(value = find, onValueChange = { find = it }, label = { Text("Find pattern") }, singleLine = true)
                    OutlinedTextField(value = replace, onValueChange = { replace = it }, label = { Text("Replace with") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = isRegex, onClick = { isRegex = !isRegex }, label = { Text("Regex") })
                        FilterChip(selected = ignoreCase, onClick = { ignoreCase = !ignoreCase }, label = { Text("Ignore Case") })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val type = if (isRegex) MacroActionType.REPLACE_REGEX else MacroActionType.REPLACE_TEXT
                        onCreate(name, "$find → $replace", type, find, replace, ignoreCase, null)
                        showCreate = false
                    },
                    enabled = name.isNotBlank() && find.isNotEmpty(),
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextTransformsSheet(
    hasSelection: Boolean,
    onApply: (TextTransform) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalEditorPalette.current
    val groups = remember {
        listOf(
            "Case" to listOf(
                TextTransform.UPPERCASE to "UPPERCASE",
                TextTransform.LOWERCASE to "lowercase",
                TextTransform.TITLE_CASE to "Title Case",
                TextTransform.INVERT_CASE to "iNVERT cASE",
            ),
            "Lines" to listOf(
                TextTransform.SORT_ASC to "Sort A → Z",
                TextTransform.SORT_DESC to "Sort Z → A",
                TextTransform.SORT_NUMERIC to "Sort Numeric",
                TextTransform.REMOVE_DUPLICATES to "Remove Duplicates",
                TextTransform.REMOVE_EMPTY_LINES to "Remove Empty Lines",
                TextTransform.TRIM_TRAILING to "Trim Trailing Spaces",
                TextTransform.JOIN_LINES to "Join Lines",
                TextTransform.REVERSE_LINES to "Reverse Line Order",
                TextTransform.NUMBER_LINES to "Number Lines",
            ),
            "Encode & Format" to listOf(
                TextTransform.BASE64_ENCODE to "Base64 Encode",
                TextTransform.BASE64_DECODE to "Base64 Decode",
                TextTransform.URL_ENCODE to "URL Encode",
                TextTransform.URL_DECODE to "URL Decode",
                TextTransform.JSON_FORMAT to "JSON Pretty Print",
                TextTransform.JSON_MINIFY to "JSON Minify",
            ),
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = palette.primary)
                Column {
                    Text("Text Transform Tools", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    Text(
                        if (hasSelection) "Applies to selected text" else "Applies to entire document",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(modifier = Modifier.heightIn(max = 440.dp)) {
                groups.forEach { (groupName, entries) ->
                    item {
                        Text(
                            text = groupName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        )
                    }
                    items(entries) { (tx, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onApply(tx)
                                    onDismiss()
                                }
                                .padding(horizontal = 20.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(label, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
                        }
                        HorizontalDivider(color = palette.divider.copy(alpha = 0.4f))
                    }
                }
            }
        }
    }
}
