package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalChatColors
import com.example.ui.theme.LoraFontFamily

private sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock
    data class BulletList(val items: List<String>) : MarkdownBlock
    data class OrderedList(val items: List<Pair<String, String>>) : MarkdownBlock
    data class BlockQuote(val text: String) : MarkdownBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MarkdownBlock
    data object HorizontalRule : MarkdownBlock
}

@Composable
fun MarkdownRenderer(
    markdown: String,
    isStreaming: Boolean,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }
    val chatColors = LocalChatColors.current
    val linkColor = MaterialTheme.colorScheme.primary

    val cursorAlpha = if (isStreaming) {
        val infiniteTransition = rememberInfiniteTransition(label = "streaming_cursor")
        val alpha by infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 0.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 520),
                repeatMode = RepeatMode.Reverse
            ),
            label = "cursor_alpha"
        )
        alpha
    } else {
        0f
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEachIndexed { index, block ->
            val showCursorHere = isStreaming && index == blocks.lastIndex
            when (block) {
                is MarkdownBlock.Heading -> {
                    val headingStyle = when (block.level) {
                        1 -> MaterialTheme.typography.headlineSmall.copy(fontFamily = LoraFontFamily)
                        2 -> MaterialTheme.typography.titleLarge.copy(fontFamily = LoraFontFamily)
                        3 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall
                    }
                    MarkdownInlineText(
                        raw = block.text,
                        style = headingStyle,
                        textColor = textColor,
                        inlineCodeBg = chatColors.inlineCodeContainer,
                        inlineCodeFg = chatColors.inlineCodeText,
                        linkColor = linkColor,
                        appendCursor = showCursorHere,
                        cursorAlpha = cursorAlpha,
                        modifier = Modifier.padding(top = if (index == 0) 0.dp else 4.dp)
                    )
                }

                is MarkdownBlock.Paragraph -> {
                    MarkdownInlineText(
                        raw = block.text,
                        style = MaterialTheme.typography.bodyLarge,
                        textColor = textColor,
                        inlineCodeBg = chatColors.inlineCodeContainer,
                        inlineCodeFg = chatColors.inlineCodeText,
                        linkColor = linkColor,
                        appendCursor = showCursorHere,
                        cursorAlpha = cursorAlpha
                    )
                }

                is MarkdownBlock.CodeBlock -> {
                    CodeBlockCard(
                        code = if (showCursorHere) block.code + "▍" else block.code,
                        language = block.language
                    )
                }

                is MarkdownBlock.BulletList -> {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        block.items.forEachIndexed { itemIdx, item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Start
                            ) {
                                Text(
                                    text = "•",
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(end = 8.dp, start = 4.dp)
                                )
                                MarkdownInlineText(
                                    raw = item,
                                    style = MaterialTheme.typography.bodyLarge,
                                    textColor = textColor,
                                    inlineCodeBg = chatColors.inlineCodeContainer,
                                    inlineCodeFg = chatColors.inlineCodeText,
                                    linkColor = linkColor,
                                    appendCursor = showCursorHere && itemIdx == block.items.lastIndex,
                                    cursorAlpha = cursorAlpha,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                is MarkdownBlock.OrderedList -> {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        block.items.forEachIndexed { itemIdx, (number, item) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Start
                            ) {
                                Text(
                                    text = "$number.",
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .widthIn(min = 24.dp)
                                        .padding(end = 6.dp)
                                )
                                MarkdownInlineText(
                                    raw = item,
                                    style = MaterialTheme.typography.bodyLarge,
                                    textColor = textColor,
                                    inlineCodeBg = chatColors.inlineCodeContainer,
                                    inlineCodeFg = chatColors.inlineCodeText,
                                    linkColor = linkColor,
                                    appendCursor = showCursorHere && itemIdx == block.items.lastIndex,
                                    cursorAlpha = cursorAlpha,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                is MarkdownBlock.BlockQuote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .padding(end = 12.dp, top = 8.dp, bottom = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        MarkdownInlineText(
                            raw = block.text,
                            style = MaterialTheme.typography.bodyMedium,
                            textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            inlineCodeBg = chatColors.inlineCodeContainer,
                            inlineCodeFg = chatColors.inlineCodeText,
                            linkColor = linkColor,
                            appendCursor = showCursorHere,
                            cursorAlpha = cursorAlpha,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MarkdownBlock.Table -> {
                    MarkdownTableView(
                        headers = block.headers,
                        rows = block.rows,
                        textColor = textColor,
                        inlineCodeBg = chatColors.inlineCodeContainer,
                        inlineCodeFg = chatColors.inlineCodeText,
                        linkColor = linkColor
                    )
                }

                is MarkdownBlock.HorizontalRule -> {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MarkdownTableView(
    headers: List<String>,
    rows: List<List<String>>,
    textColor: Color,
    inlineCodeBg: Color,
    inlineCodeFg: Color,
    linkColor: Color
) {
    val chatColors = LocalChatColors.current
    val columnCount = maxOf(headers.size, rows.maxOfOrNull { it.size } ?: 0)
    if (columnCount == 0) return

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        color = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            // Header row
            Row(
                modifier = Modifier
                    .background(chatColors.tableHeaderContainer)
                    .padding(vertical = 8.dp)
            ) {
                for (col in 0 until columnCount) {
                    val cellText = headers.getOrElse(col) { "" }
                    MarkdownInlineText(
                        raw = cellText,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        textColor = textColor,
                        inlineCodeBg = inlineCodeBg,
                        inlineCodeFg = inlineCodeFg,
                        linkColor = linkColor,
                        appendCursor = false,
                        cursorAlpha = 0f,
                        modifier = Modifier
                            .width(152.dp)
                            .padding(horizontal = 10.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Body rows
            rows.forEachIndexed { rowIdx, row ->
                Row(modifier = Modifier.padding(vertical = 8.dp)) {
                    for (col in 0 until columnCount) {
                        val cellText = row.getOrElse(col) { "" }
                        MarkdownInlineText(
                            raw = cellText,
                            style = MaterialTheme.typography.bodySmall,
                            textColor = textColor,
                            inlineCodeBg = inlineCodeBg,
                            inlineCodeFg = inlineCodeFg,
                            linkColor = linkColor,
                            appendCursor = false,
                            cursorAlpha = 0f,
                            modifier = Modifier
                                .width(152.dp)
                                .padding(horizontal = 10.dp)
                        )
                    }
                }
                if (rowIdx < rows.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun MarkdownInlineText(
    raw: String,
    style: TextStyle,
    textColor: Color,
    inlineCodeBg: Color,
    inlineCodeFg: Color,
    linkColor: Color,
    appendCursor: Boolean,
    cursorAlpha: Float,
    modifier: Modifier = Modifier
) {
    val cursorColor = MaterialTheme.colorScheme.secondary
    val annotated = remember(raw, inlineCodeBg, inlineCodeFg, linkColor, appendCursor, cursorAlpha) {
        buildInlineAnnotatedString(
            raw = raw,
            inlineCodeBg = inlineCodeBg,
            inlineCodeFg = inlineCodeFg,
            linkColor = linkColor,
            appendCursor = appendCursor,
            cursorColor = cursorColor.copy(alpha = cursorAlpha.coerceIn(0f, 1f))
        )
    }
    Text(
        text = annotated,
        style = style.copy(color = textColor),
        modifier = modifier
    )
}

private val INLINE_TOKEN_REGEX = Regex(
    """(\[([^\]]+)\]\((https?://[^\s)]+)\)|`([^`]+)`|\*\*([^*]+)\*\*|~~([^~]+)~~|\*([^*]+)\*)"""
)

private fun buildInlineAnnotatedString(
    raw: String,
    inlineCodeBg: Color,
    inlineCodeFg: Color,
    linkColor: Color,
    appendCursor: Boolean,
    cursorColor: Color
): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    INLINE_TOKEN_REGEX.findAll(raw).forEach { match ->
        val start = match.range.first
        if (start > cursor) {
            append(raw.substring(cursor, start))
        }

        val linkLabel = match.groups[2]?.value
        val linkUrl = match.groups[3]?.value
        val inlineCode = match.groups[4]?.value
        val bold = match.groups[5]?.value
        val strike = match.groups[6]?.value
        val italic = match.groups[7]?.value

        when {
            linkLabel != null && linkUrl != null -> {
                withLink(
                    LinkAnnotation.Url(
                        url = linkUrl,
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = linkColor,
                                fontWeight = FontWeight.Medium,
                                textDecoration = TextDecoration.Underline
                            )
                        )
                    )
                ) {
                    append(linkLabel)
                }
            }

            inlineCode != null -> {
                pushStyle(
                    SpanStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 13.sp,
                        background = inlineCodeBg,
                        color = inlineCodeFg
                    )
                )
                append(" $inlineCode ")
                pop()
            }

            bold != null -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                append(bold)
                pop()
            }

            strike != null -> {
                pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
                append(strike)
                pop()
            }

            italic != null -> {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                append(italic)
                pop()
            }
        }

        cursor = match.range.last + 1
    }

    if (cursor < raw.length) {
        append(raw.substring(cursor))
    }

    if (appendCursor) {
        pushStyle(SpanStyle(color = cursorColor, fontWeight = FontWeight.Bold))
        append(" ▍")
        pop()
    }
}

private val HEADING_REGEX = Regex("""^(#{1,4})\s+(.+)$""")
private val ORDERED_ITEM_REGEX = Regex("""^\s*(\d+)\.\s+(.+)$""")
private val BULLET_ITEM_REGEX = Regex("""^\s*[-*•]\s+(.+)$""")
private val TABLE_SEPARATOR_REGEX = Regex("""^\s*\|?(\s*:?-{2,}:?\s*\|)+\s*:?-{2,}:?\s*\|?\s*$""")

private fun parseMarkdownBlocks(input: String): List<MarkdownBlock> {
    val lines = input.replace("\r\n", "\n").split("\n")
    val blocks = mutableListOf<MarkdownBlock>()
    var i = 0

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        if (trimmed.isEmpty()) {
            i++
            continue
        }

        // Fenced code block (supports unclosed fences during active streaming)
        if (trimmed.startsWith("```")) {
            val lang = trimmed.removePrefix("```").trim()
            val codeLines = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                codeLines.add(lines[i])
                i++
            }
            if (i < lines.size && lines[i].trim().startsWith("```")) {
                i++
            }
            blocks.add(MarkdownBlock.CodeBlock(language = lang, code = codeLines.joinToString("\n")))
            continue
        }

        // Horizontal rule
        if (trimmed == "---" || trimmed == "***" || trimmed == "___") {
            blocks.add(MarkdownBlock.HorizontalRule)
            i++
            continue
        }

        // Heading
        val headingMatch = HEADING_REGEX.matchEntire(trimmed)
        if (headingMatch != null) {
            blocks.add(
                MarkdownBlock.Heading(
                    level = headingMatch.groupValues[1].length,
                    text = headingMatch.groupValues[2].trim()
                )
            )
            i++
            continue
        }

        // Markdown table
        if (trimmed.contains("|") && i + 1 < lines.size && TABLE_SEPARATOR_REGEX.matches(lines[i + 1])) {
            val headers = splitTableRow(trimmed)
            i += 2
            val rows = mutableListOf<List<String>>()
            while (i < lines.size && lines[i].trim().contains("|") && lines[i].trim().isNotEmpty()) {
                rows.add(splitTableRow(lines[i].trim()))
                i++
            }
            blocks.add(MarkdownBlock.Table(headers = headers, rows = rows))
            continue
        }

        // Blockquote
        if (trimmed.startsWith(">")) {
            val quoteLines = mutableListOf<String>()
            while (i < lines.size && lines[i].trim().startsWith(">")) {
                quoteLines.add(lines[i].trim().removePrefix(">").trim())
                i++
            }
            blocks.add(MarkdownBlock.BlockQuote(quoteLines.joinToString("\n")))
            continue
        }

        // Bullet list
        if (BULLET_ITEM_REGEX.matches(line)) {
            val items = mutableListOf<String>()
            while (i < lines.size) {
                val match = BULLET_ITEM_REGEX.matchEntire(lines[i]) ?: break
                items.add(match.groupValues[1].trim())
                i++
            }
            blocks.add(MarkdownBlock.BulletList(items))
            continue
        }

        // Ordered list
        if (ORDERED_ITEM_REGEX.matches(line)) {
            val items = mutableListOf<Pair<String, String>>()
            while (i < lines.size) {
                val match = ORDERED_ITEM_REGEX.matchEntire(lines[i]) ?: break
                items.add(match.groupValues[1] to match.groupValues[2].trim())
                i++
            }
            blocks.add(MarkdownBlock.OrderedList(items))
            continue
        }

        // Regular paragraph (group contiguous plain lines)
        val paragraphLines = mutableListOf<String>()
        while (i < lines.size) {
            val current = lines[i]
            val currentTrim = current.trim()
            if (currentTrim.isEmpty() ||
                currentTrim.startsWith("```") ||
                currentTrim.startsWith(">") ||
                currentTrim == "---" ||
                currentTrim == "***" ||
                HEADING_REGEX.matches(currentTrim) ||
                BULLET_ITEM_REGEX.matches(current) ||
                ORDERED_ITEM_REGEX.matches(current) ||
                (currentTrim.contains("|") && i + 1 < lines.size && TABLE_SEPARATOR_REGEX.matches(lines[i + 1]))
            ) {
                break
            }
            paragraphLines.add(currentTrim)
            i++
        }
        if (paragraphLines.isNotEmpty()) {
            blocks.add(MarkdownBlock.Paragraph(paragraphLines.joinToString("\n")))
        }
    }

    return blocks
}

private fun splitTableRow(row: String): List<String> {
    return row
        .trim()
        .removePrefix("|")
        .removeSuffix("|")
        .split("|")
        .map { it.trim() }
}
