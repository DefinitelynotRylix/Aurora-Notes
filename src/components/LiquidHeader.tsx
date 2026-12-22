import React from 'react';
import { Search } from 'lucide-react';
import { ViewModeRollableButton } from './ViewModeRollableButton';
import { SortMenuRollableButton } from './SortMenuRollableButton';
import { NoteSortOption } from '../utils/editorRules';

interface LiquidHeaderProps {
  searchQuery: string;
  onSearchChange: (query: string) => void;
  isGridView: boolean;
  onSelectGridView: (isGrid: boolean) => void;
  showViewModeSwitcher?: boolean;
  sortOption?: NoteSortOption;
  onSelectSortOption?: (option: NoteSortOption) => void;
  showSortMenu?: boolean;
  noteCount: number;
  compactLandscape?: boolean;
}

export const LiquidHeader: React.FC<LiquidHeaderProps> = ({
  searchQuery,
  onSearchChange,
  isGridView,
  onSelectGridView,
  showViewModeSwitcher = true,
  sortOption = 'manual',
  onSelectSortOption,
  showSortMenu = false,
  noteCount,
  compactLandscape = false,
}) => {
  return (
    <header
      data-testid="liquid-header"
      className={`sticky top-0 z-30 w-full glass-panel border-b border-[#EADBFC]/70 dark:border-[#322742]/70 transition-all ${
        compactLandscape ? 'px-3 sm:px-4 py-1.5' : 'px-4 sm:px-6 py-3'
      }`}
    >
      <div
        className="max-w-6xl mx-auto flex items-center justify-between gap-2.5"
      >
        {/* Search Bar & Rollable Sort / View Switchers */}
        <div className="flex items-center gap-2 w-full">
          <div className="relative flex-1">
            <Search className="w-3.5 h-3.5 sm:w-4 sm:h-4 text-[#797487] dark:text-[#A39BAC] absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
            <input
              type="text"
              aria-label="Search notes"
              placeholder={`Search ${noteCount} ${noteCount === 1 ? 'note' : 'notes'}...`}
              value={searchQuery}
              onChange={(e) => onSearchChange(e.target.value)}
              className={`w-full pl-8 sm:pl-9 pr-7 sm:pr-8 bg-white/90 dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742] rounded-xl text-[#1E1A24] dark:text-[#F7EEFC] placeholder-[#797487] dark:placeholder-[#A39BAC] focus:outline-none focus:ring-2 focus:ring-[#5925DC]/20 dark:focus:ring-[#9D5AF5]/30 focus:border-[#5925DC] dark:focus:border-[#9D5AF5] transition-all shadow-xs ${
                compactLandscape ? 'py-1 text-xs' : 'py-1.5 sm:py-2 text-xs sm:text-sm'
              }`}
            />
            {searchQuery && (
              <button
                type="button"
                onClick={() => onSearchChange('')}
                className="absolute right-2.5 top-1/2 -translate-y-1/2 text-xs text-[#797487] hover:text-[#1E1A24] dark:hover:text-[#F7EEFC] px-1"
                aria-label="Clear search query"
              >
                ✕
              </button>
            )}
          </div>

          {(showSortMenu || showViewModeSwitcher) && (
            <div className="flex items-center gap-1.5 shrink-0">
              {showSortMenu && onSelectSortOption && (
                <SortMenuRollableButton
                  sortOption={sortOption}
                  onSelectSortOption={onSelectSortOption}
                  compact={compactLandscape}
                />
              )}
              {showViewModeSwitcher && (
                <ViewModeRollableButton
                  isGridView={isGridView}
                  onSelectGridView={onSelectGridView}
                  compact={compactLandscape}
                />
              )}
            </div>
          )}
        </div>
      </div>
    </header>
  );
};
