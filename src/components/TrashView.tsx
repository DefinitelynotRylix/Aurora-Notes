import React, { useState, useMemo } from 'react';
import { createPortal } from 'react-dom';
import { motion, AnimatePresence } from 'motion/react';
import { Note } from '../types';
import { Trash2, RotateCcw, Check, Search, X } from 'lucide-react';
import { extractBoundedCardPreview } from '../utils/editorRules';
import { ViewModeRollableButton } from './ViewModeRollableButton';

interface TrashViewProps {
  trashedNotes: Note[];
  searchQuery?: string;
  onSearchChange?: (query: string) => void;
  isGridView?: boolean;
  onSelectGridView?: (isGrid: boolean) => void;
  isActiveTab?: boolean;
  onSelectNote?: (note: Note) => void;
  onRestoreNote: (id: string) => void;
  onPermanentDelete: (id: string) => void;
  onEmptyTrash: () => void;
  compactLandscape?: boolean;
}

const getPlainTextPreview = (htmlOrText: string) =>
  extractBoundedCardPreview(htmlOrText, 220, 3);

const formatDeletedTimestamp = (timestamp: number) =>
  new Intl.DateTimeFormat('en-US', {
    month: 'short',
    day: 'numeric',
  }).format(timestamp);

export const TrashView: React.FC<TrashViewProps> = ({
  trashedNotes,
  searchQuery: externalSearchQuery,
  onSearchChange: externalOnSearchChange,
  isGridView = true,
  onSelectGridView,
  isActiveTab = true,
  onSelectNote,
  onRestoreNote,
  onPermanentDelete,
  onEmptyTrash,
  compactLandscape = false,
}) => {
  const [effectiveGridView, setEffectiveGridView] = useState(isGridView);
  React.useEffect(() => {
    if (isActiveTab) {
      if (effectiveGridView !== isGridView) {
        setEffectiveGridView(isGridView);
      }
      return;
    }
    if (effectiveGridView !== isGridView) {
      const t = window.setTimeout(() => setEffectiveGridView(isGridView), 320);
      return () => window.clearTimeout(t);
    }
  }, [isGridView, isActiveTab, effectiveGridView]);

  const [internalSearchQuery, setInternalSearchQuery] = useState('');
  const [confirmEmptyOpen, setConfirmEmptyOpen] = useState(false);
  const [itemToDeleteConfirm, setItemToDeleteConfirm] = useState<Note | null>(null);

  const query = externalSearchQuery !== undefined ? externalSearchQuery : internalSearchQuery;
  const setQuery = (q: string) => {
    if (externalOnSearchChange) {
      externalOnSearchChange(q);
    } else {
      setInternalSearchQuery(q);
    }
  };

  const filteredNotes = useMemo(() => {
    if (!query.trim()) return trashedNotes;
    const q = query.toLowerCase().trim();
    return trashedNotes.filter((note) => {
      const matchTitle = (note.title || '').toLowerCase().includes(q);
      const matchContent = (note.content || '').toLowerCase().includes(q);
      const matchCategory = (note.category || '').toLowerCase().includes(q);
      const matchTags = note.tags?.some((t) => t.toLowerCase().includes(q));
      const matchChecklist = note.checklist?.some((c) => c.text.toLowerCase().includes(q));
      return matchTitle || matchContent || matchCategory || matchTags || matchChecklist;
    });
  }, [trashedNotes, query]);

  const itemCountLabel =
    query.trim() && trashedNotes.length > 0
      ? `${filteredNotes.length} of ${trashedNotes.length}`
      : trashedNotes.length === 0
        ? 'Empty'
        : trashedNotes.length === 1
          ? '1 item'
          : `${trashedNotes.length} items`;

  return (
    <div className={compactLandscape ? 'space-y-2.5 pb-16' : 'space-y-3.5 pb-28'}>
      {/* Trash title header on top, matching Archive & Settings */}
      <div className="flex items-center justify-between gap-3 px-0.5">
        <div className="flex items-baseline gap-2 min-w-0">
          <h2
            className={`font-bold tracking-tight text-[#1E1A24] dark:text-[#F5F1FA] whitespace-nowrap ${
              compactLandscape ? 'text-[17px]' : 'text-[22px]'
            }`}
          >
            Trash
          </h2>
          <span className="text-xs font-medium text-[#797487] dark:text-[#9D95AB] tabular-nums whitespace-nowrap">
            {itemCountLabel}
          </span>
        </div>

        <div className="flex items-center gap-2 shrink-0">
          {trashedNotes.length > 0 && (
            <button
              type="button"
              data-testid="trash-empty-btn"
              onClick={(e) => {
                e.stopPropagation();
                setConfirmEmptyOpen(true);
              }}
              className="inline-flex items-center justify-center gap-1.5 h-8 px-3 rounded-xl bg-rose-500/[0.10] hover:bg-rose-500/[0.16] dark:bg-rose-400/[0.12] dark:hover:bg-rose-400/[0.18] text-rose-600 dark:text-rose-400 font-semibold text-xs transition-colors cursor-pointer active:scale-[0.97] whitespace-nowrap shrink-0"
            >
              <Trash2 className="w-3.5 h-3.5 shrink-0" />
              <span>Empty Trash</span>
            </button>
          )}
        </div>
      </div>

      {/* Search bar & View switcher beneath the Trash header */}
      <div className="flex items-center gap-1.5 w-full">
        <div className="relative flex-1 min-w-0">
          <Search className="w-3.5 h-3.5 text-[#797487] dark:text-[#A39BAC] absolute left-2.5 top-1/2 -translate-y-1/2 pointer-events-none z-10" />
          <input
            type="text"
            aria-label="Search trash"
            placeholder={
              trashedNotes.length === 0
                ? 'Search trash...'
                : `Search ${trashedNotes.length} trashed ${trashedNotes.length === 1 ? 'note' : 'notes'}...`
            }
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            className={`aurora-glass-neutral aurora-glass-borderless w-full pl-8 pr-7 rounded-[10px] border-0 text-[#1E1A24] dark:text-[#F7EEFC] placeholder-[#797487]/80 dark:placeholder-[#A39BAC]/70 focus:outline-none focus:ring-0 focus:border-0 transition-colors ${
              compactLandscape ? 'h-7 text-[11.5px]' : 'h-8 text-xs'
            }`}
          />
          {query && (
            <button
              type="button"
              onClick={() => setQuery('')}
              aria-label="Clear search query"
              className="absolute right-2 top-1/2 -translate-y-1/2 z-10 p-0.5 text-[#797487] hover:text-[#1E1A24] dark:hover:text-[#F7EEFC] cursor-pointer"
            >
              <X className="w-3.5 h-3.5" />
            </button>
          )}
        </div>

        {onSelectGridView && (
          <ViewModeRollableButton
            isGridView={isGridView}
            onSelectGridView={onSelectGridView}
            compact={compactLandscape}
          />
        )}
      </div>

      {/* Confirmation Modal: Empty Trash */}
      {typeof document !== 'undefined' &&
        createPortal(
          <AnimatePresence>
            {confirmEmptyOpen && (
              <motion.div
                key="confirm-empty-trash-backdrop"
                initial={{ opacity: 0 }}
                animate={{ opacity: 1 }}
                exit={{ opacity: 0 }}
                transition={{ duration: 0.14 }}
                className="fixed inset-0 z-[70] flex items-center justify-center p-4 bg-[#14101A]/45 dark:bg-black/65 backdrop-blur-sm"
                onClick={(e) => {
                  if (e.target === e.currentTarget) {
                    e.stopPropagation();
                    setConfirmEmptyOpen(false);
                  }
                }}
              >
                <motion.div
                  key="confirm-empty-trash-card"
                  initial={{ scale: 0.96, opacity: 0, y: 8 }}
                  animate={{ scale: 1, opacity: 1, y: 0 }}
                  exit={{ scale: 0.96, opacity: 0, y: 6 }}
                  transition={{ duration: 0.16, ease: [0.16, 1, 0.3, 1] }}
                  onClick={(e) => e.stopPropagation()}
                  className="w-full max-w-[330px] rounded-[20px] bg-white dark:bg-[#1C1921] border border-black/[0.08] dark:border-white/[0.09] shadow-xl overflow-hidden"
                >
                  <div className="px-5 pt-5 pb-4">
                    <h3 className="text-[16px] font-semibold text-[#1E1A24] dark:text-[#F5F1FA]">
                      Empty trash?
                    </h3>
                    <p className="mt-1.5 text-[13px] leading-relaxed text-[#6E687B] dark:text-[#A39BAC]">
                      {trashedNotes.length === 1
                        ? 'This permanently deletes 1 note from this device.'
                        : `This permanently deletes all ${trashedNotes.length} notes from this device.`}{' '}
                      This cannot be undone.
                    </p>
                  </div>
                  <div className="h-px bg-black/[0.07] dark:bg-white/[0.08]" />
                  <div className="px-4 py-3 flex items-center justify-end gap-2">
                    <button
                      type="button"
                      onClick={(e) => {
                        e.stopPropagation();
                        setConfirmEmptyOpen(false);
                      }}
                      className="h-9 px-3.5 rounded-xl text-[13px] font-medium text-[#5E586B] dark:text-[#B4ACC2] hover:bg-black/[0.04] dark:hover:bg-white/[0.06] transition-colors cursor-pointer"
                    >
                      Cancel
                    </button>
                    <button
                      type="button"
                      onClick={(e) => {
                        e.stopPropagation();
                        onEmptyTrash();
                        setConfirmEmptyOpen(false);
                      }}
                      className="h-9 px-4 rounded-xl bg-rose-600 hover:bg-rose-700 text-white text-[13px] font-semibold transition-colors cursor-pointer active:scale-[0.98]"
                    >
                      Empty Trash
                    </button>
                  </div>
                </motion.div>
              </motion.div>
            )}
          </AnimatePresence>,
          document.body
        )}

      {/* Confirmation Modal: Delete Single Note */}
      {typeof document !== 'undefined' &&
        createPortal(
          <AnimatePresence>
            {itemToDeleteConfirm && (
              <motion.div
                key="confirm-single-delete-backdrop"
                initial={{ opacity: 0 }}
                animate={{ opacity: 1 }}
                exit={{ opacity: 0 }}
                transition={{ duration: 0.14 }}
                className="fixed inset-0 z-[70] flex items-center justify-center p-4 bg-[#14101A]/45 dark:bg-black/65 backdrop-blur-sm"
                onClick={(e) => {
                  if (e.target === e.currentTarget) {
                    e.stopPropagation();
                    setItemToDeleteConfirm(null);
                  }
                }}
              >
                <motion.div
                  key="confirm-single-delete-card"
                  data-testid="trash-confirm-delete-modal"
                  initial={{ scale: 0.96, opacity: 0, y: 8 }}
                  animate={{ scale: 1, opacity: 1, y: 0 }}
                  exit={{ scale: 0.96, opacity: 0, y: 6 }}
                  transition={{ duration: 0.16, ease: [0.16, 1, 0.3, 1] }}
                  onClick={(e) => e.stopPropagation()}
                  className="w-full max-w-[330px] rounded-[20px] bg-white dark:bg-[#1C1921] border border-black/[0.08] dark:border-white/[0.09] shadow-xl overflow-hidden"
                >
                  <div className="px-5 pt-5 pb-4">
                    <h3 className="text-[16px] font-semibold text-[#1E1A24] dark:text-[#F5F1FA]">
                      Delete permanently?
                    </h3>
                    <p className="mt-1.5 text-[13px] leading-relaxed text-[#6E687B] dark:text-[#A39BAC] break-words">
                      &ldquo;{itemToDeleteConfirm.title || 'Untitled Note'}&rdquo; will be removed from this device and cannot be restored.
                    </p>
                  </div>
                  <div className="h-px bg-black/[0.07] dark:bg-white/[0.08]" />
                  <div className="px-4 py-3 flex items-center justify-end gap-2">
                    <button
                      type="button"
                      onClick={(e) => {
                        e.stopPropagation();
                        setItemToDeleteConfirm(null);
                      }}
                      className="h-9 px-3.5 rounded-xl text-[13px] font-medium text-[#5E586B] dark:text-[#B4ACC2] hover:bg-black/[0.04] dark:hover:bg-white/[0.06] transition-colors cursor-pointer"
                    >
                      Cancel
                    </button>
                    <button
                      type="button"
                      data-testid="trash-confirm-delete-yes-btn"
                      onClick={(e) => {
                        e.stopPropagation();
                        const id = itemToDeleteConfirm.id;
                        onPermanentDelete(id);
                        setItemToDeleteConfirm(null);
                      }}
                      className="h-9 px-4 rounded-xl bg-rose-600 hover:bg-rose-700 text-white text-[13px] font-semibold transition-colors cursor-pointer active:scale-[0.98]"
                    >
                      Delete
                    </button>
                  </div>
                </motion.div>
              </motion.div>
            )}
          </AnimatePresence>,
          document.body
        )}

      {/* Trashed Items List / Empty State */}
      {filteredNotes.length === 0 ? (
        <div
          className={`text-center flex flex-col items-center justify-center ${
            compactLandscape ? 'py-10' : 'py-20'
          }`}
        >
          <div className="w-12 h-12 rounded-2xl bg-black/[0.04] dark:bg-white/[0.05] text-[#797487] dark:text-[#9D95AB] flex items-center justify-center mb-3.5">
            <Trash2 className="w-5 h-5 stroke-[1.7]" />
          </div>
          <h3 className="text-[15px] font-semibold text-[#1E1A24] dark:text-[#F5F1FA] mb-1">
            {trashedNotes.length === 0 ? 'Trash is empty' : 'No matching notes'}
          </h3>
          <p className="text-xs text-[#797487] dark:text-[#9D95AB] max-w-[260px] leading-relaxed">
            {trashedNotes.length === 0
              ? 'Deleted notes appear here so you can restore them or remove them for good.'
              : 'Try a different search term or clear the filter.'}
          </p>
          {trashedNotes.length > 0 && query.trim() && (
            <button
              type="button"
              onClick={() => setQuery('')}
              className="mt-4 h-8 px-3.5 rounded-xl bg-black/[0.05] dark:bg-white/[0.07] hover:bg-black/[0.08] dark:hover:bg-white/[0.11] text-xs font-medium text-[#1E1A24] dark:text-[#F5F1FA] transition-colors cursor-pointer"
            >
              Clear search
            </button>
          )}
        </div>
      ) : (
        <div
          className={`w-full grid items-stretch ${
            effectiveGridView
              ? 'grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-2.5 sm:gap-3.5'
              : 'grid-cols-1 max-w-2xl mx-auto gap-2.5'
          }`}
        >
          {filteredNotes.map((note) => {
            const deletedDate = formatDeletedTimestamp(note.deletedAt || note.updatedAt);
            const previewText = note.content ? getPlainTextPreview(note.content) : '';
            const hasChecklist = Boolean(note.checklist && note.checklist.length > 0);
            const metaTags = note.tags && note.tags.length > 0 ? note.tags.slice(0, 2) : [];

            return (
              <div
                key={note.id}
                data-testid={`trash-note-card-${note.id}`}
                role="button"
                tabIndex={0}
                onClick={() => onSelectNote?.(note)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' || e.key === ' ') {
                    e.preventDefault();
                    onSelectNote?.(note);
                  }
                }}
                className="w-full min-w-0 overflow-hidden rounded-2xl p-3.5 sm:p-4 flex flex-col justify-between bg-white dark:bg-[#1C1921] border border-black/[0.07] dark:border-white/[0.08] hover:border-black/[0.14] dark:hover:border-white/[0.16] transition-colors cursor-pointer text-left"
              >
                <div className="min-w-0">
                  {/* Title: full card width, no competing "In Trash" pill */}
                  <h4
                    className={`font-semibold text-[#1E1A24] dark:text-[#F5F1FA] leading-snug break-words ${
                      effectiveGridView
                        ? 'text-[13.5px] sm:text-[14.5px] line-clamp-2'
                        : 'text-[15px] line-clamp-1'
                    }`}
                  >
                    {note.title || 'Untitled Note'}
                  </h4>

                  {/* Quiet unboxed metadata line */}
                  <div className="mt-1 flex items-center gap-1.5 text-[11px] text-[#797487] dark:text-[#9D95AB] min-w-0 truncate tabular-nums">
                    <span className="shrink-0">Deleted {deletedDate}</span>
                    {metaTags.length > 0 && (
                      <span className={effectiveGridView ? 'hidden sm:inline truncate' : 'inline truncate'}>
                        <span aria-hidden="true" className="opacity-60 mr-1.5">
                          ·
                        </span>
                        {metaTags.map((t) => `#${t}`).join(' ')}
                      </span>
                    )}
                  </div>

                  {/* Body preview */}
                  {previewText && (
                    <p
                      className={`mt-2.5 text-[12px] text-[#565163] dark:text-[#ABA3BA] leading-relaxed break-words ${
                        effectiveGridView ? 'line-clamp-3' : 'line-clamp-2'
                      }`}
                    >
                      {previewText}
                    </p>
                  )}

                  {/* Checklist preview */}
                  {hasChecklist && (
                    <div className="mt-2.5 space-y-1">
                      {note.checklist!.slice(0, 2).map((item) => (
                        <div
                          key={item.id}
                          className="flex items-center gap-1.5 text-[11.5px] text-[#6E687B] dark:text-[#A39BAC] min-w-0"
                        >
                          <span
                            className={`w-3.5 h-3.5 rounded-[4px] border shrink-0 flex items-center justify-center ${
                              item.completed
                                ? 'bg-[#5925DC]/15 border-[#5925DC]/40 text-[#5925DC] dark:bg-[#B48BFF]/20 dark:border-[#B48BFF]/40 dark:text-[#D2B6FF]'
                                : 'border-black/[0.18] dark:border-white/[0.2]'
                            }`}
                          >
                            {item.completed && <Check className="w-2.5 h-2.5 stroke-[2.6]" />}
                          </span>
                          <span
                            className={`truncate ${
                              item.completed ? 'line-through opacity-65' : ''
                            }`}
                          >
                            {item.text}
                          </span>
                        </div>
                      ))}
                      {note.checklist!.length > 2 && (
                        <p className="text-[11px] text-[#797487] dark:text-[#9D95AB]">
                          +{note.checklist!.length - 2} more
                        </p>
                      )}
                    </div>
                  )}
                </div>

                {/* Balanced action row: fits cleanly inside narrow 2-column mobile cards */}
                <div className="mt-3.5 pt-2.5 border-t border-black/[0.06] dark:border-white/[0.07] flex items-center gap-1.5 min-w-0">
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      onRestoreNote(note.id);
                    }}
                    className={`${
                      effectiveGridView ? 'flex-1 min-w-0 justify-center' : 'px-3'
                    } h-8 inline-flex items-center gap-1.5 rounded-lg bg-[#5925DC]/[0.09] hover:bg-[#5925DC]/[0.15] dark:bg-[#B48BFF]/[0.14] dark:hover:bg-[#B48BFF]/[0.22] text-[#4C1FC0] dark:text-[#D8C2FF] font-semibold text-[11.5px] transition-colors cursor-pointer active:scale-[0.97] whitespace-nowrap`}
                    title="Restore note"
                  >
                    <RotateCcw className="w-3 h-3 shrink-0" />
                    <span className="truncate">Restore</span>
                  </button>

                  {effectiveGridView ? (
                    <button
                      type="button"
                      aria-label={`Delete ${note.title || 'Untitled Note'} permanently`}
                      onClick={(e) => {
                        e.stopPropagation();
                        setItemToDeleteConfirm(note);
                      }}
                      className="w-8 h-8 shrink-0 inline-flex items-center justify-center rounded-lg bg-rose-500/[0.09] hover:bg-rose-500/[0.16] dark:bg-rose-400/[0.11] dark:hover:bg-rose-400/[0.19] text-rose-600 dark:text-rose-400 transition-colors cursor-pointer active:scale-[0.97]"
                      title="Delete permanently"
                    >
                      <Trash2 className="w-3.5 h-3.5" />
                    </button>
                  ) : (
                    <button
                      type="button"
                      aria-label={`Delete ${note.title || 'Untitled Note'} permanently`}
                      onClick={(e) => {
                        e.stopPropagation();
                        setItemToDeleteConfirm(note);
                      }}
                      className="h-8 px-3 shrink-0 inline-flex items-center gap-1.5 rounded-lg bg-rose-500/[0.09] hover:bg-rose-500/[0.16] dark:bg-rose-400/[0.11] dark:hover:bg-rose-400/[0.19] text-rose-600 dark:text-rose-400 font-semibold text-[11.5px] transition-colors cursor-pointer active:scale-[0.97] whitespace-nowrap"
                      title="Delete permanently"
                    >
                      <Trash2 className="w-3 h-3 shrink-0" />
                      <span>Delete</span>
                    </button>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};
