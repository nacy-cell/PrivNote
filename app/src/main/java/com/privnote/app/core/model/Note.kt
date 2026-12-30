package com.privnote.app.core.model

data class NoteMeta(
    val id: String,
    val title: String,
    val folder: String,
    val tags: List<String>,
    val pinned: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val excerpt: String,
    val wordCount: Int,
    val fileName: String,
    val contentHash: String,
) {
    val relPath: String
        get() = if (folder.isEmpty()) fileName else "$folder/$fileName"
}

data class Note(
    val meta: NoteMeta,
    val content: String,
)

data class TrashedNote(
    val id: String,
    val title: String,
    val folder: String,
    val fileName: String,
    val deletedAt: Long,
    val trashPath: String,
)

data class NoteHistoryEntry(
    val fileName: String,
    val timestamp: Long,
    val sizeBytes: Long,
)

data class SearchResult(
    val id: String,
    val title: String,
    val folder: String,
    val tags: List<String>,
    val updatedAt: Long,
    val snippet: String,
    val highlightTerms: List<String>,
    val titleMatched: Boolean,
    val matchedLine: Int = -1,
)
