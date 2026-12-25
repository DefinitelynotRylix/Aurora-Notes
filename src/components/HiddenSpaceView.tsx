import React, { useEffect, useState } from 'react';
import {
  Search,
  X,
  Plus,
  Paintbrush,
  FileText,
  ChevronRight,
  EyeOff,
} from 'lucide-react';
import { Note } from '../types';
import { ViewModeRollableButton } from './ViewModeRollableButton';
import { CategoryFilterBar } from './CategoryFilterBar';
import { MorphingNotesGrid } from './MorphingNotesGrid';
import { NoteCard } from './NoteCard';
import { TagRailVisibilityState, ViewportLayoutMode } from '../utils/editorRules';

interface HiddenSpaceViewProps {
  notes: Note[];
  totalHiddenCount: number;
  searchQuery: string;
  onSearchChange: (q: string) => void;
  isGridView: boolean;
  onSelectGridView: (isGrid: boolean) => void;
  selectedCategory: string;
  onSelectCategory: (cat: string) => void;
  hiddenTags: string[];
  tagCounts: Record<string, number>;
  onAddTag: (tag: string) => void;
  onRemoveTag: (tag: string) => void;
  layoutMode: ViewportLayoutMode;
  tagRailVisibility: TagRailVisibilityState;
  onSetTagsRailExpanded: (expanded: boolean) => void;
  selectedNoteIds: string[];
  onToggleSelection: (noteId: string) => void;
  onHoldNote: (noteId: string) => void;
  onReleaseHoldWithoutDrag: (noteId: string) => void;
  onReorderNotes: (orderedIds: string[]) => void;
  lastPinnedId: string | null;
  onSelectNote: (note: Note) => void;
  onTogglePin: (id: string, e: React.MouseEvent) => void;
  onRestoreFromHidden: (id: string, e?: React.MouseEvent) => void;
  onShareNote: (note: Note) => void;
  onEditDetails: (note: Note) => void;
  onToggleCheckItem: (noteId: string, itemId: string, e: React.MouseEvent) => void;
  onCreateRegularNote: (e?: React.MouseEvent) => void;
  onCreateHandwritingNote: (e?: React.MouseEvent) => void;
  isAnyOverlayModalOpen: boolean;
}

export const HiddenSpaceView: React.FC<HiddenSpaceViewProps> = ({
  notes,
  totalHiddenCount: _totalHiddenCount,
  searchQuery,
  onSearchChange,
  isGridView,
  onSelectGridView,
  selectedCategory,
  onSelectCategory,
  hiddenTags,
  tagCounts,
  onAddTag,
  onRemoveTag,
  layoutMode,
  tagRailVisibility,
  onSetTagsRailExpanded,
  selectedNoteIds,
  onToggleSelection,
  onHoldNote,
  onReleaseHoldWithoutDrag,
  onReorderNotes,
  lastPinnedId,
  onSelectNote,
  onTogglePin,
  onRestoreFromHidden,
  onShareNote,
  onEditDetails,
  onToggleCheckItem,
  onCreateRegularNote,
  onCreateHandwritingNote,
  isAnyOverlayModalOpen,
}) => {
  const [isPrivacyShieldActive, setIsPrivacyShieldActive] = useState(false);

  // Web Screenshot & Screen Capture Privacy Shield:
  // Blocks print, context menus, PrintScreen / OS screenshot key combos,
  // and blurs content when page visibility is hidden or window loses focus.
  useEffect(() => {
    const handleVisibilityChange = () => {
      if (document.visibilityState === 'hidden') {
        setIsPrivacyShieldActive(true);
      }
    };

    const handleWindowBlur = () => {
      if (!isAnyOverlayModalOpen) {
        setIsPrivacyShieldActive(true);
      }
    };

    const handleWindowFocus = () => {
      if (document.visibilityState === 'visible') {
        setIsPrivacyShieldActive(false);
      }
    };

    const handleKeyDown = (e: KeyboardEvent) => {
      const isPrintScreen = e.key === 'PrintScreen';
      const isMacCapture =
        e.metaKey && e.shiftKey && ['3', '4', '5', 's', 'S'].includes(e.key);
      const isWinSnip = e.metaKey && e.shiftKey && e.key.toLowerCase() === 's';
      if (isPrintScreen || isMacCapture || isWinSnip) {
        setIsPrivacyShieldActive(true);
      }
    };

    document.addEventListener('visibilitychange', handleVisibilityChange);
    window.addEventListener('blur', handleWindowBlur);
    window.addEventListener('focus', handleWindowFocus);
    window.addEventListener('keydown', handleKeyDown, true);

    return () => {
      document.removeEventListener('visibilitychange', handleVisibilityChange);
      window.removeEventListener('blur', handleWindowBlur);
      window.removeEventListener('focus', handleWindowFocus);
      window.removeEventListener('keydown', handleKeyDown, true);
    };
  }, [isAnyOverlayModalOpen]);

  const compactLandscape = layoutMode.isCompactHeightLandscape;

  return (
    <div
      data-testid="hidden-space-view"
      data-hidden-space="true"
      onContextMenu={(e) => e.preventDefault()}
      className="min-h-screen bg-[#FAF8FB] dark:bg-[#120E17] text-[#1E1A24] dark:text-[#F7EEFC] flex flex-col select-none pb-24"
    >
      {/* Bare-Minimal Header: Search Bar + View Mode Selector */}
      <header className="sticky top-0 z-30 w-full backdrop-blur-xl bg-[#FAF8FB]/90 dark:bg-[#120E17]/90 border-b border-[#1E1A24]/[0.07] dark:border-white/[0.08] transition-colors">
        <div
          className={`max-w-6xl mx-auto px-3.5 sm:px-6 flex items-center gap-2 sm:gap-3 ${
            compactLandscape ? 'py-1.5' : 'py-2 sm:py-2.5'
          }`}
        >
          <div className="relative flex items-center flex-1 min-w-0">
            <Search
              className={`absolute left-2.5 text-[#797487] dark:text-[#A39BAC] pointer-events-none z-10 ${
                compactLandscape ? 'w-3 h-3' : 'w-3.5 h-3.5'
              }`}
            />
            <input
              type="text"
              data-testid="hidden-space-search-input"
              aria-label="Search notes"
              placeholder="Search notes..."
              value={searchQuery}
              onChange={(e) => onSearchChange(e.target.value)}
              className={`aurora-glass-neutral aurora-glass-borderless w-full pl-8 pr-7 rounded-[10px] border-0 text-xs text-[#1E1A24] dark:text-[#F7EEFC] placeholder:text-[#797487]/75 dark:placeholder:text-[#A39BAC]/65 focus:outline-none focus:ring-0 focus:border-0 transition-colors ${
                compactLandscape ? 'h-7 text-[11.5px]' : 'h-8 text-xs'
              }`}
            />
            {searchQuery && (
              <button
                type="button"
                aria-label="Clear search"
                onClick={() => onSearchChange('')}
                className="absolute right-2.5 p-1 text-[#797487] hover:text-[#1E1A24] dark:hover:text-white cursor-pointer"
              >
                <X className="w-3.5 h-3.5" />
              </button>
            )}
          </div>

          <ViewModeRollableButton
            isGridView={isGridView}
            onSelectGridView={onSelectGridView}
            compact={compactLandscape}
          />
        </div>
      </header>

      {/* Main Bare-Minimal Workspace: Tags + Encrypted Hidden Notes Grid/Column */}
      <main
        className={`max-w-6xl w-full mx-auto px-3 sm:px-6 flex-1 relative ${
          compactLandscape ? 'pt-2' : 'pt-4'
        }`}
      >
        <div
          className={
            tagRailVisibility.showLeftTagRailPanel
              ? `flex items-start ${compactLandscape ? 'gap-2.5' : 'gap-4'}`
              : 'block'
          }
        >
          {tagRailVisibility.showLeftTagRailToggle ? (
            tagRailVisibility.showLeftTagRailPanel ? (
              <aside
                className={`shrink-0 sticky overflow-y-auto no-scrollbar ${
                  compactLandscape
                    ? 'top-12 w-36 max-h-[calc(100vh-88px)]'
                    : 'top-24 w-44 max-h-[calc(100vh-140px)]'
                }`}
              >
                <CategoryFilterBar
                  orientation="vertical"
                  currentCategory={selectedCategory}
                  onSelectCategory={onSelectCategory}
                  customCategories={hiddenTags}
                  onAddCategory={onAddTag}
                  onRemoveCategory={onRemoveTag}
                  counts={tagCounts}
                  onCollapseRail={() => onSetTagsRailExpanded(false)}
                />
              </aside>
            ) : null
          ) : (
            <div className="mb-2.5">
              <CategoryFilterBar
                orientation="horizontal"
                currentCategory={selectedCategory}
                onSelectCategory={onSelectCategory}
                customCategories={hiddenTags}
                onAddCategory={onAddTag}
                onRemoveCategory={onRemoveTag}
                counts={tagCounts}
              />
            </div>
          )}

          <div className="flex-1 min-w-0">
            {tagRailVisibility.showLeftTagRailToggle && !tagRailVisibility.showLeftTagRailPanel && (
              <div className="mb-2.5 flex items-center">
                <button
                  type="button"
                  data-testid="hidden-tags-rail-expand-btn"
                  aria-label="Show tags"
                  aria-expanded="false"
                  onClick={() => onSetTagsRailExpanded(true)}
                  className="inline-flex items-center gap-1 px-2.5 py-1 rounded-xl bg-white dark:bg-[#1C1921] border border-[#1E1A24]/[0.09] dark:border-white/[0.10] text-[10.5px] font-semibold tracking-wider uppercase text-[var(--accent-text)] hover:bg-[var(--badge-bg)]/60 shadow-[0_1px_4px_rgba(0,0,0,0.04)] cursor-pointer transition-colors"
                >
                  <span>{selectedCategory === 'All' ? 'Tags' : `#${selectedCategory}`}</span>
                  <ChevronRight className="w-3.5 h-3.5" />
                </button>
              </div>
            )}

            {notes.length === 0 ? (
              <div
                className={`${
                  compactLandscape ? 'py-10' : 'py-20'
                } px-4 text-center flex flex-col items-center justify-center`}
              >
                <div className="w-14 h-14 rounded-2xl bg-[var(--badge-bg)] border border-[var(--primary-purple)]/15 flex items-center justify-center text-[var(--accent-text)] mb-4">
                  <EyeOff className="w-6 h-6 stroke-[1.75]" />
                </div>
                <h2 className="font-semibold text-[16px] tracking-tight text-[#1E1A24] dark:text-[#F7EEFC] mb-1">
                  {searchQuery ? 'No matching notes' : 'No hidden notes yet'}
                </h2>
                <p className="text-[12.5px] leading-relaxed text-[#797487] dark:text-[#A39BAC] max-w-[260px]">
                  {searchQuery
                    ? 'Try a different keyword or reset the tag filter.'
                    : 'Notes created or hidden here stay off your main list.'}
                </p>
              </div>
            ) : (
              <MorphingNotesGrid
                isGridView={isGridView}
                isActiveTab={true}
                itemIds={notes.map((n) => n.id)}
                lockedItemIds={notes.filter((n) => n.isPinned).map((n) => n.id)}
                onHoldNote={onHoldNote}
                onReleaseHoldWithoutDrag={onReleaseHoldWithoutDrag}
                onReorderNotes={onReorderNotes}
              >
                {notes.map((note) => (
                  <div key={note.id} className="w-full">
                    <NoteCard
                      note={note}
                      isHiddenMode={true}
                      isGridView={isGridView}
                      animateMovement={note.id === lastPinnedId}
                      isSelectionMode={selectedNoteIds.length > 0}
                      isSelected={selectedNoteIds.includes(note.id)}
                      onToggleSelection={onToggleSelection}
                      disableInternalLongPress={true}
                      onSelect={onSelectNote}
                      onTogglePin={onTogglePin}
                      onRestoreFromHidden={onRestoreFromHidden}
                      onDelete={() => {}}
                      onShare={onShareNote}
                      onEditDetails={onEditDetails}
                      onToggleCheckItem={onToggleCheckItem}
                      onDeleteTag={onRemoveTag}
                      searchQuery={searchQuery}
                    />
                  </div>
                ))}
              </MorphingNotesGrid>
            )}
          </div>
        </div>
      </main>

      {/* Dual Creation Buttons: Regular Note + Handwritten Note (hidden when selecting notes) */}
      {selectedNoteIds.length === 0 && (
        <div
          className={`fixed z-35 flex items-center gap-2 ${
            compactLandscape
              ? 'bottom-3 right-3'
              : 'bottom-6 right-4 sm:bottom-8 sm:right-8'
          }`}
        >
          <button
            type="button"
            data-testid="hidden-create-handwriting-btn"
            aria-label="Create hidden handwritten note"
            onClick={onCreateHandwritingNote}
            className={`rounded-full bg-white/95 dark:bg-[#1C1921]/95 backdrop-blur-md border border-[#1E1A24]/[0.10] dark:border-white/[0.11] text-[#2F2A3A] dark:text-[#EAE3F6] hover:border-[var(--primary-purple)]/35 shadow-[0_6px_18px_-6px_rgba(20,16,28,0.16)] dark:shadow-[0_8px_22px_-6px_rgba(0,0,0,0.6)] font-semibold flex items-center gap-1.5 active:scale-[0.97] transition-all cursor-pointer ${
              compactLandscape ? 'h-10 px-3.5 text-xs' : 'h-11 px-4 text-xs'
            }`}
          >
            <Paintbrush className="w-3.5 h-3.5 text-[var(--accent-text)] shrink-0" />
            <span>Handwriting</span>
          </button>

          <button
            type="button"
            data-testid="hidden-create-regular-btn"
            aria-label="Create hidden regular note"
            onClick={onCreateRegularNote}
            className={`rounded-full bg-[var(--primary-purple)] hover:brightness-[1.06] text-white shadow-[0_8px_22px_-6px_rgba(89,37,220,0.42)] font-semibold flex items-center gap-1.5 active:scale-[0.97] transition-all cursor-pointer ${
              compactLandscape ? 'h-10 px-3.5 text-xs' : 'h-11 px-4.5 text-xs'
            }`}
          >
            <Plus className="w-4 h-4 stroke-[2.25] shrink-0" />
            <FileText className="w-3.5 h-3.5 shrink-0" />
            <span>Note</span>
          </button>
        </div>
      )}

      {/* Privacy Screen-Capture Blur Overlay */}
      {isPrivacyShieldActive && (
        <div
          data-testid="hidden-privacy-shield"
          className="fixed inset-0 z-[90] backdrop-blur-2xl bg-[#FAF8FB]/92 dark:bg-[#120E17]/92 flex items-center justify-center p-5"
        >
          <div className="max-w-xs w-full px-6 py-7 rounded-[24px] bg-white dark:bg-[#1C1921] border border-[#1E1A24]/[0.09] dark:border-white/[0.09] shadow-[0_14px_36px_-12px_rgba(20,16,28,0.18)] dark:shadow-[0_18px_44px_-12px_rgba(0,0,0,0.7)] flex flex-col items-center text-center">
            <div className="w-14 h-14 rounded-2xl bg-[var(--badge-bg)] border border-[var(--primary-purple)]/15 flex items-center justify-center text-[var(--accent-text)] mb-4">
              <EyeOff className="w-6 h-6 stroke-[1.75]" />
            </div>
            <h2 className="text-[17px] font-semibold tracking-tight text-[#1E1A24] dark:text-[#F7EEFC]">
              Privacy Shield Active
            </h2>
            <p className="text-[12.5px] leading-relaxed text-[#797487] dark:text-[#A39BAC] mt-1.5">
              Hidden notes are concealed while the window is away or inactive.
            </p>
            <button
              type="button"
              onClick={() => setIsPrivacyShieldActive(false)}
              className="mt-5 w-full h-10 rounded-xl bg-[var(--primary-purple)] hover:brightness-[1.06] text-white text-[13px] font-semibold cursor-pointer active:scale-[0.985] transition-all"
            >
              Resume
            </button>
          </div>
        </div>
      )}
    </div>
  );
};
