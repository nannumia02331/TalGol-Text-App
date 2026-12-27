package com.example.data.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.ui.theme.EditorFontId
import com.example.ui.theme.EditorThemeId
import com.example.ui.theme.HighlighterSchemeId
import java.nio.charset.Charset

enum class SyntaxLanguage(
    val displayName: String,
    val shortCode: String,
    val defaultExt: String,
    val commentPrefix: String,
) {
    PLAIN_TEXT("Plain Text", "TXT", "txt", "// "),
    KOTLIN("Kotlin", "KT", "kt", "// "),
    JAVA("Java", "JAVA", "java", "// "),
    PYTHON("Python", "PY", "py", "# "),
    JAVASCRIPT("JavaScript", "JS", "js", "// "),
    TYPESCRIPT("TypeScript", "TS", "ts", "// "),
    HTML("HTML", "HTML", "html", "<!-- "),
    XML("XML", "XML", "xml", "<!-- "),
    CSS("CSS", "CSS", "css", "/* "),
    JSON("JSON", "JSON", "json", ""),
    MARKDOWN("Markdown", "MD", "md", ""),
    SQL("SQL", "SQL", "sql", "-- "),
    CPP("C / C++", "CPP", "cpp", "// "),
    BASH("Shell / Bash", "SH", "sh", "# "),
    YAML("YAML", "YML", "yaml", "# ");

    companion object {
        fun fromFileName(fileName: String): SyntaxLanguage {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return when (ext) {
                "kt", "kts" -> KOTLIN
                "java" -> JAVA
                "py", "pyw" -> PYTHON
                "js", "mjs", "cjs", "jsx" -> JAVASCRIPT
                "ts", "mts", "tsx" -> TYPESCRIPT
                "html", "htm" -> HTML
                "xml", "svg", "gradle" -> XML
                "css", "scss", "less" -> CSS
                "json", "jsonc" -> JSON
                "md", "markdown", "mdx" -> MARKDOWN
                "sql" -> SQL
                "c", "h", "cpp", "hpp", "cc", "cxx" -> CPP
                "sh", "bash", "zsh", "fish" -> BASH
                "yml", "yaml", "toml", "ini" -> YAML
                else -> PLAIN_TEXT
            }
        }
    }
}

enum class LineEnding(val label: String, val sequence: String) {
    LF("LF", "\n"),
    CRLF("CRLF", "\r\n"),
    CR("CR", "\r");

    companion object {
        fun detect(raw: String): LineEnding {
            val crlfIdx = raw.indexOf("\r\n")
            if (crlfIdx >= 0) return CRLF
            val crIdx = raw.indexOf('\r')
            if (crIdx >= 0) return CR
            return LF
        }

        fun normalizeToLf(raw: String): String =
            raw.replace("\r\n", "\n").replace("\r", "\n")

        fun applyEnding(lfText: String, target: LineEnding): String =
            when (target) {
                LF -> lfText
                CRLF -> lfText.replace("\n", "\r\n")
                CR -> lfText.replace("\n", "\r")
            }
    }
}

enum class TextEncoding(
    val label: String,
    val charsetName: String,
    val writeBom: Boolean = false,
) {
    UTF_8("UTF-8", "UTF-8", false),
    UTF_8_BOM("UTF-8 BOM", "UTF-8", true),
    UTF_16LE("UTF-16 LE", "UTF-16LE", true),
    UTF_16BE("UTF-16 BE", "UTF-16BE", true),
    US_ASCII("US-ASCII", "US-ASCII"),
    ISO_8859_1("ISO-8859-1", "ISO-8859-1"),
    WINDOWS_1252("Windows-1252", "windows-1252"),
    SHIFT_JIS("Shift_JIS", "Shift_JIS"),
    EUC_JP("EUC-JP", "EUC-JP"),
    ISO_2022_JP("ISO-2022-JP", "ISO-2022-JP"),
    GBK("GBK", "GBK"),
    BIG5("Big5", "Big5"),
    EUC_KR("EUC-KR", "EUC-KR");

    fun toCharset(): Charset = runCatching { Charset.forName(charsetName) }.getOrDefault(Charsets.UTF_8)

    companion object {
        fun detectFromBytes(bytes: ByteArray): TextEncoding {
            if (bytes.size >= 3 &&
                bytes[0] == 0xEF.toByte() &&
                bytes[1] == 0xBB.toByte() &&
                bytes[2] == 0xBF.toByte()
            ) return UTF_8_BOM

            if (bytes.size >= 2 &&
                bytes[0] == 0xFF.toByte() &&
                bytes[1] == 0xFE.toByte()
            ) return UTF_16LE

            if (bytes.size >= 2 &&
                bytes[0] == 0xFE.toByte() &&
                bytes[1] == 0xFF.toByte()
            ) return UTF_16BE

            if (isValidUtf8(bytes)) return UTF_8
            if (looksLikeShiftJis(bytes)) return SHIFT_JIS
            return WINDOWS_1252
        }

        fun decode(bytes: ByteArray, encoding: TextEncoding): String {
            var offset = 0
            if (encoding == UTF_8_BOM &&
                bytes.size >= 3 &&
                bytes[0] == 0xEF.toByte() &&
                bytes[1] == 0xBB.toByte() &&
                bytes[2] == 0xBF.toByte()
            ) offset = 3
            if (encoding == UTF_16LE &&
                bytes.size >= 2 &&
                bytes[0] == 0xFF.toByte() &&
                bytes[1] == 0xFE.toByte()
            ) offset = 2
            if (encoding == UTF_16BE &&
                bytes.size >= 2 &&
                bytes[0] == 0xFE.toByte() &&
                bytes[1] == 0xFF.toByte()
            ) offset = 2
            return String(bytes, offset, bytes.size - offset, encoding.toCharset())
        }

        fun encode(text: String, encoding: TextEncoding): ByteArray {
            val contentBytes = text.toByteArray(encoding.toCharset())
            if (!encoding.writeBom) return contentBytes
            val bom = when (encoding) {
                UTF_8_BOM -> byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
                UTF_16LE -> byteArrayOf(0xFF.toByte(), 0xFE.toByte())
                UTF_16BE -> byteArrayOf(0xFE.toByte(), 0xFF.toByte())
                else -> byteArrayOf()
            }
            return bom + contentBytes
        }

        private fun isValidUtf8(bytes: ByteArray): Boolean {
            var i = 0
            val len = minOf(bytes.size, 65536)
            while (i < len) {
                val b = bytes[i].toInt() and 0xFF
                when {
                    b <= 0x7F -> i++
                    b in 0xC2..0xDF -> {
                        if (i + 1 >= bytes.size) return false
                        val b1 = bytes[i + 1].toInt() and 0xFF
                        if (b1 !in 0x80..0xBF) return false
                        i += 2
                    }
                    b in 0xE0..0xEF -> {
                        if (i + 2 >= bytes.size) return false
                        val b1 = bytes[i + 1].toInt() and 0xFF
                        val b2 = bytes[i + 2].toInt() and 0xFF
                        if (b1 !in 0x80..0xBF || b2 !in 0x80..0xBF) return false
                        i += 3
                    }
                    b in 0xF0..0xF4 -> {
                        if (i + 3 >= bytes.size) return false
                        val b1 = bytes[i + 1].toInt() and 0xFF
                        val b2 = bytes[i + 2].toInt() and 0xFF
                        val b3 = bytes[i + 3].toInt() and 0xFF
                        if (b1 !in 0x80..0xBF || b2 !in 0x80..0xBF || b3 !in 0x80..0xBF) return false
                        i += 4
                    }
                    else -> return false
                }
            }
            return true
        }

        private fun looksLikeShiftJis(bytes: ByteArray): Boolean {
            var sjisHits = 0
            var i = 0
            val len = minOf(bytes.size, 16384)
            while (i < len - 1) {
                val b1 = bytes[i].toInt() and 0xFF
                val b2 = bytes[i + 1].toInt() and 0xFF
                if ((b1 in 0x81..0x9F || b1 in 0xE0..0xEF) && (b2 in 0x40..0x7E || b2 in 0x80..0xFC)) {
                    sjisHits++
                    i += 2
                } else {
                    i++
                }
            }
            return sjisHits >= 4
        }
    }
}

enum class ToolbarKeyItem(val label: String, val description: String) {
    LEFT("←", "Move cursor left"),
    RIGHT("→", "Move cursor right"),
    UP("↑", "Move cursor up"),
    DOWN("↓", "Move cursor down"),
    HOME("Home", "Start of line"),
    END("End", "End of line"),
    TAB("Tab", "Indent / Tab"),
    OUTDENT("⇤", "Outdent line"),
    UNDO("Undo", "Undo edit"),
    REDO("Redo", "Redo edit"),
    BRACES("{ }", "Insert or wrap { }"),
    PARENS("( )", "Insert or wrap ( )"),
    BRACKETS("[ ]", "Insert or wrap [ ]"),
    ANGLES("< >", "Insert or wrap < >"),
    QUOTE_DOUBLE("\"", "Double quote / wrap"),
    QUOTE_SINGLE("'", "Single quote / wrap"),
    SEMICOLON(";", "Semicolon"),
    COLON(":", "Colon"),
    EQUALS("=", "Equals"),
    SLASH("/", "Forward slash"),
    BACKSLASH("\\", "Backslash"),
    UNDERSCORE("_", "Underscore"),
    COMMENT("//", "Toggle line comment"),
    DUPLICATE("Dup", "Duplicate current line"),
    DELETE_LINE("Del", "Delete current line"),
    SELECT_ALL("All", "Select all text"),
    PASTE("Paste", "Paste clipboard"),
    COPY_LINE("Copy", "Copy line or selection");

    companion object {
        val defaultOrder: List<ToolbarKeyItem> = listOf(
            TAB, OUTDENT, LEFT, RIGHT, UP, DOWN, HOME, END,
            BRACES, PARENS, BRACKETS, QUOTE_DOUBLE, QUOTE_SINGLE,
            SEMICOLON, COLON, EQUALS, SLASH, UNDERSCORE, ANGLES,
            COMMENT, DUPLICATE, DELETE_LINE, PASTE, COPY_LINE, SELECT_ALL, BACKSLASH
        )
    }
}

@Immutable
data class EditorSettings(
    val themeId: EditorThemeId = EditorThemeId.OBSIDIAN,
    val highlighterSchemeId: HighlighterSchemeId = HighlighterSchemeId.MATCH_THEME,
    val fontId: EditorFontId = EditorFontId.JETBRAINS_MONO,
    val customFontPath: String? = null,
    val customFontName: String? = null,
    val fontSizeSp: Float = 14f,
    val lineSpacingMultiplier: Float = 1.45f,
    val tabSize: Int = 4,
    val useSpacesForTab: Boolean = true,
    val wordWrap: Boolean = true,
    val showLineNumbers: Boolean = true,
    val highlightCurrentLine: Boolean = true,
    val autoIndent: Boolean = true,
    val autoCloseBrackets: Boolean = true,
    val autoSave: Boolean = true,
    val autoCheckModified: Boolean = true,
    val autoReloadIfClean: Boolean = true,
    val syntaxHighlightEnabled: Boolean = true,
    val showExtendedToolbar: Boolean = true,
    val showStatusBar: Boolean = true,
    val keepScreenOn: Boolean = false,
    val showInvisibleSymbols: Boolean = false,
    val defaultEncoding: TextEncoding = TextEncoding.UTF_8,
    val defaultLineEnding: LineEnding = LineEnding.LF,
    val enabledToolbarKeys: List<ToolbarKeyItem> = ToolbarKeyItem.defaultOrder,
)

@Immutable
data class UndoSnapshot(
    val text: String,
    val selection: TextRange,
    val timestamp: Long = System.currentTimeMillis(),
)

@Immutable
data class EditorTabState(
    val id: String,
    val title: String,
    val uriString: String? = null,
    val value: TextFieldValue = TextFieldValue(""),
    val encoding: TextEncoding = TextEncoding.UTF_8,
    val lineEnding: LineEnding = LineEnding.LF,
    val language: SyntaxLanguage = SyntaxLanguage.PLAIN_TEXT,
    val isModified: Boolean = false,
    val isReadOnly: Boolean = false,
    val isMarkdownPreview: Boolean = false,
    val bookmarks: Set<Int> = emptySet(),
    val lastSavedAt: Long = System.currentTimeMillis(),
    val undoStack: List<UndoSnapshot> = emptyList(),
    val redoStack: List<UndoSnapshot> = emptyList(),
    val originalSavedText: String = "",
    // External modification tracking
    val lastKnownModifiedMs: Long = 0L,
    val lastKnownSizeBytes: Long = -1L,
    val externalChangeDetected: Boolean = false,
    // High-speed paged editing for large files (>150KB, e.g. 10MB–64MB)
    val isLargeMode: Boolean = false,
    val pageIndex: Int = 0,
    val pageCount: Int = 1,
    val pageStartLine: Int = 1,
    val totalLines: Int = 1,
    val totalChars: Int = 0,
) {
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
}

@Immutable
data class SearchMatch(
    val start: Int,
    val end: Int,
)

@Immutable
data class GrepLineResult(
    val lineNumber: Int,
    val lineText: String,
    val startOffset: Int,
    val matchCount: Int,
)

@Immutable
data class DocumentStats(
    val characters: Int,
    val charactersNoSpaces: Int,
    val words: Int,
    val lines: Int,
    val paragraphs: Int,
    val byteSize: Int,
    val readingTimeMinutes: Int,
    val cursorLine: Int,
    val cursorColumn: Int,
    val cursorOffset: Int,
    val selectionLength: Int,
)

enum class DiffKind { UNCHANGED, ADDED, REMOVED }

@Immutable
data class DiffLine(
    val kind: DiffKind,
    val leftLineNumber: Int?,
    val rightLineNumber: Int?,
    val text: String,
)

enum class TextTransform {
    UPPERCASE,
    LOWERCASE,
    TITLE_CASE,
    INVERT_CASE,
    SORT_ASC,
    SORT_DESC,
    SORT_NUMERIC,
    REMOVE_DUPLICATES,
    REMOVE_EMPTY_LINES,
    TRIM_TRAILING,
    JOIN_LINES,
    REVERSE_LINES,
    NUMBER_LINES,
    BASE64_ENCODE,
    BASE64_DECODE,
    URL_ENCODE,
    URL_DECODE,
    JSON_FORMAT,
    JSON_MINIFY,
}

enum class MacroActionType(val label: String) {
    REPLACE_TEXT("Find & Replace (Plain)"),
    REPLACE_REGEX("Find & Replace (Regex)"),
    TRANSFORM("Text Transform"),
}
