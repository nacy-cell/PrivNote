package com.privnote.app.core.data

import com.privnote.app.core.markdown.MarkdownParser
import com.privnote.app.core.model.Note
import org.commonmark.ext.autolink.AutolinkExtension
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.ext.task.list.items.TaskListItemsExtension
import org.commonmark.node.Image
import org.commonmark.renderer.html.AttributeProvider
import org.commonmark.renderer.html.HtmlRenderer
import java.io.File
import java.util.Base64
import java.util.Locale

class NoteHtmlExporter(private val store: FileNoteStore) {
    fun render(note: Note): String {
        val document = MarkdownParser.parse(note.content)
        val renderer = HtmlRenderer.builder()
            .extensions(
                listOf(
                    TablesExtension.create(),
                    StrikethroughExtension.create(),
                    TaskListItemsExtension.create(),
                    AutolinkExtension.create(),
                ),
            )
            .escapeHtml(true)
            .attributeProviderFactory {
                AttributeProvider { node, tagName, attributes ->
                    if (node is Image && tagName == "img") {
                        val file = store.resolveLocalReference(note, node.destination.orEmpty())
                        if (file != null) {
                            embedImage(file)?.let { attributes.put("src", it) }
                        }
                    }
                }
            }
            .build()
        val body = renderer.render(document)
        return documentHtml(note.meta.title, body)
    }

    private fun embedImage(file: File): String? {
        if (!file.isFile || file.length() > MAX_EMBED_BYTES) return null
        return runCatching {
            val mime = when (file.extension.lowercase(Locale.ROOT)) {
                "png" -> "image/png"
                "jpg", "jpeg" -> "image/jpeg"
                "webp" -> "image/webp"
                "gif" -> "image/gif"
                "bmp" -> "image/bmp"
                else -> return null
            }
            val encoded = Base64.getEncoder().encodeToString(file.readBytes())
            "data:$mime;base64,$encoded"
        }.getOrNull()
    }

    private fun documentHtml(title: String, body: String): String {
        val safeTitle = escapeHtml(title.ifBlank { "未命名笔记" })
        return """
            <!DOCTYPE html>
            <html lang="zh-CN">
            <head>
            <meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <title>$safeTitle</title>
            <style>
            body { margin: 0; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Noto Sans CJK SC", "PingFang SC", sans-serif; line-height: 1.7; color: #1f2328; background: #ffffff; }
            .markdown-body { max-width: 760px; margin: 0 auto; padding: 32px 20px 64px; }
            h1, h2, h3, h4, h5, h6 { line-height: 1.3; margin: 1.4em 0 0.6em; }
            h1, h2 { border-bottom: 1px solid #e5e7eb; padding-bottom: 0.3em; }
            p { margin: 0.8em 0; }
            a { color: #0969da; }
            code { font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; font-size: 0.9em; background: #f3f4f6; padding: 0.15em 0.35em; border-radius: 4px; }
            pre { background: #f3f4f6; padding: 12px 14px; border-radius: 8px; overflow-x: auto; }
            pre code { background: transparent; padding: 0; }
            blockquote { margin: 0.8em 0; padding: 0.2em 1em; color: #57606a; border-left: 4px solid #d0d7de; }
            table { border-collapse: collapse; margin: 1em 0; display: block; overflow-x: auto; }
            th, td { border: 1px solid #d0d7de; padding: 6px 12px; }
            th { background: #f6f8fa; }
            img { max-width: 100%; height: auto; border-radius: 6px; }
            hr { border: 0; border-top: 1px solid #e5e7eb; margin: 1.5em 0; }
            li { margin: 0.25em 0; }
            input[type="checkbox"] { margin-right: 0.4em; }
            </style>
            </head>
            <body>
            <article class="markdown-body">
            $body
            </article>
            </body>
            </html>
        """.trimIndent() + "\n"
    }

    private fun escapeHtml(text: String): String = buildString {
        for (c in text) {
            when (c) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(c)
            }
        }
    }

    companion object {
        private const val MAX_EMBED_BYTES = 10L * 1024 * 1024
    }
}
