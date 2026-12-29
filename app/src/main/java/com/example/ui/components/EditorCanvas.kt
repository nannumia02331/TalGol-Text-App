package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.PrecomputedSyntaxTransformation
import com.example.core.SyntaxVisualTransformation
import com.example.core.TextOperations
import com.example.data.model.EditorSettings
import com.example.data.model.EditorTabState
import com.example.data.model.SearchMatch
import com.example.data.model.SyntaxLanguage
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalEditorPalette
import com.example.ui.theme.resolveEditorFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Plain non-snapshot holder for [TextLayoutResult] and cached logical line vertical offsets.
 * Storing layout outside Compose state prevents an extra full recomposition pass on every keystroke.
 */
private class EditorLayoutCache {
    var layout: TextLayoutResult? = null
    private var cachedForLayout: TextLayoutResult? = null
    private var cachedLineCount: Int = -1
    var lineTops: FloatArray? = null
    var lineBottoms: FloatArray? = null

    fun ensureLineOffsets(currentLayout: TextLayoutResult?, lineCount: Int): Pair<FloatArray, FloatArray>? {
        val l = currentLayout ?: return null
        if (l.lineCount == 0 || lineCount <= 0) return null
        val topsExisting = lineTops
        val bottomsExisting = lineBottoms
        if (cachedForLayout === l && cachedLineCount == lineCount && topsExisting != null && bottomsExisting != null) {
            return topsExisting to bottomsExisting
        }
        val text = l.layoutInput.text.text
        val tops = FloatArray(lineCount)
        val bottoms = FloatArray(lineCount)
        var lineIdx = 0
        var charIdx = 0
        val maxLayoutOffset = (text.length - 1).coerceAtLeast(0)
        while (lineIdx < lineCount) {
            val safe = charIdx.coerceAtMost(maxLayoutOffset)
            val vLine = l.getLineForOffset(safe)
            tops[lineIdx] = l.getLineTop(vLine)
            bottoms[lineIdx] = l.getLineBottom(vLine)
            val nextNl = text.indexOf('\n', charIdx)
            if (nextNl < 0) break
            charIdx = nextNl + 1
            lineIdx++
        }
        cachedForLayout = l
        cachedLineCount = lineCount
        lineTops = tops
        lineBottoms = bottoms
        return tops to bottoms
    }
}

private class GutterMeasureCache {
    val normal = HashMap<Int, TextLayoutResult>(128)
    val active = HashMap<Int, TextLayoutResult>(8)
    val bookmark = HashMap<Int, TextLayoutResult>(16)

    fun clear() {
        normal.clear()
        active.clear()
        bookmark.clear()
    }
}

@Composable
fun EditorCanvas(
    tab: EditorTabState,
    settings: EditorSettings,
    searchMatches: List<SearchMatch>,
    activeMatchIndex: Int,
    onValueChange: (TextFieldValue) -> Unit,
    onToggleBookmarkLine: (Int) -> Unit,
    onPrevPage: () -> Unit = {},
    onNextPage: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val palette = LocalEditorPalette.current
    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()
    val layoutCache = remember(tab.id, tab.pageIndex) { EditorLayoutCache() }
    var measuredContentHeightPx by remember(tab.id, tab.pageIndex) { mutableFloatStateOf(0f) }

    val resolvedFont = remember(settings.fontId, settings.customFontPath) {
        resolveEditorFontFamily(settings.fontId, settings.customFontPath)
    }

    val rawText = tab.value.text
    val lineCount = remember(rawText) {
        var c = 1
        for (i in rawText.indices) {
            if (rawText[i] == '\n') c++
        }
        c
    }
    val localCursorLine = remember(rawText, tab.value.selection.start) {
        val end = tab.value.selection.start.coerceIn(0, rawText.length)
        var line = 1
        for (i in 0 until end) {
            if (rawText[i] == '\n') line++
        }
        line
    }
    val globalStartLine = if (tab.isLargeMode) tab.pageStartLine else 1
    val maxDisplayedLine = globalStartLine + lineCount - 1

    val textStyle = remember(resolvedFont, settings.fontSizeSp, settings.lineSpacingMultiplier, palette.textPrimary) {
        TextStyle(
            fontFamily = resolvedFont,
            fontSize = settings.fontSizeSp.sp,
            lineHeight = (settings.fontSizeSp * settings.lineSpacingMultiplier).sp,
            color = palette.textPrimary,
        )
    }

    // Off-UI-thread syntax highlighting so typing never stalls the main thread
    val needsHighlighting = (settings.syntaxHighlightEnabled && tab.language != SyntaxLanguage.PLAIN_TEXT) ||
        settings.showInvisibleSymbols ||
        searchMatches.isNotEmpty()

    var cachedSyntaxPair by remember(tab.id, tab.pageIndex, tab.language, palette) {
        mutableStateOf<Pair<String, AnnotatedString>?>(null)
    }

    // Small documents highlight instantaneously on initial load; larger docs debounce while typing
    LaunchedEffect(
        tab.id,
        tab.pageIndex,
        rawText,
        tab.language,
        palette,
        searchMatches,
        activeMatchIndex,
        settings.showInvisibleSymbols,
        settings.syntaxHighlightEnabled,
    ) {
        if (!needsHighlighting || rawText.isEmpty()) {
            cachedSyntaxPair = null
            return@LaunchedEffect
        }
        val debounceMs = when {
            cachedSyntaxPair == null -> 0L
            rawText.length <= 4_000 -> 0L
            rawText.length <= 15_000 -> 45L
            else -> 110L
        }
        if (debounceMs > 0L) delay(debounceMs)
        val styled = withContext(Dispatchers.Default) {
            SyntaxVisualTransformation.computeAnnotatedSyntax(
                raw = rawText,
                language = tab.language,
                palette = palette,
                searchMatches = searchMatches,
                activeMatchIndex = activeMatchIndex,
                showInvisibleSymbols = settings.showInvisibleSymbols,
                enabled = settings.syntaxHighlightEnabled,
            )
        }
        cachedSyntaxPair = rawText to styled
    }

    val visualTransformation: VisualTransformation = remember(
        needsHighlighting,
        cachedSyntaxPair,
    ) {
        val pair = cachedSyntaxPair
        if (!needsHighlighting || pair == null) {
            VisualTransformation.None
        } else {
            PrecomputedSyntaxTransformation(pair.first, pair.second)
        }
    }

    val selectionColors = remember(palette.primary, palette.selectionHighlight) {
        TextSelectionColors(
            handleColor = palette.primary,
            backgroundColor = palette.selectionHighlight,
        )
    }

    val gutterFontSizeSp = (settings.fontSizeSp * 0.85f).coerceAtLeast(9.5f)
    val gutterLineHeightSp = settings.fontSizeSp * settings.lineSpacingMultiplier
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val widestNumberText = remember(maxDisplayedLine) { "8".repeat(maxDisplayedLine.toString().length) }
    val gutterWidthDp = remember(widestNumberText, gutterFontSizeSp, resolvedFont, density) {
        val measuredPx = textMeasurer.measure(
            text = widestNumberText,
            style = TextStyle(
                fontFamily = resolvedFont,
                fontSize = gutterFontSizeSp.sp,
                fontWeight = FontWeight.Bold,
            ),
        ).size.width
        with(density) { measuredPx.toDp() } + 10.dp
    }

    val normalLineStyle = remember(resolvedFont, gutterFontSizeSp, palette.lineNumberText) {
        TextStyle(
            fontFamily = resolvedFont,
            fontSize = gutterFontSizeSp.sp,
            color = palette.lineNumberText,
            fontWeight = FontWeight.Normal,
        )
    }
    val activeLineStyle = remember(resolvedFont, gutterFontSizeSp, palette.lineNumberActive) {
        TextStyle(
            fontFamily = resolvedFont,
            fontSize = gutterFontSizeSp.sp,
            color = palette.lineNumberActive,
            fontWeight = FontWeight.Bold,
        )
    }
    val bookmarkLineStyle = remember(resolvedFont, gutterFontSizeSp, palette.bookmarkColor) {
        TextStyle(
            fontFamily = resolvedFont,
            fontSize = gutterFontSizeSp.sp,
            color = palette.bookmarkColor,
            fontWeight = FontWeight.Bold,
        )
    }

    val gutterCache = remember(normalLineStyle, activeLineStyle, bookmarkLineStyle) {
        GutterMeasureCache()
    }

    val fallbackLineHeightPx = with(density) { gutterLineHeightSp.sp.toPx() }
    val topPaddingPx = with(density) { 12.dp.toPx() }
    val endPaddingPx = with(density) { 5.dp.toPx() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.editorBackground),
    ) {
        if (tab.isLargeMode) {
            LargeFilePageBar(
                pageIndex = tab.pageIndex,
                pageCount = tab.pageCount,
                startLine = tab.pageStartLine,
                endLine = maxDisplayedLine,
                totalLines = tab.totalLines,
                totalBytes = tab.totalChars.toLong(),
                onPrev = onPrevPage,
                onNext = onNextPage,
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            val viewportHeightPx = with(density) { maxHeight.toPx() }
            val contentMinHeightDp = maxHeight

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(verticalScroll),
            ) {
                if (settings.showLineNumbers) {
                    val effectiveHeightPx = if (measuredContentHeightPx > 0f) {
                        measuredContentHeightPx
                    } else {
                        lineCount * fallbackLineHeightPx
                    }
                    val gutterHeightDp = with(density) { (effectiveHeightPx + topPaddingPx * 2).toDp() }
                        .coerceAtLeast(contentMinHeightDp)

                    // Single-Canvas viewport-culled gutter with cached glyph measurements
                    Spacer(
                        modifier = Modifier
                            .width(gutterWidthDp)
                            .height(gutterHeightDp)
                            .background(palette.gutterBackground)
                            .pointerInput(layoutCache, lineCount, globalStartLine, fallbackLineHeightPx) {
                                detectTapGestures { offset ->
                                    val tapY = offset.y - topPaddingPx
                                    val offsets = layoutCache.ensureLineOffsets(layoutCache.layout, lineCount)
                                    val tops = offsets?.first
                                    val bottoms = offsets?.second
                                    val clickedLocalIdx = if (tops != null && bottoms != null) {
                                        var found = -1
                                        for (i in 0 until lineCount) {
                                            val nextTop = if (i + 1 < lineCount) tops[i + 1] else bottoms[i] + fallbackLineHeightPx
                                            if (tapY >= tops[i] && tapY < nextTop) {
                                                found = i
                                                break
                                            }
                                        }
                                        found
                                    } else {
                                        (tapY / fallbackLineHeightPx).toInt().coerceIn(0, lineCount - 1)
                                    }
                                    if (clickedLocalIdx >= 0) {
                                        onToggleBookmarkLine(globalStartLine + clickedLocalIdx)
                                    }
                                }
                            }
                            .drawBehind {
                                drawLine(
                                    color = palette.divider,
                                    start = Offset(size.width, 0f),
                                    end = Offset(size.width, size.height),
                                    strokeWidth = 1f,
                                )

                                val scrollY = verticalScroll.value.toFloat()
                                val visMin = scrollY - fallbackLineHeightPx * 2f - topPaddingPx
                                val visMax = scrollY + viewportHeightPx + fallbackLineHeightPx * 2f - topPaddingPx

                                val offsets = layoutCache.ensureLineOffsets(layoutCache.layout, lineCount)
                                val tops = offsets?.first
                                val bottoms = offsets?.second

                                var startIdx = 0
                                if (tops != null && lineCount > 1) {
                                    var lo = 0
                                    var hi = lineCount - 1
                                    while (lo <= hi) {
                                        val mid = (lo + hi) ushr 1
                                        if (tops[mid] < visMin) lo = mid + 1 else hi = mid - 1
                                    }
                                    startIdx = (lo - 1).coerceAtLeast(0)
                                } else {
                                    startIdx = (visMin / fallbackLineHeightPx).toInt().coerceIn(0, lineCount - 1)
                                }

                                for (i in startIdx until lineCount) {
                                    val y = if (tops != null) tops[i] else i * fallbackLineHeightPx
                                    if (y > visMax) break
                                    val lineBottom = if (bottoms != null) bottoms[i] else y + fallbackLineHeightPx
                                    val globalLine = globalStartLine + i
                                    val isActive = (i + 1) == localCursorLine
                                    val isBookmarked = globalLine in tab.bookmarks

                                    if (isBookmarked) {
                                        drawRect(
                                            color = palette.bookmarkColor,
                                            topLeft = Offset(0f, topPaddingPx + y + 3f),
                                            size = Size(6f, (lineBottom - y - 6f).coerceAtLeast(4f)),
                                        )
                                    }

                                    val cacheMap = when {
                                        isActive -> gutterCache.active
                                        isBookmarked -> gutterCache.bookmark
                                        else -> gutterCache.normal
                                    }
                                    val style = when {
                                        isActive -> activeLineStyle
                                        isBookmarked -> bookmarkLineStyle
                                        else -> normalLineStyle
                                    }
                                    val measured = cacheMap.getOrPut(globalLine) {
                                        if (cacheMap.size > 600) cacheMap.clear()
                                        textMeasurer.measure(
                                            text = globalLine.toString(),
                                            style = style,
                                            maxLines = 1,
                                        )
                                    }
                                    val drawX = (size.width - endPaddingPx - measured.size.width).coerceAtLeast(2f)
                                    val baselineShift = ((lineBottom - y) - measured.size.height).coerceAtLeast(0f) * 0.25f
                                    drawText(
                                        textLayoutResult = measured,
                                        topLeft = Offset(drawX, topPaddingPx + y + baselineShift),
                                    )
                                }
                            },
                    )
                }

                val contentModifier = if (settings.wordWrap) {
                    Modifier
                        .weight(1f)
                        .padding(start = 8.dp, end = 10.dp, top = 12.dp, bottom = 120.dp)
                } else {
                    Modifier
                        .weight(1f)
                        .horizontalScroll(horizontalScroll)
                        .padding(start = 8.dp, end = 10.dp, top = 12.dp, bottom = 120.dp)
                        .widthIn(min = 900.dp)
                }

                Box(modifier = contentModifier) {
                    CompositionLocalProvider(LocalTextSelectionColors provides selectionColors) {
                        BasicTextField(
                            value = tab.value,
                            onValueChange = onValueChange,
                            readOnly = tab.isReadOnly,
                            textStyle = textStyle,
                            cursorBrush = SolidColor(palette.primary),
                            visualTransformation = visualTransformation,
                            onTextLayout = { layout ->
                                layoutCache.layout = layout
                                val bottomPx = if (layout.lineCount > 0) {
                                    layout.getLineBottom(layout.lineCount - 1)
                                } else 0f
                                // Only trigger state update if document height actually changed (e.g. wrap/newline)
                                if (abs(bottomPx - measuredContentHeightPx) > fallbackLineHeightPx * 0.5f) {
                                    measuredContentHeightPx = bottomPx
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight()
                                .testTag("editor_text_field")
                                .drawBehind {
                                    if (settings.highlightCurrentLine) {
                                        val layout = layoutCache.layout ?: return@drawBehind
                                        if (layout.lineCount == 0) return@drawBehind
                                        val cursorOffset = tab.value.selection.start
                                            .coerceIn(0, layout.layoutInput.text.length)
                                        val vLine = layout.getLineForOffset(cursorOffset)
                                        val top = layout.getLineTop(vLine)
                                        val bottom = layout.getLineBottom(vLine)
                                        drawRect(
                                            color = palette.currentLineHighlight,
                                            topLeft = Offset(-24f, top),
                                            size = Size(size.width + 48f, bottom - top),
                                        )
                                    }
                                },
                        )
                    }

                    if (rawText.isEmpty()) {
                        Text(
                            text = if (tab.isReadOnly) "Empty document (Read-Only)" else "Start typing or paste text here...",
                            style = textStyle.copy(color = palette.textMuted),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LargeFilePageBar(
    pageIndex: Int,
    pageCount: Int,
    startLine: Int,
    endLine: Int,
    totalLines: Int,
    totalBytes: Long,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    val palette = LocalEditorPalette.current
    Column(modifier = Modifier.fillMaxWidth().background(palette.surfaceElevated)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.primaryContainer)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "FAST MODE",
                    fontFamily = JetBrainsMono,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.onPrimaryContainer,
                )
            }
            Text(
                text = "Pg ${pageIndex + 1}/$pageCount · L$startLine–$endLine/$totalLines · ${TextOperations.formatBytes(totalBytes)}",
                fontFamily = JetBrainsMono,
                fontSize = 10.5.sp,
                color = palette.textSecondary,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onPrev,
                enabled = pageIndex > 0,
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Previous page",
                    tint = if (pageIndex > 0) palette.primary else palette.textMuted.copy(alpha = 0.4f),
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(
                onClick = onNext,
                enabled = pageIndex < pageCount - 1,
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Next page",
                    tint = if (pageIndex < pageCount - 1) palette.primary else palette.textMuted.copy(alpha = 0.4f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        HorizontalDivider(color = palette.divider)
    }
}
