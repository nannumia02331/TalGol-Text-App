package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        OpenTabEntity::class,
        RecentFileEntity::class,
        SnippetEntity::class,
        ClipboardEntryEntity::class,
        BackupSnapshotEntity::class,
        MacroEntity::class,
        SearchHistoryEntity::class,
        TemplateEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class TextForgeDatabase : RoomDatabase() {
    abstract fun editorDao(): EditorDao

    companion object {
        @Volatile
        private var INSTANCE: TextForgeDatabase? = null

        fun getInstance(context: Context): TextForgeDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TextForgeDatabase::class.java,
                    "textforge.db",
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
