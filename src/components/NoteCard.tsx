import React, { useState, useRef, useEffect } from 'react';
import { Note } from '../types';
import {
  Pin,
  MoreVertical,
  Trash2,
  Share2,
  CheckCircle2,
  Circle,
  Archive,
  ArchiveRestore,
  Clock,
  Edit3,
  Paintbrush,
  EyeOff,
  RotateCcw,
  Bell,
  BellRing,
  Repeat,
} from 'lucide-react';
import { parseTextWithLinks, openUrlInDefaultBrowser } from '../utils/linkUtils';
import { extractBoundedCardPreview, normalizeNoteCardColor } from '../utils/editorRules';
import { getNoteThemePalette, normalizeNoteTheme } from '../utils/noteThemes';
import { NoteThemeBackdrop } from './NoteThemeTemplatesUI';
import { splitTextBySearchQuery } from '../utils/searchHighlight';
import {
  formatReminderShortLabel,
  getReminderStatus,
  normalizeReminderAt,
  normalizeReminderRepeat,
} from '../utils/reminders';

interface NoteCardProps {
  note: Note;
  onSelect: (note: Note) => void;
  onTogglePin: (id: string, e: React.MouseEvent) => void;
  onArchive?: (id: string, e?: React.MouseEvent) => void;
  onUnarchive?: (id: string, e?: React.MouseEvent) => void;
  onHide?: (id: string, e?: React.MouseEvent) => void;
  onRestoreFromHidden?: (id: string, e?: React.MouseEvent) => void;
  onDelete: (id: string, e?: React.MouseEvent | React.TouchEvent | null) => void;
  onToggleCheckItem: (noteId: string, itemId: string, e: React.MouseEvent) => void;
  onShare?: (note: Note) => void;
  onEditDetails?: (note: Note) => void;
  onDeleteTag?: (tag: string) => void;
  isHiddenMode?: boolean;
  isSelectionMode?: boolean;
  isSelected?: boolean;
  onToggleSelection?: (noteId: string) => void;
  disableInternalLongPress?: boolean;
  isGridView: boolean;
  animateMovement: boolean;
  searchQuery?: string;
}

const AnimatedCardCheckbox: React.FC<{ checked: boolean }> = ({ checked }) => {
  const prevCheckedRef = useRef(checked);
  const [animState, setAnimState] = useState<'idle' | 'check' | 'uncheck'>('idle');
  const [animKey, setAnimKey] = useState(0);

  useEffect(() => {
    const prev = prevCheckedRef.current;
    prevCheckedRef.current = checked;
    if (prev === checked) return;
    setAnimState(checked ? 'check' : 'uncheck');
    setAnimKey((k) => k + 1);
    const timer = window.setTimeout(
      () => setAnimState('idle'),
      checked ? 460 : 250
    );
    return () => window.clearTimeout(timer);
  }, [checked]);

  return (
    <div className="relative w-3.5 h-3.5 shrink-0 flex items-center justify-center">
      {animState === 'check' && (
        <span
          key={`ring-${animKey}`}
          aria-hidden="true"
          className="absolute inset-[-2px] rounded-[7px] border-2 border-[var(--primary-purple)] pointer-events-none aurora-checkbox-ring-active"
        />
      )}
      <div
        key={`box-${animState}-${animKey}`}
        className={`w-3.5 h-3.5 rounded-[5px] border flex items-center justify-center transition-colors duration-200 ${
          checked
            ? 'bg-[var(--primary-purple)] border-transparent text-white shadow-xs'
            : 'border-[#CAC3D8] dark:border-[#4A3B60] bg-white dark:bg-[#1B1524]'
        } ${
          animState === 'check'
            ? 'aurora-checkbox-pop-active'
            : animState === 'uncheck'
              ? 'aurora-checkbox-unpop-active'
              : ''
        }`}
      >
        {checked && (
          <svg
            viewBox="0 0 16 16"
            className="w-2.5 h-2.5 overflow-visible"
            fill="none"
            aria-hidden="true"
          >
            <path
              key={`check-${animKey}`}
              d="M3.2 8.4L6.5 11.7L12.8 4.7"
              stroke="currentColor"
              strokeWidth="2.5"
              strokeLinecap="round"
              strokeLinejoin="round"
              className={animState === 'check' ? 'aurora-check-draw-active' : ''}
            />
          </svg>
        )}
      </div>
    </div>
  );
};

const NoteCardInner: React.FC<NoteCardProps> = ({
  note,
  onSelect,
  onTogglePin,
  onArchive,
  onUnarchive,
  onHide,
  onRestoreFromHidden,
  onDelete,
  onToggleCheckItem,
  onShare,
  onEditDetails,
  onDeleteTag,
  isHiddenMode = false,
  isSelectionMode = false,
  isSelected = false,
  onToggleSelection,
  disableInternalLongPress = false,
  animateMovement,
  searchQuery = '',
}) => {
  const renderHighlighted = (text: string) => {
    const trimmed = searchQuery.trim();
    if (!trimmed) return text;
    return splitTextBySearchQuery(text, trimmed).map((seg, idx) =>
      seg.isMatch ? (
        <mark key={idx} className="aurora-search-mark">
          {seg.text}
        </mark>
      ) : (
        <React.Fragment key={idx}>{seg.text}</React.Fragment>
      )
    );
  };
  const [showMenu, setShowMenu] = useState(false);
  const [showDeleteConfirm, setShowDeleteConfirm] = useState(false);
  const [pendingDeleteTag, setPendingDeleteTag] = useState<string | null>(null);
  const [isHolding, setIsHolding] = useState(false);
  const isArchived = Boolean(note.isArchived);
  const noteTheme = normalizeNoteTheme(note.noteTheme);
  const isThemeActive = noteTheme !== 'plain';
  const themePalette = isThemeActive ? getNoteThemePalette(noteTheme) : null;
  const cardColor = isThemeActive ? 'default' : normalizeNoteCardColor(note.cardColor);
  const [isDarkThemeActive, setIsDarkThemeActive] = useState<boolean>(() =>
    typeof document !== 'undefined' && document.documentElement.classList.contains('dark')
  );

  useEffect(() => {
    if (!isThemeActive || typeof document === 'undefined') return;
    const html = document.documentElement;
    const sync = () => setIsDarkThemeActive(html.classList.contains('dark'));
    sync();
    const observer = new MutationObserver(sync);
    observer.observe(html, { attributes: true, attributeFilter: ['class'] });
    return () => observer.disconnect();
  }, [isThemeActive]);

  const timerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const startPosRef = useRef<{ x: number; y: number } | null>(null);
  const isLongPressTriggeredRef = useRef(false);

  const cancelHold = () => {
    if (timerRef.current) {
      clearTimeout(timerRef.current);
      timerRef.current = null;
    }
    setIsHolding(false);
  };

  const startHold = (clientX: number, clientY: number) => {
    if (disableInternalLongPress) return;
    isLongPressTriggeredRef.current = false;
    startPosRef.current = { x: clientX, y: clientY };
    setIsHolding(true);

    if (timerRef.current) clearTimeout(timerRef.current);
    timerRef.current = setTimeout(() => {
      isLongPressTriggeredRef.current = true;
      setIsHolding(false);
      if (typeof navigator !== 'undefined' && 'vibrate' in navigator) {
        try {
          navigator.vibrate(50);
        } catch {
          // ignore
        }
      }
      if (onToggleSelection) {
        onToggleSelection(note.id);
      } else {
        setShowDeleteConfirm(true);
      }
    }, 420);
  };

  const handlePointerDown = (e: React.PointerEvent) => {
    if (disableInternalLongPress) return;
    if (e.button !== 0 && e.pointerType === 'mouse') return;
    startHold(e.clientX, e.clientY);
  };

  const handlePointerMove = (e: React.PointerEvent) => {
    if (!startPosRef.current) return;
    const dx = Math.abs(e.clientX - startPosRef.current.x);
    const dy = Math.abs(e.clientY - startPosRef.current.y);
    if (dx > 10 || dy > 10) {
      cancelHold();
    }
  };

  const handlePointerUp = () => {
    cancelHold();
  };

  const handlePointerCancel = () => {
    cancelHold();
  };

  const handleClick = (e: React.MouseEvent) => {
    if (isLongPressTriggeredRef.current) {
      e.preventDefault();
      e.stopPropagation();
      isLongPressTriggeredRef.current = false;
      return;
    }
    if (isSelectionMode && onToggleSelection) {
      onToggleSelection(note.id);
      return;
    }
    onSelect(note);
  };

  const handleContextMenu = (e: React.MouseEvent) => {
    e.preventDefault();
    cancelHold();
    if (onToggleSelection) {
      onToggleSelection(note.id);
    } else {
      setShowDeleteConfirm(true);
    }
  };

  const formattedDate = new Intl.DateTimeFormat('en-US', {
    month: 'short',
    day: 'numeric',
    hour: 'numeric',
    minute: '2-digit',
  }).format(note.updatedAt);

  const { plainTextPreview, previewImages } = React.useMemo(() => {
    const imgs: string[] = [];
    if (note.images && note.images.length > 0) {
      note.images.forEach((im) => {
        if (im.dataUrl) imgs.push(im.dataUrl);
      });
    }
    if (!note.content) return { plainTextPreview: '', previewImages: imgs };
    if (imgs.length === 0 && note.content.includes('<img')) {
      const imgRegex = /<img\b[^>]*\bsrc=["']([^"']+)["'][^>]*>/gi;
      let match: RegExpExecArray | null;
      while ((match = imgRegex.exec(note.content)) !== null && imgs.length < 4) {
        if (match[1]) imgs.push(match[1]);
      }
    }
    return {
      plainTextPreview: extractBoundedCardPreview(note.content, 240, 4),
      previewImages: imgs,
    };
  }, [note.content, note.images]);

  const inkPreviewPng = note.inkPages?.[0]?.previewPng || null;
  const isHandwritingNote =
    note.noteType === 'HANDWRITING' || note.noteType === 'MIXED' || Boolean(inkPreviewPng);
  const reminderAt = normalizeReminderAt(note.reminderAt);
  const reminderRepeat = normalizeReminderRepeat(note.reminderRepeat);
  const reminderStatus = getReminderStatus(reminderAt);
  const reminderLabel = reminderAt !== null ? formatReminderShortLabel(reminderAt) : '';

  const previewLinkSegments = React.useMemo(
    () => (plainTextPreview ? parseTextWithLinks(plainTextPreview) : []),
    [plainTextPreview]
  );

  return (
    <>
      <div
        onClick={handleClick}
        onPointerDown={handlePointerDown}
        onPointerMove={handlePointerMove}
        onPointerUp={handlePointerUp}
        onPointerCancel={handlePointerCancel}
        onContextMenu={handleContextMenu}
        role="button"
        tabIndex={0}
        onKeyDown={(e) => {
          if (e.key === 'Enter' || e.key === ' ') {
            e.preventDefault();
            if (isSelectionMode && onToggleSelection) {
              onToggleSelection(note.id);
            } else {
              onSelect(note);
            }
          } else if (!isHiddenMode && (e.key === 'Delete' || e.key === 'Backspace')) {
            e.preventDefault();
            setShowDeleteConfirm(true);
          }
        }}
        data-card-color={!isThemeActive && cardColor !== 'default' ? cardColor : undefined}
        data-note-theme={isThemeActive ? noteTheme : undefined}
        style={
          themePalette
            ? ({
                borderColor: isSelected
                  ? undefined
                  : isDarkThemeActive
                    ? themePalette.borderDark
                    : themePalette.borderLight,
                '--accent-text': isDarkThemeActive
                  ? themePalette.accentDark
                  : themePalette.accentLight,
                '--badge-bg': isDarkThemeActive
                  ? themePalette.badgeDark
                  : themePalette.badgeLight,
                '--card-border': isDarkThemeActive
                  ? themePalette.borderDark
                  : themePalette.borderLight,
              } as React.CSSProperties)
            : undefined
        }
        className={`w-full glass-card rounded-xl sm:rounded-2xl p-3 sm:p-3.5 cursor-pointer relative group flex flex-col justify-between select-none focus:outline-none focus:ring-2 focus:ring-[var(--primary-purple)]/30 active:scale-[0.98] ${
          isSelected
            ? isThemeActive || cardColor !== 'default'
              ? 'ring-2 ring-[var(--primary-purple)] shadow-md'
              : 'ring-2 ring-[var(--primary-purple)] bg-[var(--badge-bg)]/60 shadow-md'
            : ''
        } ${
          isHolding ? 'scale-[0.97] ring-2 ring-[var(--primary-purple)]/50 shadow-md transition-transform duration-150' : ''
        } ${
          animateMovement ? 'transition-transform duration-300 ease-out' : ''
        }`}
      >
        {isThemeActive && (
          <NoteThemeBackdrop
            theme={noteTheme}
            isDark={isDarkThemeActive}
            variant="card"
            className="rounded-xl sm:rounded-2xl"
          />
        )}
        <div className="relative z-10">
          {isHandwritingNote && (
            <div className="flex flex-wrap items-center gap-1 mb-1.5">
              <div
                data-testid="note-card-ink-badge"
                className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full bg-[var(--badge-bg)] text-[var(--accent-text)] text-[9.5px] font-bold tracking-wide border border-[var(--card-border)]"
              >
                <Paintbrush className="w-2.5 h-2.5" />
                <span>Ink</span>
              </div>
            </div>
          )}

          {/* Top Header: Selection Indicator, Title, Actions */}
          <div className="flex items-start justify-between gap-1.5 sm:gap-2 mb-1.5 sm:mb-2">
            <div className="flex items-center gap-1.5 min-w-0 flex-1">
              {isSelectionMode && (
                <span className="text-[var(--accent-text)] shrink-0">
                  {isSelected ? (
                    <CheckCircle2 className="w-4 h-4 fill-[var(--primary-purple)]/15" />
                  ) : (
                    <Circle className="w-4 h-4 opacity-50" />
                  )}
                </span>
              )}
              <h2 className="font-semibold text-xs sm:text-[15px] leading-snug text-[#1E1A24] dark:text-[#F7EEFC] line-clamp-2">
                {renderHighlighted(note.title || 'Untitled Note')}
              </h2>
            </div>

            {!isSelectionMode && (
              <div className="flex items-center gap-0.5 shrink-0" onClick={(e) => e.stopPropagation()}>
                {isArchived ? (
                  <>
                    {/* Restore (Unarchive) Button */}
                    {onUnarchive && (
                      <button
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          onUnarchive(note.id, e);
                        }}
                        aria-label={`Restore ${note.title || 'note'} from Archive`}
                        className="p-1 rounded-lg bg-[var(--badge-bg)] text-[var(--accent-text)] hover:opacity-90 transition-colors cursor-pointer"
                        title="Restore note"
                      >
                        <ArchiveRestore className="w-3.5 h-3.5" />
                      </button>
                    )}

                    {/* Delete Button */}
                    <button
                      type="button"
                      onClick={(e) => {
                        e.stopPropagation();
                        setShowDeleteConfirm(true);
                      }}
                      aria-label={`Delete ${note.title || 'note'}`}
                      className="p-1 rounded-lg bg-rose-50 dark:bg-rose-950/40 text-rose-600 dark:text-rose-400 hover:bg-rose-100 dark:hover:bg-rose-900/50 transition-colors cursor-pointer"
                      title="Delete note"
                    >
                      <Trash2 className="w-3.5 h-3.5" />
                    </button>
                  </>
                ) : (
                  <>
                    {/* Restore from Hidden Space Button */}
                    {isHiddenMode && onRestoreFromHidden && (
                      <button
                        type="button"
                        data-testid="note-card-restore-hidden-btn"
                        onClick={(e) => {
                          e.stopPropagation();
                          onRestoreFromHidden(note.id, e);
                        }}
                        aria-label={`Restore ${note.title || 'note'} from Hidden Space`}
                        className="p-1 rounded-lg bg-[var(--badge-bg)] text-[var(--accent-text)] hover:opacity-90 transition-colors cursor-pointer"
                        title="Restore to Notes"
                      >
                        <RotateCcw className="w-3.5 h-3.5" />
                      </button>
                    )}

                    {/* Pin Button */}
                    <button
                      type="button"
                      onClick={(e) => onTogglePin(note.id, e)}
                      aria-label={note.isPinned ? `Unpin ${note.title || 'note'}` : `Pin ${note.title || 'note'}`}
                      className={`p-1 rounded-lg transition-colors cursor-pointer ${
                        note.isPinned
                          ? 'text-[var(--accent-text)] bg-[var(--badge-bg)]'
                          : 'text-[#797487] dark:text-[#A39BAC] opacity-40 hover:opacity-100 hover:bg-[var(--badge-bg)] hover:text-[var(--accent-text)]'
                      }`}
                      title={note.isPinned ? 'Unpin' : 'Pin to top'}
                    >
                      <Pin className={`w-3.5 h-3.5 ${note.isPinned ? 'fill-current' : ''}`} />
                    </button>

                    {/* More Menu */}
                    <div className="relative">
                      <button
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          setShowMenu((prev) => !prev);
                        }}
                        aria-label={`Options for ${note.title || 'note'}`}
                        className="p-1 rounded-lg text-[#797487] dark:text-[#A39BAC] hover:text-[#1E1A24] dark:hover:text-[#F7EEFC] hover:bg-[#FAF8FB] dark:hover:bg-[#120E17] transition-colors cursor-pointer"
                      >
                        <MoreVertical className="w-3.5 h-3.5" />
                      </button>

                      {showMenu && (
                        <div
                          data-note-menu-open="true"
                          className="aurora-glass-overlay-tinted absolute right-0 top-7 z-20 w-44 rounded-xl p-1 flex flex-col text-xs font-medium text-[#1E1A24] dark:text-[#F7EEFC]"
                          onClick={(e) => e.stopPropagation()}
                        >
                          {onEditDetails && (
                            <button
                              type="button"
                              onClick={() => {
                                setShowMenu(false);
                                onEditDetails(note);
                              }}
                              className="w-full text-left px-2 py-1.5 rounded-lg hover:bg-[var(--badge-bg)] hover:text-[var(--accent-text)] flex items-center gap-1.5 cursor-pointer transition-colors"
                            >
                              <Edit3 className="w-3.5 h-3.5" />
                              <span>Edit Note Details</span>
                            </button>
                          )}
                          {onShare && (
                            <button
                              type="button"
                              onClick={() => {
                                setShowMenu(false);
                                onShare(note);
                              }}
                              className="w-full text-left px-2 py-1.5 rounded-lg hover:bg-[var(--badge-bg)] hover:text-[var(--accent-text)] flex items-center gap-1.5 cursor-pointer transition-colors"
                            >
                              <Share2 className="w-3.5 h-3.5" />
                              <span>Share note</span>
                            </button>
                          )}
                          {isHiddenMode && onRestoreFromHidden && (
                            <button
                              type="button"
                              onClick={(e) => {
                                setShowMenu(false);
                                onRestoreFromHidden(note.id, e);
                              }}
                              className="w-full text-left px-2 py-1.5 rounded-lg hover:bg-[var(--badge-bg)] hover:text-[var(--accent-text)] flex items-center gap-1.5 cursor-pointer transition-colors"
                            >
                              <RotateCcw className="w-3.5 h-3.5" />
                              <span>Restore to Notes</span>
                            </button>
                          )}
                          {!isHiddenMode && onArchive && (
                            <button
                              type="button"
                              onClick={(e) => {
                                setShowMenu(false);
                                onArchive(note.id, e);
                              }}
                              className="w-full text-left px-2 py-1.5 rounded-lg hover:bg-[var(--badge-bg)] hover:text-[var(--accent-text)] flex items-center gap-1.5 cursor-pointer transition-colors"
                            >
                              <Archive className="w-3.5 h-3.5" />
                              <span>Archive note</span>
                            </button>
                          )}
                          {!isHiddenMode && onHide && (
                            <button
                              type="button"
                              data-testid="note-card-hide-btn"
                              onClick={(e) => {
                                setShowMenu(false);
                                onHide(note.id, e);
                              }}
                              className="w-full text-left px-2 py-1.5 rounded-lg hover:bg-[var(--badge-bg)] hover:text-[var(--accent-text)] flex items-center gap-1.5 cursor-pointer transition-colors"
                            >
                              <EyeOff className="w-3.5 h-3.5" />
                              <span>Hide note</span>
                            </button>
                          )}
                          {onToggleSelection && (
                            <button
                              type="button"
                              onClick={() => {
                                setShowMenu(false);
                                onToggleSelection(note.id);
                              }}
                              className="w-full text-left px-2 py-1.5 rounded-lg hover:bg-[var(--badge-bg)] hover:text-[var(--accent-text)] flex items-center gap-1.5 cursor-pointer transition-colors"
                            >
                              <CheckCircle2 className="w-3.5 h-3.5" />
                              <span>Select multiple</span>
                            </button>
                          )}
                          <button
                            type="button"
                            onClick={(e) => {
                              setShowMenu(false);
                              onTogglePin(note.id, e);
                            }}
                            className="w-full text-left px-2 py-1.5 rounded-lg hover:bg-[var(--badge-bg)] hover:text-[var(--accent-text)] flex items-center gap-1.5 cursor-pointer transition-colors"
                          >
                            <Pin className="w-3.5 h-3.5" />
                            <span>{note.isPinned ? 'Unpin' : 'Pin to top'}</span>
                          </button>
                          {!isHiddenMode && (
                            <>
                              <div className="my-1 border-t border-[#EADBFC] dark:border-[#322742]" />
                              <button
                                type="button"
                                onClick={(e) => {
                                  setShowMenu(false);
                                  onDelete(note.id, e);
                                }}
                                className="w-full text-left px-2 py-1.5 rounded-lg hover:bg-rose-50 dark:hover:bg-rose-950/40 text-rose-600 dark:text-rose-400 flex items-center gap-1.5 cursor-pointer transition-colors"
                              >
                                <Trash2 className="w-3.5 h-3.5" />
                                <span>Delete note</span>
                              </button>
                            </>
                          )}
                        </div>
                      )}
                    </div>
                  </>
                )}
              </div>
            )}
          </div>

          {/* Note Body Preview with Clickable Purple Links */}
          {plainTextPreview && (
            <p className="text-[11px] sm:text-xs leading-[17px] text-[#484455] dark:text-[#A39BAC] line-clamp-2 sm:line-clamp-3 mb-2 font-normal whitespace-pre-wrap">
              {previewLinkSegments.map((seg, idx) =>
                seg.type === 'link' && seg.url ? (
                  <a
                    key={idx}
                    href={seg.url}
                    target="_blank"
                    rel="noopener noreferrer"
                    onClick={(e) => {
                      e.stopPropagation();
                      if (isSelectionMode && onToggleSelection) {
                        e.preventDefault();
                        onToggleSelection(note.id);
                      } else {
                        e.preventDefault();
                        openUrlInDefaultBrowser(seg.url!);
                      }
                    }}
                    className="text-[var(--accent-text)] underline decoration-[var(--accent-text)] font-semibold cursor-pointer hover:opacity-85 break-all"
                  >
                    {renderHighlighted(seg.text)}
                  </a>
                ) : (
                  <React.Fragment key={idx}>{renderHighlighted(seg.text)}</React.Fragment>
                )
              )}
            </p>
          )}

          {/* Handwritten Ink Preview Window */}
          {inkPreviewPng && (
            <div
              data-testid="note-card-ink-preview"
              onClick={(e) => {
                e.stopPropagation();
                handleClick(e);
              }}
              className="mb-2.5 rounded-lg overflow-hidden border border-[#EADBFC] dark:border-[#322742] bg-[#FCFBF8] relative max-h-28 flex items-center justify-center cursor-pointer"
            >
              <img
                src={inkPreviewPng}
                alt="Handwritten note preview"
                draggable={false}
                className="w-full max-h-28 object-cover select-none cursor-pointer"
              />
            </div>
          )}

          {/* Note Image Preview Window (Clicking directly on the preview image opens the Note Editor) */}
          {previewImages.length > 0 && (
            <div
              data-testid="note-card-image-preview"
              onClick={(e) => {
                e.stopPropagation();
                handleClick(e);
              }}
              className="mb-2.5 rounded-lg overflow-hidden border border-[#EADBFC] dark:border-[#322742] bg-[#FAF8FB] dark:bg-[#120E17] relative max-h-28 flex items-center justify-center cursor-pointer"
            >
              <img
                src={previewImages[0]}
                alt="Note attachment preview"
                draggable={false}
                className="w-full max-h-28 object-cover select-none cursor-pointer"
              />
              {previewImages.length > 1 && (
                <span className="absolute bottom-1.5 right-1.5 px-1.5 py-0.5 rounded-md bg-black/65 text-white text-[9px] font-semibold pointer-events-none">
                  +{previewImages.length - 1}
                </span>
              )}
            </div>
          )}

          {/* Inline Checklists Preview */}
          {note.checklist && note.checklist.length > 0 && (
            <div className="space-y-1 mb-2.5" onClick={(e) => !isArchived && e.stopPropagation()}>
              {note.checklist.slice(0, 2).map((item) => (
                <div
                  key={item.id}
                  onClick={(e) => {
                    if (isSelectionMode && onToggleSelection) {
                      e.stopPropagation();
                      onToggleSelection(note.id);
                    } else if (!isArchived) {
                      onToggleCheckItem(note.id, item.id, e);
                    }
                  }}
                  role="checkbox"
                  aria-checked={item.completed}
                  aria-disabled={isArchived}
                  tabIndex={isArchived ? -1 : 0}
                  onKeyDown={(e) => {
                    if (!isArchived && (e.key === 'Enter' || e.key === ' ')) {
                      e.preventDefault();
                      onToggleCheckItem(note.id, item.id, e as unknown as React.MouseEvent);
                    }
                  }}
                  className={`flex items-center gap-2 text-[11px] sm:text-xs text-[#1E1A24] dark:text-[#F7EEFC] p-0.5 rounded transition-colors group/item focus:outline-none ${
                    isArchived
                      ? 'cursor-default opacity-80'
                      : 'cursor-pointer hover:bg-[#FAF8FB] dark:hover:bg-[#120E17]'
                  }`}
                >
                  <AnimatedCardCheckbox checked={item.completed} />
                  <span
                    className={`truncate flex-1 transition-all duration-200 ${
                      item.completed
                        ? 'line-through text-[#797487] dark:text-[#7A7185] opacity-65'
                        : 'text-[#1E1A24] dark:text-[#F7EEFC]'
                    }`}
                  >
                    {parseTextWithLinks(item.text).map((seg, idx) =>
                      seg.type === 'link' && seg.url ? (
                        <a
                          key={idx}
                          href={seg.url}
                          target="_blank"
                          rel="noopener noreferrer"
                          onClick={(e) => {
                            e.stopPropagation();
                            e.preventDefault();
                            openUrlInDefaultBrowser(seg.url!);
                          }}
                          className="text-[var(--accent-text)] underline decoration-[var(--accent-text)] font-semibold cursor-pointer"
                        >
                          {renderHighlighted(seg.text)}
                        </a>
                      ) : (
                        <React.Fragment key={idx}>{renderHighlighted(seg.text)}</React.Fragment>
                      )
                    )}
                  </span>
                </div>
              ))}
              {note.checklist.length > 2 && (
                <span className="text-[10px] text-[#797487] dark:text-[#A39BAC] font-medium block pl-5">
                  +{note.checklist.length - 2} more
                </span>
              )}
            </div>
          )}

          {/* Tags with long press deletion (disabled when archived) */}
          {note.tags && note.tags.length > 0 && (
            <div className="flex flex-wrap gap-1 mb-2" onClick={(e) => !isArchived && e.stopPropagation()}>
              {note.tags.slice(0, 3).map((tag) => (
                <span
                  key={tag}
                  onContextMenu={(e) => {
                    if (isArchived) return;
                    e.preventDefault();
                    e.stopPropagation();
                    setPendingDeleteTag(tag);
                  }}
                  title={isArchived ? 'Archived note (read-only)' : 'Right-click / long press to delete tag'}
                  className={`text-[9.5px] sm:text-[10px] font-medium px-1.5 py-[1px] rounded-md bg-[#FAF8FB] dark:bg-[#120E17] text-[#484455] dark:text-[#A39BAC] border border-[#EADBFC] dark:border-[#322742] transition-colors ${
                    isArchived ? 'cursor-default' : 'cursor-pointer hover:border-rose-400/70'
                  }`}
                >
                  #{renderHighlighted(tag)}
                </span>
              ))}
            </div>
          )}

          {/* Reminder status row (clean unboxed metadata, never hue-only) */}
          {reminderAt !== null && reminderLabel && (
            <div
              data-testid="note-card-reminder-badge"
              data-reminder-status={reminderStatus}
              className={`flex items-center gap-1 mb-1.5 text-[10px] sm:text-[11px] font-semibold tabular-nums ${
                reminderStatus === 'overdue'
                  ? 'text-rose-600 dark:text-rose-400'
                  : reminderStatus === 'today'
                  ? 'text-[var(--accent-text)]'
                  : 'text-[#6A6379] dark:text-[#A39BAC]'
              }`}
              title={`Reminder: ${new Date(reminderAt).toLocaleString()}${reminderRepeat !== 'none' ? ` (${reminderRepeat})` : ''}`}
            >
              {reminderStatus === 'overdue' ? (
                <BellRing className="w-3 h-3 shrink-0" />
              ) : (
                <Bell className="w-3 h-3 shrink-0" />
              )}
              <span className="truncate">{reminderLabel}</span>
              {reminderRepeat !== 'none' && (
                <Repeat className="w-2.5 h-2.5 opacity-80 shrink-0" aria-label={`Repeats ${reminderRepeat}`} />
              )}
            </div>
          )}
        </div>

        {/* Bottom Metadata Row */}
        <div
          className={`relative z-10 flex items-center justify-between gap-1.5 pt-2 mt-auto text-[10px] sm:text-[11px] ${
            isThemeActive
              ? 'border-t border-black/10 dark:border-white/15'
              : 'border-t border-[#EADBFC]/60 dark:border-[#322742]/60'
          }`}
        >
          <div className="flex items-center min-w-0">
            <span
              className={`px-2 py-0.5 rounded-full font-semibold text-[10px] tracking-wide truncate max-w-[80px] ${
                isThemeActive
                  ? 'bg-white/75 dark:bg-[#120E17]/75 backdrop-blur-xs text-[var(--accent-text)]'
                  : 'bg-[var(--badge-bg)] text-[var(--accent-text)]'
              }`}
            >
              {note.category || 'All'}
            </span>
          </div>

          <div
            className={`flex items-center gap-1 text-[9.5px] sm:text-[10px] font-medium shrink-0 whitespace-nowrap ${
              isThemeActive
                ? 'px-1.5 py-0.5 rounded-full bg-white/72 dark:bg-[#120E17]/72 backdrop-blur-xs text-[#2B2435] dark:text-[#F3ECFB]'
                : 'text-[#797487] dark:text-[#A39BAC]'
            }`}
            title={`Last edited: ${new Date(note.updatedAt).toLocaleString()}`}
          >
            <Clock className="w-2.5 h-2.5 opacity-70 shrink-0" />
            <span>{formattedDate}</span>
          </div>
        </div>
      </div>

      {/* Delete Tag Confirmation Modal */}
      {pendingDeleteTag && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-xs animate-fade-in"
          onClick={(e) => {
            e.stopPropagation();
            setPendingDeleteTag(null);
          }}
        >
          <div
            className="w-full max-w-sm rounded-2xl bg-white dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742] shadow-2xl p-5 space-y-4"
            onClick={(e) => e.stopPropagation()}
          >
            <h3 className="font-bold text-sm text-[#1E1A24] dark:text-[#F7EEFC]">
              Delete Tag #{pendingDeleteTag}?
            </h3>
            <p className="text-xs text-[#484455] dark:text-[#A39BAC] leading-relaxed">
              Deleting #{pendingDeleteTag} removes the tag and returns any notes under it back to All without deleting the notes.
            </p>
            <div className="flex items-center justify-end gap-2">
              <button
                type="button"
                onClick={() => setPendingDeleteTag(null)}
                className="px-3.5 py-2 rounded-xl text-xs font-semibold text-[#484455] dark:text-[#A39BAC] border border-[#EADBFC] dark:border-[#322742] cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  const tag = pendingDeleteTag;
                  setPendingDeleteTag(null);
                  if (tag && onDeleteTag) {
                    onDeleteTag(tag);
                  }
                }}
                className="px-4 py-2 rounded-xl text-xs font-semibold text-white bg-rose-600 hover:bg-rose-700 cursor-pointer"
              >
                Delete Tag
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Single Note Delete Confirmation Dialog */}
      {showDeleteConfirm && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-xs animate-fade-in"
          onClick={(e) => {
            e.stopPropagation();
            setShowDeleteConfirm(false);
          }}
        >
          <div
            className="w-full max-w-sm rounded-2xl bg-white dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742] shadow-[0_20px_50px_rgba(0,0,0,0.35)] p-5 space-y-4"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 rounded-xl bg-rose-50 dark:bg-rose-950/40 text-rose-600 dark:text-rose-400 flex items-center justify-center shrink-0">
                <Trash2 className="w-5 h-5" />
              </div>
              <div className="min-w-0">
                <h3 className="font-bold text-sm text-[#1E1A24] dark:text-[#F7EEFC]">
                  Delete Note?
                </h3>
                <p className="text-xs text-[#797487] dark:text-[#A39BAC] truncate">
                  {note.title ? `"${note.title}"` : 'Untitled Note'}
                </p>
              </div>
            </div>

            <p className="text-xs text-[#484455] dark:text-[#A39BAC] leading-relaxed">
              Move this note to Trash? You can restore it later or empty the trash permanently.
            </p>

            <div className="flex items-center justify-end gap-2 pt-1">
              <button
                type="button"
                onClick={(e) => {
                  e.stopPropagation();
                  setShowDeleteConfirm(false);
                }}
                className="px-3.5 py-2 rounded-xl text-xs font-semibold text-[#484455] dark:text-[#A39BAC] hover:bg-[#FAF8FB] dark:hover:bg-[#120E17] border border-[#EADBFC] dark:border-[#322742] transition-colors cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={(e) => {
                  e.stopPropagation();
                  setShowDeleteConfirm(false);
                  onDelete(note.id, e);
                }}
                className="px-4 py-2 rounded-xl text-xs font-semibold text-white bg-rose-600 hover:bg-rose-700 active:scale-95 transition-all shadow-sm flex items-center gap-1.5 cursor-pointer"
              >
                <Trash2 className="w-3.5 h-3.5" />
                <span>Move to Trash</span>
              </button>
            </div>
          </div>
        </div>
      )}
    </>
  );
};

export const NoteCard = React.memo(NoteCardInner, (prev, next) => {
  return (
    prev.note === next.note &&
    prev.note.cardColor === next.note.cardColor &&
    prev.note.noteTheme === next.note.noteTheme &&
    prev.note.reminderAt === next.note.reminderAt &&
    prev.note.reminderRepeat === next.note.reminderRepeat &&
    prev.note.noteType === next.note.noteType &&
    prev.note.inkPages === next.note.inkPages &&
    prev.note.inkStrokes === next.note.inkStrokes &&
    prev.isHiddenMode === next.isHiddenMode &&
    prev.isSelectionMode === next.isSelectionMode &&
    prev.isSelected === next.isSelected &&
    prev.animateMovement === next.animateMovement &&
    prev.disableInternalLongPress === next.disableInternalLongPress &&
    prev.onArchive === next.onArchive &&
    prev.onUnarchive === next.onUnarchive &&
    prev.onHide === next.onHide &&
    prev.onRestoreFromHidden === next.onRestoreFromHidden &&
    prev.onDelete === next.onDelete &&
    prev.onTogglePin === next.onTogglePin &&
    prev.onToggleCheckItem === next.onToggleCheckItem &&
    prev.onShare === next.onShare &&
    prev.onEditDetails === next.onEditDetails &&
    prev.onDeleteTag === next.onDeleteTag &&
    (prev.searchQuery || '') === (next.searchQuery || '')
  );
});
