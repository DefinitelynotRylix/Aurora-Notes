package com.aurora.notes.util

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.aurora.notes.MainActivity
import com.aurora.notes.R
import com.aurora.notes.model.Note

object ReminderScheduler {
    const val CHANNEL_ID = "aurora_notes_reminders"
    const val EXTRA_NOTE_ID = "extra_reminder_note_id"
    const val EXTRA_NOTE_TITLE = "extra_reminder_note_title"
    const val EXTRA_REMINDER_AT = "extra_reminder_at"
    const val EXTRA_REMINDER_REPEAT = "extra_reminder_repeat"

    const val ACTION_FIRE = "com.aurora.notes.ACTION_REMINDER_FIRE"
    const val ACTION_COMPLETE = "com.aurora.notes.ACTION_REMINDER_COMPLETE"
    const val ACTION_SNOOZE_1H = "com.aurora.notes.ACTION_REMINDER_SNOOZE_1H"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Note Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts for scheduled Aurora Notes reminders and due dates"
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun requestCodeFor(noteId: String, suffix: Int = 0): Int =
        (noteId.hashCode() * 31 + suffix) and 0x7FFFFFFF

    private fun buildAlarmPendingIntent(
        context: Context,
        note: Note
    ): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_FIRE
            putExtra(EXTRA_NOTE_ID, note.id)
            putExtra(EXTRA_NOTE_TITLE, note.title.ifBlank { "Untitled Note" })
            putExtra(EXTRA_REMINDER_AT, note.reminderAt ?: 0L)
            putExtra(EXTRA_REMINDER_REPEAT, note.reminderRepeat)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCodeFor(note.id, 1),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun schedule(context: Context, note: Note) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val reminderAt = ReminderHelper.normalizeAt(note.reminderAt)
        if (reminderAt == null || note.isArchived || note.isDeleted || note.isHidden) {
            cancel(context, note.id)
            return
        }
        // Only schedule future alarms; overdue reminders are surfaced immediately in-app.
        if (reminderAt <= System.currentTimeMillis()) {
            cancel(context, note.id)
            return
        }

        ensureChannel(context)
        val pendingIntent = buildAlarmPendingIntent(context, note)
        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminderAt, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminderAt, pendingIntent)
            }
        } catch (_: SecurityException) {
            try {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminderAt, pendingIntent)
            } catch (_: Exception) {
                // Ignore scheduling failures on restricted OEM builds.
            }
        }
    }

    fun cancel(context: Context, noteId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_FIRE
            putExtra(EXTRA_NOTE_ID, noteId)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCodeFor(noteId, 1),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
        NotificationManagerCompat.from(context).cancel(requestCodeFor(noteId, 0))
    }

    fun postNotification(
        context: Context,
        noteId: String,
        title: String,
        reminderAt: Long,
        repeatRaw: String?
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(context)
        val safeTitle = title.ifBlank { "Untitled Note" }
        val repeat = ReminderHelper.normalizeRepeat(repeatRaw)
        val contentText = buildString {
            append(ReminderHelper.formatShortLabel(reminderAt))
            if (repeat != ReminderRepeat.NONE) {
                append(" · ")
                append(repeat.shortLabel)
            }
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            requestCodeFor(noteId, 2),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val doneIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_COMPLETE
            putExtra(EXTRA_NOTE_ID, noteId)
        }
        val donePending = PendingIntent.getBroadcast(
            context,
            requestCodeFor(noteId, 3),
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_SNOOZE_1H
            putExtra(EXTRA_NOTE_ID, noteId)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            requestCodeFor(noteId, 4),
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(safeTitle)
            .setContentText(contentText.ifBlank { "Reminder due" })
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(0, "Done", donePending)
            .addAction(0, "Snooze 1h", snoozePending)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(requestCodeFor(noteId, 0), notification)
        } catch (_: SecurityException) {
            // Permission revoked right before posting.
        }
    }
}
