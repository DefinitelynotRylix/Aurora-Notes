import React, { useEffect, useLayoutEffect, useRef, useState } from 'react';
import { motion } from 'framer-motion';
import { RotateCcw } from 'lucide-react';

export interface UndoDropletItem {
  id: number;
  message: string;
}

interface UndoDropletToastProps {
  undo: UndoDropletItem | null;
  compactLandscape: boolean;
  isPerformanceMode: boolean;
  isNavbarHidden?: boolean;
  onUndo: () => void;
}

type DropletPhase = 'hidden' | 'swimming_up' | 'extended' | 'collapsing' | 'dropping';

const DROP_SWIM_UP_MS = 270;
const DROP_COLLAPSE_MS = 200;
const DROP_EXIT_MS = 290;

export const UndoDropletToast: React.FC<UndoDropletToastProps> = ({
  undo,
  compactLandscape,
  isPerformanceMode,
  isNavbarHidden = false,
  onUndo,
}) => {
  const [renderedUndo, setRenderedUndo] = useState<UndoDropletItem | null>(undo);
  const [phase, setPhase] = useState<DropletPhase>(undo ? 'swimming_up' : 'hidden');
  const contentMeasureRef = useRef<HTMLDivElement | null>(null);
  const timersRef = useRef<number[]>([]);

  const circleSize = compactLandscape ? 32 : 36;
  const maxWidth = compactLandscape ? 268 : 284;
  const [targetWidth, setTargetWidth] = useState<number>(circleSize);

  const clearTimers = () => {
    for (const id of timersRef.current) {
      window.clearTimeout(id);
    }
    timersRef.current = [];
  };

  useLayoutEffect(() => {
    if (!renderedUndo || !contentMeasureRef.current) return;
    const measured = Math.ceil(contentMeasureRef.current.scrollWidth) + 6;
    const clamped = Math.max(circleSize, Math.min(maxWidth, measured));
    setTargetWidth(clamped);
  }, [renderedUndo?.id, renderedUndo?.message, circleSize, maxWidth]);

  useEffect(() => {
    clearTimers();

    if (undo) {
      setRenderedUndo(undo);
      if (phase === 'extended' || phase === 'swimming_up') {
        setPhase('extended');
        return;
      }
      // Phase 1: Swim up as a circle droplet from behind the navigation bar
      setPhase('swimming_up');
      // Phase 2: Extend smoothly into the compact horizontal pill
      const extendTimer = window.setTimeout(() => {
        setPhase('extended');
      }, DROP_SWIM_UP_MS);
      timersRef.current.push(extendTimer);
    } else if (renderedUndo && phase !== 'hidden') {
      // Phase 3: Collapse back into a circle droplet above the navigation bar
      setPhase('collapsing');
      // Phase 4: Drop down beneath the navigation bar and disappear
      const dropTimer = window.setTimeout(() => {
        setPhase('dropping');
      }, DROP_COLLAPSE_MS);
      const unmountTimer = window.setTimeout(() => {
        setPhase('hidden');
        setRenderedUndo(null);
      }, DROP_COLLAPSE_MS + DROP_EXIT_MS);
      timersRef.current.push(dropTimer, unmountTimer);
    }

    return clearTimers;
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [undo?.id, undo === null]);

  useEffect(() => {
    return clearTimers;
  }, []);

  if (!renderedUndo || phase === 'hidden') {
    return null;
  }

  const isExtended = phase === 'extended';
  const isDropping = phase === 'dropping';
  const isCircle = phase === 'swimming_up' || phase === 'collapsing' || phase === 'dropping';

  // Position anchored cleanly above the LiquidNavbar:
  // Navbar sits at bottom-5 (20px) + 56px = 76px (or bottom-2 + 44px = 52px in compact landscape).
  const bottomClass = isNavbarHidden
    ? 'bottom-6'
    : compactLandscape
      ? 'bottom-[58px]'
      : 'bottom-[86px]';

  // Vertical travel tucks the droplet directly behind/under the z-40 navigation bar.
  const swimOriginY = compactLandscape ? 46 : 56;
  const dropTargetY = compactLandscape ? 58 : 74;

  const pillAnimate = (() => {
    switch (phase) {
      case 'swimming_up':
        return {
          y: [swimOriginY, -6, 0],
          scaleX: [0.84, 1.06, 1],
          scaleY: [1.14, 0.94, 1],
          opacity: 1,
          width: circleSize,
        };
      case 'extended':
        return {
          y: 0,
          scaleX: 1,
          scaleY: 1,
          opacity: 1,
          width: Math.max(circleSize, targetWidth),
        };
      case 'collapsing':
        return {
          y: 0,
          scaleX: 1,
          scaleY: 1,
          opacity: 1,
          width: circleSize,
        };
      case 'dropping':
        return {
          y: [0, -4, dropTargetY],
          scaleX: [1, 1.06, 0.84],
          scaleY: [1, 0.92, 1.14],
          // Keep opacity at 1 while visible above the nav bar so Chromium keeps
          // backdrop-filter frosted blur active during the entire appear/disappear travel.
          opacity: [1, 1, 0],
          width: circleSize,
        };
      default:
        return { y: swimOriginY, opacity: 0, width: circleSize };
    }
  })();

  const pillTransition = (() => {
    switch (phase) {
      case 'swimming_up':
        return {
          y: { duration: DROP_SWIM_UP_MS / 1000, times: [0, 0.72, 1], ease: [0.22, 1, 0.36, 1] as const },
          scaleX: { duration: DROP_SWIM_UP_MS / 1000, times: [0, 0.72, 1], ease: [0.22, 1, 0.36, 1] as const },
          scaleY: { duration: DROP_SWIM_UP_MS / 1000, times: [0, 0.72, 1], ease: [0.22, 1, 0.36, 1] as const },
          opacity: { duration: 0.01 },
          width: { duration: 0.18, ease: [0.22, 1, 0.36, 1] as const },
        };
      case 'extended':
        return {
          width: { duration: 0.28, ease: [0.22, 1.18, 0.36, 1] as const },
          y: { duration: 0.2, ease: [0.22, 1, 0.36, 1] as const },
          opacity: { duration: 0.01 },
        };
      case 'collapsing':
        return {
          width: { duration: DROP_COLLAPSE_MS / 1000, ease: [0.4, 0, 0.2, 1] as const },
          y: { duration: 0.16, ease: 'easeOut' as const },
          opacity: { duration: 0.01 },
        };
      case 'dropping':
        return {
          y: { duration: DROP_EXIT_MS / 1000, times: [0, 0.24, 1], ease: [0.55, 0.04, 0.76, 0.35] as const },
          scaleX: { duration: DROP_EXIT_MS / 1000, times: [0, 0.24, 1], ease: [0.4, 0, 0.6, 1] as const },
          scaleY: { duration: DROP_EXIT_MS / 1000, times: [0, 0.24, 1], ease: [0.4, 0, 0.6, 1] as const },
          opacity: { duration: DROP_EXIT_MS / 1000, times: [0, 0.80, 1], ease: 'easeIn' as const },
          width: { duration: 0.14 },
        };
      default:
        return { duration: 0.15 };
    }
  })();

  const surfaceClass = isPerformanceMode
    ? 'bg-white dark:bg-[#211B2B] text-[#2B194D] dark:text-[#F7EEFC] border border-[#DFD3F3] dark:border-[#8E52F5]/55 shadow-[0_3px_10px_rgba(16,10,24,0.20)]'
    : 'text-[#2B194D] dark:text-[#F7EEFC] bg-[linear-gradient(180deg,rgba(255,255,255,0.62)_0%,rgba(248,242,255,0.44)_54%,rgba(242,233,255,0.52)_100%)] dark:bg-[linear-gradient(180deg,rgba(44,32,64,0.58)_0%,rgba(24,17,38,0.42)_54%,rgba(34,23,52,0.52)_100%)] border border-white/75 dark:border-white/18 shadow-[inset_0_1px_1.5px_rgba(255,255,255,0.82),inset_0_-1px_1px_rgba(89,37,220,0.08),0_10px_24px_-4px_rgba(30,20,48,0.20),0_2px_10px_rgba(105,41,245,0.16)] dark:shadow-[inset_0_1px_1.5px_rgba(255,255,255,0.22),0_10px_24px_-4px_rgba(0,0,0,0.52),0_2px_10px_rgba(105,41,245,0.28)] backdrop-blur-[14px] backdrop-saturate-[160%]';

  return (
    <div
      className={`fixed left-1/2 -translate-x-1/2 z-30 pointer-events-none flex items-center justify-center ${bottomClass}`}
      aria-live="polite"
    >
      {/* Hidden intrinsic width probe so the droplet morphs to exact content width with zero jump */}
      <div
        ref={contentMeasureRef}
        aria-hidden="true"
        className={`fixed -left-[9999px] top-0 invisible flex items-center whitespace-nowrap ${
          compactLandscape ? 'pl-3 pr-1 gap-1.5 h-[32px]' : 'pl-3.5 pr-1.5 gap-2 h-[36px]'
        }`}
      >
        <span
          className={`font-medium max-w-[162px] truncate ${
            compactLandscape ? 'text-[11px]' : 'text-[11.5px]'
          }`}
        >
          {renderedUndo.message}
        </span>
        <span
          className={`font-bold flex items-center gap-1 rounded-full ${
            compactLandscape ? 'px-2 h-[22px] text-[10.5px]' : 'px-2.5 h-[24px] text-[11px]'
          }`}
        >
          <RotateCcw className={compactLandscape ? 'w-2.5 h-2.5' : 'w-3 h-3'} />
          Undo
        </span>
      </div>

      <motion.div
        key="undo-droplet-shell"
        role="status"
        data-testid="undo-snackbar"
        data-phase={phase}
        data-no-tab-swipe="true"
        initial={{
          y: swimOriginY,
          scaleX: 0.84,
          scaleY: 1.14,
          opacity: 1,
          width: circleSize,
        }}
        animate={pillAnimate}
        transition={pillTransition}
        style={{
          height: circleSize,
          borderRadius: 9999,
          willChange: 'transform, width, opacity',
        }}
        className={`relative overflow-hidden isolate flex items-center justify-center ${surfaceClass} ${
          isDropping ? 'pointer-events-none' : 'pointer-events-auto'
        }`}
      >
        {/* Top specular glass sheen consistent across all phases */}
        {!isPerformanceMode && (
          <span
            aria-hidden="true"
            className="pointer-events-none absolute inset-x-2 top-[1px] h-[42%] rounded-full bg-gradient-to-b from-white/55 to-transparent dark:from-white/16 dark:to-transparent"
          />
        )}

        {/* Droplet icon visible while condensed into a circle */}
        <motion.span
          aria-hidden="true"
          initial={false}
          animate={{
            opacity: isCircle ? 1 : 0,
            scale: isCircle ? 1 : 0.6,
          }}
          transition={{ duration: 0.14, ease: 'easeOut' }}
          className="absolute inset-0 flex items-center justify-center pointer-events-none"
        >
          <RotateCcw
            className={`${compactLandscape ? 'w-3.5 h-3.5' : 'w-4 h-4'} text-[var(--accent-text)] dark:text-[#D2B0FF]`}
          />
        </motion.span>

        {/* Compact expanded pill content */}
        <motion.div
          initial={false}
          animate={{
            opacity: isExtended ? 1 : 0,
            scale: isExtended ? 1 : 0.88,
          }}
          transition={{
            duration: isExtended ? 0.18 : 0.11,
            delay: isExtended ? 0.06 : 0,
            ease: [0.22, 1, 0.36, 1],
          }}
          className={`flex items-center justify-between whitespace-nowrap w-full h-full ${
            compactLandscape ? 'pl-3 pr-1 gap-1.5' : 'pl-3.5 pr-1.5 gap-2'
          } ${isExtended ? 'pointer-events-auto' : 'pointer-events-none'}`}
        >
          <span
            className={`font-medium truncate max-w-[162px] text-[#2B194D] dark:text-[#F5EEFE] ${
              compactLandscape ? 'text-[11px]' : 'text-[11.5px]'
            }`}
          >
            {renderedUndo.message}
          </span>
          <button
            type="button"
            data-testid="undo-snackbar-action-btn"
            onClick={onUndo}
            tabIndex={isExtended ? 0 : -1}
            className={`shrink-0 rounded-full bg-[#7B35E8] hover:bg-[#8E4BF7] active:scale-95 text-white font-bold flex items-center gap-1 cursor-pointer transition-all shadow-[inset_0_1px_0.5px_rgba(255,255,255,0.28)] ${
              compactLandscape ? 'px-2 h-[22px] text-[10.5px]' : 'px-2.5 h-[24px] text-[11px]'
            }`}
          >
            <RotateCcw className={compactLandscape ? 'w-2.5 h-2.5' : 'w-3 h-3'} />
            <span>Undo</span>
          </button>
        </motion.div>
      </motion.div>
    </div>
  );
};
