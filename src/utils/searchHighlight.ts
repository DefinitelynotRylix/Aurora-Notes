export interface SearchMatchRange {
  start: number;
  end: number;
}

export interface SearchHighlightSegment {
  text: string;
  isMatch: boolean;
  matchIndex: number;
}

/**
 * Finds all non-overlapping, case-insensitive match ranges of `query` inside `text`.
 * Returns an empty array when `query` is blank or `text` is empty.
 */
export function findSearchMatchRanges(text: string, query: string): SearchMatchRange[] {
  const needle = query.trim().toLowerCase();
  if (!text || !needle) return [];

  const haystack = text.toLowerCase();
  const ranges: SearchMatchRange[] = [];
  let cursor = 0;

  while (cursor <= haystack.length - needle.length) {
    const idx = haystack.indexOf(needle, cursor);
    if (idx === -1) break;
    ranges.push({ start: idx, end: idx + needle.length });
    cursor = idx + needle.length;
  }

  return ranges;
}

/**
 * Splits `text` into plain and matched segments for safe inline highlighting.
 * Preserves original casing from `text`.
 */
export function splitTextBySearchQuery(
  text: string,
  query: string
): SearchHighlightSegment[] {
  if (!text) return [];
  const ranges = findSearchMatchRanges(text, query);
  if (ranges.length === 0) {
    return [{ text, isMatch: false, matchIndex: -1 }];
  }

  const segments: SearchHighlightSegment[] = [];
  let lastEnd = 0;

  ranges.forEach((range, idx) => {
    if (range.start > lastEnd) {
      segments.push({
        text: text.slice(lastEnd, range.start),
        isMatch: false,
        matchIndex: -1,
      });
    }
    segments.push({
      text: text.slice(range.start, range.end),
      isMatch: true,
      matchIndex: idx,
    });
    lastEnd = range.end;
  });

  if (lastEnd < text.length) {
    segments.push({
      text: text.slice(lastEnd),
      isMatch: false,
      matchIndex: -1,
    });
  }

  return segments;
}

/**
 * Wraps match navigation index cleanly forward or backward across `[0, total - 1]`.
 * Returns -1 when `total <= 0`.
 */
export function stepMatchIndex(current: number, total: number, delta: 1 | -1): number {
  if (total <= 0) return -1;
  const safeCurrent = current < 0 || current >= total ? (delta === 1 ? -1 : 0) : current;
  return (safeCurrent + delta + total) % total;
}

/**
 * Formats match indicator text for compact find bars (e.g. "1 / 4", "0 / 0").
 */
export function formatMatchCounter(activeIndex: number, total: number): string {
  if (total <= 0) return '0 / 0';
  const clamped = Math.max(0, Math.min(total - 1, activeIndex));
  return `${clamped + 1} / ${total}`;
}
