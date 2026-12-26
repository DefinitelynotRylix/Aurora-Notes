import React, { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { motion, AnimatePresence } from 'motion/react';
import { ArrowUpDown, ChevronUp, Check } from 'lucide-react';
import { NOTE_SORT_OPTIONS, NoteSortOption } from '../utils/editorRules';

interface SortMenuRollableButtonProps {
  sortOption: NoteSortOption;
  onSelectSortOption: (option: NoteSortOption) => void;
  compact?: boolean;
}

export const SortMenuRollableButton: React.FC<SortMenuRollableButtonProps> = ({
  sortOption,
  onSelectSortOption,
  compact = false,
}) => {
  const [isOpen, setIsOpen] = useState(false);
  const [isCommitting, setIsCommitting] = useState(false);
  const [highlightedOption, setHighlightedOption] = useState<NoteSortOption>(sortOption);
  const [menuPos, setMenuPos] = useState<{ top: number; right: number } | null>(null);
  const containerRef = useRef<HTMLDivElement | null>(null);
  const menuRef = useRef<HTMLDivElement | null>(null);
  const unlockTimerRef = useRef<number | null>(null);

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
      setHighlightedOption(sortOption);
    }
  }, [sortOption, isCommitting]);

  useEffect(() => {
    return () => {
      if (unlockTimerRef.current !== null) {
        window.clearTimeout(unlockTimerRef.current);
      }
    };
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

  const currentMeta = NOTE_SORT_OPTIONS.find((opt) => opt.id === highlightedOption) ?? NOTE_SORT_OPTIONS[0];
  const isCustomSortActive = sortOption !== 'manual';

  const handleToggleMenu = () => {
    if (isCommitting) return;
    if (!isOpen) {
      setHighlightedOption(sortOption);
      updateMenuPosition();
      setIsOpen(true);
    } else {
      setIsOpen(false);
    }
  };

  const handleSelect = (option: NoteSortOption) => {
    if (isCommitting) return;
    if (unlockTimerRef.current !== null) {
      window.clearTimeout(unlockTimerRef.current);
    }
    setIsCommitting(true);
    setHighlightedOption(option);
    if (option !== sortOption) {
      onSelectSortOption(option);
    }
    setIsOpen(false);
    unlockTimerRef.current = window.setTimeout(() => {
      setIsCommitting(false);
    }, 175);
  };

  const menuContent = (
    <AnimatePresence>
      {isOpen && menuPos && (
        <motion.div
          ref={menuRef}
          key="sort-menu-rollable-card"
          role="menu"
          aria-label="Sort notes"
          data-testid="sort-menu-popup"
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
          <button
            type="button"
            onClick={() => !isCommitting && setIsOpen(false)}
            className="w-full px-4 py-2.5 flex items-center gap-3 text-left hover:bg-[#5925DC]/[0.06] dark:hover:bg-white/[0.08] transition-colors cursor-pointer"
          >
            <span className="text-[#1E1A24] dark:text-[#F7EEFC] shrink-0">
              <ArrowUpDown className="w-5 h-5" />
            </span>
            <div className="flex-1 min-w-0">
              <div className="text-[14px] font-semibold leading-tight text-[#1E1A24] dark:text-[#F7EEFC]">
                Sort notes
              </div>
              <div className="text-[11px] font-medium text-[#797487] dark:text-[#A39BAC] mt-0.5">
                {currentMeta.label}
              </div>
            </div>
            <ChevronUp className="w-4 h-4 text-[#797487] dark:text-[#A39BAC] shrink-0" />
          </button>

          <div className="mx-3.5 my-1 h-px bg-[#1E1A24]/[0.09] dark:bg-white/[0.11]" />

          {NOTE_SORT_OPTIONS.map((option) => {
            const isSelected = highlightedOption === option.id;
            return (
              <button
                key={option.id}
                type="button"
                role="menuitemradio"
                aria-checked={isSelected}
                disabled={isCommitting}
                data-testid={`sort-option-${option.id}`}
                onClick={() => handleSelect(option.id)}
                className={`w-full px-4 py-2.5 flex items-center justify-between text-left transition-colors cursor-pointer ${
                  isSelected
                    ? 'text-[var(--accent-text)] font-semibold bg-[#5925DC]/[0.10] dark:bg-[#C296FD]/[0.14]'
                    : 'text-[#1E1A24] dark:text-[#F7EEFC] font-medium hover:bg-[#5925DC]/[0.06] dark:hover:bg-white/[0.08]'
                }`}
              >
                <span className="text-[14px]">{option.label}</span>
                {isSelected && (
                  <span
                    data-testid={`sort-checkmark-${option.id}`}
                    className="text-[var(--accent-text)] flex items-center shrink-0"
                  >
                    <Check className="w-4 h-4 stroke-[2.6]" />
                  </span>
                )}
              </button>
            );
          })}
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
        aria-label="Sort notes"
        aria-haspopup="menu"
        aria-expanded={isOpen}
        data-testid="sort-menu-trigger"
        data-sort-option={sortOption}
        title={`Sort notes (${currentMeta.label})`}
        className={`aurora-glass-borderless relative rounded-[10px] border-0 focus:outline-none inline-flex items-center justify-center transition-all cursor-pointer active:scale-95 ${
          compact ? 'w-7 h-7' : 'w-8 h-8'
        } ${
          isOpen || isCustomSortActive
            ? 'aurora-glass-tinted text-[var(--accent-text)]'
            : 'aurora-glass-neutral text-[#484455] dark:text-[#A39BAC] hover:text-[var(--accent-text)]'
        }`}
      >
        <ArrowUpDown className={compact ? 'w-3 h-3' : 'w-3.5 h-3.5'} />
        {isCustomSortActive && (
          <span
            aria-hidden="true"
            className="absolute top-1 right-1 w-1.5 h-1.5 rounded-full bg-[var(--accent-text)]"
          />
        )}
      </button>

      {typeof document !== 'undefined' ? createPortal(menuContent, document.body) : null}
    </div>
  );
};
