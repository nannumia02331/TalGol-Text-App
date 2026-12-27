package com.example.core

/**
 * High-speed line-indexed document buffer designed for smoothly opening & editing
 * huge text/code/log files (10 MB – 64 MB+) without Android BasicTextField lag or OOM.
 *
 * Splits the full document into editable page windows of [LINES_PER_PAGE] lines (approx 30–60 KB),
 * or byte-safe chunks when a single line is extremely long (e.g. minified JSON/JS).
 */
class LargeDocumentBuffer(fullText: String) {

    val pages: MutableList<String> = splitIntoPages(fullText)
    private val pageStartLines: IntArray
        get() = computePageStartLines()

    val pageCount: Int get() = pages.size.coerceAtLeast(1)

    val totalLines: Int
        get() {
            var count = 1
            for (p in pages) {
                for (ch in p) {
                    if (ch == '\n') count++
                }
            }
            return count
        }

    val totalChars: Int
        get() {
            var sum = 0
            for (p in pages) sum += p.length
            return sum + (pages.size - 1).coerceAtLeast(0)
        }

    fun getPage(index: Int): String = pages.getOrElse(index.coerceIn(0, pages.lastIndex)) { "" }

    fun updatePage(index: Int, content: String) {
        if (index in pages.indices) {
            pages[index] = content
        }
    }

    fun getPageStartLine(pageIndex: Int): Int {
        var line = 1
        val safeIdx = pageIndex.coerceIn(0, pages.lastIndex)
        for (i in 0 until safeIdx) {
            val p = pages[i]
            for (ch in p) {
                if (ch == '\n') line++
            }
            line++ // newline joining page i and i+1
        }
        return line
    }

    fun locateLine(targetLine: Int): Pair<Int, Int> {
        val wanted = targetLine.coerceAtLeast(1)
        var currentLine = 1
        for (pageIdx in pages.indices) {
            val p = pages[pageIdx]
            var localLines = 1
            for (ch in p) {
                if (ch == '\n') localLines++
            }
            val pageEnd = currentLine + localLines - 1
            if (wanted <= pageEnd) {
                return pageIdx to (wanted - currentLine + 1)
            }
            currentLine = pageEnd + 1
        }
        val lastIdx = pages.lastIndex
        val lastLines = pages[lastIdx].count { it == '\n' } + 1
        return lastIdx to lastLines
    }

    fun buildFullText(): String {
        if (pages.isEmpty()) return ""
        if (pages.size == 1) return pages[0]
        val sb = StringBuilder(totalChars)
        for (i in pages.indices) {
            if (i > 0) sb.append('\n')
            sb.append(pages[i])
        }
        return sb.toString()
    }

    fun findFirstMatchPage(
        query: String,
        ignoreCase: Boolean,
        useRegex: Boolean,
        wholeWord: Boolean,
        startFromPage: Int = 0,
    ): Pair<Int, Int>? {
        if (query.isEmpty()) return null
        val count = pages.size
        for (step in 0 until count) {
            val idx = (startFromPage + step) % count
            val (matches, err) = TextOperations.findMatches(pages[idx], query, ignoreCase, useRegex, wholeWord)
            if (err == null && matches.isNotEmpty()) {
                return idx to matches.first().start
            }
        }
        return null
    }

    fun replaceAllAcrossPages(
        query: String,
        replacement: String,
        ignoreCase: Boolean,
        useRegex: Boolean,
        wholeWord: Boolean,
    ): Pair<Int, String?> {
        var total = 0
        for (i in pages.indices) {
            val (updated, count, err) = TextOperations.replaceAll(
                text = pages[i],
                query = query,
                replacement = replacement,
                ignoreCase = ignoreCase,
                useRegex = useRegex,
                wholeWord = wholeWord,
            )
            if (err != null) return total to err
            if (count > 0) {
                pages[i] = updated
                total += count
            }
        }
        return total to null
    }

    private fun computePageStartLines(): IntArray {
        val starts = IntArray(pages.size)
        var line = 1
        for (i in pages.indices) {
            starts[i] = line
            for (ch in pages[i]) {
                if (ch == '\n') line++
            }
            line++
        }
        return starts
    }

    companion object {
        const val LARGE_FILE_CHAR_THRESHOLD = 140_000
        const val LARGE_FILE_LINE_THRESHOLD = 3_000
        const val LINES_PER_PAGE = 500
        const val MAX_CHARS_PER_PAGE = 36_000

        fun shouldUseLargeMode(text: String): Boolean {
            if (text.length >= LARGE_FILE_CHAR_THRESHOLD) return true
            var lines = 0
            for (ch in text) {
                if (ch == '\n') {
                    lines++
                    if (lines >= LARGE_FILE_LINE_THRESHOLD) return true
                }
            }
            return false
        }

        private fun splitIntoPages(text: String): MutableList<String> {
            val result = ArrayList<String>()
            if (text.isEmpty()) {
                result.add("")
                return result
            }
            var pageStart = 0
            var lineCount = 0
            var i = 0
            val len = text.length
            while (i < len) {
                val ch = text[i]
                val chunkSize = i - pageStart
                if (ch == '\n') {
                    lineCount++
                    if (lineCount >= LINES_PER_PAGE || chunkSize >= MAX_CHARS_PER_PAGE) {
                        result.add(text.substring(pageStart, i))
                        pageStart = i + 1
                        lineCount = 0
                    }
                } else if (chunkSize >= MAX_CHARS_PER_PAGE) {
                    // Long single line (e.g. minified JSON) — split cleanly without breaking UTF-16 surrogate pairs
                    val splitAt = if (i > pageStart && Character.isHighSurrogate(text[i - 1])) i - 1 else i
                    result.add(text.substring(pageStart, splitAt))
                    pageStart = splitAt
                    lineCount = 0
                }
                i++
            }
            if (pageStart <= len) {
                result.add(text.substring(pageStart, len))
            }
            return result
        }
    }
}
