export const UNCHECKED_PREFIX = '☐ ';
export const CHECKED_PREFIX = '☑ ';
export const BULLET_PREFIX = '• ';

export interface LineBounds {
  lineIndex: number;
  lineStart: number;
  lineEnd: number;
  lineText: string;
  hasCheckbox: boolean;
  isChecked: boolean;
  hasBullet: boolean;
  /**
   * The index where user-editable text begins on this line (position 0 of line content).
   * When a checkbox and/or bullet occupy the prefix slots, contentStart is after them.
   */
  contentStart: number;
}

/**
 * Returns metadata for the line containing the given character offset.
 * Supports simultaneous checkbox (`☐ ` / `☑ `) and bullet (`• `) prefixes on the same line.
 */
export function getLineBoundsAtOffset(text: string, offset: number): LineBounds {
  const safeOffset = Math.max(0, Math.min(offset, text.length));
  const prevNewline = safeOffset === 0 ? -1 : text.lastIndexOf('\n', safeOffset - 1);
  const lineStart = prevNewline === -1 ? 0 : prevNewline + 1;
  const nextNewline = text.indexOf('\n', lineStart);
  const lineEnd = nextNewline === -1 ? text.length : nextNewline;
  const lineText = text.slice(lineStart, lineEnd);

  const isUnchecked =
    lineText.startsWith(UNCHECKED_PREFIX) ||
    lineText.startsWith(`${BULLET_PREFIX}${UNCHECKED_PREFIX}`);
  const isChecked =
    lineText.startsWith(CHECKED_PREFIX) ||
    lineText.startsWith(`${BULLET_PREFIX}${CHECKED_PREFIX}`);
  const hasCheckbox = isUnchecked || isChecked;

  const hasBullet =
    lineText.startsWith(BULLET_PREFIX) ||
    (hasCheckbox && lineText.slice(2).startsWith(BULLET_PREFIX));

  const prefixLen = (hasCheckbox ? 2 : 0) + (hasBullet ? 2 : 0);

  let lineIndex = 0;
  for (let i = 0; i < lineStart; i++) {
    if (text[i] === '\n') lineIndex++;
  }

  return {
    lineIndex,
    lineStart,
    lineEnd,
    lineText,
    hasCheckbox,
    isChecked,
    hasBullet,
    contentStart: lineStart + prefixLen,
  };
}

/**
 * Strips any leading checkbox (`☐ ` / `☑ `) and/or bullet (`• `) prefixes from a line string
 * and returns its normalized components.
 */
function parseLinePrefixes(line: string): {
  hasCheckbox: boolean;
  checkboxPrefix: string;
  hasBullet: boolean;
  cleanBody: string;
} {
  let rem = line;
  let hasCheckbox = false;
  let checkboxPrefix = UNCHECKED_PREFIX;
  let hasBullet = false;

  for (let i = 0; i < 2; i++) {
    if (!hasCheckbox && (rem.startsWith(UNCHECKED_PREFIX) || rem.startsWith(CHECKED_PREFIX))) {
      hasCheckbox = true;
      checkboxPrefix = rem.slice(0, 2);
      rem = rem.slice(2);
    } else if (!hasCheckbox && (rem.startsWith('☐') || rem.startsWith('☑'))) {
      hasCheckbox = true;
      checkboxPrefix = rem.startsWith('☑') ? CHECKED_PREFIX : UNCHECKED_PREFIX;
      rem = rem.slice(1).replace(/^ /, '');
    } else if (!hasBullet && rem.startsWith(BULLET_PREFIX)) {
      hasBullet = true;
      rem = rem.slice(2);
    } else if (!hasBullet && rem.startsWith('•')) {
      hasBullet = true;
      rem = rem.slice(1).replace(/^ /, '');
    }
  }

  return { hasCheckbox, checkboxPrefix, hasBullet, cleanBody: rem };
}

/**
 * Enforces the -1 checkbox rule on a specific line while coexisting cleanly with bullet lists:
 * - If the line already has a checkbox (`☐ ` or `☑ `), disables (removes) the checkbox from that line
 *   even if a bullet list (`• `) is also on the same line (preserving the bullet).
 * - If the line does not have a checkbox, places `☐ ` in the dedicated -1 prefix slot at the start of the line
 *   (preserving any existing bullet `• ` right after the checkbox).
 */
export function toggleLineCheckboxAtCursor(
  text: string,
  selectionStart: number,
  selectionEnd: number = selectionStart
): {
  text: string;
  selectionStart: number;
  selectionEnd: number;
  checkboxEnabledOnLine: boolean;
} {
  const safeStart = Math.max(0, Math.min(selectionStart, text.length));
  const safeEnd = Math.max(safeStart, Math.min(selectionEnd, text.length));

  const firstLine = getLineBoundsAtOffset(text, safeStart);

  // Single-line cursor or selection within one line
  if (safeStart === safeEnd || getLineBoundsAtOffset(text, safeEnd).lineStart === firstLine.lineStart) {
    const parsed = parseLinePrefixes(firstLine.lineText);
    if (parsed.hasCheckbox) {
      // Disable (remove) checkbox on this specific line, keeping bullet if present
      const rebuiltLine = (parsed.hasBullet ? BULLET_PREFIX : '') + parsed.cleanBody;
      const newText =
        text.slice(0, firstLine.lineStart) +
        rebuiltLine +
        text.slice(firstLine.lineEnd);
      const minCursor = firstLine.lineStart + (parsed.hasBullet ? 2 : 0);
      const newStart = Math.max(minCursor, safeStart - 2);
      const newEnd = Math.max(minCursor, safeEnd - 2);
      return {
        text: newText,
        selectionStart: Math.min(newStart, newText.length),
        selectionEnd: Math.min(newEnd, newText.length),
        checkboxEnabledOnLine: false,
      };
    } else {
      // Enable checkbox in the -1 prefix slot of this line, keeping bullet if present
      const rebuiltLine =
        UNCHECKED_PREFIX + (parsed.hasBullet ? BULLET_PREFIX : '') + parsed.cleanBody;
      const newText =
        text.slice(0, firstLine.lineStart) +
        rebuiltLine +
        text.slice(firstLine.lineEnd);
      const minCursor = firstLine.lineStart + 2 + (parsed.hasBullet ? 2 : 0);
      const delta = rebuiltLine.length - firstLine.lineText.length;
      return {
        text: newText,
        selectionStart: Math.max(minCursor, safeStart + delta),
        selectionEnd: Math.max(minCursor, safeEnd + delta),
        checkboxEnabledOnLine: true,
      };
    }
  }

  // Multi-line selection: toggle all selected lines based on the first line's state
  const shouldDisable = firstLine.hasCheckbox;
  const lines = text.split('\n');
  let charPos = 0;
  let newStart = safeStart;
  let newEnd = safeEnd;

  const updatedLines = lines.map((line) => {
    const lStart = charPos;
    const lEnd = charPos + line.length;
    charPos = lEnd + 1;

    const overlaps = lEnd >= safeStart && lStart <= safeEnd;
    if (!overlaps) return line;

    const parsed = parseLinePrefixes(line);
    if (shouldDisable && parsed.hasCheckbox) {
      if (lStart < safeStart) newStart = Math.max(lStart, newStart - 2);
      newEnd = Math.max(newStart, newEnd - 2);
      return (parsed.hasBullet ? BULLET_PREFIX : '') + parsed.cleanBody;
    } else if (!shouldDisable && !parsed.hasCheckbox) {
      const rebuilt = UNCHECKED_PREFIX + (parsed.hasBullet ? BULLET_PREFIX : '') + parsed.cleanBody;
      const diff = rebuilt.length - line.length;
      if (lStart <= safeStart) newStart += diff;
      newEnd += diff;
      return rebuilt;
    }
    return line;
  });

  const resultText = updatedLines.join('\n');
  return {
    text: resultText,
    selectionStart: Math.max(0, Math.min(newStart, resultText.length)),
    selectionEnd: Math.max(0, Math.min(newEnd, resultText.length)),
    checkboxEnabledOnLine: !shouldDisable,
  };
}

/**
 * Toggles bullet list (`• `) on the current line while preserving any checkbox on the same line.
 */
export function toggleLineBulletAtCursor(
  text: string,
  selectionStart: number,
  selectionEnd: number = selectionStart
): {
  text: string;
  selectionStart: number;
  selectionEnd: number;
  bulletEnabledOnLine: boolean;
} {
  const safeStart = Math.max(0, Math.min(selectionStart, text.length));
  const safeEnd = Math.max(safeStart, Math.min(selectionEnd, text.length));
  const firstLine = getLineBoundsAtOffset(text, safeStart);
  const parsed = parseLinePrefixes(firstLine.lineText);

  if (parsed.hasBullet) {
    // Disable bullet on this line, keeping checkbox if present
    const rebuiltLine =
      (parsed.hasCheckbox ? parsed.checkboxPrefix : '') + parsed.cleanBody;
    const newText =
      text.slice(0, firstLine.lineStart) +
      rebuiltLine +
      text.slice(firstLine.lineEnd);
    const minCursor = firstLine.lineStart + (parsed.hasCheckbox ? 2 : 0);
    return {
      text: newText,
      selectionStart: Math.min(Math.max(minCursor, safeStart - 2), newText.length),
      selectionEnd: Math.min(Math.max(minCursor, safeEnd - 2), newText.length),
      bulletEnabledOnLine: false,
    };
  } else {
    // Enable bullet on this line, keeping checkbox in front if present
    const rebuiltLine =
      (parsed.hasCheckbox ? parsed.checkboxPrefix : '') +
      BULLET_PREFIX +
      parsed.cleanBody;
    const newText =
      text.slice(0, firstLine.lineStart) +
      rebuiltLine +
      text.slice(firstLine.lineEnd);
    const minCursor = firstLine.lineStart + (parsed.hasCheckbox ? 2 : 0) + 2;
    const delta = rebuiltLine.length - firstLine.lineText.length;
    return {
      text: newText,
      selectionStart: Math.max(minCursor, safeStart + delta),
      selectionEnd: Math.max(minCursor, safeEnd + delta),
      bulletEnabledOnLine: true,
    };
  }
}

/**
 * Handles pressing Enter / Send when bullet list and/or checkbox mode is active.
 * Never deletes the bullet or checkbox on an empty line; continues active modes on every new line
 * until the user explicitly disables the button.
 */
export function handleEnterKeyWithActiveModes(
  text: string,
  cursorOffset: number,
  isCheckboxActive: boolean,
  isBulletActive: boolean
): {
  text: string;
  cursorOffset: number;
} {
  const safeCursor = Math.max(0, Math.min(cursorOffset, text.length));
  const continuationPrefix =
    (isCheckboxActive ? UNCHECKED_PREFIX : '') +
    (isBulletActive ? BULLET_PREFIX : '');
  const inserted = `\n${continuationPrefix}`;
  const newText = text.slice(0, safeCursor) + inserted + text.slice(safeCursor);
  return {
    text: newText,
    cursorOffset: safeCursor + inserted.length,
  };
}

/**
 * Clamps cursor selection so it can never enter the -1 prefix slot (before the checkbox/bullet)
 * on any line that has a checkbox or bullet enabled.
 */
export function clampSelectionToMinusOneRule(
  text: string,
  selectionStart: number,
  selectionEnd: number = selectionStart
): { selectionStart: number; selectionEnd: number } {
  const clampPoint = (offset: number): number => {
    const bounds = getLineBoundsAtOffset(text, offset);
    if ((bounds.hasCheckbox || bounds.hasBullet) && offset < bounds.contentStart) {
      return bounds.contentStart;
    }
    return Math.max(0, Math.min(offset, text.length));
  };

  return {
    selectionStart: clampPoint(selectionStart),
    selectionEnd: clampPoint(selectionEnd),
  };
}

/**
 * Toggles the checked/unchecked state (`☐ ` <-> `☑ `) of the checkbox on the line at `offset`.
 */
export function toggleCheckboxCheckedStateAtOffset(
  text: string,
  offset: number
): { text: string; toggled: boolean; isChecked: boolean } {
  const bounds = getLineBoundsAtOffset(text, offset);
  if (!bounds.hasCheckbox) {
    return { text, toggled: false, isChecked: false };
  }
  const nextPrefix = bounds.isChecked ? UNCHECKED_PREFIX : CHECKED_PREFIX;
  const newText =
    text.slice(0, bounds.lineStart) +
    nextPrefix +
    text.slice(bounds.lineStart + 2);
  return {
    text: newText,
    toggled: true,
    isChecked: !bounds.isChecked,
  };
}

/**
 * Computes layout span & alignment properties when changing note view format.
 * In Masonry Grid view (isGridView = true), the first note stays the same single-column size
 * as every other note so notes sit side by side without stretching.
 * When Single-Column view (isGridView = false) is enabled, the first note expands widely
 * horizontally and every subsequent note aligns according to the first note.
 */
export function getNoteViewFormatAlignment(
  index: number,
  _totalNotes: number,
  isGridView: boolean
): {
  isFirstNote: boolean;
  spansFullHorizontalWidth: boolean;
  alignsToFirstNoteBounds: boolean;
} {
  const isFirstNote = index === 0;
  const spansFullHorizontalWidth = !isGridView;
  return {
    isFirstNote,
    spansFullHorizontalWidth,
    alignsToFirstNoteBounds: !isGridView,
  };
}

/**
 * Extracts the monotonic GitHub Actions CI run_number from a release tag or release notes body.
 */
export function extractReleaseRunNumber(tag: string, body: string = ''): number | null {
  const bodyMatch = body.match(/\(#(\d+)\)/);
  if (bodyMatch && bodyMatch[1]) {
    const parsed = Number(bodyMatch[1]);
    if (Number.isFinite(parsed) && parsed > 0) return parsed;
  }
  const cleanTag = tag.trim().replace(/^[vV]/, '');
  const parts = cleanTag.split(/[^0-9]+/).filter(Boolean).map(Number);
  if (parts.length >= 3 && parts[2] > 0) {
    return parts[2];
  }
  return null;
}

/**
 * Compares remote vs local release versions and CI run numbers.
 * Handles both standard semantic versions (e.g. 1.3.30 vs 1.3.29) and CI build numbers
 * when release tag prefixes transition (e.g. v1.2.29 vs 1.3.28).
 */
export function compareReleaseVersions(
  remoteVer: string,
  localVer: string,
  remoteRunNumber?: number | null,
  localBuildCode?: number | null
): number {
  if (
    typeof remoteRunNumber === 'number' &&
    remoteRunNumber > 0 &&
    typeof localBuildCode === 'number' &&
    localBuildCode > 100
  ) {
    const remoteCode = 100 + remoteRunNumber;
    if (remoteCode !== localBuildCode) {
      return remoteCode > localBuildCode ? 1 : -1;
    }
  }

  const cleanR = remoteVer.trim().replace(/^[vV]/, '');
  const cleanL = localVer.trim().replace(/^[vV]/, '');
  const rParts = cleanR.split(/[^0-9]+/).filter(Boolean).map(Number);
  const lParts = cleanL.split(/[^0-9]+/).filter(Boolean).map(Number);

  if (
    rParts.length >= 3 &&
    lParts.length >= 3 &&
    rParts[0] === lParts[0] &&
    rParts[1] === lParts[1] &&
    rParts[2] > 0 &&
    lParts[2] > 0 &&
    rParts[2] !== lParts[2]
  ) {
    return rParts[2] > lParts[2] ? 1 : -1;
  }

  const len = Math.max(rParts.length, lParts.length);
  for (let i = 0; i < len; i++) {
    const r = rParts[i] || 0;
    const l = lParts[i] || 0;
    if (r !== l) return r > l ? 1 : -1;
  }
  return 0;
}

export const PRIVATE_EXTERNAL_FILE_PREFIX = 'aurora_ext_private_file_';
export const TEMP_CACHE_FILE_PREFIX = 'aurora_temp_cache_file_';
export const ENC_STORAGE_PREFIX = 'ENCv1:';
const STORAGE_CIPHER_KEY = 'aurora-keystore-aes256-gcm-v1';

/**
 * Computes live word and letter counts strictly from the note body (plain text or HTML),
 * excluding the note title.
 * Strips HTML tags, zero-width spaces, and inline checkbox/bullet prefixes (`☐ `, `☑ `, `• `).
 */
export function computeWordAndLetterCounts(
  _title: string,
  bodyTextOrHtml: string
): { words: number; letters: number } {
  const cleanBody = (bodyTextOrHtml || '')
    .replace(/<img\b[^>]*>/gi, ' ')
    .replace(/<[^>]*>/g, ' ')
    .replace(/&nbsp;/gi, ' ')
    .replace(/\u200B/g, '')
    .replace(/[☐☑•]/g, ' ')
    .trim();

  if (!cleanBody) {
    return { words: 0, letters: 0 };
  }

  const tokens = cleanBody.split(/\s+/).filter(Boolean);
  const words = tokens.filter((tok) => /[\p{L}\p{N}]/u.test(tok)).length;
  const letters = Array.from(cleanBody).filter((ch) => !/\s/.test(ch)).length;

  return { words, letters };
}

/**
 * Deterministic reversible cipher wrapper (`ENCv1:`) for Room / local storage encryption state.
 */
export function encryptStoragePayload(plainText: string): string {
  if (!plainText || plainText.startsWith(ENC_STORAGE_PREFIX)) return plainText;
  const bytes = new TextEncoder().encode(plainText);
  const keyBytes = new TextEncoder().encode(STORAGE_CIPHER_KEY);
  const out = new Uint8Array(bytes.length);
  for (let i = 0; i < bytes.length; i++) {
    out[i] = bytes[i] ^ keyBytes[i % keyBytes.length] ^ ((i * 31) & 0xff);
  }
  let binary = '';
  for (let i = 0; i < out.length; i++) {
    binary += String.fromCharCode(out[i]);
  }
  const b64 =
    typeof btoa === 'function'
      ? btoa(binary)
      : Buffer.from(out).toString('base64');
  return `${ENC_STORAGE_PREFIX}${b64}`;
}

export function decryptStoragePayload(payload: string): string {
  if (!payload || !payload.startsWith(ENC_STORAGE_PREFIX)) return payload;
  try {
    const rawB64 = payload.slice(ENC_STORAGE_PREFIX.length);
    let cipherBytes: Uint8Array;
    if (typeof atob === 'function') {
      const bin = atob(rawB64);
      cipherBytes = new Uint8Array(bin.length);
      for (let i = 0; i < bin.length; i++) {
        cipherBytes[i] = bin.charCodeAt(i);
      }
    } else {
      cipherBytes = new Uint8Array(Buffer.from(rawB64, 'base64'));
    }
    const keyBytes = new TextEncoder().encode(STORAGE_CIPHER_KEY);
    const plainBytes = new Uint8Array(cipherBytes.length);
    for (let i = 0; i < cipherBytes.length; i++) {
      plainBytes[i] = cipherBytes[i] ^ keyBytes[i % keyBytes.length] ^ ((i * 31) & 0xff);
    }
    return new TextDecoder().decode(plainBytes);
  } catch {
    return payload;
  }
}

/**
 * Scans private external storage entries for orphaned note files (whose note ID is no longer
 * in `validNoteIds`), empty/corrupted 0-byte entries, and temporary `.tmp` / cache files.
 */
export function cleanupOrphanedPrivateStorageEntries(
  storageEntries: Record<string, string>,
  validNoteIds: string[]
): {
  cleanedKeys: string[];
  orphanedRemoved: number;
  tempRemoved: number;
  remainingFileCount: number;
  freedBytes: number;
} {
  const validSet = new Set(validNoteIds.map((id) => id.replace(/[^a-zA-Z0-9_-]/g, '_')));
  const cleanedKeys: string[] = [];
  let orphanedRemoved = 0;
  let tempRemoved = 0;
  let remainingFileCount = 0;
  let freedBytes = 0;

  for (const [key, value] of Object.entries(storageEntries)) {
    if (key.startsWith(TEMP_CACHE_FILE_PREFIX) || key.endsWith('.tmp')) {
      cleanedKeys.push(key);
      tempRemoved++;
      freedBytes += (value || '').length;
      continue;
    }

    if (key.startsWith(PRIVATE_EXTERNAL_FILE_PREFIX)) {
      const extractedId = key
        .slice(PRIVATE_EXTERNAL_FILE_PREFIX.length)
        .replace(/\.json$/, '');
      const isEmptyOrCorrupted = !value || value.trim().length === 0;
      const isOrphaned = !validSet.has(extractedId);

      if (isEmptyOrCorrupted || isOrphaned) {
        cleanedKeys.push(key);
        orphanedRemoved++;
        freedBytes += (value || '').length;
      } else {
        remainingFileCount++;
      }
    }
  }

  return {
    cleanedKeys,
    orphanedRemoved,
    tempRemoved,
    remainingFileCount,
    freedBytes,
  };
}

export type EditorEditGroupKind = 'word-insert' | 'word-delete' | 'atomic';

export interface EditorEditGroup {
  field: string;
  kind: EditorEditGroupKind;
  rangeStart: number;
  rangeEnd: number;
}

export interface TextEditDiff {
  editStart: number;
  deleted: string;
  inserted: string;
}

export function diffPlainTextEdit(oldText: string, newText: string): TextEditDiff {
  const minLen = Math.min(oldText.length, newText.length);
  let prefixLen = 0;
  while (prefixLen < minLen && oldText.charCodeAt(prefixLen) === newText.charCodeAt(prefixLen)) {
    prefixLen++;
  }
  let suffixLen = 0;
  const maxSuffix = minLen - prefixLen;
  while (
    suffixLen < maxSuffix &&
    oldText.charCodeAt(oldText.length - 1 - suffixLen) ===
      newText.charCodeAt(newText.length - 1 - suffixLen)
  ) {
    suffixLen++;
  }
  return {
    editStart: prefixLen,
    deleted: oldText.slice(prefixLen, oldText.length - suffixLen),
    inserted: newText.slice(prefixLen, newText.length - suffixLen),
  };
}

export function isWordCharacter(str: string): boolean {
  if (!str) return false;
  return /^[\p{L}\p{N}\p{M}]+$/u.test(str);
}

/**
 * Evaluates how a plain-text edit should be grouped in the undo/redo stack:
 * - Typing a whole word continuously (letters/digits) coalesces into one undo step so Undo deletes the whole word.
 * - Pasting (or any multi-character bulk insert) is always an isolated atomic step so Undo erases only the pasted item.
 * - Spaces, dots, question marks, punctuation, symbols, and newlines always start a separate undo step so Undo
 *   removes them first and the word behind them next.
 */
export function evaluateTextEditGrouping(params: {
  oldText: string;
  newText: string;
  field: string;
  prevGroup: EditorEditGroup | null;
  isPaste?: boolean;
  forceNewEntry?: boolean;
}): {
  shouldCoalesce: boolean;
  nextGroup: EditorEditGroup;
} {
  const { oldText, newText, field, prevGroup, isPaste = false, forceNewEntry = false } = params;
  const { editStart, deleted, inserted } = diffPlainTextEdit(oldText, newText);
  const editEndAfter = editStart + inserted.length;

  if (isPaste || forceNewEntry) {
    return {
      shouldCoalesce: false,
      nextGroup: {
        field,
        kind: 'atomic',
        rangeStart: editStart,
        rangeEnd: editEndAfter,
      },
    };
  }

  // Pure insertion
  if (deleted.length === 0 && inserted.length > 0) {
    // Multi-character insert (e.g. paste/drop/swipe/suggestion): standalone atomic step
    if (inserted.length > 1) {
      return {
        shouldCoalesce: false,
        nextGroup: {
          field,
          kind: 'atomic',
          rangeStart: editStart,
          rangeEnd: editEndAfter,
        },
      };
    }

    // Single word character: coalesce with contiguous word typing in the same field
    if (isWordCharacter(inserted)) {
      const canCoalesce =
        prevGroup !== null &&
        prevGroup.field === field &&
        prevGroup.kind === 'word-insert' &&
        editStart === prevGroup.rangeEnd;

      if (canCoalesce) {
        return {
          shouldCoalesce: true,
          nextGroup: {
            field,
            kind: 'word-insert',
            rangeStart: prevGroup.rangeStart,
            rangeEnd: editEndAfter,
          },
        };
      }

      return {
        shouldCoalesce: false,
        nextGroup: {
          field,
          kind: 'word-insert',
          rangeStart: editStart,
          rangeEnd: editEndAfter,
        },
      };
    }

    // Space, dot, question mark, punctuation, newline, etc. -> discrete step
    return {
      shouldCoalesce: false,
      nextGroup: {
        field,
        kind: 'atomic',
        rangeStart: editStart,
        rangeEnd: editEndAfter,
      },
    };
  }

  // Pure deletion
  if (inserted.length === 0 && deleted.length > 0) {
    if (deleted.length > 1) {
      return {
        shouldCoalesce: false,
        nextGroup: {
          field,
          kind: 'atomic',
          rangeStart: editStart,
          rangeEnd: editStart,
        },
      };
    }

    if (isWordCharacter(deleted)) {
      const canCoalesce =
        prevGroup !== null &&
        prevGroup.field === field &&
        prevGroup.kind === 'word-delete' &&
        (editStart + deleted.length === prevGroup.rangeStart || editStart === prevGroup.rangeStart);

      if (canCoalesce) {
        return {
          shouldCoalesce: true,
          nextGroup: {
            field,
            kind: 'word-delete',
            rangeStart: editStart,
            rangeEnd: editStart,
          },
        };
      }

      return {
        shouldCoalesce: false,
        nextGroup: {
          field,
          kind: 'word-delete',
          rangeStart: editStart,
          rangeEnd: editStart,
        },
      };
    }

    // Deleting space, punctuation, newline -> discrete step
    return {
      shouldCoalesce: false,
      nextGroup: {
        field,
        kind: 'atomic',
        rangeStart: editStart,
        rangeEnd: editStart,
      },
    };
  }

  // Replacement inside an active word (e.g. IME composition/autocorrect refining letters)
  if (
    prevGroup !== null &&
    prevGroup.field === field &&
    prevGroup.kind === 'word-insert' &&
    editStart >= prevGroup.rangeStart &&
    editStart + deleted.length <= prevGroup.rangeEnd &&
    isWordCharacter(inserted)
  ) {
    const delta = inserted.length - deleted.length;
    return {
      shouldCoalesce: true,
      nextGroup: {
        field,
        kind: 'word-insert',
        rangeStart: prevGroup.rangeStart,
        rangeEnd: prevGroup.rangeEnd + delta,
      },
    };
  }

  return {
    shouldCoalesce: false,
    nextGroup: {
      field,
      kind: 'atomic',
      rangeStart: editStart,
      rangeEnd: editEndAfter,
    },
  };
}

export interface EditorHistoryState<T> {
  past: T[];
  present: T;
  future: T[];
  lastPushTimestamp: number;
  maxDepth: number;
  lastEditGroup?: EditorEditGroup | null;
}

export function createEditorHistory<T>(
  initial: T,
  maxDepth: number = 500
): EditorHistoryState<T> {
  return {
    past: [],
    present: initial,
    future: [],
    lastPushTimestamp: 0,
    maxDepth: Math.max(1, maxDepth),
    lastEditGroup: null,
  };
}

export function breakEditorHistoryGroup<T>(
  history: EditorHistoryState<T>
): EditorHistoryState<T> {
  if (!history.lastEditGroup) return history;
  return {
    ...history,
    lastEditGroup: null,
  };
}

export function pushEditorHistory<T>(
  history: EditorHistoryState<T>,
  nextSnapshot: T,
  options: {
    now?: number;
    coalesceMs?: number;
    forceNewEntry?: boolean;
    isEqual?: (a: T, b: T) => boolean;
    textEdit?: {
      oldText: string;
      newText: string;
      field: string;
      isPaste?: boolean;
    };
  } = {}
): EditorHistoryState<T> {
  const {
    now = Date.now(),
    coalesceMs = 0,
    forceNewEntry = false,
    isEqual = (a, b) => a === b,
    textEdit,
  } = options;

  if (isEqual(history.present, nextSnapshot)) {
    return history;
  }

  if (textEdit) {
    const { shouldCoalesce, nextGroup } = evaluateTextEditGrouping({
      oldText: textEdit.oldText,
      newText: textEdit.newText,
      field: textEdit.field,
      prevGroup: history.future.length === 0 ? (history.lastEditGroup ?? null) : null,
      isPaste: textEdit.isPaste,
      forceNewEntry,
    });

    if (shouldCoalesce && history.past.length > 0 && history.future.length === 0) {
      return {
        ...history,
        present: nextSnapshot,
        lastPushTimestamp: now,
        lastEditGroup: nextGroup,
      };
    }

    const nextPast = [...history.past, history.present];
    const trimmedPast =
      nextPast.length > history.maxDepth
        ? nextPast.slice(nextPast.length - history.maxDepth)
        : nextPast;

    return {
      ...history,
      past: trimmedPast,
      present: nextSnapshot,
      future: [],
      lastPushTimestamp: now,
      lastEditGroup: nextGroup,
    };
  }

  // Legacy path when no textEdit metadata is supplied
  const canCoalesce =
    coalesceMs > 0 &&
    !forceNewEntry &&
    history.past.length > 0 &&
    history.future.length === 0 &&
    history.lastPushTimestamp > 0 &&
    now - history.lastPushTimestamp <= coalesceMs;

  if (canCoalesce) {
    return {
      ...history,
      present: nextSnapshot,
      lastPushTimestamp: now,
      lastEditGroup: null,
    };
  }

  const nextPast = [...history.past, history.present];
  const trimmedPast =
    nextPast.length > history.maxDepth
      ? nextPast.slice(nextPast.length - history.maxDepth)
      : nextPast;

  return {
    ...history,
    past: trimmedPast,
    present: nextSnapshot,
    future: [],
    lastPushTimestamp: now,
    lastEditGroup: null,
  };
}

export function replacePresentEditorHistory<T>(
  history: EditorHistoryState<T>,
  updatedPresent: T
): EditorHistoryState<T> {
  return {
    ...history,
    present: updatedPresent,
  };
}

export function undoEditorHistory<T>(
  history: EditorHistoryState<T>
): EditorHistoryState<T> {
  if (history.past.length === 0) return history;
  const previous = history.past[history.past.length - 1];
  const nextPast = history.past.slice(0, -1);
  return {
    ...history,
    past: nextPast,
    present: previous,
    future: [history.present, ...history.future],
    lastPushTimestamp: 0,
    lastEditGroup: null,
  };
}

export function redoEditorHistory<T>(
  history: EditorHistoryState<T>
): EditorHistoryState<T> {
  if (history.future.length === 0) return history;
  const [next, ...restFuture] = history.future;
  return {
    ...history,
    past: [...history.past, history.present],
    present: next,
    future: restFuture,
    lastPushTimestamp: 0,
    lastEditGroup: null,
  };
}

export function canUndoEditorHistory<T>(history: EditorHistoryState<T>): boolean {
  return history.past.length > 0;
}

export function canRedoEditorHistory<T>(history: EditorHistoryState<T>): boolean {
  return history.future.length > 0;
}

/**
 * Normalizes CRLF (`\r\n`) and lone CR (`\r`) line endings into single `\n` newlines
 * while adjusting the cursor offset so pressing Enter never produces two rows.
 */
export function normalizeLineEndingsWithCursor(
  text: string,
  cursorOffset: number
): { text: string; cursorOffset: number } {
  const safeCursor = Math.max(0, Math.min(cursorOffset, text.length));
  if (!text.includes('\r')) {
    return { text, cursorOffset: safeCursor };
  }
  let out = '';
  let nextCursor = safeCursor;
  for (let i = 0; i < text.length; i++) {
    const ch = text[i];
    if (ch === '\r') {
      if (i + 1 < text.length && text[i + 1] === '\n') {
        if (i < safeCursor) {
          nextCursor -= 1;
        }
        continue;
      }
      out += '\n';
    } else {
      out += ch;
    }
  }
  return {
    text: out,
    cursorOffset: Math.max(0, Math.min(nextCursor, out.length)),
  };
}

export interface DropGlowRippleSample {
  intensity: number;
  waveOffsetPx: number;
  scaleBoost: number;
  cornerWeights: {
    topLeft: number;
    topRight: number;
    bottomLeft: number;
    bottomRight: number;
  };
}

/**
 * Computes the luminous corner glow intensity and nearby-note sympathetic wave
 * at `elapsedMs` after dropping a note card.
 */
export function computeDropGlowRipple(
  elapsedMs: number,
  durationMs: number,
  isDroppedCard: boolean,
  dxFromDropped: number,
  dyFromDropped: number,
  maxRadiusPx: number
): DropGlowRippleSample {
  const zero: DropGlowRippleSample = {
    intensity: 0,
    waveOffsetPx: 0,
    scaleBoost: 0,
    cornerWeights: { topLeft: 0, topRight: 0, bottomLeft: 0, bottomRight: 0 },
  };
  if (durationMs <= 0 || elapsedMs < 0 || elapsedMs >= durationMs) {
    return zero;
  }

  if (isDroppedCard) {
    const t = Math.min(1, Math.max(0, elapsedMs / durationMs));
    // Fast luminous bloom peaking as the card lands (~22% of duration), then silky fade-out
    const rise = Math.min(1, t / 0.22);
    const fall = t <= 0.22 ? 1 : Math.pow(1 - (t - 0.22) / 0.78, 1.75);
    const intensity = Math.max(0, Math.min(1, rise * fall));
    return {
      intensity,
      waveOffsetPx: 0,
      scaleBoost: 0,
      cornerWeights: {
        topLeft: 1,
        topRight: 1,
        bottomLeft: 1,
        bottomRight: 1,
      },
    };
  }

  const safeRadius = Math.max(1, maxRadiusPx);
  const dist = Math.hypot(dxFromDropped, dyFromDropped);
  if (dist >= safeRadius) return zero;

  const proximity = Math.pow(1 - dist / safeRadius, 1.2);
  const waveDelayMs = (dist / safeRadius) * Math.min(150, durationMs * 0.22);
  const localDuration = Math.max(1, durationMs - waveDelayMs);
  const localElapsed = elapsedMs - waveDelayMs;
  if (localElapsed <= 0 || localElapsed >= localDuration) return zero;

  const localT = localElapsed / localDuration;
  const wave = Math.sin(localT * Math.PI) * Math.pow(1 - localT, 0.45);
  const intensity = Math.max(0, Math.min(1, wave * proximity * 0.92));

  // Unit vector pointing FROM neighbor TOWARD the dropped card so facing corners glow brightest
  const ux = -dxFromDropped / Math.max(1, dist);
  const uy = -dyFromDropped / Math.max(1, dist);
  const weightCorner = (cxSign: number, cySign: number) => {
    const dot = (cxSign * ux + cySign * uy) / Math.SQRT2; // -1..1
    return Math.max(0.22, Math.min(1, 0.56 + dot * 0.48));
  };

  return {
    intensity,
    waveOffsetPx: wave * proximity * 4.5,
    scaleBoost: wave * proximity * 0.016,
    cornerWeights: {
      topLeft: weightCorner(-1, -1),
      topRight: weightCorner(1, -1),
      bottomLeft: weightCorner(-1, 1),
      bottomRight: weightCorner(1, 1),
    },
  };
}

export interface FlipRect {
  left: number;
  top: number;
  width: number;
  height: number;
}

/**
 * Computes smooth FLIP transform values (top-left origin) when morphing a note card
 * between 2-column Masonry Grid and Single-Column view with zero frame-0 width snap.
 */
export function computeFlipMorphTransform(
  startRect: FlipRect,
  targetRect: FlipRect,
  progress: number
): { x: number; y: number; scaleX: number; scaleY: number } {
  const p = Math.max(0, Math.min(1, progress));
  const rawScaleX =
    targetRect.width > 0 && startRect.width > 0 ? startRect.width / targetRect.width : 1;
  const rawScaleY =
    targetRect.height > 0 && startRect.height > 0 ? startRect.height / targetRect.height : 1;
  const clampedStartScaleX = Math.max(0.35, Math.min(2.4, rawScaleX));
  const clampedStartScaleY = Math.max(0.72, Math.min(1.38, rawScaleY));

  return {
    x: startRect.left + (targetRect.left - startRect.left) * p,
    y: startRect.top + (targetRect.top - startRect.top) * p,
    scaleX: clampedStartScaleX + (1 - clampedStartScaleX) * p,
    scaleY: clampedStartScaleY + (1 - clampedStartScaleY) * p,
  };
}

/**
 * Archives target notes while preserving their `isPinned` flag so restoring them later
 * keeps the pin intact.
 */
export function applyArchivePreservingPin<T extends { id: string; isArchived?: boolean; isPinned: boolean }>(
  notes: T[],
  idsToArchive: string[]
): T[] {
  const idSet = new Set(idsToArchive);
  return notes.map((n) => (idSet.has(n.id) ? { ...n, isArchived: true } : n));
}

/**
 * Restores archived notes back to the active Notes tab while keeping their preserved `isPinned` flag.
 */
export function applyUnarchivePreservingPin<T extends { id: string; isArchived?: boolean; isPinned: boolean }>(
  notes: T[],
  idsToRestore: string[]
): T[] {
  const idSet = new Set(idsToRestore);
  return notes.map((n) => (idSet.has(n.id) ? { ...n, isArchived: false } : n));
}

export interface PreloadedTabLayerTransform {
  alpha: number;
  translationXPx: number;
  scale: number;
  isInteractive: boolean;
}

/**
 * Computes pure GPU-layer transform (`alpha`, `translationXPx`, `scale`) for a permanently preloaded tab
 * during a smooth directional glide & depth crossfade between `fromTab` and `toTab` (`progress` in 0..1).
 * All 4 tabs remain loaded in memory; inactive tabs park cleanly offscreen without unmounting.
 */
export function computePreloadedTabLayerTransform(
  tabIndex: number,
  fromTab: number,
  toTab: number,
  progress: number,
  viewportWidthPx: number
): PreloadedTabLayerTransform {
  const p = Math.max(0, Math.min(1, progress));
  const width = Math.max(1, viewportWidthPx);
  const slideDir = toTab >= fromTab ? 1 : -1;
  const slideSpan = width * 0.26;

  if (tabIndex === toTab) {
    if (fromTab === toTab || p >= 0.999) {
      return { alpha: 1, translationXPx: 0, scale: 1, isInteractive: true };
    }
    return {
      alpha: p,
      translationXPx: (1 - p) * slideDir * slideSpan,
      scale: 0.972 + 0.028 * p,
      isInteractive: true,
    };
  }

  if (tabIndex === fromTab && p < 0.999) {
    return {
      alpha: 1 - p,
      translationXPx: -p * slideDir * (slideSpan * 0.65),
      scale: 1 - 0.018 * p,
      isInteractive: false,
    };
  }

  return {
    alpha: 0,
    translationXPx: width * 2.5,
    scale: 1,
    isInteractive: false,
  };
}

/**
 * Resolves strictly the FIRSTLY selected note (preserving selection order in `selectedNoteIds`)
 * so that even a rapid Share tap while 2+ notes are selected only ever exports that first note.
 */
export function resolveFirstSelectedNoteForShare<T extends { id: string }>(
  notes: T[],
  selectedNoteIds: string[]
): T[] {
  if (!selectedNoteIds.length || !notes.length) return [];
  for (const id of selectedNoteIds) {
    const match = notes.find((n) => n.id === id);
    if (match) return [match];
  }
  return [];
}

/**
 * Extracts a compact, bounded plain-text preview for note cards without running regexes,
 * DOM parsing, or text shaping across 30,000+ character notes.
 * Slices a bounded head window first so Grid <-> Column view morphing stays O(1) per card.
 */
export function extractBoundedCardPreview(
  rawContent: string,
  maxChars: number = 280,
  maxLines: number = 5
): string {
  if (!rawContent) return '';
  const safeMaxChars = Math.max(40, maxChars);
  const safeMaxLines = Math.max(1, maxLines);

  // Fast bounded head slice: skip scanning megabytes of text when cards only show ~3 lines.
  const scanBudget = Math.max(2048, safeMaxChars * 8);
  const head = rawContent.length > scanBudget ? rawContent.slice(0, scanBudget) : rawContent;

  const cleaned = head
    .replace(/\[\[AURORA_IMG:[^\]]+\]\]/g, '')
    .replace(/<img\b[^>]*>/gi, '')
    .replace(/<div[^>]*class="[^"]*aurora-checklist-line[^"]*"[^>]*data-checklist="true"[^>]*>[\s\S]*?<\/div>/gi, '')
    .replace(/<span[^>]*class="[^"]*aurora-line-bullet[^"]*"[^>]*>[\s\S]*?<\/span>/gi, '• ')
    .replace(/<br\s*\/?>/gi, '\n')
    .replace(/<\/(div|p|li|h1|h2|h3|h4|h5|h6|blockquote)>/gi, '\n')
    .replace(/<[^>]*>/g, '')
    .replace(/&nbsp;/gi, ' ')
    .replace(/&amp;/gi, '&')
    .replace(/&lt;/gi, '<')
    .replace(/&gt;/gi, '>')
    .replace(/&quot;/gi, '"')
    .replace(/&#39;/gi, "'")
    .replace(/\u200B/g, '');

  const lines: string[] = [];
  let charTotal = 0;
  let truncated = rawContent.length > scanBudget;

  const rawLines = cleaned.split(/\r?\n/);
  for (let i = 0; i < rawLines.length; i++) {
    const trimmedEnd = rawLines[i].trimEnd();
    const trimmed = trimmedEnd.trim();
    if (!trimmed || trimmed === '•') continue;

    if (lines.length >= safeMaxLines) {
      truncated = true;
      break;
    }

    const remaining = safeMaxChars - charTotal - (lines.length > 0 ? 1 : 0);
    if (remaining <= 0) {
      truncated = true;
      break;
    }

    if (trimmedEnd.length > remaining) {
      lines.push(trimmedEnd.slice(0, remaining).trimEnd());
      truncated = true;
      break;
    }

    lines.push(trimmedEnd);
    charTotal += trimmedEnd.length + (lines.length > 1 ? 1 : 0);
  }

  const joined = lines.join('\n').trim();
  if (!joined) return '';
  if (truncated && !joined.endsWith('…')) {
    return `${joined}…`;
  }
  return joined;
}

export interface ParsedMarkdownNoteDraft {
  title: string;
  content: string;
  tags: string[];
  category: string;
  checklist: Array<{ id: string; text: string; completed: boolean }>;
}

/**
 * Parses an imported `.md` file (including Aurora Notes' own Markdown exports and generic `.md` files)
 * into a structured note draft ready to open directly inside Aurora Notes.
 */
export function parseMarkdownToNoteDraft(
  rawMarkdown: string,
  fallbackFileName?: string
): ParsedMarkdownNoteDraft {
  const normalized = (rawMarkdown || '').replace(/\r\n/g, '\n').replace(/\r/g, '\n');
  const lines = normalized.split('\n');

  let title = '';
  let category = '';
  const tags: string[] = [];
  const checklist: Array<{ id: string; text: string; completed: boolean }> = [];
  const bodyLines: string[] = [];

  let cursor = 0;
  while (cursor < lines.length && lines[cursor].trim() === '') {
    cursor++;
  }

  if (cursor < lines.length) {
    const h1Match = lines[cursor].match(/^#\s+(.+)$/);
    if (h1Match) {
      title = h1Match[1].trim();
      cursor++;
      while (cursor < lines.length && lines[cursor].trim() === '') {
        cursor++;
      }
    }
  }

  if (cursor < lines.length && /^>\s*\*\*(Category|Tags|Updated):/i.test(lines[cursor].trim())) {
    const metaLine = lines[cursor].trim().replace(/^>\s*/, '');
    const catMatch = metaLine.match(/\*\*Category:\*\*\s*([^|]+)/i);
    if (catMatch) {
      const cat = catMatch[1].trim();
      if (cat && cat.toLowerCase() !== 'all') {
        category = cat;
      }
    }
    const tagsMatch = metaLine.match(/\*\*Tags:\*\*\s*([^|]+)/i);
    if (tagsMatch) {
      const found = tagsMatch[1].match(/#([^\s#|]+)/g) ?? [];
      for (const rawTag of found) {
        const clean = rawTag.replace(/^#/, '').trim();
        if (clean && !tags.some((t) => t.toLowerCase() === clean.toLowerCase())) {
          tags.push(clean);
        }
      }
    }
    cursor++;
    while (cursor < lines.length && lines[cursor].trim() === '') {
      cursor++;
    }
  }

  let inChecklistSection = false;
  let checklistCounter = 0;

  for (let i = cursor; i < lines.length; i++) {
    const line = lines[i];
    const trimmed = line.trim();

    if (/^###\s+Checklist\s*$/i.test(trimmed)) {
      inChecklistSection = true;
      continue;
    }

    const taskMatch = line.match(/^\s*[-*]\s+\[([ xX])\]\s?(.*)$/);
    if (taskMatch) {
      const completed = taskMatch[1].toLowerCase() === 'x';
      const itemText = taskMatch[2] ?? '';
      if (inChecklistSection) {
        checklistCounter++;
        checklist.push({
          id: `md-chk-${checklistCounter}`,
          text: itemText,
          completed,
        });
      } else {
        bodyLines.push(`${completed ? '☑' : '☐'} ${itemText}`);
      }
      continue;
    }

    if (inChecklistSection && trimmed === '') {
      continue;
    }
    inChecklistSection = false;

    const bulletMatch = line.match(/^\s*[-*]\s+(.*)$/);
    if (bulletMatch) {
      bodyLines.push(`• ${bulletMatch[1]}`);
      continue;
    }

    bodyLines.push(line);
  }

  if (!title && fallbackFileName) {
    title = fallbackFileName
      .replace(/\.(md|markdown|txt)$/i, '')
      .replace(/[_]+/g, ' ')
      .trim();
  }

  const finalTitle = title || 'Imported Note';
  const finalCategory = category || tags[0] || '';
  const finalContent = bodyLines.join('\n').trim();

  return {
    title: finalTitle,
    content: finalContent,
    tags,
    category: finalCategory,
    checklist,
  };
}

export type AppLaunchShortcutAction = 'create_note' | 'create_handwriting_note' | null;

/**
 * Parses URL search parameters for launcher shortcut deep links (e.g. `/?action=create_note` or `/?action=create_handwriting_note`).
 */
export function parseAppLaunchAction(search: string): AppLaunchShortcutAction {
  if (!search) return null;
  const params = new URLSearchParams(search.startsWith('?') ? search : `?${search}`);
  const action = (params.get('action') || '').trim().toLowerCase();
  if (action === 'create_note' || action === 'new_note') {
    return 'create_note';
  }
  if (
    action === 'create_handwriting_note' ||
    action === 'new_handwriting_note' ||
    action === 'create_handwriting'
  ) {
    return 'create_handwriting_note';
  }
  return null;
}

/**
 * Computes responsive Masonry grid column count across phones, portrait tablets,
 * and landscape tablets / desktops:
 * - Single Column mode: always 1
 * - Phone (< 640px): 2 columns
 * - Portrait / Medium Tablet (640px..959px): 3 columns
 * - Landscape Tablet / Desktop (>= 960px): 4 columns
 */
export function computeAdaptiveGridColumns(
  containerWidthPx: number,
  isGridView: boolean
): number {
  if (!isGridView) return 1;
  if (containerWidthPx >= 960) return 4;
  if (containerWidthPx >= 640) return 3;
  return 2;
}

/**
 * Computes centered single-column card width and horizontal inset so single-column notes
 * remain easy to scan on wide tablets without stretching edge-to-edge across 1000px+.
 */
export function computeSingleColumnLayout(
  containerWidthPx: number,
  maxReadingWidthPx: number = 760
): { itemWidth: number; offsetX: number } {
  const safeWidth = Math.max(1, containerWidthPx);
  const itemWidth = Math.min(safeWidth, maxReadingWidthPx);
  const offsetX = Math.max(0, (safeWidth - itemWidth) * 0.5);
  return { itemWidth, offsetX };
}

export type NoteReadOnlyMode = 'editable' | 'archived' | 'trashed';

/**
 * Determines whether a note should open in read-only mode and why.
 * Trashed notes are always strictly read-only (taking precedence over archived).
 */
export function getNoteReadOnlyState(note: {
  isArchived?: boolean;
  isDeleted?: boolean;
}): { isReadOnly: boolean; mode: NoteReadOnlyMode } {
  if (note.isDeleted) {
    return { isReadOnly: true, mode: 'trashed' };
  }
  if (note.isArchived) {
    return { isReadOnly: true, mode: 'archived' };
  }
  return { isReadOnly: false, mode: 'editable' };
}

/**
 * Decides whether startup private-storage sync can safely skip re-encrypting and
 * rewriting an already up-to-date note file on disk.
 */
export function shouldSkipStartupNoteFileWrite(params: {
  fileExists: boolean;
  fileSizeBytes: number;
  fileLastModifiedMs: number;
  noteUpdatedAtMs: number;
  requireEncrypted: boolean;
  fileStartsWithEncPrefix: boolean;
}): boolean {
  if (!params.fileExists || params.fileSizeBytes <= 0) {
    return false;
  }
  if (params.requireEncrypted && !params.fileStartsWithEncPrefix) {
    return false;
  }
  return params.fileLastModifiedMs >= params.noteUpdatedAtMs;
}

/**
 * Evaluates a hand swipe gesture across the main viewport to switch between top-level menus
 * (Notes <-> Archive <-> Trash <-> Settings).
 * Ignores swipes starting inside the system edge-back zone, vertical scroll gestures,
 * short jitters, and out-of-bounds swipes.
 */
export function resolveHorizontalTabSwipe(params: {
  currentIndex: number;
  tabCount: number;
  startX: number;
  viewportWidth: number;
  deltaX: number;
  deltaY: number;
  edgeGuardPx?: number;
  minSwipeDistancePx?: number;
}): number | null {
  const {
    currentIndex,
    tabCount,
    startX,
    viewportWidth,
    deltaX,
    deltaY,
    edgeGuardPx = 28,
    minSwipeDistancePx = 56,
  } = params;

  if (tabCount <= 1 || viewportWidth <= 0) return null;
  if (startX <= edgeGuardPx || startX >= viewportWidth - edgeGuardPx) {
    return null;
  }

  const absX = Math.abs(deltaX);
  const absY = Math.abs(deltaY);
  if (absX < minSwipeDistancePx) return null;
  if (absX <= absY * 1.35) return null;

  const nextIndex = deltaX < 0 ? currentIndex + 1 : currentIndex - 1;
  if (nextIndex < 0 || nextIndex >= tabCount || nextIndex === currentIndex) {
    return null;
  }
  return nextIndex;
}

export interface ViewModeSelectionPlan {
  shouldSwitchMode: boolean;
  targetIsGrid: boolean;
  checkmarkHoldMs: number;
  applyDelayAfterCloseStartMs: number;
  closeDurationMs: number;
}

/**
 * Computes the rollable view-picker animation plan:
 * - Immediately starts the Grid <-> Column morph (`checkmarkHoldMs: 0`, `applyDelayAfterCloseStartMs: 0`)
 *   so note cards start animating right away without waiting for the rollable window to disappear.
 * - Simultaneously rolls the window smoothly shut over `closeDurationMs` (~175ms) while showing
 *   the purple checkmark and blocking rapid spam clicks until the close completes.
 */
export function resolveViewModeSelectionPlan(
  currentIsGrid: boolean,
  targetIsGrid: boolean,
  isCommitting: boolean = false
): ViewModeSelectionPlan {
  if (isCommitting) {
    return {
      shouldSwitchMode: false,
      targetIsGrid: currentIsGrid,
      checkmarkHoldMs: 0,
      applyDelayAfterCloseStartMs: 0,
      closeDurationMs: 0,
    };
  }
  if (currentIsGrid === targetIsGrid) {
    return {
      shouldSwitchMode: false,
      targetIsGrid,
      checkmarkHoldMs: 0,
      applyDelayAfterCloseStartMs: 0,
      closeDurationMs: 160,
    };
  }
  return {
    shouldSwitchMode: true,
    targetIsGrid,
    checkmarkHoldMs: 0,
    applyDelayAfterCloseStartMs: 0,
    closeDurationMs: 175,
  };
}

export interface InteractiveTabSwipeProgress {
  /** Fractional page offset relative to currentIndex (can span multiple tabs continuously) */
  effectiveDelta: number;
  /** Continuous page position for rendering sliding pages (may slightly overscroll at outer edges) */
  continuousPagePos: number;
  /** Clamped [0, tabCount - 1] continuous pill slot position for bottom navigation bar sync */
  pillPosition: number;
  /** Menu index currently hovered under the user's finger — switches live even before releasing */
  hoveredTabIndex: number;
  /** Adjacent tab index currently peeking into view during the swipe, or null at rest/overscroll */
  peekTabIndex: number | null;
}

/**
 * Computes real-time interactive swipe state while the user holds and drags horizontally across menus.
 * Supports continuous scrubbing across all tabs without releasing so the next page is already loaded
 * and active the moment the user hovers over it.
 */
export function computeInteractiveTabSwipeProgress(params: {
  currentIndex: number;
  tabCount: number;
  dragOffsetPx: number;
  viewportWidth: number;
}): InteractiveTabSwipeProgress {
  const { currentIndex, tabCount, dragOffsetPx, viewportWidth } = params;
  const maxIndex = Math.max(0, tabCount - 1);
  const clampedCurrent = Math.max(0, Math.min(maxIndex, currentIndex));
  if (tabCount <= 1 || viewportWidth <= 0) {
    return {
      effectiveDelta: 0,
      continuousPagePos: clampedCurrent,
      pillPosition: clampedCurrent,
      hoveredTabIndex: clampedCurrent,
      peekTabIndex: null,
    };
  }

  const rawDelta = -dragOffsetPx / viewportWidth;
  const rawPagePos = clampedCurrent + rawDelta;
  const isOverscrollingLeftEdge = rawPagePos < 0;
  const isOverscrollingRightEdge = rawPagePos > maxIndex;

  let continuousPagePos: number;
  if (isOverscrollingLeftEdge) {
    continuousPagePos = Math.max(-0.14, rawPagePos * 0.22);
  } else if (isOverscrollingRightEdge) {
    continuousPagePos = maxIndex + Math.min(0.14, (rawPagePos - maxIndex) * 0.22);
  } else {
    continuousPagePos = rawPagePos;
  }

  const effectiveDelta = continuousPagePos - clampedCurrent;
  const pillPosition = Math.max(0, Math.min(maxIndex, continuousPagePos));
  const hoveredTabIndex = Math.max(0, Math.min(maxIndex, Math.round(pillPosition)));

  let peekTabIndex: number | null = null;
  if (!isOverscrollingLeftEdge && !isOverscrollingRightEdge) {
    if (continuousPagePos > clampedCurrent + 0.002) {
      peekTabIndex = Math.min(maxIndex, Math.ceil(continuousPagePos));
    } else if (continuousPagePos < clampedCurrent - 0.002) {
      peekTabIndex = Math.max(0, Math.floor(continuousPagePos));
    }
  }

  return {
    effectiveDelta,
    continuousPagePos,
    pillPosition,
    hoveredTabIndex,
    peekTabIndex,
  };
}

/**
 * Resolves the target menu index when the user releases an interactive horizontal swipe.
 * Supports multi-page drags (lands on the hovered page) as well as single-page drags
 * past `commitFraction` (default 22% of screen width) or fast horizontal flings.
 */
export function resolveInteractiveSwipeTarget(params: {
  currentIndex: number;
  tabCount: number;
  effectiveDelta: number;
  velocityPxPerSec?: number;
  commitFraction?: number;
  flingVelocityPxPerSec?: number;
}): number {
  const {
    currentIndex,
    tabCount,
    effectiveDelta,
    velocityPxPerSec = 0,
    commitFraction = 0.22,
    flingVelocityPxPerSec = 320,
  } = params;
  const maxIndex = Math.max(0, tabCount - 1);
  const clampedCurrent = Math.max(0, Math.min(maxIndex, currentIndex));

  const continuousPos = Math.max(0, Math.min(maxIndex, clampedCurrent + effectiveDelta));
  if (Math.abs(effectiveDelta) >= 0.5) {
    const nearest = Math.round(continuousPos);
    if (velocityPxPerSec <= -flingVelocityPxPerSec) {
      return Math.min(maxIndex, Math.ceil(continuousPos));
    }
    if (velocityPxPerSec >= flingVelocityPxPerSec) {
      return Math.max(0, Math.floor(continuousPos));
    }
    return nearest;
  }

  const forwardCommit =
    effectiveDelta >= commitFraction ||
    (effectiveDelta > 0.04 && velocityPxPerSec <= -flingVelocityPxPerSec);
  const backwardCommit =
    effectiveDelta <= -commitFraction ||
    (effectiveDelta < -0.04 && velocityPxPerSec >= flingVelocityPxPerSec);

  if (forwardCommit && clampedCurrent + 1 <= maxIndex) {
    return clampedCurrent + 1;
  }
  if (backwardCommit && clampedCurrent - 1 >= 0) {
    return clampedCurrent - 1;
  }
  return clampedCurrent;
}

/**
 * Normalizes a user-entered tag name by trimming whitespace and stripping leading `#` symbols.
 * Returns empty string if blank or reserved (`All`).
 */
export function normalizeTagInput(rawTag: string): string {
  const clean = (rawTag || '').trim().replace(/^#+/, '').trim();
  if (!clean || clean.toLowerCase() === 'all') {
    return '';
  }
  return clean;
}

/**
 * Toggles tag membership case-insensitively while preserving existing tag order.
 */
export function toggleTagMembership(currentTags: string[], tag: string): string[] {
  const normalized = normalizeTagInput(tag);
  if (!normalized) return [...currentTags];
  const exists = currentTags.some((t) => t.toLowerCase() === normalized.toLowerCase());
  if (exists) {
    return currentTags.filter((t) => t.toLowerCase() !== normalized.toLowerCase());
  }
  return [...currentTags, normalized];
}

/**
 * Adds a newly typed tag to both the note's tag list and the available global tags list
 * without creating case-insensitive duplicates.
 */
export function addTagToNoteList(
  currentTags: string[],
  availableTags: string[],
  rawInput: string
): {
  nextTags: string[];
  nextAvailableTags: string[];
  addedTag: string | null;
} {
  const clean = normalizeTagInput(rawInput);
  if (!clean) {
    return {
      nextTags: [...currentTags],
      nextAvailableTags: [...availableTags],
      addedTag: null,
    };
  }

  const existingInAvailable = availableTags.find(
    (t) => t.toLowerCase() === clean.toLowerCase()
  );
  const canonical = existingInAvailable || clean;

  const alreadyOnNote = currentTags.some((t) => t.toLowerCase() === canonical.toLowerCase());
  const nextTags = alreadyOnNote ? [...currentTags] : [...currentTags, canonical];
  const nextAvailableTags = existingInAvailable
    ? [...availableTags]
    : [...availableTags, canonical];

  return {
    nextTags,
    nextAvailableTags,
    addedTag: canonical,
  };
}

/**
 * Formats a compact tag badge label for the top-left handwritten note button (e.g. `#Work` or `#Work +2`).
 */
export function formatHandwrittenHeaderTagSummary(tags: string[]): string | null {
  const cleaned = tags.map((t) => normalizeTagInput(t)).filter(Boolean);
  if (cleaned.length === 0) return null;
  if (cleaned.length === 1) return `#${cleaned[0]}`;
  return `#${cleaned[0]} +${cleaned.length - 1}`;
}

export interface ViewportLayoutMode {
  isTabletOrHorizontal: boolean;
  isCompactHeightLandscape: boolean;
  useLeftTagRail: boolean;
  useCompactHeader: boolean;
  useCompactNavbar: boolean;
}

/**
 * Resolves responsive UI mode from viewport dimensions in CSS px / Android dp.
 * Horizontal phone mode (width >= 600 & height < 540) activates the Tablet UI:
 * left-side tag rail, compact single-row header/search, and tighter floating navbar.
 */
export function computeViewportLayoutMode(
  widthPx: number,
  heightPx: number
): ViewportLayoutMode {
  const safeW = Math.max(0, Number.isFinite(widthPx) ? widthPx : 0);
  const safeH = Math.max(0, Number.isFinite(heightPx) ? heightPx : 0);
  const isCompactLandscapeWindow = safeW > safeH && safeH > 0 && safeH < 540;
  const isTabletOrHorizontal = safeW >= 600 || isCompactLandscapeWindow;
  const isCompactHeightLandscape =
    isCompactLandscapeWindow || (isTabletOrHorizontal && safeH > 0 && safeH < 540);
  return {
    isTabletOrHorizontal,
    isCompactHeightLandscape,
    useLeftTagRail: isTabletOrHorizontal,
    useCompactHeader: isCompactHeightLandscape,
    useCompactNavbar: isCompactHeightLandscape,
  };
}

/**
 * Computes maximum dropdown menu height so rollable selectors never clip past the bottom
 * of short horizontal viewports while preserving a usable minimum scrollable height.
 */
export function computeDropdownMaxHeightPx(
  viewportHeightPx: number,
  anchorBottomPx: number,
  bottomMarginPx: number = 12,
  minHeightPx: number = 120
): number {
  const available = viewportHeightPx - anchorBottomPx - bottomMarginPx;
  return Math.max(minHeightPx, Math.round(available));
}

export interface TagRailVisibilityState {
  showTopHorizontalTags: boolean;
  showLeftTagRailToggle: boolean;
  showLeftTagRailPanel: boolean;
}

/**
 * Resolves collapsible TAGS rail visibility.
 * Collapsing/expanding is only available when Tablet / Horizontal mode (`useLeftTagRail`) is active;
 * portrait phone mode always renders the horizontal tag strip unaffected.
 */
export function computeTagRailVisibility(
  layoutMode: Pick<ViewportLayoutMode, 'useLeftTagRail'>,
  isTagsRailExpanded: boolean
): TagRailVisibilityState {
  if (!layoutMode.useLeftTagRail) {
    return {
      showTopHorizontalTags: true,
      showLeftTagRailToggle: false,
      showLeftTagRailPanel: false,
    };
  }
  return {
    showTopHorizontalTags: false,
    showLeftTagRailToggle: true,
    showLeftTagRailPanel: isTagsRailExpanded,
  };
}

/**
 * Evaluates a forward-starting overshoot ease-out (`easeOutBack`, ~4.9% gentle bounce settle
 * with zero initial backward pull) and computes lead/trail slot positions for the bottom
 * navigation pill from any start position (including a live hand-swipe release) to `targetPos`.
 */
export function computeSyncedPillStep(
  startPos: number,
  targetPos: number,
  progress: number
): {
  leadPos: number;
  trailPos: number;
} {
  const t = Math.max(0, Math.min(1, Number.isFinite(progress) ? progress : 1));
  const easeOutBounceSettle = (x: number) => {
    const c = Math.max(0, Math.min(1, x));
    if (c === 0) return 0;
    if (c === 1) return 1;
    const c1 = 1.15;
    const c3 = c1 + 1;
    const u = c - 1;
    return 1 + c3 * u * u * u + c1 * u * u;
  };

  const leadT = easeOutBounceSettle(t);
  const trailT = t <= 0.04 ? 0 : easeOutBounceSettle((t - 0.04) / 0.96);

  const delta = targetPos - startPos;
  const leadPos = startPos + delta * leadT;
  const trailPos = startPos + delta * trailT;

  return {
    leadPos,
    trailPos,
  };
}

export const TAGS_RAIL_EXPANDED_STORAGE_KEY = 'aurora_tags_rail_expanded_v1';

/**
 * Loads persisted open/closed state for the tablet/horizontal TAGS rail.
 * Defaults to `true` (expanded) unless the user previously closed it (`'false'`).
 */
export function loadTagsRailExpandedState(
  storage?: Pick<Storage, 'getItem'> | null
): boolean {
  if (!storage) return true;
  try {
    const raw = storage.getItem(TAGS_RAIL_EXPANDED_STORAGE_KEY);
    if (raw === 'false') return false;
    return true;
  } catch {
    return true;
  }
}

/**
 * Persists open/closed state for the tablet/horizontal TAGS rail so closing stays closed across restarts.
 */
export function saveTagsRailExpandedState(
  expanded: boolean,
  storage?: Pick<Storage, 'setItem'> | null
): boolean {
  if (!storage) return expanded;
  try {
    storage.setItem(TAGS_RAIL_EXPANDED_STORAGE_KEY, expanded ? 'true' : 'false');
  } catch {
    // ignore quota / restricted storage errors
  }
  return expanded;
}

export interface ArchiveTagNoteCandidate {
  tags?: string[];
  category?: string;
  isArchived?: boolean;
  isDeleted?: boolean;
  isHidden?: boolean;
}

export interface ArchiveTagSummary {
  tags: string[];
  counts: Record<string, number>;
}

/**
 * Computes the tags and per-tag counts that should appear in the Archive menu.
 * Only tags present on at least one currently archived (non-deleted, non-hidden) note are kept;
 * when the last archived note with a tag is restored or moved to Trash, that tag is
 * removed from Archive automatically.
 */
export function computeArchiveTagSummary(
  notes: ArchiveTagNoteCandidate[]
): ArchiveTagSummary {
  const archived = notes.filter((n) => Boolean(n.isArchived) && !n.isDeleted && !n.isHidden);
  const canonicalByLower = new Map<string, string>();
  const countsByLower = new Map<string, number>();

  for (const note of archived) {
    const rawCat = normalizeTagInput(note.category || '');
    const catList =
      rawCat && rawCat.toLowerCase() !== 'general' ? [rawCat] : [];
    const rawTags = [...(note.tags || []), ...catList];

    const seenInNote = new Set<string>();
    for (const raw of rawTags) {
      const clean = normalizeTagInput(raw);
      if (!clean) continue;
      const lower = clean.toLowerCase();
      if (!canonicalByLower.has(lower)) {
        canonicalByLower.set(lower, clean);
      }
      if (!seenInNote.has(lower)) {
        seenInNote.add(lower);
        countsByLower.set(lower, (countsByLower.get(lower) || 0) + 1);
      }
    }
  }

  const tags = Array.from(canonicalByLower.values());
  const counts: Record<string, number> = { All: archived.length };
  for (const tag of tags) {
    counts[tag] = countsByLower.get(tag.toLowerCase()) || 0;
  }

  return { tags, counts };
}

/**
 * Ensures an active category filter resets back to `'All'` if that tag no longer exists
 * in the current screen's available tags list (e.g. after restoring or trashing the last
 * archived note under a tag).
 */
export function resolveActiveCategoryAfterChange(
  currentCategory: string,
  availableTags: string[]
): string {
  const cleanCurrent = (currentCategory || '').trim();
  if (!cleanCurrent || cleanCurrent.toLowerCase() === 'all') {
    return 'All';
  }
  const match = availableTags.find(
    (t) => normalizeTagInput(t).toLowerCase() === cleanCurrent.toLowerCase()
  );
  return match || 'All';
}

export const NOTE_IMAGE_SIZE_BOUNDS = {
  // New small matches the previous big image footprint
  small: {
    mobileMaxWidthPx: 260,
    desktopMaxWidthPx: 340,
    maxHeightPx: 320,
    androidMaxWidthDp: 260,
    androidMaxHeightDp: 280,
  },
  // New big scales larger than the new small size while hugging natural aspect ratio
  large: {
    mobileMaxWidthPx: 380,
    desktopMaxWidthPx: 720,
    maxHeightPx: 560,
    androidMaxWidthDp: 540,
    androidMaxHeightDp: 460,
  },
} as const;

/**
 * Resolves Tailwind classes for inserted images in the Web editor:
 * default (`isExpanded = false`) uses the previous big size as the new small size,
 * while expanded (`isExpanded = true`) grows noticeably larger without grey side bars.
 */
export function getNoteImageClassName(
  isExpanded: boolean,
  isSelected: boolean = false
): string {
  const selectionRing = isSelected
    ? 'ring-2 ring-[#5925DC] dark:ring-[#9D5AF5] '
    : '';
  return isExpanded
    ? `aurora-note-img rounded-xl ${selectionRing}object-contain transition-all duration-200 cursor-pointer w-auto h-auto max-w-full max-h-[560px] block shadow-md`
    : `aurora-note-img rounded-xl ${selectionRing}object-contain transition-all duration-200 cursor-pointer w-auto h-auto max-w-[260px] sm:max-w-[340px] max-h-80 block shadow-xs`;
}

export const HIDDEN_SPACE_PULL_REVEAL_PX = 160;
export const HIDDEN_SPACE_PULL_THRESHOLD_PX = 300;

export interface PullToUnlockProgressState {
  pullDistancePx: number;
  contentOffsetPx: number;
  progress: number;
  showLockIcon: boolean;
  isArmed: boolean;
}

/**
 * Computes damped pull distance, content downward displacement, normalized [0..1] unlock progress,
 * lock icon visibility, and armed threshold state when pulling down at the top of the regular Notes menu.
 * Short/moderate pulls (< HIDDEN_SPACE_PULL_REVEAL_PX) keep the lock indicator completely hidden.
 * The notes displace downward significantly to create a long, spacious separation between the lock and notes.
 */
export function computePullToUnlockProgress(
  deltaY: number,
  thresholdPx: number = HIDDEN_SPACE_PULL_THRESHOLD_PX,
  revealPx: number = HIDDEN_SPACE_PULL_REVEAL_PX
): PullToUnlockProgressState {
  const safeThreshold = Math.max(64, Number.isFinite(thresholdPx) ? thresholdPx : HIDDEN_SPACE_PULL_THRESHOLD_PX);
  const safeReveal = Math.max(
    0,
    Math.min(safeThreshold - 24, Number.isFinite(revealPx) ? revealPx : HIDDEN_SPACE_PULL_REVEAL_PX)
  );
  const raw = Number.isFinite(deltaY) ? Math.max(0, deltaY) : 0;
  if (raw <= 6) {
    return {
      pullDistancePx: 0,
      contentOffsetPx: 0,
      progress: 0,
      showLockIcon: false,
      isArmed: false,
    };
  }

  // Content offset moves notes down smoothly with the pull, creating the long gap between lock and notes
  const maxContentOffset = Math.round(safeThreshold * 0.96); // ~288px
  const contentDamped =
    raw <= safeThreshold
      ? raw * 0.84
      : safeThreshold * 0.84 + (raw - safeThreshold) * 0.35;
  const contentOffsetPx = Math.min(maxContentOffset, Math.round(contentDamped));

  if (raw <= safeReveal) {
    return {
      pullDistancePx: 0,
      contentOffsetPx,
      progress: 0,
      showLockIcon: false,
      isArmed: false,
    };
  }

  const effectivePull = raw - safeReveal;
  const span = Math.max(1, safeThreshold - safeReveal);
  const lockDamped =
    effectivePull <= span
      ? effectivePull * 0.16
      : span * 0.16 + (effectivePull - span) * 0.08;

  return {
    pullDistancePx: Math.min(30, Math.round(lockDamped)),
    contentOffsetPx,
    progress: Math.max(0, Math.min(1, effectivePull / span)),
    showLockIcon: true,
    isArmed: raw >= safeThreshold,
  };
}

export interface HiddenPartitionNoteCandidate {
  id: string;
  tags?: string[];
  category?: string;
  isPinned?: boolean;
  isArchived?: boolean;
  isDeleted?: boolean;
  deletedAt?: number;
  isHidden?: boolean;
  updatedAt?: number;
}

export function filterRegularActiveNotes<T extends HiddenPartitionNoteCandidate>(notes: T[]): T[] {
  return notes.filter((n) => !n.isDeleted && !n.isArchived && !n.isHidden);
}

export function filterHiddenNotes<T extends HiddenPartitionNoteCandidate>(notes: T[]): T[] {
  return notes.filter((n) => !n.isDeleted && !n.isArchived && Boolean(n.isHidden));
}

/**
 * Moves selected notes into the Hidden Space second space, clearing archive/trash flags
 * while preserving tags, content, and pin state.
 */
export function applyHideNotes<T extends HiddenPartitionNoteCandidate>(
  notes: T[],
  idsToHide: string[],
  now: number = Date.now()
): T[] {
  if (idsToHide.length === 0) return notes;
  const idSet = new Set(idsToHide);
  return notes.map((n) =>
    idSet.has(n.id)
      ? {
          ...n,
          isHidden: true,
          isArchived: false,
          isDeleted: false,
          deletedAt: undefined,
          updatedAt: now,
        }
      : n
  );
}

/**
 * Restores selected notes out of Hidden Space back to the regular Notes menu,
 * keeping tags and pin state intact.
 */
export function applyUnhideNotes<T extends HiddenPartitionNoteCandidate>(
  notes: T[],
  idsToRestore: string[],
  now: number = Date.now()
): T[] {
  if (idsToRestore.length === 0) return notes;
  const idSet = new Set(idsToRestore);
  return notes.map((n) =>
    idSet.has(n.id)
      ? {
          ...n,
          isHidden: false,
          isArchived: false,
          isDeleted: false,
          deletedAt: undefined,
          updatedAt: now,
        }
      : n
  );
}

/**
 * Computes tags & counts strictly from hidden notes so Hidden Space tags stay isolated
 * from main Notes/Archive/Trash.
 */
export function computeHiddenTagSummary(
  notes: HiddenPartitionNoteCandidate[],
  extraHiddenTags: string[] = []
): ArchiveTagSummary {
  const hidden = filterHiddenNotes(notes);
  const canonicalByLower = new Map<string, string>();
  const countsByLower = new Map<string, number>();

  for (const rawExtra of extraHiddenTags) {
    const clean = normalizeTagInput(rawExtra);
    if (!clean) continue;
    const lower = clean.toLowerCase();
    if (!canonicalByLower.has(lower)) {
      canonicalByLower.set(lower, clean);
      countsByLower.set(lower, 0);
    }
  }

  for (const note of hidden) {
    const rawCat = normalizeTagInput(note.category || '');
    const catList =
      rawCat && rawCat.toLowerCase() !== 'general' ? [rawCat] : [];
    const rawTags = [...(note.tags || []), ...catList];

    const seenInNote = new Set<string>();
    for (const raw of rawTags) {
      const clean = normalizeTagInput(raw);
      if (!clean) continue;
      const lower = clean.toLowerCase();
      if (!canonicalByLower.has(lower)) {
        canonicalByLower.set(lower, clean);
      }
      if (!seenInNote.has(lower)) {
        seenInNote.add(lower);
        countsByLower.set(lower, (countsByLower.get(lower) || 0) + 1);
      }
    }
  }

  const tags = Array.from(canonicalByLower.values());
  const counts: Record<string, number> = { All: hidden.length };
  for (const tag of tags) {
    counts[tag] = countsByLower.get(tag.toLowerCase()) || 0;
  }

  return { tags, counts };
}

function collectNormalizedNoteTagLowers(notes: HiddenPartitionNoteCandidate[]): Set<string> {
  const lowers = new Set<string>();
  for (const n of notes) {
    const rawCat = normalizeTagInput(n.category || '');
    const catList = rawCat && rawCat.toLowerCase() !== 'general' ? [rawCat] : [];
    for (const raw of [...(n.tags || []), ...catList]) {
      const clean = normalizeTagInput(raw);
      if (clean) lowers.add(clean.toLowerCase());
    }
  }
  return lowers;
}

function collectNormalizedNoteTags(notes: HiddenPartitionNoteCandidate[]): string[] {
  const seen = new Set<string>();
  const ordered: string[] = [];
  for (const n of notes) {
    const rawCat = normalizeTagInput(n.category || '');
    const catList = rawCat && rawCat.toLowerCase() !== 'general' ? [rawCat] : [];
    for (const raw of [...(n.tags || []), ...catList]) {
      const clean = normalizeTagInput(raw);
      if (clean && !seen.has(clean.toLowerCase())) {
        seen.add(clean.toLowerCase());
        ordered.push(clean);
      }
    }
  }
  return ordered;
}

/**
 * After hiding note(s): any tag that ONLY existed on the hidden note(s) (no remaining active/archived/trashed
 * non-hidden note uses it) is removed from regular custom tags and added to hidden custom tags so sensitive
 * tag names never linger in regular Notes.
 */
export function reconcileTagListsOnHide(
  notesAfterHide: HiddenPartitionNoteCandidate[],
  newlyHiddenIds: string[],
  regularTags: string[],
  hiddenTags: string[]
): { regularTags: string[]; hiddenTags: string[] } {
  const hiddenIdSet = new Set(newlyHiddenIds);
  const newlyHiddenNotes = notesAfterHide.filter((n) => hiddenIdSet.has(n.id));
  const movedTags = collectNormalizedNoteTags(newlyHiddenNotes);
  if (movedTags.length === 0) {
    return { regularTags, hiddenTags };
  }
  const movedLowers = new Set(movedTags.map((t) => t.toLowerCase()));
  const remainingRegularNotes = notesAfterHide.filter((n) => !n.isHidden && !n.isDeleted);
  const stillUsedRegularLowers = collectNormalizedNoteTagLowers(remainingRegularNotes);

  const nextRegular = regularTags.filter((tag) => {
    const lower = normalizeTagInput(tag).toLowerCase();
    return !movedLowers.has(lower) || stillUsedRegularLowers.has(lower);
  });

  const nextHidden = [...hiddenTags];
  const existingHiddenLowers = new Set(nextHidden.map((t) => normalizeTagInput(t).toLowerCase()));
  for (const tag of movedTags) {
    if (!existingHiddenLowers.has(tag.toLowerCase())) {
      existingHiddenLowers.add(tag.toLowerCase());
      nextHidden.push(tag);
    }
  }
  return { regularTags: nextRegular, hiddenTags: nextHidden };
}

/**
 * After restoring note(s) out of Hidden Space: restores their tags to regular custom tags and removes
 * tags from Hidden Space if no other hidden note still uses them.
 */
export function reconcileTagListsOnUnhide(
  notesAfterUnhide: HiddenPartitionNoteCandidate[],
  restoredIds: string[],
  regularTags: string[],
  hiddenTags: string[]
): { regularTags: string[]; hiddenTags: string[] } {
  const restoredIdSet = new Set(restoredIds);
  const restoredNotes = notesAfterUnhide.filter((n) => restoredIdSet.has(n.id));
  const movedTags = collectNormalizedNoteTags(restoredNotes);
  if (movedTags.length === 0) {
    return { regularTags, hiddenTags };
  }
  const movedLowers = new Set(movedTags.map((t) => t.toLowerCase()));
  const remainingHiddenNotes = filterHiddenNotes(notesAfterUnhide);
  const stillUsedHiddenLowers = collectNormalizedNoteTagLowers(remainingHiddenNotes);

  const nextHidden = hiddenTags.filter((tag) => {
    const lower = normalizeTagInput(tag).toLowerCase();
    return !movedLowers.has(lower) || stillUsedHiddenLowers.has(lower);
  });

  const nextRegular = [...regularTags];
  const existingRegularLowers = new Set(nextRegular.map((t) => normalizeTagInput(t).toLowerCase()));
  for (const tag of movedTags) {
    if (!existingRegularLowers.has(tag.toLowerCase())) {
      existingRegularLowers.add(tag.toLowerCase());
      nextRegular.push(tag);
    }
  }
  return { regularTags: nextRegular, hiddenTags: nextHidden };
}

/**
 * After archiving note(s): any tag present on the newly archived note(s) that is NOT used
 * by any remaining active (non-archived, non-deleted, non-hidden) note is removed from
 * the regular Notes tag list so it only appears in the Archive menu.
 */
export function reconcileTagListsOnArchive(
  notesAfterArchive: HiddenPartitionNoteCandidate[],
  newlyArchivedIds: string[],
  regularTags: string[]
): { regularTags: string[] } {
  if (newlyArchivedIds.length === 0) {
    return { regularTags };
  }
  const archivedIdSet = new Set(newlyArchivedIds);
  const newlyArchivedNotes = notesAfterArchive.filter((n) => archivedIdSet.has(n.id));
  const movedTags = collectNormalizedNoteTags(newlyArchivedNotes);
  if (movedTags.length === 0) {
    return { regularTags };
  }

  const movedLowers = new Set(movedTags.map((t) => t.toLowerCase()));
  const remainingActiveNotes = filterRegularActiveNotes(notesAfterArchive);
  const stillUsedActiveLowers = collectNormalizedNoteTagLowers(remainingActiveNotes);

  const nextRegular = regularTags.filter((tag) => {
    const lower = normalizeTagInput(tag).toLowerCase();
    return !movedLowers.has(lower) || stillUsedActiveLowers.has(lower);
  });

  return { regularTags: nextRegular };
}

/**
 * After unarchiving note(s): restores any tag on the unarchived note(s) back to the regular
 * Notes tag list (Archive tags update automatically via `computeArchiveTagSummary`).
 */
export function reconcileTagListsOnUnarchive(
  notesAfterUnarchive: HiddenPartitionNoteCandidate[],
  restoredIds: string[],
  regularTags: string[]
): { regularTags: string[] } {
  if (restoredIds.length === 0) {
    return { regularTags };
  }
  const restoredIdSet = new Set(restoredIds);
  const restoredNotes = notesAfterUnarchive.filter((n) => restoredIdSet.has(n.id));
  const restoredTags = collectNormalizedNoteTags(restoredNotes);
  if (restoredTags.length === 0) {
    return { regularTags };
  }

  const nextRegular = [...regularTags];
  const existingLowers = new Set(nextRegular.map((t) => normalizeTagInput(t).toLowerCase()));
  for (const tag of restoredTags) {
    if (!existingLowers.has(tag.toLowerCase())) {
      existingLowers.add(tag.toLowerCase());
      nextRegular.push(tag);
    }
  }

  return { regularTags: nextRegular };
}

/**
 * Handles plain-text buffer edits where Backspace was pressed immediately after a line's
 * bullet (`• `) or checkbox (`☐ ` / `☑ `) prefix:
 * - Removes the innermost prefix (bullet first if `☐ • ` is present, otherwise the sole bullet or checkbox),
 *   preserving the line's body text.
 * - Keeps cursor movement/typing strictly out of remaining prefix slots via `-1` rule clamping.
 */
export function normalizePrefixedLineEditWithBackspace(params: {
  oldText: string;
  newText: string;
  newSelectionStart: number;
  newSelectionEnd?: number;
  isCheckboxModeActive: boolean;
  isBulletModeActive: boolean;
}): {
  text: string;
  selectionStart: number;
  selectionEnd: number;
  nextCheckboxModeActive: boolean;
  nextBulletModeActive: boolean;
  didRemovePrefix: boolean;
} {
  const {
    oldText,
    newText,
    newSelectionStart,
    newSelectionEnd = newSelectionStart,
    isCheckboxModeActive,
    isBulletModeActive,
  } = params;

  if (oldText === newText) {
    const clamped = clampSelectionToMinusOneRule(newText, newSelectionStart, newSelectionEnd);
    const bounds = getLineBoundsAtOffset(newText, clamped.selectionStart);
    return {
      text: newText,
      selectionStart: clamped.selectionStart,
      selectionEnd: clamped.selectionEnd,
      nextCheckboxModeActive: bounds.hasCheckbox,
      nextBulletModeActive: bounds.hasBullet,
      didRemovePrefix: false,
    };
  }

  const diff = diffPlainTextEdit(oldText, newText);
  if (diff.inserted.length === 0 && diff.deleted.length > 0) {
    const oldBounds = getLineBoundsAtOffset(oldText, diff.editStart);
    const deletedWithinPrefix =
      (oldBounds.hasCheckbox || oldBounds.hasBullet) &&
      diff.editStart >= oldBounds.lineStart &&
      diff.editStart < oldBounds.contentStart &&
      diff.editStart + diff.deleted.length <= oldBounds.contentStart;

    if (deletedWithinPrefix) {
      const oldParsed = parseLinePrefixes(oldBounds.lineText);
      const rebuiltLine =
        oldBounds.hasCheckbox && oldBounds.hasBullet
          ? `${oldParsed.checkboxPrefix}${oldParsed.cleanBody}`
          : oldParsed.cleanBody;
      const rebuiltPrefixLen =
        oldBounds.hasCheckbox && oldBounds.hasBullet ? oldParsed.checkboxPrefix.length : 0;

      const finalText =
        oldText.slice(0, oldBounds.lineStart) +
        rebuiltLine +
        oldText.slice(oldBounds.lineEnd);
      const nextCursor = oldBounds.lineStart + rebuiltPrefixLen;
      const nextBounds = getLineBoundsAtOffset(finalText, nextCursor);
      return {
        text: finalText,
        selectionStart: nextCursor,
        selectionEnd: nextCursor,
        nextCheckboxModeActive: nextBounds.hasCheckbox,
        nextBulletModeActive: nextBounds.hasBullet,
        didRemovePrefix: true,
      };
    }
  }

  const lines = newText.split('\n');
  let cursor = Math.max(0, Math.min(newSelectionStart, newText.length));
  const cursorLineIdx = newText.slice(0, cursor).split('\n').length - 1;
  let charOffset = 0;
  let modified = false;

  const normalizedLines = lines.map((line, idx) => {
    const lStart = charOffset;
    charOffset += line.length + 1;
    const parsed = parseLinePrefixes(line);
    if (parsed.hasCheckbox || parsed.hasBullet) {
      const canonical =
        (parsed.hasCheckbox ? parsed.checkboxPrefix : '') +
        (parsed.hasBullet ? BULLET_PREFIX : '') +
        parsed.cleanBody;
      if (canonical !== line) {
        modified = true;
        const diffLen = canonical.length - line.length;
        const minLen =
          (parsed.hasCheckbox ? parsed.checkboxPrefix.length : 0) +
          (parsed.hasBullet ? BULLET_PREFIX.length : 0);
        if (cursor >= lStart) {
          cursor = Math.max(lStart + minLen, cursor + diffLen);
        }
        return canonical;
      }
      return line;
    }
    if (
      idx === cursorLineIdx &&
      line.length === 0 &&
      (isCheckboxModeActive || isBulletModeActive)
    ) {
      const restored =
        (isCheckboxModeActive ? UNCHECKED_PREFIX : '') +
        (isBulletModeActive ? BULLET_PREFIX : '');
      modified = true;
      cursor += restored.length;
      return restored;
    }
    return line;
  });

  const finalText = modified ? normalizedLines.join('\n') : newText;
  const clamped = clampSelectionToMinusOneRule(
    finalText,
    cursor,
    modified ? cursor : newSelectionEnd
  );
  const finalBounds = getLineBoundsAtOffset(finalText, clamped.selectionStart);
  return {
    text: finalText,
    selectionStart: clamped.selectionStart,
    selectionEnd: clamped.selectionEnd,
    nextCheckboxModeActive: finalBounds.hasCheckbox,
    nextBulletModeActive: finalBounds.hasBullet,
    didRemovePrefix: false,
  };
}

export type NoteTextAlign = 'left' | 'center' | 'right';

export function normalizeNoteTextAlign(raw?: string | null): NoteTextAlign {
  if (raw === 'center' || raw === 'right') return raw;
  return 'left';
}

/**
 * Updates sparse per-line alignment map (`lineIndex -> 'center' | 'right'`) across plain-text edits
 * so inserting/removing newlines shifts alignment entries cleanly without drifting lines.
 */
export function applyTextEditToLineAlignments(
  oldText: string,
  newText: string,
  oldAlignments: Record<number, NoteTextAlign>,
  activeAlign: NoteTextAlign,
  cursorBeforeEdit?: number
): Record<number, NoteTextAlign> {
  if (newText.length === 0) {
    return activeAlign === 'left' ? {} : { 0: activeAlign };
  }
  if (oldText === newText) {
    return oldAlignments;
  }

  const diff = diffPlainTextEdit(oldText, newText);
  const anchorOffset =
    typeof cursorBeforeEdit === 'number'
      ? Math.max(0, Math.min(cursorBeforeEdit, diff.editStart))
      : diff.editStart;
  const startLine = oldText.slice(0, anchorOffset).split('\n').length - 1;
  const deletedNewlines = (diff.deleted.match(/\n/g) || []).length;
  const insertedNewlines = (diff.inserted.match(/\n/g) || []).length;

  if (deletedNewlines === 0 && insertedNewlines === 0) {
    return oldAlignments;
  }

  const lineDelta = insertedNewlines - deletedNewlines;
  const next: Record<number, NoteTextAlign> = {};
  const startLineAlign = oldAlignments[startLine] ?? activeAlign;
  const isWholeLeadingLineDeleted =
    deletedNewlines > 0 &&
    insertedNewlines === 0 &&
    diff.inserted.length === 0 &&
    diff.deleted.endsWith('\n') &&
    (diff.editStart === 0 || oldText[diff.editStart - 1] === '\n');

  for (const [keyStr, align] of Object.entries(oldAlignments)) {
    const idx = Number(keyStr);
    if (!Number.isInteger(idx) || idx < 0 || align === 'left') continue;
    if (idx < startLine) {
      next[idx] = align;
    } else if (idx === startLine) {
      if (!isWholeLeadingLineDeleted) {
        next[idx] = align;
      }
    } else if (
      idx > startLine + deletedNewlines ||
      (isWholeLeadingLineDeleted && idx === startLine + deletedNewlines)
    ) {
      next[idx + lineDelta] = align;
    }
  }

  if (insertedNewlines > 0 && startLineAlign !== 'left') {
    for (let i = 1; i <= insertedNewlines; i++) {
      next[startLine + i] = startLineAlign;
    }
  }

  return next;
}

export type NoteCardColor =
  | 'default'
  | 'lavender'
  | 'sky'
  | 'sage'
  | 'amber'
  | 'rose'
  | 'peach';

export interface NoteCardColorOption {
  id: NoteCardColor;
  label: string;
  swatchClass: string;
}

export const NOTE_CARD_COLORS: readonly NoteCardColorOption[] = [
  { id: 'default', label: 'Default', swatchClass: 'bg-white dark:bg-[#1B1524] border-[#D8CEEA] dark:border-[#4B3D60]' },
  { id: 'lavender', label: 'Lavender', swatchClass: 'bg-[#E3D5FF] dark:bg-[#49326E] border-[#C6AEFB] dark:border-[#6D4EA3]' },
  { id: 'sky', label: 'Sky', swatchClass: 'bg-[#D6E9FF] dark:bg-[#234060] border-[#A8CEFB] dark:border-[#3D6591]' },
  { id: 'sage', label: 'Sage', swatchClass: 'bg-[#D7F0E1] dark:bg-[#234636] border-[#A9DCBF] dark:border-[#3B6D55]' },
  { id: 'amber', label: 'Amber', swatchClass: 'bg-[#FCE8BC] dark:bg-[#524020] border-[#ECCB82] dark:border-[#7B6132]' },
  { id: 'rose', label: 'Rose', swatchClass: 'bg-[#FAD6E3] dark:bg-[#522B3C] border-[#EFAAC4] dark:border-[#7D455C]' },
  { id: 'peach', label: 'Peach', swatchClass: 'bg-[#FDE0CE] dark:bg-[#543627] border-[#F0BC9E] dark:border-[#805540]' },
] as const;

export function normalizeNoteCardColor(raw?: string | null): NoteCardColor {
  const clean = (raw || '').trim().toLowerCase();
  switch (clean) {
    case 'lavender':
    case 'sky':
    case 'sage':
    case 'amber':
    case 'rose':
    case 'peach':
      return clean;
    default:
      return 'default';
  }
}

export function applyCardColorToNotes<T extends { id: string; cardColor?: NoteCardColor }>(
  notes: T[],
  ids: string[],
  color: NoteCardColor
): T[] {
  if (ids.length === 0) return notes;
  const idSet = new Set(ids);
  const normalized = normalizeNoteCardColor(color);
  return notes.map((note) => {
    if (!idSet.has(note.id)) return note;
    if (normalizeNoteCardColor(note.cardColor) === normalized) return note;
    return {
      ...note,
      cardColor: normalized === 'default' ? undefined : normalized,
    };
  });
}

export type NoteHighlightColor = 'yellow' | 'purple' | 'green' | 'blue' | 'pink';

export interface NoteHighlightColorOption {
  id: NoteHighlightColor;
  label: string;
  swatchClass: string;
}

export const NOTE_HIGHLIGHT_COLORS: readonly NoteHighlightColorOption[] = [
  { id: 'yellow', label: 'Yellow', swatchClass: 'bg-[#FDE047] border-[#EAB308]' },
  { id: 'purple', label: 'Purple', swatchClass: 'bg-[#C4B5FD] border-[#8B5CF6]' },
  { id: 'green', label: 'Green', swatchClass: 'bg-[#86EFAC] border-[#22C55E]' },
  { id: 'blue', label: 'Blue', swatchClass: 'bg-[#93C5FD] border-[#3B82F6]' },
  { id: 'pink', label: 'Pink', swatchClass: 'bg-[#F9A8D4] border-[#EC4899]' },
] as const;

export function normalizeHighlightColor(raw?: string | null): NoteHighlightColor | null {
  const clean = (raw || '').trim().toLowerCase();
  switch (clean) {
    case 'yellow':
    case 'purple':
    case 'green':
    case 'blue':
    case 'pink':
      return clean;
    default:
      return null;
  }
}
