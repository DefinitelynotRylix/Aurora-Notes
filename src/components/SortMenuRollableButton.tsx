import React, { useEffect, useRef, useState } from 'react';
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
  const containerRef = useRef<HTMLDivElement | null>(null);
  const unlockTimerRef = useRef<number | null>(null);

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

  const currentMeta = NOTE_SORT_OPTIONS.find((opt) => opt.id === highlightedOption) ?? NOTE_SORT_OPTIONS[0];
  const isCustomSortActive = sortOption !== 'manual';

  const handleToggleMenu = () => {
    if (isCommitting) return;
    if (!isOpen) {
      setHighlightedOption(sortOption);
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
        className={`relative rounded-xl border transition-all shadow-xs cursor-pointer active:scale-95 ${
          compact ? 'p-1.5' : 'p-2'
        } ${
          isOpen || isCustomSortActive
            ? 'bg-[#F4EBFF] dark:bg-[#2B1E3E] border-[#5925DC]/45 dark:border-[#C296FD]/45 text-[#5925DC] dark:text-[#C296FD]'
            : 'bg-white/90 dark:bg-[#1B1524] border-[#EADBFC] dark:border-[#322742] text-[#484455] dark:text-[#A39BAC] hover:text-[#5925DC] dark:hover:text-[#C296FD]'
        }`}
      >
        <ArrowUpDown className={compact ? 'w-3.5 h-3.5' : 'w-4 h-4'} />
        {isCustomSortActive && (
          <span
            aria-hidden="true"
            className="absolute top-1 right-1 w-1.5 h-1.5 rounded-full bg-[#5925DC] dark:bg-[#C296FD]"
          />
        )}
      </button>

      <AnimatePresence>
        {isOpen && (
          <motion.div
            key="sort-menu-rollable-card"
            role="menu"
            aria-label="Sort notes"
            data-testid="sort-menu-popup"
            initial={{ opacity: 0, scaleY: 0.78, y: -6 }}
            animate={{ opacity: 1, scaleY: 1, y: 0 }}
            exit={{ opacity: 0, scaleY: 0.78, y: -6 }}
            transition={{ duration: 0.175, ease: [0.22, 1, 0.36, 1] }}
            style={{ transformOrigin: 'top right' }}
            className="absolute right-0 mt-2 w-60 max-h-[calc(100vh-64px)] overflow-y-auto no-scrollbar rounded-[22px] bg-white dark:bg-[#211B2B] border border-[#EADBFC] dark:border-[#392E4D] shadow-[0_14px_34px_-6px_rgba(30,26,36,0.24)] dark:shadow-[0_14px_34px_-6px_rgba(0,0,0,0.7)] py-2 z-50"
          >
            <button
              type="button"
              onClick={() => !isCommitting && setIsOpen(false)}
              className="w-full px-4 py-2.5 flex items-center gap-3 text-left hover:bg-[#FAF6FF] dark:hover:bg-[#2A2237] transition-colors cursor-pointer"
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

            <div className="mx-3.5 my-1 h-px bg-[#EDE4FA] dark:bg-[#342A45]" />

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
                      ? 'text-[#5925DC] dark:text-[#C296FD] font-semibold bg-[#F8F3FF]/60 dark:bg-[#2B1E3E]/45'
                      : 'text-[#1E1A24] dark:text-[#F7EEFC] font-medium hover:bg-[#FAF6FF] dark:hover:bg-[#2A2237]'
                  }`}
                >
                  <span className="text-[14px]">{option.label}</span>
                  {isSelected && (
                    <span
                      data-testid={`sort-checkmark-${option.id}`}
                      className="text-[#5925DC] dark:text-[#C296FD] flex items-center shrink-0"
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
    </div>
  );
};
