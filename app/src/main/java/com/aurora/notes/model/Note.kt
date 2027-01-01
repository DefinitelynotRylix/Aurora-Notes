package com.aurora.notes.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

data class ChecklistItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val completed: Boolean = false
)

data class NoteImage(
    val id: String = UUID.randomUUID().toString(),
    val uri: String,
    val isExpanded: Boolean = false
)

@Entity(
    tableName = "notes",
    indices = [
        Index(value = ["noteType"]),
        Index(value = ["updatedAt"])
    ]
)
data class Note(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val noteType: NoteType = NoteType.TEXT,
    val content: String = "",
    val styleSpansJson: String = "",
    val checklist: List<ChecklistItem> = emptyList(),
    val images: List<NoteImage> = emptyList(),
    val tags: List<String> = emptyList(),
    val category: String = "",
    val cardColor: String = "",
    val noteTheme: String = "",
    val reminderAt: Long? = null,
    val reminderRepeat: String = "none",
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isHidden: Boolean = false,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

