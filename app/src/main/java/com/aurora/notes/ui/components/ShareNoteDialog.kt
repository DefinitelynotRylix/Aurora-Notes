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

    val dialogBg = if (isDarkTheme) Color(0xFF1C1921) else Color(0xFFFFFFFF)
    val dialogWellBg = if (isDarkTheme) Color.White.copy(alpha = 0.055f) else Color(0xFF1E1A24).copy(alpha = 0.045f)
    val dialogHairline = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDarkTheme) 0.09f else 0.08f)
    val dialogMutedText = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.56f)
    val segActiveBg = if (isDarkTheme) Color(0xFF2C2636) else Color(0xFFFFFFFF)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = dialogBg,
            border = BorderStroke(0.8.dp, dialogHairline),
            tonalElevation = 0.dp,
            shadowElevation = if (isDarkTheme) 18.dp else 12.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = adaptive.dialogMaxWidth)
                .heightIn(max = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp * 0.90f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(if (adaptive.isCompactHeightLandscape) 16.dp else 20.dp),
                verticalArrangement = Arrangement.spacedBy(if (adaptive.isCompactHeightLandscape) 12.dp else 14.dp)
            ) {
                // Clean Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Share note",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.5.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onDismiss() }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = dialogMutedText,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                // Segmented Format Switcher
                if (!isPngOnlyHandwriting) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(dialogWellBg)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        availableFormats.forEach { format ->
                            val isSelected = effectiveFormat == format
                            val shortLabel = if (format == ShareNoteFormat.MARKDOWN) "Markdown" else "Image"
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) segActiveBg else Color.Transparent,
                                shadowElevation = if (isSelected && !isDarkTheme) 1.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 38.dp)
                                    .clickable { selectedFormat = format }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (format == ShareNoteFormat.NOTE_IMAGE) {
                                            Icons.Default.Image
                                        } else {
                                            Icons.Default.Description
                                        },
                                        contentDescription = null,
                                        tint = if (isSelected) MaterialTheme.colorScheme.onSurface else dialogMutedText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = shortLabel,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else dialogMutedText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Handwritten notes export as PNG image",
                        fontSize = 12.sp,
                        color = dialogMutedText
                    )
                }

                // File Meta & Borderless Tonal Preview
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = suggestedFileName,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = dialogMutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (effectiveFormat != ShareNoteFormat.NOTE_IMAGE) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${formattedPreview.length} chars",
                                fontSize = 11.sp,
                                color = dialogMutedText.copy(alpha = 0.8f)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 220.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(dialogWellBg)
                            .padding(12.dp)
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
                        } else if (effectiveFormat == ShareNoteFormat.NOTE_IMAGE) {
                            Text(
                                text = "Rendering preview...",
                                fontSize = 12.sp,
                                color = dialogMutedText,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        } else {
                            Text(
                                text = formattedPreview,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f)
                            )
                        }
                    }
                }

                // Action Buttons
                if (effectiveFormat == ShareNoteFormat.NOTE_IMAGE) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = dialogWellBg,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                                .clickable {
                                    NoteShareHelper.shareToAppsAndContacts(
                                        context = context,
                                        notes = plainNotes,
                                        format = ShareNoteFormat.NOTE_IMAGE,
                                        asFileAttachment = true,
                                        inkByNoteId = resolvedInkByNoteId,
                                        isDarkTheme = isDarkTheme
                                    )
                                    onDismiss()
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Share",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Button(
                            onClick = {
                                if (NoteShareHelper.saveNoteImageToGallery(context, plainNotes, resolvedInkByNoteId, isDarkTheme)) {
                                    onDismiss()
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Save image",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Share note",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = dialogWellBg,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .clickable { launchAndroidFolderFilePicker() }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FolderOpen,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Save file",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = dialogWellBg,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .clickable {
                                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                        clipboard?.setPrimaryClip(
                                            android.content.ClipData.newPlainText(
                                                primaryNote.title.ifBlank { "Aurora Note" },
                                                formattedPreview
                                            )
                                        )
                                        Toast.makeText(context, "Copied Markdown to clipboard", Toast.LENGTH_SHORT).show()
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Description,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Copy",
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
        }
    }
}
