package com.example.core

import android.util.Base64
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.data.model.DiffKind
import com.example.data.model.DiffLine
import com.example.data.model.DocumentStats
import com.example.data.model.GrepLineResult
import com.example.data.model.SearchMatch
import com.example.data.model.SyntaxLanguage
import com.example.data.model.TextEncoding
import com.example.data.model.TextTransform
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.regex.Pattern

object TextOperations {

    fun findMatches(
        text: String,
        query: String,
        ignoreCase: Boolean = true,
        useRegex: Boolean = false,
        wholeWord: Boolean = false,
    ): Pair<List<SearchMatch>, String?> {
        if (query.isEmpty()) return emptyList<SearchMatch>() to null
        return try {
            val patternStr = when {
                useRegex && wholeWord -> "\\b(?:$query)\\b"
                useRegex -> query
                wholeWord -> "\\b${Pattern.quote(query)}\\b"
                else -> Pattern.quote(query)
            }
            val flags = if (ignoreCase) Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE else 0
            val matcher = Pattern.compile(patternStr, flags).matcher(text)
            val results = ArrayList<SearchMatch>()
            var guard = 0
            while (matcher.find() && guard < 10_000) {
                val start = matcher.start()
                val end = matcher.end()
                if (end > start) {
                    results.add(SearchMatch(start, end))
                }
                guard++
            }
            results to null
        } catch (e: Exception) {
            emptyList<SearchMatch>() to (e.message ?: "Invalid regular expression")
        }
    }

    fun grepLines(
        text: String,
        query: String,
        ignoreCase: Boolean,
        useRegex: Boolean,
        wholeWord: Boolean,
    ): List<GrepLineResult> {
        val (matches, err) = findMatches(text, query, ignoreCase, useRegex, wholeWord)
        if (err != null || matches.isEmpty()) return emptyList()

        val lines = text.split('\n')
        val lineStarts = IntArray(lines.size)
        var acc = 0
        for (i in lines.indices) {
            lineStarts[i] = acc
            acc += lines[i].length + 1
        }

        val countByLine = LinkedHashMap<Int, Int>()
        for (m in matches) {
            val lineIdx = lineIndexForOffset(lineStarts, m.start)
            countByLine[lineIdx] = (countByLine[lineIdx] ?: 0) + 1
        }

        return countByLine.entries.map { (idx, count) ->
            GrepLineResult(
                lineNumber = idx + 1,
                lineText = lines[idx],
                startOffset = lineStarts[idx],
                matchCount = count,
            )
        }
    }

    private fun lineIndexForOffset(lineStarts: IntArray, offset: Int): Int {
        var low = 0
        var high = lineStarts.lastIndex
        var ans = 0
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lineStarts[mid] <= offset) {
                ans = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return ans
    }

    fun replaceAll(
        text: String,
        query: String,
        replacement: String,
        ignoreCase: Boolean,
        useRegex: Boolean,
        wholeWord: Boolean,
    ): Triple<String, Int, String?> {
        if (query.isEmpty()) return Triple(text, 0, null)
        return try {
            val patternStr = when {
                useRegex && wholeWord -> "\\b(?:$query)\\b"
                useRegex -> query
                wholeWord -> "\\b${Pattern.quote(query)}\\b"
                else -> Pattern.quote(query)
            }
            val flags = if (ignoreCase) Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE else 0
            val regex = Regex(patternStr, if (flags != 0) setOf(RegexOption.IGNORE_CASE) else emptySet())
            var count = 0
            val result = regex.replace(text) { m ->
                count++
                if (useRegex) {
                    var out = replacement
                    m.groupValues.forEachIndexed { idx, g ->
                        out = out.replace("$$idx", g)
                    }
                    out
                } else {
                    replacement
                }
            }
            Triple(result, count, null)
        } catch (e: Exception) {
            Triple(text, 0, e.message ?: "Replace failed")
        }
    }

    fun lineAndColumnForOffset(text: String, offset: Int): Pair<Int, Int> {
        val safe = offset.coerceIn(0, text.length)
        var line = 1
        var lastNewline = -1
        for (i in 0 until safe) {
            if (text[i] == '\n') {
                line++
                lastNewline = i
            }
        }
        return line to (safe - lastNewline)
    }

    fun offsetForLine(text: String, targetLine: Int): Int {
        if (targetLine <= 1) return 0
        var line = 1
        for (i in text.indices) {
            if (text[i] == '\n') {
                line++
                if (line == targetLine) return (i + 1).coerceAtMost(text.length)
            }
        }
        return text.length
    }

    fun currentLineBounds(text: String, offset: Int): Pair<Int, Int> {
        val safe = offset.coerceIn(0, text.length)
        val start = text.lastIndexOf('\n', (safe - 1).coerceAtLeast(0)).let {
            if (safe == 0) 0 else if (it < 0) 0 else it + 1
        }
        val end = text.indexOf('\n', safe).let { if (it < 0) text.length else it }
        return start to end
    }

    fun moveCursorUp(value: TextFieldValue): TextFieldValue {
        val text = value.text
        val cursor = value.selection.start.coerceIn(0, text.length)
        val (curStart, _) = currentLineBounds(text, cursor)
        if (curStart == 0) return value.copy(selection = TextRange(0))
        val col = cursor - curStart
        val prevEnd = curStart - 1
        val prevStart = text.lastIndexOf('\n', (prevEnd - 1).coerceAtLeast(0)).let {
            if (prevEnd == 0) 0 else if (it < 0) 0 else it + 1
        }
        val newPos = (prevStart + col).coerceAtMost(prevEnd)
        return value.copy(selection = TextRange(newPos))
    }

    fun moveCursorDown(value: TextFieldValue): TextFieldValue {
        val text = value.text
        val cursor = value.selection.start.coerceIn(0, text.length)
        val (curStart, curEnd) = currentLineBounds(text, cursor)
        if (curEnd >= text.length) return value.copy(selection = TextRange(text.length))
        val col = cursor - curStart
        val nextStart = curEnd + 1
        val nextEnd = text.indexOf('\n', nextStart).let { if (it < 0) text.length else it }
        val newPos = (nextStart + col).coerceAtMost(nextEnd)
        return value.copy(selection = TextRange(newPos))
    }

    fun insertText(value: TextFieldValue, insertion: String, cursorOffsetFromEnd: Int = 0): TextFieldValue {
        val start = value.selection.min.coerceIn(0, value.text.length)
        val end = value.selection.max.coerceIn(start, value.text.length)
        val newText = value.text.substring(0, start) + insertion + value.text.substring(end)
        val newCursor = (start + insertion.length + cursorOffsetFromEnd).coerceIn(0, newText.length)
        return TextFieldValue(text = newText, selection = TextRange(newCursor))
    }

    fun insertPairOrWrap(value: TextFieldValue, open: String, close: String): TextFieldValue {
        val start = value.selection.min.coerceIn(0, value.text.length)
        val end = value.selection.max.coerceIn(start, value.text.length)
        return if (end > start) {
            val selected = value.text.substring(start, end)
            val newText = value.text.substring(0, start) + open + selected + close + value.text.substring(end)
            TextFieldValue(newText, TextRange(start + open.length, end + open.length))
        } else {
            val newText = value.text.substring(0, start) + open + close + value.text.substring(end)
            TextFieldValue(newText, TextRange(start + open.length))
        }
    }

    fun applySmartTypingEnhancements(
        oldValue: TextFieldValue,
        newValue: TextFieldValue,
        autoIndent: Boolean,
        autoCloseBrackets: Boolean,
    ): TextFieldValue {
        // Only apply on single character insertion
        if (newValue.text.length != oldValue.text.length + 1) return newValue
        if (!newValue.selection.collapsed) return newValue
        val cursor = newValue.selection.start
        if (cursor <= 0 || cursor > newValue.text.length) return newValue
        val inserted = newValue.text[cursor - 1]

        if (autoIndent && inserted == '\n') {
            val (prevStart, _) = currentLineBounds(oldValue.text, cursor - 1)
            val indentBuilder = StringBuilder()
            var i = prevStart
            while (i < cursor - 1 && i < oldValue.text.length) {
                val ch = oldValue.text[i]
                if (ch == ' ' || ch == '\t') indentBuilder.append(ch) else break
                i++
            }
            val extra = if (cursor - 2 >= 0 && oldValue.text[cursor - 2] in listOf('{', ':', '(')) {
                "    "
            } else ""
            val indent = indentBuilder.toString() + extra
            if (indent.isNotEmpty()) {
                val updated = newValue.text.substring(0, cursor) + indent + newValue.text.substring(cursor)
                return TextFieldValue(updated, TextRange(cursor + indent.length))
            }
        }

        if (autoCloseBrackets) {
            val closing = when (inserted) {
                '(' -> ')'
                '[' -> ']'
                '{' -> '}'
                else -> null
            }
            if (closing != null) {
                val nextChar = newValue.text.getOrNull(cursor)
                if (nextChar == null || nextChar == '\n' || nextChar == ' ' || nextChar == ')' || nextChar == ']' || nextChar == '}') {
                    val updated = newValue.text.substring(0, cursor) + closing + newValue.text.substring(cursor)
                    return TextFieldValue(updated, TextRange(cursor))
                }
            }
        }
        return newValue
    }

    fun duplicateCurrentLine(value: TextFieldValue): TextFieldValue {
        val text = value.text
        val (start, end) = currentLineBounds(text, value.selection.start)
        val line = text.substring(start, end)
        val newText = text.substring(0, end) + "\n" + line + text.substring(end)
        val newPos = (end + 1 + (value.selection.start - start)).coerceIn(0, newText.length)
        return TextFieldValue(newText, TextRange(newPos))
    }

    fun deleteCurrentLine(value: TextFieldValue): TextFieldValue {
        val text = value.text
        if (text.isEmpty()) return value
        val (start, end) = currentLineBounds(text, value.selection.start)
        val deleteStart = if (end < text.length) start else (start - 1).coerceAtLeast(0)
        val deleteEnd = if (end < text.length) end + 1 else end
        val newText = text.removeRange(deleteStart, deleteEnd)
        return TextFieldValue(newText, TextRange(deleteStart.coerceIn(0, newText.length)))
    }

    fun outdentCurrentLine(value: TextFieldValue, tabSize: Int): TextFieldValue {
        val text = value.text
        val (start, _) = currentLineBounds(text, value.selection.start)
        val linePrefix = text.substring(start, (start + tabSize).coerceAtMost(text.length))
        val removeCount = when {
            linePrefix.startsWith('\t') -> 1
            else -> linePrefix.takeWhile { it == ' ' }.length
        }
        if (removeCount == 0) return value
        val newText = text.removeRange(start, start + removeCount)
        val newCursor = (value.selection.start - removeCount).coerceAtLeast(start)
        return TextFieldValue(newText, TextRange(newCursor.coerceIn(0, newText.length)))
    }

    fun toggleLineComment(value: TextFieldValue, language: SyntaxLanguage): TextFieldValue {
        val prefix = language.commentPrefix.ifEmpty { "// " }
        val text = value.text
        val (start, end) = currentLineBounds(text, value.selection.start)
        val line = text.substring(start, end)
        val trimmed = line.trimStart()
        val leadingWs = line.substring(0, line.length - trimmed.length)
        val updatedLine = if (trimmed.startsWith(prefix.trimEnd())) {
            val without = trimmed.removePrefix(prefix).removePrefix(prefix.trimEnd())
            leadingWs + without
        } else {
            leadingWs + prefix + trimmed
        }
        val newText = text.substring(0, start) + updatedLine + text.substring(end)
        val delta = updatedLine.length - line.length
        return TextFieldValue(newText, TextRange((value.selection.start + delta).coerceIn(0, newText.length)))
    }

    fun applyTransform(value: TextFieldValue, transform: TextTransform): TextFieldValue {
        val hasSelection = !value.selection.collapsed
        val start = if (hasSelection) value.selection.min.coerceIn(0, value.text.length) else 0
        val end = if (hasSelection) value.selection.max.coerceIn(start, value.text.length) else value.text.length
        val target = value.text.substring(start, end)

        val transformed = when (transform) {
            TextTransform.UPPERCASE -> target.uppercase(Locale.getDefault())
            TextTransform.LOWERCASE -> target.lowercase(Locale.getDefault())
            TextTransform.TITLE_CASE -> target.split(Regex("(\\s+)")).joinToString("") { token ->
                if (token.isBlank()) token else token.replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
                }
            }
            TextTransform.INVERT_CASE -> buildString {
                target.forEach { ch ->
                    append(if (ch.isUpperCase()) ch.lowercaseChar() else if (ch.isLowerCase()) ch.uppercaseChar() else ch)
                }
            }
            TextTransform.SORT_ASC -> target.split('\n').sorted().joinToString("\n")
            TextTransform.SORT_DESC -> target.split('\n').sortedDescending().joinToString("\n")
            TextTransform.SORT_NUMERIC -> target.split('\n').sortedBy {
                Regex("""-?\d+(?:\.\d+)?""").find(it)?.value?.toDoubleOrNull() ?: Double.MAX_VALUE
            }.joinToString("\n")
            TextTransform.REMOVE_DUPLICATES -> target.split('\n').distinct().joinToString("\n")
            TextTransform.REMOVE_EMPTY_LINES -> target.split('\n').filter { it.isNotBlank() }.joinToString("\n")
            TextTransform.TRIM_TRAILING -> target.split('\n').joinToString("\n") { it.trimEnd() }
            TextTransform.JOIN_LINES -> target.split('\n').joinToString(" ") { it.trim() }
            TextTransform.REVERSE_LINES -> target.split('\n').reversed().joinToString("\n")
            TextTransform.NUMBER_LINES -> target.split('\n').mapIndexed { idx, line ->
                "${idx + 1}. $line"
            }.joinToString("\n")
            TextTransform.BASE64_ENCODE -> Base64.encodeToString(target.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            TextTransform.BASE64_DECODE -> runCatching {
                String(Base64.decode(target.trim(), Base64.DEFAULT), Charsets.UTF_8)
            }.getOrDefault(target)
            TextTransform.URL_ENCODE -> runCatching {
                URLEncoder.encode(target, "UTF-8")
            }.getOrDefault(target)
            TextTransform.URL_DECODE -> runCatching {
                URLDecoder.decode(target, "UTF-8")
            }.getOrDefault(target)
            TextTransform.JSON_FORMAT -> formatJson(target, indent = 2)
            TextTransform.JSON_MINIFY -> minifyJson(target)
        }

        val newText = value.text.substring(0, start) + transformed + value.text.substring(end)
        return if (hasSelection) {
            TextFieldValue(newText, TextRange(start, start + transformed.length))
        } else {
            TextFieldValue(newText, TextRange(value.selection.start.coerceIn(0, newText.length)))
        }
    }

    private fun formatJson(raw: String, indent: Int): String = runCatching {
        val trimmed = raw.trim()
        when {
            trimmed.startsWith("{") -> JSONObject(trimmed).toString(indent)
            trimmed.startsWith("[") -> JSONArray(trimmed).toString(indent)
            else -> raw
        }
    }.getOrDefault(raw)

    private fun minifyJson(raw: String): String = runCatching {
        val trimmed = raw.trim()
        when {
            trimmed.startsWith("{") -> JSONObject(trimmed).toString()
            trimmed.startsWith("[") -> JSONArray(trimmed).toString()
            else -> raw
        }
    }.getOrDefault(raw)

    fun expandSnippetPlaceholders(
        template: String,
        fileName: String,
        cursorLine: Int,
    ): String {
        val now = Date()
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(now)
        val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
        val dateTimeStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(now)
        return template
            .replace("{{DATE}}", dateStr)
            .replace("{{TIME}}", timeStr)
            .replace("{{DATETIME}}", dateTimeStr)
            .replace("{{FILENAME}}", fileName)
            .replace("{{LINE}}", cursorLine.toString())
    }

    fun computeDocumentStats(
        text: String,
        selection: TextRange,
        encoding: TextEncoding,
    ): DocumentStats {
        val chars = text.length
        var charsNoSpaces = 0
        var words = 0
        var lines = 1
        var paragraphs = 0
        var inWord = false
        var prevNewline = false
        var inParagraph = false
        for (i in 0 until chars) {
            val ch = text[i]
            val ws = ch.isWhitespace()
            if (!ws) {
                charsNoSpaces++
                if (!inWord) {
                    words++
                    inWord = true
                }
                if (!inParagraph) {
                    paragraphs++
                    inParagraph = true
                }
                prevNewline = false
            } else {
                inWord = false
                if (ch == '\n') {
                    lines++
                    if (prevNewline) {
                        inParagraph = false
                    }
                    prevNewline = true
                }
            }
        }
        val byteSize = if (chars <= 250_000) {
            runCatching { text.toByteArray(encoding.toCharset()).size }.getOrDefault(chars)
        } else {
            chars // Fast approximate byte count for huge files without cloning a 10MB+ ByteArray
        }
        val readingTime = if (words == 0) 0 else maxOf(1, (words + 199) / 200)
        val (line, col) = lineAndColumnForOffset(text, selection.start)
        return DocumentStats(
            characters = chars,
            charactersNoSpaces = charsNoSpaces,
            words = words,
            lines = lines,
            paragraphs = paragraphs,
            byteSize = byteSize,
            readingTimeMinutes = readingTime,
            cursorLine = line,
            cursorColumn = col,
            cursorOffset = selection.start,
            selectionLength = selection.length,
        )
    }

    fun computeLineDiff(leftText: String, rightText: String): List<DiffLine> {
        val a = leftText.split('\n')
        val b = rightText.split('\n')
        val n = a.size
        val m = b.size

        // Guard against quadratic memory for very large files
        if (n * m > 250_000) {
            val out = ArrayList<DiffLine>(maxOf(n, m))
            val max = maxOf(n, m)
            for (i in 0 until max) {
                val la = a.getOrNull(i)
                val rb = b.getOrNull(i)
                when {
                    la == rb && la != null -> out.add(DiffLine(DiffKind.UNCHANGED, i + 1, i + 1, la))
                    else -> {
                        if (la != null) out.add(DiffLine(DiffKind.REMOVED, i + 1, null, la))
                        if (rb != null) out.add(DiffLine(DiffKind.ADDED, null, i + 1, rb))
                    }
                }
            }
            return out
        }

        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) {
            for (j in m - 1 downTo 0) {
                dp[i][j] = if (a[i] == b[j]) {
                    dp[i + 1][j + 1] + 1
                } else {
                    maxOf(dp[i + 1][j], dp[i][j + 1])
                }
            }
        }

        val out = ArrayList<DiffLine>()
        var i = 0
        var j = 0
        while (i < n && j < m) {
            when {
                a[i] == b[j] -> {
                    out.add(DiffLine(DiffKind.UNCHANGED, i + 1, j + 1, a[i]))
                    i++
                    j++
                }
                dp[i + 1][j] >= dp[i][j + 1] -> {
                    out.add(DiffLine(DiffKind.REMOVED, i + 1, null, a[i]))
                    i++
                }
                else -> {
                    out.add(DiffLine(DiffKind.ADDED, null, j + 1, b[j]))
                    j++
                }
            }
        }
        while (i < n) {
            out.add(DiffLine(DiffKind.REMOVED, i + 1, null, a[i]))
            i++
        }
        while (j < m) {
            out.add(DiffLine(DiffKind.ADDED, null, j + 1, b[j]))
            j++
        }
        return out
    }

    fun formatBytes(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(Locale.getDefault(), "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.getDefault(), "%.2f MB", bytes / (1024.0 * 1024.0))
    }
}
