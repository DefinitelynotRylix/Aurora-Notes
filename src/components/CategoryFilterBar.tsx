import React, { useState, useRef } from 'react';
import { Plus, X, ChevronLeft, Bell, BellRing } from 'lucide-react';
import type { ReminderFilterMode } from '../utils/reminders';

interface CategoryFilterBarProps {
  currentCategory: string;
  onSelectCategory: (category: string) => void;
  customCategories: string[];
  onAddCategory: (category: string) => void;
  onRemoveCategory: (category: string) => void;
  counts: Record<string, number>;
  orientation?: 'horizontal' | 'vertical';
  onCollapseRail?: () => void;
  allowCreateTag?: boolean;
  allowDeleteTag?: boolean;
  reminderFilter?: ReminderFilterMode;
  reminderCounts?: { reminders: number; overdue: number };
  onSelectReminderFilter?: (mode: ReminderFilterMode) => void;
}

export const CategoryFilterBar: React.FC<CategoryFilterBarProps> = ({
  currentCategory,
  onSelectCategory,
  customCategories,
  onAddCategory,
  onRemoveCategory,
  counts,
  orientation = 'horizontal',
  onCollapseRail,
  allowCreateTag = true,
  allowDeleteTag = true,
  reminderFilter = 'all',
  reminderCounts,
  onSelectReminderFilter,
}) => {
  const [isAdding, setIsAdding] = useState(false);
  const [newTagName, setNewTagName] = useState('');
  const [pendingDeleteTag, setPendingDeleteTag] = useState<string | null>(null);
  const longPressTimerRef = useRef<number | null>(null);

  const handleAddSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const clean = newTagName.trim().replace(/^#/, '').trim();
    if (clean && clean.toLowerCase() !== 'all' && !customCategories.includes(clean)) {
      onAddCategory(clean);
      onSelectCategory(clean);
      setNewTagName('');
      setIsAdding(false);
    }
  };

  const startLongPress = (tag: string) => {
    if (!allowDeleteTag) return;
    if (longPressTimerRef.current) {
      window.clearTimeout(longPressTimerRef.current);
    }
    longPressTimerRef.current = window.setTimeout(() => {
      setPendingDeleteTag(tag);
    }, 450);
  };

  const clearLongPress = () => {
    if (longPressTimerRef.current) {
      window.clearTimeout(longPressTimerRef.current);
      longPressTimerRef.current = null;
    }
  };

  const isAllActive = currentCategory === 'All' && reminderFilter === 'all';
  const showOverdueChip =
    Boolean(onSelectReminderFilter) &&
    ((reminderCounts?.overdue ?? 0) > 0 || reminderFilter === 'overdue');
  const showRemindersChip =
    Boolean(onSelectReminderFilter) &&
    ((reminderCounts?.reminders ?? 0) > 0 || reminderFilter === 'reminders');

  return (
    <div className="w-full overflow-x-auto no-scrollbar pt-1 pb-1 px-1">
      {pendingDeleteTag && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-xs animate-fadeIn"
          onClick={() => setPendingDeleteTag(null)}
        >
          <div
            className="w-full max-w-xs rounded-2xl bg-white dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742] p-5 shadow-2xl space-y-3"
            onClick={(e) => e.stopPropagation()}
          >
            <h4 className="font-bold text-sm text-[#1E1A24] dark:text-[#F7EEFC]">
              Delete Tag #{pendingDeleteTag}?
            </h4>
            <p className="text-xs text-[#797487] dark:text-[#A39BAC] leading-relaxed">
              Deleting this tag will remove the tag and return any notes under #{pendingDeleteTag} back into All without deleting the notes.
            </p>
            <div className="flex justify-end gap-2 pt-2">
              <button
                type="button"
                onClick={() => setPendingDeleteTag(null)}
                className="px-3 py-1.5 rounded-xl text-xs font-semibold text-[#797487] hover:bg-[#FAF8FB] dark:hover:bg-[#120E17] cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  const tag = pendingDeleteTag;
                  setPendingDeleteTag(null);
                  if (tag) {
                    onRemoveCategory(tag);
                    if (currentCategory === tag) {
                      onSelectCategory('All');
                    }
                  }
                }}
                className="px-3.5 py-1.5 rounded-xl text-xs font-semibold bg-rose-600 text-white hover:bg-rose-700 cursor-pointer"
              >
                Delete Tag
              </button>
            </div>
          </div>
        </div>
      )}

      {orientation === 'vertical' ? (
        <div className="flex flex-col gap-1.5 w-full select-none" data-testid="category-filter-rail">
          <div className="px-1.5 pt-0.5 pb-1 flex items-center justify-between text-[10px] font-bold tracking-wider uppercase text-[#797487] dark:text-[#A39BAC]">
            <div className="flex items-center gap-1.5">
              <span>Tags</span>
              <span className="text-[10px] opacity-75">{customCategories.length + 1}</span>
            </div>
            {onCollapseRail && (
              <button
                type="button"
                data-testid="tags-rail-collapse-btn"
                aria-label="Hide tags"
                aria-expanded="true"
                onClick={onCollapseRail}
                className="w-6 h-6 rounded-lg bg-white/95 dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742] text-[#797487] dark:text-[#A39BAC] hover:text-[#5925DC] dark:hover:text-[#C296FD] flex items-center justify-center cursor-pointer transition-colors"
                title="Hide tags"
              >
                <ChevronLeft className="w-3.5 h-3.5" />
              </button>
            )}
          </div>

          {/* 1. "All" Button (full-width stacked) */}
          <button
            type="button"
            onClick={() => {
              onSelectReminderFilter?.('all');
              onSelectCategory('All');
            }}
            aria-pressed={isAllActive}
            data-testid="category-rail-item-All"
            className={`w-full px-3 py-2 rounded-xl text-xs font-semibold tracking-wide transition-all flex items-center justify-between gap-1.5 cursor-pointer ${
              isAllActive
                ? 'bg-[#5925DC] dark:bg-[#9D5AF5] text-white shadow-xs'
                : 'bg-white/95 dark:bg-[#1B1524] text-[#484455] dark:text-[#A39BAC] border border-[#EADBFC] dark:border-[#322742] hover:border-[#D6BBFB] hover:text-[#5925DC] dark:hover:text-[#C296FD]'
            }`}
          >
            <span className="font-semibold">All</span>
            <span
              className={`px-1.5 py-0.2 rounded-full text-[10px] font-bold tabular-nums ${
                isAllActive
                  ? 'bg-white/25 text-white'
                  : 'bg-[#F4EBFF] dark:bg-[#2B1E3E] text-[#5925DC] dark:text-[#C296FD]'
              }`}
            >
              {counts.All ?? 0}
            </span>
          </button>

          {showOverdueChip && (
            <button
              type="button"
              data-testid="category-rail-item-overdue"
              aria-pressed={reminderFilter === 'overdue'}
              onClick={() => {
                const next = reminderFilter === 'overdue' ? 'all' : 'overdue';
                onSelectReminderFilter?.(next);
                if (next !== 'all') onSelectCategory('All');
              }}
              className={`w-full px-3 py-2 rounded-xl text-xs font-semibold tracking-wide transition-all flex items-center justify-between gap-1.5 cursor-pointer ${
                reminderFilter === 'overdue'
                  ? 'bg-rose-600 text-white shadow-xs'
                  : 'bg-rose-50/90 dark:bg-rose-950/35 text-rose-700 dark:text-rose-300 border border-rose-200 dark:border-rose-900/60 hover:border-rose-400'
              }`}
            >
              <span className="flex items-center gap-1.5 truncate">
                <BellRing className="w-3.5 h-3.5 shrink-0" />
                <span>Overdue</span>
              </span>
              <span
                className={`px-1.5 py-0.2 rounded-full text-[10px] font-bold tabular-nums ${
                  reminderFilter === 'overdue'
                    ? 'bg-white/25 text-white'
                    : 'bg-rose-100 dark:bg-rose-900/60 text-rose-700 dark:text-rose-300'
                }`}
              >
                {reminderCounts?.overdue ?? 0}
              </span>
            </button>
          )}

          {showRemindersChip && (
            <button
              type="button"
              data-testid="category-rail-item-reminders"
              aria-pressed={reminderFilter === 'reminders'}
              onClick={() => {
                const next = reminderFilter === 'reminders' ? 'all' : 'reminders';
                onSelectReminderFilter?.(next);
                if (next !== 'all') onSelectCategory('All');
              }}
              className={`w-full px-3 py-2 rounded-xl text-xs font-semibold tracking-wide transition-all flex items-center justify-between gap-1.5 cursor-pointer ${
                reminderFilter === 'reminders'
                  ? 'bg-[#5925DC] dark:bg-[#9D5AF5] text-white shadow-xs'
                  : 'bg-white/95 dark:bg-[#1B1524] text-[#5925DC] dark:text-[#C296FD] border border-[#EADBFC] dark:border-[#322742] hover:border-[#D6BBFB]'
              }`}
            >
              <span className="flex items-center gap-1.5 truncate">
                <Bell className="w-3.5 h-3.5 shrink-0" />
                <span>Reminders</span>
              </span>
              <span
                className={`px-1.5 py-0.2 rounded-full text-[10px] font-bold tabular-nums ${
                  reminderFilter === 'reminders'
                    ? 'bg-white/25 text-white'
                    : 'bg-[#F4EBFF] dark:bg-[#2B1E3E] text-[#5925DC] dark:text-[#C296FD]'
                }`}
              >
                {reminderCounts?.reminders ?? 0}
              </span>
            </button>
          )}

          {/* 2. "+ Create Tag" Button / Form */}
          {allowCreateTag && (isAdding ? (
            <form onSubmit={handleAddSubmit} className="flex flex-col gap-1.5 p-2 rounded-xl bg-white/95 dark:bg-[#1B1524] border border-[#5925DC] dark:border-[#9D5AF5]">
              <input
                type="text"
                autoFocus
                placeholder="Tag name..."
                value={newTagName}
                onChange={(e) => setNewTagName(e.target.value)}
                className="w-full px-2.5 py-1 text-xs rounded-lg bg-[#FAF8FB] dark:bg-[#120E17] border border-[#EADBFC] dark:border-[#322742] text-[#1E1A24] dark:text-[#F7EEFC] focus:outline-none"
              />
              <div className="flex items-center justify-end gap-1">
                <button
                  type="button"
                  onClick={() => setIsAdding(false)}
                  className="px-2 py-1 text-[11px] rounded-lg text-[#797487] hover:text-[#1E1A24] dark:hover:text-[#F7EEFC] cursor-pointer"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="px-2.5 py-1 rounded-lg bg-[#5925DC] dark:bg-[#9D5AF5] text-white text-[11px] font-semibold cursor-pointer"
                >
                  Create
                </button>
              </div>
            </form>
          ) : (
            <button
              type="button"
              onClick={() => setIsAdding(true)}
              data-testid="category-rail-create-tag-btn"
              className="w-full px-3 py-2 rounded-xl text-xs font-semibold text-[#5925DC] dark:text-[#C296FD] bg-[#F4EBFF] dark:bg-[#2B1E3E] border border-[#D6BBFB] dark:border-[#7D49D4] hover:bg-[#ebd8ff] transition-all flex items-center justify-start gap-1.5 cursor-pointer"
              title="Create a new tag"
            >
              <Plus className="w-3.5 h-3.5 shrink-0" />
              <span>Create Tag</span>
            </button>
          ))}

          {/* 3. User-Created Tags */}
          <div className="flex flex-col gap-1.5 w-full">
            {customCategories.map((tag) => {
              const isActive = currentCategory === tag;
              const count = counts[tag] ?? 0;

              return (
                <button
                  key={tag}
                  type="button"
                  data-testid={`category-rail-item-${tag}`}
                  onClick={() => onSelectCategory(isActive ? 'All' : tag)}
                  onContextMenu={(e) => {
                    if (!allowDeleteTag) return;
                    e.preventDefault();
                    setPendingDeleteTag(tag);
                  }}
                  onTouchStart={() => startLongPress(tag)}
                  onTouchEnd={clearLongPress}
                  onTouchMove={clearLongPress}
                  onMouseDown={() => startLongPress(tag)}
                  onMouseUp={clearLongPress}
                  onMouseLeave={clearLongPress}
                  aria-pressed={isActive}
                  title={allowDeleteTag ? 'Tap to filter, long-press to delete tag' : 'Tap to filter archived notes'}
                  className={`w-full px-3 py-2 rounded-xl text-xs font-semibold tracking-wide transition-all flex items-center justify-between gap-1.5 cursor-pointer ${
                    isActive
                      ? 'bg-[#5925DC] dark:bg-[#9D5AF5] text-white shadow-xs'
                      : 'bg-white/95 dark:bg-[#1B1524] text-[#484455] dark:text-[#A39BAC] border border-[#EADBFC] dark:border-[#322742] hover:border-[#D6BBFB] hover:text-[#5925DC] dark:hover:text-[#C296FD]'
                  }`}
                >
                  <span className="truncate max-w-[90px] sm:max-w-[110px]">#{tag}</span>
                  <span
                    className={`px-1.5 py-0.2 rounded-full text-[10px] font-bold shrink-0 ${
                      isActive
                        ? 'bg-white/25 text-white'
                        : 'bg-[#F4EBFF] dark:bg-[#2B1E3E] text-[#5925DC] dark:text-[#C296FD]'
                    }`}
                  >
                    {count}
                  </span>
                </button>
              );
            })}
          </div>
        </div>
      ) : (
        <div className="flex items-center gap-2 min-w-max">
          {/* 1. "All" Button anchored on the left */}
          <button
            type="button"
            onClick={() => {
              onSelectReminderFilter?.('all');
              onSelectCategory('All');
            }}
            aria-pressed={isAllActive}
            data-testid="category-filter-item-All"
            className={`px-3.5 py-1.5 rounded-full text-xs font-semibold tracking-wide transition-all flex items-center gap-1.5 cursor-pointer whitespace-nowrap shrink-0 ${
              isAllActive
                ? 'bg-[#5925DC] dark:bg-[#9D5AF5] text-white shadow-[0_4px_14px_rgba(89,37,220,0.28)]'
                : 'bg-white/95 dark:bg-[#1B1524] text-[#484455] dark:text-[#A39BAC] border border-[#EADBFC] dark:border-[#322742] hover:border-[#D6BBFB] hover:text-[#5925DC] dark:hover:text-[#C296FD]'
            }`}
          >
            <span>All</span>
            <span
              className={`px-1.5 py-0.2 rounded-full text-[10px] font-bold tabular-nums ${
                isAllActive
                  ? 'bg-white/25 text-white'
                  : 'bg-[#F4EBFF] dark:bg-[#2B1E3E] text-[#5925DC] dark:text-[#C296FD]'
              }`}
            >
              {counts.All ?? 0}
            </span>
          </button>

          {showOverdueChip && (
            <button
              type="button"
              data-testid="category-filter-item-overdue"
              aria-pressed={reminderFilter === 'overdue'}
              onClick={() => {
                const next = reminderFilter === 'overdue' ? 'all' : 'overdue';
                onSelectReminderFilter?.(next);
                if (next !== 'all') onSelectCategory('All');
              }}
              className={`px-3 py-1.5 rounded-full text-xs font-semibold tracking-wide transition-all flex items-center gap-1.5 cursor-pointer whitespace-nowrap shrink-0 ${
                reminderFilter === 'overdue'
                  ? 'bg-rose-600 text-white shadow-[0_4px_14px_rgba(225,29,72,0.26)]'
                  : 'bg-rose-50/90 dark:bg-rose-950/35 text-rose-700 dark:text-rose-300 border border-rose-200 dark:border-rose-900/60 hover:border-rose-400'
              }`}
            >
              <BellRing className="w-3.5 h-3.5 shrink-0" />
              <span>Overdue</span>
              <span
                className={`px-1.5 py-0.2 rounded-full text-[10px] font-bold tabular-nums ${
                  reminderFilter === 'overdue'
                    ? 'bg-white/25 text-white'
                    : 'bg-rose-100 dark:bg-rose-900/60 text-rose-700 dark:text-rose-300'
                }`}
              >
                {reminderCounts?.overdue ?? 0}
              </span>
            </button>
          )}

          {showRemindersChip && (
            <button
              type="button"
              data-testid="category-filter-item-reminders"
              aria-pressed={reminderFilter === 'reminders'}
              onClick={() => {
                const next = reminderFilter === 'reminders' ? 'all' : 'reminders';
                onSelectReminderFilter?.(next);
                if (next !== 'all') onSelectCategory('All');
              }}
              className={`px-3 py-1.5 rounded-full text-xs font-semibold tracking-wide transition-all flex items-center gap-1.5 cursor-pointer whitespace-nowrap shrink-0 ${
                reminderFilter === 'reminders'
                  ? 'bg-[#5925DC] dark:bg-[#9D5AF5] text-white shadow-[0_4px_14px_rgba(89,37,220,0.28)]'
                  : 'bg-white/95 dark:bg-[#1B1524] text-[#5925DC] dark:text-[#C296FD] border border-[#EADBFC] dark:border-[#322742] hover:border-[#D6BBFB]'
              }`}
            >
              <Bell className="w-3.5 h-3.5 shrink-0" />
              <span>Reminders</span>
              <span
                className={`px-1.5 py-0.2 rounded-full text-[10px] font-bold tabular-nums ${
                  reminderFilter === 'reminders'
                    ? 'bg-white/25 text-white'
                    : 'bg-[#F4EBFF] dark:bg-[#2B1E3E] text-[#5925DC] dark:text-[#C296FD]'
                }`}
              >
                {reminderCounts?.reminders ?? 0}
              </span>
            </button>
          )}

          {/* 2. "+ Create Tag" Button anchored right next to "All" */}
          {allowCreateTag && (isAdding ? (
            <form onSubmit={handleAddSubmit} className="flex items-center gap-1">
              <input
                type="text"
                autoFocus
                placeholder="Tag name..."
                value={newTagName}
                onChange={(e) => setNewTagName(e.target.value)}
                className="px-2.5 py-1 text-xs rounded-full bg-white dark:bg-[#1B1524] border border-[#5925DC] dark:border-[#9D5AF5] text-[#1E1A24] dark:text-[#F7EEFC] focus:outline-none w-28"
              />
              <button
                type="submit"
                className="px-2.5 py-1 rounded-full bg-[#5925DC] dark:bg-[#9D5AF5] text-white text-[10px] font-semibold cursor-pointer"
              >
                Create
              </button>
              <button
                type="button"
                onClick={() => setIsAdding(false)}
                className="p-1 text-[#797487] hover:text-[#1E1A24] dark:hover:text-[#F7EEFC] cursor-pointer"
              >
                <X className="w-3.5 h-3.5" />
              </button>
            </form>
          ) : (
            <button
              type="button"
              onClick={() => setIsAdding(true)}
              data-testid="category-filter-create-tag-btn"
              className="px-3 py-1.5 rounded-full text-xs font-semibold text-[#5925DC] dark:text-[#C296FD] bg-[#F4EBFF] dark:bg-[#2B1E3E] border border-[#D6BBFB] dark:border-[#7D49D4] hover:bg-[#ebd8ff] transition-all flex items-center gap-1 cursor-pointer"
              title="Create a new tag"
            >
              <Plus className="w-3.5 h-3.5" />
              <span>Create Tag</span>
            </button>
          ))}

          {/* 3. User-Created Tags appear to the right of All and Create Tag */}
          {customCategories.map((tag) => {
            const isActive = currentCategory === tag;
            const count = counts[tag] ?? 0;

            return (
              <div key={tag} className="relative flex items-center select-none">
                <button
                  type="button"
                  data-testid={`category-filter-item-${tag}`}
                  onClick={() => onSelectCategory(isActive ? 'All' : tag)}
                  onContextMenu={(e) => {
                    if (!allowDeleteTag) return;
                    e.preventDefault();
                    setPendingDeleteTag(tag);
                  }}
                  onTouchStart={() => startLongPress(tag)}
                  onTouchEnd={clearLongPress}
                  onTouchMove={clearLongPress}
                  onMouseDown={() => startLongPress(tag)}
                  onMouseUp={clearLongPress}
                  onMouseLeave={clearLongPress}
                  aria-pressed={isActive}
                  title={allowDeleteTag ? 'Tap to filter, long-press to delete tag' : 'Tap to filter archived notes'}
                  className={`px-3.5 py-1.5 rounded-full text-xs font-semibold tracking-wide transition-all flex items-center gap-1.5 cursor-pointer ${
                    isActive
                      ? 'bg-[#5925DC] dark:bg-[#9D5AF5] text-white shadow-[0_4px_14px_rgba(89,37,220,0.28)]'
                      : 'bg-white/95 dark:bg-[#1B1524] text-[#484455] dark:text-[#A39BAC] border border-[#EADBFC] dark:border-[#322742] hover:border-[#D6BBFB] hover:text-[#5925DC] dark:hover:text-[#C296FD]'
                  }`}
                >
                  <span>#{tag}</span>
                  <span
                    className={`px-1.5 py-0.2 rounded-full text-[10px] font-bold ${
                      isActive
                        ? 'bg-white/25 text-white'
                        : 'bg-[#F4EBFF] dark:bg-[#2B1E3E] text-[#5925DC] dark:text-[#C296FD]'
                    }`}
                  >
                    {count}
                  </span>
                </button>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};
