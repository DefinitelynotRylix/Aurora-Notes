import React, { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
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
  const [menuPos, setMenuPos] = useState<{ top: number; right: number } | null>(null);
  const containerRef = useRef<HTMLDivElement | null>(null);
  const menuRef = useRef<HTMLDivElement | null>(null);
  const timersRef = useRef<number[]>([]);

  const updateMenuPosition = useCallback(() => {
    const rect = containerRef.current?.getBoundingClientRect();
    if (!rect) return;
    setMenuPos({
      top: Math.round(rect.bottom + 8),
      right: Math.max(8, Math.round(window.innerWidth - rect.right)),
    });
  }, []);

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

  useLayoutEffect(() => {
    if (!isOpen) return;
    updateMenuPosition();
  }, [isOpen, updateMenuPosition]);

  useEffect(() => {
    if (!isOpen) return;
    const handleOutside = (e: PointerEvent) => {
      if (isCommitting) return;
      const target = e.target as Node;
      if (
        containerRef.current &&
        !containerRef.current.contains(target) &&
        (!menuRef.current || !menuRef.current.contains(target))
      ) {
        setIsOpen(false);
      }
    };
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && !isCommitting) {
        setIsOpen(false);
      }
    };
    const handleReposition = () => updateMenuPosition();
    window.addEventListener('pointerdown', handleOutside);
    window.addEventListener('keydown', handleKeyDown);
    window.addEventListener('resize', handleReposition);
    window.addEventListener('scroll', handleReposition, true);
    return () => {
      window.removeEventListener('pointerdown', handleOutside);
      window.removeEventListener('keydown', handleKeyDown);
      window.removeEventListener('resize', handleReposition);
      window.removeEventListener('scroll', handleReposition, true);
    };
  }, [isOpen, isCommitting, updateMenuPosition]);

  const handleToggleMenu = () => {
    if (isCommitting) return;
    if (!isOpen) {
      setHighlightedIsGrid(isGridView);
      updateMenuPosition();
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

  const menuContent = (
    <AnimatePresence>
      {isOpen && menuPos && (
        <motion.div
          ref={menuRef}
          key="view-mode-rollable-card"
          role="menu"
          aria-label="Switch view"
          data-testid="view-mode-rollable-menu"
          data-no-tab-swipe="true"
          initial={{ opacity: 0, scaleY: 0.78, y: -6 }}
          animate={{ opacity: 1, scaleY: 1, y: 0 }}
          exit={{ opacity: 0, scaleY: 0.78, y: -6 }}
          transition={{ duration: 0.175, ease: [0.22, 1, 0.36, 1] }}
          style={{
            transformOrigin: 'top right',
            top: `${menuPos.top}px`,
            right: `${menuPos.right}px`,
            maxHeight: `calc(100vh - ${menuPos.top + 16}px)`,
          }}
          className="fixed z-40 w-60 overflow-y-auto no-scrollbar rounded-[22px] aurora-glass-overlay-tinted py-2"
        >
          {/* Rollable Header Row */}
          <button
            type="button"
            onClick={() => !isCommitting && setIsOpen(false)}
            className="w-full px-4 py-2.5 flex items-center gap-3 text-left hover:bg-[#5925DC]/[0.06] dark:hover:bg-white/[0.08] transition-colors cursor-pointer"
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

          <div className="mx-3.5 my-1 h-px bg-[#1E1A24]/[0.09] dark:bg-white/[0.11]" />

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
                ? 'text-[var(--accent-text)] font-semibold bg-[#5925DC]/[0.10] dark:bg-[#C296FD]/[0.14]'
                : 'text-[#1E1A24] dark:text-[#F7EEFC] font-medium hover:bg-[#5925DC]/[0.06] dark:hover:bg-white/[0.08]'
            }`}
          >
            <span className="text-[14px]">Grid view</span>
            {highlightedIsGrid && (
              <span
                data-testid="view-mode-checkmark-grid"
                className="text-[var(--accent-text)] flex items-center shrink-0"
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
                ? 'text-[var(--accent-text)] font-semibold bg-[#5925DC]/[0.10] dark:bg-[#C296FD]/[0.14]'
                : 'text-[#1E1A24] dark:text-[#F7EEFC] font-medium hover:bg-[#5925DC]/[0.06] dark:hover:bg-white/[0.08]'
            }`}
          >
            <span className="text-[14px]">Column view</span>
            {!highlightedIsGrid && (
              <span
                data-testid="view-mode-checkmark-column"
                className="text-[var(--accent-text)] flex items-center shrink-0"
              >
                <Check className="w-4 h-4 stroke-[2.6]" />
              </span>
            )}
          </button>
        </motion.div>
      )}
    </AnimatePresence>
  );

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
        className={`aurora-glass-borderless rounded-[10px] border-0 focus:outline-none inline-flex items-center justify-center transition-all cursor-pointer active:scale-95 ${
          compact ? 'w-7 h-7' : 'w-8 h-8'
        } ${
          isOpen
            ? 'aurora-glass-tinted text-[var(--accent-text)]'
            : 'aurora-glass-neutral text-[#484455] dark:text-[#A39BAC] hover:text-[var(--accent-text)]'
        }`}
      >
        {isGridView ? (
          <LayoutGrid className={compact ? 'w-3 h-3' : 'w-3.5 h-3.5'} />
        ) : (
          <List className={compact ? 'w-3 h-3' : 'w-3.5 h-3.5'} />
        )}
      </button>

      {typeof document !== 'undefined' ? createPortal(menuContent, document.body) : null}
    </div>
  );
};
