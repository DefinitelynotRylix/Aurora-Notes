package com.aurora.notes.util

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.aurora.notes.MainActivity
import com.aurora.notes.R
import com.aurora.notes.model.Note

object ReminderScheduler {
    const val CHANNEL_ID = "aurora_notes_reminders_v2"
    private const val LEGACY_CHANNEL_ID = "aurora_notes_reminders"
    private const val PREFS_NAME = "aurora_reminder_prefs"
    private const val KEY_FIRED_KEYS = "fired_alert_keys"
    private const val MAX_STORED_FIRED_KEYS = 200
    private const val DUE_GRACE_MS = 90_000L

    const val EXTRA_NOTE_ID = "extra_reminder_note_id"
    const val EXTRA_NOTE_TITLE = "extra_reminder_note_title"
    const val EXTRA_REMINDER_AT = "extra_reminder_at"
    const val EXTRA_REMINDER_REPEAT = "extra_reminder_repeat"

    const val ACTION_FIRE = "com.aurora.notes.ACTION_REMINDER_FIRE"
    const val ACTION_COMPLETE = "com.aurora.notes.ACTION_REMINDER_COMPLETE"
    const val ACTION_SNOOZE_1H = "com.aurora.notes.ACTION_REMINDER_SNOOZE_1H"

    fun alertKeyFor(noteId: String, reminderAt: Long): String = "$noteId:$reminderAt"

    fun hasAlertFired(context: Context, noteId: String, reminderAt: Long): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val keys = prefs.getStringSet(KEY_FIRED_KEYS, emptySet()) ?: emptySet()
        return alertKeyFor(noteId, reminderAt) in keys
    }

    fun markAlertFired(context: Context, noteId: String, reminderAt: Long) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = (prefs.getStringSet(KEY_FIRED_KEYS, emptySet()) ?: emptySet()).toMutableSet()
        current.add(alertKeyFor(noteId, reminderAt))
        val trimmed = if (current.size > MAX_STORED_FIRED_KEYS) {
            current.toList().takeLast(MAX_STORED_FIRED_KEYS).toSet()
        } else {
            current
        }
        prefs.edit().putStringSet(KEY_FIRED_KEYS, trimmed).apply()
    }

    fun clearAlertFiredForNote(context: Context, noteId: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_FIRED_KEYS, emptySet()) ?: return
        val prefix = "$noteId:"
        val next = current.filterNot { it.startsWith(prefix) }.toSet()
        if (next.size != current.size) {
            prefs.edit().putStringSet(KEY_FIRED_KEYS, next).apply()
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            try {
                manager.deleteNotificationChannel(LEGACY_CHANNEL_ID)
            } catch (_: Exception) {
                // Ignore if legacy channel does not exist.
            }
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return

            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val channel = NotificationChannel(
                CHANNEL_ID,
                "Note Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Local device alerts for scheduled Aurora Notes reminders"
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 250L, 140L, 250L)
                enableLights(true)
                setShowBadge(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                if (soundUri != null) {
                    setSound(soundUri, audioAttrs)
                }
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

    private fun buildShowAppPendingIntent(context: Context, noteId: String): PendingIntent {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCodeFor(noteId, 5),
            openIntent,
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

        val now = System.currentTimeMillis()
        // Allow a short grace window so selecting the current minute still fires right away.
        if (reminderAt < now - DUE_GRACE_MS) {
            cancel(context, note.id)
            return
        }
        val triggerAt = if (reminderAt <= now) now + 1_000L else reminderAt

        ensureChannel(context)
        val pendingIntent = buildAlarmPendingIntent(context, note)
        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                // AlarmClock priority avoids Doze/OEM deferral on Android 12–16+ while staying 100% local.
                val showIntent = buildShowAppPendingIntent(context, note.id)
                val info = AlarmManager.AlarmClockInfo(triggerAt, showIntent)
                alarmManager.setAlarmClock(info, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        } catch (_: SecurityException) {
            try {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } catch (_: Exception) {
                // Ignore scheduling failures on restricted OEM builds.
            }
        }
    }

    fun rescheduleAll(context: Context, notes: List<Note>) {
        ensureChannel(context)
        notes.forEach { note ->
            if (note.reminderAt != null && !note.isArchived && !note.isDeleted && !note.isHidden) {
                schedule(context, note)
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
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }

        ensureChannel(context)
        if (hasAlertFired(context, noteId, reminderAt)) return false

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
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle(safeTitle)
            .setContentText(contentText.ifBlank { "Reminder due" })
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setOnlyAlertOnce(false)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(0, "Done", donePending)
            .addAction(0, "Snooze 1h", snoozePending)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(requestCodeFor(noteId, 0), notification)
            markAlertFired(context, noteId, reminderAt)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
