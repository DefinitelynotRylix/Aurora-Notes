package com.aurora.notes.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aurora.notes.model.Note
import com.aurora.notes.ui.components.FrostedAuroraSwitch
import com.aurora.notes.ui.components.FrostedGlassVariant
import com.aurora.notes.ui.components.MorphingNotesGrid
import com.aurora.notes.ui.components.NoteCard
import com.aurora.notes.ui.components.QuickCaptureBar
import com.aurora.notes.ui.components.QuickCaptureDraft
import com.aurora.notes.ui.components.RemindersOverviewPanel
import com.aurora.notes.ui.components.SelectionActionBarState
import com.aurora.notes.ui.components.ShareNoteDialog
import com.aurora.notes.ui.components.SortMenuRollableButton
import com.aurora.notes.ui.components.ViewModeRollableButton
import com.aurora.notes.ui.components.frostedAuroraSurface
import com.aurora.notes.ui.components.rememberAuroraAdaptiveLayout
import com.aurora.notes.util.NoteSortOption
import com.aurora.notes.util.ReminderFilterMode
import com.aurora.notes.util.ReminderHelper
import com.aurora.notes.util.ReminderSnoozePreset
import kotlinx.coroutines.delay
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import com.aurora.notes.data.InkNotePreviewTuple
import com.aurora.notes.model.InkPage
import com.aurora.notes.model.InkStroke
import com.aurora.notes.ui.theme.AuroraDangerRed
import com.aurora.notes.ui.theme.AuroraRoyalViolet
import com.aurora.notes.ui.theme.LocalAuroraDarkTheme
import com.aurora.notes.ui.theme.LocalAuroraDynamicColors
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun NotesScreen(
    notes: List<Note>,
    userTags: List<String> = emptyList(),
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    isGridView: Boolean,
    onSelectGridView: (Boolean) -> Unit,
    sortOption: NoteSortOption = NoteSortOption.MANUAL,
    onSelectSortOption: ((NoteSortOption) -> Unit)? = null,
    onSelectNote: (Note) -> Unit,
    onTogglePin: (Note) -> Unit,
    onDeleteNote: (String) -> Unit,
    onDeleteNotesBatch: (List<String>) -> Unit = { ids -> ids.forEach(onDeleteNote) },
    onArchiveNotesBatch: (List<String>) -> Unit = {},
    onUnarchiveNote: (String) -> Unit = {},
    onUnarchiveNotesBatch: (List<String>) -> Unit = { ids -> ids.forEach(onUnarchiveNote) },
    onHideNote: (String) -> Unit = {},
    onHideNotesBatch: (List<String>) -> Unit = { ids -> ids.forEach(onHideNote) },
    onRestoreHiddenNote: (String) -> Unit = {},
    onRestoreHiddenNotesBatch: (List<String>) -> Unit = { ids -> ids.forEach(onRestoreHiddenNote) },
    onToggleCheckItem: (String, String) -> Unit,
    onSaveNoteDetails: (Note) -> Unit = {},
    onReorderNotes: (List<String>) -> Unit = {},
    onTagNotesBatch: (List<String>, List<String>) -> Unit = { _, _ -> },
    onCreateTag: (String) -> Unit = {},
    onDeleteTag: ((String) -> Unit)? = null,
    isArchiveTab: Boolean = false,
    isHiddenSpace: Boolean = false,
    onTriggerHiddenSpaceUnlock: () -> Unit = {},
    isActiveTab: Boolean = true,
    selectedTabFlow: StateFlow<Int>? = null,
    tabIndex: Int = if (isArchiveTab) 1 else 0,
    inkPreviews: Map<String, InkNotePreviewTuple> = emptyMap(),
    onLoadInkForNote: (suspend (String) -> Pair<InkPage?, List<InkStroke>>)? = null,
    isTagsRailExpanded: Boolean = true,
    onSetTagsRailExpanded: (Boolean) -> Unit = {},
    onSelectionBarStateChange: (SelectionActionBarState) -> Unit = {},
    onQuickSaveNote: ((QuickCaptureDraft) -> Unit)? = null,
    onExpandQuickDraft: ((QuickCaptureDraft) -> Unit)? = null,
    onCompleteReminder: ((Note) -> Unit)? = null,
    onSnoozeReminder: ((Note, ReminderSnoozePreset) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDarkTheme = LocalAuroraDarkTheme.current
    val isDynamicColors = LocalAuroraDynamicColors.current
    val accentPrimary = if (isDynamicColors) MaterialTheme.colorScheme.primary else AuroraRoyalViolet
    val tagAccentColor = if (isDynamicColors) {
        MaterialTheme.colorScheme.primary
    } else if (isDarkTheme) Color(0xFFC296FD) else AuroraRoyalViolet
    var reminderFilter by remember { mutableStateOf(ReminderFilterMode.ALL) }
    val hasAnyReminder = remember(notes, isArchiveTab) {
        !isArchiveTab && notes.any { it.reminderAt != null }
    }
    var reminderClock by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(hasAnyReminder) {
        if (!hasAnyReminder) return@LaunchedEffect
        reminderClock = System.currentTimeMillis()
        while (true) {
            delay(60_000L)
            reminderClock = System.currentTimeMillis()
        }
    }
    val reminderCounts = remember(notes, reminderClock, isArchiveTab) {
        if (isArchiveTab) {
            com.aurora.notes.util.ReminderCounts(0, 0, 0)
        } else {
            ReminderHelper.countActiveReminders(notes, reminderClock)
        }
    }
    // Optimistic reorder state so reordered notes stay in their new position immediately without jumping back
    var optimisticOrderedIds by remember { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(notes) {
        optimisticOrderedIds = null
    }
    val displayNotes = remember(notes, optimisticOrderedIds, reminderFilter, reminderClock, isArchiveTab) {
        val scoped = if (!isArchiveTab && reminderFilter != ReminderFilterMode.ALL) {
            ReminderHelper.filterByScope(notes, reminderFilter, reminderClock)
        } else {
            notes
        }
        val order = optimisticOrderedIds
        if (order == null) {
            scoped
        } else {
            val byId = scoped.associateBy { it.id }
            val ordered = order.mapNotNull { byId[it] }
            val remaining = scoped.filter { it.id !in order.toSet() }
            ordered + remaining
        }
    }
    // Combine persisted user-created tags + any tags present on notes (Archive uses strictly archived-note tags)
    val createdTags = remember(userTags, notes, isArchiveTab) {
        val raw = if (isArchiveTab) userTags else (userTags + notes.flatMap { it.tags })
        raw
            .map { it.trim().removePrefix("#").trim() }
            .filter { it.isNotBlank() && !it.equals("All", ignoreCase = true) }
            .distinctBy { it.lowercase() }
    }

    var showCreateTagDialog by remember { mutableStateOf(false) }
    var newTagName by remember { mutableStateOf("") }
    var pendingDeleteTag by remember { mutableStateOf<String?>(null) }

    // Multi-selection state (Hold down on note to select one or multiple notes, or drag to reorder)
    val selectedNoteIds = remember { mutableStateListOf<String>() }
    val isSelectionMode = selectedNoteIds.isNotEmpty()
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }
    var lastHoldEndTimeMs by remember { mutableLongStateOf(0L) }

    // Share dialog state
    var notesToShare by remember { mutableStateOf<List<Note>>(emptyList()) }

    // Batch Tag Together dialog state (when multiple notes are selected)
    var showBatchTagDialog by remember { mutableStateOf(false) }
    var batchTagInput by remember { mutableStateOf("") }
    val batchSelectedTags = remember { mutableStateListOf<String>() }

    val adaptive = rememberAuroraAdaptiveLayout()

    // Edit Note Details dialog state (opened from long-press selection bar)
    var editingDetailsNote by remember { mutableStateOf<Note?>(null) }
    var detailsTitle by remember { mutableStateOf("") }
    val detailsTags = remember { mutableStateListOf<String>() }
    var detailsNewTagInput by remember { mutableStateOf("") }
    var detailsIsPinned by remember { mutableStateOf(false) }

    fun openEditNoteDetailsDialog(target: Note) {
        editingDetailsNote = target
        detailsTitle = target.title
        detailsTags.clear()
        detailsTags.addAll(target.tags)
        detailsNewTagInput = ""
        detailsIsPinned = target.isPinned
    }

    // Clear selection cleanly when leaving this tab WITHOUT recomposing NotesScreen on tab switches
    LaunchedEffect(selectedTabFlow, tabIndex) {
        selectedTabFlow?.collect { currentTab ->
            if (currentTab != tabIndex && selectedNoteIds.isNotEmpty()) {
                selectedNoteIds.clear()
            }
        }
    }

    LaunchedEffect(isActiveTab) {
        if (!isActiveTab && selectedNoteIds.isNotEmpty()) {
            selectedNoteIds.clear()
        }
    }

    // Prune any selected IDs that are no longer in the visible notes list
    LaunchedEffect(notes) {
        val currentIds = notes.map { it.id }.toSet()
        selectedNoteIds.removeAll { it !in currentIds }
    }

    // Report bottom selection action bar state whenever selection changes on the active tab
    val currentNotes by rememberUpdatedState(notes)
    LaunchedEffect(isActiveTab, isSelectionMode, selectedNoteIds.size, isArchiveTab, isHiddenSpace) {
        val currentlyActive = selectedTabFlow?.let { it.value == tabIndex } ?: isActiveTab
        if (currentlyActive) {
            onSelectionBarStateChange(
                SelectionActionBarState(
                    isVisible = isSelectionMode,
                    selectedCount = selectedNoteIds.size,
                    isArchiveTab = isArchiveTab,
                    isHiddenSpace = isHiddenSpace,
                    onShareSelected = {
                        // Even if Share is tapped rapidly while 2+ notes are selected,
                        // strictly export ONLY the firstly selected note (preserving selection order).
                        val firstSelectedNote = selectedNoteIds.firstNotNullOfOrNull { id ->
                            currentNotes.firstOrNull { it.id == id }
                        }
                        if (firstSelectedNote != null) {
                            notesToShare = listOf(firstSelectedNote)
                        }
                    },
                    onTagSelected = {
                        batchTagInput = ""
                        batchSelectedTags.clear()
                        // Pre-populate tags that are already shared across all selected notes
                        val selectedNotes = currentNotes.filter { it.id in selectedNoteIds }
                        if (selectedNotes.isNotEmpty()) {
                            val common = selectedNotes.first().tags.filter { candidate ->
                                selectedNotes.all { n -> n.tags.any { it.equals(candidate, ignoreCase = true) } }
                            }
                            batchSelectedTags.addAll(common)
                        }
                        showBatchTagDialog = true
                    },
                    onArchiveOrRestoreSelected = {
                        val ids = selectedNoteIds.toList()
                        selectedNoteIds.clear()
                        when {
                            isHiddenSpace -> onRestoreHiddenNotesBatch(ids)
                            isArchiveTab -> onUnarchiveNotesBatch(ids)
                            else -> onArchiveNotesBatch(ids)
                        }
                    },
                    onHideSelected = {
                        val ids = selectedNoteIds.toList()
                        selectedNoteIds.clear()
                        onHideNotesBatch(ids)
                    },
                    onEditSelected = {
                        val target = currentNotes.firstOrNull { it.id in selectedNoteIds }
                        if (target != null) {
                            openEditNoteDetailsDialog(target)
                        }
                    },
                    onDeleteSelected = {
                        showBatchDeleteConfirm = true
                    },
                    onClearSelection = {
                        selectedNoteIds.clear()
                    }
                )
            )
        }
    }

    BackHandler(enabled = isSelectionMode) {
        selectedNoteIds.clear()
    }

    if (notesToShare.isNotEmpty()) {
        ShareNoteDialog(
            notes = notesToShare,
            onLoadInkForNote = onLoadInkForNote,
            onDismiss = { notesToShare = emptyList() }
        )
    }

    if (showBatchTagDialog && selectedNoteIds.isNotEmpty()) {
        Dialog(
            onDismissRequest = {
                showBatchTagDialog = false
                batchTagInput = ""
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.2.dp, accentPrimary.copy(alpha = 0.4f)),
                tonalElevation = 8.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = adaptive.dialogMaxWidth)
                    .heightIn(max = (adaptive.screenHeightDp * 0.90f).dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            horizontal = if (adaptive.isCompactHeightLandscape) 16.dp else 20.dp,
                            vertical = if (adaptive.isCompactHeightLandscape) 14.dp else 18.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(if (adaptive.isCompactHeightLandscape) 8.dp else 12.dp)
                ) {
                    Text(
                        text = "Tag ${selectedNoteIds.size} Selected Notes",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = "Create a new tag or choose from existing tags to group the selected notes together.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = batchTagInput,
                            onValueChange = { batchTagInput = it },
                            placeholder = { Text("Create new tag...", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(min = 120.dp)
                        )
                        Button(
                            onClick = {
                                val clean = batchTagInput.trim().removePrefix("#").trim()
                                if (clean.isNotBlank() && !clean.equals("All", ignoreCase = true)) {
                                    if (batchSelectedTags.none { it.equals(clean, ignoreCase = true) }) {
                                        batchSelectedTags.add(clean)
                                    }
                                    onCreateTag(clean)
                                    batchTagInput = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accentPrimary),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .widthIn(min = 72.dp)
                                .heightIn(min = 44.dp)
                        ) {
                            Text("Add", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }

                    val allAvailableTags = remember(createdTags, batchSelectedTags.size) {
                        (createdTags + batchSelectedTags)
                            .map { it.trim().removePrefix("#").trim() }
                            .filter { it.isNotBlank() }
                            .distinctBy { it.lowercase() }
                    }

                    if (allAvailableTags.isNotEmpty()) {
                        Text(
                            text = "Existing Tags",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            allAvailableTags.forEach { tag ->
                                val isSelected = batchSelectedTags.any { it.equals(tag, ignoreCase = true) }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) accentPrimary else accentPrimary.copy(alpha = 0.12f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) accentPrimary else accentPrimary.copy(alpha = 0.4f)
                                    ),
                                    modifier = Modifier.clickable {
                                        if (isSelected) {
                                            batchSelectedTags.removeAll { it.equals(tag, ignoreCase = true) }
                                        } else {
                                            batchSelectedTags.add(tag)
                                        }
                                    }
                                ) {
                                    Text(
                                        text = "#$tag",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSelected) Color.White else accentPrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                showBatchTagDialog = false
                                batchTagInput = ""
                            }
                        ) {
                            Text("Cancel")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val pendingTyped = batchTagInput.trim().removePrefix("#").trim()
                                if (pendingTyped.isNotBlank() && !pendingTyped.equals("All", ignoreCase = true)) {
                                    if (batchSelectedTags.none { it.equals(pendingTyped, ignoreCase = true) }) {
                                        batchSelectedTags.add(pendingTyped)
                                    }
                                    onCreateTag(pendingTyped)
                                }
                                val tagsToApply = batchSelectedTags.toList()
                                val targetIds = selectedNoteIds.toList()
                                showBatchTagDialog = false
                                batchTagInput = ""
                                if (tagsToApply.isNotEmpty() && targetIds.isNotEmpty()) {
                                    onTagNotesBatch(targetIds, tagsToApply)
                                    selectedNoteIds.clear()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accentPrimary)
                        ) {
                            Text("Apply Tags", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (editingDetailsNote != null) {
        Dialog(
            onDismissRequest = { editingDetailsNote = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.2.dp, accentPrimary.copy(alpha = 0.4f)),
                tonalElevation = 8.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = adaptive.dialogMaxWidth)
                    .heightIn(max = (adaptive.screenHeightDp * 0.90f).dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            horizontal = if (adaptive.isCompactHeightLandscape) 16.dp else 20.dp,
                            vertical = if (adaptive.isCompactHeightLandscape) 14.dp else 18.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(if (adaptive.isCompactHeightLandscape) 8.dp else 10.dp)
                ) {
                    Text(
                        text = "Edit Note Details",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    OutlinedTextField(
                        value = detailsTitle,
                        onValueChange = { detailsTitle = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        "Tags (Long-press a tag to delete)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )

                    val combinedTags = remember(createdTags, detailsTags.size) {
                        (createdTags + detailsTags).distinct()
                    }
                    if (combinedTags.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            combinedTags.forEach { tag ->
                                val isAttached = detailsTags.any { it.equals(tag, ignoreCase = true) }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isAttached) accentPrimary else accentPrimary.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, accentPrimary.copy(alpha = 0.4f)),
                                    modifier = Modifier.combinedClickable(
                                        onClick = {
                                            if (isAttached) {
                                                detailsTags.removeAll { it.equals(tag, ignoreCase = true) }
                                            } else {
                                                detailsTags.add(tag)
                                            }
                                        },
                                        onLongClick = { pendingDeleteTag = tag }
                                    )
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = "#$tag",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isAttached) Color.White else accentPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = detailsNewTagInput,
                            onValueChange = { detailsNewTagInput = it },
                            placeholder = { Text("Create new tag...", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(min = 120.dp)
                        )
                        Button(
                            onClick = {
                                val clean = detailsNewTagInput.trim().removePrefix("#").trim()
                                if (clean.isNotBlank() && detailsTags.none { it.equals(clean, ignoreCase = true) }) {
                                    detailsTags.add(clean)
                                    onCreateTag(clean)
                                    detailsNewTagInput = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accentPrimary),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .widthIn(min = 72.dp)
                                .heightIn(min = 44.dp)
                        ) {
                            Text("Add", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Pin note to top", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        FrostedAuroraSwitch(
                            checked = detailsIsPinned,
                            onCheckedChange = { detailsIsPinned = it }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { editingDetailsNote = null }) {
                            Text("Cancel")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val target = editingDetailsNote
                                if (target != null) {
                                    val updatedNote = target.copy(
                                        title = detailsTitle.trim().ifBlank { "Untitled Note" },
                                        tags = detailsTags.toList(),
                                        category = detailsTags.firstOrNull() ?: "",
                                        isPinned = detailsIsPinned,
                                        updatedAt = target.updatedAt
                                    )
                                    onSaveNoteDetails(updatedNote)
                                }
                                editingDetailsNote = null
                                selectedNoteIds.clear()
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accentPrimary)
                        ) {
                            Text("Save Note", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showBatchDeleteConfirm && selectedNoteIds.isNotEmpty()) {
        AlertDialog(
            modifier = Modifier.widthIn(max = adaptive.dialogMaxWidth),
            onDismissRequest = { showBatchDeleteConfirm = false },
            title = {
                Text(
                    text = "Move ${selectedNoteIds.size} Selected ${if (selectedNoteIds.size == 1) "Note" else "Notes"} to Trash?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Text(
                    text = "Move ${selectedNoteIds.size} selected ${if (selectedNoteIds.size == 1) "note" else "notes"} to Trash? You can restore them later from the Trash tab.",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val idsToDelete = selectedNoteIds.toList()
                        showBatchDeleteConfirm = false
                        selectedNoteIds.clear()
                        onDeleteNotesBatch(idsToDelete)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AuroraDangerRed)
                ) {
                    Text("Move to Trash (${selectedNoteIds.size})", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showBatchDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showCreateTagDialog) {
        AlertDialog(
            modifier = Modifier.widthIn(max = adaptive.dialogMaxWidth),
            onDismissRequest = {
                showCreateTagDialog = false
                newTagName = ""
            },
            title = {
                Text("Create New Tag", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            },
            text = {
                OutlinedTextField(
                    value = newTagName,
                    onValueChange = { newTagName = it },
                    placeholder = { Text("Tag name...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = newTagName.trim().removePrefix("#").trim()
                        if (clean.isNotBlank() && !clean.equals("All", ignoreCase = true)) {
                            onCreateTag(clean)
                            onSelectCategory(clean)
                        }
                        newTagName = ""
                        showCreateTagDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentPrimary)
                ) {
                    Text("Create", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showCreateTagDialog = false
                        newTagName = ""
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (pendingDeleteTag != null) {
        AlertDialog(
            modifier = Modifier.widthIn(max = adaptive.dialogMaxWidth),
            onDismissRequest = { pendingDeleteTag = null },
            title = { Text("Delete Tag #${pendingDeleteTag}?") },
            text = {
                Text(
                    "Deleting #${pendingDeleteTag} will remove the tag and return any notes under it back into All without deleting the notes.",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val tag = pendingDeleteTag
                        pendingDeleteTag = null
                        if (tag != null) {
                            if (selectedCategory.equals(tag, ignoreCase = true)) {
                                onSelectCategory("All")
                            }
                            onDeleteTag?.invoke(tag)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AuroraDangerRed)
                ) {
                    Text("Delete Tag", color = Color.White)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { pendingDeleteTag = null }) {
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
        Spacer(modifier = Modifier.height(if (adaptive.isCompactHeightLandscape) 6.dp else if (adaptive.isTablet) 14.dp else 8.dp))

        if (adaptive.isTablet) {
            // Tablet Header: Archive keeps its title on the left; Notes lets Search + View Toggle span cleanly to maximize space
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isArchiveTab) {
                    Column(modifier = Modifier.weight(1f).padding(end = if (adaptive.isCompactHeightLandscape) 10.dp else 16.dp)) {
                        Text(
                            text = "Archive",
                            color = MaterialTheme.colorScheme.onBackground,
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (adaptive.isCompactHeightLandscape) 17.sp else 24.sp
                            )
                        )
                        if (!adaptive.isCompactHeightLandscape) {
                            Text(
                                text = "Read-only archive",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.56f),
                                    fontSize = 12.sp
                                )
                            )
                        }
                    }
                }

                Row(
                    modifier = if (isArchiveTab) {
                        Modifier.widthIn(
                            min = if (adaptive.isCompactHeightLandscape) 200.dp else 260.dp,
                            max = if (adaptive.isCompactHeightLandscape) 320.dp else 420.dp
                        )
                    } else {
                        Modifier.fillMaxWidth()
                    },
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
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = if (isArchiveTab) "Search..." else "Search notes...",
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
                                    cursorBrush = SolidColor(accentPrimary),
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
                                    Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(13.dp))
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(5.dp))

                    if (onSelectSortOption != null) {
                        SortMenuRollableButton(
                            sortOption = sortOption,
                            onSelectSortOption = onSelectSortOption,
                            buttonSize = if (adaptive.isCompactHeightLandscape) 32.dp else 36.dp
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                    }

                    ViewModeRollableButton(
                        isGridView = isGridView,
                        onSelectGridView = onSelectGridView,
                        buttonSize = if (adaptive.isCompactHeightLandscape) 32.dp else 36.dp
                    )
                }
            }
        } else {
            // Compact Phone Header: Archive shows its title & read-only note; Notes starts directly with Search Bar to maximize UI space
            if (isArchiveTab) {
                Text(
                    text = "Archive",
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp
                    )
                )
                Text(
                    text = "Read-only archive",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.56f),
                        fontSize = 11.5.sp
                    )
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Search Bar & Grid/List Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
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
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = if (isArchiveTab) "Search archived notes..." else "Search notes...",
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
                                cursorBrush = SolidColor(accentPrimary),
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
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(13.dp))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(5.dp))

                if (onSelectSortOption != null) {
                    SortMenuRollableButton(
                        sortOption = sortOption,
                        onSelectSortOption = onSelectSortOption,
                        buttonSize = 36.dp
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                }

                ViewModeRollableButton(
                    isGridView = isGridView,
                    onSelectGridView = onSelectGridView,
                    buttonSize = 36.dp
                )
            }
        }

        Spacer(modifier = Modifier.height(if (adaptive.isCompactHeightLandscape) 6.dp else 10.dp))

        val haptic = LocalHapticFeedback.current
        val density = LocalDensity.current
        val gridScrollState = rememberScrollState()
        var pullTotalDy by remember { mutableFloatStateOf(0f) }
        var pullContentOffsetPx by remember { mutableFloatStateOf(0f) }
        var isPullingGesture by remember { mutableStateOf(false) }
        var didTriggerUnlockRelease by remember { mutableStateOf(false) }
        var hasRevealedLockDuringPull by remember { mutableStateOf(false) }
        val pullRevealStartPx = with(density) { 160.dp.toPx() }
        val pullThresholdPx = with(density) { 300.dp.toPx() }
        val maxPullContentPaddingPx = with(density) { 288.dp.toPx() }
        val animatedPullTotalDy by animateFloatAsState(
            targetValue = pullTotalDy,
            animationSpec = if (isPullingGesture || didTriggerUnlockRelease) {
                snap()
            } else {
                spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            },
            label = "pullTotalDyReturn"
        )
        val animatedPullContentOffsetPx by animateFloatAsState(
            targetValue = pullContentOffsetPx,
            animationSpec = if (isPullingGesture || didTriggerUnlockRelease) {
                snap()
            } else {
                spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            },
            label = "pullContentOffsetReturn"
        )
        LaunchedEffect(animatedPullTotalDy, isPullingGesture) {
            if (!isPullingGesture && animatedPullTotalDy <= 1f) {
                hasRevealedLockDuringPull = false
            }
        }

        @Composable
        fun RenderNotesGridOrEmpty(contentBottomPadding: Dp, modifier: Modifier = Modifier) {
            val enablePullToHidden = !isArchiveTab && !isHiddenSpace
            val currentOnTriggerHiddenUnlock by rememberUpdatedState(onTriggerHiddenSpaceUnlock)
            val pullModifier = if (enablePullToHidden) {
                Modifier.pointerInput(isSelectionMode, notes.isEmpty()) {
                    val touchSlopPx = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        if (isSelectionMode) return@awaitEachGesture
                        val isAtTopInitially = notes.isEmpty() || gridScrollState.value == 0
                        if (!isAtTopInitially) return@awaitEachGesture

                        var totalDx = 0f
                        var totalDy = 0f
                        var isPullingDown = false
                        var didTriggerArmedHaptic = false
                        var wasCancelled = false
                        var lastPos = down.position
                        val downTimeMs = down.uptimeMillis

                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                if (change == null || !change.pressed) {
                                    break
                                }
                                val stepDx = change.position.x - lastPos.x
                                val stepDy = change.position.y - lastPos.y
                                lastPos = change.position
                                totalDx += stepDx
                                totalDy += stepDy

                                if (!isPullingDown) {
                                    if (!notes.isEmpty() && gridScrollState.value > 0) {
                                        wasCancelled = true
                                        break
                                    }
                                    if (abs(totalDx) > touchSlopPx && abs(totalDx) > abs(totalDy) * 1.15f) {
                                        wasCancelled = true
                                        break
                                    }
                                    if (totalDy < -touchSlopPx) {
                                        wasCancelled = true
                                        break
                                    }
                                    // Yield cleanly to card long-press drag-to-reorder if pointer stays still
                                    if (change.uptimeMillis - downTimeMs > 300L) {
                                        wasCancelled = true
                                        break
                                    }
                                    if (totalDy > touchSlopPx && totalDy > abs(totalDx) * 1.25f) {
                                        isPullingDown = true
                                        isPullingGesture = true
                                        didTriggerUnlockRelease = false
                                        hasRevealedLockDuringPull = false
                                    }
                                }

                                if (isPullingDown) {
                                    change.consume()
                                    pullTotalDy = totalDy
                                    if (totalDy >= pullRevealStartPx) {
                                        hasRevealedLockDuringPull = true
                                    }
                                    val contentDamped = if (totalDy <= pullThresholdPx) {
                                        totalDy * 0.84f
                                    } else {
                                        pullThresholdPx * 0.84f + (totalDy - pullThresholdPx) * 0.35f
                                    }
                                    pullContentOffsetPx = contentDamped.coerceIn(0f, maxPullContentPaddingPx)

                                    val isArmedNow = totalDy >= pullThresholdPx
                                    if (!didTriggerArmedHaptic && isArmedNow) {
                                        didTriggerArmedHaptic = true
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    } else if (didTriggerArmedHaptic && totalDy < pullThresholdPx * 0.88f) {
                                        didTriggerArmedHaptic = false
                                    }
                                }
                            }
                        } finally {
                            val shouldUnlock = isPullingDown && !wasCancelled && pullTotalDy >= pullThresholdPx
                            didTriggerUnlockRelease = shouldUnlock
                            isPullingGesture = false
                            pullTotalDy = 0f
                            pullContentOffsetPx = 0f
                            if (shouldUnlock) {
                                hasRevealedLockDuringPull = false
                                currentOnTriggerHiddenUnlock()
                            }
                        }
                    }
                }
            } else {
                Modifier
            }

            val pullContentTopPadding = if (enablePullToHidden && animatedPullContentOffsetPx > 0.5f) {
                with(density) { animatedPullContentOffsetPx.toDp() }
            } else {
                0.dp
            }

            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .then(pullModifier)
            ) {
                if (notes.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                top = pullContentTopPadding,
                                bottom = contentBottomPadding,
                                start = 20.dp,
                                end = 20.dp
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.widthIn(max = 280.dp)
                        ) {
                            if (isHiddenSpace && searchQuery.isBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = accentPrimary.copy(alpha = if (isDarkTheme) 0.16f else 0.11f),
                                    border = BorderStroke(0.8.dp, accentPrimary.copy(alpha = 0.20f)),
                                    modifier = Modifier.size(56.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.VisibilityOff,
                                            contentDescription = null,
                                            tint = tagAccentColor,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                            }
                            Text(
                                text = when {
                                    searchQuery.isNotBlank() -> "No matching notes found"
                                    isArchiveTab -> "No archived notes"
                                    isHiddenSpace -> "No hidden notes yet"
                                    else -> "No notes yet"
                                },
                                fontSize = if (isHiddenSpace) 16.sp else 16.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = when {
                                    searchQuery.isNotBlank() -> "Try clearing your search query"
                                    isArchiveTab -> "Hold any note in the Notes tab to archive one or multiple notes"
                                    isHiddenSpace -> "Notes created or hidden here stay off your main list."
                                    else -> if (onQuickSaveNote != null) "Use the quick note bar above or tap + to write a note." else "Tap + to create a note"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f),
                                    lineHeight = 17.sp
                                ),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    val noteIds = remember(displayNotes) { displayNotes.map { it.id } }
                    val pinnedNoteIds = remember(displayNotes) { displayNotes.filter { it.isPinned }.map { it.id }.toSet() }
                    MorphingNotesGrid(
                        isGridView = isGridView,
                        horizontalSpacing = adaptive.gridSpacing,
                        verticalSpacing = adaptive.gridSpacing,
                        contentPadding = PaddingValues(top = pullContentTopPadding, bottom = contentBottomPadding),
                        itemIds = noteIds,
                        lockedItemIds = if (isArchiveTab) emptySet() else pinnedNoteIds,
                        onHoldNote = { heldId ->
                            if (heldId !in selectedNoteIds) {
                                selectedNoteIds.add(heldId)
                            }
                        },
                        onReleaseHoldWithoutDrag = { heldId ->
                            lastHoldEndTimeMs = System.currentTimeMillis()
                            if (heldId !in selectedNoteIds) {
                                selectedNoteIds.add(heldId)
                            }
                        },
                        onReorderNotes = { newOrderIds ->
                            lastHoldEndTimeMs = System.currentTimeMillis()
                            selectedNoteIds.clear()
                            optimisticOrderedIds = newOrderIds
                            onReorderNotes(newOrderIds)
                        },
                        selectedTabFlow = selectedTabFlow,
                        tabIndex = tabIndex,
                        scrollState = gridScrollState,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        displayNotes.forEach { note ->
                            key(note.id) {
                                val isNoteSelected = note.id in selectedNoteIds
                                NoteCard(
                                    note = note,
                                    isHiddenSpace = isHiddenSpace,
                                    isSelectionMode = isSelectionMode,
                                    isSelected = isNoteSelected,
                                    onClick = {
                                        if (System.currentTimeMillis() - lastHoldEndTimeMs >= 280L) {
                                            if (isSelectionMode) {
                                                if (isNoteSelected) {
                                                    selectedNoteIds.remove(note.id)
                                                } else {
                                                    selectedNoteIds.add(note.id)
                                                }
                                            } else {
                                                onSelectNote(note)
                                            }
                                        }
                                    },
                                    onLongClick = null,
                                    onTogglePin = { onTogglePin(note) },
                                    onDelete = {
                                        selectedNoteIds.remove(note.id)
                                        onDeleteNote(note.id)
                                    },
                                    onUnarchive = if (note.isArchived || isArchiveTab) {
                                        { onUnarchiveNote(note.id) }
                                    } else null,
                                    onToggleCheckItem = { itemId -> onToggleCheckItem(note.id, itemId) },
                                    onDeleteTag = onDeleteTag,
                                    inkPreview = inkPreviews[note.id],
                                    searchQuery = searchQuery,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // Pull-down Lock Indicator Overlay (regular Notes menu only, shown after pulling down past pullRevealStartPx,
                // and animates smoothly back on release if the lock didn't activate)
                val effectivePullDy = animatedPullTotalDy
                val showLockIndicator = enablePullToHidden && (
                    effectivePullDy >= pullRevealStartPx ||
                        (!isPullingGesture && !didTriggerUnlockRelease && hasRevealedLockDuringPull && effectivePullDy > pullRevealStartPx * 0.35f)
                )
                val isPullArmed = effectivePullDy >= pullThresholdPx
                val pullProgress = if (pullThresholdPx > pullRevealStartPx) {
                    ((effectivePullDy - pullRevealStartPx) / (pullThresholdPx - pullRevealStartPx)).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val indicatorVisibility = if (effectivePullDy >= pullRevealStartPx) {
                    ((effectivePullDy - pullRevealStartPx) / (pullRevealStartPx * 0.22f)).coerceIn(0.35f, 1f)
                } else {
                    ((effectivePullDy - pullRevealStartPx * 0.35f) / (pullRevealStartPx * 0.65f)).coerceIn(0f, 0.35f)
                }
                val indicatorScale = 0.78f + (indicatorVisibility * 0.22f)
                val indicatorOffsetY = with(density) { (-10).dp.toPx() * (1f - indicatorVisibility) }

                if (showLockIndicator) {
                    val circleBg = if (isPullArmed) {
                        accentPrimary
                    } else if (isDarkTheme) {
                        Color(0xFF1C1921)
                    } else {
                        Color.White
                    }
                    val circleBorderColor = if (isPullArmed) {
                        Color.White.copy(alpha = 0.22f)
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
                    }
                    val idleRingTint = if (isDarkTheme && !isDynamicColors) Color(0xFFC296FD) else accentPrimary

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp)
                            .graphicsLayer {
                                alpha = indicatorVisibility
                                scaleX = indicatorScale
                                scaleY = indicatorScale
                                translationY = indicatorOffsetY
                            }
                    ) {
                        Text(
                            text = if (isPullArmed) "Release to unlock" else "Pull down to unlock",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isPullArmed) idleRingTint else MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Surface(
                            shape = CircleShape,
                            color = circleBg,
                            border = BorderStroke(0.8.dp, circleBorderColor),
                            shadowElevation = 2.dp,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                CircularProgressIndicator(
                                    progress = { pullProgress },
                                    color = if (isPullArmed) Color.White else idleRingTint,
                                    trackColor = if (isPullArmed) Color.White.copy(alpha = 0.26f) else idleRingTint.copy(alpha = 0.16f),
                                    strokeWidth = 2.25.dp,
                                    modifier = Modifier.size(34.dp)
                                )
                                Icon(
                                    imageVector = if (isPullArmed) Icons.Default.LockOpen else Icons.Default.Lock,
                                    contentDescription = "Lock emblem",
                                    tint = if (isPullArmed) Color.White else idleRingTint,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        val tagChipShape = RoundedCornerShape(8.dp)
        val tagSelectedBg = if (isDynamicColors) accentPrimary else if (isDarkTheme) Color(0xFF7C3AED) else Color(0xFF5925DC)
        val tagNeutralBg = if (isDynamicColors) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f) else if (isDarkTheme) Color(0xFF1D1727) else Color(0xFFF4F1F8)
        val tagNeutralBorder = if (isDynamicColors) MaterialTheme.colorScheme.outlineVariant else if (isDarkTheme) Color(0xFF312642) else Color(0xFFE4DCF0)
        val tagNeutralText = if (isDynamicColors) MaterialTheme.colorScheme.onSurfaceVariant else if (isDarkTheme) Color(0xFFC7BED8) else Color(0xFF484455)
        val tagCreateBg = if (isDynamicColors) MaterialTheme.colorScheme.surface else if (isDarkTheme) Color(0xFF171220) else Color(0xFFFAF8FD)
        val tagCreateBorder = if (isDynamicColors) MaterialTheme.colorScheme.outlineVariant else if (isDarkTheme) Color(0xFF332846) else Color(0xFFDCD2EC)
        val tagCreateText = tagAccentColor
        val tagDangerBg = if (isDarkTheme) Color(0xFF2B1620) else Color(0xFFFFF1F3)
        val tagDangerBorder = if (isDarkTheme) Color(0xFF5B2336) else Color(0xFFFBCFE8)

        if (adaptive.isTablet) {
            // Tablet & Horizontal Phone layout: Collapsible Left-side Vertical Tag Rail beside Notes Grid
            val railWidth = if (adaptive.isCompactHeightLandscape) 136.dp else 164.dp

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                AnimatedVisibility(
                    visible = isTagsRailExpanded,
                    enter = expandHorizontally(expandFrom = Alignment.Start) + fadeIn(),
                    exit = shrinkHorizontally(shrinkTowards = Alignment.Start) + fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .width(railWidth)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(
                                end = if (adaptive.isCompactHeightLandscape) 8.dp else 12.dp,
                                bottom = if (adaptive.isCompactHeightLandscape) 56.dp else 84.dp
                            ),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Open/Close button above TAGS rail
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "TAGS",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                            )
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(tagChipShape)
                                    .background(tagNeutralBg, tagChipShape)
                                    .border(0.8.dp, tagNeutralBorder, tagChipShape)
                                    .clickable { onSetTagsRailExpanded(false) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ChevronLeft,
                                    contentDescription = "Hide tags",
                                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }

                        // "All" Button
                        val isAllSelected = selectedCategory.equals("All", ignoreCase = true) && reminderFilter == ReminderFilterMode.ALL
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(tagChipShape)
                                .background(if (isAllSelected) tagSelectedBg else tagNeutralBg, tagChipShape)
                                .let { base ->
                                    if (isAllSelected) base else base.border(0.8.dp, tagNeutralBorder, tagChipShape)
                                }
                                .clickable {
                                    reminderFilter = ReminderFilterMode.ALL
                                    onSelectCategory("All")
                                }
                        ) {
                            Text(
                                text = "All",
                                fontSize = 11.5.sp,
                                fontWeight = if (isAllSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isAllSelected) Color.White else tagNeutralText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = if (adaptive.isCompactHeightLandscape) 5.dp else 6.dp)
                            )
                        }

                        if (!isArchiveTab && (reminderCounts.overdue > 0 || reminderFilter == ReminderFilterMode.OVERDUE)) {
                            val active = reminderFilter == ReminderFilterMode.OVERDUE
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(tagChipShape)
                                    .background(if (active) Color(0xFFE11D48) else tagDangerBg, tagChipShape)
                                    .let { base ->
                                        if (active) base else base.border(0.8.dp, tagDangerBorder, tagChipShape)
                                    }
                                    .clickable {
                                        reminderFilter = if (active) ReminderFilterMode.ALL else ReminderFilterMode.OVERDUE
                                        if (!active) onSelectCategory("All")
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = if (adaptive.isCompactHeightLandscape) 5.dp else 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.NotificationsActive,
                                        contentDescription = "Overdue reminders",
                                        tint = if (active) Color.White else Color(0xFFE11D48),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "Overdue (${reminderCounts.overdue})",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (active) Color.White else Color(0xFFE11D48),
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        if (!isArchiveTab && (reminderCounts.reminders > 0 || reminderFilter == ReminderFilterMode.REMINDERS)) {
                            val active = reminderFilter == ReminderFilterMode.REMINDERS
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(tagChipShape)
                                    .background(if (active) tagSelectedBg else tagNeutralBg, tagChipShape)
                                    .let { base ->
                                        if (active) base else base.border(0.8.dp, tagNeutralBorder, tagChipShape)
                                    }
                                    .clickable {
                                        reminderFilter = if (active) ReminderFilterMode.ALL else ReminderFilterMode.REMINDERS
                                        if (!active) onSelectCategory("All")
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = if (adaptive.isCompactHeightLandscape) 5.dp else 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Notifications,
                                        contentDescription = "Reminders",
                                        tint = if (active) Color.White else tagCreateText,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "Reminders (${reminderCounts.reminders})",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (active) Color.White else tagCreateText,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // "+ Create Tag" Button (shown on main Notes tab)
                        if (!isArchiveTab) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(tagChipShape)
                                    .background(tagCreateBg, tagChipShape)
                                    .border(0.8.dp, tagCreateBorder, tagChipShape)
                                    .clickable { showCreateTagDialog = true }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = if (adaptive.isCompactHeightLandscape) 5.dp else 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Create Tag",
                                        tint = tagCreateText,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Create Tag",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = tagCreateText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // User Tags
                        createdTags.forEach { tag ->
                            val isTagSelected = selectedCategory.equals(tag, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(tagChipShape)
                                    .background(if (isTagSelected) tagSelectedBg else tagNeutralBg, tagChipShape)
                                    .let { base ->
                                        if (isTagSelected) base else base.border(0.8.dp, tagNeutralBorder, tagChipShape)
                                    }
                                    .combinedClickable(
                                        onClick = {
                                            if (isTagSelected) onSelectCategory("All") else onSelectCategory(tag)
                                        },
                                        onLongClick = {
                                            if (!isArchiveTab) pendingDeleteTag = tag
                                        }
                                    )
                            ) {
                                Text(
                                    text = "#$tag",
                                    fontSize = 11.sp,
                                    fontWeight = if (isTagSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isTagSelected) Color.White else tagNeutralText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = if (adaptive.isCompactHeightLandscape) 5.dp else 6.dp)
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    if (!isTagsRailExpanded) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(tagChipShape)
                                    .background(tagNeutralBg, tagChipShape)
                                    .border(0.8.dp, tagNeutralBorder, tagChipShape)
                                    .clickable { onSetTagsRailExpanded(true) }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.5.dp)
                                ) {
                                    Text(
                                        text = if (selectedCategory.equals("All", ignoreCase = true)) "TAGS" else "#$selectedCategory",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp,
                                        color = tagCreateText
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = "Open tags",
                                        tint = tagCreateText,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    val contentBottom = navBarBottom + if (adaptive.isCompactHeightLandscape) 64.dp else 96.dp
                    if (!isArchiveTab && !isHiddenSpace && reminderFilter == ReminderFilterMode.ALL && searchQuery.isBlank() && onQuickSaveNote != null && onExpandQuickDraft != null) {
                        QuickCaptureBar(
                            activeCategory = selectedCategory,
                            compact = adaptive.isCompactHeightLandscape,
                            onQuickSave = onQuickSaveNote,
                            onExpandToEditor = onExpandQuickDraft,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                    if (!isArchiveTab && !isHiddenSpace && reminderFilter != ReminderFilterMode.ALL && onCompleteReminder != null && onSnoozeReminder != null) {
                        RemindersOverviewPanel(
                            notes = notes,
                            mode = reminderFilter,
                            nowMs = reminderClock,
                            bottomPadding = contentBottom,
                            onOpenNote = onSelectNote,
                            onCompleteReminder = onCompleteReminder,
                            onSnoozeReminder = onSnoozeReminder,
                            onShowAllNotes = { reminderFilter = ReminderFilterMode.ALL },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    } else {
                        RenderNotesGridOrEmpty(
                            contentBottomPadding = contentBottom,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }
            }
        } else {
            // Portrait Phone Tag Filter Bar (compact matte chips)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isAllSelected = selectedCategory.equals("All", ignoreCase = true) && reminderFilter == ReminderFilterMode.ALL
                Box(
                    modifier = Modifier
                        .clip(tagChipShape)
                        .background(if (isAllSelected) tagSelectedBg else tagNeutralBg, tagChipShape)
                        .let { base ->
                            if (isAllSelected) base else base.border(0.8.dp, tagNeutralBorder, tagChipShape)
                        }
                        .clickable {
                            reminderFilter = ReminderFilterMode.ALL
                            onSelectCategory("All")
                        }
                ) {
                    Text(
                        text = "All",
                        fontSize = 11.5.sp,
                        fontWeight = if (isAllSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isAllSelected) Color.White else tagNeutralText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.5.dp)
                    )
                }

                if (!isArchiveTab && (reminderCounts.overdue > 0 || reminderFilter == ReminderFilterMode.OVERDUE)) {
                    val active = reminderFilter == ReminderFilterMode.OVERDUE
                    Box(
                        modifier = Modifier
                            .clip(tagChipShape)
                            .background(if (active) Color(0xFFE11D48) else tagDangerBg, tagChipShape)
                            .let { base ->
                                if (active) base else base.border(0.8.dp, tagDangerBorder, tagChipShape)
                            }
                            .clickable {
                                reminderFilter = if (active) ReminderFilterMode.ALL else ReminderFilterMode.OVERDUE
                                if (!active) onSelectCategory("All")
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = "Overdue reminders",
                                tint = if (active) Color.White else Color(0xFFE11D48),
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Overdue (${reminderCounts.overdue})",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) Color.White else Color(0xFFE11D48),
                                maxLines = 1
                            )
                        }
                    }
                }

                if (!isArchiveTab && (reminderCounts.reminders > 0 || reminderFilter == ReminderFilterMode.REMINDERS)) {
                    val active = reminderFilter == ReminderFilterMode.REMINDERS
                    Box(
                        modifier = Modifier
                            .clip(tagChipShape)
                            .background(if (active) tagSelectedBg else tagNeutralBg, tagChipShape)
                            .let { base ->
                                if (active) base else base.border(0.8.dp, tagNeutralBorder, tagChipShape)
                            }
                            .clickable {
                                reminderFilter = if (active) ReminderFilterMode.ALL else ReminderFilterMode.REMINDERS
                                if (!active) onSelectCategory("All")
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = "Reminders",
                                tint = if (active) Color.White else tagCreateText,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Reminders (${reminderCounts.reminders})",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) Color.White else tagCreateText,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (!isArchiveTab) {
                    Box(
                        modifier = Modifier
                            .clip(tagChipShape)
                            .background(tagCreateBg, tagChipShape)
                            .border(0.8.dp, tagCreateBorder, tagChipShape)
                            .clickable { showCreateTagDialog = true }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Create Tag",
                                tint = tagCreateText,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Create Tag",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = tagCreateText
                            )
                        }
                    }
                }

                createdTags.forEach { tag ->
                    val isTagSelected = selectedCategory.equals(tag, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .clip(tagChipShape)
                            .background(if (isTagSelected) tagSelectedBg else tagNeutralBg, tagChipShape)
                            .let { base ->
                                if (isTagSelected) base else base.border(0.8.dp, tagNeutralBorder, tagChipShape)
                            }
                            .combinedClickable(
                                onClick = {
                                    if (isTagSelected) onSelectCategory("All") else onSelectCategory(tag)
                                },
                                onLongClick = {
                                    if (!isArchiveTab) pendingDeleteTag = tag
                                }
                            )
                    ) {
                        Text(
                            text = "#$tag",
                            fontSize = 11.5.sp,
                            fontWeight = if (isTagSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isTagSelected) Color.White else tagNeutralText,
                            modifier = Modifier.padding(horizontal = 9.5.dp, vertical = 4.5.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val portraitBottom = navBarBottom + 96.dp
            if (!isArchiveTab && !isHiddenSpace && reminderFilter == ReminderFilterMode.ALL && searchQuery.isBlank() && onQuickSaveNote != null && onExpandQuickDraft != null) {
                QuickCaptureBar(
                    activeCategory = selectedCategory,
                    compact = false,
                    onQuickSave = onQuickSaveNote,
                    onExpandToEditor = onExpandQuickDraft,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
            if (!isArchiveTab && !isHiddenSpace && reminderFilter != ReminderFilterMode.ALL && onCompleteReminder != null && onSnoozeReminder != null) {
                RemindersOverviewPanel(
                    notes = notes,
                    mode = reminderFilter,
                    nowMs = reminderClock,
                    bottomPadding = portraitBottom,
                    onOpenNote = onSelectNote,
                    onCompleteReminder = onCompleteReminder,
                    onSnoozeReminder = onSnoozeReminder,
                    onShowAllNotes = { reminderFilter = ReminderFilterMode.ALL },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            } else {
                RenderNotesGridOrEmpty(
                    contentBottomPadding = portraitBottom,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }
    }
}
