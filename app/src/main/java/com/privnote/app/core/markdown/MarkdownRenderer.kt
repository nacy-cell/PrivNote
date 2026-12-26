package com.privnote.app.core.markdown

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.commonmark.ext.gfm.strikethrough.Strikethrough
import org.commonmark.ext.gfm.tables.TableBlock
import org.commonmark.ext.gfm.tables.TableBody
import org.commonmark.ext.gfm.tables.TableCell
import org.commonmark.ext.gfm.tables.TableHead
import org.commonmark.ext.gfm.tables.TableRow
import org.commonmark.ext.task.list.items.TaskListItemMarker
import org.commonmark.node.BlockQuote
import org.commonmark.node.BulletList
import org.commonmark.node.Code
import org.commonmark.node.Emphasis
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Heading
import org.commonmark.node.HtmlBlock
import org.commonmark.node.HtmlInline
import org.commonmark.node.Image
import org.commonmark.node.IndentedCodeBlock
import org.commonmark.node.Link
import org.commonmark.node.ListItem
import org.commonmark.node.Node
import org.commonmark.node.OrderedList
import org.commonmark.node.Paragraph
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.StrongEmphasis
import org.commonmark.node.Text
import org.commonmark.node.ThematicBreak

private data class MarkdownPalette(
    val codeBackground: Color,
    val codeText: Color,
    val link: Color,
    val quoteBar: Color,
    val muted: Color,
    val divider: Color,
    val tableBorder: Color,
    val onSurface: Color,
    val primary: Color,
)

@Composable
fun MarkdownView(markdown: String, modifier: Modifier = Modifier) {
    val document = remember(markdown) { MarkdownParser.parse(markdown) }
    val colors = MaterialTheme.colorScheme
    val palette = MarkdownPalette(
        codeBackground = colors.surfaceVariant,
        codeText = colors.onSurfaceVariant,
        link = colors.primary,
        quoteBar = colors.primary.copy(alpha = 0.6f),
        muted = colors.onSurfaceVariant,
        divider = colors.outlineVariant,
        tableBorder = colors.outlineVariant,
        onSurface = colors.onSurface,
        primary = colors.primary,
    )
    Column(modifier = modifier) {
        for (node in document.children()) {
            BlockView(node, palette)
        }
    }
}

@Composable
private fun BlockView(node: Node, palette: MarkdownPalette) {
    when (node) {
        is Heading -> HeadingView(node, palette)
        is Paragraph -> ParagraphView(node, palette)
        is BulletList -> ListView(node, palette, ordered = false)
        is OrderedList -> ListView(node, palette, ordered = true)
        is FencedCodeBlock -> CodeBlockView(node.literal.orEmpty().trimEnd('\n'), palette)
        is IndentedCodeBlock -> CodeBlockView(node.literal.orEmpty().trimEnd('\n'), palette)
        is BlockQuote -> QuoteView(node, palette)
        is ThematicBreak -> HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp),
            color = palette.divider,
        )
        is HtmlBlock -> CodeBlockView(node.literal.orEmpty().trimEnd('\n'), palette)
        is TableBlock -> TableView(node, palette)
        else -> if (node.firstChild != null) {
            Column {
                for (child in node.children()) BlockView(child, palette)
            }
        }
    }
}

@Composable
private fun HeadingView(node: Heading, palette: MarkdownPalette) {
    val style: TextStyle = when (node.level) {
        1 -> MaterialTheme.typography.headlineMedium
        2 -> MaterialTheme.typography.headlineSmall
        3 -> MaterialTheme.typography.titleLarge
        4 -> MaterialTheme.typography.titleMedium
        5 -> MaterialTheme.typography.titleSmall
        else -> MaterialTheme.typography.bodyLarge
    }
    Text(
        text = buildInline(node.children(), SpanStyle(color = palette.onSurface), palette),
        style = style.copy(fontWeight = FontWeight.Bold, color = palette.onSurface),
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
}

@Composable
private fun ParagraphView(node: Paragraph, palette: MarkdownPalette) {
    Text(
        text = buildInline(node.children(), SpanStyle(color = palette.onSurface), palette),
        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp),
        modifier = Modifier.padding(vertical = 4.dp),
    )
}

@Composable
private fun ListView(node: Node, palette: MarkdownPalette, ordered: Boolean) {
    val start = (node as? OrderedList)?.markerStartNumber ?: 1
    Column(modifier = Modifier.padding(vertical = 2.dp)) {
        var index = 0
        for (child in node.children()) {
            if (child is ListItem) {
                val marker = if (ordered) "${start + index}." else "•"
                ListItemView(child, marker, palette)
                index++
            }
        }
    }
}

@Composable
private fun ListItemView(item: ListItem, marker: String, palette: MarkdownPalette) {
    val task = item.firstChild as? TaskListItemMarker
    if (task != null) {
        Row(
            modifier = Modifier.padding(vertical = 2.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = if (task.isChecked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                contentDescription = null,
                tint = if (task.isChecked) palette.primary else palette.muted,
                modifier = Modifier
                    .padding(top = 3.dp)
                    .size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                item.children().drop(1).forEach { BlockView(it, palette) }
            }
        }
    } else {
        Row(modifier = Modifier.padding(vertical = 2.dp)) {
            Text(
                text = marker,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.muted,
                modifier = Modifier.widthIn(min = 22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                item.children().forEach { BlockView(it, palette) }
            }
        }
    }
}

@Composable
private fun QuoteView(node: BlockQuote, palette: MarkdownPalette) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .height(IntrinsicSize.Min),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(palette.quoteBar, RoundedCornerShape(2.dp)),
        )
        Column(modifier = Modifier.padding(start = 12.dp)) {
            node.children().forEach { BlockView(it, palette) }
        }
    }
}

@Composable
private fun CodeBlockView(code: String, palette: MarkdownPalette) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .background(palette.codeBackground, RoundedCornerShape(8.dp))
            .horizontalScroll(rememberScrollState())
            .padding(12.dp),
    ) {
        Text(
            text = code,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = palette.codeText,
        )
    }
}

@Composable
private fun TableView(table: TableBlock, palette: MarkdownPalette) {
    val headRows = table.children()
        .filterIsInstance<TableHead>()
        .flatMap { it.children().filterIsInstance<TableRow>() }
    val bodyRows = table.children()
        .filterIsInstance<TableBody>()
        .flatMap { it.children().filterIsInstance<TableRow>() }
    val rows = headRows + bodyRows
    val columns = rows.maxOfOrNull { it.children().filterIsInstance<TableCell>().size } ?: 1
    val cellWidth = 140.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .horizontalScroll(rememberScrollState()),
    ) {
        Column(modifier = Modifier.width(cellWidth * columns.coerceAtLeast(1))) {
            rows.forEachIndexed { index, row ->
                val header = index < headRows.size
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (header) palette.codeBackground else Color.Transparent),
                ) {
                    row.children().filterIsInstance<TableCell>().forEach { cell ->
                        Text(
                            text = buildInline(cell.children(), SpanStyle(color = palette.onSurface), palette),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (header) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier
                                .width(cellWidth)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        )
                    }
                }
                HorizontalDivider(color = palette.tableBorder)
            }
        }
    }
}

private fun buildInline(
    nodes: List<Node>,
    base: SpanStyle,
    palette: MarkdownPalette,
): AnnotatedString = buildAnnotatedString {
    appendInline(nodes, base, palette)
}

private fun AnnotatedString.Builder.appendInline(
    nodes: List<Node>,
    style: SpanStyle,
    palette: MarkdownPalette,
) {
    for (node in nodes) {
        when (node) {
            is Text -> withStyle(style) { append(node.literal.orEmpty()) }
            is Emphasis -> appendInline(
                node.children(),
                style.merge(SpanStyle(fontStyle = FontStyle.Italic)),
                palette,
            )
            is StrongEmphasis -> appendInline(
                node.children(),
                style.merge(SpanStyle(fontWeight = FontWeight.Bold)),
                palette,
            )
            is Strikethrough -> appendInline(
                node.children(),
                style.merge(SpanStyle(textDecoration = TextDecoration.LineThrough)),
                palette,
            )
            is Code -> withStyle(
                style.merge(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = palette.codeBackground,
                        fontSize = 14.sp,
                    ),
                ),
            ) { append(node.literal.orEmpty()) }
            is Link -> appendInline(
                node.children(),
                style.merge(SpanStyle(color = palette.link, textDecoration = TextDecoration.Underline)),
                palette,
            )
            is Image -> withStyle(style.merge(SpanStyle(color = palette.muted))) {
                append("[图片: ${plainText(node.children())}]")
            }
            is SoftLineBreak -> append("\n")
            is HardLineBreak -> append("\n")
            is HtmlInline -> withStyle(style.merge(SpanStyle(color = palette.muted))) { append(node.literal.orEmpty()) }
            else -> appendInline(node.children(), style, palette)
        }
    }
}

private fun plainText(nodes: List<Node>): String = buildString {
    for (node in nodes) {
        when (node) {
            is Text -> append(node.literal.orEmpty())
            is Code -> append(node.literal.orEmpty())
            else -> append(plainText(node.children()))
        }
    }
}
