import React, { useState, useEffect } from 'react';
import { Bell, Calendar, Clock, Repeat, Trash2, X } from 'lucide-react';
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

const PRESET_ITEMS: { id: ReminderPresetId; label: string; hint: string }[] = [
  { id: 'later_today', label: 'Later today', hint: '+3 hrs' },
  { id: 'tomorrow_morning', label: 'Tomorrow', hint: '9:00 AM' },
  { id: 'this_weekend', label: 'This weekend', hint: 'Sat 10 AM' },
  { id: 'next_week', label: 'Next week', hint: 'Mon 9 AM' },
];

export const ReminderPicker: React.FC<ReminderPickerProps> = ({
  reminderAt,
  reminderRepeat,
  onSave,
  onClose,
}) => {
  const initialAt = normalizeReminderAt(reminderAt);
  const initialValues = toDateTimeInputValues(initialAt);
  const [dateValue, setDateValue] = useState(initialValues.date);
  const [timeValue, setTimeValue] = useState(initialValues.time);
  const [repeat, setRepeat] = useState<ReminderRepeat>(normalizeReminderRepeat(reminderRepeat));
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

  const handlePresetClick = (presetId: ReminderPresetId) => {
    const ts = computeReminderPresetTime(presetId);
    const next = toDateTimeInputValues(ts);
    setDateValue(next.date);
    setTimeValue(next.time);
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
      className="fixed inset-0 z-[70] flex items-end sm:items-center justify-center p-0 sm:p-4 bg-black/50 backdrop-blur-xs"
      onClick={onClose}
      role="dialog"
      aria-modal="true"
      aria-label="Set note reminder"
    >
      <form
        onSubmit={handleSave}
        onClick={(e) => e.stopPropagation()}
        className="w-full sm:max-w-sm rounded-t-3xl sm:rounded-2xl bg-white dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742] shadow-[0_24px_60px_rgba(30,10,70,0.28)] p-5 space-y-4"
      >
        <div className="flex items-center justify-between gap-2">
          <div className="flex items-center gap-2 text-[#1E1A24] dark:text-[#F7EEFC]">
            <Bell className="w-4 h-4 text-[#5925DC] dark:text-[#C296FD]" />
            <h3 className="text-sm font-bold tracking-tight">Set reminder</h3>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close reminder picker"
            className="min-w-[36px] min-h-[36px] rounded-xl flex items-center justify-center text-[#797487] dark:text-[#A39BAC] hover:bg-[#FAF8FB] dark:hover:bg-[#120E17] cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* Quick presets */}
        <div className="grid grid-cols-2 gap-2">
          {PRESET_ITEMS.map((preset) => (
            <button
              key={preset.id}
              type="button"
              onClick={() => handlePresetClick(preset.id)}
              className="min-h-[44px] px-3 py-2 rounded-xl border border-[#EADBFC] dark:border-[#322742] bg-[#FAF8FB] dark:bg-[#120E17] hover:border-[#9D5AF5] hover:bg-[#F4EBFF] dark:hover:bg-[#2B1E3E] text-left transition-colors cursor-pointer"
            >
              <span className="block text-xs font-semibold text-[#1E1A24] dark:text-[#F7EEFC]">
                {preset.label}
              </span>
              <span className="block text-[10px] text-[#797487] dark:text-[#A39BAC] tabular-nums">
                {preset.hint}
              </span>
            </button>
          ))}
        </div>

        {/* Date & Time inputs */}
        <div className="grid grid-cols-2 gap-2.5">
          <label className="flex flex-col gap-1 text-[11px] font-semibold text-[#484455] dark:text-[#A39BAC]">
            <span className="flex items-center gap-1">
              <Calendar className="w-3 h-3 text-[#5925DC] dark:text-[#C296FD]" />
              Date
            </span>
            <input
              type="date"
              aria-label="Reminder date"
              value={dateValue}
              onChange={(e) => {
                setDateValue(e.target.value);
                setErrorMsg(null);
              }}
              className="min-h-[42px] px-2.5 rounded-xl bg-[#FAF8FB] dark:bg-[#120E17] border border-[#EADBFC] dark:border-[#322742] text-xs font-medium text-[#1E1A24] dark:text-[#F7EEFC] focus:outline-none focus:ring-2 focus:ring-[#5925DC]/40 tabular-nums"
            />
          </label>

          <label className="flex flex-col gap-1 text-[11px] font-semibold text-[#484455] dark:text-[#A39BAC]">
            <span className="flex items-center gap-1">
              <Clock className="w-3 h-3 text-[#5925DC] dark:text-[#C296FD]" />
              Time
            </span>
            <input
              type="time"
              aria-label="Reminder time"
              value={timeValue}
              onChange={(e) => {
                setTimeValue(e.target.value);
                setErrorMsg(null);
              }}
              className="min-h-[42px] px-2.5 rounded-xl bg-[#FAF8FB] dark:bg-[#120E17] border border-[#EADBFC] dark:border-[#322742] text-xs font-medium text-[#1E1A24] dark:text-[#F7EEFC] focus:outline-none focus:ring-2 focus:ring-[#5925DC]/40 tabular-nums"
            />
          </label>
        </div>

        {/* Repeat selector */}
        <div className="space-y-1.5">
          <div className="flex items-center gap-1 text-[11px] font-semibold text-[#484455] dark:text-[#A39BAC]">
            <Repeat className="w-3 h-3 text-[#5925DC] dark:text-[#C296FD]" />
            <span>Repeat</span>
          </div>
          <div className="grid grid-cols-4 gap-1 p-1 rounded-xl bg-[#FAF8FB] dark:bg-[#120E17] border border-[#EADBFC] dark:border-[#322742]">
            {REMINDER_REPEAT_OPTIONS.map((opt) => {
              const active = repeat === opt.id;
              return (
                <button
                  key={opt.id}
                  type="button"
                  aria-pressed={active}
                  onClick={() => setRepeat(opt.id)}
                  className={`min-h-[34px] px-2 rounded-lg text-[11px] font-semibold transition-colors whitespace-nowrap cursor-pointer ${
                    active
                      ? 'bg-[#5925DC] dark:bg-[#9D5AF5] text-white shadow-xs'
                      : 'text-[#484455] dark:text-[#A39BAC] hover:text-[#1E1A24] dark:hover:text-[#F7EEFC]'
                  }`}
                >
                  {opt.shortLabel}
                </button>
              );
            })}
          </div>
        </div>

        {errorMsg && (
          <p role="alert" className="text-[11px] font-medium text-rose-600 dark:text-rose-400">
            {errorMsg}
          </p>
        )}

        <div className="flex items-center justify-between gap-2 pt-1">
          {initialAt !== null ? (
            <button
              type="button"
              onClick={() => {
                onSave(null, 'none');
                onClose();
              }}
              className="min-h-[42px] px-3 rounded-xl text-xs font-semibold text-rose-600 dark:text-rose-400 hover:bg-rose-50 dark:hover:bg-rose-950/40 flex items-center gap-1.5 cursor-pointer"
            >
              <Trash2 className="w-3.5 h-3.5" />
              <span>Clear</span>
            </button>
          ) : (
            <span />
          )}

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={onClose}
              className="min-h-[42px] px-3.5 rounded-xl text-xs font-semibold text-[#484455] dark:text-[#A39BAC] border border-[#EADBFC] dark:border-[#322742] hover:bg-[#FAF8FB] dark:hover:bg-[#120E17] cursor-pointer"
            >
              Cancel
            </button>
            <button
              type="submit"
              className="min-h-[42px] px-4 rounded-xl text-xs font-semibold text-white bg-[#5925DC] dark:bg-[#9D5AF5] hover:opacity-95 shadow-sm cursor-pointer"
            >
              Save reminder
            </button>
          </div>
        </div>
      </form>
    </div>
  );
};
