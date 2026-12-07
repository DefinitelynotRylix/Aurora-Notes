import React, { useEffect, useRef, useState } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import { LayoutGrid, List, ChevronUp, Check } from 'lucide-react';
import { resolveViewModeSelectionPlan } from '../utils/editorRules';

interface ViewModeRollableButtonProps {
  isGridView: boolean;
  onSelectGridView: (isGrid: boolean) => void;
  compact?: boolean;
}

export const ViewModeRollableButton: React.FC<ViewModeRollableButtonProps> = ({
  isGridView,
  onSelectGridView,
  compact = false,
}) => {
  const [isOpen, setIsOpen] = useState(false);
  const [isCommitting, setIsCommitting] = useState(false);
  const [highlightedIsGrid, setHighlightedIsGrid] = useState(isGridView);
  const containerRef = useRef<HTMLDivElement | null>(null);
  const timersRef = useRef<number[]>([]);

  useEffect(() => {
    if (!isCommitting) {
      setHighlightedIsGrid(isGridView);
    }
  }, [isGridView, isCommitting]);

  const clearPendingTimers = () => {
    timersRef.current.forEach((id) => window.clearTimeout(id));
    timersRef.current = [];
  };

  useEffect(() => {
    return () => clearPendingTimers();
  }, []);

  useEffect(() => {
    if (!isOpen) return;
    const handleOutside = (e: PointerEvent) => {
      if (isCommitting) return;
      if (containerRef.current && !containerRef.current.contains(e.target as Node)) {
        setIsOpen(false);
      }
    };
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && !isCommitting) {
        setIsOpen(false);
      }
    };
    window.addEventListener('pointerdown', handleOutside);
    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.removeEventListener('pointerdown', handleOutside);
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [isOpen, isCommitting]);

  const handleToggleMenu = () => {
    if (isCommitting) return;
    if (!isOpen) {
      setHighlightedIsGrid(isGridView);
      setIsOpen(true);
    } else {
      setIsOpen(false);
    }
  };

  const handleChooseMode = (targetIsGrid: boolean) => {
    const plan = resolveViewModeSelectionPlan(isGridView, targetIsGrid, isCommitting);
    if (plan.closeDurationMs === 0) return;

    clearPendingTimers();
    setIsCommitting(true);
    setHighlightedIsGrid(targetIsGrid);

    // Start the Grid <-> Column morph immediately without waiting for the rollable window to disappear
    if (plan.shouldSwitchMode) {
      onSelectGridView(plan.targetIsGrid);
    }

    // Smoothly roll the window shut concurrently so the checkmark flashes while notes already morph
    setIsOpen(false);
    const unlockTimer = window.setTimeout(() => {
      setIsCommitting(false);
    }, plan.closeDurationMs);
    timersRef.current.push(unlockTimer);
  };

  return (
    <div ref={containerRef} className="relative" data-no-tab-swipe="true">
      <button
        type="button"
        onClick={handleToggleMenu}
        disabled={isCommitting}
        aria-label="Switch view mode"
        aria-haspopup="menu"
        aria-expanded={isOpen}
        data-testid="view-mode-rollable-trigger"
        title={isGridView ? 'Switch view (Grid view)' : 'Switch view (Column view)'}
        className={`rounded-xl border transition-all shadow-xs cursor-pointer active:scale-95 ${
          compact ? 'p-1.5' : 'p-2'
        } ${
          isOpen
            ? 'bg-[#F4EBFF] dark:bg-[#2B1E3E] border-[#5925DC]/50 dark:border-[#C296FD]/50 text-[#5925DC] dark:text-[#C296FD]'
            : 'bg-white/90 dark:bg-[#1B1524] border-[#EADBFC] dark:border-[#322742] text-[#484455] dark:text-[#A39BAC] hover:text-[#5925DC] dark:hover:text-[#C296FD]'
        }`}
      >
        {isGridView ? (
          <LayoutGrid className={compact ? 'w-3.5 h-3.5' : 'w-4 h-4'} />
        ) : (
          <List className={compact ? 'w-3.5 h-3.5' : 'w-4 h-4'} />
        )}
      </button>

      <AnimatePresence>
        {isOpen && (
          <motion.div
            key="view-mode-rollable-card"
            role="menu"
            aria-label="Switch view"
            data-testid="view-mode-rollable-menu"
            initial={{ opacity: 0, scaleY: 0.78, y: -6 }}
            animate={{ opacity: 1, scaleY: 1, y: 0 }}
            exit={{ opacity: 0, scaleY: 0.78, y: -6 }}
            transition={{ duration: 0.175, ease: [0.22, 1, 0.36, 1] }}
            style={{ transformOrigin: 'top right' }}
            className="absolute right-0 mt-2 w-60 max-h-[calc(100vh-64px)] overflow-y-auto no-scrollbar rounded-[22px] bg-white dark:bg-[#211B2B] border border-[#EADBFC] dark:border-[#392E4D] shadow-[0_14px_34px_-6px_rgba(30,26,36,0.24)] dark:shadow-[0_14px_34px_-6px_rgba(0,0,0,0.7)] py-2 z-50"
          >
            {/* Rollable Header Row */}
            <button
              type="button"
              onClick={() => !isCommitting && setIsOpen(false)}
              className="w-full px-4 py-2.5 flex items-center gap-3 text-left hover:bg-[#FAF6FF] dark:hover:bg-[#2A2237] transition-colors cursor-pointer"
            >
              <span className="text-[#1E1A24] dark:text-[#F7EEFC] shrink-0">
                {highlightedIsGrid ? (
                  <LayoutGrid className="w-5 h-5" />
                ) : (
                  <List className="w-5 h-5" />
                )}
              </span>
              <div className="flex-1 min-w-0">
                <div className="text-[14px] font-semibold leading-tight text-[#1E1A24] dark:text-[#F7EEFC]">
                  Switch view
                </div>
                <div className="text-[11px] font-medium text-[#797487] dark:text-[#A39BAC] mt-0.5">
                  {highlightedIsGrid ? 'Grid view' : 'Column view'}
                </div>
              </div>
              <ChevronUp className="w-4 h-4 text-[#797487] dark:text-[#A39BAC] shrink-0" />
            </button>

            <div className="mx-3.5 my-1 h-px bg-[#EDE4FA] dark:bg-[#342A45]" />

            {/* Option 1: Grid view */}
            <button
              type="button"
              role="menuitemradio"
              aria-checked={highlightedIsGrid}
              disabled={isCommitting}
              data-testid="view-mode-option-grid"
              onClick={() => handleChooseMode(true)}
              className={`w-full px-4 py-2.5 flex items-center justify-between text-left transition-colors cursor-pointer ${
                highlightedIsGrid
                  ? 'text-[#5925DC] dark:text-[#C296FD] font-semibold bg-[#F8F3FF]/60 dark:bg-[#2B1E3E]/45'
                  : 'text-[#1E1A24] dark:text-[#F7EEFC] font-medium hover:bg-[#FAF6FF] dark:hover:bg-[#2A2237]'
              }`}
            >
              <span className="text-[14px]">Grid view</span>
              {highlightedIsGrid && (
                <span
                  data-testid="view-mode-checkmark-grid"
                  className="text-[#5925DC] dark:text-[#C296FD] flex items-center shrink-0"
                >
                  <Check className="w-4 h-4 stroke-[2.6]" />
                </span>
              )}
            </button>

            {/* Option 2: Column view */}
            <button
              type="button"
              role="menuitemradio"
              aria-checked={!highlightedIsGrid}
              disabled={isCommitting}
              data-testid="view-mode-option-column"
              onClick={() => handleChooseMode(false)}
              className={`w-full px-4 py-2.5 flex items-center justify-between text-left transition-colors cursor-pointer ${
                !highlightedIsGrid
                  ? 'text-[#5925DC] dark:text-[#C296FD] font-semibold bg-[#F8F3FF]/60 dark:bg-[#2B1E3E]/45'
                  : 'text-[#1E1A24] dark:text-[#F7EEFC] font-medium hover:bg-[#FAF6FF] dark:hover:bg-[#2A2237]'
              }`}
            >
              <span className="text-[14px]">Column view</span>
              {!highlightedIsGrid && (
                <span
                  data-testid="view-mode-checkmark-column"
                  className="text-[#5925DC] dark:text-[#C296FD] flex items-center shrink-0"
                >
                  <Check className="w-4 h-4 stroke-[2.6]" />
                </span>
              )}
            </button>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
};
