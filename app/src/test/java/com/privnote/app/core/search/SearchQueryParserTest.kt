package com.privnote.app.core.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class SearchQueryParserTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val now = LocalDateTime.of(2026, 12, 30, 15, 30).atZone(zone).toInstant().toEpochMilli()

    private fun start(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day).atStartOfDay(zone).toInstant().toEpochMilli()

    @Test
    fun parsesFiltersAndKeywords() {
        val query = SearchQueryParser.parse("tag:工作 folder:项目/子 会议 tag:#学习", now, zone)
        assertEquals(listOf("工作", "学习"), query.tags)
        assertEquals(listOf("项目/子"), query.folders)
        assertEquals(listOf("会议"), query.keywords)
        assertNull(query.timeRange)
        assertTrue(query.labels.containsAll(listOf("标签 #工作", "标签 #学习", "文件夹 项目/子")))
        assertFalse(query.isEmpty)
    }

    @Test
    fun parsesQuotedPhrasesAndQuotedFilterValues() {
        val query = SearchQueryParser.parse("\"机器 学习\" 笔记 folder:\"我的 笔记\"", now, zone)
        assertEquals(listOf("机器 学习"), query.phrases)
        assertEquals(listOf("笔记"), query.keywords)
        assertEquals(listOf("我的 笔记"), query.folders)
        assertEquals("机器 学习 笔记", query.semanticText)
    }

    @Test
    fun parsesChineseQuotesAsPhrases() {
        val query = SearchQueryParser.parse("“设计模式”", now, zone)
        assertEquals(listOf("设计模式"), query.phrases)
        assertTrue(query.keywords.isEmpty())
    }

    @Test
    fun parsesTodayAndYesterday() {
        val today = SearchQueryParser.parse("今天 会议", now, zone)
        assertEquals(TimeRange(start(2026, 12, 30), start(2026, 12, 31)), today.timeRange)
        assertEquals(listOf("会议"), today.keywords)
        assertEquals(listOf("时间 今天"), today.labels)

        val yesterday = SearchQueryParser.parse("昨天", now, zone)
        assertEquals(TimeRange(start(2026, 12, 29), start(2026, 12, 30)), yesterday.timeRange)
    }

    @Test
    fun parsesWeekAndMonthRanges() {
        val lastWeek = SearchQueryParser.parse("上周", now, zone)
        assertEquals(TimeRange(start(2026, 12, 21), start(2026, 12, 28)), lastWeek.timeRange)

        val thisWeek = SearchQueryParser.parse("本周", now, zone)
        assertEquals(TimeRange(start(2026, 12, 28), start(2026, 12, 31)), thisWeek.timeRange)

        val lastMonth = SearchQueryParser.parse("上个月", now, zone)
        assertEquals(TimeRange(start(2026, 11, 1), start(2026, 12, 1)), lastMonth.timeRange)

        val thisMonth = SearchQueryParser.parse("本月", now, zone)
        assertEquals(TimeRange(start(2026, 12, 1), start(2026, 12, 31)), thisMonth.timeRange)
    }

    @Test
    fun parsesRecentDaysInBothSpacings() {
        val spaced = SearchQueryParser.parse("最近 3 天 会议", now, zone)
        assertEquals(TimeRange(start(2026, 12, 28), start(2026, 12, 31)), spaced.timeRange)
        assertEquals(listOf("会议"), spaced.keywords)
        assertEquals(listOf("时间 最近 3 天"), spaced.labels)

        val joined = SearchQueryParser.parse("最近3天", now, zone)
        assertEquals(spaced.timeRange, joined.timeRange)

        val oneWeek = SearchQueryParser.parse("最近一周", now, zone)
        assertEquals(TimeRange(start(2026, 12, 24), start(2026, 12, 31)), oneWeek.timeRange)
        assertEquals(listOf("时间 最近 1 周"), oneWeek.labels)
    }

    @Test
    fun filterOnlyQueryIsNotEmpty() {
        val query = SearchQueryParser.parse("tag:工作 最近 7 天", now, zone)
        assertFalse(query.isEmpty)
        assertTrue(query.searchTerms.isEmpty())
        assertEquals(TimeRange(start(2026, 12, 24), start(2026, 12, 31)), query.timeRange)
    }

    @Test
    fun blankQueryIsEmpty() {
        assertTrue(SearchQueryParser.parse("   ", now, zone).isEmpty)
        val onlyUnknown = SearchQueryParser.parse("tag:", now, zone)
        assertTrue(onlyUnknown.isEmpty)
    }
}
