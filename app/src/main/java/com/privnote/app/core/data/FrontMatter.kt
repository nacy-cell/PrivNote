package com.privnote.app.core.data

import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class FrontMatter(
    val id: String?,
    val title: String?,
    val created: Long?,
    val tags: List<String>,
    val pinned: Boolean,
)

data class ParsedMarkdown(
    val frontMatter: FrontMatter?,
    val body: String,
)

object FrontMatterCodec {
    private const val DELIMITER = "---"

    fun parse(raw: String): ParsedMarkdown {
        val normalized = raw.replace("\r\n", "\n").replace('\r', '\n')
        val lines = normalized.split("\n")
        if (lines.firstOrNull()?.trim() != DELIMITER) return ParsedMarkdown(null, normalized)
        val closeIndex = (1 until lines.size).firstOrNull { lines[it].trim() == DELIMITER }
            ?: return ParsedMarkdown(null, normalized)
        val frontLines = lines.subList(1, closeIndex)
        var rest = lines.subList(closeIndex + 1, lines.size)
        if (rest.firstOrNull() == "") rest = rest.subList(1, rest.size)
        val body = rest.joinToString("\n")
        return ParsedMarkdown(parseFrontMatter(frontLines), body)
    }

    fun render(frontMatter: FrontMatter, body: String): String {
        val sb = StringBuilder()
        sb.append(DELIMITER).append('\n')
        frontMatter.id?.let { sb.append("id: ").append(it).append('\n') }
        frontMatter.title?.let { sb.append("title: ").append(quoteIfNeeded(it)).append('\n') }
        frontMatter.created?.let { sb.append("created: ").append(formatTime(it)).append('\n') }
        sb.append("tags: [")
            .append(frontMatter.tags.joinToString(", ") { quoteIfNeeded(it) })
            .append("]\n")
        sb.append("pinned: ").append(frontMatter.pinned).append('\n')
        sb.append(DELIMITER).append('\n')
        if (body.isNotEmpty()) sb.append('\n').append(body)
        return sb.toString()
    }

    private fun parseFrontMatter(lines: List<String>): FrontMatter {
        var id: String? = null
        var title: String? = null
        var created: Long? = null
        var tagged = false
        val tags = mutableListOf<String>()
        var pinned = false
        var index = 0
        while (index < lines.size) {
            val line = lines[index]
            val trimmed = line.trim()
            index++
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            val colon = trimmed.indexOf(':')
            if (colon <= 0) continue
            val key = trimmed.substring(0, colon).trim()
            val value = trimmed.substring(colon + 1).trim()
            when (key) {
                "id" -> id = unquote(value).ifBlank { null }
                "title" -> title = unquote(value).ifBlank { null }
                "created" -> created = parseTime(unquote(value))
                "pinned" -> pinned = value.equals("true", ignoreCase = true)
                "tags" -> {
                    tagged = true
                    if (value.startsWith("[") && value.endsWith("]")) {
                        val inner = value.substring(1, value.length - 1).trim()
                        if (inner.isNotEmpty()) {
                            splitInlineList(inner).forEach(tags::add)
                        }
                    } else if (value.isNotEmpty()) {
                        tags.add(unquote(value))
                    } else {
                        while (index < lines.size) {
                            val next = lines[index].trim()
                            if (!next.startsWith("- ")) break
                            val item = unquote(next.removePrefix("- ").trim())
                            if (item.isNotEmpty()) tags.add(item)
                            index++
                        }
                    }
                }
            }
        }
        if (id == null && title == null && created == null && tags.isEmpty() && !pinned) {
            return FrontMatter(null, null, null, if (tagged) tags else emptyList(), false)
        }
        return FrontMatter(id, title, created, tags, pinned)
    }

    private fun splitInlineList(inner: String): List<String> {
        val items = mutableListOf<String>()
        val current = StringBuilder()
        var quote: Char? = null
        var escaping = false
        for (ch in inner) {
            when {
                escaping -> {
                    current.append(ch)
                    escaping = false
                }
                quote != null && ch == '\\' && quote == '"' -> {
                    current.append(ch)
                    escaping = true
                }
                quote != null && ch == quote -> {
                    current.append(ch)
                    quote = null
                }
                quote == null && (ch == '"' || ch == '\'') -> {
                    current.append(ch)
                    quote = ch
                }
                quote == null && ch == ',' -> {
                    val item = unquote(current.toString().trim())
                    if (item.isNotEmpty()) items.add(item)
                    current.clear()
                }
                else -> current.append(ch)
            }
        }
        val last = unquote(current.toString().trim())
        if (last.isNotEmpty()) items.add(last)
        return items
    }

    private fun quoteIfNeeded(value: String): String {
        val needsQuote = value.isBlank() || value.trim() != value ||
            value.any { it in ":#,[]{}&*!|>'\"%@`" } || value.startsWith("-")
        if (!needsQuote) return value
        val escaped = value.replace("\\", "\\\\").replace("\"", "\\\"")
        return "\"$escaped\""
    }

    private fun unquote(value: String): String {
        if (value.length >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            val inner = value.substring(1, value.length - 1)
            val sb = StringBuilder()
            var escaping = false
            for (ch in inner) {
                if (escaping) {
                    sb.append(ch)
                    escaping = false
                } else if (ch == '\\') {
                    escaping = true
                } else {
                    sb.append(ch)
                }
            }
            return sb.toString()
        }
        if (value.length >= 2 && value.startsWith("'") && value.endsWith("'")) {
            return value.substring(1, value.length - 1).replace("''", "'")
        }
        return value
    }

    private fun formatTime(epochMillis: Long): String =
        OffsetDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneId.systemDefault())
            .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

    private fun parseTime(value: String): Long? = runCatching {
        OffsetDateTime.parse(value).toInstant().toEpochMilli()
    }.recoverCatching {
        Instant.parse(value).toEpochMilli()
    }.getOrNull()
}
