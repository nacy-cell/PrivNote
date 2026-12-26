package com.privnote.app.core.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

@Fts4
@Entity(tableName = "notes_fts")
data class NoteFtsEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "rowid")
    val rowId: Long = 0,
    val noteId: String,
    val title: String,
    val body: String,
)

@Dao
interface NoteFtsDao {
    @Query("DELETE FROM notes_fts WHERE noteId = :noteId")
    suspend fun deleteByNoteId(noteId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: NoteFtsEntity)

    @Query("DELETE FROM notes_fts")
    suspend fun clear()

    @Query("SELECT noteId FROM notes_fts WHERE notes_fts MATCH :query LIMIT :limit")
    suspend fun searchIds(query: String, limit: Int): List<String>
}
