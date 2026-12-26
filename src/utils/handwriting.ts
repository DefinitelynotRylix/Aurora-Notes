/**
 * Pure handwriting, stylus gating, binary point-blob packing,
 * Catmull-Rom smoothing, pressure/velocity width math, stroke-level erasing,
 * and PNG-only export rules for Aurora Notes.
 */

export type NoteType = 'TEXT' | 'HANDWRITING' | 'MIXED';
export type PageBackground = 'BLANK' | 'RULED' | 'GRID';
export type DrawingBrushTool = 'PEN' | 'MARKER' | 'HIGHLIGHTER' | 'PENCIL' | 'CALLIGRAPHY';
export type StrokeTool = DrawingBrushTool | 'ERASER';

export interface InkPoint {
  /** Normalized X relative to reference paper width */
  x: number;
  /** Normalized Y relative to reference paper width (preserves 1:1 aspect ratio) */
  y: number;
  /** Elapsed milliseconds from stroke start */
  t: number;
  /** Normalized stylus pressure in [0, 1] */
  pressure: number;
  /** Optional stylus tilt angle in radians */
  tilt?: number;
  /** Optional stylus orientation angle in radians */
  orientation?: number;
}

export interface InkStrokeRecord {
  id: string;
  pageId: string;
  zOrder: number;
  tool: StrokeTool;
  colorArgb: number;
  baseWidthPx: number;
  isErased: boolean;
  points: Uint8Array;
}

export interface InkPageRecord {
  id: string;
  noteId: string;
  pageIndex: number;
  background: PageBackground;
  createdAt: number;
  previewPng?: string | null;
}

export type InkUndoAction =
  | { type: 'addStroke'; strokeId: string }
  | { type: 'eraseStrokes'; strokeIds: string[] }
  | { type: 'replaceStrokes'; removedIds: string[]; addedStrokes: InkStrokeRecord[] }
  | { type: 'changeBackground'; prevBackground: PageBackground; nextBackground: PageBackground };

export const INK_BLOB_VERSION = 1;
export const INK_BLOB_FLAG_HAS_TILT_ORIENTATION = 0x01;
export const TABLET_MIN_WIDTH_DP_OR_PX = 600;

export interface HandwritingBrushPreset {
  tool: DrawingBrushTool;
  label: string;
  description: string;
  widthMultiplier: number;
  opacity: number;
  lineCap: 'round' | 'butt' | 'square';
  useMultiplyBlend: boolean;
  pressureFloor: number;
  pressureSpan: number;
  velocityFloor: number;
  velocitySpan: number;
  isCalligraphy?: boolean;
  isPencil?: boolean;
}

export const HANDWRITING_BRUSH_PRESETS: ReadonlyArray<HandwritingBrushPreset> = [
  {
    tool: 'PEN',
    label: 'Pen',
    description: 'Smooth ink',
    widthMultiplier: 1.0,
    opacity: 1.0,
    lineCap: 'round',
    useMultiplyBlend: false,
    pressureFloor: 0.36,
    pressureSpan: 1.18,
    velocityFloor: 0.46,
    velocitySpan: 0.66,
  },
  {
    tool: 'MARKER',
    label: 'Marker',
    description: 'Bold felt-tip',
    widthMultiplier: 1.38,
    opacity: 0.9,
    lineCap: 'round',
    useMultiplyBlend: false,
    pressureFloor: 0.82,
    pressureSpan: 0.32,
    velocityFloor: 0.9,
    velocitySpan: 0.14,
  },
  {
    tool: 'HIGHLIGHTER',
    label: 'Highlighter',
    description: 'Translucent wash',
    widthMultiplier: 2.35,
    opacity: 0.32,
    lineCap: 'butt',
    useMultiplyBlend: true,
    pressureFloor: 0.96,
    pressureSpan: 0.08,
    velocityFloor: 1.0,
    velocitySpan: 0.0,
  },
  {
    tool: 'PENCIL',
    label: 'Pencil',
    description: 'Textured graphite',
    widthMultiplier: 0.88,
    opacity: 0.64,
    lineCap: 'round',
    useMultiplyBlend: false,
    pressureFloor: 0.32,
    pressureSpan: 1.12,
    velocityFloor: 0.56,
    velocitySpan: 0.5,
    isPencil: true,
  },
  {
    tool: 'CALLIGRAPHY',
    label: 'Calligraphy',
    description: 'Angled nib',
    widthMultiplier: 1.18,
    opacity: 0.98,
    lineCap: 'butt',
    useMultiplyBlend: false,
    pressureFloor: 0.42,
    pressureSpan: 1.25,
    velocityFloor: 0.5,
    velocitySpan: 0.65,
    isCalligraphy: true,
  },
];

export function isDrawingBrushTool(tool: StrokeTool | string | null | undefined): tool is DrawingBrushTool {
  return (
    tool === 'PEN' ||
    tool === 'MARKER' ||
    tool === 'HIGHLIGHTER' ||
    tool === 'PENCIL' ||
    tool === 'CALLIGRAPHY'
  );
}

export function getBrushPreset(tool: StrokeTool | null | undefined): HandwritingBrushPreset {
  const found = HANDWRITING_BRUSH_PRESETS.find((b) => b.tool === tool);
  return found ?? HANDWRITING_BRUSH_PRESETS[0];
}

export const HANDWRITING_INK_PALETTE: ReadonlyArray<{ label: string; hex: string; argb: number }> = [
  // Original 6 presets preserved at indices 0..5 for backward compatibility
  { label: 'Obsidian', hex: '#1E1A24', argb: 0xff1e1a24 | 0 },
  { label: 'Royal Violet', hex: '#5925DC', argb: 0xff5925dc | 0 },
  { label: 'Cobalt Blue', hex: '#2563EB', argb: 0xff2563eb | 0 },
  { label: 'Emerald', hex: '#059669', argb: 0xff059669 | 0 },
  { label: 'Crimson', hex: '#DC2626', argb: 0xffdc2626 | 0 },
  { label: 'Amber', hex: '#D97706', argb: 0xffd97706 | 0 },
  // Expanded curated palette
  { label: 'Slate', hex: '#475569', argb: 0xff475569 | 0 },
  { label: 'Warm Gray', hex: '#78716C', argb: 0xff78716c | 0 },
  { label: 'Chalk White', hex: '#FFFFFF', argb: 0xffffffff | 0 },
  { label: 'Lavender', hex: '#8B5CF6', argb: 0xff8b5cf6 | 0 },
  { label: 'Sky Blue', hex: '#0EA5E9', argb: 0xff0ea5e9 | 0 },
  { label: 'Teal', hex: '#0D9488', argb: 0xff0d9488 | 0 },
  { label: 'Sage', hex: '#65A30D', argb: 0xff65a30d | 0 },
  { label: 'Forest', hex: '#166534', argb: 0xff166534 | 0 },
  { label: 'Sunset Orange', hex: '#EA580C', argb: 0xffea580c | 0 },
  { label: 'Rose Pink', hex: '#DB2777', argb: 0xffdb2777 | 0 },
];

export const HANDWRITING_WIDTH_PRESETS: ReadonlyArray<{ label: string; widthPx: number }> = [
  { label: 'Fine', widthPx: 2.2 },
  { label: 'Medium', widthPx: 4.2 },
  { label: 'Bold', widthPx: 7.4 },
  { label: 'Marker', widthPx: 12.0 },
];

export interface HandwritingEraserPreset {
  label: 'Small' | 'Medium' | 'Large';
  radiusPx: number;
}

export const HANDWRITING_ERASER_PRESETS: ReadonlyArray<HandwritingEraserPreset> = [
  { label: 'Small', radiusPx: 10 },
  { label: 'Medium', radiusPx: 22 },
  { label: 'Large', radiusPx: 40 },
];

export const MIN_CANVAS_ZOOM = 0.4;
export const MAX_CANVAS_ZOOM = 2.5;
export const DEFAULT_CANVAS_ZOOM = 1.0;
export const CANVAS_ZOOM_STEP = 0.15;
export const VIRTUAL_CANVAS_MAX_X_NORM = 1 / MIN_CANVAS_ZOOM; // 2.5x wider writing area
export const VIRTUAL_CANVAS_MAX_Y_NORM = 6.0;

export function clampCanvasZoom(zoom: number): number {
  if (!Number.isFinite(zoom)) return DEFAULT_CANVAS_ZOOM;
  return Math.max(MIN_CANVAS_ZOOM, Math.min(MAX_CANVAS_ZOOM, Math.round(zoom * 100) / 100));
}

export function clampPinchCanvasZoom(zoom: number): number {
  if (!Number.isFinite(zoom)) return DEFAULT_CANVAS_ZOOM;
  return Math.max(MIN_CANVAS_ZOOM, Math.min(MAX_CANVAS_ZOOM, zoom));
}

export function stepCanvasZoom(currentZoom: number, deltaSteps: number): number {
  const safeCurrent = clampCanvasZoom(currentZoom);
  return clampCanvasZoom(safeCurrent + deltaSteps * CANVAS_ZOOM_STEP);
}

export function clampCanvasPan(params: {
  panXNorm: number;
  panYNorm: number;
  zoomScale: number;
  viewportAspectHeightOverWidth: number;
}): { panXNorm: number; panYNorm: number } {
  const safeZoom = clampPinchCanvasZoom(params.zoomScale);
  const aspect = Number.isFinite(params.viewportAspectHeightOverWidth)
    ? Math.max(0.25, params.viewportAspectHeightOverWidth)
    : 1.25;
  const visibleWidthNorm = 1 / safeZoom;
  const visibleHeightNorm = aspect / safeZoom;
  const maxPanX = Math.max(0, VIRTUAL_CANVAS_MAX_X_NORM - visibleWidthNorm);
  const maxPanY = Math.max(0, VIRTUAL_CANVAS_MAX_Y_NORM - visibleHeightNorm);
  const rawX = Number.isFinite(params.panXNorm) ? params.panXNorm : 0;
  const rawY = Number.isFinite(params.panYNorm) ? params.panYNorm : 0;
  return {
    panXNorm: Math.max(0, Math.min(maxPanX, rawX)),
    panYNorm: Math.max(0, Math.min(maxPanY, rawY)),
  };
}

export function screenPxToWorldNorm(params: {
  screenXPx: number;
  screenYPx: number;
  viewportWidthPx: number;
  zoomScale: number;
  panXNorm: number;
  panYNorm: number;
}): { x: number; y: number } {
  const safeW = Math.max(1, params.viewportWidthPx);
  const safeZoom = clampPinchCanvasZoom(params.zoomScale);
  const pixelsPerWorldUnit = safeW * safeZoom;
  return {
    x: params.screenXPx / pixelsPerWorldUnit + params.panXNorm,
    y: params.screenYPx / pixelsPerWorldUnit + params.panYNorm,
  };
}

export function computePinchZoomAndPan(params: {
  prevDistPx: number;
  currDistPx: number;
  prevMidScreenPx: { x: number; y: number };
  currMidScreenPx: { x: number; y: number };
  currentZoom: number;
  currentPanXNorm: number;
  currentPanYNorm: number;
  viewportWidthPx: number;
  viewportHeightPx: number;
}): { zoomScale: number; panXNorm: number; panYNorm: number } {
  const safeCurrentZoom = clampPinchCanvasZoom(params.currentZoom);
  const safeW = Math.max(1, Number.isFinite(params.viewportWidthPx) ? params.viewportWidthPx : 800);
  const safeH = Math.max(1, Number.isFinite(params.viewportHeightPx) ? params.viewportHeightPx : 600);
  const aspect = safeH / safeW;

  if (
    !Number.isFinite(params.prevDistPx) ||
    !Number.isFinite(params.currDistPx) ||
    params.prevDistPx < 4 ||
    params.currDistPx <= 0 ||
    !Number.isFinite(params.prevMidScreenPx.x) ||
    !Number.isFinite(params.prevMidScreenPx.y) ||
    !Number.isFinite(params.currMidScreenPx.x) ||
    !Number.isFinite(params.currMidScreenPx.y)
  ) {
    const clampedCurrent = clampCanvasPan({
      panXNorm: params.currentPanXNorm,
      panYNorm: params.currentPanYNorm,
      zoomScale: safeCurrentZoom,
      viewportAspectHeightOverWidth: aspect,
    });
    return {
      zoomScale: safeCurrentZoom,
      panXNorm: clampedCurrent.panXNorm,
      panYNorm: clampedCurrent.panYNorm,
    };
  }

  const worldAtPrevMid = screenPxToWorldNorm({
    screenXPx: params.prevMidScreenPx.x,
    screenYPx: params.prevMidScreenPx.y,
    viewportWidthPx: safeW,
    zoomScale: safeCurrentZoom,
    panXNorm: params.currentPanXNorm,
    panYNorm: params.currentPanYNorm,
  });

  const scaleFactor = params.currDistPx / params.prevDistPx;
  const nextZoom = clampPinchCanvasZoom(safeCurrentZoom * scaleFactor);
  const rawPanX = worldAtPrevMid.x - params.currMidScreenPx.x / (safeW * nextZoom);
  const rawPanY = worldAtPrevMid.y - params.currMidScreenPx.y / (safeW * nextZoom);

  const clampedPan = clampCanvasPan({
    panXNorm: rawPanX,
    panYNorm: rawPanY,
    zoomScale: nextZoom,
    viewportAspectHeightOverWidth: aspect,
  });

  return {
    zoomScale: nextZoom,
    panXNorm: clampedPan.panXNorm,
    panYNorm: clampedPan.panYNorm,
  };
}

/**
 * Determines visibility and interactivity of the paintbrush handwriting toggle:
 * - Available on BOTH phones and tablets (any screen width)
 * - Immediately enabled for human finger, stylus, or mouse unless the note is read-only
 */
export function getPaintbrushToggleState(params: {
  windowWidthDpOrPx?: number;
  isStylusAvailable?: boolean;
  isReadOnly: boolean;
}): {
  visible: boolean;
  enabled: boolean;
  showHintState: boolean;
} {
  const { isReadOnly } = params;
  if (isReadOnly) {
    return {
      visible: false,
      enabled: false,
      showHintState: false,
    };
  }
  return {
    visible: true,
    enabled: true,
    showHintState: false,
  };
}

/**
 * Resolves canvas pointer input across human fingers (`touch`), stylus (`pen`), hardware `eraser`, and `mouse`:
 * - While a physical stylus is actively hovering/in-range (`isStylusInRange`), touch events are rejected as palm rest.
 * - Otherwise human fingers (`touch`), `pen`, hardware `eraser`, and `mouse` all draw/erase naturally.
 */
export function resolveCanvasPointerAction(params: {
  pointerType: 'pen' | 'eraser' | 'touch' | 'mouse';
  isStylusInRange: boolean;
  selectedTool: StrokeTool;
}): {
  accepted: boolean;
  effectiveTool: StrokeTool | null;
  palmRejected: boolean;
} {
  const { pointerType, isStylusInRange, selectedTool } = params;

  if (pointerType === 'eraser') {
    return {
      accepted: true,
      effectiveTool: 'ERASER',
      palmRejected: false,
    };
  }

  if (pointerType === 'pen') {
    return {
      accepted: true,
      effectiveTool: selectedTool,
      palmRejected: false,
    };
  }

  if (pointerType === 'touch') {
    if (isStylusInRange) {
      return {
        accepted: false,
        effectiveTool: null,
        palmRejected: true,
      };
    }
    return {
      accepted: true,
      effectiveTool: selectedTool,
      palmRejected: false,
    };
  }

  if (pointerType === 'mouse' && !isStylusInRange) {
    return {
      accepted: true,
      effectiveTool: selectedTool,
      palmRejected: false,
    };
  }

  return {
    accepted: false,
    effectiveTool: null,
    palmRejected: false,
  };
}

/**
 * Resolves NoteType transitions when toggling handwriting mode or saving.
 */
export function resolveNoteTypeOnSave(params: {
  hasTextContent: boolean;
  hasActiveOrAnyInk: boolean;
  isCurrentlyHandwritingMode: boolean;
}): NoteType {
  const { hasTextContent, hasActiveOrAnyInk, isCurrentlyHandwritingMode } = params;
  if (hasActiveOrAnyInk && hasTextContent) return 'MIXED';
  if (hasActiveOrAnyInk || isCurrentlyHandwritingMode) return 'HANDWRITING';
  return 'TEXT';
}

/**
 * Handwritten notes export/share STRICTLY as `.png` images (never Markdown `.md` or text).
 */
export function getAllowedShareFormats(noteType: NoteType | undefined): ReadonlyArray<'md' | 'png'> {
  if (noteType === 'HANDWRITING') {
    return ['png'];
  }
  return ['md', 'png'];
}

/**
 * Packs raw InkPoint array into a compact big-endian binary buffer (matching Kotlin ByteBuffer layout):
 * [version: uint8 (1B)] [flags: uint8 (1B)] [count: int32 (4B)]
 * followed by `count` points of float32 fields: (x, y, t, pressure[, tilt, orientation]).
 */
export function encodeInkPointsBlob(points: ReadonlyArray<InkPoint>): Uint8Array {
  const count = points.length;
  const hasTiltOrOrientation = points.some(
    (p) => typeof p.tilt === 'number' || typeof p.orientation === 'number'
  );
  const flags = hasTiltOrOrientation ? INK_BLOB_FLAG_HAS_TILT_ORIENTATION : 0;
  const pointStride = hasTiltOrOrientation ? 24 : 16;
  const headerBytes = 6;
  const buffer = new ArrayBuffer(headerBytes + count * pointStride);
  const view = new DataView(buffer);

  view.setUint8(0, INK_BLOB_VERSION);
  view.setUint8(1, flags);
  view.setInt32(2, count, false);

  let offset = headerBytes;
  for (let i = 0; i < count; i++) {
    const p = points[i];
    view.setFloat32(offset, p.x, false);
    view.setFloat32(offset + 4, p.y, false);
    view.setFloat32(offset + 8, p.t, false);
    view.setFloat32(offset + 12, p.pressure, false);
    offset += 16;
    if (hasTiltOrOrientation) {
      view.setFloat32(offset, p.tilt ?? 0, false);
      view.setFloat32(offset + 4, p.orientation ?? 0, false);
      offset += 8;
    }
  }

  return new Uint8Array(buffer);
}

/**
 * Unpacks a binary InkPoint blob created by `encodeInkPointsBlob` or Android `InkPointBlobCodec`.
 */
export function decodeInkPointsBlob(bytes: Uint8Array | ArrayLike<number> | null | undefined): InkPoint[] {
  if (!bytes || bytes.length < 6) return [];
  const u8 = bytes instanceof Uint8Array ? bytes : new Uint8Array(bytes);
  const view = new DataView(u8.buffer, u8.byteOffset, u8.byteLength);

  const version = view.getUint8(0);
  if (version !== INK_BLOB_VERSION) return [];

  const flags = view.getUint8(1);
  const count = view.getInt32(2, false);
  if (count <= 0) return [];

  const hasTiltOrOrientation = (flags & INK_BLOB_FLAG_HAS_TILT_ORIENTATION) !== 0;
  const pointStride = hasTiltOrOrientation ? 24 : 16;
  const headerBytes = 6;
  if (headerBytes + count * pointStride > u8.byteLength) {
    return [];
  }

  const result: InkPoint[] = [];
  let offset = headerBytes;
  for (let i = 0; i < count; i++) {
    const x = view.getFloat32(offset, false);
    const y = view.getFloat32(offset + 4, false);
    const t = view.getFloat32(offset + 8, false);
    const pressure = view.getFloat32(offset + 12, false);
    offset += 16;
    if (hasTiltOrOrientation) {
      const tilt = view.getFloat32(offset, false);
      const orientation = view.getFloat32(offset + 4, false);
      offset += 8;
      result.push({ x, y, t, pressure, tilt, orientation });
    } else {
      result.push({ x, y, t, pressure });
    }
  }
  return result;
}

export function encodeUint8ArrayToBase64(bytes: Uint8Array): string {
  let binary = '';
  const chunk = 0x8000;
  for (let i = 0; i < bytes.length; i += chunk) {
    const slice = bytes.subarray(i, Math.min(i + chunk, bytes.length));
    binary += String.fromCharCode(...slice);
  }
  if (typeof btoa === 'function') {
    return btoa(binary);
  }
  return Buffer.from(bytes).toString('base64');
}

export function decodeBase64ToUint8Array(b64: string): Uint8Array {
  if (!b64) return new Uint8Array(0);
  if (typeof atob === 'function') {
    const binary = atob(b64);
    const len = binary.length;
    const out = new Uint8Array(len);
    for (let i = 0; i < len; i++) {
      out[i] = binary.charCodeAt(i);
    }
    return out;
  }
  return new Uint8Array(Buffer.from(b64, 'base64'));
}

/**
 * Computes stroke width at render time from raw stylus/touch pressure + instantaneous velocity.
 * - Pressure uses a responsive power curve (delicate hairlines on light touch, rich swell on firm press).
 * - Velocity uses a smooth asymptotic taper so slow strokes bloom slightly and fast flicks thin cleanly.
 */
export function computeDynamicStrokeWidthPx(
  baseWidthPx: number,
  pressure: number,
  velocityNormPerSec: number,
  tool: StrokeTool = 'PEN'
): number {
  const safeBase = Number.isFinite(baseWidthPx) && baseWidthPx > 0 ? baseWidthPx : 1;
  const preset = getBrushPreset(tool);
  const scaledBase = safeBase * preset.widthMultiplier;
  const safePressure = Math.max(0.05, Math.min(1.0, Number.isFinite(pressure) ? pressure : 0.5));
  const pressureScale = preset.pressureFloor + Math.pow(safePressure, 0.85) * preset.pressureSpan;
  const safeVel = Math.max(0, Number.isFinite(velocityNormPerSec) ? velocityNormPerSec : 0);
  const velocityFactor = preset.velocityFloor + preset.velocitySpan / (1 + safeVel * 0.85);
  return Math.max(0.65, scaledBase * pressureScale * velocityFactor);
}

/**
 * Computes smoothed instantaneous velocities (normalized canvas-widths per second)
 * using a minimum time lookback so coalesced 0-1ms events never create velocity spikes.
 */
export function computeSmoothedPointVelocities(
  rawPoints: ReadonlyArray<InkPoint>
): number[] {
  const n = rawPoints.length;
  if (n === 0) return [];
  if (n === 1) return [0];

  const velocities = new Array<number>(n).fill(0);
  let smoothedVel = 0;

  for (let i = 1; i < n; i++) {
    const curr = rawPoints[i];
    // Look back up to a few points until dt >= 4ms for stable velocity under high-rate coalesced input
    let refIdx = i - 1;
    let dist = 0;
    let dtSec = 0;
    for (let j = i - 1; j >= Math.max(0, i - 6); j--) {
      const pNext = rawPoints[j + 1];
      const pPrev = rawPoints[j];
      dist += Math.hypot(pNext.x - pPrev.x, pNext.y - pPrev.y);
      dtSec = (curr.t - pPrev.t) / 1000;
      refIdx = j;
      if (dtSec >= 0.004) break;
    }
    const safeDt = Math.max(0.004, dtSec);
    const instVel = Number.isFinite(dist) ? dist / safeDt : 0;
    smoothedVel = i === 1 && refIdx === 0
      ? instVel
      : smoothedVel * 0.62 + instVel * 0.38;
    velocities[i] = smoothedVel;
  }

  // Seed starting point slightly below first segment velocity to prevent an artificial thick bulb on fast strokes
  velocities[0] = Math.min(velocities[1] * 0.65, 1.5);
  return velocities;
}

export interface SmoothedInkSample {
  xPx: number;
  yPx: number;
  widthPx: number;
}

export interface InkStrokeBounds {
  minX: number;
  minY: number;
  maxX: number;
  maxY: number;
}

export function computeInkPointsBounds(points: ReadonlyArray<InkPoint>): InkStrokeBounds | null {
  if (points.length === 0) return null;
  let minX = Infinity;
  let maxX = -Infinity;
  let minY = Infinity;
  let maxY = -Infinity;
  for (let i = 0; i < points.length; i++) {
    const p = points[i];
    if (p.x < minX) minX = p.x;
    if (p.x > maxX) maxX = p.x;
    if (p.y < minY) minY = p.y;
    if (p.y > maxY) maxY = p.y;
  }
  return { minX, minY, maxX, maxY };
}

export function isStrokeBoundsVisible(
  bounds: InkStrokeBounds | null | undefined,
  viewMinX: number,
  viewMinY: number,
  viewMaxX: number,
  viewMaxY: number,
  paddingNorm = 0.02
): boolean {
  if (!bounds) return false;
  return !(
    bounds.maxX + paddingNorm < viewMinX ||
    bounds.minX - paddingNorm > viewMaxX ||
    bounds.maxY + paddingNorm < viewMinY ||
    bounds.minY - paddingNorm > viewMaxY
  );
}

export function quantizeStrokeWidthPx(widthPx: number, stepPx = 0.15): number {
  const safe = Math.max(0.65, Number.isFinite(widthPx) ? widthPx : 1);
  return Math.round(safe / stepPx) * stepPx;
}

/**
 * Expands raw captured normalized InkPoints into smooth Catmull-Rom interpolated samples
 * in pixel coordinates purely at render time (never mutating stored raw points).
 */
export function buildCatmullRomRenderSamples(
  rawPoints: ReadonlyArray<InkPoint>,
  canvasWidthPx: number,
  baseWidthPx: number,
  subdivisionsPerSegment: number = 4,
  tool: StrokeTool = 'PEN'
): SmoothedInkSample[] {
  if (rawPoints.length === 0 || canvasWidthPx <= 0) return [];

  if (rawPoints.length === 1) {
    const p = rawPoints[0];
    return [
      {
        xPx: p.x * canvasWidthPx,
        yPx: p.y * canvasWidthPx,
        widthPx: computeDynamicStrokeWidthPx(baseWidthPx, p.pressure, 0, tool),
      },
    ];
  }

  // First compute per-point smoothed widths using pressure + spike-rejected EMA velocity
  const velocities = computeSmoothedPointVelocities(rawPoints);
  const rawWidths: number[] = [];
  for (let i = 0; i < rawPoints.length; i++) {
    const targetW = computeDynamicStrokeWidthPx(
      baseWidthPx,
      rawPoints[i].pressure,
      velocities[i],
      tool
    );
    const smoothedW =
      i === 0 ? targetW : rawWidths[i - 1] * 0.38 + targetW * 0.62;
    rawWidths.push(smoothedW);
  }

  if (rawPoints.length === 2) {
    return [
      {
        xPx: rawPoints[0].x * canvasWidthPx,
        yPx: rawPoints[0].y * canvasWidthPx,
        widthPx: rawWidths[0],
      },
      {
        xPx: rawPoints[1].x * canvasWidthPx,
        yPx: rawPoints[1].y * canvasWidthPx,
        widthPx: rawWidths[1],
      },
    ];
  }

  const samples: SmoothedInkSample[] = [];
  const steps = Math.max(1, subdivisionsPerSegment);

  for (let i = 0; i < rawPoints.length - 1; i++) {
    const p0 = rawPoints[Math.max(0, i - 1)];
    const p1 = rawPoints[i];
    const p2 = rawPoints[i + 1];
    const p3 = rawPoints[Math.min(rawPoints.length - 1, i + 2)];
    const w1 = rawWidths[i];
    const w2 = rawWidths[i + 1];

    const stepStart = i === 0 ? 0 : 1;
    for (let s = stepStart; s <= steps; s++) {
      const u = s / steps;
      const u2 = u * u;
      const u3 = u2 * u;

      // Centripetal-style Catmull-Rom polynomial evaluation (0.5 tension)
      const xNorm =
        0.5 *
        (2 * p1.x +
          (-p0.x + p2.x) * u +
          (2 * p0.x - 5 * p1.x + 4 * p2.x - p3.x) * u2 +
          (-p0.x + 3 * p1.x - 3 * p2.x + p3.x) * u3);
      const yNorm =
        0.5 *
        (2 * p1.y +
          (-p0.y + p2.y) * u +
          (2 * p0.y - 5 * p1.y + 4 * p2.y - p3.y) * u2 +
          (-p0.y + 3 * p1.y - 3 * p2.y + p3.y) * u3);

      samples.push({
        xPx: xNorm * canvasWidthPx,
        yPx: yNorm * canvasWidthPx,
        widthPx: w1 + (w2 - w1) * u,
      });
    }
  }

  return samples;
}

/**
 * Distance from point P to segment AB in normalized coordinate space.
 */
function distancePointToSegmentSquared(
  px: number,
  py: number,
  ax: number,
  ay: number,
  bx: number,
  by: number
): number {
  const abx = bx - ax;
  const aby = by - ay;
  const lenSq = abx * abx + aby * aby;
  if (lenSq <= 1e-12) {
    const dx = px - ax;
    const dy = py - ay;
    return dx * dx + dy * dy;
  }
  const t = Math.max(0, Math.min(1, ((px - ax) * abx + (py - ay) * aby) / lenSq));
  const projX = ax + t * abx;
  const projY = ay + t * aby;
  const dx = px - projX;
  const dy = py - projY;
  return dx * dx + dy * dy;
}

/**
 * Stroke-level hit-test for the non-destructive eraser.
 * Returns IDs of visible (`!isErased`) strokes intersected by the eraser point `(xNorm, yNorm)`.
 */
export function findStrokesHitByEraser(params: {
  strokes: ReadonlyArray<Pick<InkStrokeRecord, 'id' | 'isErased' | 'baseWidthPx' | 'points'>>;
  xNorm: number;
  yNorm: number;
  eraserRadiusNorm: number;
  canvasWidthPx: number;
}): string[] {
  const { strokes, xNorm, yNorm, eraserRadiusNorm, canvasWidthPx } = params;
  const hitIds: string[] = [];
  const safeCanvasW = Math.max(1, canvasWidthPx);

  for (const stroke of strokes) {
    if (stroke.isErased) continue;
    const pts = decodeInkPointsBlob(stroke.points);
    if (pts.length === 0) continue;

    const halfStrokeNorm = (stroke.baseWidthPx * 0.5) / safeCanvasW;
    const threshold = eraserRadiusNorm + halfStrokeNorm;
    const thresholdSq = threshold * threshold;

    // Fast AABB reject
    let minX = Infinity;
    let maxX = -Infinity;
    let minY = Infinity;
    let maxY = -Infinity;
    for (let i = 0; i < pts.length; i++) {
      const p = pts[i];
      if (p.x < minX) minX = p.x;
      if (p.x > maxX) maxX = p.x;
      if (p.y < minY) minY = p.y;
      if (p.y > maxY) maxY = p.y;
    }
    if (
      xNorm < minX - threshold ||
      xNorm > maxX + threshold ||
      yNorm < minY - threshold ||
      yNorm > maxY + threshold
    ) {
      continue;
    }

    if (pts.length === 1) {
      const dx = xNorm - pts[0].x;
      const dy = yNorm - pts[0].y;
      if (dx * dx + dy * dy <= thresholdSq) {
        hitIds.push(stroke.id);
      }
      continue;
    }

    let hit = false;
    for (let i = 0; i < pts.length - 1; i++) {
      const dSq = distancePointToSegmentSquared(
        xNorm,
        yNorm,
        pts[i].x,
        pts[i].y,
        pts[i + 1].x,
        pts[i + 1].y
      );
      if (dSq <= thresholdSq) {
        hit = true;
        break;
      }
    }
    if (hit) {
      hitIds.push(stroke.id);
    }
  }

  return hitIds;
}

/**
 * Linearly interpolates all fields of an InkPoint at parameter `t` in [0, 1].
 */
function lerpInkPoint(a: InkPoint, b: InkPoint, t: number): InkPoint {
  const clamped = Math.max(0, Math.min(1, t));
  const pt: InkPoint = {
    x: a.x + (b.x - a.x) * clamped,
    y: a.y + (b.y - a.y) * clamped,
    t: a.t + (b.t - a.t) * clamped,
    pressure: a.pressure + (b.pressure - a.pressure) * clamped,
  };
  if (typeof a.tilt === 'number' || typeof b.tilt === 'number') {
    const at = a.tilt ?? b.tilt ?? 0;
    const bt = b.tilt ?? a.tilt ?? 0;
    pt.tilt = at + (bt - at) * clamped;
  }
  if (typeof a.orientation === 'number' || typeof b.orientation === 'number') {
    const ao = a.orientation ?? b.orientation ?? 0;
    const bo = b.orientation ?? a.orientation ?? 0;
    pt.orientation = ao + (bo - ao) * clamped;
  }
  return pt;
}

function appendDistinctPoint(target: InkPoint[], pt: InkPoint): void {
  if (target.length === 0) {
    target.push(pt);
    return;
  }
  const last = target[target.length - 1];
  const dx = pt.x - last.x;
  const dy = pt.y - last.y;
  if (dx * dx + dy * dy > 1e-10) {
    target.push(pt);
  }
}

/**
 * Clips a polyline against an eraser circle `(cx, cy, radius)` and returns surviving outside sub-polylines.
 */
export function clipPolylineOutsideCircle(
  points: ReadonlyArray<InkPoint>,
  cx: number,
  cy: number,
  radius: number
): InkPoint[][] {
  if (points.length === 0) return [];
  if (!Number.isFinite(cx) || !Number.isFinite(cy) || !Number.isFinite(radius) || radius <= 0) {
    return [points as InkPoint[]];
  }
  const rSq = radius * radius;

  if (points.length === 1) {
    const p = points[0];
    const dx = p.x - cx;
    const dy = p.y - cy;
    return dx * dx + dy * dy <= rSq ? [] : [[p]];
  }

  // Fast check: if NO point/segment intersects the circle, return the exact original polyline untouched
  // so closely-spaced points are never stripped or flagged as a false-positive split.
  let anyIntersection = false;
  for (let i = 0; i < points.length - 1; i++) {
    const a = points[i];
    const b = points[i + 1];
    const dx = b.x - a.x;
    const dy = b.y - a.y;
    const lenSq = dx * dx + dy * dy;
    const fx = a.x - cx;
    const fy = a.y - cy;
    if (lenSq <= 1e-12) {
      if (fx * fx + fy * fy <= rSq) {
        anyIntersection = true;
        break;
      }
      continue;
    }
    const bCoef = 2 * (fx * dx + fy * dy);
    const cCoef = fx * fx + fy * fy - rSq;
    const disc = bCoef * bCoef - 4 * lenSq * cCoef;
    if (disc > 0) {
      const sqrtDisc = Math.sqrt(disc);
      const t1 = (-bCoef - sqrtDisc) / (2 * lenSq);
      const t2 = (-bCoef + sqrtDisc) / (2 * lenSq);
      if (t2 > 0 && t1 < 1) {
        anyIntersection = true;
        break;
      }
    }
  }
  if (!anyIntersection) {
    return [points as InkPoint[]];
  }

  const out: InkPoint[][] = [];
  let current: InkPoint[] = [];

  const flushCurrent = () => {
    if (current.length >= 2) {
      out.push(current);
    }
    current = [];
  };

  for (let i = 0; i < points.length - 1; i++) {
    const a = points[i];
    const b = points[i + 1];
    const dx = b.x - a.x;
    const dy = b.y - a.y;
    const lenSq = dx * dx + dy * dy;
    const fx = a.x - cx;
    const fy = a.y - cy;

    if (lenSq <= 1e-12) {
      if (fx * fx + fy * fy > rSq) {
        appendDistinctPoint(current, a);
      } else {
        flushCurrent();
      }
      continue;
    }

    const bCoef = 2 * (fx * dx + fy * dy);
    const cCoef = fx * fx + fy * fy - rSq;
    const disc = bCoef * bCoef - 4 * lenSq * cCoef;

    if (disc <= 0) {
      // Segment never enters the interior of the circle
      appendDistinctPoint(current, a);
      appendDistinctPoint(current, b);
      continue;
    }

    const sqrtDisc = Math.sqrt(disc);
    const t1 = (-bCoef - sqrtDisc) / (2 * lenSq);
    const t2 = (-bCoef + sqrtDisc) / (2 * lenSq);

    if (t2 <= 0 || t1 >= 1) {
      // Intersection occurs outside [0, 1] -> entire segment outside circle
      appendDistinctPoint(current, a);
      appendDistinctPoint(current, b);
      continue;
    }

    if (t1 <= 0 && t2 >= 1) {
      // Entire segment [a, b] lies inside circle
      flushCurrent();
      continue;
    }

    if (t1 > 0) {
      // Segment starts outside and enters circle at t1
      appendDistinctPoint(current, a);
      appendDistinctPoint(current, lerpInkPoint(a, b, t1));
      flushCurrent();
    } else {
      // Segment starts inside circle
      flushCurrent();
    }

    if (t2 < 1) {
      // Segment exits circle at t2 and continues to b outside
      current = [lerpInkPoint(a, b, t2)];
      appendDistinctPoint(current, b);
    }
  }

  flushCurrent();
  return out;
}

export interface CircleEraseStrokeInput {
  id: string;
  pageId: string;
  zOrder: number;
  tool: StrokeTool;
  colorArgb: number;
  baseWidthPx: number;
  isErased: boolean;
  points: ReadonlyArray<InkPoint>;
}

export interface CircleEraseStrokeResult {
  removedIds: string[];
  addedStrokes: Array<Omit<CircleEraseStrokeInput, 'points'> & { points: InkPoint[] }>;
}

/**
 * Erases ONLY the parts of strokes falling inside a swept circular area `(from -> to)` of radius `eraserRadiusNorm`.
 * Splits touched strokes into intact outside sub-strokes so handwritten letters can be partially erased like a real eraser.
 */
export function eraseStrokesInCircle(params: {
  strokes: ReadonlyArray<CircleEraseStrokeInput>;
  fromXNorm: number;
  fromYNorm: number;
  toXNorm: number;
  toYNorm: number;
  eraserRadiusNorm: number;
  canvasWidthPx: number;
  createStrokeId: () => string;
  boundsLookup?: (stroke: CircleEraseStrokeInput) => InkStrokeBounds | null | undefined;
}): CircleEraseStrokeResult {
  const {
    strokes,
    fromXNorm,
    fromYNorm,
    toXNorm,
    toYNorm,
    eraserRadiusNorm,
    canvasWidthPx,
    createStrokeId,
    boundsLookup,
  } = params;

  if (
    !Number.isFinite(fromXNorm) ||
    !Number.isFinite(fromYNorm) ||
    !Number.isFinite(toXNorm) ||
    !Number.isFinite(toYNorm) ||
    !Number.isFinite(eraserRadiusNorm)
  ) {
    return { removedIds: [], addedStrokes: [] };
  }

  const safeW = Math.max(1, Number.isFinite(canvasWidthPx) ? canvasWidthPx : 800);
  const safeRadius = Math.max(1e-4, eraserRadiusNorm);
  const sweepDist = Math.hypot(toXNorm - fromXNorm, toYNorm - fromYNorm);
  const stepSize = Math.max(0.003, safeRadius * 0.4);
  const steps = Math.min(32, Math.max(1, Math.ceil(sweepDist / stepSize)));

  const sweepCenters: Array<{ x: number; y: number }> = [];
  for (let s = 0; s <= steps; s++) {
    const u = steps === 0 ? 0 : s / steps;
    sweepCenters.push({
      x: fromXNorm + (toXNorm - fromXNorm) * u,
      y: fromYNorm + (toYNorm - fromYNorm) * u,
    });
  }

  const sweepMinX = Math.min(fromXNorm, toXNorm) - safeRadius;
  const sweepMaxX = Math.max(fromXNorm, toXNorm) + safeRadius;
  const sweepMinY = Math.min(fromYNorm, toYNorm) - safeRadius;
  const sweepMaxY = Math.max(fromYNorm, toYNorm) + safeRadius;

  const removedIds: string[] = [];
  const addedStrokes: Array<Omit<CircleEraseStrokeInput, 'points'> & { points: InkPoint[] }> = [];

  for (const stroke of strokes) {
    if (stroke.isErased || stroke.points.length === 0) continue;

    const halfStrokeNorm = (stroke.baseWidthPx * 0.25) / safeW;
    const effectiveRadius = safeRadius + halfStrokeNorm;

    const bounds = boundsLookup?.(stroke) ?? computeInkPointsBounds(stroke.points);
    if (
      !bounds ||
      bounds.maxX < sweepMinX - halfStrokeNorm ||
      bounds.minX > sweepMaxX + halfStrokeNorm ||
      bounds.maxY < sweepMinY - halfStrokeNorm ||
      bounds.minY > sweepMaxY + halfStrokeNorm
    ) {
      continue;
    }

    let pieces: InkPoint[][] = [stroke.points as InkPoint[]];
    let touched = false;

    for (const c of sweepCenters) {
      const nextPieces: InkPoint[][] = [];
      for (const piece of pieces) {
        const clipped = clipPolylineOutsideCircle(piece, c.x, c.y, effectiveRadius);
        if (
          clipped.length !== 1 ||
          clipped[0].length !== piece.length ||
          clipped[0] !== piece
        ) {
          // Verify actual point coordinate change when length matches
          if (
            clipped.length === 1 &&
            clipped[0].length === piece.length &&
            clipped[0].every((pt, idx) => pt === piece[idx])
          ) {
            nextPieces.push(piece);
          } else {
            touched = true;
            nextPieces.push(...clipped);
          }
        } else {
          nextPieces.push(piece);
        }
      }
      pieces = nextPieces;
      if (pieces.length === 0) break;
    }

    if (!touched) continue;

    removedIds.push(stroke.id);
    for (const piece of pieces) {
      if (piece.length === 0) continue;
      addedStrokes.push({
        id: createStrokeId(),
        pageId: stroke.pageId,
        zOrder: stroke.zOrder,
        tool: stroke.tool,
        colorArgb: stroke.colorArgb,
        baseWidthPx: stroke.baseWidthPx,
        isErased: false,
        points: piece,
      });
    }
  }

  return { removedIds, addedStrokes };
}

/**
 * Applies a non-destructive stroke-level erase or un-erase across an immutable stroke array
 * without deleting rows or changing zOrder.
 */
export function setStrokesErasedState<T extends { id: string; isErased: boolean }>(
  strokes: ReadonlyArray<T>,
  targetIds: ReadonlyArray<string>,
  erased: boolean
): T[] {
  if (targetIds.length === 0) return [...strokes];
  const idSet = new Set(targetIds);
  return strokes.map((s) => (idSet.has(s.id) ? { ...s, isErased: erased } : s));
}

/**
 * Applies a split-erase or split-restore transition atomically without deleting history.
 */
export function applyStrokeReplacement<T extends { id: string; isErased: boolean }>(
  strokes: ReadonlyArray<T>,
  markErasedIds: ReadonlyArray<string>,
  ensureActiveStrokes: ReadonlyArray<T>,
  hideIds: ReadonlyArray<string> = []
): T[] {
  const eraseSet = new Set(markErasedIds);
  const hideSet = new Set(hideIds);
  const activeById = new Map(ensureActiveStrokes.map((s) => [s.id, { ...s, isErased: false }]));

  const updated = strokes.map((s) => {
    if (eraseSet.has(s.id) || hideSet.has(s.id)) {
      return { ...s, isErased: true };
    }
    const reactivated = activeById.get(s.id);
    if (reactivated) {
      activeById.delete(s.id);
      return reactivated;
    }
    return s;
  });

  for (const remainingNew of activeById.values()) {
    updated.push(remainingNew);
  }
  return updated;
}

export function argbToCssHex(argb: number): string {
  const r = (argb >>> 16) & 0xff;
  const g = (argb >>> 8) & 0xff;
  const b = argb & 0xff;
  return (
    '#' +
    r.toString(16).padStart(2, '0') +
    g.toString(16).padStart(2, '0') +
    b.toString(16).padStart(2, '0')
  );
}

export function cssHexToOpaqueArgb(hex: string | null | undefined): number | null {
  if (!hex || typeof hex !== 'string') return null;
  const cleaned = hex.trim().replace(/^#/, '');
  if (!/^[0-9a-fA-F]{6}$/.test(cleaned)) return null;
  const rgb = parseInt(cleaned, 16);
  return (0xff000000 | rgb) | 0;
}

export const LATEST_HANDWRITING_OPTIONS_STORAGE_KEY = 'aurora_latest_handwriting_options_v1';

export interface HandwritingToolOptions {
  tool: StrokeTool;
  colorArgb: number;
  widthPx: number;
  eraserRadiusPx: number;
  background: PageBackground;
}

export const DEFAULT_HANDWRITING_OPTIONS: HandwritingToolOptions = {
  tool: 'PEN',
  colorArgb: HANDWRITING_INK_PALETTE[0].argb,
  widthPx: HANDWRITING_WIDTH_PRESETS[1].widthPx,
  eraserRadiusPx: HANDWRITING_ERASER_PRESETS[1].radiusPx,
  background: 'BLANK',
};

export interface HandwritingOptionsStorage {
  getItem(key: string): string | null;
  setItem(key: string, value: string): void;
}

export function sanitizeHandwritingToolOptions(raw: unknown): HandwritingToolOptions {
  if (!raw || typeof raw !== 'object') {
    return { ...DEFAULT_HANDWRITING_OPTIONS };
  }
  const candidate = raw as Record<string, unknown>;

  const tool: StrokeTool =
    candidate.tool === 'ERASER' || isDrawingBrushTool(candidate.tool as string)
      ? (candidate.tool as StrokeTool)
      : DEFAULT_HANDWRITING_OPTIONS.tool;

  let colorArgb = DEFAULT_HANDWRITING_OPTIONS.colorArgb;
  if (typeof candidate.colorArgb === 'number' && Number.isFinite(candidate.colorArgb)) {
    const normalizedArgb = candidate.colorArgb | 0;
    const isOpaque = ((normalizedArgb >>> 24) & 0xff) === 0xff;
    if (isOpaque) {
      colorArgb = normalizedArgb;
    }
  }

  let widthPx = DEFAULT_HANDWRITING_OPTIONS.widthPx;
  if (typeof candidate.widthPx === 'number' && Number.isFinite(candidate.widthPx)) {
    const matchedWidth = HANDWRITING_WIDTH_PRESETS.find(
      (p) => Math.abs(p.widthPx - (candidate.widthPx as number)) < 0.05
    );
    if (matchedWidth) {
      widthPx = matchedWidth.widthPx;
    }
  }

  let eraserRadiusPx = DEFAULT_HANDWRITING_OPTIONS.eraserRadiusPx;
  if (typeof candidate.eraserRadiusPx === 'number' && Number.isFinite(candidate.eraserRadiusPx)) {
    const matchedEraser = HANDWRITING_ERASER_PRESETS.find(
      (p) => Math.abs(p.radiusPx - (candidate.eraserRadiusPx as number)) < 0.5
    );
    if (matchedEraser) {
      eraserRadiusPx = matchedEraser.radiusPx;
    }
  }

  const background: PageBackground =
    candidate.background === 'BLANK' ||
    candidate.background === 'RULED' ||
    candidate.background === 'GRID'
      ? candidate.background
      : DEFAULT_HANDWRITING_OPTIONS.background;

  return {
    tool,
    colorArgb,
    widthPx,
    eraserRadiusPx,
    background,
  };
}

export function loadLatestHandwritingOptions(
  storage?: Pick<HandwritingOptionsStorage, 'getItem'> | null
): HandwritingToolOptions {
  if (!storage) {
    return { ...DEFAULT_HANDWRITING_OPTIONS };
  }
  try {
    const raw = storage.getItem(LATEST_HANDWRITING_OPTIONS_STORAGE_KEY);
    if (!raw) {
      return { ...DEFAULT_HANDWRITING_OPTIONS };
    }
    return sanitizeHandwritingToolOptions(JSON.parse(raw));
  } catch {
    return { ...DEFAULT_HANDWRITING_OPTIONS };
  }
}

export function saveLatestHandwritingOptions(
  partial: Partial<HandwritingToolOptions>,
  storage?: HandwritingOptionsStorage | null
): HandwritingToolOptions {
  const current = loadLatestHandwritingOptions(storage);
  const merged = sanitizeHandwritingToolOptions({ ...current, ...partial });
  if (storage) {
    try {
      storage.setItem(LATEST_HANDWRITING_OPTIONS_STORAGE_KEY, JSON.stringify(merged));
    } catch {
      // Ignore storage quota or private-browsing write errors
    }
  }
  return merged;
}

export function resolveInitialHandwritingTool(): StrokeTool {
  return 'PEN';
}


