import React, { useState, useEffect } from 'react';
import { X } from 'lucide-react';
import {
  REMINDER_REPEAT_OPTIONS,
  ReminderPresetId,
  ReminderRepeat,
  computeReminderPresetTime,
  normalizeReminderAt,
  normalizeReminderRepeat,
  parseDateTimeInputValues,
  toDateTimeInputValues,
} from '../utils/reminders';

interface ReminderPickerProps {
  reminderAt?: number | null;
  reminderRepeat?: ReminderRepeat;
  onSave: (reminderAt: number | null, reminderRepeat: ReminderRepeat) => void;
  onClose: () => void;
}

const QUICK_PRESETS: readonly { id: ReminderPresetId; label: string }[] = [
  { id: 'later_today', label: 'Later' },
  { id: 'tomorrow_morning', label: 'Tomorrow' },
  { id: 'next_week', label: 'Next week' },
] as const;

function getDefaultReminderTimestamp(): number {
  const now = new Date();
  now.setSeconds(0, 0);
  return now.getTime();
}

export const ReminderPicker: React.FC<ReminderPickerProps> = ({
  reminderAt,
  reminderRepeat,
  onSave,
  onClose,
}) => {
  const initialAt = normalizeReminderAt(reminderAt);
  const initialValues = toDateTimeInputValues(initialAt ?? getDefaultReminderTimestamp());
  const [dateValue, setDateValue] = useState(initialValues.date);
  const [timeValue, setTimeValue] = useState(initialValues.time);
  const [repeat, setRepeat] = useState<ReminderRepeat>(normalizeReminderRepeat(reminderRepeat));
  const [activePreset, setActivePreset] = useState<ReminderPresetId | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    const handleKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        e.stopPropagation();
        onClose();
      }
    };
    window.addEventListener('keydown', handleKey);
    return () => window.removeEventListener('keydown', handleKey);
  }, [onClose]);

  const applyPreset = (preset: ReminderPresetId) => {
    const nextTs = computeReminderPresetTime(preset);
    const nextValues = toDateTimeInputValues(nextTs);
    setDateValue(nextValues.date);
    setTimeValue(nextValues.time);
    setActivePreset(preset);
    setErrorMsg(null);
  };

  const handleSave = (e: React.FormEvent) => {
    e.preventDefault();
    const parsed = parseDateTimeInputValues(dateValue, timeValue);
    if (parsed === null) {
      setErrorMsg('Please choose a valid date and time.');
      return;
    }
    onSave(parsed, repeat);
    onClose();
  };

  return (
    <div
      className="fixed inset-0 z-[70] flex items-end sm:items-center justify-center p-0 sm:p-4 bg-black/55 backdrop-blur-xs"
      onClick={onClose}
      role="dialog"
      aria-modal="true"
      aria-label="Set note reminder"
    >
      <form
        onSubmit={handleSave}
        onClick={(e) => e.stopPropagation()}
        className="w-full sm:max-w-[360px] rounded-t-[24px] sm:rounded-[20px] bg-white dark:bg-[#1C1921] border border-[#1E1A24]/10 dark:border-white/10 shadow-[0_20px_50px_-12px_rgba(30,26,36,0.28)] dark:shadow-[0_24px_60px_-12px_rgba(0,0,0,0.72)] p-5 space-y-4"
      >
        {/* Clean Header */}
        <div className="flex items-center justify-between gap-2">
          <h3 className="text-[16px] font-semibold text-[#1E1A24] dark:text-[#F5EFFB] tracking-tight">
            Reminder
          </h3>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close reminder picker"
            className="w-8 h-8 rounded-lg flex items-center justify-center text-[#6E677D] dark:text-[#A196B4] hover:bg-[#1E1A24]/[0.06] dark:hover:bg-white/[0.08] hover:text-[#1E1A24] dark:hover:text-[#F5EFFB] transition-colors cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* 1-Tap Quick Presets */}
        <div className="grid grid-cols-3 gap-1.5">
          {QUICK_PRESETS.map((preset) => {
            const isSelected = activePreset === preset.id;
            return (
              <button
                key={preset.id}
                type="button"
                aria-pressed={isSelected}
                onClick={() => applyPreset(preset.id)}
                className={`min-h-[38px] px-2.5 rounded-[12px] text-[12px] font-semibold transition-all whitespace-nowrap cursor-pointer active:scale-[0.98] ${
                  isSelected
                    ? 'bg-[#5925DC]/12 dark:bg-[#7C4DFF]/22 text-[#5925DC] dark:text-[#D5BCFF]'
                    : 'bg-[#1E1A24]/[0.045] hover:bg-[#1E1A24]/[0.08] dark:bg-white/[0.055] dark:hover:bg-white/[0.1] text-[#1E1A24]/85 dark:text-[#F5EFFB]/85'
                }`}
              >
                {preset.label}
              </button>
            );
          })}
        </div>

        {/* Date & Time Tonal Inputs */}
        <div className="grid grid-cols-2 gap-2.5">
          <label className="flex flex-col gap-1.5 text-[11.5px] font-medium text-[#6E677D] dark:text-[#A196B4]">
            <span>Date</span>
            <input
              type="date"
              aria-label="Reminder date"
              value={dateValue}
              onChange={(e) => {
                setDateValue(e.target.value);
                setActivePreset(null);
                setErrorMsg(null);
              }}
              className="min-h-[42px] px-3 rounded-[12px] bg-[#1E1A24]/[0.045] dark:bg-white/[0.055] text-[12.5px] font-medium text-[#1E1A24] dark:text-[#F5EFFB] [color-scheme:light] dark:[color-scheme:dark] focus:outline-none focus:ring-2 focus:ring-[#5925DC]/35 dark:focus:ring-[#7C4DFF]/45 tabular-nums"
            />
          </label>

          <label className="flex flex-col gap-1.5 text-[11.5px] font-medium text-[#6E677D] dark:text-[#A196B4]">
            <span>Time</span>
            <input
              type="time"
              aria-label="Reminder time"
              value={timeValue}
              onChange={(e) => {
                setTimeValue(e.target.value);
                setActivePreset(null);
                setErrorMsg(null);
              }}
              className="min-h-[42px] px-3 rounded-[12px] bg-[#1E1A24]/[0.045] dark:bg-white/[0.055] text-[12.5px] font-medium text-[#1E1A24] dark:text-[#F5EFFB] [color-scheme:light] dark:[color-scheme:dark] focus:outline-none focus:ring-2 focus:ring-[#5925DC]/35 dark:focus:ring-[#7C4DFF]/45 tabular-nums"
            />
          </label>
        </div>

        {/* Segmented Repeat Selector */}
        <div className="space-y-1.5">
          <div className="text-[11.5px] font-medium text-[#6E677D] dark:text-[#A196B4]">
            Repeat
          </div>
          <div className="grid grid-cols-4 gap-1 p-1 rounded-[12px] bg-[#1E1A24]/[0.045] dark:bg-white/[0.055]">
            {REMINDER_REPEAT_OPTIONS.map((opt) => {
              const active = repeat === opt.id;
              return (
                <button
                  key={opt.id}
                  type="button"
                  aria-pressed={active}
                  onClick={() => setRepeat(opt.id)}
                  className={`min-h-[34px] px-1.5 rounded-[9px] text-[11.5px] font-semibold transition-all whitespace-nowrap cursor-pointer ${
                    active
                      ? 'bg-white dark:bg-[#2C2636] text-[#1E1A24] dark:text-[#F5EFFB] shadow-xs'
                      : 'text-[#6E677D] dark:text-[#A196B4] hover:text-[#1E1A24] dark:hover:text-[#F5EFFB]'
                  }`}
                >
                  {opt.shortLabel}
                </button>
              );
            })}
          </div>
        </div>

        {errorMsg && (
          <p role="alert" className="text-[11.5px] font-medium text-rose-600 dark:text-rose-400">
            {errorMsg}
          </p>
        )}

        {/* Clean Footer */}
        <div className="flex items-center justify-between gap-2 pt-1">
          {initialAt !== null ? (
            <button
              type="button"
              onClick={() => {
                onSave(null, 'none');
                onClose();
              }}
              className="min-h-[40px] px-3 rounded-[10px] text-[12.5px] font-medium text-rose-600 dark:text-rose-400 hover:bg-rose-500/10 transition-colors cursor-pointer"
            >
              Clear
            </button>
          ) : (
            <span />
          )}

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={onClose}
              className="min-h-[40px] px-3.5 rounded-[10px] text-[12.5px] font-semibold text-[#6E677D] dark:text-[#A196B4] hover:bg-[#1E1A24]/[0.05] dark:hover:bg-white/[0.07] transition-colors cursor-pointer"
            >
              Cancel
            </button>
            <button
              type="submit"
              className="min-h-[40px] px-4 rounded-[12px] text-[12.5px] font-semibold text-white bg-[#5925DC] dark:bg-[#7C4DFF] hover:brightness-105 active:scale-[0.98] transition-all cursor-pointer"
            >
              Save
            </button>
          </div>
        </div>
      </form>
    </div>
  );
};
