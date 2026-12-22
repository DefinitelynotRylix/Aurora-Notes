import test from 'node:test';
import assert from 'node:assert/strict';
import {
  applyCompleteReminderUpdate,
  buildReminderAlertKey,
  computeNextRepeatOccurrence,
  computeReminderPresetTime,
  computeSnoozeTime,
  countDueAndOverdueReminders,
  filterNotesByReminderScope,
  formatReminderLabel,
  getReminderStatus,
  groupNotesByReminderBucket,
  isReminderDueForAlert,
  normalizeReminderAt,
  normalizeReminderRepeat,
  parseDateTimeInputValues,
  toDateTimeInputValues,
} from './reminders';
import { sortNotesForDisplay } from './editorRules';

test('normalizeReminderRepeat and normalizeReminderAt handle invalid values safely', () => {
  assert.equal(normalizeReminderRepeat('DAILY'), 'daily');
  assert.equal(normalizeReminderRepeat('weekly'), 'weekly');
  assert.equal(normalizeReminderRepeat('monthly'), 'monthly');
  assert.equal(normalizeReminderRepeat('hourly'), 'none');
  assert.equal(normalizeReminderRepeat(undefined), 'none');
  assert.equal(normalizeReminderAt(0), null);
  assert.equal(normalizeReminderAt(-5), null);
  assert.equal(normalizeReminderAt(NaN), null);
  assert.equal(normalizeReminderAt(1700000000123.9), 1700000000123);
});

test('computeReminderPresetTime produces expected future timestamps', () => {
  // Wednesday, Jan 15, 2025 10:15 AM local
  const wedMorning = new Date(2025, 0, 15, 10, 15, 0, 0).getTime();

  const laterToday = new Date(computeReminderPresetTime('later_today', wedMorning));
  assert.equal(laterToday.getDate(), 15);
  assert.equal(laterToday.getHours(), 13);
  assert.equal(laterToday.getMinutes(), 0);

  // Late night rolls later_today to tomorrow 9 AM
  const lateNight = new Date(2025, 0, 15, 20, 30, 0, 0).getTime();
  const rolled = new Date(computeReminderPresetTime('later_today', lateNight));
  assert.equal(rolled.getDate(), 16);
  assert.equal(rolled.getHours(), 9);

  const tomorrow = new Date(computeReminderPresetTime('tomorrow_morning', wedMorning));
  assert.equal(tomorrow.getDate(), 16);
  assert.equal(tomorrow.getHours(), 9);

  const weekend = new Date(computeReminderPresetTime('this_weekend', wedMorning));
  assert.equal(weekend.getDay(), 6);
  assert.equal(weekend.getHours(), 10);

  const nextWeek = new Date(computeReminderPresetTime('next_week', wedMorning));
  assert.equal(nextWeek.getDay(), 1);
  assert.equal(nextWeek.getDate(), 20);
  assert.equal(nextWeek.getHours(), 9);
});

test('computeNextRepeatOccurrence advances daily, weekly, and clamps monthly end-of-month', () => {
  const jan31 = new Date(2025, 0, 31, 9, 30, 0, 0).getTime();
  const febNow = new Date(2025, 1, 1, 8, 0, 0, 0).getTime();

  const nextMonth = new Date(computeNextRepeatOccurrence(jan31, 'monthly', febNow)!);
  assert.equal(nextMonth.getFullYear(), 2025);
  assert.equal(nextMonth.getMonth(), 1); // Feb
  assert.equal(nextMonth.getDate(), 28); // Clamped from 31 -> 28
  assert.equal(nextMonth.getHours(), 9);
  assert.equal(nextMonth.getMinutes(), 30);

  const nextDaily = new Date(computeNextRepeatOccurrence(jan31, 'daily', febNow)!);
  assert.equal(nextDaily.getMonth(), 1);
  assert.equal(nextDaily.getDate(), 1);
  assert.equal(nextDaily.getHours(), 9);

  const nextWeekly = new Date(computeNextRepeatOccurrence(jan31, 'weekly', febNow)!);
  assert.equal(nextWeekly.getMonth(), 1);
  assert.equal(nextWeekly.getDate(), 7);

  assert.equal(computeNextRepeatOccurrence(jan31, 'none', febNow), null);
});

test('snooze presets compute accurate future times', () => {
  const base = new Date(2025, 5, 10, 14, 0, 0, 0).getTime();
  assert.equal(computeSnoozeTime('15m', base), base + 15 * 60 * 1000);
  assert.equal(computeSnoozeTime('1h', base), base + 60 * 60 * 1000);
  const tomorrow = new Date(computeSnoozeTime('tomorrow', base));
  assert.equal(tomorrow.getDate(), 11);
  assert.equal(tomorrow.getHours(), 9);
});

test('status, counts, scope filter, and due alerts work consistently', () => {
  const now = new Date(2025, 4, 20, 12, 0, 0, 0).getTime();
  const overdueAt = now - 60 * 60 * 1000;
  const todayAt = now + 2 * 60 * 60 * 1000;
  const upcomingAt = now + 3 * 24 * 60 * 60 * 1000;

  assert.equal(getReminderStatus(null, now), 'none');
  assert.equal(getReminderStatus(overdueAt, now), 'overdue');
  assert.equal(getReminderStatus(todayAt, now), 'today');
  assert.equal(getReminderStatus(upcomingAt, now), 'upcoming');

  const notes = [
    { id: '1', title: 'Overdue note', reminderAt: overdueAt, reminderRepeat: 'none' },
    { id: '2', title: 'Today note', reminderAt: todayAt, reminderRepeat: 'daily' },
    { id: '3', title: 'Upcoming note', reminderAt: upcomingAt, reminderRepeat: 'weekly' },
    { id: '4', title: 'Archived overdue', reminderAt: overdueAt, isArchived: true },
    { id: '5', title: 'Hidden overdue', reminderAt: overdueAt, isHidden: true },
    { id: '6', title: 'Plain note', reminderAt: null },
  ];

  const counts = countDueAndOverdueReminders(notes, now);
  assert.deepEqual(counts, { reminders: 3, overdue: 1, today: 1 });

  assert.deepEqual(
    filterNotesByReminderScope(notes, 'overdue', now).map((n) => n.id),
    ['1', '4', '5']
  );
  assert.deepEqual(
    filterNotesByReminderScope(notes, 'reminders', now).map((n) => n.id),
    ['1', '2', '3', '4', '5']
  );

  const fired = new Set<string>();
  assert.equal(isReminderDueForAlert(notes[0], fired, now), true);
  assert.equal(isReminderDueForAlert(notes[3], fired, now), false);
  assert.equal(isReminderDueForAlert(notes[4], fired, now), false);
  fired.add(buildReminderAlertKey(notes[0].id, overdueAt));
  assert.equal(isReminderDueForAlert(notes[0], fired, now), false);
});

test('applyCompleteReminderUpdate clears one-time and advances repeating reminders', () => {
  const now = new Date(2025, 4, 20, 12, 0, 0, 0).getTime();
  const past = new Date(2025, 4, 20, 10, 0, 0, 0).getTime();

  assert.deepEqual(
    applyCompleteReminderUpdate({ id: 'a', reminderAt: past, reminderRepeat: 'none' }, now),
    { reminderAt: null, reminderRepeat: 'none' }
  );

  const advanced = applyCompleteReminderUpdate(
    { id: 'b', reminderAt: past, reminderRepeat: 'daily' },
    now
  );
  assert.equal(advanced.reminderRepeat, 'daily');
  assert.ok(advanced.reminderAt !== null && advanced.reminderAt > now);
});

test('formatReminderLabel and date/time input round-trip cleanly', () => {
  const now = new Date(2025, 4, 20, 12, 0, 0, 0).getTime();
  const overdue = new Date(2025, 4, 20, 9, 15, 0, 0).getTime();
  const label = formatReminderLabel(overdue, 'daily', now);
  assert.ok(label.includes('Overdue'));
  assert.ok(label.includes('Today'));
  assert.ok(label.includes('Daily'));

  const parts = toDateTimeInputValues(overdue);
  assert.equal(parts.date, '2025-05-20');
  assert.equal(parts.time, '09:15');
  assert.equal(parseDateTimeInputValues(parts.date, parts.time), overdue);
  assert.equal(parseDateTimeInputValues('2025-02-31', '09:00'), null);
});

test('sortNotesForDisplay due_asc puts earliest reminders first and non-reminders last', () => {
  const notes = [
    { id: 'no-rem', title: 'None', updatedAt: 500, reminderAt: null },
    { id: 'later', title: 'Later', updatedAt: 200, reminderAt: 2000 },
    { id: 'soon', title: 'Soon', updatedAt: 100, reminderAt: 1000 },
  ];
  assert.deepEqual(
    sortNotesForDisplay(notes, 'due_asc', false).map((n) => n.id),
    ['soon', 'later', 'no-rem']
  );
});

test('groupNotesByReminderBucket groups active reminders into sorted overdue, today, and upcoming lists', () => {
  const now = new Date(2025, 0, 15, 12, 0, 0, 0).getTime();
  const sample = [
    { id: 'overdue-late', reminderAt: now - 10 * 60_000 },
    { id: 'overdue-early', reminderAt: now - 90 * 60_000 },
    { id: 'today-late', reminderAt: now + 5 * 60 * 60_000 },
    { id: 'today-early', reminderAt: now + 30 * 60_000 },
    { id: 'upcoming-late', reminderAt: now + 4 * 24 * 60 * 60_000 },
    { id: 'upcoming-early', reminderAt: now + 24 * 60 * 60_000 },
    { id: 'archived', reminderAt: now - 5 * 60_000, isArchived: true },
    { id: 'deleted', reminderAt: now - 5 * 60_000, isDeleted: true },
    { id: 'hidden', reminderAt: now + 60_000, isHidden: true },
    { id: 'none', reminderAt: null },
  ];

  const buckets = groupNotesByReminderBucket(sample, now);
  assert.deepEqual(
    buckets.overdue.map((n) => n.id),
    ['overdue-early', 'overdue-late']
  );
  assert.deepEqual(
    buckets.today.map((n) => n.id),
    ['today-early', 'today-late']
  );
  assert.deepEqual(
    buckets.upcoming.map((n) => n.id),
    ['upcoming-early', 'upcoming-late']
  );
});

