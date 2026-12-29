package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.TextOperations
import com.example.data.local.RecentFileEntity
import com.example.data.local.TemplateEntity
import com.example.data.model.SyntaxLanguage
import com.example.ui.theme.EditorPalette
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalEditorPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesAndTemplatesSheet(
    templates: List<TemplateEntity>,
    recentFiles: List<RecentFileEntity>,
    currentTabTitle: String,
    currentTabLanguage: SyntaxLanguage,
    currentTabContent: String,
    onOpenDeviceFile: () -> Unit,
    onNewBlankTab: () -> Unit,
    onOpenRecent: (RecentFileEntity) -> Unit,
    onTogglePinRecent: (RecentFileEntity) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onOpenTemplate: (TemplateEntity) -> Unit,
    onCreateTemplate: (name: String, ext: String, language: SyntaxLanguage, description: String, content: String) -> Unit,
    onDeleteTemplate: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalEditorPalette.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var templateToDelete by remember { mutableStateOf<TemplateEntity?>(null) }
    var recentQuery by remember { mutableStateOf("") }

    val filteredRecents = remember(recentFiles, recentQuery) {
        val q = recentQuery.trim()
        if (q.isEmpty()) recentFiles
        else recentFiles.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.languageName.contains(q, ignoreCase = true) ||
                it.encodingName.contains(q, ignoreCase = true)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text(
                    text = "Files & Templates",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Manage quick templates and jump back into recent files",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { onOpenDeviceFile(); onDismiss() },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("sheet_open_file_button"),
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open File")
                }
                OutlinedButton(
                    onClick = { onNewBlankTab(); onDismiss() },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.divider),
                    modifier = Modifier.weight(1f).testTag("sheet_blank_tab_button"),
                ) {
                    Icon(Icons.Rounded.NoteAdd, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Blank Tab", color = palette.textPrimary)
                }
            }

            HorizontalDivider(color = palette.divider)

            LazyColumn(
                modifier = Modifier.heightIn(max = 500.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
            ) {
                // ---- QUICK TEMPLATES SECTION ----
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "QUICK TEMPLATES",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                            ),
                            color = palette.primary,
                        )
                        Spacer(Modifier.width(8.dp))
                        CountBadge(count = templates.size, palette = palette)
                        Spacer(Modifier.weight(1f))
                        TextButton(
                            onClick = { showCreateDialog = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("new_template_button"),
                        ) {
                            Icon(
                                Icons.Rounded.Add,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "New",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.primary,
                            )
                        }
                    }
                }

                item {
                    if (templates.isEmpty()) {
                        Surface(
                            color = palette.surfaceElevated,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, palette.divider),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 4.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(22.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "No templates yet",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.textPrimary,
                                    )
                                    Text(
                                        "Create reusable starter files for one-tap creation.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textMuted,
                                    )
                                }
                                TextButton(onClick = { showCreateDialog = true }) {
                                    Text("Create", color = palette.primary)
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            templates.forEach { tpl ->
                                val lang = runCatching { SyntaxLanguage.valueOf(tpl.languageName) }
                                    .getOrDefault(SyntaxLanguage.fromFileName("${tpl.name}.${tpl.ext}"))
                                val badgeColor = languageBadgeColor(lang, palette)
                                TemplateCard(
                                    template = tpl,
                                    language = lang,
                                    badgeColor = badgeColor,
                                    palette = palette,
                                    onClick = {
                                        onOpenTemplate(tpl)
                                        onDismiss()
                                    },
                                    onDelete = { templateToDelete = tpl },
                                )
                            }
                        }
                    }
                }

                // ---- RECENT FILES SECTION ----
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "RECENT FILES",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                            ),
                            color = palette.primary,
                        )
                        Spacer(Modifier.width(8.dp))
                        CountBadge(count = recentFiles.size, palette = palette)
                    }
                }

                if (recentFiles.isNotEmpty()) {
                    item {
                        OutlinedTextField(
                            value = recentQuery,
                            onValueChange = { recentQuery = it },
                            placeholder = {
                                Text(
                                    "Filter recent files…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textMuted,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            trailingIcon = {
                                if (recentQuery.isNotEmpty()) {
                                    IconButton(onClick = { recentQuery = "" }) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Clear filter",
                                            tint = palette.textMuted,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.primary,
                                unfocusedBorderColor = palette.divider,
                                focusedContainerColor = palette.surfaceElevated,
                                unfocusedContainerColor = palette.surfaceElevated,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary,
                            ),
                            textStyle = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 20.dp, bottom = 10.dp)
                                .testTag("recent_files_search_input"),
                        )
                    }
                }

                if (recentFiles.isEmpty()) {
                    item {
                        RecentEmptyCard(
                            title = "No recent files yet",
                            subtitle = "Files you open or save from device storage will appear here with quick access and pinning.",
                            palette = palette,
                        )
                    }
                } else if (filteredRecents.isEmpty()) {
                    item {
                        RecentEmptyCard(
                            title = "No matching files",
                            subtitle = "Try a different keyword or clear the search filter.",
                            palette = palette,
                        )
                    }
                } else {
                    items(filteredRecents, key = { it.uriString }) { file ->
                        val lang = runCatching { SyntaxLanguage.valueOf(file.languageName) }
                            .getOrDefault(SyntaxLanguage.fromFileName(file.title))
                        val badgeColor = languageBadgeColor(lang, palette)
                        RecentFileCard(
                            file = file,
                            language = lang,
                            badgeColor = badgeColor,
                            palette = palette,
                            onOpen = {
                                onOpenRecent(file)
                                onDismiss()
                            },
                            onTogglePin = { onTogglePinRecent(file) },
                            onRemove = { onRemoveRecent(file.uriString) },
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateTemplateDialog(
            currentTabTitle = currentTabTitle,
            currentTabLanguage = currentTabLanguage,
            currentTabContent = currentTabContent,
            palette = palette,
            onSave = { name, ext, lang, desc, content ->
                onCreateTemplate(name, ext, lang, desc, content)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false },
        )
    }

    templateToDelete?.let { tpl ->
        AlertDialog(
            onDismissRequest = { templateToDelete = null },
            containerColor = palette.surfaceElevated,
            title = {
                Text("Delete Template?", color = palette.textPrimary)
            },
            text = {
                Text(
                    "Remove \"${tpl.name}.${tpl.ext}\" from Quick Templates? This won't affect any open tabs or saved files.",
                    color = palette.textSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTemplate(tpl.id)
                        templateToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_template_button"),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { templateToDelete = null }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            },
        )
    }
}

@Composable
private fun CountBadge(count: Int, palette: EditorPalette) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(palette.primaryContainer)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "$count",
            fontFamily = JetBrainsMono,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = palette.onPrimaryContainer,
        )
    }
}

@Composable
private fun TemplateCard(
    template: TemplateEntity,
    language: SyntaxLanguage,
    badgeColor: Color,
    palette: EditorPalette,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        color = palette.surfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, palette.divider),
        modifier = Modifier
            .width(136.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("template_card_${template.name}_${template.ext}"),
    ) {
        Column(modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 10.dp, end = 2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(badgeColor.copy(alpha = 0.16f))
                        .border(1.dp, badgeColor.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = language.shortCode,
                        fontFamily = JetBrainsMono,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                    )
                }
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDelete)
                        .testTag("delete_template_${template.id}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete ${template.name}.${template.ext}",
                        tint = palette.textMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${template.name}.${template.ext}",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 8.dp),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = language.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 8.dp),
            )
        }
    }
}

@Composable
private fun RecentFileCard(
    file: RecentFileEntity,
    language: SyntaxLanguage,
    badgeColor: Color,
    palette: EditorPalette,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onRemove: () -> Unit,
) {
    val borderColor = if (file.isPinned) palette.primary.copy(alpha = 0.55f) else palette.divider
    val containerColor = if (file.isPinned) {
        palette.primaryContainer.copy(alpha = 0.22f)
    } else {
        palette.surfaceElevated
    }
    val relativeTime = remember(file.lastOpenedAt) { formatRelativeTime(file.lastOpenedAt) }
    val cleanEncoding = remember(file.encodingName) {
        file.encodingName.replace("_", "-")
    }

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 2.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Color-coded language badge square
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(badgeColor.copy(alpha = 0.16f))
                    .border(1.dp, badgeColor.copy(alpha = 0.38f), RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = language.shortCode.take(4),
                    fontFamily = JetBrainsMono,
                    fontSize = if (language.shortCode.length > 3) 9.sp else 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor,
                    maxLines = 1,
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = file.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp,
                        ),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (file.isPinned) {
                        Spacer(Modifier.width(5.dp))
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = "Pinned",
                            tint = palette.primary,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
                Spacer(Modifier.height(5.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MetaPill(text = TextOperations.formatBytes(file.sizeBytes), palette = palette)
                    MetaPill(text = cleanEncoding, palette = palette)
                    Text(
                        text = relativeTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            IconButton(onClick = onTogglePin) {
                Icon(
                    imageVector = if (file.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                    contentDescription = if (file.isPinned) "Unpin ${file.title}" else "Pin ${file.title}",
                    tint = if (file.isPinned) palette.primary else palette.textMuted,
                    modifier = Modifier.size(19.dp),
                )
            }
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove ${file.title}",
                    tint = palette.textMuted,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun MetaPill(text: String, palette: EditorPalette) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(palette.surfaceVariant)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            fontFamily = JetBrainsMono,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Medium,
            color = palette.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun RecentEmptyCard(
    title: String,
    subtitle: String,
    palette: EditorPalette,
) {
    Surface(
        color = palette.surfaceElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, palette.divider),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(palette.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.History,
                    contentDescription = null,
                    tint = palette.onPrimaryContainer,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted,
            )
        }
    }
}

@Composable
private fun CreateTemplateDialog(
    currentTabTitle: String,
    currentTabLanguage: SyntaxLanguage,
    currentTabContent: String,
    palette: EditorPalette,
    onSave: (name: String, ext: String, language: SyntaxLanguage, description: String, content: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var ext by remember { mutableStateOf("txt") }
    var selectedLang by remember { mutableStateOf(SyntaxLanguage.PLAIN_TEXT) }
    var description by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceElevated,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "New Template",
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        name = currentTabTitle.substringBeforeLast('.')
                        ext = currentTabTitle.substringAfterLast('.', currentTabLanguage.defaultExt)
                        selectedLang = currentTabLanguage
                        content = currentTabContent.take(12_000)
                        description = "From $currentTabTitle"
                    },
                    modifier = Modifier.testTag("use_current_tab_template_button"),
                ) {
                    Text("Use Current Tab", fontSize = 11.5.sp, color = palette.primary)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("File name") },
                        placeholder = { Text("starter") },
                        singleLine = true,
                        modifier = Modifier.weight(1.7f).testTag("template_name_input"),
                    )
                    OutlinedTextField(
                        value = ext,
                        onValueChange = { ext = it.trimStart('.') },
                        label = { Text("Ext") },
                        placeholder = { Text("kt") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f).testTag("template_ext_input"),
                    )
                }

                Text(
                    "Language",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SyntaxLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = selectedLang == lang,
                            onClick = {
                                selectedLang = lang
                                if (ext.isBlank() || SyntaxLanguage.entries.any { it.defaultExt == ext }) {
                                    ext = lang.defaultExt
                                }
                            },
                            label = {
                                Text(
                                    lang.shortCode,
                                    fontFamily = JetBrainsMono,
                                    fontSize = 11.sp,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.primaryContainer,
                                selectedLabelColor = palette.onPrimaryContainer,
                            ),
                        )
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Template content") },
                    placeholder = { Text("Write starter boilerplate here…") },
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth().testTag("template_content_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name.ifBlank { "template" },
                        ext.ifBlank { selectedLang.defaultExt },
                        selectedLang,
                        description,
                        content,
                    )
                },
                modifier = Modifier.testTag("save_template_button"),
            ) {
                Text("Save Template")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textSecondary)
            }
        },
    )
}

private fun languageBadgeColor(language: SyntaxLanguage, palette: EditorPalette): Color =
    when (language) {
        SyntaxLanguage.KOTLIN -> palette.syntax.keyword
        SyntaxLanguage.JAVA -> palette.syntax.number
        SyntaxLanguage.PYTHON -> palette.syntax.function
        SyntaxLanguage.JAVASCRIPT -> palette.syntax.annotation
        SyntaxLanguage.TYPESCRIPT -> palette.syntax.type
        SyntaxLanguage.HTML -> palette.syntax.tag
        SyntaxLanguage.XML -> palette.syntax.tag
        SyntaxLanguage.CSS -> palette.syntax.attribute
        SyntaxLanguage.JSON -> palette.syntax.attribute
        SyntaxLanguage.MARKDOWN -> palette.syntax.heading
        SyntaxLanguage.SQL -> palette.syntax.keyword
        SyntaxLanguage.CPP -> palette.syntax.type
        SyntaxLanguage.BASH -> palette.syntax.string
        SyntaxLanguage.YAML -> palette.syntax.operator
        SyntaxLanguage.PLAIN_TEXT -> palette.primary
    }

private fun formatRelativeTime(timestampMs: Long): String {
    val diffMs = (System.currentTimeMillis() - timestampMs).coerceAtLeast(0L)
    val minutes = diffMs / 60_000L
    val hours = diffMs / 3_600_000L
    val days = diffMs / 86_400_000L
    return when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "${minutes}m ago"
        hours < 24 -> "${hours}h ago"
        days == 1L -> "Yesterday"
        days < 7 -> "${days}d ago"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestampMs))
    }
}
