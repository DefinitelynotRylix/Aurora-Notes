package com.aurora.notes.util

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.aurora.notes.data.AuroraDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AuroraDatabase.getDatabase(context)
                val dao = db.noteDao()
                val now = System.currentTimeMillis()

                when (action) {
                    Intent.ACTION_BOOT_COMPLETED,
                    Intent.ACTION_MY_PACKAGE_REPLACED,
                    AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> {
                        val reminders = dao.getNotesWithActiveReminders()
                        val plainNotes = reminders.map { PrivateStorageManager.decryptNoteFromRoom(it) }
                        ReminderScheduler.rescheduleAll(context, plainNotes)
                    }

                    ReminderScheduler.ACTION_FIRE -> {
                        val noteId = intent.getStringExtra(ReminderScheduler.EXTRA_NOTE_ID) ?: return@launch
                        val raw = dao.getNoteById(noteId) ?: return@launch
                        val note = PrivateStorageManager.decryptNoteFromRoom(raw)
                        if (note.isArchived || note.isDeleted || note.isHidden) return@launch

                        val reminderAt = ReminderHelper.normalizeAt(note.reminderAt) ?: return@launch
                        ReminderScheduler.postNotification(
                            context = context,
                            noteId = note.id,
                            title = note.title,
                            reminderAt = reminderAt,
                            repeatRaw = note.reminderRepeat
                        )

                        // Advance repeating reminders automatically so the next alarm is ready.
                        val repeat = ReminderHelper.normalizeRepeat(note.reminderRepeat)
                        if (repeat != ReminderRepeat.NONE) {
                            val nextAt = ReminderHelper.computeNextRepeatOccurrence(reminderAt, repeat.id, now)
                            if (nextAt != null) {
                                dao.updateReminder(note.id, nextAt, repeat.id, now)
                                ReminderScheduler.schedule(
                                    context,
                                    note.copy(reminderAt = nextAt, reminderRepeat = repeat.id)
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
                        ReminderScheduler.clearAlertFiredForNote(context, noteId)
                        dao.updateReminder(noteId, nextAt, nextRepeat, now)
                        if (nextAt != null) {
                            ReminderScheduler.schedule(
                                context,
                                note.copy(reminderAt = nextAt, reminderRepeat = nextRepeat)
                            )
                        } else {
                            ReminderScheduler.cancel(context, noteId)
                        }
                    }

                    ReminderScheduler.ACTION_SNOOZE_1H -> {
                        val noteId = intent.getStringExtra(ReminderScheduler.EXTRA_NOTE_ID) ?: return@launch
                        val raw = dao.getNoteById(noteId) ?: return@launch
                        val note = PrivateStorageManager.decryptNoteFromRoom(raw)
                        val snoozedAt = ReminderHelper.computeSnoozeOneHour(now)
                        ReminderScheduler.clearAlertFiredForNote(context, noteId)
                        dao.updateReminder(noteId, snoozedAt, note.reminderRepeat, now)
                        ReminderScheduler.cancel(context, noteId)
                        ReminderScheduler.schedule(context, note.copy(reminderAt = snoozedAt))
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
