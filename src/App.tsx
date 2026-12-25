import React, { useState, useEffect, useMemo, useRef, useCallback } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import { Note, ThemeOption, ActiveTab } from './types';
import { LiquidHeader } from './components/LiquidHeader';
import { CategoryFilterBar } from './components/CategoryFilterBar';
import { NoteCard } from './components/NoteCard';
import { MorphingNotesGrid } from './components/MorphingNotesGrid';
import { LiquidNavbar } from './components/LiquidNavbar';
import { TrashView } from './components/TrashView';
import { NoteEditorModal } from './components/NoteEditorModal';
import { SettingsPage } from './components/SettingsPage';
import { WelcomeTourModal } from './components/WelcomeTourModal';
import { WhatsNewModal, CURRENT_WHATS_NEW_VERSION } from './components/WhatsNewModal';
import { syncVersionWithGitHubReleases, getAppVersion } from './utils/appVersion';
import { ShareNoteModal } from './components/ShareNoteModal';
import { PullDownLockIndicator } from './components/PullDownLockIndicator';
import { HiddenSpaceView } from './components/HiddenSpaceView';
import { DueReminderBanner } from './components/DueReminderBanner';
import { QuickCaptureBar } from './components/QuickCaptureBar';
import { RemindersOverview } from './components/RemindersOverview';
import {
  ReminderFilterMode,
  ReminderSnoozeId,
  applyCompleteReminderUpdate,
  buildReminderAlertKey,
  buildReminderSignature,
  computeSnoozeTime,
  countDueAndOverdueReminders,
  filterNotesByReminderScope,
  formatReminderLabel,
  isReminderDueForAlert,
  normalizeReminderAt,
  normalizeReminderRepeat,
} from './utils/reminders';
import {
  isNativeLockEnabled,
  verifyWithAndroidNativeLock,
  verifyHiddenSpaceNativeLock,
} from './utils/nativeAuth';
import {
  PRIVATE_EXTERNAL_FILE_PREFIX,
  ENC_STORAGE_PREFIX,
  encryptStoragePayload,
  decryptStoragePayload,
  cleanupOrphanedPrivateStorageEntries,
  applyArchivePreservingPin,
  applyUnarchivePreservingPin,
  applyHideNotes,
  applyUnhideNotes,
  filterRegularActiveNotes,
  filterHiddenNotes,
  computeHiddenTagSummary,
  reconcileTagListsOnHide,
  reconcileTagListsOnUnhide,
  reconcileTagListsOnArchive,
  reconcileTagListsOnUnarchive,
  computePullToUnlockProgress,
  resolveFirstSelectedNoteForShare,
  parseMarkdownToNoteDraft,
  parseAppLaunchAction,
  computeInteractiveTabSwipeProgress,
  resolveInteractiveSwipeTarget,
  computeViewportLayoutMode,
  computeTagRailVisibility,
  loadTagsRailExpandedState,
  saveTagsRailExpandedState,
  computeArchiveTagSummary,
  resolveActiveCategoryAfterChange,
  normalizeNoteCardColor,
  NoteSortOption,
  normalizeNoteSortOption,
  sortNotesForDisplay,
  UndoActionKind,
  formatUndoActionMessage,
  BackupImportMode,
  BackupPayload,
  mergeNotesFromBackup,
  mergeTagsFromBackup,
  detectFollowSystemColorsSupport,
  resolveFollowSystemColorsEnabled,
  TapMenuSpamTier,
  computeTapMenuTransitionTiming,
  computeTapMenuSlideDurationMs,
  computeTapMenuSlidePosition,
  computePillHoldSlideDurationMs,
  computePillHoldSettleDurationMs,
  computePillHoldSlidePosition,
} from './utils/editorRules';
import { FileText, Plus, Fingerprint, Smartphone, X, Archive, Tag, Pin, Check, ChevronRight, RotateCcw } from 'lucide-react';

const STORAGE_NOTES_KEY = 'aurora_local_notes_v1';
const STORAGE_THEME_KEY = 'aurora_theme_v1';
const STORAGE_WELCOME_KEY = 'aurora_notes_welcome_seen_v1';
const STORAGE_WHATS_NEW_KEY = 'aurora_whats_new_seen_version_v1';
const STORAGE_HAPTICS_KEY = 'aurora_haptics_enabled_v1';
const STORAGE_PERFORMANCE_MODE_KEY = 'aurora_performance_mode_v1';
const STORAGE_FOLLOW_SYSTEM_COLORS_KEY = 'aurora_follow_system_colors_v1';
const STORAGE_DB_ENCRYPTED_KEY = 'aurora_room_db_encrypted_v1';
const STORAGE_SORT_KEY = 'aurora_sort_option_v1';
const DEVICE_PRIVATE_EXTERNAL_DIR =
  '/storage/emulated/0/Android/data/com.aurora.notes/files/aurora_private_notes';

interface PendingUndoState {
  id: number;
  kind: UndoActionKind;
  message: string;
  previousNotes: Note[];
  previousCategories: string[];
  previousSelectedCategory: string;
}

export default function App() {
  // Theme state
  const [theme, setTheme] = useState<ThemeOption>(() => {
    try {
      const stored = localStorage.getItem(STORAGE_THEME_KEY) as ThemeOption;
      if (stored && ['light', 'dark', 'system'].includes(stored)) {
        return stored;
      }
    } catch {
      // fallback
    }
    return 'system';
  });

  // Android Native Lock State
  const [isNativeLocked, setIsNativeLocked] = useState(() => isNativeLockEnabled());
  const [nativeAuthError, setNativeAuthError] = useState<string | null>(null);

  // In-app Haptic Feedback State (enabled by default)
  const [isHapticsEnabled, setIsHapticsEnabled] = useState<boolean>(() => {
    try {
      const saved = localStorage.getItem(STORAGE_HAPTICS_KEY);
      return saved === null ? true : saved === 'true';
    } catch {
      return true;
    }
  });

  const handleToggleHaptics = (enabled: boolean) => {
    setIsHapticsEnabled(enabled);
    try {
      localStorage.setItem(STORAGE_HAPTICS_KEY, String(enabled));
    } catch {
      // ignore
    }
  };

  // Performance / Battery Saver Mode (turns off frosted glass, live blur, and glow effects)
  const [isPerformanceModeEnabled, setIsPerformanceModeEnabled] = useState<boolean>(() => {
    try {
      return localStorage.getItem(STORAGE_PERFORMANCE_MODE_KEY) === 'true';
    } catch {
      return false;
    }
  });

  useEffect(() => {
    if (typeof document === 'undefined') return;
    if (isPerformanceModeEnabled) {
      document.documentElement.setAttribute('data-performance-mode', 'true');
    } else {
      document.documentElement.removeAttribute('data-performance-mode');
    }
  }, [isPerformanceModeEnabled]);

  const handleTogglePerformanceMode = (enabled: boolean) => {
    setIsPerformanceModeEnabled(enabled);
    try {
      localStorage.setItem(STORAGE_PERFORMANCE_MODE_KEY, String(enabled));
    } catch {
      // ignore
    }
  };

  // Follow System Colors (Material You / OS AccentColor for background & buttons only)
  const [isFollowSystemColorsSupported, setIsFollowSystemColorsSupported] = useState<boolean>(() =>
    detectFollowSystemColorsSupport()
  );

  const [isFollowSystemColorsEnabled, setIsFollowSystemColorsEnabled] = useState<boolean>(() => {
    try {
      return resolveFollowSystemColorsEnabled(
        localStorage.getItem(STORAGE_FOLLOW_SYSTEM_COLORS_KEY) === 'true',
        detectFollowSystemColorsSupport()
      );
    } catch {
      return false;
    }
  });

  useEffect(() => {
    const supported = detectFollowSystemColorsSupport();
    setIsFollowSystemColorsSupported(supported);
    if (!supported) {
      setIsFollowSystemColorsEnabled(false);
      try {
        if (localStorage.getItem(STORAGE_FOLLOW_SYSTEM_COLORS_KEY) === 'true') {
          localStorage.setItem(STORAGE_FOLLOW_SYSTEM_COLORS_KEY, 'false');
        }
      } catch {
        // ignore
      }
    }
  }, []);

  const effectiveFollowSystemColors = resolveFollowSystemColorsEnabled(
    isFollowSystemColorsEnabled,
    isFollowSystemColorsSupported
  );

  useEffect(() => {
    if (typeof document === 'undefined') return;
    if (effectiveFollowSystemColors) {
      document.documentElement.setAttribute('data-dynamic-colors', 'true');
    } else {
      document.documentElement.removeAttribute('data-dynamic-colors');
    }
  }, [effectiveFollowSystemColors]);

  const handleToggleFollowSystemColors = (enabled: boolean) => {
    if (!isFollowSystemColorsSupported) {
      setIsFollowSystemColorsEnabled(false);
      return;
    }
    setIsFollowSystemColorsEnabled(enabled);
    try {
      localStorage.setItem(STORAGE_FOLLOW_SYSTEM_COLORS_KEY, String(enabled));
    } catch {
      // ignore
    }
  };

  // Preloaded smooth menu switching: all 4 pages stay permanently loaded in memory
  // with GPU-accelerated directional glide + subtle depth scaling (zero unmounting or lag).
  const tabOrder: ActiveTab[] = ['notes', 'archive', 'trash', 'settings'];
  const [activeTab, setActiveTab] = useState<ActiveTab>('notes');
  const [exitingTabs, setExitingTabs] = useState<ActiveTab[]>([]);
  const tabExitTimersRef = useRef<Partial<Record<ActiveTab, number>>>({});
  const currentTargetTabRef = useRef<ActiveTab>(activeTab);
  const lastTapNavTimeRef = useRef<number>(0);
  const lastTapNavIndexRef = useRef<number | null>(null);
  const pillTapTimingRef = useRef<{
    targetIndex: number;
    pillDurationMs: number;
    spamTier: TapMenuSpamTier;
    seq: number;
  }>({
    targetIndex: 0,
    pillDurationMs: 220,
    spamTier: 'none',
    seq: 0,
  });
  const pendingNavTab = activeTab;
  const isNavTransitionPending = false;
  const activeTabIndex = tabOrder.indexOf(activeTab);

  useEffect(() => {
    const timers = tabExitTimersRef.current;
    return () => {
      Object.values(timers).forEach((timerId) => {
        if (typeof timerId === 'number') window.clearTimeout(timerId);
      });
    };
  }, []);

  const clearAllTabExitTimers = () => {
    const timers = tabExitTimersRef.current;
    (Object.keys(timers) as ActiveTab[]).forEach((k) => {
      const id = timers[k];
      if (typeof id === 'number') {
        window.clearTimeout(id);
        delete timers[k];
      }
    });
  };

  const handleSelectNavTab = (nextTab: ActiveTab) => {
    const targetIdx = tabOrder.indexOf(nextTab);
    if (targetIdx < 0) return;

    const getWidth = () =>
      mainContainerRef.current?.clientWidth ||
      (typeof window !== 'undefined' ? window.innerWidth : 1024);

    cancelPendingClearStylesRaf();

    const wasSlideInFlight =
      tapSlideRafRef.current !== null ||
      swipeSettleRafRef.current !== null ||
      pillScrubRafRef.current !== null;

    const startPos =
      tapSlideCurrentPosRef.current ??
      pillScrubCurrentPosRef.current ??
      swipeSettleCurrentPosRef.current ??
      tabOrder.indexOf(currentTargetTabRef.current);

    if (pillScrubRafRef.current !== null) {
      cancelAnimationFrame(pillScrubRafRef.current);
      pillScrubRafRef.current = null;
    }
    pillScrubCurrentPosRef.current = null;
    pillScrubTargetPosRef.current = null;
    pillScrubLastHoveredIndexRef.current = null;

    if (swipeSettleRafRef.current !== null) {
      cancelAnimationFrame(swipeSettleRafRef.current);
      swipeSettleRafRef.current = null;
      swipeSettleCurrentPosRef.current = null;
    }
    liquidNavbarSwipeSyncRef.current?.(null);

    if (tapSlideRafRef.current !== null) {
      cancelAnimationFrame(tapSlideRafRef.current);
      tapSlideRafRef.current = null;
    }

    const dist = Math.abs(targetIdx - startPos);
    if (!wasSlideInFlight && nextTab === currentTargetTabRef.current && nextTab === activeTab && dist < 0.003) {
      tapSlideCurrentPosRef.current = null;
      clearInlinePanelSwipeStyles();
      return;
    }

    clearAllTabExitTimers();
    if (exitingTabs.length > 0) {
      setExitingTabs([]);
    }
    setSelectedNoteIds([]);
    if (!secondaryTabsReady) {
      setSecondaryTabsReady(true);
    }

    currentTargetTabRef.current = nextTab;
    setActiveTab(nextTab);

    const width = getWidth();
    if (dist < 0.003) {
      tapSlideCurrentPosRef.current = null;
      applyInteractivePanelTransforms(targetIdx, width, true);
      scheduleClearInlinePanelSwipeStyles();
      return;
    }

    const nowMs = performance.now();
    const timing = computeTapMenuTransitionTiming({
      startPos,
      targetIndex: targetIdx,
      lastTappedIndex: lastTapNavIndexRef.current,
      lastTapTimeMs: lastTapNavTimeRef.current,
      nowMs,
      wasSlideInFlight,
    });
    lastTapNavTimeRef.current = nowMs;
    lastTapNavIndexRef.current = targetIdx;
    pillTapTimingRef.current = {
      targetIndex: targetIdx,
      pillDurationMs: timing.pillDurationMs,
      spamTier: timing.spamTier,
      seq: pillTapTimingRef.current.seq + 1,
    };

    tapSlideCurrentPosRef.current = startPos;
    applyInteractivePanelTransforms(startPos, width, true);
    const startTime = nowMs;

    const tickTapSlide = (now: number) => {
      const t = Math.min(1, (now - startTime) / timing.durationMs);
      const nextPos = computeTapMenuSlidePosition(startPos, targetIdx, t, timing.spamTier);
      tapSlideCurrentPosRef.current = nextPos;
      applyInteractivePanelTransforms(nextPos, getWidth(), true);

      if (t < 1) {
        tapSlideRafRef.current = requestAnimationFrame(tickTapSlide);
      } else {
        tapSlideRafRef.current = null;
        tapSlideCurrentPosRef.current = null;
        scheduleClearInlinePanelSwipeStyles();
      }
    };

    tapSlideRafRef.current = requestAnimationFrame(tickTapSlide);
  };

  // Interactive finger-tracking horizontal swiping across menus (Notes <-> Archive <-> Trash <-> Settings)
  // Reveals the adjacent preloaded page side-by-side in real time and moves the bottom purple pill in lockstep.
  const mainContainerRef = useRef<HTMLElement | null>(null);
  const tabPanelRefs = useRef<Array<HTMLElement | null>>([null, null, null, null]);
  const liquidNavbarSwipeSyncRef = useRef<((pos: number | null, releaseTargetIndex?: number) => void) | null>(null);
  const pendingClearStylesRafRef = useRef<number | null>(null);
  const swipeSettleRafRef = useRef<number | null>(null);
  const swipeSettleCurrentPosRef = useRef<number | null>(null);
  const tapSlideRafRef = useRef<number | null>(null);
  const tapSlideCurrentPosRef = useRef<number | null>(null);
  const pillScrubRafRef = useRef<number | null>(null);
  const pillScrubCurrentPosRef = useRef<number | null>(null);
  const pillScrubTargetPosRef = useRef<number | null>(null);
  const pillScrubLastHoveredIndexRef = useRef<number | null>(null);
  const mainSwipeRef = useRef<{
    pointerId: number;
    startX: number;
    startY: number;
    lastX: number;
    lastTime: number;
    velocityX: number;
    startTabIndex: number;
    lastLiveHoveredIndex: number;
    viewportWidth: number;
    locked: boolean;
    aborted: boolean;
    effectiveDelta: number;
    continuousPagePos: number;
  } | null>(null);
  const suppressNextClickAfterSwipeRef = useRef<boolean>(false);

  const cancelPendingClearStylesRaf = () => {
    if (pendingClearStylesRafRef.current !== null) {
      cancelAnimationFrame(pendingClearStylesRafRef.current);
      pendingClearStylesRafRef.current = null;
    }
  };

  const clearInlinePanelSwipeStyles = () => {
    const activeIdx = tabOrder.indexOf(currentTargetTabRef.current);
    for (let i = 0; i < tabOrder.length; i++) {
      const panel = tabPanelRefs.current[i];
      if (!panel) continue;
      panel.style.transition = 'none';
      if (i !== activeIdx) {
        panel.style.opacity = '0';
        panel.style.visibility = 'hidden';
      }
      panel.style.transform = '';
      panel.style.opacity = '';
      panel.style.visibility = '';
      panel.style.zIndex = '';
      delete panel.dataset.swiping;
      delete panel.dataset.scrubbing;
      void panel.offsetWidth;
      panel.style.transition = '';
    }
  };

  const scheduleClearInlinePanelSwipeStyles = () => {
    cancelPendingClearStylesRaf();
    pendingClearStylesRafRef.current = requestAnimationFrame(() => {
      pendingClearStylesRafRef.current = null;
      if (
        tapSlideRafRef.current === null &&
        pillScrubRafRef.current === null &&
        swipeSettleRafRef.current === null &&
        !mainSwipeRef.current?.locked &&
        pillScrubCurrentPosRef.current === null
      ) {
        clearInlinePanelSwipeStyles();
      }
    });
  };

  useEffect(() => {
    currentTargetTabRef.current = activeTab;
    if (
      tapSlideRafRef.current === null &&
      pillScrubRafRef.current === null &&
      swipeSettleRafRef.current === null &&
      !mainSwipeRef.current?.locked &&
      pillScrubCurrentPosRef.current === null
    ) {
      scheduleClearInlinePanelSwipeStyles();
    }
  }, [activeTab]);

  const applyInteractivePanelTransforms = (
    continuousPagePos: number,
    viewportWidth: number,
    straightSlide: boolean = false
  ) => {
    const width = Math.max(1, viewportWidth);
    for (let i = 0; i < tabOrder.length; i++) {
      const panel = tabPanelRefs.current[i];
      if (!panel) continue;
      const offsetPages = i - continuousPagePos;
      if (Math.abs(offsetPages) < 1.02) {
        const tx = offsetPages * width;
        panel.style.transition = 'none';
        panel.style.visibility = 'visible';
        panel.style.opacity = '1';
        if (straightSlide) {
          panel.style.transform = `translate3d(${tx.toFixed(1)}px, 0, 0)`;
          panel.dataset.scrubbing = 'true';
        } else {
          const s = 1 - 0.014 * Math.min(1, Math.abs(offsetPages));
          panel.style.transform = `translate3d(${tx.toFixed(1)}px, 0, 0) scale(${s.toFixed(4)})`;
          delete panel.dataset.scrubbing;
        }
        panel.style.zIndex = Math.abs(offsetPages) < 0.5 ? '11' : '10';
        panel.dataset.swiping = 'true';
      } else {
        panel.style.transition = 'none';
        panel.style.visibility = 'hidden';
        panel.style.opacity = '0';
        panel.style.transform = `translate3d(${(offsetPages > 0 ? width : -width).toFixed(1)}px, 0, 0)`;
        panel.style.zIndex = '0';
        delete panel.dataset.swiping;
        delete panel.dataset.scrubbing;
      }
    }
  };

  const handlePillScrub = (pos: number | null, releaseTargetIndex?: number) => {
    const getWidth = () =>
      mainContainerRef.current?.clientWidth ||
      (typeof window !== 'undefined' ? window.innerWidth : 1024);

    cancelPendingClearStylesRaf();
    if (pos !== null) {
      if (swipeSettleRafRef.current !== null) {
        cancelAnimationFrame(swipeSettleRafRef.current);
        swipeSettleRafRef.current = null;
      }
      if (tapSlideRafRef.current !== null) {
        cancelAnimationFrame(tapSlideRafRef.current);
        tapSlideRafRef.current = null;
      }
      clearAllTabExitTimers();
      if (exitingTabs.length > 0) {
        setExitingTabs([]);
      }
      if (!secondaryTabsReady) {
        setSecondaryTabsReady(true);
      }

      const clampedPos = Math.max(0, Math.min(tabOrder.length - 1, pos));
      const hoveredIdx = Math.max(0, Math.min(tabOrder.length - 1, Math.round(clampedPos)));
      if (pillScrubCurrentPosRef.current === null) {
        const resumePos =
          tapSlideCurrentPosRef.current ??
          swipeSettleCurrentPosRef.current ??
          tabOrder.indexOf(currentTargetTabRef.current);
        tapSlideCurrentPosRef.current = null;
        swipeSettleCurrentPosRef.current = null;
        pillScrubCurrentPosRef.current = resumePos;
        pillScrubTargetPosRef.current = resumePos;
        pillScrubLastHoveredIndexRef.current = Math.round(resumePos);
        applyInteractivePanelTransforms(resumePos, getWidth(), true);
      }

      if (hoveredIdx !== pillScrubLastHoveredIndexRef.current) {
        const startPos = pillScrubCurrentPosRef.current;
        pillScrubLastHoveredIndexRef.current = hoveredIdx;
        pillScrubTargetPosRef.current = hoveredIdx;
        setSelectedNoteIds([]);
        setExitingTabs([]);
        currentTargetTabRef.current = tabOrder[hoveredIdx];
        setActiveTab(tabOrder[hoveredIdx]);

        if (pillScrubRafRef.current !== null) {
          cancelAnimationFrame(pillScrubRafRef.current);
        }
        const dist = Math.abs(hoveredIdx - startPos);
        const durationMs = computePillHoldSlideDurationMs(dist);
        const startTime = performance.now();
        const width = getWidth();

        const stepSnapSlide = (now: number) => {
          const t = Math.min(1, (now - startTime) / durationMs);
          const next = computePillHoldSlidePosition(startPos, hoveredIdx, t);
          pillScrubCurrentPosRef.current = next;
          applyInteractivePanelTransforms(next, width, true);
          if (t < 1) {
            pillScrubRafRef.current = requestAnimationFrame(stepSnapSlide);
          } else {
            pillScrubCurrentPosRef.current = hoveredIdx;
            applyInteractivePanelTransforms(hoveredIdx, width, true);
            pillScrubRafRef.current = null;
          }
        };
        pillScrubRafRef.current = requestAnimationFrame(stepSnapSlide);
      }
      return;
    }

    // Release from hold-drag scrubbing: finish any in-flight snappy slide straight to landedIndex
    if (pillScrubRafRef.current !== null) {
      cancelAnimationFrame(pillScrubRafRef.current);
      pillScrubRafRef.current = null;
    }
    const targetIdx =
      typeof releaseTargetIndex === 'number'
        ? Math.max(0, Math.min(tabOrder.length - 1, releaseTargetIndex))
        : tabOrder.indexOf(currentTargetTabRef.current);
    const startPos = pillScrubCurrentPosRef.current ?? tabOrder.indexOf(currentTargetTabRef.current);
    pillScrubCurrentPosRef.current = null;
    pillScrubTargetPosRef.current = null;
    pillScrubLastHoveredIndexRef.current = null;
    clearAllTabExitTimers();
    setExitingTabs([]);
    if (tabOrder[targetIdx] !== currentTargetTabRef.current || targetIdx !== activeTabIndex) {
      setSelectedNoteIds([]);
      currentTargetTabRef.current = tabOrder[targetIdx];
      setActiveTab(tabOrder[targetIdx]);
    }

    const remaining = Math.abs(targetIdx - startPos);
    if (remaining < 0.003) {
      applyInteractivePanelTransforms(targetIdx, getWidth(), true);
      scheduleClearInlinePanelSwipeStyles();
      return;
    }

    const durationMs = computePillHoldSettleDurationMs(remaining);
    const startTime = performance.now();
    const width = getWidth();

    if (swipeSettleRafRef.current !== null) {
      cancelAnimationFrame(swipeSettleRafRef.current);
    }

    const tickPillSettle = (now: number) => {
      const t = Math.min(1, (now - startTime) / durationMs);
      const nextPos = computePillHoldSlidePosition(startPos, targetIdx, t);
      swipeSettleCurrentPosRef.current = nextPos;
      applyInteractivePanelTransforms(nextPos, width, true);
      if (t < 1) {
        swipeSettleRafRef.current = requestAnimationFrame(tickPillSettle);
      } else {
        swipeSettleRafRef.current = null;
        swipeSettleCurrentPosRef.current = null;
        scheduleClearInlinePanelSwipeStyles();
      }
    };
    swipeSettleRafRef.current = requestAnimationFrame(tickPillSettle);
  };

  useEffect(() => {
    return () => {
      cancelPendingClearStylesRaf();
      if (swipeSettleRafRef.current !== null) {
        cancelAnimationFrame(swipeSettleRafRef.current);
      }
      if (tapSlideRafRef.current !== null) {
        cancelAnimationFrame(tapSlideRafRef.current);
      }
      if (pillScrubRafRef.current !== null) {
        cancelAnimationFrame(pillScrubRafRef.current);
      }
    };
  }, []);

  const isTargetInsideSwipeExcludedElement = (target: EventTarget | null): boolean => {
    let el = target as HTMLElement | null;
    while (el && el !== document.body) {
      const tag = el.tagName;
      if (
        tag === 'INPUT' ||
        tag === 'TEXTAREA' ||
        tag === 'SELECT' ||
        el.isContentEditable ||
        el.getAttribute('data-no-tab-swipe') === 'true'
      ) {
        return true;
      }
      if (el.scrollWidth > el.clientWidth + 6) {
        const style = window.getComputedStyle(el);
        if (style.overflowX === 'auto' || style.overflowX === 'scroll') {
          return true;
        }
      }
      el = el.parentElement;
    }
    return false;
  };

  const pullUnlockRef = useRef<{
    id: number | 'touch';
    startX: number;
    startY: number;
    active: boolean;
    pullDistancePx: number;
    contentOffsetPx: number;
    isArmed: boolean;
  } | null>(null);

  const isTargetInsidePullExcludedElement = (target: EventTarget | null): boolean => {
    let el = target as HTMLElement | null;
    while (el && el !== document.body) {
      const tag = el.tagName;
      if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT' || el.isContentEditable) {
        return true;
      }
      el = el.parentElement;
    }
    return false;
  };

  const unlockHiddenSpaceWithNativeDeviceLock = async () => {
    const result = await verifyHiddenSpaceNativeLock();
    if (result.success) {
      setSelectedNoteIds([]);
      setIsHiddenSpaceOpen(true);
    }
  };

  const beginPullToUnlock = (id: number | 'touch', clientX: number, clientY: number, target: EventTarget | null) => {
    if (
      activeTab !== 'notes' ||
      isHiddenSpaceOpen ||
      selectedNoteIds.length > 0 ||
      activeNote !== null ||
      isWelcomeOpen ||
      isWhatsNewOpen ||
      editingDetailsNote !== null ||
      showBatchTagModal ||
      showBatchDeleteConfirm ||
      notesToShare.length > 0 ||
      (typeof window !== 'undefined' && window.scrollY > 2) ||
      isTargetInsidePullExcludedElement(target)
    ) {
      pullUnlockRef.current = null;
      return;
    }
    pullUnlockRef.current = {
      id,
      startX: clientX,
      startY: clientY,
      active: false,
      pullDistancePx: 0,
      contentOffsetPx: 0,
      isArmed: false,
    };
  };

  const movePullToUnlock = (id: number | 'touch', clientX: number, clientY: number) => {
    const pull = pullUnlockRef.current;
    if (!pull || pull.id !== id) return;
    if (activeTab !== 'notes' || isHiddenSpaceOpen || selectedNoteIds.length > 0 || activeNote !== null) {
      pullUnlockRef.current = null;
      setHiddenPullState({
        pullDistancePx: 0,
        contentOffsetPx: 0,
        progress: 0,
        isArmed: false,
        visible: false,
        isPulling: false,
        wasUnlocked: false,
      });
      return;
    }
    const dx = clientX - pull.startX;
    const dy = clientY - pull.startY;
    if (!pull.active) {
      if (dy < -10 || (Math.abs(dx) > 10 && Math.abs(dx) >= Math.max(0, dy))) {
        pullUnlockRef.current = null;
        return;
      }
      if (dy > 14 && dy > Math.abs(dx) * 1.25 && (typeof window === 'undefined' || window.scrollY <= 2)) {
        pull.active = true;
        if (typeof window !== 'undefined' && typeof window.getSelection === 'function') {
          try {
            window.getSelection()?.removeAllRanges();
          } catch {
            // ignore
          }
        }
        if (mainSwipeRef.current && !mainSwipeRef.current.locked) {
          mainSwipeRef.current.aborted = true;
        }
      } else {
        return;
      }
    }
    const nextProgress = computePullToUnlockProgress(dy);
    pull.pullDistancePx = nextProgress.pullDistancePx;
    pull.contentOffsetPx = nextProgress.contentOffsetPx;
    pull.isArmed = nextProgress.isArmed;
    setHiddenPullState({
      pullDistancePx: nextProgress.pullDistancePx,
      contentOffsetPx: nextProgress.contentOffsetPx,
      progress: nextProgress.progress,
      isArmed: nextProgress.isArmed,
      visible: nextProgress.showLockIcon,
      isPulling: true,
      wasUnlocked: false,
    });
  };

  const endPullToUnlock = (id: number | 'touch', cancelled: boolean = false) => {
    const pull = pullUnlockRef.current;
    if (!pull || pull.id !== id) return;
    pullUnlockRef.current = null;
    const wasPullActive = pull.active;
    const shouldUnlock = !cancelled && pull.active && pull.isArmed;
    setHiddenPullState({
      pullDistancePx: 0,
      contentOffsetPx: 0,
      progress: 0,
      isArmed: false,
      visible: false,
      isPulling: false,
      wasUnlocked: shouldUnlock,
    });
    if (wasPullActive) {
      suppressNextClickAfterSwipeRef.current = true;
      window.setTimeout(() => {
        suppressNextClickAfterSwipeRef.current = false;
      }, 180);
    }
    if (shouldUnlock) {
      if (isHapticsEnabled && typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function') {
        try {
          navigator.vibrate(35);
        } catch {
          // ignore
        }
      }
      void unlockHiddenSpaceWithNativeDeviceLock();
    }
  };

  const handleMainPointerDown = (e: React.PointerEvent<HTMLElement>) => {
    if (e.button === 0) {
      beginPullToUnlock(e.pointerId, e.clientX, e.clientY, e.target);
    }
    if (
      e.button !== 0 ||
      selectedNoteIds.length > 0 ||
      activeNote !== null ||
      isWelcomeOpen ||
      isWhatsNewOpen ||
      editingDetailsNote !== null ||
      showBatchTagModal ||
      showBatchDeleteConfirm ||
      notesToShare.length > 0 ||
      isTargetInsideSwipeExcludedElement(e.target)
    ) {
      mainSwipeRef.current = null;
      return;
    }
    const viewportWidth = e.currentTarget.clientWidth || (typeof window !== 'undefined' ? window.innerWidth : 400);
    // Respect system edge-back gesture zones
    if (e.clientX <= 28 || e.clientX >= (typeof window !== 'undefined' ? window.innerWidth : viewportWidth) - 28) {
      mainSwipeRef.current = null;
      return;
    }
    cancelPendingClearStylesRaf();
    if (swipeSettleRafRef.current !== null) {
      cancelAnimationFrame(swipeSettleRafRef.current);
      swipeSettleRafRef.current = null;
      swipeSettleCurrentPosRef.current = null;
      clearInlinePanelSwipeStyles();
      liquidNavbarSwipeSyncRef.current?.(null);
    }
    if (tapSlideRafRef.current !== null) {
      cancelAnimationFrame(tapSlideRafRef.current);
      tapSlideRafRef.current = null;
      tapSlideCurrentPosRef.current = null;
      clearInlinePanelSwipeStyles();
    }
    mainSwipeRef.current = {
      pointerId: e.pointerId,
      startX: e.clientX,
      startY: e.clientY,
      lastX: e.clientX,
      lastTime: performance.now(),
      velocityX: 0,
      startTabIndex: activeTabIndex,
      lastLiveHoveredIndex: activeTabIndex,
      viewportWidth,
      locked: false,
      aborted: false,
      effectiveDelta: 0,
      continuousPagePos: activeTabIndex,
    };
  };

  const handleMainPointerMove = (e: React.PointerEvent<HTMLElement>) => {
    const wasPullActive = pullUnlockRef.current?.active === true;
    movePullToUnlock(e.pointerId, e.clientX, e.clientY);
    if (!wasPullActive && pullUnlockRef.current?.active === true) {
      try {
        e.currentTarget.setPointerCapture(e.pointerId);
      } catch {
        // ignore synthetic pointer capture errors
      }
    }
    const swipe = mainSwipeRef.current;
    if (!swipe || swipe.pointerId !== e.pointerId || swipe.aborted) return;
    if (selectedNoteIds.length > 0 || activeNote !== null) {
      swipe.aborted = true;
      if (swipe.locked) {
        clearInlinePanelSwipeStyles();
        liquidNavbarSwipeSyncRef.current?.(null);
      }
      return;
    }

    const totalDx = e.clientX - swipe.startX;
    const totalDy = e.clientY - swipe.startY;
    const now = performance.now();
    const dt = Math.max(1, now - swipe.lastTime);
    const stepDx = e.clientX - swipe.lastX;
    if (Math.abs(stepDx) > 0.25) {
      const instantVel = (stepDx / dt) * 1000;
      swipe.velocityX = swipe.velocityX * 0.45 + instantVel * 0.55;
    }
    swipe.lastX = e.clientX;
    swipe.lastTime = now;

    if (!swipe.locked) {
      if (Math.abs(totalDy) > 10 && Math.abs(totalDy) > Math.abs(totalDx) * 1.15) {
        swipe.aborted = true;
        return;
      }
      if (Math.abs(totalDx) > 10 && Math.abs(totalDx) > Math.abs(totalDy) * 1.2) {
        swipe.locked = true;
        try {
          e.currentTarget.setPointerCapture(e.pointerId);
        } catch {
          // ignore synthetic pointer capture errors
        }
        if (!secondaryTabsReady) {
          setSecondaryTabsReady(true);
        }
        try {
          window.getSelection()?.removeAllRanges();
        } catch {
          // ignore selection clear errors
        }
      } else {
        return;
      }
    }

    const progress = computeInteractiveTabSwipeProgress({
      currentIndex: swipe.startTabIndex,
      tabCount: tabOrder.length,
      dragOffsetPx: totalDx,
      viewportWidth: swipe.viewportWidth,
    });
    swipe.effectiveDelta = progress.effectiveDelta;
    swipe.continuousPagePos = progress.continuousPagePos;

    applyInteractivePanelTransforms(progress.continuousPagePos, swipe.viewportWidth);
    liquidNavbarSwipeSyncRef.current?.(progress.pillPosition);

    // Live-activate the hovered menu even BEFORE releasing finger so header, FAB, and page are already loaded
    if (progress.hoveredTabIndex !== swipe.lastLiveHoveredIndex) {
      swipe.lastLiveHoveredIndex = progress.hoveredTabIndex;
      setExitingTabs([]);
      currentTargetTabRef.current = tabOrder[progress.hoveredTabIndex];
      setActiveTab(tabOrder[progress.hoveredTabIndex]);
    }
  };

  const finishInteractiveMainSwipe = (e?: React.PointerEvent<HTMLElement>, cancelled: boolean = false) => {
    const swipe = mainSwipeRef.current;
    mainSwipeRef.current = null;
    if (!swipe || (e && swipe.pointerId !== e.pointerId)) {
      return;
    }
    if (!swipe.locked) {
      return;
    }

    suppressNextClickAfterSwipeRef.current = true;
    window.setTimeout(() => {
      suppressNextClickAfterSwipeRef.current = false;
    }, 180);

    const targetIdx =
      cancelled || swipe.aborted || selectedNoteIds.length > 0 || activeNote !== null
        ? swipe.startTabIndex
        : resolveInteractiveSwipeTarget({
            currentIndex: swipe.startTabIndex,
            tabCount: tabOrder.length,
            effectiveDelta: swipe.effectiveDelta,
            velocityPxPerSec: swipe.velocityX,
          });

    const startPos = swipe.continuousPagePos;
    const endPos = targetIdx;
    const remaining = Math.min(1, Math.abs(endPos - startPos));
    const durationMs = Math.round(185 + remaining * 145);
    const startTime = performance.now();

    if (swipeSettleRafRef.current !== null) {
      cancelAnimationFrame(swipeSettleRafRef.current);
    }

    if (targetIdx !== swipe.lastLiveHoveredIndex) {
      setSelectedNoteIds([]);
      setExitingTabs([]);
      currentTargetTabRef.current = tabOrder[targetIdx];
      setActiveTab(tabOrder[targetIdx]);
    }
    liquidNavbarSwipeSyncRef.current?.(null, targetIdx);

    const tickSettle = (now: number) => {
      const t = Math.min(1, (now - startTime) / durationMs);
      // Smooth arrival ease-out with a gentler ending deceleration matching smoothMenuEasing
      const eased = 1 - Math.pow(1 - t, 2.2);
      const pos = startPos + (endPos - startPos) * eased;
      swipeSettleCurrentPosRef.current = pos;
      applyInteractivePanelTransforms(pos, swipe.viewportWidth);

      if (t < 1) {
        swipeSettleRafRef.current = requestAnimationFrame(tickSettle);
      } else {
        swipeSettleRafRef.current = null;
        swipeSettleCurrentPosRef.current = null;
        scheduleClearInlinePanelSwipeStyles();
      }
    };

    swipeSettleRafRef.current = requestAnimationFrame(tickSettle);
  };

  const handleMainPointerUp = (e: React.PointerEvent<HTMLElement>) => {
    endPullToUnlock(e.pointerId, false);
    finishInteractiveMainSwipe(e, false);
  };

  const handleMainPointerCancel = (e: React.PointerEvent<HTMLElement>) => {
    endPullToUnlock(e.pointerId, true);
    finishInteractiveMainSwipe(e, true);
  };

  const handleMainClickCapture = (e: React.MouseEvent<HTMLElement>) => {
    if (suppressNextClickAfterSwipeRef.current) {
      suppressNextClickAfterSwipeRef.current = false;
      e.stopPropagation();
      e.preventDefault();
    }
  };

  const getTabPanelClassName = (tab: ActiveTab) => {
    const base =
      'w-full transition-[opacity,transform] will-change-[transform,opacity]';
    if (activeTab === tab) {
      return `${base} relative duration-[225ms] ease-[cubic-bezier(0.25,0.46,0.45,0.94)] opacity-100 translate-x-0 scale-100 pointer-events-auto visible z-10`;
    }
    const idx = tabOrder.indexOf(tab);
    const offsetClass = idx < activeTabIndex ? '-translate-x-7' : 'translate-x-7';
    const isExiting = exitingTabs.includes(tab);
    const exitingOrder = exitingTabs.indexOf(tab);
    const EXIT_Z_CLASSES = ['z-[4]', 'z-[5]', 'z-[6]', 'z-[7]'] as const;
    const zClass = isExiting
      ? EXIT_Z_CLASSES[Math.min(EXIT_Z_CLASSES.length - 1, Math.max(0, exitingOrder))]
      : 'z-0';
    const visibilityClass = isExiting ? `visible scale-[0.986] ${zClass}` : 'invisible scale-[0.982] z-0';
    return `${base} duration-[175ms] ease-[cubic-bezier(0.25,0.46,0.45,0.94)] absolute top-4 left-3 right-3 sm:left-6 sm:right-6 max-h-[85vh] overflow-hidden opacity-0 ${offsetClass} pointer-events-none ${visibilityClass}`;
  };

  // Custom user tags - starts completely empty in the base app
  const [customCategories, setCustomCategories] = useState<string[]>(() => {
    try {
      const stored = localStorage.getItem('aurora_user_tags_v2');
      if (stored) return JSON.parse(stored);
    } catch {
      // fallback
    }
    return [];
  });

  // Mandatory Always-On Room Database & Private External Storage Encryption
  const isDbEncryptionEnabled = true;
  const [lastCleanupSummary, setLastCleanupSummary] = useState<string | null>(null);

  // Notes state - transparently decrypts Room DB storage
  const [notes, setNotes] = useState<Note[]>(() => {
    try {
      localStorage.setItem(STORAGE_DB_ENCRYPTED_KEY, 'true');
      const stored = localStorage.getItem(STORAGE_NOTES_KEY);
      if (stored) {
        const plainJson = stored.startsWith(ENC_STORAGE_PREFIX)
          ? decryptStoragePayload(stored)
          : stored;
        return JSON.parse(plainJson);
      }
    } catch (e) {
      console.warn('Could not read notes from localStorage', e);
    }
    return [];
  });

  // Active, Archived, Trashed, and Hidden Space note partitions (strict isolation)
  const activeNotes = useMemo(() => filterRegularActiveNotes(notes), [notes]);
  const archivedNotes = useMemo(
    () => notes.filter((n) => !n.isDeleted && !n.isHidden && n.isArchived),
    [notes]
  );
  const trashedNotes = useMemo(() => notes.filter((n) => n.isDeleted && !n.isHidden), [notes]);
  const hiddenNotes = useMemo(() => filterHiddenNotes(notes), [notes]);

  // Hidden Space (Private Second Space) state
  const [isHiddenSpaceOpen, setIsHiddenSpaceOpen] = useState(false);
  const [hiddenSearchQuery, setHiddenSearchQuery] = useState('');
  const [selectedHiddenCategory, setSelectedHiddenCategory] = useState('All');
  const [hiddenCustomTags, setHiddenCustomTags] = useState<string[]>(() => {
    try {
      const stored = localStorage.getItem('aurora_hidden_tags_v1');
      if (stored) {
        const plain = stored.startsWith(ENC_STORAGE_PREFIX)
          ? decryptStoragePayload(stored)
          : stored;
        return JSON.parse(plain);
      }
    } catch {
      // ignore
    }
    return [];
  });
  const [hiddenSelectedIds, setHiddenSelectedIds] = useState<string[]>([]);
  const [hiddenPullState, setHiddenPullState] = useState({
    pullDistancePx: 0,
    contentOffsetPx: 0,
    progress: 0,
    isArmed: false,
    visible: false,
    isPulling: false,
    wasUnlocked: false,
  });

  // Viewport layout mode (horizontal phone -> Tablet UI with left tag rail & compact chrome)
  const [viewportSize, setViewportSize] = useState(() => ({
    width: typeof window !== 'undefined' ? window.innerWidth : 1024,
    height: typeof window !== 'undefined' ? window.innerHeight : 768,
  }));

  useEffect(() => {
    const handleResize = () => {
      setViewportSize({
        width: window.innerWidth,
        height: window.innerHeight,
      });
    };
    window.addEventListener('resize', handleResize);
    return () => window.removeEventListener('resize', handleResize);
  }, []);

  const layoutMode = useMemo(
    () => computeViewportLayoutMode(viewportSize.width, viewportSize.height),
    [viewportSize.width, viewportSize.height]
  );

  // UI States
  const [isTagsRailExpanded, setIsTagsRailExpanded] = useState<boolean>(() =>
    loadTagsRailExpandedState(typeof localStorage !== 'undefined' ? localStorage : null)
  );
  const handleSetTagsRailExpanded = (expanded: boolean) => {
    setIsTagsRailExpanded(expanded);
    saveTagsRailExpandedState(
      expanded,
      typeof localStorage !== 'undefined' ? localStorage : null
    );
  };
  const tagRailVisibility = useMemo(
    () => computeTagRailVisibility(layoutMode, isTagsRailExpanded),
    [layoutMode, isTagsRailExpanded]
  );
  const [searchQuery, setSearchQuery] = useState('');
  const [selectedCategory, setSelectedCategory] = useState<string>('All');
  const [reminderFilter, setReminderFilter] = useState<ReminderFilterMode>('all');
  const [reminderClock, setReminderClock] = useState<number>(() => Date.now());
  const firedAlertKeysRef = useRef<Set<string>>(new Set());
  const [dismissedAlertKeys, setDismissedAlertKeys] = useState<string[]>([]);
  const [selectedArchiveCategory, setSelectedArchiveCategory] = useState<string>('All');
  const [isGridView, setIsGridView] = useState(true);
  const [sortOption, setSortOption] = useState<NoteSortOption>(() => {
    try {
      return normalizeNoteSortOption(localStorage.getItem(STORAGE_SORT_KEY));
    } catch {
      return 'manual';
    }
  });
  const handleSelectSortOption = (option: NoteSortOption) => {
    setSortOption(option);
    try {
      localStorage.setItem(STORAGE_SORT_KEY, option);
    } catch {
      // ignore
    }
  };
  const [pendingUndo, setPendingUndo] = useState<PendingUndoState | null>(null);
  const undoTimerRef = useRef<number | null>(null);
  const pushUndoSnapshot = (
    kind: UndoActionKind,
    affectedNotes: Note[],
    previousCategories: string[],
    previousSelectedCategory: string,
    isHiddenAction: boolean = false
  ) => {
    if (affectedNotes.length === 0) return;
    if (undoTimerRef.current !== null) {
      window.clearTimeout(undoTimerRef.current);
    }
    const snapshot: PendingUndoState = {
      id: Date.now() + Math.floor(Math.random() * 1000),
      kind,
      message: formatUndoActionMessage(kind, affectedNotes.length, isHiddenAction),
      previousNotes: affectedNotes.map((n) => ({ ...n })),
      previousCategories: [...previousCategories],
      previousSelectedCategory,
    };
    setPendingUndo(snapshot);
    undoTimerRef.current = window.setTimeout(() => {
      setPendingUndo((prev) => (prev && prev.id === snapshot.id ? null : prev));
      undoTimerRef.current = null;
    }, 5200);
  };
  const handleUndoPendingAction = () => {
    if (!pendingUndo) return;
    if (undoTimerRef.current !== null) {
      window.clearTimeout(undoTimerRef.current);
      undoTimerRef.current = null;
    }
    const restoreMap = new Map(pendingUndo.previousNotes.map((n) => [n.id, n]));
    setNotes((prevNotes) =>
      prevNotes.map((n) => restoreMap.get(n.id) ?? n)
    );
    if (pendingUndo.kind === 'archive') {
      setCustomCategories(pendingUndo.previousCategories);
      try {
        localStorage.setItem('aurora_user_tags_v2', JSON.stringify(pendingUndo.previousCategories));
      } catch {
        // ignore
      }
      setSelectedCategory(pendingUndo.previousSelectedCategory);
    }
    setPendingUndo(null);
  };
  useEffect(() => {
    return () => {
      if (undoTimerRef.current !== null) {
        window.clearTimeout(undoTimerRef.current);
      }
    };
  }, []);
  const [activeNote, setActiveNote] = useState<Note | null>(null);
  const [selectedNoteIds, setSelectedNoteIds] = useState<string[]>([]);
  const [notesToShare, setNotesToShare] = useState<Note[]>([]);
  const [showBatchDeleteConfirm, setShowBatchDeleteConfirm] = useState(false);
  const [showBatchTagModal, setShowBatchTagModal] = useState(false);
  const [batchTagInput, setBatchTagInput] = useState('');
  const [batchSelectedTags, setBatchSelectedTags] = useState<string[]>([]);

  // Edit Note Details Modal state (opened when long-pressing notes in the main menu)
  const [editingDetailsNote, setEditingDetailsNote] = useState<Note | null>(null);

  // Back gesture / browser Back / Escape exits Hidden Space cleanly when no overlay modal is active
  const hasHiddenOverlayModalOpen = Boolean(
    activeNote ||
      editingDetailsNote ||
      showBatchTagModal ||
      showBatchDeleteConfirm ||
      notesToShare.length > 0
  );
  const hiddenOverlayOpenRef = useRef(hasHiddenOverlayModalOpen);
  hiddenOverlayOpenRef.current = hasHiddenOverlayModalOpen;
  const hiddenSelectionCountRef = useRef(0);
  hiddenSelectionCountRef.current = hiddenSelectedIds.length;

  useEffect(() => {
    if (!isHiddenSpaceOpen) return;

    if (!hasHiddenOverlayModalOpen && window.history.state?.auroraHiddenSpace !== true) {
      window.history.pushState({ auroraHiddenSpace: true }, '');
    }

    const exitHiddenSpace = () => {
      setIsHiddenSpaceOpen(false);
      setHiddenSelectedIds([]);
      setHiddenSearchQuery('');
    };

    const handlePopState = () => {
      if (hiddenOverlayOpenRef.current) return;
      exitHiddenSpace();
    };

    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && !hiddenOverlayOpenRef.current && hiddenSelectionCountRef.current === 0) {
        exitHiddenSpace();
      }
    };

    window.addEventListener('popstate', handlePopState);
    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.removeEventListener('popstate', handlePopState);
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [isHiddenSpaceOpen, hasHiddenOverlayModalOpen]);
  const [detailsTitle, setDetailsTitle] = useState('');
  const [detailsCategory, setDetailsCategory] = useState('General');
  const [detailsTags, setDetailsTags] = useState<string[]>([]);
  const [detailsNewTagInput, setDetailsNewTagInput] = useState('');
  const [detailsIsPinned, setDetailsIsPinned] = useState(false);

  const openEditNoteDetailsModal = (targetNote: Note) => {
    setEditingDetailsNote(targetNote);
    setDetailsTitle(targetNote.title || '');
    setDetailsCategory(targetNote.category || targetNote.tags?.[0] || 'General');
    setDetailsTags(targetNote.tags || []);
    setDetailsNewTagInput('');
    setDetailsIsPinned(Boolean(targetNote.isPinned));
  };

  const handleAddDetailsTag = (e?: React.KeyboardEvent | React.MouseEvent) => {
    if (e) e.preventDefault();
    const clean = detailsNewTagInput.trim().replace(/^#/, '').trim();
    if (clean && !detailsTags.some((t) => t.toLowerCase() === clean.toLowerCase())) {
      setDetailsTags((prev) => [...prev, clean]);
      if (editingDetailsNote?.isHidden) {
        handleAddHiddenTag(clean);
      } else {
        handleAddCategory(clean);
      }
      setDetailsNewTagInput('');
    }
  };

  const handleRemoveDetailsTag = (tagToRemove: string) => {
    setDetailsTags((prev) => prev.filter((t) => t !== tagToRemove));
  };

  const handleSaveEditedNoteDetails = () => {
    if (!editingDetailsNote) return;
    const cleanTitle = detailsTitle.trim() || 'Untitled Note';
    const nextCategory =
      detailsCategory === 'General' && detailsTags.length > 0 ? detailsTags[0] : detailsCategory;
    const hasNonPinChanges =
      cleanTitle !== editingDetailsNote.title ||
      nextCategory !== editingDetailsNote.category ||
      JSON.stringify(detailsTags) !== JSON.stringify(editingDetailsNote.tags || []);
    const updatedNote: Note = {
      ...editingDetailsNote,
      title: cleanTitle,
      category: nextCategory,
      tags: detailsTags,
      isPinned: detailsIsPinned,
      updatedAt: hasNonPinChanges ? Date.now() : editingDetailsNote.updatedAt,
    };
    detailsTags.forEach((t) => {
      if (updatedNote.isHidden) {
        handleAddHiddenTag(t);
      } else {
        handleAddCategory(t);
      }
    });
    handleSaveActiveNote(updatedNote);
    setEditingDetailsNote(null);
    setSelectedNoteIds([]);
    setHiddenSelectedIds([]);
  };

  // Ref & origin coordinates for the circular + Create Note button reveal animation
  const fabButtonRef = useRef<HTMLButtonElement | null>(null);
  const [editorRevealOrigin, setEditorRevealOrigin] = useState<{
    x: number;
    y: number;
    radius: number;
  } | null>(null);

  // Track the most recently pinned note id to animate only its move to top
  const [lastPinnedId, setLastPinnedId] = useState<string | null>(null);

  // Welcome tour modal on first launch
  const [isWelcomeOpen, setIsWelcomeOpen] = useState(() => {
    try {
      return localStorage.getItem(STORAGE_WELCOME_KEY) !== 'true';
    } catch {
      return false;
    }
  });

  // What's New modal only opens manually from Settings -> Help (never auto-pops after updates)
  const [isWhatsNewOpen, setIsWhatsNewOpen] = useState(false);

  const handleCloseWelcome = () => {
    setIsWelcomeOpen(false);
    try {
      localStorage.setItem(STORAGE_WELCOME_KEY, 'true');
    } catch (e) {
      console.warn('Failed to save welcome state', e);
    }
  };

  const handleCloseWhatsNew = () => {
    setIsWhatsNewOpen(false);
    try {
      localStorage.setItem(STORAGE_WHATS_NEW_KEY, getAppVersion());
    } catch (e) {
      console.warn('Failed to save whats new state', e);
    }
  };

  // Synchronize version indicator with latest GitHub release from pushes without auto-opening What's New
  useEffect(() => {
    syncVersionWithGitHubReleases();
  }, []);

  // Apply theme to document element
  useEffect(() => {
    const root = document.documentElement;
    const applyTheme = () => {
      if (theme === 'dark') {
        root.classList.add('dark');
      } else if (theme === 'light') {
        root.classList.remove('dark');
      } else {
        const isDark = window.matchMedia('(prefers-color-scheme: dark)').matches;
        if (isDark) {
          root.classList.add('dark');
        } else {
          root.classList.remove('dark');
        }
      }
    };

    applyTheme();

    if (theme === 'system') {
      const mediaQuery = window.matchMedia('(prefers-color-scheme: dark)');
      const listener = () => applyTheme();
      mediaQuery.addEventListener('change', listener);
      return () => mediaQuery.removeEventListener('change', listener);
    }
  }, [theme]);

  // Pending launcher shortcut (`/?action=create_note` / `/?action=create_handwriting_note`) or `.md` file open request
  const pendingLaunchActionRef = useRef<'create_note' | 'create_handwriting_note' | null>(null);

  const importMarkdownContent = (rawMarkdown: string, fileName?: string) => {
    const draft = parseMarkdownToNoteDraft(rawMarkdown, fileName);
    const now = Date.now();
    const importedNote: Note = {
      id: 'note-' + now + '-' + Math.random().toString(36).substring(2, 6),
      title: draft.title,
      content: draft.content,
      checklist: draft.checklist,
      tags: draft.tags,
      category: draft.category,
      isPinned: false,
      isArchived: false,
      createdAt: now,
      updatedAt: now,
    };
    draft.tags.forEach((t) => handleAddCategory(t));
    setIsWelcomeOpen(false);
    setIsWhatsNewOpen(false);
    setActiveTab('notes');
    setSelectedNoteIds([]);
    setNotes((prev) => [importedNote, ...prev]);
    captureFabOrigin();
    setActiveNote(importedNote);
  };

  // Handle `/?action=create_note` / `/?action=create_handwriting_note` launcher shortcuts and Web File Handling API (`launchQueue`)
  useEffect(() => {
    const launchAction = parseAppLaunchAction(window.location.search);
    if (launchAction === 'create_note' || launchAction === 'create_handwriting_note') {
      try {
        const cleanUrl = window.location.pathname + window.location.hash;
        window.history.replaceState({}, '', cleanUrl || '/');
      } catch {
        // ignore history errors
      }
      if (isNativeLocked) {
        pendingLaunchActionRef.current = launchAction;
      } else {
        setIsWelcomeOpen(false);
        setIsWhatsNewOpen(false);
        setActiveTab('notes');
        setSelectedNoteIds([]);
        if (launchAction === 'create_handwriting_note') {
          handleCreateHandwritingNote();
        } else {
          handleCreateNote();
        }
      }
    }

    const winWithLaunchQueue = window as unknown as {
      launchQueue?: {
        setConsumer: (
          consumer: (launchParams: {
            files?: Array<{ getFile: () => Promise<File> }>;
          }) => void
        ) => void;
      };
    };

    if (winWithLaunchQueue.launchQueue) {
      winWithLaunchQueue.launchQueue.setConsumer(async (launchParams) => {
        const firstHandle = launchParams.files?.[0];
        if (!firstHandle) return;
        try {
          const file = await firstHandle.getFile();
          const text = await file.text();
          importMarkdownContent(text, file.name);
        } catch (err) {
          console.warn('Could not open Markdown file from launchQueue', err);
        }
      });
    }
  }, []);

  // Attempt Android native unlock automatically if enabled
  useEffect(() => {
    if (isNativeLocked) {
      handleAndroidNativeUnlock();
    }
  }, []);

  const handleAndroidNativeUnlock = async () => {
    setNativeAuthError(null);
    const result = await verifyWithAndroidNativeLock();
    if (result.success) {
      setIsNativeLocked(false);
      if (pendingLaunchActionRef.current) {
        const queuedAction = pendingLaunchActionRef.current;
        pendingLaunchActionRef.current = null;
        setIsWelcomeOpen(false);
        setIsWhatsNewOpen(false);
        setActiveTab('notes');
        if (queuedAction === 'create_handwriting_note') {
          handleCreateHandwritingNote();
        } else {
          handleCreateNote();
        }
      }
    } else {
      setNativeAuthError(result.error || 'Android native authentication required.');
    }
  };

  const handleSelectTheme = (newTheme: ThemeOption) => {
    setTheme(newTheme);
    try {
      localStorage.setItem(STORAGE_THEME_KEY, newTheme);
    } catch {
      // ignore
    }
  };



  const isInitialNotesMountRef = useRef(true);
  const lastSyncedPrivateMapRef = useRef<Map<string, string>>(new Map());
  const [secondaryTabsReady, setSecondaryTabsReady] = useState(false);

  // Warm up hidden tabs right after first paint so Frame 0 renders instantaneously
  // while keeping all 4 tabs permanently mounted afterwards for instant transitions.
  useEffect(() => {
    let timerId: number | null = null;
    const rafId = window.requestAnimationFrame(() => {
      timerId = window.setTimeout(() => {
        setSecondaryTabsReady(true);
      }, 60);
    });
    return () => {
      window.cancelAnimationFrame(rafId);
      if (timerId !== null) window.clearTimeout(timerId);
    };
  }, []);

  // Sync individual note files to private external storage & automatically clean up orphaned/temp files
  const syncNotesToPrivateExternalStorage = (
    currentNotes: Note[],
    encryptFiles: boolean,
    forceRewriteAll: boolean = false
  ) => {
    try {
      const nonDeleted = currentNotes.filter((n) => !n.isDeleted);
      const validIds = nonDeleted.map((n) => n.id);

      nonDeleted.forEach((n) => {
        const safeId = n.id.replace(/[^a-zA-Z0-9_-]/g, '_');
        const key = `${PRIVATE_EXTERNAL_FILE_PREFIX}${safeId}.json`;
        const syncSignature = `${n.updatedAt}|${normalizeNoteCardColor(n.cardColor)}|${buildReminderSignature(n)}`;
        const prevSignature = lastSyncedPrivateMapRef.current.get(n.id);
        const existingVal = !forceRewriteAll && prevSignature === syncSignature ? localStorage.getItem(key) : null;
        if (existingVal && (!encryptFiles || existingVal.startsWith('ENCv1:'))) {
          return;
        }
        const rawJson = JSON.stringify(n);
        const diskPayload = encryptFiles ? encryptStoragePayload(rawJson) : rawJson;
        localStorage.setItem(key, diskPayload);
        lastSyncedPrivateMapRef.current.set(n.id, syncSignature);
      });

      const snapshot: Record<string, string> = {};
      for (let i = 0; i < localStorage.length; i++) {
        const k = localStorage.key(i);
        if (k) {
          snapshot[k] = localStorage.getItem(k) || '';
        }
      }
      const report = cleanupOrphanedPrivateStorageEntries(snapshot, validIds);
      report.cleanedKeys.forEach((k) => localStorage.removeItem(k));
      const totalRemoved = report.orphanedRemoved + report.tempRemoved;
      if (totalRemoved > 0) {
        setLastCleanupSummary(
          `Auto-cleaned ${report.orphanedRemoved} orphaned file(s) & ${report.tempRemoved} temp file(s) (${report.freedBytes} B freed)`
        );
      }
      return report;
    } catch {
      return {
        cleanedKeys: [],
        orphanedRemoved: 0,
        tempRemoved: 0,
        remainingFileCount: 0,
        freedBytes: 0,
      };
    }
  };

  const handleCleanUpOrphanedFiles = () => {
    syncNotesToPrivateExternalStorage(notes, true, true);
  };

  // Run automatic encrypted storage sync & orphan/temp cleanup deferred off the animation frame
  useEffect(() => {
    const isFirstMount = isInitialNotesMountRef.current;
    isInitialNotesMountRef.current = false;

    const delayMs = isFirstMount ? 1200 : 0;
    const persistTimer = window.setTimeout(() => {
      if (!isFirstMount) {
        try {
          const serialized = JSON.stringify(notes);
          localStorage.setItem(STORAGE_NOTES_KEY, encryptStoragePayload(serialized));
        } catch (e) {
          console.error('Failed to save notes locally', e);
        }
      }
      syncNotesToPrivateExternalStorage(notes, true, false);
    }, delayMs);

    const onVisibilityChange = () => {
      if (document.visibilityState === 'visible') {
        syncNotesToPrivateExternalStorage(notes, true, false);
      }
    };
    document.addEventListener('visibilitychange', onVisibilityChange);
    const intervalId = window.setInterval(() => {
      if (document.visibilityState === 'visible') {
        syncNotesToPrivateExternalStorage(notes, true, false);
      }
    }, 3 * 60 * 1000);

    return () => {
      window.clearTimeout(persistTimer);
      document.removeEventListener('visibilitychange', onVisibilityChange);
      window.clearInterval(intervalId);
    };
  }, [notes]);

  const storageStats = useMemo(() => {
    const nonDeleted = notes.filter((n) => !n.isDeleted);
    if (activeTab !== 'settings' && !secondaryTabsReady) {
      return {
        directoryPath: DEVICE_PRIVATE_EXTERNAL_DIR,
        syncedFileCount: nonDeleted.length,
        orphanedFileCount: 0,
        totalBytes: 0,
      };
    }
    let totalBytes = 0;
    try {
      nonDeleted.forEach((n) => {
        const safeId = n.id.replace(/[^a-zA-Z0-9_-]/g, '_');
        const key = `${PRIVATE_EXTERNAL_FILE_PREFIX}${safeId}.json`;
        const val = localStorage.getItem(key) || JSON.stringify(n);
        totalBytes += val.length;
      });
    } catch {
      // ignore
    }
    return {
      directoryPath: DEVICE_PRIVATE_EXTERNAL_DIR,
      syncedFileCount: nonDeleted.length,
      orphanedFileCount: 0,
      totalBytes,
    };
  }, [notes, isDbEncryptionEnabled, activeTab, secondaryTabsReady]);

  // User Tags Management
  const handleAddCategory = (newCat: string) => {
    const clean = newCat.trim().replace(/^#/, '').trim();
    if (clean && clean.toLowerCase() !== 'all' && !customCategories.includes(clean)) {
      const updated = [...customCategories, clean];
      setCustomCategories(updated);
      try {
        localStorage.setItem('aurora_user_tags_v2', JSON.stringify(updated));
      } catch {
        // ignore
      }
    }
  };

  const handleRemoveCategory = (catToRemove: string) => {
    const updated = customCategories.filter((c) => c !== catToRemove);
    setCustomCategories(updated);
    try {
      localStorage.setItem('aurora_user_tags_v2', JSON.stringify(updated));
    } catch {
      // ignore
    }
    if (selectedCategory.toLowerCase() === catToRemove.toLowerCase()) {
      setSelectedCategory('All');
    }
    // Return only regular (non-hidden) notes under the deleted tag back to All
    setNotes((prevNotes) =>
      prevNotes.map((n) => {
        if (n.isHidden) return n;
        const hadTag = n.tags?.some((t) => t.toLowerCase() === catToRemove.toLowerCase());
        const hadCat = n.category?.toLowerCase() === catToRemove.toLowerCase();
        if (hadTag || hadCat) {
          const remainingTags = (n.tags || []).filter(
            (t) => t.toLowerCase() !== catToRemove.toLowerCase()
          );
          return {
            ...n,
            tags: remainingTags,
            category: hadCat ? remainingTags[0] || '' : n.category,
          };
        }
        return n;
      })
    );
  };

  const handleAddHiddenTag = (newTag: string) => {
    const clean = newTag.trim().replace(/^#/, '').trim();
    if (
      clean &&
      clean.toLowerCase() !== 'all' &&
      !hiddenCustomTags.some((t) => t.toLowerCase() === clean.toLowerCase())
    ) {
      const updated = [...hiddenCustomTags, clean];
      setHiddenCustomTags(updated);
      try {
        localStorage.setItem('aurora_hidden_tags_v1', encryptStoragePayload(JSON.stringify(updated)));
      } catch {
        // ignore
      }
    }
  };

  const handleRemoveHiddenTag = (tagToRemove: string) => {
    const updated = hiddenCustomTags.filter((t) => t.toLowerCase() !== tagToRemove.toLowerCase());
    setHiddenCustomTags(updated);
    try {
      localStorage.setItem('aurora_hidden_tags_v1', encryptStoragePayload(JSON.stringify(updated)));
    } catch {
      // ignore
    }
    if (selectedHiddenCategory.toLowerCase() === tagToRemove.toLowerCase()) {
      setSelectedHiddenCategory('All');
    }
    setNotes((prevNotes) =>
      prevNotes.map((n) => {
        if (!n.isHidden) return n;
        const hadTag = n.tags?.some((t) => t.toLowerCase() === tagToRemove.toLowerCase());
        const hadCat = n.category?.toLowerCase() === tagToRemove.toLowerCase();
        if (hadTag || hadCat) {
          const remainingTags = (n.tags || []).filter(
            (t) => t.toLowerCase() !== tagToRemove.toLowerCase()
          );
          return {
            ...n,
            tags: remainingTags,
            category: hadCat ? remainingTags[0] || '' : n.category,
          };
        }
        return n;
      })
    );
  };

  const captureFabOrigin = (e?: React.MouseEvent) => {
    if (fabButtonRef.current) {
      const rect = fabButtonRef.current.getBoundingClientRect();
      if (rect.width > 0 && rect.height > 0) {
        setEditorRevealOrigin({
          x: Math.round(rect.left + rect.width / 2),
          y: Math.round(rect.top + rect.height / 2),
          radius: Math.round(rect.width / 2),
        });
        return;
      }
    }
    if (e && e.currentTarget) {
      const rect = (e.currentTarget as HTMLElement).getBoundingClientRect();
      if (rect.width > 0 && rect.height > 0) {
        setEditorRevealOrigin({
          x: Math.round(rect.left + rect.width / 2),
          y: Math.round(rect.top + rect.height / 2),
          radius: Math.round(Math.min(rect.width, rect.height) / 2),
        });
        return;
      }
    }
    setEditorRevealOrigin({
      x: typeof window !== 'undefined' ? window.innerWidth - 44 : 320,
      y: typeof window !== 'undefined' ? window.innerHeight - 120 : 640,
      radius: 28,
    });
  };

  // Note CRUD operations
  const handleCreateNote = (e?: React.MouseEvent) => {
    captureFabOrigin(e);
    const initialTag = selectedCategory !== 'All' ? selectedCategory : '';
    const newNote: Note = {
      id: 'note-' + Date.now() + '-' + Math.random().toString(36).substring(2, 6),
      title: '',
      content: '',
      checklist: [],
      tags: initialTag ? [initialTag] : [],
      category: initialTag,
      isPinned: false,
      isArchived: false,
      createdAt: Date.now(),
      updatedAt: Date.now(),
    };

    setActiveNote(newNote);
  };

  const buildDraftFromQuickCapture = (payload: {
    title: string;
    content: string;
    isChecklist: boolean;
    tag: string;
  }): Note => {
    const now = Date.now();
    const lines = payload.content
      .split('\n')
      .map((line) => line.trim())
      .filter(Boolean);
    const checklistItems = payload.isChecklist
      ? lines.map((text, idx) => ({
          id: `chk-${now}-${idx}-${Math.random().toString(36).substring(2, 6)}`,
          text,
          completed: false,
        }))
      : [];
    const plainContent = payload.isChecklist ? '' : payload.content.trim();
    const fallbackTitle =
      payload.title ||
      (payload.isChecklist && checklistItems[0]
        ? checklistItems[0].text.slice(0, 60)
        : '');

    return {
      id: 'note-' + now + '-' + Math.random().toString(36).substring(2, 6),
      title: fallbackTitle,
      content: plainContent,
      checklist: checklistItems,
      tags: payload.tag ? [payload.tag] : [],
      category: payload.tag,
      isPinned: false,
      isArchived: false,
      createdAt: now,
      updatedAt: now,
    };
  };

  const handleQuickSaveNote = (payload: {
    title: string;
    content: string;
    isChecklist: boolean;
    tag: string;
  }) => {
    const draft = buildDraftFromQuickCapture(payload);
    if (!draft.title && !draft.content && draft.checklist.length === 0) return;
    const finalNote: Note = {
      ...draft,
      title: draft.title || 'Untitled Note',
    };
    setNotes((prev) => [finalNote, ...prev]);
  };

  const handleExpandQuickDraft = (payload: {
    title: string;
    content: string;
    isChecklist: boolean;
    tag: string;
  }) => {
    setActiveNote(buildDraftFromQuickCapture(payload));
  };

  const handleCreateHandwritingNote = (e?: React.MouseEvent) => {
    captureFabOrigin(e);
    const initialTag = selectedCategory !== 'All' ? selectedCategory : '';
    const now = Date.now();
    const newNote: Note = {
      id: 'note-' + now + '-' + Math.random().toString(36).substring(2, 6),
      title: '',
      content: '',
      checklist: [],
      tags: initialTag ? [initialTag] : [],
      category: initialTag,
      isPinned: false,
      isArchived: false,
      noteType: 'HANDWRITING',
      inkPages: [],
      inkStrokes: [],
      createdAt: now,
      updatedAt: now,
    };

    setActiveNote(newNote);
  };

  const handleCreateHiddenNote = (noteType: 'TEXT' | 'HANDWRITING', e?: React.MouseEvent) => {
    captureFabOrigin(e);
    const initialTag = selectedHiddenCategory !== 'All' ? selectedHiddenCategory : '';
    const now = Date.now();
    const newNote: Note = {
      id: 'note-' + now + '-' + Math.random().toString(36).substring(2, 6),
      title: '',
      content: '',
      checklist: [],
      tags: initialTag ? [initialTag] : [],
      category: initialTag,
      isPinned: false,
      isArchived: false,
      isHidden: true,
      noteType: noteType === 'HANDWRITING' ? 'HANDWRITING' : 'TEXT',
      inkPages: noteType === 'HANDWRITING' ? [] : undefined,
      inkStrokes: noteType === 'HANDWRITING' ? [] : undefined,
      createdAt: now,
      updatedAt: now,
    };
    setActiveNote(newNote);
  };

  const handleSaveActiveNote = (savedNote: Note) => {
    if (savedNote.isArchived || savedNote.isDeleted) return;
    if (savedNote.tags && savedNote.tags.length > 0) {
      if (savedNote.isHidden) {
        const mergedHidden = [...hiddenCustomTags];
        let hiddenChanged = false;
        savedNote.tags.forEach((rawTag) => {
          const clean = rawTag.trim().replace(/^#/, '').trim();
          if (
            clean &&
            clean.toLowerCase() !== 'all' &&
            !mergedHidden.some((c) => c.toLowerCase() === clean.toLowerCase())
          ) {
            mergedHidden.push(clean);
            hiddenChanged = true;
          }
        });
        if (hiddenChanged) {
          setHiddenCustomTags(mergedHidden);
          try {
            localStorage.setItem(
              'aurora_hidden_tags_v1',
              encryptStoragePayload(JSON.stringify(mergedHidden))
            );
          } catch {
            // ignore
          }
        }
      } else {
        const mergedCategories = [...customCategories];
        let categoriesChanged = false;
        savedNote.tags.forEach((rawTag) => {
          const clean = rawTag.trim().replace(/^#/, '').trim();
          if (
            clean &&
            clean.toLowerCase() !== 'all' &&
            !mergedCategories.some((c) => c.toLowerCase() === clean.toLowerCase())
          ) {
            mergedCategories.push(clean);
            categoriesChanged = true;
          }
        });
        if (categoriesChanged) {
          setCustomCategories(mergedCategories);
          try {
            localStorage.setItem('aurora_user_tags_v2', JSON.stringify(mergedCategories));
          } catch {
            // ignore
          }
        }
      }
    }
    setNotes((prevNotes) => {
      const existing = prevNotes.find((n) => n.id === savedNote.id);
      if (
        existing &&
        existing.title === savedNote.title &&
        existing.content === savedNote.content &&
        existing.category === savedNote.category &&
        existing.isPinned === savedNote.isPinned &&
        Boolean(existing.isHidden) === Boolean(savedNote.isHidden) &&
        (existing.noteType || 'TEXT') === (savedNote.noteType || 'TEXT') &&
        normalizeNoteCardColor(existing.cardColor) === normalizeNoteCardColor(savedNote.cardColor) &&
        normalizeReminderAt(existing.reminderAt) === normalizeReminderAt(savedNote.reminderAt) &&
        normalizeReminderRepeat(existing.reminderRepeat) === normalizeReminderRepeat(savedNote.reminderRepeat) &&
        JSON.stringify(existing.tags || []) === JSON.stringify(savedNote.tags || []) &&
        JSON.stringify(existing.checklist || []) === JSON.stringify(savedNote.checklist || []) &&
        JSON.stringify(existing.images || []) === JSON.stringify(savedNote.images || []) &&
        JSON.stringify(existing.inkPages || []) === JSON.stringify(savedNote.inkPages || []) &&
        JSON.stringify(existing.inkStrokes || []) === JSON.stringify(savedNote.inkStrokes || [])
      ) {
        return prevNotes;
      }
      if (existing) {
        return prevNotes.map((n) => (n.id === savedNote.id ? savedNote : n));
      }
      return [savedNote, ...prevNotes];
    });
  };

  const applyArchiveWithTagReconciliation = (ids: string[]) => {
    if (ids.length === 0) return;
    const idSet = new Set(ids);
    const affectedSnapshots = notes.filter((n) => idSet.has(n.id) && !n.isArchived && !n.isDeleted);
    if (affectedSnapshots.length === 0) return;
    pushUndoSnapshot('archive', affectedSnapshots, customCategories, selectedCategory, false);
    const updatedNotes = applyArchivePreservingPin(notes, ids);
    setNotes(updatedNotes);
    const reconciled = reconcileTagListsOnArchive(updatedNotes, ids, customCategories);
    if (reconciled.regularTags !== customCategories) {
      setCustomCategories(reconciled.regularTags);
      try {
        localStorage.setItem('aurora_user_tags_v2', JSON.stringify(reconciled.regularTags));
      } catch {
        // ignore
      }
      setSelectedCategory((prev) => resolveActiveCategoryAfterChange(prev, reconciled.regularTags));
    }
  };

  // Archive single note (makes it read-only and preserves pin state for when it is restored)
  const handleArchiveNote = (id: string, e?: React.MouseEvent) => {
    if (e && typeof e.stopPropagation === 'function') {
      e.stopPropagation();
    }
    applyArchiveWithTagReconciliation([id]);
    setSelectedNoteIds((prev) => prev.filter((item) => item !== id));
  };

  // Batch Archive selected notes (preserves each note's pin state for restoration)
  const handleArchiveNotesBatch = (ids: string[]) => {
    applyArchiveWithTagReconciliation(ids);
    setSelectedNoteIds([]);
  };

  // Hide note(s) into Hidden Space
  const applyHideWithTagReconciliation = (ids: string[]) => {
    if (ids.length === 0) return;
    const updatedNotes = applyHideNotes(notes, ids);
    setNotes(updatedNotes);
    const reconciled = reconcileTagListsOnHide(
      updatedNotes,
      ids,
      customCategories,
      hiddenCustomTags
    );
    setCustomCategories(reconciled.regularTags);
    try {
      localStorage.setItem('aurora_user_tags_v2', JSON.stringify(reconciled.regularTags));
    } catch {
      // ignore
    }
    setHiddenCustomTags(reconciled.hiddenTags);
    try {
      localStorage.setItem(
        'aurora_hidden_tags_v1',
        encryptStoragePayload(JSON.stringify(reconciled.hiddenTags))
      );
    } catch {
      // ignore
    }
    setSelectedCategory((prev) => resolveActiveCategoryAfterChange(prev, reconciled.regularTags));
  };

  const applyUnhideWithTagReconciliation = (ids: string[]) => {
    if (ids.length === 0) return;
    const updatedNotes = applyUnhideNotes(notes, ids);
    setNotes(updatedNotes);
    const reconciled = reconcileTagListsOnUnhide(
      updatedNotes,
      ids,
      customCategories,
      hiddenCustomTags
    );
    setCustomCategories(reconciled.regularTags);
    try {
      localStorage.setItem('aurora_user_tags_v2', JSON.stringify(reconciled.regularTags));
    } catch {
      // ignore
    }
    setHiddenCustomTags(reconciled.hiddenTags);
    try {
      localStorage.setItem(
        'aurora_hidden_tags_v1',
        encryptStoragePayload(JSON.stringify(reconciled.hiddenTags))
      );
    } catch {
      // ignore
    }
    const nextHiddenSummary = computeHiddenTagSummary(updatedNotes, reconciled.hiddenTags);
    setSelectedHiddenCategory((prev) => resolveActiveCategoryAfterChange(prev, nextHiddenSummary.tags));
  };

  const handleHideNote = (id: string, e?: React.MouseEvent) => {
    if (e && typeof e.stopPropagation === 'function') {
      e.stopPropagation();
    }
    applyHideWithTagReconciliation([id]);
    setSelectedNoteIds((prev) => prev.filter((item) => item !== id));
  };

  const handleHideNotesBatch = (ids: string[]) => {
    applyHideWithTagReconciliation(ids);
    setSelectedNoteIds([]);
  };

  // Restore note(s) out of Hidden Space back to regular Notes
  const handleRestoreHiddenNote = (id: string, e?: React.MouseEvent) => {
    if (e && typeof e.stopPropagation === 'function') {
      e.stopPropagation();
    }
    applyUnhideWithTagReconciliation([id]);
    setHiddenSelectedIds((prev) => prev.filter((item) => item !== id));
  };

  const handleRestoreHiddenNotesBatch = (ids: string[]) => {
    applyUnhideWithTagReconciliation(ids);
    setHiddenSelectedIds([]);
  };

  const applyUnarchiveWithTagReconciliation = (ids: string[]) => {
    if (ids.length === 0) return;
    const updatedNotes = applyUnarchivePreservingPin(notes, ids);
    setNotes(updatedNotes);
    const reconciled = reconcileTagListsOnUnarchive(updatedNotes, ids, customCategories);
    if (reconciled.regularTags !== customCategories) {
      setCustomCategories(reconciled.regularTags);
      try {
        localStorage.setItem('aurora_user_tags_v2', JSON.stringify(reconciled.regularTags));
      } catch {
        // ignore
      }
    }
  };

  // Restore (Unarchive) single note back to Notes menu keeping its pin intact
  const handleUnarchiveNote = (id: string, e?: React.MouseEvent) => {
    if (e && typeof e.stopPropagation === 'function') {
      e.stopPropagation();
    }
    applyUnarchiveWithTagReconciliation([id]);
    setSelectedNoteIds((prev) => prev.filter((item) => item !== id));
  };

  // Batch Restore (Unarchive) selected notes back to Notes menu keeping pins intact
  const handleUnarchiveNotesBatch = (ids: string[]) => {
    applyUnarchiveWithTagReconciliation(ids);
    setSelectedNoteIds([]);
  };

  // Soft Delete: moves note to Trash
  const handleDeleteNote = (id: string, e?: React.MouseEvent | React.TouchEvent | null) => {
    if (e && 'stopPropagation' in e && typeof e.stopPropagation === 'function') {
      e.stopPropagation();
    }
    const target = notes.find((n) => n.id === id && !n.isDeleted);
    if (target) {
      pushUndoSnapshot('trash', [target], customCategories, selectedCategory, Boolean(target.isHidden));
    }
    const now = Date.now();
    setNotes((prevNotes) =>
      prevNotes.map((n) =>
        n.id === id ? { ...n, isDeleted: true, deletedAt: now } : n
      )
    );
    setSelectedNoteIds((prev) => prev.filter((item) => item !== id));
  };

  // Batch Soft Delete: moves multiple selected notes to Trash
  const handleDeleteNotesBatch = (ids: string[]) => {
    const idSet = new Set(ids);
    const targets = notes.filter((n) => idSet.has(n.id) && !n.isDeleted);
    if (targets.length > 0) {
      pushUndoSnapshot(
        'trash',
        targets,
        customCategories,
        selectedCategory,
        targets.some((n) => Boolean(n.isHidden))
      );
    }
    const now = Date.now();
    setNotes((prevNotes) =>
      prevNotes.map((n) =>
        idSet.has(n.id) ? { ...n, isDeleted: true, deletedAt: now } : n
      )
    );
    setSelectedNoteIds([]);
  };

  const handleImportBackup = (payload: BackupPayload<Note>, mode: BackupImportMode): string => {
    const mergedResult = mergeNotesFromBackup(notes, payload.notes, mode);
    const nextRegularTags = mergeTagsFromBackup(customCategories, payload.customCategories, mode);
    const nextHiddenTags = mergeTagsFromBackup(
      hiddenCustomTags,
      payload.hiddenCategories || [],
      mode
    );

    setNotes(mergedResult.notes);
    setCustomCategories(nextRegularTags);
    setHiddenCustomTags(nextHiddenTags);
    try {
      localStorage.setItem('aurora_user_tags_v2', JSON.stringify(nextRegularTags));
      localStorage.setItem(
        'aurora_hidden_tags_v1',
        encryptStoragePayload(JSON.stringify(nextHiddenTags))
      );
    } catch {
      // ignore
    }
    if (mode === 'replace') {
      setSelectedCategory('All');
      setSelectedArchiveCategory('All');
      setSelectedHiddenCategory('All');
      setSelectedNoteIds([]);
      setHiddenSelectedIds([]);
      setPendingUndo(null);
      return `Replaced with ${mergedResult.addedCount} ${mergedResult.addedCount === 1 ? 'note' : 'notes'} from backup.`;
    }
    return `Merged backup: ${mergedResult.addedCount} added, ${mergedResult.updatedCount} updated, ${mergedResult.keptExistingCount} kept.`;
  };

  const handleToggleNoteSelection = (noteId: string) => {
    if (isHiddenSpaceOpen) {
      setHiddenSelectedIds((prev) =>
        prev.includes(noteId) ? prev.filter((id) => id !== noteId) : [...prev, noteId]
      );
      return;
    }
    setSelectedNoteIds((prev) =>
      prev.includes(noteId) ? prev.filter((id) => id !== noteId) : [...prev, noteId]
    );
  };

  // Holding down on a note ALWAYS selects it (never toggles off on hold-release)
  const handleHoldNoteStart = (noteId: string) => {
    if (isHiddenSpaceOpen) {
      setHiddenSelectedIds((prev) => (prev.includes(noteId) ? prev : [...prev, noteId]));
      return;
    }
    setSelectedNoteIds((prev) => (prev.includes(noteId) ? prev : [...prev, noteId]));
  };

  const handleHoldNoteReleaseWithoutDrag = (noteId: string) => {
    if (isHiddenSpaceOpen) {
      setHiddenSelectedIds((prev) => (prev.includes(noteId) ? prev : [...prev, noteId]));
      return;
    }
    setSelectedNoteIds((prev) => (prev.includes(noteId) ? prev : [...prev, noteId]));
  };

  const handleReorderNotes = (orderedVisibleIds: string[]) => {
    setSelectedNoteIds([]);
    setNotes((prevNotes) => {
      const byId = new Map<string, Note>(prevNotes.map((n) => [n.id, n]));

      // Pinned notes reorder among pinned notes; unpinned notes reorder among unpinned notes
      const pinnedOrderedIds = orderedVisibleIds.filter((id) => {
        const note = byId.get(id);
        return Boolean(note && note.isPinned);
      });
      const unpinnedOrderedIds = orderedVisibleIds.filter((id) => {
        const note = byId.get(id);
        return Boolean(note && !note.isPinned);
      });

      const visiblePinnedSet = new Set(pinnedOrderedIds);
      const visibleUnpinnedSet = new Set(unpinnedOrderedIds);

      const pinnedQueue: Note[] = [];
      pinnedOrderedIds.forEach((id) => {
        const existing = byId.get(id);
        if (existing && existing.isPinned) pinnedQueue.push(existing);
      });

      const unpinnedQueue: Note[] = [];
      unpinnedOrderedIds.forEach((id) => {
        const existing = byId.get(id);
        if (existing && !existing.isPinned) unpinnedQueue.push(existing);
      });

      let pinnedIdx = 0;
      let unpinnedIdx = 0;
      return prevNotes.map((n, idx) => {
        let replaced = n;
        if (n.isPinned && visiblePinnedSet.has(n.id) && pinnedIdx < pinnedQueue.length) {
          replaced = pinnedQueue[pinnedIdx++];
        } else if (!n.isPinned && visibleUnpinnedSet.has(n.id) && unpinnedIdx < unpinnedQueue.length) {
          replaced = unpinnedQueue[unpinnedIdx++];
        }
        return {
          ...replaced,
          sortOrder: idx + 1,
        };
      });
    });
  };

  const handleOpenBatchTagModal = () => {
    const activeIds = isHiddenSpaceOpen ? hiddenSelectedIds : selectedNoteIds;
    const pool = isHiddenSpaceOpen ? hiddenFilteredNotes : currentTabNotes;
    const selectedNotes = pool.filter((n) => activeIds.includes(n.id));
    if (selectedNotes.length === 0) return;
    const firstTags = selectedNotes[0].tags || [];
    const commonTags = firstTags.filter((candidate) =>
      selectedNotes.every((n) =>
        (n.tags || []).some((t) => t.toLowerCase() === candidate.toLowerCase())
      )
    );
    setBatchSelectedTags(commonTags);
    setBatchTagInput('');
    setShowBatchTagModal(true);
  };

  const handleAddBatchTagInput = (e?: React.FormEvent | React.MouseEvent | React.KeyboardEvent) => {
    if (e) e.preventDefault();
    const clean = batchTagInput.trim().replace(/^#/, '').trim();
    if (!clean || clean.toLowerCase() === 'all') return;
    if (isHiddenSpaceOpen) {
      handleAddHiddenTag(clean);
    } else {
      handleAddCategory(clean);
    }
    setBatchSelectedTags((prev) =>
      prev.some((t) => t.toLowerCase() === clean.toLowerCase()) ? prev : [...prev, clean]
    );
    setBatchTagInput('');
  };

  const handleApplyBatchTags = () => {
    const activeIds = isHiddenSpaceOpen ? hiddenSelectedIds : selectedNoteIds;
    const pendingTyped = batchTagInput.trim().replace(/^#/, '').trim();
    const finalTags = [...batchSelectedTags];
    if (pendingTyped && pendingTyped.toLowerCase() !== 'all') {
      if (isHiddenSpaceOpen) {
        handleAddHiddenTag(pendingTyped);
      } else {
        handleAddCategory(pendingTyped);
      }
      if (!finalTags.some((t) => t.toLowerCase() === pendingTyped.toLowerCase())) {
        finalTags.push(pendingTyped);
      }
    }
    if (finalTags.length === 0 || activeIds.length === 0) {
      setShowBatchTagModal(false);
      setBatchTagInput('');
      return;
    }

    const idSet = new Set(activeIds);
    const now = Date.now();
    setNotes((prevNotes) =>
      prevNotes.map((n) => {
        if (!idSet.has(n.id)) return n;
        const existingTags = n.tags || [];
        const merged = [...existingTags];
        finalTags.forEach((tag) => {
          if (!merged.some((t) => t.toLowerCase() === tag.toLowerCase())) {
            merged.push(tag);
          }
        });
        return {
          ...n,
          tags: merged,
          category: merged[0] || n.category || '',
          updatedAt: now,
        };
      })
    );
    setShowBatchTagModal(false);
    setBatchTagInput('');
    setSelectedNoteIds([]);
    setHiddenSelectedIds([]);
  };

  // Restore Note from Trash
  const handleRestoreNote = (id: string) => {
    setNotes((prevNotes) =>
      prevNotes.map((n) =>
        n.id === id ? { ...n, isDeleted: false, deletedAt: undefined } : n
      )
    );
  };

  // Permanent Delete for single note in Trash
  const handlePermanentDelete = (id: string) => {
    setNotes((prevNotes) => prevNotes.filter((n) => n.id !== id));
  };

  // Empty all trashed notes
  const handleEmptyTrash = () => {
    setNotes((prevNotes) => prevNotes.filter((n) => !n.isDeleted));
  };

  /**
   * Fixed Pinning Logic:
   * "If a note isn't on top and the user pins it only then move it to the first column and every other pinned or not pinned note under it but always keep the pinned notes on top.
   * If the pinned notes are next to each other don't give them an animation."
   */
  const handleTogglePin = (id: string, e: React.MouseEvent) => {
    e.stopPropagation();

    const targetSnapshot = notes.find((n) => n.id === id);
    if (targetSnapshot) {
      setLastPinnedId(!targetSnapshot.isPinned ? id : null);
    }

    setNotes((prevNotes) => {
      const targetIndex = prevNotes.findIndex((n) => n.id === id);
      if (targetIndex === -1) return prevNotes;

      const target = prevNotes[targetIndex];
      const willBePinned = !target.isPinned;
      const remaining = prevNotes.filter((n) => n.id !== id);

      if (willBePinned) {
        const otherPinned = remaining.filter((n) => n.isPinned);
        const unpinned = remaining.filter((n) => !n.isPinned);
        return [{ ...target, isPinned: true }, ...otherPinned, ...unpinned];
      } else {
        const pinned = remaining.filter((n) => n.isPinned);
        const unpinned = remaining.filter((n) => !n.isPinned);
        return [...pinned, { ...target, isPinned: false }, ...unpinned];
      }
    });
  };

  const handleToggleCheckItem = (noteId: string, itemId: string, e: React.MouseEvent) => {
    e.stopPropagation();
    const now = Date.now();
    setNotes((prevNotes) =>
      prevNotes.map((n) => {
        if (n.id === noteId && n.checklist) {
          let toggledIndex = -1;
          let nextCompleted = false;
          const updatedChecklist = n.checklist.map((item, idx) => {
            if (item.id === itemId) {
              toggledIndex = idx;
              nextCompleted = !item.completed;
              return { ...item, completed: nextCompleted };
            }
            return item;
          });

          let updatedContent = n.content;
          if (toggledIndex >= 0 && n.content) {
            try {
              const doc = new DOMParser().parseFromString(n.content, 'text/html');
              const lines = doc.body.querySelectorAll('.aurora-checklist-line');
              const targetLine = lines[toggledIndex];
              if (targetLine) {
                const cb = targetLine.querySelector('input[type="checkbox"]') as HTMLInputElement | null;
                const txt = targetLine.querySelector('.aurora-checklist-text') as HTMLElement | null;
                if (cb) {
                  if (nextCompleted) {
                    cb.setAttribute('checked', 'true');
                  } else {
                    cb.removeAttribute('checked');
                  }
                }
                if (txt) {
                  if (nextCompleted) {
                    txt.classList.add('line-through', 'opacity-60', 'text-[#797487]', 'dark:text-[#7A7185]');
                  } else {
                    txt.classList.remove('line-through', 'opacity-60', 'text-[#797487]', 'dark:text-[#7A7185]');
                  }
                }
                updatedContent = doc.body.innerHTML;
              }
            } catch {
              // ignore DOMParser errors
            }
          }

          return {
            ...n,
            content: updatedContent,
            checklist: updatedChecklist,
            updatedAt: now,
          };
        }
        return n;
      })
    );
  };

  // Filter & Search Logic across active notes (independent of activeTab to prevent any transition flash)
  // Refresh reminder status via exact next-due timeout + visibility sync (zero polling when idle or hidden)
  const hasAnyActiveReminder = useMemo(
    () => activeNotes.some((n) => normalizeReminderAt(n.reminderAt) !== null),
    [activeNotes]
  );

  useEffect(() => {
    if (!hasAnyActiveReminder) return;
    const onVisibility = () => {
      if (document.visibilityState === 'visible') {
        setReminderClock(Date.now());
      }
    };
    document.addEventListener('visibilitychange', onVisibility);
    const id = window.setInterval(() => {
      if (document.visibilityState === 'visible') {
        setReminderClock(Date.now());
      }
    }, 60_000);
    return () => {
      document.removeEventListener('visibilitychange', onVisibility);
      window.clearInterval(id);
    };
  }, [hasAnyActiveReminder]);

  useEffect(() => {
    const now = Date.now();
    let soonest = Number.POSITIVE_INFINITY;
    for (const note of activeNotes) {
      const remAt = normalizeReminderAt(note.reminderAt);
      if (remAt !== null && remAt > now && remAt < soonest) {
        soonest = remAt;
      }
    }
    if (!Number.isFinite(soonest)) return;
    const delayMs = Math.min(Math.max(250, soonest - now + 200), 2_147_000_000);
    const timer = window.setTimeout(() => setReminderClock(Date.now()), delayMs);
    return () => window.clearTimeout(timer);
  }, [activeNotes, reminderClock]);

  const reminderCounts = useMemo(
    () => countDueAndOverdueReminders(activeNotes, reminderClock),
    [activeNotes, reminderClock]
  );

  const dueReminderNotes = useMemo(() => {
    const dismissedSet = new Set(dismissedAlertKeys);
    return activeNotes
      .filter((n) => isReminderDueForAlert(n, dismissedSet, reminderClock))
      .sort((a, b) => (a.reminderAt ?? 0) - (b.reminderAt ?? 0));
  }, [activeNotes, dismissedAlertKeys, reminderClock]);

  // Fire optional Web Notification once per due reminder when permission is granted
  useEffect(() => {
    if (typeof window === 'undefined' || !('Notification' in window)) return;
    if (window.Notification.permission !== 'granted') return;
    for (const note of dueReminderNotes) {
      const remAt = normalizeReminderAt(note.reminderAt);
      if (remAt === null) continue;
      const alertKey = buildReminderAlertKey(note.id, remAt);
      if (firedAlertKeysRef.current.has(alertKey)) continue;
      firedAlertKeysRef.current.add(alertKey);
      try {
        const notification = new window.Notification(note.title || 'Aurora Note Reminder', {
          body: formatReminderLabel(remAt, note.reminderRepeat, reminderClock),
          tag: alertKey,
        });
        notification.onclick = () => {
          window.focus();
          handleSelectNavTab('notes');
          setActiveNote(note);
          notification.close();
        };
      } catch {
        // Ignore notification failures in restricted iframe contexts
      }
    }
  }, [dueReminderNotes, reminderClock]);

  const handleCompleteReminder = useCallback((noteId: string) => {
    const now = Date.now();
    setNotes((prev) =>
      prev.map((n) => {
        if (n.id !== noteId) return n;
        const update = applyCompleteReminderUpdate(n, now);
        return {
          ...n,
          reminderAt: update.reminderAt,
          reminderRepeat: update.reminderRepeat,
          updatedAt: now,
        };
      })
    );
    setReminderClock(now);
  }, []);

  useEffect(() => {
    if (reminderFilter === 'overdue' && reminderCounts.overdue === 0) {
      setReminderFilter('all');
    } else if (reminderFilter === 'reminders' && reminderCounts.reminders === 0) {
      setReminderFilter('all');
    }
  }, [reminderFilter, reminderCounts.overdue, reminderCounts.reminders]);

  const handleSnoozeReminder = useCallback((noteId: string, preset: ReminderSnoozeId) => {
    const now = Date.now();
    const nextAt = computeSnoozeTime(preset, now);
    setNotes((prev) =>
      prev.map((n) => (n.id === noteId ? { ...n, reminderAt: nextAt, updatedAt: now } : n))
    );
    setReminderClock(now);
  }, []);

  const handleDismissReminderAlert = useCallback(
    (noteId: string) => {
      const target = activeNotes.find((n) => n.id === noteId);
      const remAt = normalizeReminderAt(target?.reminderAt);
      if (remAt === null) return;
      const key = buildReminderAlertKey(noteId, remAt);
      setDismissedAlertKeys((prev) => (prev.includes(key) ? prev : [...prev, key]));
    },
    [activeNotes]
  );

  const allFilteredNotes = useMemo(() => {
    let result = [...activeNotes];

    // Search query
    if (searchQuery.trim()) {
      const q = searchQuery.toLowerCase();
      result = result.filter(
        (n) =>
          n.title.toLowerCase().includes(q) ||
          n.content.toLowerCase().includes(q) ||
          n.tags?.some((t) => t.toLowerCase().includes(q)) ||
          n.checklist?.some((c) => c.text.toLowerCase().includes(q))
      );
    }

    // Reminder scope filter ("all" | "reminders" | "overdue")
    if (reminderFilter !== 'all') {
      result = filterNotesByReminderScope(result, reminderFilter, reminderClock);
    }

    // Tag filter: "All" or user-created tag
    if (selectedCategory !== 'All') {
      const target = selectedCategory.toLowerCase();
      result = result.filter(
        (n) =>
          n.tags?.some((t) => t.toLowerCase() === target) ||
          n.category?.toLowerCase() === target
      );
    }

    // Ensure pinned notes are ALWAYS strictly at the top, applying selected sort option
    return sortNotesForDisplay(result, sortOption, true);
  }, [activeNotes, searchQuery, selectedCategory, sortOption, reminderFilter, reminderClock]);

  const archiveTagSummary = useMemo(
    () => computeArchiveTagSummary(archivedNotes),
    [archivedNotes]
  );

  useEffect(() => {
    const resolved = resolveActiveCategoryAfterChange(
      selectedArchiveCategory,
      archiveTagSummary.tags
    );
    if (resolved !== selectedArchiveCategory) {
      setSelectedArchiveCategory(resolved);
    }
  }, [selectedArchiveCategory, archiveTagSummary.tags]);

  const archivedFilteredNotes = useMemo(() => {
    let result = [...archivedNotes];

    if (searchQuery.trim()) {
      const q = searchQuery.toLowerCase();
      result = result.filter(
        (n) =>
          n.title.toLowerCase().includes(q) ||
          n.content.toLowerCase().includes(q) ||
          n.tags?.some((t) => t.toLowerCase().includes(q)) ||
          n.checklist?.some((c) => c.text.toLowerCase().includes(q))
      );
    }

    if (selectedArchiveCategory !== 'All') {
      const target = selectedArchiveCategory.toLowerCase();
      result = result.filter(
        (n) =>
          n.tags?.some((t) => t.toLowerCase() === target) ||
          n.category?.toLowerCase() === target
      );
    }

    return sortNotesForDisplay(result, sortOption, false);
  }, [archivedNotes, searchQuery, selectedArchiveCategory, sortOption]);

  const hiddenTagSummary = useMemo(
    () => computeHiddenTagSummary(hiddenNotes, hiddenCustomTags),
    [hiddenNotes, hiddenCustomTags]
  );

  useEffect(() => {
    const resolved = resolveActiveCategoryAfterChange(
      selectedHiddenCategory,
      hiddenTagSummary.tags
    );
    if (resolved !== selectedHiddenCategory) {
      setSelectedHiddenCategory(resolved);
    }
  }, [selectedHiddenCategory, hiddenTagSummary.tags]);

  const hiddenFilteredNotes = useMemo(() => {
    let result = [...hiddenNotes];
    if (hiddenSearchQuery.trim()) {
      const q = hiddenSearchQuery.toLowerCase();
      result = result.filter(
        (n) =>
          n.title.toLowerCase().includes(q) ||
          n.content.toLowerCase().includes(q) ||
          n.tags?.some((t) => t.toLowerCase().includes(q)) ||
          n.checklist?.some((c) => c.text.toLowerCase().includes(q))
      );
    }
    if (selectedHiddenCategory !== 'All') {
      const target = selectedHiddenCategory.toLowerCase();
      result = result.filter(
        (n) =>
          n.tags?.some((t) => t.toLowerCase() === target) ||
          n.category?.toLowerCase() === target
      );
    }
    const pinned = result.filter((n) => n.isPinned);
    const unpinned = result.filter((n) => !n.isPinned);
    return [...pinned, ...unpinned];
  }, [hiddenNotes, hiddenSearchQuery, selectedHiddenCategory]);

  useEffect(() => {
    const validHiddenIds = new Set(hiddenFilteredNotes.map((n) => n.id));
    setHiddenSelectedIds((prev) => {
      const filtered = prev.filter((id) => validHiddenIds.has(id));
      return filtered.length === prev.length ? prev : filtered;
    });
  }, [hiddenFilteredNotes]);

  const currentTabNotes = activeTab === 'archive' ? archivedFilteredNotes : allFilteredNotes;

  const filteredNoteIds = useMemo(() => allFilteredNotes.map((n) => n.id), [allFilteredNotes]);
  const pinnedNoteIds = useMemo(
    () => allFilteredNotes.filter((n) => n.isPinned).map((n) => n.id),
    [allFilteredNotes]
  );
  const archivedNoteIds = useMemo(() => archivedFilteredNotes.map((n) => n.id), [archivedFilteredNotes]);

  const cardHandlersRef = useRef({
    captureFabOrigin,
    setActiveNote,
    setNotesToShare,
    handleTogglePin,
    handleArchiveNote,
    handleUnarchiveNote,
    handleHideNote,
    handleDeleteNote,
    openEditNoteDetailsModal,
    handleToggleCheckItem,
    handleRemoveCategory,
    handleToggleNoteSelection,
    handleHoldNoteStart,
    handleHoldNoteReleaseWithoutDrag,
    handleReorderNotes,
  });
  cardHandlersRef.current = {
    captureFabOrigin,
    setActiveNote,
    setNotesToShare,
    handleTogglePin,
    handleArchiveNote,
    handleUnarchiveNote,
    handleHideNote,
    handleDeleteNote,
    openEditNoteDetailsModal,
    handleToggleCheckItem,
    handleRemoveCategory,
    handleToggleNoteSelection,
    handleHoldNoteStart,
    handleHoldNoteReleaseWithoutDrag,
    handleReorderNotes,
  };

  const stableOnSelectNote = useCallback((selected: Note) => {
    cardHandlersRef.current.captureFabOrigin();
    cardHandlersRef.current.setActiveNote(selected);
  }, []);
  const stableOnShareNote = useCallback((noteToShare: Note) => {
    cardHandlersRef.current.setNotesToShare([noteToShare]);
  }, []);
  const stableOnTogglePin = useCallback((id: string, e: React.MouseEvent) => {
    cardHandlersRef.current.handleTogglePin(id, e);
  }, []);
  const stableOnArchiveNote = useCallback((id: string, e?: React.MouseEvent) => {
    cardHandlersRef.current.handleArchiveNote(id, e);
  }, []);
  const stableOnUnarchiveNote = useCallback((id: string, e?: React.MouseEvent) => {
    cardHandlersRef.current.handleUnarchiveNote(id, e);
  }, []);
  const stableOnHideNote = useCallback((id: string, e?: React.MouseEvent) => {
    cardHandlersRef.current.handleHideNote(id, e);
  }, []);
  const stableOnDeleteNote = useCallback((id: string, e?: React.MouseEvent | React.TouchEvent | null) => {
    cardHandlersRef.current.handleDeleteNote(id, e);
  }, []);
  const stableOnEditDetails = useCallback((target: Note) => {
    cardHandlersRef.current.openEditNoteDetailsModal(target);
  }, []);
  const stableOnToggleCheckItem = useCallback((noteId: string, itemId: string, e: React.MouseEvent) => {
    cardHandlersRef.current.handleToggleCheckItem(noteId, itemId, e);
  }, []);
  const stableOnDeleteTag = useCallback((tag: string) => {
    cardHandlersRef.current.handleRemoveCategory(tag);
  }, []);
  const stableOnToggleSelection = useCallback((noteId: string) => {
    cardHandlersRef.current.handleToggleNoteSelection(noteId);
  }, []);
  const stableOnHoldStart = useCallback((noteId: string) => {
    cardHandlersRef.current.handleHoldNoteStart(noteId);
  }, []);
  const stableOnHoldRelease = useCallback((noteId: string) => {
    cardHandlersRef.current.handleHoldNoteReleaseWithoutDrag(noteId);
  }, []);
  const stableOnReorderNotes = useCallback((orderedVisibleIds: string[]) => {
    cardHandlersRef.current.handleReorderNotes(orderedVisibleIds);
  }, []);

  // Automatically prune any stale IDs from selectedNoteIds when notes change
  useEffect(() => {
    const validIds = new Set(currentTabNotes.map((n) => n.id));
    setSelectedNoteIds((prev) => {
      const filtered = prev.filter((id) => validIds.has(id));
      return filtered.length === prev.length ? prev : filtered;
    });
  }, [currentTabNotes]);

  // Counts for pills
  const categoryCounts = useMemo(() => {
    const counts: Record<string, number> = {
      All: activeNotes.length,
    };
    customCategories.forEach((cat) => {
      const target = cat.toLowerCase();
      counts[cat] = activeNotes.filter(
        (n) =>
          n.tags?.some((t) => t.toLowerCase() === target) ||
          n.category?.toLowerCase() === target
      ).length;
    });
    return counts;
  }, [activeNotes, customCategories]);

  // If locked via Android native screen lock
  if (isNativeLocked) {
    return (
      <div className="min-h-screen bg-[#FAF8FB] dark:bg-[#120E17] text-[#1E1A24] dark:text-[#F7EEFC] flex items-center justify-center p-5">
        <div
          data-testid="native-lock-card"
          className="max-w-sm w-full px-7 py-8 rounded-[24px] bg-white dark:bg-[#1C1921] border border-[#1E1A24]/[0.09] dark:border-white/[0.09] shadow-[0_10px_32px_-12px_rgba(20,16,28,0.14)] dark:shadow-[0_16px_40px_-14px_rgba(0,0,0,0.65)] text-center flex flex-col items-center"
        >
          <div className="w-14 h-14 rounded-2xl bg-[var(--badge-bg)] border border-[var(--primary-purple)]/15 text-[var(--accent-text)] flex items-center justify-center mb-5">
            <Fingerprint className="w-7 h-7 stroke-[1.75]" />
          </div>

          <h2 className="text-[19px] font-semibold tracking-tight text-[#1E1A24] dark:text-[#F7EEFC]">
            Aurora Notes Locked
          </h2>
          <p className="text-[13px] leading-relaxed text-[#797487] dark:text-[#A39BAC] mt-1.5 max-w-[260px]">
            Verify with fingerprint, face unlock, or device PIN to continue
          </p>

          {nativeAuthError && (
            <div className="mt-4 w-full px-3.5 py-2.5 rounded-xl bg-rose-500/[0.08] border border-rose-500/20 text-rose-700 dark:text-rose-300 text-xs font-medium">
              {nativeAuthError}
            </div>
          )}

          <button
            type="button"
            onClick={handleAndroidNativeUnlock}
            className="mt-6 w-full h-11 rounded-2xl bg-[var(--primary-purple)] hover:brightness-[1.06] text-white font-semibold text-[13.5px] flex items-center justify-center gap-2 active:scale-[0.985] transition-all cursor-pointer"
          >
            <Smartphone className="w-4 h-4 stroke-[2]" />
            <span>Unlock with Android Lock</span>
          </button>
        </div>
      </div>
    );
  }

  return (
    <div
      className={`min-h-screen bg-[#FAF8FB] dark:bg-[#120E17] text-[#1E1A24] dark:text-[#F7EEFC] flex flex-col selection:bg-[#ccbeff] selection:text-[#1e0060] transition-colors duration-300 ${
        layoutMode.isCompactHeightLandscape ? 'pb-16' : 'pb-24'
      }`}
      onDragOver={(e) => {
        if (e.dataTransfer?.types?.includes('Files')) {
          e.preventDefault();
        }
      }}
      onDrop={(e) => {
        const files = Array.from(e.dataTransfer?.files || []);
        const mdFile = files.find((f) => /\.(md|markdown|txt)$/i.test(f.name) || f.type === 'text/markdown');
        if (!mdFile) return;
        e.preventDefault();
        mdFile.text().then((raw) => importMarkdownContent(raw, mdFile.name)).catch(() => {});
      }}
    >
      {/* Main Workspace (Regular Space vs Bare-Minimal Hidden Space) */}
      {isHiddenSpaceOpen ? (
        <HiddenSpaceView
          notes={hiddenFilteredNotes}
          totalHiddenCount={hiddenNotes.length}
          searchQuery={hiddenSearchQuery}
          onSearchChange={setHiddenSearchQuery}
          isGridView={isGridView}
          onSelectGridView={setIsGridView}
          selectedCategory={selectedHiddenCategory}
          onSelectCategory={setSelectedHiddenCategory}
          hiddenTags={hiddenTagSummary.tags}
          tagCounts={hiddenTagSummary.counts}
          onAddTag={handleAddHiddenTag}
          onRemoveTag={handleRemoveHiddenTag}
          layoutMode={layoutMode}
          tagRailVisibility={tagRailVisibility}
          onSetTagsRailExpanded={handleSetTagsRailExpanded}
          selectedNoteIds={hiddenSelectedIds}
          onToggleSelection={handleToggleNoteSelection}
          onHoldNote={handleHoldNoteStart}
          onReleaseHoldWithoutDrag={handleHoldNoteReleaseWithoutDrag}
          onReorderNotes={(orderedIds) => {
            setHiddenSelectedIds([]);
            handleReorderNotes(orderedIds);
          }}
          lastPinnedId={lastPinnedId}
          onSelectNote={(selected) => {
            captureFabOrigin();
            setActiveNote(selected);
          }}
          onTogglePin={handleTogglePin}
          onRestoreFromHidden={handleRestoreHiddenNote}
          onShareNote={(noteToShare) => setNotesToShare([noteToShare])}
          onEditDetails={openEditNoteDetailsModal}
          onToggleCheckItem={handleToggleCheckItem}
          onCreateRegularNote={(e) => handleCreateHiddenNote('TEXT', e)}
          onCreateHandwritingNote={(e) => handleCreateHiddenNote('HANDWRITING', e)}
          isAnyOverlayModalOpen={Boolean(
            activeNote ||
              editingDetailsNote ||
              showBatchTagModal ||
              notesToShare.length > 0
          )}
        />
      ) : (
      <>
      {/* Liquid Glass Header (hidden on Settings to match Android) */}
      {activeTab !== 'settings' && (
        <LiquidHeader
          searchQuery={searchQuery}
          onSearchChange={setSearchQuery}
          isGridView={isGridView}
          onSelectGridView={setIsGridView}
          showViewModeSwitcher={true}
          sortOption={sortOption}
          onSelectSortOption={handleSelectSortOption}
          showSortMenu={activeTab === 'notes' || activeTab === 'archive'}
          noteCount={
            activeTab === 'trash'
              ? trashedNotes.length
              : activeTab === 'archive'
                ? archivedNotes.length
                : activeNotes.length
          }
          searchPlaceholder={
            activeTab === 'trash'
              ? trashedNotes.length === 0
                ? 'Search trash...'
                : `Search ${trashedNotes.length} trashed ${trashedNotes.length === 1 ? 'note' : 'notes'}...`
              : activeTab === 'archive'
                ? archivedNotes.length === 0
                  ? 'Search archive...'
                  : `Search ${archivedNotes.length} archived ${archivedNotes.length === 1 ? 'note' : 'notes'}...`
                : undefined
          }
          compactLandscape={layoutMode.isCompactHeightLandscape}
        />
      )}

      <PullDownLockIndicator
        pullDistancePx={hiddenPullState.pullDistancePx}
        progress={hiddenPullState.progress}
        isArmed={hiddenPullState.isArmed}
        visible={hiddenPullState.visible}
        isPulling={hiddenPullState.isPulling}
        wasUnlocked={hiddenPullState.wasUnlocked}
      />

      {/* Main Workspace: All 4 menus permanently preloaded for instant, smooth GPU switching */}
      <main
        ref={mainContainerRef}
        data-active-tab={activeTab}
        onPointerDown={handleMainPointerDown}
        onPointerMove={handleMainPointerMove}
        onPointerUp={handleMainPointerUp}
        onPointerCancel={handleMainPointerCancel}
        onTouchStart={(e) => {
          if (e.touches.length === 1) {
            beginPullToUnlock('touch', e.touches[0].clientX, e.touches[0].clientY, e.target);
          }
        }}
        onTouchMove={(e) => {
          if (e.touches.length === 1) {
            movePullToUnlock('touch', e.touches[0].clientX, e.touches[0].clientY);
          }
        }}
        onTouchEnd={() => endPullToUnlock('touch', false)}
        onTouchCancel={() => endPullToUnlock('touch', true)}
        onClickCapture={handleMainClickCapture}
        className={`max-w-6xl w-full mx-auto px-3 sm:px-6 flex-1 overflow-x-hidden relative touch-pan-y overscroll-y-contain ${
          activeTab === 'notes' || hiddenPullState.isPulling ? 'select-none' : ''
        } ${
          layoutMode.isCompactHeightLandscape ? 'pt-2' : 'pt-4'
        }`}
      >
        {/* Tab 0: Notes (permanently mounted) */}
        <section
          ref={(el) => {
            tabPanelRefs.current[0] = el;
          }}
          data-tab-panel="notes"
          data-active={activeTab === 'notes'}
          aria-hidden={activeTab !== 'notes'}
          className={getTabPanelClassName('notes')}
        >
          <div
            style={{
              transform:
                hiddenPullState.isPulling && hiddenPullState.contentOffsetPx > 0
                  ? `translate3d(0, ${hiddenPullState.contentOffsetPx}px, 0)`
                  : 'translate3d(0, 0, 0)',
              transition: hiddenPullState.isPulling
                ? 'none'
                : 'transform 260ms cubic-bezier(0.22, 1, 0.36, 1)',
            }}
            className={
              tagRailVisibility.showLeftTagRailPanel
                ? `flex items-start ${layoutMode.isCompactHeightLandscape ? 'gap-2.5' : 'gap-4'}`
                : 'block'
            }
          >
            {tagRailVisibility.showLeftTagRailToggle ? (
              tagRailVisibility.showLeftTagRailPanel ? (
                <aside
                  className={`shrink-0 sticky overflow-y-auto no-scrollbar ${
                    layoutMode.isCompactHeightLandscape
                      ? 'top-12 w-36 max-h-[calc(100vh-88px)]'
                      : 'top-20 w-44 max-h-[calc(100vh-120px)]'
                  }`}
                >
                  <CategoryFilterBar
                    orientation="vertical"
                    currentCategory={selectedCategory}
                    onSelectCategory={(cat) => {
                      setSelectedCategory(cat);
                      if (cat !== 'All') setReminderFilter('all');
                    }}
                    customCategories={customCategories}
                    onAddCategory={handleAddCategory}
                    onRemoveCategory={handleRemoveCategory}
                    counts={categoryCounts}
                    onCollapseRail={() => handleSetTagsRailExpanded(false)}
                    reminderFilter={reminderFilter}
                    reminderCounts={{
                      reminders: reminderCounts.reminders,
                      overdue: reminderCounts.overdue,
                    }}
                    onSelectReminderFilter={setReminderFilter}
                  />
                </aside>
              ) : null
            ) : (
              <div className="mb-2.5">
                <CategoryFilterBar
                  orientation="horizontal"
                  currentCategory={selectedCategory}
                  onSelectCategory={(cat) => {
                    setSelectedCategory(cat);
                    if (cat !== 'All') setReminderFilter('all');
                  }}
                  customCategories={customCategories}
                  onAddCategory={handleAddCategory}
                  onRemoveCategory={handleRemoveCategory}
                  counts={categoryCounts}
                  reminderFilter={reminderFilter}
                  reminderCounts={{
                    reminders: reminderCounts.reminders,
                    overdue: reminderCounts.overdue,
                  }}
                  onSelectReminderFilter={setReminderFilter}
                />
              </div>
            )}

            <div className="flex-1 min-w-0">
              {tagRailVisibility.showLeftTagRailToggle && !tagRailVisibility.showLeftTagRailPanel && (
                <div className="mb-2 flex items-center">
                  <button
                    type="button"
                    data-testid="tags-rail-expand-btn"
                    aria-label="Show tags"
                    aria-expanded="false"
                    onClick={() => handleSetTagsRailExpanded(true)}
                    className="aurora-glass-neutral inline-flex items-center gap-1 px-2.5 py-1 rounded-xl text-[10.5px] font-bold tracking-wider uppercase text-[var(--accent-text)] hover:brightness-[1.04] cursor-pointer transition-all"
                  >
                    <span>{selectedCategory === 'All' ? 'Tags' : `#${selectedCategory}`}</span>
                    <ChevronRight className="w-3.5 h-3.5" />
                  </button>
                </div>
              )}

              {reminderFilter === 'all' && !searchQuery.trim() && (
                <QuickCaptureBar
                  activeCategory={selectedCategory}
                  compact={layoutMode.isCompactHeightLandscape}
                  onQuickSave={handleQuickSaveNote}
                  onExpandToEditor={handleExpandQuickDraft}
                />
              )}

              {reminderFilter !== 'all' ? (
                <RemindersOverview
                  notes={allFilteredNotes}
                  mode={reminderFilter}
                  nowMs={reminderClock}
                  onOpenNote={stableOnSelectNote}
                  onComplete={handleCompleteReminder}
                  onSnooze={handleSnoozeReminder}
                  onShowAllNotes={() => setReminderFilter('all')}
                />
              ) : allFilteredNotes.length === 0 ? (
                <div className={`${layoutMode.isCompactHeightLandscape ? 'py-8' : 'py-16'} text-center flex flex-col items-center justify-center`}>
                  <div className="aurora-glass-tinted w-14 h-14 rounded-2xl flex items-center justify-center text-[var(--accent-text)] mb-3">
                    <FileText className="w-7 h-7 stroke-[1.5]" />
                  </div>
                  <h3 className="font-bold text-base text-[#1E1A24] dark:text-[#F7EEFC] mb-1">
                    {searchQuery ? 'No matching notes found' : 'No notes yet'}
                  </h3>
                  <p className="text-xs text-[#797487] dark:text-[#A39BAC] max-w-xs">
                    {searchQuery
                      ? 'Try a different keyword or reset the filter.'
                      : 'Use the quick note bar above or tap + to write a note.'}
                  </p>
                </div>
              ) : (
                <MorphingNotesGrid
                  isGridView={isGridView}
                  isActiveTab={activeTab === 'notes'}
                  itemIds={filteredNoteIds}
                  lockedItemIds={pinnedNoteIds}
                  onHoldNote={stableOnHoldStart}
                  onReleaseHoldWithoutDrag={stableOnHoldRelease}
                  onReorderNotes={stableOnReorderNotes}
                >
                  {allFilteredNotes.map((note) => (
                    <div key={note.id} className="w-full">
                      <NoteCard
                        note={note}
                        isGridView={isGridView}
                        searchQuery={searchQuery}
                        animateMovement={note.id === lastPinnedId}
                        isSelectionMode={activeTab === 'notes' && selectedNoteIds.length > 0}
                        isSelected={activeTab === 'notes' && selectedNoteIds.includes(note.id)}
                        onToggleSelection={stableOnToggleSelection}
                        disableInternalLongPress={true}
                        onSelect={stableOnSelectNote}
                        onTogglePin={stableOnTogglePin}
                        onArchive={stableOnArchiveNote}
                        onUnarchive={stableOnUnarchiveNote}
                        onHide={stableOnHideNote}
                        onDelete={stableOnDeleteNote}
                        onShare={stableOnShareNote}
                        onEditDetails={stableOnEditDetails}
                        onToggleCheckItem={stableOnToggleCheckItem}
                        onDeleteTag={stableOnDeleteTag}
                      />
                    </div>
                  ))}
                </MorphingNotesGrid>
              )}
            </div>
          </div>
        </section>

        {/* Tab 1: Archive (warmed after first frame, then permanently mounted) */}
        <section
          ref={(el) => {
            tabPanelRefs.current[1] = el;
          }}
          data-tab-panel="archive"
          data-active={activeTab === 'archive'}
          aria-hidden={activeTab !== 'archive'}
          className={getTabPanelClassName('archive')}
        >
          {(secondaryTabsReady || activeTab === 'archive') && (
            <div
              className={
                tagRailVisibility.showLeftTagRailPanel
                  ? `flex items-start ${layoutMode.isCompactHeightLandscape ? 'gap-2.5' : 'gap-4'}`
                  : 'block'
              }
            >
              {tagRailVisibility.showLeftTagRailToggle ? (
                tagRailVisibility.showLeftTagRailPanel ? (
                  <aside
                    className={`shrink-0 sticky overflow-y-auto no-scrollbar ${
                      layoutMode.isCompactHeightLandscape
                        ? 'top-12 w-36 max-h-[calc(100vh-88px)]'
                        : 'top-20 w-44 max-h-[calc(100vh-120px)]'
                    }`}
                  >
                    <CategoryFilterBar
                      orientation="vertical"
                      currentCategory={selectedArchiveCategory}
                      onSelectCategory={setSelectedArchiveCategory}
                      customCategories={archiveTagSummary.tags}
                      onAddCategory={handleAddCategory}
                      onRemoveCategory={handleRemoveCategory}
                      counts={archiveTagSummary.counts}
                      allowCreateTag={false}
                      allowDeleteTag={false}
                      onCollapseRail={() => handleSetTagsRailExpanded(false)}
                    />
                  </aside>
                ) : null
              ) : (
                <div className="mb-2.5">
                  <CategoryFilterBar
                    orientation="horizontal"
                    currentCategory={selectedArchiveCategory}
                    onSelectCategory={setSelectedArchiveCategory}
                    customCategories={archiveTagSummary.tags}
                    onAddCategory={handleAddCategory}
                    onRemoveCategory={handleRemoveCategory}
                    counts={archiveTagSummary.counts}
                    allowCreateTag={false}
                    allowDeleteTag={false}
                  />
                </div>
              )}

              <div className="flex-1 min-w-0">
                {tagRailVisibility.showLeftTagRailToggle && !tagRailVisibility.showLeftTagRailPanel && (
                  <div className="mb-2 flex items-center">
                    <button
                      type="button"
                      data-testid="tags-rail-expand-btn"
                      aria-label="Show tags"
                      aria-expanded="false"
                      onClick={() => handleSetTagsRailExpanded(true)}
                      className="inline-flex items-center gap-1 px-2.5 py-1 rounded-xl bg-white/95 dark:bg-[#1B1524] border border-[var(--card-border)] text-[10.5px] font-bold tracking-wider uppercase text-[var(--accent-text)] hover:bg-[var(--badge-bg)] shadow-xs cursor-pointer transition-colors"
                    >
                      <span>{selectedArchiveCategory === 'All' ? 'Tags' : `#${selectedArchiveCategory}`}</span>
                      <ChevronRight className="w-3.5 h-3.5" />
                    </button>
                  </div>
                )}
                {archivedFilteredNotes.length === 0 ? (
                  <div className={`${layoutMode.isCompactHeightLandscape ? 'py-8' : 'py-16'} text-center flex flex-col items-center justify-center`}>
                    <div className="w-14 h-14 rounded-2xl bg-[var(--badge-bg)] border border-[var(--card-border)] flex items-center justify-center text-[var(--accent-text)] mb-3 shadow-sm">
                      <Archive className="w-7 h-7 stroke-[1.5]" />
                    </div>
                    <h3 className="font-bold text-base text-[#1E1A24] dark:text-[#F7EEFC] mb-1">
                      {searchQuery ? 'No matching notes found' : 'No archived notes'}
                    </h3>
                    <p className="text-xs text-[#797487] dark:text-[#A39BAC] max-w-xs mb-5">
                      {searchQuery
                        ? 'Try a different keyword or reset the filter.'
                        : 'Hold any note in the Notes menu to archive one or multiple notes as read-only.'}
                    </p>
                  </div>
                ) : (
                  <MorphingNotesGrid
                    isGridView={isGridView}
                    isActiveTab={activeTab === 'archive'}
                    itemIds={archivedNoteIds}
                    lockedItemIds={[]}
                    onHoldNote={stableOnHoldStart}
                    onReleaseHoldWithoutDrag={stableOnHoldRelease}
                    onReorderNotes={stableOnReorderNotes}
                  >
                    {archivedFilteredNotes.map((note) => (
                      <div key={note.id} className="w-full">
                        <NoteCard
                          note={note}
                          isGridView={isGridView}
                          searchQuery={searchQuery}
                          animateMovement={false}
                          isSelectionMode={activeTab === 'archive' && selectedNoteIds.length > 0}
                          isSelected={activeTab === 'archive' && selectedNoteIds.includes(note.id)}
                          onToggleSelection={stableOnToggleSelection}
                          disableInternalLongPress={true}
                          onSelect={stableOnSelectNote}
                          onTogglePin={stableOnTogglePin}
                          onArchive={stableOnArchiveNote}
                          onUnarchive={stableOnUnarchiveNote}
                          onDelete={stableOnDeleteNote}
                          onShare={stableOnShareNote}
                          onEditDetails={stableOnEditDetails}
                          onToggleCheckItem={stableOnToggleCheckItem}
                        />
                      </div>
                    ))}
                  </MorphingNotesGrid>
                )}
              </div>
            </div>
          )}
        </section>

        {/* Tab 2: Trash (warmed after first frame, then permanently mounted) */}
        <section
          ref={(el) => {
            tabPanelRefs.current[2] = el;
          }}
          data-tab-panel="trash"
          data-active={activeTab === 'trash'}
          aria-hidden={activeTab !== 'trash'}
          className={getTabPanelClassName('trash')}
        >
          {(secondaryTabsReady || activeTab === 'trash') && (
            <TrashView
              trashedNotes={trashedNotes}
              searchQuery={searchQuery}
              onSearchChange={setSearchQuery}
              isGridView={isGridView}
              isActiveTab={activeTab === 'trash'}
              compactLandscape={layoutMode.isCompactHeightLandscape}
              onSelectNote={(selected) => {
                captureFabOrigin();
                setActiveNote(selected);
              }}
              onRestoreNote={handleRestoreNote}
              onPermanentDelete={handlePermanentDelete}
              onEmptyTrash={handleEmptyTrash}
            />
          )}
        </section>

        {/* Tab 3: Settings (warmed after first frame, then permanently mounted) */}
        <section
          ref={(el) => {
            tabPanelRefs.current[3] = el;
          }}
          data-tab-panel="settings"
          data-active={activeTab === 'settings'}
          aria-hidden={activeTab !== 'settings'}
          className={getTabPanelClassName('settings')}
        >
          {(secondaryTabsReady || activeTab === 'settings') && (
            <SettingsPage
              currentTheme={theme}
              onSelectTheme={handleSelectTheme}
              isFollowSystemColorsSupported={isFollowSystemColorsSupported}
              isFollowSystemColorsEnabled={effectiveFollowSystemColors}
              onToggleFollowSystemColors={handleToggleFollowSystemColors}
              isHapticsEnabled={isHapticsEnabled}
              onToggleHaptics={handleToggleHaptics}
              isPerformanceModeEnabled={isPerformanceModeEnabled}
              onTogglePerformanceMode={handleTogglePerformanceMode}
              isDbEncryptionEnabled={true}
              storageStats={storageStats}
              lastCleanupSummary={lastCleanupSummary}
              onCleanUpOrphanedFiles={handleCleanUpOrphanedFiles}
              customCategories={customCategories}
              onAddCategory={handleAddCategory}
              onRemoveCategory={handleRemoveCategory}
              notes={notes.filter((n) => !n.isHidden)}
              allNotes={notes}
              hiddenCategories={hiddenCustomTags}
              onImportBackup={handleImportBackup}
              onOpenWelcomeTour={() => setIsWelcomeOpen(true)}
              onOpenWhatsNew={() => setIsWhatsNewOpen(true)}
              onWipeData={() => {
                localStorage.removeItem(STORAGE_NOTES_KEY);
                localStorage.removeItem('aurora_user_tags_v2');
                localStorage.removeItem('aurora_hidden_tags_v1');
                syncNotesToPrivateExternalStorage([], isDbEncryptionEnabled, true);
                setNotes([]);
                setCustomCategories([]);
                setHiddenCustomTags([]);
                setSelectedCategory('All');
                setSelectedHiddenCategory('All');
                setSelectedNoteIds([]);
                setHiddenSelectedIds([]);
                setLastCleanupSummary('Wiped all notes and cleaned private external storage');
              }}
            />
          )}
        </section>
      </main>
      </>
      )}

      {/* Batch Delete Confirmation Modal */}
      {showBatchDeleteConfirm && selectedNoteIds.length > 0 && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-xs animate-fade-in"
          onClick={() => setShowBatchDeleteConfirm(false)}
        >
          <div
            className="w-full max-w-sm rounded-2xl bg-white dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742] shadow-2xl p-5 space-y-4"
            onClick={(e) => e.stopPropagation()}
          >
            <h3 className="font-bold text-sm text-[#1E1A24] dark:text-[#F7EEFC]">
              Move {selectedNoteIds.length} Selected {selectedNoteIds.length === 1 ? 'Note' : 'Notes'} to Trash?
            </h3>
            <p className="text-xs text-[#484455] dark:text-[#A39BAC] leading-relaxed">
              Move {selectedNoteIds.length} selected {selectedNoteIds.length === 1 ? 'note' : 'notes'} to Trash? You can restore them anytime from the Trash tab.
            </p>
            <div className="flex items-center justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowBatchDeleteConfirm(false)}
                className="px-3.5 py-2 rounded-xl text-xs font-semibold text-[#484455] dark:text-[#A39BAC] border border-[#EADBFC] dark:border-[#322742] cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  setShowBatchDeleteConfirm(false);
                  handleDeleteNotesBatch(selectedNoteIds);
                }}
                className="px-4 py-2 rounded-xl text-xs font-bold text-white bg-rose-600 hover:bg-rose-700 cursor-pointer"
              >
                Move to Trash ({selectedNoteIds.length})
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Batch Tag Together Modal (Opened when selecting multiple notes and tapping Tag) */}
      {showBatchTagModal && (isHiddenSpaceOpen ? hiddenSelectedIds.length > 0 : selectedNoteIds.length > 0) && (
        <div
          data-testid="batch-tag-modal"
          className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-xs animate-fade-in"
          onClick={() => {
            setShowBatchTagModal(false);
            setBatchTagInput('');
          }}
        >
          <div
            className={`w-full max-w-sm max-h-[calc(100vh-24px)] overflow-y-auto rounded-2xl bg-white dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742] shadow-2xl ${
              layoutMode.isCompactHeightLandscape ? 'p-4 space-y-3' : 'p-5 space-y-4'
            }`}
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between">
              <h3 className="font-bold text-sm text-[#1E1A24] dark:text-[#F7EEFC] flex items-center gap-1.5">
                <Tag className="w-4 h-4 text-[var(--accent-text)]" />
                <span>Tag {(isHiddenSpaceOpen ? hiddenSelectedIds : selectedNoteIds).length} Selected Notes</span>
              </h3>
              <button
                type="button"
                aria-label="Close Tag Selected Notes"
                onClick={() => {
                  setShowBatchTagModal(false);
                  setBatchTagInput('');
                }}
                className="p-1 rounded-lg text-[#797487] hover:text-[#1E1A24] dark:text-[#A39BAC] dark:hover:text-white cursor-pointer"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <p className="text-xs text-[#484455] dark:text-[#A39BAC] leading-relaxed">
              Create a new tag or choose from already existing tags to group the selected notes together.
            </p>

            {/* Small textbox to create a new tag for the selected notes */}
            <div className="flex gap-2">
              <input
                type="text"
                data-testid="batch-tag-input"
                placeholder="Create new tag..."
                value={batchTagInput}
                onChange={(e) => setBatchTagInput(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter') {
                    e.preventDefault();
                    handleAddBatchTagInput(e);
                  }
                }}
                className="flex-1 min-w-[110px] text-xs px-3 py-2 rounded-xl bg-[#FAF8FB] dark:bg-[#120E17] border border-[#EADBFC] dark:border-[#322742] text-[#1E1A24] dark:text-[#F7EEFC] focus:outline-none focus:border-[var(--primary-purple)]"
              />
              <button
                type="button"
                data-testid="batch-tag-add-btn"
                onClick={handleAddBatchTagInput}
                className="shrink-0 min-w-[64px] px-3 py-2 rounded-xl bg-[var(--badge-bg)] text-[var(--accent-text)] text-xs font-semibold flex items-center justify-center gap-1 border border-[var(--card-border)] cursor-pointer"
              >
                <Plus className="w-3.5 h-3.5" />
                <span>Add</span>
              </button>
            </div>

            {/* Existing Tags List (strictly isolated between Regular vs Hidden Space) */}
            {(() => {
              const allTags = isHiddenSpaceOpen
                ? Array.from(new Set([...hiddenTagSummary.tags, ...batchSelectedTags])).filter(
                    (t) => t.trim() && t.toLowerCase() !== 'all'
                  )
                : Array.from(
                    new Set([
                      ...customCategories,
                      ...notes.filter((n) => !n.isHidden).flatMap((n) => n.tags || []),
                      ...batchSelectedTags,
                    ])
                  ).filter((t) => t.trim() && t.toLowerCase() !== 'all');

              if (allTags.length === 0) return null;

              return (
                <div>
                  <label className="block text-[10px] font-bold tracking-wider uppercase text-[#797487] dark:text-[#A39BAC] mb-2">
                    Existing Tags
                  </label>
                  <div className="flex flex-wrap gap-1.5 max-h-36 overflow-y-auto">
                    {allTags.map((tag) => {
                      const isPicked = batchSelectedTags.some(
                        (t) => t.toLowerCase() === tag.toLowerCase()
                      );
                      return (
                        <button
                          key={tag}
                          type="button"
                          onClick={() => {
                            setBatchSelectedTags((prev) =>
                              isPicked
                                ? prev.filter((t) => t.toLowerCase() !== tag.toLowerCase())
                                : [...prev, tag]
                            );
                          }}
                          className={`px-2.5 py-1.5 rounded-xl text-xs font-semibold border transition-all cursor-pointer flex items-center gap-1 ${
                            isPicked
                              ? 'bg-[var(--primary-purple)] text-white border-[var(--primary-purple)] shadow-xs'
                              : 'bg-[#FAF8FB] dark:bg-[#120E17] text-[var(--accent-text)] border-[var(--card-border)] hover:bg-[var(--badge-bg)]'
                          }`}
                        >
                          <span>#{tag}</span>
                          {isPicked && <Check className="w-3 h-3 stroke-[2.5]" />}
                        </button>
                      );
                    })}
                  </div>
                </div>
              );
            })()}

            <div className="flex items-center justify-end gap-2 pt-1">
              <button
                type="button"
                onClick={() => {
                  setShowBatchTagModal(false);
                  setBatchTagInput('');
                }}
                className="px-3.5 py-2 rounded-xl text-xs font-semibold text-[#484455] dark:text-[#A39BAC] border border-[#EADBFC] dark:border-[#322742] cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="button"
                data-testid="batch-tag-apply-btn"
                onClick={handleApplyBatchTags}
                className="px-4 py-2 rounded-xl text-xs font-bold text-white bg-[linear-gradient(135deg,var(--primary-purple),var(--secondary-purple))] shadow-xs flex items-center gap-1.5 active:scale-95 cursor-pointer"
              >
                <Check className="w-3.5 h-3.5 stroke-[2.5]" />
                <span>Apply Tags</span>
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Edit Note Details Modal (Opened via Long-Press on Notes in the Main Menu) */}
      {editingDetailsNote && (
        <div
          data-testid="edit-note-details-modal"
          className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-xs animate-fade-in"
          onClick={() => setEditingDetailsNote(null)}
        >
          <div
            className={`w-full max-w-md max-h-[calc(100vh-24px)] overflow-y-auto rounded-2xl bg-white dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742] shadow-2xl ${
              layoutMode.isCompactHeightLandscape ? 'p-4 space-y-3' : 'p-5 space-y-4'
            }`}
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between pb-2 border-b border-[#EADBFC] dark:border-[#322742]">
              <h3 className="font-bold text-base text-[#1E1A24] dark:text-[#F7EEFC]">
                Edit Note Details
              </h3>
              <button
                type="button"
                aria-label="Close Edit Note Details"
                onClick={() => setEditingDetailsNote(null)}
                className="p-1 rounded-lg text-[#797487] hover:text-[#1E1A24] dark:text-[#A39BAC] dark:hover:text-white cursor-pointer"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            {/* Note Title */}
            <div>
              <label className="block text-xs font-semibold text-[#797487] dark:text-[#A39BAC] mb-1">
                TITLE
              </label>
              <input
                type="text"
                aria-label="Edit note details title"
                value={detailsTitle}
                onChange={(e) => setDetailsTitle(e.target.value)}
                placeholder="Note Title..."
                className="w-full text-sm px-3 py-2 rounded-xl bg-[#FAF8FB] dark:bg-[#120E17] border border-[#EADBFC] dark:border-[#322742] text-[#1E1A24] dark:text-[#F7EEFC] focus:outline-none focus:border-[var(--primary-purple)]"
              />
            </div>

            {/* Category Select */}
            <div>
              <label className="block text-xs font-semibold text-[#797487] dark:text-[#A39BAC] mb-1">
                CATEGORY
              </label>
              <select
                value={detailsCategory}
                onChange={(e) => setDetailsCategory(e.target.value)}
                className="w-full text-sm px-3 py-2 rounded-xl bg-[#FAF8FB] dark:bg-[#120E17] border border-[#EADBFC] dark:border-[#322742] text-[#1E1A24] dark:text-[#F7EEFC] focus:outline-none focus:border-[var(--primary-purple)]"
              >
                {Array.from(
                  new Set([
                    'General',
                    'Personal',
                    'Work',
                    'Ideas',
                    'Checklist',
                    'Journal',
                    ...(editingDetailsNote.isHidden ? hiddenTagSummary.tags : customCategories),
                    ...detailsTags,
                  ])
                ).map((cat) => (
                  <option key={cat} value={cat}>
                    {cat}
                  </option>
                ))}
              </select>
            </div>

            {/* Tags Feature */}
            <div>
              <label className="block text-xs font-semibold text-[#797487] dark:text-[#A39BAC] mb-1">
                TAGS
              </label>
              <div className="flex items-center gap-1.5 flex-wrap mb-2">
                {detailsTags.map((tag) => (
                  <span
                    key={tag}
                    className="inline-flex items-center gap-1 text-xs font-medium px-2.5 py-1 rounded-lg bg-[var(--badge-bg)] text-[var(--accent-text)] border border-[var(--card-border)]"
                  >
                    <Tag className="w-3 h-3" />
                    <span>#{tag}</span>
                    <button
                      type="button"
                      onClick={() => handleRemoveDetailsTag(tag)}
                      className="hover:text-rose-600 dark:hover:text-rose-400 ml-0.5 cursor-pointer"
                    >
                      ✕
                    </button>
                  </span>
                ))}
              </div>

              <div className="flex gap-2">
                <input
                  type="text"
                  placeholder="Add tag name..."
                  value={detailsNewTagInput}
                  onChange={(e) => setDetailsNewTagInput(e.target.value)}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter') {
                      e.preventDefault();
                      handleAddDetailsTag(e);
                    }
                  }}
                  className="flex-1 min-w-[110px] text-xs px-3 py-2 rounded-xl bg-[#FAF8FB] dark:bg-[#120E17] border border-[#EADBFC] dark:border-[#322742] text-[#1E1A24] dark:text-[#F7EEFC] focus:outline-none"
                />
                <button
                  type="button"
                  onClick={handleAddDetailsTag}
                  className="shrink-0 min-w-[64px] px-3 py-2 rounded-xl bg-[var(--badge-bg)] text-[var(--accent-text)] text-xs font-semibold flex items-center justify-center gap-1 border border-[var(--card-border)] cursor-pointer"
                >
                  <Plus className="w-3.5 h-3.5" />
                  <span>Add</span>
                </button>
              </div>
            </div>

            {/* Pin Toggle */}
            <div className="flex items-center justify-between pt-1">
              <span className="text-xs font-semibold text-[#1E1A24] dark:text-[#F7EEFC]">
                Pin note to top
              </span>
              <button
                type="button"
                onClick={() => setDetailsIsPinned(!detailsIsPinned)}
                className={`p-2 rounded-xl border transition-all cursor-pointer ${
                  detailsIsPinned
                    ? 'bg-[var(--badge-bg)] text-[var(--accent-text)] border-[var(--primary-purple)]'
                    : 'bg-[#FAF8FB] dark:bg-[#120E17] text-[#797487] border-[#EADBFC] dark:border-[#322742]'
                }`}
              >
                <Pin className={`w-4 h-4 ${detailsIsPinned ? 'fill-current' : ''}`} />
              </button>
            </div>

            {/* Submit Save */}
            <div className="flex justify-end gap-2 pt-2">
              <button
                type="button"
                onClick={() => setEditingDetailsNote(null)}
                className="px-4 py-2 rounded-xl text-xs font-semibold text-[#797487] hover:bg-[#FAF8FB] dark:hover:bg-[#120E17] cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="button"
                data-testid="save-note-details-submit-btn"
                onClick={handleSaveEditedNoteDetails}
                className="px-5 py-2 rounded-xl text-xs font-semibold text-white bg-[linear-gradient(135deg,var(--primary-purple),var(--secondary-purple))] shadow-sm flex items-center gap-1.5 active:scale-95 cursor-pointer"
              >
                <Check className="w-4 h-4 stroke-[2.5]" />
                <span>Save Note</span>
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Share & Export Modal */}
      {notesToShare.length > 0 && (
        <ShareNoteModal
          notes={notesToShare}
          onClose={() => setNotesToShare([])}
        />
      )}

      {/* Floating Circular UI Element in the Down Right Corner (only on active regular Notes tab when not holding/selecting a note) */}
      {!isHiddenSpaceOpen && activeTab === 'notes' && selectedNoteIds.length === 0 && (
        <motion.button
          ref={fabButtonRef}
          type="button"
          onClick={(e) => handleCreateNote(e)}
          whileHover={{ scale: 1.1 }}
          whileTap={{ scale: 0.92 }}
          aria-label="Create note"
          data-testid="fab-create-note"
          className={`fixed z-40 rounded-full text-white border-0 flex items-center justify-center cursor-pointer transition-all duration-200 group ${
            isPerformanceModeEnabled
              ? 'bg-[#6929F5] dark:bg-[#8347F0] shadow-[0_2px_6px_rgba(30,26,36,0.20)] hover:bg-[#5925DC] dark:hover:bg-[#7839EE]'
              : 'bg-[linear-gradient(180deg,rgba(255,255,255,0.14)_0%,rgba(255,255,255,0)_52%,rgba(184,107,255,0.14)_100%),linear-gradient(135deg,rgba(105,41,245,0.86)_0%,rgba(123,53,232,0.84)_50%,rgba(184,107,255,0.86)_100%)] dark:bg-[linear-gradient(180deg,rgba(255,255,255,0.12)_0%,rgba(255,255,255,0)_52%,rgba(184,107,255,0.16)_100%),linear-gradient(135deg,rgba(105,41,245,0.88)_0%,rgba(123,53,232,0.84)_50%,rgba(184,107,255,0.86)_100%)] backdrop-blur-[10px] backdrop-saturate-150 shadow-[inset_0_1px_1.5px_rgba(255,255,255,0.22),0_8px_24px_-4px_rgba(105,41,245,0.44)] dark:shadow-[inset_0_1px_1.5px_rgba(255,255,255,0.20),0_10px_28px_-4px_rgba(105,41,245,0.52)] hover:shadow-[inset_0_1px_1.5px_rgba(255,255,255,0.28),0_12px_30px_-4px_rgba(105,41,245,0.58)]'
          } ${
            layoutMode.isCompactHeightLandscape
              ? pendingUndo
                ? 'bottom-[74px] right-3 w-11 h-11'
                : 'bottom-2.5 right-3 w-11 h-11'
              : pendingUndo
                ? 'bottom-[156px] right-4 sm:bottom-8 sm:right-8 w-14 h-14'
                : 'bottom-24 right-4 sm:bottom-8 sm:right-8 w-14 h-14'
          }`}
        >
          <Plus
            className={`${
              layoutMode.isCompactHeightLandscape ? 'w-5 h-5' : 'w-7 h-7'
            } stroke-[2.5] transition-transform duration-300 group-hover:rotate-90`}
          />
        </motion.button>
      )}

      {/* Floating Undo Snackbar (sits cleanly above bottom navbar) */}
      <AnimatePresence>
        {pendingUndo && !activeNote && (
          <motion.div
            key={pendingUndo.id}
            role="status"
            aria-live="polite"
            data-testid="undo-snackbar"
            data-no-tab-swipe="true"
            initial={{ opacity: 0, y: 16, scale: 0.96 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: 14, scale: 0.96 }}
            transition={{ duration: 0.2, ease: [0.22, 1, 0.36, 1] }}
            className={`fixed left-1/2 -translate-x-1/2 z-50 w-[min(92vw,380px)] rounded-2xl px-3.5 py-2.5 bg-[#1E1828]/95 dark:bg-[#2A203A]/95 text-[#F7EEFC] border border-[var(--card-border)] shadow-[0_12px_32px_rgba(18,12,28,0.45)] backdrop-blur-md flex items-center justify-between gap-3 ${
              layoutMode.isCompactHeightLandscape ? 'bottom-16' : 'bottom-[88px] sm:bottom-24'
            }`}
          >
            <span className="text-[12.5px] font-medium truncate">{pendingUndo.message}</span>
            <div className="flex items-center gap-1.5 shrink-0">
              <button
                type="button"
                data-testid="undo-snackbar-action-btn"
                onClick={handleUndoPendingAction}
                className="px-2.5 py-1 rounded-xl bg-[var(--primary-purple)] hover:brightness-110 text-white text-[11.5px] font-bold flex items-center gap-1 cursor-pointer active:scale-95 transition-all"
              >
                <RotateCcw className="w-3 h-3" />
                <span>Undo</span>
              </button>
              <button
                type="button"
                aria-label="Dismiss undo notice"
                onClick={() => {
                  if (undoTimerRef.current !== null) {
                    window.clearTimeout(undoTimerRef.current);
                    undoTimerRef.current = null;
                  }
                  setPendingUndo(null);
                }}
                className="p-1 rounded-lg text-[#B8AEC9] hover:text-white cursor-pointer"
              >
                <X className="w-3.5 h-3.5" />
              </button>
            </div>
          </motion.div>
        )}
      </AnimatePresence>

      {/* Liquid Navigation Bar & Selection Action Navbar */}
      <LiquidNavbar
        activeTab={activeTab}
        pendingTab={pendingNavTab}
        isNavTransitionPending={isNavTransitionPending}
        onChangeTab={handleSelectNavTab}
        archivedCount={archivedNotes.length}
        trashCount={trashedNotes.length}
        isHapticsEnabled={isHapticsEnabled}
        isPerformanceMode={isPerformanceModeEnabled}
        selectedCount={isHiddenSpaceOpen ? hiddenSelectedIds.length : selectedNoteIds.length}
        isArchiveTab={activeTab === 'archive'}
        isHiddenSpace={isHiddenSpaceOpen}
        compactLandscape={layoutMode.isCompactHeightLandscape}
        onShareSelected={() => {
          const activeIds = isHiddenSpaceOpen ? hiddenSelectedIds : selectedNoteIds;
          const pool = isHiddenSpaceOpen ? hiddenFilteredNotes : currentTabNotes;
          const firstSelectedOnly = resolveFirstSelectedNoteForShare(pool, activeIds);
          if (firstSelectedOnly.length > 0) {
            setNotesToShare(firstSelectedOnly);
          }
        }}
        onTagSelected={handleOpenBatchTagModal}
        onHideSelected={() => handleHideNotesBatch(selectedNoteIds)}
        onArchiveOrRestoreSelected={() => {
          if (isHiddenSpaceOpen) {
            handleRestoreHiddenNotesBatch(hiddenSelectedIds);
          } else if (activeTab === 'archive') {
            handleUnarchiveNotesBatch(selectedNoteIds);
          } else {
            handleArchiveNotesBatch(selectedNoteIds);
          }
        }}
        onEditSelected={() => {
          const activeIds = isHiddenSpaceOpen ? hiddenSelectedIds : selectedNoteIds;
          const pool = isHiddenSpaceOpen ? hiddenFilteredNotes : currentTabNotes;
          const target = pool.find((n) => activeIds.includes(n.id));
          if (target) {
            openEditNoteDetailsModal(target);
          }
        }}
        onDeleteSelected={() => setShowBatchDeleteConfirm(true)}
        onClearSelection={() => {
          if (isHiddenSpaceOpen) {
            setHiddenSelectedIds([]);
          } else {
            setSelectedNoteIds([]);
          }
        }}
        swipeSyncRef={liquidNavbarSwipeSyncRef}
        onPillScrub={handlePillScrub}
        tapTimingRef={pillTapTimingRef}
      />

      {/* Note Editor Modal with Circular Reveal & Predictive Back */}
      <AnimatePresence>
        {activeNote && (
          <NoteEditorModal
            key={activeNote.id}
            note={activeNote}
            initialSearchQuery={isHiddenSpaceOpen ? hiddenSearchQuery : searchQuery}
            customCategories={
              activeNote.isHidden
                ? hiddenTagSummary.tags
                : Array.from(
                    new Set([
                      ...customCategories,
                      ...notes
                        .filter((n) => !n.isDeleted && !n.isHidden)
                        .flatMap((n) => [
                          ...(n.tags || []),
                          ...(n.category && n.category.trim().toLowerCase() !== 'general'
                            ? [n.category]
                            : []),
                        ]),
                    ])
                  ).filter((t) => t.trim() && t.toLowerCase() !== 'all')
            }
            revealOrigin={editorRevealOrigin}
            onSave={handleSaveActiveNote}
            onUnarchive={handleUnarchiveNote}
            onDelete={(id) => handleDeleteNote(id, null)}
            onRestoreFromTrash={handleRestoreNote}
            onPermanentDelete={handlePermanentDelete}
            onCreateTag={activeNote.isHidden ? handleAddHiddenTag : handleAddCategory}
            onClose={() => setActiveNote(null)}
          />
        )}
      </AnimatePresence>

      {/* Welcome Tour Modal on First Launch */}
      <WelcomeTourModal
        isOpen={isWelcomeOpen}
        onClose={handleCloseWelcome}
      />

      {/* Due Reminder Floating Alert Banner */}
      {!isWelcomeOpen && !isWhatsNewOpen && !isNativeLocked && dueReminderNotes.length > 0 && (
        <DueReminderBanner
          note={dueReminderNotes[0]}
          remainingCount={dueReminderNotes.length - 1}
          onOpenNote={(note) => {
            handleSelectNavTab('notes');
            setActiveNote(note);
          }}
          onComplete={handleCompleteReminder}
          onSnooze={handleSnoozeReminder}
          onDismiss={handleDismissReminderAlert}
        />
      )}

      {/* What's New Introduction Modal (Shown once after update restart) */}
      <WhatsNewModal
        isOpen={!isWelcomeOpen && isWhatsNewOpen}
        onClose={handleCloseWhatsNew}
      />
    </div>
  );
}
