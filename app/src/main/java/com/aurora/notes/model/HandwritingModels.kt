package com.aurora.notes.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

enum class NoteType {
    TEXT,
    HANDWRITING,
    MIXED
}

enum class PageBackground {
    BLANK,
    RULED,
    GRID
}

enum class StrokeTool {
    PEN,
    MARKER,
    HIGHLIGHTER,
    PENCIL,
    CALLIGRAPHY,
    ERASER;

    fun isDrawingBrush(): Boolean = this != ERASER
}

/**
 * Raw stylus point sample captured directly at MotionEvent coordinates without smoothing.
 * (x, y) are normalized by the reference canvas width so 1:1 stroke geometry scales cleanly across sizes.
 */
data class InkPoint(
    val x: Float,
    val y: Float,
    val t: Float,
    val pressure: Float,
    val tilt: Float? = null,
    val orientation: Float? = null
)

@Entity(
    tableName = "inkPages",
    foreignKeys = [
        ForeignKey(
            entity = Note::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["noteId"])]
)
data class InkPage(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val noteId: String,
    val pageIndex: Int = 0,
    val background: PageBackground = PageBackground.RULED,
    val createdAt: Long = System.currentTimeMillis(),
    val previewPng: ByteArray? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is InkPage) return false
        return id == other.id &&
            noteId == other.noteId &&
            pageIndex == other.pageIndex &&
            background == other.background &&
            createdAt == other.createdAt &&
            previewPng.contentEqualsNullable(other.previewPng)
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + noteId.hashCode()
        result = 31 * result + pageIndex
        result = 31 * result + background.hashCode()
        result = 31 * result + createdAt.hashCode()
        result = 31 * result + (previewPng?.contentHashCode() ?: 0)
        return result
    }
}

@Entity(
    tableName = "inkStrokes",
    foreignKeys = [
        ForeignKey(
            entity = InkPage::class,
            parentColumns = ["id"],
            childColumns = ["pageId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["pageId"])]
)
data class InkStroke(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val pageId: String,
    val zOrder: Int,
    val tool: StrokeTool = StrokeTool.PEN,
    val colorArgb: Int,
    val baseWidthPx: Float,
    val isErased: Boolean = false,
    val points: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is InkStroke) return false
        return id == other.id &&
            pageId == other.pageId &&
            zOrder == other.zOrder &&
            tool == other.tool &&
            colorArgb == other.colorArgb &&
            baseWidthPx == other.baseWidthPx &&
            isErased == other.isErased &&
            points.contentEquals(other.points)
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + pageId.hashCode()
        result = 31 * result + zOrder
        result = 31 * result + tool.hashCode()
        result = 31 * result + colorArgb
        result = 31 * result + baseWidthPx.hashCode()
        result = 31 * result + isErased.hashCode()
        result = 31 * result + points.contentHashCode()
        return result
    }
}

sealed interface InkUndoAction {
    data class AddStroke(val strokeId: String) : InkUndoAction
    data class EraseStrokes(val strokeIds: List<String>) : InkUndoAction
    data class EraseSplit(
        val removedStrokeIds: List<String>,
        val addedStrokes: List<InkStroke>
    ) : InkUndoAction
    data class ChangeBackground(
        val prevBackground: PageBackground,
        val nextBackground: PageBackground
    ) : InkUndoAction
}

/**
 * Compact big-endian packed binary codec for List<InkPoint>:
 * Header (6 bytes): version (uint8 = 1), flags (uint8: bit0 = hasTiltAndOrientation), count (int32)
 * Payload: `count` points of float32 fields (x, y, t, pressure[, tilt, orientation]).
 */
object InkPointBlobCodec {
    private const val VERSION: Byte = 1
    private const val FLAG_HAS_TILT_ORIENTATION: Int = 0x01
    private const val HEADER_BYTES = 6

    fun encode(points: List<InkPoint>): ByteArray {
        val count = points.size
        val hasTiltOrOrientation = points.any { it.tilt != null || it.orientation != null }
        val flags = if (hasTiltOrOrientation) FLAG_HAS_TILT_ORIENTATION.toByte() else 0.toByte()
        val stride = if (hasTiltOrOrientation) 24 else 16
        val buffer = ByteBuffer.allocate(HEADER_BYTES + count * stride).order(ByteOrder.BIG_ENDIAN)
        buffer.put(VERSION)
        buffer.put(flags)
        buffer.putInt(count)
        for (p in points) {
            buffer.putFloat(p.x)
            buffer.putFloat(p.y)
            buffer.putFloat(p.t)
            buffer.putFloat(p.pressure)
            if (hasTiltOrOrientation) {
                buffer.putFloat(p.tilt ?: 0f)
                buffer.putFloat(p.orientation ?: 0f)
            }
        }
        return buffer.array()
    }

    fun decode(bytes: ByteArray?): List<InkPoint> {
        if (bytes == null || bytes.size < HEADER_BYTES) return emptyList()
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        val version = buffer.get()
        if (version != VERSION) return emptyList()
        val flags = buffer.get().toInt() and 0xff
        val count = buffer.int
        if (count <= 0) return emptyList()
        val hasTiltOrOrientation = (flags and FLAG_HAS_TILT_ORIENTATION) != 0
        val stride = if (hasTiltOrOrientation) 24 else 16
        if (HEADER_BYTES.toLong() + count.toLong() * stride.toLong() > bytes.size.toLong()) {
            return emptyList()
        }
        val out = ArrayList<InkPoint>(count)
        for (i in 0 until count) {
            val x = buffer.float
            val y = buffer.float
            val t = buffer.float
            val pressure = buffer.float
            if (hasTiltOrOrientation) {
                val tilt = buffer.float
                val orientation = buffer.float
                out.add(InkPoint(x = x, y = y, t = t, pressure = pressure, tilt = tilt, orientation = orientation))
            } else {
                out.add(InkPoint(x = x, y = y, t = t, pressure = pressure))
            }
        }
        return out
    }
}

private fun ByteArray?.contentEqualsNullable(other: ByteArray?): Boolean {
    if (this === other) return true
    if (this == null || other == null) return false
    return this.contentEquals(other)
}
