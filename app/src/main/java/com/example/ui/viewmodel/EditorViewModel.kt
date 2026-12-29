package com.example.ui.viewmodel

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.LargeDocumentBuffer
import com.example.core.TextOperations
import com.example.data.local.BackupSnapshotEntity
import com.example.data.local.ClipboardEntryEntity
import com.example.data.local.FileEngine
import com.example.data.local.MacroEntity
import com.example.data.local.OpenTabEntity
import com.example.data.local.RecentFileEntity
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.SettingsRepository
import com.example.data.local.SnippetEntity
import com.example.data.local.TemplateEntity
import com.example.data.local.TextForgeDatabase
import com.example.data.model.DocumentStats
import com.example.data.model.EditorSettings
import com.example.data.model.EditorTabState
import com.example.data.model.GrepLineResult
import com.example.data.model.LineEnding
import com.example.data.model.MacroActionType
import com.example.data.model.SearchMatch
import com.example.data.model.SyntaxLanguage
import com.example.data.model.TextEncoding
import com.example.data.model.TextTransform
import com.example.data.model.ToolbarKeyItem
import com.example.data.model.UndoSnapshot
import com.example.ui.theme.EditorFontId
import com.example.ui.theme.EditorThemeId
import com.example.ui.theme.HighlighterSchemeId
import com.example.ui.theme.clearCustomFontCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class SearchUiState(
    val isVisible: Boolean = false,
    val showReplace: Boolean = false,
    val query: String = "",
    val replacement: String = "",
    val ignoreCase: Boolean = true,
    val useRegex: Boolean = false,
    val wholeWord: Boolean = false,
    val matches: List<SearchMatch> = emptyList(),
    val activeMatchIndex: Int = -1,
    val errorMessage: String? = null,
    val grepResults: List<GrepLineResult> = emptyList(),
)

data class EditorWorkspaceState(
    val tabs: List<EditorTabState> = emptyList(),
    val activeTabId: String = "",
    val isLoaded: Boolean = false,
    val isBusy: Boolean = false,
) {
    val activeTab: EditorTabState?
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.firstOrNull()
}

class EditorViewModel(application: Application) : AndroidViewModel(application) {

    private val db = TextForgeDatabase.getInstance(application)
    private val dao = db.editorDao()
    private val settingsRepo = SettingsRepository(application)
    val fileEngine = FileEngine(application)

    // Disk-safe in-memory paged buffers for files >= 50KB / 1000 lines (e.g. 10MB – 64MB+)
    private val largeBuffers = mutableMapOf<String, LargeDocumentBuffer>()

    val settings: StateFlow<EditorSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, EditorSettings())

    val recentFiles: StateFlow<List<RecentFileEntity>> = dao.observeRecentFiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val snippets: StateFlow<List<SnippetEntity>> = dao.observeSnippets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val templates: StateFlow<List<TemplateEntity>> = dao.observeTemplates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val clipboardHistory: StateFlow<List<ClipboardEntryEntity>> = dao.observeClipboardHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allSnapshots: StateFlow<List<BackupSnapshotEntity>> = dao.observeAllSnapshots()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val macros: StateFlow<List<MacroEntity>> = dao.observeMacros()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchHistory: StateFlow<List<SearchHistoryEntity>> = dao.observeSearchHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _workspace = MutableStateFlow(EditorWorkspaceState())
    val workspace: StateFlow<EditorWorkspaceState> = _workspace.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _activeStats = MutableStateFlow(
        DocumentStats(0, 0, 0, 1, 0, 0, 0, 1, 1, 0, 0)
    )
    val activeStats: StateFlow<DocumentStats> = _activeStats.asStateFlow()

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    private val _requestSaveAs = MutableSharedFlow<EditorTabState>(extraBufferCapacity = 4)
    val requestSaveAs: SharedFlow<EditorTabState> = _requestSaveAs.asSharedFlow()

    private var autoSaveJob: Job? = null
    private var searchJob: Job? = null
    private var statsJob: Job? = null
    private var backupJob: Job? = null
    private var monitorJob: Job? = null
    private var lastUndoPushTime: Long = 0L
    private val pendingBackupTabIds = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            seedDefaultsIfNeeded()
            restoreTabs()
            startExternalModificationMonitor()
        }
    }

    private fun startExternalModificationMonitor() {
        monitorJob?.cancel()
        monitorJob = viewModelScope.launch {
            while (isActive) {
                delay(5000L)
                if (settings.value.autoCheckModified) {
                    checkActiveFileForExternalChange(silentIfUnchanged = true)
                }
            }
        }
    }

    private suspend fun seedDefaultsIfNeeded() {
        if (dao.countSnippets() == 0) {
            dao.insertSnippets(
                listOf(
                    SnippetEntity(
                        title = "Timestamp Header",
                        category = "General",
                        content = "=== {{DATE}} {{TIME}} | {{FILENAME}} ===\n",
                    ),
                    SnippetEntity(
                        title = "TODO Note",
                        category = "General",
                        content = "// TODO ({{DATE}}): ",
                    ),
                    SnippetEntity(
                        title = "Kotlin Function",
                        category = "Code",
                        content = "fun functionName(param: String): Result<Unit> {\n    return runCatching {\n        \n    }\n}\n",
                    ),
                    SnippetEntity(
                        title = "JSON Config Object",
                        category = "Code",
                        content = "{\n  \"name\": \"{{FILENAME}}\",\n  \"updatedAt\": \"{{DATETIME}}\",\n  \"enabled\": true,\n  \"tags\": []\n}\n",
                    ),
                    SnippetEntity(
                        title = "Markdown Checklist",
                        category = "Markdown",
                        content = "## Tasks ({{DATE}})\n\n- [ ] First task\n- [ ] Second task\n- [ ] Review notes\n",
                    ),
                    SnippetEntity(
                        title = "Markdown Table",
                        category = "Markdown",
                        content = "| Column A | Column B | Column C |\n| --- | --- | --- |\n| Value 1 | Value 2 | Value 3 |\n",
                    ),
                    SnippetEntity(
                        title = "Python Main Guard",
                        category = "Code",
                        content = "def main() -> None:\n    print(\"Hello from {{FILENAME}}\")\n\n\nif __name__ == \"__main__\":\n    main()\n",
                    ),
                )
            )
        }
        if (dao.countMacros() == 0) {
            dao.insertMacros(
                listOf(
                    MacroEntity(
                        name = "Clean Trailing Spaces",
                        description = "Trim extra spaces and tabs at the end of every line",
                        actionType = MacroActionType.TRANSFORM.name,
                        findPattern = "",
                        replacePattern = "",
                        transformName = TextTransform.TRIM_TRAILING.name,
                    ),
                    MacroEntity(
                        name = "Collapse Blank Lines",
                        description = "Merge multiple consecutive empty lines into one",
                        actionType = MacroActionType.REPLACE_REGEX.name,
                        findPattern = "\\n{3,}",
                        replacePattern = "\n\n",
                    ),
                    MacroEntity(
                        name = "Tabs to 4 Spaces",
                        description = "Convert every tab character into four spaces",
                        actionType = MacroActionType.REPLACE_TEXT.name,
                        findPattern = "\t",
                        replacePattern = "    ",
                    ),
                    MacroEntity(
                        name = "Pretty-Print JSON",
                        description = "Format JSON document with 2-space indentation",
                        actionType = MacroActionType.TRANSFORM.name,
                        findPattern = "",
                        replacePattern = "",
                        transformName = TextTransform.JSON_FORMAT.name,
                    ),
                )
            )
        }
        if (dao.countTemplates() == 0) {
            dao.insertTemplates(
                listOf(
                    TemplateEntity(name = "note", ext = "txt", languageName = SyntaxLanguage.PLAIN_TEXT.name, description = "Blank plain text", content = ""),
                    TemplateEntity(
                        name = "readme", ext = "md", languageName = SyntaxLanguage.MARKDOWN.name, description = "Markdown document",
                        content = "# Title\n\nWrite your notes here.\n\n## Checklist\n- [ ] Item 1\n- [ ] Item 2\n",
                    ),
                    TemplateEntity(
                        name = "Main", ext = "kt", languageName = SyntaxLanguage.KOTLIN.name, description = "Kotlin script",
                        content = "fun main() {\n    println(\"Hello, TextForge!\")\n}\n",
                    ),
                    TemplateEntity(
                        name = "script", ext = "py", languageName = SyntaxLanguage.PYTHON.name, description = "Python script",
                        content = "def main():\n    print(\"Hello, TextForge!\")\n\nif __name__ == \"__main__\":\n    main()\n",
                    ),
                    TemplateEntity(
                        name = "index", ext = "html", languageName = SyntaxLanguage.HTML.name, description = "HTML5 boilerplate",
                        content = "<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n  <meta charset=\"UTF-8\">\n  <title>Page</title>\n</head>\n<body>\n  <h1>Hello World</h1>\n</body>\n</html>\n",
                    ),
                    TemplateEntity(
                        name = "config", ext = "json", languageName = SyntaxLanguage.JSON.name, description = "JSON config file",
                        content = "{\n  \"app\": \"TextForge\",\n  \"version\": 1,\n  \"features\": [\"tabs\", \"regex\", \"encodings\"]\n}\n",
                    ),
                    TemplateEntity(
                        name = "query", ext = "sql", languageName = SyntaxLanguage.SQL.name, description = "SQL query template",
                        content = "SELECT id, title, updated_at\nFROM notes\nWHERE archived = FALSE\nORDER BY updated_at DESC\nLIMIT 25;\n",
                    ),
                    TemplateEntity(
                        name = "deploy", ext = "sh", languageName = SyntaxLanguage.BASH.name, description = "Bash shell script",
                        content = "#!/usr/bin/env bash\nset -euo pipefail\n\necho \"Running task...\"\n",
                    ),
                )
            )
        }
    }

    private suspend fun restoreTabs() {
        val saved = dao.getAllTabsOnce()
        if (saved.isNotEmpty()) {
            val restoredTabs = saved.map { e ->
                val fullText = if (e.isLargeDraft) {
                    fileEngine.loadDraftFile(e.id) ?: e.content
                } else {
                    e.content
                }
                buildTabStateFromFullText(
                    id = e.id,
                    title = e.title,
                    uriString = e.uriString,
                    fullText = fullText,
                    originalSavedText = if (e.isLargeDraft) "" else e.originalSavedContent,
                    encoding = runCatching { TextEncoding.valueOf(e.encodingName) }.getOrDefault(TextEncoding.UTF_8),
                    lineEnding = runCatching { LineEnding.valueOf(e.lineEndingName) }.getOrDefault(LineEnding.LF),
                    language = runCatching { SyntaxLanguage.valueOf(e.languageName) }.getOrDefault(SyntaxLanguage.PLAIN_TEXT),
                    isModified = e.isModified,
                    isReadOnly = e.isReadOnly,
                    bookmarks = e.bookmarksCsv.split(",").mapNotNull { it.toIntOrNull() }.toSet(),
                    lastSavedAt = e.lastSavedAt,
                    lastKnownModifiedMs = e.lastKnownModifiedMs,
                    lastKnownSizeBytes = e.lastKnownSizeBytes,
                    initialSelection = TextRange(e.selectionStart, e.selectionEnd),
                )
            }
            _workspace.update {
                it.copy(
                    tabs = restoredTabs,
                    activeTabId = restoredTabs.first().id,
                    isLoaded = true,
                )
            }
            scheduleStatsRecompute(immediate = true)
        } else {
            val welcomeTab = createWelcomeTab()
            val sampleCodeTab = createSampleKotlinTab()
            _workspace.update {
                it.copy(
                    tabs = listOf(welcomeTab, sampleCodeTab),
                    activeTabId = welcomeTab.id,
                    isLoaded = true,
                )
            }
            scheduleStatsRecompute(immediate = true)
            persistTabsNow()
        }
    }

    private suspend fun buildTabStateFromFullText(
        id: String,
        title: String,
        uriString: String?,
        fullText: String,
        originalSavedText: String,
        encoding: TextEncoding,
        lineEnding: LineEnding,
        language: SyntaxLanguage,
        isModified: Boolean = false,
        isReadOnly: Boolean = false,
        bookmarks: Set<Int> = emptySet(),
        lastSavedAt: Long = System.currentTimeMillis(),
        lastKnownModifiedMs: Long = 0L,
        lastKnownSizeBytes: Long = -1L,
        initialSelection: TextRange = TextRange.Zero,
    ): EditorTabState = withContext(Dispatchers.Default) {
        val useLarge = LargeDocumentBuffer.shouldUseLargeMode(fullText)
        if (useLarge) {
            val buffer = LargeDocumentBuffer(fullText)
            largeBuffers[id] = buffer
            val page0 = buffer.getPage(0)
            val safeStart = initialSelection.start.coerceIn(0, page0.length)
            val safeEnd = initialSelection.end.coerceIn(safeStart, page0.length)
            EditorTabState(
                id = id,
                title = title,
                uriString = uriString,
                value = TextFieldValue(page0, TextRange(safeStart, safeEnd)),
                encoding = encoding,
                lineEnding = lineEnding,
                language = language,
                isModified = isModified,
                isReadOnly = isReadOnly,
                bookmarks = bookmarks,
                lastSavedAt = lastSavedAt,
                originalSavedText = "", // keep heap lean for 10MB+ files
                lastKnownModifiedMs = lastKnownModifiedMs,
                lastKnownSizeBytes = lastKnownSizeBytes,
                isLargeMode = true,
                pageIndex = 0,
                pageCount = buffer.pageCount,
                pageStartLine = 1,
                totalLines = buffer.totalLines,
                totalChars = buffer.totalChars,
            )
        } else {
            largeBuffers.remove(id)
            val safeStart = initialSelection.start.coerceIn(0, fullText.length)
            val safeEnd = initialSelection.end.coerceIn(safeStart, fullText.length)
            val lines = fullText.count { it == '\n' } + 1
            EditorTabState(
                id = id,
                title = title,
                uriString = uriString,
                value = TextFieldValue(fullText, TextRange(safeStart, safeEnd)),
                encoding = encoding,
                lineEnding = lineEnding,
                language = language,
                isModified = isModified,
                isReadOnly = isReadOnly,
                bookmarks = bookmarks,
                lastSavedAt = lastSavedAt,
                originalSavedText = originalSavedText,
                lastKnownModifiedMs = lastKnownModifiedMs,
                lastKnownSizeBytes = lastKnownSizeBytes,
                isLargeMode = false,
                pageIndex = 0,
                pageCount = 1,
                pageStartLine = 1,
                totalLines = lines,
                totalChars = fullText.length,
            )
        }
    }

    private fun createWelcomeTab(): EditorTabState {
        val text = """
# Welcome to TextForge

A fast, full-featured tabbed text & code editor built for power users.

## Quick Highlights
- **14 Curated Themes + 11 Highlighter Schemes** (Dracula, Monokai Pro, Gruvbox, Catppuccin, AMOLED & more)
- **External Custom Fonts**: Import any `.ttf` or `.otf` font from Settings
- **Color Picker**: Pick & insert `#HEX`, `0xAARRGGBB`, `rgb()`, `rgba()`, or `hsl()` directly from the `⋮` menu
- **Zero-Lag 10MB–64MB+ Engine**: Automatic fast paged mode + viewport-culled line numbers
- **Overwrite Save & Auto-Reload**: Direct overwrite to phone storage + detects changes from other apps
- **Regex Search & Replace** + Grep All matching lines
- **Character Encodings**: UTF-8, UTF-8 BOM, UTF-16, Shift_JIS, EUC-JP, Windows-1252, GBK, Big5
- **Snippets, Clipboard History, Macros, Diff Viewer & Live Markdown Preview**

> Tip: Tap the **Preview** icon above to see this Markdown rendered cleanly, or tap **+** to open a new file!

- [x] Unicode & বাংলা text editing ready — হ্যালো ওয়ার্ল্ড!
- [ ] Open a large file from your device storage
- [ ] Try importing your own `.ttf` font in Settings
        """.trimIndent()
        return EditorTabState(
            id = UUID.randomUUID().toString(),
            title = "welcome.md",
            value = TextFieldValue(text),
            encoding = TextEncoding.UTF_8,
            lineEnding = LineEnding.LF,
            language = SyntaxLanguage.MARKDOWN,
            originalSavedText = text,
            totalLines = text.count { it == '\n' } + 1,
            totalChars = text.length,
        )
    }

    private fun createSampleKotlinTab(): EditorTabState {
        val text = """
package com.example.playground

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

// Sample Kotlin snippet to explore syntax highlighting & editor tools
data class Note(
    val id: Long,
    val title: String,
    val accentHex: String = "#F5A524",
)

fun streamNotes(items: List<Note>): Flow<Note> = flow {
    for (note in items) {
        if (note.title.isNotBlank()) {
            emit(note)
        }
    }
}
        """.trimIndent()
        return EditorTabState(
            id = UUID.randomUUID().toString(),
            title = "Sample.kt",
            value = TextFieldValue(text),
            encoding = TextEncoding.UTF_8,
            lineEnding = LineEnding.LF,
            language = SyntaxLanguage.KOTLIN,
            bookmarks = setOf(7, 13),
            originalSavedText = text,
            totalLines = text.count { it == '\n' } + 1,
            totalChars = text.length,
        )
    }

    // ---- Large File Paging ----

    private fun commitActivePageToBuffer(tab: EditorTabState) {
        if (!tab.isLargeMode) return
        largeBuffers[tab.id]?.updatePage(tab.pageIndex, tab.value.text)
    }

    fun switchToPage(targetPageIndex: Int) {
        val tab = _workspace.value.activeTab ?: return
        if (!tab.isLargeMode) return
        val buffer = largeBuffers[tab.id] ?: return
        val clamped = targetPageIndex.coerceIn(0, buffer.pageCount - 1)
        if (clamped == tab.pageIndex) return

        commitActivePageToBuffer(tab)
        val nextText = buffer.getPage(clamped)
        val startLine = buffer.getPageStartLine(clamped)
        updateActiveTab {
            it.copy(
                pageIndex = clamped,
                pageCount = buffer.pageCount,
                pageStartLine = startLine,
                totalLines = buffer.totalLines,
                totalChars = buffer.totalChars,
                value = TextFieldValue(nextText, TextRange.Zero),
                undoStack = emptyList(),
                redoStack = emptyList(),
            )
        }
        recomputeSearch()
        scheduleStatsRecompute(immediate = true)
    }

    fun goToPrevPage() {
        val tab = _workspace.value.activeTab ?: return
        if (tab.pageIndex > 0) switchToPage(tab.pageIndex - 1)
    }

    fun goToNextPage() {
        val tab = _workspace.value.activeTab ?: return
        if (tab.pageIndex < tab.pageCount - 1) switchToPage(tab.pageIndex + 1)
    }

    fun getFullTextForTab(tab: EditorTabState): String {
        if (!tab.isLargeMode) return tab.value.text
        val buf = largeBuffers[tab.id] ?: return tab.value.text
        buf.updatePage(tab.pageIndex, tab.value.text)
        return buf.buildFullText()
    }

    // ---- Tab Management ----

    fun newTab(
        title: String? = null,
        content: String = "",
        language: SyntaxLanguage? = null,
    ) {
        viewModelScope.launch {
            val currentSettings = settings.value
            val existingCount = _workspace.value.tabs.size + 1
            val finalTitle = title ?: "untitled-$existingCount.txt"
            val resolvedLang = language ?: SyntaxLanguage.fromFileName(finalTitle)
            val tab = buildTabStateFromFullText(
                id = UUID.randomUUID().toString(),
                title = finalTitle,
                uriString = null,
                fullText = content,
                originalSavedText = content,
                encoding = currentSettings.defaultEncoding,
                lineEnding = currentSettings.defaultLineEnding,
                language = resolvedLang,
            )
            _workspace.update {
                it.copy(tabs = it.tabs + tab, activeTabId = tab.id)
            }
            recomputeSearch()
            scheduleStatsRecompute(immediate = true)
            schedulePersist()
        }
    }

    fun newFromTemplate(templateName: String, ext: String, language: SyntaxLanguage, content: String) {
        newTab(title = "$templateName.$ext", content = content, language = language)
        toast("Created $templateName.$ext")
    }

    fun newFromTemplateEntity(template: TemplateEntity) {
        val lang = runCatching { SyntaxLanguage.valueOf(template.languageName) }
            .getOrDefault(SyntaxLanguage.fromFileName("${template.name}.${template.ext}"))
        newFromTemplate(template.name, template.ext, lang, template.content)
    }

    fun saveTemplate(
        name: String,
        ext: String,
        language: SyntaxLanguage,
        description: String,
        content: String,
    ) {
        val cleanName = name.trim().substringBeforeLast('.').ifEmpty { "template" }
        val cleanExt = ext.trim().trimStart('.').ifEmpty { "txt" }
        viewModelScope.launch {
            dao.insertTemplate(
                TemplateEntity(
                    name = cleanName,
                    ext = cleanExt,
                    languageName = language.name,
                    description = description.trim().ifEmpty { "${language.displayName} template" },
                    content = content,
                )
            )
            toast("Saved template $cleanName.$cleanExt")
        }
    }

    fun deleteTemplate(id: Long) {
        viewModelScope.launch {
            dao.deleteTemplate(id)
            toast("Template deleted")
        }
    }

    fun selectTab(tabId: String) {
        if (_workspace.value.activeTabId == tabId) return
        _workspace.value.activeTab?.let { commitActivePageToBuffer(it) }
        _workspace.update { it.copy(activeTabId = tabId) }
        recomputeSearch()
        scheduleStatsRecompute(immediate = true)
        if (settings.value.autoCheckModified) {
            checkActiveFileForExternalChange(silentIfUnchanged = true)
        }
    }

    fun closeTab(tabId: String) {
        largeBuffers.remove(tabId)
        val tabs = _workspace.value.tabs
        if (tabs.size <= 1) {
            val replacement = EditorTabState(
                id = UUID.randomUUID().toString(),
                title = "untitled-1.txt",
                encoding = settings.value.defaultEncoding,
                lineEnding = settings.value.defaultLineEnding,
            )
            _workspace.update { it.copy(tabs = listOf(replacement), activeTabId = replacement.id) }
        } else {
            val idx = tabs.indexOfFirst { it.id == tabId }
            val updated = tabs.filterNot { it.id == tabId }
            val nextActive = if (_workspace.value.activeTabId == tabId) {
                updated[idx.coerceIn(0, updated.lastIndex)].id
            } else {
                _workspace.value.activeTabId
            }
            _workspace.update { it.copy(tabs = updated, activeTabId = nextActive) }
        }
        viewModelScope.launch {
            dao.deleteTabById(tabId)
            fileEngine.deleteDraftFile(tabId)
        }
        recomputeSearch()
        scheduleStatsRecompute(immediate = true)
        schedulePersist()
    }

    fun closeAllTabs() {
        val oldIds = _workspace.value.tabs.map { it.id }
        largeBuffers.clear()
        val fresh = EditorTabState(
            id = UUID.randomUUID().toString(),
            title = "untitled-1.txt",
            encoding = settings.value.defaultEncoding,
            lineEnding = settings.value.defaultLineEnding,
        )
        _workspace.update { it.copy(tabs = listOf(fresh), activeTabId = fresh.id) }
        recomputeSearch()
        scheduleStatsRecompute(immediate = true)
        viewModelScope.launch {
            oldIds.forEach { fileEngine.deleteDraftFile(it) }
            persistTabsNow()
        }
    }

    fun renameActiveTab(newName: String) {
        val clean = newName.trim().ifEmpty { return }
        val newLang = SyntaxLanguage.fromFileName(clean)
        updateActiveTab { tab ->
            tab.copy(
                title = clean,
                language = if (newLang != SyntaxLanguage.PLAIN_TEXT) newLang else tab.language,
            )
        }
        schedulePersist()
        toast("Renamed to $clean")
    }

    // ---- Editor Text Changes & Memory-Safe Undo/Redo ----

    fun onEditorValueChange(incoming: TextFieldValue) {
        val tab = _workspace.value.activeTab ?: return
        if (tab.isReadOnly && incoming.text != tab.value.text) {
            return
        }
        val currentSettings = settings.value
        val enhanced = if (incoming.text != tab.value.text && incoming.text.length < 50_000) {
            TextOperations.applySmartTypingEnhancements(
                oldValue = tab.value,
                newValue = incoming,
                autoIndent = currentSettings.autoIndent,
                autoCloseBrackets = currentSettings.autoCloseBrackets,
            )
        } else {
            incoming
        }
        applyValueChangeToTab(tab.id, enhanced, forceUndoSnapshot = false)
    }

    private fun applyValueChangeToTab(
        tabId: String,
        newValue: TextFieldValue,
        forceUndoSnapshot: Boolean,
    ) {
        var textChanged = false
        var wasLargeMode = false
        _workspace.update { state ->
            val updated = state.tabs.map { tab ->
                if (tab.id != tabId) return@map tab
                val changed = newValue.text != tab.value.text
                textChanged = changed
                wasLargeMode = tab.isLargeMode

                if (changed && tab.isLargeMode) {
                    largeBuffers[tab.id]?.updatePage(tab.pageIndex, newValue.text)
                }

                val now = System.currentTimeMillis()
                val shouldPushUndo = changed && (
                    forceUndoSnapshot ||
                        (now - lastUndoPushTime) > 1200L ||
                        kotlin.math.abs(newValue.text.length - tab.value.text.length) > 16
                    )
                val newUndo = if (shouldPushUndo) {
                    lastUndoPushTime = now
                    val maxSnapshots = when {
                        tab.value.text.length > 20_000 -> 12
                        tab.value.text.length > 10_000 -> 25
                        else -> 60
                    }
                    (tab.undoStack + UndoSnapshot(tab.value.text, tab.value.selection, now)).takeLast(maxSnapshots)
                } else {
                    tab.undoStack
                }

                tab.copy(
                    value = newValue,
                    isModified = if (changed) {
                        if (tab.isLargeMode) true else newValue.text != tab.originalSavedText
                    } else tab.isModified,
                    undoStack = newUndo,
                    redoStack = if (changed) emptyList() else tab.redoStack,
                )
            }
            state.copy(tabs = updated)
        }
        if (textChanged) {
            recomputeSearch()
            if (settings.value.autoSave) {
                schedulePersist()
            }
            if (!wasLargeMode) {
                scheduleBackupSnapshot(tabId)
            }
        }
        scheduleStatsRecompute(immediate = false)
    }

    fun undo() {
        val tab = _workspace.value.activeTab ?: return
        val prev = tab.undoStack.lastOrNull() ?: return
        if (tab.isLargeMode) largeBuffers[tab.id]?.updatePage(tab.pageIndex, prev.text)
        updateActiveTab {
            it.copy(
                value = TextFieldValue(prev.text, prev.selection),
                isModified = if (it.isLargeMode) true else prev.text != it.originalSavedText,
                undoStack = it.undoStack.dropLast(1),
                redoStack = (it.redoStack + UndoSnapshot(it.value.text, it.value.selection)).takeLast(60),
            )
        }
        recomputeSearch()
        scheduleStatsRecompute(immediate = false)
        schedulePersist()
    }

    fun redo() {
        val tab = _workspace.value.activeTab ?: return
        val next = tab.redoStack.lastOrNull() ?: return
        if (tab.isLargeMode) largeBuffers[tab.id]?.updatePage(tab.pageIndex, next.text)
        updateActiveTab {
            it.copy(
                value = TextFieldValue(next.text, next.selection),
                isModified = if (it.isLargeMode) true else next.text != it.originalSavedText,
                undoStack = (it.undoStack + UndoSnapshot(it.value.text, it.value.selection)).takeLast(60),
                redoStack = it.redoStack.dropLast(1),
            )
        }
        recomputeSearch()
        scheduleStatsRecompute(immediate = false)
        schedulePersist()
    }

    // ---- Extended Toolbar Actions ----

    fun handleToolbarKey(key: ToolbarKeyItem) {
        val tab = _workspace.value.activeTab ?: return
        val value = tab.value
        val s = settings.value
        when (key) {
            ToolbarKeyItem.LEFT -> updateSelectionOnly((value.selection.start - 1).coerceAtLeast(0))
            ToolbarKeyItem.RIGHT -> updateSelectionOnly((value.selection.end + 1).coerceAtMost(value.text.length))
            ToolbarKeyItem.UP -> updateSelectionOnlyValue(TextOperations.moveCursorUp(value))
            ToolbarKeyItem.DOWN -> updateSelectionOnlyValue(TextOperations.moveCursorDown(value))
            ToolbarKeyItem.HOME -> {
                val (start, _) = TextOperations.currentLineBounds(value.text, value.selection.start)
                updateSelectionOnly(start)
            }
            ToolbarKeyItem.END -> {
                val (_, end) = TextOperations.currentLineBounds(value.text, value.selection.start)
                updateSelectionOnly(end)
            }
            ToolbarKeyItem.UNDO -> undo()
            ToolbarKeyItem.REDO -> redo()
            ToolbarKeyItem.SELECT_ALL -> updateSelectionOnlyValue(
                value.copy(selection = TextRange(0, value.text.length))
            )
            ToolbarKeyItem.COPY_LINE -> copySelectionOrLine()
            ToolbarKeyItem.PASTE -> pasteFromSystemClipboard()
            ToolbarKeyItem.TAB -> if (!tab.isReadOnly) {
                val indent = if (s.useSpacesForTab) " ".repeat(s.tabSize) else "\t"
                applyValueChangeToTab(tab.id, TextOperations.insertText(value, indent), forceUndoSnapshot = true)
            }
            ToolbarKeyItem.OUTDENT -> if (!tab.isReadOnly) {
                applyValueChangeToTab(tab.id, TextOperations.outdentCurrentLine(value, s.tabSize), forceUndoSnapshot = true)
            }
            ToolbarKeyItem.BRACES -> if (!tab.isReadOnly) {
                applyValueChangeToTab(tab.id, TextOperations.insertPairOrWrap(value, "{", "}"), forceUndoSnapshot = true)
            }
            ToolbarKeyItem.PARENS -> if (!tab.isReadOnly) {
                applyValueChangeToTab(tab.id, TextOperations.insertPairOrWrap(value, "(", ")"), forceUndoSnapshot = true)
            }
            ToolbarKeyItem.BRACKETS -> if (!tab.isReadOnly) {
                applyValueChangeToTab(tab.id, TextOperations.insertPairOrWrap(value, "[", "]"), forceUndoSnapshot = true)
            }
            ToolbarKeyItem.ANGLES -> if (!tab.isReadOnly) {
                applyValueChangeToTab(tab.id, TextOperations.insertPairOrWrap(value, "<", ">"), forceUndoSnapshot = true)
            }
            ToolbarKeyItem.QUOTE_DOUBLE -> if (!tab.isReadOnly) {
                applyValueChangeToTab(tab.id, TextOperations.insertPairOrWrap(value, "\"", "\""), forceUndoSnapshot = true)
            }
            ToolbarKeyItem.QUOTE_SINGLE -> if (!tab.isReadOnly) {
                applyValueChangeToTab(tab.id, TextOperations.insertPairOrWrap(value, "'", "'"), forceUndoSnapshot = true)
            }
            ToolbarKeyItem.SEMICOLON -> insertLiteral(";")
            ToolbarKeyItem.COLON -> insertLiteral(":")
            ToolbarKeyItem.EQUALS -> insertLiteral("=")
            ToolbarKeyItem.SLASH -> insertLiteral("/")
            ToolbarKeyItem.BACKSLASH -> insertLiteral("\\")
            ToolbarKeyItem.UNDERSCORE -> insertLiteral("_")
            ToolbarKeyItem.COMMENT -> if (!tab.isReadOnly) {
                applyValueChangeToTab(tab.id, TextOperations.toggleLineComment(value, tab.language), forceUndoSnapshot = true)
            }
            ToolbarKeyItem.DUPLICATE -> if (!tab.isReadOnly) {
                applyValueChangeToTab(tab.id, TextOperations.duplicateCurrentLine(value), forceUndoSnapshot = true)
            }
            ToolbarKeyItem.DELETE_LINE -> if (!tab.isReadOnly) {
                applyValueChangeToTab(tab.id, TextOperations.deleteCurrentLine(value), forceUndoSnapshot = true)
            }
        }
    }

    private fun insertLiteral(str: String) {
        val tab = _workspace.value.activeTab ?: return
        if (tab.isReadOnly) return
        applyValueChangeToTab(tab.id, TextOperations.insertText(tab.value, str), forceUndoSnapshot = true)
    }

    private fun updateSelectionOnly(offset: Int) {
        updateActiveTab { it.copy(value = it.value.copy(selection = TextRange(offset))) }
        scheduleStatsRecompute(immediate = false)
    }

    private fun updateSelectionOnlyValue(newValue: TextFieldValue) {
        updateActiveTab { it.copy(value = newValue) }
        scheduleStatsRecompute(immediate = false)
    }

    fun copyTextToClipboard(text: String, toastMessage: String = "Copied to clipboard") {
        if (text.isEmpty()) return
        val clipboard = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("TextForge", text))
        saveClipboardEntry(text)
        toast(toastMessage)
    }

    fun copySelectionOrLine() {
        val tab = _workspace.value.activeTab ?: return
        val value = tab.value
        val textToCopy = if (!value.selection.collapsed) {
            value.text.substring(value.selection.min, value.selection.max)
        } else {
            val (start, end) = TextOperations.currentLineBounds(value.text, value.selection.start)
            value.text.substring(start, end)
        }
        copyTextToClipboard(
            textToCopy,
            if (!value.selection.collapsed) "Copied selection" else "Copied line",
        )
    }

    fun pasteFromSystemClipboard() {
        val tab = _workspace.value.activeTab ?: return
        if (tab.isReadOnly) {
            toast("Tab is Read-Only")
            return
        }
        val clipboard = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = clipboard.primaryClip?.getItemAt(0)?.coerceToText(getApplication())?.toString()
        if (!clip.isNullOrEmpty()) {
            applyValueChangeToTab(tab.id, TextOperations.insertText(tab.value, clip), forceUndoSnapshot = true)
            saveClipboardEntry(clip)
        } else {
            toast("Clipboard is empty")
        }
    }

    fun captureSystemClipboardToHistory() {
        val clipboard = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = clipboard.primaryClip?.getItemAt(0)?.coerceToText(getApplication())?.toString()
        if (!clip.isNullOrEmpty()) {
            saveClipboardEntry(clip)
            toast("Saved clipboard item")
        } else {
            toast("System clipboard is empty")
        }
    }

    private fun saveClipboardEntry(content: String) {
        if (content.isBlank()) return
        viewModelScope.launch {
            dao.deleteDuplicateUnpinnedClipboard(content)
            dao.insertClipboardEntry(ClipboardEntryEntity(content = content.take(8000)))
        }
    }

    fun insertAtCursor(text: String) {
        val tab = _workspace.value.activeTab ?: return
        if (tab.isReadOnly) {
            toast("Disable Read-Only mode to insert")
            return
        }
        applyValueChangeToTab(tab.id, TextOperations.insertText(tab.value, text), forceUndoSnapshot = true)
    }

    // ---- File Open / Overwrite Save / External Modification Check ----

    fun openUri(uri: Uri, forcedEncoding: TextEncoding? = null, forceReload: Boolean = false) {
        viewModelScope.launch {
            _workspace.update { it.copy(isBusy = true) }
            val result = fileEngine.readUri(uri, forcedEncoding)
            result.onSuccess { doc ->
                val existing = _workspace.value.tabs.firstOrNull { it.uriString == doc.uriString }
                if (existing != null && forcedEncoding == null && !forceReload) {
                    _workspace.update { it.copy(activeTabId = existing.id, isBusy = false) }
                    toast("Switched to ${doc.title}")
                    checkActiveFileForExternalChange(silentIfUnchanged = true)
                } else {
                    val tabId = existing?.id ?: UUID.randomUUID().toString()
                    val newTab = buildTabStateFromFullText(
                        id = tabId,
                        title = doc.title,
                        uriString = doc.uriString,
                        fullText = doc.text,
                        originalSavedText = doc.text,
                        encoding = doc.encoding,
                        lineEnding = doc.lineEnding,
                        language = doc.language,
                        isModified = false,
                        lastKnownModifiedMs = doc.lastModifiedMs,
                        lastKnownSizeBytes = doc.byteSize,
                    )
                    _workspace.update { state ->
                        val list = if (existing != null) {
                            state.tabs.map { if (it.id == existing.id) newTab else it }
                        } else {
                            state.tabs + newTab
                        }
                        state.copy(tabs = list, activeTabId = newTab.id, isBusy = false)
                    }
                    val modeTag = if (newTab.isLargeMode) " · Fast Mode" else ""
                    val msg = if (forceReload) {
                        "Reloaded ${doc.title}"
                    } else {
                        "Opened ${doc.title} (${TextOperations.formatBytes(doc.byteSize)}, ${doc.encoding.label}$modeTag)"
                    }
                    toast(msg)
                }
                dao.upsertRecentFile(
                    RecentFileEntity(
                        uriString = doc.uriString,
                        title = doc.title,
                        languageName = doc.language.name,
                        encodingName = doc.encoding.name,
                        sizeBytes = doc.byteSize,
                        lastOpenedAt = System.currentTimeMillis(),
                    )
                )
                recomputeSearch()
                scheduleStatsRecompute(immediate = true)
                persistTabsNow()
            }.onFailure { err ->
                _workspace.update { it.copy(isBusy = false) }
                toast("Open failed: ${err.message ?: "unknown error"}")
            }
        }
    }

    fun checkActiveFileForExternalChange(silentIfUnchanged: Boolean = true) {
        val tab = _workspace.value.activeTab ?: return
        val uriStr = tab.uriString ?: return
        if (tab.lastKnownModifiedMs <= 0L && tab.lastKnownSizeBytes < 0L) return

        viewModelScope.launch(Dispatchers.IO) {
            val meta = fileEngine.queryFileMetadata(Uri.parse(uriStr))
            val timeChanged = meta.lastModifiedMs > 0L && tab.lastKnownModifiedMs > 0L && meta.lastModifiedMs != tab.lastKnownModifiedMs
            val sizeChanged = meta.sizeBytes >= 0L && tab.lastKnownSizeBytes >= 0L && meta.sizeBytes != tab.lastKnownSizeBytes
            if (timeChanged || sizeChanged) {
                withContext(Dispatchers.Main) {
                    val liveTab = _workspace.value.tabs.firstOrNull { it.id == tab.id } ?: return@withContext
                    if (!liveTab.isModified && settings.value.autoReloadIfClean) {
                        openUri(Uri.parse(uriStr), forcedEncoding = liveTab.encoding, forceReload = true)
                    } else if (!liveTab.externalChangeDetected) {
                        _workspace.update { state ->
                            state.copy(
                                tabs = state.tabs.map { t ->
                                    if (t.id == tab.id) t.copy(externalChangeDetected = true) else t
                                }
                            )
                        }
                        toast("${liveTab.title} was modified by another app")
                    }
                }
            } else if (!silentIfUnchanged) {
                toast("File is up to date")
            }
        }
    }

    fun reloadActiveTabFromDisk() {
        val tab = _workspace.value.activeTab ?: return
        val uriStr = tab.uriString ?: return
        openUri(Uri.parse(uriStr), forcedEncoding = tab.encoding, forceReload = true)
    }

    fun dismissExternalChange() {
        val tab = _workspace.value.activeTab ?: return
        val uriStr = tab.uriString ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val meta = fileEngine.queryFileMetadata(Uri.parse(uriStr))
            withContext(Dispatchers.Main) {
                updateActiveTab {
                    it.copy(
                        externalChangeDetected = false,
                        lastKnownModifiedMs = if (meta.lastModifiedMs > 0L) meta.lastModifiedMs else it.lastKnownModifiedMs,
                        lastKnownSizeBytes = if (meta.sizeBytes >= 0L) meta.sizeBytes else it.lastKnownSizeBytes,
                    )
                }
            }
        }
    }

    fun reopenActiveWithEncoding(encoding: TextEncoding) {
        val tab = _workspace.value.activeTab ?: return
        val uriStr = tab.uriString
        if (uriStr != null) {
            openUri(Uri.parse(uriStr), forcedEncoding = encoding, forceReload = true)
        } else {
            updateActiveTab { it.copy(encoding = encoding) }
            toast("Set encoding to ${encoding.label}")
            schedulePersist()
        }
    }

    fun convertActiveEncoding(encoding: TextEncoding) {
        updateActiveTab { it.copy(encoding = encoding, isModified = true) }
        toast("Encoding set to ${encoding.label} (will apply on save)")
        schedulePersist()
    }

    fun setActiveLineEnding(ending: LineEnding) {
        updateActiveTab { it.copy(lineEnding = ending, isModified = true) }
        toast("Line ending set to ${ending.label}")
        schedulePersist()
    }

    fun setActiveLanguage(language: SyntaxLanguage) {
        updateActiveTab { it.copy(language = language) }
        schedulePersist()
    }

    fun toggleReadOnly() {
        updateActiveTab { it.copy(isReadOnly = !it.isReadOnly) }
        val ro = _workspace.value.activeTab?.isReadOnly == true
        toast(if (ro) "Read-Only viewer enabled" else "Editing enabled")
        schedulePersist()
    }

    fun toggleMarkdownPreview() {
        updateActiveTab { it.copy(isMarkdownPreview = !it.isMarkdownPreview) }
    }

    fun saveActiveTab() {
        val tab = _workspace.value.activeTab ?: return
        val uriStr = tab.uriString
        if (uriStr == null) {
            _requestSaveAs.tryEmit(tab)
            return
        }
        saveTabToUri(tab, Uri.parse(uriStr))
    }

    fun saveActiveTabAs(uri: Uri) {
        val tab = _workspace.value.activeTab ?: return
        saveTabToUri(tab, uri)
    }

    private fun saveTabToUri(tab: EditorTabState, uri: Uri) {
        viewModelScope.launch {
            _workspace.update { it.copy(isBusy = true) }
            val fullContent = withContext(Dispatchers.Default) { getFullTextForTab(tab) }
            val res = fileEngine.writeUri(uri, fullContent, tab.encoding, tab.lineEnding)
            res.onSuccess { savedMeta ->
                val displayName = savedMeta.displayName ?: tab.title
                val lang = SyntaxLanguage.fromFileName(displayName).let {
                    if (it == SyntaxLanguage.PLAIN_TEXT) tab.language else it
                }
                _workspace.update { state ->
                    state.copy(
                        isBusy = false,
                        tabs = state.tabs.map { t ->
                            if (t.id == tab.id) {
                                t.copy(
                                    title = displayName,
                                    uriString = uri.toString(),
                                    language = lang,
                                    isModified = false,
                                    externalChangeDetected = false,
                                    lastSavedAt = System.currentTimeMillis(),
                                    lastKnownModifiedMs = savedMeta.lastModifiedMs,
                                    lastKnownSizeBytes = savedMeta.sizeBytes,
                                    originalSavedText = if (t.isLargeMode) "" else fullContent,
                                )
                            } else t
                        }
                    )
                }
                dao.upsertRecentFile(
                    RecentFileEntity(
                        uriString = uri.toString(),
                        title = displayName,
                        languageName = lang.name,
                        encodingName = tab.encoding.name,
                        sizeBytes = savedMeta.sizeBytes,
                        lastOpenedAt = System.currentTimeMillis(),
                    )
                )
                if (!tab.isLargeMode && fullContent.length <= 300_000) {
                    createManualSnapshot("Saved")
                }
                persistTabsNow()
                toast("Saved $displayName (${TextOperations.formatBytes(savedMeta.sizeBytes)})")
            }.onFailure { err ->
                _workspace.update { it.copy(isBusy = false) }
                toast("Save failed: ${err.message ?: "permission denied — try Save As"}")
            }
        }
    }

    fun saveAllOpenFiles() {
        viewModelScope.launch {
            var savedCount = 0
            for (tab in _workspace.value.tabs) {
                val uriStr = tab.uriString ?: continue
                if (tab.isModified) {
                    val fullContent = withContext(Dispatchers.Default) { getFullTextForTab(tab) }
                    val res = fileEngine.writeUri(Uri.parse(uriStr), fullContent, tab.encoding, tab.lineEnding)
                    res.onSuccess { meta ->
                        savedCount++
                        _workspace.update { state ->
                            state.copy(
                                tabs = state.tabs.map { t ->
                                    if (t.id == tab.id) {
                                        t.copy(
                                            isModified = false,
                                            externalChangeDetected = false,
                                            originalSavedText = if (t.isLargeMode) "" else fullContent,
                                            lastSavedAt = System.currentTimeMillis(),
                                            lastKnownModifiedMs = meta.lastModifiedMs,
                                            lastKnownSizeBytes = meta.sizeBytes,
                                        )
                                    } else t
                                }
                            )
                        }
                    }
                }
            }
            persistTabsNow()
            toast(if (savedCount > 0) "Saved $savedCount file(s)" else "All drafts saved locally")
        }
    }

    // ---- Bookmarks & Navigation ----

    fun toggleBookmarkAtCursor() {
        val tab = _workspace.value.activeTab ?: return
        val (localLine, _) = TextOperations.lineAndColumnForOffset(tab.value.text, tab.value.selection.start)
        val globalLine = if (tab.isLargeMode) tab.pageStartLine + localLine - 1 else localLine
        toggleBookmarkLine(globalLine)
    }

    fun toggleBookmarkLine(line: Int) {
        updateActiveTab { tab ->
            val next = if (line in tab.bookmarks) tab.bookmarks - line else tab.bookmarks + line
            tab.copy(bookmarks = next)
        }
        schedulePersist()
    }

    fun jumpToLine(lineNumber: Int) {
        val tab = _workspace.value.activeTab ?: return
        if (tab.isLargeMode) {
            val buffer = largeBuffers[tab.id] ?: return
            commitActivePageToBuffer(tab)
            val (targetPage, localLine) = buffer.locateLine(lineNumber)
            val pageText = buffer.getPage(targetPage)
            val offset = TextOperations.offsetForLine(pageText, localLine)
            updateActiveTab {
                it.copy(
                    pageIndex = targetPage,
                    pageStartLine = buffer.getPageStartLine(targetPage),
                    value = TextFieldValue(pageText, TextRange(offset)),
                )
            }
            scheduleStatsRecompute(immediate = true)
        } else {
            val offset = TextOperations.offsetForLine(tab.value.text, lineNumber)
            updateSelectionOnly(offset)
        }
    }

    fun jumpToOffset(offset: Int, length: Int = 0) {
        val tab = _workspace.value.activeTab ?: return
        val safeStart = offset.coerceIn(0, tab.value.text.length)
        val safeEnd = (safeStart + length).coerceIn(safeStart, tab.value.text.length)
        updateSelectionOnlyValue(tab.value.copy(selection = TextRange(safeStart, safeEnd)))
    }

    // ---- Background Debounced Search & Replace ----

    fun toggleSearchBar(showReplace: Boolean = false) {
        _searchState.update { state ->
            val visible = if (showReplace && state.isVisible && !state.showReplace) true else !state.isVisible
            val initialQuery = if (visible && state.query.isEmpty()) {
                val tab = _workspace.value.activeTab
                if (tab != null && !tab.value.selection.collapsed && tab.value.selection.length <= 60) {
                    tab.value.text.substring(tab.value.selection.min, tab.value.selection.max)
                } else state.query
            } else state.query
            state.copy(isVisible = visible, showReplace = if (visible) showReplace else false, query = initialQuery)
        }
        recomputeSearch()
    }

    fun closeSearchBar() {
        searchJob?.cancel()
        _searchState.update { it.copy(isVisible = false, matches = emptyList(), activeMatchIndex = -1, errorMessage = null) }
    }

    fun updateSearchQuery(query: String) {
        _searchState.update { it.copy(query = query) }
        recomputeSearch(jumpToFirst = true)
    }

    fun updateReplacement(replacement: String) {
        _searchState.update { it.copy(replacement = replacement) }
    }

    fun toggleSearchOption(ignoreCase: Boolean? = null, useRegex: Boolean? = null, wholeWord: Boolean? = null) {
        _searchState.update {
            it.copy(
                ignoreCase = ignoreCase ?: it.ignoreCase,
                useRegex = useRegex ?: it.useRegex,
                wholeWord = wholeWord ?: it.wholeWord,
            )
        }
        recomputeSearch(jumpToFirst = true)
    }

    fun recordSearchQuery() {
        val q = _searchState.value.query.trim()
        if (q.isEmpty()) return
        viewModelScope.launch { dao.upsertSearchHistory(SearchHistoryEntity(q)) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { dao.clearSearchHistory() }
    }

    private fun recomputeSearch(jumpToFirst: Boolean = false) {
        searchJob?.cancel()
        val s = _searchState.value
        val tab = _workspace.value.activeTab
        if (tab == null || s.query.isEmpty() || !s.isVisible) {
            _searchState.update { it.copy(matches = emptyList(), activeMatchIndex = -1, errorMessage = null, grepResults = emptyList()) }
            return
        }
        val textSnapshot = tab.value.text
        searchJob = viewModelScope.launch(Dispatchers.Default) {
            delay(120L)
            val (matches, err) = TextOperations.findMatches(textSnapshot, s.query, s.ignoreCase, s.useRegex, s.wholeWord)
            val grep = if (err == null && textSnapshot.length <= 200_000) {
                TextOperations.grepLines(textSnapshot, s.query, s.ignoreCase, s.useRegex, s.wholeWord)
            } else emptyList()
            withContext(Dispatchers.Main) {
                val currentTab = _workspace.value.activeTab
                if (currentTab?.id != tab.id) return@withContext
                val nextIdx = when {
                    matches.isEmpty() -> -1
                    jumpToFirst -> 0
                    s.activeMatchIndex in matches.indices -> s.activeMatchIndex
                    else -> 0
                }
                _searchState.update { it.copy(matches = matches, activeMatchIndex = nextIdx, errorMessage = err, grepResults = grep) }
                if (jumpToFirst && nextIdx >= 0) {
                    val m = matches[nextIdx]
                    jumpToOffset(m.start, m.end - m.start)
                }
            }
        }
    }

    fun findNext() {
        val s = _searchState.value
        val tab = _workspace.value.activeTab ?: return
        if (s.matches.isEmpty()) {
            // In large file mode, search forward across remaining pages!
            if (tab.isLargeMode && s.query.isNotEmpty()) {
                val buffer = largeBuffers[tab.id] ?: return
                commitActivePageToBuffer(tab)
                viewModelScope.launch(Dispatchers.Default) {
                    val found = buffer.findFirstMatchPage(
                        s.query, s.ignoreCase, s.useRegex, s.wholeWord,
                        startFromPage = (tab.pageIndex + 1) % buffer.pageCount,
                    )
                    withContext(Dispatchers.Main) {
                        if (found != null) {
                            switchToPage(found.first)
                            jumpToOffset(found.second, s.query.length)
                        } else toast("No more matches in file")
                    }
                }
            }
            return
        }
        val next = (s.activeMatchIndex + 1) % s.matches.size
        _searchState.update { it.copy(activeMatchIndex = next) }
        val m = s.matches[next]
        jumpToOffset(m.start, m.end - m.start)
        recordSearchQuery()
    }

    fun findPrev() {
        val s = _searchState.value
        if (s.matches.isEmpty()) return
        val prev = if (s.activeMatchIndex <= 0) s.matches.lastIndex else s.activeMatchIndex - 1
        _searchState.update { it.copy(activeMatchIndex = prev) }
        val m = s.matches[prev]
        jumpToOffset(m.start, m.end - m.start)
        recordSearchQuery()
    }

    fun replaceCurrent() {
        val tab = _workspace.value.activeTab ?: return
        if (tab.isReadOnly) {
            toast("Tab is Read-Only")
            return
        }
        val s = _searchState.value
        val match = s.matches.getOrNull(s.activeMatchIndex) ?: return
        val text = tab.value.text
        val safeStart = match.start.coerceIn(0, text.length)
        val safeEnd = match.end.coerceIn(safeStart, text.length)
        val updatedText = text.substring(0, safeStart) + s.replacement + text.substring(safeEnd)
        val cursor = (safeStart + s.replacement.length).coerceIn(0, updatedText.length)
        applyValueChangeToTab(tab.id, TextFieldValue(updatedText, TextRange(cursor)), forceUndoSnapshot = true)
        recordSearchQuery()
    }

    fun replaceAllMatches() {
        val tab = _workspace.value.activeTab ?: return
        if (tab.isReadOnly) {
            toast("Tab is Read-Only")
            return
        }
        val s = _searchState.value
        if (tab.isLargeMode) {
            val buffer = largeBuffers[tab.id] ?: return
            commitActivePageToBuffer(tab)
            viewModelScope.launch(Dispatchers.Default) {
                val (count, err) = buffer.replaceAllAcrossPages(
                    s.query, s.replacement, s.ignoreCase, s.useRegex, s.wholeWord,
                )
                withContext(Dispatchers.Main) {
                    if (err != null) {
                        toast("Regex error: $err")
                    } else {
                        val pageText = buffer.getPage(tab.pageIndex)
                        updateActiveTab {
                            it.copy(
                                value = TextFieldValue(pageText, TextRange.Zero),
                                isModified = it.isModified || count > 0,
                                totalLines = buffer.totalLines,
                                totalChars = buffer.totalChars,
                            )
                        }
                        if (count > 0) recordSearchQuery()
                        schedulePersist()
                        recomputeSearch()
                        toast("Replaced $count occurrence(s) across all pages")
                    }
                }
            }
            return
        }
        val (updated, count, err) = TextOperations.replaceAll(
            text = tab.value.text,
            query = s.query,
            replacement = s.replacement,
            ignoreCase = s.ignoreCase,
            useRegex = s.useRegex,
            wholeWord = s.wholeWord,
        )
        if (err != null) {
            toast("Regex error: $err")
            return
        }
        if (count > 0) {
            applyValueChangeToTab(tab.id, TextFieldValue(updated, TextRange(0)), forceUndoSnapshot = true)
            recordSearchQuery()
        }
        toast("Replaced $count occurrence(s)")
    }

    // ---- Transforms & Macros ----

    fun applyTransform(transform: TextTransform) {
        val tab = _workspace.value.activeTab ?: return
        if (tab.isReadOnly) {
            toast("Tab is Read-Only")
            return
        }
        viewModelScope.launch(Dispatchers.Default) {
            val updated = TextOperations.applyTransform(tab.value, transform)
            withContext(Dispatchers.Main) {
                applyValueChangeToTab(tab.id, updated, forceUndoSnapshot = true)
                toast("Applied ${transform.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }}")
            }
        }
    }

    fun runMacro(macro: MacroEntity) {
        val tab = _workspace.value.activeTab ?: return
        if (tab.isReadOnly) {
            toast("Tab is Read-Only")
            return
        }
        val type = runCatching { MacroActionType.valueOf(macro.actionType) }.getOrDefault(MacroActionType.REPLACE_TEXT)
        when (type) {
            MacroActionType.TRANSFORM -> {
                val tx = runCatching { TextTransform.valueOf(macro.transformName) }.getOrNull() ?: return
                applyTransform(tx)
            }
            MacroActionType.REPLACE_TEXT, MacroActionType.REPLACE_REGEX -> {
                val (result, count, err) = TextOperations.replaceAll(
                    text = tab.value.text,
                    query = macro.findPattern,
                    replacement = macro.replacePattern,
                    ignoreCase = macro.ignoreCase,
                    useRegex = type == MacroActionType.REPLACE_REGEX,
                    wholeWord = false,
                )
                if (err != null) {
                    toast("Macro error: $err")
                } else {
                    if (count > 0) {
                        applyValueChangeToTab(tab.id, TextFieldValue(result, TextRange(0)), forceUndoSnapshot = true)
                    }
                    toast("Macro '${macro.name}': $count change(s)")
                }
            }
        }
    }

    fun saveMacro(
        name: String,
        description: String,
        actionType: MacroActionType,
        findPattern: String,
        replacePattern: String,
        ignoreCase: Boolean,
        transform: TextTransform?,
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            dao.insertMacro(
                MacroEntity(
                    name = name.trim(),
                    description = description.trim(),
                    actionType = actionType.name,
                    findPattern = findPattern,
                    replacePattern = replacePattern,
                    ignoreCase = ignoreCase,
                    transformName = transform?.name.orEmpty(),
                )
            )
            toast("Saved macro '$name'")
        }
    }

    fun deleteMacro(id: Long) {
        viewModelScope.launch { dao.deleteMacro(id) }
    }

    // ---- Snippets ----

    fun insertSnippet(snippet: SnippetEntity) {
        val tab = _workspace.value.activeTab ?: return
        if (tab.isReadOnly) {
            toast("Tab is Read-Only")
            return
        }
        val (localLine, _) = TextOperations.lineAndColumnForOffset(tab.value.text, tab.value.selection.start)
        val line = if (tab.isLargeMode) tab.pageStartLine + localLine - 1 else localLine
        val expanded = TextOperations.expandSnippetPlaceholders(snippet.content, tab.title, line)
        insertAtCursor(expanded)
        toast("Inserted '${snippet.title}'")
    }

    fun saveSnippet(title: String, category: String, content: String, id: Long = 0) {
        if (title.isBlank() || content.isBlank()) return
        viewModelScope.launch {
            dao.insertSnippet(
                SnippetEntity(
                    id = id,
                    title = title.trim(),
                    category = category.trim().ifEmpty { "General" },
                    content = content,
                )
            )
            toast("Saved snippet '$title'")
        }
    }

    fun deleteSnippet(id: Long) {
        viewModelScope.launch { dao.deleteSnippet(id) }
    }

    // ---- Clipboard History ----

    fun toggleClipboardPin(entry: ClipboardEntryEntity) {
        viewModelScope.launch { dao.setClipboardPinned(entry.id, !entry.isPinned) }
    }

    fun deleteClipboardEntry(id: Long) {
        viewModelScope.launch { dao.deleteClipboardEntry(id) }
    }

    fun clearUnpinnedClipboard() {
        viewModelScope.launch { dao.clearUnpinnedClipboard() }
    }

    // ---- Recent Files ----

    fun toggleRecentPinned(file: RecentFileEntity) {
        viewModelScope.launch { dao.setRecentPinned(file.uriString, !file.isPinned) }
    }

    fun removeRecentFile(uriString: String) {
        viewModelScope.launch { dao.deleteRecentFile(uriString) }
    }

    // ---- Backup Snapshots ----

    fun createManualSnapshot(label: String = "Manual Backup") {
        val tab = _workspace.value.activeTab ?: return
        if (tab.isLargeMode) {
            toast("Snapshots skipped for large fast-mode files")
            return
        }
        viewModelScope.launch {
            val content = tab.value.text
            if (content.length > 500_000) return@launch
            val byteSize = content.toByteArray(Charsets.UTF_8).size
            dao.insertSnapshot(
                BackupSnapshotEntity(
                    tabId = tab.id,
                    fileTitle = tab.title,
                    content = content,
                    byteSize = byteSize,
                    label = label,
                )
            )
            dao.trimOldSnapshots()
            if (label == "Manual Backup") toast("Backup snapshot saved")
        }
    }

    fun restoreSnapshot(snapshot: BackupSnapshotEntity) {
        val tab = _workspace.value.activeTab
        if (tab != null && !tab.isReadOnly && !tab.isLargeMode) {
            applyValueChangeToTab(tab.id, TextFieldValue(snapshot.content), forceUndoSnapshot = true)
            toast("Restored snapshot '${snapshot.label}'")
        } else {
            newTab(title = "restored-${snapshot.fileTitle}", content = snapshot.content)
            toast("Opened snapshot in new tab")
        }
    }

    fun deleteSnapshot(id: Long) {
        viewModelScope.launch { dao.deleteSnapshot(id) }
    }

    // ---- Settings & External Font Import ----

    fun updateTheme(themeId: EditorThemeId) = updateSettings { it.copy(themeId = themeId) }
    fun updateHighlighterScheme(schemeId: HighlighterSchemeId) = updateSettings { it.copy(highlighterSchemeId = schemeId) }
    fun updateFont(fontId: EditorFontId) = updateSettings { it.copy(fontId = fontId) }
    fun updateFontSize(sizeSp: Float) = updateSettings { it.copy(fontSizeSp = sizeSp.coerceIn(10f, 30f)) }
    fun updateLineSpacing(mult: Float) = updateSettings { it.copy(lineSpacingMultiplier = mult.coerceIn(1.1f, 2.0f)) }
    fun updateTabSize(size: Int) = updateSettings { it.copy(tabSize = size.coerceIn(2, 8)) }
    fun updateToolbarKeys(keys: List<ToolbarKeyItem>) = updateSettings {
        it.copy(enabledToolbarKeys = keys.ifEmpty { ToolbarKeyItem.defaultOrder })
    }

    fun importExternalFont(uri: Uri) {
        viewModelScope.launch {
            val result = fileEngine.importExternalFont(uri)
            result.onSuccess { (path, label) ->
                clearCustomFontCache()
                updateSettings {
                    it.copy(
                        fontId = EditorFontId.CUSTOM,
                        customFontPath = path,
                        customFontName = label,
                    )
                }
                toast("Loaded custom font: $label")
            }.onFailure { err ->
                toast("Font import failed: ${err.message ?: "invalid file"}")
            }
        }
    }

    fun removeCustomFont() {
        viewModelScope.launch {
            fileEngine.clearImportedFonts()
            clearCustomFontCache()
            updateSettings {
                it.copy(
                    fontId = if (it.fontId == EditorFontId.CUSTOM) EditorFontId.JETBRAINS_MONO else it.fontId,
                    customFontPath = null,
                    customFontName = null,
                )
            }
            toast("Removed custom font")
        }
    }

    fun updateSettings(transform: (EditorSettings) -> EditorSettings) {
        viewModelScope.launch { settingsRepo.updateSettings(transform) }
    }

    // ---- Share / Print ----

    fun shareActiveTab() {
        val tab = _workspace.value.activeTab ?: return
        viewModelScope.launch(Dispatchers.Default) {
            val text = getFullTextForTab(tab)
            withContext(Dispatchers.Main) {
                fileEngine.shareText(tab.title, text)
            }
        }
    }

    fun printActiveTab(activityContext: Context) {
        val tab = _workspace.value.activeTab ?: return
        viewModelScope.launch(Dispatchers.Default) {
            val text = getFullTextForTab(tab)
            withContext(Dispatchers.Main) {
                fileEngine.printDocument(activityContext, tab.title, text)
            }
        }
    }

    // ---- Persistence & Background Stats Internals ----

    private fun scheduleStatsRecompute(immediate: Boolean) {
        statsJob?.cancel()
        val tab = _workspace.value.activeTab ?: return
        statsJob = viewModelScope.launch(Dispatchers.Default) {
            if (!immediate) delay(450L)
            val computed = TextOperations.computeDocumentStats(tab.value.text, tab.value.selection, tab.encoding)
            val adjusted = if (tab.isLargeMode) {
                computed.copy(
                    cursorLine = tab.pageStartLine + computed.cursorLine - 1,
                    lines = tab.totalLines,
                    characters = tab.totalChars,
                    byteSize = tab.totalChars,
                )
            } else computed
            _activeStats.value = adjusted
        }
    }

    private fun updateActiveTab(transform: (EditorTabState) -> EditorTabState) {
        val activeId = _workspace.value.activeTabId
        _workspace.update { state ->
            state.copy(tabs = state.tabs.map { if (it.id == activeId) transform(it) else it })
        }
    }

    private fun schedulePersist() {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(750L)
            persistTabsNow()
        }
    }

    private suspend fun persistTabsNow() {
        val tabsSnapshot = _workspace.value.tabs
        val entities = ArrayList<OpenTabEntity>(tabsSnapshot.size)
        for (index in tabsSnapshot.indices) {
            val tab = tabsSnapshot[index]
            val isHuge = tab.isLargeMode || tab.value.text.length > 200_000
            if (isHuge) {
                val full = withContext(Dispatchers.Default) { getFullTextForTab(tab) }
                fileEngine.saveDraftFile(tab.id, full)
            }
            entities.add(
                OpenTabEntity(
                    id = tab.id,
                    orderIndex = index,
                    title = tab.title,
                    uriString = tab.uriString,
                    content = if (isHuge) "" else tab.value.text,
                    originalSavedContent = if (isHuge) "" else tab.originalSavedText,
                    isLargeDraft = isHuge,
                    selectionStart = tab.value.selection.start,
                    selectionEnd = tab.value.selection.end,
                    encodingName = tab.encoding.name,
                    lineEndingName = tab.lineEnding.name,
                    languageName = tab.language.name,
                    isModified = tab.isModified,
                    isReadOnly = tab.isReadOnly,
                    bookmarksCsv = tab.bookmarks.sorted().joinToString(","),
                    lastSavedAt = tab.lastSavedAt,
                    lastKnownModifiedMs = tab.lastKnownModifiedMs,
                    lastKnownSizeBytes = tab.lastKnownSizeBytes,
                )
            )
        }
        dao.replaceAllTabs(entities)
    }

    private fun scheduleBackupSnapshot(tabId: String) {
        pendingBackupTabIds.add(tabId)
        backupJob?.cancel()
        backupJob = viewModelScope.launch {
            delay(45_000L)
            val ids = pendingBackupTabIds.toList()
            pendingBackupTabIds.clear()
            for (id in ids) {
                val tab = _workspace.value.tabs.firstOrNull { it.id == id } ?: continue
                if (tab.isModified && !tab.isLargeMode && tab.value.text.length <= 200_000) {
                    dao.insertSnapshot(
                        BackupSnapshotEntity(
                            tabId = tab.id,
                            fileTitle = tab.title,
                            content = tab.value.text,
                            byteSize = tab.value.text.toByteArray(Charsets.UTF_8).size,
                            label = "Auto Backup",
                        )
                    )
                }
            }
            dao.trimOldSnapshots()
        }
    }

    fun toast(msg: String) {
        _toastMessages.tryEmit(msg)
    }
}
