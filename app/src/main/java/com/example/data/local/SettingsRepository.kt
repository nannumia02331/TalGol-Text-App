package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.EditorSettings
import com.example.data.model.LineEnding
import com.example.data.model.TextEncoding
import com.example.data.model.ToolbarKeyItem
import com.example.ui.theme.EditorFontId
import com.example.ui.theme.EditorThemeId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "textforge_settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val FONT_ID = stringPreferencesKey("font_id")
        val FONT_SIZE = floatPreferencesKey("font_size")
        val LINE_SPACING = floatPreferencesKey("line_spacing")
        val TAB_SIZE = intPreferencesKey("tab_size")
        val USE_SPACES_FOR_TAB = booleanPreferencesKey("use_spaces_for_tab")
        val WORD_WRAP = booleanPreferencesKey("word_wrap")
        val SHOW_LINE_NUMBERS = booleanPreferencesKey("show_line_numbers")
        val HIGHLIGHT_CURRENT_LINE = booleanPreferencesKey("highlight_current_line")
        val AUTO_INDENT = booleanPreferencesKey("auto_indent")
        val AUTO_CLOSE_BRACKETS = booleanPreferencesKey("auto_close_brackets")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
        val SHOW_EXTENDED_TOOLBAR = booleanPreferencesKey("show_extended_toolbar")
        val SHOW_STATUS_BAR = booleanPreferencesKey("show_status_bar")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val SHOW_INVISIBLE = booleanPreferencesKey("show_invisible")
        val DEFAULT_ENCODING = stringPreferencesKey("default_encoding")
        val DEFAULT_LINE_ENDING = stringPreferencesKey("default_line_ending")
        val TOOLBAR_KEYS = stringPreferencesKey("toolbar_keys")
    }

    val settingsFlow: Flow<EditorSettings> = context.settingsDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_ID]?.let { name ->
            runCatching { EditorThemeId.valueOf(name) }.getOrNull()
        } ?: EditorThemeId.OBSIDIAN
        val font = prefs[Keys.FONT_ID]?.let { name ->
            runCatching { EditorFontId.valueOf(name) }.getOrNull()
        } ?: EditorFontId.JETBRAINS_MONO
        val encoding = prefs[Keys.DEFAULT_ENCODING]?.let { name ->
            runCatching { TextEncoding.valueOf(name) }.getOrNull()
        } ?: TextEncoding.UTF_8
        val lineEnding = prefs[Keys.DEFAULT_LINE_ENDING]?.let { name ->
            runCatching { LineEnding.valueOf(name) }.getOrNull()
        } ?: LineEnding.LF
        val keys = prefs[Keys.TOOLBAR_KEYS]?.split(",")
            ?.mapNotNull { name -> runCatching { ToolbarKeyItem.valueOf(name) }.getOrNull() }
            ?.takeIf { it.isNotEmpty() }
            ?: ToolbarKeyItem.defaultOrder

        EditorSettings(
            themeId = theme,
            fontId = font,
            fontSizeSp = (prefs[Keys.FONT_SIZE] ?: 14f).coerceIn(10f, 30f),
            lineSpacingMultiplier = (prefs[Keys.LINE_SPACING] ?: 1.45f).coerceIn(1.1f, 2.0f),
            tabSize = (prefs[Keys.TAB_SIZE] ?: 4).coerceIn(2, 8),
            useSpacesForTab = prefs[Keys.USE_SPACES_FOR_TAB] ?: true,
            wordWrap = prefs[Keys.WORD_WRAP] ?: true,
            showLineNumbers = prefs[Keys.SHOW_LINE_NUMBERS] ?: true,
            highlightCurrentLine = prefs[Keys.HIGHLIGHT_CURRENT_LINE] ?: true,
            autoIndent = prefs[Keys.AUTO_INDENT] ?: true,
            autoCloseBrackets = prefs[Keys.AUTO_CLOSE_BRACKETS] ?: true,
            autoSave = prefs[Keys.AUTO_SAVE] ?: true,
            showExtendedToolbar = prefs[Keys.SHOW_EXTENDED_TOOLBAR] ?: true,
            showStatusBar = prefs[Keys.SHOW_STATUS_BAR] ?: true,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: false,
            showInvisibleSymbols = prefs[Keys.SHOW_INVISIBLE] ?: false,
            defaultEncoding = encoding,
            defaultLineEnding = lineEnding,
            enabledToolbarKeys = keys,
        )
    }

    suspend fun updateSettings(transform: (EditorSettings) -> EditorSettings) {
        context.settingsDataStore.edit { prefs ->
            val current = EditorSettings(
                themeId = prefs[Keys.THEME_ID]?.let { runCatching { EditorThemeId.valueOf(it) }.getOrNull() } ?: EditorThemeId.OBSIDIAN,
                fontId = prefs[Keys.FONT_ID]?.let { runCatching { EditorFontId.valueOf(it) }.getOrNull() } ?: EditorFontId.JETBRAINS_MONO,
                fontSizeSp = prefs[Keys.FONT_SIZE] ?: 14f,
                lineSpacingMultiplier = prefs[Keys.LINE_SPACING] ?: 1.45f,
                tabSize = prefs[Keys.TAB_SIZE] ?: 4,
                useSpacesForTab = prefs[Keys.USE_SPACES_FOR_TAB] ?: true,
                wordWrap = prefs[Keys.WORD_WRAP] ?: true,
                showLineNumbers = prefs[Keys.SHOW_LINE_NUMBERS] ?: true,
                highlightCurrentLine = prefs[Keys.HIGHLIGHT_CURRENT_LINE] ?: true,
                autoIndent = prefs[Keys.AUTO_INDENT] ?: true,
                autoCloseBrackets = prefs[Keys.AUTO_CLOSE_BRACKETS] ?: true,
                autoSave = prefs[Keys.AUTO_SAVE] ?: true,
                showExtendedToolbar = prefs[Keys.SHOW_EXTENDED_TOOLBAR] ?: true,
                showStatusBar = prefs[Keys.SHOW_STATUS_BAR] ?: true,
                keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: false,
                showInvisibleSymbols = prefs[Keys.SHOW_INVISIBLE] ?: false,
                defaultEncoding = prefs[Keys.DEFAULT_ENCODING]?.let { runCatching { TextEncoding.valueOf(it) }.getOrNull() } ?: TextEncoding.UTF_8,
                defaultLineEnding = prefs[Keys.DEFAULT_LINE_ENDING]?.let { runCatching { LineEnding.valueOf(it) }.getOrNull() } ?: LineEnding.LF,
                enabledToolbarKeys = prefs[Keys.TOOLBAR_KEYS]?.split(",")
                    ?.mapNotNull { runCatching { ToolbarKeyItem.valueOf(it) }.getOrNull() }
                    ?.takeIf { it.isNotEmpty() }
                    ?: ToolbarKeyItem.defaultOrder,
            )
            val updated = transform(current)
            prefs[Keys.THEME_ID] = updated.themeId.name
            prefs[Keys.FONT_ID] = updated.fontId.name
            prefs[Keys.FONT_SIZE] = updated.fontSizeSp
            prefs[Keys.LINE_SPACING] = updated.lineSpacingMultiplier
            prefs[Keys.TAB_SIZE] = updated.tabSize
            prefs[Keys.USE_SPACES_FOR_TAB] = updated.useSpacesForTab
            prefs[Keys.WORD_WRAP] = updated.wordWrap
            prefs[Keys.SHOW_LINE_NUMBERS] = updated.showLineNumbers
            prefs[Keys.HIGHLIGHT_CURRENT_LINE] = updated.highlightCurrentLine
            prefs[Keys.AUTO_INDENT] = updated.autoIndent
            prefs[Keys.AUTO_CLOSE_BRACKETS] = updated.autoCloseBrackets
            prefs[Keys.AUTO_SAVE] = updated.autoSave
            prefs[Keys.SHOW_EXTENDED_TOOLBAR] = updated.showExtendedToolbar
            prefs[Keys.SHOW_STATUS_BAR] = updated.showStatusBar
            prefs[Keys.KEEP_SCREEN_ON] = updated.keepScreenOn
            prefs[Keys.SHOW_INVISIBLE] = updated.showInvisibleSymbols
            prefs[Keys.DEFAULT_ENCODING] = updated.defaultEncoding.name
            prefs[Keys.DEFAULT_LINE_ENDING] = updated.defaultLineEnding.name
            prefs[Keys.TOOLBAR_KEYS] = updated.enabledToolbarKeys.joinToString(",") { it.name }
        }
    }
}
