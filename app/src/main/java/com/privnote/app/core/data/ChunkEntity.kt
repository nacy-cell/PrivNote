package com.privnote.app.core.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert

@Entity(tableName = "chunks", indices = [Index("noteId")])
data class ChunkEntity(
    @PrimaryKey val id: String,
    val noteId: String,
    val ordinal: Int,
    val headingPath: String,
    val startLine: Int,
    val endLine: Int,
    val text: String,
    val textHash: String,
    val vector: ByteArray,
    val modelId: String,
)

@Dao
interface ChunkDao {
    @Query("SELECT * FROM chunks WHERE noteId = :noteId ORDER BY ordinal")
    suspend fun getByNote(noteId: String): List<ChunkEntity>

    @Query("SELECT * FROM chunks")
    suspend fun getAll(): List<ChunkEntity>

    @Query("SELECT DISTINCT noteId FROM chunks")
    suspend fun getAllNoteIds(): List<String>

    @Query("SELECT COUNT(*) FROM chunks")
    suspend fun count(): Int

    @Query("DELETE FROM chunks WHERE noteId = :noteId")
    suspend fun deleteByNote(noteId: String)

    @Upsert
    suspend fun upsertAll(chunks: List<ChunkEntity>)

    @Query("DELETE FROM chunks")
    suspend fun clear()
}
