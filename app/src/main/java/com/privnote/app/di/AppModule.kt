package com.privnote.app.di

import android.content.Context
import androidx.room.Room
import com.privnote.app.core.data.FileNoteStore
import com.privnote.app.core.data.NoteDao
import com.privnote.app.core.data.PrivNoteDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun provideFileNoteStore(@ApplicationContext context: Context): FileNoteStore =
        FileNoteStore(context.filesDir)

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): PrivNoteDatabase =
        Room.databaseBuilder(context, PrivNoteDatabase::class.java, "privnote.db").build()

    @Provides
    fun provideNoteDao(database: PrivNoteDatabase): NoteDao = database.noteDao()
}
