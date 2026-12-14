import React, { useEffect, useRef, useState } from 'react';
import { Lock, LockOpen } from 'lucide-react';

interface PullDownLockIndicatorProps {
  pullDistancePx: number;
  progress: number;
  isArmed: boolean;
  visible: boolean;
  isPulling: boolean;
  wasUnlocked?: boolean;
}

const RETRACT_DURATION_MS = 260;

export const PullDownLockIndicator: React.FC<PullDownLockIndicatorProps> = ({
  pullDistancePx,
  progress,
  isArmed,
  visible,
  isPulling,
  wasUnlocked = false,
}) => {
  const [shouldRender, setShouldRender] = useState(visible);
  const [isRetracting, setIsRetracting] = useState(false);
  const hideTimerRef = useRef<number | null>(null);
  const lastActiveRef = useRef({ pullDistancePx: 0, progress: 0 });

  if (visible) {
    lastActiveRef.current = { pullDistancePx, progress };
  }

  useEffect(() => {
    if (hideTimerRef.current !== null) {
      window.clearTimeout(hideTimerRef.current);
      hideTimerRef.current = null;
    }

    if (visible) {
      setShouldRender(true);
      setIsRetracting(false);
    } else if (wasUnlocked) {
      setIsRetracting(false);
      setShouldRender(false);
    } else if (shouldRender) {
      setIsRetracting(true);
      hideTimerRef.current = window.setTimeout(() => {
        setIsRetracting(false);
        setShouldRender(false);
        hideTimerRef.current = null;
      }, RETRACT_DURATION_MS);
    }

    return () => {
      if (hideTimerRef.current !== null) {
        window.clearTimeout(hideTimerRef.current);
        hideTimerRef.current = null;
      }
    };
  }, [visible, wasUnlocked, shouldRender]);

  if (!shouldRender) return null;

  const clampedProgress = visible ? Math.max(0, Math.min(1, progress)) : 0;
  const translateY = visible ? Math.min(14, Math.max(0, pullDistancePx * 0.12)) : -8;
  const scale = visible ? 0.8 + clampedProgress * 0.2 : 0.72;
  const opacity = visible ? Math.min(1, Math.max(0.25, clampedProgress * 1.25)) : 0;
  const radius = 17;
  const circumference = 2 * Math.PI * radius;
  const dashOffset = circumference * (1 - clampedProgress);
  const animateReturn = !isPulling || isRetracting;

  return (
    <div
      data-testid="pull-down-lock-indicator"
      data-armed={isArmed ? 'true' : 'false'}
      data-retracting={isRetracting ? 'true' : 'false'}
      aria-hidden={!visible}
      style={{
        transform: `translate3d(-50%, ${translateY.toFixed(1)}px, 0) scale(${scale.toFixed(3)})`,
        opacity,
        transition: animateReturn
          ? `transform ${RETRACT_DURATION_MS}ms cubic-bezier(0.22, 1, 0.36, 1), opacity 220ms cubic-bezier(0.22, 1, 0.36, 1)`
          : 'opacity 120ms ease-out',
      }}
      className="fixed top-[62px] sm:top-[76px] left-1/2 z-30 pointer-events-none flex flex-col items-center gap-1.5"
    >
      <span
        className={`text-[11px] font-bold whitespace-nowrap tracking-wide transition-colors duration-150 drop-shadow-[0_1px_2px_rgba(255,255,255,0.85)] dark:drop-shadow-[0_1px_4px_rgba(0,0,0,0.9)] ${
          isArmed
            ? 'text-[#5925DC] dark:text-[#D9BAFF]'
            : 'text-[#5D566C] dark:text-[#C5BDD4]'
        }`}
      >
        {isArmed ? 'Release to unlock' : 'Pull down to unlock'}
      </span>

      <div
        className={`relative w-10 h-10 rounded-full flex items-center justify-center transition-colors duration-150 ${
          isArmed
            ? 'bg-[#5925DC] dark:bg-[#9D5AF5] text-white shadow-[0_8px_24px_rgba(89,37,220,0.45)]'
            : 'bg-white/95 dark:bg-[#1B1524]/95 text-[#5925DC] dark:text-[#C296FD] shadow-[0_6px_18px_rgba(89,37,220,0.18)]'
        }`}
      >
        <svg className="w-10 h-10 -rotate-90" viewBox="0 0 40 40" aria-hidden="true">
          <circle
            cx="20"
            cy="20"
            r={radius}
            fill="none"
            stroke={isArmed ? 'rgba(255,255,255,0.28)' : 'rgba(89,37,220,0.18)'}
            strokeWidth="2.5"
          />
          <circle
            cx="20"
            cy="20"
            r={radius}
            fill="none"
            stroke={isArmed ? '#FFFFFF' : '#5925DC'}
            strokeWidth="2.5"
            strokeLinecap="round"
            strokeDasharray={circumference}
            strokeDashoffset={dashOffset}
            style={{
              transition: animateReturn
                ? `stroke-dashoffset ${RETRACT_DURATION_MS}ms cubic-bezier(0.22, 1, 0.36, 1)`
                : 'none',
            }}
          />
        </svg>
        {isArmed ? (
          <LockOpen className="w-4 h-4 absolute text-white" />
        ) : (
          <Lock className="w-4 h-4 absolute text-[#5925DC] dark:text-[#C296FD]" />
        )}
      </div>
    </div>
  );
};
