import React, { useEffect, useMemo, useRef, useState, useCallback } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import {
  PenTool,
  Eraser,
  Check,
  Move,
  Minus,
  Plus,
  ChevronDown,
  ChevronUp,
  File,
  AlignJustify,
  Grid3x3,
  ArrowLeft,
  Share2,
  Maximize2,
  Minimize2,
  Palette,
  CircleDot,
  Layers,
  Pencil,
  Brush,
  Highlighter,
  Feather,
} from 'lucide-react';
import {
  InkPoint,
  PageBackground,
  StrokeTool,
  SerializedInkStroke,
} from '../types';
import {
  DEFAULT_CANVAS_ZOOM,
  DrawingBrushTool,
  HANDWRITING_BRUSH_PRESETS,
  HANDWRITING_ERASER_PRESETS,
  HANDWRITING_INK_PALETTE,
  HANDWRITING_WIDTH_PRESETS,
  InkStrokeBounds,
  MAX_CANVAS_ZOOM,
  MIN_CANVAS_ZOOM,
  argbToCssHex,
  buildCatmullRomRenderSamples,
  clampCanvasPan,
  clampCanvasZoom,
  clampPinchCanvasZoom,
  computeInkPointsBounds,
  computePinchZoomAndPan,
  cssHexToOpaqueArgb,
  decodeBase64ToUint8Array,
  decodeInkPointsBlob,
  encodeInkPointsBlob,
  encodeUint8ArrayToBase64,
  eraseStrokesInCircle,
  getBrushPreset,
  isDrawingBrushTool,
  isStrokeBoundsVisible,
  quantizeStrokeWidthPx,
  resolveCanvasPointerAction,
  screenPxToWorldNorm,
  stepCanvasZoom,
} from '../utils/handwriting';

interface HandwritingCanvasProps {
  pageId: string;
  background: PageBackground;
  strokes: SerializedInkStroke[];
  selectedColorArgb: number;
  selectedWidthPx: number;
  selectedEraserRadiusPx: number;
  selectedTool: StrokeTool;
  isReadOnly: boolean;
  isFullscreenFocus?: boolean;
  isOpeningTransitionActive?: boolean;
  isMaximizedEdgeToEdge?: boolean;
  topOverlayPaddingPx?: number;
  showIntegratedHeader?: boolean;
  noteTitle?: string;
  noteEditedTitle?: string;
  canUndo?: boolean;
  canRedo?: boolean;
  isSavedClean?: boolean;
  saveButtonState?: 'idle' | 'dirty' | 'saved';
  showSavedIndicator?: boolean;
  onBackClick?: () => void;
  onTitleClick?: () => void;
  onUndoClick?: () => void;
  onRedoClick?: () => void;
  onSaveClick?: () => void;
  onShareClick?: () => void;
  onToggleFullscreen?: () => void;
  bottomRightLeadingSlot?: React.ReactNode;
  onSelectColor: (argb: number) => void;
  onSelectWidth: (widthPx: number) => void;
  onSelectEraserRadius: (radiusPx: number) => void;
  onSelectTool: (tool: StrokeTool) => void;
  onChangeBackground: (bg: PageBackground) => void;
  onStrokeStarted?: (stroke: SerializedInkStroke) => void;
  onStrokeUpdated?: (stroke: SerializedInkStroke) => void;
  onCommitStroke: (stroke: SerializedInkStroke) => void;
  onEraseSplitCommitted: (removedIds: string[], addedStrokes: SerializedInkStroke[]) => void;
  onStylusDetected?: () => void;
}

const PAPER_BG_COLOR = '#FCFBF8';
const PAPER_LINE_COLOR = 'rgba(139, 92, 246, 0.14)';
const PAPER_MARGIN_COLOR = 'rgba(239, 68, 68, 0.16)';
const PAPER_GRID_COLOR = 'rgba(139, 92, 246, 0.11)';

function drawPaperSurface(
  ctx: CanvasRenderingContext2D,
  widthPx: number,
  heightPx: number,
  background: PageBackground,
  zoomScale = 1,
  panXNorm = 0,
  panYNorm = 0
): void {
  ctx.fillStyle = PAPER_BG_COLOR;
  ctx.fillRect(0, 0, widthPx, heightPx);

  const safeZoom = clampPinchCanvasZoom(zoomScale);
  const pixelsPerUnit = Math.max(1, widthPx * safeZoom);
  const originXPx = -panXNorm * pixelsPerUnit;
  const originYPx = -panYNorm * pixelsPerUnit;

  // Subtle paper texture specks anchored to world coordinates
  ctx.fillStyle = 'rgba(30, 26, 36, 0.018)';
  const grainStep = Math.max(14, Math.round((widthPx / 38) * safeZoom));
  const startCol = Math.floor((panXNorm * pixelsPerUnit) / grainStep);
  const endCol = Math.ceil((panXNorm * pixelsPerUnit + widthPx) / grainStep);
  const startRow = Math.floor((panYNorm * pixelsPerUnit) / grainStep);
  const endRow = Math.ceil((panYNorm * pixelsPerUnit + heightPx) / grainStep);
  for (let col = startCol; col <= endCol; col++) {
    const gx = originXPx + col * grainStep + grainStep * 0.4;
    if (gx < 0 || gx > widthPx) continue;
    for (let row = startRow; row <= endRow; row++) {
      const gy = originYPx + row * grainStep + grainStep * 0.4;
      if (gy < 0 || gy > heightPx) continue;
      if (((col * 31 + row * 17) & 3) === 0) {
        ctx.fillRect(gx, gy, Math.max(0.8, 1.1 * safeZoom), Math.max(0.8, 1.1 * safeZoom));
      }
    }
  }

  if (background === 'RULED') {
    const worldSpacing = Math.max(0.048, 22 / Math.max(1, widthPx));
    const screenSpacing = Math.max(10, worldSpacing * pixelsPerUnit);
    ctx.strokeStyle = PAPER_LINE_COLOR;
    ctx.lineWidth = Math.max(0.75, (widthPx / 760) * safeZoom);
    const firstIdx = Math.max(0, Math.floor((panYNorm - worldSpacing * 1.6) / worldSpacing));
    for (let idx = firstIdx; idx < firstIdx + 300; idx++) {
      const wy = worldSpacing * 1.6 + idx * worldSpacing;
      const sy = (wy - panYNorm) * pixelsPerUnit;
      if (sy > heightPx + screenSpacing) break;
      if (sy >= -2) {
        ctx.beginPath();
        ctx.moveTo(0, sy);
        ctx.lineTo(widthPx, sy);
        ctx.stroke();
      }
    }
    const marginX = originXPx + Math.max(0.095, 28 / Math.max(1, widthPx)) * pixelsPerUnit;
    if (marginX >= -4 && marginX <= widthPx + 4) {
      ctx.strokeStyle = PAPER_MARGIN_COLOR;
      ctx.lineWidth = Math.max(0.85, (widthPx / 620) * safeZoom);
      ctx.beginPath();
      ctx.moveTo(marginX, 0);
      ctx.lineTo(marginX, heightPx);
      ctx.stroke();
    }
  } else if (background === 'GRID') {
    const worldCell = Math.max(0.038, 18 / Math.max(1, widthPx));
    const screenCell = Math.max(8, worldCell * pixelsPerUnit);
    ctx.strokeStyle = PAPER_GRID_COLOR;
    ctx.lineWidth = Math.max(0.65, (widthPx / 800) * safeZoom);
    const firstCol = Math.max(1, Math.floor(panXNorm / worldCell));
    for (let col = firstCol; col < firstCol + 300; col++) {
      const sx = (col * worldCell - panXNorm) * pixelsPerUnit;
      if (sx > widthPx + screenCell) break;
      if (sx >= -2) {
        ctx.beginPath();
        ctx.moveTo(sx, 0);
        ctx.lineTo(sx, heightPx);
        ctx.stroke();
      }
    }
    const firstRow = Math.max(1, Math.floor(panYNorm / worldCell));
    for (let row = firstRow; row < firstRow + 300; row++) {
      const sy = (row * worldCell - panYNorm) * pixelsPerUnit;
      if (sy > heightPx + screenCell) break;
      if (sy >= -2) {
        ctx.beginPath();
        ctx.moveTo(0, sy);
        ctx.lineTo(widthPx, sy);
        ctx.stroke();
      }
    }
  }
}

const CALLIGRAPHY_NIB_ANGLE_RAD = (-38 * Math.PI) / 180;
const CALLIGRAPHY_NIB_COS = Math.cos(CALLIGRAPHY_NIB_ANGLE_RAD);
const CALLIGRAPHY_NIB_SIN = Math.sin(CALLIGRAPHY_NIB_ANGLE_RAD);

function getHexLuminance(hex: string): number {
  const clean = hex.replace('#', '');
  if (clean.length !== 6) return 128;
  const r = parseInt(clean.slice(0, 2), 16);
  const g = parseInt(clean.slice(2, 4), 16);
  const b = parseInt(clean.slice(4, 6), 16);
  return 0.299 * r + 0.587 * g + 0.114 * b;
}

function isLightHexColor(hex: string): boolean {
  return getHexLuminance(hex) > 186;
}

function isDarkHexColor(hex: string): boolean {
  return getHexLuminance(hex) < 60;
}

function drawDecodedStroke(
  ctx: CanvasRenderingContext2D,
  points: ReadonlyArray<InkPoint>,
  colorArgb: number,
  baseWidthPx: number,
  widthPx: number,
  zoomScale = 1,
  panXNorm = 0,
  panYNorm = 0,
  subdivisionsPerSegment = 4,
  minSegmentStepPx = 1.2,
  tool: StrokeTool = 'PEN'
): void {
  if (points.length === 0) return;
  const preset = getBrushPreset(tool);
  const safeZoom = clampPinchCanvasZoom(zoomScale);
  const pixelsPerUnit = Math.max(1, widthPx * safeZoom);
  const widthScale = widthPx / 720;
  const scaledBase = Math.max(0.65, baseWidthPx * Math.max(0.32, widthScale) * safeZoom);
  const samples = buildCatmullRomRenderSamples(
    points,
    pixelsPerUnit,
    scaledBase,
    subdivisionsPerSegment,
    tool
  );
  if (samples.length === 0) return;

  const offsetXPx = -panXNorm * pixelsPerUnit;
  const offsetYPx = -panYNorm * pixelsPerUnit;

  const strokeColor = argbToCssHex(colorArgb);
  ctx.save();
  ctx.globalAlpha = preset.opacity;
  if (preset.useMultiplyBlend) {
    ctx.globalCompositeOperation = 'multiply';
  }
  ctx.fillStyle = strokeColor;
  ctx.strokeStyle = strokeColor;
  ctx.lineCap = preset.lineCap;
  ctx.lineJoin = 'round';

  if (samples.length === 1) {
    const s = samples[0];
    const cx = s.xPx + offsetXPx;
    const cy = s.yPx + offsetYPx;
    if (preset.isCalligraphy) {
      const half = Math.max(1.8, s.widthPx * 0.92);
      const nx = CALLIGRAPHY_NIB_COS * half;
      const ny = CALLIGRAPHY_NIB_SIN * half;
      ctx.lineWidth = Math.max(0.6, s.widthPx * 0.16);
      ctx.lineCap = 'butt';
      ctx.beginPath();
      ctx.moveTo(cx - nx, cy - ny);
      ctx.lineTo(cx + nx, cy + ny);
      ctx.stroke();
    } else if (preset.useMultiplyBlend) {
      const half = Math.max(2.0, s.widthPx * 0.5);
      ctx.beginPath();
      ctx.rect(cx - half * 0.55, cy - half, half * 1.1, half * 2);
      ctx.fill();
    } else if (preset.lineCap === 'square') {
      const half = Math.max(1.2, s.widthPx * 0.5);
      ctx.beginPath();
      ctx.rect(cx - half, cy - half, half * 2, half * 2);
      ctx.fill();
    } else if (preset.isPencil) {
      const r = Math.max(0.7, s.widthPx * 0.44);
      ctx.globalAlpha = preset.opacity * 0.62;
      ctx.beginPath();
      ctx.arc(cx, cy, r, 0, Math.PI * 2);
      ctx.fill();
      ctx.globalAlpha = preset.opacity * 0.42;
      ctx.beginPath();
      ctx.arc(cx - r * 0.42, cy + r * 0.34, r * 0.72, 0, Math.PI * 2);
      ctx.fill();
      ctx.globalAlpha = preset.opacity * 0.36;
      ctx.beginPath();
      ctx.arc(cx + r * 0.46, cy - r * 0.3, r * 0.66, 0, Math.PI * 2);
      ctx.fill();
    } else {
      ctx.beginPath();
      ctx.arc(cx, cy, Math.max(0.65, s.widthPx * 0.5), 0, Math.PI * 2);
      ctx.fill();
    }
    ctx.restore();
    return;
  }

  const minStepSq = minSegmentStepPx * minSegmentStepPx;

  if (preset.isCalligraphy) {
    const filtered: Array<{ x: number; y: number; half: number }> = [
      {
        x: samples[0].xPx + offsetXPx,
        y: samples[0].yPx + offsetYPx,
        half: Math.max(1.8, samples[0].widthPx * 0.92),
      },
    ];
    for (let i = 1; i < samples.length; i++) {
      const s = samples[i];
      const x = s.xPx + offsetXPx;
      const y = s.yPx + offsetYPx;
      const prev = filtered[filtered.length - 1];
      const isLast = i === samples.length - 1;
      const dx = x - prev.x;
      const dy = y - prev.y;
      if (!isLast && dx * dx + dy * dy < minStepSq * 0.45) continue;
      filtered.push({ x, y, half: Math.max(1.8, s.widthPx * 0.92) });
    }
    ctx.lineCap = 'butt';
    ctx.lineJoin = 'round';
    ctx.beginPath();
    for (let i = 0; i < filtered.length - 1; i++) {
      const a = filtered[i];
      const b = filtered[i + 1];
      const anx = CALLIGRAPHY_NIB_COS * a.half;
      const any = CALLIGRAPHY_NIB_SIN * a.half;
      const bnx = CALLIGRAPHY_NIB_COS * b.half;
      const bny = CALLIGRAPHY_NIB_SIN * b.half;
      // Enforce consistent positive winding so crossing/looping strokes never cancel into holes
      const cross = (b.x - a.x) * any - (b.y - a.y) * anx;
      if (cross >= 0) {
        ctx.moveTo(a.x - anx, a.y - any);
        ctx.lineTo(a.x + anx, a.y + any);
        ctx.lineTo(b.x + bnx, b.y + bny);
        ctx.lineTo(b.x - bnx, b.y - bny);
      } else {
        ctx.moveTo(a.x + anx, a.y + any);
        ctx.lineTo(a.x - anx, a.y - any);
        ctx.lineTo(b.x - bnx, b.y - bny);
        ctx.lineTo(b.x + bnx, b.y + bny);
      }
      ctx.closePath();
    }
    ctx.fill();
    // Hairline spine preserves razor-thin strokes parallel to the nib angle
    ctx.lineWidth = Math.max(0.5, 0.55 * Math.max(0.7, Math.min(1.3, safeZoom)));
    ctx.beginPath();
    ctx.moveTo(filtered[0].x, filtered[0].y);
    for (let i = 1; i < filtered.length; i++) {
      ctx.lineTo(filtered[i].x, filtered[i].y);
    }
    ctx.stroke();
    ctx.restore();
    return;
  }

  // Translucent uniform brushes (Highlighter & Marker) MUST draw as a single continuous path
  // so segment junctions never double-blend into dark bands or leave gaps on curves.
  if (preset.useMultiplyBlend || preset.lineCap === 'square') {
    let avgWidth = 0;
    for (let i = 0; i < samples.length; i++) avgWidth += samples[i].widthPx;
    avgWidth = Math.max(1.2, avgWidth / samples.length);
    ctx.lineWidth = avgWidth;
    ctx.beginPath();
    let lastX = samples[0].xPx + offsetXPx;
    let lastY = samples[0].yPx + offsetYPx;
    ctx.moveTo(lastX, lastY);
    for (let i = 1; i < samples.length; i++) {
      const s = samples[i];
      const x = s.xPx + offsetXPx;
      const y = s.yPx + offsetYPx;
      const isLast = i === samples.length - 1;
      const dx = x - lastX;
      const dy = y - lastY;
      if (!isLast && dx * dx + dy * dy < minStepSq * 0.65) continue;
      ctx.lineTo(x, y);
      lastX = x;
      lastY = y;
    }
    ctx.stroke();
    ctx.restore();
    return;
  }

  const drawSingleContinuousPath = (
    ox: number,
    oy: number,
    widthScaleFactor: number
  ) => {
    let avgWidth = 0;
    for (let i = 0; i < samples.length; i++) avgWidth += samples[i].widthPx;
    avgWidth = Math.max(0.65, (avgWidth / samples.length) * widthScaleFactor);
    ctx.lineWidth = avgWidth;
    ctx.beginPath();
    let lastX = samples[0].xPx + offsetXPx + ox;
    let lastY = samples[0].yPx + offsetYPx + oy;
    ctx.moveTo(lastX, lastY);
    for (let i = 1; i < samples.length; i++) {
      const s = samples[i];
      const x = s.xPx + offsetXPx + ox;
      const y = s.yPx + offsetYPx + oy;
      const isLast = i === samples.length - 1;
      const dx = x - lastX;
      const dy = y - lastY;
      if (!isLast && dx * dx + dy * dy < minStepSq * 0.65) continue;
      ctx.lineTo(x, y);
      lastX = x;
      lastY = y;
    }
    ctx.stroke();
  };

  if (preset.isPencil) {
    // Layered toothy graphite texture (no slick solid ink core)
    const grainScale = Math.max(0.65, Math.min(1.8, safeZoom));
    const avgW = Math.max(0.8, samples.reduce((acc, s) => acc + s.widthPx, 0) / samples.length);
    const fiberSpread = Math.min(3.2, Math.max(0.55, avgW * 0.28));

    ctx.globalAlpha = preset.opacity * 0.58;
    ctx.setLineDash([2.3 * grainScale, 1.15 * grainScale, 0.9 * grainScale, 1.35 * grainScale]);
    drawSingleContinuousPath(0, 0, 0.9);

    ctx.globalAlpha = preset.opacity * 0.44;
    ctx.lineDashOffset = 1.2 * grainScale;
    ctx.setLineDash([1.45 * grainScale, 1.95 * grainScale]);
    drawSingleContinuousPath(-fiberSpread, fiberSpread * 0.72, 0.66);

    ctx.globalAlpha = preset.opacity * 0.36;
    ctx.lineDashOffset = 2.6 * grainScale;
    ctx.setLineDash([1.15 * grainScale, 2.35 * grainScale]);
    drawSingleContinuousPath(fiberSpread * 0.92, -fiberSpread * 0.68, 0.6);

    ctx.setLineDash([]);
    ctx.lineDashOffset = 0;
    ctx.restore();
    return;
  }

  const drawSamplePath = (ox: number, oy: number, widthScaleFactor: number) => {
    let lastX = samples[0].xPx + offsetXPx + ox;
    let lastY = samples[0].yPx + offsetYPx + oy;
    let lastWidth = samples[0].widthPx * widthScaleFactor;
    let activeWidth = -1;
    let pathOpen = false;

    for (let i = 1; i < samples.length; i++) {
      const s = samples[i];
      const x = s.xPx + offsetXPx + ox;
      const y = s.yPx + offsetYPx + oy;
      const isLast = i === samples.length - 1;
      const dx = x - lastX;
      const dy = y - lastY;
      if (!isLast && dx * dx + dy * dy < minStepSq) {
        continue;
      }

      const bucketWidth = quantizeStrokeWidthPx(
        Math.max(0.65, (lastWidth + s.widthPx * widthScaleFactor) * 0.5),
        0.15
      );
      if (!pathOpen || Math.abs(bucketWidth - activeWidth) > 0.01) {
        if (pathOpen) {
          ctx.lineWidth = activeWidth;
          ctx.stroke();
        }
        ctx.beginPath();
        ctx.moveTo(lastX, lastY);
        activeWidth = bucketWidth;
        pathOpen = true;
      }
      ctx.lineTo(x, y);
      lastX = x;
      lastY = y;
      lastWidth = s.widthPx * widthScaleFactor;
    }

    if (pathOpen) {
      ctx.lineWidth = activeWidth;
      ctx.stroke();
    }
  };

  drawSamplePath(0, 0, 1);

  ctx.restore();
}

export interface CachedInkPointsEntry {
  b64: string;
  points: InkPoint[];
  bounds: InkStrokeBounds | null;
}

function getOrDecodeStrokeEntry(
  stroke: SerializedInkStroke,
  decodedPointsCache?: Map<string, CachedInkPointsEntry>
): CachedInkPointsEntry {
  const cached = decodedPointsCache?.get(stroke.id);
  if (cached && cached.b64 === stroke.pointsBase64) {
    return cached;
  }
  const points = decodeInkPointsBlob(decodeBase64ToUint8Array(stroke.pointsBase64));
  const entry: CachedInkPointsEntry = {
    b64: stroke.pointsBase64,
    points,
    bounds: computeInkPointsBounds(points),
  };
  decodedPointsCache?.set(stroke.id, entry);
  return entry;
}

export function renderInkPageToCanvasContext(params: {
  ctx: CanvasRenderingContext2D;
  widthPx: number;
  heightPx: number;
  background: PageBackground;
  strokes: ReadonlyArray<SerializedInkStroke>;
  decodedPointsCache?: Map<string, CachedInkPointsEntry>;
  pendingStrokesMap?: Map<string, { stroke: SerializedInkStroke; points: InkPoint[]; bounds?: InkStrokeBounds | null }>;
  skipStrokeId?: string | null;
  inProgressPoints?: ReadonlyArray<InkPoint>;
  inProgressColorArgb?: number;
  inProgressWidthPx?: number;
  inProgressTool?: StrokeTool;
  eraserCursor?: { xNorm: number; yNorm: number; radiusPx: number } | null;
  zoomScale?: number;
  panXNorm?: number;
  panYNorm?: number;
  subdivisionsPerSegment?: number;
}): void {
  const {
    ctx,
    widthPx,
    heightPx,
    background,
    strokes,
    decodedPointsCache,
    pendingStrokesMap,
    skipStrokeId,
    inProgressPoints,
    inProgressColorArgb,
    inProgressWidthPx,
    inProgressTool = 'PEN',
    eraserCursor,
    zoomScale = 1,
    panXNorm = 0,
    panYNorm = 0,
    subdivisionsPerSegment,
  } = params;

  const safeZoom = clampPinchCanvasZoom(zoomScale);
  drawPaperSurface(ctx, widthPx, heightPx, background, safeZoom, panXNorm, panYNorm);

  const ordered = strokes
    .filter((s) => !s.isErased && s.id !== skipStrokeId)
    .sort((a, b) => a.zOrder - b.zOrder);

  const pixelsPerUnit = Math.max(1, widthPx * safeZoom);
  const viewMinXNorm = panXNorm;
  const viewMinYNorm = panYNorm;
  const viewMaxXNorm = panXNorm + widthPx / pixelsPerUnit;
  const viewMaxYNorm = panYNorm + heightPx / pixelsPerUnit;
  const baseSubdiv =
    typeof subdivisionsPerSegment === 'number'
      ? subdivisionsPerSegment
      : ordered.length > 60 || safeZoom < 0.75
      ? 2
      : 3;

  const renderedIds = new Set<string>();
  for (const stroke of ordered) {
    const entry = getOrDecodeStrokeEntry(stroke, decodedPointsCache);
    const pending = pendingStrokesMap?.get(stroke.id);
    if (pending && entry.points.length < pending.points.length) {
      continue;
    }
    const padNorm = Math.max(0.02, (stroke.baseWidthPx * 1.8) / pixelsPerUnit);
    if (
      !isStrokeBoundsVisible(
        entry.bounds,
        viewMinXNorm,
        viewMinYNorm,
        viewMaxXNorm,
        viewMaxYNorm,
        padNorm
      )
    ) {
      renderedIds.add(stroke.id);
      continue;
    }
    renderedIds.add(stroke.id);
    drawDecodedStroke(
      ctx,
      entry.points,
      stroke.colorArgb,
      stroke.baseWidthPx,
      widthPx,
      safeZoom,
      panXNorm,
      panYNorm,
      baseSubdiv,
      1.2,
      stroke.tool
    );
  }

  // Draw pending strokes that haven't settled into React props yet so strokes never disappear on lift
  if (pendingStrokesMap && pendingStrokesMap.size > 0) {
    const sortedPending = Array.from(pendingStrokesMap.values()).sort(
      (a, b) => a.stroke.zOrder - b.stroke.zOrder
    );
    for (const item of sortedPending) {
      if (renderedIds.has(item.stroke.id) || item.stroke.id === skipStrokeId || item.stroke.isErased) {
        continue;
      }
      drawDecodedStroke(
        ctx,
        item.points,
        item.stroke.colorArgb,
        item.stroke.baseWidthPx,
        widthPx,
        safeZoom,
        panXNorm,
        panYNorm,
        baseSubdiv,
        1.2,
        item.stroke.tool
      );
    }
  }

  if (
    inProgressPoints &&
    inProgressPoints.length > 0 &&
    typeof inProgressColorArgb === 'number' &&
    typeof inProgressWidthPx === 'number'
  ) {
    drawDecodedStroke(
      ctx,
      inProgressPoints,
      inProgressColorArgb,
      inProgressWidthPx,
      widthPx,
      safeZoom,
      panXNorm,
      panYNorm,
      2,
      1.2,
      inProgressTool
    );
  }

  if (eraserCursor) {
    const cx = (eraserCursor.xNorm - panXNorm) * pixelsPerUnit;
    const cy = (eraserCursor.yNorm - panYNorm) * pixelsPerUnit;
    ctx.save();
    ctx.beginPath();
    ctx.arc(cx, cy, eraserCursor.radiusPx, 0, Math.PI * 2);
    ctx.fillStyle = 'rgba(89, 37, 220, 0.12)';
    ctx.fill();
    ctx.lineWidth = 1.8;
    ctx.strokeStyle = 'rgba(89, 37, 220, 0.8)';
    ctx.stroke();
    ctx.restore();
  }
}

export function generateInkPreviewDataUrl(
  background: PageBackground,
  strokes: ReadonlyArray<SerializedInkStroke>
): string | null {
  if (typeof document === 'undefined') return null;
  const activeStrokes = strokes.filter((s) => !s.isErased);
  if (activeStrokes.length === 0) return null;

  let maxXNorm = 1.0;
  for (const s of activeStrokes) {
    const pts = decodeInkPointsBlob(decodeBase64ToUint8Array(s.pointsBase64));
    for (const p of pts) {
      if (Number.isFinite(p.x) && p.x + 0.03 > maxXNorm) {
        maxXNorm = p.x + 0.03;
      }
    }
  }
  const previewZoom = clampCanvasZoom(Math.min(1, 1 / Math.max(1, maxXNorm)));

  const canvas = document.createElement('canvas');
  const w = 320;
  const h = 210;
  canvas.width = w;
  canvas.height = h;
  const ctx = canvas.getContext('2d');
  if (!ctx) return null;

  renderInkPageToCanvasContext({
    ctx,
    widthPx: w,
    heightPx: h,
    background,
    strokes: activeStrokes,
    zoomScale: previewZoom,
    panXNorm: 0,
    panYNorm: 0,
    subdivisionsPerSegment: 1,
  });

  return canvas.toDataURL('image/png');
}

export const HandwritingCanvas: React.FC<HandwritingCanvasProps> = ({
  pageId,
  background,
  strokes,
  selectedColorArgb,
  selectedWidthPx,
  selectedEraserRadiusPx,
  selectedTool,
  isReadOnly,
  isFullscreenFocus = false,
  isOpeningTransitionActive = false,
  isMaximizedEdgeToEdge = false,
  topOverlayPaddingPx = 0,
  showIntegratedHeader = false,
  noteTitle = 'Handwritten Note',
  noteEditedTitle,
  canUndo = false,
  canRedo = false,
  isSavedClean = true,
  saveButtonState,
  showSavedIndicator = false,
  onBackClick,
  onTitleClick,
  onUndoClick,
  onRedoClick,
  onSaveClick,
  onShareClick,
  onToggleFullscreen,
  bottomRightLeadingSlot,
  onSelectColor,
  onSelectWidth,
  onSelectEraserRadius,
  onSelectTool,
  onChangeBackground,
  onStrokeStarted,
  onStrokeUpdated,
  onCommitStroke,
  onEraseSplitCommitted,
  onStylusDetected,
}) => {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const decodedCacheRef = useRef<Map<string, CachedInkPointsEntry>>(new Map());
  const pendingCommittedRef = useRef<Map<string, { stroke: SerializedInkStroke; points: InkPoint[]; bounds?: InkStrokeBounds }>>(
    new Map()
  );
  const staticCacheCanvasRef = useRef<HTMLCanvasElement | null>(null);
  const staticCacheMetaRef = useRef<{
    widthPx: number;
    heightPx: number;
    dpr: number;
    background: PageBackground;
    zoomScale: number;
    panXNorm: number;
    panYNorm: number;
    isOpeningTransitionActive: boolean;
    committedSigs: Array<{ id: string; b64: string; tool: StrokeTool }>;
  } | null>(null);

  const isStylusInRangeRef = useRef<boolean>(false);
  const activePointerIdRef = useRef<number | null>(null);
  const activeModeRef = useRef<StrokeTool | null>(null);
  const activeStrokeIdRef = useRef<string | null>(null);
  const activeStrokeZOrderRef = useRef<number>(1);
  const strokeStartMsRef = useRef<number>(0);
  const lastLiveSyncMsRef = useRef<number>(0);
  const activePointsRef = useRef<InkPoint[]>([]);

  // Active circular-eraser gesture state
  const workingErasePoolRef = useRef<SerializedInkStroke[] | null>(null);
  const erasePreExistingRemovedRef = useRef<Set<string>>(new Set());
  const eraseCreatedIdsRef = useRef<Set<string>>(new Set());
  const lastEraserNormRef = useRef<{ x: number; y: number } | null>(null);
  const eraserCursorNormRef = useRef<{ xNorm: number; yNorm: number } | null>(null);

  const rafDrawRef = useRef<number | null>(null);
  const brushDropdownRef = useRef<HTMLDivElement | null>(null);
  const eraserDropdownRef = useRef<HTMLDivElement | null>(null);
  const colorDropdownRef = useRef<HTMLDivElement | null>(null);
  const widthDropdownRef = useRef<HTMLDivElement | null>(null);
  const paperDropdownRef = useRef<HTMLDivElement | null>(null);
  const [showBrushMenu, setShowBrushMenu] = useState(false);
  const [showEraserMenu, setShowEraserMenu] = useState(false);
  const [showColorMenu, setShowColorMenu] = useState(false);
  const [showWidthMenu, setShowWidthMenu] = useState(false);
  const [showPaperMenu, setShowPaperMenu] = useState(false);
  const lastBrushToolRef = useRef<DrawingBrushTool>(
    isDrawingBrushTool(selectedTool) ? selectedTool : 'PEN'
  );
  if (isDrawingBrushTool(selectedTool)) {
    lastBrushToolRef.current = selectedTool;
  }
  const [canvasZoomScale, setCanvasZoomScale] = useState<number>(DEFAULT_CANVAS_ZOOM);
  const [canvasPanNorm, setCanvasPanNorm] = useState<{ x: number; y: number }>({ x: 0, y: 0 });
  const [isPanMode, setIsPanMode] = useState(false);
  const canvasZoomRef = useRef<number>(DEFAULT_CANVAS_ZOOM);
  const canvasPanRef = useRef<{ x: number; y: number }>({ x: 0, y: 0 });
  const isPanModeRef = useRef<boolean>(false);
  const selectedColorRef = useRef<number>(selectedColorArgb);
  const selectedWidthRef = useRef<number>(selectedWidthPx);
  const selectedEraserRadiusRef = useRef<number>(selectedEraserRadiusPx);
  const selectedToolRef = useRef<StrokeTool>(selectedTool);
  const isPanningGestureRef = useRef<boolean>(false);
  const lastPanClientRef = useRef<{ x: number; y: number } | null>(null);
  const panPointersRef = useRef<Map<number, { x: number; y: number }>>(new Map());
  const lastPinchStateRef = useRef<{ distPx: number; midX: number; midY: number } | null>(null);
  const [canvasCssSize, setCanvasCssSize] = useState<{ width: number; height: number }>({
    width: typeof window !== 'undefined' ? Math.max(300, window.innerWidth) : 720,
    height: typeof window !== 'undefined' ? Math.max(420, window.innerHeight) : 620,
  });
  const [palmRejectedCount, setPalmRejectedCount] = useState(0);

  canvasZoomRef.current = canvasZoomScale;
  canvasPanRef.current = canvasPanNorm;
  isPanModeRef.current = isPanMode;
  selectedColorRef.current = selectedColorArgb;
  selectedWidthRef.current = selectedWidthPx;
  selectedEraserRadiusRef.current = selectedEraserRadiusPx;
  selectedToolRef.current = selectedTool;

  useEffect(() => {
    setCanvasPanNorm({ x: 0, y: 0 });
    canvasPanRef.current = { x: 0, y: 0 };
  }, [pageId]);

  useEffect(() => {
    if (!isPanMode) {
      panPointersRef.current.clear();
      lastPinchStateRef.current = null;
      if (!activeModeRef.current) {
        isPanningGestureRef.current = false;
        lastPanClientRef.current = null;
        activePointerIdRef.current = null;
      }
    }
  }, [isPanMode]);

  useEffect(() => {
    if (isFullscreenFocus) {
      setShowBrushMenu(false);
      setShowEraserMenu(false);
      setShowColorMenu(false);
      setShowWidthMenu(false);
      setShowPaperMenu(false);
    }
  }, [isFullscreenFocus]);

  useEffect(() => {
    if (!showBrushMenu && !showEraserMenu && !showColorMenu && !showWidthMenu && !showPaperMenu) return;
    const handleOutside = (ev: PointerEvent) => {
      const target = ev.target as Node | null;
      if (
        showBrushMenu &&
        brushDropdownRef.current &&
        target &&
        !brushDropdownRef.current.contains(target)
      ) {
        setShowBrushMenu(false);
      }
      if (
        showEraserMenu &&
        eraserDropdownRef.current &&
        target &&
        !eraserDropdownRef.current.contains(target)
      ) {
        setShowEraserMenu(false);
      }
      if (
        showColorMenu &&
        colorDropdownRef.current &&
        target &&
        !colorDropdownRef.current.contains(target)
      ) {
        setShowColorMenu(false);
      }
      if (
        showWidthMenu &&
        widthDropdownRef.current &&
        target &&
        !widthDropdownRef.current.contains(target)
      ) {
        setShowWidthMenu(false);
      }
      if (
        showPaperMenu &&
        paperDropdownRef.current &&
        target &&
        !paperDropdownRef.current.contains(target)
      ) {
        setShowPaperMenu(false);
      }
    };
    const handleEscape = (ev: KeyboardEvent) => {
      if (ev.key === 'Escape') {
        setShowBrushMenu(false);
        setShowEraserMenu(false);
        setShowColorMenu(false);
        setShowWidthMenu(false);
        setShowPaperMenu(false);
      }
    };
    document.addEventListener('pointerdown', handleOutside, true);
    document.addEventListener('keydown', handleEscape);
    return () => {
      document.removeEventListener('pointerdown', handleOutside, true);
      document.removeEventListener('keydown', handleEscape);
    };
  }, [showBrushMenu, showEraserMenu, showColorMenu, showWidthMenu, showPaperMenu]);

  const visibleStrokes = useMemo(
    () => strokes.filter((s) => s.pageId === pageId && !s.isErased),
    [strokes, pageId]
  );

  // Prune pendingCommittedRef entries once props reflect them cleanly
  useEffect(() => {
    if (pendingCommittedRef.current.size === 0) return;
    const byId = new Map(strokes.map((s) => [s.id, s]));
    for (const [id, item] of pendingCommittedRef.current.entries()) {
      const propStroke = byId.get(id);
      if (propStroke) {
        if (propStroke.isErased || propStroke.pointsBase64 === item.stroke.pointsBase64) {
          pendingCommittedRef.current.delete(id);
        }
      }
    }
  }, [strokes]);

  // Measure paper container cleanly on resize
  useEffect(() => {
    const el = containerRef.current;
    if (!el) return;
    const updateSize = () => {
      const rect = el.getBoundingClientRect();
      const width = Math.max(300, Math.round(rect.width || 720));
      const height = isMaximizedEdgeToEdge
        ? Math.max(420, Math.round(rect.height || window.innerHeight || 640))
        : Math.max(460, Math.round(width * 0.92));
      setCanvasCssSize({ width, height });
    };
    updateSize();
    if (typeof ResizeObserver !== 'undefined') {
      const obs = new ResizeObserver(() => updateSize());
      obs.observe(el);
      return () => obs.disconnect();
    }
    window.addEventListener('resize', updateSize);
    return () => window.removeEventListener('resize', updateSize);
  }, [isMaximizedEdgeToEdge]);

  const drawFrame = useCallback(() => {
    rafDrawRef.current = null;
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    const dpr = Math.min(2.5, Math.max(1, window.devicePixelRatio || 1));
    const widthPx = canvasCssSize.width;
    const heightPx = canvasCssSize.height;
    const targetW = Math.round(widthPx * dpr);
    const targetH = Math.round(heightPx * dpr);
    if (canvas.width !== targetW || canvas.height !== targetH) {
      canvas.width = targetW;
      canvas.height = targetH;
    }

    const safeZoom = clampPinchCanvasZoom(canvasZoomRef.current);
    const panXNorm = canvasPanRef.current.x;
    const panYNorm = canvasPanRef.current.y;
    const skipId =
      activeModeRef.current && isDrawingBrushTool(activeModeRef.current)
        ? activeStrokeIdRef.current
        : null;
    const activePool = workingErasePoolRef.current ?? strokes;

    // Filter active committed strokes on this page (excluding in-progress stroke & superseded pending)
    const committedStrokes: SerializedInkStroke[] = [];
    if (!isOpeningTransitionActive) {
      let prevZ = Number.NEGATIVE_INFINITY;
      let isSorted = true;
      for (let i = 0; i < activePool.length; i++) {
        const s = activePool[i];
        if (s.pageId !== pageId || s.isErased || s.id === skipId) continue;
        const pending = pendingCommittedRef.current.get(s.id);
        if (pending) {
          const entry = getOrDecodeStrokeEntry(s, decodedCacheRef.current);
          if (entry.points.length < pending.points.length) continue;
        }
        if (s.zOrder < prevZ) isSorted = false;
        prevZ = s.zOrder;
        committedStrokes.push(s);
      }
      if (!isSorted) {
        committedStrokes.sort((a, b) => a.zOrder - b.zOrder);
      }
    }

    if (!staticCacheCanvasRef.current && typeof document !== 'undefined') {
      staticCacheCanvasRef.current = document.createElement('canvas');
    }
    const cacheCanvas = staticCacheCanvasRef.current;
    const cacheCtx = cacheCanvas?.getContext('2d') ?? null;

    if (cacheCanvas && cacheCtx) {
      if (cacheCanvas.width !== targetW || cacheCanvas.height !== targetH) {
        cacheCanvas.width = targetW;
        cacheCanvas.height = targetH;
        staticCacheMetaRef.current = null;
      }

      const prevMeta = staticCacheMetaRef.current;
      const transformUnchanged =
        prevMeta !== null &&
        prevMeta.widthPx === widthPx &&
        prevMeta.heightPx === heightPx &&
        prevMeta.dpr === dpr &&
        prevMeta.background === background &&
        prevMeta.zoomScale === safeZoom &&
        prevMeta.panXNorm === panXNorm &&
        prevMeta.panYNorm === panYNorm &&
        prevMeta.isOpeningTransitionActive === isOpeningTransitionActive;

      let exactHit = false;
      let canIncrementalAppend = false;
      let appendFromIndex = 0;

      if (transformUnchanged && prevMeta) {
        const prevSigs = prevMeta.committedSigs;
        if (prevSigs.length === committedStrokes.length) {
          exactHit = true;
          for (let i = 0; i < committedStrokes.length; i++) {
            if (
              prevSigs[i].id !== committedStrokes[i].id ||
              prevSigs[i].b64 !== committedStrokes[i].pointsBase64 ||
              prevSigs[i].tool !== committedStrokes[i].tool
            ) {
              exactHit = false;
              break;
            }
          }
        } else if (prevSigs.length > 0 && prevSigs.length < committedStrokes.length) {
          canIncrementalAppend = true;
          for (let i = 0; i < prevSigs.length; i++) {
            if (
              prevSigs[i].id !== committedStrokes[i].id ||
              prevSigs[i].b64 !== committedStrokes[i].pointsBase64 ||
              prevSigs[i].tool !== committedStrokes[i].tool
            ) {
              canIncrementalAppend = false;
              break;
            }
          }
          if (canIncrementalAppend) {
            appendFromIndex = prevSigs.length;
          }
        }
      }

      if (!exactHit) {
        const pixelsPerUnit = Math.max(1, widthPx * safeZoom);
        const viewMinXNorm = panXNorm;
        const viewMinYNorm = panYNorm;
        const viewMaxXNorm = panXNorm + widthPx / pixelsPerUnit;
        const viewMaxYNorm = panYNorm + heightPx / pixelsPerUnit;
        const baseSubdiv = committedStrokes.length > 60 || safeZoom < 0.75 ? 2 : 3;

        cacheCtx.save();
        cacheCtx.setTransform(dpr, 0, 0, dpr, 0, 0);

        if (!canIncrementalAppend) {
          drawPaperSurface(cacheCtx, widthPx, heightPx, background, safeZoom, panXNorm, panYNorm);
          appendFromIndex = 0;
        }

        for (let i = appendFromIndex; i < committedStrokes.length; i++) {
          const stroke = committedStrokes[i];
          const entry = getOrDecodeStrokeEntry(stroke, decodedCacheRef.current);
          const padNorm = Math.max(0.015, stroke.baseWidthPx / pixelsPerUnit);
          if (
            isStrokeBoundsVisible(
              entry.bounds,
              viewMinXNorm,
              viewMinYNorm,
              viewMaxXNorm,
              viewMaxYNorm,
              padNorm
            )
          ) {
            drawDecodedStroke(
              cacheCtx,
              entry.points,
              stroke.colorArgb,
              stroke.baseWidthPx,
              widthPx,
              safeZoom,
              panXNorm,
              panYNorm,
              baseSubdiv,
              1.2,
              stroke.tool
            );
          }
        }
        cacheCtx.restore();

        staticCacheMetaRef.current = {
          widthPx,
          heightPx,
          dpr,
          background,
          zoomScale: safeZoom,
          panXNorm,
          panYNorm,
          isOpeningTransitionActive,
          committedSigs: committedStrokes.map((s) => ({
            id: s.id,
            b64: s.pointsBase64,
            tool: s.tool,
          })),
        };
      }

      ctx.save();
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      ctx.drawImage(cacheCanvas, 0, 0, widthPx, heightPx);

      // Draw any pending strokes not yet reflected in committedStrokes
      if (!isOpeningTransitionActive && pendingCommittedRef.current.size > 0) {
        const committedIds = new Set(committedStrokes.map((s) => s.id));
        const sortedPending = Array.from(pendingCommittedRef.current.values()).sort(
          (a, b) => a.stroke.zOrder - b.stroke.zOrder
        );
        for (const item of sortedPending) {
          if (committedIds.has(item.stroke.id) || item.stroke.id === skipId || item.stroke.isErased) {
            continue;
          }
          drawDecodedStroke(
            ctx,
            item.points,
            item.stroke.colorArgb,
            item.stroke.baseWidthPx,
            widthPx,
            safeZoom,
            panXNorm,
            panYNorm,
            2,
            1.2,
            item.stroke.tool
          );
        }
      }

      // Draw the active in-progress stroke directly on top
      if (
        activeModeRef.current &&
        isDrawingBrushTool(activeModeRef.current) &&
        activePointsRef.current.length > 0
      ) {
        drawDecodedStroke(
          ctx,
          activePointsRef.current,
          selectedColorRef.current,
          selectedWidthRef.current,
          widthPx,
          safeZoom,
          panXNorm,
          panYNorm,
          2,
          1.2,
          activeModeRef.current
        );
      }

      const showEraserCircle =
        eraserCursorNormRef.current !== null &&
        (selectedToolRef.current === 'ERASER' || activeModeRef.current === 'ERASER');
      if (showEraserCircle) {
        const pixelsPerUnit = widthPx * safeZoom;
        const cx = (eraserCursorNormRef.current!.xNorm - panXNorm) * pixelsPerUnit;
        const cy = (eraserCursorNormRef.current!.yNorm - panYNorm) * pixelsPerUnit;
        ctx.beginPath();
        ctx.arc(cx, cy, selectedEraserRadiusRef.current, 0, Math.PI * 2);
        ctx.fillStyle = 'rgba(89, 37, 220, 0.12)';
        ctx.fill();
        ctx.lineWidth = 1.8;
        ctx.strokeStyle = 'rgba(89, 37, 220, 0.8)';
        ctx.stroke();
      }

      ctx.restore();
    } else {
      ctx.save();
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      const showEraserCircle =
        eraserCursorNormRef.current !== null &&
        (selectedToolRef.current === 'ERASER' || activeModeRef.current === 'ERASER');
      renderInkPageToCanvasContext({
        ctx,
        widthPx,
        heightPx,
        background,
        strokes: isOpeningTransitionActive ? [] : committedStrokes,
        decodedPointsCache: decodedCacheRef.current,
        pendingStrokesMap: isOpeningTransitionActive ? undefined : pendingCommittedRef.current,
        skipStrokeId: skipId,
        inProgressPoints:
          activeModeRef.current && isDrawingBrushTool(activeModeRef.current)
            ? activePointsRef.current
            : undefined,
        inProgressColorArgb: selectedColorRef.current,
        inProgressWidthPx: selectedWidthRef.current,
        inProgressTool:
          activeModeRef.current && isDrawingBrushTool(activeModeRef.current)
            ? activeModeRef.current
            : 'PEN',
        zoomScale: safeZoom,
        panXNorm,
        panYNorm,
        eraserCursor: showEraserCircle
          ? {
              xNorm: eraserCursorNormRef.current!.xNorm,
              yNorm: eraserCursorNormRef.current!.yNorm,
              radiusPx: selectedEraserRadiusRef.current,
            }
          : null,
      });
      ctx.restore();
    }
  }, [
    background,
    canvasCssSize.height,
    canvasCssSize.width,
    canvasPanNorm.x,
    canvasPanNorm.y,
    canvasZoomScale,
    isOpeningTransitionActive,
    pageId,
    strokes,
  ]);

  const scheduleDraw = useCallback(() => {
    if (rafDrawRef.current !== null) return;
    rafDrawRef.current = requestAnimationFrame(drawFrame);
  }, [drawFrame]);

  useEffect(() => {
    scheduleDraw();
  }, [scheduleDraw]);

  useEffect(() => {
    if (selectedTool !== 'ERASER' && eraserCursorNormRef.current !== null) {
      eraserCursorNormRef.current = null;
      scheduleDraw();
    } else if (selectedTool === 'ERASER' && eraserCursorNormRef.current !== null) {
      scheduleDraw();
    }
  }, [selectedTool, selectedEraserRadiusPx, scheduleDraw]);

  useEffect(() => {
    return () => {
      if (rafDrawRef.current !== null) {
        cancelAnimationFrame(rafDrawRef.current);
      }
    };
  }, []);

  const resolveEffectivePointerType = (
    e: React.PointerEvent<HTMLCanvasElement>
  ): 'pen' | 'eraser' | 'touch' | 'mouse' => {
    const rawType = (e.pointerType || 'mouse').toLowerCase();
    if (rawType === 'eraser' || (rawType === 'pen' && e.buttons === 32)) {
      return 'eraser';
    }
    if (rawType === 'pen') return 'pen';
    if (rawType === 'touch') return 'touch';
    return 'mouse';
  };

  const applyZoomAndClampPan = useCallback(
    (nextZoomRaw: number, focalScreenPx?: { x: number; y: number }) => {
      const nextZoom = clampCanvasZoom(nextZoomRaw);
      const prevZoom = canvasZoomRef.current;
      const w = Math.max(1, canvasRef.current?.getBoundingClientRect().width || canvasCssSize.width);
      const h = Math.max(1, canvasRef.current?.getBoundingClientRect().height || canvasCssSize.height);
      const aspect = h / w;
      const prevPan = canvasPanRef.current;

      let rawPanX = prevPan.x;
      let rawPanY = prevPan.y;
      if (focalScreenPx) {
        const worldAtFocal = screenPxToWorldNorm({
          screenXPx: focalScreenPx.x,
          screenYPx: focalScreenPx.y,
          viewportWidthPx: w,
          zoomScale: prevZoom,
          panXNorm: prevPan.x,
          panYNorm: prevPan.y,
        });
        rawPanX = worldAtFocal.x - focalScreenPx.x / (w * nextZoom);
        rawPanY = worldAtFocal.y - focalScreenPx.y / (w * nextZoom);
      }
      const clamped = clampCanvasPan({
        panXNorm: rawPanX,
        panYNorm: rawPanY,
        zoomScale: nextZoom,
        viewportAspectHeightOverWidth: aspect,
      });
      canvasZoomRef.current = nextZoom;
      canvasPanRef.current = { x: clamped.panXNorm, y: clamped.panYNorm };
      setCanvasZoomScale(nextZoom);
      setCanvasPanNorm({ x: clamped.panXNorm, y: clamped.panYNorm });
    },
    [canvasCssSize.height, canvasCssSize.width]
  );

  useEffect(() => {
    const canvasEl = canvasRef.current;
    if (!canvasEl) return;
    const handleWheel = (ev: WheelEvent) => {
      if (ev.ctrlKey || ev.metaKey) {
        ev.preventDefault();
        const rect = canvasEl.getBoundingClientRect();
        const deltaSteps = ev.deltaY < 0 ? 1 : -1;
        applyZoomAndClampPan(stepCanvasZoom(canvasZoomRef.current, deltaSteps), {
          x: ev.clientX - rect.left,
          y: ev.clientY - rect.top,
        });
      } else if (isPanModeRef.current || Math.abs(ev.deltaX) > 0 || canvasZoomRef.current !== DEFAULT_CANVAS_ZOOM) {
        ev.preventDefault();
        const w = Math.max(1, canvasEl.getBoundingClientRect().width || canvasCssSize.width);
        const h = Math.max(1, canvasEl.getBoundingClientRect().height || canvasCssSize.height);
        const denom = w * canvasZoomRef.current;
        const clamped = clampCanvasPan({
          panXNorm: canvasPanRef.current.x + ev.deltaX / denom,
          panYNorm: canvasPanRef.current.y + ev.deltaY / denom,
          zoomScale: canvasZoomRef.current,
          viewportAspectHeightOverWidth: h / w,
        });
        canvasPanRef.current = { x: clamped.panXNorm, y: clamped.panYNorm };
        setCanvasPanNorm({ x: clamped.panXNorm, y: clamped.panYNorm });
      }
    };
    canvasEl.addEventListener('wheel', handleWheel, { passive: false });
    return () => canvasEl.removeEventListener('wheel', handleWheel);
  }, [applyZoomAndClampPan, canvasCssSize.height, canvasCssSize.width]);

  const toNormalizedPoint = (
    clientX: number,
    clientY: number,
    pressureVal: number,
    timestampMs: number,
    tiltX?: number,
    tiltY?: number
  ): InkPoint => {
    const canvas = canvasRef.current;
    const rect = canvas?.getBoundingClientRect();
    const w = Math.max(1, rect?.width || canvasCssSize.width);
    const localX = clientX - (rect?.left || 0);
    const localY = clientY - (rect?.top || 0);
    const world = screenPxToWorldNorm({
      screenXPx: localX,
      screenYPx: localY,
      viewportWidthPx: w,
      zoomScale: canvasZoomRef.current,
      panXNorm: canvasPanRef.current.x,
      panYNorm: canvasPanRef.current.y,
    });
    const clampedPressure =
      pressureVal > 0 && Number.isFinite(pressureVal)
        ? Math.max(0.05, Math.min(1, pressureVal))
        : 0.55;

    let tilt: number | undefined;
    let orientation: number | undefined;
    if (typeof tiltX === 'number' && typeof tiltY === 'number' && (tiltX !== 0 || tiltY !== 0)) {
      const txRad = (tiltX * Math.PI) / 180;
      const tyRad = (tiltY * Math.PI) / 180;
      tilt = Math.hypot(txRad, tyRad);
      orientation = Math.atan2(tyRad, txRad);
    }

    return {
      x: world.x,
      y: world.y,
      t: Math.max(0, timestampMs - strokeStartMsRef.current),
      pressure: clampedPressure,
      ...(tilt !== undefined ? { tilt, orientation } : {}),
    };
  };

  const getDecodedEntryForStroke = (stroke: SerializedInkStroke): CachedInkPointsEntry => {
    return getOrDecodeStrokeEntry(stroke, decodedCacheRef.current);
  };

  const applySweptCircleErase = (fromPt: { x: number; y: number }, toPt: { x: number; y: number }) => {
    const pool = workingErasePoolRef.current;
    if (!pool) return;
    const canvasW = Math.max(1, canvasRef.current?.getBoundingClientRect().width || canvasCssSize.width);
    const eraserRadiusNorm = selectedEraserRadiusPx / (canvasW * canvasZoomRef.current);

    const boundsByStrokeId = new Map<string, InkStrokeBounds | null>();
    const pageInputs = pool
      .filter((s) => s.pageId === pageId && !s.isErased)
      .map((s) => {
        const entry = getDecodedEntryForStroke(s);
        boundsByStrokeId.set(s.id, entry.bounds);
        return {
          id: s.id,
          pageId: s.pageId,
          zOrder: s.zOrder,
          tool: s.tool,
          colorArgb: s.colorArgb,
          baseWidthPx: s.baseWidthPx,
          isErased: s.isErased,
          points: entry.points,
        };
      });

    const result = eraseStrokesInCircle({
      strokes: pageInputs,
      fromXNorm: fromPt.x,
      fromYNorm: fromPt.y,
      toXNorm: toPt.x,
      toYNorm: toPt.y,
      eraserRadiusNorm,
      canvasWidthPx: canvasW,
      createStrokeId: () => `stk-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
      boundsLookup: (stroke) => boundsByStrokeId.get(stroke.id),
    });

    if (result.removedIds.length === 0 && result.addedStrokes.length === 0) {
      return;
    }

    const removedSet = new Set(result.removedIds);
    const nextPool: SerializedInkStroke[] = [];
    for (const s of pool) {
      if (removedSet.has(s.id) && !s.isErased) {
        if (eraseCreatedIdsRef.current.has(s.id)) {
          eraseCreatedIdsRef.current.delete(s.id);
          // Discard intermediate fragment completely
          continue;
        } else {
          erasePreExistingRemovedRef.current.add(s.id);
          nextPool.push({ ...s, isErased: true });
        }
      } else {
        nextPool.push(s);
      }
    }

    for (const added of result.addedStrokes) {
      const packed = encodeInkPointsBlob(added.points);
      const serialized: SerializedInkStroke = {
        id: added.id,
        pageId: added.pageId,
        zOrder: added.zOrder,
        tool: added.tool,
        colorArgb: added.colorArgb,
        baseWidthPx: added.baseWidthPx,
        isErased: false,
        pointsBase64: encodeUint8ArrayToBase64(packed),
      };
      decodedCacheRef.current.set(serialized.id, {
        b64: serialized.pointsBase64,
        points: added.points,
        bounds: computeInkPointsBounds(added.points),
      });
      eraseCreatedIdsRef.current.add(serialized.id);
      nextPool.push(serialized);
    }

    workingErasePoolRef.current = nextPool;
  };

  const handlePointerOver = (e: React.PointerEvent<HTMLCanvasElement>) => {
    const ptType = resolveEffectivePointerType(e);
    if (ptType === 'pen' || ptType === 'eraser') {
      isStylusInRangeRef.current = true;
      onStylusDetected?.();
    }
  };

  const handlePointerOut = (e: React.PointerEvent<HTMLCanvasElement>) => {
    const ptType = resolveEffectivePointerType(e);
    if (ptType === 'pen' || ptType === 'eraser') {
      isStylusInRangeRef.current = false;
    }
    if (activePointerIdRef.current === null) {
      eraserCursorNormRef.current = null;
      scheduleDraw();
    }
  };

  const handlePointerDown = (e: React.PointerEvent<HTMLCanvasElement>) => {
    if (isReadOnly) return;

    // In View/Pan mode (or middle-button pan), track all active pointers (hands and/or stylus)
    // so 1-pointer pan and 2-pointer pinch-to-zoom work seamlessly.
    if (isPanModeRef.current || e.button === 1) {
      e.preventDefault();
      e.stopPropagation();
      try {
        e.currentTarget.setPointerCapture(e.pointerId);
      } catch {
        // ignore synthetic pointer capture errors
      }
      const rect = canvasRef.current?.getBoundingClientRect();
      const localPos = {
        x: e.clientX - (rect?.left || 0),
        y: e.clientY - (rect?.top || 0),
      };
      panPointersRef.current.set(e.pointerId, localPos);
      isPanningGestureRef.current = true;

      if (panPointersRef.current.size >= 2) {
        const pts = Array.from(panPointersRef.current.values());
        const p1 = pts[0];
        const p2 = pts[1];
        const distPx = Math.hypot(p2.x - p1.x, p2.y - p1.y);
        lastPinchStateRef.current = {
          distPx,
          midX: (p1.x + p2.x) * 0.5,
          midY: (p1.y + p2.y) * 0.5,
        };
        lastPanClientRef.current = null;
      } else {
        activePointerIdRef.current = e.pointerId;
        lastPanClientRef.current = { x: e.clientX, y: e.clientY };
        lastPinchStateRef.current = null;
      }
      return;
    }

    // Ignore secondary pointer while primary finger/pen is drawing
    if (activePointerIdRef.current !== null && activePointerIdRef.current !== e.pointerId) {
      return;
    }

    const ptType = resolveEffectivePointerType(e);
    if (ptType === 'pen' || ptType === 'eraser') {
      isStylusInRangeRef.current = true;
      onStylusDetected?.();
    }

    const action = resolveCanvasPointerAction({
      pointerType: ptType,
      isStylusInRange: isStylusInRangeRef.current,
      selectedTool,
    });

    if (!action.accepted || !action.effectiveTool) {
      if (action.palmRejected) {
        setPalmRejectedCount((c) => c + 1);
      }
      return;
    }

    e.preventDefault();
    e.stopPropagation();

    try {
      e.currentTarget.setPointerCapture(e.pointerId);
    } catch {
      // ignore synthetic pointer capture errors
    }

    const nowTs = e.timeStamp || performance.now();
    activePointerIdRef.current = e.pointerId;
    activeModeRef.current = action.effectiveTool;
    strokeStartMsRef.current = nowTs;
    lastLiveSyncMsRef.current = nowTs;
    activePointsRef.current = [];

    const firstPt = toNormalizedPoint(
      e.clientX,
      e.clientY,
      e.pressure,
      nowTs,
      e.tiltX,
      e.tiltY
    );

    if (action.effectiveTool === 'ERASER') {
      activeStrokeIdRef.current = null;
      workingErasePoolRef.current = [...strokes];
      erasePreExistingRemovedRef.current.clear();
      eraseCreatedIdsRef.current.clear();
      lastEraserNormRef.current = { x: firstPt.x, y: firstPt.y };
      eraserCursorNormRef.current = { xNorm: firstPt.x, yNorm: firstPt.y };
      applySweptCircleErase(firstPt, firstPt);
      drawFrame();
    } else {
      eraserCursorNormRef.current = null;
      const strokeId = `stk-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`;
      const maxZ = strokes.reduce((acc, s) => Math.max(acc, s.zOrder), 0) + 1;
      activeStrokeIdRef.current = strokeId;
      activeStrokeZOrderRef.current = maxZ;
      activePointsRef.current.push(firstPt);

      const packed = encodeInkPointsBlob([firstPt]);
      const initialStroke: SerializedInkStroke = {
        id: strokeId,
        pageId,
        zOrder: maxZ,
        tool: action.effectiveTool,
        colorArgb: selectedColorArgb,
        baseWidthPx: selectedWidthPx,
        isErased: false,
        pointsBase64: encodeUint8ArrayToBase64(packed),
      };
      decodedCacheRef.current.set(strokeId, {
        b64: initialStroke.pointsBase64,
        points: [firstPt],
        bounds: computeInkPointsBounds([firstPt]),
      });
      pendingCommittedRef.current.set(strokeId, {
        stroke: initialStroke,
        points: [firstPt],
      });

      // Instant render + instant save on pointer down
      drawFrame();
      onStrokeStarted?.(initialStroke);
    }
  };

  const handlePointerMove = (e: React.PointerEvent<HTMLCanvasElement>) => {
    if (isReadOnly) return;

    if (isPanningGestureRef.current && panPointersRef.current.has(e.pointerId)) {
      e.preventDefault();
      e.stopPropagation();
      const rect = canvasRef.current?.getBoundingClientRect();
      const w = Math.max(1, rect?.width || canvasCssSize.width);
      const h = Math.max(1, rect?.height || canvasCssSize.height);
      const localPos = {
        x: e.clientX - (rect?.left || 0),
        y: e.clientY - (rect?.top || 0),
      };
      panPointersRef.current.set(e.pointerId, localPos);

      if (panPointersRef.current.size >= 2) {
        const pts = Array.from(panPointersRef.current.values());
        const p1 = pts[0];
        const p2 = pts[1];
        const currDist = Math.hypot(p2.x - p1.x, p2.y - p1.y);
        const currMid = { x: (p1.x + p2.x) * 0.5, y: (p1.y + p2.y) * 0.5 };
        const prev = lastPinchStateRef.current;
        if (prev && prev.distPx >= 4 && currDist >= 4) {
          const res = computePinchZoomAndPan({
            prevDistPx: prev.distPx,
            currDistPx: currDist,
            prevMidScreenPx: { x: prev.midX, y: prev.midY },
            currMidScreenPx: currMid,
            currentZoom: canvasZoomRef.current,
            currentPanXNorm: canvasPanRef.current.x,
            currentPanYNorm: canvasPanRef.current.y,
            viewportWidthPx: w,
            viewportHeightPx: h,
          });
          canvasZoomRef.current = res.zoomScale;
          canvasPanRef.current = { x: res.panXNorm, y: res.panYNorm };
          setCanvasZoomScale(res.zoomScale);
          setCanvasPanNorm({ x: res.panXNorm, y: res.panYNorm });
          scheduleDraw();
        }
        lastPinchStateRef.current = { distPx: currDist, midX: currMid.x, midY: currMid.y };
        return;
      }

      if (activePointerIdRef.current === e.pointerId) {
        const prev = lastPanClientRef.current ?? { x: e.clientX, y: e.clientY };
        const dxPx = e.clientX - prev.x;
        const dyPx = e.clientY - prev.y;
        lastPanClientRef.current = { x: e.clientX, y: e.clientY };
        const denom = w * canvasZoomRef.current;
        const clamped = clampCanvasPan({
          panXNorm: canvasPanRef.current.x - dxPx / denom,
          panYNorm: canvasPanRef.current.y - dyPx / denom,
          zoomScale: canvasZoomRef.current,
          viewportAspectHeightOverWidth: h / w,
        });
        canvasPanRef.current = { x: clamped.panXNorm, y: clamped.panYNorm };
        setCanvasPanNorm({ x: clamped.panXNorm, y: clamped.panYNorm });
        scheduleDraw();
      }
      return;
    }

    const ptType = resolveEffectivePointerType(e);
    if (ptType === 'pen' || ptType === 'eraser') {
      isStylusInRangeRef.current = true;
    }

    if (activePointerIdRef.current !== e.pointerId || !activeModeRef.current) {
      // Hover preview circle for mouse/pen when ERASER tool is selected
      if (!isPanModeRef.current && selectedTool === 'ERASER' && activePointerIdRef.current === null) {
        const hoverPt = toNormalizedPoint(
          e.clientX,
          e.clientY,
          e.pressure,
          e.timeStamp || performance.now()
        );
        eraserCursorNormRef.current = { xNorm: hoverPt.x, yNorm: hoverPt.y };
        scheduleDraw();
      }
      return;
    }

    const action = resolveCanvasPointerAction({
      pointerType: ptType,
      isStylusInRange: isStylusInRangeRef.current,
      selectedTool,
    });

    if (!action.accepted) {
      return;
    }

    e.preventDefault();
    e.stopPropagation();

    const nativeEvt = e.nativeEvent as PointerEvent;
    const coalesced =
      typeof nativeEvt.getCoalescedEvents === 'function'
        ? nativeEvt.getCoalescedEvents()
        : [];
    const eventsToProcess: Array<{
      clientX: number;
      clientY: number;
      pressure: number;
      timeStamp: number;
      tiltX?: number;
      tiltY?: number;
    }> = coalesced && coalesced.length > 0 ? coalesced : [e];

    for (const ev of eventsToProcess) {
      const pt = toNormalizedPoint(
        ev.clientX,
        ev.clientY,
        ev.pressure,
        ev.timeStamp || performance.now(),
        ev.tiltX,
        ev.tiltY
      );
      if (activeModeRef.current === 'ERASER') {
        const prev = lastEraserNormRef.current ?? { x: pt.x, y: pt.y };
        lastEraserNormRef.current = { x: pt.x, y: pt.y };
        eraserCursorNormRef.current = { xNorm: pt.x, yNorm: pt.y };
        applySweptCircleErase(prev, pt);
      } else {
        activePointsRef.current.push(pt);
      }
    }

    if (
      activeModeRef.current &&
      isDrawingBrushTool(activeModeRef.current) &&
      activeStrokeIdRef.current &&
      activePointsRef.current.length > 0
    ) {
      const nowTs = e.timeStamp || performance.now();
      if (onStrokeUpdated && nowTs - lastLiveSyncMsRef.current >= 160) {
        lastLiveSyncMsRef.current = nowTs;
        const ptsSnapshot = [...activePointsRef.current];
        const packed = encodeInkPointsBlob(ptsSnapshot);
        const liveStroke: SerializedInkStroke = {
          id: activeStrokeIdRef.current,
          pageId,
          zOrder: activeStrokeZOrderRef.current,
          tool: activeModeRef.current,
          colorArgb: selectedColorArgb,
          baseWidthPx: selectedWidthPx,
          isErased: false,
          pointsBase64: encodeUint8ArrayToBase64(packed),
        };
        pendingCommittedRef.current.set(liveStroke.id, {
          stroke: liveStroke,
          points: ptsSnapshot,
        });
        onStrokeUpdated(liveStroke);
      }
    }

    scheduleDraw();
  };

  const finishPointerInteraction = (e: React.PointerEvent<HTMLCanvasElement>) => {
    if (panPointersRef.current.has(e.pointerId)) {
      panPointersRef.current.delete(e.pointerId);
      lastPinchStateRef.current = null;
      if (panPointersRef.current.size === 1) {
        const remaining = Array.from(panPointersRef.current.entries())[0];
        const rect = canvasRef.current?.getBoundingClientRect();
        activePointerIdRef.current = remaining[0];
        isPanningGestureRef.current = true;
        lastPanClientRef.current = {
          x: (rect?.left || 0) + remaining[1].x,
          y: (rect?.top || 0) + remaining[1].y,
        };
      } else if (panPointersRef.current.size >= 2) {
        const pts = Array.from(panPointersRef.current.values());
        lastPinchStateRef.current = {
          distPx: Math.hypot(pts[1].x - pts[0].x, pts[1].y - pts[0].y),
          midX: (pts[0].x + pts[1].x) * 0.5,
          midY: (pts[0].y + pts[1].y) * 0.5,
        };
      } else {
        isPanningGestureRef.current = false;
        lastPanClientRef.current = null;
        activePointerIdRef.current = null;
      }
      return;
    }
    if (isPanningGestureRef.current && activePointerIdRef.current === e.pointerId) {
      isPanningGestureRef.current = false;
      lastPanClientRef.current = null;
      activePointerIdRef.current = null;
      return;
    }
    if (activePointerIdRef.current !== e.pointerId || !activeModeRef.current) return;
    const mode = activeModeRef.current;
    const finalizedId = activeStrokeIdRef.current;
    const finalizedZ = activeStrokeZOrderRef.current;

    activePointerIdRef.current = null;
    activeModeRef.current = null;
    activeStrokeIdRef.current = null;

    if (mode === 'ERASER') {
      const pool = workingErasePoolRef.current || strokes;
      const removedIds = Array.from(erasePreExistingRemovedRef.current);
      const addedStrokes = pool.filter(
        (s) => eraseCreatedIdsRef.current.has(s.id) && !s.isErased
      );
      workingErasePoolRef.current = null;
      lastEraserNormRef.current = null;
      eraserCursorNormRef.current = null;
      erasePreExistingRemovedRef.current.clear();
      eraseCreatedIdsRef.current.clear();

      if (removedIds.length > 0 || addedStrokes.length > 0) {
        for (const added of addedStrokes) {
          const pts = getDecodedEntryForStroke(added).points;
          pendingCommittedRef.current.set(added.id, { stroke: added, points: pts });
        }
        onEraseSplitCommitted(removedIds, addedStrokes);
      }
      drawFrame();
      return;
    }

    const rawPoints = activePointsRef.current;
    activePointsRef.current = [];
    if (rawPoints.length > 0) {
      const strokeId =
        finalizedId || `stk-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`;
      const packed = encodeInkPointsBlob(rawPoints);
      const stroke: SerializedInkStroke = {
        id: strokeId,
        pageId,
        zOrder: finalizedZ,
        tool: mode,
        colorArgb: selectedColorArgb,
        baseWidthPx: selectedWidthPx,
        isErased: false,
        pointsBase64: encodeUint8ArrayToBase64(packed),
      };
      const ptsCopy = [...rawPoints];
      decodedCacheRef.current.set(stroke.id, {
        b64: stroke.pointsBase64,
        points: ptsCopy,
        bounds: computeInkPointsBounds(ptsCopy),
      });
      pendingCommittedRef.current.set(stroke.id, {
        stroke,
        points: ptsCopy,
      });
      drawFrame();
      onCommitStroke(stroke);
    } else {
      drawFrame();
    }
  };

  const isWideHeader = !isMaximizedEdgeToEdge || canvasCssSize.width >= 560;
  const activeEraserPreset =
    HANDWRITING_ERASER_PRESETS.find((p) => Math.abs(selectedEraserRadiusPx - p.radiusPx) < 1) ||
    HANDWRITING_ERASER_PRESETS[1];
  const activeBrushTool: DrawingBrushTool = isDrawingBrushTool(selectedTool)
    ? selectedTool
    : lastBrushToolRef.current;
  const activeBrushPreset = getBrushPreset(activeBrushTool);
  const activeColorCssHex = argbToCssHex(selectedColorArgb);
  const activeColorPreset = HANDWRITING_INK_PALETTE.find((s) => s.argb === selectedColorArgb) || {
    label: activeColorCssHex.toUpperCase(),
    hex: activeColorCssHex,
    argb: selectedColorArgb,
  };
  const activeWidthPreset =
    HANDWRITING_WIDTH_PRESETS.find((p) => Math.abs(selectedWidthPx - p.widthPx) < 0.2) ||
    HANDWRITING_WIDTH_PRESETS[1];
  const activePaperLabel =
    background === 'BLANK' ? 'Blank' : background === 'RULED' ? 'Ruled' : 'Grid';

  const renderBrushIcon = (tool: DrawingBrushTool, className = 'w-3.5 h-3.5') => {
    switch (tool) {
      case 'MARKER':
        return <Brush className={className} />;
      case 'HIGHLIGHTER':
        return <Highlighter className={className} />;
      case 'PENCIL':
        return <Pencil className={className} />;
      case 'CALLIGRAPHY':
        return <Feather className={className} />;
      case 'PEN':
      default:
        return <PenTool className={className} />;
    }
  };

  const renderBrushStrokePreview = (tool: DrawingBrushTool, strokeBasePx = 4.2) => {
    const preset = getBrushPreset(tool);
    const useAdaptiveNeutral = isLightHexColor(activeColorCssHex) || isDarkHexColor(activeColorCssHex);
    const strokePaint = useAdaptiveNeutral ? 'currentColor' : activeColorCssHex;
    const widthPx = Math.min(11.5, Math.max(1.8, strokeBasePx * 0.62 * preset.widthMultiplier));
    const svgColorClass = useAdaptiveNeutral ? 'text-[#1E1A24] dark:text-[#F5F2F8]' : '';
    if (preset.isCalligraphy) {
      // Filled variable-width ribbon mimicking thick downstrokes and thin diagonal upstrokes
      return (
        <svg
          width="52"
          height="18"
          viewBox="0 0 54 18"
          fill="none"
          aria-hidden="true"
          className={`shrink-0 overflow-visible ${svgColorClass}`}
        >
          <path
            d="M 4 13 C 12 4, 19 3, 25 8 C 30 12.5, 39 14.5, 50 5.5 L 48.5 4.2 C 39 11.2, 31 9, 26.8 5.2 C 20 0.2, 11 2.2, 3.2 12 Z"
            fill={strokePaint}
            fillOpacity={preset.opacity}
          />
        </svg>
      );
    }
    if (preset.isPencil) {
      return (
        <svg
          width="52"
          height="18"
          viewBox="0 0 54 18"
          fill="none"
          aria-hidden="true"
          className={`shrink-0 overflow-visible ${svgColorClass}`}
        >
          <path
            d="M 4 11.5 C 16 4, 34 15, 50 7"
            stroke={strokePaint}
            strokeWidth={Math.max(1.5, widthPx * 0.9)}
            strokeOpacity={preset.opacity * 0.58}
            strokeLinecap="round"
            strokeDasharray="2.3 1.15 0.9 1.35"
          />
          <path
            d="M 3.2 12.3 C 15.2 4.8, 33.2 15.8, 49.2 7.8"
            stroke={strokePaint}
            strokeWidth={Math.max(1.0, widthPx * 0.65)}
            strokeOpacity={preset.opacity * 0.44}
            strokeLinecap="round"
            strokeDasharray="1.4 2.0"
          />
          <path
            d="M 4.8 10.7 C 16.8 3.2, 34.8 14.2, 50.8 6.2"
            stroke={strokePaint}
            strokeWidth={Math.max(0.9, widthPx * 0.58)}
            strokeOpacity={preset.opacity * 0.36}
            strokeLinecap="round"
            strokeDasharray="1.1 2.3"
          />
        </svg>
      );
    }
    return (
      <svg
        width="52"
        height="18"
        viewBox="0 0 54 18"
        fill="none"
        aria-hidden="true"
        className={`shrink-0 overflow-visible ${svgColorClass}`}
      >
        <path
          d="M 4 11.5 C 16 4, 34 15, 50 7"
          stroke={strokePaint}
          strokeWidth={widthPx}
          strokeOpacity={preset.opacity}
          strokeLinecap={preset.lineCap}
          strokeLinejoin="round"
        />
      </svg>
    );
  };

  const renderPaperSwatch = (bg: PageBackground, mini = false) => {
    const lineColor = '#D7D3EC';
    const marginColor = '#E7B8C8';
    const gridColor = '#DFDCF0';
    if (mini) {
      return (
        <span
          aria-hidden="true"
          className="relative w-3.5 h-4 rounded-[3px] shrink-0 overflow-hidden bg-[#FCFBF8] border border-[#1E1A24]/18 dark:border-white/25 shadow-[inset_0_1px_1px_rgba(255,255,255,0.8)]"
        >
          {bg === 'RULED' && (
            <>
              <span
                className="absolute inset-y-0 left-[3.5px] w-px"
                style={{ backgroundColor: marginColor }}
              />
              {[4, 8, 12].map((top) => (
                <span
                  key={top}
                  className="absolute inset-x-0 h-px"
                  style={{ top, backgroundColor: lineColor }}
                />
              ))}
            </>
          )}
          {bg === 'GRID' && (
            <>
              {[4, 8, 12].map((pos) => (
                <React.Fragment key={pos}>
                  <span
                    className="absolute inset-x-0 h-px"
                    style={{ top: pos, backgroundColor: gridColor }}
                  />
                  <span
                    className="absolute inset-y-0 w-px"
                    style={{ left: pos - 1, backgroundColor: gridColor }}
                  />
                </React.Fragment>
              ))}
            </>
          )}
        </span>
      );
    }

    return (
      <div className="relative w-full h-14 rounded-[10px] overflow-hidden bg-[#FCFBF8] border border-[#1E1A24]/[0.10] shadow-[inset_0_1px_2px_rgba(255,255,255,0.85),0_1px_2px_rgba(30,26,36,0.05)]">
        {bg === 'BLANK' && (
          <div className="absolute inset-0 bg-[linear-gradient(160deg,rgba(255,255,255,0.75)_0%,rgba(248,244,236,0.25)_100%)]" />
        )}
        {bg === 'RULED' && (
          <>
            <span
              className="absolute inset-y-0 left-[12px] w-[1px]"
              style={{ backgroundColor: marginColor }}
            />
            {[11, 21, 31, 41, 51].map((top) => (
              <span
                key={top}
                className="absolute inset-x-0 h-[1px]"
                style={{ top, backgroundColor: lineColor }}
              />
            ))}
          </>
        )}
        {bg === 'GRID' && (
          <>
            {[11, 22, 33, 44].map((top) => (
              <span
                key={`h-${top}`}
                className="absolute inset-x-0 h-[1px]"
                style={{ top, backgroundColor: gridColor }}
              />
            ))}
            {[12, 24, 36, 48].map((left) => (
              <span
                key={`v-${left}`}
                className="absolute inset-y-0 w-[1px]"
                style={{ left, backgroundColor: gridColor }}
              />
            ))}
          </>
        )}
        {/* Subtle bottom-corner fold hint */}
        <span className="absolute right-0 bottom-0 w-3 h-3 bg-[linear-gradient(135deg,transparent_50%,rgba(30,26,36,0.06)_50%)]" />
      </div>
    );
  };

  const renderPaperSelector = (alignClass = 'right-0') => (
    <div ref={paperDropdownRef} className="pointer-events-auto relative shrink-0">
      <button
        type="button"
        data-testid="handwriting-paper-dropdown-btn"
        aria-label="Choose paper style"
        aria-haspopup="menu"
        aria-expanded={showPaperMenu}
        title="Paper Style"
        onClick={() => {
          setShowBrushMenu(false);
          setShowEraserMenu(false);
          setShowColorMenu(false);
          setShowWidthMenu(false);
          setShowPaperMenu((prev) => !prev);
        }}
        className={`h-7.5 sm:h-8 px-2.5 rounded-[10px] text-[11px] font-semibold flex items-center gap-1.5 bg-white dark:bg-[#1C1921] border shadow-[0_2px_10px_rgba(30,26,36,0.07)] dark:shadow-[0_2px_12px_rgba(0,0,0,0.34)] transition-[background-color,border-color,color,box-shadow,transform] duration-150 cursor-pointer active:scale-95 ${
          showPaperMenu
            ? 'border-[var(--primary-purple)]/75 ring-2 ring-[var(--primary-purple)]/18 text-[var(--accent-text)]'
            : 'border-[#1E1A24]/[0.10] dark:border-white/[0.12] text-[#1E1A24]/88 dark:text-[#F5F2F8]/88 hover:bg-[#FAF9FC] dark:hover:bg-[#25212C]'
        }`}
      >
        {renderPaperSwatch(background, true)}
        <span>{activePaperLabel}</span>
        <ChevronDown
          className={`w-3.5 h-3.5 shrink-0 opacity-65 transition-transform duration-150 ${
            showPaperMenu ? 'rotate-180 opacity-90 text-[var(--accent-text)]' : ''
          }`}
        />
      </button>

      <AnimatePresence>
        {showPaperMenu && (
          <motion.div
            key="paper-rollable-card"
            role="menu"
            data-testid="handwriting-paper-menu"
            initial={{ opacity: 0, scaleX: 0.96, scaleY: 0.88, y: -6 }}
            animate={{ opacity: 1, scaleX: 1, scaleY: 1, y: 0 }}
            exit={{ opacity: 0, scaleX: 0.96, scaleY: 0.88, y: -6 }}
            transition={{ duration: 0.2, ease: [0.22, 0.86, 0.3, 1] }}
            style={{ transformOrigin: 'top right' }}
            className={`absolute ${alignClass} top-10 z-50 w-[238px] max-h-[calc(100vh-64px)] overflow-y-auto no-scrollbar rounded-[18px] bg-white dark:bg-[#1C1921] border border-[#1E1A24]/[0.10] dark:border-white/[0.12] shadow-[0_14px_34px_-8px_rgba(30,26,36,0.22)] dark:shadow-[0_16px_38px_-8px_rgba(0,0,0,0.62)] p-2.5 will-change-transform`}
          >
            <button
              type="button"
              onClick={() => setShowPaperMenu(false)}
              className="w-full px-1 pb-2 flex items-center gap-2 text-left cursor-pointer group"
            >
              <div className="flex-1 min-w-0">
                <div className="text-[13px] font-semibold leading-tight text-[#1E1A24] dark:text-[#F5F2F8]">
                  Paper Style
                </div>
                <div className="text-[10.5px] font-medium text-[#6B6575] dark:text-[#9E97A8]">
                  {activePaperLabel} sheet selected
                </div>
              </div>
              <ChevronUp className="w-4 h-4 text-[#6B6575] dark:text-[#9E97A8] group-hover:text-[#1E1A24] dark:group-hover:text-white shrink-0 transition-colors" />
            </button>

            <div className="mb-2.5 h-px bg-[#1E1A24]/[0.07] dark:bg-white/[0.08]" />

            <div className="grid grid-cols-3 gap-2">
              {(['BLANK', 'RULED', 'GRID'] as PageBackground[]).map((bg) => {
                const isSelected = background === bg;
                const label = bg === 'BLANK' ? 'Blank' : bg === 'RULED' ? 'Ruled' : 'Grid';
                return (
                  <button
                    key={bg}
                    type="button"
                    role="menuitem"
                    data-testid={`handwriting-bg-${bg}`}
                    onClick={() => {
                      onChangeBackground(bg);
                      setShowPaperMenu(false);
                    }}
                    className={`relative p-1.5 rounded-[12px] flex flex-col items-center gap-1.5 border transition-[background-color,border-color,box-shadow,transform] duration-150 cursor-pointer active:scale-95 ${
                      isSelected
                        ? 'bg-[#F4EBFF] dark:bg-[#2B1E3E] border-[var(--primary-purple)]/75 ring-2 ring-[var(--primary-purple)]/18'
                        : 'bg-[#F8F7FA] dark:bg-[#24202B] border-[#1E1A24]/[0.06] dark:border-white/[0.07] hover:bg-[#F2EFF6] dark:hover:bg-[#2C2735]'
                    }`}
                  >
                    <div className="relative w-full">
                      {renderPaperSwatch(bg, false)}
                      {isSelected && (
                        <span className="absolute top-1 right-1 w-4 h-4 rounded-full bg-[var(--primary-purple)] text-white flex items-center justify-center shadow-xs">
                          <Check className="w-2.5 h-2.5 stroke-[3]" />
                        </span>
                      )}
                    </div>
                    <span
                      className={`text-[11px] leading-none pb-0.5 ${
                        isSelected
                          ? 'font-semibold text-[var(--accent-text)]'
                          : 'font-medium text-[#1E1A24]/82 dark:text-[#F5F2F8]/82'
                      }`}
                    >
                      {label}
                    </span>
                  </button>
                );
              })}
            </div>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );

  const renderDrawingTools = () => (
    <div className="pointer-events-auto flex items-center gap-1 sm:gap-1.5 shrink-0">
      {/* Brush Type Rollable Window Trigger */}
      <div ref={brushDropdownRef} className="relative shrink-0">
        <button
          type="button"
          data-testid="handwriting-tool-pen"
          aria-label={`Brush type: ${activeBrushPreset.label}`}
          aria-haspopup="menu"
          aria-expanded={showBrushMenu}
          aria-pressed={!isPanMode && isDrawingBrushTool(selectedTool)}
          title={`Brush: ${activeBrushPreset.label}`}
          onClick={() => {
            setIsPanMode(false);
            setShowEraserMenu(false);
            setShowColorMenu(false);
            setShowWidthMenu(false);
            setShowPaperMenu(false);
            if (!isDrawingBrushTool(selectedTool)) {
              onSelectTool(activeBrushTool);
              setShowBrushMenu(true);
            } else {
              setShowBrushMenu((prev) => !prev);
            }
          }}
          className={`h-7.5 sm:h-8 px-2 sm:px-2.5 rounded-[10px] text-[11px] font-semibold flex items-center gap-1 border backdrop-blur-md shadow-[0_2px_10px_rgba(30,26,36,0.06)] dark:shadow-[0_2px_12px_rgba(0,0,0,0.3)] transition-[background-color,border-color,color,transform] duration-150 cursor-pointer active:scale-95 shrink-0 ${
            !isPanMode && isDrawingBrushTool(selectedTool)
              ? 'bg-[var(--primary-purple)] border-[var(--primary-purple)] text-white'
              : showBrushMenu
                ? 'bg-[var(--badge-bg)] border-[var(--primary-purple)]/55 text-[var(--accent-text)]'
                : 'bg-white/95 dark:bg-[#1C1921]/95 border-[#1E1A24]/[0.09] dark:border-white/[0.10] text-[#1E1A24]/80 dark:text-[#F5F2F8]/80 hover:bg-[#FAF9FC] dark:hover:bg-[#25212C]'
          }`}
        >
          {renderBrushIcon(activeBrushTool, 'w-3.5 h-3.5 shrink-0')}
          <span className="hidden min-[420px]:inline">{activeBrushPreset.label}</span>
          <ChevronDown
            className={`w-3 h-3 shrink-0 opacity-75 transition-transform duration-150 ${
              showBrushMenu ? 'rotate-180' : ''
            }`}
          />
        </button>

        <AnimatePresence>
          {showBrushMenu && (
            <motion.div
              key="brush-rollable-card"
              role="menu"
              data-testid="handwriting-brush-menu"
              initial={{ opacity: 0, scaleX: 0.96, scaleY: 0.88, y: -6 }}
              animate={{ opacity: 1, scaleX: 1, scaleY: 1, y: 0 }}
              exit={{ opacity: 0, scaleX: 0.96, scaleY: 0.88, y: -6 }}
              transition={{ duration: 0.2, ease: [0.22, 0.86, 0.3, 1] }}
              style={{ transformOrigin: 'top left' }}
              className="absolute left-0 top-10 z-50 w-[248px] max-h-[calc(100vh-64px)] overflow-y-auto no-scrollbar rounded-[18px] bg-white/98 dark:bg-[#1C1921]/98 backdrop-blur-md border border-[#1E1A24]/[0.09] dark:border-white/[0.10] shadow-[0_12px_32px_-8px_rgba(30,26,36,0.18)] dark:shadow-[0_14px_36px_-8px_rgba(0,0,0,0.58)] py-1.5 will-change-transform"
            >
              <button
                type="button"
                onClick={() => setShowBrushMenu(false)}
                className="w-full px-3.5 py-2 flex items-center gap-2.5 text-left hover:bg-[#1E1A24]/[0.04] dark:hover:bg-white/[0.05] transition-colors cursor-pointer"
              >
                {renderBrushIcon(activeBrushTool, 'w-4 h-4 text-[#1E1A24] dark:text-[#F5F2F8] opacity-80 shrink-0')}
                <div className="flex-1 min-w-0">
                  <div className="text-[13px] font-semibold leading-tight text-[#1E1A24] dark:text-[#F5F2F8]">
                    Brush Type
                  </div>
                  <div className="text-[10.5px] font-medium text-[#6B6575] dark:text-[#9E97A8]">
                    {activeBrushPreset.label}
                  </div>
                </div>
                <ChevronUp className="w-4 h-4 text-[#6B6575] dark:text-[#9E97A8] shrink-0" />
              </button>

              <div className="mx-3 my-1 h-px bg-[#1E1A24]/[0.07] dark:bg-white/[0.08]" />

              {HANDWRITING_BRUSH_PRESETS.map((preset) => {
                const isSelected = activeBrushTool === preset.tool && selectedTool !== 'ERASER';
                return (
                  <button
                    key={preset.tool}
                    type="button"
                    role="menuitem"
                    data-testid={`handwriting-brush-${preset.tool}`}
                    onClick={() => {
                      lastBrushToolRef.current = preset.tool;
                      setIsPanMode(false);
                      onSelectTool(preset.tool);
                      setShowBrushMenu(false);
                    }}
                    className={`w-full px-3.5 py-2 text-left flex items-center justify-between gap-2 transition-colors cursor-pointer ${
                      isSelected
                        ? 'bg-[var(--badge-bg)]/65 text-[var(--accent-text)]'
                        : 'text-[#1E1A24] dark:text-[#F5F2F8] hover:bg-[#1E1A24]/[0.04] dark:hover:bg-white/[0.05]'
                    }`}
                  >
                    <span className="flex items-center gap-2.5 min-w-0">
                      <span className="w-5 flex items-center justify-center shrink-0 opacity-85">
                        {renderBrushIcon(preset.tool, 'w-3.5 h-3.5')}
                      </span>
                      <span className="min-w-0">
                        <span className={`block text-[12.5px] leading-tight ${isSelected ? 'font-semibold' : 'font-medium'}`}>
                          {preset.label}
                        </span>
                        <span className="block text-[10px] leading-tight text-[#6B6575] dark:text-[#9E97A8] truncate">
                          {preset.description}
                        </span>
                      </span>
                    </span>
                    <span className="flex items-center gap-1.5 shrink-0">
                      {renderBrushStrokePreview(preset.tool, 4.4)}
                      {isSelected && (
                        <Check className="w-3.5 h-3.5 shrink-0 stroke-[2.5]" />
                      )}
                    </span>
                  </button>
                );
              })}
            </motion.div>
          )}
        </AnimatePresence>
      </div>

      {/* Eraser Rollable Window Trigger */}
      <div ref={eraserDropdownRef} className="relative shrink-0">
        <button
          type="button"
          data-testid="handwriting-tool-eraser"
          aria-label="Eraser and eraser sizes"
          aria-haspopup="menu"
          aria-expanded={showEraserMenu}
          aria-pressed={!isPanMode && selectedTool === 'ERASER'}
          title="Eraser"
          onClick={() => {
            setIsPanMode(false);
            onSelectTool('ERASER');
            setShowBrushMenu(false);
            setShowColorMenu(false);
            setShowWidthMenu(false);
            setShowPaperMenu(false);
            setShowEraserMenu((prev) => !prev);
          }}
          className={`w-7.5 h-7.5 sm:w-8 sm:h-8 rounded-full flex items-center justify-center border backdrop-blur-md shadow-[0_2px_10px_rgba(30,26,36,0.06)] dark:shadow-[0_2px_12px_rgba(0,0,0,0.3)] transition-[background-color,border-color,color,transform] duration-150 cursor-pointer active:scale-95 ${
            !isPanMode && selectedTool === 'ERASER'
              ? 'bg-[var(--primary-purple)] border-[var(--primary-purple)] text-white'
              : showEraserMenu
                ? 'bg-[var(--badge-bg)] border-[var(--primary-purple)]/55 text-[var(--accent-text)]'
                : 'bg-white/95 dark:bg-[#1C1921]/95 border-[#1E1A24]/[0.09] dark:border-white/[0.10] text-[#1E1A24]/80 dark:text-[#F5F2F8]/80 hover:bg-[#FAF9FC] dark:hover:bg-[#25212C]'
          }`}
        >
          <Eraser className="w-3.5 h-3.5" />
        </button>

        <AnimatePresence>
          {showEraserMenu && (
            <motion.div
              key="eraser-rollable-card"
              role="menu"
              data-testid="handwriting-eraser-menu"
              initial={{ opacity: 0, scaleX: 0.96, scaleY: 0.88, y: -6 }}
              animate={{ opacity: 1, scaleX: 1, scaleY: 1, y: 0 }}
              exit={{ opacity: 0, scaleX: 0.96, scaleY: 0.88, y: -6 }}
              transition={{ duration: 0.2, ease: [0.22, 0.86, 0.3, 1] }}
              style={{ transformOrigin: 'top center' }}
              className="absolute left-1/2 -translate-x-1/2 sm:left-0 sm:translate-x-0 top-10 z-50 w-44 max-h-[calc(100vh-64px)] overflow-y-auto no-scrollbar rounded-[18px] bg-white/98 dark:bg-[#1C1921]/98 backdrop-blur-md border border-[#1E1A24]/[0.09] dark:border-white/[0.10] shadow-[0_12px_32px_-8px_rgba(30,26,36,0.18)] dark:shadow-[0_14px_36px_-8px_rgba(0,0,0,0.58)] py-1.5 will-change-transform"
            >
              <button
                type="button"
                onClick={() => setShowEraserMenu(false)}
                className="w-full px-3.5 py-2 flex items-center gap-2.5 text-left hover:bg-[#1E1A24]/[0.04] dark:hover:bg-white/[0.05] transition-colors cursor-pointer"
              >
                <Eraser className="w-4 h-4 text-[#1E1A24] dark:text-[#F5F2F8] opacity-80 shrink-0" />
                <div className="flex-1 min-w-0">
                  <div className="text-[13px] font-semibold leading-tight text-[#1E1A24] dark:text-[#F5F2F8]">
                    Eraser Size
                  </div>
                  <div className="text-[10.5px] font-medium text-[#6B6575] dark:text-[#9E97A8]">
                    {activeEraserPreset.label}
                  </div>
                </div>
                <ChevronUp className="w-4 h-4 text-[#6B6575] dark:text-[#9E97A8] shrink-0" />
              </button>

              <div className="mx-3 my-1 h-px bg-[#1E1A24]/[0.07] dark:bg-white/[0.08]" />

              {HANDWRITING_ERASER_PRESETS.map((preset, idx) => {
                const isSizeSelected = Math.abs(selectedEraserRadiusPx - preset.radiusPx) < 1;
                const dotSize = idx === 0 ? 8 : idx === 1 ? 13 : 18;
                return (
                  <button
                    key={preset.label}
                    type="button"
                    role="menuitem"
                    data-testid={`handwriting-eraser-size-${preset.label}`}
                    onClick={() => {
                      setIsPanMode(false);
                      onSelectEraserRadius(preset.radiusPx);
                      onSelectTool('ERASER');
                      setShowEraserMenu(false);
                    }}
                    className={`w-full px-3.5 py-2 text-left text-[13px] flex items-center justify-between gap-2.5 transition-colors cursor-pointer ${
                      isSizeSelected
                        ? 'bg-[var(--badge-bg)]/65 font-semibold text-[var(--accent-text)]'
                        : 'font-medium text-[#1E1A24] dark:text-[#F5F2F8] hover:bg-[#1E1A24]/[0.04] dark:hover:bg-white/[0.05]'
                    }`}
                  >
                    <span className="flex items-center gap-2.5">
                      <span className="w-5 flex items-center justify-center shrink-0">
                        <span
                          className="rounded-full border-[1.6px] border-current block"
                          style={{
                            width: `${dotSize}px`,
                            height: `${dotSize}px`,
                            backgroundColor: isSizeSelected
                              ? 'color-mix(in srgb, var(--primary-purple) 18%, transparent)'
                              : 'transparent',
                          }}
                        />
                      </span>
                      <span>{preset.label}</span>
                    </span>
                    {isSizeSelected && (
                      <span className="flex items-center shrink-0">
                        <Check className="w-4 h-4 shrink-0 stroke-[2.4]" />
                      </span>
                    )}
                  </button>
                );
              })}
            </motion.div>
          )}
        </AnimatePresence>
      </div>

      {/* Ink Color Rollable Window Trigger */}
      <div ref={colorDropdownRef} className="relative shrink-0">
        <button
          type="button"
          data-testid="handwriting-color-dropdown-btn"
          aria-label="Choose ink color"
          aria-haspopup="menu"
          aria-expanded={showColorMenu}
          title="Ink Color"
          onClick={() => {
            setShowBrushMenu(false);
            setShowEraserMenu(false);
            setShowWidthMenu(false);
            setShowPaperMenu(false);
            setShowColorMenu((prev) => !prev);
          }}
          className="w-7.5 h-7.5 sm:w-8 sm:h-8 rounded-full p-[2.5px] flex items-center justify-center transition-transform hover:scale-105 active:scale-95 cursor-pointer shadow-[0_2px_10px_rgba(30,26,36,0.08)] dark:shadow-[0_2px_12px_rgba(0,0,0,0.34)]"
          style={{
            background:
              'conic-gradient(#ef4444, #f59e0b, #10b981, #3b82f6, #8b5cf6, #ec4899, #ef4444)',
          }}
        >
          <span className="w-full h-full rounded-full bg-white dark:bg-[#1C1921] p-[1.5px] flex items-center justify-center">
            <span
              className="w-full h-full rounded-full block border border-black/10 dark:border-white/15"
              style={{ backgroundColor: activeColorCssHex }}
            />
          </span>
        </button>

        <AnimatePresence>
          {showColorMenu && (
            <motion.div
              key="color-rollable-card"
              role="menu"
              data-testid="handwriting-color-menu"
              initial={{ opacity: 0, scaleX: 0.96, scaleY: 0.88, y: -6 }}
              animate={{ opacity: 1, scaleX: 1, scaleY: 1, y: 0 }}
              exit={{ opacity: 0, scaleX: 0.96, scaleY: 0.88, y: -6 }}
              transition={{ duration: 0.2, ease: [0.22, 0.86, 0.3, 1] }}
              style={{ transformOrigin: 'top center' }}
              className="absolute -right-8 sm:left-0 sm:right-auto top-10 z-50 w-[238px] max-h-[calc(100vh-64px)] overflow-y-auto no-scrollbar rounded-[18px] bg-white/98 dark:bg-[#1C1921]/98 backdrop-blur-md border border-[#1E1A24]/[0.09] dark:border-white/[0.10] shadow-[0_12px_32px_-8px_rgba(30,26,36,0.18)] dark:shadow-[0_14px_36px_-8px_rgba(0,0,0,0.58)] py-1.5 will-change-transform"
            >
              <button
                type="button"
                onClick={() => setShowColorMenu(false)}
                className="w-full px-3.5 py-2 flex items-center gap-2.5 text-left hover:bg-[#1E1A24]/[0.04] dark:hover:bg-white/[0.05] transition-colors cursor-pointer"
              >
                <Palette className="w-4 h-4 text-[#1E1A24] dark:text-[#F5F2F8] opacity-80 shrink-0" />
                <div className="flex-1 min-w-0">
                  <div className="text-[13px] font-semibold leading-tight text-[#1E1A24] dark:text-[#F5F2F8]">
                    Ink Color
                  </div>
                  <div className="text-[10.5px] font-medium text-[#6B6575] dark:text-[#9E97A8] truncate">
                    {activeColorPreset.label}
                  </div>
                </div>
                <ChevronUp className="w-4 h-4 text-[#6B6575] dark:text-[#9E97A8] shrink-0" />
              </button>

              <div className="mx-3 my-1 h-px bg-[#1E1A24]/[0.07] dark:bg-white/[0.08]" />

              <div className="flex items-center justify-between gap-1.5 px-3 py-2">
                {HANDWRITING_INK_PALETTE.map((swatch, idx) => {
                  const isSelected = selectedColorArgb === swatch.argb;
                  const isLight = isLightHexColor(swatch.hex);
                  return (
                    <button
                      key={swatch.label}
                      type="button"
                      role="menuitem"
                      data-testid={`handwriting-color-${idx}`}
                      aria-label={swatch.label}
                      title={swatch.label}
                      onClick={() => {
                        setIsPanMode(false);
                        onSelectColor(swatch.argb);
                        onSelectTool(activeBrushTool);
                        setShowColorMenu(false);
                      }}
                      className={`w-7.5 h-7.5 shrink-0 rounded-full flex items-center justify-center transition-transform hover:scale-110 active:scale-95 cursor-pointer border ${
                        isSelected
                          ? 'ring-2 ring-[var(--primary-purple)] ring-offset-2 ring-offset-white dark:ring-offset-[#1C1921] border-black/10 dark:border-white/20'
                          : isLight
                            ? 'border-black/20 dark:border-white/25'
                            : 'border-black/10 dark:border-white/15'
                      }`}
                      style={{ backgroundColor: swatch.hex }}
                    >
                      {isSelected && (
                        <Check
                          className={`w-3.5 h-3.5 stroke-[2.8] ${
                            isLight ? 'text-[#1E1A24]' : 'text-white'
                          }`}
                        />
                      )}
                    </button>
                  );
                })}
              </div>

              <div className="mx-3 my-1 h-px bg-[#1E1A24]/[0.07] dark:bg-white/[0.08]" />

              <label className="mx-2 mb-0.5 px-2.5 py-2 rounded-[11px] flex items-center justify-between gap-2 hover:bg-[#1E1A24]/[0.04] dark:hover:bg-white/[0.05] transition-colors cursor-pointer">
                <span className="flex items-center gap-2 min-w-0">
                  <span
                    className="w-5 h-5 rounded-full border border-black/15 dark:border-white/25 shrink-0 flex items-center justify-center"
                    style={{
                      background:
                        'conic-gradient(#ef4444, #f59e0b, #10b981, #3b82f6, #8b5cf6, #ec4899, #ef4444)',
                    }}
                  >
                    <span
                      className="w-3 h-3 rounded-full block border border-white/80 dark:border-[#1C1921]"
                      style={{ backgroundColor: activeColorCssHex }}
                    />
                  </span>
                  <span className="text-[12px] font-medium text-[#1E1A24] dark:text-[#F5F2F8]">
                    Custom
                  </span>
                </span>
                <span className="text-[10.5px] font-mono font-medium text-[#6B6575] dark:text-[#9E97A8]">
                  {activeColorCssHex.toUpperCase()}
                </span>
                <input
                  type="color"
                  data-testid="handwriting-color-custom-input"
                  aria-label="Pick custom ink color"
                  value={activeColorCssHex}
                  onChange={(e) => {
                    const argb = cssHexToOpaqueArgb(e.target.value);
                    if (argb !== null) {
                      setIsPanMode(false);
                      onSelectColor(argb);
                      onSelectTool(activeBrushTool);
                    }
                  }}
                  className="sr-only"
                />
              </label>
            </motion.div>
          )}
        </AnimatePresence>
      </div>

      {/* Brush Size Rollable Window Trigger */}
      <div ref={widthDropdownRef} className="relative shrink-0">
        <button
          type="button"
          data-testid="handwriting-width-dropdown-btn"
          aria-label="Choose brush size"
          aria-haspopup="menu"
          aria-expanded={showWidthMenu}
          title="Brush Size"
          onClick={() => {
            setShowBrushMenu(false);
            setShowEraserMenu(false);
            setShowColorMenu(false);
            setShowPaperMenu(false);
            setShowWidthMenu((prev) => !prev);
          }}
          className={`w-7.5 h-7.5 sm:w-8 sm:h-8 rounded-full flex items-center justify-center border backdrop-blur-md shadow-[0_2px_10px_rgba(30,26,36,0.06)] dark:shadow-[0_2px_12px_rgba(0,0,0,0.3)] transition-[background-color,border-color,transform] duration-150 cursor-pointer active:scale-95 ${
            (!isPanMode && isDrawingBrushTool(selectedTool)) || showWidthMenu
              ? 'bg-white/95 dark:bg-[#1C1921]/95 border-[var(--primary-purple)]/60'
              : 'bg-white/95 dark:bg-[#1C1921]/95 border-[#1E1A24]/[0.09] dark:border-white/[0.10] hover:bg-[#FAF9FC] dark:hover:bg-[#25212C]'
          }`}
        >
          <span
            className="rounded-full block bg-[#1E1A24] dark:bg-white"
            style={{
              width: `${Math.min(15, Math.max(4, Math.round(selectedWidthPx * 1.15)))}px`,
              height: `${Math.min(15, Math.max(4, Math.round(selectedWidthPx * 1.15)))}px`,
            }}
          />
        </button>

        <AnimatePresence>
          {showWidthMenu && (
            <motion.div
              key="width-rollable-card"
              role="menu"
              data-testid="handwriting-width-menu"
              initial={{ opacity: 0, scaleX: 0.96, scaleY: 0.88, y: -6 }}
              animate={{ opacity: 1, scaleX: 1, scaleY: 1, y: 0 }}
              exit={{ opacity: 0, scaleX: 0.96, scaleY: 0.88, y: -6 }}
              transition={{ duration: 0.2, ease: [0.22, 0.86, 0.3, 1] }}
              style={{ transformOrigin: 'top center' }}
              className="absolute right-0 sm:left-0 sm:right-auto top-10 z-50 w-42 max-h-[calc(100vh-64px)] overflow-y-auto no-scrollbar rounded-[18px] bg-white/98 dark:bg-[#1C1921]/98 backdrop-blur-md border border-[#1E1A24]/[0.09] dark:border-white/[0.10] shadow-[0_12px_32px_-8px_rgba(30,26,36,0.18)] dark:shadow-[0_14px_36px_-8px_rgba(0,0,0,0.58)] py-1.5 will-change-transform"
            >
              <button
                type="button"
                onClick={() => setShowWidthMenu(false)}
                className="w-full px-3.5 py-2 flex items-center gap-2.5 text-left hover:bg-[#1E1A24]/[0.04] dark:hover:bg-white/[0.05] transition-colors cursor-pointer"
              >
                <CircleDot className="w-4 h-4 text-[#1E1A24] dark:text-[#F5F2F8] opacity-80 shrink-0" />
                <div className="flex-1 min-w-0">
                  <div className="text-[13px] font-semibold leading-tight text-[#1E1A24] dark:text-[#F5F2F8]">
                    Brush Size
                  </div>
                  <div className="text-[10.5px] font-medium text-[#6B6575] dark:text-[#9E97A8]">
                    {activeWidthPreset.label}
                  </div>
                </div>
                <ChevronUp className="w-4 h-4 text-[#6B6575] dark:text-[#9E97A8] shrink-0" />
              </button>

              <div className="mx-3 my-1 h-px bg-[#1E1A24]/[0.07] dark:bg-white/[0.08]" />

              {HANDWRITING_WIDTH_PRESETS.map((preset) => {
                const isSelected = Math.abs(selectedWidthPx - preset.widthPx) < 0.2;
                const strokePreviewPx = Math.min(
                  11.5,
                  Math.max(1.8, preset.widthPx * 0.78 * Math.min(1.5, activeBrushPreset.widthMultiplier))
                );
                return (
                  <button
                    key={preset.label}
                    type="button"
                    role="menuitem"
                    aria-label={`${preset.label} brush size`}
                    title={`${preset.label} brush size`}
                    data-testid={`handwriting-width-${preset.label}`}
                    onClick={() => {
                      setIsPanMode(false);
                      onSelectWidth(preset.widthPx);
                      onSelectTool(activeBrushTool);
                      setShowWidthMenu(false);
                    }}
                    className={`w-full px-3.5 py-2 flex items-center justify-between gap-2 transition-colors cursor-pointer ${
                      isSelected
                        ? 'bg-[var(--badge-bg)]/65 text-[var(--accent-text)]'
                        : 'hover:bg-[#1E1A24]/[0.04] dark:hover:bg-white/[0.05]'
                    }`}
                  >
                    <svg
                      width="72"
                      height="20"
                      viewBox="0 0 64 20"
                      fill="none"
                      aria-hidden="true"
                      className="shrink-0 overflow-visible text-[#1E1A24] dark:text-white"
                    >
                      <path
                        d="M 5 12.5 C 19 4.5, 41 16, 59 7.5"
                        stroke="currentColor"
                        strokeWidth={strokePreviewPx}
                        strokeOpacity={activeBrushPreset.opacity}
                        strokeLinecap={activeBrushPreset.lineCap}
                        strokeLinejoin="round"
                      />
                    </svg>
                    {isSelected && (
                      <span className="flex items-center shrink-0">
                        <Check className="w-4 h-4 shrink-0 text-[var(--accent-text)] stroke-[2.4]" />
                      </span>
                    )}
                  </button>
                );
              })}
            </motion.div>
          )}
        </AnimatePresence>
      </div>
    </div>
  );

  return (
    <div
      data-testid="handwriting-workspace"
      className={
        isMaximizedEdgeToEdge
          ? 'relative w-full h-full flex-1 overflow-hidden'
          : 'flex flex-col gap-3 w-full'
      }
    >
      {/* Integrated Responsive Transparent Topbar (hidden in Fullscreen so selector buttons take zero canvas space) */}
      {!isReadOnly && !isFullscreenFocus && (
        showIntegratedHeader ? (
          <div
            data-testid="handwriting-palette-bar"
            className="pointer-events-none absolute top-0 inset-x-0 z-30 flex flex-col bg-transparent"
          >
            <div className="pointer-events-none relative z-20 px-2.5 sm:px-4 pt-2.5 pb-1 flex items-center justify-between gap-1.5 sm:gap-2">
              <div className="pointer-events-none flex items-center gap-1 sm:gap-1.5 min-w-0 flex-1">
                <button
                  type="button"
                  onClick={onBackClick}
                  aria-label="Save and return"
                  title="Auto-Save & Close"
                  className="pointer-events-auto w-7.5 h-7.5 sm:w-8 sm:h-8 rounded-[10px] bg-white/95 dark:bg-[#1C1921]/95 backdrop-blur-md border border-[#1E1A24]/[0.09] dark:border-white/[0.10] text-[#1E1A24] dark:text-[#F5F2F8] hover:text-[var(--accent-text)] hover:bg-[#FAF9FC] dark:hover:bg-[#25212C] shadow-[0_2px_10px_rgba(30,26,36,0.06)] dark:shadow-[0_2px_12px_rgba(0,0,0,0.3)] flex items-center justify-center transition-[background-color,border-color,color,transform] duration-150 cursor-pointer active:scale-95 shrink-0"
                >
                  <ArrowLeft className="w-4 h-4" />
                </button>

                <button
                  type="button"
                  data-testid="handwriting-static-title"
                  onClick={onTitleClick}
                  aria-label="Edit note title and tags"
                  title={`${noteTitle.trim() || 'Handwritten Note'}${noteEditedTitle ? ` • ${noteEditedTitle}` : ''}`}
                  className="pointer-events-auto w-7.5 min-[420px]:w-auto h-7.5 sm:h-8 px-0 min-[420px]:px-2.5 justify-center min-[420px]:justify-start rounded-[10px] bg-white/95 dark:bg-[#1C1921]/95 backdrop-blur-md text-[11px] font-semibold text-[#1E1A24] dark:text-[#F5F2F8] border border-[#1E1A24]/[0.09] dark:border-white/[0.10] hover:border-[var(--primary-purple)]/45 shadow-[0_2px_10px_rgba(30,26,36,0.06)] dark:shadow-[0_2px_12px_rgba(0,0,0,0.3)] flex items-center gap-1.5 min-w-0 max-w-[120px] sm:max-w-[185px] shrink-0 min-[420px]:shrink cursor-pointer active:scale-95 transition-[background-color,border-color,transform] duration-150"
                >
                  <Pencil className="w-3 h-3 min-[420px]:w-2.5 min-[420px]:h-2.5 text-[var(--accent-text)] shrink-0" />
                  <span className="hidden min-[420px]:inline truncate min-w-0">
                    {noteTitle.trim() || 'Handwritten Note'}
                  </span>
                </button>

                <div className="pointer-events-none flex items-center gap-1 sm:gap-1.5 shrink-0 sm:pl-1">
                  {renderDrawingTools()}
                  {isWideHeader && renderPaperSelector('left-0')}
                </div>
              </div>

              <div className="pointer-events-auto flex items-center gap-1 sm:gap-1.5 shrink-0">
                <button
                  type="button"
                  disabled={!canUndo}
                  onMouseDown={(e) => e.preventDefault()}
                  onClick={onUndoClick}
                  aria-label="Undo"
                  data-testid="editor-undo-btn"
                  title={canUndo ? 'Undo (Ctrl+Z)' : 'Nothing to undo'}
                  className={`w-7.5 h-7.5 sm:w-8 sm:h-8 rounded-[10px] border backdrop-blur-md shadow-[0_2px_10px_rgba(30,26,36,0.06)] dark:shadow-[0_2px_12px_rgba(0,0,0,0.3)] flex items-center justify-center transition-[background-color,border-color,color,transform] duration-150 shrink-0 ${
                    canUndo
                      ? 'bg-white/95 dark:bg-[#1C1921]/95 border-[#1E1A24]/[0.09] dark:border-white/[0.10] text-[var(--accent-text)] hover:bg-[#FAF9FC] dark:hover:bg-[#25212C] active:scale-95 cursor-pointer'
                      : 'bg-white/95 dark:bg-[#1C1921]/95 border-[#1E1A24]/[0.06] dark:border-white/[0.06] text-[#1E1A24]/25 dark:text-white/22 cursor-not-allowed'
                  }`}
                >
                  <svg className="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                    <path d="M9 14 4 9l5-5" />
                    <path d="M4 9h10.5a5.5 5.5 0 0 1 5.5 5.5a5.5 5.5 0 0 1-5.5 5.5H11" />
                  </svg>
                </button>

                <button
                  type="button"
                  disabled={!canRedo}
                  onMouseDown={(e) => e.preventDefault()}
                  onClick={onRedoClick}
                  aria-label="Redo"
                  data-testid="editor-redo-btn"
                  title={canRedo ? 'Redo (Ctrl+Y)' : 'Nothing to redo'}
                  className={`w-7.5 h-7.5 sm:w-8 sm:h-8 rounded-[10px] border backdrop-blur-md shadow-[0_2px_10px_rgba(30,26,36,0.06)] dark:shadow-[0_2px_12px_rgba(0,0,0,0.3)] flex items-center justify-center transition-[background-color,border-color,color,transform] duration-150 shrink-0 ${
                    canRedo
                      ? 'bg-white/95 dark:bg-[#1C1921]/95 border-[#1E1A24]/[0.09] dark:border-white/[0.10] text-[var(--accent-text)] hover:bg-[#FAF9FC] dark:hover:bg-[#25212C] active:scale-95 cursor-pointer'
                      : 'bg-white/95 dark:bg-[#1C1921]/95 border-[#1E1A24]/[0.06] dark:border-white/[0.06] text-[#1E1A24]/25 dark:text-white/22 cursor-not-allowed'
                  }`}
                >
                  <svg className="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                    <path d="m15 14 5-5-5-5" />
                    <path d="M20 9H9.5A5.5 5.5 0 0 0 4 14.5A5.5 5.5 0 0 0 9.5 20H13" />
                  </svg>
                </button>

                {(() => {
                  const effectiveSaveState = saveButtonState ?? (isSavedClean ? 'idle' : 'dirty');
                  return (
                    <button
                      type="button"
                      disabled={effectiveSaveState !== 'dirty'}
                      onClick={onSaveClick}
                      aria-label="Save note"
                      data-testid="editor-save-checkmark-btn"
                      data-save-state={effectiveSaveState}
                      title={
                        effectiveSaveState === 'dirty'
                          ? 'Save note'
                          : effectiveSaveState === 'saved'
                            ? 'Saved'
                            : 'Nothing to save'
                      }
                      className={`w-7.5 h-7.5 sm:w-8 sm:h-8 rounded-[10px] flex items-center justify-center backdrop-blur-md transition-[background-color,border-color,color,transform] duration-200 shrink-0 ${
                        effectiveSaveState === 'dirty'
                          ? 'aurora-glass-accent text-white shadow-[0_2px_10px_rgba(89,37,220,0.28)] active:scale-95 cursor-pointer'
                          : effectiveSaveState === 'saved'
                            ? 'bg-emerald-500/12 dark:bg-emerald-500/16 text-emerald-600 dark:text-emerald-400 border border-emerald-500/35 cursor-default'
                            : 'bg-white/95 dark:bg-[#1C1921]/95 text-[#1E1A24]/25 dark:text-white/22 border border-[#1E1A24]/[0.06] dark:border-white/[0.06] cursor-default'
                      }`}
                    >
                      <Check className="w-4 h-4 stroke-[2.4]" />
                    </button>
                  );
                })()}
              </div>
            </div>

            {!isWideHeader && (
              <div className="pointer-events-none relative z-10 px-2.5 pt-1 flex items-center justify-end">
                {renderPaperSelector('right-0')}
              </div>
            )}
          </div>
        ) : (
          <div
            data-testid="handwriting-palette-bar"
            style={isMaximizedEdgeToEdge ? { top: `${topOverlayPaddingPx}px` } : undefined}
            className={
              isMaximizedEdgeToEdge
                ? 'pointer-events-none absolute inset-x-0 z-20 px-3 py-1.5 flex flex-wrap items-center justify-between gap-2 bg-transparent'
                : 'rounded-2xl bg-white/95 dark:bg-[#1C1921]/95 border border-[#1E1A24]/[0.09] dark:border-white/[0.10] px-2.5 py-2 shadow-[0_4px_16px_-4px_rgba(30,26,36,0.08)] flex flex-wrap items-center justify-between gap-2'
            }
          >
            {renderDrawingTools()}
            {renderPaperSelector('right-0')}
          </div>
        )
      )}

      {/* Paper Canvas Sheet */}
      <div
        ref={containerRef}
        className={
          isMaximizedEdgeToEdge
            ? 'relative w-full h-full overflow-hidden'
            : 'relative w-full rounded-2xl overflow-hidden border border-[#1E1A24]/[0.09] dark:border-white/[0.10] shadow-[0_10px_30px_rgba(30,26,36,0.08)]'
        }
      >
        <canvas
          ref={canvasRef}
          data-testid="handwriting-canvas"
          data-background={background}
          data-stroke-count={visibleStrokes.length}
          data-eraser-radius={selectedEraserRadiusPx}
          data-zoom-scale={canvasZoomScale.toFixed(2)}
          data-pan-x={canvasPanNorm.x.toFixed(3)}
          data-pan-y={canvasPanNorm.y.toFixed(3)}
          data-pan-mode={isPanMode ? 'true' : 'false'}
          data-palm-rejected-count={palmRejectedCount}
          onPointerOver={handlePointerOver}
          onPointerOut={handlePointerOut}
          onPointerDown={handlePointerDown}
          onPointerMove={handlePointerMove}
          onPointerUp={finishPointerInteraction}
          onPointerCancel={finishPointerInteraction}
          style={{
            width: '100%',
            height: `${canvasCssSize.height}px`,
            touchAction: 'none',
            backgroundColor: PAPER_BG_COLOR,
            cursor: isReadOnly
              ? 'default'
              : isPanMode
              ? 'grab'
              : 'crosshair',
          }}
          className="block select-none"
        />

        <div
          data-testid="handwriting-zoom-controls"
          className="absolute bottom-3 left-3 z-20 flex items-center gap-0.5 rounded-[12px] bg-white/95 dark:bg-[#1C1921]/95 backdrop-blur-md border border-[#1E1A24]/[0.09] dark:border-white/[0.10] p-1 shadow-[0_2px_12px_rgba(30,26,36,0.08)] dark:shadow-[0_4px_16px_rgba(0,0,0,0.38)]"
        >
          <button
            type="button"
            data-testid="handwriting-pan-btn"
            aria-label={isPanMode ? 'Exit pan and pinch zoom' : 'Pan and pinch zoom canvas'}
            aria-pressed={isPanMode}
            title="Pan & Pinch-to-Zoom canvas"
            onClick={() => setIsPanMode((prev) => !prev)}
            className={`w-7 h-7 rounded-[8px] flex items-center justify-center transition-colors cursor-pointer active:scale-95 ${
              isPanMode
                ? 'bg-[var(--primary-purple)] text-white'
                : 'text-[#1E1A24]/75 dark:text-[#F5F2F8]/75 hover:bg-[#1E1A24]/[0.06] dark:hover:bg-white/[0.08]'
            }`}
          >
            <Move className="w-3.5 h-3.5" />
          </button>

          <button
            type="button"
            data-testid="handwriting-zoom-out-btn"
            aria-label="Zoom out canvas"
            title="Zoom out"
            disabled={canvasZoomScale <= MIN_CANVAS_ZOOM + 0.001}
            onClick={() =>
              applyZoomAndClampPan(stepCanvasZoom(canvasZoomRef.current, -1), {
                x: canvasCssSize.width * 0.5,
                y: canvasCssSize.height * 0.5,
              })
            }
            className="w-7 h-7 rounded-[8px] flex items-center justify-center text-[#1E1A24]/75 dark:text-[#F5F2F8]/75 hover:bg-[#1E1A24]/[0.06] dark:hover:bg-white/[0.08] disabled:opacity-30 disabled:cursor-not-allowed cursor-pointer active:scale-95"
          >
            <Minus className="w-3.5 h-3.5" />
          </button>

          <button
            type="button"
            data-testid="handwriting-zoom-reset-btn"
            aria-label="Reset zoom and pan"
            title="Reset zoom to 100%"
            onClick={() => {
              canvasZoomRef.current = DEFAULT_CANVAS_ZOOM;
              canvasPanRef.current = { x: 0, y: 0 };
              setCanvasZoomScale(DEFAULT_CANVAS_ZOOM);
              setCanvasPanNorm({ x: 0, y: 0 });
            }}
            className={`h-7 min-w-[40px] px-1.5 rounded-[8px] text-[10.5px] font-semibold tabular-nums hover:bg-[#1E1A24]/[0.06] dark:hover:bg-white/[0.08] cursor-pointer ${
              Math.abs(canvasZoomScale - 1) > 0.02
                ? 'text-[var(--accent-text)]'
                : 'text-[#1E1A24]/80 dark:text-[#F5F2F8]/80'
            }`}
          >
            {Math.round(canvasZoomScale * 100)}%
          </button>

          <button
            type="button"
            data-testid="handwriting-zoom-in-btn"
            aria-label="Zoom in canvas"
            title="Zoom in"
            disabled={canvasZoomScale >= MAX_CANVAS_ZOOM - 0.001}
            onClick={() =>
              applyZoomAndClampPan(stepCanvasZoom(canvasZoomRef.current, 1), {
                x: canvasCssSize.width * 0.5,
                y: canvasCssSize.height * 0.5,
              })
            }
            className="w-7 h-7 rounded-[8px] flex items-center justify-center text-[#1E1A24]/75 dark:text-[#F5F2F8]/75 hover:bg-[#1E1A24]/[0.06] dark:hover:bg-white/[0.08] disabled:opacity-30 disabled:cursor-not-allowed cursor-pointer active:scale-95"
          >
            <Plus className="w-3.5 h-3.5" />
          </button>
        </div>

        {/* Bottom-Right Floating Share + Fullscreen Cluster (matching Bottom-Left Zoom Cluster) */}
        {showIntegratedHeader && !isReadOnly && (
          <div className="pointer-events-none absolute bottom-3 right-3 z-20 flex items-center gap-1.5">
            {bottomRightLeadingSlot && !isFullscreenFocus && (
              <div className="pointer-events-auto flex items-center">
                {bottomRightLeadingSlot}
              </div>
            )}

            <div
              data-testid="handwriting-bottom-right-actions"
              className="pointer-events-auto flex items-center gap-0.5 rounded-[12px] bg-white/95 dark:bg-[#1C1921]/95 backdrop-blur-md border border-[#1E1A24]/[0.09] dark:border-white/[0.10] p-1 shadow-[0_2px_12px_rgba(30,26,36,0.08)] dark:shadow-[0_4px_16px_rgba(0,0,0,0.38)]"
            >
              {!isFullscreenFocus && (
                <button
                  type="button"
                  data-testid="editor-share-btn"
                  onClick={onShareClick}
                  aria-label="Share or export note"
                  title="Share note"
                  className="w-7 h-7 rounded-[8px] flex items-center justify-center text-[var(--accent-text)] hover:bg-[#1E1A24]/[0.06] dark:hover:bg-white/[0.08] transition-colors cursor-pointer active:scale-95"
                >
                  <Share2 className="w-3.5 h-3.5" />
                </button>
              )}

              <button
                type="button"
                data-testid="editor-fullscreen-btn"
                onClick={onToggleFullscreen}
                aria-label={isFullscreenFocus ? 'Exit fullscreen canvas' : 'Fullscreen canvas'}
                title={isFullscreenFocus ? 'Exit fullscreen canvas' : 'Fullscreen canvas'}
                className="w-7 h-7 rounded-[8px] flex items-center justify-center text-[var(--accent-text)] hover:bg-[#1E1A24]/[0.06] dark:hover:bg-white/[0.08] transition-colors cursor-pointer active:scale-95"
              >
                {isFullscreenFocus ? (
                  <Minimize2 className="w-3.5 h-3.5" />
                ) : (
                  <Maximize2 className="w-3.5 h-3.5" />
                )}
              </button>
            </div>
          </div>
        )}

        {!isMaximizedEdgeToEdge && (
          <div className="pointer-events-none absolute bottom-3 right-3 flex items-center gap-2">
            <span className="px-2 py-1 rounded-[8px] bg-white/90 dark:bg-[#1C1921]/90 border border-[#1E1A24]/[0.09] dark:border-white/[0.10] text-[10px] font-semibold text-[#6B6575] dark:text-[#9E97A8] shadow-2xs">
              Finger &amp; Stylus Ink • {visibleStrokes.length} stroke{visibleStrokes.length === 1 ? '' : 's'}
            </span>
          </div>
        )}
      </div>
    </div>
  );
};
