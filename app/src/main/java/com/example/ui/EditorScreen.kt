package com.example.ui

import android.app.Activity
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Difference
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SaveAs
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextSnippet
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WrapText
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.EditorTabState
import com.example.data.model.SyntaxLanguage
import com.example.ui.components.EditorCanvas
import com.example.ui.components.EditorStatusBar
import com.example.ui.components.ExtendedShortcutToolbar
import com.example.ui.components.MarkdownPreviewPane
import com.example.ui.components.SearchReplaceBar
import com.example.ui.sheets.BackupSnapshotsSheet
import com.example.ui.sheets.BookmarksSheet
import com.example.ui.sheets.ClipboardHistorySheet
import com.example.ui.sheets.ColorPickerSheet
import com.example.ui.sheets.DiffViewerScreen
import com.example.ui.sheets.EncodingSheet
import com.example.ui.sheets.FilesAndTemplatesSheet
import com.example.ui.sheets.GoToLineDialog
import com.example.ui.sheets.GrepResultsSheet
import com.example.ui.sheets.LanguageSheet
import com.example.ui.sheets.LineEndingSheet
import com.example.ui.sheets.MacrosSheet
import com.example.ui.sheets.RenameTabDialog
import com.example.ui.sheets.SettingsScreen
import com.example.ui.sheets.SnippetsSheet
import com.example.ui.sheets.StatsSheet
import com.example.ui.sheets.TabSwitcherSheet
import com.example.ui.sheets.TextTransformsSheet
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalEditorPalette
import com.example.ui.viewmodel.EditorViewModel
import kotlinx.coroutines.flow.collectLatest

private enum class ActiveSheet {
    NONE,
    FILES_TEMPLATES,
    TAB_SWITCHER,
    ENCODING,
    LINE_ENDING,
    LANGUAGE,
    GOTO_LINE,
    RENAME_TAB,
    STATS,
    BOOKMARKS,
    GREP,
    SNIPPETS,
    CLIPBOARD,
    COLOR_PICKER,
    MACROS,
    TRANSFORMS,
    BACKUPS,
    DIFF_SCREEN,
    SETTINGS_SCREEN,
}

@Composable
fun EditorScreen(viewModel: EditorViewModel) {
    val palette = LocalEditorPalette.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val workspace by viewModel.workspace.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val stats by viewModel.activeStats.collectAsStateWithLifecycle()
    val recentFiles by viewModel.recentFiles.collectAsStateWithLifecycle()
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val snippets by viewModel.snippets.collectAsStateWithLifecycle()
    val clipboardHistory by viewModel.clipboardHistory.collectAsStateWithLifecycle()
    val snapshots by viewModel.allSnapshots.collectAsStateWithLifecycle()
    val macros by viewModel.macros.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var activeSheet by remember { mutableStateOf(ActiveSheet.NONE) }
    var overflowExpanded by remember { mutableStateOf(false) }

    // Automatically check external file modifications whenever app resumes
    DisposableEffect(lifecycleOwner, settings.autoCheckModified) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && settings.autoCheckModified) {
                viewModel.checkActiveFileForExternalChange(silentIfUnchanged = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Keep screen on toggle
    DisposableEffect(settings.keepScreenOn, context) {
        val window = (context as? Activity)?.window
        if (settings.keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // SAF zero-permission launchers
    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) viewModel.openUri(uri)
    }

    val createDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri: Uri? ->
        if (uri != null) viewModel.saveActiveTabAs(uri)
    }

    LaunchedEffect(Unit) {
        viewModel.toastMessages.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.requestSaveAs.collectLatest { tab ->
            createDocLauncher.launch(tab.title)
        }
    }

    val activeTab = workspace.activeTab

    // Full-screen overlay routes (handle Back via BackHandler internally)
    if (activeSheet == ActiveSheet.SETTINGS_SCREEN) {
        SettingsScreen(
            settings = settings,
            onUpdateTheme = viewModel::updateTheme,
            onUpdateHighlighterScheme = viewModel::updateHighlighterScheme,
            onUpdateFont = viewModel::updateFont,
            onImportExternalFont = viewModel::importExternalFont,
            onRemoveExternalFont = viewModel::removeCustomFont,
            onUpdateFontSize = viewModel::updateFontSize,
            onUpdateLineSpacing = viewModel::updateLineSpacing,
            onUpdateTabSize = viewModel::updateTabSize,
            onUpdateSettings = viewModel::updateSettings,
            onUpdateToolbarKeys = viewModel::updateToolbarKeys,
            onClose = { activeSheet = ActiveSheet.NONE },
        )
        return
    }

    if (activeSheet == ActiveSheet.DIFF_SCREEN && activeTab != null) {
        DiffViewerScreen(
            tabs = workspace.tabs,
            activeTab = activeTab,
            onClose = { activeSheet = ActiveSheet.NONE },
        )
        return
    }

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { _ ->
        if (!workspace.isLoaded || activeTab == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = palette.primary)
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .navigationBarsPadding(),
        ) {
            // Top Action Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .background(palette.surface)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { activeSheet = ActiveSheet.FILES_TEMPLATES },
                    modifier = Modifier.testTag("open_files_hub_button"),
                ) {
                    Icon(
                        Icons.Rounded.FolderOpen,
                        contentDescription = "Files and templates",
                        tint = palette.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Text(
                    text = "TextForge",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp,
                    ),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(Modifier.weight(1f))

                IconButton(
                    onClick = viewModel::undo,
                    enabled = activeTab.canUndo,
                    modifier = Modifier.testTag("undo_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "Undo",
                        tint = if (activeTab.canUndo) palette.textPrimary else palette.textMuted.copy(alpha = 0.45f),
                        modifier = Modifier.size(21.dp),
                    )
                }
                IconButton(
                    onClick = viewModel::redo,
                    enabled = activeTab.canRedo,
                    modifier = Modifier.testTag("redo_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = "Redo",
                        tint = if (activeTab.canRedo) palette.textPrimary else palette.textMuted.copy(alpha = 0.45f),
                        modifier = Modifier.size(21.dp),
                    )
                }
                IconButton(
                    onClick = { viewModel.toggleSearchBar(showReplace = false) },
                    modifier = Modifier.testTag("search_toggle_button"),
                ) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = "Find and replace",
                        tint = if (searchState.isVisible) palette.primary else palette.textPrimary,
                        modifier = Modifier.size(21.dp),
                    )
                }
                if (activeTab.language == SyntaxLanguage.MARKDOWN || activeTab.isMarkdownPreview) {
                    IconButton(
                        onClick = viewModel::toggleMarkdownPreview,
                        modifier = Modifier.testTag("markdown_preview_button"),
                    ) {
                        Icon(
                            imageVector = if (activeTab.isMarkdownPreview) Icons.Rounded.Edit else Icons.Rounded.Visibility,
                            contentDescription = if (activeTab.isMarkdownPreview) "Edit Markdown" else "Preview Markdown",
                            tint = if (activeTab.isMarkdownPreview) palette.primary else palette.textPrimary,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
                IconButton(
                    onClick = viewModel::saveActiveTab,
                    modifier = Modifier.testTag("save_button"),
                ) {
                    Icon(
                        Icons.Rounded.Save,
                        contentDescription = "Save file",
                        tint = if (activeTab.isModified) palette.primary else palette.textPrimary,
                        modifier = Modifier.size(21.dp),
                    )
                }

                Box {
                    IconButton(
                        onClick = { overflowExpanded = true },
                        modifier = Modifier.testTag("more_menu_button"),
                    ) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "More tools", tint = palette.textPrimary)
                    }
                    EditorOverflowMenu(
                        expanded = overflowExpanded,
                        activeTab = activeTab,
                        wordWrap = settings.wordWrap,
                        onDismiss = { overflowExpanded = false },
                        onSaveAs = { createDocLauncher.launch(activeTab.title) },
                        onSaveAll = viewModel::saveAllOpenFiles,
                        onRename = { activeSheet = ActiveSheet.RENAME_TAB },
                        onToggleReadOnly = viewModel::toggleReadOnly,
                        onToggleWordWrap = { viewModel.updateSettings { it.copy(wordWrap = !it.wordWrap) } },
                        onToggleMarkdownPreview = viewModel::toggleMarkdownPreview,
                        onSnippets = { activeSheet = ActiveSheet.SNIPPETS },
                        onClipboard = { activeSheet = ActiveSheet.CLIPBOARD },
                        onColorPicker = { activeSheet = ActiveSheet.COLOR_PICKER },
                        onReloadFromDisk = viewModel::reloadActiveTabFromDisk,
                        onTransforms = { activeSheet = ActiveSheet.TRANSFORMS },
                        onMacros = { activeSheet = ActiveSheet.MACROS },
                        onDiff = { activeSheet = ActiveSheet.DIFF_SCREEN },
                        onBookmarks = { activeSheet = ActiveSheet.BOOKMARKS },
                        onGoToLine = { activeSheet = ActiveSheet.GOTO_LINE },
                        onBackups = { activeSheet = ActiveSheet.BACKUPS },
                        onStats = { activeSheet = ActiveSheet.STATS },
                        onShare = viewModel::shareActiveTab,
                        onPrint = { viewModel.printActiveTab(context) },
                        onSettings = { activeSheet = ActiveSheet.SETTINGS_SCREEN },
                    )
                }
            }

            if (workspace.isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = palette.primary)
            }

            // External File Modification Banner
            if (activeTab.externalChangeDetected) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.primaryContainer)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Modified by another app",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = viewModel::dismissExternalChange) {
                        Text("Keep", color = palette.onPrimaryContainer)
                    }
                    TextButton(onClick = viewModel::reloadActiveTabFromDisk) {
                        Text("Reload", fontWeight = FontWeight.Bold, color = palette.primary)
                    }
                }
            }

            // Tab Strip
            TabStripBar(
                tabs = workspace.tabs,
                activeTabId = activeTab.id,
                onSelect = viewModel::selectTab,
                onClose = viewModel::closeTab,
                onNewTab = { viewModel.newTab() },
                onOpenTabSwitcher = { activeSheet = ActiveSheet.TAB_SWITCHER },
            )

            // Search & Replace Bar
            SearchReplaceBar(
                state = searchState,
                history = searchHistory,
                onQueryChange = viewModel::updateSearchQuery,
                onReplacementChange = viewModel::updateReplacement,
                onToggleIgnoreCase = { viewModel.toggleSearchOption(ignoreCase = !searchState.ignoreCase) },
                onToggleRegex = { viewModel.toggleSearchOption(useRegex = !searchState.useRegex) },
                onToggleWholeWord = { viewModel.toggleSearchOption(wholeWord = !searchState.wholeWord) },
                onFindPrev = viewModel::findPrev,
                onFindNext = viewModel::findNext,
                onToggleReplaceRow = { viewModel.toggleSearchBar(showReplace = !searchState.showReplace) },
                onReplaceCurrent = viewModel::replaceCurrent,
                onReplaceAll = viewModel::replaceAllMatches,
                onOpenGrep = { activeSheet = ActiveSheet.GREP },
                onClose = viewModel::closeSearchBar,
            )

            // Adaptive Main Workspace (Split pane on wide tablets, full canvas on phones)
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val isWide = maxWidth >= 840.dp
                Row(modifier = Modifier.fillMaxSize()) {
                    if (isWide) {
                        TabletWorkspacePane(
                            tabs = workspace.tabs,
                            activeTabId = activeTab.id,
                            onSelectTab = viewModel::selectTab,
                            onSnippets = { activeSheet = ActiveSheet.SNIPPETS },
                            onClipboard = { activeSheet = ActiveSheet.CLIPBOARD },
                            onTransforms = { activeSheet = ActiveSheet.TRANSFORMS },
                            onMacros = { activeSheet = ActiveSheet.MACROS },
                            onDiff = { activeSheet = ActiveSheet.DIFF_SCREEN },
                            onBackups = { activeSheet = ActiveSheet.BACKUPS },
                            onSettings = { activeSheet = ActiveSheet.SETTINGS_SCREEN },
                        )
                        VerticalDivider(color = palette.divider)
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (activeTab.isMarkdownPreview) {
                            MarkdownPreviewPane(markdown = activeTab.value.text)
                        } else {
                            EditorCanvas(
                                tab = activeTab,
                                settings = settings,
                                searchMatches = if (searchState.isVisible) searchState.matches else emptyList(),
                                activeMatchIndex = searchState.activeMatchIndex,
                                onValueChange = viewModel::onEditorValueChange,
                                onToggleBookmarkLine = viewModel::toggleBookmarkLine,
                                onPrevPage = viewModel::goToPrevPage,
                                onNextPage = viewModel::goToNextPage,
                            )
                        }
                    }
                }
            }

            // Bottom Extended Keyboard Toolbar
            if (settings.showExtendedToolbar && !activeTab.isReadOnly && !activeTab.isMarkdownPreview) {
                ExtendedShortcutToolbar(
                    keys = settings.enabledToolbarKeys,
                    onKeyClick = viewModel::handleToolbarKey,
                )
            }

            // Status Bar
            if (settings.showStatusBar) {
                EditorStatusBar(
                    tab = activeTab,
                    stats = stats,
                    wordWrap = settings.wordWrap,
                    onTapPosition = { activeSheet = ActiveSheet.GOTO_LINE },
                    onTapEncoding = { activeSheet = ActiveSheet.ENCODING },
                    onTapLineEnding = { activeSheet = ActiveSheet.LINE_ENDING },
                    onTapLanguage = { activeSheet = ActiveSheet.LANGUAGE },
                    onTapStats = { activeSheet = ActiveSheet.STATS },
                )
            }
        }

        // ---- Modal Bottom Sheets & Dialogs ----
        when (activeSheet) {
            ActiveSheet.FILES_TEMPLATES -> FilesAndTemplatesSheet(
                templates = templates,
                recentFiles = recentFiles,
                currentTabTitle = activeTab.title,
                currentTabLanguage = activeTab.language,
                currentTabContent = activeTab.value.text,
                onOpenDeviceFile = { openDocLauncher.launch(arrayOf("text/*", "application/json", "application/xml", "*/*")) },
                onNewBlankTab = { viewModel.newTab() },
                onOpenRecent = { viewModel.openUri(Uri.parse(it.uriString)) },
                onTogglePinRecent = viewModel::toggleRecentPinned,
                onRemoveRecent = viewModel::removeRecentFile,
                onOpenTemplate = viewModel::newFromTemplateEntity,
                onCreateTemplate = viewModel::saveTemplate,
                onDeleteTemplate = viewModel::deleteTemplate,
                onDismiss = { activeSheet = ActiveSheet.NONE },
            )
            ActiveSheet.TAB_SWITCHER -> TabSwitcherSheet(
                tabs = workspace.tabs,
                activeTabId = activeTab.id,
                onSelect = viewModel::selectTab,
                onClose = viewModel::closeTab,
                onSaveAll = viewModel::saveAllOpenFiles,
                onCloseAll = viewModel::closeAllTabs,
                onDismiss = { activeSheet = ActiveSheet.NONE },
            )
            ActiveSheet.ENCODING -> EncodingSheet(
                current = activeTab.encoding,
                hasLinkedFile = activeTab.uriString != null,
                onReopen = viewModel::reopenActiveWithEncoding,
                onConvert = viewModel::convertActiveEncoding,
                onDismiss = { activeSheet = ActiveSheet.NONE },
            )
            ActiveSheet.LINE_ENDING -> LineEndingSheet(
                current = activeTab.lineEnding,
                onSelect = viewModel::setActiveLineEnding,
                onDismiss = { activeSheet = ActiveSheet.NONE },
            )
            ActiveSheet.LANGUAGE -> LanguageSheet(
                current = activeTab.language,
                onSelect = viewModel::setActiveLanguage,
                onDismiss = { activeSheet = ActiveSheet.NONE },
            )
            ActiveSheet.GOTO_LINE -> GoToLineDialog(
                maxLines = stats.lines,
                currentLine = stats.cursorLine,
                onJump = viewModel::jumpToLine,
                onDismiss = { activeSheet = ActiveSheet.NONE },
            )
            ActiveSheet.RENAME_TAB -> RenameTabDialog(
                currentTitle = activeTab.title,
                onRename = viewModel::renameActiveTab,
                onDismiss = { activeSheet = ActiveSheet.NONE },
            )
            ActiveSheet.STATS -> StatsSheet(
                tab = activeTab,
                stats = stats,
                onDismiss = { activeSheet = ActiveSheet.NONE },
            )
            ActiveSheet.BOOKMARKS -> BookmarksSheet(
                tab = activeTab,
                onJumpToLine = viewModel::jumpToLine,
                onToggleBookmarkLine = viewModel::toggleBookmarkLine,
                onToggleCurrentLine = viewModel::toggleBookmarkAtCursor,
                onDismiss = { activeSheet = ActiveSheet.NONE },
            )
            ActiveSheet.GREP -> GrepResultsSheet(
                query = searchState.query,
                results = searchState.grepResults,
                onJump = { offset -> viewModel.jumpToOffset(offset) },
                onDismiss = { activeSheet = ActiveSheet.NONE },
            )
            ActiveSheet.SNIPPETS -> SnippetsSheet(
                snippets = snippets,
                onInsert = viewModel::insertSnippet,
                onSave = { t, c, body -> viewModel.saveSnippet(t, c, body) },
                onDelete = viewModel::deleteSnippet,
                onDismiss = { activeSheet = ActiveSheet.NONE },
            )
            ActiveSheet.CLIPBOARD -> ClipboardHistorySheet(
                itemsList = clipboardHistory,
                onCaptureSystem = viewModel::captureSystemClipboardToHistory,
                onInsert = viewModel::insertAtCursor,
                onTogglePin = viewModel::toggleClipboardPin,
                onDelete = viewModel::deleteClipboardEntry,
                onClearUnpinned = viewModel::clearUnpinnedClipboard,
                onDismiss = { activeSheet = ActiveSheet.NONE },
            )
            ActiveSheet.COLOR_PICKER -> ColorPickerSheet(
                onInsertCode = { code -> viewModel.insertAtCursor(code) },
                onCopyCode = { code -> viewModel.copyTextToClipboard(code, "Copied $code") },
                onDismiss = { activeSheet = ActiveSheet.NONE },
            )
            ActiveSheet.MACROS -> MacrosSheet(
                macros = macros,
                onRun = viewModel::runMacro,
                onCreate = viewModel::saveMacro,
                onDelete = viewModel::deleteMacro,
                onDismiss = { activeSheet = ActiveSheet.NONE },
            )
            ActiveSheet.TRANSFORMS -> TextTransformsSheet(
                hasSelection = !activeTab.value.selection.collapsed,
                onApply = viewModel::applyTransform,
                onDismiss = { activeSheet = ActiveSheet.NONE },
            )
            ActiveSheet.BACKUPS -> BackupSnapshotsSheet(
                snapshots = snapshots,
                onCreateBackup = { viewModel.createManualSnapshot("Manual Backup") },
                onRestore = viewModel::restoreSnapshot,
                onDelete = viewModel::deleteSnapshot,
                onDismiss = { activeSheet = ActiveSheet.NONE },
            )
            ActiveSheet.NONE, ActiveSheet.DIFF_SCREEN, ActiveSheet.SETTINGS_SCREEN -> Unit
        }
    }
}

@Composable
private fun TabStripBar(
    tabs: List<EditorTabState>,
    activeTabId: String,
    onSelect: (String) -> Unit,
    onClose: (String) -> Unit,
    onNewTab: () -> Unit,
    onOpenTabSwitcher: () -> Unit,
) {
    val palette = LocalEditorPalette.current
    Column(modifier = Modifier.fillMaxWidth().background(palette.surface)) {
        HorizontalDivider(color = palette.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { tab ->
                    val isActive = tab.id == activeTabId
                    val accent = palette.primary
                    Row(
                        modifier = Modifier
                            .fillMaxHeight()
                            .background(if (isActive) palette.editorBackground else palette.surface)
                            .clickable { onSelect(tab.id) }
                            .drawBehind {
                                if (isActive) {
                                    drawLine(
                                        color = accent,
                                        start = Offset(0f, size.height - 2f),
                                        end = Offset(size.width, size.height - 2f),
                                        strokeWidth = 5f,
                                    )
                                }
                                drawLine(
                                    color = palette.divider,
                                    start = Offset(size.width, 6f),
                                    end = Offset(size.width, size.height - 6f),
                                    strokeWidth = 1f,
                                )
                            }
                            .padding(start = 12.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (tab.isReadOnly) {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = "Read-only",
                                tint = palette.textMuted,
                                modifier = Modifier.padding(end = 4.dp).size(12.dp),
                            )
                        }
                        Text(
                            text = tab.title,
                            fontFamily = JetBrainsMono,
                            fontSize = 12.sp,
                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isActive) palette.textPrimary else palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (tab.isModified) {
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(palette.modifiedDot),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onClose(tab.id) }
                                .padding(6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Close ${tab.title}",
                                tint = if (isActive) palette.textSecondary else palette.textMuted,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = onNewTab,
                modifier = Modifier.testTag("new_tab_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "New tab", tint = palette.primary, modifier = Modifier.size(20.dp))
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .padding(end = 8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.surfaceVariant)
                    .clickable(onClick = onOpenTabSwitcher)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("tab_switcher_button"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${tabs.size}",
                    fontFamily = JetBrainsMono,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                )
            }
        }
        HorizontalDivider(color = palette.divider)
    }
}

@Composable
private fun TabletWorkspacePane(
    tabs: List<EditorTabState>,
    activeTabId: String,
    onSelectTab: (String) -> Unit,
    onSnippets: () -> Unit,
    onClipboard: () -> Unit,
    onTransforms: () -> Unit,
    onMacros: () -> Unit,
    onDiff: () -> Unit,
    onBackups: () -> Unit,
    onSettings: () -> Unit,
) {
    val palette = LocalEditorPalette.current
    Column(
        modifier = Modifier
            .width(230.dp)
            .fillMaxHeight()
            .background(palette.surface)
            .padding(10.dp),
    ) {
        Text("WORKSPACE", style = MaterialTheme.typography.labelSmall, color = palette.primary, modifier = Modifier.padding(6.dp))
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(tabs, key = { it.id }) { tab ->
                val isActive = tab.id == activeTabId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isActive) palette.primaryContainer else palette.surface)
                        .clickable { onSelectTab(tab.id) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = tab.title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                        color = if (isActive) palette.onPrimaryContainer else palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (tab.isModified) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(palette.modifiedDot))
                    }
                }
            }
        }
        HorizontalDivider(color = palette.divider, modifier = Modifier.padding(vertical = 8.dp))
        Text("PRO TOOLS", style = MaterialTheme.typography.labelSmall, color = palette.primary, modifier = Modifier.padding(6.dp))
        PaneToolRow("Snippets", Icons.Rounded.TextSnippet, onSnippets)
        PaneToolRow("Clipboard", Icons.Rounded.ContentPaste, onClipboard)
        PaneToolRow("Transforms", Icons.Rounded.AutoFixHigh, onTransforms)
        PaneToolRow("Macros", Icons.Rounded.PlayCircleOutline, onMacros)
        PaneToolRow("Compare / Diff", Icons.Rounded.CompareArrows, onDiff)
        PaneToolRow("Backups", Icons.Rounded.Backup, onBackups)
        PaneToolRow("Settings", Icons.Rounded.Settings, onSettings)
    }
}

@Composable
private fun PaneToolRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    val palette = LocalEditorPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
    }
}

@Composable
private fun EditorOverflowMenu(
    expanded: Boolean,
    activeTab: EditorTabState,
    wordWrap: Boolean,
    onDismiss: () -> Unit,
    onSaveAs: () -> Unit,
    onSaveAll: () -> Unit,
    onRename: () -> Unit,
    onToggleReadOnly: () -> Unit,
    onToggleWordWrap: () -> Unit,
    onToggleMarkdownPreview: () -> Unit,
    onSnippets: () -> Unit,
    onClipboard: () -> Unit,
    onColorPicker: () -> Unit,
    onReloadFromDisk: () -> Unit,
    onTransforms: () -> Unit,
    onMacros: () -> Unit,
    onDiff: () -> Unit,
    onBookmarks: () -> Unit,
    onGoToLine: () -> Unit,
    onBackups: () -> Unit,
    onStats: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit,
    onSettings: () -> Unit,
) {
    val palette = LocalEditorPalette.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceElevated,
    ) {
        MenuEntry("Save As…", Icons.Rounded.SaveAs) { onDismiss(); onSaveAs() }
        MenuEntry("Save All Open", Icons.Rounded.Layers) { onDismiss(); onSaveAll() }
        if (activeTab.uriString != null) {
            MenuEntry("Reload from Disk", Icons.Rounded.Refresh) { onDismiss(); onReloadFromDisk() }
        }
        MenuEntry("Rename Document", Icons.Rounded.DriveFileRenameOutline) { onDismiss(); onRename() }
        HorizontalDivider(color = palette.divider)
        MenuEntry(
            if (activeTab.isReadOnly) "Enable Editing" else "Read-Only Viewer",
            if (activeTab.isReadOnly) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
        ) { onDismiss(); onToggleReadOnly() }
        MenuEntry(
            if (wordWrap) "Disable Word Wrap" else "Enable Word Wrap",
            Icons.Rounded.WrapText,
        ) { onDismiss(); onToggleWordWrap() }
        MenuEntry(
            if (activeTab.isMarkdownPreview) "Exit Markdown Preview" else "Markdown Preview",
            Icons.Rounded.Visibility,
        ) { onDismiss(); onToggleMarkdownPreview() }
        HorizontalDivider(color = palette.divider)
        MenuEntry("Color Picker", Icons.Rounded.Colorize) { onDismiss(); onColorPicker() }
        MenuEntry("Snippets / Fixed Phrases", Icons.Rounded.TextSnippet) { onDismiss(); onSnippets() }
        MenuEntry("Clipboard History", Icons.Rounded.ContentPaste) { onDismiss(); onClipboard() }
        MenuEntry("Text Transforms", Icons.Rounded.AutoFixHigh) { onDismiss(); onTransforms() }
        MenuEntry("Macros", Icons.Rounded.PlayCircleOutline) { onDismiss(); onMacros() }
        MenuEntry("Compare / Diff", Icons.Rounded.Difference) { onDismiss(); onDiff() }
        HorizontalDivider(color = palette.divider)
        MenuEntry("Bookmarks (${activeTab.bookmarks.size})", Icons.Rounded.Bookmark) { onDismiss(); onBookmarks() }
        MenuEntry("Go to Line…", Icons.Rounded.Code) { onDismiss(); onGoToLine() }
        MenuEntry("Backup Snapshots", Icons.Rounded.Backup) { onDismiss(); onBackups() }
        MenuEntry("Document Statistics", Icons.Rounded.Info) { onDismiss(); onStats() }
        HorizontalDivider(color = palette.divider)
        MenuEntry("Share Text", Icons.Rounded.Share) { onDismiss(); onShare() }
        MenuEntry("Print / Save PDF", Icons.Rounded.Print) { onDismiss(); onPrint() }
        MenuEntry("Settings", Icons.Rounded.Settings) { onDismiss(); onSettings() }
    }
}

@Composable
private fun MenuEntry(label: String, icon: ImageVector, onClick: () -> Unit) {
    val palette = LocalEditorPalette.current
    DropdownMenuItem(
        text = { Text(label, color = palette.textPrimary) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(19.dp)) },
        onClick = onClick,
    )
}
