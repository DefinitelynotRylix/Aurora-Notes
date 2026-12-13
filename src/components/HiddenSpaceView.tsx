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
      <header className="sticky top-0 z-30 w-full backdrop-blur-xl bg-white/85 dark:bg-[#161020]/88 border-b border-[#EADBFC]/70 dark:border-[#322742] transition-colors">
        <div
          className={`max-w-6xl mx-auto px-3 sm:px-6 flex items-center gap-2 sm:gap-3 ${
            compactLandscape ? 'py-2' : 'py-2.5 sm:py-3'
          }`}
        >
          <div className="relative flex items-center flex-1 min-w-0">
            <Search
              className={`absolute left-3 text-[#797487] dark:text-[#A39BAC] pointer-events-none ${
                compactLandscape ? 'w-3.5 h-3.5' : 'w-4 h-4'
              }`}
            />
            <input
              type="text"
              data-testid="hidden-space-search-input"
              aria-label="Search notes"
              placeholder="Search notes..."
              value={searchQuery}
              onChange={(e) => onSearchChange(e.target.value)}
              className={`w-full pl-9 pr-8 rounded-xl bg-white/90 dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742] text-xs text-[#1E1A24] dark:text-[#F7EEFC] placeholder:text-[#797487]/65 dark:placeholder:text-[#A39BAC]/60 focus:outline-none focus:border-[#5925DC] dark:focus:border-[#9D5AF5] transition-all ${
                compactLandscape ? 'h-8' : 'h-9 sm:h-10'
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
              <div className="mb-2 flex items-center">
                <button
                  type="button"
                  data-testid="hidden-tags-rail-expand-btn"
                  aria-label="Show tags"
                  aria-expanded="false"
                  onClick={() => onSetTagsRailExpanded(true)}
                  className="inline-flex items-center gap-1 px-2.5 py-1 rounded-xl bg-white/95 dark:bg-[#1B1524] border border-[#D6BBFB] dark:border-[#7D49D4] text-[10.5px] font-bold tracking-wider uppercase text-[#5925DC] dark:text-[#C296FD] hover:bg-[#F4EBFF] dark:hover:bg-[#2B1E3E] shadow-xs cursor-pointer transition-colors"
                >
                  <span>{selectedCategory === 'All' ? 'Tags' : `#${selectedCategory}`}</span>
                  <ChevronRight className="w-3.5 h-3.5" />
                </button>
              </div>
            )}

            {notes.length === 0 ? (
              <div
                className={`${
                  compactLandscape ? 'py-8' : 'py-16'
                } text-center flex flex-col items-center justify-center`}
              >
                <div className="w-14 h-14 rounded-2xl bg-[#F4EBFF] dark:bg-[#2B1E3E] border border-[#EADBFC] dark:border-[#322742] flex items-center justify-center text-[#5925DC] dark:text-[#C296FD] mb-3 shadow-sm">
                  <EyeOff className="w-7 h-7 stroke-[1.5]" />
                </div>
                <h2 className="font-bold text-base text-[#1E1A24] dark:text-[#F7EEFC] mb-1">
                  {searchQuery ? 'No matching notes' : 'No notes yet'}
                </h2>
                <p className="text-xs text-[#797487] dark:text-[#A39BAC] max-w-xs">
                  {searchQuery
                    ? 'Try a different keyword or reset the tag filter.'
                    : 'Use the buttons below to write a note or handwriting note.'}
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
          className={`fixed z-35 flex items-center gap-2.5 ${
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
            className={`rounded-full bg-white/95 dark:bg-[#1B1524]/95 text-[#5925DC] dark:text-[#C296FD] border border-[#D6BBFB] dark:border-[#7D49D4] shadow-[0_8px_24px_rgba(89,37,220,0.22)] font-bold flex items-center gap-2 hover:bg-[#F4EBFF] dark:hover:bg-[#2B1E3E] active:scale-95 transition-all cursor-pointer ${
              compactLandscape ? 'h-11 px-3.5 text-xs' : 'h-12 px-4 text-xs'
            }`}
          >
            <Paintbrush className="w-4 h-4 shrink-0" />
            <span>Handwriting</span>
          </button>

          <button
            type="button"
            data-testid="hidden-create-regular-btn"
            aria-label="Create hidden regular note"
            onClick={onCreateRegularNote}
            className={`rounded-full bg-gradient-to-tr from-[#5925DC] via-[#7B35E8] to-[#9B51E0] dark:from-[#7839EE] dark:via-[#9D5AF5] dark:to-[#C296FD] text-white border border-white/30 shadow-[0_8px_24px_rgba(89,37,220,0.45)] font-bold flex items-center gap-2 active:scale-95 transition-all cursor-pointer ${
              compactLandscape ? 'h-11 px-3.5 text-xs' : 'h-12 px-4.5 text-xs'
            }`}
          >
            <Plus className="w-4 h-4 stroke-[2.5] shrink-0" />
            <FileText className="w-3.5 h-3.5 shrink-0" />
            <span>Note</span>
          </button>
        </div>
      )}

      {/* Privacy Screen-Capture Blur Overlay */}
      {isPrivacyShieldActive && (
        <div
          data-testid="hidden-privacy-shield"
          className="fixed inset-0 z-[90] backdrop-blur-2xl bg-[#120E17]/88 flex flex-col items-center justify-center p-6 text-center text-white"
        >
          <div className="w-14 h-14 rounded-2xl bg-[#5925DC]/30 border border-[#C296FD]/40 flex items-center justify-center mb-4">
            <EyeOff className="w-7 h-7 text-[#C296FD]" />
          </div>
          <button
            type="button"
            onClick={() => setIsPrivacyShieldActive(false)}
            className="px-4 py-2 rounded-xl bg-[#9D5AF5] text-white text-xs font-bold shadow-md cursor-pointer active:scale-95"
          >
            Resume
          </button>
        </div>
      )}
    </div>
  );
};
