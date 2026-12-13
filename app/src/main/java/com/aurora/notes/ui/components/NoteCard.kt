package com.aurora.notes.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.notes.data.InkNotePreviewTuple
import com.aurora.notes.model.Note
import com.aurora.notes.model.NoteType
import com.aurora.notes.ui.theme.AuroraDangerRed
import com.aurora.notes.ui.theme.AuroraRoyalViolet
import com.aurora.notes.util.LinkHelper
import com.aurora.notes.util.PrivateStorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val NOTE_CARD_IMAGE_MARKER_REGEX = Regex("\\[\\[AURORA_IMG:[^\\]]+\\]\\]")
private val NOTE_CARD_HTML_TAG_REGEX = Regex("<[^>]*>")
private const val NOTE_CARD_PREVIEW_SCAN_LIMIT = 2048
private const val NOTE_CARD_PREVIEW_MAX_CHARS = 260
private const val NOTE_CARD_PREVIEW_MAX_LINES = 4

/**
 * Extracts a compact bounded excerpt for NoteCard previews without running regexes,
 * link detection, or Android StaticLayout text shaping across 30,000+ character notes.
 */
internal fun buildBoundedNoteCardPreview(rawContent: String): String {
    if (rawContent.isBlank()) return ""
    val head = if (rawContent.length > NOTE_CARD_PREVIEW_SCAN_LIMIT) {
        rawContent.substring(0, NOTE_CARD_PREVIEW_SCAN_LIMIT)
    } else {
        rawContent
    }
    val cleaned = head
        .replace(NOTE_CARD_IMAGE_MARKER_REGEX, "")
        .replace(NOTE_CARD_HTML_TAG_REGEX, "")
        .replace("&nbsp;", " ")
        .replace("\r\n", "\n")
        .replace("\r", "\n")

    val result = StringBuilder(NOTE_CARD_PREVIEW_MAX_CHARS + 4)
    var lineCount = 0
    var truncated = rawContent.length > NOTE_CARD_PREVIEW_SCAN_LIMIT

    for (rawLine in cleaned.lineSequence()) {
        val trimmedEnd = rawLine.trimEnd()
        if (trimmedEnd.isBlank()) continue
        if (lineCount >= NOTE_CARD_PREVIEW_MAX_LINES) {
            truncated = true
            break
        }
        val sepLen = if (result.isNotEmpty()) 1 else 0
        val remaining = NOTE_CARD_PREVIEW_MAX_CHARS - result.length - sepLen
        if (remaining <= 0) {
            truncated = true
            break
        }
        if (sepLen > 0) result.append('\n')
        if (trimmedEnd.length > remaining) {
            result.append(trimmedEnd.substring(0, remaining).trimEnd())
            truncated = true
            break
        } else {
            result.append(trimmedEnd)
        }
        lineCount++
    }

    val text = result.toString().trim()
    if (text.isEmpty()) return ""
    return if (truncated && !text.endsWith("…")) "$text…" else text
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    note: Note,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
    onToggleCheckItem: (String) -> Unit,
    onUnarchive: (() -> Unit)? = null,
    onHide: (() -> Unit)? = null,
    onRestoreFromHidden: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onDeleteTag: ((String) -> Unit)? = null,
    isHiddenSpace: Boolean = false,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    inkPreview: InkNotePreviewTuple? = null,
    modifier: Modifier = Modifier
) {
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongClick by rememberUpdatedState(onLongClick)

    val formattedDate = remember(note.updatedAt) {
        SimpleDateFormat("MMM d, h:mm a", Locale.US).format(Date(note.updatedAt))
    }

    val plainTextPreview = remember(note.content) {
        buildBoundedNoteCardPreview(note.content)
    }

    val cardBorder = if (isSelected) {
        BorderStroke(2.dp, AuroraRoyalViolet)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    }

    val cardContainerColor = if (isSelected) {
        AuroraRoyalViolet.copy(alpha = 0.10f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .then(
                if (currentOnLongClick != null) {
                    Modifier.combinedClickable(
                        onClick = { currentOnClick() },
                        onLongClick = { currentOnLongClick?.invoke() }
                    )
                } else {
                    Modifier.clickable { currentOnClick() }
                }
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = cardContainerColor
        ),
        border = cardBorder,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            // Header Row: Selection Indicator (if in multi-select mode), Title & Action icons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isSelectionMode) {
                        Icon(
                            imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = if (isSelected) "Selected" else "Not selected",
                            tint = if (isSelected) AuroraRoyalViolet else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }

                    Text(
                        text = if (note.title.isNotBlank()) note.title else "Untitled Note",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (!isSelectionMode) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (note.isArchived) {
                            if (onUnarchive != null) {
                                IconButton(
                                    onClick = onUnarchive,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Unarchive,
                                        contentDescription = "Restore Note from Archive",
                                        tint = AuroraRoyalViolet,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = "Delete",
                                    tint = AuroraDangerRed.copy(alpha = 0.75f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else if (isHiddenSpace) {
                            if (onRestoreFromHidden != null) {
                                IconButton(
                                    onClick = onRestoreFromHidden,
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Visibility,
                                        contentDescription = "Restore Note to Regular Notes",
                                        tint = AuroraRoyalViolet,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            if (onShare != null) {
                                IconButton(
                                    onClick = onShare,
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Share,
                                        contentDescription = "Share Note",
                                        tint = AuroraRoyalViolet.copy(alpha = 0.85f),
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = onTogglePin,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = if (note.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = if (note.isPinned) "Unpin" else "Pin",
                                    tint = if (note.isPinned) AuroraRoyalViolet else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        } else {
                            if (onHide != null) {
                                IconButton(
                                    onClick = onHide,
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.VisibilityOff,
                                        contentDescription = "Hide Note",
                                        tint = AuroraRoyalViolet.copy(alpha = 0.85f),
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            if (onShare != null) {
                                IconButton(
                                    onClick = onShare,
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Share,
                                        contentDescription = "Share Note",
                                        tint = AuroraRoyalViolet.copy(alpha = 0.85f),
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = onTogglePin,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = if (note.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = if (note.isPinned) "Unpin" else "Pin",
                                    tint = if (note.isPinned) AuroraRoyalViolet else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                    modifier = Modifier.size(15.dp)
                                )
                            }

                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = "Delete",
                                    tint = AuroraDangerRed.copy(alpha = 0.7f),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (note.isArchived) {
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = AuroraRoyalViolet.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, AuroraRoyalViolet.copy(alpha = 0.3f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = AuroraRoyalViolet,
                            modifier = Modifier.size(10.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Read-Only",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = AuroraRoyalViolet
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Body Preview (with purple link highlighting)
            if (plainTextPreview.isNotBlank()) {
                val annotatedPreview = remember(plainTextPreview) {
                    LinkHelper.buildLinkAnnotatedString(plainTextPreview)
                }
                Text(
                    text = annotatedPreview,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        fontSize = 12.sp
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Handwritten Ink Preview Window (rasterized 256px vector thumbnail from InkPage)
            if (note.noteType != NoteType.TEXT) {
                val inkBitmap = remember(inkPreview?.previewPng) {
                    val bytes = inkPreview?.previewPng
                    if (bytes != null && bytes.isNotEmpty()) {
                        runCatching {
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                        }.getOrNull()
                    } else {
                        null
                    }
                }
                if (inkBitmap != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFFBF9F5)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = inkBitmap,
                            contentDescription = "Handwriting note preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = AuroraRoyalViolet.copy(alpha = 0.88f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Brush,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(10.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Ink",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                } else if (note.noteType == NoteType.HANDWRITING) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFFBF9F5))
                            .border(BorderStroke(1.dp, Color(0xFFE5E0D8)), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Brush,
                                contentDescription = null,
                                tint = AuroraRoyalViolet,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Handwritten Note",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF55504A)
                                )
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            // Note Image Preview Window (Clicking the image preview opens the Note Editor)
            if (note.images.isNotEmpty()) {
                val firstImg = note.images.first()
                var previewBitmap by remember(firstImg.uri) {
                    mutableStateOf(PrivateStorageManager.getCachedNoteImageBitmap(firstImg.uri)?.asImageBitmap())
                }
                LaunchedEffect(firstImg.uri) {
                    if (previewBitmap == null) {
                        previewBitmap = withContext(Dispatchers.IO) {
                            PrivateStorageManager.loadDecryptedNoteImageDisplayBitmap(
                                rawPath = firstImg.uri,
                                maxDimensionPx = 720
                            )?.asImageBitmap()
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(96.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = previewBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = "Note image preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Image,
                            contentDescription = "Note image preview",
                            tint = AuroraRoyalViolet.copy(alpha = 0.7f),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    if (note.images.size > 1) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(6.dp)
                        ) {
                            Text(
                                text = "+${note.images.size - 1}",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Inline Checklist Preview (Read-only when archived)
            if (note.checklist.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    note.checklist.take(2).forEach { item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (isSelectionMode || note.isArchived) {
                                        onClick()
                                    } else {
                                        onToggleCheckItem(item.id)
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier.size(14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Checkbox(
                                    checked = item.completed,
                                    enabled = !note.isArchived,
                                    onCheckedChange = { _ ->
                                        if (isSelectionMode || note.isArchived) {
                                            onClick()
                                        } else {
                                            onToggleCheckItem(item.id)
                                        }
                                    },
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            val checklistAnnotated = remember(item.text) {
                                LinkHelper.buildLinkAnnotatedString(item.text.take(140))
                            }
                            Text(
                                text = checklistAnnotated,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.sp,
                                    textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None,
                                    color = if (item.completed) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f) else MaterialTheme.colorScheme.onSurface
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (note.checklist.size > 2) {
                        Text(
                            text = "+${note.checklist.size - 2} more",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Tags Row with Long Press Deletion (disabled when archived)
            if (note.tags.isNotEmpty()) {
                var pendingDeleteTag by remember { mutableStateOf<String?>(null) }

                if (pendingDeleteTag != null && !note.isArchived) {
                    AlertDialog(
                        onDismissRequest = { pendingDeleteTag = null },
                        title = { Text("Delete Tag #${pendingDeleteTag}?") },
                        text = {
                            Text(
                                "Deleting this tag will not delete your notes. Notes under #${pendingDeleteTag} will return to All.",
                                fontSize = 13.sp
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    val tag = pendingDeleteTag
                                    pendingDeleteTag = null
                                    if (tag != null) {
                                        onDeleteTag?.invoke(tag)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AuroraDangerRed)
                            ) {
                                Text("Delete Tag")
                            }
                        },
                        dismissButton = {
                            OutlinedButton(onClick = { pendingDeleteTag = null }) {
                                Text("Cancel")
                            }
                        }
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    note.tags.take(3).forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = AuroraRoyalViolet.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, AuroraRoyalViolet.copy(alpha = 0.25f)),
                            modifier = Modifier.combinedClickable(
                                onClick = { onClick() },
                                onLongClick = {
                                    if (!note.isArchived) {
                                        pendingDeleteTag = tag
                                    }
                                }
                            )
                        ) {
                            Text(
                                text = "#$tag",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AuroraRoyalViolet
                                ),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), thickness = 0.8.dp)
            Spacer(modifier = Modifier.height(6.dp))

            // Footer Row: Updated Date (Archived notes keep only the top-right Restore icon)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        modifier = Modifier.size(10.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    )
                }
            }
        }
    }
}
