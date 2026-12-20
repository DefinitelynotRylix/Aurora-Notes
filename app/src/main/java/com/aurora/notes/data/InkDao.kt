package com.aurora.notes.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.aurora.notes.model.InkPage
import com.aurora.notes.model.InkStroke
import com.aurora.notes.model.PageBackground
import kotlinx.coroutines.flow.Flow

data class InkNotePreviewTuple(
    val noteId: String,
    val previewPng: ByteArray?,
    val background: PageBackground
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is InkNotePreviewTuple) return false
        val bytesMatch = when {
            previewPng == null && other.previewPng == null -> true
            previewPng != null && other.previewPng != null -> previewPng.contentEquals(other.previewPng)
            else -> false
        }
        return noteId == other.noteId && background == other.background && bytesMatch
    }

    override fun hashCode(): Int {
        var result = noteId.hashCode()
        result = 31 * result + (previewPng?.contentHashCode() ?: 0)
        result = 31 * result + background.hashCode()
        return result
    }
}

@Dao
interface InkDao {
    @Query("SELECT * FROM inkPages WHERE noteId = :noteId ORDER BY pageIndex ASC, createdAt ASC")
    suspend fun getPagesForNote(noteId: String): List<InkPage>

    @Query("SELECT * FROM inkStrokes WHERE pageId = :pageId ORDER BY zOrder ASC")
    suspend fun getStrokesForPage(pageId: String): List<InkStroke>

    @Query("SELECT noteId, previewPng, background FROM inkPages WHERE pageIndex = 0")
    fun observeFirstPagePreviews(): Flow<List<InkNotePreviewTuple>>

    @Upsert
    suspend fun upsertPage(page: InkPage)

    @Upsert
    suspend fun upsertStrokes(strokes: List<InkStroke>)

    @Query("UPDATE inkStrokes SET isErased = :isErased WHERE id IN (:strokeIds)")
    suspend fun setStrokesErased(strokeIds: List<String>, isErased: Boolean)

    @Query("DELETE FROM inkPages WHERE noteId = :noteId")
    suspend fun deletePagesForNote(noteId: String)

    @Transaction
    suspend fun savePageAndStrokesBatch(
        page: InkPage,
        strokesToUpsert: List<InkStroke>,
        erasedStrokeIds: List<String> = emptyList(),
        restoredStrokeIds: List<String> = emptyList()
    ) {
        upsertPage(page)
        if (strokesToUpsert.isNotEmpty()) {
            upsertStrokes(strokesToUpsert)
        }
        if (erasedStrokeIds.isNotEmpty()) {
            for (batch in erasedStrokeIds.chunked(500)) {
                setStrokesErased(batch, true)
            }
        }
        if (restoredStrokeIds.isNotEmpty()) {
            for (batch in restoredStrokeIds.chunked(500)) {
                setStrokesErased(batch, false)
            }
        }
    }

    @Query("SELECT * FROM inkPages ORDER BY noteId ASC, pageIndex ASC")
    suspend fun getAllPagesSnapshot(): List<InkPage>

    @Query("SELECT * FROM inkStrokes ORDER BY pageId ASC, zOrder ASC")
    suspend fun getAllStrokesSnapshot(): List<InkStroke>

    @Upsert
    suspend fun upsertPages(pages: List<InkPage>)

    @Query("DELETE FROM inkPages")
    suspend fun deleteAllPages()
}
