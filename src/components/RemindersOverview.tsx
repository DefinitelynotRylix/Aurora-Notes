import React from 'react';
import { Bell, BellRing, Check, Clock, Repeat } from 'lucide-react';
import type { Note } from '../types';
import {
  ReminderFilterMode,
  ReminderSnoozeId,
  formatReminderLabel,
  groupNotesByReminderBucket,
  normalizeReminderRepeat,
} from '../utils/reminders';

interface RemindersOverviewProps {
  notes: Note[];
  mode: ReminderFilterMode;
  nowMs: number;
  onOpenNote: (note: Note) => void;
  onComplete: (noteId: string) => void;
  onSnooze: (noteId: string, preset: ReminderSnoozeId) => void;
  onShowAllNotes: () => void;
}

interface ReminderSectionProps {
  title: string;
  items: Note[];
  tone: 'danger' | 'accent' | 'neutral';
  nowMs: number;
  onOpenNote: (note: Note) => void;
  onComplete: (noteId: string) => void;
  onSnooze: (noteId: string, preset: ReminderSnoozeId) => void;
}

const ReminderSection: React.FC<ReminderSectionProps> = ({
  title,
  items,
  tone,
  nowMs,
  onOpenNote,
  onComplete,
  onSnooze,
}) => {
  if (items.length === 0) return null;

  const headingTone =
    tone === 'danger'
      ? 'text-rose-600 dark:text-rose-400'
      : tone === 'accent'
        ? 'text-[#5925DC] dark:text-[#C296FD]'
        : 'text-[#797487] dark:text-[#A39BAC]';

  const countBadgeTone =
    tone === 'danger'
      ? 'bg-rose-100 dark:bg-rose-900/50 text-rose-700 dark:text-rose-300'
      : 'bg-[#F4EBFF] dark:bg-[#2B1E3E] text-[#5925DC] dark:text-[#C296FD]';

  return (
    <section className="space-y-2" data-testid={`reminders-section-${title.toLowerCase()}`}>
      <div className="flex items-center gap-2 px-1">
        {tone === 'danger' ? (
          <BellRing className={`w-3.5 h-3.5 ${headingTone}`} />
        ) : (
          <Bell className={`w-3.5 h-3.5 ${headingTone}`} />
        )}
        <h3 className={`text-[11px] font-bold tracking-wider uppercase ${headingTone}`}>
          {title}
        </h3>
        <span className={`px-1.5 py-0.2 rounded-full text-[10px] font-bold tabular-nums ${countBadgeTone}`}>
          {items.length}
        </span>
      </div>

      <div className="space-y-2">
        {items.map((note) => {
          const repeat = normalizeReminderRepeat(note.reminderRepeat);
          const timeLabel = formatReminderLabel(note.reminderAt, note.reminderRepeat, nowMs);
          return (
            <div
              key={note.id}
              data-testid={`reminder-overview-row-${note.id}`}
              className="aurora-glass-neutral rounded-2xl p-3 space-y-2.5 transition-all"
            >
              <button
                type="button"
                onClick={() => onOpenNote(note)}
                className="w-full text-left flex items-start justify-between gap-2 cursor-pointer group"
              >
                <div className="min-w-0 flex-1 space-y-0.5">
                  <p className="text-[13.5px] font-semibold text-[#1E1A24] dark:text-[#F7EEFC] truncate group-hover:text-[#5925DC] dark:group-hover:text-[#C296FD]">
                    {note.title || 'Untitled Note'}
                  </p>
                  <p
                    className={`text-[11.5px] font-medium tabular-nums flex items-center gap-1.5 ${
                      tone === 'danger'
                        ? 'text-rose-600 dark:text-rose-400'
                        : 'text-[#797487] dark:text-[#A39BAC]'
                    }`}
                  >
                    <Clock className="w-3 h-3 shrink-0" />
                    <span className="truncate">{timeLabel}</span>
                    {repeat !== 'none' && <Repeat className="w-3 h-3 shrink-0 opacity-80" />}
                  </p>
                </div>

                {note.tags && note.tags.length > 0 && (
                  <span className="px-2 py-0.5 rounded-lg bg-[#F4EBFF] dark:bg-[#2B1E3E] text-[#5925DC] dark:text-[#C296FD] text-[10px] font-semibold shrink-0 max-w-[96px] truncate">
                    #{note.tags[0]}
                  </span>
                )}
              </button>

              <div className="flex items-center gap-1.5 flex-wrap">
                <button
                  type="button"
                  data-testid={`reminder-done-${note.id}`}
                  onClick={() => onComplete(note.id)}
                  className="aurora-glass-accent min-h-[30px] px-3 rounded-xl text-white text-[11px] font-semibold flex items-center gap-1 active:scale-95 transition-all cursor-pointer"
                >
                  <Check className="w-3 h-3 stroke-[2.5]" />
                  <span>Done</span>
                </button>
                <button
                  type="button"
                  data-testid={`reminder-snooze-15m-${note.id}`}
                  onClick={() => onSnooze(note.id, '15m')}
                  className="aurora-glass-tinted min-h-[30px] px-2.5 rounded-xl text-[#5925DC] dark:text-[#C296FD] text-[11px] font-semibold tabular-nums hover:brightness-[1.04] active:scale-95 transition-all cursor-pointer"
                >
                  +15m
                </button>
                <button
                  type="button"
                  data-testid={`reminder-snooze-1h-${note.id}`}
                  onClick={() => onSnooze(note.id, '1h')}
                  className="aurora-glass-tinted min-h-[30px] px-2.5 rounded-xl text-[#5925DC] dark:text-[#C296FD] text-[11px] font-semibold tabular-nums hover:brightness-[1.04] active:scale-95 transition-all cursor-pointer"
                >
                  +1h
                </button>
                <button
                  type="button"
                  data-testid={`reminder-snooze-tomorrow-${note.id}`}
                  onClick={() => onSnooze(note.id, 'tomorrow')}
                  className="aurora-glass-tinted min-h-[30px] px-2.5 rounded-xl text-[#5925DC] dark:text-[#C296FD] text-[11px] font-semibold hover:brightness-[1.04] active:scale-95 transition-all cursor-pointer"
                >
                  Tomorrow
                </button>
              </div>
            </div>
          );
        })}
      </div>
    </section>
  );
};

export const RemindersOverview: React.FC<RemindersOverviewProps> = ({
  notes,
  mode,
  nowMs,
  onOpenNote,
  onComplete,
  onSnooze,
  onShowAllNotes,
}) => {
  const buckets = groupNotesByReminderBucket(notes, nowMs);
  const visibleOverdue = buckets.overdue;
  const visibleToday = mode === 'overdue' ? [] : buckets.today;
  const visibleUpcoming = mode === 'overdue' ? [] : buckets.upcoming;
  const totalVisible = visibleOverdue.length + visibleToday.length + visibleUpcoming.length;

  if (totalVisible === 0) {
    return (
      <div className="py-14 text-center flex flex-col items-center justify-center">
        <div className="aurora-glass-tinted w-13 h-13 rounded-2xl flex items-center justify-center text-[#5925DC] dark:text-[#C296FD] mb-3">
          <Bell className="w-6 h-6 stroke-[1.7]" />
        </div>
        <h3 className="font-bold text-base text-[#1E1A24] dark:text-[#F7EEFC] mb-1">
          {mode === 'overdue' ? 'No overdue reminders' : 'No upcoming reminders'}
        </h3>
        <p className="text-xs text-[#797487] dark:text-[#A39BAC] max-w-xs mb-3">
          All caught up. Set a reminder inside any note to see it here.
        </p>
        <button
          type="button"
          onClick={onShowAllNotes}
          className="aurora-glass-neutral px-3.5 py-1.5 rounded-xl text-xs font-semibold text-[#5925DC] dark:text-[#C296FD] cursor-pointer"
        >
          Back to All Notes
        </button>
      </div>
    );
  }

  return (
    <div className="space-y-4 pb-6" data-testid="reminders-overview">
      <ReminderSection
        title="Overdue"
        items={visibleOverdue}
        tone="danger"
        nowMs={nowMs}
        onOpenNote={onOpenNote}
        onComplete={onComplete}
        onSnooze={onSnooze}
      />
      <ReminderSection
        title="Today"
        items={visibleToday}
        tone="accent"
        nowMs={nowMs}
        onOpenNote={onOpenNote}
        onComplete={onComplete}
        onSnooze={onSnooze}
      />
      <ReminderSection
        title="Upcoming"
        items={visibleUpcoming}
        tone="neutral"
        nowMs={nowMs}
        onOpenNote={onOpenNote}
        onComplete={onComplete}
        onSnooze={onSnooze}
      />
    </div>
  );
};
