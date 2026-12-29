package com.privnote.app.core.data

import java.net.URLDecoder

sealed interface NoteLink {
    data class LocalNote(val folder: String, val fileName: String) : NoteLink
    data class External(val url: String) : NoteLink
    data class Invalid(val destination: String) : NoteLink
}

sealed interface LinkTarget {
    data class Note(val id: String) : LinkTarget
    data class External(val url: String) : LinkTarget
    data class Missing(val destination: String) : LinkTarget
}

object NoteLinkResolver {
    private val externalPrefixes = listOf(
        "http://",
        "https://",
        "mailto:",
        "tel:",
        "ftp://",
        "file://",
    )

    fun resolve(destination: String, currentFolder: String): NoteLink {
        val trimmed = destination.trim()
        if (trimmed.isEmpty()) return NoteLink.Invalid(destination)
        if (externalPrefixes.any { trimmed.lowercase().startsWith(it) }) {
            return NoteLink.External(trimmed)
        }
        if (trimmed.startsWith("#")) return NoteLink.Invalid(trimmed)
        val withoutFragment = trimmed.substringBefore('#').substringBefore('?')
        val rawPath = decode(withoutFragment).replace('\\', '/')
        if (rawPath.isBlank()) return NoteLink.Invalid(destination)
        var path = rawPath
        var rootRelative = false
        if (path.startsWith("/")) {
            rootRelative = true
            path = path.trimStart('/')
        }
        if (path.startsWith("notes/", ignoreCase = true)) {
            rootRelative = true
            path = path.substring("notes/".length)
        }
        val segments = mutableListOf<String>()
        if (!rootRelative) {
            segments.addAll(currentFolder.split('/').filter { it.isNotBlank() })
        }
        for (part in path.split('/')) {
            when (part) {
                "", "." -> continue
                ".." -> {
                    if (segments.isEmpty()) return NoteLink.Invalid(destination)
                    segments.removeAt(segments.lastIndex)
                }
                else -> segments.add(part)
            }
        }
        if (segments.isEmpty()) return NoteLink.Invalid(destination)
        val fileName = segments.removeAt(segments.lastIndex)
        if (!fileName.endsWith(".md", ignoreCase = true)) return NoteLink.Invalid(destination)
        return NoteLink.LocalNote(segments.joinToString("/"), fileName)
    }

    private fun decode(value: String): String = runCatching {
        URLDecoder.decode(value.replace("+", "%2B"), Charsets.UTF_8.name())
    }.getOrDefault(value)
}
