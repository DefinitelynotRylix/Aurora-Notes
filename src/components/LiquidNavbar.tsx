import React, { useEffect, useRef, useState } from 'react';
import { ActiveTab } from '../types';
import {
  FileText,
  Archive,
  ArchiveRestore,
  Trash2,
  Settings,
  Share2,
  Tag,
  Edit3,
  X,
  EyeOff,
  RotateCcw,
} from 'lucide-react';
import {
  TapMenuSpamTier,
  computeNavbarGlowState,
  computeSyncedPillStep,
  evaluateCubicBezier,
} from '../utils/editorRules';

interface LiquidNavbarProps {
  activeTab: ActiveTab;
  pendingTab?: ActiveTab;
  isNavTransitionPending?: boolean;
  onChangeTab: (tab: ActiveTab) => void;
  archivedCount: number;
  trashCount?: number;
  isHapticsEnabled?: boolean;
  isPerformanceMode?: boolean;
  selectedCount?: number;
  isArchiveTab?: boolean;
  isHiddenSpace?: boolean;
  onShareSelected?: () => void;
  onTagSelected?: () => void;
  onHideSelected?: () => void;
  onArchiveOrRestoreSelected?: () => void;
  onEditSelected?: () => void;
  onDeleteSelected?: () => void;
  onClearSelection?: () => void;
  swipeSyncRef?: React.MutableRefObject<((pos: number | null, releaseTargetIndex?: number) => void) | null>;
  onPillScrub?: (pos: number | null, releaseTargetIndex?: number) => void;
  tapTimingRef?: React.MutableRefObject<{
    targetIndex: number;
    pillDurationMs: number;
    spamTier: TapMenuSpamTier;
    seq: number;
  }>;
  compactLandscape?: boolean;
}

interface NavItem {
  id: ActiveTab;
  label: string;
  icon: React.ElementType;
  badge?: number;
}

function triggerWebHaptic(enabled: boolean) {
  if (
    enabled &&
    typeof navigator !== 'undefined' &&
    typeof navigator.vibrate === 'function'
  ) {
    navigator.vibrate(30);
  }
}

export const LiquidNavbar: React.FC<LiquidNavbarProps> = ({
  activeTab,
  pendingTab,
  isNavTransitionPending = false,
  onChangeTab,
  archivedCount,
  trashCount = 0,
  isHapticsEnabled = true,
  isPerformanceMode = false,
  selectedCount = 0,
  isArchiveTab = false,
  isHiddenSpace = false,
  onShareSelected,
  onTagSelected,
  onHideSelected,
  onArchiveOrRestoreSelected,
  onEditSelected,
  onDeleteSelected,
  onClearSelection,
  swipeSyncRef,
  onPillScrub,
  tapTimingRef,
  compactLandscape = false,
}) => {
  const isSelectionMode = selectedCount > 0;
  const effectiveTab = isNavTransitionPending && pendingTab ? pendingTab : activeTab;

  const items: NavItem[] = [
    { id: 'notes', label: 'Notes', icon: FileText },
    { id: 'archive', label: 'Archive', icon: Archive, badge: archivedCount },
    { id: 'trash', label: 'Trash', icon: Trash2, badge: trashCount },
    { id: 'settings', label: 'Settings', icon: Settings },
  ];

  const targetIndex = Math.max(
    0,
    items.findIndex((item) => item.id === effectiveTab)
  );

  const trackRef = useRef<HTMLDivElement>(null);
  const pillShellRef = useRef<HTMLDivElement>(null);
  const pillRef = useRef<HTMLDivElement>(null);
  const borderGlowRef = useRef<HTMLDivElement>(null);
  const lineGlowRef = useRef<HTMLDivElement>(null);
  const trackWidthRef = useRef<number>(320);
  const isPillHeldRef = useRef<boolean>(false);
  const [isPillPressed, setIsPillPressed] = useState(false);
  const [isHoldingPill, setIsHoldingPill] = useState(false);
  const [isNavbarHovered, setIsNavbarHovered] = useState(false);
  const [dragTabPos, setDragTabPos] = useState(targetIndex);
  const [swipeHighlightIndex, setSwipeHighlightIndex] = useState<number | null>(null);
  const externalSwipePosRef = useRef<number | null>(null);
  const dragTabPosRef = useRef<number>(targetIndex);
  const lastPointerUpHandledAtRef = useRef<number>(0);
  const latestRequestedIndexRef = useRef<number>(targetIndex);
  const lastAppliedTimingSeqRef = useRef<number>(0);
  const onPillScrubRef = useRef(onPillScrub);
  onPillScrubRef.current = onPillScrub;
  isPillHeldRef.current = isPillPressed || isHoldingPill;

  useEffect(() => {
    latestRequestedIndexRef.current = targetIndex;
  }, [targetIndex]);

  useEffect(() => {
    if (!isPillPressed) return;
    const handleGlobalRelease = () => {
      if (gestureRef.current.holdTimer !== null) {
        window.clearTimeout(gestureRef.current.holdTimer);
        gestureRef.current.holdTimer = null;
      }
      stopHoldGlide();
      const wasHolding = gestureRef.current.holdModeActive;
      const lastPos = dragTabPosRef.current;
      gestureRef.current.pointerId = null;
      gestureRef.current.holdModeActive = false;
      setIsPillPressed(false);
      setIsHoldingPill(false);
      if (wasHolding) {
        const landedIndex = Math.min(items.length - 1, Math.max(0, Math.round(lastPos)));
        onPillScrubRef.current?.(null, landedIndex);
      }
    };
    window.addEventListener('pointerup', handleGlobalRelease);
    window.addEventListener('pointercancel', handleGlobalRelease);
    return () => {
      window.removeEventListener('pointerup', handleGlobalRelease);
      window.removeEventListener('pointercancel', handleGlobalRelease);
    };
  }, [isPillPressed, items.length]);

  const animRef = useRef({
    currentLeft: targetIndex,
    currentRight: targetIndex + 1,
    startLeft: targetIndex,
    startRight: targetIndex + 1,
    targetLeft: targetIndex,
    targetRight: targetIndex + 1,
    startTime: 0,
    rafId: 0,
  });

  const gestureRef = useRef<{
    pointerId: number | null;
    startX: number;
    currentX: number;
    tappedIndex: number;
    holdModeActive: boolean;
    holdTimer: number | null;
  }>({
    pointerId: null,
    startX: 0,
    currentX: 0,
    tappedIndex: targetIndex,
    holdModeActive: false,
    holdTimer: null,
  });
  const holdGlideRef = useRef<{
    targetPos: number;
    rafId: number;
    lastTime: number;
    caughtUp: boolean;
  }>({
    targetPos: targetIndex,
    rafId: 0,
    lastTime: 0,
    caughtUp: false,
  });

  const stopHoldGlide = () => {
    if (holdGlideRef.current.rafId) {
      cancelAnimationFrame(holdGlideRef.current.rafId);
      holdGlideRef.current.rafId = 0;
    }
    holdGlideRef.current.caughtUp = false;
  };

  const glidePillToHoldPos = (nextTargetPos: number) => {
    const clampedTarget = Math.max(0, Math.min(items.length - 1, nextTargetPos));
    holdGlideRef.current.targetPos = clampedTarget;
    cancelAnimationFrame(animRef.current.rafId);

    // If already caught up to the finger during a drag, update immediately for crisp 1:1 response
    if (holdGlideRef.current.caughtUp) {
      const state = animRef.current;
      const destLeft = clampedTarget;
      const destRight = clampedTarget + 1;
      state.currentLeft = destLeft;
      state.currentRight = destRight;
      state.targetLeft = destLeft;
      state.targetRight = destRight;
      applyPillTransform(destLeft, destRight);
      return;
    }

    if (holdGlideRef.current.rafId) return;

    holdGlideRef.current.lastTime = performance.now();
    const step = (now: number) => {
      const state = animRef.current;
      const dt = Math.min(0.05, Math.max(0.001, (now - holdGlideRef.current.lastTime) / 1000));
      holdGlideRef.current.lastTime = now;

      const destLeft = holdGlideRef.current.targetPos;
      const destRight = destLeft + 1;
      const movingRight = destLeft >= state.currentLeft;
      const dist = Math.max(Math.abs(destLeft - state.currentLeft), Math.abs(destRight - state.currentRight));

      if (dist < 0.12) {
        holdGlideRef.current.caughtUp = true;
        state.currentLeft = destLeft;
        state.currentRight = destRight;
        state.targetLeft = destLeft;
        state.targetRight = destRight;
        applyPillTransform(destLeft, destRight);
        holdGlideRef.current.rafId = 0;
        return;
      }

      const leadRate = 19;
      const trailRate = 14;
      const leadAlpha = 1 - Math.exp(-leadRate * dt);
      const trailAlpha = 1 - Math.exp(-trailRate * dt);

      let nextLeft = state.currentLeft;
      let nextRight = state.currentRight;
      if (movingRight) {
        nextRight = state.currentRight + (destRight - state.currentRight) * leadAlpha;
        nextLeft = state.currentLeft + (destLeft - state.currentLeft) * trailAlpha;
        if (nextRight - nextLeft > 1.24) {
          nextLeft = nextRight - 1.24;
        }
      } else {
        nextLeft = state.currentLeft + (destLeft - state.currentLeft) * leadAlpha;
        nextRight = state.currentRight + (destRight - state.currentRight) * trailAlpha;
        if (nextRight - nextLeft > 1.24) {
          nextRight = nextLeft + 1.24;
        }
      }

      state.currentLeft = nextLeft;
      state.currentRight = nextRight;
      state.targetLeft = destLeft;
      state.targetRight = destRight;
      applyPillTransform(nextLeft, nextRight);
      holdGlideRef.current.rafId = requestAnimationFrame(step);
    };
    holdGlideRef.current.rafId = requestAnimationFrame(step);
  };

  useEffect(() => () => stopHoldGlide(), []);
  // Directly updates GPU-composited transforms on the pill and moving purpleish glow layers
  // (0 React re-renders, 0 layout/paint during taps, hold-drags, or page swipes)
  const applyPillTransform = (leftSlot: number, rightSlot: number) => {
    const el = pillRef.current;
    const tabCount = Math.max(1, items.length);
    const width = Math.max(1, trackWidthRef.current);
    const slotWidth = width / tabCount;
    const clampedLeft = Math.max(0, Math.min(tabCount - 0.92, leftSlot));
    const clampedRight = Math.max(clampedLeft + 0.92, Math.min(tabCount, rightSlot));
    const leftPx = clampedLeft * slotWidth;
    const scaleX = Math.max(0.92, clampedRight - clampedLeft);
    if (el) {
      el.style.transform = `translate3d(${leftPx.toFixed(2)}px, 0, 0) scaleX(${scaleX.toFixed(4)})`;
    }

    const glow = computeNavbarGlowState(clampedLeft, clampedRight, tabCount, isPillHeldRef.current);
    const centerPx = glow.centerFraction * width;
    const glowScale = glow.spreadFraction / 0.52;

    if (borderGlowRef.current) {
      borderGlowRef.current.style.transform = `translate3d(${centerPx.toFixed(2)}px, 0, 0) translateX(-50%) scaleX(${glowScale.toFixed(3)})`;
      borderGlowRef.current.style.opacity = glow.borderOpacity.toFixed(3);
      borderGlowRef.current.dataset.glowCenter = glow.centerFraction.toFixed(3);
    }
    if (lineGlowRef.current) {
      lineGlowRef.current.style.transform = `translate3d(${centerPx.toFixed(2)}px, 0, 0) translateX(-50%) scaleX(${glowScale.toFixed(3)})`;
      lineGlowRef.current.style.opacity = glow.haloOpacity.toFixed(3);
    }
  };

  useEffect(() => {
    const updateMeasure = () => {
      if (trackRef.current) {
        const rect = trackRef.current.getBoundingClientRect();
        if (rect.width > 0) {
          trackWidthRef.current = rect.width;
          applyPillTransform(animRef.current.currentLeft, animRef.current.currentRight);
        }
      }
    };
    updateMeasure();
    window.addEventListener('resize', updateMeasure);
    return () => window.removeEventListener('resize', updateMeasure);
  }, []);

  // Unified bouncy pill animation (used identically by pill taps AND hand-swipe release without jumping back)
  const animatePillToIndex = (destinationIndex: number) => {
    const state = animRef.current;
    const clampedDest = Math.max(0, Math.min(items.length - 1, destinationIndex));
    if (
      state.targetLeft === clampedDest &&
      Math.abs(state.currentLeft - clampedDest) < 0.004 &&
      Math.abs(state.currentRight - (clampedDest + 1)) < 0.004
    ) {
      applyPillTransform(clampedDest, clampedDest + 1);
      return;
    }

    cancelAnimationFrame(state.rafId);
    state.startLeft = state.currentLeft;
    state.startRight = state.currentRight;
    state.targetLeft = clampedDest;
    state.targetRight = clampedDest + 1;
    state.startTime = performance.now();

    const timing = tapTimingRef?.current;
    const distTabs = Math.abs(clampedDest - state.startLeft);
    let DURATION = distTabs < 0.003 ? 0 : Math.min(680, Math.max(360, Math.round(230 + Math.min(3, distTabs) * 150)));
    let spamTier: TapMenuSpamTier = distTabs < 0.003 ? 'none' : distTabs >= 1.5 ? 'far' : 'adjacent';
    if (
      timing &&
      timing.targetIndex === clampedDest &&
      timing.seq !== lastAppliedTimingSeqRef.current &&
      timing.pillDurationMs > 0
    ) {
      lastAppliedTimingSeqRef.current = timing.seq;
      DURATION = timing.pillDurationMs;
      spamTier = timing.spamTier;
    }

    if (DURATION <= 0) {
      state.currentLeft = clampedDest;
      state.currentRight = clampedDest + 1;
      applyPillTransform(clampedDest, clampedDest + 1);
      return;
    }

    const tick = (now: number) => {
      const elapsed = Math.max(0, now - state.startTime);
      const progress = Math.min(1, elapsed / DURATION);
      const movingRight = state.targetLeft >= state.startLeft;

      let leadPos: number;
      let trailPos: number;
      if (spamTier === 'far' || spamTier === 'adjacent') {
        const delta = state.targetLeft - state.startLeft;
        const x1 = spamTier === 'far' ? 0.28 : 0.27;
        const y1 = spamTier === 'far' ? 0.54 : 0.55;
        const x2 = spamTier === 'far' ? 0.44 : 0.36;
        const trailDelay = spamTier === 'far' ? 0.05 : 0.04;
        const leadEase = evaluateCubicBezier(x1, y1, x2, 1.0, progress);
        const trailT = progress <= trailDelay ? 0 : (progress - trailDelay) / (1 - trailDelay);
        const trailEase = evaluateCubicBezier(x1, y1, x2, 1.0, trailT);
        leadPos = state.startLeft + delta * leadEase;
        trailPos = state.startLeft + delta * trailEase;
      } else {
        const synced = computeSyncedPillStep(state.startLeft, state.targetLeft, progress);
        leadPos = synced.leadPos;
        trailPos = synced.trailPos;
      }

      let nextLeft = state.currentLeft;
      let nextRight = state.currentRight;

      if (movingRight) {
        nextRight = leadPos + 1;
        nextLeft = trailPos;
        if (nextRight - nextLeft > 1.24) {
          nextLeft = nextRight - 1.24;
        }
      } else {
        nextLeft = leadPos;
        nextRight = trailPos + 1;
        if (nextRight - nextLeft > 1.24) {
          nextRight = nextLeft + 1.24;
        }
      }

      if (progress >= 1) {
        nextLeft = state.targetLeft;
        nextRight = state.targetRight;
      }

      state.currentLeft = nextLeft;
      state.currentRight = nextRight;
      applyPillTransform(nextLeft, nextRight);

      if (progress < 1) {
        state.rafId = requestAnimationFrame(tick);
      }
    };

    state.rafId = requestAnimationFrame(tick);
  };

  // Imperative 60/120fps bridge so horizontal page swiping moves the bottom purple pill in lockstep
  useEffect(() => {
    if (!swipeSyncRef) return;
    swipeSyncRef.current = (pos: number | null, releaseTargetIndex?: number) => {
      if (pos === null) {
        externalSwipePosRef.current = null;
        if (pillRef.current) {
          delete pillRef.current.dataset.swipePos;
        }
        setSwipeHighlightIndex((prev) => (prev !== null ? null : prev));
        if (typeof releaseTargetIndex === 'number' && !isHoldingPill) {
          animatePillToIndex(releaseTargetIndex);
        }
        return;
      }
      if (isHoldingPill) return;
      const clamped = Math.max(0, Math.min(Math.max(0, items.length - 1), pos));
      externalSwipePosRef.current = clamped;
      cancelAnimationFrame(animRef.current.rafId);
      animRef.current.currentLeft = clamped;
      animRef.current.currentRight = clamped + 1;
      animRef.current.targetLeft = clamped;
      animRef.current.targetRight = clamped + 1;
      applyPillTransform(clamped, clamped + 1);
      if (pillRef.current) {
        pillRef.current.dataset.swipePos = clamped.toFixed(3);
      }
      const nearest = Math.min(items.length - 1, Math.max(0, Math.round(clamped)));
      setSwipeHighlightIndex((prev) => (prev === nearest ? prev : nearest));
    };
    return () => {
      if (swipeSyncRef) {
        swipeSyncRef.current = null;
      }
    };
  }, [swipeSyncRef, isHoldingPill, items.length]);

  // Glide smoothly toward the held/dragged menu instead of teleporting under the finger
  useEffect(() => {
    if (!isHoldingPill) {
      stopHoldGlide();
      return;
    }
    glidePillToHoldPos(dragTabPosRef.current);
  }, [isHoldingPill]);

  // Update glow intensity smoothly when pill hold or performance mode state toggles
  useEffect(() => {
    applyPillTransform(animRef.current.currentLeft, animRef.current.currentRight);
  }, [isPillPressed, isHoldingPill, isPerformanceMode]);

  // Single solid GPU-composited pill travels smoothly at 60/120fps with interruptible retargeting
  useEffect(() => {
    if (isHoldingPill || externalSwipePosRef.current !== null) return;
    animatePillToIndex(targetIndex);
    return () => cancelAnimationFrame(animRef.current.rafId);
  }, [targetIndex, isHoldingPill]);

  const computeDragPosFromClientX = (clientX: number): number => {
    if (!trackRef.current) return targetIndex;
    const rect = trackRef.current.getBoundingClientRect();
    const relX = clientX - rect.left;
    const tabWidth = Math.max(1, rect.width / items.length);
    return Math.min(items.length - 1, Math.max(0, relX / tabWidth - 0.5));
  };

  const handlePointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if (!trackRef.current || isSelectionMode) return;
    setIsPillPressed(true);
    try {
      e.currentTarget.setPointerCapture(e.pointerId);
    } catch {
      // ignore synthetic pointer capture errors
    }
    const rect = trackRef.current.getBoundingClientRect();
    const relX = e.clientX - rect.left;
    const tabWidth = Math.max(1, rect.width / items.length);
    const tappedIndex = Math.min(
      items.length - 1,
      Math.max(0, Math.floor(relX / tabWidth))
    );

    if (gestureRef.current.holdTimer !== null) {
      window.clearTimeout(gestureRef.current.holdTimer);
    }

    const holdTimer = window.setTimeout(() => {
      if (gestureRef.current.pointerId === e.pointerId) {
        gestureRef.current.holdModeActive = true;
        const pos = computeDragPosFromClientX(gestureRef.current.currentX);
        const hovered = Math.min(items.length - 1, Math.max(0, Math.round(pos)));
        dragTabPosRef.current = pos;
        glidePillToHoldPos(pos);
        setDragTabPos(hovered);
        setIsHoldingPill(true);
        if (hovered !== gestureRef.current.tappedIndex) {
          gestureRef.current.tappedIndex = hovered;
          triggerWebHaptic(isHapticsEnabled);
          if (!onPillScrub) {
            onChangeTab(items[hovered].id);
          }
        }
        onPillScrub?.(pos);
      }
    }, 150);

    gestureRef.current = {
      pointerId: e.pointerId,
      startX: e.clientX,
      currentX: e.clientX,
      tappedIndex,
      holdModeActive: false,
      holdTimer,
    };
  };

  const handlePointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    if (gestureRef.current.pointerId !== e.pointerId) return;
    gestureRef.current.currentX = e.clientX;
    const dx = Math.abs(e.clientX - gestureRef.current.startX);

    if (!gestureRef.current.holdModeActive && dx > 14) {
      if (gestureRef.current.holdTimer !== null) {
        window.clearTimeout(gestureRef.current.holdTimer);
        gestureRef.current.holdTimer = null;
      }
      gestureRef.current.holdModeActive = true;
      const startDragPos = computeDragPosFromClientX(e.clientX);
      const hovered = Math.min(items.length - 1, Math.max(0, Math.round(startDragPos)));
      dragTabPosRef.current = startDragPos;
      glidePillToHoldPos(startDragPos);
      setDragTabPos(hovered);
      setIsHoldingPill(true);
      if (hovered !== gestureRef.current.tappedIndex) {
        gestureRef.current.tappedIndex = hovered;
        triggerWebHaptic(isHapticsEnabled);
        if (!onPillScrub) {
          latestRequestedIndexRef.current = hovered;
          onChangeTab(items[hovered].id);
        }
      }
      onPillScrub?.(startDragPos);
    }

    if (gestureRef.current.holdModeActive) {
      const nextDragPos = computeDragPosFromClientX(e.clientX);
      dragTabPosRef.current = nextDragPos;
      glidePillToHoldPos(nextDragPos);
      onPillScrub?.(nextDragPos);

      const hoveredIndex = Math.min(
        items.length - 1,
        Math.max(0, Math.round(nextDragPos))
      );
      if (hoveredIndex !== gestureRef.current.tappedIndex) {
        gestureRef.current.tappedIndex = hoveredIndex;
        setDragTabPos(hoveredIndex);
        triggerWebHaptic(isHapticsEnabled);
        if (!onPillScrub) {
          latestRequestedIndexRef.current = hoveredIndex;
          onChangeTab(items[hoveredIndex].id);
        }
      }
    }
  };

  const finishGesture = (e: React.PointerEvent<HTMLDivElement>) => {
    setIsPillPressed(false);
    if (gestureRef.current.pointerId !== e.pointerId) return;
    if (gestureRef.current.holdTimer !== null) {
      window.clearTimeout(gestureRef.current.holdTimer);
      gestureRef.current.holdTimer = null;
    }

    stopHoldGlide();
    const wasHolding = gestureRef.current.holdModeActive;
    const tappedIndex = gestureRef.current.tappedIndex;
    const finalDragPos = computeDragPosFromClientX(e.clientX);
    gestureRef.current.pointerId = null;
    gestureRef.current.holdModeActive = false;
    setIsHoldingPill(false);

    lastPointerUpHandledAtRef.current = performance.now();

    if (wasHolding) {
      const landedIndex = Math.min(
        items.length - 1,
        Math.max(0, Math.round(finalDragPos))
      );
      latestRequestedIndexRef.current = landedIndex;
      if (onPillScrub) {
        if (landedIndex !== tappedIndex) {
          triggerWebHaptic(isHapticsEnabled);
        }
        onPillScrub(null, landedIndex);
      } else if (landedIndex !== tappedIndex) {
        triggerWebHaptic(isHapticsEnabled);
        onChangeTab(items[landedIndex].id);
      }
    } else if (tappedIndex !== latestRequestedIndexRef.current || tappedIndex !== targetIndex) {
      latestRequestedIndexRef.current = tappedIndex;
      triggerWebHaptic(isHapticsEnabled);
      onChangeTab(items[tappedIndex].id);
    }
  };

  const visualActiveIndex = isHoldingPill
    ? Math.min(items.length - 1, Math.max(0, Math.round(dragTabPos)))
    : swipeHighlightIndex !== null
      ? swipeHighlightIndex
      : targetIndex;

  const lastActiveCountRef = useRef<number>(1);
  if (selectedCount > 0) {
    lastActiveCountRef.current = selectedCount;
  }
  const effectiveSelectedCount = selectedCount > 0 ? selectedCount : lastActiveCountRef.current;
  const showEditButton = !isArchiveTab && effectiveSelectedCount === 1;
  const showHideButton = !isHiddenSpace && !isArchiveTab && Boolean(onHideSelected);

  if (isHiddenSpace && !isSelectionMode) {
    return null;
  }

  const selectionActionCls = compactLandscape
    ? 'py-1.5 text-[10px] flex-row gap-1'
    : showHideButton && showEditButton
      ? 'py-1 sm:py-2 text-[9.5px] sm:text-[10.5px] flex-col gap-0.5'
      : 'py-2 text-[11px] flex-row gap-1';

  return (
    <div
      data-selection-active={isSelectionMode ? 'true' : 'false'}
      className={`fixed left-1/2 -translate-x-1/2 z-40 px-2 pointer-events-none transition-[bottom,width] duration-200 ${
        compactLandscape
          ? 'bottom-2 w-[94%] max-w-sm sm:max-w-md'
          : isSelectionMode && showHideButton && showEditButton
            ? 'bottom-5 w-[96%] sm:w-[92%] max-w-md'
            : 'bottom-5 w-[92%] max-w-sm sm:max-w-md'
      }`}
    >
      <div className={`relative w-full ${compactLandscape ? 'h-[44px]' : 'h-[56px]'}`}>
        {/* Original 4-Tab Navigation Bar (hidden completely in Hidden Space or when holding/selecting a note) */}
        {!isHiddenSpace && (
        <nav
          aria-label="Bottom Navigation"
          aria-hidden={isSelectionMode}
          className={`absolute inset-0 flex items-end transition-transform duration-[310ms] ease-[cubic-bezier(0.25,0.46,0.45,0.94)] ${
            isSelectionMode
              ? 'translate-y-28 opacity-0 pointer-events-none'
              : 'translate-y-0 opacity-100 pointer-events-auto'
          }`}
        >
          <div
            className={`relative w-full rounded-full ${
              compactLandscape ? 'h-[44px]' : 'h-[56px]'
            }`}
          >
            {/* Thin Transparent Perimeter Glow hugging ONLY the capsule border line */}
            {!isPerformanceMode && (
              <div
                aria-hidden="true"
                data-testid="navbar-thin-line-glow-ring"
                className="pointer-events-none absolute -inset-[2.5px] z-0 rounded-full blur-[3.5px]"
                style={{
                  padding: '4.5px',
                  WebkitMask: 'linear-gradient(#fff 0 0) content-box, linear-gradient(#fff 0 0)',
                  WebkitMaskComposite: 'xor',
                  mask: 'linear-gradient(#fff 0 0) content-box, linear-gradient(#fff 0 0)',
                  maskComposite: 'exclude',
                }}
              >
                <div
                  ref={lineGlowRef}
                  data-testid="navbar-moving-line-glow"
                  style={{ willChange: 'transform, opacity' }}
                  className="absolute inset-y-0 left-0 w-[52%] bg-[linear-gradient(90deg,rgba(124,58,237,0)_0%,rgba(124,58,237,0.34)_18%,rgba(157,90,245,0.62)_50%,rgba(124,58,237,0.34)_82%,rgba(124,58,237,0)_100%)] dark:bg-[linear-gradient(90deg,rgba(139,92,246,0)_0%,rgba(167,139,250,0.38)_18%,rgba(194,150,253,0.68)_50%,rgba(167,139,250,0.38)_82%,rgba(139,92,246,0)_100%)] transition-opacity duration-200"
                />
              </div>
            )}

            {/* Softer 1.5px Purpleish Border Lines ONLY (ring-cutout mask, sweeps above, under, behind & in front of pill) */}
            {!isPerformanceMode && (
              <div
                aria-hidden="true"
                data-testid="navbar-border-glow-track"
                style={{
                  padding: '1.5px',
                  WebkitMask: 'linear-gradient(#fff 0 0) content-box, linear-gradient(#fff 0 0)',
                  WebkitMaskComposite: 'xor',
                  mask: 'linear-gradient(#fff 0 0) content-box, linear-gradient(#fff 0 0)',
                  maskComposite: 'exclude',
                }}
                className="pointer-events-none absolute inset-0 z-20 rounded-full overflow-hidden bg-[#7C3AED]/14 dark:bg-[#C296FD]/14"
              >
                <div
                  ref={borderGlowRef}
                  data-testid="navbar-moving-border-glow"
                  data-glow-center="0.125"
                  style={{ willChange: 'transform, opacity' }}
                  className="absolute inset-y-0 left-0 w-[52%] bg-[linear-gradient(90deg,rgba(105,41,245,0)_0%,rgba(105,41,245,0.28)_16%,rgba(124,58,237,0.66)_34%,rgba(157,90,245,0.78)_50%,rgba(124,58,237,0.66)_66%,rgba(105,41,245,0.28)_84%,rgba(105,41,245,0)_100%)] dark:bg-[linear-gradient(90deg,rgba(139,92,246,0)_0%,rgba(139,92,246,0.32)_16%,rgba(194,150,253,0.68)_34%,rgba(221,214,254,0.82)_50%,rgba(194,150,253,0.68)_66%,rgba(139,92,246,0.32)_84%,rgba(139,92,246,0)_100%)] transition-opacity duration-200"
                />
              </div>
            )}

            {/* Subtle faded scroll-distortion underlay strictly beneath the frosted glass capsule */}
            {!isPerformanceMode && (
              <div
                aria-hidden="true"
                data-testid="navbar-scroll-distortion"
                data-flow-active={isNavbarHovered || isPillPressed || isHoldingPill ? 'true' : undefined}
                className="aurora-navbar-scroll-distortion pointer-events-none absolute inset-[1.5px] z-[9] rounded-full"
              />
            )}

            <div
              ref={pillShellRef}
              data-testid="navbar-pill-shell"
              onPointerEnter={() => {
                if (isPerformanceMode) return;
                setIsNavbarHovered(true);
              }}
              onPointerLeave={() => {
                setIsNavbarHovered(false);
              }}
              className={`absolute inset-[1.5px] z-10 rounded-full flex items-center justify-between overflow-hidden ${
                isPerformanceMode
                  ? 'bg-white dark:bg-[#1D152E] border border-[#DFD3F3] dark:border-[#3A2D50] shadow-[0_2px_6px_rgba(30,26,36,0.08)] dark:shadow-[0_2px_8px_rgba(0,0,0,0.32)]'
                  : 'bg-gradient-to-b from-white/24 via-white/12 to-white/18 dark:from-[#1E1530]/30 dark:via-[#120D1D]/16 dark:to-[#1A1229]/22 backdrop-blur-[8px] backdrop-saturate-150 shadow-[inset_0_1px_1.5px_rgba(255,255,255,0.68),inset_0_-1px_1.5px_rgba(89,37,220,0.08),0_4px_16px_-6px_rgba(30,26,36,0.12)] dark:shadow-[inset_0_1px_1.5px_rgba(255,255,255,0.16),inset_0_-1px_1.5px_rgba(0,0,0,0.28),0_6px_18px_-6px_rgba(0,0,0,0.45)]'
              } ${
                compactLandscape ? 'p-0.5' : 'p-1'
              }`}
            >
              <div
                ref={trackRef}
                onPointerDown={handlePointerDown}
                onPointerMove={handlePointerMove}
                onPointerUp={finishGesture}
                onPointerCancel={finishGesture}
                className="relative grid grid-cols-4 w-full h-full items-center rounded-full overflow-hidden touch-none select-none"
              >
                {/* GPU-Composited Active Pill: only this inner purple pill thickens when held */}
              <div
                ref={pillRef}
                aria-hidden="true"
                data-testid="navbar-active-pill"
                data-pill-held={isPillPressed || isHoldingPill ? 'true' : 'false'}
                style={{
                  width: `${100 / Math.max(1, items.length)}%`,
                  transformOrigin: 'left center',
                  willChange: 'transform',
                }}
                className={`pointer-events-none absolute left-0 z-0 rounded-full border-0 transition-[top,bottom,box-shadow] duration-200 ease-[cubic-bezier(0.34,1.56,0.64,1)] ${
                  isPerformanceMode
                    ? isPillPressed || isHoldingPill
                      ? 'top-0 bottom-0 bg-[#5E24E6] dark:bg-[#8E52F5]'
                      : `${compactLandscape ? 'top-[3px] bottom-[3px]' : 'top-[5px] bottom-[5px]'} bg-[#6929F5] dark:bg-[#8347F0]`
                    : isPillPressed || isHoldingPill
                      ? 'top-0 bottom-0 bg-[linear-gradient(180deg,rgba(255,255,255,0.14)_0%,rgba(255,255,255,0)_52%,rgba(184,107,255,0.14)_100%),linear-gradient(90deg,rgba(105,41,245,0.78)_0%,rgba(123,53,232,0.74)_50%,rgba(184,107,255,0.76)_100%)] dark:bg-[linear-gradient(180deg,rgba(255,255,255,0.12)_0%,rgba(255,255,255,0)_52%,rgba(184,107,255,0.16)_100%),linear-gradient(90deg,rgba(105,41,245,0.80)_0%,rgba(123,53,232,0.76)_50%,rgba(184,107,255,0.78)_100%)] shadow-[0_4px_18px_rgba(105,41,245,0.50)]'
                      : `${
                          compactLandscape ? 'top-[3px] bottom-[3px]' : 'top-[5px] bottom-[5px]'
                        } bg-[linear-gradient(180deg,rgba(255,255,255,0.12)_0%,rgba(255,255,255,0)_52%,rgba(184,107,255,0.12)_100%),linear-gradient(90deg,rgba(105,41,245,0.68)_0%,rgba(123,53,232,0.64)_50%,rgba(184,107,255,0.66)_100%)] dark:bg-[linear-gradient(180deg,rgba(255,255,255,0.10)_0%,rgba(255,255,255,0)_52%,rgba(184,107,255,0.14)_100%),linear-gradient(90deg,rgba(105,41,245,0.72)_0%,rgba(123,53,232,0.68)_50%,rgba(184,107,255,0.70)_100%)] shadow-[0_3px_14px_-2px_rgba(105,41,245,0.40)]`
                }`}
              />

              {items.map((item, idx) => {
                const isSelected = visualActiveIndex === idx;
                const IconComponent = item.icon;

                return (
                  <button
                    key={item.id}
                    type="button"
                    aria-label={item.label}
                    aria-current={isSelected ? 'page' : undefined}
                    onClick={(e) => {
                      e.preventDefault();
                      if (performance.now() - lastPointerUpHandledAtRef.current < 45) {
                        return;
                      }
                      if (idx !== latestRequestedIndexRef.current || idx !== targetIndex) {
                        latestRequestedIndexRef.current = idx;
                        triggerWebHaptic(isHapticsEnabled);
                        onChangeTab(item.id);
                      }
                    }}
                    className={`relative min-w-0 overflow-hidden px-1 rounded-full flex items-center justify-center gap-1 font-semibold transition-colors duration-150 select-none focus:outline-none cursor-pointer w-full z-10 ${
                      compactLandscape ? 'py-1.5 text-[10px]' : 'py-2.5 text-xs'
                    } ${
                      isSelected
                        ? 'text-white drop-shadow-[0_1px_1.5px_rgba(45,10,110,0.28)]'
                        : 'text-[#2B194D] dark:text-[#D8CFE8] hover:text-[var(--accent-text)]'
                    }`}
                  >
                    <span
                      className={`relative z-10 flex items-center justify-center min-w-0 ${
                        typeof item.badge === 'number' && item.badge > 0 ? 'gap-[7px]' : 'gap-1'
                      }`}
                    >
                      <span className="relative inline-flex items-center justify-center shrink-0">
                        <IconComponent
                          className={`transition-transform duration-150 ${
                            compactLandscape ? 'w-3.5 h-3.5' : 'w-[15px] h-[15px] sm:w-4 sm:h-4'
                          } ${isSelected ? 'scale-105' : 'group-hover:scale-105'}`}
                        />
                        {typeof item.badge === 'number' && item.badge > 0 && (
                          <span
                            data-testid={`navbar-badge-${item.id}`}
                            className={`absolute min-w-[13px] h-[13px] px-[2.5px] rounded-full flex items-center justify-center font-bold leading-none tabular-nums shadow-xs ${
                              compactLandscape
                                ? 'text-[7px] min-w-[11px] h-[11px] -top-[5px] -right-[5px]'
                                : 'text-[7.5px] -top-[7px] -right-[6px]'
                            } ${
                              isSelected
                                ? 'bg-white text-[#5925DC]'
                                : 'bg-[var(--primary-purple)] text-white'
                            }`}
                          >
                            {item.badge > 99 ? '99+' : item.badge}
                          </span>
                        )}
                      </span>
                      <span className={`font-semibold whitespace-nowrap ${compactLandscape ? 'text-[9.5px]' : 'text-[10.5px] sm:text-[11px]'}`}>
                        {item.label}
                      </span>
                    </span>
                  </button>
                );
              })}
              </div>
            </div>
          </div>
        </nav>
        )}

        {/* Selection Action Navbar (pops up from under the screen to replace original navbar when holding a note) */}
        <nav
          aria-label="Note Selection Actions"
          aria-hidden={!isSelectionMode}
          data-testid="selection-action-navbar"
          className={`absolute inset-0 flex justify-center transition-all duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] ${
            isSelectionMode
              ? 'translate-y-0 opacity-100 pointer-events-auto'
              : 'translate-y-28 opacity-0 pointer-events-none'
          }`}
        >
          <div
            className={`w-full rounded-full flex items-center justify-between gap-1 overflow-hidden transition-[max-width] duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] ${
              isPerformanceMode
                ? 'border border-[#DFD3F3] dark:border-[#3A2D50] bg-white dark:bg-[#1D152E] shadow-[0_2px_6px_rgba(30,26,36,0.08)] dark:shadow-[0_2px_8px_rgba(0,0,0,0.32)]'
                : 'border border-[#5925DC]/45 dark:border-[#9D5AF5]/45 bg-gradient-to-b from-white/28 via-white/16 to-white/22 dark:from-[#1E1530]/34 dark:via-[#120D1D]/20 dark:to-[#1A1229]/26 backdrop-blur-[8px] backdrop-saturate-150 shadow-[inset_0_1px_1.5px_rgba(255,255,255,0.68),0_10px_24px_-6px_rgba(89,37,220,0.18)] dark:shadow-[inset_0_1px_1.5px_rgba(255,255,255,0.16),0_12px_26px_-6px_rgba(0,0,0,0.58)]'
            } ${
              compactLandscape ? 'h-[44px] p-1' : 'p-1.5'
            } ${showEditButton ? (showHideButton ? 'max-w-[430px]' : 'max-w-[396px]') : showHideButton ? 'max-w-[360px]' : 'max-w-[316px]'}`}
          >
            {/* Clear / Exit Hold Selection Mode Button */}
            <button
              type="button"
              aria-label="Clear selection"
              data-testid="selection-navbar-clear-btn"
              onClick={() => {
                triggerWebHaptic(isHapticsEnabled);
                onClearSelection?.();
              }}
              className={`rounded-full bg-[var(--badge-bg)] text-[var(--accent-text)] font-bold flex items-center gap-1 shrink-0 hover:brightness-95 active:scale-95 transition-all cursor-pointer ${
                compactLandscape ? 'px-2 py-1 text-[10px]' : 'px-2.5 py-2 text-[11px]'
              }`}
            >
              <X className="w-3.5 h-3.5 stroke-[2.5]" />
              <span>{effectiveSelectedCount}</span>
            </button>

            <div className="flex items-center justify-around flex-1 min-w-0">
              {/* Share Button (when 1 note is selected) or Tag Together Button (when multiple notes are selected) */}
              {effectiveSelectedCount === 1 ? (
                <button
                  type="button"
                  aria-label="Share selected notes"
                  data-testid="selection-navbar-share-btn"
                  onClick={() => {
                    triggerWebHaptic(isHapticsEnabled);
                    onShareSelected?.();
                  }}
                  className={`flex-1 px-1 rounded-full flex items-center justify-center font-bold text-[#2B194D] dark:text-[#D8CFE8] hover:bg-[var(--badge-bg)]/70 hover:text-[var(--accent-text)] active:scale-95 transition-all cursor-pointer ${selectionActionCls}`}
                >
                  <Share2 className="w-3.5 h-3.5 shrink-0" />
                  <span className="truncate">Share</span>
                </button>
              ) : (
                <button
                  type="button"
                  aria-label="Tag selected notes together"
                  data-testid="selection-navbar-tag-btn"
                  onClick={() => {
                    triggerWebHaptic(isHapticsEnabled);
                    onTagSelected?.();
                  }}
                  className={`flex-1 px-1 rounded-full flex items-center justify-center font-bold text-[#2B194D] dark:text-[#D8CFE8] hover:bg-[var(--badge-bg)]/70 hover:text-[var(--accent-text)] active:scale-95 transition-all cursor-pointer ${selectionActionCls}`}
                >
                  <Tag className="w-3.5 h-3.5 shrink-0" />
                  <span className="truncate">Tag</span>
                </button>
              )}


              {/* Hide Button (regular Notes tab) */}
              {showHideButton && (
                <button
                  type="button"
                  aria-label="Hide selected notes"
                  data-testid="selection-navbar-hide-btn"
                  onClick={() => {
                    triggerWebHaptic(isHapticsEnabled);
                    onHideSelected?.();
                  }}
                  className={`flex-1 px-1 rounded-full flex items-center justify-center font-bold text-[var(--accent-text)] hover:bg-[var(--badge-bg)]/70 active:scale-95 transition-all cursor-pointer ${selectionActionCls}`}
                >
                  <EyeOff className="w-3.5 h-3.5 shrink-0" />
                  <span className="truncate">Hide</span>
                </button>
              )}

              {/* Archive / Restore Button (or Restore from Hidden Space) */}
              <button
                type="button"
                aria-label={
                  isHiddenSpace
                    ? 'Restore selected hidden notes'
                    : isArchiveTab
                      ? 'Restore selected notes'
                      : 'Archive selected notes'
                }
                data-testid={
                  isHiddenSpace
                    ? 'selection-navbar-restore-hidden-btn'
                    : 'selection-navbar-archive-btn'
                }
                onClick={() => {
                  triggerWebHaptic(isHapticsEnabled);
                  onArchiveOrRestoreSelected?.();
                }}
                className={`flex-1 px-1 rounded-full flex items-center justify-center font-bold text-[#2B194D] dark:text-[#D8CFE8] hover:bg-[#F4EBFF]/70 dark:hover:bg-[#2B1E3E]/70 hover:text-[#5925DC] dark:hover:text-[#C296FD] active:scale-95 transition-all cursor-pointer ${selectionActionCls}`}
              >
                {isHiddenSpace ? (
                  <>
                    <RotateCcw className="w-3.5 h-3.5 shrink-0" />
                    <span className="truncate">Restore</span>
                  </>
                ) : isArchiveTab ? (
                  <>
                    <ArchiveRestore className="w-3.5 h-3.5 shrink-0" />
                    <span className="truncate">Restore</span>
                  </>
                ) : (
                  <>
                    <Archive className="w-3.5 h-3.5 shrink-0" />
                    <span className="truncate">Archive</span>
                  </>
                )}
              </button>

              {/* Edit Button */}
              {showEditButton && (
                <button
                  type="button"
                  aria-label="Edit Note Details"
                  data-testid="edit-note-details-btn"
                  onClick={() => {
                    triggerWebHaptic(isHapticsEnabled);
                    onEditSelected?.();
                  }}
                  className={`flex-1 px-1 rounded-full flex items-center justify-center font-bold text-[#2B194D] dark:text-[#D8CFE8] hover:bg-[#F4EBFF]/70 dark:hover:bg-[#2B1E3E]/70 hover:text-[#5925DC] dark:hover:text-[#C296FD] active:scale-95 transition-all cursor-pointer animate-fade-in ${selectionActionCls}`}
                >
                  <Edit3 className="w-3.5 h-3.5 shrink-0" />
                  <span className="truncate">Edit</span>
                </button>
              )}

              {/* Trash Button (excluded in Hidden Space) */}
              {!isHiddenSpace && (
                <button
                  type="button"
                  aria-label="Move selected notes to trash"
                  data-testid="selection-navbar-delete-btn"
                  onClick={() => {
                    triggerWebHaptic(isHapticsEnabled);
                    onDeleteSelected?.();
                  }}
                  className={`flex-1 px-1 rounded-full flex items-center justify-center font-bold text-rose-600 dark:text-rose-400 hover:bg-rose-50 dark:hover:bg-rose-950/40 active:scale-95 transition-all cursor-pointer ${selectionActionCls}`}
                >
                  <Trash2 className="w-3.5 h-3.5 shrink-0" />
                  <span className="truncate">Trash</span>
                </button>
              )}
            </div>
          </div>
        </nav>
      </div>
    </div>
  );
};
