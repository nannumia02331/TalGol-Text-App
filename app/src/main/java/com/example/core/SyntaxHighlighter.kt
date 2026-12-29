package com.example.core

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.example.data.model.SearchMatch
import com.example.data.model.SyntaxLanguage
import com.example.ui.theme.EditorPalette

/**
 * Ultra-fast O(1) VisualTransformation that serves a precomputed AnnotatedString
 * built on Dispatchers.Default. Zero regex work ever executes on the UI thread during typing.
 */
class PrecomputedSyntaxTransformation(
    private val cachedRaw: String,
    private val cachedStyled: AnnotatedString,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        return if (raw == cachedRaw && raw.length == cachedStyled.length) {
            TransformedText(cachedStyled, OffsetMapping.Identity)
        } else {
            TransformedText(text, OffsetMapping.Identity)
        }
    }
}

class SyntaxVisualTransformation(
    private val language: SyntaxLanguage,
    private val palette: EditorPalette,
    private val searchMatches: List<SearchMatch> = emptyList(),
    private val activeMatchIndex: Int = -1,
    private val showInvisibleSymbols: Boolean = false,
    private val enabled: Boolean = true,
) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        return TransformedText(
            computeAnnotatedSyntax(
                raw = raw,
                language = language,
                palette = palette,
                searchMatches = searchMatches,
                activeMatchIndex = activeMatchIndex,
                showInvisibleSymbols = showInvisibleSymbols,
                enabled = enabled,
            ),
            OffsetMapping.Identity,
        )
    }

    companion object {
        const val MAX_HIGHLIGHT_CHARS = 35_000

        /**
         * Builds the syntax-highlighted + search-highlighted AnnotatedString safely off the UI thread.
         */
        fun computeAnnotatedSyntax(
            raw: String,
            language: SyntaxLanguage,
            palette: EditorPalette,
            searchMatches: List<SearchMatch> = emptyList(),
            activeMatchIndex: Int = -1,
            showInvisibleSymbols: Boolean = false,
            enabled: Boolean = true,
        ): AnnotatedString {
            if (raw.isEmpty()) return AnnotatedString("")
            val builder = AnnotatedString.Builder(raw)

            if (enabled && language != SyntaxLanguage.PLAIN_TEXT && raw.length <= MAX_HIGHLIGHT_CHARS) {
                applySyntaxSpans(builder, raw, language, palette)
            }

            if (showInvisibleSymbols && raw.length <= MAX_HIGHLIGHT_CHARS) {
                val tabBg = palette.primary.copy(alpha = 0.14f)
                val trailingBg = palette.error.copy(alpha = 0.20f)
                var idx = raw.indexOf('\t')
                while (idx >= 0) {
                    builder.addStyle(SpanStyle(background = tabBg), idx, idx + 1)
                    idx = raw.indexOf('\t', idx + 1)
                }
                TRAILING_SPACE_REGEX.findAll(raw).forEach { m ->
                    builder.addStyle(SpanStyle(background = trailingBg), m.range.first, m.range.last + 1)
                }
            }

            val visibleLimit = minOf(searchMatches.size, 500)
            for (index in 0 until visibleLimit) {
                val match = searchMatches[index]
                val start = match.start.coerceIn(0, raw.length)
                val end = match.end.coerceIn(start, raw.length)
                if (end > start) {
                    val bg = if (index == activeMatchIndex) palette.activeMatchHighlight else palette.matchHighlight
                    builder.addStyle(
                        SpanStyle(
                            background = bg,
                            color = palette.textPrimary,
                            fontWeight = if (index == activeMatchIndex) FontWeight.Bold else FontWeight.Normal,
                        ),
                        start,
                        end,
                    )
                }
            }

            return builder.toAnnotatedString()
        }

        private val TRAILING_SPACE_REGEX = Regex("""[ \t]+(?=\n|$)""")

        private val NUMBER_REGEX = Regex("""\b(?:0x[0-9a-fA-F_]+|\d+(?:\.\d+)?[fFlLdD]?)\b""")
        private val DOUBLE_STRING_REGEX = Regex(""""(?:\\.|[^"\\\n])*"""")
        private val SINGLE_STRING_REGEX = Regex("""'(?:\\.|[^'\\\n])*'""")
        private val BACKTICK_STRING_REGEX = Regex("""`(?:\\.|[^`\\])*`""")
        private val SLASH_COMMENT_REGEX = Regex("""//[^\n]*""")
        private val BLOCK_COMMENT_REGEX = Regex("""/\*[\s\S]*?\*/""")
        private val HASH_COMMENT_REGEX = Regex("""#[^\n]*""")
        private val SQL_COMMENT_REGEX = Regex("""--[^\n]*""")
        private val HTML_COMMENT_REGEX = Regex("""<!--[\s\S]*?-->""")
        private val ANNOTATION_REGEX = Regex("""@[A-Za-z_][A-Za-z0-9_]*""")
        private val FUNCTION_CALL_REGEX = Regex("""\b([A-Za-z_][A-Za-z0-9_]*)\s*(?=\()""")
        private val TYPE_NAME_REGEX = Regex("""\b[A-Z][A-Za-z0-9_]*\b""")

        private val HTML_TAG_REGEX = Regex("""</?[A-Za-z][A-Za-z0-9:-]*|/?>""")
        private val HTML_ATTR_REGEX = Regex("""\b[A-Za-z_:][A-Za-z0-9_.:-]*(?=\s*=)""")

        private val JSON_KEY_REGEX = Regex(""""(?:\\.|[^"\\\n])*"(?=\s*:)""")
        private val JSON_LITERAL_REGEX = Regex("""\b(?:true|false|null)\b""")

        private val MD_HEADING_REGEX = Regex("""(?m)^#{1,6}\s+.*$""")
        private val MD_BOLD_REGEX = Regex("""\*\*[^*\n]+\*\*|__[^_\n]+__""")
        private val MD_ITALIC_REGEX = Regex("""(?<!\*)\*[^*\n]+\*(?!\*)""")
        private val MD_CODE_INLINE_REGEX = Regex("""`[^`\n]+`""")
        private val MD_LINK_REGEX = Regex("""\[[^\]]+\]\([^)]+\)""")
        private val MD_QUOTE_REGEX = Regex("""(?m)^>.*$""")
        private val MD_BULLET_REGEX = Regex("""(?m)^\s*(?:[-*+]|\d+\.)\s""")

        private val YAML_KEY_REGEX = Regex("""(?m)^[ \t]*[A-Za-z0-9_.-]+(?=\s*:)""")
        private val CSS_PROP_REGEX = Regex("""(?m)[a-z-]+(?=\s*:)""")
        private val CSS_COLOR_REGEX = Regex("""#[0-9a-fA-F]{3,8}\b""")

        private val KOTLIN_KEYWORDS = Regex(
            """\b(?:abstract|actual|as|break|by|class|companion|const|constructor|continue|data|do|else|enum|expect|false|final|for|fun|if|import|in|infix|init|interface|internal|is|lateinit|null|object|open|operator|out|override|package|private|protected|public|reified|return|sealed|super|suspend|this|throw|true|try|catch|finally|typealias|val|var|vararg|when|where|while|inline|noinline|crossinline|it)\b"""
        )
        private val JAVA_KEYWORDS = Regex(
            """\b(?:abstract|assert|boolean|break|byte|case|catch|char|class|continue|default|do|double|else|enum|extends|false|final|finally|float|for|if|implements|import|instanceof|int|interface|long|native|new|null|package|private|protected|public|record|return|sealed|short|static|strictfp|super|switch|synchronized|this|throw|throws|transient|true|try|var|void|volatile|while)\b"""
        )
        private val PYTHON_KEYWORDS = Regex(
            """\b(?:and|as|assert|async|await|break|class|continue|def|del|elif|else|except|False|finally|for|from|global|if|import|in|is|lambda|None|nonlocal|not|or|pass|raise|return|self|True|try|while|with|yield)\b"""
        )
        private val JS_KEYWORDS = Regex(
            """\b(?:async|await|break|case|catch|class|const|continue|debugger|default|delete|do|else|enum|export|extends|false|finally|for|from|function|if|implements|import|in|instanceof|interface|let|new|null|of|package|private|protected|public|return|static|super|switch|this|throw|true|try|type|typeof|undefined|var|void|while|with|yield)\b"""
        )
        private val SQL_KEYWORDS = Regex(
            """\b(?:SELECT|FROM|WHERE|INSERT|INTO|VALUES|UPDATE|SET|DELETE|CREATE|TABLE|DROP|ALTER|JOIN|INNER|LEFT|RIGHT|OUTER|ON|AND|OR|NOT|NULL|IS|AS|ORDER|BY|GROUP|HAVING|LIMIT|OFFSET|DISTINCT|UNION|PRIMARY|KEY|FOREIGN|REFERENCES|INDEX|TRUE|FALSE|CASE|WHEN|THEN|ELSE|END|COUNT|SUM|AVG|MIN|MAX)\b""",
            RegexOption.IGNORE_CASE,
        )
        private val CPP_KEYWORDS = Regex(
            """\b(?:auto|bool|break|case|catch|char|class|const|constexpr|continue|default|delete|do|double|else|enum|explicit|extern|false|float|for|friend|if|include|inline|int|long|namespace|new|nullptr|operator|override|private|protected|public|return|short|signed|sizeof|static|struct|switch|template|this|throw|true|try|typedef|typename|unsigned|using|virtual|void|volatile|while)\b"""
        )
        private val BASH_KEYWORDS = Regex(
            """\b(?:if|then|else|elif|fi|for|in|do|done|while|until|case|esac|function|return|local|export|readonly|unset|echo|printf|exit|cd|ls|grep|sed|awk|cat|sudo|source|true|false)\b"""
        )

        private fun applySyntaxSpans(
            builder: AnnotatedString.Builder,
            raw: String,
            language: SyntaxLanguage,
            palette: EditorPalette,
        ) {
            val s = palette.syntax

            fun highlight(regex: Regex, style: SpanStyle) {
                regex.findAll(raw).forEach { m ->
                    if (m.range.first <= m.range.last) {
                        builder.addStyle(style, m.range.first, m.range.last + 1)
                    }
                }
            }

            fun color(c: Color, bold: Boolean = false, italic: Boolean = false) = SpanStyle(
                color = c,
                fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
                fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
            )

            when (language) {
                SyntaxLanguage.PLAIN_TEXT -> Unit
                SyntaxLanguage.KOTLIN -> {
                    highlight(NUMBER_REGEX, color(s.number))
                    highlight(TYPE_NAME_REGEX, color(s.type))
                    highlight(FUNCTION_CALL_REGEX, color(s.function))
                    highlight(ANNOTATION_REGEX, color(s.annotation))
                    highlight(KOTLIN_KEYWORDS, color(s.keyword, bold = true))
                    highlight(DOUBLE_STRING_REGEX, color(s.string))
                    highlight(SINGLE_STRING_REGEX, color(s.string))
                    highlight(SLASH_COMMENT_REGEX, color(s.comment, italic = true))
                    highlight(BLOCK_COMMENT_REGEX, color(s.comment, italic = true))
                }
                SyntaxLanguage.JAVA -> {
                    highlight(NUMBER_REGEX, color(s.number))
                    highlight(TYPE_NAME_REGEX, color(s.type))
                    highlight(FUNCTION_CALL_REGEX, color(s.function))
                    highlight(ANNOTATION_REGEX, color(s.annotation))
                    highlight(JAVA_KEYWORDS, color(s.keyword, bold = true))
                    highlight(DOUBLE_STRING_REGEX, color(s.string))
                    highlight(SINGLE_STRING_REGEX, color(s.string))
                    highlight(SLASH_COMMENT_REGEX, color(s.comment, italic = true))
                    highlight(BLOCK_COMMENT_REGEX, color(s.comment, italic = true))
                }
                SyntaxLanguage.PYTHON -> {
                    highlight(NUMBER_REGEX, color(s.number))
                    highlight(TYPE_NAME_REGEX, color(s.type))
                    highlight(FUNCTION_CALL_REGEX, color(s.function))
                    highlight(ANNOTATION_REGEX, color(s.annotation))
                    highlight(PYTHON_KEYWORDS, color(s.keyword, bold = true))
                    highlight(DOUBLE_STRING_REGEX, color(s.string))
                    highlight(SINGLE_STRING_REGEX, color(s.string))
                    highlight(HASH_COMMENT_REGEX, color(s.comment, italic = true))
                }
                SyntaxLanguage.JAVASCRIPT, SyntaxLanguage.TYPESCRIPT -> {
                    highlight(NUMBER_REGEX, color(s.number))
                    highlight(TYPE_NAME_REGEX, color(s.type))
                    highlight(FUNCTION_CALL_REGEX, color(s.function))
                    highlight(JS_KEYWORDS, color(s.keyword, bold = true))
                    highlight(DOUBLE_STRING_REGEX, color(s.string))
                    highlight(SINGLE_STRING_REGEX, color(s.string))
                    highlight(BACKTICK_STRING_REGEX, color(s.string))
                    highlight(SLASH_COMMENT_REGEX, color(s.comment, italic = true))
                    highlight(BLOCK_COMMENT_REGEX, color(s.comment, italic = true))
                }
                SyntaxLanguage.HTML, SyntaxLanguage.XML -> {
                    highlight(HTML_ATTR_REGEX, color(s.attribute))
                    highlight(HTML_TAG_REGEX, color(s.tag, bold = true))
                    highlight(DOUBLE_STRING_REGEX, color(s.string))
                    highlight(SINGLE_STRING_REGEX, color(s.string))
                    highlight(HTML_COMMENT_REGEX, color(s.comment, italic = true))
                }
                SyntaxLanguage.CSS -> {
                    highlight(CSS_PROP_REGEX, color(s.attribute))
                    highlight(NUMBER_REGEX, color(s.number))
                    highlight(CSS_COLOR_REGEX, color(s.annotation, bold = true))
                    highlight(DOUBLE_STRING_REGEX, color(s.string))
                    highlight(SINGLE_STRING_REGEX, color(s.string))
                    highlight(BLOCK_COMMENT_REGEX, color(s.comment, italic = true))
                }
                SyntaxLanguage.JSON -> {
                    highlight(NUMBER_REGEX, color(s.number))
                    highlight(JSON_LITERAL_REGEX, color(s.keyword, bold = true))
                    highlight(DOUBLE_STRING_REGEX, color(s.string))
                    highlight(JSON_KEY_REGEX, color(s.attribute, bold = true))
                }
                SyntaxLanguage.MARKDOWN -> {
                    highlight(MD_BULLET_REGEX, color(s.operator, bold = true))
                    highlight(MD_QUOTE_REGEX, color(s.comment, italic = true))
                    highlight(MD_ITALIC_REGEX, color(s.string, italic = true))
                    highlight(MD_BOLD_REGEX, color(s.number, bold = true))
                    highlight(MD_CODE_INLINE_REGEX, color(s.type))
                    highlight(MD_LINK_REGEX, color(s.function))
                    highlight(MD_HEADING_REGEX, color(s.heading, bold = true))
                }
                SyntaxLanguage.SQL -> {
                    highlight(NUMBER_REGEX, color(s.number))
                    highlight(SQL_KEYWORDS, color(s.keyword, bold = true))
                    highlight(SINGLE_STRING_REGEX, color(s.string))
                    highlight(SQL_COMMENT_REGEX, color(s.comment, italic = true))
                    highlight(BLOCK_COMMENT_REGEX, color(s.comment, italic = true))
                }
                SyntaxLanguage.CPP -> {
                    highlight(NUMBER_REGEX, color(s.number))
                    highlight(FUNCTION_CALL_REGEX, color(s.function))
                    highlight(CPP_KEYWORDS, color(s.keyword, bold = true))
                    highlight(HASH_COMMENT_REGEX, color(s.annotation))
                    highlight(DOUBLE_STRING_REGEX, color(s.string))
                    highlight(SINGLE_STRING_REGEX, color(s.string))
                    highlight(SLASH_COMMENT_REGEX, color(s.comment, italic = true))
                    highlight(BLOCK_COMMENT_REGEX, color(s.comment, italic = true))
                }
                SyntaxLanguage.BASH -> {
                    highlight(NUMBER_REGEX, color(s.number))
                    highlight(BASH_KEYWORDS, color(s.keyword, bold = true))
                    highlight(DOUBLE_STRING_REGEX, color(s.string))
                    highlight(SINGLE_STRING_REGEX, color(s.string))
                    highlight(HASH_COMMENT_REGEX, color(s.comment, italic = true))
                }
                SyntaxLanguage.YAML -> {
                    highlight(NUMBER_REGEX, color(s.number))
                    highlight(JSON_LITERAL_REGEX, color(s.keyword, bold = true))
                    highlight(YAML_KEY_REGEX, color(s.attribute, bold = true))
                    highlight(DOUBLE_STRING_REGEX, color(s.string))
                    highlight(SINGLE_STRING_REGEX, color(s.string))
                    highlight(HASH_COMMENT_REGEX, color(s.comment, italic = true))
                }
            }
        }
    }
}
