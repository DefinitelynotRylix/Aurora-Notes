package com.aurora.notes.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.aurora.notes.data.InkNotePreviewTuple
import com.aurora.notes.model.Note
import com.aurora.notes.model.NoteType
import com.aurora.notes.ui.components.MorphingNotesGrid
import com.aurora.notes.ui.components.ViewModeRollableButton
import com.aurora.notes.ui.components.buildBoundedNoteCardPreview
import com.aurora.notes.ui.components.rememberAuroraAdaptiveLayout
import com.aurora.notes.ui.theme.AuroraDangerRed
import com.aurora.notes.ui.theme.AuroraRoyalViolet
import kotlinx.coroutines.flow.StateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrashScreen(
    trashedNotes: List<Note>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    isGridView: Boolean,
    onSelectGridView: (Boolean) -> Unit,
    onSelectNote: (Note) -> Unit = {},
    onRestoreNote: (String) -> Unit,
    onDeletePermanently: (String) -> Unit,
    onEmptyTrash: () -> Unit,
    inkPreviews: Map<String, InkNotePreviewTuple> = emptyMap(),
    selectedTabFlow: StateFlow<Int>? = null,
    modifier: Modifier = Modifier
) {
    val adaptive = rememberAuroraAdaptiveLayout()
    var showEmptyConfirmDialog by remember { mutableStateOf(false) }
    var pendingDeleteNote by remember { mutableStateOf<Note?>(null) }

    if (showEmptyConfirmDialog) {
        AlertDialog(
            modifier = Modifier.widthIn(max = adaptive.dialogMaxWidth),
            onDismissRequest = { showEmptyConfirmDialog = false },
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = AuroraDangerRed) },
            title = { Text("Permanently Empty Trash?") },
            text = {
                Text(
                    "This will permanently delete all ${trashedNotes.size} notes from your local device storage. This action cannot be undone.",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onEmptyTrash()
                        showEmptyConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AuroraDangerRed)
                ) {
                    Text("Yes, Empty All")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showEmptyConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val targetDeleteNote = pendingDeleteNote
    if (targetDeleteNote != null) {
        AlertDialog(
            modifier = Modifier.widthIn(max = adaptive.dialogMaxWidth),
            onDismissRequest = { pendingDeleteNote = null },
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = AuroraDangerRed) },
            title = { Text("Permanently Delete Note?") },
            text = {
                Text(
                    "Are you sure you want to permanently delete \"${targetDeleteNote.title.ifBlank { "Untitled Note" }}\" from your local device storage? This action cannot be undone.",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePermanently(targetDeleteNote.id)
                        pendingDeleteNote = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AuroraDangerRed)
                ) {
                    Text("Yes, Delete")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { pendingDeleteNote = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = adaptive.gridMaxWidth)
            .padding(horizontal = adaptive.horizontalPadding)
    ) {
        Spacer(modifier = Modifier.height(if (adaptive.isCompactHeightLandscape) 6.dp else if (adaptive.isTablet) 14.dp else 10.dp))

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(if (adaptive.isCompactHeightLandscape) 10.dp else 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Trash",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "${trashedNotes.size} item${if (trashedNotes.size == 1) "" else "s"} in trash",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        )
                    }

                    if (trashedNotes.isNotEmpty()) {
                        Button(
                            onClick = { showEmptyConfirmDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = AuroraDangerRed.copy(alpha = 0.12f)),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = AuroraDangerRed, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Empty Trash", color = AuroraDangerRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (trashedNotes.isNotEmpty() || searchQuery.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(if (adaptive.isCompactHeightLandscape) 6.dp else 12.dp))
                    if (adaptive.isCompactHeightLandscape) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.background,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp)
                            ) {
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Search trashed notes...",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.48f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = onSearchChange,
                                        singleLine = true,
                                        cursorBrush = SolidColor(AuroraRoyalViolet),
                                        textStyle = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 12.5.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { onSearchChange("") },
                                        modifier = Modifier.size(22.dp)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            placeholder = { Text("Search trashed notes...", fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(if (adaptive.isCompactHeightLandscape) 6.dp else 12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (searchQuery.isBlank()) "Trashed Items" else "Search Results (${trashedNotes.size})",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                )
            )

            ViewModeRollableButton(
                isGridView = isGridView,
                onSelectGridView = onSelectGridView,
                buttonSize = 38.dp
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (trashedNotes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 80.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (searchQuery.isBlank()) "Trash is empty" else "No matching trashed notes",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                    )
                )
            }
        } else {
            MorphingNotesGrid(
                isGridView = isGridView,
                horizontalSpacing = adaptive.gridSpacing,
                verticalSpacing = adaptive.gridSpacing,
                contentPadding = PaddingValues(bottom = if (adaptive.isCompactHeightLandscape) 56.dp else 88.dp),
                selectedTabFlow = selectedTabFlow,
                tabIndex = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                trashedNotes.forEach { note ->
                    key(note.id) {
                        TrashedNoteCard(
                            note = note,
                            inkPreview = inkPreviews[note.id],
                            onClick = { onSelectNote(note) },
                            onRestore = { onRestoreNote(note.id) },
                            onDeletePermanent = { pendingDeleteNote = note },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun TrashedNoteCard(
    note: Note,
    inkPreview: InkNotePreviewTuple? = null,
    onClick: () -> Unit,
    onRestore: () -> Unit,
    onDeletePermanent: () -> Unit,
    modifier: Modifier = Modifier
) {
    val formattedDate = remember(note.deletedAt, note.updatedAt) {
        SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(note.deletedAt ?: note.updatedAt))
    }

    val plainText = remember(note.content) {
        buildBoundedNoteCardPreview(note.content)
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = note.title.ifBlank { "Untitled Note" },
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            if (plainText.isNotBlank()) {
                Text(
                    text = plainText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        fontSize = 11.sp
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (note.noteType != NoteType.TEXT) {
                val inkBmp = remember(inkPreview?.previewPng) {
                    val bytes = inkPreview?.previewPng
                    if (bytes != null && bytes.isNotEmpty()) {
                        runCatching {
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                        }.getOrNull()
                    } else {
                        null
                    }
                }
                if (inkBmp != null) {
                    Image(
                        bitmap = inkBmp,
                        contentDescription = "Handwriting note preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(88.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFFBF9F5))
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            Text(
                text = "Deleted $formattedDate",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onRestore,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(14.dp), tint = AuroraRoyalViolet)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Restore", fontSize = 11.sp, color = AuroraRoyalViolet)
                }

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = onDeletePermanent,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = "Purge", tint = AuroraDangerRed, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
