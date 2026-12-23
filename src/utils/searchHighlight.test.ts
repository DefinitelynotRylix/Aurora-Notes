import test from 'node:test';
import assert from 'node:assert/strict';
import {
  findSearchMatchRanges,
  splitTextBySearchQuery,
  stepMatchIndex,
  formatMatchCounter,
} from './searchHighlight';

test('findSearchMatchRanges finds case-insensitive non-overlapping matches', () => {
  assert.deepEqual(findSearchMatchRanges('Hello world, hello AURORA!', 'hello'), [
    { start: 0, end: 5 },
    { start: 13, end: 18 },
  ]);
  assert.deepEqual(findSearchMatchRanges('aaaa', 'aa'), [
    { start: 0, end: 2 },
    { start: 2, end: 4 },
  ]);
  assert.deepEqual(findSearchMatchRanges('Hello', '   '), []);
  assert.deepEqual(findSearchMatchRanges('', 'test'), []);
});

test('splitTextBySearchQuery preserves original casing and splits cleanly', () => {
  const segs = splitTextBySearchQuery('Buy Oat milk and oat cookies', 'oat');
  assert.deepEqual(segs, [
    { text: 'Buy ', isMatch: false, matchIndex: -1 },
    { text: 'Oat', isMatch: true, matchIndex: 0 },
    { text: ' milk and ', isMatch: false, matchIndex: -1 },
    { text: 'oat', isMatch: true, matchIndex: 1 },
    { text: ' cookies', isMatch: false, matchIndex: -1 },
  ]);
  assert.deepEqual(splitTextBySearchQuery('Plain text', ''), [
    { text: 'Plain text', isMatch: false, matchIndex: -1 },
  ]);
});

test('stepMatchIndex wraps around forward and backward cleanly', () => {
  assert.equal(stepMatchIndex(0, 0, 1), -1);
  assert.equal(stepMatchIndex(-1, 3, 1), 0);
  assert.equal(stepMatchIndex(0, 3, 1), 1);
  assert.equal(stepMatchIndex(2, 3, 1), 0);
  assert.equal(stepMatchIndex(0, 3, -1), 2);
  assert.equal(stepMatchIndex(1, 3, -1), 0);
});

test('formatMatchCounter formats empty and active counters accurately', () => {
  assert.equal(formatMatchCounter(0, 0), '0 / 0');
  assert.equal(formatMatchCounter(0, 4), '1 / 4');
  assert.equal(formatMatchCounter(3, 4), '4 / 4');
  assert.equal(formatMatchCounter(9, 4), '4 / 4');
});
