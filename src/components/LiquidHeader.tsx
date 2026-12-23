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
        compactLandscape ? 'px-3 sm:px-4 py-1.5' : 'px-3.5 sm:px-5 py-2'
      }`}
    >
      <div
        className="max-w-6xl mx-auto flex items-center justify-between gap-2"
      >
        {/* Search Bar & Rollable Sort / View Switchers */}
        <div className="flex items-center gap-1.5 w-full">
          <div className="relative flex-1">
            <Search className="w-3.5 h-3.5 text-[#797487] dark:text-[#A39BAC] absolute left-2.5 top-1/2 -translate-y-1/2 pointer-events-none z-10" />
            <input
              type="text"
              aria-label="Search notes"
              placeholder={`Search ${noteCount} ${noteCount === 1 ? 'note' : 'notes'}...`}
              value={searchQuery}
              onChange={(e) => onSearchChange(e.target.value)}
              className={`aurora-glass-neutral w-full pl-8 pr-6 rounded-lg text-[#1E1A24] dark:text-[#F7EEFC] placeholder-[#797487] dark:placeholder-[#A39BAC] focus:outline-none focus:ring-2 focus:ring-[#5925DC]/25 dark:focus:ring-[#9D5AF5]/35 focus:border-[#5925DC] dark:focus:border-[#9D5AF5] transition-all ${
                compactLandscape ? 'h-7 text-[11.5px]' : 'h-8 text-xs'
              }`}
            />
            {searchQuery && (
              <button
                type="button"
                onClick={() => onSearchChange('')}
                className="absolute right-1.5 top-1/2 -translate-y-1/2 z-10 text-[11px] text-[#797487] hover:text-[#1E1A24] dark:hover:text-[#F7EEFC] px-1 cursor-pointer"
                aria-label="Clear search query"
              >
                ✕
              </button>
            )}
          </div>

          {(showSortMenu || showViewModeSwitcher) && (
            <div className="flex items-center gap-1 shrink-0">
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
