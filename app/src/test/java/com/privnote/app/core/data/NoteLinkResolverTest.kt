package com.privnote.app.core.data

import org.junit.Assert.assertEquals
import org.junit.Test

class NoteLinkResolverTest {
    @Test
    fun resolvesRelativeLinkInCurrentFolder() {
        assertEquals(
            NoteLink.LocalNote("工作", "周报.md"),
            NoteLinkResolver.resolve("周报.md", "工作"),
        )
        assertEquals(
            NoteLink.LocalNote("", "周报.md"),
            NoteLinkResolver.resolve("周报.md", ""),
        )
    }

    @Test
    fun resolvesNestedAndParentPaths() {
        assertEquals(
            NoteLink.LocalNote("工作/sub", "a.md"),
            NoteLinkResolver.resolve("sub/a.md", "工作"),
        )
        assertEquals(
            NoteLink.LocalNote("工作", "资料.md"),
            NoteLinkResolver.resolve("../资料.md", "工作/会议"),
        )
        assertEquals(
            NoteLink.LocalNote("工作/sub", "a.md"),
            NoteLinkResolver.resolve("sub\\a.md", "工作"),
        )
        assertEquals(
            NoteLink.LocalNote("sub", "a.md"),
            NoteLinkResolver.resolve("../sub/a.md", "工作"),
        )
    }

    @Test
    fun resolvesRootRelativePaths() {
        assertEquals(
            NoteLink.LocalNote("工作", "周报.md"),
            NoteLinkResolver.resolve("/工作/周报.md", "其他"),
        )
        assertEquals(
            NoteLink.LocalNote("工作", "周报.md"),
            NoteLinkResolver.resolve("notes/工作/周报.md", "其他"),
        )
    }

    @Test
    fun decodesEscapesAndStripsAnchors() {
        assertEquals(
            NoteLink.LocalNote("", "周报.md"),
            NoteLinkResolver.resolve("%E5%91%A8%E6%8A%A5.md", ""),
        )
        assertEquals(
            NoteLink.LocalNote("工作", "周报.md"),
            NoteLinkResolver.resolve("周报.md#今天", "工作"),
        )
        assertEquals(
            NoteLink.LocalNote("", "a+b.md"),
            NoteLinkResolver.resolve("a+b.md", ""),
        )
    }

    @Test
    fun rejectsEscapingRootAndNonMarkdownLinks() {
        assertEquals(NoteLink.Invalid("../../secret.md"), NoteLinkResolver.resolve("../../secret.md", "工作"))
        assertEquals(NoteLink.Invalid("#heading"), NoteLinkResolver.resolve("#heading", "工作"))
        assertEquals(NoteLink.Invalid("photo.png"), NoteLinkResolver.resolve("photo.png", "工作"))
        assertEquals(NoteLink.Invalid("plain"), NoteLinkResolver.resolve("plain", "工作"))
        assertEquals(NoteLink.Invalid(""), NoteLinkResolver.resolve("", "工作"))
    }

    @Test
    fun detectsExternalLinks() {
        assertEquals(NoteLink.External("https://example.com"), NoteLinkResolver.resolve("https://example.com", "工作"))
        assertEquals(NoteLink.External("HTTP://example.com/a"), NoteLinkResolver.resolve("HTTP://example.com/a", "工作"))
        assertEquals(NoteLink.External("mailto:a@b.com"), NoteLinkResolver.resolve("mailto:a@b.com", ""))
    }
}
