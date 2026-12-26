package com.privnote.app.core.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(entities = [NoteEntity::class], version = 1, exportSchema = false)
@TypeConverters(TagsConverter::class)
abstract class PrivNoteDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
}
