package com.aurora.notes.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.aurora.notes.model.Note
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE isDeleted = 0 AND isArchived = 0 AND isHidden = 0 ORDER BY isPinned DESC, sortOrder ASC, updatedAt DESC")
    fun getActiveNotes(): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE isDeleted = 0 AND isArchived = 0 AND isHidden = 1 ORDER BY isPinned DESC, sortOrder ASC, updatedAt DESC")
    fun getHiddenNotes(): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE isDeleted = 0 AND isArchived = 1 AND isHidden = 0 ORDER BY sortOrder ASC, updatedAt DESC")
    fun getArchivedNotes(): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE isDeleted = 1 AND isHidden = 0 ORDER BY deletedAt DESC")
    fun getTrashedNotes(): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getNoteById(id: String): Note?

    @Upsert
    suspend fun insertOrUpdate(note: Note)

    @Upsert
    suspend fun insertAll(notes: List<Note>)

    @Update
    suspend fun update(note: Note)

    @Query("UPDATE notes SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: String, sortOrder: Int)

    @Transaction
    suspend fun updateSortOrders(ids: List<String>, sortOrders: List<Int>) {
        val count = minOf(ids.size, sortOrders.size)
        for (i in 0 until count) {
            updateSortOrder(ids[i], sortOrders[i])
        }
    }

    @Query("UPDATE notes SET isArchived = 1, updatedAt = :timestamp WHERE id = :id")
    suspend fun archiveNote(id: String, timestamp: Long)

    @Query("UPDATE notes SET isArchived = 1, updatedAt = :timestamp WHERE id IN (:ids)")
    suspend fun archiveNotesBatch(ids: List<String>, timestamp: Long)

    @Query("UPDATE notes SET isArchived = 0, updatedAt = :timestamp WHERE id = :id")
    suspend fun unarchiveNote(id: String, timestamp: Long)

    @Query("UPDATE notes SET isArchived = 0, updatedAt = :timestamp WHERE id IN (:ids)")
    suspend fun unarchiveNotesBatch(ids: List<String>, timestamp: Long)

    @Query("UPDATE notes SET isHidden = 1, isArchived = 0, isDeleted = 0, deletedAt = NULL, updatedAt = :timestamp WHERE id = :id")
    suspend fun hideNote(id: String, timestamp: Long)

    @Query("UPDATE notes SET isHidden = 1, isArchived = 0, isDeleted = 0, deletedAt = NULL, updatedAt = :timestamp WHERE id IN (:ids)")
    suspend fun hideNotesBatch(ids: List<String>, timestamp: Long)

    @Query("UPDATE notes SET isHidden = 0, updatedAt = :timestamp WHERE id = :id")
    suspend fun unhideNote(id: String, timestamp: Long)

    @Query("UPDATE notes SET isHidden = 0, updatedAt = :timestamp WHERE id IN (:ids)")
    suspend fun unhideNotesBatch(ids: List<String>, timestamp: Long)

    @Query("UPDATE notes SET cardColor = :cardColor WHERE id IN (:ids)")
    suspend fun updateCardColorBatch(ids: List<String>, cardColor: String)

    @Query("UPDATE notes SET isDeleted = 1, deletedAt = :timestamp WHERE id = :id")
    suspend fun moveToTrash(id: String, timestamp: Long)

    @Query("UPDATE notes SET isDeleted = 1, deletedAt = :timestamp WHERE id IN (:ids)")
    suspend fun moveToTrashBatch(ids: List<String>, timestamp: Long)

    @Query("UPDATE notes SET isDeleted = 0, deletedAt = NULL WHERE id = :id")
    suspend fun restoreFromTrash(id: String)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deletePermanently(id: String)

    @Query("DELETE FROM notes WHERE isDeleted = 1")
    suspend fun emptyTrash(): Int

    @Query("DELETE FROM notes")
    suspend fun wipeAllNotes(): Int

    @Query("SELECT * FROM notes")
    suspend fun getAllNotesSnapshot(): List<Note>

    @Query("UPDATE notes SET reminderAt = :reminderAt, reminderRepeat = :reminderRepeat, updatedAt = :timestamp WHERE id = :id")
    suspend fun updateReminder(id: String, reminderAt: Long?, reminderRepeat: String, timestamp: Long)

    @Query("SELECT * FROM notes WHERE isDeleted = 0 AND isArchived = 0 AND isHidden = 0 AND reminderAt IS NOT NULL")
    suspend fun getNotesWithActiveReminders(): List<Note>

    @Query("SELECT * FROM notes WHERE isDeleted = 1 AND isHidden = 0")
    suspend fun getTrashedNotesSnapshot(): List<Note>
}
