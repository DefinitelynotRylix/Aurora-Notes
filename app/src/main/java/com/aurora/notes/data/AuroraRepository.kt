package com.aurora.notes.data

import android.content.Context
import com.aurora.notes.model.InkPage
import com.aurora.notes.model.InkStroke
import com.aurora.notes.model.Note
import com.aurora.notes.util.PrivateStorageManager
import com.aurora.notes.util.PrivateStorageStats
import com.aurora.notes.util.StorageCleanupReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AuroraRepository(
    private val context: Context,
    private val noteDao: NoteDao,
    private val inkDao: InkDao? = null,
    initialEncryptionEnabled: Boolean = true
) {

    val isDatabaseEncryptionEnabled: Boolean = true
    private val writeMutex = Mutex()

    val activeNotes: Flow<List<Note>> = noteDao.getActiveNotes().map { list ->
        list.map { PrivateStorageManager.decryptNoteFromRoom(it) }
    }.flowOn(Dispatchers.IO)

    val hiddenNotes: Flow<List<Note>> = noteDao.getHiddenNotes().map { list ->
        list.map { PrivateStorageManager.decryptNoteFromRoom(it) }
    }.flowOn(Dispatchers.IO)

    val archivedNotes: Flow<List<Note>> = noteDao.getArchivedNotes().map { list ->
        list.map { PrivateStorageManager.decryptNoteFromRoom(it) }
    }.flowOn(Dispatchers.IO)

    val trashedNotes: Flow<List<Note>> = noteDao.getTrashedNotes().map { list ->
        list.map { PrivateStorageManager.decryptNoteFromRoom(it) }
    }.flowOn(Dispatchers.IO)

    val firstPageInkPreviews: Flow<Map<String, InkNotePreviewTuple>> =
        (inkDao?.observeFirstPagePreviews() ?: flowOf(emptyList()))
            .map { tuples -> tuples.associateBy { it.noteId } }
            .flowOn(Dispatchers.IO)

    suspend fun getInkForNote(noteId: String): Pair<InkPage?, List<InkStroke>> {
        val dao = inkDao ?: return null to emptyList()
        val pages = dao.getPagesForNote(noteId)
        val firstPage = pages.firstOrNull() ?: return null to emptyList()
        val strokes = dao.getStrokesForPage(firstPage.id)
        return firstPage to strokes
    }

    suspend fun saveInkPageAndStrokesBatch(
        note: Note,
        page: InkPage,
        strokesToUpsert: List<InkStroke>,
        erasedStrokeIds: List<String> = emptyList(),
        restoredStrokeIds: List<String> = emptyList()
    ) = writeMutex.withLock {
        if (note.isArchived || note.isDeleted) return@withLock
        val plainUpdated = PrivateStorageManager.decryptNoteFromRoom(note).copy(
            updatedAt = System.currentTimeMillis()
        )
        val roomEntity = PrivateStorageManager.encryptNoteForRoom(
            note = plainUpdated,
            encryptionEnabled = isDatabaseEncryptionEnabled
        )
        // Always ensure parent Note row exists before writing child InkPage/InkStroke rows (FK constraint).
        noteDao.insertOrUpdate(roomEntity)
        inkDao?.savePageAndStrokesBatch(
            page = page,
            strokesToUpsert = strokesToUpsert,
            erasedStrokeIds = erasedStrokeIds,
            restoredStrokeIds = restoredStrokeIds
        )
        PrivateStorageManager.writeNoteToPrivateStorage(
            context = context,
            note = plainUpdated,
            encryptFileContent = isDatabaseEncryptionEnabled
        )
    }

    suspend fun saveNote(note: Note, preserveUpdatedAt: Boolean = false) = writeMutex.withLock {
        if (note.isArchived || note.isDeleted) return@withLock
        val decrypted = PrivateStorageManager.decryptNoteFromRoom(note)
        val plainUpdated = if (preserveUpdatedAt) {
            decrypted
        } else {
            decrypted.copy(updatedAt = System.currentTimeMillis())
        }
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

    suspend fun saveNotesBatch(notes: List<Note>) = writeMutex.withLock {
        if (notes.isEmpty()) return@withLock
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

    suspend fun togglePin(note: Note) = writeMutex.withLock {
        if (note.isArchived || note.isDeleted) return@withLock
        val nextPinned = !note.isPinned
        val plainUpdated = PrivateStorageManager.decryptNoteFromRoom(note).copy(
            isPinned = nextPinned,
            sortOrder = if (nextPinned) 0 else note.sortOrder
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

    suspend fun reorderNotes(orderedNotes: List<Note>) = writeMutex.withLock {
        if (orderedNotes.isEmpty()) return@withLock
        // Update only the integer sortOrder column in a single SQLite transaction so dropping
        // a reordered note never triggers full-table AES-256 re-encryption or disk file rewrites.
        val ids = orderedNotes.map { it.id }
        val orders = orderedNotes.map { it.sortOrder }
        noteDao.updateSortOrders(ids, orders)
    }

    suspend fun toggleChecklistItem(noteId: String, itemId: String) = writeMutex.withLock {
        val rawNote = noteDao.getNoteById(noteId) ?: return@withLock
        val plainNote = PrivateStorageManager.decryptNoteFromRoom(rawNote)
        if (plainNote.isArchived || plainNote.isDeleted) return@withLock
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

    suspend fun setNotesCardColorBatch(ids: List<String>, cardColor: String) {
        if (ids.isEmpty()) return
        noteDao.updateCardColorBatch(ids, cardColor)
        ids.forEach { syncSingleNoteFile(it) }
    }

    suspend fun hideNote(id: String) {
        noteDao.hideNote(id, System.currentTimeMillis())
        syncSingleNoteFile(id)
        cleanupOrphanedStorageFiles()
    }

    suspend fun hideNotesBatch(ids: List<String>) {
        if (ids.isEmpty()) return
        noteDao.hideNotesBatch(ids, System.currentTimeMillis())
        ids.forEach { syncSingleNoteFile(it) }
        cleanupOrphanedStorageFiles()
    }

    suspend fun unhideNote(id: String) {
        noteDao.unhideNote(id, System.currentTimeMillis())
        syncSingleNoteFile(id)
        cleanupOrphanedStorageFiles()
    }

    suspend fun unhideNotesBatch(ids: List<String>) {
        if (ids.isEmpty()) return
        noteDao.unhideNotesBatch(ids, System.currentTimeMillis())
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

    suspend fun getAllNotesDecryptedSnapshot(): List<Note> = writeMutex.withLock {
        noteDao.getAllNotesSnapshot().map { PrivateStorageManager.decryptNoteFromRoom(it) }
    }

    suspend fun getAllInkSnapshot(): com.aurora.notes.util.BackupInkData = writeMutex.withLock {
        val dao = inkDao ?: return@withLock com.aurora.notes.util.BackupInkData()
        com.aurora.notes.util.BackupInkData(
            pages = dao.getAllPagesSnapshot(),
            strokes = dao.getAllStrokesSnapshot()
        )
    }

    suspend fun restoreNotesSnapshot(notes: List<Note>) = writeMutex.withLock {
        if (notes.isEmpty()) return@withLock
        val roomEntities = notes.map { plain ->
            PrivateStorageManager.encryptNoteForRoom(
                note = plain,
                encryptionEnabled = isDatabaseEncryptionEnabled
            )
        }
        noteDao.insertAll(roomEntities)
        notes.forEach { plain ->
            if (plain.isDeleted) {
                PrivateStorageManager.deleteNoteFromPrivateStorage(context, plain.id)
            } else {
                PrivateStorageManager.writeNoteToPrivateStorage(
                    context = context,
                    note = plain,
                    encryptFileContent = isDatabaseEncryptionEnabled
                )
            }
        }
    }

    suspend fun importBackupNotesAndInk(
        notes: List<Note>,
        inkData: com.aurora.notes.util.BackupInkData,
        mode: com.aurora.notes.util.BackupImportMode
    ) = writeMutex.withLock {
        if (mode == com.aurora.notes.util.BackupImportMode.REPLACE) {
            inkDao?.deleteAllPages()
            noteDao.wipeAllNotes()
        }
        if (notes.isNotEmpty()) {
            val roomEntities = notes.map { plain ->
                PrivateStorageManager.encryptNoteForRoom(
                    note = plain,
                    encryptionEnabled = isDatabaseEncryptionEnabled
                )
            }
            noteDao.insertAll(roomEntities)
        }
        val validNoteIds = notes.map { it.id }.toSet()
        val pagesToWrite = inkData.pages.filter { it.noteId in validNoteIds }
        val validPageIds = pagesToWrite.map { it.id }.toSet()
        val strokesToWrite = inkData.strokes.filter { it.pageId in validPageIds }
        if (pagesToWrite.isNotEmpty()) {
            inkDao?.upsertPages(pagesToWrite)
        }
        if (strokesToWrite.isNotEmpty()) {
            for (batch in strokesToWrite.chunked(500)) {
                inkDao?.upsertStrokes(batch)
            }
        }
        val activeIds = notes.filter { !it.isDeleted }.map { it.id }.toSet()
        notes.forEach { plain ->
            if (!plain.isDeleted) {
                PrivateStorageManager.writeNoteToPrivateStorage(
                    context = context,
                    note = plain,
                    encryptFileContent = isDatabaseEncryptionEnabled
                )
            }
        }
        PrivateStorageManager.cleanupOrphanedFiles(context, activeIds)
    }
}
