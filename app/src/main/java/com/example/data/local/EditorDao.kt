package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface EditorDao {
    // Tabs
    @Query("SELECT * FROM open_tabs ORDER BY orderIndex ASC")
    suspend fun getAllTabsOnce(): List<OpenTabEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTab(tab: OpenTabEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTabs(tabs: List<OpenTabEntity>)

    @Query("DELETE FROM open_tabs")
    suspend fun clearAllTabs()

    @Query("DELETE FROM open_tabs WHERE id = :tabId")
    suspend fun deleteTabById(tabId: String)

    @Transaction
    suspend fun replaceAllTabs(tabs: List<OpenTabEntity>) {
        clearAllTabs()
        upsertTabs(tabs)
    }

    // Recent Files
    @Query("SELECT * FROM recent_files ORDER BY isPinned DESC, lastOpenedAt DESC LIMIT 100")
    fun observeRecentFiles(): Flow<List<RecentFileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecentFile(file: RecentFileEntity)

    @Query("UPDATE recent_files SET isPinned = :pinned WHERE uriString = :uri")
    suspend fun setRecentPinned(uri: String, pinned: Boolean)

    @Query("DELETE FROM recent_files WHERE uriString = :uri")
    suspend fun deleteRecentFile(uri: String)

    // Snippets (Fixed Phrases)
    @Query("SELECT * FROM snippets ORDER BY category ASC, title ASC")
    fun observeSnippets(): Flow<List<SnippetEntity>>

    @Query("SELECT COUNT(*) FROM snippets")
    suspend fun countSnippets(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnippet(snippet: SnippetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnippets(snippets: List<SnippetEntity>)

    @Query("DELETE FROM snippets WHERE id = :id")
    suspend fun deleteSnippet(id: Long)

    // Clipboard History
    @Query("SELECT * FROM clipboard_history ORDER BY isPinned DESC, createdAt DESC LIMIT 100")
    fun observeClipboardHistory(): Flow<List<ClipboardEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClipboardEntry(entry: ClipboardEntryEntity)

    @Query("DELETE FROM clipboard_history WHERE content = :content AND isPinned = 0")
    suspend fun deleteDuplicateUnpinnedClipboard(content: String)

    @Query("UPDATE clipboard_history SET isPinned = :pinned WHERE id = :id")
    suspend fun setClipboardPinned(id: Long, pinned: Boolean)

    @Query("DELETE FROM clipboard_history WHERE id = :id")
    suspend fun deleteClipboardEntry(id: Long)

    @Query("DELETE FROM clipboard_history WHERE isPinned = 0")
    suspend fun clearUnpinnedClipboard()

    // Backup Snapshots
    @Query("SELECT * FROM backup_snapshots ORDER BY createdAt DESC LIMIT 80")
    fun observeAllSnapshots(): Flow<List<BackupSnapshotEntity>>

    @Query("SELECT * FROM backup_snapshots WHERE tabId = :tabId ORDER BY createdAt DESC LIMIT 20")
    fun observeSnapshotsForTab(tabId: String): Flow<List<BackupSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: BackupSnapshotEntity)

    @Query("DELETE FROM backup_snapshots WHERE id = :id")
    suspend fun deleteSnapshot(id: Long)

    @Query("DELETE FROM backup_snapshots WHERE id NOT IN (SELECT id FROM backup_snapshots ORDER BY createdAt DESC LIMIT 80)")
    suspend fun trimOldSnapshots()

    // Macros
    @Query("SELECT * FROM macros ORDER BY createdAt DESC")
    fun observeMacros(): Flow<List<MacroEntity>>

    @Query("SELECT COUNT(*) FROM macros")
    suspend fun countMacros(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMacro(macro: MacroEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMacros(macros: List<MacroEntity>)

    @Query("DELETE FROM macros WHERE id = :id")
    suspend fun deleteMacro(id: Long)

    // Search History
    @Query("SELECT * FROM search_history ORDER BY lastUsedAt DESC LIMIT 20")
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearchHistory(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()

    // Quick Templates
    @Query("SELECT * FROM templates ORDER BY createdAt ASC, id ASC")
    fun observeTemplates(): Flow<List<TemplateEntity>>

    @Query("SELECT COUNT(*) FROM templates")
    suspend fun countTemplates(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(template: TemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplates(templates: List<TemplateEntity>)

    @Query("DELETE FROM templates WHERE id = :id")
    suspend fun deleteTemplate(id: Long)
}
