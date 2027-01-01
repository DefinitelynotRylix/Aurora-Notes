import React, { useState, useRef, useEffect, useCallback, useMemo } from 'react';
import { motion } from 'motion/react';
import {
  Note,
  ChecklistItem,
  NoteImage,
  PageBackground,
  StrokeTool,
  SerializedInkPage,
  SerializedInkStroke,
  NoteTheme,
  ReminderRepeat,
} from '../types';
import {
  Check,
  CheckSquare,
  Folder,
  Bold,
  Italic,
  Underline,
  Strikethrough,
  AlignLeft,
  AlignCenter,
  AlignRight,
  List,
  ListOrdered,
  ArrowLeft,
  Share2,
  ArchiveRestore,
  RotateCcw,
  Trash2,
  Clock,
  Image as ImageIcon,
  Maximize2,
  Minimize2,
  Undo2,
  Redo2,
  Paintbrush,
  Keyboard,
  X,
  Plus,
  Tag,
  Pencil,
  LayoutTemplate,
  Shield,
  Highlighter,
  Eraser,
  Bell,
  BellRing,
  Search,
  ChevronUp,
  ChevronDown,
  MoreVertical,
} from 'lucide-react';
import {
  findSearchMatchRanges,
  stepMatchIndex,
  formatMatchCounter,
} from '../utils/searchHighlight';
import {
  convertPlainTextToLinkedHtml,
  linkifyDomContainer,
  openUrlInDefaultBrowser,
} from '../utils/linkUtils';
import {
  computeWordAndLetterCounts,
  createEditorHistory,
  pushEditorHistory,
  breakEditorHistoryGroup,
  replacePresentEditorHistory,
  undoEditorHistory,
  redoEditorHistory,
  canUndoEditorHistory,
  canRedoEditorHistory,
  getNoteReadOnlyState,
  addTagToNoteList,
  toggleTagMembership,
  normalizeTagInput,
  getNoteImageClassName,
  NoteTextAlign,
  normalizeNoteTextAlign,
  NoteCardColor,
  NOTE_CARD_COLORS,
  normalizeNoteCardColor,
  NoteHighlightColor,
  NOTE_HIGHLIGHT_COLORS,
  normalizeHighlightColor,
  EditorHistoryState,
  SaveButtonVisualState,
  SAVE_FEEDBACK_HOLD_MS,
  getSaveButtonVisualState,
  isPointStrictlyInsideRects,
  sanitizeNoteHtml,
} from '../utils/editorRules';
import {
  NOTE_THEMES,
  buildTemplateTitle,
  getNoteThemePalette,
  normalizeNoteTheme,
  type NoteTemplate,
} from '../utils/noteThemes';
import {
  NoteTemplatesModal,
  NoteThemeBackdrop,
  NoteThemeMiniPreview,
} from './NoteThemeTemplatesUI';
import {
  applyStrokeReplacement,
  getPaintbrushToggleState,
  loadLatestHandwritingOptions,
  resolveInitialHandwritingTool,
  resolveNoteTypeOnSave,
  saveLatestHandwritingOptions,
  setStrokesErasedState,
} from '../utils/handwriting';
import { HandwritingCanvas, generateInkPreviewDataUrl } from './HandwritingCanvas';
import { ShareNoteModal } from './ShareNoteModal';
import { ReminderPicker } from './ReminderPicker';
import {
  formatReminderShortLabel,
  getReminderStatus,
  normalizeReminderAt,
  normalizeReminderRepeat,
} from '../utils/reminders';

type SerializedInkUndoAction =
  | { type: 'addStroke'; strokeId: string }
  | { type: 'eraseStrokes'; strokeIds: string[] }
  | { type: 'replaceStrokes'; removedIds: string[]; addedStrokes: SerializedInkStroke[] }
  | { type: 'changeBackground'; prevBackground: PageBackground; nextBackground: PageBackground };

interface EditorCaretBookmark {
  field: 'title' | 'body';
  titleCaret?: number | null;
  bodyPath?: number[];
  bodyOffset?: number;
}

interface EditorHistorySnapshot {
  title: string;
  contentHtml: string;
  plainText: string;
  caret?: EditorCaretBookmark | null;
}

function extractEditorPlainText(root: HTMLElement | null): string {
  if (!root) return '';
  const serializeNode = (node: Node): string => {
    if (node.nodeType === Node.TEXT_NODE) {
      return (node.nodeValue || '').replace(/\u00A0/g, ' ').replace(/\u200B/g, '');
    }
    if (node.nodeType !== Node.ELEMENT_NODE) return '';
    const el = node as HTMLElement;
    if (el.classList.contains('aurora-image-block')) {
      return `[IMG:${el.getAttribute('data-image-id') || ''}]`;
    }
    if (el.tagName === 'INPUT') {
      const cb = el as HTMLInputElement;
      return cb.checked || cb.getAttribute('data-checked') === 'true' ? '☑ ' : '☐ ';
    }
    if (el.tagName === 'BR') {
      return '\n';
    }
    let out = '';
    for (let i = 0; i < el.childNodes.length; i++) {
      out += serializeNode(el.childNodes[i]);
    }
    return out;
  };

  const parts: string[] = [];
  let inlineBuf = '';
  const flushInline = () => {
    if (inlineBuf.length > 0) {
      parts.push(inlineBuf);
      inlineBuf = '';
    }
  };

  for (let i = 0; i < root.childNodes.length; i++) {
    const child = root.childNodes[i];
    if (
      child.nodeType === Node.ELEMENT_NODE &&
      ['DIV', 'P', 'H1', 'H2', 'H3', 'LI'].includes((child as HTMLElement).tagName)
    ) {
      flushInline();
      const blockEl = child as HTMLElement;
      if (blockEl.classList.contains('aurora-image-block')) {
        parts.push(`[IMG:${blockEl.getAttribute('data-image-id') || ''}]`);
      } else {
        let blockText = serializeNode(blockEl);
        if (blockText === '\n') {
          blockText = '';
        } else if (blockText.endsWith('\n') && blockEl.lastElementChild?.tagName === 'BR') {
          blockText = blockText.slice(0, -1);
        }
        parts.push(blockText);
      }
    } else {
      inlineBuf += serializeNode(child);
    }
  }
  flushInline();
  return parts.join('\n');
}

interface NoteEditorModalProps {
  note: Note;
  customCategories: string[];
  initialSearchQuery?: string;
  revealOrigin?: { x: number; y: number; radius: number } | null;
  onSave: (updatedNote: Note) => void;
  onUnarchive?: (id: string) => void;
  onDelete?: (id: string) => void;
  onRestoreFromTrash?: (id: string) => void;
  onPermanentDelete?: (id: string) => void;
  onCreateTag?: (tag: string) => void;
  onClose: () => void;
}

export const NoteEditorModal: React.FC<NoteEditorModalProps> = ({
  note,
  customCategories,
  initialSearchQuery = '',
  revealOrigin,
  onSave,
  onUnarchive,
  onDelete,
  onRestoreFromTrash,
  onPermanentDelete,
  onCreateTag,
  onClose,
}) => {
  const readOnlyState = getNoteReadOnlyState(note);
  const isReadOnly = readOnlyState.isReadOnly;
  const isTrashedReadOnly = readOnlyState.mode === 'trashed';
  const [confirmPermanentDelete, setConfirmPermanentDelete] = useState(false);
  const [title, setTitle] = useState(note.title);
  const [tags, setTags] = useState<string[]>(() => {
    if (note.tags && note.tags.length > 0) return note.tags;
    if (
      note.category &&
      note.category.trim() &&
      note.category.trim().toLowerCase() !== 'all' &&
      note.category.trim() !== 'General'
    ) {
      return [note.category.trim()];
    }
    return [];
  });
  const tagsRef = useRef<string[]>(tags);
  tagsRef.current = tags;
  const category =
    tags[0] || (note.category === 'General' ? 'General' : '');
  const [showHandwritingDetailsModal, setShowHandwritingDetailsModal] = useState(false);
  const [detailsTitleInput, setDetailsTitleInput] = useState(note.title);
  const [detailsTagsDraft, setDetailsTagsDraft] = useState<string[]>([]);
  const [detailsNewTagInput, setDetailsNewTagInput] = useState('');
  const [localCreatedTags, setLocalCreatedTags] = useState<string[]>([]);
  const [showShareModal, setShowShareModal] = useState(false);
  const editorOverlayRef = useRef<HTMLDivElement | null>(null);
  const [isOpeningReveal, setIsOpeningReveal] = useState(true);
  const isHiddenNote = Boolean(note.isHidden);
  const [isEditorCaptureShield, setIsEditorCaptureShield] = useState(false);

  useEffect(() => {
    if (!isHiddenNote) return;
    const handleVisibility = () => {
      if (document.visibilityState === 'hidden') {
        setIsEditorCaptureShield(true);
      }
    };
    const handleBlur = () => {
      if (!showShareModal && !showHandwritingDetailsModal) {
        setIsEditorCaptureShield(true);
      }
    };
    const handleFocus = () => {
      if (document.visibilityState === 'visible') {
        setIsEditorCaptureShield(false);
      }
    };
    const handleKey = (e: KeyboardEvent) => {
      const isCaptureKey =
        e.key === 'PrintScreen' ||
        (e.metaKey && e.shiftKey && ['3', '4', '5', 's', 'S'].includes(e.key));
      if (isCaptureKey) {
        setIsEditorCaptureShield(true);
      }
    };
    document.addEventListener('visibilitychange', handleVisibility);
    window.addEventListener('blur', handleBlur);
    window.addEventListener('focus', handleFocus);
    window.addEventListener('keydown', handleKey, true);
    return () => {
      document.removeEventListener('visibilitychange', handleVisibility);
      window.removeEventListener('blur', handleBlur);
      window.removeEventListener('focus', handleFocus);
      window.removeEventListener('keydown', handleKey, true);
    };
  }, [isHiddenNote, showShareModal, showHandwritingDetailsModal]);

  // Active Formatting Modes ('small' | 'medium' | 'large', Bold, Italic, Alignment)
  const [textSizeMode, setTextSizeMode] = useState<'small' | 'medium' | 'large'>('small');
  const [isBoldActive, setIsBoldActive] = useState(false);
  const [isItalicActive, setIsItalicActive] = useState(false);
  const [isUnderlineActive, setIsUnderlineActive] = useState(false);
  const [isStrikethroughActive, setIsStrikethroughActive] = useState(false);
  const [textAlignMode, setTextAlignMode] = useState<NoteTextAlign>('left');
  const textAlignModeRef = useRef<NoteTextAlign>('left');
  textAlignModeRef.current = textAlignMode;
  const [cardColor, setCardColor] = useState<NoteCardColor>(() =>
    normalizeNoteCardColor(note.cardColor)
  );
  const cardColorRef = useRef<NoteCardColor>(cardColor);
  cardColorRef.current = cardColor;
  const baselineCardColorRef = useRef<NoteCardColor>(cardColor);
  const [noteTheme, setNoteTheme] = useState<NoteTheme>(() =>
    normalizeNoteTheme(note.noteTheme)
  );
  const noteThemeRef = useRef<NoteTheme>(noteTheme);
  noteThemeRef.current = noteTheme;
  const baselineNoteThemeRef = useRef<NoteTheme>(noteTheme);
  const [showTemplatesModal, setShowTemplatesModal] = useState(false);
  const [showMoreMenu, setShowMoreMenu] = useState(false);
  const moreMenuRef = useRef<HTMLDivElement | null>(null);
  const [reminderAt, setReminderAt] = useState<number | null>(() =>
    normalizeReminderAt(note.reminderAt)
  );
  const [reminderRepeat, setReminderRepeat] = useState<ReminderRepeat>(() =>
    normalizeReminderRepeat(note.reminderRepeat)
  );
  const reminderAtRef = useRef<number | null>(reminderAt);
  reminderAtRef.current = reminderAt;
  const reminderRepeatRef = useRef<ReminderRepeat>(reminderRepeat);
  reminderRepeatRef.current = reminderRepeat;
  const baselineReminderAtRef = useRef<number | null>(reminderAt);
  const baselineReminderRepeatRef = useRef<ReminderRepeat>(reminderRepeat);
  const [showReminderPicker, setShowReminderPicker] = useState(false);
  const [activeHighlightColor, setActiveHighlightColor] = useState<NoteHighlightColor | null>(null);
  const [showHighlightPopover, setShowHighlightPopover] = useState(false);
  const [showAlignPopover, setShowAlignPopover] = useState(false);
  const highlightPopoverRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    if (!showHighlightPopover && !showAlignPopover && !showMoreMenu) return;
    const handleOutside = (e: PointerEvent) => {
      const target = e.target as Node;
      if (showMoreMenu && moreMenuRef.current && !moreMenuRef.current.contains(target)) {
        setShowMoreMenu(false);
      }
      if (
        (showHighlightPopover || showAlignPopover) &&
        highlightPopoverRef.current &&
        !highlightPopoverRef.current.contains(target)
      ) {
        setShowHighlightPopover(false);
        setShowAlignPopover(false);
      }
    };
    document.addEventListener('pointerdown', handleOutside);
    return () => document.removeEventListener('pointerdown', handleOutside);
  }, [showHighlightPopover, showAlignPopover, showMoreMenu]);

  // Explicit active/inactive toggle states for Checkbox, Bullet List, and Numbered List
  const [isCurrentLineChecklist, setIsCurrentLineChecklist] = useState(false);
  const [isBulletModeActive, setIsBulletModeActive] = useState(false);
  const [isNumberedModeActive, setIsNumberedModeActive] = useState(false);

  const hasInitialInk = Boolean(
    note.noteType === 'HANDWRITING' ||
      note.noteType === 'MIXED' ||
      (note.inkStrokes && note.inkStrokes.some((s) => !s.isErased))
  );
  const isExistingSavedNote = Boolean(
    note.title?.trim() ||
      note.content?.trim() ||
      (note.checklist && note.checklist.length > 0) ||
      (note.images && note.images.length > 0) ||
      hasInitialInk
  );
  const [displayedUpdatedAt, setDisplayedUpdatedAt] = useState<number>(note.updatedAt || Date.now());

  // Save indicator & 3-state checkmark lifecycle: idle (grey) -> dirty (purple) -> saved (green 2.6s) -> idle (grey)
  const [isSavedClean, setIsSavedClean] = useState(isExistingSavedNote);
  const [showSavedIndicator, setShowSavedIndicator] = useState(false);
  const [isRecentlySaved, setIsRecentlySaved] = useState(false);
  const savedResetTimerRef = useRef<number | null>(null);
  const hasUnsavedChangesRef = useRef(false);

  const clearSavedResetTimer = useCallback(() => {
    if (savedResetTimerRef.current !== null) {
      window.clearTimeout(savedResetTimerRef.current);
      savedResetTimerRef.current = null;
    }
  }, []);

  useEffect(() => {
    return () => {
      if (savedResetTimerRef.current !== null) {
        window.clearTimeout(savedResetTimerRef.current);
        savedResetTimerRef.current = null;
      }
    };
  }, []);

  const saveButtonState: SaveButtonVisualState = getSaveButtonVisualState({
    hasUnsavedChanges: !isSavedClean,
    isRecentlySaved,
  });

  const markNoteDirty = useCallback(() => {
    clearSavedResetTimer();
    hasUnsavedChangesRef.current = true;
    setIsSavedClean(false);
    setIsRecentlySaved(false);
    setShowSavedIndicator(false);
  }, [clearSavedResetTimer]);

  // Handwriting Mode toggle state (available on both phones and tablets, finger & stylus)
  const paintbrushState = getPaintbrushToggleState({
    isReadOnly,
  });

  const [isHandwritingMode, setIsHandwritingMode] = useState<boolean>(
    note.noteType === 'HANDWRITING'
  );
  const [initialLatestInkOptions] = useState(() =>
    loadLatestHandwritingOptions(typeof window !== 'undefined' ? window.localStorage : null)
  );
  const [inkPageId] = useState<string>(() => note.inkPages?.[0]?.id || `${note.id}-page-0`);
  const [inkPageBackground, setInkPageBackground] = useState<PageBackground>(
    () => note.inkPages?.[0]?.background || initialLatestInkOptions.background
  );
  const [inkStrokes, setInkStrokes] = useState<SerializedInkStroke[]>(
    () => note.inkStrokes || []
  );
  const [inkSelectedColorArgb, setInkSelectedColorArgb] = useState<number>(
    initialLatestInkOptions.colorArgb
  );
  const [inkSelectedWidthPx, setInkSelectedWidthPx] = useState<number>(
    initialLatestInkOptions.widthPx
  );
  const [inkSelectedEraserRadiusPx, setInkSelectedEraserRadiusPx] = useState<number>(
    initialLatestInkOptions.eraserRadiusPx
  );
  const [inkSelectedTool, setInkSelectedTool] = useState<StrokeTool>(
    () => resolveInitialHandwritingTool()
  );
  const [inkUndoStack, setInkUndoStack] = useState<SerializedInkUndoAction[]>([]);
  const [inkRedoStack, setInkRedoStack] = useState<SerializedInkUndoAction[]>([]);
  const [isFullscreenFocus, setIsFullscreenFocus] = useState(false);

  const latestBodyHtmlRef = useRef<string>(note.content || '');
  const isHandwritingModeRef = useRef<boolean>(isHandwritingMode);
  const inkPageBackgroundRef = useRef<PageBackground>(inkPageBackground);
  const inkStrokesRef = useRef<SerializedInkStroke[]>(inkStrokes);
  const cachedInkPreviewRef = useRef<string | null | undefined>(note.inkPages?.[0]?.previewPng);
  const inkPreviewDirtyRef = useRef<boolean>(false);
  const inkPreviewTimerRef = useRef<number | null>(null);
  isHandwritingModeRef.current = isHandwritingMode;
  inkPageBackgroundRef.current = inkPageBackground;
  inkStrokesRef.current = inkStrokes;

  const [isDarkThemeActive, setIsDarkThemeActive] = useState<boolean>(() =>
    typeof document !== 'undefined' && document.documentElement.classList.contains('dark')
  );
  useEffect(() => {
    if (typeof document === 'undefined' || typeof MutationObserver === 'undefined') return;
    const html = document.documentElement;
    const sync = () => setIsDarkThemeActive(html.classList.contains('dark'));
    sync();
    const observer = new MutationObserver(sync);
    observer.observe(html, { attributes: true, attributeFilter: ['class'] });
    return () => observer.disconnect();
  }, []);

  const isThemeActive = !isHandwritingMode && noteTheme !== 'plain';
  const isCardColorActive = cardColor !== 'default';
  const activeThemePalette = isThemeActive ? getNoteThemePalette(noteTheme) : null;
  const themedEditorStyle = useMemo<React.CSSProperties | undefined>(() => {
    if (!activeThemePalette) return undefined;
    const accent = isDarkThemeActive
      ? activeThemePalette.accentDark
      : activeThemePalette.accentLight;
    const accentSecondary = isDarkThemeActive
      ? activeThemePalette.accentSecondaryDark
      : activeThemePalette.accentSecondaryLight;
    const badge = isDarkThemeActive
      ? activeThemePalette.badgeDark
      : activeThemePalette.badgeLight;
    const border = isDarkThemeActive
      ? activeThemePalette.borderDark
      : activeThemePalette.borderLight;
    return {
      ['--primary-purple' as string]: accent,
      ['--secondary-purple' as string]: accentSecondary,
      ['--accent-text' as string]: accent,
      ['--badge-bg' as string]: badge,
      ['--card-border' as string]: border,
    };
  }, [activeThemePalette, isDarkThemeActive]);

  useEffect(() => {
    return () => {
      if (inkPreviewTimerRef.current !== null) {
        window.clearTimeout(inkPreviewTimerRef.current);
        inkPreviewTimerRef.current = null;
      }
    };
  }, []);

  // Word-aware, delimiter-boundary & paste-isolated Undo & Redo history engine:
  // Typing a whole word continuously groups into one step; spaces, dots, question marks,
  // punctuation, newlines, and pasted items each form discrete steps.
  const initialHistoryDepth = (note.content || '').length > 40_000 ? 120 : 500;
  const historyRef = useRef<EditorHistoryState<EditorHistorySnapshot>>(
    createEditorHistory<EditorHistorySnapshot>(
      {
        title: note.title,
        contentHtml: note.content || '',
        plainText: '',
      },
      initialHistoryDepth
    )
  );
  const baselineSnapshotRef = useRef<EditorHistorySnapshot>({
    title: note.title.trim(),
    contentHtml: note.content || '',
    plainText: '',
  });
  const isTitlePasteRef = useRef(false);
  const isBodyPasteRef = useRef(false);
  const [canUndo, setCanUndo] = useState(false);
  const [canRedo, setCanRedo] = useState(false);

  const captureCaretBookmark = useCallback(
    (preferredField?: 'title' | 'body'): EditorCaretBookmark | null => {
      const titleEl = titleInputRef.current;
      const root = editorRef.current;
      const isTitleActive =
        preferredField === 'title' ||
        (preferredField !== 'body' && titleEl && document.activeElement === titleEl);

      if (isTitleActive && titleEl) {
        return {
          field: 'title',
          titleCaret: titleEl.selectionStart ?? titleEl.value.length,
        };
      }

      if (root) {
        const sel = window.getSelection();
        if (sel && sel.rangeCount > 0) {
          const range = sel.getRangeAt(0);
          let node: Node | null = range.startContainer;
          if (root.contains(node)) {
            const path: number[] = [];
            while (node && node !== root) {
              const parent: Node | null = node.parentNode;
              if (!parent) break;
              const idx = Array.prototype.indexOf.call(parent.childNodes, node);
              if (idx < 0) break;
              path.unshift(idx);
              node = parent;
            }
            if (node === root) {
              return {
                field: 'body',
                bodyPath: path,
                bodyOffset: range.startOffset,
              };
            }
          }
        }
        return { field: 'body' };
      }
      return null;
    },
    []
  );

  const restoreCaretBookmark = useCallback((bookmark?: EditorCaretBookmark | null) => {
    if (!bookmark) return;
    if (bookmark.field === 'title' && titleInputRef.current) {
      const el = titleInputRef.current;
      const pos = Math.max(0, Math.min(bookmark.titleCaret ?? el.value.length, el.value.length));
      requestAnimationFrame(() => {
        if (document.activeElement === el) {
          try {
            el.setSelectionRange(pos, pos);
          } catch {
            // ignore unsupported input selection
          }
        }
      });
      return;
    }

    const root = editorRef.current;
    if (!root) return;
    const sel = window.getSelection();
    if (!sel) return;

    let targetNode: Node | null = root;
    if (bookmark.bodyPath) {
      for (const idx of bookmark.bodyPath) {
        if (!targetNode || idx < 0 || idx >= targetNode.childNodes.length) {
          targetNode = null;
          break;
        }
        targetNode = targetNode.childNodes[idx];
      }
    } else {
      targetNode = null;
    }

    const range = document.createRange();
    try {
      if (targetNode) {
        const maxOffset =
          targetNode.nodeType === Node.TEXT_NODE
            ? (targetNode.textContent || '').length
            : targetNode.childNodes.length;
        const safeOffset = Math.max(0, Math.min(bookmark.bodyOffset ?? maxOffset, maxOffset));
        range.setStart(targetNode, safeOffset);
        range.collapse(true);
      } else {
        range.selectNodeContents(root);
        range.collapse(false);
      }
      sel.removeAllRanges();
      sel.addRange(range);
    } catch {
      // fallback safely if DOM node cannot receive range
    }
  }, []);

  const syncHistoryFlags = useCallback(() => {
    setCanUndo(canUndoEditorHistory(historyRef.current));
    setCanRedo(canRedoEditorHistory(historyRef.current));
  }, []);

  const commitHistorySnapshot = useCallback(
    (
      nextTitle: string,
      nextHtml: string,
      forceNewEntry: boolean = true,
      preferredField?: 'title' | 'body',
      options?: { isPaste?: boolean; plainText?: string }
    ) => {
      if (isReadOnly) return;
      const caret = captureCaretBookmark(preferredField);
      const nextPlainText =
        options?.plainText ??
        (editorRef.current ? extractEditorPlainText(editorRef.current) : historyRef.current.present.plainText);
      const prevSnapshot = historyRef.current.present;

      const textEdit =
        !forceNewEntry && preferredField === 'title'
          ? {
              oldText: prevSnapshot.title,
              newText: nextTitle,
              field: 'title',
              isPaste: Boolean(options?.isPaste),
            }
          : !forceNewEntry && preferredField === 'body'
          ? {
              oldText: prevSnapshot.plainText,
              newText: nextPlainText,
              field: 'body',
              isPaste: Boolean(options?.isPaste),
            }
          : undefined;

      historyRef.current = pushEditorHistory(
        historyRef.current,
        { title: nextTitle, contentHtml: nextHtml, plainText: nextPlainText, caret },
        {
          now: Date.now(),
          coalesceMs: 0,
          forceNewEntry,
          textEdit,
          isEqual: (a, b) => a.title === b.title && a.contentHtml === b.contentHtml,
        }
      );
      syncHistoryFlags();
    },
    [isReadOnly, syncHistoryFlags, captureCaretBookmark]
  );

  // Selected image popover state (small window next to clicked image)
  const [activeImagePopover, setActiveImagePopover] = useState<{
    imageId: string;
    isExpanded: boolean;
    top: number;
    left: number;
  } | null>(null);

  useEffect(() => {
    const root = editorRef.current;
    if (!root) return;
    const blocks = root.querySelectorAll('.aurora-image-block');
    blocks.forEach((blk) => {
      const img = blk.querySelector('img');
      if (!img) return;
      const isSelected = Boolean(
        activeImagePopover && blk.getAttribute('data-image-id') === activeImagePopover.imageId
      );
      img.classList.toggle('ring-2', isSelected);
      img.classList.toggle('ring-[#5925DC]', isSelected);
      img.classList.toggle('dark:ring-[#9D5AF5]', isSelected);
    });
  }, [activeImagePopover]);

  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const titleInputRef = useRef<HTMLInputElement | null>(null);

  // Live body text snapshot for real-time word and letter counter (strips <img> base64 payloads for 0ms performance)
  const [bodyContentSnapshot, setBodyContentSnapshot] = useState<string>(() =>
    (note.content || '').replace(/<img\b[^>]*>/gi, ' ')
  );
  const syncBodyTextSnapshot = useCallback((el?: HTMLElement | null) => {
    const target = el ?? editorRef.current;
    if (!target) return;
    setBodyContentSnapshot(target.innerText || target.textContent || '');
  }, []);
  const wordLetterStats = React.useMemo(
    () => computeWordAndLetterCounts('', bodyContentSnapshot),
    [bodyContentSnapshot]
  );

  // In-note Find bar state (uses CSS Custom Highlight API with zero DOM mutation)
  const [showFindBar, setShowFindBar] = useState(false);
  const [findQuery, setFindQuery] = useState(initialSearchQuery);
  const [activeFindIdx, setActiveFindIdx] = useState(0);
  const [findMatchCount, setFindMatchCount] = useState(0);
  const findInputRef = useRef<HTMLInputElement | null>(null);
  const findRangesRef = useRef<Range[]>([]);
  const shouldScrollFindRef = useRef(false);

  const clearFindHighlights = useCallback(() => {
    try {
      const api = (globalThis as unknown as { CSS?: { highlights?: { delete: (k: string) => void } } }).CSS?.highlights;
      if (api) {
        api.delete('aurora-find-match');
        api.delete('aurora-find-current');
      }
    } catch {
      // Ignore unsupported highlight API errors
    }
  }, []);

  const scrollFindRangeIntoView = useCallback((range: Range | undefined) => {
    if (!range) return;
    const container = scrollContainerRef.current;
    if (!container) return;
    const rect = range.getBoundingClientRect();
    if (!rect || (rect.top === 0 && rect.bottom === 0)) return;
    const containerRect = container.getBoundingClientRect();
    const topClearance = 56;
    const bottomClearance = 104;
    if (rect.top < containerRect.top + topClearance) {
      container.scrollBy({
        top: rect.top - (containerRect.top + topClearance),
        behavior: 'smooth',
      });
    } else if (rect.bottom > containerRect.bottom - bottomClearance) {
      container.scrollBy({
        top: rect.bottom - (containerRect.bottom - bottomClearance),
        behavior: 'smooth',
      });
    }
  }, []);

  const openFindBar = useCallback(() => {
    setShowFindBar(true);
    setFindQuery((prev) => (prev.trim() ? prev : initialSearchQuery));
    shouldScrollFindRef.current = true;
    requestAnimationFrame(() => {
      findInputRef.current?.focus();
      findInputRef.current?.select();
    });
  }, [initialSearchQuery]);

  const closeFindBar = useCallback(() => {
    setShowFindBar(false);
    clearFindHighlights();
  }, [clearFindHighlights]);

  const stepFindMatch = useCallback(
    (delta: 1 | -1) => {
      const total = findRangesRef.current.length;
      if (total <= 0) return;
      const next = stepMatchIndex(activeFindIdx, total, delta);
      shouldScrollFindRef.current = true;
      setActiveFindIdx(next);
    },
    [activeFindIdx]
  );

  // Clean up highlights on unmount
  useEffect(() => {
    return () => {
      clearFindHighlights();
    };
  }, [clearFindHighlights]);

  // Ctrl+F / Cmd+F opens Find bar (works for editable & read-only non-handwriting notes)
  useEffect(() => {
    const onFindShortcut = (e: KeyboardEvent) => {
      const key = e.key.toLowerCase();
      if ((e.ctrlKey || e.metaKey) && !e.altKey && key === 'f') {
        if (!isHandwritingMode && !showShareModal && !showHandwritingDetailsModal) {
          e.preventDefault();
          e.stopPropagation();
          openFindBar();
        }
      } else if (key === 'escape' && showFindBar) {
        e.preventDefault();
        e.stopPropagation();
        closeFindBar();
      }
    };
    window.addEventListener('keydown', onFindShortcut, true);
    return () => window.removeEventListener('keydown', onFindShortcut, true);
  }, [isHandwritingMode, showShareModal, showHandwritingDetailsModal, showFindBar, openFindBar, closeFindBar]);

  // Synchronize live find match Ranges & CSS Custom Highlights
  useEffect(() => {
    if (!showFindBar || isHandwritingMode) {
      findRangesRef.current = [];
      setFindMatchCount(0);
      clearFindHighlights();
      return;
    }

    const trimmed = findQuery.trim();
    const root = editorRef.current;
    if (!trimmed || !root) {
      findRangesRef.current = [];
      setFindMatchCount(0);
      setActiveFindIdx(0);
      clearFindHighlights();
      return;
    }

    const ranges: Range[] = [];
    const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
    let node: Node | null = walker.nextNode();
    while (node) {
      const text = node.textContent || '';
      if (text.length > 0) {
        const matches = findSearchMatchRanges(text, trimmed);
        for (const m of matches) {
          try {
            const range = document.createRange();
            range.setStart(node, m.start);
            range.setEnd(node, m.end);
            ranges.push(range);
          } catch {
            // Skip invalid range boundaries
          }
        }
      }
      node = walker.nextNode();
    }

    findRangesRef.current = ranges;
    const total = ranges.length;
    setFindMatchCount(total);

    if (total === 0) {
      setActiveFindIdx(0);
      clearFindHighlights();
      return;
    }

    const safeIdx = activeFindIdx >= total ? 0 : activeFindIdx;
    if (safeIdx !== activeFindIdx) {
      setActiveFindIdx(safeIdx);
    }

    const HighlightCtor = (
      globalThis as unknown as {
        Highlight?: new (...ranges: Range[]) => unknown;
      }
    ).Highlight;
    const cssHighlights = (
      globalThis as unknown as {
        CSS?: { highlights?: { set: (k: string, h: unknown) => void; delete: (k: string) => void } };
      }
    ).CSS?.highlights;

    if (HighlightCtor && cssHighlights) {
      try {
        const otherRanges = ranges.filter((_, idx) => idx !== safeIdx);
        if (otherRanges.length > 0) {
          cssHighlights.set('aurora-find-match', new HighlightCtor(...otherRanges));
        } else {
          cssHighlights.delete('aurora-find-match');
        }
        cssHighlights.set('aurora-find-current', new HighlightCtor(ranges[safeIdx]));
      } catch {
        // Ignore highlight API errors
      }
    } else if (shouldScrollFindRef.current) {
      // Fallback when CSS Custom Highlight API is unavailable: highlight via selection only when user steps
      const sel = window.getSelection();
      if (sel && document.activeElement !== findInputRef.current) {
        sel.removeAllRanges();
        sel.addRange(ranges[safeIdx]);
      }
    }

    if (shouldScrollFindRef.current) {
      scrollFindRangeIntoView(ranges[safeIdx]);
      shouldScrollFindRef.current = false;
    }
  }, [
    showFindBar,
    isHandwritingMode,
    findQuery,
    activeFindIdx,
    bodyContentSnapshot,
    clearFindHighlights,
    scrollFindRangeIntoView,
  ]);

  const formattedLastEdited = React.useMemo(() => {
    return new Intl.DateTimeFormat('en-US', {
      month: 'short',
      day: 'numeric',
      hour: 'numeric',
      minute: '2-digit',
    }).format(displayedUpdatedAt);
  }, [displayedUpdatedAt]);

  // Predictive Back Gesture State (0..1 progress & swipe edge)
  const [predictiveBackProgress, setPredictiveBackProgress] = useState(0);
  const [predictiveSwipeEdge, setPredictiveSwipeEdge] = useState<'left' | 'right'>('left');
  const edgeSwipeStartRef = useRef<{ x: number; y: number; edge: 'left' | 'right' } | null>(null);

  // Ref for Rich ContentEditable Editor & Scroll Container
  const editorRef = useRef<HTMLDivElement | null>(null);
  const scrollContainerRef = useRef<HTMLDivElement | null>(null);
  const toolbarRef = useRef<HTMLDivElement | null>(null);
  const hasSavedRef = useRef(false);

  /**
   * Ensures the active caret stays well above the bottom formatting bar / keyboard
   * by scrolling the outer container immediately whenever typing wraps to a new row,
   * Enter creates a new line, or the virtual keyboard shrinks the visible viewport.
   */
  const ensureCaretVisible = useCallback(() => {
    const container = scrollContainerRef.current;
    const editorEl = editorRef.current;
    if (!container || !editorEl) return;
    if (document.activeElement && !editorEl.contains(document.activeElement)) return;

    const selection = window.getSelection();
    if (!selection || selection.rangeCount === 0) return;

    const range = selection.getRangeAt(0);
    if (!editorEl.contains(range.startContainer)) return;

    const clientRects = range.getClientRects();
    let rect: DOMRect | null = null;
    for (let i = clientRects.length - 1; i >= 0; i--) {
      const candidate = clientRects[i];
      if (candidate && (candidate.top !== 0 || candidate.bottom !== 0 || candidate.height > 0)) {
        rect = candidate;
        break;
      }
    }

    if (!rect || (rect.top === 0 && rect.bottom === 0)) {
      const fallbackRangeRect = range.getBoundingClientRect();
      if (fallbackRangeRect && (fallbackRangeRect.top !== 0 || fallbackRangeRect.bottom !== 0)) {
        rect = fallbackRangeRect;
      }
    }

    if (!rect || (rect.top === 0 && rect.bottom === 0)) {
      const node = range.startContainer;
      const el = (
        node.nodeType === Node.ELEMENT_NODE ? node : node.parentElement
      ) as HTMLElement | null;
      if (el) {
        const elRect = el.getBoundingClientRect();
        if (elRect.top !== 0 || elRect.bottom !== 0) {
          rect = elRect;
        }
      }
    }

    if (!rect || (rect.top === 0 && rect.bottom === 0)) return;

    const containerRect = container.getBoundingClientRect();
    const vv = window.visualViewport;
    const toolbarHeight = toolbarRef.current?.getBoundingClientRect().height ?? 52;
    const vvVisibleBottom = vv ? vv.offsetTop + vv.height - toolbarHeight : containerRect.bottom;
    const effectiveBottom = Math.min(containerRect.bottom, vvVisibleBottom);
    const effectiveTop = vv ? Math.max(containerRect.top, vv.offsetTop) : containerRect.top;
    const effectiveHeight = Math.max(80, effectiveBottom - effectiveTop);

    const lineHeight = Math.max(22, rect.height || 24);
    const bottomClearance = Math.min(Math.max(56, lineHeight * 2.0), effectiveHeight * 0.35);
    const topClearance = 32;

    if (rect.bottom > effectiveBottom - bottomClearance) {
      const delta = rect.bottom - (effectiveBottom - bottomClearance);
      container.scrollTo({
        top: Math.max(0, container.scrollTop + delta),
        behavior: 'auto',
      });
    } else if (rect.top < effectiveTop + topClearance) {
      const delta = effectiveTop + topClearance - rect.top;
      container.scrollTo({
        top: Math.max(0, container.scrollTop - delta),
        behavior: 'auto',
      });
    }
  }, []);

  useEffect(() => {
    if (isReadOnly || isHandwritingMode) return;
    const vv = window.visualViewport;
    if (!vv) return;
    let rafId = 0;
    const handleViewportChange = () => {
      if (rafId) cancelAnimationFrame(rafId);
      rafId = requestAnimationFrame(ensureCaretVisible);
    };
    vv.addEventListener('resize', handleViewportChange);
    vv.addEventListener('scroll', handleViewportChange);
    return () => {
      if (rafId) cancelAnimationFrame(rafId);
      vv.removeEventListener('resize', handleViewportChange);
      vv.removeEventListener('scroll', handleViewportChange);
    };
  }, [isReadOnly, isHandwritingMode, ensureCaretVisible]);

  const setCheckboxVisualAndDomState = useCallback(
    (
      checkbox: HTMLInputElement,
      checked: boolean,
      textDiv?: HTMLElement | null,
      animateDirection?: 'check' | 'uncheck'
    ) => {
      checkbox.checked = checked;
      checkbox.setAttribute('data-checked', checked ? 'true' : 'false');
      if (checked) {
        checkbox.setAttribute('checked', 'checked');
      } else {
        checkbox.removeAttribute('checked');
      }
      if (animateDirection) {
        const prevTimerId = Number(checkbox.dataset.auroraAnimTimer || '0');
        if (prevTimerId) {
          window.clearTimeout(prevTimerId);
        }
        checkbox.classList.remove('aurora-just-checked', 'aurora-just-unchecked');
        // Force reflow so rapid repeated toggles replay the keyframe cleanly
        void checkbox.offsetWidth;
        const animClass =
          animateDirection === 'check' ? 'aurora-just-checked' : 'aurora-just-unchecked';
        checkbox.classList.add(animClass);
        const timerId = window.setTimeout(() => {
          checkbox.classList.remove('aurora-just-checked', 'aurora-just-unchecked');
          delete checkbox.dataset.auroraAnimTimer;
        }, animateDirection === 'check' ? 460 : 260);
        checkbox.dataset.auroraAnimTimer = String(timerId);
      }
      const parentLine = checkbox.closest('.aurora-checklist-line');
      const targetTextDiv =
        textDiv ||
        (parentLine?.querySelector('.aurora-checklist-text') as HTMLElement | null) ||
        (checkbox.nextElementSibling as HTMLElement | null);
      if (targetTextDiv) {
        targetTextDiv.style.textDecoration = checked ? 'line-through' : 'none';
        targetTextDiv.style.opacity = checked ? '0.6' : '1';
      }
    },
    []
  );

  const bindCheckboxBehavior = useCallback(
    (checkbox: HTMLInputElement, textDiv?: HTMLElement | null) => {
      checkbox.classList.add('aurora-inline-checkbox');
      checkbox.setAttribute('contenteditable', 'false');
      checkbox.disabled = isReadOnly;
      const parentLine = checkbox.closest('.aurora-checklist-line');
      const targetTextDiv =
        textDiv ||
        (parentLine?.querySelector('.aurora-checklist-text') as HTMLElement | null) ||
        (checkbox.nextElementSibling as HTMLElement | null);
      if (targetTextDiv && isReadOnly) {
        targetTextDiv.setAttribute('contenteditable', 'false');
      }

      const dataAttr = checkbox.getAttribute('data-checked');
      const initialChecked =
        dataAttr !== null
          ? dataAttr === 'true'
          : checkbox.hasAttribute('checked') || checkbox.checked;
      setCheckboxVisualAndDomState(checkbox, initialChecked, targetTextDiv);

      checkbox.onmousedown = (ev) => {
        ev.stopPropagation();
      };
    },
    [isReadOnly, setCheckboxVisualAndDomState]
  );

  // Populate editor initial content on mount & sync checkboxes, clickable links, and Undo/Redo baseline
  useEffect(() => {
    setInkSelectedTool(resolveInitialHandwritingTool());
    let initialHtml = note.content || '';
    let initialPlainText = '';
    if (editorRef.current) {
      editorRef.current.innerHTML = sanitizeNoteHtml(initialHtml);
      // Strip legacy vertical margin class from plain lines and re-sync alignment styles
      let firstDetectedAlign: NoteTextAlign = 'left';
      let foundFirstAlign = false;
      Array.from(editorRef.current.children).forEach((child) => {
        if (child instanceof HTMLElement && !child.classList.contains('aurora-image-block')) {
          if (child.tagName === 'DIV' && !child.classList.contains('aurora-checklist-line')) {
            child.classList.remove('my-1');
          }
          const attrAlign = child.getAttribute('data-text-align');
          const lineAlign = normalizeNoteTextAlign(attrAlign || child.style.textAlign);
          if (!foundFirstAlign) {
            firstDetectedAlign = lineAlign;
            foundFirstAlign = true;
          }
          if (lineAlign === 'left') {
            child.removeAttribute('data-text-align');
          } else {
            child.setAttribute('data-text-align', lineAlign);
          }
          if (child.classList.contains('aurora-checklist-line')) {
            child.style.justifyContent =
              lineAlign === 'center' ? 'center' : lineAlign === 'right' ? 'flex-end' : 'flex-start';
            const textDiv = child.querySelector('.aurora-checklist-text') as HTMLElement | null;
            if (textDiv) {
              textDiv.style.textAlign = lineAlign;
              textDiv.style.flex = lineAlign === 'left' ? '1 1 0%' : '0 1 auto';
            }
          } else {
            child.style.textAlign = lineAlign;
          }
        }
      });
      setTextAlignMode(firstDetectedAlign);
      textAlignModeRef.current = firstDetectedAlign;
      editorRef.current.style.textAlign = '';
      syncBodyTextSnapshot(editorRef.current);
      linkifyDomContainer(editorRef.current);

      const checkboxes = editorRef.current.querySelectorAll('input[type="checkbox"]');
      checkboxes.forEach((cb) => {
        bindCheckboxBehavior(cb as HTMLInputElement);
      });
      const noteImgs = editorRef.current.querySelectorAll('img.aurora-note-img');
      noteImgs.forEach((im) => {
        const block = im.closest('.aurora-image-block');
        const isExpanded = block?.getAttribute('data-expanded') === 'true';
        im.className = getNoteImageClassName(isExpanded, false);
      });
      initialHtml = editorRef.current.innerHTML;
      initialPlainText = extractEditorPlainText(editorRef.current);
    }
    baselineSnapshotRef.current = {
      title: note.title.trim(),
      contentHtml: initialHtml,
      plainText: initialPlainText,
    };
    baselineCardColorRef.current = normalizeNoteCardColor(note.cardColor);
    baselineNoteThemeRef.current = normalizeNoteTheme(note.noteTheme);
    baselineReminderAtRef.current = normalizeReminderAt(note.reminderAt);
    baselineReminderRepeatRef.current = normalizeReminderRepeat(note.reminderRepeat);
    const nextDepth = initialHtml.length > 40_000 ? 120 : 500;
    historyRef.current = createEditorHistory<EditorHistorySnapshot>(
      {
        title: note.title,
        contentHtml: initialHtml,
        plainText: initialPlainText,
        caret: { field: 'body' },
      },
      nextDepth
    );
    syncHistoryFlags();
    clearSavedResetTimer();
    hasUnsavedChangesRef.current = false;
    setIsSavedClean(true);
    setIsRecentlySaved(false);
    setShowSavedIndicator(false);
  }, [note.id, isReadOnly, bindCheckboxBehavior, syncHistoryFlags, syncBodyTextSnapshot, clearSavedResetTimer]);

  const syncCursorLineStateRef = useRef<(syncToolbarButtonsOnLineMove?: boolean) => void>(() => {});

  const applyHistorySnapshot = useCallback(
    (snapshot: EditorHistorySnapshot) => {
      setTitle(snapshot.title);
      setActiveImagePopover(null);
      lastActiveLineRef.current = null;
      if (editorRef.current) {
        editorRef.current.innerHTML = sanitizeNoteHtml(snapshot.contentHtml);
        Array.from(editorRef.current.children).forEach((child) => {
          if (child instanceof HTMLElement && !child.classList.contains('aurora-image-block')) {
            const lineAlign = normalizeNoteTextAlign(
              child.getAttribute('data-text-align') || child.style.textAlign
            );
            if (child.classList.contains('aurora-checklist-line')) {
              child.style.justifyContent =
                lineAlign === 'center' ? 'center' : lineAlign === 'right' ? 'flex-end' : 'flex-start';
              const textDiv = child.querySelector('.aurora-checklist-text') as HTMLElement | null;
              if (textDiv) {
                textDiv.style.textAlign = lineAlign;
                textDiv.style.flex = lineAlign === 'left' ? '1 1 0%' : '0 1 auto';
              }
            } else {
              child.style.textAlign = lineAlign;
            }
          }
        });
        if (editorRef.current.childNodes.length === 0) {
          editorRef.current.style.textAlign =
            textAlignModeRef.current === 'left' ? '' : textAlignModeRef.current;
          setIsCurrentLineChecklist(false);
          setIsBulletModeActive(false);
        } else {
          editorRef.current.style.textAlign = '';
        }
        const checkboxes = editorRef.current.querySelectorAll('input[type="checkbox"]');
        checkboxes.forEach((cb) => {
          bindCheckboxBehavior(cb as HTMLInputElement);
        });
        syncBodyTextSnapshot(editorRef.current);
      }
      restoreCaretBookmark(snapshot.caret);
      if (editorRef.current && editorRef.current.childNodes.length > 0) {
        const sel = window.getSelection();
        if (sel && sel.rangeCount > 0 && editorRef.current.contains(sel.getRangeAt(0).startContainer)) {
          syncCursorLineStateRef.current(true);
        } else {
          const fallbackLine = Array.from(editorRef.current.children).find(
            (child): child is HTMLElement =>
              child instanceof HTMLElement && !child.classList.contains('aurora-image-block')
          );
          if (fallbackLine) {
            const fallbackAlign = normalizeNoteTextAlign(
              fallbackLine.getAttribute('data-text-align') || fallbackLine.style.textAlign
            );
            setTextAlignMode(fallbackAlign);
            textAlignModeRef.current = fallbackAlign;
            const hasCb =
              fallbackLine.getAttribute('data-checklist') === 'true' ||
              Boolean(fallbackLine.querySelector('input[type="checkbox"]'));
            const hasBul =
              fallbackLine.getAttribute('data-bullet') === 'true' ||
              Boolean(fallbackLine.querySelector('.aurora-line-bullet'));
            const hasNum =
              !hasBul &&
              (fallbackLine.getAttribute('data-numbered') === 'true' ||
                Boolean(fallbackLine.querySelector('.aurora-line-number')));
            setIsCurrentLineChecklist(hasCb);
            setIsBulletModeActive(hasBul);
            setIsNumberedModeActive(hasNum);
          }
        }
      }
      const matchesBaseline =
        snapshot.title.trim() === baselineSnapshotRef.current.title &&
        snapshot.contentHtml === baselineSnapshotRef.current.contentHtml &&
        cardColorRef.current === baselineCardColorRef.current &&
        noteThemeRef.current === baselineNoteThemeRef.current &&
        reminderAtRef.current === baselineReminderAtRef.current &&
        reminderRepeatRef.current === baselineReminderRepeatRef.current;
      hasUnsavedChangesRef.current = !matchesBaseline;
      if (!matchesBaseline) {
        clearSavedResetTimer();
        setIsRecentlySaved(false);
      }
      setIsSavedClean(matchesBaseline);
      setShowSavedIndicator(false);
    },
    [bindCheckboxBehavior, syncBodyTextSnapshot, restoreCaretBookmark, clearSavedResetTimer]
  );

  const handleUndo = useCallback(() => {
    if (isReadOnly || !canUndoEditorHistory(historyRef.current)) return;
    historyRef.current = undoEditorHistory(historyRef.current);
    syncHistoryFlags();
    applyHistorySnapshot(historyRef.current.present);
  }, [isReadOnly, syncHistoryFlags, applyHistorySnapshot]);

  const handleRedo = useCallback(() => {
    if (isReadOnly || !canRedoEditorHistory(historyRef.current)) return;
    historyRef.current = redoEditorHistory(historyRef.current);
    syncHistoryFlags();
    applyHistorySnapshot(historyRef.current.present);
  }, [isReadOnly, syncHistoryFlags, applyHistorySnapshot]);

  const persistLiveInkSnapshot = useCallback(
    (
      nextStrokes: SerializedInkStroke[],
      nextBg: PageBackground = inkPageBackgroundRef.current,
      options?: { deferPreview?: boolean }
    ) => {
      if (isReadOnly) return;
      inkStrokesRef.current = nextStrokes;
      inkPageBackgroundRef.current = nextBg;

      const rawHtml = editorRef.current
        ? editorRef.current.innerHTML
        : latestBodyHtmlRef.current;
      const cleanBodyText = (rawHtml || '')
        .replace(/<[^>]*>/g, '')
        .replace(/&nbsp;/g, ' ')
        .replace(/\u200B/g, '')
        .replace(/•/g, '')
        .trim();
      const hasImages = Boolean(
        (editorRef.current && editorRef.current.querySelectorAll('.aurora-image-block, img').length > 0) ||
          (note.images && note.images.length > 0)
      );
      const hasCheckboxes = Boolean(
        (editorRef.current && editorRef.current.querySelectorAll('input[type="checkbox"]').length > 0) ||
          (note.checklist && note.checklist.length > 0)
      );
      const hasTextContent = cleanBodyText.length > 0 || hasImages || hasCheckboxes;
      const activeInkCount = nextStrokes.filter((s) => !s.isErased).length;
      const computedNoteType = resolveNoteTypeOnSave({
        hasTextContent,
        hasActiveOrAnyInk: activeInkCount > 0 || (note.noteType === 'HANDWRITING' && nextBg !== 'BLANK'),
        isCurrentlyHandwritingMode:
          isHandwritingModeRef.current &&
          (activeInkCount > 0 || nextBg !== 'BLANK' || note.noteType === 'HANDWRITING'),
      });
      const hasInkData = nextStrokes.length > 0 || computedNoteType !== 'TEXT';

      let previewPng: string | null = cachedInkPreviewRef.current ?? null;
      if (hasInkData && !options?.deferPreview) {
        previewPng = generateInkPreviewDataUrl(nextBg, nextStrokes);
        cachedInkPreviewRef.current = previewPng;
        inkPreviewDirtyRef.current = false;
      }

      const now = Date.now();
      const currentTags = tagsRef.current;
      const derivedCategory =
        currentTags[0] || (note.category === 'General' ? 'General' : '');
      const updated: Note = {
        ...note,
        title: title.trim() || (computedNoteType === 'HANDWRITING' ? 'Handwritten Note' : 'Untitled Note'),
        content: rawHtml,
        tags: currentTags,
        category: derivedCategory,
        noteType: computedNoteType,
        inkPages: hasInkData
          ? [
              {
                id: inkPageId,
                noteId: note.id,
                pageIndex: 0,
                background: nextBg,
                createdAt: note.inkPages?.[0]?.createdAt || note.createdAt || now,
                previewPng,
              },
            ]
          : undefined,
        inkStrokes: hasInkData ? nextStrokes : undefined,
        checklist: note.checklist || [],
        images: note.images || [],
        updatedAt: now,
      };
      setDisplayedUpdatedAt(now);
      onSave(updated);
    },
    [inkPageId, isReadOnly, note, onSave, title]
  );

  const scheduleDebouncedInkPreviewRefresh = useCallback(() => {
    inkPreviewDirtyRef.current = true;
    if (inkPreviewTimerRef.current !== null) {
      window.clearTimeout(inkPreviewTimerRef.current);
    }
    inkPreviewTimerRef.current = window.setTimeout(() => {
      inkPreviewTimerRef.current = null;
      if (!inkPreviewDirtyRef.current || hasSavedRef.current || isReadOnly) return;
      persistLiveInkSnapshot(inkStrokesRef.current, inkPageBackgroundRef.current, {
        deferPreview: false,
      });
    }, 850);
  }, [isReadOnly, persistLiveInkSnapshot]);

  const handleInkUndo = useCallback(() => {
    if (isReadOnly || inkUndoStack.length === 0) return;
    const action = inkUndoStack[inkUndoStack.length - 1];
    setInkUndoStack((prev) => prev.slice(0, -1));
    setInkRedoStack((prev) => [...prev, action]);
    if (action.type === 'addStroke') {
      const nextStrokes = setStrokesErasedState(inkStrokesRef.current, [action.strokeId], true);
      setInkStrokes(nextStrokes);
      persistLiveInkSnapshot(nextStrokes, inkPageBackgroundRef.current, { deferPreview: true });
    } else if (action.type === 'eraseStrokes') {
      const nextStrokes = setStrokesErasedState(inkStrokesRef.current, action.strokeIds, false);
      setInkStrokes(nextStrokes);
      persistLiveInkSnapshot(nextStrokes, inkPageBackgroundRef.current, { deferPreview: true });
    } else if (action.type === 'replaceStrokes') {
      const restoredOriginals = inkStrokesRef.current.filter((s) => action.removedIds.includes(s.id));
      const nextStrokes = applyStrokeReplacement(
        inkStrokesRef.current,
        [],
        restoredOriginals,
        action.addedStrokes.map((s) => s.id)
      );
      setInkStrokes(nextStrokes);
      persistLiveInkSnapshot(nextStrokes, inkPageBackgroundRef.current, { deferPreview: true });
    } else if (action.type === 'changeBackground') {
      setInkPageBackground(action.prevBackground);
      persistLiveInkSnapshot(inkStrokesRef.current, action.prevBackground, { deferPreview: true });
    }
    scheduleDebouncedInkPreviewRefresh();
    markNoteDirty();
  }, [isReadOnly, inkUndoStack, markNoteDirty, persistLiveInkSnapshot, scheduleDebouncedInkPreviewRefresh]);

  const handleInkRedo = useCallback(() => {
    if (isReadOnly || inkRedoStack.length === 0) return;
    const action = inkRedoStack[inkRedoStack.length - 1];
    setInkRedoStack((prev) => prev.slice(0, -1));
    setInkUndoStack((prev) => [...prev, action]);
    if (action.type === 'addStroke') {
      const nextStrokes = setStrokesErasedState(inkStrokesRef.current, [action.strokeId], false);
      setInkStrokes(nextStrokes);
      persistLiveInkSnapshot(nextStrokes, inkPageBackgroundRef.current, { deferPreview: true });
    } else if (action.type === 'eraseStrokes') {
      const nextStrokes = setStrokesErasedState(inkStrokesRef.current, action.strokeIds, true);
      setInkStrokes(nextStrokes);
      persistLiveInkSnapshot(nextStrokes, inkPageBackgroundRef.current, { deferPreview: true });
    } else if (action.type === 'replaceStrokes') {
      const nextStrokes = applyStrokeReplacement(
        inkStrokesRef.current,
        action.removedIds,
        action.addedStrokes
      );
      setInkStrokes(nextStrokes);
      persistLiveInkSnapshot(nextStrokes, inkPageBackgroundRef.current, { deferPreview: true });
    } else if (action.type === 'changeBackground') {
      setInkPageBackground(action.nextBackground);
      persistLiveInkSnapshot(inkStrokesRef.current, action.nextBackground, { deferPreview: true });
    }
    scheduleDebouncedInkPreviewRefresh();
    markNoteDirty();
  }, [isReadOnly, inkRedoStack, markNoteDirty, persistLiveInkSnapshot, scheduleDebouncedInkPreviewRefresh]);

  const upsertInkStrokeImmediate = useCallback(
    (stroke: SerializedInkStroke, isFinalized = false) => {
      const prev = inkStrokesRef.current;
      let idx = -1;
      if (prev.length > 0 && prev[prev.length - 1].id === stroke.id) {
        idx = prev.length - 1;
      } else {
        for (let i = prev.length - 1; i >= 0; i--) {
          if (prev[i].id === stroke.id) {
            idx = i;
            break;
          }
        }
      }
      let nextStrokes: SerializedInkStroke[];
      if (idx >= 0) {
        nextStrokes = prev.slice();
        nextStrokes[idx] = stroke;
      } else {
        nextStrokes = [...prev, stroke];
      }
      setInkStrokes(nextStrokes);
      persistLiveInkSnapshot(nextStrokes, inkPageBackgroundRef.current, { deferPreview: true });
      if (isFinalized) {
        scheduleDebouncedInkPreviewRefresh();
      } else {
        inkPreviewDirtyRef.current = true;
      }
      markNoteDirty();
    },
    [markNoteDirty, persistLiveInkSnapshot, scheduleDebouncedInkPreviewRefresh]
  );

  const handleInkStrokeStarted = useCallback(
    (stroke: SerializedInkStroke) => {
      if (inkPreviewTimerRef.current !== null) {
        window.clearTimeout(inkPreviewTimerRef.current);
        inkPreviewTimerRef.current = null;
      }
      upsertInkStrokeImmediate(stroke, false);
    },
    [upsertInkStrokeImmediate]
  );

  const handleInkStrokeUpdated = useCallback(
    (stroke: SerializedInkStroke) => {
      upsertInkStrokeImmediate(stroke, false);
    },
    [upsertInkStrokeImmediate]
  );

  const handleInkCommitStroke = useCallback(
    (stroke: SerializedInkStroke) => {
      upsertInkStrokeImmediate(stroke, true);
      setInkUndoStack((prev) => [...prev, { type: 'addStroke', strokeId: stroke.id }]);
      setInkRedoStack([]);
    },
    [upsertInkStrokeImmediate]
  );

  const handleInkEraseSplitCommitted = useCallback(
    (removedIds: string[], addedStrokes: SerializedInkStroke[]) => {
      if (removedIds.length === 0 && addedStrokes.length === 0) return;
      const nextStrokes = applyStrokeReplacement(
        inkStrokesRef.current,
        removedIds,
        addedStrokes
      );
      setInkStrokes(nextStrokes);
      setInkUndoStack((prev) => [
        ...prev,
        { type: 'replaceStrokes', removedIds, addedStrokes },
      ]);
      setInkRedoStack([]);
      persistLiveInkSnapshot(nextStrokes, inkPageBackgroundRef.current, { deferPreview: true });
      scheduleDebouncedInkPreviewRefresh();
      markNoteDirty();
    },
    [markNoteDirty, persistLiveInkSnapshot, scheduleDebouncedInkPreviewRefresh]
  );

  const handleInkChangeBackground = useCallback(
    (nextBg: PageBackground) => {
      saveLatestHandwritingOptions(
        { background: nextBg },
        typeof window !== 'undefined' ? window.localStorage : null
      );
      if (nextBg === inkPageBackground) return;
      const prevBg = inkPageBackground;
      setInkPageBackground(nextBg);
      setInkUndoStack((prev) => [
        ...prev,
        { type: 'changeBackground', prevBackground: prevBg, nextBackground: nextBg },
      ]);
      setInkRedoStack([]);
      persistLiveInkSnapshot(inkStrokesRef.current, nextBg, { deferPreview: true });
      scheduleDebouncedInkPreviewRefresh();
      markNoteDirty();
    },
    [inkPageBackground, markNoteDirty, persistLiveInkSnapshot, scheduleDebouncedInkPreviewRefresh]
  );

  const handleTogglePaintbrush = useCallback(() => {
    if (!paintbrushState.visible || !paintbrushState.enabled) return;

    if (!isHandwritingMode) {
      if (editorRef.current) {
        latestBodyHtmlRef.current = editorRef.current.innerHTML;
        editorRef.current.blur();
      }
      titleInputRef.current?.blur();
      if (typeof document !== 'undefined' && document.activeElement instanceof HTMLElement) {
        document.activeElement.blur();
      }
      window.getSelection()?.removeAllRanges();
      setActiveImagePopover(null);
      setInkSelectedTool(resolveInitialHandwritingTool());
      setIsHandwritingMode(true);
    } else {
      const cleanHtml = (latestBodyHtmlRef.current || '')
        .replace(/<[^>]*>/g, '')
        .replace(/&nbsp;/g, ' ')
        .replace(/\u200B/g, '')
        .trim();
      const activeStrokeCount = inkStrokesRef.current.filter((s) => !s.isErased).length;
      const isPureHandwrittenNote =
        (note.noteType === 'HANDWRITING' || activeStrokeCount > 0) && !cleanHtml;
      if (isPureHandwrittenNote) {
        return;
      }
      setIsHandwritingMode(false);
    }
  }, [paintbrushState.visible, paintbrushState.enabled, isHandwritingMode, note.noteType]);

  // Restore editable HTML body when toggling back from handwriting mode to text mode
  useEffect(() => {
    if (!isHandwritingMode && editorRef.current) {
      const targetHtml = latestBodyHtmlRef.current;
      if (editorRef.current.innerHTML !== targetHtml) {
        editorRef.current.innerHTML = sanitizeNoteHtml(targetHtml);
        const checkboxes = editorRef.current.querySelectorAll('input[type="checkbox"]');
        checkboxes.forEach((cb) => {
          bindCheckboxBehavior(cb as HTMLInputElement);
        });
        syncBodyTextSnapshot(editorRef.current);
      }
    }
  }, [isHandwritingMode, bindCheckboxBehavior, syncBodyTextSnapshot]);

  // Block all keyboard typing while handwriting mode is active (except Undo/Redo shortcuts)
  useEffect(() => {
    if (isReadOnly) return;
    const onGlobalKeyDown = (e: KeyboardEvent) => {
      const key = e.key.toLowerCase();
      if ((e.ctrlKey || e.metaKey) && !e.altKey) {
        if (key === 'z' && !e.shiftKey) {
          if (isHandwritingMode) {
            if (inkUndoStack.length > 0) {
              e.preventDefault();
              handleInkUndo();
            }
          } else if (canUndoEditorHistory(historyRef.current)) {
            e.preventDefault();
            handleUndo();
          }
          return;
        } else if ((key === 'z' && e.shiftKey) || key === 'y') {
          if (isHandwritingMode) {
            if (inkRedoStack.length > 0) {
              e.preventDefault();
              handleInkRedo();
            }
          } else if (canRedoEditorHistory(historyRef.current)) {
            e.preventDefault();
            handleRedo();
          }
          return;
        }
      }

      if (key === 'escape' && showHandwritingDetailsModal) {
        e.preventDefault();
        e.stopPropagation();
        setShowHandwritingDetailsModal(false);
        return;
      }

      if (isHandwritingMode && !showShareModal && !showHandwritingDetailsModal) {
        if (key !== 'escape' && !e.ctrlKey && !e.metaKey) {
          e.preventDefault();
          e.stopPropagation();
        }
      }
    };
    window.addEventListener('keydown', onGlobalKeyDown, true);
    return () => window.removeEventListener('keydown', onGlobalKeyDown, true);
  }, [
    isReadOnly,
    isHandwritingMode,
    showShareModal,
    showHandwritingDetailsModal,
    inkUndoStack.length,
    inkRedoStack.length,
    handleUndo,
    handleRedo,
    handleInkUndo,
    handleInkRedo,
  ]);

  /**
   * Constructs latest note object from state & editor
   */
  const getConstructedNote = (): Note => {
    if (editorRef.current) {
      normalizeEditorLines();
      if (editorRef.current.childNodes.length > 0) {
        editorRef.current.style.textAlign = '';
      }
      linkifyDomContainer(editorRef.current);
      latestBodyHtmlRef.current = editorRef.current.innerHTML;
    }
    const rawHtml = editorRef.current
      ? editorRef.current.innerHTML
      : latestBodyHtmlRef.current;

    // Extract inline checklist items and embedded images for note metadata
    const extractedChecklist: ChecklistItem[] = [];
    const extractedImages: NoteImage[] = [];
    if (editorRef.current) {
      const checkboxes = editorRef.current.querySelectorAll('input[type="checkbox"]');
      checkboxes.forEach((cb, index) => {
        const checkbox = cb as HTMLInputElement;
        const line = checkbox.closest('.aurora-checklist-line') || checkbox.parentElement;
        if (line) {
          const clone = line.cloneNode(true) as HTMLElement;
          clone.querySelectorAll('input[type="checkbox"], .aurora-line-bullet, .aurora-line-number').forEach((c) => c.remove());
          const text = (clone.textContent || '').replace(/\u200B/g, '').trim();
          if (text) {
            extractedChecklist.push({
              id: `chk-${index}-${Date.now()}`,
              text,
              completed:
                checkbox.getAttribute('data-checked') === 'true' || checkbox.checked,
            });
          }
        }
      });

      const imgBlocks = editorRef.current.querySelectorAll('.aurora-image-block');
      imgBlocks.forEach((block, idx) => {
        const el = block as HTMLElement;
        const img = el.querySelector('img') as HTMLImageElement | null;
        if (img && img.src) {
          extractedImages.push({
            id: el.getAttribute('data-image-id') || `img-${idx}-${Date.now()}`,
            dataUrl: img.src,
            isExpanded: el.getAttribute('data-expanded') === 'true',
          });
        }
      });
    } else if (note.checklist || note.images) {
      if (note.checklist) extractedChecklist.push(...note.checklist);
      if (note.images) extractedImages.push(...note.images);
    }

    const cleanBodyText = (rawHtml || '')
      .replace(/<[^>]*>/g, '')
      .replace(/&nbsp;/g, ' ')
      .replace(/\u200B/g, '')
      .replace(/•/g, '')
      .trim();
    const hasTextContent =
      cleanBodyText.length > 0 || extractedChecklist.length > 0 || extractedImages.length > 0;

    const currentStrokes = inkStrokesRef.current;
    const currentBg = inkPageBackgroundRef.current;
    const activeInkCount = currentStrokes.filter((s) => !s.isErased).length;
    const computedNoteType = resolveNoteTypeOnSave({
      hasTextContent,
      hasActiveOrAnyInk: activeInkCount > 0 || (note.noteType === 'HANDWRITING' && currentBg !== 'BLANK'),
      isCurrentlyHandwritingMode: isHandwritingModeRef.current && (activeInkCount > 0 || currentBg !== 'BLANK' || note.noteType === 'HANDWRITING'),
    });

    const hasInkData = currentStrokes.length > 0 || computedNoteType !== 'TEXT';
    const previewPng = hasInkData
      ? inkPreviewDirtyRef.current || !cachedInkPreviewRef.current
        ? generateInkPreviewDataUrl(currentBg, currentStrokes)
        : cachedInkPreviewRef.current
      : null;
    if (hasInkData) {
      cachedInkPreviewRef.current = previewPng;
      inkPreviewDirtyRef.current = false;
    }
    const nextInkPages: SerializedInkPage[] | undefined = hasInkData
      ? [
          {
            id: inkPageId,
            noteId: note.id,
            pageIndex: 0,
            background: currentBg,
            createdAt: note.inkPages?.[0]?.createdAt || note.createdAt || Date.now(),
            previewPng,
          },
        ]
      : undefined;

    const currentTags = tagsRef.current;
    const derivedCategory =
      currentTags[0] || (note.category === 'General' ? 'General' : '');

    return {
      ...note,
      title: title.trim() || (computedNoteType === 'HANDWRITING' ? 'Handwritten Note' : 'Untitled Note'),
      content: rawHtml,
      tags: currentTags,
      category: derivedCategory,
      cardColor: cardColorRef.current === 'default' ? undefined : cardColorRef.current,
      noteTheme: noteThemeRef.current === 'plain' ? undefined : noteThemeRef.current,
      reminderAt: reminderAtRef.current,
      reminderRepeat: reminderAtRef.current !== null ? reminderRepeatRef.current : 'none',
      noteType: computedNoteType,
      inkPages: nextInkPages,
      inkStrokes: hasInkData ? currentStrokes : undefined,
      checklist: extractedChecklist.length > 0 ? extractedChecklist : note.checklist || [],
      images: extractedImages,
      updatedAt: Date.now(),
    };
  };

  /**
   * Auto-Save & Close Handler (Discards completely empty notes, and does NOT update date if note was only viewed)
   */
  const handleAutoSaveAndClose = () => {
    if (hasSavedRef.current) return;
    hasSavedRef.current = true;

    if (isReadOnly) {
      onClose();
      return;
    }

    const rawContent = editorRef.current
      ? editorRef.current.innerHTML
      : latestBodyHtmlRef.current;
    const hasEmbeddedImages = Boolean(
      (editorRef.current && editorRef.current.querySelectorAll('.aurora-image-block, img').length > 0) ||
        (note.images && note.images.length > 0 && isHandwritingModeRef.current)
    );
    const cleanText = (rawContent || '')
      .replace(/<[^>]*>/g, '')
      .replace(/&nbsp;/g, ' ')
      .replace(/\u200B/g, '')
      .replace(/•/g, '')
      .trim();
    const cleanTitle = title.trim();
    const hasActiveInk = inkStrokesRef.current.some((s) => !s.isErased);
    const hasNonBlankHandwritingPage =
      isHandwritingModeRef.current && inkPageBackgroundRef.current !== 'BLANK';
    const tagsChanged =
      JSON.stringify(tagsRef.current) !== JSON.stringify(note.tags || []);
    const colorChanged =
      cardColorRef.current !== baselineCardColorRef.current;
    const themeChanged =
      noteThemeRef.current !== baselineNoteThemeRef.current;
    const reminderChanged =
      reminderAtRef.current !== baselineReminderAtRef.current ||
      reminderRepeatRef.current !== baselineReminderRepeatRef.current;

    // Discard note if user entered nothing, added no images, no new tags, no color/theme/reminder change, and drew no ink
    if (
      !cleanTitle &&
      !cleanText &&
      !hasEmbeddedImages &&
      !hasActiveInk &&
      !hasNonBlankHandwritingPage &&
      !tagsChanged &&
      !colorChanged &&
      !themeChanged &&
      !reminderChanged
    ) {
      onClose();
      return;
    }

    // If the user only viewed the note and made no modifications, close without updating updatedAt!
    if (!hasUnsavedChangesRef.current) {
      onClose();
      return;
    }

    const updated = getConstructedNote();
    setDisplayedUpdatedAt(updated.updatedAt);
    onSave(updated);
    onClose();
  };

  /**
   * Quick Save Handler (Checkmark button: saves note without popup, closes keyboard, stays in editor,
   * shows "Saved" indicator, and turns grey/disabled until the user changes something in the note)
   */
  const handleQuickSaveInEditor = () => {
    if (isReadOnly || isSavedClean) return;

    // Close user keyboard by blurring active input/editor while staying in the Note Editor
    editorRef.current?.blur();
    titleInputRef.current?.blur();
    if (typeof document !== 'undefined' && document.activeElement instanceof HTMLElement) {
      document.activeElement.blur();
    }
    window.getSelection()?.removeAllRanges();
    setActiveImagePopover(null);

    const rawContent = editorRef.current
      ? editorRef.current.innerHTML
      : latestBodyHtmlRef.current;
    const hasEmbeddedImages = Boolean(
      (editorRef.current && editorRef.current.querySelectorAll('.aurora-image-block, img').length > 0) ||
        (note.images && note.images.length > 0 && isHandwritingModeRef.current)
    );
    const cleanText = (rawContent || '')
      .replace(/<[^>]*>/g, '')
      .replace(/&nbsp;/g, ' ')
      .replace(/\u200B/g, '')
      .replace(/•/g, '')
      .trim();
    const cleanTitle = title.trim();
    const hasActiveInk = inkStrokesRef.current.some((s) => !s.isErased);
    const hasNonBlankHandwritingPage =
      isHandwritingModeRef.current && inkPageBackgroundRef.current !== 'BLANK';

    const colorChanged =
      cardColorRef.current !== baselineCardColorRef.current;
    const themeChanged =
      noteThemeRef.current !== baselineNoteThemeRef.current;
    const reminderChanged =
      reminderAtRef.current !== baselineReminderAtRef.current ||
      reminderRepeatRef.current !== baselineReminderRepeatRef.current;

    if (
      hasUnsavedChangesRef.current &&
      (cleanTitle ||
        cleanText ||
        hasEmbeddedImages ||
        hasActiveInk ||
        hasNonBlankHandwritingPage ||
        tagsRef.current.length > 0 ||
        colorChanged ||
        themeChanged ||
        reminderChanged)
    ) {
      const updated = getConstructedNote();
      setDisplayedUpdatedAt(updated.updatedAt);
      onSave(updated);
      baselineSnapshotRef.current = {
        title: title.trim(),
        contentHtml: editorRef.current ? editorRef.current.innerHTML : updated.content,
        plainText: editorRef.current ? extractEditorPlainText(editorRef.current) : '',
      };
      baselineCardColorRef.current = cardColorRef.current;
      baselineNoteThemeRef.current = noteThemeRef.current;
      baselineReminderAtRef.current = reminderAtRef.current;
      baselineReminderRepeatRef.current = reminderRepeatRef.current;
    }

    historyRef.current = breakEditorHistoryGroup(historyRef.current);
    hasUnsavedChangesRef.current = false;
    setIsSavedClean(true);
    setIsRecentlySaved(true);
    setShowSavedIndicator(true);
    clearSavedResetTimer();
    savedResetTimerRef.current = window.setTimeout(() => {
      savedResetTimerRef.current = null;
      setIsRecentlySaved(false);
    }, SAVE_FEEDBACK_HOLD_MS);
  };

  const handleAutoSaveAndCloseRef = useRef(handleAutoSaveAndClose);
  handleAutoSaveAndCloseRef.current = handleAutoSaveAndClose;

  // Register Android native back button & gesture popstate listener
  useEffect(() => {
    try {
      window.history.pushState({ auroraModalOpen: true }, '');
    } catch {
      // ignore
    }

    const handlePopState = () => {
      handleAutoSaveAndCloseRef.current();
    };

    window.addEventListener('popstate', handlePopState);

    return () => {
      window.removeEventListener('popstate', handlePopState);
      if (!hasSavedRef.current) {
        handleAutoSaveAndCloseRef.current();
      }
    };
  }, []);

  const sizePxMap: Record<'small' | 'medium' | 'large', string> = {
    small: '0.925rem',
    medium: '1.25rem',
    large: '1.65rem',
  };

  const buildTextDecoration = (underline: boolean, strikethrough: boolean): string => {
    if (underline && strikethrough) return 'underline line-through';
    if (underline) return 'underline';
    if (strikethrough) return 'line-through';
    return 'none';
  };

  const getSpanTextDecorationFlags = (
    el: HTMLElement | null
  ): { underline: boolean; strikethrough: boolean } => {
    if (!el) return { underline: false, strikethrough: false };
    const td = (el.style.textDecoration || el.style.textDecorationLine || '').toLowerCase();
    return {
      underline: td.includes('underline') || el.tagName === 'U',
      strikethrough: td.includes('line-through') || el.tagName === 'S' || el.tagName === 'STRIKE',
    };
  };

  const createActiveStyleSpan = (
    bold: boolean,
    italic: boolean,
    sizeMode: 'small' | 'medium' | 'large',
    initialText: string = '\u200B',
    highlight: NoteHighlightColor | null = activeHighlightColor,
    underline: boolean = isUnderlineActive,
    strikethrough: boolean = isStrikethroughActive
  ): HTMLSpanElement => {
    const span = document.createElement('span');
    span.setAttribute('data-aurora-style', 'true');
    span.style.fontSize = sizePxMap[sizeMode];
    span.style.fontWeight = bold ? '700' : '400';
    span.style.fontStyle = italic ? 'italic' : 'normal';
    span.style.textDecoration = buildTextDecoration(underline, strikethrough);
    span.style.lineHeight = '1.35';
    if (highlight) {
      span.setAttribute('data-highlight', highlight);
    }
    span.textContent = initialText;
    return span;
  };

  const lastActiveLineRef = useRef<HTMLElement | null>(null);

  const placeCaretInEditableTarget = (targetEditable: HTMLElement, atStart: boolean = false) => {
    const selection = window.getSelection();
    if (!selection) return;

    const walker = document.createTreeWalker(targetEditable, NodeFilter.SHOW_TEXT);
    const textNodes: Text[] = [];
    let currentNode = walker.nextNode();
    while (currentNode) {
      textNodes.push(currentNode as Text);
      currentNode = walker.nextNode();
    }

    if (textNodes.length > 0) {
      const targetTextNode = atStart ? textNodes[0] : textNodes[textNodes.length - 1];
      const rawVal = targetTextNode.nodeValue || '';
      const offset = atStart
        ? rawVal.startsWith('\u200B')
          ? Math.min(1, targetTextNode.length)
          : 0
        : targetTextNode.length;
      const newRange = document.createRange();
      newRange.setStart(targetTextNode, offset);
      newRange.setEnd(targetTextNode, offset);
      selection.removeAllRanges();
      selection.addRange(newRange);
      return;
    }

    const newRange = document.createRange();
    newRange.selectNodeContents(targetEditable);
    newRange.collapse(atStart);
    selection.removeAllRanges();
    selection.addRange(newRange);
  };

  /**
   * Extracts clean inline HTML from any line or node, unwrapping block-level `<ul>`/`<li>`/`<div>`
   * tags so text NEVER drops onto a line underneath a checkbox or bullet.
   */
  const extractCleanInlineNodes = (source: Node | string | undefined): DocumentFragment => {
    const fragment = document.createDocumentFragment();
    if (!source) return fragment;

    const temp = document.createElement('div');
    if (typeof source === 'string') {
      temp.innerHTML = sanitizeNoteHtml(source);
    } else {
      temp.appendChild(source.cloneNode(true));
    }

    temp.querySelectorAll('input[type="checkbox"], .aurora-line-bullet, .aurora-line-number').forEach((el) => el.remove());

    const unwrapBlocks = (container: HTMLElement) => {
      const blocks = container.querySelectorAll('ul, ol, li, div, p');
      blocks.forEach((blk) => {
        const parent = blk.parentNode;
        if (!parent) return;
        while (blk.firstChild) {
          parent.insertBefore(blk.firstChild, blk);
        }
        parent.removeChild(blk);
      });
    };
    unwrapBlocks(temp);

    temp.querySelectorAll('br').forEach((br) => br.remove());

    temp.querySelectorAll('span[data-aurora-style="true"]').forEach((spanEl) => {
      const visible = (spanEl.textContent || '').replace(/\u200B/g, '');
      if (visible.length === 0) {
        spanEl.innerHTML = '';
        spanEl.textContent = '\u200B';
      } else {
        spanEl.querySelectorAll('br').forEach((br) => br.remove());
      }
    });

    while (temp.firstChild) {
      fragment.appendChild(temp.firstChild);
    }
    return fragment;
  };

  const getLineAlignment = (line: HTMLElement | null): NoteTextAlign => {
    if (!line) return 'left';
    const attr = line.getAttribute('data-text-align');
    if (attr) return normalizeNoteTextAlign(attr);
    return normalizeNoteTextAlign(line.style.textAlign);
  };

  const applyAlignmentToLineElement = (line: HTMLElement, align: NoteTextAlign) => {
    if (!line || line.classList.contains('aurora-image-block')) return;
    if (align === 'left') {
      line.removeAttribute('data-text-align');
    } else {
      line.setAttribute('data-text-align', align);
    }
    if (line.classList.contains('aurora-checklist-line')) {
      line.style.justifyContent =
        align === 'center' ? 'center' : align === 'right' ? 'flex-end' : 'flex-start';
      const textDiv = line.querySelector('.aurora-checklist-text') as HTMLElement | null;
      if (textDiv) {
        textDiv.style.textAlign = align;
        textDiv.style.flex = align === 'left' ? '1 1 0%' : '0 1 auto';
      }
    } else {
      line.style.textAlign = align;
    }
  };

  /**
   * Creates a unified single-row line element that can hold a Checkbox, a Bullet, or both
   * side-by-side with inline text right next to them (never pushing text underneath).
   * Note: Only `editorRef` is `contenteditable="true"`; prefix elements (`checkbox`, `bullet`)
   * are `contenteditable="false"`, avoiding nested editing hosts so selection and formatting never break.
   */
  const createFormattedLine = (options: {
    initialContent?: Node | string;
    hasCheckbox: boolean;
    checked?: boolean;
    hasBullet: boolean;
    hasNumbered?: boolean;
    lineNumber?: number;
    textAlign?: NoteTextAlign;
  }): HTMLDivElement => {
    const {
      initialContent,
      hasCheckbox,
      checked = false,
      hasBullet,
      hasNumbered = false,
      lineNumber = 1,
      textAlign = textAlignModeRef.current,
    } = options;
    const effectiveNumbered = Boolean(hasNumbered && !hasBullet);
    const safeNumber = Math.max(1, Math.min(9999, Math.floor(lineNumber || 1)));
    const hasActiveInlineStyle =
      isBoldActive ||
      isItalicActive ||
      isUnderlineActive ||
      isStrikethroughActive ||
      textSizeMode !== 'small' ||
      activeHighlightColor !== null;

    const populateLineTextContainer = (container: HTMLElement, frag: DocumentFragment) => {
      const hasVisibleText = (frag.textContent || '').replace(/\u200B/g, '').trim().length > 0;
      const hasStyledSpan = Boolean(
        (frag as ParentNode).querySelector &&
          (frag as ParentNode).querySelector(
            'span[data-aurora-style="true"], b, strong, i, em, u, s, strike'
          )
      );

      if (frag.childNodes.length > 0 && (hasVisibleText || hasStyledSpan)) {
        container.appendChild(frag);
      } else if (hasActiveInlineStyle) {
        container.appendChild(
          createActiveStyleSpan(
            isBoldActive,
            isItalicActive,
            textSizeMode,
            '\u200B',
            activeHighlightColor,
            isUnderlineActive,
            isStrikethroughActive
          )
        );
      } else if (hasCheckbox || hasBullet || effectiveNumbered) {
        container.textContent = '\u200B';
      } else {
        container.innerHTML = '<br>';
      }
    };

    if (!hasCheckbox && !hasBullet && !effectiveNumbered) {
      const plainLine = document.createElement('div');
      plainLine.className = 'focus:outline-none min-h-[1.5em]';
      const frag = extractCleanInlineNodes(initialContent);
      populateLineTextContainer(plainLine, frag);
      applyAlignmentToLineElement(plainLine, textAlign);
      return plainLine;
    }

    const line = document.createElement('div');
    line.className =
      'aurora-checklist-line flex items-center gap-2 my-0.5 group';
    line.setAttribute('data-checklist', hasCheckbox ? 'true' : 'false');
    line.setAttribute('data-bullet', hasBullet ? 'true' : 'false');
    line.setAttribute('data-numbered', effectiveNumbered ? 'true' : 'false');
    if (effectiveNumbered) {
      line.setAttribute('data-number', String(safeNumber));
    } else {
      line.removeAttribute('data-number');
    }

    const textDiv = document.createElement('div');
    textDiv.className =
      'aurora-checklist-text flex-1 focus:outline-none min-w-[20px] text-sm sm:text-base leading-relaxed text-[#1E1A24] dark:text-[#F7EEFC] select-text';

    const frag = extractCleanInlineNodes(initialContent);
    populateLineTextContainer(textDiv, frag);

    if (hasCheckbox) {
      const checkbox = document.createElement('input');
      checkbox.type = 'checkbox';
      checkbox.checked = checked;
      if (checked) {
        checkbox.setAttribute('checked', 'checked');
      }
      checkbox.className =
        'aurora-inline-checkbox cursor-pointer shrink-0 select-none';
      checkbox.setAttribute('contenteditable', 'false');
      line.appendChild(checkbox);
      bindCheckboxBehavior(checkbox, textDiv);
    }

    if (hasBullet) {
      const bulletSpan = document.createElement('span');
      bulletSpan.className =
        'aurora-line-bullet text-[#5925DC] dark:text-[#C296FD] font-bold text-base leading-none select-none shrink-0';
      bulletSpan.setAttribute('contenteditable', 'false');
      bulletSpan.textContent = '•';
      line.appendChild(bulletSpan);
    } else if (effectiveNumbered) {
      const numberSpan = document.createElement('span');
      numberSpan.className =
        'aurora-line-number text-[#5925DC] dark:text-[#C296FD] font-semibold text-sm leading-none select-none shrink-0 tabular-nums';
      numberSpan.setAttribute('contenteditable', 'false');
      numberSpan.textContent = `${safeNumber}.`;
      line.appendChild(numberSpan);
    }

    line.appendChild(textDiv);
    applyAlignmentToLineElement(line, textAlign);
    return line;
  };

  /**
   * Normalizes top-level bare text nodes, <br>-separated lines, or legacy <ul><li> lists
   * inside editorRef into clean block-level line elements.
   */
  const normalizeEditorLines = () => {
    const root = editorRef.current;
    if (!root) return;

    // Strip any legacy nested contenteditable attributes on line divs so root is the single editing host
    root.querySelectorAll('.aurora-checklist-line, .aurora-checklist-text').forEach((el) => {
      el.removeAttribute('contenteditable');
    });

    // Convert any legacy <ul> / <ol> lists into aurora formatted bullet lines
    const legacyLists = Array.from(root.querySelectorAll('ul, ol'));
    legacyLists.forEach((listEl) => {
      const parent = listEl.parentNode;
      if (!parent) return;
      const items = Array.from(listEl.querySelectorAll('li'));
      if (items.length === 0) {
        parent.removeChild(listEl);
        return;
      }
      const isOrderedList = listEl.tagName === 'OL';
      items.forEach((li, idx) => {
        const hasCb = Boolean(li.querySelector('input[type="checkbox"]'));
        const cbEl = li.querySelector('input[type="checkbox"]') as HTMLInputElement | null;
        const formatted = createFormattedLine({
          initialContent: li,
          hasCheckbox: hasCb,
          checked: Boolean(cbEl?.checked),
          hasBullet: !isOrderedList,
          hasNumbered: isOrderedList,
          lineNumber: idx + 1,
        });
        if (parent === root) {
          root.insertBefore(formatted, listEl);
        } else {
          root.insertBefore(formatted, listEl.closest('.aurora-checklist-line') || listEl);
        }
      });
      parent.removeChild(listEl);
    });

    const children = Array.from(root.childNodes);
    const hasBareInlineNodes = children.some(
      (node) =>
        node.nodeType === Node.TEXT_NODE ||
        (node.nodeType === Node.ELEMENT_NODE &&
          !['DIV', 'P', 'H1', 'H2', 'H3'].includes(
            (node as HTMLElement).tagName
          ))
    );

    if (!hasBareInlineNodes) return;

    let currentBlock: HTMLDivElement | null = null;
    children.forEach((node) => {
      if (
        node.nodeType === Node.ELEMENT_NODE &&
        ['DIV', 'P', 'H1', 'H2', 'H3'].includes(
          (node as HTMLElement).tagName
        )
      ) {
        currentBlock = null;
        return;
      }

      if (
        node.nodeType === Node.ELEMENT_NODE &&
        (node as HTMLElement).tagName === 'BR'
      ) {
        if (!currentBlock) {
          const emptyLine = document.createElement('div');
          emptyLine.className = 'focus:outline-none min-h-[1.5em]';
          emptyLine.innerHTML = '<br>';
          applyAlignmentToLineElement(emptyLine, textAlignModeRef.current);
          root.replaceChild(emptyLine, node);
        } else {
          if (!currentBlock.innerHTML.trim()) {
            currentBlock.innerHTML = '<br>';
          }
          root.removeChild(node);
          currentBlock = null;
        }
        return;
      }

      if (
        node.nodeType === Node.TEXT_NODE &&
        !(node.textContent || '').trim() &&
        children.length > 1 &&
        !currentBlock
      ) {
        return;
      }

      if (!currentBlock) {
        currentBlock = document.createElement('div');
        currentBlock.className = 'focus:outline-none min-h-[1.5em]';
        applyAlignmentToLineElement(currentBlock, textAlignModeRef.current);
        root.insertBefore(currentBlock, node);
      }
      currentBlock.appendChild(node);
    });
  };

  /**
   * Resolves the top-level line element inside editorRef containing `node`.
   */
  const resolveTopLevelLine = useCallback(
    (node: Node | null, offset?: number): HTMLElement | null => {
      const root = editorRef.current;
      if (!root || !node) return null;
      if (node === root) {
        if (typeof offset === 'number' && root.childNodes.length > 0) {
          const clampedIdx = Math.max(0, Math.min(offset, root.childNodes.length - 1));
          const candidate = root.childNodes[clampedIdx];
          if (candidate instanceof HTMLElement) {
            if (
              candidate.classList.contains('aurora-image-block') &&
              offset > 0 &&
              root.childNodes[offset - 1] instanceof HTMLElement &&
              !(root.childNodes[offset - 1] as HTMLElement).classList.contains('aurora-image-block')
            ) {
              return root.childNodes[offset - 1] as HTMLElement;
            }
            return candidate;
          }
          if (offset > 0 && root.childNodes[offset - 1] instanceof HTMLElement) {
            return root.childNodes[offset - 1] as HTMLElement;
          }
        }
        return (root.lastElementChild as HTMLElement) || null;
      }
      let curr: Node | null = node;
      while (curr && curr.parentNode && curr.parentNode !== root) {
        if (
          curr.parentNode instanceof HTMLElement &&
          curr.parentNode.classList.contains('aurora-checklist-line')
        ) {
          return curr.parentNode;
        }
        curr = curr.parentNode;
      }
      if (curr && curr.parentNode === root && curr instanceof HTMLElement) {
        return curr;
      }
      return null;
    },
    []
  );

  const getLineFormattingFlags = (line: HTMLElement | null): {
    hasCheckbox: boolean;
    checked: boolean;
    hasBullet: boolean;
    hasNumbered: boolean;
    lineNumber: number;
  } => {
    if (!line) {
      return { hasCheckbox: false, checked: false, hasBullet: false, hasNumbered: false, lineNumber: 0 };
    }
    const cb = line.querySelector('input[type="checkbox"]') as HTMLInputElement | null;
    const hasCheckbox =
      line.getAttribute('data-checklist') === 'true' || Boolean(cb);
    const checked = Boolean(
      cb &&
        (cb.getAttribute('data-checked') === 'true' ||
          cb.checked ||
          cb.hasAttribute('checked'))
    );
    const hasBullet =
      line.getAttribute('data-bullet') === 'true' ||
      Boolean(line.querySelector('.aurora-line-bullet')) ||
      line.tagName === 'LI' ||
      Boolean(line.querySelector('li'));
    const numSpan = line.querySelector('.aurora-line-number') as HTMLElement | null;
    const hasNumbered =
      !hasBullet &&
      (line.getAttribute('data-numbered') === 'true' || Boolean(numSpan));
    const parsedFromAttr = parseInt(line.getAttribute('data-number') || '', 10);
    const parsedFromText = parseInt((numSpan?.textContent || '').replace(/[^\d]/g, ''), 10);
    const lineNumber = hasNumbered
      ? Number.isFinite(parsedFromAttr) && parsedFromAttr > 0
        ? parsedFromAttr
        : Number.isFinite(parsedFromText) && parsedFromText > 0
        ? parsedFromText
        : 1
      : 0;
    return { hasCheckbox, checked, hasBullet, hasNumbered, lineNumber };
  };

  const computePreviousLineNumber = (line: HTMLElement | null): number => {
    const prev = line?.previousElementSibling as HTMLElement | null;
    if (!prev || prev.classList.contains('aurora-image-block')) return 0;
    const prevFlags = getLineFormattingFlags(prev);
    return prevFlags.hasNumbered ? prevFlags.lineNumber : 0;
  };

  const renumberFollowingNumberedLines = (startLine: HTMLElement | null) => {
    if (!startLine) return;
    const startFlags = getLineFormattingFlags(startLine);
    if (!startFlags.hasNumbered) return;
    let nextExpected = startFlags.lineNumber + 1;
    let curr = startLine.nextElementSibling as HTMLElement | null;
    while (curr && !curr.classList.contains('aurora-image-block')) {
      const flags = getLineFormattingFlags(curr);
      if (!flags.hasNumbered) break;
      curr.setAttribute('data-number', String(nextExpected));
      const numSpan = curr.querySelector('.aurora-line-number') as HTMLElement | null;
      if (numSpan) {
        numSpan.textContent = `${nextExpected}.`;
      }
      nextExpected += 1;
      curr = curr.nextElementSibling as HTMLElement | null;
    }
  };

  /**
   * Ensures there is a focused editable line container at the current selection and applies
   * the active Bold, Italic, Underline, Strikethrough, and H2/H1 style either to the selected range or at the caret.
   */
  const applyInlineStyleAtCursorOrSelection = (
    nextBold: boolean,
    nextItalic: boolean,
    nextSizeMode: 'small' | 'medium' | 'large',
    nextHighlight: NoteHighlightColor | null = activeHighlightColor,
    nextUnderline: boolean = isUnderlineActive,
    nextStrikethrough: boolean = isStrikethroughActive
  ) => {
    const root = editorRef.current;
    if (!root || isReadOnly) return;
    root.focus();
    normalizeEditorLines();

    const selection = window.getSelection();
    if (!selection) return;

    let range: Range | null = selection.rangeCount > 0 ? selection.getRangeAt(0) : null;
    let topLine: HTMLElement | null =
      range && root.contains(range.startContainer)
        ? resolveTopLevelLine(range.startContainer)
        : (root.lastElementChild as HTMLElement | null);

    if (!topLine || topLine.classList.contains('aurora-image-block')) {
      const created = createFormattedLine({
        hasCheckbox: isCurrentLineChecklist,
        hasBullet: isBulletModeActive,
        hasNumbered: isNumberedModeActive && !isBulletModeActive,
        lineNumber: computePreviousLineNumber(topLine) + 1,
        textAlign: textAlignModeRef.current,
      });
      if (topLine && topLine.parentNode === root) {
        root.insertBefore(created, topLine.nextSibling);
      } else {
        root.appendChild(created);
      }
      topLine = created;
      range = null;
    }

    if (root.childNodes.length > 0) {
      root.style.textAlign = '';
    }

    const editableTarget =
      (topLine.querySelector('.aurora-checklist-text') as HTMLElement | null) || topLine;

    if (!range || !editableTarget.contains(range.startContainer)) {
      range = document.createRange();
      range.selectNodeContents(editableTarget);
      range.collapse(false);
      selection.removeAllRanges();
      selection.addRange(range);
    }

    // Case 1: User selected text -> wrap/apply style directly to the selected text
    if (!range.collapsed) {
      const selectedText = (range.toString() || '').replace(/\u200B/g, '');
      if (selectedText.length > 0) {
        range.deleteContents();
        const styledSpan = createActiveStyleSpan(
          nextBold,
          nextItalic,
          nextSizeMode,
          selectedText,
          nextHighlight,
          nextUnderline,
          nextStrikethrough
        );
        range.insertNode(styledSpan);
        const newRange = document.createRange();
        newRange.selectNodeContents(styledSpan);
        selection.removeAllRanges();
        selection.addRange(newRange);
        markNoteDirty();
        syncBodyTextSnapshot(root);
        commitHistorySnapshot(title, root.innerHTML, true);
        return;
      }
    }

    // Case 2: Caret is collapsed -> check if already inside an existing [data-aurora-style="true"] span
    const startEl =
      range.startContainer.nodeType === Node.ELEMENT_NODE
        ? (range.startContainer as HTMLElement)
        : range.startContainer.parentElement;
    const existingStyleSpan = startEl?.closest('span[data-aurora-style="true"]') as HTMLElement | null;

    if (existingStyleSpan && editableTarget.contains(existingStyleSpan)) {
      const visibleInExisting = (existingStyleSpan.textContent || '').replace(/\u200B/g, '');
      if (visibleInExisting.length === 0) {
        // Empty style placeholder span -> update its styles in place
        existingStyleSpan.style.fontSize = sizePxMap[nextSizeMode];
        existingStyleSpan.style.fontWeight = nextBold ? '700' : '400';
        existingStyleSpan.style.fontStyle = nextItalic ? 'italic' : 'normal';
        existingStyleSpan.style.textDecoration = buildTextDecoration(
          nextUnderline,
          nextStrikethrough
        );
        if (nextHighlight) {
          existingStyleSpan.setAttribute('data-highlight', nextHighlight);
        } else {
          existingStyleSpan.removeAttribute('data-highlight');
        }
        if (!existingStyleSpan.firstChild || existingStyleSpan.firstChild.nodeType !== Node.TEXT_NODE) {
          existingStyleSpan.textContent = '\u200B';
        }
        const textNode = existingStyleSpan.firstChild as Text;
        const newRange = document.createRange();
        newRange.setStart(textNode, textNode.length);
        newRange.setEnd(textNode, textNode.length);
        selection.removeAllRanges();
        selection.addRange(newRange);
        markNoteDirty();
        syncBodyTextSnapshot(root);
        return;
      }

      // Existing span already has text -> split at caret and insert new sibling span right after it
      const afterInSpan = document.createRange();
      afterInSpan.selectNodeContents(existingStyleSpan);
      afterInSpan.setStart(range.endContainer, range.endOffset);
      const trailingText = (afterInSpan.toString() || '').replace(/\u200B/g, '');
      let trailingSpan: HTMLSpanElement | null = null;
      if (trailingText.length > 0) {
        afterInSpan.deleteContents();
        trailingSpan = existingStyleSpan.cloneNode(false) as HTMLSpanElement;
        trailingSpan.textContent = trailingText;
      }

      const styledSpan = createActiveStyleSpan(
        nextBold,
        nextItalic,
        nextSizeMode,
        '\u200B',
        nextHighlight,
        nextUnderline,
        nextStrikethrough
      );
      const spanParent = existingStyleSpan.parentNode || editableTarget;
      spanParent.insertBefore(styledSpan, existingStyleSpan.nextSibling);
      if (trailingSpan) {
        spanParent.insertBefore(trailingSpan, styledSpan.nextSibling);
      }

      const textNode = styledSpan.firstChild as Text;
      const newRange = document.createRange();
      newRange.setStart(textNode, textNode.length);
      newRange.setEnd(textNode, textNode.length);
      selection.removeAllRanges();
      selection.addRange(newRange);
      markNoteDirty();
      syncBodyTextSnapshot(root);
      return;
    }

    // If the line only had a placeholder <br>, clear it before inserting the styled span
    if (
      editableTarget.childNodes.length === 1 &&
      editableTarget.firstChild instanceof HTMLElement &&
      editableTarget.firstChild.tagName === 'BR'
    ) {
      editableTarget.innerHTML = '';
      range = document.createRange();
      range.selectNodeContents(editableTarget);
      range.collapse(false);
    }

    const styledSpan = createActiveStyleSpan(
      nextBold,
      nextItalic,
      nextSizeMode,
      '\u200B',
      nextHighlight,
      nextUnderline,
      nextStrikethrough
    );
    range.collapse(false);
    range.insertNode(styledSpan);

    const textNode = styledSpan.firstChild as Text;
    const newRange = document.createRange();
    newRange.setStart(textNode, textNode.length);
    newRange.setEnd(textNode, textNode.length);
    selection.removeAllRanges();
    selection.addRange(newRange);

    markNoteDirty();
    syncBodyTextSnapshot(root);
  };

  /**
   * Formatting Functions (Bold, Italic, H2, H1)
   */
  const handleBoldClick = () => {
    if (isReadOnly) return;
    const nextBold = !isBoldActive;
    setIsBoldActive(nextBold);
    applyInlineStyleAtCursorOrSelection(
      nextBold,
      isItalicActive,
      textSizeMode,
      activeHighlightColor,
      isUnderlineActive,
      isStrikethroughActive
    );
  };

  const handleItalicClick = () => {
    if (isReadOnly) return;
    const nextItalic = !isItalicActive;
    setIsItalicActive(nextItalic);
    applyInlineStyleAtCursorOrSelection(
      isBoldActive,
      nextItalic,
      textSizeMode,
      activeHighlightColor,
      isUnderlineActive,
      isStrikethroughActive
    );
  };

  const handleUnderlineClick = () => {
    if (isReadOnly) return;
    const nextUnderline = !isUnderlineActive;
    setIsUnderlineActive(nextUnderline);
    applyInlineStyleAtCursorOrSelection(
      isBoldActive,
      isItalicActive,
      textSizeMode,
      activeHighlightColor,
      nextUnderline,
      isStrikethroughActive
    );
  };

  const handleStrikethroughClick = () => {
    if (isReadOnly) return;
    const nextStrikethrough = !isStrikethroughActive;
    setIsStrikethroughActive(nextStrikethrough);
    applyInlineStyleAtCursorOrSelection(
      isBoldActive,
      isItalicActive,
      textSizeMode,
      activeHighlightColor,
      isUnderlineActive,
      nextStrikethrough
    );
  };

  const handleSelectSize = (clickedMode: 'small' | 'medium' | 'large') => {
    if (isReadOnly) return;
    // Tapping H2 or H1 again toggles it off and returns to normal small size
    const nextMode: 'small' | 'medium' | 'large' =
      clickedMode !== 'small' && textSizeMode === clickedMode ? 'small' : clickedMode;

    setTextSizeMode(nextMode);
    applyInlineStyleAtCursorOrSelection(
      isBoldActive,
      isItalicActive,
      nextMode,
      activeHighlightColor,
      isUnderlineActive,
      isStrikethroughActive
    );
  };

  const handleSelectHighlight = (color: NoteHighlightColor | null) => {
    if (isReadOnly) return;
    setActiveHighlightColor(color);
    setShowHighlightPopover(false);
    applyInlineStyleAtCursorOrSelection(
      isBoldActive,
      isItalicActive,
      textSizeMode,
      color,
      isUnderlineActive,
      isStrikethroughActive
    );
  };

  const handleSelectCardColor = (nextColor: NoteCardColor) => {
    if (isReadOnly) return;
    if (isThemeActive && nextColor !== 'default') return;
    setCardColor(nextColor);
    cardColorRef.current = nextColor;
    setShowMoreMenu(false);
    markNoteDirty();
  };

  const handleSelectNoteTheme = (nextTheme: NoteTheme) => {
    if (isReadOnly) return;
    if (isCardColorActive && nextTheme !== 'plain') return;
    setNoteTheme(nextTheme);
    noteThemeRef.current = nextTheme;
    markNoteDirty();
  };

  const handleApplyNoteTemplate = (template: NoteTemplate, mode: 'replace' | 'append') => {
    if (isReadOnly) return;
    const root = editorRef.current;
    if (!root) return;

    historyRef.current = breakEditorHistoryGroup(historyRef.current);
    commitHistorySnapshot(title, root.innerHTML, true);

    let nextTitle = title;
    if (mode === 'replace') {
      root.innerHTML = '';
      nextTitle = buildTemplateTitle(template);
      setTitle(nextTitle);
    } else {
      if (!title.trim()) {
        nextTitle = buildTemplateTitle(template);
        setTitle(nextTitle);
      }
      if (root.childNodes.length > 0) {
        const spacer = createFormattedLine({
          initialContent: '',
          hasCheckbox: false,
          hasBullet: false,
          hasNumbered: false,
          textAlign: 'left',
        });
        root.appendChild(spacer);
      }
    }

    for (const line of template.lines) {
      if (line.kind === 'heading') {
        const headingSpan = createActiveStyleSpan(
          true,
          false,
          'medium',
          line.text,
          null,
          false,
          false
        );
        const lineEl = createFormattedLine({
          initialContent: headingSpan,
          hasCheckbox: false,
          hasBullet: false,
          hasNumbered: false,
          textAlign: 'left',
        });
        root.appendChild(lineEl);
      } else if (line.kind === 'checkbox') {
        const lineEl = createFormattedLine({
          initialContent: line.text || '\u200B',
          hasCheckbox: true,
          checked: false,
          hasBullet: false,
          hasNumbered: false,
          textAlign: 'left',
        });
        root.appendChild(lineEl);
      } else if (line.kind === 'bullet') {
        const lineEl = createFormattedLine({
          initialContent: line.text || '\u200B',
          hasCheckbox: false,
          hasBullet: true,
          hasNumbered: false,
          textAlign: 'left',
        });
        root.appendChild(lineEl);
      } else if (line.kind === 'numbered') {
        const lineEl = createFormattedLine({
          initialContent: line.text || '\u200B',
          hasCheckbox: false,
          hasBullet: false,
          hasNumbered: true,
          lineNumber: line.num ?? 1,
          textAlign: 'left',
        });
        root.appendChild(lineEl);
      } else {
        const lineEl = createFormattedLine({
          initialContent: line.text,
          hasCheckbox: false,
          hasBullet: false,
          hasNumbered: false,
          textAlign: 'left',
        });
        root.appendChild(lineEl);
      }
    }

    latestBodyHtmlRef.current = root.innerHTML;
    setShowTemplatesModal(false);
    setShowMoreMenu(false);
    syncBodyTextSnapshot(root);
    markNoteDirty();
    commitHistorySnapshot(nextTitle, root.innerHTML, true);
  };

  const handleSaveReminder = (nextAt: number | null, nextRepeat: ReminderRepeat) => {
    if (isReadOnly) return;
    const safeAt = normalizeReminderAt(nextAt);
    const safeRepeat = safeAt !== null ? normalizeReminderRepeat(nextRepeat) : 'none';
    setReminderAt(safeAt);
    setReminderRepeat(safeRepeat);
    reminderAtRef.current = safeAt;
    reminderRepeatRef.current = safeRepeat;
    // Immediately persist reminder changes so local alerts fire even while the editor stays open.
    const updated = getConstructedNote();
    setDisplayedUpdatedAt(updated.updatedAt);
    onSave(updated);
    baselineReminderAtRef.current = safeAt;
    baselineReminderRepeatRef.current = safeRepeat;
    // Request optional browser Notification permission once when the user sets a reminder.
    if (
      safeAt !== null &&
      typeof window !== 'undefined' &&
      'Notification' in window &&
      window.Notification.permission === 'default'
    ) {
      window.Notification.requestPermission().catch(() => {
        // Ignore denied/blocked permission prompts cleanly
      });
    }
  };

  const handleSelectAlign = (nextAlign: NoteTextAlign) => {
    if (isReadOnly) return;
    setTextAlignMode(nextAlign);
    textAlignModeRef.current = nextAlign;

    const root = editorRef.current;
    if (!root) return;
    root.focus();

    const hasChildren = root.childNodes.length > 0;
    if (!hasChildren) {
      // Empty editor: align root so placeholder and caret jump immediately to Left / Center / Right
      root.style.textAlign = nextAlign === 'left' ? '' : nextAlign;
      const sel = window.getSelection();
      if (sel) {
        const range = document.createRange();
        range.selectNodeContents(root);
        range.collapse(true);
        sel.removeAllRanges();
        sel.addRange(range);
      }
      return;
    }

    root.style.textAlign = '';
    const targetLines = getTargetLinesForToolbarAction();
    if (targetLines.length === 0) return;

    if (historyRef.current.present.contentHtml === root.innerHTML) {
      historyRef.current = replacePresentEditorHistory(historyRef.current, {
        ...historyRef.current.present,
        caret: captureCaretBookmark('body'),
      });
    }

    targetLines.forEach((line) => applyAlignmentToLineElement(line, nextAlign));
    lastActiveLineRef.current = targetLines[targetLines.length - 1];

    const sel = window.getSelection();
    if (!sel || sel.rangeCount === 0 || !root.contains(sel.getRangeAt(0).startContainer)) {
      const targetEditable =
        (targetLines[0].querySelector('.aurora-checklist-text') as HTMLElement | null) ||
        targetLines[0];
      placeCaretInEditableTarget(targetEditable, false);
    }

    markNoteDirty();
    syncBodyTextSnapshot(root);
    commitHistorySnapshot(title, root.innerHTML, true);
  };

  /**
   * Updates `isCurrentLineChecklist`, `isBulletModeActive`, and `textAlignMode` state
   * and clamps the caret out of the prefix slot.
   */
  const syncCursorLineStateAndEnforceMinusOneRule = useCallback(
    (syncToolbarButtonsOnLineMove: boolean = false) => {
      const root = editorRef.current;
      if (!root) return;
      const selection = window.getSelection();
      if (!selection || selection.rangeCount === 0) return;

      const range = selection.getRangeAt(0);
      if (!root.contains(range.startContainer)) return;

      const line = resolveTopLevelLine(range.startContainer, range.startOffset);
      if (!line || line.classList.contains('aurora-image-block')) return;
      lastActiveLineRef.current = line;

      const { hasCheckbox, hasBullet, hasNumbered } = getLineFormattingFlags(line);
      if (syncToolbarButtonsOnLineMove) {
        setIsCurrentLineChecklist(hasCheckbox);
        setIsBulletModeActive(hasBullet);
        setIsNumberedModeActive(hasNumbered);
        const nextLineAlign = getLineAlignment(line);
        setTextAlignMode(nextLineAlign);
        textAlignModeRef.current = nextLineAlign;
      }

      // Enforce the -1 rule: if the caret landed on the line container before .aurora-checklist-text,
      // move it inside .aurora-checklist-text so typing behind bullet/number/checkbox is blocked.
      if (line && (hasCheckbox || hasBullet || hasNumbered) && range.collapsed) {
        const textDiv = line.querySelector('.aurora-checklist-text') as HTMLElement | null;
        if (textDiv && !textDiv.contains(range.startContainer)) {
          placeCaretInEditableTarget(textDiv, true);
        }
      }
    },
    [resolveTopLevelLine]
  );
  syncCursorLineStateRef.current = syncCursorLineStateAndEnforceMinusOneRule;

  /**
   * Replaces `line` with an updated formatted line (or plain line) preserving its inline text
   * and alignment, and placing the caret inside the editable text container.
   */
  const updateLineFormatting = (
    line: HTMLElement,
    nextHasCheckbox: boolean,
    nextHasBullet: boolean,
    placeCaretAtStart: boolean = false,
    nextHasNumbered: boolean = false,
    nextLineNumber?: number
  ): HTMLDivElement => {
    const { checked } = getLineFormattingFlags(line);
    const currentAlign = getLineAlignment(line);
    const effectiveNumbered = Boolean(nextHasNumbered && !nextHasBullet);
    const resolvedNumber = effectiveNumbered
      ? nextLineNumber || computePreviousLineNumber(line) + 1
      : 1;
    const sourceContent = (line.querySelector('.aurora-checklist-text') || line) as HTMLElement;
    const replacement = createFormattedLine({
      initialContent: sourceContent,
      hasCheckbox: nextHasCheckbox,
      checked: nextHasCheckbox ? checked : false,
      hasBullet: nextHasBullet,
      hasNumbered: effectiveNumbered,
      lineNumber: resolvedNumber,
      textAlign: currentAlign,
    });

    line.parentNode?.replaceChild(replacement, line);
    if (effectiveNumbered) {
      renumberFollowingNumberedLines(replacement);
    }
    if (editorRef.current && editorRef.current.childNodes.length > 0) {
      editorRef.current.style.textAlign = '';
    }
    lastActiveLineRef.current = replacement;

    const targetEditable =
      (replacement.querySelector('.aurora-checklist-text') as HTMLElement | null) ||
      replacement;
    editorRef.current?.focus();
    placeCaretInEditableTarget(targetEditable, placeCaretAtStart);

    setIsCurrentLineChecklist(nextHasCheckbox);
    setIsBulletModeActive(nextHasBullet);
    setIsNumberedModeActive(effectiveNumbered);
    markNoteDirty();
    syncBodyTextSnapshot();
    if (editorRef.current) {
      commitHistorySnapshot(title, editorRef.current.innerHTML, true);
    }
    return replacement;
  };

  /**
   * Ensures there is at least one editable line at the cursor and returns the target lines.
   */
  const getTargetLinesForToolbarAction = (): HTMLElement[] => {
    const root = editorRef.current;
    if (!root) return [];
    root.focus();

    const selection = window.getSelection();
    const preRange =
      selection &&
      selection.rangeCount > 0 &&
      root.contains(selection.getRangeAt(0).startContainer)
        ? selection.getRangeAt(0)
        : null;
    const wasCollapsed = preRange ? preRange.collapsed : true;
    const savedStartNode = preRange ? preRange.startContainer : null;
    const savedStartOffset = preRange ? preRange.startOffset : undefined;
    const savedEndNode = preRange ? preRange.endContainer : null;
    const savedEndOffset = preRange ? preRange.endOffset : undefined;

    normalizeEditorLines();

    if (!selection) return [];

    let startLine: HTMLElement | null = null;
    let endLine: HTMLElement | null = null;

    if (savedStartNode && root.contains(savedStartNode)) {
      startLine = resolveTopLevelLine(savedStartNode, savedStartOffset);
    }
    if (!wasCollapsed && savedEndNode && root.contains(savedEndNode)) {
      endLine = resolveTopLevelLine(savedEndNode, savedEndOffset);
    }

    if (
      (!startLine || startLine.classList.contains('aurora-image-block')) &&
      lastActiveLineRef.current &&
      root.contains(lastActiveLineRef.current) &&
      !lastActiveLineRef.current.classList.contains('aurora-image-block')
    ) {
      startLine = lastActiveLineRef.current;
      if (wasCollapsed) {
        endLine = startLine;
      }
    }

    if (!startLine) {
      let range: Range;
      if (selection.rangeCount === 0 || !root.contains(selection.getRangeAt(0).startContainer)) {
        range = document.createRange();
        range.selectNodeContents(root);
        range.collapse(false);
        selection.removeAllRanges();
        selection.addRange(range);
      } else {
        range = selection.getRangeAt(0);
      }
      startLine = resolveTopLevelLine(range.startContainer, range.startOffset);
      endLine = wasCollapsed ? startLine : resolveTopLevelLine(range.endContainer, range.endOffset);
    }

    if (startLine && startLine.classList.contains('aurora-image-block')) {
      const prev = startLine.previousElementSibling as HTMLElement | null;
      if (prev && !prev.classList.contains('aurora-image-block')) {
        startLine = prev;
        endLine = prev;
      } else {
        const lineAbove = createFormattedLine({
          hasCheckbox: false,
          hasBullet: false,
        });
        startLine.parentNode?.insertBefore(lineAbove, startLine);
        startLine = lineAbove;
        endLine = lineAbove;
      }
    } else if (!startLine) {
      const plainDiv = createFormattedLine({
        hasCheckbox: false,
        hasBullet: false,
      });
      root.appendChild(plainDiv);
      startLine = plainDiv;
      endLine = plainDiv;
    }

    if (wasCollapsed || !endLine) {
      endLine = startLine;
    }

    const targetLines: HTMLElement[] = [];
    if (startLine && endLine) {
      let current: HTMLElement | null = startLine;
      while (current) {
        if (!current.classList.contains('aurora-image-block')) {
          targetLines.push(current);
        }
        if (current === endLine || !current.nextElementSibling) break;
        current = current.nextElementSibling as HTMLElement;
      }
    } else if (startLine) {
      targetLines.push(startLine);
    }

    return targetLines;
  };

  /**
   * Toggles Bullet List active/inactive state on the current line(s).
   * Coexists cleanly with Checkbox on the same line and is mutually exclusive with Numbered List.
   */
  const handleOutlineClick = () => {
    if (isReadOnly) return;
    const targetLines = getTargetLinesForToolbarAction();
    if (targetLines.length === 0) return;

    const firstFlags = getLineFormattingFlags(targetLines[0]);
    const nextBulletState = !(isBulletModeActive || firstFlags.hasBullet);

    targetLines.forEach((line) => {
      const flags = getLineFormattingFlags(line);
      updateLineFormatting(line, flags.hasCheckbox, nextBulletState, false, false);
    });
  };

  /**
   * Toggles Numbered List active/inactive state on the current line(s).
   * Auto-continues 1., 2., 3. on Enter, coexists cleanly with Checkbox, and is mutually exclusive with Bullet List.
   */
  const handleNumberedClick = () => {
    if (isReadOnly) return;
    const targetLines = getTargetLinesForToolbarAction();
    if (targetLines.length === 0) return;

    const firstFlags = getLineFormattingFlags(targetLines[0]);
    const nextNumberedState = !(isNumberedModeActive || firstFlags.hasNumbered);
    let nextNumber = computePreviousLineNumber(targetLines[0]) + 1;

    targetLines.forEach((line) => {
      const flags = getLineFormattingFlags(line);
      updateLineFormatting(
        line,
        flags.hasCheckbox,
        false,
        false,
        nextNumberedState,
        nextNumberedState ? nextNumber : undefined
      );
      if (nextNumberedState) {
        nextNumber += 1;
      }
    });
  };

  /**
   * Toggles Checkbox active/inactive state on the current line(s).
   * Works even when a Bullet or Numbered List is on the same line (keeps the list prefix).
   */
  const handleChecklistClick = () => {
    if (isReadOnly) return;
    const targetLines = getTargetLinesForToolbarAction();
    if (targetLines.length === 0) return;

    const firstFlags = getLineFormattingFlags(targetLines[0]);
    const nextCheckboxState = !(isCurrentLineChecklist || firstFlags.hasCheckbox);

    targetLines.forEach((line) => {
      const flags = getLineFormattingFlags(line);
      updateLineFormatting(
        line,
        nextCheckboxState,
        flags.hasBullet,
        false,
        flags.hasNumbered,
        flags.hasNumbered ? flags.lineNumber : undefined
      );
    });
  };

  /**
   * Insert Image Handler (Lossless quality, dedicated block line, default smaller size)
   */
  const handleInsertImageClick = () => {
    if (isReadOnly) return;
    fileInputRef.current?.click();
  };

  const handleImageFileSelected = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file || !file.type.startsWith('image/')) return;

    const reader = new FileReader();
    reader.onload = () => {
      const losslessDataUrl = typeof reader.result === 'string' ? reader.result : '';
      if (!losslessDataUrl) return;
      insertLosslessImageBlock(losslessDataUrl);
    };
    reader.readAsDataURL(file);
  };

  const insertLosslessImageBlock = (dataUrl: string) => {
    const root = editorRef.current;
    if (!root || isReadOnly) return;
    root.focus();
    normalizeEditorLines();

    const imageId = `img-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`;
    const imageBlock = document.createElement('div');
    imageBlock.className = 'aurora-image-block my-2 select-none relative block w-full';
    imageBlock.setAttribute('contenteditable', 'false');
    imageBlock.setAttribute('data-image-id', imageId);
    imageBlock.setAttribute('data-expanded', 'false');

    const imgEl = document.createElement('img');
    imgEl.src = dataUrl;
    imgEl.alt = 'Inserted note image';
    imgEl.className = getNoteImageClassName(false, false);
    imageBlock.appendChild(imgEl);

    const selection = window.getSelection();
    const currentLine =
      selection && selection.rangeCount > 0 && root.contains(selection.getRangeAt(0).startContainer)
        ? resolveTopLevelLine(selection.getRangeAt(0).startContainer)
        : (root.lastElementChild as HTMLElement | null);

    // Ensure there is an editable line above if the editor was completely empty
    if (!currentLine) {
      const lineAbove = createFormattedLine({
        hasCheckbox: false,
        hasBullet: false,
      });
      root.appendChild(lineAbove);
      root.appendChild(imageBlock);
    } else if (currentLine.nextSibling) {
      root.insertBefore(imageBlock, currentLine.nextSibling);
    } else {
      root.appendChild(imageBlock);
    }

    // Ensure there is always an editable line under the image so the user can write above and under it
    const nextEl = imageBlock.nextElementSibling as HTMLElement | null;
    let lineBelow: HTMLElement;
    if (!nextEl || nextEl.classList.contains('aurora-image-block')) {
      lineBelow = createFormattedLine({
        hasCheckbox: isCurrentLineChecklist,
        hasBullet: isBulletModeActive,
        hasNumbered: isNumberedModeActive && !isBulletModeActive,
      });
      if (imageBlock.nextSibling) {
        root.insertBefore(lineBelow, imageBlock.nextSibling);
      } else {
        root.appendChild(lineBelow);
      }
    } else {
      lineBelow = nextEl;
    }

    const targetEditable =
      (lineBelow.querySelector('.aurora-checklist-text') as HTMLElement | null) || lineBelow;
    placeCaretInEditableTarget(targetEditable, true);

    markNoteDirty();
    syncBodyTextSnapshot(root);
    commitHistorySnapshot(title, root.innerHTML, true);
    requestAnimationFrame(ensureCaretVisible);
  };

  /**
   * Toggles the clicked image between original smaller size and expanded larger size.
   * The image never moves above its first reserved line and only extends downward, pushing text under it.
   * Clicking again returns it to its original smaller size and pulls text under it back up.
   */
  const handleToggleImageResize = () => {
    if (!activeImagePopover || !editorRef.current) return;
    const block = editorRef.current.querySelector(
      `.aurora-image-block[data-image-id="${activeImagePopover.imageId}"]`
    ) as HTMLElement | null;
    if (!block) {
      setActiveImagePopover(null);
      return;
    }

    const nextExpanded = !activeImagePopover.isExpanded;
    block.setAttribute('data-expanded', nextExpanded ? 'true' : 'false');
    const img = block.querySelector('img') as HTMLImageElement | null;
    if (img) {
      img.className = getNoteImageClassName(nextExpanded, true);
    }

    markNoteDirty();
    commitHistorySnapshot(title, editorRef.current.innerHTML, true);

    // Recompute popover position next to the resized image
    requestAnimationFrame(() => {
      if (!img || !scrollContainerRef.current) return;
      const imgRect = img.getBoundingClientRect();
      setActiveImagePopover({
        imageId: activeImagePopover.imageId,
        isExpanded: nextExpanded,
        top: Math.max(56, imgRect.top + 8),
        left: Math.min(window.innerWidth - 156, imgRect.right + 8),
      });
      syncBodyTextSnapshot();
    });
  };

  /**
   * Deletes the selected image and fills the text underneath back into the empty space where it was moved from.
   */
  const handleDeleteImageBlock = () => {
    if (!activeImagePopover || !editorRef.current) return;
    const root = editorRef.current;
    const block = root.querySelector(
      `.aurora-image-block[data-image-id="${activeImagePopover.imageId}"]`
    ) as HTMLElement | null;
    if (!block) {
      setActiveImagePopover(null);
      return;
    }

    const prevLine = block.previousElementSibling as HTMLElement | null;
    const nextLine = block.nextElementSibling as HTMLElement | null;
    block.remove();

    // If the line above was empty and there is text below, remove the empty placeholder line above
    // so the text below fills right back into the original spot.
    if (
      prevLine &&
      !prevLine.classList.contains('aurora-image-block') &&
      !(prevLine.textContent || '').replace(/\u200B/g, '').trim() &&
      nextLine &&
      !nextLine.classList.contains('aurora-image-block')
    ) {
      prevLine.remove();
    }

    markNoteDirty();
    setActiveImagePopover(null);
    syncBodyTextSnapshot(root);
    commitHistorySnapshot(title, root.innerHTML, true);
  };

  const tryRemovePrefixOnBackspace = (line: HTMLElement | null, range: Range): boolean => {
    if (!line || line.classList.contains('aurora-image-block') || !range.collapsed) {
      return false;
    }
    const flags = getLineFormattingFlags(line);
    if (!flags.hasCheckbox && !flags.hasBullet && !flags.hasNumbered) {
      return false;
    }
    const textDiv = line.querySelector('.aurora-checklist-text') as HTMLElement | null;
    let isAtPrefixBoundary = false;
    if (textDiv && textDiv.contains(range.startContainer)) {
      const preRange = range.cloneRange();
      preRange.selectNodeContents(textDiv);
      preRange.setEnd(range.startContainer, range.startOffset);
      const textBeforeCursor = (preRange.toString() || '').replace(/\u200B/g, '');
      isAtPrefixBoundary = textBeforeCursor.length === 0;
    } else if (line.contains(range.startContainer)) {
      isAtPrefixBoundary = true;
    }
    if (!isAtPrefixBoundary) {
      return false;
    }
    // Strip the innermost prefix first (`•` or `1.` before checkbox when both are present)
    if (flags.hasBullet || flags.hasNumbered) {
      updateLineFormatting(line, flags.hasCheckbox, false, true, false);
    } else if (flags.hasCheckbox) {
      updateLineFormatting(line, false, false, true, false);
    }
    return true;
  };

  const handleKeyDown = (e: React.KeyboardEvent<HTMLDivElement>) => {
    if (activeImagePopover) {
      setActiveImagePopover(null);
    }

    const selection = window.getSelection();
    if (!selection || selection.rangeCount === 0) return;

    const range = selection.getRangeAt(0);
    const currentLine = resolveTopLevelLine(range.startContainer, range.startOffset);

    // Prevent typing directly on an image block
    if (currentLine && currentLine.classList.contains('aurora-image-block')) {
      e.preventDefault();
      return;
    }

    // Ensure printable characters always inherit the active Bold, Italic, and H2/H1 toolbar states
    if (e.key.length === 1 && !e.ctrlKey && !e.metaKey && !e.altKey && range.collapsed) {
      const startEl =
        range.startContainer.nodeType === Node.ELEMENT_NODE
          ? (range.startContainer as HTMLElement)
          : range.startContainer.parentElement;
      const currentStyleSpan = startEl?.closest('span[data-aurora-style="true"]') as HTMLElement | null;
      const currentHighlight = normalizeHighlightColor(
        currentStyleSpan?.getAttribute('data-highlight')
      );
      const currentDeco = getSpanTextDecorationFlags(currentStyleSpan);
      const hasActiveInlineStyle =
        isBoldActive ||
        isItalicActive ||
        isUnderlineActive ||
        isStrikethroughActive ||
        textSizeMode !== 'small' ||
        activeHighlightColor !== null;

      if (hasActiveInlineStyle) {
        const expectedSize = sizePxMap[textSizeMode];
        const expectedWeight = isBoldActive ? '700' : '400';
        const expectedStyle = isItalicActive ? 'italic' : 'normal';
        const matchesCurrent =
          currentStyleSpan &&
          currentStyleSpan.style.fontSize === expectedSize &&
          (currentStyleSpan.style.fontWeight === expectedWeight ||
            (isBoldActive && currentStyleSpan.style.fontWeight === 'bold') ||
            (!isBoldActive && currentStyleSpan.style.fontWeight === 'normal')) &&
          currentStyleSpan.style.fontStyle === expectedStyle &&
          currentDeco.underline === isUnderlineActive &&
          currentDeco.strikethrough === isStrikethroughActive &&
          currentHighlight === activeHighlightColor;

        if (!matchesCurrent) {
          applyInlineStyleAtCursorOrSelection(
            isBoldActive,
            isItalicActive,
            textSizeMode,
            activeHighlightColor,
            isUnderlineActive,
            isStrikethroughActive
          );
        }
      } else if (currentStyleSpan) {
        const isDefaultSpan =
          currentStyleSpan.style.fontSize === sizePxMap.small &&
          (currentStyleSpan.style.fontWeight === '400' || currentStyleSpan.style.fontWeight === 'normal') &&
          currentStyleSpan.style.fontStyle === 'normal' &&
          !currentDeco.underline &&
          !currentDeco.strikethrough &&
          currentHighlight === null;
        if (!isDefaultSpan) {
          applyInlineStyleAtCursorOrSelection(false, false, 'small', null, false, false);
        }
      }
    }

    if (e.key === 'Backspace' && range.collapsed && currentLine) {
      if (tryRemovePrefixOnBackspace(currentLine, range)) {
        e.preventDefault();
        return;
      }
    }

    // Pressing Enter / Send:
    // Deterministically insert EXACTLY ONE new row (never two) across plain text, bare/BR text,
    // styled spans, checklists, and bullet lists while preserving the exact caret split point.
    if (e.key === 'Enter' && !e.shiftKey && !e.nativeEvent.isComposing) {
      const root = editorRef.current;
      if (!root) return;
      e.preventDefault();

      // Remove any highlighted text before splitting the line
      if (!range.collapsed) {
        range.deleteContents();
        range.collapse(true);
      }

      // Preserve exact caret position across normalizeEditorLines() via a temporary inline marker
      const caretMarker = document.createElement('span');
      caretMarker.setAttribute('data-aurora-caret-marker', '1');
      if (root.contains(range.startContainer)) {
        range.insertNode(caretMarker);
      }

      normalizeEditorLines();

      let liveRange = document.createRange();
      if (caretMarker.parentNode) {
        const markerParent = caretMarker.parentNode;
        const markerIndex = Array.prototype.indexOf.call(markerParent.childNodes, caretMarker);
        markerParent.removeChild(caretMarker);
        liveRange.setStart(markerParent, markerIndex);
        liveRange.collapse(true);
      } else {
        const liveSel = window.getSelection();
        liveRange =
          liveSel && liveSel.rangeCount > 0 ? liveSel.getRangeAt(0).cloneRange() : range.cloneRange();
      }

      let activeLine =
        resolveTopLevelLine(liveRange.startContainer, liveRange.startOffset) ||
        lastActiveLineRef.current ||
        (root.lastElementChild as HTMLElement | null);

      if (!activeLine || activeLine.parentNode !== root) {
        const firstLine = createFormattedLine({
          hasCheckbox: false,
          hasBullet: false,
          textAlign: textAlignModeRef.current,
        });
        root.appendChild(firstLine);
        activeLine = firstLine;
        liveRange.selectNodeContents(firstLine);
        liveRange.collapse(false);
      }

      const lineFlags = getLineFormattingFlags(activeLine);
      const continueCheckbox = isCurrentLineChecklist || lineFlags.hasCheckbox;
      const continueBullet = isBulletModeActive || lineFlags.hasBullet;
      const continueNumbered =
        !continueBullet && (isNumberedModeActive || lineFlags.hasNumbered);
      const nextLineNumber = continueNumbered
        ? (lineFlags.lineNumber || computePreviousLineNumber(activeLine) || 0) + 1
        : 1;
      const activeAlign = getLineAlignment(activeLine);

      // Extract any trailing text after the cursor to move onto the new line
      let trailingFragment: DocumentFragment | undefined;
      const textContainer =
        (activeLine.querySelector('.aurora-checklist-text') as HTMLElement | null) || activeLine;
      if (textContainer && textContainer.contains(liveRange.startContainer)) {
        const afterRange = liveRange.cloneRange();
        afterRange.selectNodeContents(textContainer);
        afterRange.setStart(liveRange.endContainer, liveRange.endOffset);
        if ((afterRange.toString() || '').replace(/\u200B/g, '').length > 0) {
          trailingFragment = afterRange.extractContents();
        }
        const remainingVisible = (textContainer.textContent || '').replace(/\u200B/g, '');
        if (remainingVisible.length === 0) {
          if (lineFlags.hasCheckbox || lineFlags.hasBullet || lineFlags.hasNumbered) {
            textContainer.textContent = '\u200B';
          } else if (!textContainer.querySelector('br')) {
            textContainer.innerHTML = '<br>';
          }
        }
      }

      const newLine = createFormattedLine({
        initialContent: trailingFragment,
        hasCheckbox: continueCheckbox,
        checked: false,
        hasBullet: continueBullet,
        hasNumbered: continueNumbered,
        lineNumber: nextLineNumber,
        textAlign: activeAlign,
      });

      if (activeLine.nextSibling) {
        root.insertBefore(newLine, activeLine.nextSibling);
      } else {
        root.appendChild(newLine);
      }
      if (continueNumbered) {
        renumberFollowingNumberedLines(newLine);
      }
      root.style.textAlign = '';

      lastActiveLineRef.current = newLine;
      const targetEditable =
        (newLine.querySelector('.aurora-checklist-text') as HTMLElement | null) || newLine;
      root.focus();
      placeCaretInEditableTarget(targetEditable, true);

      setIsCurrentLineChecklist(continueCheckbox);
      setIsBulletModeActive(continueBullet);
      setIsNumberedModeActive(continueNumbered);
      markNoteDirty();
      syncBodyTextSnapshot(root);
      commitHistorySnapshot(title, root.innerHTML, true, 'body', {
        plainText: extractEditorPlainText(root),
      });
      requestAnimationFrame(ensureCaretVisible);
      return;
    }

    requestAnimationFrame(() => {
      syncCursorLineStateAndEnforceMinusOneRule(false);
      ensureCaretVisible();
    });
  };

  const handleEditorPaste = (e: React.ClipboardEvent<HTMLDivElement>) => {
    if (isReadOnly) {
      e.preventDefault();
      return;
    }
    markNoteDirty();
    isBodyPasteRef.current = true;
    const plainText = e.clipboardData?.getData('text/plain') || '';
    if (plainText && /((?:https?:\/\/|www\.)[^\s<>"']+)/i.test(plainText)) {
      e.preventDefault();
      const linkedHtml = convertPlainTextToLinkedHtml(plainText);
      const selection = window.getSelection();
      if (selection && selection.rangeCount > 0) {
        const range = selection.getRangeAt(0);
        range.deleteContents();
        const fragment = range.createContextualFragment(`${linkedHtml}\u00A0`);
        const lastInserted = fragment.lastChild;
        range.insertNode(fragment);
        if (lastInserted) {
          const nextRange = document.createRange();
          nextRange.setStartAfter(lastInserted);
          nextRange.collapse(true);
          selection.removeAllRanges();
          selection.addRange(nextRange);
        }
      } else if (editorRef.current) {
        const range = document.createRange();
        const fragment = range.createContextualFragment(`${linkedHtml}\u00A0`);
        editorRef.current.appendChild(fragment);
      }
      isBodyPasteRef.current = false;
      if (editorRef.current) {
        syncBodyTextSnapshot(editorRef.current);
        commitHistorySnapshot(title, editorRef.current.innerHTML, true, 'body', {
          isPaste: true,
          plainText: extractEditorPlainText(editorRef.current),
        });
      }
      requestAnimationFrame(ensureCaretVisible);
    } else {
      setTimeout(() => {
        isBodyPasteRef.current = false;
        if (editorRef.current) {
          const beforeLinkify = editorRef.current.innerHTML;
          linkifyDomContainer(editorRef.current);
          const afterLinkify = editorRef.current.innerHTML;
          const nextPlain = extractEditorPlainText(editorRef.current);
          syncBodyTextSnapshot(editorRef.current);
          if (beforeLinkify !== afterLinkify && historyRef.current.present.contentHtml === beforeLinkify) {
            historyRef.current = replacePresentEditorHistory(historyRef.current, {
              ...historyRef.current.present,
              contentHtml: afterLinkify,
              plainText: nextPlain,
              caret: captureCaretBookmark('body'),
            });
          } else {
            commitHistorySnapshot(title, afterLinkify, true, 'body', {
              isPaste: true,
              plainText: nextPlain,
            });
          }
        }
      }, 0);
    }
  };

  const handleEditorClick = (e: React.MouseEvent<HTMLDivElement>) => {
    const target = e.target as HTMLElement | null;
    if (target) {
      // Check if user clicked on an inserted image inside the editor
      const imageBlock = target.closest('.aurora-image-block') as HTMLElement | null;
      if (imageBlock && !isReadOnly) {
        e.preventDefault();
        e.stopPropagation();
        const imageId = imageBlock.getAttribute('data-image-id') || '';
        const isExpanded = imageBlock.getAttribute('data-expanded') === 'true';
        const imgEl = (imageBlock.querySelector('img') || imageBlock) as HTMLElement;
        const rect = imgEl.getBoundingClientRect();
        setActiveImagePopover((prev) =>
          prev && prev.imageId === imageId
            ? null
            : {
                imageId,
                isExpanded,
                top: Math.max(56, rect.top + 8),
                left: Math.min(window.innerWidth - 156, rect.right + 8),
              }
        );
        return;
      }

      setActiveImagePopover(null);

      const checkboxEl =
        target instanceof HTMLInputElement && target.type === 'checkbox'
          ? target
          : (target.closest('input[type="checkbox"]') as HTMLInputElement | null);
      if (checkboxEl) {
        if (!isReadOnly) {
          const wasChecked = checkboxEl.getAttribute('data-checked') === 'true';
          const nextChecked = !wasChecked;
          setCheckboxVisualAndDomState(
            checkboxEl,
            nextChecked,
            undefined,
            nextChecked ? 'check' : 'uncheck'
          );
          markNoteDirty();
          syncBodyTextSnapshot();
          if (editorRef.current) {
            commitHistorySnapshot(title, editorRef.current.innerHTML, true);
          }
        }
        return;
      }
      const anchor = target.closest('a') as HTMLAnchorElement | null;
      if (anchor) {
        const href = anchor.getAttribute('href') || anchor.textContent || '';
        if (href) {
          let hitLinkText = false;
          try {
            const range = document.createRange();
            range.selectNodeContents(anchor);
            const rects = Array.from(range.getClientRects()).map((r) => ({
              left: r.left,
              top: r.top,
              right: r.right,
              bottom: r.bottom,
            }));
            hitLinkText = isPointStrictlyInsideRects(e.clientX, e.clientY, rects);
          } catch {
            hitLinkText = false;
          }
          if (hitLinkText) {
            e.preventDefault();
            e.stopPropagation();
            openUrlInDefaultBrowser(href);
            return;
          }
        }
      }
    }
    if (!isReadOnly) {
      requestAnimationFrame(() => {
        syncCursorLineStateAndEnforceMinusOneRule(true);
        ensureCaretVisible();
      });
    }
  };

  // Interactive Predictive Back Edge-Swipe Handlers
  const handleEdgePointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if (showShareModal) return;
    const edgeThreshold = 28;
    const vw = typeof window !== 'undefined' ? window.innerWidth : 400;
    if (e.clientX <= edgeThreshold) {
      edgeSwipeStartRef.current = { x: e.clientX, y: e.clientY, edge: 'left' };
      setPredictiveSwipeEdge('left');
    } else if (e.clientX >= vw - edgeThreshold) {
      edgeSwipeStartRef.current = { x: e.clientX, y: e.clientY, edge: 'right' };
      setPredictiveSwipeEdge('right');
    } else {
      edgeSwipeStartRef.current = null;
    }
  };

  const handleEdgePointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    const start = edgeSwipeStartRef.current;
    if (!start) return;
    const dx =
      start.edge === 'left' ? e.clientX - start.x : start.x - e.clientX;
    const dy = Math.abs(e.clientY - start.y);
    if (dx < 0 || (dy > dx * 1.4 && predictiveBackProgress === 0)) {
      edgeSwipeStartRef.current = null;
      setPredictiveBackProgress(0);
      return;
    }
    const maxSwipe = 220;
    const progress = Math.max(0, Math.min(1, dx / maxSwipe));
    setPredictiveBackProgress(progress);
  };

  const handleEdgePointerUp = () => {
    if (!edgeSwipeStartRef.current) return;
    edgeSwipeStartRef.current = null;
    if (predictiveBackProgress >= 0.35) {
      setPredictiveBackProgress(0);
      handleAutoSaveAndClose();
    } else {
      setPredictiveBackProgress(0);
    }
  };

  const originX =
    revealOrigin?.x ??
    (typeof window !== 'undefined' ? window.innerWidth - 44 : 320);
  const originY =
    revealOrigin?.y ??
    (typeof window !== 'undefined' ? window.innerHeight - 120 : 640);
  const originRadius = revealOrigin?.radius ?? 28;
  const maxRevealRadius =
    typeof window !== 'undefined'
      ? Math.ceil(
          Math.hypot(
            Math.max(originX, window.innerWidth - originX),
            Math.max(originY, window.innerHeight - originY)
          ) + 48
        )
      : 1600;

  const backScale = 1 - predictiveBackProgress * 0.12;
  const backTranslateX =
    predictiveBackProgress > 0
      ? (predictiveSwipeEdge === 'left' ? 1 : -1) * predictiveBackProgress * 36
      : 0;
  const backBorderRadius = predictiveBackProgress > 0 ? predictiveBackProgress * 28 : 0;
  const closeDeltaX =
    originX - (typeof window !== 'undefined' ? window.innerWidth / 2 : 200);
  const closeDeltaY =
    originY - (typeof window !== 'undefined' ? window.innerHeight / 2 : 400);

  // Play circular opening reveal from the Create Note circle button using fill: 'none',
  // so once opened there is ZERO residual clip-path during predictive back or closing.
  useEffect(() => {
    const el = editorOverlayRef.current;
    const fallbackTimer = window.setTimeout(() => setIsOpeningReveal(false), 260);
    if (!el || typeof el.animate !== 'function') {
      setIsOpeningReveal(false);
      return () => window.clearTimeout(fallbackTimer);
    }
    const anim = el.animate(
      [
        { clipPath: `circle(${originRadius}px at ${originX}px ${originY}px)` },
        { clipPath: `circle(${maxRevealRadius}px at ${originX}px ${originY}px)` },
      ],
      {
        duration: 240,
        easing: 'cubic-bezier(0.22, 1, 0.36, 1)',
        fill: 'none',
      }
    );
    anim.onfinish = () => setIsOpeningReveal(false);
    return () => {
      window.clearTimeout(fallbackTimer);
      anim.cancel();
    };
  }, []);

  return (
    <motion.div
      ref={editorOverlayRef}
      data-testid="note-editor-overlay"
      data-hidden-space={isHiddenNote ? 'true' : undefined}
      data-predictive-back-progress={predictiveBackProgress.toFixed(2)}
      onContextMenu={(e) => {
        if (isHiddenNote) e.preventDefault();
      }}
      initial={{
        x: 0,
        y: 0,
        scale: 1,
        borderRadius: 0,
        opacity: 1,
      }}
      animate={{
        x: backTranslateX,
        y: 0,
        scale: backScale,
        borderRadius: backBorderRadius,
        opacity: 1,
      }}
      exit={{
        x: closeDeltaX,
        y: closeDeltaY,
        scale: 0.18,
        borderRadius: 28,
        opacity: 0,
      }}
      transition={
        predictiveBackProgress > 0
          ? { duration: 0 }
          : {
              duration: 0.22,
              ease: [0.22, 1, 0.36, 1],
            }
      }
      onPointerDown={handleEdgePointerDown}
      onPointerMove={handleEdgePointerMove}
      onPointerUp={handleEdgePointerUp}
      onPointerCancel={handleEdgePointerUp}
      data-card-color={!isThemeActive && cardColor !== 'default' ? cardColor : undefined}
      data-note-theme={isThemeActive ? noteTheme : undefined}
      style={themedEditorStyle}
      className="fixed inset-0 z-50 flex flex-col w-full h-full bg-white dark:bg-[#1B1524] note-editor-tinted overflow-hidden shadow-2xl transition-colors duration-200"
    >
      {isThemeActive && (
        <NoteThemeBackdrop theme={noteTheme} isDark={isDarkThemeActive} />
      )}
      {isHiddenNote && isEditorCaptureShield && (
        <div
          data-testid="hidden-editor-privacy-shield"
          className="fixed inset-0 z-[95] backdrop-blur-2xl bg-[#120E17]/90 flex flex-col items-center justify-center p-6 text-center text-white"
        >
          <Shield className="w-8 h-8 text-[#C296FD] mb-4" />
          <button
            type="button"
            onClick={() => setIsEditorCaptureShield(false)}
            className="px-4 py-2 rounded-xl bg-[#9D5AF5] text-white text-xs font-bold cursor-pointer"
          >
            Resume
          </button>
        </div>
      )}
      {/* Smooth Accent Circle Morph Overlay (opening reveal only; never flashes on close) */}
      <motion.div
        initial={{ opacity: 0.88 }}
        animate={{ opacity: 0 }}
        exit={{ opacity: 0 }}
        transition={{ duration: 0.24, ease: 'easeOut' }}
        style={{
          background: 'linear-gradient(to top right, var(--primary-purple), var(--secondary-purple))',
        }}
        className="pointer-events-none absolute inset-0 z-50"
      />
      {/* 
        CLEAN FULL-SCREEN HEADER (PERFECT ALIGNMENT WITH SAFE AREA)
      */}
      {!isFullscreenFocus && (!isHandwritingMode || isReadOnly) && (
      <div
        data-card-color={!isHandwritingMode && !isThemeActive && cardColor !== 'default' ? cardColor : undefined}
        style={
          !isHandwritingMode && activeThemePalette
            ? {
                borderBottom: `1px solid ${
                  isDarkThemeActive
                    ? activeThemePalette.borderDark
                    : activeThemePalette.borderLight
                }`,
              }
            : undefined
        }
        className={
          isHandwritingMode
            ? 'pointer-events-none absolute top-0 inset-x-0 z-30 px-3 py-2 flex items-center justify-between gap-2 bg-transparent min-h-[48px]'
            : activeThemePalette
            ? 'px-3 py-2 flex items-center justify-between gap-2 shrink-0 bg-transparent min-h-[48px] transition-colors duration-200 relative z-30'
            : 'px-3 py-2 flex items-center justify-between gap-2 shrink-0 bg-white dark:bg-[#1B1524] note-editor-chrome-tinted min-h-[48px] transition-colors duration-200 relative z-30'
        }
      >
        <div className="pointer-events-none flex items-center gap-1.5 min-w-0 shrink-0">
          {/* Back Button */}
          <button
            type="button"
            onClick={handleAutoSaveAndClose}
            aria-label={isTrashedReadOnly ? 'Return to Trash' : isReadOnly ? 'Return to Archive' : 'Save and return'}
            className="pointer-events-auto w-8 h-8 rounded-lg aurora-glass-neutral text-[#1E1A24] dark:text-[#F7EEFC] hover:text-[var(--accent-text)] flex items-center justify-center transition-all cursor-pointer active:scale-95 shrink-0"
            title={isReadOnly ? 'Close' : 'Auto-Save & Close'}
          >
            <ArrowLeft className="w-4 h-4" />
          </button>

          {/* Handwriting title pill when editing handwritten notes (Read-only context appears once below the note stats) */}
          {!isReadOnly && isHandwritingMode ? (
            <button
              type="button"
              onClick={() => {
                setDetailsTitleInput(title);
                setDetailsTagsDraft(tags);
                setDetailsNewTagInput('');
                setShowHandwritingDetailsModal(true);
              }}
              aria-label="Edit note title and tags"
              className="pointer-events-auto flex items-center gap-1 px-2.5 py-1 rounded-lg bg-[var(--badge-bg)]/95 backdrop-blur-sm text-[11px] font-semibold text-[var(--accent-text)] border border-[var(--card-border)] hover:border-[var(--primary-purple)]/60 shadow-xs shrink-0 cursor-pointer active:scale-95 transition-all"
              title="Tap to edit title and tags"
            >
              <Pencil className="w-3 h-3" />
              <span className="truncate max-w-[130px] sm:max-w-[200px]">
                {title.trim() || 'Handwritten Note'}
              </span>
            </button>
          ) : null}
        </div>

        {/* Right side: inline Search <-> Restore + Delete swap when archived/trashed, or calm Undo + Redo + More + Save when active */}
        <div
          className={`pointer-events-auto flex items-center gap-1.5 ${
            isReadOnly ? 'flex-1 min-w-0 justify-end relative overflow-hidden h-8' : 'shrink-0'
          }`}
        >
          {isReadOnly ? (
            <>
              {/* Action buttons slide out smoothly to the right when inline search opens */}
              <div
                aria-hidden={showFindBar && !isHandwritingMode}
                className={`absolute right-0 top-0 bottom-0 flex items-center gap-1.5 transition-all duration-[240ms] ease-[cubic-bezier(0.22,1,0.36,1)] ${
                  showFindBar && !isHandwritingMode
                    ? 'translate-x-full opacity-0 pointer-events-none'
                    : 'translate-x-0 opacity-100 pointer-events-auto'
                }`}
              >
                {!isHandwritingMode && (
                  <button
                    type="button"
                    data-testid="editor-find-btn"
                    tabIndex={showFindBar ? -1 : 0}
                    onClick={() => openFindBar()}
                    aria-label="Find in note"
                    aria-pressed={showFindBar}
                    title="Find in note (Ctrl+F)"
                    className="w-8 h-8 rounded-lg flex items-center justify-center transition-all active:scale-95 cursor-pointer shrink-0 aurora-glass-neutral text-[#484455] dark:text-[#B8B0C4] hover:text-[var(--accent-text)]"
                  >
                    <Search className="w-3.5 h-3.5" />
                  </button>
                )}
                {isTrashedReadOnly ? (
                  <>
                    {onRestoreFromTrash && (
                      <button
                        type="button"
                        data-testid="trash-viewer-restore-btn"
                        tabIndex={showFindBar ? -1 : 0}
                        onClick={() => {
                          hasSavedRef.current = true;
                          onRestoreFromTrash(note.id);
                          onClose();
                        }}
                        className="h-8 px-2.5 rounded-lg bg-[#5925DC]/10 dark:bg-[#9D5AF5]/16 hover:bg-[#5925DC]/16 dark:hover:bg-[#9D5AF5]/24 text-[#5925DC] dark:text-[#D4B8FF] border border-[#5925DC]/20 dark:border-[#9D5AF5]/25 text-[11.5px] font-semibold flex items-center gap-1.5 transition-colors active:scale-95 cursor-pointer whitespace-nowrap shrink-0"
                      >
                        <RotateCcw className="w-3.5 h-3.5" />
                        <span>Restore</span>
                      </button>
                    )}
                    {onPermanentDelete && (
                      <button
                        type="button"
                        data-testid="trash-viewer-delete-btn"
                        tabIndex={showFindBar ? -1 : 0}
                        onClick={() => setConfirmPermanentDelete(true)}
                        className="h-8 px-2.5 rounded-lg bg-rose-500/[0.08] dark:bg-rose-500/[0.12] hover:bg-rose-500/[0.14] dark:hover:bg-rose-500/[0.20] text-rose-600 dark:text-rose-400 border border-rose-500/20 dark:border-rose-500/25 text-[11.5px] font-semibold flex items-center gap-1.5 transition-colors active:scale-95 cursor-pointer whitespace-nowrap shrink-0"
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                        <span>Delete</span>
                      </button>
                    )}
                  </>
                ) : (
                  <>
                    {onUnarchive && (
                      <button
                        type="button"
                        data-testid="archive-viewer-restore-btn"
                        tabIndex={showFindBar ? -1 : 0}
                        onClick={() => {
                          hasSavedRef.current = true;
                          onUnarchive(note.id);
                          onClose();
                        }}
                        className="h-8 px-2.5 rounded-lg bg-[#5925DC]/10 dark:bg-[#9D5AF5]/16 hover:bg-[#5925DC]/16 dark:hover:bg-[#9D5AF5]/24 text-[#5925DC] dark:text-[#D4B8FF] border border-[#5925DC]/20 dark:border-[#9D5AF5]/25 text-[11.5px] font-semibold flex items-center gap-1.5 transition-colors active:scale-95 cursor-pointer whitespace-nowrap shrink-0"
                      >
                        <ArchiveRestore className="w-3.5 h-3.5" />
                        <span>Restore</span>
                      </button>
                    )}
                    {onDelete && (
                      <button
                        type="button"
                        data-testid="archive-viewer-delete-btn"
                        tabIndex={showFindBar ? -1 : 0}
                        onClick={() => {
                          hasSavedRef.current = true;
                          onDelete(note.id);
                          onClose();
                        }}
                        className="h-8 px-2.5 rounded-lg bg-rose-500/[0.08] dark:bg-rose-500/[0.12] hover:bg-rose-500/[0.14] dark:hover:bg-rose-500/[0.20] text-rose-600 dark:text-rose-400 border border-rose-500/20 dark:border-rose-500/25 text-[11.5px] font-semibold flex items-center gap-1.5 transition-colors active:scale-95 cursor-pointer whitespace-nowrap shrink-0"
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                        <span>Delete</span>
                      </button>
                    )}
                  </>
                )}
              </div>

              {/* Inline search bar expands smoothly right in the same top bar area */}
              {!isHandwritingMode && (
                <div
                  data-testid={showFindBar ? 'editor-find-bar' : undefined}
                  aria-hidden={!showFindBar}
                  className={`w-full h-8 px-2.5 rounded-lg aurora-glass-neutral aurora-glass-borderless flex items-center gap-1.5 origin-right transition-all duration-[260ms] ease-[cubic-bezier(0.22,1,0.36,1)] ${
                    showFindBar
                      ? 'opacity-100 translate-x-0 scale-x-100 pointer-events-auto'
                      : 'opacity-0 translate-x-4 scale-x-90 pointer-events-none'
                  }`}
                >
                  <Search className="w-3.5 h-3.5 text-[var(--accent-text)] shrink-0" />
                  <input
                    ref={findInputRef}
                    type="text"
                    tabIndex={showFindBar ? 0 : -1}
                    data-testid="editor-find-input"
                    value={findQuery}
                    onChange={(e) => {
                      setFindQuery(e.target.value);
                      setActiveFindIdx(0);
                      shouldScrollFindRef.current = true;
                    }}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter') {
                        e.preventDefault();
                        stepFindMatch(e.shiftKey ? -1 : 1);
                      } else if (e.key === 'Escape') {
                        e.preventDefault();
                        closeFindBar();
                      }
                    }}
                    placeholder="Find in note..."
                    aria-label="Find in note"
                    className="flex-1 min-w-0 bg-transparent text-xs text-[#1E1A24] dark:text-[#F7EEFC] placeholder:text-[#797487] dark:placeholder:text-[#A39BAC] focus:outline-none"
                  />
                  {findQuery.trim().length > 0 && (
                    <span
                      data-testid="editor-find-count"
                      className={`text-[10.5px] font-semibold tabular-nums px-1 shrink-0 ${
                        findMatchCount === 0
                          ? 'text-rose-500 dark:text-rose-400'
                          : 'text-[var(--accent-text)]'
                      }`}
                    >
                      {formatMatchCounter(activeFindIdx, findMatchCount)}
                    </span>
                  )}
                  <button
                    type="button"
                    tabIndex={showFindBar ? 0 : -1}
                    data-testid="editor-find-prev-btn"
                    disabled={findMatchCount === 0}
                    onMouseDown={(e) => e.preventDefault()}
                    onClick={() => stepFindMatch(-1)}
                    aria-label="Previous match"
                    title="Previous match (Shift+Enter)"
                    className="w-6 h-6 rounded-md flex items-center justify-center text-[var(--accent-text)] hover:bg-[var(--badge-bg)] disabled:opacity-35 disabled:cursor-not-allowed cursor-pointer transition-colors shrink-0"
                  >
                    <ChevronUp className="w-3.5 h-3.5" />
                  </button>
                  <button
                    type="button"
                    tabIndex={showFindBar ? 0 : -1}
                    data-testid="editor-find-next-btn"
                    disabled={findMatchCount === 0}
                    onMouseDown={(e) => e.preventDefault()}
                    onClick={() => stepFindMatch(1)}
                    aria-label="Next match"
                    title="Next match (Enter)"
                    className="w-6 h-6 rounded-md flex items-center justify-center text-[var(--accent-text)] hover:bg-[var(--badge-bg)] disabled:opacity-35 disabled:cursor-not-allowed cursor-pointer transition-colors shrink-0"
                  >
                    <ChevronDown className="w-3.5 h-3.5" />
                  </button>
                  <button
                    type="button"
                    tabIndex={showFindBar ? 0 : -1}
                    data-testid="editor-find-close-btn"
                    onClick={closeFindBar}
                    aria-label="Close find bar"
                    title="Close (Esc)"
                    className="w-6 h-6 rounded-md flex items-center justify-center text-[#797487] dark:text-[#A39BAC] hover:text-[#1E1A24] dark:hover:text-[#F7EEFC] hover:bg-black/5 dark:hover:bg-white/10 cursor-pointer transition-colors shrink-0"
                  >
                    <X className="w-3.5 h-3.5" />
                  </button>
                </div>
              )}
            </>
          ) : (
            <>
              <button
                type="button"
                disabled={isHandwritingMode ? inkUndoStack.length === 0 : !canUndo}
                onMouseDown={(e) => e.preventDefault()}
                onClick={isHandwritingMode ? handleInkUndo : handleUndo}
                aria-label="Undo"
                data-testid="editor-undo-btn"
                className={`w-8 h-8 rounded-lg flex items-center justify-center transition-all shrink-0 ${
                  (isHandwritingMode ? inkUndoStack.length > 0 : canUndo)
                    ? 'aurora-glass-neutral text-[var(--accent-text)] hover:brightness-95 active:scale-95 cursor-pointer'
                    : 'aurora-glass-neutral opacity-45 text-[#797487] dark:text-[#A39BAC] cursor-not-allowed'
                }`}
                title={(isHandwritingMode ? inkUndoStack.length > 0 : canUndo) ? 'Undo (Ctrl+Z)' : 'Nothing to undo'}
              >
                <Undo2 className="w-4 h-4" />
              </button>

              <button
                type="button"
                disabled={isHandwritingMode ? inkRedoStack.length === 0 : !canRedo}
                onMouseDown={(e) => e.preventDefault()}
                onClick={isHandwritingMode ? handleInkRedo : handleRedo}
                aria-label="Redo"
                data-testid="editor-redo-btn"
                className={`w-8 h-8 rounded-lg flex items-center justify-center transition-all shrink-0 ${
                  (isHandwritingMode ? inkRedoStack.length > 0 : canRedo)
                    ? 'aurora-glass-neutral text-[var(--accent-text)] hover:brightness-95 active:scale-95 cursor-pointer'
                    : 'aurora-glass-neutral opacity-45 text-[#797487] dark:text-[#A39BAC] cursor-not-allowed'
                }`}
                title={(isHandwritingMode ? inkRedoStack.length > 0 : canRedo) ? 'Redo (Ctrl+Y)' : 'Nothing to redo'}
              >
                <Redo2 className="w-4 h-4" />
              </button>

              {isHandwritingMode && (
                <button
                  type="button"
                  data-testid="editor-fullscreen-btn"
                  onClick={() => setIsFullscreenFocus(true)}
                  aria-label="Fullscreen canvas"
                  className="w-8 h-8 rounded-lg aurora-glass-neutral text-[var(--accent-text)] hover:brightness-95 flex items-center justify-center transition-all active:scale-95 cursor-pointer shrink-0"
                  title="Fullscreen canvas"
                >
                  <Maximize2 className="w-4 h-4" />
                </button>
              )}

              <div ref={moreMenuRef} className="relative shrink-0">
                <button
                  type="button"
                  data-testid="editor-more-btn"
                  onClick={() => setShowMoreMenu((prev) => !prev)}
                  aria-label="More note options"
                  aria-expanded={showMoreMenu}
                  title="More options"
                  className={`relative w-8 h-8 rounded-lg flex items-center justify-center transition-all active:scale-95 cursor-pointer shrink-0 ${
                    showMoreMenu
                      ? 'aurora-glass-tinted text-[var(--accent-text)]'
                      : 'aurora-glass-neutral text-[#1E1A24] dark:text-[#F7EEFC] hover:text-[var(--accent-text)] hover:brightness-95'
                  }`}
                >
                  <MoreVertical className="w-4 h-4" />
                  {reminderAt !== null && (
                    <span
                      aria-hidden="true"
                      className={`absolute top-1.5 right-1.5 w-1.5 h-1.5 rounded-full ${
                        getReminderStatus(reminderAt) === 'overdue'
                          ? 'bg-rose-500'
                          : 'bg-[var(--accent-text)]'
                      }`}
                    />
                  )}
                </button>

                {showMoreMenu && (
                  <motion.div
                    data-testid="editor-more-menu"
                    role="menu"
                    aria-label="Note options"
                    initial={{ opacity: 0, scale: 0.96, y: -4 }}
                    animate={{ opacity: 1, scale: 1, y: 0 }}
                    transition={{ duration: 0.14, ease: [0.16, 1, 0.3, 1] }}
                    className="absolute right-0 top-full mt-2 z-50 w-[284px] max-w-[calc(100vw-24px)] p-3 rounded-[20px] origin-top-right bg-white/95 dark:bg-[#1C1921]/95 backdrop-blur-xl border border-[#1E1A24]/10 dark:border-white/10 shadow-[0_14px_36px_-10px_rgba(30,26,36,0.22)] dark:shadow-[0_18px_44px_-10px_rgba(0,0,0,0.65)]"
                  >
                    {/* Quick Action Grid */}
                    <div className="grid grid-cols-2 gap-2">
                      <button
                        type="button"
                        role="menuitem"
                        data-testid="editor-more-details-btn"
                        onClick={() => {
                          setShowMoreMenu(false);
                          setDetailsTitleInput(title);
                          setDetailsTagsDraft(tags);
                          setDetailsNewTagInput('');
                          setShowHandwritingDetailsModal(true);
                        }}
                        className="group min-h-[68px] p-3 rounded-[14px] text-left bg-[#1E1A24]/[0.045] hover:bg-[#1E1A24]/[0.08] dark:bg-white/[0.055] dark:hover:bg-white/[0.1] active:scale-[0.98] transition-all duration-150 flex flex-col justify-between cursor-pointer"
                      >
                        <Pencil className="w-4 h-4 text-[var(--accent-text)] shrink-0" />
                        <div className="mt-2.5 min-w-0">
                          <div className="text-[12.5px] font-semibold text-[#1E1A24] dark:text-[#F5EFFB] leading-tight truncate">
                            Title &amp; tags
                          </div>
                          <div className="text-[11px] text-[#6E677D] dark:text-[#A196B4] leading-tight truncate mt-0.5">
                            {tags.length > 0
                              ? `#${tags[0]}${tags.length > 1 ? ` +${tags.length - 1}` : ''}`
                              : 'Name & tags'}
                          </div>
                        </div>
                      </button>

                      {!isHandwritingMode && (
                        <button
                          type="button"
                          role="menuitem"
                          data-testid="editor-find-btn"
                          onClick={() => {
                            setShowMoreMenu(false);
                            if (showFindBar) {
                              closeFindBar();
                            } else {
                              openFindBar();
                            }
                          }}
                          className={`group min-h-[68px] p-3 rounded-[14px] text-left active:scale-[0.98] transition-all duration-150 flex flex-col justify-between cursor-pointer ${
                            showFindBar
                              ? 'bg-[#5925DC]/12 hover:bg-[#5925DC]/16 dark:bg-[#8B5CF6]/20 dark:hover:bg-[#8B5CF6]/26'
                              : 'bg-[#1E1A24]/[0.045] hover:bg-[#1E1A24]/[0.08] dark:bg-white/[0.055] dark:hover:bg-white/[0.1]'
                          }`}
                        >
                          <div className="flex items-center justify-between gap-2">
                            <Search className="w-4 h-4 text-[var(--accent-text)] shrink-0" />
                            <span className="text-[10px] font-medium text-[#797487] dark:text-[#9E93B0] tabular-nums whitespace-nowrap">
                              Ctrl+F
                            </span>
                          </div>
                          <div className="mt-2.5 min-w-0">
                            <div
                              className={`text-[12.5px] font-semibold leading-tight truncate ${
                                showFindBar
                                  ? 'text-[var(--accent-text)]'
                                  : 'text-[#1E1A24] dark:text-[#F5EFFB]'
                              }`}
                            >
                              {showFindBar ? 'Hide find' : 'Find in note'}
                            </div>
                            <div className="text-[11px] text-[#6E677D] dark:text-[#A196B4] leading-tight truncate mt-0.5">
                              {showFindBar ? 'Close search' : 'Search text'}
                            </div>
                          </div>
                        </button>
                      )}

                      <button
                        type="button"
                        role="menuitem"
                        data-testid="editor-reminder-btn"
                        onClick={() => {
                          setShowMoreMenu(false);
                          setShowReminderPicker(true);
                        }}
                        className={`group min-h-[68px] p-3 rounded-[14px] text-left active:scale-[0.98] transition-all duration-150 flex flex-col justify-between cursor-pointer ${
                          reminderAt !== null && getReminderStatus(reminderAt) === 'overdue'
                            ? 'bg-rose-500/10 hover:bg-rose-500/15 dark:bg-rose-500/16 dark:hover:bg-rose-500/22'
                            : 'bg-[#1E1A24]/[0.045] hover:bg-[#1E1A24]/[0.08] dark:bg-white/[0.055] dark:hover:bg-white/[0.1]'
                        }`}
                      >
                        <div className="flex items-center justify-between gap-2">
                          {reminderAt !== null && getReminderStatus(reminderAt) === 'overdue' ? (
                            <BellRing className="w-4 h-4 text-rose-500 dark:text-rose-400 shrink-0" />
                          ) : (
                            <Bell className="w-4 h-4 text-[var(--accent-text)] shrink-0" />
                          )}
                        </div>
                        <div className="mt-2.5 min-w-0">
                          <div className="text-[12.5px] font-semibold text-[#1E1A24] dark:text-[#F5EFFB] leading-tight truncate">
                            Reminder
                          </div>
                          <div
                            className={`text-[11px] leading-tight truncate mt-0.5 ${
                              reminderAt !== null && getReminderStatus(reminderAt) === 'overdue'
                                ? 'text-rose-600 dark:text-rose-400 font-medium'
                                : reminderAt !== null
                                  ? 'text-[var(--accent-text)] font-medium'
                                  : 'text-[#6E677D] dark:text-[#A196B4]'
                            }`}
                          >
                            {reminderAt !== null ? formatReminderShortLabel(reminderAt) : 'Set alert'}
                          </div>
                        </div>
                      </button>

                      {!isHandwritingMode && (
                        <button
                          type="button"
                          role="menuitem"
                          data-testid="editor-share-btn"
                          aria-label="Share or export"
                          onClick={() => {
                            setShowMoreMenu(false);
                            setShowShareModal(true);
                          }}
                          className="group min-h-[68px] p-3 rounded-[14px] text-left bg-[#1E1A24]/[0.045] hover:bg-[#1E1A24]/[0.08] dark:bg-white/[0.055] dark:hover:bg-white/[0.1] active:scale-[0.98] transition-all duration-150 flex flex-col justify-between cursor-pointer"
                        >
                          <Share2 className="w-4 h-4 text-[var(--accent-text)] shrink-0" />
                          <div className="mt-2.5 min-w-0">
                            <div className="text-[12.5px] font-semibold text-[#1E1A24] dark:text-[#F5EFFB] leading-tight truncate">
                              Share
                            </div>
                            <div className="text-[11px] text-[#6E677D] dark:text-[#A196B4] leading-tight truncate mt-0.5">
                              Export or send
                            </div>
                          </div>
                        </button>
                      )}
                    </div>

                    {isHandwritingMode && (
                      <button
                        type="button"
                        role="menuitem"
                        data-testid="editor-share-btn"
                        aria-label="Share or export"
                        onClick={() => {
                          setShowMoreMenu(false);
                          setShowShareModal(true);
                        }}
                        className="mt-2 w-full min-h-[44px] px-3 py-2.5 rounded-[14px] bg-[#1E1A24]/[0.045] hover:bg-[#1E1A24]/[0.08] dark:bg-white/[0.055] dark:hover:bg-white/[0.1] active:scale-[0.99] transition-all duration-150 flex items-center justify-between gap-2 cursor-pointer"
                      >
                        <span className="flex items-center gap-2.5 min-w-0">
                          <Share2 className="w-4 h-4 text-[var(--accent-text)] shrink-0" />
                          <span className="text-[12.5px] font-semibold text-[#1E1A24] dark:text-[#F5EFFB] truncate">
                            Share
                          </span>
                        </span>
                        <span className="text-[11px] text-[#6E677D] dark:text-[#A196B4] whitespace-nowrap shrink-0">
                          Export or send
                        </span>
                      </button>
                    )}

                    <div className="my-3 h-px bg-[#1E1A24]/[0.08] dark:bg-white/[0.08]" />

                    {/* Note Color Strip */}
                    <div className={`px-0.5 transition-opacity ${isThemeActive ? 'opacity-45' : ''}`}>
                      <div className="flex items-center justify-between gap-2 mb-2.5">
                        <span className="text-[11.5px] font-medium text-[#6E677D] dark:text-[#A196B4]">
                          Note color
                        </span>
                        <span className="text-[11px] font-semibold text-[#1E1A24]/80 dark:text-[#F5EFFB]/80">
                          {isThemeActive
                            ? 'Off (theme on)'
                            : NOTE_CARD_COLORS.find((c) => c.id === cardColor)?.label ?? 'Default'}
                        </span>
                      </div>
                      <div className="flex items-center justify-between gap-1.5">
                        {NOTE_CARD_COLORS.map((option) => {
                          const isActive = cardColor === option.id;
                          return (
                            <button
                              key={option.id}
                              type="button"
                              disabled={isThemeActive}
                              data-testid={`editor-card-color-swatch-${option.id}`}
                              aria-label={`${option.label} card color`}
                              aria-pressed={isActive}
                              title={isThemeActive ? 'Clear theme to pick a note color' : option.label}
                              onClick={() => {
                                handleSelectCardColor(option.id);
                                setShowMoreMenu(false);
                              }}
                              className={`w-7 h-7 rounded-full border flex items-center justify-center transition-transform duration-150 ${
                                option.swatchClass
                              } ${
                                isThemeActive
                                  ? 'cursor-not-allowed'
                                  : 'cursor-pointer hover:scale-110 active:scale-95'
                              } ${
                                isActive && !isThemeActive
                                  ? 'ring-2 ring-[var(--primary-purple)] ring-offset-2 ring-offset-white dark:ring-offset-[#1C1921] border-transparent'
                                  : ''
                              }`}
                            >
                              {isActive && !isThemeActive && (
                                <Check className="w-3.5 h-3.5 text-[var(--accent-text)] dark:text-white stroke-[2.75]" />
                              )}
                            </button>
                          );
                        })}
                      </div>
                    </div>
                    {/* Templates & Note Theme Controls */}
                    {!isHandwritingMode && !isReadOnly && (
                      <>
                        <div className="my-3 h-px bg-[#1E1A24]/[0.08] dark:bg-white/[0.08]" />

                        <button
                          type="button"
                          role="menuitem"
                          data-testid="editor-open-templates-btn"
                          onClick={() => {
                            setShowMoreMenu(false);
                            setShowTemplatesModal(true);
                          }}
                          className="w-full min-h-[42px] px-3 py-2 rounded-[14px] bg-[#1E1A24]/[0.045] hover:bg-[#1E1A24]/[0.08] dark:bg-white/[0.055] dark:hover:bg-white/[0.1] active:scale-[0.99] transition-all duration-150 flex items-center justify-between gap-2 cursor-pointer"
                        >
                          <span className="flex items-center gap-2.5 min-w-0">
                            <LayoutTemplate className="w-4 h-4 text-[var(--accent-text)] shrink-0" />
                            <span className="text-[12.5px] font-semibold text-[#1E1A24] dark:text-[#F5EFFB] truncate">
                              Templates
                            </span>
                          </span>
                          <span className="text-[11px] text-[#6E677D] dark:text-[#A196B4] whitespace-nowrap shrink-0">
                            6 starters
                          </span>
                        </button>

                        <div className="mt-3 px-0.5">
                          <div className="flex items-center justify-between gap-2 mb-2">
                            <span className="text-[11.5px] font-medium text-[#6E677D] dark:text-[#A196B4]">
                              Note theme
                            </span>
                            <span className="text-[11px] font-semibold text-[#1E1A24]/80 dark:text-[#F5EFFB]/80">
                              {isCardColorActive
                                ? 'Off (color on)'
                                : NOTE_THEMES.find((t) => t.id === noteTheme)?.label ?? 'Plain'}
                            </span>
                          </div>
                          <div className="grid grid-cols-3 gap-2">
                            {NOTE_THEMES.map((option) => {
                              const isActive = noteTheme === option.id;
                              const isDisabled = isCardColorActive && option.id !== 'plain';
                              return (
                                <button
                                  key={option.id}
                                  type="button"
                                  disabled={isDisabled}
                                  data-testid={`editor-note-theme-${option.id}`}
                                  aria-label={`${option.label} note theme`}
                                  aria-pressed={isActive}
                                  title={isDisabled ? 'Reset note color to Default to use a theme' : option.tagline}
                                  onClick={() => handleSelectNoteTheme(option.id)}
                                  className={`flex flex-col items-center gap-1 transition-all ${
                                    isDisabled
                                      ? 'opacity-40 cursor-not-allowed'
                                      : 'cursor-pointer active:scale-95'
                                  }`}
                                >
                                  <NoteThemeMiniPreview
                                    theme={option.id}
                                    active={isActive}
                                    isDark={isDarkThemeActive}
                                    disabled={isDisabled}
                                  />
                                  <span
                                    className={`text-[10px] leading-none ${
                                      isActive && !isDisabled
                                        ? 'font-semibold text-[var(--accent-text)]'
                                        : 'font-medium text-[#6E677D] dark:text-[#A196B4]'
                                    }`}
                                  >
                                    {option.label}
                                  </span>
                                </button>
                              );
                            })}
                          </div>
                        </div>
                      </>
                    )}
                  </motion.div>
                )}
              </div>

              <button
                type="button"
                disabled={saveButtonState !== 'dirty'}
                onClick={handleQuickSaveInEditor}
                aria-label="Save note"
                data-testid="editor-save-checkmark-btn"
                data-save-state={saveButtonState}
                className={`w-8 h-8 rounded-lg flex items-center justify-center transition-colors duration-200 shrink-0 ${
                  saveButtonState === 'dirty'
                    ? 'aurora-glass-accent text-white active:scale-95 cursor-pointer'
                    : saveButtonState === 'saved'
                      ? 'bg-emerald-500/12 dark:bg-emerald-500/15 text-emerald-600 dark:text-emerald-400 border border-emerald-500/35 cursor-default'
                      : 'bg-black/[0.04] dark:bg-white/[0.05] text-[#797487]/55 dark:text-[#A39BAC]/45 border border-black/[0.06] dark:border-white/[0.08] cursor-default'
                }`}
                title={
                  saveButtonState === 'dirty'
                    ? 'Save note'
                    : saveButtonState === 'saved'
                      ? 'Saved'
                      : 'Nothing to save'
                }
              >
                <Check className="w-4 h-4 stroke-[2.5]" />
              </button>
            </>
          )}
        </div>
      </div>
      )}

      {/* Frosted In-Note Find Bar (editable notes only; read-only notes expand inline inside the top bar) */}
      {showFindBar && !isHandwritingMode && !isFullscreenFocus && !isReadOnly && (
        <div
          data-testid="editor-find-bar"
          className="px-3 py-1.5 border-b border-[var(--card-border)]/80 shrink-0 z-20 flex items-center justify-center"
        >
          <div className="w-full max-w-3xl flex items-center gap-1.5 px-2.5 py-1.5 rounded-xl aurora-glass-overlay-tinted">
            <Search className="w-3.5 h-3.5 text-[var(--accent-text)] shrink-0" />
            <input
              ref={findInputRef}
              type="text"
              data-testid="editor-find-input"
              value={findQuery}
              onChange={(e) => {
                setFindQuery(e.target.value);
                setActiveFindIdx(0);
                shouldScrollFindRef.current = true;
              }}
              onKeyDown={(e) => {
                if (e.key === 'Enter') {
                  e.preventDefault();
                  stepFindMatch(e.shiftKey ? -1 : 1);
                } else if (e.key === 'Escape') {
                  e.preventDefault();
                  closeFindBar();
                }
              }}
              placeholder="Find in note..."
              aria-label="Find in note"
              className="flex-1 min-w-0 bg-transparent text-xs text-[#1E1A24] dark:text-[#F7EEFC] placeholder:text-[#797487] dark:placeholder:text-[#A39BAC] focus:outline-none"
            />
            {findQuery.trim().length > 0 && (
              <span
                data-testid="editor-find-count"
                className={`text-[11px] font-semibold tabular-nums px-1.5 shrink-0 ${
                  findMatchCount === 0
                    ? 'text-rose-500 dark:text-rose-400'
                    : 'text-[var(--accent-text)]'
                }`}
              >
                {formatMatchCounter(activeFindIdx, findMatchCount)}
              </span>
            )}
            <button
              type="button"
              data-testid="editor-find-prev-btn"
              disabled={findMatchCount === 0}
              onMouseDown={(e) => e.preventDefault()}
              onClick={() => stepFindMatch(-1)}
              aria-label="Previous match"
              title="Previous match (Shift+Enter)"
              className="w-6 h-6 rounded-md flex items-center justify-center text-[var(--accent-text)] hover:bg-[var(--badge-bg)] disabled:opacity-35 disabled:cursor-not-allowed cursor-pointer transition-colors shrink-0"
            >
              <ChevronUp className="w-3.5 h-3.5" />
            </button>
            <button
              type="button"
              data-testid="editor-find-next-btn"
              disabled={findMatchCount === 0}
              onMouseDown={(e) => e.preventDefault()}
              onClick={() => stepFindMatch(1)}
              aria-label="Next match"
              title="Next match (Enter)"
              className="w-6 h-6 rounded-md flex items-center justify-center text-[var(--accent-text)] hover:bg-[var(--badge-bg)] disabled:opacity-35 disabled:cursor-not-allowed cursor-pointer transition-colors shrink-0"
            >
              <ChevronDown className="w-3.5 h-3.5" />
            </button>
            {findQuery.length > 0 && (
              <button
                type="button"
                data-testid="editor-find-clear-btn"
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => {
                  setFindQuery('');
                  setActiveFindIdx(0);
                  findInputRef.current?.focus();
                }}
                aria-label="Clear search"
                title="Clear search"
                className="text-[10.5px] font-semibold px-1.5 py-0.5 rounded-md text-[#797487] dark:text-[#A39BAC] hover:text-[#1E1A24] dark:hover:text-[#F7EEFC] hover:bg-black/5 dark:hover:bg-white/10 cursor-pointer shrink-0"
              >
                Clear
              </button>
            )}
            <button
              type="button"
              data-testid="editor-find-close-btn"
              onClick={closeFindBar}
              aria-label="Close find bar"
              title="Close (Esc)"
              className="w-6 h-6 rounded-md flex items-center justify-center text-[#797487] dark:text-[#A39BAC] hover:text-[#1E1A24] dark:hover:text-[#F7EEFC] hover:bg-black/5 dark:hover:bg-white/10 cursor-pointer transition-colors shrink-0"
            >
              <X className="w-3.5 h-3.5" />
            </button>
          </div>
        </div>
      )}

      {showShareModal && (
        <ShareNoteModal
          notes={[getConstructedNote()]}
          onClose={() => setShowShareModal(false)}
        />
      )}

      {showReminderPicker && !isReadOnly && (
        <ReminderPicker
          reminderAt={reminderAt}
          reminderRepeat={reminderRepeat}
          onSave={handleSaveReminder}
          onClose={() => setShowReminderPicker(false)}
        />
      )}

      {showTemplatesModal && !isReadOnly && (
        <NoteTemplatesModal
          hasExistingContent={
            Boolean(title.trim()) ||
            Boolean(
              (editorRef.current?.innerText || '')
                .replace(/[\u200B\s]/g, '')
                .length > 0
            )
          }
          onApply={handleApplyNoteTemplate}
          onClose={() => setShowTemplatesModal(false)}
        />
      )}

      {showHandwritingDetailsModal && !isReadOnly && (
        <div
          role="dialog"
          aria-modal="true"
          aria-label="Note Title & Tags"
          data-testid="handwriting-details-modal"
          className="fixed inset-0 z-[70] flex items-center justify-center p-4 bg-black/60 backdrop-blur-xs animate-fade-in"
          onClick={() => setShowHandwritingDetailsModal(false)}
        >
          <div
            className="w-full max-w-sm max-h-[calc(100vh-24px)] overflow-y-auto rounded-2xl bg-white dark:bg-[#1C1921] border border-black/[0.08] dark:border-white/[0.09] shadow-xl p-5 space-y-4"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between">
              <h3 className="font-semibold text-[16px] text-[#1E1A24] dark:text-[#F7EEFC]">
                Title &amp; tags
              </h3>
              <button
                type="button"
                aria-label="Close Note Title and Tags"
                onClick={() => setShowHandwritingDetailsModal(false)}
                className="w-7 h-7 rounded-lg flex items-center justify-center text-[#797487] hover:text-[#1E1A24] dark:text-[#A39BAC] dark:hover:text-white hover:bg-black/[0.04] dark:hover:bg-white/[0.06] transition-colors cursor-pointer"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="space-y-1.5">
              <label
                htmlFor="handwriting-details-title-input"
                className="block text-xs font-medium text-[#797487] dark:text-[#A39BAC]"
              >
                Title
              </label>
              <input
                id="handwriting-details-title-input"
                type="text"
                data-testid="handwriting-details-title-input"
                value={detailsTitleInput}
                onChange={(e) => setDetailsTitleInput(e.target.value)}
                placeholder="Untitled note"
                className="w-full text-sm font-medium px-3.5 py-2.5 rounded-xl bg-[#1E1A24]/[0.048] dark:bg-white/[0.06] border-0 text-[#1E1A24] dark:text-[#F7EEFC] placeholder:text-[#797487]/60 dark:placeholder:text-white/35 focus:outline-none focus:ring-0"
              />
            </div>

            <div className="space-y-2">
              <label className="block text-xs font-medium text-[#797487] dark:text-[#A39BAC]">
                Tags
              </label>

              {(() => {
                const combinedTags = Array.from(
                  new Set([
                    ...customCategories,
                    ...localCreatedTags,
                    ...tags,
                    ...detailsTagsDraft,
                  ])
                )
                  .map((t) => normalizeTagInput(t))
                  .filter(Boolean);

                if (combinedTags.length === 0) {
                  return (
                    <p className="text-xs text-[#797487]/75 dark:text-[#A39BAC]/70">
                      No tags yet.
                    </p>
                  );
                }

                return (
                  <div className="flex flex-wrap gap-1.5 max-h-36 overflow-y-auto">
                    {combinedTags.map((tag) => {
                      const isAttached = detailsTagsDraft.some(
                        (t) => t.toLowerCase() === tag.toLowerCase()
                      );
                      return (
                        <button
                          key={tag}
                          type="button"
                          data-testid={`handwriting-tag-chip-${tag}`}
                          onClick={() =>
                            setDetailsTagsDraft((prev) => toggleTagMembership(prev, tag))
                          }
                          className={`px-3 py-1.5 rounded-[9px] text-[12.5px] transition-colors cursor-pointer ${
                            isAttached
                              ? 'bg-[var(--primary-purple)] text-white font-semibold'
                              : 'bg-[#1E1A24]/[0.048] dark:bg-white/[0.065] text-[#1E1A24]/80 dark:text-white/80 font-medium hover:bg-[#1E1A24]/[0.08] dark:hover:bg-white/[0.1]'
                          }`}
                        >
                          {tag}
                        </button>
                      );
                    })}
                  </div>
                );
              })()}

              <div className="flex gap-2 pt-0.5">
                <input
                  type="text"
                  data-testid="handwriting-new-tag-input"
                  aria-label="New tag name"
                  placeholder="New tag"
                  value={detailsNewTagInput}
                  onChange={(e) => setDetailsNewTagInput(e.target.value)}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter') {
                      e.preventDefault();
                      const res = addTagToNoteList(
                        detailsTagsDraft,
                        [...customCategories, ...localCreatedTags],
                        detailsNewTagInput
                      );
                      if (res.addedTag) {
                        setDetailsTagsDraft(res.nextTags);
                        setLocalCreatedTags((prev) =>
                          prev.some((t) => t.toLowerCase() === res.addedTag!.toLowerCase())
                            ? prev
                            : [...prev, res.addedTag!]
                        );
                        onCreateTag?.(res.addedTag);
                        setDetailsNewTagInput('');
                      }
                    }
                  }}
                  className="flex-1 min-w-0 h-10 text-[13.5px] px-3 rounded-[11px] bg-[#1E1A24]/[0.048] dark:bg-white/[0.06] border-0 text-[#1E1A24] dark:text-[#F7EEFC] placeholder:text-[#797487]/60 dark:placeholder:text-white/35 focus:outline-none focus:ring-0"
                />
                <button
                  type="button"
                  data-testid="handwriting-add-tag-btn"
                  disabled={!detailsNewTagInput.trim()}
                  onClick={() => {
                    const res = addTagToNoteList(
                      detailsTagsDraft,
                      [...customCategories, ...localCreatedTags],
                      detailsNewTagInput
                    );
                    if (res.addedTag) {
                      setDetailsTagsDraft(res.nextTags);
                      setLocalCreatedTags((prev) =>
                        prev.some((t) => t.toLowerCase() === res.addedTag!.toLowerCase())
                          ? prev
                          : [...prev, res.addedTag!]
                      );
                      onCreateTag?.(res.addedTag);
                      setDetailsNewTagInput('');
                    }
                  }}
                  className={`shrink-0 h-10 px-4 rounded-[11px] text-[13px] font-semibold transition-colors ${
                    detailsNewTagInput.trim()
                      ? 'bg-[var(--primary-purple)]/15 dark:bg-[var(--primary-purple)]/25 text-[var(--accent-text)] cursor-pointer hover:bg-[var(--primary-purple)]/22'
                      : 'bg-[#1E1A24]/[0.048] dark:bg-white/[0.06] text-[#797487]/50 dark:text-white/30 cursor-default'
                  }`}
                >
                  Add
                </button>
              </div>
            </div>

            <div className="flex items-center justify-end gap-1.5 pt-3 border-t border-black/[0.07] dark:border-white/[0.08]">
              <button
                type="button"
                onClick={() => setShowHandwritingDetailsModal(false)}
                className="h-9 px-3.5 rounded-[10px] text-[13px] font-medium text-[#797487] dark:text-[#A39BAC] hover:bg-black/[0.04] dark:hover:bg-white/[0.06] transition-colors cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="button"
                data-testid="handwriting-details-save-btn"
                onClick={() => {
                  let finalTags = detailsTagsDraft;
                  if (detailsNewTagInput.trim()) {
                    const res = addTagToNoteList(
                      detailsTagsDraft,
                      [...customCategories, ...localCreatedTags],
                      detailsNewTagInput
                    );
                    if (res.addedTag) {
                      finalTags = res.nextTags;
                      setLocalCreatedTags((prev) =>
                        prev.some((t) => t.toLowerCase() === res.addedTag!.toLowerCase())
                          ? prev
                          : [...prev, res.addedTag!]
                      );
                      onCreateTag?.(res.addedTag);
                    }
                  }
                  const cleanTitle = detailsTitleInput.trim();
                  const titleChanged = cleanTitle !== title.trim();
                  const tagsChanged =
                    JSON.stringify(finalTags) !== JSON.stringify(tags);
                  if (titleChanged) {
                    setTitle(cleanTitle);
                  }
                  if (tagsChanged) {
                    setTags(finalTags);
                    tagsRef.current = finalTags;
                  }
                  if (titleChanged || tagsChanged) {
                    markNoteDirty();
                  }
                  setDetailsNewTagInput('');
                  setShowHandwritingDetailsModal(false);
                }}
                className="h-9 px-4.5 rounded-[10px] text-[13px] font-semibold text-white bg-[var(--primary-purple)] hover:brightness-105 active:scale-95 transition-all cursor-pointer"
              >
                Save
              </button>
            </div>
          </div>
        </div>
      )}

      {confirmPermanentDelete && isTrashedReadOnly && (
        <div
          className="fixed inset-0 z-[70] flex items-center justify-center p-4 bg-black/60 backdrop-blur-xs"
          onClick={() => setConfirmPermanentDelete(false)}
        >
          <div
            className="w-full max-w-sm rounded-2xl bg-white dark:bg-[#1B1524] border border-rose-200 dark:border-rose-900 shadow-2xl p-5 space-y-4"
            onClick={(e) => e.stopPropagation()}
          >
            <h3 className="font-bold text-sm text-[#1E1A24] dark:text-[#F7EEFC]">
              Delete Forever?
            </h3>
            <p className="text-xs text-[#484455] dark:text-[#A39BAC] leading-relaxed">
              This note will be permanently deleted from your local storage and cannot be recovered.
            </p>
            <div className="flex items-center justify-end gap-2">
              <button
                type="button"
                onClick={() => setConfirmPermanentDelete(false)}
                className="px-3.5 py-2 rounded-xl text-xs font-semibold text-[#484455] dark:text-[#A39BAC] border border-[#EADBFC] dark:border-[#322742] cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="button"
                data-testid="trash-viewer-confirm-delete-btn"
                onClick={() => {
                  setConfirmPermanentDelete(false);
                  hasSavedRef.current = true;
                  onPermanentDelete?.(note.id);
                  onClose();
                }}
                className="px-4 py-2 rounded-xl text-xs font-bold text-white bg-rose-600 hover:bg-rose-700 cursor-pointer"
              >
                Delete Forever
              </button>
            </div>
          </div>
        </div>
      )}

      {/* 
        MAXIMIZED FULL-PAGE WRITING CANVAS
      */}
      <div
        ref={scrollContainerRef}
        onScroll={() => {
          if (activeImagePopover) setActiveImagePopover(null);
        }}
        className={
          isHandwritingMode
            ? 'flex-1 w-full h-full relative z-10 overflow-hidden flex flex-col'
            : isFullscreenFocus
            ? 'p-2 sm:p-4 overflow-y-auto space-y-2 flex-1 w-full scroll-smooth relative z-10'
            : 'p-4 sm:p-8 pb-40 overflow-y-auto space-y-4 flex-1 max-w-3xl mx-auto w-full scroll-smooth relative z-10'
        }
      >
        {isFullscreenFocus && !isReadOnly && (
          <div
            data-testid="handwriting-fullscreen-controls"
            className="pointer-events-auto absolute top-2.5 right-3 z-40 flex items-center gap-1 rounded-xl bg-white/95 dark:bg-[#1B1524]/95 border border-[var(--card-border)] px-1.5 py-1 shadow-sm"
          >
            <button
              type="button"
              disabled={isHandwritingMode ? inkUndoStack.length === 0 : !canUndo}
              onMouseDown={(e) => e.preventDefault()}
              onClick={isHandwritingMode ? handleInkUndo : handleUndo}
              aria-label="Undo"
              data-testid="editor-undo-btn"
              title={(isHandwritingMode ? inkUndoStack.length > 0 : canUndo) ? 'Undo (Ctrl+Z)' : 'Nothing to undo'}
              className={`w-7 h-7 sm:w-7.5 sm:h-7.5 rounded-lg border flex items-center justify-center transition-all shrink-0 ${
                (isHandwritingMode ? inkUndoStack.length > 0 : canUndo)
                  ? 'bg-white/95 dark:bg-[#1B1524]/95 border-[var(--card-border)] text-[var(--accent-text)] hover:bg-[var(--badge-bg)] active:scale-95 cursor-pointer'
                  : 'bg-white/85 dark:bg-[#1B1524]/85 border-[var(--card-border)]/60 text-[#797487]/40 dark:text-[#A39BAC]/35 cursor-not-allowed'
              }`}
            >
              <Undo2 className="w-3.5 h-3.5" />
            </button>

            <button
              type="button"
              disabled={isHandwritingMode ? inkRedoStack.length === 0 : !canRedo}
              onMouseDown={(e) => e.preventDefault()}
              onClick={isHandwritingMode ? handleInkRedo : handleRedo}
              aria-label="Redo"
              data-testid="editor-redo-btn"
              title={(isHandwritingMode ? inkRedoStack.length > 0 : canRedo) ? 'Redo (Ctrl+Y)' : 'Nothing to redo'}
              className={`w-7 h-7 sm:w-7.5 sm:h-7.5 rounded-lg border flex items-center justify-center transition-all shrink-0 ${
                (isHandwritingMode ? inkRedoStack.length > 0 : canRedo)
                  ? 'bg-white/95 dark:bg-[#1B1524]/95 border-[var(--card-border)] text-[var(--accent-text)] hover:bg-[var(--badge-bg)] active:scale-95 cursor-pointer'
                  : 'bg-white/85 dark:bg-[#1B1524]/85 border-[var(--card-border)]/60 text-[#797487]/40 dark:text-[#A39BAC]/35 cursor-not-allowed'
              }`}
            >
              <Redo2 className="w-3.5 h-3.5" />
            </button>

            <button
              type="button"
              disabled={saveButtonState !== 'dirty'}
              onClick={handleQuickSaveInEditor}
              aria-label="Save note"
              data-testid="editor-save-checkmark-btn"
              data-save-state={saveButtonState}
              title={
                saveButtonState === 'dirty'
                  ? 'Save note'
                  : saveButtonState === 'saved'
                    ? 'Saved'
                    : 'Nothing to save'
              }
              className={`w-7.5 h-7.5 rounded-lg flex items-center justify-center transition-colors duration-200 shrink-0 ${
                saveButtonState === 'dirty'
                  ? 'aurora-glass-accent text-white shadow-xs active:scale-95 cursor-pointer'
                  : saveButtonState === 'saved'
                    ? 'bg-emerald-500/12 dark:bg-emerald-500/15 text-emerald-600 dark:text-emerald-400 border border-emerald-500/35 cursor-default'
                    : 'bg-black/[0.04] dark:bg-white/[0.05] text-[#797487]/55 dark:text-[#A39BAC]/45 border border-black/[0.06] dark:border-white/[0.08] cursor-default'
              }`}
            >
              <Check className="w-4 h-4 stroke-[2.5]" />
            </button>

            <button
              type="button"
              data-testid="editor-exit-fullscreen-btn"
              onClick={() => setIsFullscreenFocus(false)}
              aria-label="Exit Fullscreen"
              title="Exit Fullscreen"
              className="w-7.5 h-7.5 rounded-lg bg-[var(--badge-bg)] border border-[var(--card-border)] text-[var(--accent-text)] hover:brightness-95 shadow-xs flex items-center justify-center transition-all cursor-pointer active:scale-95 shrink-0"
            >
              <Minimize2 className="w-3.5 h-3.5" />
            </button>
          </div>
        )}

        {/* Read-only context is shown subtly in the metadata line below the title */}

        {isHandwritingMode ? (
          <HandwritingCanvas
            pageId={inkPageId}
            background={inkPageBackground}
            strokes={inkStrokes}
            selectedColorArgb={inkSelectedColorArgb}
            selectedWidthPx={inkSelectedWidthPx}
            selectedEraserRadiusPx={inkSelectedEraserRadiusPx}
            selectedTool={inkSelectedTool}
            isReadOnly={isReadOnly}
            isFullscreenFocus={isFullscreenFocus}
            isOpeningTransitionActive={isOpeningReveal}
            isMaximizedEdgeToEdge={true}
            topOverlayPaddingPx={isFullscreenFocus ? 0 : 48}
            showIntegratedHeader={!isReadOnly}
            noteTitle={title}
            noteEditedTitle={`Edited ${formattedLastEdited}`}
            canUndo={inkUndoStack.length > 0}
            canRedo={inkRedoStack.length > 0}
            isSavedClean={isSavedClean}
            saveButtonState={saveButtonState}
            showSavedIndicator={showSavedIndicator}
            onBackClick={handleAutoSaveAndClose}
            onTitleClick={() => {
              setDetailsTitleInput(title);
              setDetailsTagsDraft(tags);
              setDetailsNewTagInput('');
              setShowHandwritingDetailsModal(true);
            }}
            onUndoClick={handleInkUndo}
            onRedoClick={handleInkRedo}
            onSaveClick={handleQuickSaveInEditor}
            onShareClick={() => setShowShareModal(true)}
            onToggleFullscreen={() => setIsFullscreenFocus((prev) => !prev)}
            bottomRightLeadingSlot={
              paintbrushState.visible ? (
                note.noteType !== 'HANDWRITING' &&
                !(inkStrokes.some((s) => !s.isErased) &&
                  !(latestBodyHtmlRef.current || '')
                    .replace(/<[^>]*>/g, '')
                    .replace(/&nbsp;/g, ' ')
                    .replace(/\u200B/g, '')
                    .trim()) ? (
                  <button
                    type="button"
                    data-testid="handwriting-paintbrush-btn"
                    data-stylus-state="active"
                    onMouseDown={(e) => e.preventDefault()}
                    onClick={handleTogglePaintbrush}
                    aria-label="Switch back to regular editor"
                    aria-pressed={true}
                    className="h-9 px-2.5 rounded-[12px] border bg-white/95 dark:bg-[#1C1921]/95 backdrop-blur-md text-[var(--accent-text)] border-[#1E1A24]/[0.09] dark:border-white/[0.10] shadow-[0_2px_12px_rgba(30,26,36,0.08)] dark:shadow-[0_4px_16px_rgba(0,0,0,0.38)] flex items-center gap-1.5 text-[11px] font-semibold transition-all cursor-pointer active:scale-95 shrink-0"
                    title="Switch back to text editor"
                  >
                    <Keyboard className="w-3.5 h-3.5" />
                    <span>Text Editor</span>
                  </button>
                ) : (
                  <span
                    data-testid="handwriting-ink-locked-pill"
                    className="h-9 px-2.5 rounded-[12px] bg-white/95 dark:bg-[#1C1921]/95 backdrop-blur-md text-[var(--accent-text)] border border-[#1E1A24]/[0.09] dark:border-white/[0.10] shadow-[0_2px_12px_rgba(30,26,36,0.08)] dark:shadow-[0_4px_16px_rgba(0,0,0,0.38)] flex items-center gap-1 text-[10.5px] font-semibold shrink-0 select-none"
                  >
                    <Paintbrush className="w-3 h-3" />
                    <span>Ink Only</span>
                  </span>
                )
              ) : null
            }
            onSelectColor={(argb) => {
              setInkSelectedColorArgb(argb);
              saveLatestHandwritingOptions(
                { colorArgb: argb },
                typeof window !== 'undefined' ? window.localStorage : null
              );
            }}
            onSelectWidth={(widthPx) => {
              setInkSelectedWidthPx(widthPx);
              saveLatestHandwritingOptions(
                { widthPx },
                typeof window !== 'undefined' ? window.localStorage : null
              );
            }}
            onSelectEraserRadius={(radiusPx) => {
              setInkSelectedEraserRadiusPx(radiusPx);
              saveLatestHandwritingOptions(
                { eraserRadiusPx: radiusPx },
                typeof window !== 'undefined' ? window.localStorage : null
              );
            }}
            onSelectTool={(tool) => {
              setInkSelectedTool(tool);
            }}
            onChangeBackground={handleInkChangeBackground}
            onStrokeStarted={handleInkStrokeStarted}
            onStrokeUpdated={handleInkStrokeUpdated}
            onCommitStroke={handleInkCommitStroke}
            onEraseSplitCommitted={handleInkEraseSplitCommitted}
          />
        ) : (
          <>
            {/* Note Title Input */}
            <input
              ref={titleInputRef}
              type="text"
              readOnly={isReadOnly}
              aria-label="Note title"
              placeholder="Title"
              value={title}
              onPaste={() => {
                if (!isReadOnly) {
                  isTitlePasteRef.current = true;
                }
              }}
              onChange={(e) => {
                if (!isReadOnly) {
                  const nextTitle = e.target.value;
                  const inputType = (e.nativeEvent as InputEvent | undefined)?.inputType || '';
                  const isPaste =
                    isTitlePasteRef.current ||
                    inputType === 'insertFromPaste' ||
                    inputType === 'insertFromDrop' ||
                    inputType === 'deleteByCut';
                  isTitlePasteRef.current = false;
                  setTitle(nextTitle);
                  markNoteDirty();
                  commitHistorySnapshot(
                    nextTitle,
                    editorRef.current ? editorRef.current.innerHTML : note.content || '',
                    false,
                    'title',
                    { isPaste }
                  );
                }
              }}
              className="w-full text-2xl sm:text-3xl font-bold text-[#1E1A24] dark:text-[#F7EEFC] placeholder-[#797487]/50 dark:placeholder-[#A39BAC]/50 border-none focus:outline-none focus:ring-0 bg-transparent tracking-tight py-1"
            />

            {/* Spacious Metadata Row: Last Edited + Word & Letter Counter + Subtle Read-Only Label / Inline Tags */}
            <div className="flex items-center justify-between gap-3 pb-2.5 border-b border-black/[0.08] dark:border-white/[0.09] text-[11.5px] text-[#797487] dark:text-[#A39BAC] font-medium -mt-1 select-none">
              <div className="flex flex-wrap items-center gap-y-0.5 gap-x-2 min-w-0 flex-1">
                <span className="inline-flex items-center gap-1 whitespace-nowrap">
                  <Clock className="w-3 h-3 opacity-65 shrink-0" />
                  <span>Edited {formattedLastEdited}</span>
                </span>
                <span aria-hidden="true" className="opacity-40">·</span>
                <span
                  data-testid="note-word-letter-counter"
                  className="tabular-nums text-[#6B6578] dark:text-[#A39BAC] font-medium whitespace-nowrap"
                  title="Live word and letter counter"
                >
                  {`${wordLetterStats.words} ${wordLetterStats.words === 1 ? 'word' : 'words'} · ${wordLetterStats.letters} ${wordLetterStats.letters === 1 ? 'letter' : 'letters'}`}
                </span>
                {isReadOnly && (
                  <>
                    <span aria-hidden="true" className="hidden sm:inline opacity-40">·</span>
                    <span
                      data-testid="readonly-metadata-label"
                      className={`w-full sm:w-auto whitespace-nowrap ${
                        isTrashedReadOnly
                          ? 'text-rose-600/85 dark:text-rose-400/85'
                          : 'text-[#797487] dark:text-[#968EA0]'
                      }`}
                    >
                      {isTrashedReadOnly ? 'In Trash · Read-only' : 'Archived · Read-only'}
                    </span>
                  </>
                )}
              </div>

              {!isReadOnly && (
                <button
                  type="button"
                  data-testid="editor-meta-tags-btn"
                  onClick={() => {
                    setDetailsTitleInput(title);
                    setDetailsTagsDraft(tags);
                    setDetailsNewTagInput('');
                    setShowHandwritingDetailsModal(true);
                  }}
                  aria-label="Edit note title and tags"
                  className="inline-flex items-center gap-1 px-2 py-1 rounded-md border border-[var(--card-border)] bg-[var(--badge-bg)]/55 text-[11px] font-medium text-[var(--accent-text)] hover:border-[var(--primary-purple)]/50 transition-colors cursor-pointer shrink-0"
                  title="Edit title and tags"
                >
                  <Tag className="w-3 h-3 opacity-80" />
                  <span className="truncate max-w-[110px]">
                    {tags.length > 0 ? `#${tags[0]}${tags.length > 1 ? ` +${tags.length - 1}` : ''}` : 'Add tag'}
                  </span>
                </button>
              )}
            </div>

            {/*
              WYSIWYG RICH CONTENT-EDITABLE CANVAS
            */}
            <div
              ref={editorRef}
              contentEditable={!isReadOnly}
              onPaste={handleEditorPaste}
              onBlur={() => {
                if (editorRef.current) {
                  linkifyDomContainer(editorRef.current);
                  latestBodyHtmlRef.current = editorRef.current.innerHTML;
                }
              }}
              onKeyDown={isReadOnly ? undefined : handleKeyDown}
              onKeyUp={
                isReadOnly
                  ? undefined
                  : (e) => {
                      if ((e.key === ' ' || e.key === 'Enter') && editorRef.current) {
                        const beforeLinkify = editorRef.current.innerHTML;
                        linkifyDomContainer(editorRef.current);
                        const afterLinkify = editorRef.current.innerHTML;
                        if (
                          beforeLinkify !== afterLinkify &&
                          historyRef.current.present.contentHtml === beforeLinkify
                        ) {
                          historyRef.current = replacePresentEditorHistory(historyRef.current, {
                            ...historyRef.current.present,
                            contentHtml: afterLinkify,
                            plainText: extractEditorPlainText(editorRef.current),
                            caret: captureCaretBookmark('body'),
                          });
                        }
                      }
                      if (editorRef.current) {
                        if (editorRef.current.childNodes.length === 0) {
                          editorRef.current.style.textAlign =
                            textAlignModeRef.current === 'left' ? '' : textAlignModeRef.current;
                        } else {
                          editorRef.current.style.textAlign = '';
                          syncCursorLineStateAndEnforceMinusOneRule(true);
                        }
                        latestBodyHtmlRef.current = editorRef.current.innerHTML;
                        syncBodyTextSnapshot(editorRef.current);
                      }
                      requestAnimationFrame(ensureCaretVisible);
                    }
              }
              onCompositionEnd={
                isReadOnly
                  ? undefined
                  : () => {
                      const root = editorRef.current;
                      if (!root) return;
                      const hasBareText = Array.from(root.childNodes).some(
                        (n) =>
                          (n.nodeType === Node.TEXT_NODE && (n.textContent || '').length > 0) ||
                          (n.nodeType === Node.ELEMENT_NODE &&
                            !['DIV', 'P', 'H1', 'H2', 'H3'].includes((n as HTMLElement).tagName))
                      );
                      if (hasBareText) {
                        const sel = window.getSelection();
                        const savedNode = sel?.anchorNode ?? null;
                        const savedOffset = sel?.anchorOffset ?? 0;
                        normalizeEditorLines();
                        if (savedNode && root.contains(savedNode) && sel) {
                          try {
                            const nextRange = document.createRange();
                            nextRange.setStart(savedNode, savedOffset);
                            nextRange.collapse(true);
                            sel.removeAllRanges();
                            sel.addRange(nextRange);
                          } catch {
                            // ignore
                          }
                        }
                      }
                      if (root.childNodes.length === 0) {
                        root.style.textAlign =
                          textAlignModeRef.current === 'left' ? '' : textAlignModeRef.current;
                      } else {
                        root.style.textAlign = '';
                      }
                      latestBodyHtmlRef.current = root.innerHTML;
                      syncBodyTextSnapshot(root);
                      commitHistorySnapshot(title, root.innerHTML, false, 'body', {
                        plainText: extractEditorPlainText(root),
                      });
                    }
              }
              onBeforeInput={
                isReadOnly
                  ? undefined
                  : (e) => {
                      const inputType = (e.nativeEvent as InputEvent | undefined)?.inputType || '';
                      if (inputType === 'deleteContentBackward') {
                        const sel = window.getSelection();
                        if (sel && sel.rangeCount > 0) {
                          const r = sel.getRangeAt(0);
                          const curLine = resolveTopLevelLine(r.startContainer, r.startOffset);
                          if (curLine && tryRemovePrefixOnBackspace(curLine, r)) {
                            e.preventDefault();
                            return;
                          }
                        }
                      }
                    }
              }
              onInput={
                isReadOnly
                  ? undefined
                  : (e) => {
                      markNoteDirty();
                      const nativeEvt = e.nativeEvent as InputEvent | undefined;
                      const inputType = nativeEvt?.inputType || '';
                      const isDeleteInput = inputType.startsWith('delete');
                      const isPaste =
                        isBodyPasteRef.current ||
                        inputType === 'insertFromPaste' ||
                        inputType === 'insertFromDrop' ||
                        inputType === 'deleteByCut';
                      const isNewlineInput =
                        inputType === 'insertParagraph' || inputType === 'insertLineBreak';
                      isBodyPasteRef.current = false;
                      const root = editorRef.current;
                      if (root) {
                        // Wrap bare text nodes into an aligned <div> line so typing on an empty aligned note
                        // persists the chosen alignment cleanly and resets root placeholder alignment.
                        const hasBareText = Array.from(root.childNodes).some(
                          (n) =>
                            (n.nodeType === Node.TEXT_NODE && (n.textContent || '').length > 0) ||
                            (n.nodeType === Node.ELEMENT_NODE &&
                              !['DIV', 'P', 'H1', 'H2', 'H3'].includes((n as HTMLElement).tagName))
                        );
                        if (hasBareText && !nativeEvt?.isComposing) {
                          const sel = window.getSelection();
                          const savedNode = sel?.anchorNode ?? null;
                          const savedOffset = sel?.anchorOffset ?? 0;
                          normalizeEditorLines();
                          root.style.textAlign = '';
                          if (savedNode && root.contains(savedNode) && sel) {
                            try {
                              const nextRange = document.createRange();
                              nextRange.setStart(savedNode, savedOffset);
                              nextRange.collapse(true);
                              sel.removeAllRanges();
                              sel.addRange(nextRange);
                            } catch {
                              // ignore
                            }
                          }
                        }

                        if (
                          isDeleteInput &&
                          !nativeEvt?.isComposing &&
                          !(
                            isBoldActive ||
                            isItalicActive ||
                            isUnderlineActive ||
                            isStrikethroughActive ||
                            textSizeMode !== 'small'
                          ) &&
                          root.childNodes.length > 0 &&
                          !root.querySelector('.aurora-image-block, input[type="checkbox"], .aurora-line-bullet, .aurora-line-number') &&
                          root.querySelectorAll('div, p, h1, h2, h3').length <= 1 &&
                          (root.textContent || '').replace(/\u200B/g, '').trim() === ''
                        ) {
                          const leftoverEl = root.firstElementChild as HTMLElement | null;
                          const keepAlign = leftoverEl
                            ? getLineAlignment(leftoverEl)
                            : textAlignModeRef.current;
                          root.innerHTML = '';
                          setTextAlignMode(keepAlign);
                          textAlignModeRef.current = keepAlign;
                          root.style.textAlign = keepAlign === 'left' ? '' : keepAlign;
                          setIsCurrentLineChecklist(false);
                          setIsBulletModeActive(false);
                          setIsNumberedModeActive(false);
                          const selReset = window.getSelection();
                          if (selReset) {
                            const rReset = document.createRange();
                            rReset.selectNodeContents(root);
                            rReset.collapse(true);
                            selReset.removeAllRanges();
                            selReset.addRange(rReset);
                          }
                        } else if (root.childNodes.length === 0) {
                          root.style.textAlign =
                            textAlignModeRef.current === 'left' ? '' : textAlignModeRef.current;
                          if (isDeleteInput) {
                            setIsCurrentLineChecklist(false);
                            setIsBulletModeActive(false);
                            setIsNumberedModeActive(false);
                          }
                        } else if (!nativeEvt?.isComposing) {
                          root.style.textAlign = '';
                        }

                        const sel = window.getSelection();
                        if (sel && sel.rangeCount > 0) {
                          const r = sel.getRangeAt(0);
                          const curLine = resolveTopLevelLine(r.startContainer, r.startOffset);
                          if (
                            curLine &&
                            !curLine.classList.contains('aurora-image-block')
                          ) {
                            const flags = getLineFormattingFlags(curLine);
                            if (isDeleteInput) {
                              if (isCurrentLineChecklist !== flags.hasCheckbox) {
                                setIsCurrentLineChecklist(flags.hasCheckbox);
                              }
                              if (isBulletModeActive !== flags.hasBullet) {
                                setIsBulletModeActive(flags.hasBullet);
                              }
                              if (isNumberedModeActive !== flags.hasNumbered) {
                                setIsNumberedModeActive(flags.hasNumbered);
                              }
                              const curAlign = getLineAlignment(curLine);
                              setTextAlignMode(curAlign);
                              textAlignModeRef.current = curAlign;
                            } else if (
                              (isCurrentLineChecklist && !flags.hasCheckbox) ||
                              (isBulletModeActive && !flags.hasBullet) ||
                              (isNumberedModeActive && !isBulletModeActive && !flags.hasNumbered)
                            ) {
                              updateLineFormatting(
                                curLine,
                                isCurrentLineChecklist,
                                isBulletModeActive,
                                false,
                                isNumberedModeActive && !isBulletModeActive
                              );
                            }
                          }
                        }
                        latestBodyHtmlRef.current = root.innerHTML;
                        syncBodyTextSnapshot(root);
                        commitHistorySnapshot(
                          title,
                          root.innerHTML,
                          isNewlineInput,
                          'body',
                          {
                            isPaste,
                            plainText: extractEditorPlainText(root),
                          }
                        );
                      }
                      requestAnimationFrame(ensureCaretVisible);
                    }
              }
              onClick={handleEditorClick}
              aria-label="Note content editor"
              data-placeholder="Start typing your note here..."
              className="w-full min-h-[360px] pb-36 break-words text-sm sm:text-base leading-relaxed text-[#1E1A24] dark:text-[#F7EEFC] focus:outline-none bg-transparent font-normal select-text [&_a]:text-[var(--accent-text)] [&_a]:underline [&_a]:font-semibold [&_a]:cursor-pointer [&_h1]:text-2xl [&_h1]:font-bold [&_h1]:my-2 [&_h2]:text-xl [&_h2]:font-semibold [&_h2]:my-1.5 [&_ul]:list-disc [&_ul]:pl-6 [&_ul]:space-y-1 [&_b]:font-bold [&_strong]:font-bold [&_i]:italic [&_em]:italic empty:before:content-[attr(data-placeholder)] empty:before:text-[#797487]/50 empty:before:dark:text-[#A39BAC]/50"
            />

            {isReadOnly && inkStrokes.some((s) => !s.isErased) && (
              <HandwritingCanvas
                pageId={inkPageId}
                background={inkPageBackground}
                strokes={inkStrokes}
                selectedColorArgb={inkSelectedColorArgb}
                selectedWidthPx={inkSelectedWidthPx}
                selectedEraserRadiusPx={inkSelectedEraserRadiusPx}
                selectedTool={inkSelectedTool}
                isReadOnly={true}
                onSelectColor={() => {}}
                onSelectWidth={() => {}}
                onSelectEraserRadius={() => {}}
                onSelectTool={() => {}}
                onChangeBackground={() => {}}
                onCommitStroke={() => {}}
                onEraseSplitCommitted={() => {}}
              />
            )}
          </>
        )}
      </div>

      {/* Small Floating Window Next to Clicked Image (Resize Downward / Smaller + Delete) */}
      {activeImagePopover && !isReadOnly && (
        <div
          style={{
            top: `${activeImagePopover.top}px`,
            left: `${activeImagePopover.left}px`,
          }}
          className="fixed z-50 aurora-glass-overlay-tinted rounded-xl p-1.5 flex flex-col gap-1 min-w-[138px]"
          onClick={(e) => e.stopPropagation()}
        >
          <button
            type="button"
            onClick={handleToggleImageResize}
            className="w-full px-2.5 py-1.5 rounded-lg text-xs font-semibold text-[var(--accent-text)] hover:bg-[var(--badge-bg)] flex items-center gap-2 transition-colors cursor-pointer"
          >
            {activeImagePopover.isExpanded ? (
              <>
                <Minimize2 className="w-3.5 h-3.5 shrink-0" />
                <span>Smaller Size</span>
              </>
            ) : (
              <>
                <Maximize2 className="w-3.5 h-3.5 shrink-0" />
                <span>Resize Larger</span>
              </>
            )}
          </button>

          <button
            type="button"
            onClick={handleDeleteImageBlock}
            className="w-full px-2.5 py-1.5 rounded-lg text-xs font-semibold text-rose-600 dark:text-rose-400 hover:bg-rose-50 dark:hover:bg-rose-950/40 flex items-center gap-2 transition-colors cursor-pointer"
          >
            <Trash2 className="w-3.5 h-3.5 shrink-0" />
            <span>Delete Image</span>
          </button>
        </div>
      )}

      {/* Hidden File Picker Input for Insert Image */}
      <input
        ref={fileInputRef}
        type="file"
        accept="image/*"
        className="hidden"
        onChange={handleImageFileSelected}
      />

      {/*
        STICKY FLOATING FORMATTING TOOLBAR (Only shown when note is editable)
      */}
      {!isReadOnly && !isFullscreenFocus && !isHandwritingMode && (
      <div
        ref={highlightPopoverRef}
        className="sticky bottom-0 z-30 shrink-0 w-full relative"
      >
        {showHighlightPopover && (
          <div
            data-testid="editor-highlight-popover"
            role="menu"
            aria-label="Choose text highlight color"
            className="absolute bottom-full mb-2.5 left-1/2 -translate-x-1/2 z-50 px-2.5 py-2 rounded-2xl bg-white dark:bg-[#1C1921] border border-[#1E1A24]/10 dark:border-white/10 shadow-[0_12px_32px_rgba(18,14,23,0.16)] dark:shadow-[0_14px_36px_rgba(0,0,0,0.48)] flex items-center gap-2"
          >
            {NOTE_HIGHLIGHT_COLORS.map((option) => {
              const isActive = activeHighlightColor === option.id;
              return (
                <button
                  key={option.id}
                  type="button"
                  data-testid={`highlight-swatch-${option.id}`}
                  aria-label={`Highlight ${option.label}`}
                  aria-pressed={isActive}
                  title={option.label}
                  onMouseDown={(e) => e.preventDefault()}
                  onClick={() => handleSelectHighlight(option.id)}
                  className={`w-7 h-7 rounded-full flex items-center justify-center transition-transform cursor-pointer hover:scale-110 active:scale-95 ${
                    option.swatchClass
                  } ${isActive ? 'ring-2 ring-[var(--primary-purple)] ring-offset-2 ring-offset-white dark:ring-offset-[#1C1921]' : 'ring-1 ring-black/10 dark:ring-white/15'}`}
                >
                  {isActive && (
                    <Check className="w-3.5 h-3.5 text-[#1E1A24] stroke-[2.75]" />
                  )}
                </button>
              );
            })}
            <div className="w-px h-5 bg-[#1E1A24]/10 dark:bg-white/10" />
            <button
              type="button"
              data-testid="highlight-clear-btn"
              aria-label="Clear highlight"
              title="Clear highlight"
              onMouseDown={(e) => e.preventDefault()}
              onClick={() => handleSelectHighlight(null)}
              className="h-7 px-2.5 rounded-lg text-[11.5px] font-medium text-[#5A5468] dark:text-[#C5BCD6] hover:bg-[#1E1A24]/[0.05] dark:hover:bg-white/[0.07] flex items-center gap-1 cursor-pointer transition-colors"
            >
              <Eraser className="w-3.5 h-3.5" />
              <span>Clear</span>
            </button>
          </div>
        )}

        {showAlignPopover && (
          <div
            data-testid="editor-align-popover"
            role="menu"
            aria-label="Text alignment"
            className="absolute bottom-full mb-2.5 left-1/2 -translate-x-1/2 z-50 p-1 rounded-2xl bg-white dark:bg-[#1C1921] border border-[#1E1A24]/10 dark:border-white/10 shadow-[0_12px_32px_rgba(18,14,23,0.16)] dark:shadow-[0_14px_36px_rgba(0,0,0,0.48)] flex items-center gap-0.5"
          >
            {(
              [
                { mode: 'left' as const, label: 'Left', aria: 'Align left', tid: 'align-left-btn', Icon: AlignLeft },
                { mode: 'center' as const, label: 'Center', aria: 'Align center', tid: 'align-center-btn', Icon: AlignCenter },
                { mode: 'right' as const, label: 'Right', aria: 'Align right', tid: 'align-right-btn', Icon: AlignRight },
              ] as const
            ).map(({ mode, label, aria, tid, Icon }) => {
              const isSelected = textAlignMode === mode;
              return (
                <button
                  key={mode}
                  type="button"
                  data-testid={tid}
                  onMouseDown={(e) => e.preventDefault()}
                  onClick={() => {
                    handleSelectAlign(mode);
                    setShowAlignPopover(false);
                  }}
                  aria-label={aria}
                  aria-pressed={isSelected}
                  className={`h-9 px-3 rounded-xl flex items-center gap-1.5 text-[12px] font-medium transition-colors cursor-pointer ${
                    isSelected
                      ? 'bg-[var(--badge-bg)] text-[var(--accent-text)]'
                      : 'text-[#5A5468] dark:text-[#C5BCD6] hover:bg-[#1E1A24]/[0.05] dark:hover:bg-white/[0.07]'
                  }`}
                >
                  <Icon className="w-3.5 h-3.5" />
                  <span>{label}</span>
                </button>
              );
            })}
          </div>
        )}

      <div
        ref={toolbarRef}
        data-card-color={!isThemeActive && cardColor !== 'default' ? cardColor : undefined}
        data-testid="editor-formatting-toolbar"
        style={
          activeThemePalette
            ? {
                backgroundColor: isDarkThemeActive
                  ? activeThemePalette.chromeDark
                  : activeThemePalette.chromeLight,
                borderTopColor: isDarkThemeActive
                  ? activeThemePalette.borderDark
                  : activeThemePalette.borderLight,
              }
            : undefined
        }
        className={`w-full relative z-30 backdrop-blur-md border-t transition-colors duration-200 ${
          activeThemePalette
            ? ''
            : 'bg-white/95 dark:bg-[#1C1921]/95 note-editor-chrome-tinted border-[#1E1A24]/[0.08] dark:border-white/[0.09]'
        }`}
      >
        <div className="max-w-lg mx-auto px-2 sm:px-4 py-1.5 flex items-center justify-start sm:justify-center gap-1 overflow-x-auto no-scrollbar">
          {/* Bold */}
          <button
            type="button"
            onMouseDown={(e) => e.preventDefault()}
            onClick={handleBoldClick}
            aria-label="Make text thick and bold"
            aria-pressed={isBoldActive}
            className={`shrink-0 w-[38px] h-[38px] rounded-[10px] flex items-center justify-center transition-colors cursor-pointer active:scale-95 ${
              isBoldActive
                ? 'bg-[var(--badge-bg)] text-[var(--accent-text)]'
                : 'text-[#3F3A4A] dark:text-[#DDD6EB] hover:bg-[#1E1A24]/[0.05] dark:hover:bg-white/[0.07]'
            }`}
            title={isBoldActive ? 'Disable Bold' : 'Bold'}
          >
            <Bold className="w-[16px] h-[16px] stroke-[2.4]" />
          </button>

          {/* Italic */}
          <button
            type="button"
            onMouseDown={(e) => e.preventDefault()}
            onClick={handleItalicClick}
            aria-label="Make text italic"
            aria-pressed={isItalicActive}
            className={`shrink-0 w-[38px] h-[38px] rounded-[10px] flex items-center justify-center transition-colors cursor-pointer active:scale-95 ${
              isItalicActive
                ? 'bg-[var(--badge-bg)] text-[var(--accent-text)]'
                : 'text-[#3F3A4A] dark:text-[#DDD6EB] hover:bg-[#1E1A24]/[0.05] dark:hover:bg-white/[0.07]'
            }`}
            title={isItalicActive ? 'Disable Italic' : 'Italic'}
          >
            <Italic className="w-[16px] h-[16px] stroke-[2.1]" />
          </button>

          {/* Underline */}
          <button
            type="button"
            data-testid="underline-toolbar-btn"
            onMouseDown={(e) => e.preventDefault()}
            onClick={handleUnderlineClick}
            aria-label="Underline text"
            aria-pressed={isUnderlineActive}
            className={`shrink-0 w-[38px] h-[38px] rounded-[10px] flex items-center justify-center transition-colors cursor-pointer active:scale-95 ${
              isUnderlineActive
                ? 'bg-[var(--badge-bg)] text-[var(--accent-text)]'
                : 'text-[#3F3A4A] dark:text-[#DDD6EB] hover:bg-[#1E1A24]/[0.05] dark:hover:bg-white/[0.07]'
            }`}
            title={isUnderlineActive ? 'Disable Underline' : 'Underline'}
          >
            <Underline className="w-[16px] h-[16px] stroke-[2.1]" />
          </button>

          {/* Strikethrough */}
          <button
            type="button"
            data-testid="strikethrough-toolbar-btn"
            onMouseDown={(e) => e.preventDefault()}
            onClick={handleStrikethroughClick}
            aria-label="Strikethrough text"
            aria-pressed={isStrikethroughActive}
            className={`shrink-0 w-[38px] h-[38px] rounded-[10px] flex items-center justify-center transition-colors cursor-pointer active:scale-95 ${
              isStrikethroughActive
                ? 'bg-[var(--badge-bg)] text-[var(--accent-text)]'
                : 'text-[#3F3A4A] dark:text-[#DDD6EB] hover:bg-[#1E1A24]/[0.05] dark:hover:bg-white/[0.07]'
            }`}
            title={isStrikethroughActive ? 'Disable Strikethrough' : 'Strikethrough'}
          >
            <Strikethrough className="w-[16px] h-[16px] stroke-[2.1]" />
          </button>

          {/* H2 */}
          <button
            type="button"
            onMouseDown={(e) => e.preventDefault()}
            onClick={() => handleSelectSize('medium')}
            aria-label="Toggle H2 text size"
            aria-pressed={textSizeMode === 'medium'}
            className={`shrink-0 w-[38px] h-[38px] rounded-[10px] text-[12px] tracking-tight transition-colors cursor-pointer flex items-center justify-center active:scale-95 ${
              textSizeMode === 'medium'
                ? 'bg-[var(--badge-bg)] text-[var(--accent-text)] font-bold'
                : 'text-[#3F3A4A] dark:text-[#DDD6EB] font-semibold hover:bg-[#1E1A24]/[0.05] dark:hover:bg-white/[0.07]'
            }`}
            title="H2 Heading"
          >
            <span>H2</span>
          </button>

          {/* H1 */}
          <button
            type="button"
            onMouseDown={(e) => e.preventDefault()}
            onClick={() => handleSelectSize('large')}
            aria-label="Toggle H1 text size"
            aria-pressed={textSizeMode === 'large'}
            className={`shrink-0 w-[38px] h-[38px] rounded-[10px] text-[12px] tracking-tight transition-colors cursor-pointer flex items-center justify-center active:scale-95 ${
              textSizeMode === 'large'
                ? 'bg-[var(--badge-bg)] text-[var(--accent-text)] font-bold'
                : 'text-[#3F3A4A] dark:text-[#DDD6EB] font-semibold hover:bg-[#1E1A24]/[0.05] dark:hover:bg-white/[0.07]'
            }`}
            title="H1 Heading"
          >
            <span>H1</span>
          </button>

          {/* Text Highlight Button */}
          <button
            type="button"
            data-testid="highlight-toolbar-btn"
            onMouseDown={(e) => e.preventDefault()}
            onClick={() => {
              setShowAlignPopover(false);
              setShowHighlightPopover((prev) => !prev);
            }}
            aria-label="Text highlight color"
            aria-expanded={showHighlightPopover}
            className={`shrink-0 w-[38px] h-[38px] rounded-[10px] flex flex-col items-center justify-center gap-0.5 transition-colors cursor-pointer active:scale-95 ${
              showHighlightPopover || activeHighlightColor !== null
                ? 'bg-[var(--badge-bg)] text-[var(--accent-text)]'
                : 'text-[#3F3A4A] dark:text-[#DDD6EB] hover:bg-[#1E1A24]/[0.05] dark:hover:bg-white/[0.07]'
            }`}
            title="Highlight text"
          >
            <Highlighter className="w-[15px] h-[15px]" />
            <span
              className={`w-3.5 h-[3px] rounded-full ${
                activeHighlightColor
                  ? NOTE_HIGHLIGHT_COLORS.find((c) => c.id === activeHighlightColor)?.swatchClass.split(' ')[0] || 'bg-[#FDE047]'
                  : 'bg-[#1E1A24]/20 dark:bg-white/25'
              }`}
            />
          </button>

          {/* Subtle divider */}
          <div className="w-px h-4.5 bg-[#1E1A24]/10 dark:bg-white/10 mx-0.5 shrink-0" aria-hidden="true" />

          {/* Compact Text Alignment Trigger */}
          <button
            type="button"
            data-testid="align-toolbar-btn"
            onMouseDown={(e) => e.preventDefault()}
            onClick={() => {
              setShowHighlightPopover(false);
              setShowAlignPopover((prev) => !prev);
            }}
            aria-label="Text alignment"
            aria-expanded={showAlignPopover}
            className={`shrink-0 w-[38px] h-[38px] rounded-[10px] flex items-center justify-center transition-colors cursor-pointer active:scale-95 ${
              showAlignPopover || textAlignMode !== 'left'
                ? 'bg-[var(--badge-bg)] text-[var(--accent-text)]'
                : 'text-[#3F3A4A] dark:text-[#DDD6EB] hover:bg-[#1E1A24]/[0.05] dark:hover:bg-white/[0.07]'
            }`}
            title="Text alignment"
          >
            {textAlignMode === 'center' ? (
              <AlignCenter className="w-[16px] h-[16px]" />
            ) : textAlignMode === 'right' ? (
              <AlignRight className="w-[16px] h-[16px]" />
            ) : (
              <AlignLeft className="w-[16px] h-[16px]" />
            )}
          </button>

          {/* Subtle divider */}
          <div className="w-px h-4.5 bg-[#1E1A24]/10 dark:bg-white/10 mx-0.5 shrink-0" aria-hidden="true" />

          {/* Bullet List */}
          <button
            type="button"
            onMouseDown={(e) => e.preventDefault()}
            onClick={handleOutlineClick}
            aria-label="Toggle bullet list"
            aria-pressed={isBulletModeActive}
            className={`shrink-0 w-[38px] h-[38px] rounded-[10px] flex items-center justify-center transition-colors cursor-pointer active:scale-95 ${
              isBulletModeActive
                ? 'bg-[var(--badge-bg)] text-[var(--accent-text)]'
                : 'text-[#3F3A4A] dark:text-[#DDD6EB] hover:bg-[#1E1A24]/[0.05] dark:hover:bg-white/[0.07]'
            }`}
            title={isBulletModeActive ? 'Disable Bullet List' : 'Bullet List'}
          >
            <List className="w-[17px] h-[17px]" />
          </button>

          {/* Numbered List */}
          <button
            type="button"
            data-testid="numbered-list-toolbar-btn"
            onMouseDown={(e) => e.preventDefault()}
            onClick={handleNumberedClick}
            aria-label="Toggle numbered list"
            aria-pressed={isNumberedModeActive}
            className={`shrink-0 w-[38px] h-[38px] rounded-[10px] flex items-center justify-center transition-colors cursor-pointer active:scale-95 ${
              isNumberedModeActive
                ? 'bg-[var(--badge-bg)] text-[var(--accent-text)]'
                : 'text-[#3F3A4A] dark:text-[#DDD6EB] hover:bg-[#1E1A24]/[0.05] dark:hover:bg-white/[0.07]'
            }`}
            title={isNumberedModeActive ? 'Disable Numbered List' : 'Numbered List'}
          >
            <ListOrdered className="w-[17px] h-[17px]" />
          </button>

          {/* Checklist */}
          <button
            type="button"
            onMouseDown={(e) => e.preventDefault()}
            onClick={handleChecklistClick}
            aria-label="Toggle inline checklist"
            aria-pressed={isCurrentLineChecklist}
            className={`shrink-0 w-[38px] h-[38px] rounded-[10px] flex items-center justify-center transition-colors cursor-pointer active:scale-95 ${
              isCurrentLineChecklist
                ? 'bg-[var(--badge-bg)] text-[var(--accent-text)]'
                : 'text-[#3F3A4A] dark:text-[#DDD6EB] hover:bg-[#1E1A24]/[0.05] dark:hover:bg-white/[0.07]'
            }`}
            title={isCurrentLineChecklist ? 'Disable Checkbox' : 'Checklist'}
          >
            <CheckSquare className="w-[16px] h-[16px]" />
          </button>

          {/* Insert Image */}
          <button
            type="button"
            onMouseDown={(e) => e.preventDefault()}
            onClick={handleInsertImageClick}
            aria-label="Insert image from gallery"
            className="shrink-0 w-[38px] h-[38px] rounded-[10px] text-[#3F3A4A] dark:text-[#DDD6EB] hover:bg-[#1E1A24]/[0.05] dark:hover:bg-white/[0.07] flex items-center justify-center transition-colors cursor-pointer active:scale-95"
            title="Insert Image"
          >
            <ImageIcon className="w-[16px] h-[16px]" />
          </button>

          {/* Handwriting Paintbrush Toggle */}
          {paintbrushState.visible && (
            <button
              type="button"
              data-testid="handwriting-paintbrush-btn"
              data-stylus-state="ready"
              onMouseDown={(e) => e.preventDefault()}
              onClick={handleTogglePaintbrush}
              aria-label="Switch to handwriting mode"
              className="shrink-0 w-[38px] h-[38px] rounded-[10px] flex items-center justify-center transition-colors bg-[var(--badge-bg)] text-[var(--accent-text)] hover:brightness-95 cursor-pointer active:scale-95"
              title="Handwriting Mode (Finger & Stylus)"
            >
              <Paintbrush className="w-[16px] h-[16px]" />
            </button>
          )}
        </div>
      </div>
      </div>
      )}
    </motion.div>
  );
};
