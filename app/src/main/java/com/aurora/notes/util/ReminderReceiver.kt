package com.aurora.notes.util

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.aurora.notes.data.AuroraDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val isBulkReschedule = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        val isNoteAction = action == ReminderScheduler.ACTION_FIRE ||
            action == ReminderScheduler.ACTION_COMPLETE ||
            action == ReminderScheduler.ACTION_SNOOZE_1H
        if (!isBulkReschedule && !isNoteAction) return
        if (isNoteAction && intent.getStringExtra(ReminderScheduler.EXTRA_NOTE_ID).isNullOrBlank()) return

        val appContext = context.applicationContext
        val pendingResult = goAsync()

        // Hold only the shortest needed partial WakeLock so cold delivery finishes posting before the CPU sleeps.
        val wakeLockTimeoutMs = if (isBulkReschedule) 12_000L else 5_000L
        val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = try {
            powerManager?.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "AuroraNotes:ReminderReceiver"
            )?.apply {
                setReferenceCounted(false)
                acquire(wakeLockTimeoutMs)
            }
        } catch (_: Exception) {
            null
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AuroraDatabase.getDatabase(appContext)
                val dao = db.noteDao()
                val now = System.currentTimeMillis()

                when (action) {
                    Intent.ACTION_BOOT_COMPLETED,
                    Intent.ACTION_MY_PACKAGE_REPLACED,
                    AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> {
                        val reminders = dao.getNotesWithActiveReminders()
                        val plainNotes = reminders.map { PrivateStorageManager.decryptNoteFromRoom(it) }
                        ReminderScheduler.rescheduleAll(appContext, plainNotes)
                    }

                    ReminderScheduler.ACTION_FIRE -> {
                        val noteId = intent.getStringExtra(ReminderScheduler.EXTRA_NOTE_ID) ?: return@launch
                        val fallbackTitle = intent.getStringExtra(ReminderScheduler.EXTRA_NOTE_TITLE)
                            ?.takeIf { it.isNotBlank() } ?: "Aurora Note Reminder"
                        val fallbackAt = intent.getLongExtra(ReminderScheduler.EXTRA_REMINDER_AT, 0L)
                            .takeIf { it > 0L } ?: now
                        val fallbackRepeat = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_REPEAT)

                        // Prefer live Room state, but fall back cleanly to Intent extras if cold DB/decrypt fails.
                        val loadedNote = try {
                            dao.getNoteById(noteId)?.let { PrivateStorageManager.decryptNoteFromRoom(it) }
                        } catch (_: Exception) {
                            null
                        }

                        if (loadedNote != null && (loadedNote.isArchived || loadedNote.isDeleted || loadedNote.isHidden)) {
                            return@launch
                        }

                        val finalTitle = loadedNote?.title?.ifBlank { fallbackTitle } ?: fallbackTitle
                        val finalAt = ReminderHelper.normalizeAt(loadedNote?.reminderAt) ?: fallbackAt
                        val finalRepeatRaw = loadedNote?.reminderRepeat ?: fallbackRepeat

                        ReminderScheduler.postNotification(
                            context = appContext,
                            noteId = noteId,
                            title = finalTitle,
                            reminderAt = finalAt,
                            repeatRaw = finalRepeatRaw
                        )

                        // Advance repeating reminders automatically so the next local alarm is ready.
                        val repeat = ReminderHelper.normalizeRepeat(finalRepeatRaw)
                        if (repeat != ReminderRepeat.NONE && loadedNote != null) {
                            val nextAt = ReminderHelper.computeNextRepeatOccurrence(finalAt, repeat.id, now)
                            if (nextAt != null) {
                                dao.updateReminder(loadedNote.id, nextAt, repeat.id, now)
                                ReminderScheduler.schedule(
                                    appContext,
                                    loadedNote.copy(reminderAt = nextAt, reminderRepeat = repeat.id)
                                )
                            }
                        }
                    }

                    ReminderScheduler.ACTION_COMPLETE -> {
                        val noteId = intent.getStringExtra(ReminderScheduler.EXTRA_NOTE_ID) ?: return@launch
                        val raw = dao.getNoteById(noteId) ?: return@launch
                        val note = PrivateStorageManager.decryptNoteFromRoom(raw)
                        val repeat = ReminderHelper.normalizeRepeat(note.reminderRepeat)
                        val currentAt = ReminderHelper.normalizeAt(note.reminderAt)
                        val nextAt = if (currentAt != null && repeat != ReminderRepeat.NONE) {
                            ReminderHelper.computeNextRepeatOccurrence(currentAt, repeat.id, now)
                        } else {
                            null
                        }
                        val nextRepeat = if (nextAt != null) repeat.id else ReminderRepeat.NONE.id
                        ReminderScheduler.clearAlertFiredForNote(appContext, noteId)
                        dao.updateReminder(noteId, nextAt, nextRepeat, now)
                        if (nextAt != null) {
                            ReminderScheduler.schedule(
                                appContext,
                                note.copy(reminderAt = nextAt, reminderRepeat = nextRepeat)
                            )
                        } else {
                            ReminderScheduler.cancel(appContext, noteId)
                        }
                    }

                    ReminderScheduler.ACTION_SNOOZE_1H -> {
                        val noteId = intent.getStringExtra(ReminderScheduler.EXTRA_NOTE_ID) ?: return@launch
                        val raw = dao.getNoteById(noteId) ?: return@launch
                        val note = PrivateStorageManager.decryptNoteFromRoom(raw)
                        val snoozedAt = ReminderHelper.computeSnoozeOneHour(now)
                        ReminderScheduler.clearAlertFiredForNote(appContext, noteId)
                        dao.updateReminder(noteId, snoozedAt, note.reminderRepeat, now)
                        ReminderScheduler.cancel(appContext, noteId)
                        ReminderScheduler.schedule(appContext, note.copy(reminderAt = snoozedAt))
                    }
                }
            } finally {
                try {
                    if (wakeLock?.isHeld == true) wakeLock.release()
                } catch (_: Exception) {
                    // Ignore already-released WakeLock.
                }
                pendingResult.finish()
            }
        }
    }
}
