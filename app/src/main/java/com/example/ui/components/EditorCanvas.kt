package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.SyntaxVisualTransformation
import com.example.core.TextOperations
import com.example.data.model.EditorSettings
import com.example.data.model.EditorTabState
import com.example.data.model.SearchMatch
import com.example.ui.theme.LocalEditorPalette

@Composable
fun EditorCanvas(
    tab: EditorTabState,
    settings: EditorSettings,
    searchMatches: List<SearchMatch>,
    activeMatchIndex: Int,
    onValueChange: (TextFieldValue) -> Unit,
    onToggleBookmarkLine: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalEditorPalette.current
    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()
    var textLayoutResult by remember(tab.id) { mutableStateOf<TextLayoutResult?>(null) }

    val lineCount = remember(tab.value.text) {
        if (tab.value.text.isEmpty()) 1 else tab.value.text.count { it == '\n' } + 1
    }
    val (cursorLine, _) = remember(tab.value.text, tab.value.selection.start) {
        TextOperations.lineAndColumnForOffset(tab.value.text, tab.value.selection.start)
    }

    val textStyle = remember(settings.fontId, settings.fontSizeSp, settings.lineSpacingMultiplier, palette.textPrimary) {
        TextStyle(
            fontFamily = settings.fontId.family,
            fontSize = settings.fontSizeSp.sp,
            lineHeight = (settings.fontSizeSp * settings.lineSpacingMultiplier).sp,
            color = palette.textPrimary,
        )
    }

    val visualTransformation = remember(
        tab.language,
        palette,
        searchMatches,
        activeMatchIndex,
        settings.showInvisibleSymbols,
    ) {
        SyntaxVisualTransformation(
            language = tab.language,
            palette = palette,
            searchMatches = searchMatches,
            activeMatchIndex = activeMatchIndex,
            showInvisibleSymbols = settings.showInvisibleSymbols,
        )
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
    val density = androidx.compose.ui.platform.LocalDensity.current
    val widestNumberText = remember(lineCount) { "8".repeat(lineCount.toString().length) }
    val gutterWidthDp = remember(widestNumberText, gutterFontSizeSp, settings.fontId, density) {
        val measuredPx = textMeasurer.measure(
            text = widestNumberText,
            style = TextStyle(
                fontFamily = settings.fontId.family,
                fontSize = gutterFontSizeSp.sp,
                fontWeight = FontWeight.Bold,
            ),
        ).size.width
        with(density) { measuredPx.toDp() } + 12.dp
    }

    // Track exact vertical position of each logical line from TextLayoutResult
    val logicalLineTops = remember(textLayoutResult, tab.value.text) {
        val layout = textLayoutResult ?: return@remember null
        val text = tab.value.text
        val tops = FloatArray(lineCount)
        val heights = FloatArray(lineCount)
        var lineIdx = 0
        var charIdx = 0
        while (lineIdx < lineCount && charIdx <= text.length) {
            val safeChar = charIdx.coerceAtMost((layout.layoutInput.text.length - 1).coerceAtLeast(0))
            val visualLine = if (layout.lineCount > 0) layout.getLineForOffset(safeChar) else 0
            val top = if (layout.lineCount > 0) layout.getLineTop(visualLine) else 0f
            val bottom = if (layout.lineCount > 0) layout.getLineBottom(visualLine) else 20f
            tops[lineIdx] = top
            heights[lineIdx] = (bottom - top).coerceAtLeast(16f)
            val nextNl = text.indexOf('\n', charIdx)
            if (nextNl < 0) break
            charIdx = nextNl + 1
            lineIdx++
        }
        tops to heights
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.editorBackground),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(verticalScroll),
        ) {
            if (settings.showLineNumbers) {
                LineNumberGutter(
                    lineCount = lineCount,
                    cursorLine = cursorLine,
                    bookmarks = tab.bookmarks,
                    lineHeightSp = gutterLineHeightSp,
                    fontSizeSp = gutterFontSizeSp,
                    widthDp = gutterWidthDp,
                    fontFamily = settings.fontId.family,
                    logicalLineTops = logicalLineTops,
                    onToggleBookmark = onToggleBookmarkLine,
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
                        onTextLayout = { layout -> textLayoutResult = layout },
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .testTag("editor_text_field")
                            .drawBehind {
                                if (settings.highlightCurrentLine) {
                                    val layout = textLayoutResult ?: return@drawBehind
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

                if (tab.value.text.isEmpty()) {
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

@Composable
private fun LineNumberGutter(
    lineCount: Int,
    cursorLine: Int,
    bookmarks: Set<Int>,
    lineHeightSp: Float,
    fontSizeSp: Float,
    widthDp: androidx.compose.ui.unit.Dp,
    fontFamily: androidx.compose.ui.text.font.FontFamily,
    logicalLineTops: Pair<FloatArray, FloatArray>?,
    onToggleBookmark: (Int) -> Unit,
) {
    val palette = LocalEditorPalette.current
    val density = androidx.compose.ui.platform.LocalDensity.current

    val fallbackHeightDp = with(density) { lineHeightSp.sp.toDp() }
    val displayCount = lineCount.coerceAtMost(5000)

    Column(
        modifier = Modifier
            .width(widthDp)
            .fillMaxHeight()
            .background(palette.gutterBackground)
            .drawBehind {
                drawLine(
                    color = palette.divider,
                    start = Offset(size.width, 0f),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1f,
                )
            }
            .padding(top = 12.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.End,
    ) {
        val tops = logicalLineTops?.first
        val heights = logicalLineTops?.second
        for (i in 0 until displayCount) {
            val lineNum = i + 1
            val isActive = lineNum == cursorLine
            val isBookmarked = lineNum in bookmarks
            val rowHeight = if (heights != null && i < heights.size && heights[i] > 0f) {
                val gap = if (tops != null && i + 1 < tops.size && tops[i + 1] > tops[i]) {
                    tops[i + 1] - tops[i]
                } else {
                    heights[i]
                }
                with(density) { gap.toDp() }.coerceAtLeast(fallbackHeightDp * 0.7f)
            } else {
                fallbackHeightDp
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(rowHeight)
                    .drawBehind {
                        if (isBookmarked) {
                            drawRect(
                                color = palette.bookmarkColor,
                                topLeft = Offset(0f, 3f),
                                size = Size(6f, (size.height - 6f).coerceAtLeast(4f)),
                            )
                        }
                    }
                    .clickable { onToggleBookmark(lineNum) }
                    .padding(start = 5.dp, end = 5.dp),
                contentAlignment = Alignment.TopEnd,
            ) {
                Text(
                    text = lineNum.toString(),
                    style = TextStyle(
                        fontFamily = fontFamily,
                        fontSize = fontSizeSp.sp,
                        lineHeight = lineHeightSp.sp,
                        color = if (isActive) {
                            palette.lineNumberActive
                        } else if (isBookmarked) {
                            palette.bookmarkColor
                        } else {
                            palette.lineNumberText
                        },
                        fontWeight = if (isActive || isBookmarked) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.End,
                    ),
                    maxLines = 1,
                )
            }
        }
        if (lineCount > displayCount) {
            Text(
                text = "…",
                color = palette.textMuted,
                fontSize = 11.sp,
                modifier = Modifier.padding(end = 6.dp, top = 4.dp),
            )
        }
    }
}
