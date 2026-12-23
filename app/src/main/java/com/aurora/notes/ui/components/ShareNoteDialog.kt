package com.aurora.notes.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aurora.notes.model.InkPage
import com.aurora.notes.model.InkStroke
import com.aurora.notes.model.Note
import com.aurora.notes.model.NoteType
import com.aurora.notes.model.PageBackground
import com.aurora.notes.ui.theme.AuroraRoyalViolet
import com.aurora.notes.ui.theme.LocalAuroraDarkTheme
import com.aurora.notes.ui.theme.LocalAuroraDynamicColors
import com.aurora.notes.util.NoteShareHelper
import com.aurora.notes.util.PrivateStorageManager
import com.aurora.notes.util.ShareNoteFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ShareNoteDialog(
    notes: List<Note>,
    initialInkByNoteId: Map<String, Pair<PageBackground, List<InkStroke>>> = emptyMap(),
    onLoadInkForNote: (suspend (String) -> Pair<InkPage?, List<InkStroke>>)? = null,
    onDismiss: () -> Unit
) {
    if (notes.isEmpty()) return

    val context = LocalContext.current
    val isDarkTheme = LocalAuroraDarkTheme.current
    val isDynamicColors = LocalAuroraDynamicColors.current
    val accentColor = if (isDynamicColors) MaterialTheme.colorScheme.primary else AuroraRoyalViolet

    // Hard single-note guard: strictly export ONLY the firstly selected note even under fast tap races.
    val plainNotes = remember(notes) {
        notes.take(1).map { PrivateStorageManager.decryptNoteFromRoom(it) }
    }
    val primaryNote = plainNotes.first()
    val isPngOnlyHandwriting = primaryNote.noteType == NoteType.HANDWRITING

    var selectedFormat by remember(primaryNote.id, isPngOnlyHandwriting) {
        mutableStateOf(
            if (isPngOnlyHandwriting) ShareNoteFormat.NOTE_IMAGE else ShareNoteFormat.MARKDOWN
        )
    }

    var resolvedInkByNoteId by remember(primaryNote.id, initialInkByNoteId) {
        mutableStateOf(initialInkByNoteId)
    }

    LaunchedEffect(primaryNote.id, primaryNote.noteType, initialInkByNoteId) {
        if (primaryNote.noteType != NoteType.TEXT &&
            !resolvedInkByNoteId.containsKey(primaryNote.id) &&
            onLoadInkForNote != null
        ) {
            val (page, strokes) = withContext(Dispatchers.IO) {
                onLoadInkForNote(primaryNote.id)
            }
            if (page != null && strokes.isNotEmpty()) {
                resolvedInkByNoteId = resolvedInkByNoteId + (primaryNote.id to (page.background to strokes))
            }
        }
    }

    val effectiveFormat = if (isPngOnlyHandwriting) ShareNoteFormat.NOTE_IMAGE else selectedFormat
    val availableFormats = remember(isPngOnlyHandwriting) {
        if (isPngOnlyHandwriting) listOf(ShareNoteFormat.NOTE_IMAGE) else ShareNoteFormat.entries.toList()
    }

    val formattedPreview = remember(plainNotes, effectiveFormat) {
        if (effectiveFormat == ShareNoteFormat.MARKDOWN) {
            NoteShareHelper.formatNotes(plainNotes, effectiveFormat, embedBase64Images = false)
        } else {
            ""
        }
    }

    val fullLengthNoteBitmap = remember(plainNotes, effectiveFormat, resolvedInkByNoteId, isDarkTheme) {
        if (effectiveFormat == ShareNoteFormat.NOTE_IMAGE) {
            runCatching {
                NoteShareHelper.renderNotesToFullLengthBitmap(
                    notes = plainNotes,
                    inkByNoteId = resolvedInkByNoteId,
                    isDarkTheme = isDarkTheme
                ).asImageBitmap()
            }.getOrNull()
        } else {
            null
        }
    }

    val suggestedFileName = remember(plainNotes, effectiveFormat) {
        NoteShareHelper.buildSuggestedFileName(plainNotes, effectiveFormat)
    }

    // Single-file picker for 1 note (or combined PNG)
    val createDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(effectiveFormat.mimeType)
    ) { targetUri ->
        if (targetUri != null) {
            val ok = NoteShareHelper.writeNoteToChosenUri(
                context = context,
                uri = targetUri,
                notes = plainNotes,
                format = effectiveFormat,
                inkByNoteId = resolvedInkByNoteId,
                isDarkTheme = isDarkTheme
            )
            if (ok) {
                Toast.makeText(
                    context,
                    "Saved $suggestedFileName to your chosen folder!",
                    Toast.LENGTH_LONG
                ).show()
                onDismiss()
            } else {
                Toast.makeText(
                    context,
                    "Could not write file to selected location.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    fun launchAndroidFolderFilePicker() {
        try {
            createDocLauncher.launch(suggestedFileName)
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Could not open Android File Picker: ${e.localizedMessage ?: "Unknown error"}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val adaptive = rememberAuroraAdaptiveLayout()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.4f)),
            tonalElevation = 10.dp,
            shadowElevation = 20.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = adaptive.dialogMaxWidth)
                .heightIn(max = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp * 0.90f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                .padding(if (adaptive.isCompactHeightLandscape) 16.dp else 20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Share & Export Note",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        modifier = Modifier.size(34.dp)
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(if (adaptive.isCompactHeightLandscape) 10.dp else 14.dp))

                // Format Selector: Markdown (.md) vs Note Image (.png) — PNG only for HANDWRITING notes
                Text(
                    text = if (isPngOnlyHandwriting) "EXPORT FORMAT (.PNG)" else "EXPORT FORMAT",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    availableFormats.forEach { format ->
                        val isSelected = effectiveFormat == format
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) accentColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.background,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) accentColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedFormat = format }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = format.label,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(if (adaptive.isCompactHeightLandscape) 10.dp else 14.dp))

                // File Name & Live Preview Box
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (effectiveFormat == ShareNoteFormat.NOTE_IMAGE) {
                                Icons.Default.Image
                            } else {
                                Icons.Default.Description
                            },
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = suggestedFileName,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (effectiveFormat != ShareNoteFormat.NOTE_IMAGE) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${formattedPreview.length} chars",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 220.dp)
                        .background(
                            color = MaterialTheme.colorScheme.background,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(10.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (effectiveFormat == ShareNoteFormat.NOTE_IMAGE && fullLengthNoteBitmap != null) {
                        Image(
                            bitmap = fullLengthNoteBitmap,
                            contentDescription = "Note image preview",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                        )
                    } else {
                        Text(
                            text = formattedPreview,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Action Buttons
                if (effectiveFormat == ShareNoteFormat.NOTE_IMAGE) {
                    // Primary action for Note Image: Save directly into Android Gallery
                    Button(
                        onClick = {
                            if (NoteShareHelper.saveNoteImageToGallery(context, plainNotes, resolvedInkByNoteId, isDarkTheme)) {
                                onDismiss()
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Image,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Save Note as Image to Android Gallery",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = {
                            NoteShareHelper.shareToAppsAndContacts(
                                context = context,
                                notes = plainNotes,
                                format = ShareNoteFormat.NOTE_IMAGE,
                                asFileAttachment = true,
                                inkByNoteId = resolvedInkByNoteId,
                                isDarkTheme = isDarkTheme
                            )
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Share Note Image to Apps & Contacts (PNG)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    // 1. Share Markdown (.md) with embedded images
                    Button(
                        onClick = {
                            NoteShareHelper.shareToAppsAndContacts(
                                context = context,
                                notes = plainNotes,
                                format = effectiveFormat,
                                asFileAttachment = true,
                                inkByNoteId = resolvedInkByNoteId,
                                isDarkTheme = isDarkTheme
                            )
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Share Note Markdown (.MD)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // 2. Save to Preferred Folder inside Android File Picker
                    OutlinedButton(
                        onClick = { launchAndroidFolderFilePicker() },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Save Markdown to Folder (Android File Picker)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
