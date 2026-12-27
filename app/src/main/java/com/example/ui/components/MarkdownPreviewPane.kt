package com.example.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalEditorPalette

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class CodeBlock(val language: String, val code: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class ChecklistItem(val checked: Boolean, val text: String) : MdBlock
    data class BulletItem(val text: String) : MdBlock
    data class NumberedItem(val index: String, val text: String) : MdBlock
    data object Rule : MdBlock
    data class Paragraph(val text: String) : MdBlock
}

@Composable
fun MarkdownPreviewPane(
    markdown: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalEditorPalette.current
    val blocks = remember(markdown) { parseMarkdown(markdown) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.editorBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (blocks.isEmpty()) {
            Text(
                text = "Nothing to preview yet.",
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textMuted,
            )
            return@Column
        }

        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> {
                    val size = when (block.level) {
                        1 -> 26.sp
                        2 -> 21.sp
                        3 -> 18.sp
                        else -> 15.sp
                    }
                    Text(
                        text = renderInline(block.text, palette.primary, palette.secondary, palette.surfaceVariant),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = size,
                            lineHeight = (size.value * 1.28f).sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                        ),
                        modifier = Modifier.padding(top = if (block.level <= 2) 6.dp else 2.dp),
                    )
                    if (block.level <= 2) {
                        HorizontalDivider(color = palette.divider)
                    }
                }
                is MdBlock.CodeBlock -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surfaceElevated)
                            .padding(12.dp),
                    ) {
                        if (block.language.isNotBlank()) {
                            Text(
                                text = block.language.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primary,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }
                        Box(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            Text(
                                text = block.code,
                                fontFamily = JetBrainsMono,
                                fontSize = 12.5.sp,
                                lineHeight = 19.sp,
                                color = palette.textPrimary,
                            )
                        }
                    }
                }
                is MdBlock.Quote -> {
                    val barColor = palette.primary
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp))
                            .background(palette.surface)
                            .drawBehind {
                                drawLine(
                                    color = barColor,
                                    start = Offset(0f, 0f),
                                    end = Offset(0f, size.height),
                                    strokeWidth = 8f,
                                )
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = renderInline(block.text, palette.primary, palette.secondary, palette.surfaceVariant),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontStyle = FontStyle.Italic,
                                color = palette.textSecondary,
                            ),
                        )
                    }
                }
                is MdBlock.ChecklistItem -> {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (block.checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                            contentDescription = if (block.checked) "Completed" else "Pending",
                            tint = if (block.checked) palette.success else palette.textMuted,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp),
                        )
                        Text(
                            text = renderInline(block.text, palette.primary, palette.secondary, palette.surfaceVariant),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                color = if (block.checked) palette.textMuted else palette.textPrimary,
                                textDecoration = if (block.checked) TextDecoration.LineThrough else TextDecoration.None,
                            ),
                        )
                    }
                }
                is MdBlock.BulletItem -> {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "•",
                            color = palette.primary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                        Text(
                            text = renderInline(block.text, palette.primary, palette.secondary, palette.surfaceVariant),
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.textPrimary,
                        )
                    }
                }
                is MdBlock.NumberedItem -> {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "${block.index}.",
                            color = palette.primary,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = JetBrainsMono,
                            fontSize = 13.sp,
                            modifier = Modifier.width(24.dp).padding(top = 2.dp),
                        )
                        Text(
                            text = renderInline(block.text, palette.primary, palette.secondary, palette.surfaceVariant),
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.textPrimary,
                        )
                    }
                }
                MdBlock.Rule -> HorizontalDivider(
                    color = palette.divider,
                    thickness = 1.dp,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
                is MdBlock.Paragraph -> {
                    Text(
                        text = renderInline(block.text, palette.primary, palette.secondary, palette.surfaceVariant),
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textPrimary,
                    )
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

private fun parseMarkdown(md: String): List<MdBlock> {
    val lines = md.split('\n')
    val out = ArrayList<MdBlock>()
    var i = 0
    while (i < lines.size) {
        val raw = lines[i]
        val trimmed = raw.trim()
        when {
            trimmed.startsWith("```") -> {
                val lang = trimmed.removePrefix("```").trim()
                val buf = ArrayList<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    buf.add(lines[i])
                    i++
                }
                out.add(MdBlock.CodeBlock(lang, buf.joinToString("\n")))
            }
            trimmed.matches(Regex("^#{1,6}\\s+.*")) -> {
                val level = trimmed.takeWhile { it == '#' }.length
                out.add(MdBlock.Heading(level, trimmed.drop(level).trim()))
            }
            trimmed.matches(Regex("^(-{3,}|\\*{3,}|_{3,})$")) -> out.add(MdBlock.Rule)
            trimmed.startsWith(">") -> out.add(MdBlock.Quote(trimmed.removePrefix(">").trim()))
            trimmed.matches(Regex("^[-*+]\\s+\\[[xX ]\\]\\s+.*")) -> {
                val checked = trimmed.contains("[x]", ignoreCase = true)
                val body = trimmed.replaceFirst(Regex("^[-*+]\\s+\\[[xX ]\\]\\s+"), "")
                out.add(MdBlock.ChecklistItem(checked, body))
            }
            trimmed.matches(Regex("^[-*+]\\s+.*")) -> out.add(MdBlock.BulletItem(trimmed.drop(2).trim()))
            trimmed.matches(Regex("^\\d+\\.\\s+.*")) -> {
                val num = trimmed.substringBefore('.')
                val body = trimmed.substringAfter('.').trim()
                out.add(MdBlock.NumberedItem(num, body))
            }
            trimmed.isEmpty() -> Unit
            else -> out.add(MdBlock.Paragraph(raw))
        }
        i++
    }
    return out
}

private fun renderInline(
    input: String,
    linkColor: androidx.compose.ui.graphics.Color,
    codeColor: androidx.compose.ui.graphics.Color,
    codeBg: androidx.compose.ui.graphics.Color,
): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < input.length) {
        when {
            input.startsWith("**", i) -> {
                val end = input.indexOf("**", i + 2)
                if (end > i + 2) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    append(input.substring(i + 2, end))
                    pop()
                    i = end + 2
                } else {
                    append(input[i]); i++
                }
            }
            input[i] == '*' -> {
                val end = input.indexOf('*', i + 1)
                if (end > i + 1) {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(input.substring(i + 1, end))
                    pop()
                    i = end + 1
                } else {
                    append(input[i]); i++
                }
            }
            input[i] == '`' -> {
                val end = input.indexOf('`', i + 1)
                if (end > i + 1) {
                    pushStyle(SpanStyle(fontFamily = JetBrainsMono, color = codeColor, background = codeBg))
                    append(" ${input.substring(i + 1, end)} ")
                    pop()
                    i = end + 1
                } else {
                    append(input[i]); i++
                }
            }
            input[i] == '[' -> {
                val closeBracket = input.indexOf(']', i + 1)
                if (closeBracket > i + 1 && closeBracket + 1 < input.length && input[closeBracket + 1] == '(') {
                    val closeParen = input.indexOf(')', closeBracket + 2)
                    if (closeParen > closeBracket + 2) {
                        pushStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
                        append(input.substring(i + 1, closeBracket))
                        pop()
                        i = closeParen + 1
                    } else {
                        append(input[i]); i++
                    }
                } else {
                    append(input[i]); i++
                }
            }
            else -> {
                append(input[i])
                i++
            }
        }
    }
}
