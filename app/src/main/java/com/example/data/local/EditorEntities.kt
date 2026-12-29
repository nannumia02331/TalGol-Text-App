package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "open_tabs")
data class OpenTabEntity(
    @PrimaryKey val id: String,
    val orderIndex: Int,
    val title: String,
    val uriString: String?,
    val content: String,
    val originalSavedContent: String,
    val isLargeDraft: Boolean = false,
    val selectionStart: Int,
    val selectionEnd: Int,
    val encodingName: String,
    val lineEndingName: String,
    val languageName: String,
    val isModified: Boolean,
    val isReadOnly: Boolean,
    val bookmarksCsv: String,
    val lastSavedAt: Long,
    val lastKnownModifiedMs: Long = 0L,
    val lastKnownSizeBytes: Long = -1L,
)

@Entity(tableName = "recent_files")
data class RecentFileEntity(
    @PrimaryKey val uriString: String,
    val title: String,
    val languageName: String,
    val encodingName: String,
    val sizeBytes: Long,
    val isPinned: Boolean = false,
    val lastOpenedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "snippets")
data class SnippetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String,
    val content: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "clipboard_history")
data class ClipboardEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val content: String,
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "backup_snapshots")
data class BackupSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tabId: String,
    val fileTitle: String,
    val content: String,
    val byteSize: Int,
    val label: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "macros")
data class MacroEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    val actionType: String,
    val findPattern: String,
    val replacePattern: String,
    val ignoreCase: Boolean = false,
    val transformName: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val lastUsedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "templates")
data class TemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val ext: String,
    val languageName: String,
    val description: String = "",
    val content: String,
    val createdAt: Long = System.currentTimeMillis(),
)
