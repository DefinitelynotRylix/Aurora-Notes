package com.aurora.notes.data

import android.content.Context
import com.aurora.notes.model.Note
import com.aurora.notes.util.PrivateStorageManager
import com.aurora.notes.util.PrivateStorageStats
import com.aurora.notes.util.StorageCleanupReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

class AuroraRepository(
    private val context: Context,
    private val noteDao: NoteDao,
    initialEncryptionEnabled: Boolean = true
) {

    val isDatabaseEncryptionEnabled: Boolean = true

    val activeNotes: Flow<List<Note>> = noteDao.getActiveNotes().map { list ->
        list.map { PrivateStorageManager.decryptNoteFromRoom(it) }
    }.flowOn(Dispatchers.IO)

    val archivedNotes: Flow<List<Note>> = noteDao.getArchivedNotes().map { list ->
        list.map { PrivateStorageManager.decryptNoteFromRoom(it) }
    }.flowOn(Dispatchers.IO)

    val trashedNotes: Flow<List<Note>> = noteDao.getTrashedNotes().map { list ->
        list.map { PrivateStorageManager.decryptNoteFromRoom(it) }
    }.flowOn(Dispatchers.IO)

    suspend fun saveNote(note: Note) {
        if (note.isArchived || note.isDeleted) return
        val plainUpdated = PrivateStorageManager.decryptNoteFromRoom(note).copy(
            updatedAt = System.currentTimeMillis()
        )
        val roomEntity = PrivateStorageManager.encryptNoteForRoom(
            note = plainUpdated,
            encryptionEnabled = isDatabaseEncryptionEnabled
        )
        noteDao.insertOrUpdate(roomEntity)
        PrivateStorageManager.writeNoteToPrivateStorage(
            context = context,
            note = plainUpdated,
            encryptFileContent = isDatabaseEncryptionEnabled
        )
    }

    suspend fun saveNotesBatch(notes: List<Note>) {
        if (notes.isEmpty()) return
        val now = System.currentTimeMillis()
        val plainNotes = notes.map {
            PrivateStorageManager.decryptNoteFromRoom(it).copy(updatedAt = now)
        }
        val roomEntities = plainNotes.map { plain ->
            PrivateStorageManager.encryptNoteForRoom(
                note = plain,
                encryptionEnabled = isDatabaseEncryptionEnabled
            )
        }
        noteDao.insertAll(roomEntities)
        plainNotes.forEach { plain ->
            PrivateStorageManager.writeNoteToPrivateStorage(
                context = context,
                note = plain,
                encryptFileContent = isDatabaseEncryptionEnabled
            )
        }
    }

    suspend fun togglePin(note: Note) {
        if (note.isArchived || note.isDeleted) return
        val nextPinned = !note.isPinned
        val plainUpdated = PrivateStorageManager.decryptNoteFromRoom(note).copy(
            isPinned = nextPinned,
            sortOrder = if (nextPinned) 0 else note.sortOrder,
            updatedAt = System.currentTimeMillis()
        )
        val roomEntity = PrivateStorageManager.encryptNoteForRoom(
            note = plainUpdated,
            encryptionEnabled = isDatabaseEncryptionEnabled
        )
        noteDao.update(roomEntity)
        PrivateStorageManager.writeNoteToPrivateStorage(
            context = context,
            note = plainUpdated,
            encryptFileContent = isDatabaseEncryptionEnabled
        )
    }

    suspend fun reorderNotes(orderedNotes: List<Note>) {
        if (orderedNotes.isEmpty()) return
        // Update only the integer sortOrder column in a single SQLite transaction so dropping
        // a reordered note never triggers full-table AES-256 re-encryption or disk file rewrites.
        val ids = orderedNotes.map { it.id }
        val orders = orderedNotes.map { it.sortOrder }
        noteDao.updateSortOrders(ids, orders)
    }

    suspend fun toggleChecklistItem(noteId: String, itemId: String) {
        val rawNote = noteDao.getNoteById(noteId) ?: return
        val plainNote = PrivateStorageManager.decryptNoteFromRoom(rawNote)
        if (plainNote.isArchived || plainNote.isDeleted) return
        val updatedList = plainNote.checklist.map { item ->
            if (item.id == itemId) item.copy(completed = !item.completed) else item
        }
        val plainUpdated = plainNote.copy(
            checklist = updatedList,
            updatedAt = System.currentTimeMillis()
        )
        val roomEntity = PrivateStorageManager.encryptNoteForRoom(
            note = plainUpdated,
            encryptionEnabled = isDatabaseEncryptionEnabled
        )
        noteDao.update(roomEntity)
        PrivateStorageManager.writeNoteToPrivateStorage(
            context = context,
            note = plainUpdated,
            encryptFileContent = isDatabaseEncryptionEnabled
        )
    }

    suspend fun archiveNote(id: String) {
        noteDao.archiveNote(id, System.currentTimeMillis())
        syncSingleNoteFile(id)
        cleanupOrphanedStorageFiles()
    }

    suspend fun archiveNotesBatch(ids: List<String>) {
        if (ids.isEmpty()) return
        noteDao.archiveNotesBatch(ids, System.currentTimeMillis())
        ids.forEach { syncSingleNoteFile(it) }
        cleanupOrphanedStorageFiles()
    }

    suspend fun unarchiveNote(id: String) {
        noteDao.unarchiveNote(id, System.currentTimeMillis())
        syncSingleNoteFile(id)
        cleanupOrphanedStorageFiles()
    }

    suspend fun unarchiveNotesBatch(ids: List<String>) {
        if (ids.isEmpty()) return
        noteDao.unarchiveNotesBatch(ids, System.currentTimeMillis())
        ids.forEach { syncSingleNoteFile(it) }
        cleanupOrphanedStorageFiles()
    }

    suspend fun moveToTrash(id: String) {
        noteDao.moveToTrash(id, System.currentTimeMillis())
        PrivateStorageManager.deleteNoteFromPrivateStorage(context, id)
        cleanupOrphanedStorageFiles()
    }

    suspend fun moveToTrashBatch(ids: List<String>) {
        if (ids.isEmpty()) return
        noteDao.moveToTrashBatch(ids, System.currentTimeMillis())
        ids.forEach { PrivateStorageManager.deleteNoteFromPrivateStorage(context, it) }
        cleanupOrphanedStorageFiles()
    }

    suspend fun restoreFromTrash(id: String) {
        noteDao.restoreFromTrash(id)
        syncSingleNoteFile(id)
        cleanupOrphanedStorageFiles()
    }

    suspend fun deletePermanently(id: String) {
        noteDao.deletePermanently(id)
        PrivateStorageManager.deleteNoteFromPrivateStorage(context, id)
        cleanupOrphanedStorageFiles()
    }

    suspend fun emptyTrash() {
        val trashed = noteDao.getTrashedNotesSnapshot()
        noteDao.emptyTrash()
        trashed.forEach { PrivateStorageManager.deleteNoteFromPrivateStorage(context, it.id) }
        cleanupOrphanedStorageFiles()
    }

    suspend fun wipeAllNotes() {
        noteDao.wipeAllNotes()
        PrivateStorageManager.cleanupOrphanedFiles(context, emptySet())
    }

    suspend fun setDatabaseEncryption(enabled: Boolean = true): PrivateStorageStats {
        val allRaw = noteDao.getAllNotesSnapshot()
        val migratedRoomEntities = allRaw.map { raw ->
            PrivateStorageManager.encryptNoteForRoom(raw, encryptionEnabled = true)
        }
        if (migratedRoomEntities.isNotEmpty()) {
            noteDao.insertAll(migratedRoomEntities)
        }
        val plainNotes = allRaw.map { PrivateStorageManager.decryptNoteFromRoom(it) }
        PrivateStorageManager.syncAllNotesToPrivateStorage(
            context = context,
            allNotes = plainNotes,
            encryptFileContent = true
        )
        return getStorageStats()
    }

    suspend fun syncAndCleanupOnStartup(): Pair<StorageCleanupReport, PrivateStorageStats> {
        val allRaw = noteDao.getAllNotesSnapshot()
        // Only migrate notes that still contain unencrypted fields; skipping Room writes
        // on already-encrypted notes avoids a Room invalidation + full-table re-decryption storm at launch.
        val notesNeedingEncryption = allRaw.filter { !PrivateStorageManager.isNoteFullyEncrypted(it) }
        if (notesNeedingEncryption.isNotEmpty()) {
            val migratedRoomEntities = notesNeedingEncryption.map { raw ->
                PrivateStorageManager.encryptNoteForRoom(raw, encryptionEnabled = true)
            }
            noteDao.insertAll(migratedRoomEntities)
        }
        val plainNotes = allRaw.map { PrivateStorageManager.decryptNoteFromRoom(it) }
        val report = PrivateStorageManager.syncAllNotesToPrivateStorage(
            context = context,
            allNotes = plainNotes,
            encryptFileContent = true
        )
        val validIds = plainNotes.filter { !it.isDeleted }.map { it.id }.toSet()
        val stats = PrivateStorageManager.computeStorageStats(
            context = context,
            validNoteIds = validIds,
            isEncrypted = true
        )
        return report to stats
    }

    suspend fun cleanupOrphanedStorageFiles(): StorageCleanupReport {
        val allRaw = noteDao.getAllNotesSnapshot()
        val validIds = allRaw.filter { !it.isDeleted }.map { it.id }.toSet()
        return PrivateStorageManager.cleanupOrphanedFiles(context, validIds)
    }

    suspend fun getStorageStats(): PrivateStorageStats {
        val allRaw = noteDao.getAllNotesSnapshot()
        val validIds = allRaw.filter { !it.isDeleted }.map { it.id }.toSet()
        return PrivateStorageManager.computeStorageStats(
            context = context,
            validNoteIds = validIds,
            isEncrypted = isDatabaseEncryptionEnabled
        )
    }

    private suspend fun syncSingleNoteFile(id: String) {
        val raw = noteDao.getNoteById(id) ?: return
        val plain = PrivateStorageManager.decryptNoteFromRoom(raw)
        PrivateStorageManager.writeNoteToPrivateStorage(
            context = context,
            note = plain,
            encryptFileContent = isDatabaseEncryptionEnabled
        )
    }
}
