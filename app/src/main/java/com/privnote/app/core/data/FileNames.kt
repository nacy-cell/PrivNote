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

    fun uniqueFileName(dir: File, desired: String): String = uniqueName(dir, desired)

    fun uniqueName(dir: File, desired: String): String {
        if (!File(dir, desired).exists()) return desired
        val dot = desired.lastIndexOf('.')
        val stem = if (dot > 0) desired.substring(0, dot) else desired
        val extension = if (dot > 0) desired.substring(dot) else ""
        var counter = 2
        while (true) {
            val candidate = "$stem $counter$extension"
            if (!File(dir, candidate).exists()) return candidate
            counter++
        }
    }

    fun attachmentFileName(raw: String): String {
        val trimmed = raw.substringAfterLast('/').substringAfterLast('\\').trim()
        val dot = trimmed.lastIndexOf('.')
        val stemRaw = if (dot > 0) trimmed.substring(0, dot) else trimmed
        val extRaw = if (dot > 0) trimmed.substring(dot + 1) else ""
        val stem = stemRaw.replace(illegal, " ").replace(spaces, " ").trim().trimEnd('.').take(60).trim()
            .ifEmpty { "image" }
        val safeStem = if (stem.uppercase() in reserved) "_$stem" else stem
        val extension = extRaw.lowercase().filter { it.isLetterOrDigit() }.take(8).ifEmpty { "png" }
        return "$safeStem.$extension"
    }
}
