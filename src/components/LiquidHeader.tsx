import React from 'react';
import { Search } from 'lucide-react';
import { ViewModeRollableButton } from './ViewModeRollableButton';

interface LiquidHeaderProps {
  searchQuery: string;
  onSearchChange: (query: string) => void;
  isGridView: boolean;
  onSelectGridView: (isGrid: boolean) => void;
  showViewModeSwitcher?: boolean;
  noteCount: number;
  compactLandscape?: boolean;
}

export const LiquidHeader: React.FC<LiquidHeaderProps> = ({
  searchQuery,
  onSearchChange,
  isGridView,
  onSelectGridView,
  showViewModeSwitcher = true,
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
        className={`max-w-6xl mx-auto flex items-center justify-between gap-2.5 ${
          compactLandscape ? 'flex-row' : 'flex-col md:flex-row md:items-center'
        }`}
      >
        {/* Brand & Subtitle */}
        <div className="flex items-center justify-between shrink-0">
          <div>
            <div className="flex items-center gap-2">
              <h1
                className={`font-bold tracking-tight text-[#1E1A24] dark:text-[#F7EEFC] ${
                  compactLandscape ? 'text-base' : 'text-lg sm:text-xl'
                }`}
              >
                Aurora Notes
              </h1>
            </div>
            {!compactLandscape && (
              <p className="text-[11px] sm:text-xs text-[#797487] dark:text-[#A39BAC] font-medium tracking-tight">
                Local Only Privacy Focused Note Taking App.
              </p>
            )}
          </div>
        </div>

        {/* Search Bar & Rollable View Switcher */}
        <div className="flex items-center gap-2 flex-1 max-w-md justify-end">
          <div className="relative flex-1">
            <Search className="w-3.5 h-3.5 sm:w-4 sm:h-4 text-[#797487] dark:text-[#A39BAC] absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
            <input
              type="text"
              aria-label="Search notes"
              placeholder={`Search ${noteCount} notes...`}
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

          {showViewModeSwitcher && (
            <div className="flex items-center gap-1.5 shrink-0">
              <ViewModeRollableButton
                isGridView={isGridView}
                onSelectGridView={onSelectGridView}
                compact={compactLandscape}
              />
            </div>
          )}
        </div>
      </div>
    </header>
  );
};
