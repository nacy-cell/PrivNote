package com.privnote.app.core.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import com.privnote.app.core.model.NoteMeta

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey val id: String,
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

class TagsConverter {
    @TypeConverter
    fun fromTags(tags: List<String>): String = tags.joinToString(SEPARATOR)

    @TypeConverter
    fun toTags(value: String): List<String> =
        if (value.isEmpty()) emptyList() else value.split(SEPARATOR).filter { it.isNotEmpty() }

    companion object {
        private const val SEPARATOR = "\u001F"
    }
}

fun NoteMeta.toEntity(): NoteEntity = NoteEntity(
    id = id,
    title = title,
    folder = folder,
    tags = tags,
    pinned = pinned,
    createdAt = createdAt,
    updatedAt = updatedAt,
    excerpt = excerpt,
    wordCount = wordCount,
    fileName = fileName,
    contentHash = contentHash,
)

fun NoteEntity.toMeta(): NoteMeta = NoteMeta(
    id = id,
    title = title,
    folder = folder,
    tags = tags,
    pinned = pinned,
    createdAt = createdAt,
    updatedAt = updatedAt,
    excerpt = excerpt,
    wordCount = wordCount,
    fileName = fileName,
    contentHash = contentHash,
)
