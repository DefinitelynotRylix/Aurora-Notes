package com.aurora.notes.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.notes.model.Note
import com.aurora.notes.ui.theme.AuroraDangerRed
import com.aurora.notes.ui.theme.AuroraRoyalViolet
import com.aurora.notes.ui.theme.LocalAuroraDarkTheme
import com.aurora.notes.util.ReminderFilterMode
import com.aurora.notes.util.ReminderHelper
import com.aurora.notes.util.ReminderRepeat
import com.aurora.notes.util.ReminderSnoozePreset

data class QuickCaptureDraft(
    val title: String,
    val content: String,
    val isChecklist: Boolean,
    val tag: String
)

@Composable
fun QuickCaptureBar(
    activeCategory: String,
    compact: Boolean = false,
    onQuickSave: (QuickCaptureDraft) -> Unit,
    onExpandToEditor: (QuickCaptureDraft) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDarkTheme = LocalAuroraDarkTheme.current
    val accentColor = if (isDarkTheme) Color(0xFFC296FD) else AuroraRoyalViolet
    val placeholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
    val activeTag = if (!activeCategory.equals("All", ignoreCase = true)) activeCategory else ""

    var isExpanded by remember { mutableStateOf(false) }
    var isChecklist by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    val hasDraft = title.isNotBlank() || body.isNotBlank()

    fun reset() {
        title = ""
        body = ""
        isChecklist = false
        isExpanded = false
    }

    fun submit() {
        if (!hasDraft) return
        onQuickSave(
            QuickCaptureDraft(
                title = title.trim(),
                content = body,
                isChecklist = isChecklist,
                tag = activeTag
            )
        )
        reset()
    }

    if (!isExpanded) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .frostedAuroraSurface(
                    shape = RoundedCornerShape(16.dp),
                    variant = FrostedGlassVariant.NEUTRAL,
                    borderWidth = 0.85.dp
                )
                .padding(
                    horizontal = if (compact) 10.dp else 12.dp,
                    vertical = if (compact) 7.dp else 9.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable {
                        isChecklist = false
                        isExpanded = true
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Quick note",
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (activeTag.isNotEmpty()) "Quick note in #$activeTag..." else "Take a quick note...",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = placeholderColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .size(28.dp)
                    .frostedAuroraSurface(
                        shape = RoundedCornerShape(9.dp),
                        variant = FrostedGlassVariant.TINTED,
                        borderWidth = 0.75.dp
                    )
                    .clickable {
                        isChecklist = true
                        isExpanded = true
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CheckBox,
                    contentDescription = "New quick checklist",
                    tint = accentColor,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .frostedAuroraSurface(
                    shape = RoundedCornerShape(16.dp),
                    variant = FrostedGlassVariant.NEUTRAL,
                    borderWidth = 0.85.dp
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (title.isEmpty()) {
                        Text(
                            text = if (isChecklist) "Checklist title (optional)" else "Title (optional)",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = placeholderColor
                        )
                    }
                    BasicTextField(
                        value = title,
                        onValueChange = { title = it },
                        singleLine = true,
                        cursorBrush = SolidColor(accentColor),
                        textStyle = TextStyle(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        keyboardOptions = KeyboardOptions(
                            imeAction = if (isChecklist) ImeAction.Next else ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { if (hasDraft) submit() }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clickable {
                            onExpandToEditor(
                                QuickCaptureDraft(
                                    title = title.trim(),
                                    content = body,
                                    isChecklist = isChecklist,
                                    tag = activeTag
                                )
                            )
                            reset()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.OpenInFull,
                        contentDescription = "Open in full editor",
                        tint = placeholderColor,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                if (body.isEmpty()) {
                    Text(
                        text = if (isChecklist) "One checklist item per line..." else "Write something quickly...",
                        fontSize = 12.5.sp,
                        color = placeholderColor
                    )
                }
                BasicTextField(
                    value = body,
                    onValueChange = { body = it },
                    minLines = if (isChecklist) 3 else 2,
                    maxLines = 5,
                    cursorBrush = SolidColor(accentColor),
                    textStyle = TextStyle(
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            HorizontalDivider(
                thickness = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .let { base ->
                                if (isChecklist) {
                                    base.frostedAuroraSurface(
                                        shape = RoundedCornerShape(9.dp),
                                        variant = FrostedGlassVariant.TINTED,
                                        borderWidth = 0.75.dp
                                    )
                                } else {
                                    base
                                }
                            }
                            .clickable { isChecklist = !isChecklist }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isChecklist) Icons.Default.CheckBox else Icons.Default.Description,
                                contentDescription = null,
                                tint = if (isChecklist) accentColor else placeholderColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (isChecklist) "Checklist" else "Note",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isChecklist) accentColor else placeholderColor
                            )
                        }
                    }

                    if (activeTag.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .background(
                                    color = accentColor.copy(alpha = if (isDarkTheme) 0.16f else 0.10f),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "#$activeTag",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Cancel",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = placeholderColor,
                        modifier = Modifier
                            .clickable { reset() }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                    Box(
                        modifier = Modifier
                            .let { base ->
                                if (hasDraft) {
                                    base.frostedAuroraSurface(
                                        shape = RoundedCornerShape(10.dp),
                                        variant = FrostedGlassVariant.ACCENT,
                                        borderWidth = 0.75.dp
                                    )
                                } else {
                                    base.background(
                                        color = accentColor.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                }
                            }
                            .clickable(enabled = hasDraft) { submit() }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Send,
                                contentDescription = "Save quick note",
                                tint = if (hasDraft) Color.White else placeholderColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Save",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (hasDraft) Color.White else placeholderColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemindersOverviewPanel(
    notes: List<Note>,
    mode: ReminderFilterMode,
    nowMs: Long,
    bottomPadding: Dp,
    onOpenNote: (Note) -> Unit,
    onCompleteReminder: (Note) -> Unit,
    onSnoozeReminder: (Note, ReminderSnoozePreset) -> Unit,
    onShowAllNotes: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDarkTheme = LocalAuroraDarkTheme.current
    val accentColor = if (isDarkTheme) Color(0xFFC296FD) else AuroraRoyalViolet
    val buckets = remember(notes, nowMs) { ReminderHelper.groupByBucket(notes, nowMs) }
    val overdue = buckets.overdue
    val today = if (mode == ReminderFilterMode.OVERDUE) emptyList() else buckets.today
    val upcoming = if (mode == ReminderFilterMode.OVERDUE) emptyList() else buckets.upcoming
    val totalCount = overdue.size + today.size + upcoming.size

    if (totalCount == 0) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 48.dp, horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .frostedAuroraSurface(
                        shape = RoundedCornerShape(16.dp),
                        variant = FrostedGlassVariant.TINTED,
                        borderWidth = 0.85.dp
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = if (mode == ReminderFilterMode.OVERDUE) "No overdue reminders" else "No upcoming reminders",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "All caught up. Set a reminder inside any note to see it here.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .frostedAuroraSurface(
                        shape = RoundedCornerShape(12.dp),
                        variant = FrostedGlassVariant.NEUTRAL,
                        borderWidth = 0.85.dp
                    )
                    .clickable { onShowAllNotes() }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(
                    text = "Back to All Notes",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor
                )
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(top = 4.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (overdue.isNotEmpty()) {
            item(key = "header_overdue") {
                ReminderBucketHeader(
                    title = "OVERDUE",
                    count = overdue.size,
                    color = AuroraDangerRed,
                    isOverdue = true
                )
            }
            items(overdue, key = { "overdue_${it.id}" }) { note ->
                ReminderOverviewCard(
                    note = note,
                    isOverdue = true,
                    nowMs = nowMs,
                    accentColor = accentColor,
                    onOpen = { onOpenNote(note) },
                    onComplete = { onCompleteReminder(note) },
                    onSnooze = { preset -> onSnoozeReminder(note, preset) }
                )
            }
        }

        if (today.isNotEmpty()) {
            item(key = "header_today") {
                ReminderBucketHeader(
                    title = "TODAY",
                    count = today.size,
                    color = accentColor,
                    isOverdue = false
                )
            }
            items(today, key = { "today_${it.id}" }) { note ->
                ReminderOverviewCard(
                    note = note,
                    isOverdue = false,
                    nowMs = nowMs,
                    accentColor = accentColor,
                    onOpen = { onOpenNote(note) },
                    onComplete = { onCompleteReminder(note) },
                    onSnooze = { preset -> onSnoozeReminder(note, preset) }
                )
            }
        }

        if (upcoming.isNotEmpty()) {
            item(key = "header_upcoming") {
                ReminderBucketHeader(
                    title = "UPCOMING",
                    count = upcoming.size,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    isOverdue = false
                )
            }
            items(upcoming, key = { "upcoming_${it.id}" }) { note ->
                ReminderOverviewCard(
                    note = note,
                    isOverdue = false,
                    nowMs = nowMs,
                    accentColor = accentColor,
                    onOpen = { onOpenNote(note) },
                    onComplete = { onCompleteReminder(note) },
                    onSnooze = { preset -> onSnoozeReminder(note, preset) }
                )
            }
        }
    }
}

@Composable
private fun ReminderBucketHeader(
    title: String,
    count: Int,
    color: Color,
    isOverdue: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = if (isOverdue) Icons.Default.NotificationsActive else Icons.Default.Notifications,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.7.sp,
            color = color
        )
        Box(
            modifier = Modifier
                .background(color.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
                .padding(horizontal = 6.dp, vertical = 1.dp)
        ) {
            Text(
                text = "$count",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderOverviewCard(
    note: Note,
    isOverdue: Boolean,
    nowMs: Long,
    accentColor: Color,
    onOpen: () -> Unit,
    onComplete: () -> Unit,
    onSnooze: (ReminderSnoozePreset) -> Unit
) {
    val repeat = ReminderHelper.normalizeRepeat(note.reminderRepeat)
    val timeLabel = ReminderHelper.formatShortLabel(note.reminderAt, nowMs)
    val metaColor = if (isOverdue) AuroraDangerRed else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .frostedAuroraSurface(
                shape = RoundedCornerShape(16.dp),
                variant = FrostedGlassVariant.NEUTRAL,
                borderWidth = 0.85.dp
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpen() },
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = note.title.ifBlank { "Untitled Note" },
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = metaColor,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = timeLabel,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = metaColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (repeat != ReminderRepeat.NONE) {
                        Icon(
                            imageVector = Icons.Default.Repeat,
                            contentDescription = repeat.label,
                            tint = metaColor.copy(alpha = 0.85f),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }

            if (note.tags.isNotEmpty()) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .background(accentColor.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "#${note.tags.first()}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .frostedAuroraSurface(
                        shape = RoundedCornerShape(10.dp),
                        variant = FrostedGlassVariant.ACCENT,
                        borderWidth = 0.75.dp
                    )
                    .clickable { onComplete() }
                    .padding(horizontal = 11.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Mark reminder done",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Done",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
            }

            SnoozeChip(label = "+15m", accentColor = accentColor) {
                onSnooze(ReminderSnoozePreset.FIFTEEN_MIN)
            }
            SnoozeChip(label = "+1h", accentColor = accentColor) {
                onSnooze(ReminderSnoozePreset.ONE_HOUR)
            }
            SnoozeChip(label = "Tomorrow", accentColor = accentColor) {
                onSnooze(ReminderSnoozePreset.TOMORROW_MORNING)
            }
        }
    }
}

@Composable
private fun SnoozeChip(
    label: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .frostedAuroraSurface(
                shape = RoundedCornerShape(10.dp),
                variant = FrostedGlassVariant.TINTED,
                borderWidth = 0.75.dp
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = accentColor
        )
    }
}
