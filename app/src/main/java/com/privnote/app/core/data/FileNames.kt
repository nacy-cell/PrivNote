package com.privnote.app.core.data

import java.io.File

object FileNames {
    private val illegal = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]")
    private val spaces = Regex("\\s+")
    private val reserved = setOf(
        "CON", "PRN", "AUX", "NUL",
        "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
        "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9",
    )

    fun sanitizeSegment(raw: String): String {
        val cleaned = raw.replace(illegal, " ").replace(spaces, " ").trim().trimEnd('.').take(60).trim()
        val base = cleaned.ifEmpty { "未命名笔记" }
        return if (base.uppercase() in reserved) "_$base" else base
    }

    fun fileNameFor(title: String): String = "${sanitizeSegment(title)}.md"

    fun isNameForTitle(fileName: String, title: String): Boolean {
        val desired = fileNameFor(title)
        if (fileName.equals(desired, ignoreCase = true)) return true
        if (!fileName.endsWith(".md")) return false
        val prefix = "${desired.removeSuffix(".md")} "
        if (!fileName.startsWith(prefix)) return false
        val counter = fileName.removePrefix(prefix).removeSuffix(".md")
        if (counter.isEmpty() || !counter.all { it.isDigit() }) return false
        return counter.toIntOrNull()?.let { it >= 2 } == true
    }

    fun sanitizeFolder(folder: String): String =
        folder.split('/', '\\')
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "." && it != ".." && !it.startsWith(".") }
            .joinToString("/") { sanitizeSegment(it) }

    fun uniqueFileName(dir: File, desired: String): String {
        if (!File(dir, desired).exists()) return desired
        val stem = desired.removeSuffix(".md")
        var counter = 2
        while (true) {
            val candidate = "$stem $counter.md"
            if (!File(dir, candidate).exists()) return candidate
            counter++
        }
    }
}
