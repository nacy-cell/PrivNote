package com.privnote.app.core.markdown

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.WrapText
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import java.io.File

private const val MAX_IMAGE_DIMENSION = 1600

private data class MarkdownPalette(
    val codeBackground: Color,
    val codeText: Color,
    val codeKeyword: Color,
    val codeString: Color,
    val codeComment: Color,
    val codeNumber: Color,
    val highlightBackground: Color,
    val highlightText: Color,
    val link: Color,
    val quoteBar: Color,
    val muted: Color,
    val divider: Color,
    val tableBorder: Color,
    val onSurface: Color,
    val primary: Color,
)

private class RenderContext(
    val palette: MarkdownPalette,
    val imageResolver: ((String) -> File?)?,
    val onToggleTask: ((Int) -> Unit)?,
    val onOpenLink: ((String) -> Unit)?,
    val highlightTerms: List<String>,
    val lineOffset: Int,
)

@Composable
fun MarkdownView(
    markdown: String,
    modifier: Modifier = Modifier,
    imageResolver: ((String) -> File?)? = null,
    onToggleTask: ((Int) -> Unit)? = null,
    onOpenLink: ((String) -> Unit)? = null,
    focusLine: Int = -1,
    highlightTerms: List<String> = emptyList(),
    lineOffset: Int = 0,
) {
    val document = remember(markdown) { MarkdownParser.parse(markdown) }
    val colors = MaterialTheme.colorScheme
    val palette = MarkdownPalette(
        codeBackground = colors.surfaceVariant,
        codeText = colors.onSurfaceVariant,
        codeKeyword = colors.primary,
        codeString = colors.tertiary,
        codeComment = colors.onSurfaceVariant.copy(alpha = 0.65f),
        codeNumber = colors.secondary,
        highlightBackground = colors.tertiaryContainer,
        highlightText = colors.onTertiaryContainer,
        link = colors.primary,
        quoteBar = colors.primary.copy(alpha = 0.6f),
        muted = colors.onSurfaceVariant,
        divider = colors.outlineVariant,
        tableBorder = colors.outlineVariant,
        onSurface = colors.onSurface,
        primary = colors.primary,
    )
    val context = RenderContext(palette, imageResolver, onToggleTask, onOpenLink, highlightTerms, lineOffset)
    val blocks = remember(document) { document.children() }
    val focusBlockIndex = remember(blocks, focusLine) {
        if (focusLine < 0) {
            -1
        } else {
            blocks.indexOfLast { node ->
                val start = node.sourceSpans.firstOrNull()?.lineIndex ?: -1
                start in 0..focusLine
            }
        }
    }
    Column(modifier = modifier) {
        blocks.forEachIndexed { index, node ->
            key(index) {
                if (index == focusBlockIndex) {
                    val requester = remember { BringIntoViewRequester() }
                    LaunchedEffect(focusBlockIndex) {
                        withFrameNanos { }
                        requester.bringIntoView()
                    }
                    Box(modifier = Modifier.bringIntoViewRequester(requester)) {
                        BlockView(node, context)
                    }
                } else {
                    BlockView(node, context)
                }
            }
        }
    }
}

@Composable
private fun BlockView(node: Node, ctx: RenderContext) {
    when (node) {
        is Heading -> HeadingView(node, ctx)
        is Paragraph -> {
            val onlyChild = node.children().singleOrNull()
            if (onlyChild is Image) {
                ImageBlockView(onlyChild, ctx)
            } else {
                ParagraphView(node, ctx)
            }
        }
        is BulletList -> ListView(node, ctx, ordered = false)
        is OrderedList -> ListView(node, ctx, ordered = true)
        is FencedCodeBlock -> CodeBlockView(node.literal.orEmpty().trimEnd('\n'), node.info, ctx.palette)
        is IndentedCodeBlock -> CodeBlockView(node.literal.orEmpty().trimEnd('\n'), null, ctx.palette)
        is BlockQuote -> QuoteView(node, ctx)
        is ThematicBreak -> HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp),
            color = ctx.palette.divider,
        )
        is HtmlBlock -> CodeBlockView(node.literal.orEmpty().trimEnd('\n'), null, ctx.palette)
        is TableBlock -> TableView(node, ctx)
        else -> if (node.firstChild != null) {
            Column {
                for (child in node.children()) BlockView(child, ctx)
            }
        }
    }
}

@Composable
private fun HeadingView(node: Heading, ctx: RenderContext) {
    val style: TextStyle = when (node.level) {
        1 -> MaterialTheme.typography.headlineMedium
        2 -> MaterialTheme.typography.headlineSmall
        3 -> MaterialTheme.typography.titleLarge
        4 -> MaterialTheme.typography.titleMedium
        5 -> MaterialTheme.typography.titleSmall
        else -> MaterialTheme.typography.bodyLarge
    }
    Text(
        text = buildInline(node.children(), SpanStyle(color = ctx.palette.onSurface), ctx),
        style = style.copy(fontWeight = FontWeight.Bold, color = ctx.palette.onSurface),
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
}

@Composable
private fun ParagraphView(node: Paragraph, ctx: RenderContext) {
    Text(
        text = buildInline(node.children(), SpanStyle(color = ctx.palette.onSurface), ctx),
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(vertical = 4.dp),
    )
}

@Composable
private fun ListView(node: Node, ctx: RenderContext, ordered: Boolean) {
    val start = (node as? OrderedList)?.markerStartNumber ?: 1
    Column(modifier = Modifier.padding(vertical = 2.dp)) {
        var index = 0
        for (child in node.children()) {
            if (child is ListItem) {
                val marker = if (ordered) "${start + index}." else "•"
                ListItemView(child, marker, ctx)
                index++
            }
        }
    }
}

@Composable
private fun ListItemView(item: ListItem, marker: String, ctx: RenderContext) {
    val task = item.firstChild as? TaskListItemMarker
    if (task != null) {
        val lineIndex = item.sourceSpans.firstOrNull()?.lineIndex ?: -1
        val toggle = ctx.onToggleTask
        val clickable = toggle != null && lineIndex >= 0
        val targetLine = if (lineIndex >= 0) lineIndex + ctx.lineOffset else -1
        Row(
            modifier = Modifier.padding(vertical = 2.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .then(
                        if (clickable) {
                            Modifier
                                .clip(CircleShape)
                                .clickable { toggle?.invoke(targetLine) }
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (task.isChecked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                    contentDescription = when {
                        !clickable -> null
                        task.isChecked -> "已完成，点击取消"
                        else -> "未完成，点击勾选"
                    },
                    tint = if (task.isChecked) ctx.palette.primary else ctx.palette.muted,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                item.children().drop(1).forEach { BlockView(it, ctx) }
            }
        }
    } else {
        Row(modifier = Modifier.padding(vertical = 2.dp)) {
            Text(
                text = marker,
                style = MaterialTheme.typography.bodyLarge,
                color = ctx.palette.muted,
                modifier = Modifier.widthIn(min = 22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                item.children().forEach { BlockView(it, ctx) }
            }
        }
    }
}

@Composable
private fun QuoteView(node: BlockQuote, ctx: RenderContext) {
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
                .background(ctx.palette.quoteBar, RoundedCornerShape(2.dp)),
        )
        Column(modifier = Modifier.padding(start = 12.dp)) {
            node.children().forEach { BlockView(it, ctx) }
        }
    }
}

@Composable
private fun ImageBlockView(image: Image, ctx: RenderContext) {
    val alt = plainText(image.children())
    val destination = image.destination.orEmpty()
    val file = remember(destination, ctx.imageResolver) { ctx.imageResolver?.invoke(destination) }
    val bitmap by produceState<ImageBitmap?>(initialValue = null, file?.absolutePath) {
        value = if (file == null) null else withContext(Dispatchers.IO) { decodeImage(file) }
    }
    var expanded by remember { mutableStateOf(false) }
    val loaded = bitmap
    if (loaded != null) {
        Image(
            bitmap = loaded,
            contentDescription = alt.ifBlank { "图片" },
            contentScale = ContentScale.FillWidth,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable { expanded = true },
        )
        if (expanded) {
            Dialog(
                onDismissRequest = { expanded = false },
                properties = DialogProperties(usePlatformDefaultWidth = false),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .clickable { expanded = false },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = loaded,
                        contentDescription = alt.ifBlank { "图片" },
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                    )
                }
            }
        }
    } else {
        Text(
            text = "[图片: ${alt.ifBlank { destination }}]",
            style = MaterialTheme.typography.bodyMedium,
            color = ctx.palette.muted,
            modifier = Modifier.padding(vertical = 4.dp),
        )
    }
}

private fun decodeImage(file: File): ImageBitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > MAX_IMAGE_DIMENSION ||
            bounds.outHeight / sampleSize > MAX_IMAGE_DIMENSION
        ) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        BitmapFactory.decodeFile(file.absolutePath, options)?.asImageBitmap()
    }.getOrNull()
}

@Composable
private fun CodeBlockView(code: String, language: String?, palette: MarkdownPalette) {
    val context = LocalContext.current
    var wrap by remember(code) { mutableStateOf(false) }
    val highlighted = remember(code, language, palette.codeKeyword, palette.codeString, palette.codeComment, palette.codeNumber) {
        highlightCode(code, language, palette)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .background(palette.codeBackground, RoundedCornerShape(8.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = language?.trim()?.substringBefore(' ')?.takeIf { it.isNotBlank() } ?: "代码",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = { copyCode(context, code) },
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "复制代码",
                    tint = palette.muted,
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(
                onClick = { wrap = !wrap },
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.WrapText,
                    contentDescription = if (wrap) "取消自动换行" else "自动换行",
                    tint = if (wrap) palette.primary else palette.muted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Text(
            text = highlighted,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = palette.codeText,
            softWrap = wrap,
            modifier = if (wrap) {
                Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
            } else {
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
            },
        )
    }
}

private fun highlightCode(code: String, language: String?, palette: MarkdownPalette): AnnotatedString {
    val spans = CodeHighlighter.highlight(code, language)
    if (spans.isEmpty()) return AnnotatedString(code)
    return buildAnnotatedString {
        append(code)
        for (span in spans) {
            val color = when (span.kind) {
                CodeHighlighter.Kind.Keyword -> palette.codeKeyword
                CodeHighlighter.Kind.String -> palette.codeString
                CodeHighlighter.Kind.Comment -> palette.codeComment
                CodeHighlighter.Kind.Number -> palette.codeNumber
            }
            addStyle(SpanStyle(color = color), span.start, span.end)
        }
    }
}

private fun copyCode(context: Context, code: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    manager.setPrimaryClip(ClipData.newPlainText("代码", code))
    Toast.makeText(context, "已复制代码", Toast.LENGTH_SHORT).show()
}

@Composable
private fun TableView(table: TableBlock, ctx: RenderContext) {
    val palette = ctx.palette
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
                            text = buildInline(cell.children(), SpanStyle(color = palette.onSurface), ctx),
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
    ctx: RenderContext,
): AnnotatedString = buildAnnotatedString {
    appendInline(nodes, base, ctx)
}

@OptIn(ExperimentalTextApi::class)
private fun AnnotatedString.Builder.appendInline(
    nodes: List<Node>,
    style: SpanStyle,
    ctx: RenderContext,
) {
    val palette = ctx.palette
    for (node in nodes) {
        when (node) {
            is Text -> appendHighlighted(node.literal.orEmpty(), style, ctx)
            is Emphasis -> appendInline(
                node.children(),
                style.merge(SpanStyle(fontStyle = FontStyle.Italic)),
                ctx,
            )
            is StrongEmphasis -> appendInline(
                node.children(),
                style.merge(SpanStyle(fontWeight = FontWeight.Bold)),
                ctx,
            )
            is Strikethrough -> appendInline(
                node.children(),
                style.merge(SpanStyle(textDecoration = TextDecoration.LineThrough)),
                ctx,
            )
            is Code -> appendHighlighted(
                node.literal.orEmpty(),
                style.merge(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = palette.codeBackground,
                        fontSize = 14.sp,
                    ),
                ),
                ctx,
            )
            is Link -> {
                val destination = node.destination.orEmpty()
                val linkStyle = style.merge(SpanStyle(color = palette.link, textDecoration = TextDecoration.Underline))
                val open = ctx.onOpenLink
                if (open != null && destination.isNotBlank()) {
                    val annotation = LinkAnnotation.Clickable(
                        tag = destination,
                        styles = TextLinkStyles(style = linkStyle),
                        linkInteractionListener = { open(destination) },
                    )
                    withLink(annotation) {
                        appendInline(node.children(), linkStyle, ctx)
                    }
                } else {
                    appendInline(node.children(), linkStyle, ctx)
                }
            }
            is Image -> withStyle(style.merge(SpanStyle(color = palette.muted))) {
                append("[图片: ${plainText(node.children())}]")
            }
            is SoftLineBreak -> append("\n")
            is HardLineBreak -> append("\n")
            is HtmlInline -> withStyle(style.merge(SpanStyle(color = palette.muted))) { append(node.literal.orEmpty()) }
            else -> appendInline(node.children(), style, ctx)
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

private fun AnnotatedString.Builder.appendHighlighted(text: String, style: SpanStyle, ctx: RenderContext) {
    val terms = ctx.highlightTerms.filter { it.isNotEmpty() }
    if (text.isEmpty() || terms.isEmpty()) {
        withStyle(style) { append(text) }
        return
    }
    val ranges = highlightRanges(text.lowercase(), terms.map { it.lowercase() })
    if (ranges.isEmpty()) {
        withStyle(style) { append(text) }
        return
    }
    val highlightStyle = style.merge(
        SpanStyle(
            background = ctx.palette.highlightBackground,
            color = ctx.palette.highlightText,
        ),
    )
    var cursor = 0
    for (range in ranges) {
        if (range.first < cursor) continue
        if (range.first > cursor) {
            withStyle(style) { append(text.substring(cursor, range.first)) }
        }
        withStyle(highlightStyle) { append(text.substring(range.first, range.last + 1)) }
        cursor = range.last + 1
    }
    if (cursor < text.length) {
        withStyle(style) { append(text.substring(cursor)) }
    }
}

private fun highlightRanges(lower: String, terms: List<String>): List<IntRange> {
    val ranges = mutableListOf<IntRange>()
    for (term in terms) {
        if (term.isEmpty()) continue
        var index = lower.indexOf(term)
        while (index >= 0) {
            ranges.add(index until index + term.length)
            index = lower.indexOf(term, index + term.length)
        }
    }
    return ranges.sortedWith(compareBy<IntRange> { it.first }.thenByDescending { it.last })
}
