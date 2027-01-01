package com.aurora.notes.ui.components

import android.graphics.BitmapFactory
import android.graphics.RectF
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Unarchive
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
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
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
import com.aurora.notes.ui.theme.LocalAuroraDarkTheme
import com.aurora.notes.ui.theme.NoteCardColor
import com.aurora.notes.ui.theme.NoteTheme
import com.aurora.notes.util.LinkHelper
import com.aurora.notes.util.NoteThemeCanvasRenderer
import com.aurora.notes.util.PrivateStorageManager
import com.aurora.notes.util.ReminderHelper
import com.aurora.notes.util.ReminderRepeat
import com.aurora.notes.util.ReminderStatus
import com.aurora.notes.util.SearchHighlightHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val NOTE_CARD_IMAGE_MARKER_REGEX = Regex("\\[\\[AURORA_IMG:[^\\]]+\\]\\]")
private val NOTE_CARD_UNCLOSED_IMAGE_MARKER_REGEX = Regex("\\[\\[AURORA_IMG:[^\\]]*$")
private val NOTE_CARD_HTML_TAG_REGEX = Regex("<[^>]*>")
private val NOTE_CARD_UNCLOSED_HTML_TAG_REGEX = Regex("<[^>]*$")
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
        .replace(NOTE_CARD_UNCLOSED_IMAGE_MARKER_REGEX, "")
        .replace(NOTE_CARD_HTML_TAG_REGEX, "")
        .replace(NOTE_CARD_UNCLOSED_HTML_TAG_REGEX, "")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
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
    onDeleteTag: ((String) -> Unit)? = null,
    isHiddenSpace: Boolean = false,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    inkPreview: InkNotePreviewTuple? = null,
    searchQuery: String = "",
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

    val isDarkTheme = LocalAuroraDarkTheme.current
    val searchHighlightBg = remember(isDarkTheme) {
        if (isDarkTheme) Color(0x57FACC15) else Color(0x94FDE047)
    }
    val searchHighlightFg = remember(isDarkTheme) {
        if (isDarkTheme) Color(0xFFFFFBEB) else Color(0xFF1E1A24)
    }
    val noteTheme = remember(note.noteTheme) { NoteTheme.fromId(note.noteTheme) }
    val isThemeActive = noteTheme != NoteTheme.PLAIN
    val themePalette = remember(noteTheme, isDarkTheme) { noteTheme.palette(isDarkTheme) }
    val cardColorToken = remember(note.cardColor, isThemeActive) {
        if (isThemeActive) NoteCardColor.DEFAULT else NoteCardColor.fromId(note.cardColor)
    }
    val defaultOutlineColor = MaterialTheme.colorScheme.outline
    val defaultSurfaceColor = MaterialTheme.colorScheme.surface
    val cardShape = remember { RoundedCornerShape(16.dp) }

    val cardBorderColor = when {
        isSelected -> AuroraRoyalViolet
        themePalette != null -> themePalette.chromeBorder
        cardColorToken != NoteCardColor.DEFAULT -> cardColorToken.cardBorder(isDarkTheme)
        else -> defaultOutlineColor
    }
    val cardBorder = remember(isSelected, cardBorderColor) {
        BorderStroke(if (isSelected) 2.dp else 1.dp, cardBorderColor)
    }

    val cardContainerColor = if (themePalette != null) {
        themePalette.bgMid
    } else if (cardColorToken != NoteCardColor.DEFAULT) {
        cardColorToken.cardSurface(isDarkTheme)
    } else if (isSelected) {
        if (isDarkTheme) Color(0xFF281D3D) else Color(0xFFF3EBFF)
    } else {
        defaultSurfaceColor
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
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
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
        border = cardBorder,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (isThemeActive) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawIntoCanvas { canvas ->
                        NoteThemeCanvasRenderer.drawThemeOnCanvas(
                            canvas = canvas.nativeCanvas,
                            rect = RectF(0f, 0f, size.width, size.height),
                            theme = noteTheme,
                            isDark = isDarkTheme
                        )
                    }
                }
            }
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

                    val titleDisplay = if (note.title.isNotBlank()) note.title else "Untitled Note"
                    val highlightedTitle = remember(titleDisplay, searchQuery, searchHighlightBg, searchHighlightFg) {
                        SearchHighlightHelper.buildHighlightedAnnotatedString(
                            text = titleDisplay,
                            query = searchQuery,
                            matchBackground = searchHighlightBg,
                            matchTextColor = searchHighlightFg
                        )
                    }
                    Text(
                        text = highlightedTitle,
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

            Spacer(modifier = Modifier.height(6.dp))

            // Body Preview (with purple link highlighting)
            if (plainTextPreview.isNotBlank()) {
                val annotatedPreview = remember(plainTextPreview, searchQuery, searchHighlightBg, searchHighlightFg) {
                    SearchHighlightHelper.applyHighlightsToAnnotatedString(
                        base = LinkHelper.buildLinkAnnotatedString(plainTextPreview),
                        query = searchQuery,
                        matchBackground = searchHighlightBg,
                        matchTextColor = searchHighlightFg
                    )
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
                            .background(Color(0xFFFBF9F5))
                            .border(BorderStroke(1.dp, Color(0xFFE5E0D8)), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = inkBitmap,
                            contentDescription = "Handwriting note preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xCC21182F),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Brush,
                                    contentDescription = null,
                                    tint = Color(0xFFD9B8FF),
                                    modifier = Modifier.size(10.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Ink",
                                    fontSize = 9.5.sp,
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
                        .background(MaterialTheme.colorScheme.background)
                        .border(BorderStroke(1.dp, defaultOutlineColor), RoundedCornerShape(10.dp)),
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
                            val checkAccent = MaterialTheme.colorScheme.primary
                            Box(
                                modifier = Modifier.size(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                AuroraAnimatedCheckbox(
                                    checked = item.completed,
                                    accentColor = checkAccent,
                                    size = 15.dp,
                                    enabled = !note.isArchived
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            val checklistAnnotated = remember(item.text, searchQuery, searchHighlightBg, searchHighlightFg) {
                                SearchHighlightHelper.applyHighlightsToAnnotatedString(
                                    base = LinkHelper.buildLinkAnnotatedString(item.text.take(140)),
                                    query = searchQuery,
                                    matchBackground = searchHighlightBg,
                                    matchTextColor = searchHighlightFg
                                )
                            }
                            val textColor by androidx.compose.animation.animateColorAsState(
                                targetValue = if (item.completed) {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.42f)
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                animationSpec = androidx.compose.animation.core.tween(durationMillis = 200),
                                label = "checklist_text_color"
                            )
                            Text(
                                text = checklistAnnotated,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.sp,
                                    textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None,
                                    color = textColor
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
                            color = MaterialTheme.colorScheme.background,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.combinedClickable(
                                onClick = { onClick() },
                                onLongClick = {
                                    if (!note.isArchived) {
                                        pendingDeleteTag = tag
                                    }
                                }
                            )
                        ) {
                            val tagText = "#$tag"
                            val highlightedTag = remember(tagText, searchQuery, searchHighlightBg, searchHighlightFg) {
                                SearchHighlightHelper.buildHighlightedAnnotatedString(
                                    text = tagText,
                                    query = searchQuery,
                                    matchBackground = searchHighlightBg,
                                    matchTextColor = searchHighlightFg
                                )
                            }
                            Text(
                                text = highlightedTag,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            val reminderAt = remember(note.reminderAt) { ReminderHelper.normalizeAt(note.reminderAt) }
            if (reminderAt != null) {
                val reminderStatus = remember(reminderAt) { ReminderHelper.getStatus(reminderAt) }
                val reminderRepeat = remember(note.reminderRepeat) { ReminderHelper.normalizeRepeat(note.reminderRepeat) }
                val reminderLabel = remember(reminderAt) { ReminderHelper.formatShortLabel(reminderAt) }
                val reminderTint = when (reminderStatus) {
                    ReminderStatus.OVERDUE -> AuroraDangerRed
                    ReminderStatus.TODAY -> AuroraRoyalViolet
                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = if (reminderStatus == ReminderStatus.OVERDUE) {
                            Icons.Default.NotificationsActive
                        } else {
                            Icons.Default.Notifications
                        },
                        contentDescription = null,
                        tint = reminderTint,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = reminderLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = reminderTint
                        )
                    )
                    if (reminderRepeat != ReminderRepeat.NONE) {
                        Icon(
                            imageVector = Icons.Default.Repeat,
                            contentDescription = "Repeats ${reminderRepeat.shortLabel}",
                            tint = reminderTint.copy(alpha = 0.85f),
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            HorizontalDivider(
                color = if (isThemeActive) {
                    if (isDarkTheme) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.10f)
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                },
                thickness = 1.dp
            )
            Spacer(modifier = Modifier.height(6.dp))

            // Footer Row: Updated Date
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isThemeActive) {
                        if (isDarkTheme) Color(0xB8120E17) else Color(0xB8FFFFFF)
                    } else {
                        Color.Transparent
                    }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = if (isThemeActive) {
                            Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        } else {
                            Modifier
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = if (isThemeActive) {
                                if (isDarkTheme) Color(0xFFF3ECFB).copy(alpha = 0.85f) else Color(0xFF2B2435).copy(alpha = 0.78f)
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                            },
                            modifier = Modifier.size(10.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = formattedDate,
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                color = if (isThemeActive) {
                                    if (isDarkTheme) Color(0xFFF3ECFB) else Color(0xFF2B2435)
                                } else {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                                }
                            )
                        )
                    }
                }
            }
            }
        }
    }
}
