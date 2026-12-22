package com.aurora.notes.util

import com.aurora.notes.model.Note
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class ReminderRepeat(val id: String, val label: String, val shortLabel: String) {
    NONE("none", "Does not repeat", "Once"),
    DAILY("daily", "Every day", "Daily"),
    WEEKLY("weekly", "Every week", "Weekly"),
    MONTHLY("monthly", "Every month", "Monthly");

    companion object {
        fun fromId(raw: String?): ReminderRepeat {
            val clean = raw?.trim()?.lowercase(Locale.US).orEmpty()
            return entries.firstOrNull { it.id == clean } ?: NONE
        }
    }
}

enum class ReminderStatus {
    NONE,
    OVERDUE,
    TODAY,
    UPCOMING
}

enum class ReminderFilterMode {
    ALL,
    REMINDERS,
    OVERDUE
}

enum class ReminderPreset {
    LATER_TODAY,
    TOMORROW_MORNING,
    THIS_WEEKEND,
    NEXT_WEEK
}

data class ReminderCounts(
    val reminders: Int,
    val overdue: Int,
    val today: Int
)

enum class ReminderSnoozePreset {
    FIFTEEN_MIN,
    ONE_HOUR,
    TOMORROW_MORNING
}

data class ReminderBuckets(
    val overdue: List<Note>,
    val today: List<Note>,
    val upcoming: List<Note>
)

object ReminderHelper {

    fun normalizeAt(raw: Long?): Long? {
        if (raw == null || raw <= 0L) return null
        return raw
    }

    fun normalizeRepeat(raw: String?): ReminderRepeat = ReminderRepeat.fromId(raw)

    fun isSameLocalDay(aMs: Long, bMs: Long): Boolean {
        val a = Calendar.getInstance().apply { timeInMillis = aMs }
        val b = Calendar.getInstance().apply { timeInMillis = bMs }
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }

    fun isTomorrow(targetMs: Long, nowMs: Long): Boolean {
        val tomorrow = Calendar.getInstance().apply {
            timeInMillis = nowMs
            add(Calendar.DAY_OF_YEAR, 1)
        }
        return isSameLocalDay(targetMs, tomorrow.timeInMillis)
    }

    fun computePresetTime(preset: ReminderPreset, nowMs: Long = System.currentTimeMillis()): Long {
        val target = Calendar.getInstance().apply { timeInMillis = nowMs }
        when (preset) {
            ReminderPreset.LATER_TODAY -> {
                target.set(Calendar.MINUTE, 0)
                target.set(Calendar.SECOND, 0)
                target.set(Calendar.MILLISECOND, 0)
                val nextHour = target.get(Calendar.HOUR_OF_DAY) + 3
                if (nextHour <= 21) {
                    target.set(Calendar.HOUR_OF_DAY, nextHour)
                } else {
                    target.add(Calendar.DAY_OF_YEAR, 1)
                    target.set(Calendar.HOUR_OF_DAY, 9)
                }
            }
            ReminderPreset.TOMORROW_MORNING -> {
                target.add(Calendar.DAY_OF_YEAR, 1)
                target.set(Calendar.HOUR_OF_DAY, 9)
                target.set(Calendar.MINUTE, 0)
                target.set(Calendar.SECOND, 0)
                target.set(Calendar.MILLISECOND, 0)
            }
            ReminderPreset.THIS_WEEKEND -> {
                val dow = target.get(Calendar.DAY_OF_WEEK)
                val daysUntilSaturday = if (dow == Calendar.SATURDAY) 7 else {
                    (Calendar.SATURDAY - dow + 7) % 7
                }
                target.add(Calendar.DAY_OF_YEAR, daysUntilSaturday)
                target.set(Calendar.HOUR_OF_DAY, 10)
                target.set(Calendar.MINUTE, 0)
                target.set(Calendar.SECOND, 0)
                target.set(Calendar.MILLISECOND, 0)
            }
            ReminderPreset.NEXT_WEEK -> {
                val dow = target.get(Calendar.DAY_OF_WEEK)
                val daysUntilMonday = when (dow) {
                    Calendar.SUNDAY -> 1
                    else -> (Calendar.MONDAY + 7 - dow).let { if (it > 7) it - 7 else it }
                        .let { if (it == 0) 7 else it }
                }
                target.add(Calendar.DAY_OF_YEAR, daysUntilMonday)
                target.set(Calendar.HOUR_OF_DAY, 9)
                target.set(Calendar.MINUTE, 0)
                target.set(Calendar.SECOND, 0)
                target.set(Calendar.MILLISECOND, 0)
            }
        }
        return target.timeInMillis
    }

    fun computeSnoozeOneHour(nowMs: Long = System.currentTimeMillis()): Long =
        nowMs + 60L * 60L * 1000L

    fun computeSnoozeTime(
        preset: ReminderSnoozePreset,
        nowMs: Long = System.currentTimeMillis()
    ): Long = when (preset) {
        ReminderSnoozePreset.FIFTEEN_MIN -> nowMs + 15L * 60L * 1000L
        ReminderSnoozePreset.ONE_HOUR -> computeSnoozeOneHour(nowMs)
        ReminderSnoozePreset.TOMORROW_MORNING -> Calendar.getInstance().apply {
            timeInMillis = nowMs
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun computeNextRepeatOccurrence(
        currentAtMs: Long,
        repeatRaw: String?,
        nowMs: Long = System.currentTimeMillis()
    ): Long? {
        val repeat = normalizeRepeat(repeatRaw)
        if (repeat == ReminderRepeat.NONE || currentAtMs <= 0L) return null

        val cal = Calendar.getInstance().apply { timeInMillis = currentAtMs }
        val originalDay = cal.get(Calendar.DAY_OF_MONTH)
        var guard = 0
        while (cal.timeInMillis <= nowMs && guard < 1200) {
            when (repeat) {
                ReminderRepeat.DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
                ReminderRepeat.WEEKLY -> cal.add(Calendar.DAY_OF_YEAR, 7)
                ReminderRepeat.MONTHLY -> {
                    cal.set(Calendar.DAY_OF_MONTH, 1)
                    cal.add(Calendar.MONTH, 1)
                    val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                    cal.set(Calendar.DAY_OF_MONTH, minOf(originalDay, maxDay))
                }
                ReminderRepeat.NONE -> return null
            }
            guard++
        }
        return cal.timeInMillis
    }

    fun getStatus(reminderAt: Long?, nowMs: Long = System.currentTimeMillis()): ReminderStatus {
        val at = normalizeAt(reminderAt) ?: return ReminderStatus.NONE
        return when {
            at <= nowMs -> ReminderStatus.OVERDUE
            isSameLocalDay(at, nowMs) -> ReminderStatus.TODAY
            else -> ReminderStatus.UPCOMING
        }
    }

    fun formatShortLabel(reminderAt: Long?, nowMs: Long = System.currentTimeMillis()): String {
        val at = normalizeAt(reminderAt) ?: return ""
        val timeFmt = SimpleDateFormat("h:mm a", Locale.US).format(Date(at))
        if (at <= nowMs) {
            return if (isSameLocalDay(at, nowMs)) {
                "Overdue · $timeFmt"
            } else {
                val dateFmt = SimpleDateFormat("MMM d", Locale.US).format(Date(at))
                "Overdue · $dateFmt"
            }
        }
        if (isSameLocalDay(at, nowMs)) return "Today, $timeFmt"
        if (isTomorrow(at, nowMs)) return "Tomorrow, $timeFmt"
        return SimpleDateFormat("MMM d, h:mm a", Locale.US).format(Date(at))
    }

    fun countActiveReminders(notes: List<Note>, nowMs: Long = System.currentTimeMillis()): ReminderCounts {
        var reminders = 0
        var overdue = 0
        var today = 0
        for (note in notes) {
            if (note.isArchived || note.isDeleted || note.isHidden) continue
            when (getStatus(note.reminderAt, nowMs)) {
                ReminderStatus.OVERDUE -> {
                    reminders++
                    overdue++
                }
                ReminderStatus.TODAY -> {
                    reminders++
                    today++
                }
                ReminderStatus.UPCOMING -> reminders++
                ReminderStatus.NONE -> {}
            }
        }
        return ReminderCounts(reminders = reminders, overdue = overdue, today = today)
    }

    fun filterByScope(
        notes: List<Note>,
        mode: ReminderFilterMode,
        nowMs: Long = System.currentTimeMillis()
    ): List<Note> = when (mode) {
        ReminderFilterMode.ALL -> notes
        ReminderFilterMode.REMINDERS -> notes.filter { getStatus(it.reminderAt, nowMs) != ReminderStatus.NONE }
        ReminderFilterMode.OVERDUE -> notes.filter { getStatus(it.reminderAt, nowMs) == ReminderStatus.OVERDUE }
    }

    fun groupByBucket(
        notes: List<Note>,
        nowMs: Long = System.currentTimeMillis()
    ): ReminderBuckets {
        val overdue = mutableListOf<Note>()
        val today = mutableListOf<Note>()
        val upcoming = mutableListOf<Note>()
        for (note in notes) {
            if (note.isArchived || note.isDeleted || note.isHidden) continue
            when (getStatus(note.reminderAt, nowMs)) {
                ReminderStatus.OVERDUE -> overdue.add(note)
                ReminderStatus.TODAY -> today.add(note)
                ReminderStatus.UPCOMING -> upcoming.add(note)
                ReminderStatus.NONE -> {}
            }
        }
        val byDueAsc = compareBy<Note> { it.reminderAt ?: Long.MAX_VALUE }
        overdue.sortWith(byDueAsc)
        today.sortWith(byDueAsc)
        upcoming.sortWith(byDueAsc)
        return ReminderBuckets(overdue = overdue, today = today, upcoming = upcoming)
    }

    fun applyCompleteReminder(
        note: Note,
        nowMs: Long = System.currentTimeMillis()
    ): Pair<Long?, String> {
        val repeat = normalizeRepeat(note.reminderRepeat)
        val at = normalizeAt(note.reminderAt)
        if (at == null || repeat == ReminderRepeat.NONE) {
            return null to ReminderRepeat.NONE.id
        }
        val nextAt = computeNextRepeatOccurrence(at, repeat.id, nowMs)
        return nextAt to if (nextAt != null) repeat.id else ReminderRepeat.NONE.id
    }
}
