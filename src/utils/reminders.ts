export type ReminderRepeat = 'none' | 'daily' | 'weekly' | 'monthly';

export type ReminderStatus = 'none' | 'overdue' | 'today' | 'upcoming';

export type ReminderFilterMode = 'all' | 'reminders' | 'overdue';

export type ReminderPresetId =
  | 'later_today'
  | 'tomorrow_morning'
  | 'this_weekend'
  | 'next_week';

export type ReminderSnoozeId = '15m' | '1h' | 'tomorrow';

export interface ReminderRepeatMeta {
  id: ReminderRepeat;
  label: string;
  shortLabel: string;
}

export const REMINDER_REPEAT_OPTIONS: readonly ReminderRepeatMeta[] = [
  { id: 'none', label: 'Does not repeat', shortLabel: 'Once' },
  { id: 'daily', label: 'Every day', shortLabel: 'Daily' },
  { id: 'weekly', label: 'Every week', shortLabel: 'Weekly' },
  { id: 'monthly', label: 'Every month', shortLabel: 'Monthly' },
] as const;

export interface ReminderNoteLike {
  id: string;
  title?: string;
  reminderAt?: number | null;
  reminderRepeat?: ReminderRepeat | string | null;
  isArchived?: boolean;
  isDeleted?: boolean;
  isHidden?: boolean;
}

export function normalizeReminderRepeat(raw?: string | null): ReminderRepeat {
  const clean = (raw || '').trim().toLowerCase();
  if (clean === 'daily' || clean === 'weekly' || clean === 'monthly') {
    return clean;
  }
  return 'none';
}

export function normalizeReminderAt(raw?: number | null): number | null {
  if (typeof raw !== 'number' || !Number.isFinite(raw) || raw <= 0) {
    return null;
  }
  return Math.floor(raw);
}

export function isSameLocalDay(aMs: number, bMs: number): boolean {
  const a = new Date(aMs);
  const b = new Date(bMs);
  return (
    a.getFullYear() === b.getFullYear() &&
    a.getMonth() === b.getMonth() &&
    a.getDate() === b.getDate()
  );
}

export function isLocalTomorrow(targetMs: number, nowMs: number): boolean {
  const tomorrow = new Date(nowMs);
  tomorrow.setHours(0, 0, 0, 0);
  tomorrow.setDate(tomorrow.getDate() + 1);
  return isSameLocalDay(targetMs, tomorrow.getTime());
}

export function computeReminderPresetTime(
  preset: ReminderPresetId,
  nowMs: number = Date.now()
): number {
  const base = new Date(nowMs);
  const target = new Date(nowMs);

  switch (preset) {
    case 'later_today': {
      // Round up to the next hour + 2 hours if early, capped cleanly inside the evening.
      target.setMinutes(0, 0, 0);
      const nextHour = base.getHours() + 3;
      if (nextHour <= 21) {
        target.setHours(nextHour);
      } else {
        target.setDate(target.getDate() + 1);
        target.setHours(9);
      }
      return target.getTime();
    }
    case 'tomorrow_morning': {
      target.setDate(target.getDate() + 1);
      target.setHours(9, 0, 0, 0);
      return target.getTime();
    }
    case 'this_weekend': {
      const day = target.getDay(); // 0=Sun..6=Sat
      const daysUntilSaturday = day === 6 ? 7 : (6 - day + 7) % 7;
      target.setDate(target.getDate() + daysUntilSaturday);
      target.setHours(10, 0, 0, 0);
      return target.getTime();
    }
    case 'next_week': {
      const day = target.getDay(); // 0=Sun..6=Sat
      const daysUntilMonday = day === 0 ? 1 : 8 - day;
      target.setDate(target.getDate() + daysUntilMonday);
      target.setHours(9, 0, 0, 0);
      return target.getTime();
    }
  }
}

export function computeSnoozeTime(
  snooze: ReminderSnoozeId,
  nowMs: number = Date.now()
): number {
  if (snooze === '15m') {
    return nowMs + 15 * 60 * 1000;
  }
  if (snooze === '1h') {
    return nowMs + 60 * 60 * 1000;
  }
  const tomorrow = new Date(nowMs);
  tomorrow.setDate(tomorrow.getDate() + 1);
  tomorrow.setHours(9, 0, 0, 0);
  return tomorrow.getTime();
}

function addOneMonthClamped(date: Date): Date {
  const targetYear = date.getFullYear();
  const targetMonth = date.getMonth() + 1;
  const originalDay = date.getDate();
  const candidate = new Date(date.getTime());
  candidate.setDate(1);
  candidate.setFullYear(targetYear, targetMonth, 1);
  const daysInTargetMonth = new Date(
    candidate.getFullYear(),
    candidate.getMonth() + 1,
    0
  ).getDate();
  candidate.setDate(Math.min(originalDay, daysInTargetMonth));
  return candidate;
}

export function computeNextRepeatOccurrence(
  currentAtMs: number,
  repeat: ReminderRepeat | string | null | undefined,
  nowMs: number = Date.now()
): number | null {
  const normalizedRepeat = normalizeReminderRepeat(repeat);
  const normalizedAt = normalizeReminderAt(currentAtMs);
  if (normalizedRepeat === 'none' || normalizedAt === null) {
    return null;
  }

  let next = new Date(normalizedAt);
  let guard = 0;
  while (next.getTime() <= nowMs && guard < 1200) {
    if (normalizedRepeat === 'daily') {
      next.setDate(next.getDate() + 1);
    } else if (normalizedRepeat === 'weekly') {
      next.setDate(next.getDate() + 7);
    } else {
      next = addOneMonthClamped(next);
    }
    guard += 1;
  }

  return next.getTime();
}

export function getReminderStatus(
  reminderAt?: number | null,
  nowMs: number = Date.now()
): ReminderStatus {
  const normalized = normalizeReminderAt(reminderAt);
  if (normalized === null) return 'none';
  if (normalized <= nowMs) return 'overdue';
  if (isSameLocalDay(normalized, nowMs)) return 'today';
  return 'upcoming';
}

export function formatReminderLabel(
  reminderAt?: number | null,
  repeat?: ReminderRepeat | string | null,
  nowMs: number = Date.now()
): string {
  const normalized = normalizeReminderAt(reminderAt);
  if (normalized === null) return '';

  const status = getReminderStatus(normalized, nowMs);
  const normalizedRepeat = normalizeReminderRepeat(repeat);
  const timeText = new Intl.DateTimeFormat('en-US', {
    hour: 'numeric',
    minute: '2-digit',
  }).format(normalized);

  const date = new Date(normalized);
  const nowDate = new Date(nowMs);
  const includeYear = date.getFullYear() !== nowDate.getFullYear();

  let dayText: string;
  if (isSameLocalDay(normalized, nowMs)) {
    dayText = 'Today';
  } else if (isLocalTomorrow(normalized, nowMs)) {
    dayText = 'Tomorrow';
  } else {
    dayText = new Intl.DateTimeFormat('en-US', {
      month: 'short',
      day: 'numeric',
      ...(includeYear ? { year: 'numeric' } : {}),
    }).format(normalized);
  }

  const prefix = status === 'overdue' ? 'Overdue · ' : '';
  const repeatSuffix =
    normalizedRepeat !== 'none'
      ? ` · ${normalizedRepeat.charAt(0).toUpperCase()}${normalizedRepeat.slice(1)}`
      : '';

  return `${prefix}${dayText}, ${timeText}${repeatSuffix}`;
}

export function formatReminderShortLabel(
  reminderAt?: number | null,
  nowMs: number = Date.now()
): string {
  const normalized = normalizeReminderAt(reminderAt);
  if (normalized === null) return '';

  const timeText = new Intl.DateTimeFormat('en-US', {
    hour: 'numeric',
    minute: '2-digit',
  }).format(normalized);

  if (normalized <= nowMs) {
    return isSameLocalDay(normalized, nowMs)
      ? `Overdue · ${timeText}`
      : `Overdue · ${new Intl.DateTimeFormat('en-US', { month: 'short', day: 'numeric' }).format(normalized)}`;
  }
  if (isSameLocalDay(normalized, nowMs)) {
    return `Today, ${timeText}`;
  }
  if (isLocalTomorrow(normalized, nowMs)) {
    return `Tomorrow, ${timeText}`;
  }
  return new Intl.DateTimeFormat('en-US', {
    month: 'short',
    day: 'numeric',
    hour: 'numeric',
    minute: '2-digit',
  }).format(normalized);
}

export interface ReminderCounts {
  reminders: number;
  overdue: number;
  today: number;
}

export function countDueAndOverdueReminders<T extends ReminderNoteLike>(
  notes: T[],
  nowMs: number = Date.now()
): ReminderCounts {
  let reminders = 0;
  let overdue = 0;
  let today = 0;
  for (const note of notes) {
    if (note.isArchived || note.isDeleted || note.isHidden) continue;
    const status = getReminderStatus(note.reminderAt, nowMs);
    if (status === 'none') continue;
    reminders += 1;
    if (status === 'overdue') overdue += 1;
    else if (status === 'today') today += 1;
  }
  return { reminders, overdue, today };
}

export function filterNotesByReminderScope<T extends ReminderNoteLike>(
  notes: T[],
  filter: ReminderFilterMode,
  nowMs: number = Date.now()
): T[] {
  if (filter === 'all') return notes;
  return notes.filter((note) => {
    const status = getReminderStatus(note.reminderAt, nowMs);
    if (filter === 'overdue') return status === 'overdue';
    return status !== 'none';
  });
}

export interface ReminderBuckets<T extends ReminderNoteLike> {
  overdue: T[];
  today: T[];
  upcoming: T[];
}

export function groupNotesByReminderBucket<T extends ReminderNoteLike>(
  notes: T[],
  nowMs: number = Date.now()
): ReminderBuckets<T> {
  const overdue: T[] = [];
  const today: T[] = [];
  const upcoming: T[] = [];

  for (const note of notes) {
    if (note.isArchived || note.isDeleted || note.isHidden) continue;
    const status = getReminderStatus(note.reminderAt, nowMs);
    if (status === 'overdue') overdue.push(note);
    else if (status === 'today') today.push(note);
    else if (status === 'upcoming') upcoming.push(note);
  }

  const byDueAsc = (a: T, b: T) => (a.reminderAt ?? 0) - (b.reminderAt ?? 0);
  overdue.sort(byDueAsc);
  today.sort(byDueAsc);
  upcoming.sort(byDueAsc);

  return { overdue, today, upcoming };
}

export function buildReminderAlertKey(noteId: string, reminderAt: number): string {
  return `${noteId}:${Math.floor(reminderAt)}`;
}

export function isReminderDueForAlert(
  note: ReminderNoteLike,
  firedKeys: ReadonlySet<string>,
  nowMs: number = Date.now()
): boolean {
  if (note.isArchived || note.isDeleted || note.isHidden) return false;
  const normalized = normalizeReminderAt(note.reminderAt);
  if (normalized === null || normalized > nowMs) return false;
  return !firedKeys.has(buildReminderAlertKey(note.id, normalized));
}

export function toDateTimeInputValues(timestamp?: number | null): {
  date: string;
  time: string;
} {
  const safeMs = normalizeReminderAt(timestamp) ?? computeReminderPresetTime('later_today');
  const d = new Date(safeMs);
  const pad = (n: number) => String(n).padStart(2, '0');
  return {
    date: `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`,
    time: `${pad(d.getHours())}:${pad(d.getMinutes())}`,
  };
}

export function parseDateTimeInputValues(dateStr: string, timeStr: string): number | null {
  const dateMatch = /^(\d{4})-(\d{2})-(\d{2})$/.exec(dateStr.trim());
  if (!dateMatch) return null;
  const timeMatch = /^(\d{2}):(\d{2})$/.exec((timeStr || '09:00').trim());
  if (!timeMatch) return null;

  const year = Number(dateMatch[1]);
  const month = Number(dateMatch[2]);
  const day = Number(dateMatch[3]);
  const hour = Number(timeMatch[1]);
  const minute = Number(timeMatch[2]);
  if (month < 1 || month > 12 || day < 1 || day > 31 || hour > 23 || minute > 59) {
    return null;
  }

  const parsed = new Date(year, month - 1, day, hour, minute, 0, 0);
  if (
    Number.isNaN(parsed.getTime()) ||
    parsed.getFullYear() !== year ||
    parsed.getMonth() !== month - 1 ||
    parsed.getDate() !== day
  ) {
    return null;
  }
  return parsed.getTime();
}

export function applyCompleteReminderUpdate<T extends ReminderNoteLike>(
  note: T,
  nowMs: number = Date.now()
): { reminderAt: number | null; reminderRepeat: ReminderRepeat } {
  const normalizedRepeat = normalizeReminderRepeat(note.reminderRepeat);
  const normalizedAt = normalizeReminderAt(note.reminderAt);
  if (normalizedAt === null || normalizedRepeat === 'none') {
    return { reminderAt: null, reminderRepeat: 'none' };
  }
  const nextAt = computeNextRepeatOccurrence(normalizedAt, normalizedRepeat, nowMs);
  return {
    reminderAt: nextAt,
    reminderRepeat: nextAt !== null ? normalizedRepeat : 'none',
  };
}

export function buildReminderSignature(note: {
  reminderAt?: number | null;
  reminderRepeat?: string | null;
}): string {
  const at = normalizeReminderAt(note.reminderAt);
  const repeat = normalizeReminderRepeat(note.reminderRepeat);
  return `${at ?? ''}|${repeat}`;
}
