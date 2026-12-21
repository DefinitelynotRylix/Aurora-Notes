import React from 'react';
import { BellRing, Check, Clock, X } from 'lucide-react';
import { Note } from '../types';
import { ReminderSnoozeId, formatReminderLabel } from '../utils/reminders';

interface DueReminderBannerProps {
  note: Note;
  remainingCount: number;
  onOpenNote: (note: Note) => void;
  onComplete: (noteId: string) => void;
  onSnooze: (noteId: string, preset: ReminderSnoozeId) => void;
  onDismiss: (noteId: string) => void;
}

export const DueReminderBanner: React.FC<DueReminderBannerProps> = ({
  note,
  remainingCount,
  onOpenNote,
  onComplete,
  onSnooze,
  onDismiss,
}) => {
  const label = formatReminderLabel(note.reminderAt, note.reminderRepeat);

  return (
    <div
      role="status"
      aria-live="polite"
      data-testid="due-reminder-banner"
      className="fixed top-3 left-1/2 -translate-x-1/2 z-[65] w-[calc(100%-24px)] max-w-md rounded-2xl bg-white/95 dark:bg-[#1B1524]/95 backdrop-blur-md border border-[#D6BBFB] dark:border-[#4A3B60] shadow-[0_14px_38px_rgba(89,37,220,0.22)] p-3.5 space-y-2.5"
    >
      <div className="flex items-start justify-between gap-2">
        <button
          type="button"
          onClick={() => onOpenNote(note)}
          className="flex items-start gap-2.5 text-left min-w-0 flex-1 cursor-pointer group"
        >
          <span className="w-8 h-8 rounded-xl bg-[#F4EBFF] dark:bg-[#2B1E3E] text-[#5925DC] dark:text-[#C296FD] flex items-center justify-center shrink-0 mt-0.5">
            <BellRing className="w-4 h-4" />
          </span>
          <div className="min-w-0 flex-1">
            <p className="text-xs font-bold text-[#1E1A24] dark:text-[#F7EEFC] truncate group-hover:text-[#5925DC] dark:group-hover:text-[#C296FD]">
              {note.title || 'Untitled Note'}
            </p>
            <p className="text-[11px] font-medium text-rose-600 dark:text-rose-400 tabular-nums">
              {label}
              {remainingCount > 0 ? ` · +${remainingCount} more due` : ''}
            </p>
          </div>
        </button>

        <button
          type="button"
          onClick={() => onDismiss(note.id)}
          aria-label="Dismiss reminder alert"
          className="p-1.5 rounded-lg text-[#797487] dark:text-[#A39BAC] hover:bg-[#FAF8FB] dark:hover:bg-[#120E17] cursor-pointer"
        >
          <X className="w-3.5 h-3.5" />
        </button>
      </div>

      <div className="flex items-center gap-1.5 flex-wrap">
        <button
          type="button"
          onClick={() => onComplete(note.id)}
          className="min-h-[34px] px-3 rounded-xl bg-[#5925DC] dark:bg-[#9D5AF5] text-white text-[11px] font-semibold flex items-center gap-1 hover:opacity-95 cursor-pointer"
        >
          <Check className="w-3.5 h-3.5" />
          <span>Done</span>
        </button>
        <button
          type="button"
          onClick={() => onSnooze(note.id, '15m')}
          className="min-h-[34px] px-2.5 rounded-xl bg-[#FAF8FB] dark:bg-[#120E17] border border-[#EADBFC] dark:border-[#322742] text-[#484455] dark:text-[#A39BAC] hover:text-[#5925DC] dark:hover:text-[#C296FD] text-[11px] font-semibold flex items-center gap-1 cursor-pointer tabular-nums"
        >
          <Clock className="w-3 h-3" />
          <span>15m</span>
        </button>
        <button
          type="button"
          onClick={() => onSnooze(note.id, '1h')}
          className="min-h-[34px] px-2.5 rounded-xl bg-[#FAF8FB] dark:bg-[#120E17] border border-[#EADBFC] dark:border-[#322742] text-[#484455] dark:text-[#A39BAC] hover:text-[#5925DC] dark:hover:text-[#C296FD] text-[11px] font-semibold cursor-pointer tabular-nums"
        >
          1h
        </button>
        <button
          type="button"
          onClick={() => onSnooze(note.id, 'tomorrow')}
          className="min-h-[34px] px-2.5 rounded-xl bg-[#FAF8FB] dark:bg-[#120E17] border border-[#EADBFC] dark:border-[#322742] text-[#484455] dark:text-[#A39BAC] hover:text-[#5925DC] dark:hover:text-[#C296FD] text-[11px] font-semibold cursor-pointer"
        >
          Tomorrow
        </button>
      </div>
    </div>
  );
};
