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
  const scale = visible ? 0.84 + clampedProgress * 0.16 : 0.76;
  const opacity = visible ? Math.min(1, Math.max(0.28, clampedProgress * 1.25)) : 0;
  const radius = 16;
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
      className="fixed top-[62px] sm:top-[74px] left-1/2 z-30 pointer-events-none flex flex-col items-center gap-1.5"
    >
      <span
        className={`text-[11px] font-semibold whitespace-nowrap tracking-[0.01em] transition-colors duration-150 ${
          isArmed
            ? 'text-[var(--accent-text)]'
            : 'text-[#686278] dark:text-[#B4ACBF]'
        }`}
      >
        {isArmed ? 'Release to unlock' : 'Pull down to unlock'}
      </span>

      <div
        className={`relative w-10 h-10 rounded-full border flex items-center justify-center transition-colors duration-150 ${
          isArmed
            ? 'bg-[var(--primary-purple)] border-white/20 text-white shadow-[0_6px_18px_-4px_rgba(89,37,220,0.40)]'
            : 'bg-white/95 dark:bg-[#1C1921]/95 border-[#1E1A24]/[0.10] dark:border-white/[0.11] text-[var(--accent-text)] shadow-[0_4px_14px_-4px_rgba(20,16,28,0.16)] dark:shadow-[0_6px_18px_-4px_rgba(0,0,0,0.65)]'
        }`}
      >
        <svg className="w-10 h-10 -rotate-90" viewBox="0 0 40 40" aria-hidden="true">
          <circle
            cx="20"
            cy="20"
            r={radius}
            fill="none"
            stroke="currentColor"
            strokeOpacity={isArmed ? 0.28 : 0.18}
            strokeWidth="2.25"
          />
          <circle
            cx="20"
            cy="20"
            r={radius}
            fill="none"
            stroke="currentColor"
            strokeWidth="2.25"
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
          <LockOpen className="w-4 h-4 absolute text-white stroke-[2.1]" />
        ) : (
          <Lock className="w-4 h-4 absolute text-[var(--accent-text)] stroke-[2.1]" />
        )}
      </div>
    </div>
  );
};
