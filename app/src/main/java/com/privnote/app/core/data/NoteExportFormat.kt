package com.privnote.app.core.data

enum class NoteExportFormat(val extension: String, val mimeType: String) {
    Markdown("md", "text/markdown"),
    MarkdownZip("zip", "application/zip"),
    Html("html", "text/html"),
}
