package com.privnote.app.core.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [NoteEntity::class, NoteFtsEntity::class, ChunkEntity::class],
    version = 3,
    exportSchema = false,
)
@TypeConverters(TagsConverter::class)
abstract class PrivNoteDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao

    abstract fun noteFtsDao(): NoteFtsDao

    abstract fun chunkDao(): ChunkDao
}
