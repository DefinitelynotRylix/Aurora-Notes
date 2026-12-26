package com.aurora.notes.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aurora.notes.data.InkNotePreviewTuple
import com.aurora.notes.model.Note
import com.aurora.notes.model.NoteType
import com.aurora.notes.ui.components.FrostedGlassVariant
import com.aurora.notes.ui.components.MorphingNotesGrid
import com.aurora.notes.ui.components.ViewModeRollableButton
import com.aurora.notes.ui.components.buildBoundedNoteCardPreview
import com.aurora.notes.ui.components.frostedAuroraSurface
import com.aurora.notes.ui.components.rememberAuroraAdaptiveLayout
import com.aurora.notes.ui.theme.AuroraDangerRed
import com.aurora.notes.ui.theme.AuroraRoyalViolet
import com.aurora.notes.ui.theme.LocalAuroraDynamicColors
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
    val isDynamicColors = LocalAuroraDynamicColors.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val accentColor = if (isDynamicColors) MaterialTheme.colorScheme.primary else AuroraRoyalViolet
    val dangerFg = if (isDark) Color(0xFFFB7185) else AuroraDangerRed
    val dialogBg = if (isDark) Color(0xFF1C1921) else Color(0xFFFFFFFF)
    val dialogHairline = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.09f else 0.08f)

    var showEmptyConfirmDialog by remember { mutableStateOf(false) }
    var pendingDeleteNote by remember { mutableStateOf<Note?>(null) }

    if (showEmptyConfirmDialog) {
        Dialog(
            onDismissRequest = { showEmptyConfirmDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = dialogBg,
                border = BorderStroke(0.8.dp, dialogHairline),
                tonalElevation = 0.dp,
                shadowElevation = if (isDark) 16.dp else 10.dp,
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .widthIn(max = 336.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Empty trash?",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.5.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (trashedNotes.size == 1) {
                                "This permanently deletes 1 note from this device. This cannot be undone."
                            } else {
                                "This permanently deletes all ${trashedNotes.size} notes from this device. This cannot be undone."
                            },
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }
                    HorizontalDivider(color = dialogHairline, thickness = 0.75.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { showEmptyConfirmDialog = false },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "Cancel",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            onClick = {
                                onEmptyTrash()
                                showEmptyConfirmDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AuroraDangerRed),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text("Empty Trash", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    val targetDeleteNote = pendingDeleteNote
    if (targetDeleteNote != null) {
        Dialog(
            onDismissRequest = { pendingDeleteNote = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = dialogBg,
                border = BorderStroke(0.8.dp, dialogHairline),
                tonalElevation = 0.dp,
                shadowElevation = if (isDark) 16.dp else 10.dp,
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .widthIn(max = 336.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Delete permanently?",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.5.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "\u201C${targetDeleteNote.title.ifBlank { "Untitled Note" }}\u201D will be removed from this device and cannot be restored.",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }
                    HorizontalDivider(color = dialogHairline, thickness = 0.75.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { pendingDeleteNote = null },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "Cancel",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            onClick = {
                                onDeletePermanently(targetDeleteNote.id)
                                pendingDeleteNote = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AuroraDangerRed),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text("Delete", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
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
            Spacer(modifier = Modifier.height(if (adaptive.isCompactHeightLandscape) 6.dp else if (adaptive.isTablet) 14.dp else 8.dp))

            // Open single-row Trash header on top to match Archive & Settings
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Trash",
                        color = MaterialTheme.colorScheme.onBackground,
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (adaptive.isCompactHeightLandscape) 17.sp else if (adaptive.isTablet) 24.sp else 22.sp
                        )
                    )
                    Text(
                        text = when {
                            trashedNotes.isEmpty() && searchQuery.isBlank() -> "Empty"
                            searchQuery.isNotBlank() -> "${trashedNotes.size} matching"
                            trashedNotes.size == 1 -> "1 item"
                            else -> "${trashedNotes.size} items"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                        modifier = Modifier.padding(bottom = if (adaptive.isCompactHeightLandscape) 1.dp else 2.dp)
                    )
                }

                if (trashedNotes.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(AuroraDangerRed.copy(alpha = if (isDark) 0.13f else 0.09f))
                            .clickable { showEmptyConfirmDialog = true }
                            .padding(horizontal = 11.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            tint = dangerFg,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Empty Trash",
                            color = dangerFg,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (adaptive.isCompactHeightLandscape) 6.dp else 10.dp))

            // Single borderless search row below the title, matching Archive
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(if (adaptive.isCompactHeightLandscape) 32.dp else 36.dp)
                        .frostedAuroraSurface(
                            shape = RoundedCornerShape(10.dp),
                            variant = FrostedGlassVariant.NEUTRAL,
                            borderWidth = 0.dp,
                            useBackdropBlur = false,
                            enableGlow = false
                        )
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
                            modifier = Modifier.size(if (adaptive.isCompactHeightLandscape) 14.dp else 15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = if (trashedNotes.isEmpty() && searchQuery.isEmpty()) {
                                        "Search trash..."
                                    } else {
                                        "Search ${trashedNotes.size} trashed note${if (trashedNotes.size == 1) "" else "s"}..."
                                    },
                                    fontSize = if (adaptive.isCompactHeightLandscape) 11.5.sp else 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.48f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = onSearchChange,
                                singleLine = true,
                                cursorBrush = SolidColor(accentColor),
                                textStyle = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = if (adaptive.isCompactHeightLandscape) 12.sp else 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchChange("") },
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Clear search",
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(5.dp))

                ViewModeRollableButton(
                    isGridView = isGridView,
                    onSelectGridView = onSelectGridView,
                    buttonSize = if (adaptive.isCompactHeightLandscape) 32.dp else 36.dp
                )
            }

            Spacer(modifier = Modifier.height(if (adaptive.isCompactHeightLandscape) 8.dp else 12.dp))

            if (trashedNotes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 84.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = if (isDark) 0.06f else 0.045f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (searchQuery.isBlank()) "Trash is empty" else "No matching notes",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (searchQuery.isBlank()) {
                                "Deleted notes appear here so you can restore them or remove them for good."
                            } else {
                                "Try a different search term or clear the filter."
                            },
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                        )
                        if (searchQuery.isNotBlank()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.onBackground.copy(alpha = if (isDark) 0.09f else 0.06f))
                                    .clickable { onSearchChange("") }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "Clear search",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }
                }
            } else {
                val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                MorphingNotesGrid(
                    isGridView = isGridView,
                    horizontalSpacing = adaptive.gridSpacing,
                    verticalSpacing = adaptive.gridSpacing,
                    contentPadding = PaddingValues(bottom = navBarBottom + if (adaptive.isCompactHeightLandscape) 64.dp else 96.dp),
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
                                isGridView = isGridView,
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
    isGridView: Boolean,
    inkPreview: InkNotePreviewTuple? = null,
    onClick: () -> Unit,
    onRestore: () -> Unit,
    onDeletePermanent: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDynamicColors = LocalAuroraDynamicColors.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val accentColor = if (isDynamicColors) MaterialTheme.colorScheme.primary else AuroraRoyalViolet
    val restoreFg = if (isDynamicColors) accentColor else if (isDark) Color(0xFFD8C2FF) else Color(0xFF4C1FC0)
    val dangerFg = if (isDark) Color(0xFFFB7185) else AuroraDangerRed
    val cardBg = if (isDark) Color(0xFF1C1921) else Color(0xFFFFFFFF)
    val hairline = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.08f else 0.07f)

    val formattedDate = remember(note.deletedAt, note.updatedAt) {
        SimpleDateFormat("MMM d", Locale.US).format(Date(note.deletedAt ?: note.updatedAt))
    }

    val plainText = remember(note.content) {
        buildBoundedNoteCardPreview(note.content)
    }

    val tagsSummary = remember(note.tags) {
        note.tags.take(2).joinToString(" ") { "#${it.removePrefix("#")}" }
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = cardBg,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(0.8.dp, hairline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(13.dp)) {
            Text(
                text = note.title.ifBlank { "Untitled Note" },
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                fontSize = if (isGridView) 13.5.sp else 15.sp,
                lineHeight = 18.sp,
                maxLines = if (isGridView) 2 else 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = if (!isGridView && tagsSummary.isNotBlank()) "Deleted $formattedDate \u00B7 $tagsSummary" else "Deleted $formattedDate",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.52f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (plainText.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = plainText,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f),
                    maxLines = if (isGridView) 3 else 2,
                    overflow = TextOverflow.Ellipsis
                )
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
                    Spacer(modifier = Modifier.height(8.dp))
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
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = hairline, thickness = 0.75.dp)
            Spacer(modifier = Modifier.height(9.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .then(if (isGridView) Modifier.weight(1f) else Modifier)
                        .height(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(accentColor.copy(alpha = if (isDark) 0.14f else 0.09f))
                        .clickable { onRestore() }
                        .padding(horizontal = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Restore,
                        contentDescription = null,
                        tint = restoreFg,
                        modifier = Modifier.size(13.5.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Restore",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = restoreFg,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isGridView) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(AuroraDangerRed.copy(alpha = if (isDark) 0.12f else 0.08f))
                            .clickable { onDeletePermanent() }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete permanently",
                            tint = dangerFg,
                            modifier = Modifier.size(14.5.dp)
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(AuroraDangerRed.copy(alpha = if (isDark) 0.12f else 0.08f))
                            .clickable { onDeletePermanent() }
                            .padding(horizontal = 11.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            tint = dangerFg,
                            modifier = Modifier.size(13.5.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Delete",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = dangerFg,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}
