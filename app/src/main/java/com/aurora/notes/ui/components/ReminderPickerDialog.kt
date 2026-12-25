package com.aurora.notes.ui.components

import android.Manifest
import android.app.AlarmManager
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.aurora.notes.ui.theme.AuroraDangerRed
import com.aurora.notes.ui.theme.AuroraRoyalViolet
import com.aurora.notes.util.ReminderHelper
import com.aurora.notes.util.ReminderRepeat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun defaultReminderTimestamp(): Long {
    return Calendar.getInstance().apply {
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

private fun canScheduleExactAlarmsSafely(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
    return am.canScheduleExactAlarms()
}

private fun isIgnoringBatteryOptSafely(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}

private fun Context.findLifecycleOwner(): LifecycleOwner? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is LifecycleOwner) return current
        current = current.baseContext
    }
    return current as? LifecycleOwner
}

@Composable
fun ReminderPickerDialog(
    initialReminderAt: Long?,
    initialReminderRepeat: String,
    onSave: (Long?, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = remember(context) { context.findLifecycleOwner() }
    val initialNormalized = remember(initialReminderAt) {
        ReminderHelper.normalizeAt(initialReminderAt)
    }
    var selectedAt by remember(initialReminderAt) {
        mutableStateOf(initialNormalized ?: defaultReminderTimestamp())
    }
    var selectedRepeat by remember(initialReminderRepeat) {
        mutableStateOf(ReminderHelper.normalizeRepeat(initialReminderRepeat))
    }
    var canExactAlarms by remember { mutableStateOf(canScheduleExactAlarmsSafely(context)) }
    var ignoringBatteryOpt by remember { mutableStateOf(isIgnoringBatteryOptSafely(context)) }
    var pendingConfirm by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, context) {
        val owner = lifecycleOwner
        if (owner == null) {
            onDispose { }
        } else {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    canExactAlarms = canScheduleExactAlarmsSafely(context)
                    ignoringBatteryOpt = isIgnoringBatteryOptSafely(context)
                }
            }
            owner.lifecycle.addObserver(observer)
            onDispose { owner.lifecycle.removeObserver(observer) }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = {
            if (pendingConfirm) {
                pendingConfirm = false
                onSave(selectedAt, selectedRepeat.id)
                onDismiss()
            }
        }
    )

    val dateLabel = remember(selectedAt) {
        SimpleDateFormat("EEE, MMM d, yyyy", Locale.US).format(Date(selectedAt))
    }
    val timeLabel = remember(selectedAt) {
        SimpleDateFormat("h:mm a", Locale.US).format(Date(selectedAt))
    }

    val isDarkTheme = com.aurora.notes.ui.theme.LocalAuroraDarkTheme.current
    val isDynamicColors = com.aurora.notes.ui.theme.LocalAuroraDynamicColors.current
    val accentColor = if (isDynamicColors) MaterialTheme.colorScheme.primary else AuroraRoyalViolet
    val dialogBg = if (isDarkTheme) Color(0xFF1C1921) else Color(0xFFFFFFFF)
    val dialogWellBg = if (isDarkTheme) Color.White.copy(alpha = 0.055f) else Color(0xFF1E1A24).copy(alpha = 0.045f)
    val dialogHairline = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDarkTheme) 0.09f else 0.08f)
    val dialogMutedText = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.56f)
    val segActiveBg = if (isDarkTheme) Color(0xFF2C2636) else Color(0xFFFFFFFF)

    var activePreset by remember { mutableStateOf<com.aurora.notes.util.ReminderPreset?>(null) }

    val shortDateLabel = remember(selectedAt) {
        SimpleDateFormat("EEE, MMM d", Locale.US).format(Date(selectedAt))
    }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = dialogBg,
            border = BorderStroke(0.8.dp, dialogHairline),
            tonalElevation = 0.dp,
            shadowElevation = if (isDarkTheme) 18.dp else 12.dp,
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .widthIn(max = 368.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Clean Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Reminder",
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = dateLabel,
                        fontSize = 11.5.sp,
                        color = dialogMutedText
                    )
                }

                // 1-Tap Quick Presets
                val presets = listOf(
                    com.aurora.notes.util.ReminderPreset.LATER_TODAY to "Later",
                    com.aurora.notes.util.ReminderPreset.TOMORROW_MORNING to "Tomorrow",
                    com.aurora.notes.util.ReminderPreset.NEXT_WEEK to "Next week"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { (preset, label) ->
                        val isSelected = activePreset == preset
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) accentColor.copy(alpha = if (isDarkTheme) 0.22f else 0.12f) else dialogWellBg,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 38.dp)
                                .clickable {
                                    selectedAt = ReminderHelper.computePresetTime(preset)
                                    activePreset = preset
                                }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Side-by-side Date & Time Tonal Pickers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Date",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = dialogMutedText
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = dialogWellBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 42.dp)
                                .clickable {
                                    val cal = Calendar.getInstance().apply { timeInMillis = selectedAt }
                                    DatePickerDialog(
                                        context,
                                        { _, year, month, dayOfMonth ->
                                            val updated = Calendar.getInstance().apply {
                                                timeInMillis = selectedAt
                                                set(Calendar.YEAR, year)
                                                set(Calendar.MONTH, month)
                                                set(Calendar.DAY_OF_MONTH, dayOfMonth)
                                            }
                                            selectedAt = updated.timeInMillis
                                            activePreset = null
                                        },
                                        cal.get(Calendar.YEAR),
                                        cal.get(Calendar.MONTH),
                                        cal.get(Calendar.DAY_OF_MONTH)
                                    ).show()
                                }
                        ) {
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = shortDateLabel,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Time",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = dialogMutedText
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = dialogWellBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 42.dp)
                                .clickable {
                                    val cal = Calendar.getInstance().apply { timeInMillis = selectedAt }
                                    TimePickerDialog(
                                        context,
                                        { _, hourOfDay, minute ->
                                            val updated = Calendar.getInstance().apply {
                                                timeInMillis = selectedAt
                                                set(Calendar.HOUR_OF_DAY, hourOfDay)
                                                set(Calendar.MINUTE, minute)
                                                set(Calendar.SECOND, 0)
                                                set(Calendar.MILLISECOND, 0)
                                            }
                                            selectedAt = updated.timeInMillis
                                            activePreset = null
                                        },
                                        cal.get(Calendar.HOUR_OF_DAY),
                                        cal.get(Calendar.MINUTE),
                                        false
                                    ).show()
                                }
                        ) {
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = timeLabel,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Segmented Repeat Selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Repeat",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = dialogMutedText
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(dialogWellBg, RoundedCornerShape(12.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ReminderRepeat.entries.forEach { option ->
                            val isSelected = selectedRepeat == option
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (isSelected) segActiveBg else Color.Transparent,
                                shadowElevation = if (isSelected && !isDarkTheme) 1.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 34.dp)
                                    .clickable { selectedRepeat = option }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(vertical = 7.dp)
                                ) {
                                    Text(
                                        text = option.shortLabel,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else dialogMutedText,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Compact inline permission notices (borderless tonal style)
                if (!canExactAlarms && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accentColor.copy(alpha = if (isDarkTheme) 0.14f else 0.08f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Allow exact alarms for on-time alerts.",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            Text(
                                text = "Allow",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accentColor,
                                modifier = Modifier.clickable {
                                    try {
                                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                        context.startActivity(intent)
                                    } catch (_: Exception) {
                                        try {
                                            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                data = Uri.parse("package:${context.packageName}")
                                            }
                                            context.startActivity(fallback)
                                        } catch (_: Exception) {
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                if (!ignoringBatteryOpt) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accentColor.copy(alpha = if (isDarkTheme) 0.14f else 0.08f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Unrestrict battery so alerts fire while closed.",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            Text(
                                text = "Allow",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accentColor,
                                modifier = Modifier.clickable {
                                    try {
                                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                        context.startActivity(intent)
                                    } catch (_: Exception) {
                                        try {
                                            val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                            context.startActivity(fallback)
                                        } catch (_: Exception) {
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                // Clean Footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (initialNormalized != null) {
                        TextButton(
                            onClick = {
                                onSave(null, ReminderRepeat.NONE.id)
                                onDismiss()
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text("Clear", color = AuroraDangerRed, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text("Cancel", color = dialogMutedText, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        pendingConfirm = true
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        return@Button
                                    }
                                }
                                onSave(selectedAt, selectedRepeat.id)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 9.dp),
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) {
                            Text("Save", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
