package com.example.ui.sheets

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EditorSettings
import com.example.data.model.LineEnding
import com.example.data.model.TextEncoding
import com.example.data.model.ToolbarKeyItem
import com.example.ui.theme.EditorFontId
import com.example.ui.theme.EditorThemeId
import com.example.ui.theme.HighlighterSchemeId
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalEditorPalette
import com.example.ui.theme.overrideSyntax
import com.example.ui.theme.palette
import com.example.ui.theme.resolveEditorFontFamily
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: EditorSettings,
    onUpdateTheme: (EditorThemeId) -> Unit,
    onUpdateHighlighterScheme: (HighlighterSchemeId) -> Unit,
    onUpdateFont: (EditorFontId) -> Unit,
    onImportExternalFont: (Uri) -> Unit,
    onRemoveExternalFont: () -> Unit,
    onUpdateFontSize: (Float) -> Unit,
    onUpdateLineSpacing: (Float) -> Unit,
    onUpdateTabSize: (Int) -> Unit,
    onUpdateSettings: ((EditorSettings) -> EditorSettings) -> Unit,
    onUpdateToolbarKeys: (List<ToolbarKeyItem>) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val palette = LocalEditorPalette.current

    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) onImportExternalFont(uri)
    }

    val resolvedPreviewFont = remember(settings.fontId, settings.customFontPath) {
        resolveEditorFontFamily(settings.fontId, settings.customFontPath)
    }

    Surface(
        color = palette.background,
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                }
                Text("Editor Settings", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
            }
            HorizontalDivider(color = palette.divider)

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Themes (14 curated options)
                item { SectionHeader("Editor Themes (${EditorThemeId.entries.size})") }
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        EditorThemeId.entries.forEach { id ->
                            val preview = id.palette()
                            val selected = id == settings.themeId
                            Column(
                                modifier = Modifier
                                    .width(130.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(preview.surface)
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) preview.primary else preview.divider,
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    .clickable { onUpdateTheme(id) }
                                    .padding(12.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Box(Modifier.size(12.dp).clip(CircleShape).background(preview.primary))
                                    Box(Modifier.size(12.dp).clip(CircleShape).background(preview.secondary))
                                    Box(Modifier.size(12.dp).clip(CircleShape).background(preview.syntax.keyword))
                                    Spacer(Modifier.weight(1f))
                                    if (selected) {
                                        Icon(Icons.Rounded.Check, contentDescription = "Active", tint = preview.primary, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(id.displayName, style = MaterialTheme.typography.labelLarge, color = preview.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(if (id.isDark) "Dark" else "Light", style = MaterialTheme.typography.labelSmall, color = preview.textMuted)
                            }
                        }
                    }
                }

                // Syntax Highlighter Schemes (11 options, decoupled from theme)
                item { SectionHeader("Syntax Highlighter Scheme (${HighlighterSchemeId.entries.size})") }
                item {
                    SettingsCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HighlighterSchemeId.entries.forEach { scheme ->
                                val previewSyntax = scheme.overrideSyntax(settings.themeId.palette().syntax, palette.isDark)
                                val selected = scheme == settings.highlighterSchemeId
                                Column(
                                    modifier = Modifier
                                        .width(126.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(palette.editorBackground)
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) palette.primary else palette.divider,
                                            shape = RoundedCornerShape(12.dp),
                                        )
                                        .clickable { onUpdateHighlighterScheme(scheme) }
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(9.dp).clip(CircleShape).background(previewSyntax.keyword))
                                        Box(Modifier.size(9.dp).clip(CircleShape).background(previewSyntax.string))
                                        Box(Modifier.size(9.dp).clip(CircleShape).background(previewSyntax.function))
                                        Box(Modifier.size(9.dp).clip(CircleShape).background(previewSyntax.type))
                                        Box(Modifier.size(9.dp).clip(CircleShape).background(previewSyntax.number))
                                        Spacer(Modifier.weight(1f))
                                        if (selected) {
                                            Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = palette.primary, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                    Text(
                                        text = scheme.displayName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) palette.primary else palette.textPrimary,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        // Live syntax preview
                        val liveSample = remember(palette.syntax) {
                            buildAnnotatedString {
                                withStyle(SpanStyle(color = palette.syntax.keyword, fontWeight = FontWeight.Bold)) { append("fun ") }
                                withStyle(SpanStyle(color = palette.syntax.function)) { append("greet") }
                                append("(")
                                withStyle(SpanStyle(color = palette.syntax.type)) { append("String") }
                                append(") = ")
                                withStyle(SpanStyle(color = palette.syntax.string)) { append("\"Hello\"") }
                                withStyle(SpanStyle(color = palette.syntax.comment)) { append(" // ") }
                                withStyle(SpanStyle(color = palette.syntax.number)) { append("42") }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.editorBackground)
                                .padding(10.dp),
                        ) {
                            Text(
                                text = liveSample,
                                fontFamily = resolvedPreviewFont,
                                fontSize = settings.fontSizeSp.sp,
                            )
                        }
                    }
                }

                // Font & Sizing + External Font Import
                item { SectionHeader("Font & Sizing") }
                item {
                    SettingsCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            EditorFontId.entries.forEach { font ->
                                if (font == EditorFontId.CUSTOM && settings.customFontPath == null) return@forEach
                                val label = if (font == EditorFontId.CUSTOM) {
                                    settings.customFontName ?: "Custom"
                                } else font.displayName
                                val fam = if (font == EditorFontId.CUSTOM) {
                                    resolveEditorFontFamily(font, settings.customFontPath)
                                } else font.family
                                FilterChip(
                                    selected = font == settings.fontId,
                                    onClick = { onUpdateFont(font) },
                                    label = { Text(label, fontFamily = fam, fontSize = 12.sp, maxLines = 1) },
                                )
                            }
                        }

                        // External Font (.ttf / .otf) Picker
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    fontPickerLauncher.launch(
                                        arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/x-font-otf", "*/*")
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.FontDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (settings.customFontName != null) "Replace Font (.ttf/.otf)" else "Import External Font (.ttf/.otf)",
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (settings.customFontPath != null) {
                                IconButton(onClick = onRemoveExternalFont) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove custom font",
                                        tint = palette.error,
                                    )
                                }
                            }
                        }

                        if (settings.customFontName != null) {
                            Text(
                                text = "Imported font: ${settings.customFontName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondary,
                            )
                        }

                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Font Size: ${settings.fontSizeSp.toInt()} sp",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                        )
                        Slider(
                            value = settings.fontSizeSp,
                            onValueChange = onUpdateFontSize,
                            valueRange = 10f..28f,
                            steps = 17,
                        )
                        Text(
                            "Line Spacing: ${String.format(Locale.US, "%.2f", settings.lineSpacingMultiplier)}×",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                        )
                        Slider(
                            value = settings.lineSpacingMultiplier,
                            onValueChange = onUpdateLineSpacing,
                            valueRange = 1.1f..2.0f,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.editorBackground)
                                .padding(10.dp),
                        ) {
                            Text(
                                text = "val sample = \"TextForge — বাংলা 123\"",
                                fontFamily = resolvedPreviewFont,
                                fontSize = settings.fontSizeSp.sp,
                                color = palette.textPrimary,
                            )
                        }
                    }
                }

                // Editor Behavior & Performance
                item { SectionHeader("Editing, Sync & Performance") }
                item {
                    SettingsCard {
                        ToggleRow("Auto-Check Modified Files", "Detect changes made by other apps", settings.autoCheckModified) { v ->
                            onUpdateSettings { it.copy(autoCheckModified = v) }
                        }
                        ToggleRow("Auto-Reload Clean Files", "Silently reload when no local unsaved edits exist", settings.autoReloadIfClean) { v ->
                            onUpdateSettings { it.copy(autoReloadIfClean = v) }
                        }
                        ToggleRow("Syntax Highlighting", "Disable for maximum raw speed on older phones", settings.syntaxHighlightEnabled) { v ->
                            onUpdateSettings { it.copy(syntaxHighlightEnabled = v) }
                        }
                        ToggleRow("Word Wrap", "Wrap long lines to fit screen width", settings.wordWrap) { v ->
                            onUpdateSettings { it.copy(wordWrap = v) }
                        }
                        ToggleRow("Line Numbers", "Show ultra-compact clickable gutter", settings.showLineNumbers) { v ->
                            onUpdateSettings { it.copy(showLineNumbers = v) }
                        }
                        ToggleRow("Highlight Current Line", "Emphasize active cursor row", settings.highlightCurrentLine) { v ->
                            onUpdateSettings { it.copy(highlightCurrentLine = v) }
                        }
                        ToggleRow("Auto-Indent", "Preserve indentation on Enter", settings.autoIndent) { v ->
                            onUpdateSettings { it.copy(autoIndent = v) }
                        }
                        ToggleRow("Auto-Close Brackets", "Pair (), [], and {} automatically", settings.autoCloseBrackets) { v ->
                            onUpdateSettings { it.copy(autoCloseBrackets = v) }
                        }
                        ToggleRow("Show Invisible Markers", "Highlight tabs and trailing spaces", settings.showInvisibleSymbols) { v ->
                            onUpdateSettings { it.copy(showInvisibleSymbols = v) }
                        }
                        ToggleRow("Auto-Save Drafts", "Persist edits continuously", settings.autoSave) { v ->
                            onUpdateSettings { it.copy(autoSave = v) }
                        }
                        ToggleRow("Extended Shortcut Bar", "Show direct key bar above keyboard", settings.showExtendedToolbar) { v ->
                            onUpdateSettings { it.copy(showExtendedToolbar = v) }
                        }
                        ToggleRow("Status Bar", "Show line, encoding, EOL & counts", settings.showStatusBar) { v ->
                            onUpdateSettings { it.copy(showStatusBar = v) }
                        }
                        ToggleRow("Keep Screen On", "Prevent screen timeout while reading", settings.keepScreenOn) { v ->
                            onUpdateSettings { it.copy(keepScreenOn = v) }
                        }
                    }
                }

                // Indentation & Defaults
                item { SectionHeader("Indentation & New File Defaults") }
                item {
                    SettingsCard {
                        Text("Tab Width", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(2, 4, 8).forEach { size ->
                                FilterChip(
                                    selected = settings.tabSize == size,
                                    onClick = { onUpdateTabSize(size) },
                                    label = { Text("$size spaces") },
                                )
                            }
                        }
                        ToggleRow("Insert Spaces for Tab", "Use spaces instead of literal \\t", settings.useSpacesForTab) { v ->
                            onUpdateSettings { it.copy(useSpacesForTab = v) }
                        }
                        Text("Default Encoding", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(TextEncoding.UTF_8, TextEncoding.UTF_8_BOM, TextEncoding.UTF_16LE, TextEncoding.SHIFT_JIS, TextEncoding.WINDOWS_1252, TextEncoding.ISO_8859_1).forEach { enc ->
                                FilterChip(
                                    selected = settings.defaultEncoding == enc,
                                    onClick = { onUpdateSettings { it.copy(defaultEncoding = enc) } },
                                    label = { Text(enc.label, fontSize = 11.sp) },
                                )
                            }
                        }
                        Text("Default Line Ending", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LineEnding.entries.forEach { eol ->
                                FilterChip(
                                    selected = settings.defaultLineEnding == eol,
                                    onClick = { onUpdateSettings { it.copy(defaultLineEnding = eol) } },
                                    label = { Text(eol.label) },
                                )
                            }
                        }
                    }
                }

                // Extended Toolbar Customizer
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "EXTENDED TOOLBAR KEYS",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { onUpdateToolbarKeys(ToolbarKeyItem.defaultOrder) }) {
                            Text("Reset", fontSize = 12.sp)
                        }
                    }
                }
                item {
                    SettingsCard {
                        val activeKeys = settings.enabledToolbarKeys
                        val allItems = activeKeys + ToolbarKeyItem.entries.filterNot { it in activeKeys }
                        allItems.forEach { keyItem ->
                            val enabled = keyItem in activeKeys
                            val idx = activeKeys.indexOf(keyItem)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(50.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(palette.surfaceVariant)
                                        .padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(keyItem.label, fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = palette.textPrimary)
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(keyItem.description, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, modifier = Modifier.weight(1f))
                                if (enabled && idx > 0) {
                                    IconButton(onClick = {
                                        val mutable = activeKeys.toMutableList()
                                        val temp = mutable[idx - 1]
                                        mutable[idx - 1] = mutable[idx]
                                        mutable[idx] = temp
                                        onUpdateToolbarKeys(mutable)
                                    }) {
                                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move earlier", modifier = Modifier.size(16.dp))
                                    }
                                }
                                if (enabled && idx < activeKeys.lastIndex) {
                                    IconButton(onClick = {
                                        val mutable = activeKeys.toMutableList()
                                        val temp = mutable[idx + 1]
                                        mutable[idx + 1] = mutable[idx]
                                        mutable[idx] = temp
                                        onUpdateToolbarKeys(mutable)
                                    }) {
                                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move later", modifier = Modifier.size(16.dp))
                                    }
                                }
                                Switch(
                                    checked = enabled,
                                    onCheckedChange = { checked ->
                                        val next = if (checked) activeKeys + keyItem else activeKeys - keyItem
                                        if (next.isNotEmpty()) onUpdateToolbarKeys(next)
                                    },
                                )
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(32.dp)) }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    val palette = LocalEditorPalette.current
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = palette.primary,
        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
    )
}

@Composable
private fun SettingsCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val palette = LocalEditorPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surface)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = LocalEditorPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
