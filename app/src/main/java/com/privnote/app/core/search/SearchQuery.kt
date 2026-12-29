package com.privnote.app.core.search

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class TimeRange(val from: Long?, val to: Long?)

data class SearchQuery(
    val keywords: List<String>,
    val phrases: List<String>,
    val orderedTerms: List<String>,
    val tags: List<String>,
    val folders: List<String>,
    val timeRange: TimeRange?,
    val labels: List<String>,
) {
    val searchTerms: List<String>
        get() = orderedTerms

    val semanticText: String
        get() = orderedTerms.joinToString(" ")

    val isEmpty: Boolean
        get() = orderedTerms.isEmpty() && tags.isEmpty() && folders.isEmpty() && timeRange == null
}

object SearchQueryParser {
    private val relativePattern = Regex("^(?:最近|近)([0-9一二两三四五六七八九十]+)(天|日|周|个月|月)$")
    private val relativeSplitPattern = Regex("^(?:最近|近)$")
    private val relativeBonusPattern = Regex("^([0-9一二两三四五六七八九十]+)(天|日|周|个月|月)$")
    private val numberPattern = Regex("^[0-9一二两三四五六七八九十]+$")
    private val cjkNumbers = mapOf(
        '一' to 1,
        '二' to 2,
        '两' to 2,
        '三' to 3,
        '四' to 4,
        '五' to 5,
        '六' to 6,
        '七' to 7,
        '八' to 8,
        '九' to 9,
        '十' to 10,
    )

    private enum class Kind { Word, Phrase }

    private data class Token(val text: String, val kind: Kind)

    private data class TimeMatch(val range: TimeRange, val label: String, val consumed: Int)

    fun parse(raw: String, now: Long, zone: ZoneId = ZoneId.systemDefault()): SearchQuery {
        val tokens = tokenize(raw)
        val keywords = mutableListOf<String>()
        val phrases = mutableListOf<String>()
        val orderedTerms = mutableListOf<String>()
        val tags = mutableListOf<String>()
        val folders = mutableListOf<String>()
        var timeRange: TimeRange? = null
        var timeLabel: String? = null
        var index = 0
        while (index < tokens.size) {
            val token = tokens[index]
            when {
                token.kind == Kind.Phrase -> {
                    tokens[index].text.trim().takeIf { it.isNotEmpty() }?.let {
                        phrases.add(it)
                        orderedTerms.add(it)
                    }
                }
                token.text.startsWith("tag:", ignoreCase = true) -> {
                    val value = cleanFilterValue(token.text.substring(4)).trimStart('#')
                    if (value.isNotEmpty()) tags.add(value)
                }
                token.text.startsWith("folder:", ignoreCase = true) -> {
                    val value = cleanFilterValue(token.text.substring(7)).trim('/')
                    if (value.isNotEmpty()) folders.add(value)
                }
                else -> {
                    val time = parseTime(tokens, index, now, zone)
                    if (time != null) {
                        if (timeRange == null) {
                            timeRange = time.range
                            timeLabel = time.label
                        }
                        index += time.consumed
                        continue
                    }
                    keywords.add(token.text)
                    orderedTerms.add(token.text)
                }
            }
            index++
        }
        val labels = buildList {
            tags.forEach { add("标签 #$it") }
            folders.forEach { add("文件夹 $it") }
            timeLabel?.let { add(it) }
        }
        return SearchQuery(
            keywords = keywords,
            phrases = phrases,
            orderedTerms = orderedTerms,
            tags = tags.distinct(),
            folders = folders.distinct(),
            timeRange = timeRange,
            labels = labels,
        )
    }

    private fun cleanFilterValue(raw: String): String =
        raw.trim().trim('"', '“', '”', '\'').trim()

    private fun tokenize(raw: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var index = 0
        val length = raw.length
        while (index < length) {
            while (index < length && raw[index].isWhitespace()) index++
            if (index >= length) break
            val current = raw[index]
            if (current == '"' || current == '“') {
                val close = if (current == '“') '”' else '"'
                val end = raw.indexOf(close, index + 1)
                if (end < 0) {
                    val text = raw.substring(index + 1).trim()
                    if (text.isNotEmpty()) tokens.add(Token(text, Kind.Phrase))
                    break
                }
                val text = raw.substring(index + 1, end).trim()
                if (text.isNotEmpty()) tokens.add(Token(text, Kind.Phrase))
                index = end + 1
            } else {
                val builder = StringBuilder()
                while (index < length && !raw[index].isWhitespace()) {
                    val c = raw[index]
                    if (c == '"' || c == '“') {
                        val close = if (c == '“') '”' else '"'
                        val end = raw.indexOf(close, index + 1)
                        if (end < 0) {
                            builder.append(raw, index + 1, length)
                            index = length
                        } else {
                            builder.append(raw, index + 1, end)
                            index = end + 1
                        }
                    } else {
                        builder.append(c)
                        index++
                    }
                }
                tokens.add(Token(builder.toString(), Kind.Word))
            }
        }
        return tokens
    }

    private fun parseTime(tokens: List<Token>, index: Int, now: Long, zone: ZoneId): TimeMatch? {
        val token = tokens[index]
        if (token.kind != Kind.Word) return null
        val word = token.text
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        when (word) {
            "今天" -> return TimeMatch(dayRange(today, today, zone), "时间 今天", 1)
            "昨天" -> return TimeMatch(
                dayRange(today.minusDays(1), today.minusDays(1), zone),
                "时间 昨天",
                1,
            )
            "前天" -> return TimeMatch(
                dayRange(today.minusDays(2), today.minusDays(2), zone),
                "时间 前天",
                1,
            )
            "本周", "这周" -> {
                val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                return TimeMatch(TimeRange(startOf(monday, zone), endOf(today, zone)), "时间 本周", 1)
            }
            "上周" -> {
                val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val lastMonday = monday.minusWeeks(1)
                return TimeMatch(TimeRange(startOf(lastMonday, zone), startOf(monday, zone)), "时间 上周", 1)
            }
            "本月", "这个月" -> {
                val first = today.withDayOfMonth(1)
                return TimeMatch(TimeRange(startOf(first, zone), endOf(today, zone)), "时间 本月", 1)
            }
            "上个月" -> {
                val firstThisMonth = today.withDayOfMonth(1)
                val firstLastMonth = firstThisMonth.minusMonths(1)
                return TimeMatch(
                    TimeRange(startOf(firstLastMonth, zone), startOf(firstThisMonth, zone)),
                    "时间 上个月",
                    1,
                )
            }
        }
        relativePattern.matchEntire(word)?.let { match ->
            val count = parseNumber(match.groupValues[1]) ?: return@let
            val unit = match.groupValues[2]
            return buildRelativeRange(count, unit, today, zone).copy(consumed = 1)
        }
        if (relativeSplitPattern.matches(word) && index + 1 < tokens.size) {
            val next = tokens[index + 1]
            if (next.kind != Kind.Word) return null
            relativeBonusPattern.matchEntire(next.text)?.let { match ->
                val count = parseNumber(match.groupValues[1]) ?: return@let
                return buildRelativeRange(count, match.groupValues[2], today, zone).copy(consumed = 2)
            }
            if (numberPattern.matches(next.text) && index + 2 < tokens.size) {
                val unitToken = tokens[index + 2]
                if (unitToken.kind == Kind.Word && unitToken.text in RELATIVE_UNITS) {
                    val count = parseNumber(next.text) ?: return null
                    return buildRelativeRange(count, unitToken.text, today, zone).copy(consumed = 3)
                }
            }
        }
        return null
    }

    private fun buildRelativeRange(count: Int, unit: String, today: LocalDate, zone: ZoneId): TimeMatch {
        val safe = count.coerceIn(1, 3650)
        val startDate = when (unit) {
            "天", "日" -> today.minusDays((safe - 1).toLong())
            "周" -> today.minusDays(safe.toLong() * 7 - 1)
            "个月", "月" -> today.minusMonths(safe.toLong())
            else -> today
        }
        val unitLabel = if (unit == "日") "天" else unit
        return TimeMatch(
            range = TimeRange(startOf(startDate, zone), endOf(today, zone)),
            label = "时间 最近 $safe $unitLabel",
            consumed = 1,
        )
    }

    private fun parseNumber(raw: String): Int? {
        raw.toIntOrNull()?.let { return it }
        var total = 0
        var current = 0
        for (c in raw) {
            if (c == '十') {
                current = if (current == 0) 10 else current * 10
                total += current
                current = 0
            } else {
                val value = cjkNumbers[c] ?: return null
                current = value
            }
        }
        return total + current
    }

    private fun dayRange(from: LocalDate, to: LocalDate, zone: ZoneId): TimeRange =
        TimeRange(startOf(from, zone), endOf(to, zone))

    private fun startOf(date: LocalDate, zone: ZoneId): Long =
        date.atStartOfDay(zone).toInstant().toEpochMilli()

    private fun endOf(date: LocalDate, zone: ZoneId): Long =
        date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

    private val RELATIVE_UNITS = setOf("天", "日", "周", "个月", "月")
}
