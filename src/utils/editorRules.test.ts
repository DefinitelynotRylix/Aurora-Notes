import test from 'node:test';
import assert from 'node:assert/strict';
import {
  getLineBoundsAtOffset,
  toggleLineCheckboxAtCursor,
  toggleLineBulletAtCursor,
  handleEnterKeyWithActiveModes,
  clampSelectionToMinusOneRule,
  toggleCheckboxCheckedStateAtOffset,
  getNoteViewFormatAlignment,
  compareReleaseVersions,
  extractReleaseRunNumber,
  computeWordAndLetterCounts,
  encryptStoragePayload,
  decryptStoragePayload,
  cleanupOrphanedPrivateStorageEntries,
  PRIVATE_EXTERNAL_FILE_PREFIX,
  TEMP_CACHE_FILE_PREFIX,
  computeAdaptiveGridColumns,
  computeSingleColumnLayout,
  normalizeTagInput,
  toggleTagMembership,
  addTagToNoteList,
  formatHandwrittenHeaderTagSummary,
  NOTE_CARD_COLORS,
  NOTE_HIGHLIGHT_COLORS,
  normalizeNoteCardColor,
  normalizeHighlightColor,
  applyCardColorToNotes,
  getNotePngExportPalette,
  NOTE_SORT_OPTIONS,
  normalizeNoteSortOption,
  sortNotesForDisplay,
  formatUndoActionMessage,
  BACKUP_FORMAT,
  BACKUP_VERSION,
  buildBackupFilename,
  parseBackupEnvelope,
  mergeNotesFromBackup,
  mergeTagsFromBackup,
} from './editorRules';
import {
  createBackupFileContent,
  decryptBackupEnvelope,
  generateRecommendedPassphrase,
  isGeneratedBackupPassphrase,
  canExportEncryptedBackup,
  buildPassphraseFilename,
  formatPassphraseExportContent,
} from './backup';

test('toggleLineCheckboxAtCursor enables and disables checkbox on every specific line with -1 rule', () => {
  const initial = 'First line\nSecond line\nThird line';

  // Enable checkbox on line 1 (offset 3)
  const step1 = toggleLineCheckboxAtCursor(initial, 3);
  assert.equal(step1.text, '☐ First line\nSecond line\nThird line');
  assert.equal(step1.checkboxEnabledOnLine, true);
  assert.equal(step1.selectionStart, 5);

  // Enable checkbox on line 2 (offset inside "Second line")
  const line2Offset = step1.text.indexOf('Second') + 2;
  const step2 = toggleLineCheckboxAtCursor(step1.text, line2Offset);
  assert.equal(step2.text, '☐ First line\n☐ Second line\nThird line');
  assert.equal(step2.checkboxEnabledOnLine, true);

  // Pressing checkbox again on line 2 disables it on that specific line only
  const step3 = toggleLineCheckboxAtCursor(step2.text, step2.selectionStart);
  assert.equal(step3.text, '☐ First line\nSecond line\nThird line');
  assert.equal(step3.checkboxEnabledOnLine, false);

  // Pressing checkbox again on line 2 re-enables it
  const step4 = toggleLineCheckboxAtCursor(step3.text, step3.selectionStart);
  assert.equal(step4.text, '☐ First line\n☐ Second line\nThird line');
  assert.equal(step4.checkboxEnabledOnLine, true);
});

test('checkbox can be disabled when both checkbox and bullet list are enabled on the same line', () => {
  const initial = 'Item text';

  // Enable bullet list first
  const withBullet = toggleLineBulletAtCursor(initial, 4);
  assert.equal(withBullet.text, '• Item text');
  assert.equal(withBullet.bulletEnabledOnLine, true);

  // Enable checkbox on the same line -> both checkbox and bullet coexist on the same line
  const withBoth = toggleLineCheckboxAtCursor(withBullet.text, withBullet.selectionStart);
  assert.equal(withBoth.text, '☐ • Item text');
  assert.equal(withBoth.checkboxEnabledOnLine, true);

  const bounds = getLineBoundsAtOffset(withBoth.text, withBoth.selectionStart);
  assert.equal(bounds.hasCheckbox, true);
  assert.equal(bounds.hasBullet, true);

  // Disable checkbox while bullet is on the same line -> checkbox is removed, bullet remains intact
  const disabledCb = toggleLineCheckboxAtCursor(withBoth.text, withBoth.selectionStart);
  assert.equal(disabledCb.text, '• Item text');
  assert.equal(disabledCb.checkboxEnabledOnLine, false);

  // Also test disabling bullet when both are active -> bullet is removed, checkbox remains intact
  const reEnabledBoth = toggleLineCheckboxAtCursor(disabledCb.text, disabledCb.selectionStart);
  assert.equal(reEnabledBoth.text, '☐ • Item text');
  const disabledBullet = toggleLineBulletAtCursor(reEnabledBoth.text, reEnabledBoth.selectionStart);
  assert.equal(disabledBullet.text, '☐ Item text');
  assert.equal(disabledBullet.bulletEnabledOnLine, false);
});

test('handleEnterKeyWithActiveModes continues bullet list and checkbox on every new line without deleting empty bullets', () => {
  // Bullet active on an empty bullet line: pressing Enter keeps the bullet and creates a new bullet line
  const emptyBullet = '• ';
  const afterEnter1 = handleEnterKeyWithActiveModes(emptyBullet, emptyBullet.length, false, true);
  assert.equal(afterEnter1.text, '• \n• ');
  assert.equal(afterEnter1.cursorOffset, 5);

  // Pressing Enter again keeps going on every line until disabled
  const afterEnter2 = handleEnterKeyWithActiveModes(afterEnter1.text, afterEnter1.cursorOffset, false, true);
  assert.equal(afterEnter2.text, '• \n• \n• ');

  // Both checkbox and bullet active
  const bothLine = '☐ • First item';
  const afterEnterBoth = handleEnterKeyWithActiveModes(bothLine, bothLine.length, true, true);
  assert.equal(afterEnterBoth.text, '☐ • First item\n☐ • ');
});

test('clampSelectionToMinusOneRule prevents cursor from entering -1 prefix slot before checkbox', () => {
  const text = '☐ Task one\n☑ Task two';
  // Trying to put cursor at index 0 or 1 on line 1 clamps to index 2 (after "☐ ")
  assert.deepEqual(clampSelectionToMinusOneRule(text, 0, 0), {
    selectionStart: 2,
    selectionEnd: 2,
  });
  assert.deepEqual(clampSelectionToMinusOneRule(text, 1, 1), {
    selectionStart: 2,
    selectionEnd: 2,
  });

  // Trying to put cursor at start of line 2 (index 11) clamps to index 13 (after "☑ ")
  const line2Start = text.indexOf('☑');
  assert.deepEqual(clampSelectionToMinusOneRule(text, line2Start, line2Start), {
    selectionStart: line2Start + 2,
    selectionEnd: line2Start + 2,
  });
});

test('toggleCheckboxCheckedStateAtOffset toggles ☐ and ☑ on the targeted line', () => {
  const text = '☐ Buy milk\n☐ Call mom';
  const toggled1 = toggleCheckboxCheckedStateAtOffset(text, 2);
  assert.equal(toggled1.toggled, true);
  assert.equal(toggled1.isChecked, true);
  assert.equal(toggled1.text, '☑ Buy milk\n☐ Call mom');

  const toggledBack = toggleCheckboxCheckedStateAtOffset(toggled1.text, 2);
  assert.equal(toggledBack.isChecked, false);
  assert.equal(toggledBack.text, '☐ Buy milk\n☐ Call mom');
});


test('getNoteViewFormatAlignment keeps first note single-column in masonry grid view and only expands in column view', () => {
  // In Masonry Grid view (isGridView = true), the first note and second note stay single-column (do not stretch full width)
  const gridFirst = getNoteViewFormatAlignment(0, 4, true);
  const gridSecond = getNoteViewFormatAlignment(1, 4, true);
  assert.equal(gridFirst.isFirstNote, true);
  assert.equal(gridFirst.spansFullHorizontalWidth, false);
  assert.equal(gridSecond.spansFullHorizontalWidth, false);

  // Even with 1 note in Masonry Grid view, it stays at single-column size
  const singleGrid = getNoteViewFormatAlignment(0, 1, true);
  assert.equal(singleGrid.spansFullHorizontalWidth, false);

  // When switching to Single-Column view (isGridView = false), the first note expands horizontally and others align to it
  const colFirst = getNoteViewFormatAlignment(0, 4, false);
  const colSecond = getNoteViewFormatAlignment(1, 4, false);
  assert.equal(colFirst.isFirstNote, true);
  assert.equal(colFirst.spansFullHorizontalWidth, true);
  assert.equal(colSecond.spansFullHorizontalWidth, true);
  assert.equal(colSecond.alignsToFirstNoteBounds, true);
});

test('compareReleaseVersions detects newer GitHub Releases across standard semver and CI run numbers', () => {
  // Standard semver
  assert.equal(compareReleaseVersions('v1.3.30', '1.3.29'), 1);
  assert.equal(compareReleaseVersions('v1.3.30', '1.3.30'), 0);
  assert.equal(compareReleaseVersions('v1.3.28', '1.3.29'), -1);
  assert.equal(compareReleaseVersions('v1.4.0', '1.3.99'), 1);
  assert.equal(compareReleaseVersions('v1.4.1', '1.3.99'), 1);
  assert.equal(compareReleaseVersions('v1.4.1', '1.4.0'), 1);

  // CI run_number transition (e.g. v1.2.29 release vs 1.3.28 installed build)
  const runNum = extractReleaseRunNumber('v1.2.29', 'Automated build (#29) of Aurora Notes.apk');
  assert.equal(runNum, 29);
  assert.equal(compareReleaseVersions('v1.2.29', '1.3.28', runNum, 128), 1);
  assert.equal(compareReleaseVersions('v1.4.0', '1.3.99', 100, 199), 1);
});

test('computeWordAndLetterCounts excludes title and accurately counts body words and letters while ignoring HTML and checkbox prefixes', () => {
  assert.deepEqual(computeWordAndLetterCounts('', ''), { words: 0, letters: 0 });
  assert.deepEqual(computeWordAndLetterCounts('Ignored Title Words', ''), { words: 0, letters: 0 });
  assert.deepEqual(computeWordAndLetterCounts('Hello Title', '<div>☐ World test</div>'), {
    words: 2,
    letters: 9, // "World" (5) + "test" (4) = 9, title excluded
  });
});

test('encryptStoragePayload and decryptStoragePayload round-trip note data with ENCv1 prefix', () => {
  const plain = JSON.stringify({ id: 'note-1', title: 'Secret Plan', content: 'Encrypted Room DB' });
  const encrypted = encryptStoragePayload(plain);
  assert.ok(encrypted.startsWith('ENCv1:'));
  assert.notEqual(encrypted, plain);
  assert.equal(decryptStoragePayload(encrypted), plain);
});

test('cleanupOrphanedPrivateStorageEntries removes orphaned note files, empty files, and temp cache files', () => {
  const mockStorage: Record<string, string> = {
    [`${PRIVATE_EXTERNAL_FILE_PREFIX}note_1.json`]: '{"id":"note_1","title":"Keep"}',
    [`${PRIVATE_EXTERNAL_FILE_PREFIX}note_orphan.json`]: '{"id":"note_orphan","title":"Remove"}',
    [`${PRIVATE_EXTERNAL_FILE_PREFIX}note_empty.json`]: '   ',
    [`${TEMP_CACHE_FILE_PREFIX}share_123.md`]: '# Temp share',
    aurora_theme_v1: 'dark',
  };

  const report = cleanupOrphanedPrivateStorageEntries(mockStorage, ['note_1']);
  assert.equal(report.orphanedRemoved, 2);
  assert.equal(report.tempRemoved, 1);
  assert.equal(report.remainingFileCount, 1);
  assert.ok(report.cleanedKeys.includes(`${PRIVATE_EXTERNAL_FILE_PREFIX}note_orphan.json`));
  assert.ok(report.cleanedKeys.includes(`${PRIVATE_EXTERNAL_FILE_PREFIX}note_empty.json`));
  assert.ok(report.cleanedKeys.includes(`${TEMP_CACHE_FILE_PREFIX}share_123.md`));
  assert.ok(!report.cleanedKeys.includes(`${PRIVATE_EXTERNAL_FILE_PREFIX}note_1.json`));
});

import {
  createEditorHistory,
  pushEditorHistory,
  breakEditorHistoryGroup,
  undoEditorHistory,
  redoEditorHistory,
  canUndoEditorHistory,
  canRedoEditorHistory,
} from './editorRules';

test('hitting Enter repeatedly (10+ times) with checkbox and bullet active never cuts off or disables either mode', () => {
  let state = { text: '☐ • ', cursorOffset: 4 };
  for (let i = 0; i < 10; i++) {
    state = handleEnterKeyWithActiveModes(state.text, state.cursorOffset, true, true);
  }
  const lines = state.text.split('\n');
  assert.equal(lines.length, 11);
  for (const line of lines) {
    assert.equal(line, '☐ • ');
  }
});

test('EditorHistory legacy push without textEdit preserves discrete steps and redo behavior', () => {
  type Snap = { title: string; body: string };
  const eq = (a: Snap, b: Snap) => a.title === b.title && a.body === b.body;
  let h = createEditorHistory<Snap>({ title: '', body: '' });

  assert.equal(canUndoEditorHistory(h), false);
  assert.equal(canRedoEditorHistory(h), false);
  assert.equal(h.maxDepth, 500);

  h = pushEditorHistory(h, { title: '', body: 'H' }, { now: 1000, isEqual: eq });
  h = pushEditorHistory(h, { title: '', body: 'Hi' }, { now: 1010, isEqual: eq });
  h = pushEditorHistory(h, { title: '', body: 'Hi ' }, { now: 1020, isEqual: eq });

  assert.equal(h.past.length, 3);
  h = undoEditorHistory(h);
  assert.equal(h.present.body, 'Hi');
  h = redoEditorHistory(h);
  assert.equal(h.present.body, 'Hi ');

  const beforeNoop = h;
  h = pushEditorHistory(h, { title: '', body: 'Hi ' }, { now: 1060, isEqual: eq });
  assert.equal(h, beforeNoop);
});

test('EditorHistory groups a whole word typed in one go so Undo deletes the whole word and Redo restores it', () => {
  type Snap = { title: string; body: string };
  const eq = (a: Snap, b: Snap) => a.title === b.title && a.body === b.body;
  const typeChar = (h: ReturnType<typeof createEditorHistory<Snap>>, ch: string) => {
    const oldText = h.present.body;
    const newText = oldText + ch;
    return pushEditorHistory(
      h,
      { title: h.present.title, body: newText },
      { isEqual: eq, textEdit: { oldText, newText, field: 'body' } }
    );
  };

  let h = createEditorHistory<Snap>({ title: '', body: '' });
  for (const ch of 'Hello') {
    h = typeChar(h, ch);
  }
  assert.equal(h.present.body, 'Hello');
  assert.equal(h.past.length, 1);

  // One Undo deletes the whole word "Hello"
  h = undoEditorHistory(h);
  assert.equal(h.present.body, '');
  assert.equal(canUndoEditorHistory(h), false);

  // One Redo restores the whole word "Hello"
  h = redoEditorHistory(h);
  assert.equal(h.present.body, 'Hello');
  assert.equal(canRedoEditorHistory(h), false);
});

test('EditorHistory deletes space, dot, question mark, and punctuation first, then the word behind it next', () => {
  type Snap = { title: string; body: string };
  const eq = (a: Snap, b: Snap) => a.title === b.title && a.body === b.body;
  const typeChar = (h: ReturnType<typeof createEditorHistory<Snap>>, ch: string) => {
    const oldText = h.present.body;
    const newText = oldText + ch;
    return pushEditorHistory(
      h,
      { title: h.present.title, body: newText },
      { isEqual: eq, textEdit: { oldText, newText, field: 'body' } }
    );
  };

  let h = createEditorHistory<Snap>({ title: '', body: '' });
  // Type "Hello" + "," + " " + "árvíz" + "?" + "."
  for (const ch of 'Hello, árvíz?.') {
    h = typeChar(h, ch);
  }
  assert.equal(h.present.body, 'Hello, árvíz?.');

  // Undo step by step: ".", "?", "árvíz", " ", ",", "Hello"
  h = undoEditorHistory(h);
  assert.equal(h.present.body, 'Hello, árvíz?');
  h = undoEditorHistory(h);
  assert.equal(h.present.body, 'Hello, árvíz');
  h = undoEditorHistory(h);
  assert.equal(h.present.body, 'Hello, ');
  h = undoEditorHistory(h);
  assert.equal(h.present.body, 'Hello,');
  h = undoEditorHistory(h);
  assert.equal(h.present.body, 'Hello');
  h = undoEditorHistory(h);
  assert.equal(h.present.body, '');

  // Redo step by step brings each unit back in exact order
  h = redoEditorHistory(h);
  assert.equal(h.present.body, 'Hello');
  h = redoEditorHistory(h);
  assert.equal(h.present.body, 'Hello,');
  h = redoEditorHistory(h);
  assert.equal(h.present.body, 'Hello, ');
  h = redoEditorHistory(h);
  assert.equal(h.present.body, 'Hello, árvíz');
  h = redoEditorHistory(h);
  assert.equal(h.present.body, 'Hello, árvíz?');
  h = redoEditorHistory(h);
  assert.equal(h.present.body, 'Hello, árvíz?.');
});

test('EditorHistory isolates pasted items so Undo erases only the pasted item and Redo restores it', () => {
  type Snap = { title: string; body: string };
  const eq = (a: Snap, b: Snap) => a.title === b.title && a.body === b.body;
  const typeChar = (h: ReturnType<typeof createEditorHistory<Snap>>, ch: string) => {
    const oldText = h.present.body;
    const newText = oldText + ch;
    return pushEditorHistory(
      h,
      { title: h.present.title, body: newText },
      { isEqual: eq, textEdit: { oldText, newText, field: 'body' } }
    );
  };
  const pasteText = (h: ReturnType<typeof createEditorHistory<Snap>>, pasted: string) => {
    const oldText = h.present.body;
    const newText = oldText + pasted;
    return pushEditorHistory(
      h,
      { title: h.present.title, body: newText },
      { isEqual: eq, textEdit: { oldText, newText, field: 'body', isPaste: true } }
    );
  };

  let h = createEditorHistory<Snap>({ title: '', body: '' });
  // Type "Hello"
  for (const ch of 'Hello') {
    h = typeChar(h, ch);
  }
  // Paste "World 123!" directly adjacent without a space
  h = pasteText(h, 'World 123!');
  assert.equal(h.present.body, 'HelloWorld 123!');

  // Type "s" right after the paste -> must NOT merge into the pasted item
  h = typeChar(h, 's');
  assert.equal(h.present.body, 'HelloWorld 123!s');

  // 1st Undo removes "s"
  h = undoEditorHistory(h);
  assert.equal(h.present.body, 'HelloWorld 123!');

  // 2nd Undo removes ONLY the pasted item "World 123!"
  h = undoEditorHistory(h);
  assert.equal(h.present.body, 'Hello');

  // Redo brings back ONLY the pasted item
  h = redoEditorHistory(h);
  assert.equal(h.present.body, 'HelloWorld 123!');

  // Pasting a single character also stays isolated from the word behind it
  let h2 = createEditorHistory<Snap>({ title: '', body: '' });
  for (const ch of 'Note') {
    h2 = typeChar(h2, ch);
  }
  h2 = pasteText(h2, 'X');
  assert.equal(h2.present.body, 'NoteX');
  h2 = undoEditorHistory(h2);
  assert.equal(h2.present.body, 'Note');
  h2 = redoEditorHistory(h2);
  assert.equal(h2.present.body, 'NoteX');
});

test('EditorHistory breaks word grouping on cursor jump, field switch, newline, save, and separates backspace deletes', () => {
  type Snap = { title: string; body: string };
  const eq = (a: Snap, b: Snap) => a.title === b.title && a.body === b.body;
  let h = createEditorHistory<Snap>({ title: '', body: '' });

  // Type "world" in body
  for (const ch of 'world') {
    const oldText = h.present.body;
    const newText = oldText + ch;
    h = pushEditorHistory(h, { title: '', body: newText }, {
      isEqual: eq,
      textEdit: { oldText, newText, field: 'body' },
    });
  }
  // Jump cursor to index 0 and type "my" -> does not coalesce with "world"
  for (let i = 0; i < 'my'.length; i++) {
    const ch = 'my'[i];
    const oldText = h.present.body;
    const newText = oldText.slice(0, i) + ch + oldText.slice(i);
    h = pushEditorHistory(h, { title: '', body: newText }, {
      isEqual: eq,
      textEdit: { oldText, newText, field: 'body' },
    });
  }
  assert.equal(h.present.body, 'myworld');
  h = undoEditorHistory(h);
  assert.equal(h.present.body, 'world');
  h = redoEditorHistory(h);
  assert.equal(h.present.body, 'myworld');

  // Save breaks active typing group
  h = breakEditorHistoryGroup(h);
  h = pushEditorHistory(h, { title: '', body: 'myworlds' }, {
    isEqual: eq,
    textEdit: { oldText: 'myworld', newText: 'myworlds', field: 'body' },
  });
  h = undoEditorHistory(h);
  assert.equal(h.present.body, 'myworld');

  // Switch to title field -> separate group
  h = pushEditorHistory(h, { title: 'A', body: 'myworld' }, {
    isEqual: eq,
    textEdit: { oldText: '', newText: 'A', field: 'title' },
  });
  h = pushEditorHistory(h, { title: 'AB', body: 'myworld' }, {
    isEqual: eq,
    textEdit: { oldText: 'A', newText: 'AB', field: 'title' },
  });
  h = undoEditorHistory(h);
  assert.equal(h.present.title, '');
  assert.equal(h.present.body, 'myworld');
});

test('EditorHistory clears redo stack on new branch and enforces maxDepth cap', () => {
  type Snap = { title: string; body: string };
  const eq = (a: Snap, b: Snap) => a.title === b.title && a.body === b.body;
  let h = createEditorHistory<Snap>({ title: 'Init', body: '' }, 3);

  h = pushEditorHistory(h, { title: 'Init', body: 'a' }, { isEqual: eq });
  h = pushEditorHistory(h, { title: 'Init', body: 'ab' }, { isEqual: eq });
  h = undoEditorHistory(h);
  assert.equal(h.present.body, 'a');
  assert.equal(canRedoEditorHistory(h), true);

  // Branching edit clears redo stack
  h = pushEditorHistory(h, { title: 'Init', body: 'ac' }, { isEqual: eq });
  assert.equal(canRedoEditorHistory(h), false);

  // Pushing past maxDepth = 3 trims oldest entries
  h = pushEditorHistory(h, { title: 'Init', body: 'acd' }, { isEqual: eq });
  h = pushEditorHistory(h, { title: 'Init', body: 'acde' }, { isEqual: eq });
  h = pushEditorHistory(h, { title: 'Init', body: 'acdef' }, { isEqual: eq });
  assert.equal(h.past.length, 3);
  assert.equal(h.past[0].body, 'ac');
});

import { normalizeLineEndingsWithCursor } from './editorRules';

test('pressing Enter on plain text inserts exactly one newline row and Undo removes it cleanly', () => {
  const step1 = handleEnterKeyWithActiveModes('Line 1', 6, false, false);
  assert.equal(step1.text, 'Line 1\n');
  assert.equal(step1.cursorOffset, 7);
  assert.equal(step1.text.split('\n').length, 2);

  const step2 = handleEnterKeyWithActiveModes('Line 1\nLine 2', 13, false, false);
  assert.equal(step2.text, 'Line 1\nLine 2\n');
  assert.equal(step2.cursorOffset, 14);
  assert.equal(step2.text.split('\n').length, 3);

  // Mid-line split inserts exactly one row break
  const mid = handleEnterKeyWithActiveModes('HelloWorld', 5, false, false);
  assert.equal(mid.text, 'Hello\nWorld');
  assert.equal(mid.cursorOffset, 6);
  assert.equal(mid.text.split('\n').length, 2);
});

test('normalizeLineEndingsWithCursor converts CRLF and CR into single LF with exact cursor adjustment', () => {
  const crlf = normalizeLineEndingsWithCursor('Hello\r\nWorld', 7);
  assert.equal(crlf.text, 'Hello\nWorld');
  assert.equal(crlf.cursorOffset, 6);

  const crlfEnd = normalizeLineEndingsWithCursor('Line1\r\n\r\nLine2', 14);
  assert.equal(crlfEnd.text, 'Line1\n\nLine2');
  assert.equal(crlfEnd.cursorOffset, 12);

  const loneCr = normalizeLineEndingsWithCursor('A\rB', 2);
  assert.equal(loneCr.text, 'A\nB');
  assert.equal(loneCr.cursorOffset, 2);

  const clean = normalizeLineEndingsWithCursor('Plain\nText', 6);
  assert.equal(clean.text, 'Plain\nText');
  assert.equal(clean.cursorOffset, 6);
});

import {
  computeDropGlowRipple,
  computeFlipMorphTransform,
  applyArchivePreservingPin,
  applyUnarchivePreservingPin,
} from './editorRules';

test('computeDropGlowRipple lights dropped card corners and radiates directional glow to nearby notes', () => {
  const droppedPeak = computeDropGlowRipple(160, 720, true, 0, 0, 500);
  assert.ok(droppedPeak.intensity > 0.9, 'dropped card should peak brightly on landing');
  assert.equal(droppedPeak.cornerWeights.topLeft, 1);
  assert.equal(droppedPeak.cornerWeights.bottomRight, 1);

  const droppedEnd = computeDropGlowRipple(720, 720, true, 0, 0, 500);
  assert.equal(droppedEnd.intensity, 0);

  // Neighbor directly to the right of the dropped card -> left corners face the dropped card and glow brighter
  const rightNeighbor = computeDropGlowRipple(220, 720, false, 180, 0, 500);
  assert.ok(rightNeighbor.intensity > 0.25, 'nearby note should receive sympathetic glow');
  assert.ok(rightNeighbor.waveOffsetPx > 0, 'nearby note should feel subtle drop energy');
  assert.ok(rightNeighbor.scaleBoost > 0);
  assert.ok(
    rightNeighbor.cornerWeights.topLeft > rightNeighbor.cornerWeights.topRight,
    'facing corners should glow brighter than far corners'
  );

  // Far note outside radius receives zero glow
  const farNote = computeDropGlowRipple(220, 720, false, 650, 0, 500);
  assert.equal(farNote.intensity, 0);
  assert.equal(farNote.waveOffsetPx, 0);
});

test('computeFlipMorphTransform starts at exact prior geometry and settles smoothly to target geometry', () => {
  const gridRect = { left: 210, top: 0, width: 200, height: 160 };
  const colRect = { left: 0, top: 174, width: 414, height: 120 };

  const start = computeFlipMorphTransform(gridRect, colRect, 0);
  assert.equal(start.x, 210);
  assert.equal(start.y, 0);
  assert.ok(Math.abs(start.scaleX - 200 / 414) < 0.001, 'frame 0 scaleX matches previous card width');

  const mid = computeFlipMorphTransform(gridRect, colRect, 0.5);
  assert.ok(mid.x > 0 && mid.x < 210);
  assert.ok(mid.y > 0 && mid.y < 174);
  assert.ok(mid.scaleX > start.scaleX && mid.scaleX < 1);

  const end = computeFlipMorphTransform(gridRect, colRect, 1);
  assert.equal(end.x, 0);
  assert.equal(end.y, 174);
  assert.equal(end.scaleX, 1);
  assert.equal(end.scaleY, 1);
});

test('archiving a pinned note and restoring it preserves the pin state', () => {
  const notes = [
    { id: 'n1', title: 'Pinned Note', isPinned: true, isArchived: false },
    { id: 'n2', title: 'Regular Note', isPinned: false, isArchived: false },
  ];

  const archived = applyArchivePreservingPin(notes, ['n1']);
  assert.equal(archived[0].isArchived, true);
  assert.equal(archived[0].isPinned, true, 'pin state should be retained while archived');
  assert.equal(archived[1].isArchived, false);

  const restored = applyUnarchivePreservingPin(archived, ['n1']);
  assert.equal(restored[0].isArchived, false);
  assert.equal(restored[0].isPinned, true, 'restored note must keep its pin active');
});

import {
  computePreloadedTabLayerTransform,
  resolveFirstSelectedNoteForShare,
} from './editorRules';

test('computePreloadedTabLayerTransform glides active and outgoing preloaded tabs smoothly with subtle depth scale while parking inactive tabs offscreen', () => {
  // Settled on tab 0 (Notes)
  const settledNotes = computePreloadedTabLayerTransform(0, 0, 0, 1, 400);
  assert.equal(settledNotes.alpha, 1);
  assert.equal(settledNotes.translationXPx, 0);
  assert.equal(settledNotes.scale, 1);
  assert.equal(settledNotes.isInteractive, true);

  const settledSettings = computePreloadedTabLayerTransform(3, 0, 0, 1, 400);
  assert.equal(settledSettings.alpha, 0);
  assert.equal(settledSettings.translationXPx, 1000);
  assert.equal(settledSettings.scale, 1);
  assert.equal(settledSettings.isInteractive, false);

  // Mid-transition Notes (0) -> Settings (3) at progress 0.5
  const midOutgoing = computePreloadedTabLayerTransform(0, 0, 3, 0.5, 400);
  const midIncoming = computePreloadedTabLayerTransform(3, 0, 3, 0.5, 400);
  const midSkippedArchive = computePreloadedTabLayerTransform(1, 0, 3, 0.5, 400);
  assert.equal(midOutgoing.alpha, 0.5);
  assert.ok(midOutgoing.translationXPx < -25, 'outgoing left tab glides smoothly to the left');
  assert.ok(midOutgoing.scale < 1 && midOutgoing.scale > 0.98, 'outgoing tab recedes slightly in depth');
  assert.equal(midIncoming.alpha, 0.5);
  assert.ok(midIncoming.translationXPx > 40, 'incoming right tab glides smoothly in from the right');
  assert.ok(midIncoming.scale > 0.97 && midIncoming.scale < 1, 'incoming tab scales smoothly into place');
  assert.equal(midIncoming.isInteractive, true);
  assert.equal(midSkippedArchive.alpha, 0, 'skipped middle tab stays hidden offscreen');
  assert.equal(midSkippedArchive.translationXPx, 1000);

  // Settled on Settings (3)
  const doneSettings = computePreloadedTabLayerTransform(3, 0, 3, 1, 400);
  const doneNotes = computePreloadedTabLayerTransform(0, 0, 3, 1, 400);
  assert.equal(doneSettings.alpha, 1);
  assert.equal(doneSettings.translationXPx, 0);
  assert.equal(doneSettings.scale, 1);
  assert.equal(doneNotes.alpha, 0);
  assert.equal(doneNotes.translationXPx, 1000);
});

test('resolveFirstSelectedNoteForShare exports strictly the firstly selected note even when 2+ notes are selected', () => {
  const notes = [
    { id: 'note-1', title: 'Alpha (first in grid)' },
    { id: 'note-2', title: 'Beta (second in grid)' },
    { id: 'note-3', title: 'Gamma (selected first!)' },
  ];

  // User selected note-3 first, then rapidly selected note-1 and note-2 and tapped Share
  const result = resolveFirstSelectedNoteForShare(notes, ['note-3', 'note-1', 'note-2']);
  assert.equal(result.length, 1, 'must never export more than one note');
  assert.equal(result[0].id, 'note-3', 'must export the firstly selected note, not grid-order note-1');

  // If first ID is stale/deleted, falls back cleanly to next valid selected ID (still max 1)
  const fallback = resolveFirstSelectedNoteForShare(notes, ['deleted-id', 'note-2', 'note-1']);
  assert.equal(fallback.length, 1);
  assert.equal(fallback[0].id, 'note-2');

  // Empty selection returns empty list
  assert.deepEqual(resolveFirstSelectedNoteForShare(notes, []), []);
});

import {
  extractBoundedCardPreview,
  parseMarkdownToNoteDraft,
  parseAppLaunchAction,
} from './editorRules';

test('extractBoundedCardPreview truncates 35K+ character notes fast and keeps card DOM lightweight', () => {
  const hugeContent = `<div>First line with https://aurora.dev link</div><div>${'Lorem ipsum dolor sit amet '.repeat(1400)}</div>`;
  assert.ok(hugeContent.length > 35000, 'test payload should exceed 35K chars');

  const t0 = performance.now();
  const preview = extractBoundedCardPreview(hugeContent, 240, 4);
  const elapsedMs = performance.now() - t0;

  assert.ok(elapsedMs < 25, `expected fast preview extraction (<25ms), took ${elapsedMs.toFixed(2)}ms`);
  assert.ok(preview.length <= 245, `preview length (${preview.length}) must stay tightly bounded`);
  assert.ok(preview.includes('https://aurora.dev'), 'leading link should remain intact');
  assert.ok(preview.endsWith('…'), 'truncated preview should end with ellipsis');
  assert.ok(!preview.includes('<div>'), 'HTML tags must be stripped');
});

test('extractBoundedCardPreview never leaks unclosed HTML tags from sliced checklist markup', () => {
  const mkItem = (label: string) =>
    `<div class="aurora-checklist-line flex items-center gap-2 my-0.5 group" data-checklist="true" data-bullet="false" data-numbered="false"><input type="checkbox" class="aurora-inline-checkbox cursor-pointer shrink-0 select-none" contenteditable="false"><div class="aurora-checklist-text flex-1 focus:outline-none min-w-[20px] text-sm sm:text-base leading-relaxed text-[#1E1A24] dark:text-[#F7EEFC] select-text">${label}</div></div>`;
  const todoHtml = [
    '<div class="font-bold">Top Priority</div>',
    mkItem(''),
    mkItem(''),
    '<div class="font-bold">Today</div>',
    mkItem(''),
    mkItem(''),
    mkItem(''),
    mkItem(''),
    mkItem(''),
    mkItem('Buy groceries'),
    '<div class="font-bold">Later</div>',
  ].join('');
  const preview = extractBoundedCardPreview(todoHtml, 240, 4);
  assert.ok(!preview.includes('<div'), `raw tag leaked into preview: ${preview}`);
  assert.ok(!preview.includes('aurora-checklist-text'), `class leaked into preview: ${preview}`);
  assert.ok(preview.includes('Top Priority') && preview.includes('Today'));
});

test('parseMarkdownToNoteDraft parses Aurora-exported and generic .md files accurately', () => {
  const auroraExport = [
    '# Project Roadmap',
    '',
    '> **Category:** Work | **Tags:** #release #android | **Updated:** 2026-11-28 09:00',
    '',
    'First paragraph of notes.',
    '- [ ] Ship zero-lag grid morph',
    '- [x] Add home screen shortcut',
    '- Plain bullet item',
    '',
    '### Checklist',
    '- [ ] Verify file manager open-with',
    '- [x] Run unit tests',
  ].join('\r\n');

  const parsed = parseMarkdownToNoteDraft(auroraExport, 'Project_Roadmap.md');
  assert.equal(parsed.title, 'Project Roadmap');
  assert.equal(parsed.category, 'Work');
  assert.deepEqual(parsed.tags, ['release', 'android']);
  assert.ok(parsed.content.includes('☐ Ship zero-lag grid morph'));
  assert.ok(parsed.content.includes('☑ Add home screen shortcut'));
  assert.ok(parsed.content.includes('• Plain bullet item'));
  assert.ok(!parsed.content.includes('**Updated:**'), 'export metadata header should not leak into body');
  assert.equal(parsed.checklist.length, 2);
  assert.equal(parsed.checklist[0].completed, false);
  assert.equal(parsed.checklist[1].completed, true);

  // Generic external .md without H1 falls back to cleaned filename
  const generic = parseMarkdownToNoteDraft('Just some raw markdown text\n- Item A', 'Meeting_Notes_2026.md');
  assert.equal(generic.title, 'Meeting Notes 2026');
  assert.equal(generic.content, 'Just some raw markdown text\n• Item A');
});

test('parseAppLaunchAction recognizes create_note and create_handwriting_note shortcut deep links', () => {
  assert.equal(parseAppLaunchAction('?action=create_note'), 'create_note');
  assert.equal(parseAppLaunchAction('?action=new_note'), 'create_note');
  assert.equal(parseAppLaunchAction('?action=create_handwriting_note'), 'create_handwriting_note');
  assert.equal(parseAppLaunchAction('?action=new_handwriting_note'), 'create_handwriting_note');
  assert.equal(parseAppLaunchAction('?action=create_handwriting'), 'create_handwriting_note');
  assert.equal(parseAppLaunchAction('?foo=bar'), null);
  assert.equal(parseAppLaunchAction(''), null);
});

test('computeAdaptiveGridColumns and computeSingleColumnLayout adapt across phone, tablet portrait, and tablet landscape', () => {
  // Single column mode is always 1 regardless of screen width
  assert.equal(computeAdaptiveGridColumns(390, false), 1);
  assert.equal(computeAdaptiveGridColumns(768, false), 1);
  assert.equal(computeAdaptiveGridColumns(1280, false), 1);

  // Masonry grid scales 2 -> 3 -> 4 columns across phone, portrait tablet, landscape tablet
  assert.equal(computeAdaptiveGridColumns(360, true), 2);
  assert.equal(computeAdaptiveGridColumns(599, true), 2);
  assert.equal(computeAdaptiveGridColumns(720, true), 3);
  assert.equal(computeAdaptiveGridColumns(900, true), 3);
  assert.equal(computeAdaptiveGridColumns(980, true), 4);
  assert.equal(computeAdaptiveGridColumns(1280, true), 4);

  // Single-column layout stays full-width on phone and centers cleanly on wide tablets
  assert.deepEqual(computeSingleColumnLayout(360, 760), { itemWidth: 360, offsetX: 0 });
  assert.deepEqual(computeSingleColumnLayout(760, 760), { itemWidth: 760, offsetX: 0 });
  assert.deepEqual(computeSingleColumnLayout(1100, 760), { itemWidth: 760, offsetX: 170 });
});

import {
  getNoteReadOnlyState,
  shouldSkipStartupNoteFileWrite,
} from './editorRules';

test('getNoteReadOnlyState enforces read-only for trashed and archived notes while allowing active edits', () => {
  assert.deepEqual(getNoteReadOnlyState({ isArchived: false, isDeleted: false }), {
    isReadOnly: false,
    mode: 'editable',
  });
  assert.deepEqual(getNoteReadOnlyState({}), {
    isReadOnly: false,
    mode: 'editable',
  });
  assert.deepEqual(getNoteReadOnlyState({ isArchived: true, isDeleted: false }), {
    isReadOnly: true,
    mode: 'archived',
  });
  assert.deepEqual(getNoteReadOnlyState({ isArchived: false, isDeleted: true }), {
    isReadOnly: true,
    mode: 'trashed',
  });
  // Trashed takes precedence when a previously archived note was deleted
  assert.deepEqual(getNoteReadOnlyState({ isArchived: true, isDeleted: true }), {
    isReadOnly: true,
    mode: 'trashed',
  });
});

test('shouldSkipStartupNoteFileWrite skips rewriting unchanged encrypted files and rewrites stale or unencrypted files', () => {
  assert.equal(
    shouldSkipStartupNoteFileWrite({
      fileExists: true,
      fileSizeBytes: 512,
      fileLastModifiedMs: 2000,
      noteUpdatedAtMs: 1500,
      requireEncrypted: true,
      fileStartsWithEncPrefix: true,
    }),
    true
  );

  // Stale file (older than note.updatedAt) must be rewritten
  assert.equal(
    shouldSkipStartupNoteFileWrite({
      fileExists: true,
      fileSizeBytes: 512,
      fileLastModifiedMs: 1000,
      noteUpdatedAtMs: 1500,
      requireEncrypted: true,
      fileStartsWithEncPrefix: true,
    }),
    false
  );

  // Unencrypted file when encryption is required must be rewritten
  assert.equal(
    shouldSkipStartupNoteFileWrite({
      fileExists: true,
      fileSizeBytes: 512,
      fileLastModifiedMs: 2000,
      noteUpdatedAtMs: 1500,
      requireEncrypted: true,
      fileStartsWithEncPrefix: false,
    }),
    false
  );

  // Missing or empty file must be rewritten
  assert.equal(
    shouldSkipStartupNoteFileWrite({
      fileExists: false,
      fileSizeBytes: 0,
      fileLastModifiedMs: 0,
      noteUpdatedAtMs: 1500,
      requireEncrypted: true,
      fileStartsWithEncPrefix: false,
    }),
    false
  );
});

import {
  resolveHorizontalTabSwipe,
  resolveViewModeSelectionPlan,
} from './editorRules';

test('resolveHorizontalTabSwipe navigates adjacent menus while respecting edge guards and vertical scroll', () => {
  // Swipe left on Notes (0) -> Archive (1)
  assert.equal(
    resolveHorizontalTabSwipe({
      currentIndex: 0,
      tabCount: 4,
      startX: 220,
      viewportWidth: 390,
      deltaX: -90,
      deltaY: 12,
    }),
    1
  );

  // Swipe right on Archive (1) -> Notes (0)
  assert.equal(
    resolveHorizontalTabSwipe({
      currentIndex: 1,
      tabCount: 4,
      startX: 160,
      viewportWidth: 390,
      deltaX: 85,
      deltaY: -10,
    }),
    0
  );

  // Ignore edge-back zone swipes (left edge <= 28px or right edge >= width - 28px)
  assert.equal(
    resolveHorizontalTabSwipe({
      currentIndex: 1,
      tabCount: 4,
      startX: 14,
      viewportWidth: 390,
      deltaX: 120,
      deltaY: 5,
    }),
    null
  );
  assert.equal(
    resolveHorizontalTabSwipe({
      currentIndex: 1,
      tabCount: 4,
      startX: 375,
      viewportWidth: 390,
      deltaX: -120,
      deltaY: 5,
    }),
    null
  );

  // Ignore diagonal/vertical scrolls and short jitters
  assert.equal(
    resolveHorizontalTabSwipe({
      currentIndex: 1,
      tabCount: 4,
      startX: 200,
      viewportWidth: 390,
      deltaX: -70,
      deltaY: 80,
    }),
    null
  );
  assert.equal(
    resolveHorizontalTabSwipe({
      currentIndex: 1,
      tabCount: 4,
      startX: 200,
      viewportWidth: 390,
      deltaX: -30,
      deltaY: 0,
    }),
    null
  );

  // Bounds check at tab 0 (swiping right) and tab 3 (swiping left)
  assert.equal(
    resolveHorizontalTabSwipe({
      currentIndex: 0,
      tabCount: 4,
      startX: 200,
      viewportWidth: 390,
      deltaX: 100,
      deltaY: 0,
    }),
    null
  );
  assert.equal(
    resolveHorizontalTabSwipe({
      currentIndex: 3,
      tabCount: 4,
      startX: 200,
      viewportWidth: 390,
      deltaX: -100,
      deltaY: 0,
    }),
    null
  );
});

import {
  computeInteractiveTabSwipeProgress,
  resolveInteractiveSwipeTarget,
} from './editorRules';

test('resolveViewModeSelectionPlan starts layout morph immediately without waiting for rollable menu to disappear and blocks spam', () => {
  const switching = resolveViewModeSelectionPlan(true, false, false);
  assert.equal(switching.shouldSwitchMode, true);
  assert.equal(switching.targetIsGrid, false);
  assert.equal(switching.checkmarkHoldMs, 0, 'morph must start immediately with zero pre-delay');
  assert.equal(switching.applyDelayAfterCloseStartMs, 0, 'morph must not wait for rollable menu to disappear');
  assert.ok(switching.closeDurationMs >= 150, 'rollable menu still smoothly closes while locking out spam');

  const sameMode = resolveViewModeSelectionPlan(true, true, false);
  assert.equal(sameMode.shouldSwitchMode, false);
  assert.equal(sameMode.targetIsGrid, true);

  const blockedSpam = resolveViewModeSelectionPlan(true, false, true);
  assert.equal(blockedSpam.shouldSwitchMode, false);
  assert.equal(blockedSpam.closeDurationMs, 0);
});

test('computeInteractiveTabSwipeProgress reveals peeking pages, updates hoveredTabIndex live across multiple tabs, and moves pill continuously', () => {
  // Swiping left halfway from Notes (0) toward Archive (1)
  const midLeft = computeInteractiveTabSwipeProgress({
    currentIndex: 0,
    tabCount: 4,
    dragOffsetPx: -195,
    viewportWidth: 390,
  });
  assert.equal(midLeft.peekTabIndex, 1, 'Archive tab should immediately peek in while dragging left');
  assert.equal(midLeft.hoveredTabIndex, 1, 'hovered tab updates live at midpoint even before releasing');
  assert.ok(Math.abs(midLeft.effectiveDelta - 0.5) < 0.001);
  assert.ok(Math.abs(midLeft.continuousPagePos - 0.5) < 0.001);
  assert.ok(Math.abs(midLeft.pillPosition - 0.5) < 0.001, 'bottom pill should move halfway to Archive');

  // Continuous drag across multiple pages without releasing (Notes 0 -> Trash 2)
  const multiPage = computeInteractiveTabSwipeProgress({
    currentIndex: 0,
    tabCount: 4,
    dragOffsetPx: -740,
    viewportWidth: 390,
  });
  assert.equal(multiPage.hoveredTabIndex, 2, 'Trash tab becomes live hovered tab without releasing');
  assert.ok(multiPage.pillPosition > 1.8 && multiPage.pillPosition < 2.0);

  // Swiping right 30% from Trash (2) toward Archive (1)
  const midRight = computeInteractiveTabSwipeProgress({
    currentIndex: 2,
    tabCount: 4,
    dragOffsetPx: 117,
    viewportWidth: 390,
  });
  assert.equal(midRight.peekTabIndex, 1);
  assert.equal(midRight.hoveredTabIndex, 2);
  assert.ok(Math.abs(midRight.pillPosition - 1.7) < 0.001);

  // Overscrolling right at Notes (0) applies rubber-band damping and keeps pill clamped at 0
  const leftEdgeOverscroll = computeInteractiveTabSwipeProgress({
    currentIndex: 0,
    tabCount: 4,
    dragOffsetPx: 200,
    viewportWidth: 390,
  });
  assert.equal(leftEdgeOverscroll.peekTabIndex, null);
  assert.equal(leftEdgeOverscroll.pillPosition, 0);
  assert.equal(leftEdgeOverscroll.hoveredTabIndex, 0);
  assert.ok(leftEdgeOverscroll.effectiveDelta < 0 && leftEdgeOverscroll.effectiveDelta >= -0.14);

  // Overscrolling left at Settings (3) keeps pill clamped at 3
  const rightEdgeOverscroll = computeInteractiveTabSwipeProgress({
    currentIndex: 3,
    tabCount: 4,
    dragOffsetPx: -200,
    viewportWidth: 390,
  });
  assert.equal(rightEdgeOverscroll.peekTabIndex, null);
  assert.equal(rightEdgeOverscroll.pillPosition, 3);
  assert.equal(rightEdgeOverscroll.hoveredTabIndex, 3);
  assert.ok(rightEdgeOverscroll.effectiveDelta > 0 && rightEdgeOverscroll.effectiveDelta <= 0.14);
});

test('resolveInteractiveSwipeTarget commits on distance threshold, multi-page hover, or fast fling and snaps back on short slow drags', () => {
  // Past 22% threshold -> commits to Archive (1)
  assert.equal(
    resolveInteractiveSwipeTarget({
      currentIndex: 0,
      tabCount: 4,
      effectiveDelta: 0.25,
      velocityPxPerSec: -50,
    }),
    1
  );

  // Multi-page drag past 1.85 pages -> lands on Trash (2)
  assert.equal(
    resolveInteractiveSwipeTarget({
      currentIndex: 0,
      tabCount: 4,
      effectiveDelta: 1.85,
      velocityPxPerSec: 0,
    }),
    2
  );

  // Short drag (10%) with slow velocity -> snaps back to Notes (0)
  assert.equal(
    resolveInteractiveSwipeTarget({
      currentIndex: 0,
      tabCount: 4,
      effectiveDelta: 0.1,
      velocityPxPerSec: -80,
    }),
    0
  );

  // Short drag (8%) with fast left fling -> commits to Archive (1)
  assert.equal(
    resolveInteractiveSwipeTarget({
      currentIndex: 0,
      tabCount: 4,
      effectiveDelta: 0.08,
      velocityPxPerSec: -520,
    }),
    1
  );

  // Short right drag with fast right fling from Archive (1) -> commits to Notes (0)
  assert.equal(
    resolveInteractiveSwipeTarget({
      currentIndex: 1,
      tabCount: 4,
      effectiveDelta: -0.09,
      velocityPxPerSec: 480,
    }),
    0
  );
});

test('handwritten title-tag editor helpers normalize, toggle, add, and format tag summaries cleanly', () => {
  assert.equal(normalizeTagInput('  ##Design  '), 'Design');
  assert.equal(normalizeTagInput('all'), '');
  assert.equal(normalizeTagInput('   '), '');

  assert.deepEqual(toggleTagMembership(['Work'], 'personal'), ['Work', 'personal']);
  assert.deepEqual(toggleTagMembership(['Work', 'Personal'], 'work'), ['Personal']);

  const added = addTagToNoteList(['Work'], ['Work', 'Ideas'], ' #Sprint ');
  assert.equal(added.addedTag, 'Sprint');
  assert.deepEqual(added.nextTags, ['Work', 'Sprint']);
  assert.deepEqual(added.nextAvailableTags, ['Work', 'Ideas', 'Sprint']);

  const matchedExistingCase = addTagToNoteList([], ['Work', 'Ideas'], 'ideas');
  assert.equal(matchedExistingCase.addedTag, 'Ideas');
  assert.deepEqual(matchedExistingCase.nextTags, ['Ideas']);
  assert.deepEqual(matchedExistingCase.nextAvailableTags, ['Work', 'Ideas']);

  assert.equal(formatHandwrittenHeaderTagSummary([]), null);
  assert.equal(formatHandwrittenHeaderTagSummary(['Design']), '#Design');
  assert.equal(formatHandwrittenHeaderTagSummary(['Design', 'Work', 'Ideas']), '#Design +2');
});

import {
  computeViewportLayoutMode,
  computeDropdownMaxHeightPx,
} from './editorRules';

test('computeViewportLayoutMode activates tablet left-tag rail and compact bars ONLY in tablet mode or horizontal mode', () => {
  // Portrait phones (390x844, 412x915, 480x854) -> NEVER activate horizontal/tablet layout
  for (const [w, h] of [
    [390, 844],
    [412, 915],
    [480, 854],
    [360, 800],
  ]) {
    const portrait = computeViewportLayoutMode(w, h);
    assert.equal(portrait.isTabletOrHorizontal, false, `${w}x${h} portrait phone must not use tablet/horizontal mode`);
    assert.equal(portrait.isCompactHeightLandscape, false);
    assert.equal(portrait.useLeftTagRail, false);
    assert.equal(portrait.useCompactHeader, false);
    assert.equal(portrait.useCompactNavbar, false);
  }

  // Narrow & standard Horizontal Phones (568x320, 844x390, 915x412) -> tablet left-side tags + compact header/navbar
  for (const [w, h] of [
    [568, 320],
    [667, 375],
    [844, 390],
    [915, 412],
  ]) {
    const phoneLandscape = computeViewportLayoutMode(w, h);
    assert.equal(phoneLandscape.isTabletOrHorizontal, true, `${w}x${h} horizontal phone must activate tablet/horizontal mode`);
    assert.equal(phoneLandscape.isCompactHeightLandscape, true);
    assert.equal(phoneLandscape.useLeftTagRail, true);
    assert.equal(phoneLandscape.useCompactHeader, true);
    assert.equal(phoneLandscape.useCompactNavbar, true);
  }

  // Portrait Tablet (768x1024) & Full Tablet Landscape (1280x800) -> tablet left-side tags without compact-height squeezing
  for (const [w, h] of [
    [768, 1024],
    [1280, 800],
  ]) {
    const tablet = computeViewportLayoutMode(w, h);
    assert.equal(tablet.isTabletOrHorizontal, true);
    assert.equal(tablet.isCompactHeightLandscape, false);
    assert.equal(tablet.useLeftTagRail, true);
    assert.equal(tablet.useCompactHeader, false);
    assert.equal(tablet.useCompactNavbar, false);
  }
});

test('computeDropdownMaxHeightPx clamps rollable menus inside short landscape viewports', () => {
  assert.equal(computeDropdownMaxHeightPx(390, 56, 12, 120), 322);
  assert.equal(computeDropdownMaxHeightPx(390, 340, 12, 120), 120);
  assert.equal(computeDropdownMaxHeightPx(900, 64, 16, 120), 820);
});

import {
  computeTagRailVisibility,
  computeSyncedPillStep,
} from './editorRules';

test('computeTagRailVisibility enables collapsible left TAGS rail only in tablet or horizontal modes', () => {
  const portrait = computeViewportLayoutMode(390, 844);
  assert.deepEqual(computeTagRailVisibility(portrait, false), {
    showTopHorizontalTags: true,
    showLeftTagRailToggle: false,
    showLeftTagRailPanel: false,
  });

  const phoneLandscape = computeViewportLayoutMode(844, 390);
  assert.deepEqual(computeTagRailVisibility(phoneLandscape, true), {
    showTopHorizontalTags: false,
    showLeftTagRailToggle: true,
    showLeftTagRailPanel: true,
  });
  assert.deepEqual(computeTagRailVisibility(phoneLandscape, false), {
    showTopHorizontalTags: false,
    showLeftTagRailToggle: true,
    showLeftTagRailPanel: false,
  });

  const tablet = computeViewportLayoutMode(1280, 800);
  assert.deepEqual(computeTagRailVisibility(tablet, false), {
    showTopHorizontalTags: false,
    showLeftTagRailToggle: true,
    showLeftTagRailPanel: false,
  });
});

test('computeSyncedPillStep smoothly starts from hand-swipe release with zero backward jump and subtle bounce settle', () => {
  const atStart = computeSyncedPillStep(0.35, 1, 0);
  assert.equal(atStart.leadPos, 0.35, 'must start directly at release position without jumping back');
  assert.equal(atStart.trailPos, 0.35);

  const early = computeSyncedPillStep(0.35, 1, 0.15);
  assert.ok(early.leadPos > 0.35, 'must move strictly forward at start with zero backward pull');
  assert.ok(early.trailPos >= 0.35 && early.trailPos <= early.leadPos);

  const peakWindow = computeSyncedPillStep(0.35, 1, 0.64);
  assert.ok(peakWindow.leadPos > 1.0 && peakWindow.leadPos <= 1.06, 'subtle overshoot bounce past target');

  const atEnd = computeSyncedPillStep(0.35, 1, 1);
  assert.equal(atEnd.leadPos, 1);
  assert.equal(atEnd.trailPos, 1);

  const revPeak = computeSyncedPillStep(1.6, 1, 0.64);
  assert.ok(revPeak.leadPos < 1 && revPeak.leadPos >= 0.94, 'reverse swipe subtly bounces past 1 then settles');
});

import {
  computeNavbarGlowState,
  TAGS_RAIL_EXPANDED_STORAGE_KEY,
  loadTagsRailExpandedState,
  saveTagsRailExpandedState,
} from './editorRules';

test('computeNavbarGlowState tracks active pill center across slots, clamps bounds, and intensifies when held', () => {
  const firstTab = computeNavbarGlowState(0, 1, 4, false);
  const secondTab = computeNavbarGlowState(1, 2, 4, false);
  const lastTab = computeNavbarGlowState(3, 4, 4, false);
  assert.ok(Math.abs(firstTab.centerFraction - 0.125) < 0.001);
  assert.ok(Math.abs(secondTab.centerFraction - 0.375) < 0.001);
  assert.ok(Math.abs(lastTab.centerFraction - 0.875) < 0.001);

  const clampedLow = computeNavbarGlowState(-2, -1, 4, false);
  const clampedHigh = computeNavbarGlowState(5, 6, 4, false);
  assert.equal(clampedLow.centerFraction, 0);
  assert.equal(clampedHigh.centerFraction, 1);

  const stretched = computeNavbarGlowState(1, 2.24, 4, false);
  assert.ok(stretched.spreadFraction > secondTab.spreadFraction, 'stretch widens glow softly');
  assert.ok(stretched.centerFraction > secondTab.centerFraction, 'center tracks stretching pill');

  const held = computeNavbarGlowState(1, 2, 4, true);
  assert.ok(held.borderOpacity > secondTab.borderOpacity);
  assert.ok(held.borderOpacity < 0.85, 'border highlight remains softened rather than harsh');
  assert.ok(secondTab.haloOpacity > 0 && secondTab.haloOpacity < 0.5, 'thin transparent rim glow stays subtle');
  assert.ok(held.haloOpacity > secondTab.haloOpacity);
  assert.equal(secondTab.trackOpacity, 0);
  assert.equal(held.trackOpacity, 0);
});

test('loadTagsRailExpandedState and saveTagsRailExpandedState persist collapsed and reopened states', () => {
  const backing = new Map<string, string>();
  const mockStorage = {
    getItem: (key: string) => backing.get(key) ?? null,
    setItem: (key: string, val: string) => {
      backing.set(key, val);
    },
  };

  // Defaults to expanded when nothing stored
  assert.equal(loadTagsRailExpandedState(mockStorage), true);

  // Closing saves `'false'` and remains closed on reload
  assert.equal(saveTagsRailExpandedState(false, mockStorage), false);
  assert.equal(backing.get(TAGS_RAIL_EXPANDED_STORAGE_KEY), 'false');
  assert.equal(loadTagsRailExpandedState(mockStorage), false);

  // Opening saves `'true'` and remains open on reload
  assert.equal(saveTagsRailExpandedState(true, mockStorage), true);
  assert.equal(backing.get(TAGS_RAIL_EXPANDED_STORAGE_KEY), 'true');
  assert.equal(loadTagsRailExpandedState(mockStorage), true);

  // Storage throwing errors falls back safely to expanded
  const brokenStorage = {
    getItem: () => {
      throw new Error('blocked');
    },
    setItem: () => {
      throw new Error('blocked');
    },
  };
  assert.equal(loadTagsRailExpandedState(brokenStorage), true);
  assert.equal(saveTagsRailExpandedState(false, brokenStorage), false);
});

import {
  computeArchiveTagSummary,
  resolveActiveCategoryAfterChange,
  NOTE_IMAGE_SIZE_BOUNDS,
  getNoteImageClassName,
} from './editorRules';

test('computeArchiveTagSummary removes tags when archived notes are restored or moved to Trash unless another archived note shares the tag', () => {
  const notes = [
    { id: '1', tags: ['Wallpaper', 'Shared'], category: 'Wallpaper', isArchived: true, isDeleted: false },
    { id: '2', tags: ['Shared'], category: 'Shared', isArchived: true, isDeleted: false },
    { id: '3', tags: ['ActiveOnly'], category: 'ActiveOnly', isArchived: false, isDeleted: false },
    { id: '4', tags: ['TrashedOnly'], category: 'TrashedOnly', isArchived: true, isDeleted: true },
  ];

  // Initial archive shows only tags present on non-deleted archived notes
  const initial = computeArchiveTagSummary(notes);
  assert.deepEqual(initial.tags, ['Wallpaper', 'Shared']);
  assert.deepEqual(initial.counts, { All: 2, Wallpaper: 1, Shared: 2 });

  // Restore note 1 (unarchive): #Wallpaper has no other archived note -> removed; #Shared still has note 2 -> kept
  const afterRestoreOne = computeArchiveTagSummary(
    notes.map((n) => (n.id === '1' ? { ...n, isArchived: false } : n))
  );
  assert.deepEqual(afterRestoreOne.tags, ['Shared']);
  assert.deepEqual(afterRestoreOne.counts, { All: 1, Shared: 1 });

  // Move note 2 to Trash: now no archived notes have #Shared -> removed from Archive
  const afterTrashTwo = computeArchiveTagSummary(
    notes.map((n) =>
      n.id === '1'
        ? { ...n, isArchived: false }
        : n.id === '2'
        ? { ...n, isDeleted: true }
        : n
    )
  );
  assert.deepEqual(afterTrashTwo.tags, []);
  assert.deepEqual(afterTrashTwo.counts, { All: 0 });
});

test('resolveActiveCategoryAfterChange resets active filter to All when tag is removed from Archive', () => {
  assert.equal(resolveActiveCategoryAfterChange('Wallpaper', ['Wallpaper', 'Shared']), 'Wallpaper');
  assert.equal(resolveActiveCategoryAfterChange('wallpaper', ['Wallpaper', 'Shared']), 'Wallpaper');
  assert.equal(resolveActiveCategoryAfterChange('Wallpaper', ['Shared']), 'All');
  assert.equal(resolveActiveCategoryAfterChange('All', []), 'All');
});

test('inserted image small preset adopts previous big footprint and expanded big preset grows noticeably larger', () => {
  assert.equal(NOTE_IMAGE_SIZE_BOUNDS.small.maxHeightPx, 320);
  assert.equal(NOTE_IMAGE_SIZE_BOUNDS.small.androidMaxWidthDp, 260);
  assert.equal(NOTE_IMAGE_SIZE_BOUNDS.small.androidMaxHeightDp, 280);

  assert.ok(NOTE_IMAGE_SIZE_BOUNDS.large.maxHeightPx > NOTE_IMAGE_SIZE_BOUNDS.small.maxHeightPx);
  assert.ok(NOTE_IMAGE_SIZE_BOUNDS.large.desktopMaxWidthPx > NOTE_IMAGE_SIZE_BOUNDS.small.desktopMaxWidthPx);
  assert.ok(NOTE_IMAGE_SIZE_BOUNDS.large.androidMaxWidthDp > NOTE_IMAGE_SIZE_BOUNDS.small.androidMaxWidthDp);
  assert.ok(NOTE_IMAGE_SIZE_BOUNDS.large.androidMaxHeightDp > NOTE_IMAGE_SIZE_BOUNDS.small.androidMaxHeightDp);

  const smallCls = getNoteImageClassName(false, false);
  const bigCls = getNoteImageClassName(true, true);
  assert.ok(smallCls.includes('max-h-80') && smallCls.includes('max-w-[260px]'));
  assert.ok(bigCls.includes('max-w-full') && bigCls.includes('max-h-[560px]') && bigCls.includes('ring-2'));
});

import {
  HIDDEN_SPACE_PULL_REVEAL_PX,
  HIDDEN_SPACE_PULL_THRESHOLD_PX,
  computePullToUnlockProgress,
  filterRegularActiveNotes,
  filterHiddenNotes,
  applyHideNotes,
  applyUnhideNotes,
  computeHiddenTagSummary,
  reconcileTagListsOnHide,
  reconcileTagListsOnUnhide,
} from './editorRules';

test('computePullToUnlockProgress stays hidden during short/moderate pulls, displaces notes to create long space, and arms only after a sustained pull', () => {
  const shortDrag = computePullToUnlockProgress(60);
  assert.equal(shortDrag.showLockIcon, false);
  assert.equal(shortDrag.isArmed, false);
  assert.equal(shortDrag.progress, 0);
  assert.equal(shortDrag.pullDistancePx, 0);
  assert.ok(shortDrag.contentOffsetPx > 40, 'notes displace downward to start opening the gap');

  const moderateDrag = computePullToUnlockProgress(135);
  assert.equal(moderateDrag.showLockIcon, false, 'lock stays hidden until user pulls down past the longer reveal distance');
  assert.equal(moderateDrag.isArmed, false);
  assert.equal(moderateDrag.progress, 0);
  assert.ok(moderateDrag.contentOffsetPx >= 110, 'notes open a generous gap before the lock appears');

  const midPullDelta = Math.round((HIDDEN_SPACE_PULL_REVEAL_PX + HIDDEN_SPACE_PULL_THRESHOLD_PX) / 2); // 230
  const pulling = computePullToUnlockProgress(midPullDelta);
  assert.equal(pulling.showLockIcon, true);
  assert.equal(pulling.isArmed, false);
  assert.ok(pulling.progress > 0.4 && pulling.progress < 0.6);
  assert.ok(pulling.contentOffsetPx >= 180, 'generous space between lock and notes before arming');

  const armed = computePullToUnlockProgress(HIDDEN_SPACE_PULL_THRESHOLD_PX + 25);
  assert.equal(armed.showLockIcon, true);
  assert.equal(armed.isArmed, true);
  assert.equal(armed.progress, 1);
  assert.ok(armed.contentOffsetPx >= 250, 'long prominent space between lock and notes at arm threshold');
});

test('applyHideNotes, applyUnhideNotes, filterRegularActiveNotes, filterHiddenNotes, and computeHiddenTagSummary enforce strict second-space isolation', () => {
  const baseNotes = [
    { id: 'n1', tags: ['Secret', 'Finance'], category: 'Secret', isPinned: true, isArchived: false, isDeleted: false, isHidden: false },
    { id: 'n2', tags: ['Work'], category: 'Work', isPinned: false, isArchived: false, isDeleted: false, isHidden: false },
    { id: 'n3', tags: ['Secret'], category: 'Secret', isPinned: false, isArchived: true, isDeleted: false, isHidden: false },
  ];

  const hiddenState = applyHideNotes(baseNotes, ['n1'], 9999);
  assert.equal(hiddenState[0].isHidden, true);
  assert.equal(hiddenState[0].isPinned, true, 'pin state must remain intact inside Hidden Space');
  assert.equal(hiddenState[0].isArchived, false);

  const regular = filterRegularActiveNotes(hiddenState);
  const hidden = filterHiddenNotes(hiddenState);
  assert.deepEqual(regular.map((n) => n.id), ['n2']);
  assert.deepEqual(hidden.map((n) => n.id), ['n1']);

  const hiddenSummary = computeHiddenTagSummary(hiddenState, ['CustomHidden']);
  assert.deepEqual(hiddenSummary.tags, ['CustomHidden', 'Secret', 'Finance']);
  assert.deepEqual(hiddenSummary.counts, { All: 1, CustomHidden: 0, Secret: 1, Finance: 1 });

  // Archive summary must never include hidden notes
  const archiveSummary = computeArchiveTagSummary(hiddenState);
  assert.deepEqual(archiveSummary.tags, ['Secret']);
  assert.equal(archiveSummary.counts.All, 1);

  const restoredState = applyUnhideNotes(hiddenState, ['n1'], 10000);
  assert.equal(restoredState[0].isHidden, false);
  assert.equal(restoredState[0].isPinned, true);
  assert.deepEqual(filterRegularActiveNotes(restoredState).map((n) => n.id), ['n1', 'n2']);
  assert.deepEqual(filterHiddenNotes(restoredState), []);
});

test('reconcileTagListsOnHide and reconcileTagListsOnUnhide prevent exclusive hidden tags from leaking into regular Notes', () => {
  const baseNotes = [
    { id: 'n1', tags: ['VaultSecret', 'Shared'], category: 'VaultSecret', isPinned: false, isArchived: false, isDeleted: false, isHidden: false },
    { id: 'n2', tags: ['Shared', 'PublicDaily'], category: 'PublicDaily', isPinned: false, isArchived: false, isDeleted: false, isHidden: false },
  ];
  const hiddenNotes = applyHideNotes(baseNotes, ['n1'], 5000);
  const afterHide = reconcileTagListsOnHide(
    hiddenNotes,
    ['n1'],
    ['VaultSecret', 'Shared', 'PublicDaily'],
    []
  );
  // VaultSecret is exclusive to hidden n1 -> removed from regularTags, Shared stays because n2 uses it
  assert.deepEqual(afterHide.regularTags, ['Shared', 'PublicDaily']);
  assert.deepEqual(afterHide.hiddenTags, ['VaultSecret', 'Shared']);

  const restoredNotes = applyUnhideNotes(hiddenNotes, ['n1'], 6000);
  const afterUnhide = reconcileTagListsOnUnhide(
    restoredNotes,
    ['n1'],
    afterHide.regularTags,
    afterHide.hiddenTags
  );
  assert.deepEqual(afterUnhide.regularTags, ['Shared', 'PublicDaily', 'VaultSecret']);
  assert.deepEqual(afterUnhide.hiddenTags, []);
});

import {
  reconcileTagListsOnArchive,
  reconcileTagListsOnUnarchive,
  normalizePrefixedLineEditWithBackspace,
  applyTextEditToLineAlignments,
} from './editorRules';

test('reconcileTagListsOnArchive removes exclusive tags from regular Notes while keeping shared tags, and unarchive restores them', () => {
  const baseNotes = [
    { id: 'n1', tags: ['WorkOnly', 'Shared'], category: 'WorkOnly', isPinned: true, isArchived: false, isDeleted: false, isHidden: false },
    { id: 'n2', tags: ['Shared', 'Personal'], category: 'Personal', isPinned: false, isArchived: false, isDeleted: false, isHidden: false },
  ];

  const archivedNotes = applyArchivePreservingPin(baseNotes, ['n1']);
  const afterArchive = reconcileTagListsOnArchive(
    archivedNotes,
    ['n1'],
    ['WorkOnly', 'Shared', 'Personal']
  );

  // Exclusive tag #WorkOnly leaves Notes menu, while #Shared remains in Notes
  assert.deepEqual(afterArchive.regularTags, ['Shared', 'Personal']);
  const archiveSummary = computeArchiveTagSummary(archivedNotes);
  assert.deepEqual(archiveSummary.tags, ['WorkOnly', 'Shared']);

  // Unarchive n1 -> #WorkOnly returns to Notes menu and leaves Archive menu
  const restoredNotes = applyUnarchivePreservingPin(archivedNotes, ['n1']);
  const afterUnarchive = reconcileTagListsOnUnarchive(
    restoredNotes,
    ['n1'],
    afterArchive.regularTags
  );
  assert.deepEqual(afterUnarchive.regularTags, ['Shared', 'Personal', 'WorkOnly']);
  assert.deepEqual(computeArchiveTagSummary(restoredNotes).tags, []);
});

test('clampSelectionToMinusOneRule blocks cursor behind bullet and checkbox, while normalizePrefixedLineEditWithBackspace deletes them on Backspace', () => {
  // Typing/placing cursor behind bullet dot is blocked
  assert.deepEqual(clampSelectionToMinusOneRule('• Buy milk', 0, 0), {
    selectionStart: 2,
    selectionEnd: 2,
  });
  assert.deepEqual(clampSelectionToMinusOneRule('• Buy milk', 1, 1), {
    selectionStart: 2,
    selectionEnd: 2,
  });

  // Backspace right after bullet prefix deletes the bullet while keeping body text intact
  const removeBulletSpace = normalizePrefixedLineEditWithBackspace({
    oldText: '• Buy milk',
    newText: '•Buy milk',
    newSelectionStart: 1,
    isCheckboxModeActive: false,
    isBulletModeActive: true,
  });
  assert.equal(removeBulletSpace.didRemovePrefix, true);
  assert.equal(removeBulletSpace.text, 'Buy milk');
  assert.equal(removeBulletSpace.selectionStart, 0);
  assert.equal(removeBulletSpace.nextBulletModeActive, false);

  // Backspace on empty bullet line removes the bullet too
  const removeEmptyBullet = normalizePrefixedLineEditWithBackspace({
    oldText: '• ',
    newText: '•',
    newSelectionStart: 1,
    isCheckboxModeActive: false,
    isBulletModeActive: true,
  });
  assert.equal(removeEmptyBullet.didRemovePrefix, true);
  assert.equal(removeEmptyBullet.text, '');
  assert.equal(removeEmptyBullet.nextBulletModeActive, false);

  // Backspace right after checkbox deletes the checkbox while keeping text
  const removeCheckbox = normalizePrefixedLineEditWithBackspace({
    oldText: '☐ Call mom',
    newText: '☐Call mom',
    newSelectionStart: 1,
    isCheckboxModeActive: true,
    isBulletModeActive: false,
  });
  assert.equal(removeCheckbox.didRemovePrefix, true);
  assert.equal(removeCheckbox.text, 'Call mom');
  assert.equal(removeCheckbox.selectionStart, 0);
  assert.equal(removeCheckbox.nextCheckboxModeActive, false);

  // Both checkbox and bullet (`☐ • Item`): first Backspace strips innermost bullet, second strips checkbox
  const stripInnerBullet = normalizePrefixedLineEditWithBackspace({
    oldText: '☐ • Item',
    newText: '☐ •Item',
    newSelectionStart: 3,
    isCheckboxModeActive: true,
    isBulletModeActive: true,
  });
  assert.equal(stripInnerBullet.didRemovePrefix, true);
  assert.equal(stripInnerBullet.text, '☐ Item');
  assert.equal(stripInnerBullet.selectionStart, 2);
  assert.equal(stripInnerBullet.nextCheckboxModeActive, true);
  assert.equal(stripInnerBullet.nextBulletModeActive, false);

  const stripOuterCheckbox = normalizePrefixedLineEditWithBackspace({
    oldText: stripInnerBullet.text,
    newText: '☐Item',
    newSelectionStart: 1,
    isCheckboxModeActive: true,
    isBulletModeActive: false,
  });
  assert.equal(stripOuterCheckbox.didRemovePrefix, true);
  assert.equal(stripOuterCheckbox.text, 'Item');
  assert.equal(stripOuterCheckbox.selectionStart, 0);
  assert.equal(stripOuterCheckbox.nextCheckboxModeActive, false);
});

test('applyTextEditToLineAlignments preserves, inherits across newlines, and shifts alignments accurately', () => {
  // Pressing Enter at the end of a centered line (offset 5) inherits center alignment and shifts subsequent right-aligned line down
  const afterNewline = applyTextEditToLineAlignments(
    'Title\nFooter',
    'Title\n\nFooter',
    { 0: 'center', 1: 'right' },
    'center',
    5
  );
  assert.deepEqual(afterNewline, { 0: 'center', 1: 'center', 2: 'right' });

  // Deleting the inserted newline shifts Footer back to line 1
  const afterDelete = applyTextEditToLineAlignments(
    'Title\n\nFooter',
    'Title\nFooter',
    afterNewline,
    'center',
    5
  );
  assert.deepEqual(afterDelete, { 0: 'center', 1: 'right' });

  // Deleting an entire leading line preserves the surviving line's alignment after shifting up
  const afterWholeLineDelete = applyTextEditToLineAlignments(
    'First\nCentered',
    'Centered',
    { 0: 'right', 1: 'center' },
    'right',
    0
  );
  assert.deepEqual(afterWholeLineDelete, { 0: 'center' });

  // Deleting a middle whole line preserves both surrounding lines
  const afterMiddleLineDelete = applyTextEditToLineAlignments(
    'Header\nMiddle\nFooter',
    'Header\nFooter',
    { 0: 'right', 1: 'left', 2: 'center' },
    'left',
    7
  );
  assert.deepEqual(afterMiddleLineDelete, { 0: 'right', 1: 'center' });

  // Deleting everything down to empty keeps active non-left alignment for immediate retyping
  const afterClearAll = applyTextEditToLineAlignments(
    'Centered',
    '',
    { 0: 'center' },
    'center',
    8
  );
  assert.deepEqual(afterClearAll, { 0: 'center' });
});

test('note card colors and highlight color helpers normalize values and update selected notes cleanly', () => {
  assert.equal(NOTE_CARD_COLORS.length, 7);
  assert.equal(NOTE_CARD_COLORS[0].id, 'default');
  assert.equal(NOTE_HIGHLIGHT_COLORS.length, 5);

  assert.equal(normalizeNoteCardColor(undefined), 'default');
  assert.equal(normalizeNoteCardColor(''), 'default');
  assert.equal(normalizeNoteCardColor('SKY'), 'sky');
  assert.equal(normalizeNoteCardColor('peach'), 'peach');
  assert.equal(normalizeNoteCardColor('unknown'), 'default');

  assert.equal(normalizeHighlightColor(null), null);
  assert.equal(normalizeHighlightColor(''), null);
  assert.equal(normalizeHighlightColor('Yellow'), 'yellow');
  assert.equal(normalizeHighlightColor('purple'), 'purple');
  assert.equal(normalizeHighlightColor('orange'), null);

  const sample = [
    { id: 'a', title: 'One', cardColor: undefined as undefined | 'sage' | 'rose' },
    { id: 'b', title: 'Two', cardColor: 'rose' as undefined | 'sage' | 'rose' },
  ];

  const tinted = applyCardColorToNotes(sample, ['a'], 'sage');
  assert.equal(tinted[0].cardColor, 'sage');
  assert.equal(tinted[1].cardColor, 'rose');

  const cleared = applyCardColorToNotes(tinted, ['a', 'b'], 'default');
  assert.equal(cleared[0].cardColor, undefined);
  assert.equal(cleared[1].cardColor, undefined);
});

test('getNotePngExportPalette returns distinct light and dark palettes matching each note card color', () => {
  // Default dark keeps the original Aurora dark export aesthetic
  const defaultDark = getNotePngExportPalette(undefined, true);
  assert.equal(defaultDark.outerBg, '#0D0B14');
  assert.equal(defaultDark.cardBg, '#161224');
  assert.equal(defaultDark.cardBorder, '#4C2E85');

  // Unknown values fall back to default cleanly
  assert.deepEqual(getNotePngExportPalette('unknown-color', true), defaultDark);
  assert.deepEqual(getNotePngExportPalette('', false), getNotePngExportPalette('default', false));

  // Case-insensitive lookup matches canonical color
  assert.deepEqual(getNotePngExportPalette('SAGE', false), getNotePngExportPalette('sage', false));

  // Every non-default card color differs from default in both modes
  const defaultLight = getNotePngExportPalette('default', false);
  const darkCardColors = new Set<string>();
  const lightCardColors = new Set<string>();

  for (const option of NOTE_CARD_COLORS) {
    const darkPalette = getNotePngExportPalette(option.id, true);
    const lightPalette = getNotePngExportPalette(option.id, false);
    darkCardColors.add(darkPalette.cardBg);
    lightCardColors.add(lightPalette.cardBg);

    if (option.id !== 'default') {
      assert.notEqual(darkPalette.cardBg, defaultDark.cardBg);
      assert.notEqual(darkPalette.outerBg, defaultDark.outerBg);
      assert.notEqual(darkPalette.cardBorder, defaultDark.cardBorder);
      assert.notEqual(lightPalette.cardBg, defaultLight.cardBg);
      assert.notEqual(lightPalette.outerBg, defaultLight.outerBg);
      assert.notEqual(lightPalette.cardBorder, defaultLight.cardBorder);
    }
    // Light and dark palettes never collide for the same note color
    assert.notEqual(lightPalette.cardBg, darkPalette.cardBg);
  }

  assert.equal(darkCardColors.size, 7);
  assert.equal(lightCardColors.size, 7);
});

test('sortNotesForDisplay keeps pinned notes first and sorts accurately across all 6 modes', () => {
  assert.equal(NOTE_SORT_OPTIONS.length, 6);
  assert.equal(normalizeNoteSortOption('DUE_ASC'), 'due_asc');
  assert.equal(normalizeNoteSortOption('TITLE_ASC'), 'title_asc');
  assert.equal(normalizeNoteSortOption('invalid'), 'manual');

  const sample = [
    { id: '1', title: 'Zebra', cardColor: 'peach', isPinned: false, createdAt: 100, updatedAt: 500 },
    { id: '2', title: 'Mango', cardColor: 'lavender', isPinned: true, createdAt: 200, updatedAt: 200 },
    { id: '3', title: 'Alpha', cardColor: 'sky', isPinned: false, createdAt: 400, updatedAt: 300 },
    { id: '4', title: 'Berry', cardColor: 'default', isPinned: true, createdAt: 300, updatedAt: 400 },
    { id: '5', title: 'Coral', cardColor: 'sage', isPinned: false, createdAt: 50, updatedAt: 700 },
  ];

  // Manual preserves original relative order with pinned first
  assert.deepEqual(
    sortNotesForDisplay(sample, 'manual', true).map((n) => n.id),
    ['2', '4', '1', '3', '5']
  );

  // Last updated (newest first) with pinned first
  assert.deepEqual(
    sortNotesForDisplay(sample, 'updated_desc', true).map((n) => n.id),
    ['4', '2', '5', '1', '3']
  );

  // Date created (newest first) with pinned first
  assert.deepEqual(
    sortNotesForDisplay(sample, 'created_desc', true).map((n) => n.id),
    ['4', '2', '3', '1', '5']
  );

  // Title (A-Z) with pinned first
  assert.deepEqual(
    sortNotesForDisplay(sample, 'title_asc', true).map((n) => n.id),
    ['4', '2', '3', '5', '1']
  );

  // Color order (lavender -> sky -> sage -> amber -> rose -> peach -> default) with pinned first
  assert.deepEqual(
    sortNotesForDisplay(sample, 'color', true).map((n) => n.id),
    ['2', '4', '3', '5', '1']
  );

  // Without pinned priority (e.g. Archive)
  assert.deepEqual(
    sortNotesForDisplay(sample, 'title_asc', false).map((n) => n.id),
    ['3', '4', '5', '2', '1']
  );
});

test('formatUndoActionMessage returns concise safe copy for single, batch, and hidden space actions', () => {
  assert.equal(formatUndoActionMessage('trash', 1, false), 'Moved to Trash');
  assert.equal(formatUndoActionMessage('trash', 3, false), '3 notes moved to Trash');
  assert.equal(formatUndoActionMessage('archive', 1, false), 'Moved to Archive');
  assert.equal(formatUndoActionMessage('archive', 2, false), '2 notes archived');
  assert.equal(formatUndoActionMessage('trash', 1, true), 'Note moved to Trash');
  assert.equal(formatUndoActionMessage('archive', 1, true), 'Note archived');
});

test('mergeNotesFromBackup and mergeTagsFromBackup resolve merge conflicts by newest updatedAt and support replace', () => {
  const existing = [
    { id: 'a', title: 'Local Newer', updatedAt: 500 },
    { id: 'b', title: 'Local Older', updatedAt: 200 },
  ];
  const incoming = [
    { id: 'a', title: 'Backup Older', updatedAt: 300 },
    { id: 'b', title: 'Backup Newer', updatedAt: 800 },
    { id: 'c', title: 'Brand New', updatedAt: 400 },
  ];

  const merged = mergeNotesFromBackup(existing, incoming, 'merge');
  assert.equal(merged.addedCount, 1);
  assert.equal(merged.updatedCount, 1);
  assert.equal(merged.keptExistingCount, 1);
  assert.equal(merged.notes.find((n) => n.id === 'a')?.title, 'Local Newer');
  assert.equal(merged.notes.find((n) => n.id === 'b')?.title, 'Backup Newer');
  assert.equal(merged.notes.find((n) => n.id === 'c')?.title, 'Brand New');

  const replaced = mergeNotesFromBackup(existing, incoming, 'replace');
  assert.equal(replaced.notes.length, 3);
  assert.equal(replaced.notes.find((n) => n.id === 'a')?.title, 'Backup Older');

  assert.deepEqual(
    mergeTagsFromBackup(['Work', 'Personal'], ['work', '#Ideas', 'All'], 'merge'),
    ['Work', 'Personal', 'Ideas']
  );
  assert.deepEqual(
    mergeTagsFromBackup(['Work'], ['Study', 'STUDY'], 'replace'),
    ['Study']
  );
});

test('backup export and import round-trip works for both plain JSON and AES-256-GCM passphrase encryption', async () => {
  const fixedDate = new Date(2026, 11, 20);
  assert.equal(buildBackupFilename(fixedDate, false), 'aurora-notes-backup-2026-12-20.json');
  assert.equal(buildBackupFilename(fixedDate, true), 'aurora-notes-encrypted-2026-12-20.json');

  const payload = {
    notes: [
      { id: 'n1', title: 'Secret Recipe', content: 'Cardamom tea', updatedAt: 1700000000000, tags: ['Recipes'] },
    ],
    customCategories: ['Recipes'],
    hiddenCategories: ['Private'],
  };

  // Plain backup round-trip
  const plain = await createBackupFileContent(payload, '', 1700000000000);
  assert.equal(plain.encrypted, false);
  const parsedPlain = parseBackupEnvelope(plain.content);
  assert.equal(parsedPlain.ok, true);
  assert.equal(parsedPlain.envelope?.format, BACKUP_FORMAT);
  assert.equal(parsedPlain.envelope?.version, BACKUP_VERSION);
  assert.equal(parsedPlain.envelope?.encrypted, false);
  if (parsedPlain.envelope && !parsedPlain.envelope.encrypted) {
    assert.deepEqual(parsedPlain.envelope.data, payload);
  }

  // Reject invalid JSON & wrong format
  assert.equal(parseBackupEnvelope('not-json').ok, false);
  assert.equal(parseBackupEnvelope(JSON.stringify({ format: 'other-app', version: 1 })).ok, false);

  // Encrypted backup round-trip (passphrase hides plaintext completely)
  const enc = await createBackupFileContent(payload, 'aurora-pass-2026', 1700000000000);
  assert.equal(enc.encrypted, true);
  assert.equal(enc.content.includes('Secret Recipe'), false);
  assert.equal(enc.content.includes('Cardamom tea'), false);

  const parsedEnc = parseBackupEnvelope(enc.content);
  assert.equal(parsedEnc.ok, true);
  assert.equal(parsedEnc.envelope?.encrypted, true);

  if (parsedEnc.envelope && parsedEnc.envelope.encrypted) {
    // Wrong passphrase fails cleanly without leaking content
    const bad = await decryptBackupEnvelope(parsedEnc.envelope, 'wrong-password');
    assert.equal(bad.ok, false);
    assert.ok(bad.error);

    // Correct passphrase restores full payload
    const good = await decryptBackupEnvelope(parsedEnc.envelope, 'aurora-pass-2026');
    assert.equal(good.ok, true);
    assert.deepEqual(good.payload, payload);
  }
});

test('generateRecommendedPassphrase produces readable, unique passphrases that round-trip encryption', async () => {
  const sample = generateRecommendedPassphrase();
  assert.match(sample, /^[a-z]+-[a-z]+-[a-z]+-[a-z]+-\d{3}$/);
  assert.ok(sample.length >= 18, `expected readable length >= 18, got ${sample.length}`);

  const generated = new Set<string>();
  for (let i = 0; i < 25; i++) {
    generated.add(generateRecommendedPassphrase());
  }
  assert.equal(generated.size, 25, 'expected no collisions across 25 generated passphrases');

  // Verify generated passphrase works cleanly with encryption/decryption round-trip
  const payload = {
    notes: [{ id: 'p1', title: 'Generated Pass Test', content: 'Works!', updatedAt: 1700000000001 }],
    customCategories: ['Security'],
    hiddenCategories: [],
  };
  const encrypted = await createBackupFileContent(payload, sample, 1700000000001);
  assert.equal(encrypted.encrypted, true);
  assert.equal(encrypted.content.includes('Generated Pass Test'), false);
  const parsed = parseBackupEnvelope(encrypted.content);
  assert.equal(parsed.ok, true);
  if (parsed.envelope && parsed.envelope.encrypted) {
    const decrypted = await decryptBackupEnvelope(parsed.envelope, sample);
    assert.equal(decrypted.ok, true);
    assert.deepEqual(decrypted.payload, payload);
  }

  // Deterministic RNG hook produces distinct words even with repeated duplicate indices
  const seq = [0, 0, 1, 2, 3, 42];
  let cursor = 0;
  const deterministic = generateRecommendedPassphrase(4, () => seq[cursor++ % seq.length]);
  assert.match(deterministic, /^amber-anchor-apple-apricot-142$/);
});

test('encrypted backup strictly requires a generated passphrase that was exported', async () => {
  const generated = generateRecommendedPassphrase();
  const otherGenerated = generateRecommendedPassphrase();
  assert.equal(isGeneratedBackupPassphrase(generated), true);
  assert.equal(isGeneratedBackupPassphrase('custom-password-123'), false);
  assert.equal(isGeneratedBackupPassphrase('amber-amber-apple-arch-123'), false);
  assert.equal(isGeneratedBackupPassphrase(''), false);

  // Plain backup requires no exported passphrase
  assert.equal(canExportEncryptedBackup(false, '', null), true);

  // Encrypted backup is blocked until the exact generated passphrase is exported
  assert.equal(canExportEncryptedBackup(true, generated, null), false);
  assert.equal(canExportEncryptedBackup(true, generated, otherGenerated), false);
  assert.equal(canExportEncryptedBackup(true, 'my-custom-pass', 'my-custom-pass'), false);
  assert.equal(canExportEncryptedBackup(true, generated, generated), true);

  // Format check for exported passphrase file
  const fixedDate = new Date(2026, 11, 20, 11, 50);
  assert.equal(buildPassphraseFilename(fixedDate), 'aurora-notes-passphrase-2026-12-20.txt');
  const txt = formatPassphraseExportContent(generated, 'aurora-notes-encrypted-2026-12-20.json', fixedDate);
  assert.ok(txt.includes(generated));
  assert.ok(txt.includes('aurora-notes-encrypted-2026-12-20.json'));

  const payload = {
    notes: [{ id: 'g1', title: 'Guard Test', content: 'Locked', updatedAt: 1700000000002 }],
    customCategories: [],
    hiddenCategories: [],
  };

  // Guard rejects custom passphrase
  await assert.rejects(
    () =>
      createBackupFileContent(payload, 'custom-secret-pass', 1700000000002, {
        requireGeneratedPassphrase: true,
        exportedPassphrase: 'custom-secret-pass',
      }),
    /generated passphrases/i
  );

  // Guard rejects generated passphrase that has NOT been exported
  await assert.rejects(
    () =>
      createBackupFileContent(payload, generated, 1700000000002, {
        requireGeneratedPassphrase: true,
        exportedPassphrase: null,
      }),
    /Save the generated passphrase/i
  );

  // Guard rejects mismatched exported passphrase (e.g. after regenerating)
  await assert.rejects(
    () =>
      createBackupFileContent(payload, generated, 1700000000002, {
        requireGeneratedPassphrase: true,
        exportedPassphrase: otherGenerated,
      }),
    /Save the generated passphrase/i
  );

  // Succeeds when using the exact generated passphrase that was exported
  const okRes = await createBackupFileContent(payload, generated, 1700000000002, {
    requireGeneratedPassphrase: true,
    exportedPassphrase: generated,
    requireNonEmptyNotes: true,
  });
  assert.equal(okRes.encrypted, true);

  // Guard rejects empty note list when requireNonEmptyNotes is true
  const emptyPayload = { notes: [], customCategories: [], hiddenCategories: [] };
  await assert.rejects(
    () =>
      createBackupFileContent(emptyPayload, generated, 1700000000002, {
        requireGeneratedPassphrase: true,
        exportedPassphrase: generated,
        requireNonEmptyNotes: true,
      }),
    /No notes available to export/i
  );
  await assert.rejects(
    () =>
      createBackupFileContent(emptyPayload, '', 1700000000002, {
        requireNonEmptyNotes: true,
      }),
    /No notes available to export/i
  );
});
import {
  isFollowSystemColorsSupportedOnDevice,
  resolveFollowSystemColorsEnabled,
} from './editorRules';

test('isFollowSystemColorsSupportedOnDevice and resolveFollowSystemColorsEnabled hide and disable unsupported devices', () => {
  assert.equal(
    isFollowSystemColorsSupportedOnDevice({
      hasCssSupports: false,
      supportsAccentColorKeyword: true,
      supportsColorMix: true,
      computedAccentColor: 'rgb(0, 120, 212)',
    }),
    false
  );
  assert.equal(
    isFollowSystemColorsSupportedOnDevice({
      hasCssSupports: true,
      supportsAccentColorKeyword: false,
      supportsColorMix: true,
      computedAccentColor: 'rgb(0, 120, 212)',
    }),
    false
  );
  assert.equal(
    isFollowSystemColorsSupportedOnDevice({
      hasCssSupports: true,
      supportsAccentColorKeyword: true,
      supportsColorMix: false,
      computedAccentColor: 'rgb(0, 120, 212)',
    }),
    false
  );
  assert.equal(
    isFollowSystemColorsSupportedOnDevice({
      hasCssSupports: true,
      supportsAccentColorKeyword: true,
      supportsColorMix: true,
      computedAccentColor: 'rgba(0, 0, 0, 0)',
    }),
    false
  );
  assert.equal(
    isFollowSystemColorsSupportedOnDevice({
      hasCssSupports: true,
      supportsAccentColorKeyword: true,
      supportsColorMix: true,
      computedAccentColor: '',
    }),
    false
  );

  assert.equal(
    isFollowSystemColorsSupportedOnDevice({
      hasCssSupports: true,
      supportsAccentColorKeyword: true,
      supportsColorMix: true,
      computedAccentColor: 'rgb(0, 120, 212)',
    }),
    true
  );

  assert.equal(resolveFollowSystemColorsEnabled(true, false), false);
  assert.equal(resolveFollowSystemColorsEnabled(false, true), false);
  assert.equal(resolveFollowSystemColorsEnabled(true, true), true);
});

import {
  evaluateCubicBezier,
  computeTapMenuTransitionTiming,
  computeTapMenuSlideDurationMs,
  computeTapMenuSlidePosition,
  computePillHoldSlideDurationMs,
  computePillHoldSettleDurationMs,
  computePillHoldSlidePosition,
  SAVE_FEEDBACK_HOLD_MS,
  getSaveButtonVisualState,
  isPointStrictlyInsideRects,
} from './editorRules';

test('computeTapMenuSlideDurationMs & computeTapMenuTransitionTiming apply the same unified distance-scaled animation to every button push', () => {
  // Single taps and spam taps share identical durations scaled purely by distance
  assert.equal(computeTapMenuSlideDurationMs(0), 0);
  assert.equal(computeTapMenuSlideDurationMs(1), 380);
  assert.equal(computeTapMenuSlideDurationMs(2), 530);
  assert.equal(computeTapMenuSlideDurationMs(3), 680);

  assert.equal(computeTapMenuSlideDurationMs(1, 'adjacent'), 380);
  assert.equal(computeTapMenuSlideDurationMs(2, 'far'), 530);
  assert.equal(computeTapMenuSlideDurationMs(3, 'far'), 680);
  assert.equal(computeTapMenuSlideDurationMs(3, 'none'), 680);

  // First single tap Notes -> Settings matches spam tap speed and keeps pill synchronized
  const firstFarTap = computeTapMenuTransitionTiming({
    startPos: 0,
    targetIndex: 3,
    lastTappedIndex: null,
    lastTapTimeMs: 0,
    nowMs: 1000,
    wasSlideInFlight: false,
  });
  assert.equal(firstFarTap.spamTier, 'far');
  assert.equal(firstFarTap.durationMs, 680);
  assert.equal(firstFarTap.pillDurationMs, 680);

  // Rested single tap Settings -> Notes uses the exact same smooth animation
  const restedReturnTap = computeTapMenuTransitionTiming({
    startPos: 3,
    targetIndex: 0,
    lastTappedIndex: 3,
    lastTapTimeMs: 1000,
    nowMs: 5000,
    wasSlideInFlight: false,
  });
  assert.equal(restedReturnTap.durationMs, firstFarTap.durationMs);
  assert.equal(restedReturnTap.pillDurationMs, firstFarTap.pillDurationMs);
  assert.equal(restedReturnTap.spamTier, 'far');

  // Adjacent tap (1 hop) uses the toned-down unified glide (~380ms)
  const adjacentTap = computeTapMenuTransitionTiming({
    startPos: 0,
    targetIndex: 1,
    lastTappedIndex: 0,
    lastTapTimeMs: 1000,
    nowMs: 1180,
    wasSlideInFlight: true,
  });
  assert.equal(adjacentTap.spamTier, 'adjacent');
  assert.equal(adjacentTap.durationMs, 380);
  assert.equal(adjacentTap.pillDurationMs, 380);

  // 2 hops uses 530ms symmetrically
  const twoHops = computeTapMenuTransitionTiming({
    startPos: 2,
    targetIndex: 0,
    lastTappedIndex: 2,
    lastTapTimeMs: 1200,
    nowMs: 3000,
    wasSlideInFlight: false,
  });
  assert.equal(twoHops.spamTier, 'far');
  assert.equal(twoHops.durationMs, 530);
  assert.equal(twoHops.pillDurationMs, 530);

  assert.equal(evaluateCubicBezier(0.26, 0.56, 0.28, 1, 0), 0);
  assert.equal(evaluateCubicBezier(0.26, 0.56, 0.28, 1, 1), 1);

  assert.equal(computeTapMenuSlidePosition(0, 3, 0), 0);
  assert.equal(computeTapMenuSlidePosition(0, 3, 1), 3);
  assert.equal(
    computeTapMenuSlidePosition(0, 3, 0.5, 'none'),
    computeTapMenuSlidePosition(0, 3, 0.5, 'far'),
    'single and spam taps use the exact same easing curve'
  );
  assert.ok(
    computeTapMenuSlidePosition(0, 3, 0.5) > 0 && computeTapMenuSlidePosition(0, 3, 0.5) < 3,
    'midpoint interpolates smoothly'
  );
});

test('getSaveButtonVisualState transitions idle -> dirty -> saved -> idle cleanly', () => {
  assert.equal(SAVE_FEEDBACK_HOLD_MS, 2600);
  assert.equal(getSaveButtonVisualState({ hasUnsavedChanges: false, isRecentlySaved: false }), 'idle');
  assert.equal(getSaveButtonVisualState({ hasUnsavedChanges: true, isRecentlySaved: false }), 'dirty');
  assert.equal(getSaveButtonVisualState({ hasUnsavedChanges: false, isRecentlySaved: true }), 'saved');
  // Editing during the saved confirmation hold immediately turns dirty (purple)
  assert.equal(getSaveButtonVisualState({ hasUnsavedChanges: true, isRecentlySaved: true }), 'dirty');
});

test('isPointStrictlyInsideRects matches only rendered link text glyphs with zero padding', () => {
  const wrappedRects = [
    { left: 20, top: 100, right: 260, bottom: 120 },
    { left: 20, top: 122, right: 70, bottom: 142 },
  ];
  assert.equal(isPointStrictlyInsideRects(120, 110, wrappedRects), true);
  assert.equal(isPointStrictlyInsideRects(45, 132, wrappedRects), true);
  // Boundary edges are inside, even 1px outside is rejected
  assert.equal(isPointStrictlyInsideRects(19, 110, wrappedRects), false);
  assert.equal(isPointStrictlyInsideRects(261, 110, wrappedRects), false);
  assert.equal(isPointStrictlyInsideRects(71, 132, wrappedRects), false);
  assert.equal(isPointStrictlyInsideRects(120, 121, wrappedRects), false);
  assert.equal(isPointStrictlyInsideRects(120, 99, wrappedRects), false);
  assert.equal(isPointStrictlyInsideRects(120, 110, []), false);
  // Zero-width / degenerate rect never hits
  assert.equal(isPointStrictlyInsideRects(10, 10, [{ left: 10, top: 10, right: 10, bottom: 20 }]), false);
});

test('pill-hold menu-changing durations and curve match reverted pre-last-change values', () => {
  assert.equal(computePillHoldSlideDurationMs(1), 590);
  assert.equal(computePillHoldSlideDurationMs(3), 658);
  assert.equal(computePillHoldSettleDurationMs(1), 460);
  assert.equal(computePillHoldSettleDurationMs(3), 525);
  assert.equal(computePillHoldSlidePosition(0, 1, 0), 0);
  assert.equal(computePillHoldSlidePosition(0, 1, 1), 1);
  const holdMid = computePillHoldSlidePosition(0, 1, 0.5);
  assert.ok(holdMid > 0.7 && holdMid < 0.9, 'pill-hold easing glides smoothly without rushing early');
});

import { sanitizeNoteHtml } from './editorRules';

test('sanitizeNoteHtml strips scripts, event handlers, and unsafe URLs while preserving Aurora Notes markup', () => {
  const dirty =
    '<div class="aurora-checklist-line"><input type="checkbox" checked="true" onclick="alert(1)"><span class="aurora-checklist-text">Buy milk</span></div>' +
    '<script>alert("xss")</script>' +
    '<iframe src="https://evil.example"></iframe>' +
    '<img src="data:image/png;base64,iVBORw0KGgo=" onerror="alert(2)">' +
    '<a href="javascript:alert(3)">Bad</a>' +
    '<a href="https://example.com" data-aurora-link="true">Good</a>' +
    '<a href="data:text/html,<script>alert(4)</script>">DataHtml</a>' +
    '<div style="text-align: center;">Centered</div>';

  const clean = sanitizeNoteHtml(dirty);
  assert.ok(!/<script/i.test(clean));
  assert.ok(!/<iframe/i.test(clean));
  assert.ok(!/onclick=/i.test(clean));
  assert.ok(!/onerror=/i.test(clean));
  assert.ok(!/javascript:/i.test(clean));
  assert.ok(!/data:text\/html/i.test(clean));
  assert.ok(clean.includes('<input type="checkbox" checked="true">'));
  assert.ok(clean.includes('Buy milk'));
  assert.ok(clean.includes('data:image/png;base64,iVBORw0KGgo='));
  assert.ok(clean.includes('href="https://example.com"'));
  assert.ok(clean.includes('style="text-align: center;"'));
});


