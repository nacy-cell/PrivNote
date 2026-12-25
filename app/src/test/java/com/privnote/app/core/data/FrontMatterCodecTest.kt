package com.privnote.app.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FrontMatterCodecTest {
    @Test
    fun parsesFrontMatterAndBody() {
        val raw = "---\nid: abc\ntitle: 周会纪要\ncreated: 2026-12-25T14:00:00+08:00\ntags: [工作, 会议]\npinned: true\n---\n\n# 周会\n\n内容\n"
        val parsed = FrontMatterCodec.parse(raw)
        val fm = parsed.frontMatter!!
        assertEquals("abc", fm.id)
        assertEquals("周会纪要", fm.title)
        assertEquals(
            java.time.OffsetDateTime.parse("2026-12-25T14:00:00+08:00").toInstant().toEpochMilli(),
            fm.created,
        )
        assertEquals(listOf("工作", "会议"), fm.tags)
        assertEquals(true, fm.pinned)
        assertEquals("# 周会\n\n内容\n", parsed.body)
    }

    @Test
    fun plainMarkdownWithoutFrontMatterIsKeptAsBody() {
        val raw = "# Hello\n\nworld\n"
        val parsed = FrontMatterCodec.parse(raw)
        assertNull(parsed.frontMatter)
        assertEquals(raw, parsed.body)
    }

    @Test
    fun malformedFrontMatterFallsBackToBody() {
        val raw = "---\ntitle: broken\nno closing delimiter\n"
        val parsed = FrontMatterCodec.parse(raw)
        assertNull(parsed.frontMatter)
        assertEquals(raw, parsed.body)
    }

    @Test
    fun bodyRoundTripsExactly() {
        val bodies = listOf(
            "",
            "hello",
            "# Title\n\nbody\n",
            "\nleading newline",
            "trailing\n",
            "a\n\n\nb",
            "---\nnested delimiter\n---\n",
            "中文段落\n\n- [ ] 待办\n- [x] 完成\n",
        )
        val fm = FrontMatter(id = "0194f3c2-8a1e-7b3c-9d2e-4f5a6b7c8d9e", title = "周会纪要 12/25", created = 1_700_000_000_000L, tags = listOf("工作", "会议"), pinned = true)
        for (body in bodies) {
            val encoded = FrontMatterCodec.render(fm, body)
            val parsed = FrontMatterCodec.parse(encoded)
            assertEquals("body mismatch for [$body]", body, parsed.body)
            assertEquals(fm, parsed.frontMatter)
        }
    }

    @Test
    fun specialCharactersRoundTrip() {
        val fm = FrontMatter(
            id = "id-1",
            title = "a: b [c], \"d\" \\ e #f",
            created = 1_700_000_000_000L,
            tags = listOf("a, b", "x:y", "z"),
            pinned = false,
        )
        val parsed = FrontMatterCodec.parse(FrontMatterCodec.render(fm, "body"))
        assertEquals(fm, parsed.frontMatter)
        assertEquals("body", parsed.body)
    }

    @Test
    fun parsesBlockStyleTags() {
        val raw = "---\ntitle: Note\ntags:\n  - 工作\n  - \"a, b\"\n---\nbody"
        val parsed = FrontMatterCodec.parse(raw)
        assertEquals(listOf("工作", "a, b"), parsed.frontMatter!!.tags)
        assertEquals("Note", parsed.frontMatter!!.title)
        assertEquals("body", parsed.body)
    }

    @Test
    fun handlesCrlfLineEndings() {
        val raw = "---\r\nid: abc\r\ntitle: T\r\n---\r\n\r\nbody\r\nline\r\n"
        val parsed = FrontMatterCodec.parse(raw)
        assertEquals("abc", parsed.frontMatter!!.id)
        assertEquals("body\nline\n", parsed.body)
    }
}
