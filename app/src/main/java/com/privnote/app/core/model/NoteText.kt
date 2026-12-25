package com.privnote.app.core.model

import java.security.MessageDigest

object NoteText {
    private val cjk = Regex("[\\u3400-\\u4dbf\\u4e00-\\u9fff\\uf900-\\ufaff]")
    private val latinWord = Regex("[A-Za-z0-9_]+")
    private val headingPrefix = Regex("^#{1,6}\\s+")
    private val listPrefix = Regex("^\\s*([-*+]|\\d+\\.)\\s+(\\[[ xX]]\\s+)?")
    private val quotePrefix = Regex("^>\\s?")
    private val emphasis = Regex("[*_`~]")
    private val link = Regex("!?\\[([^]]*)]\\([^)]*\\)")
    private val whitespace = Regex("\\s+")

    fun wordCount(text: String): Int = cjk.findAll(text).count() + latinWord.findAll(text).count()

    fun excerpt(text: String, maxLength: Int = 120): String {
        val stripped = text.lineSequence()
            .filterNot { it.trim().startsWith("```") }
            .joinToString(" ") { line ->
                line.replace(headingPrefix, "")
                    .replace(listPrefix, "")
                    .replace(quotePrefix, "")
                    .replace(emphasis, "")
                    .replace(link, "$1")
            }
            .replace(whitespace, " ")
            .trim()
        return if (stripped.length <= maxLength) stripped else stripped.take(maxLength).trimEnd() + "…"
    }

    fun hash(text: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    fun fallbackTitle(body: String, fileName: String): String {
        val heading = body.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith("# ") && it.removePrefix("# ").isNotBlank() }
            ?.removePrefix("# ")
            ?.trim()
        if (heading != null) return heading
        return fileName.removeSuffix(".md").ifBlank { "未命名笔记" }
    }
}
