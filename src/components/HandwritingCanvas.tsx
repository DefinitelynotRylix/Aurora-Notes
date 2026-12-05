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
  File,
  AlignJustify,
  Grid3x3,
} from 'lucide-react';
import {
  InkPoint,
  PageBackground,
  StrokeTool,
  SerializedInkStroke,
} from '../types';
import {
  DEFAULT_CANVAS_ZOOM,
  HANDWRITING_ERASER_PRESETS,
  HANDWRITING_INK_PALETTE,
  HANDWRITING_WIDTH_PRESETS,
  MAX_CANVAS_ZOOM,
  MIN_CANVAS_ZOOM,
  argbToCssHex,
  buildCatmullRomRenderSamples,
  clampCanvasPan,
  clampCanvasZoom,
  decodeBase64ToUint8Array,
  decodeInkPointsBlob,
  encodeInkPointsBlob,
  encodeUint8ArrayToBase64,
  eraseStrokesInCircle,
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

  const safeZoom = clampCanvasZoom(zoomScale);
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

function drawDecodedStroke(
  ctx: CanvasRenderingContext2D,
  points: ReadonlyArray<InkPoint>,
  colorArgb: number,
  baseWidthPx: number,
  widthPx: number,
  zoomScale = 1,
  panXNorm = 0,
  panYNorm = 0
): void {
  if (points.length === 0) return;
  const safeZoom = clampCanvasZoom(zoomScale);
  const pixelsPerUnit = Math.max(1, widthPx * safeZoom);
  const widthScale = widthPx / 720;
  const scaledBase = Math.max(0.65, baseWidthPx * Math.max(0.32, widthScale) * safeZoom);
  const samples = buildCatmullRomRenderSamples(points, pixelsPerUnit, scaledBase, 4);
  if (samples.length === 0) return;

  const offsetXPx = -panXNorm * pixelsPerUnit;
  const offsetYPx = -panYNorm * pixelsPerUnit;

  const strokeColor = argbToCssHex(colorArgb);
  ctx.fillStyle = strokeColor;
  ctx.strokeStyle = strokeColor;
  ctx.lineCap = 'round';
  ctx.lineJoin = 'round';

  if (samples.length === 1) {
    const s = samples[0];
    ctx.beginPath();
    ctx.arc(s.xPx + offsetXPx, s.yPx + offsetYPx, Math.max(0.65, s.widthPx * 0.5), 0, Math.PI * 2);
    ctx.fill();
    return;
  }

  for (let i = 0; i < samples.length - 1; i++) {
    const a = samples[i];
    const b = samples[i + 1];
    ctx.lineWidth = Math.max(0.65, (a.widthPx + b.widthPx) * 0.5);
    ctx.beginPath();
    ctx.moveTo(a.xPx + offsetXPx, a.yPx + offsetYPx);
    ctx.lineTo(b.xPx + offsetXPx, b.yPx + offsetYPx);
    ctx.stroke();
  }
}

export function renderInkPageToCanvasContext(params: {
  ctx: CanvasRenderingContext2D;
  widthPx: number;
  heightPx: number;
  background: PageBackground;
  strokes: ReadonlyArray<SerializedInkStroke>;
  decodedPointsCache?: Map<string, { b64: string; points: InkPoint[] }>;
  pendingStrokesMap?: Map<string, { stroke: SerializedInkStroke; points: InkPoint[] }>;
  skipStrokeId?: string | null;
  inProgressPoints?: ReadonlyArray<InkPoint>;
  inProgressColorArgb?: number;
  inProgressWidthPx?: number;
  eraserCursor?: { xNorm: number; yNorm: number; radiusPx: number } | null;
  zoomScale?: number;
  panXNorm?: number;
  panYNorm?: number;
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
    eraserCursor,
    zoomScale = 1,
    panXNorm = 0,
    panYNorm = 0,
  } = params;

  const safeZoom = clampCanvasZoom(zoomScale);
  drawPaperSurface(ctx, widthPx, heightPx, background, safeZoom, panXNorm, panYNorm);

  const ordered = [...strokes]
    .filter((s) => !s.isErased && s.id !== skipStrokeId)
    .sort((a, b) => a.zOrder - b.zOrder);

  const renderedIds = new Set<string>();
  for (const stroke of ordered) {
    let pts: InkPoint[];
    const cached = decodedPointsCache?.get(stroke.id);
    if (cached && cached.b64 === stroke.pointsBase64) {
      pts = cached.points;
    } else {
      pts = decodeInkPointsBlob(decodeBase64ToUint8Array(stroke.pointsBase64));
      decodedPointsCache?.set(stroke.id, { b64: stroke.pointsBase64, points: pts });
    }
    const pending = pendingStrokesMap?.get(stroke.id);
    if (pending && pts.length < pending.points.length) {
      continue;
    }
    renderedIds.add(stroke.id);
    drawDecodedStroke(
      ctx,
      pts,
      stroke.colorArgb,
      stroke.baseWidthPx,
      widthPx,
      safeZoom,
      panXNorm,
      panYNorm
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
        panYNorm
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
      panYNorm
    );
  }

  if (eraserCursor) {
    const pixelsPerUnit = widthPx * safeZoom;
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
  const decodedCacheRef = useRef<Map<string, { b64: string; points: InkPoint[] }>>(new Map());
  const pendingCommittedRef = useRef<Map<string, { stroke: SerializedInkStroke; points: InkPoint[] }>>(
    new Map()
  );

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
  const eraserDropdownRef = useRef<HTMLDivElement | null>(null);
  const colorDropdownRef = useRef<HTMLDivElement | null>(null);
  const widthDropdownRef = useRef<HTMLDivElement | null>(null);
  const paperDropdownRef = useRef<HTMLDivElement | null>(null);
  const [showEraserMenu, setShowEraserMenu] = useState(false);
  const [showColorMenu, setShowColorMenu] = useState(false);
  const [showWidthMenu, setShowWidthMenu] = useState(false);
  const [showPaperMenu, setShowPaperMenu] = useState(false);
  const [canvasZoomScale, setCanvasZoomScale] = useState<number>(DEFAULT_CANVAS_ZOOM);
  const [canvasPanNorm, setCanvasPanNorm] = useState<{ x: number; y: number }>({ x: 0, y: 0 });
  const [isPanMode, setIsPanMode] = useState(false);
  const canvasZoomRef = useRef<number>(DEFAULT_CANVAS_ZOOM);
  const canvasPanRef = useRef<{ x: number; y: number }>({ x: 0, y: 0 });
  const isPanModeRef = useRef<boolean>(false);
  const isPanningGestureRef = useRef<boolean>(false);
  const lastPanClientRef = useRef<{ x: number; y: number } | null>(null);
  const [canvasCssSize, setCanvasCssSize] = useState<{ width: number; height: number }>({
    width: 720,
    height: 620,
  });
  const [palmRejectedCount, setPalmRejectedCount] = useState(0);

  canvasZoomRef.current = canvasZoomScale;
  canvasPanRef.current = canvasPanNorm;
  isPanModeRef.current = isPanMode;

  useEffect(() => {
    setCanvasPanNorm({ x: 0, y: 0 });
    canvasPanRef.current = { x: 0, y: 0 };
  }, [pageId]);

  useEffect(() => {
    if (!showEraserMenu && !showColorMenu && !showWidthMenu && !showPaperMenu) return;
    const handleOutside = (ev: MouseEvent) => {
      const target = ev.target as Node | null;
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
        setShowEraserMenu(false);
        setShowColorMenu(false);
        setShowWidthMenu(false);
        setShowPaperMenu(false);
      }
    };
    document.addEventListener('mousedown', handleOutside);
    document.addEventListener('keydown', handleEscape);
    return () => {
      document.removeEventListener('mousedown', handleOutside);
      document.removeEventListener('keydown', handleEscape);
    };
  }, [showEraserMenu, showColorMenu, showWidthMenu, showPaperMenu]);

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
    const targetW = Math.round(canvasCssSize.width * dpr);
    const targetH = Math.round(canvasCssSize.height * dpr);
    if (canvas.width !== targetW || canvas.height !== targetH) {
      canvas.width = targetW;
      canvas.height = targetH;
    }

    ctx.save();
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

    const activePool = workingErasePoolRef.current ?? strokes;
    const pageStrokes = activePool.filter((s) => s.pageId === pageId);

    const showEraserCircle =
      eraserCursorNormRef.current !== null &&
      (selectedTool === 'ERASER' || activeModeRef.current === 'ERASER');

    renderInkPageToCanvasContext({
      ctx,
      widthPx: canvasCssSize.width,
      heightPx: canvasCssSize.height,
      background,
      strokes: isOpeningTransitionActive ? [] : pageStrokes,
      decodedPointsCache: decodedCacheRef.current,
      pendingStrokesMap: isOpeningTransitionActive ? undefined : pendingCommittedRef.current,
      skipStrokeId: activeModeRef.current === 'PEN' ? activeStrokeIdRef.current : null,
      inProgressPoints:
        activeModeRef.current === 'PEN' ? activePointsRef.current : undefined,
      inProgressColorArgb: selectedColorArgb,
      inProgressWidthPx: selectedWidthPx,
      zoomScale: canvasZoomRef.current,
      panXNorm: canvasPanRef.current.x,
      panYNorm: canvasPanRef.current.y,
      eraserCursor: showEraserCircle
        ? {
            xNorm: eraserCursorNormRef.current!.xNorm,
            yNorm: eraserCursorNormRef.current!.yNorm,
            radiusPx: selectedEraserRadiusPx,
          }
        : null,
    });

    ctx.restore();
  }, [
    background,
    canvasCssSize.height,
    canvasCssSize.width,
    canvasPanNorm.x,
    canvasPanNorm.y,
    canvasZoomScale,
    isOpeningTransitionActive,
    pageId,
    selectedColorArgb,
    selectedEraserRadiusPx,
    selectedTool,
    selectedWidthPx,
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

  const getDecodedPointsForStroke = (stroke: SerializedInkStroke): InkPoint[] => {
    const cached = decodedCacheRef.current.get(stroke.id);
    if (cached && cached.b64 === stroke.pointsBase64) {
      return cached.points;
    }
    const decoded = decodeInkPointsBlob(decodeBase64ToUint8Array(stroke.pointsBase64));
    decodedCacheRef.current.set(stroke.id, { b64: stroke.pointsBase64, points: decoded });
    return decoded;
  };

  const applySweptCircleErase = (fromPt: { x: number; y: number }, toPt: { x: number; y: number }) => {
    const pool = workingErasePoolRef.current;
    if (!pool) return;
    const canvasW = Math.max(1, canvasRef.current?.getBoundingClientRect().width || canvasCssSize.width);
    const eraserRadiusNorm = selectedEraserRadiusPx / (canvasW * canvasZoomRef.current);

    const pageInputs = pool
      .filter((s) => s.pageId === pageId && !s.isErased)
      .map((s) => ({
        id: s.id,
        pageId: s.pageId,
        zOrder: s.zOrder,
        tool: s.tool,
        colorArgb: s.colorArgb,
        baseWidthPx: s.baseWidthPx,
        isErased: s.isErased,
        points: getDecodedPointsForStroke(s),
      }));

    const result = eraseStrokesInCircle({
      strokes: pageInputs,
      fromXNorm: fromPt.x,
      fromYNorm: fromPt.y,
      toXNorm: toPt.x,
      toYNorm: toPt.y,
      eraserRadiusNorm,
      canvasWidthPx: canvasW,
      createStrokeId: () => `stk-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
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
    // Ignore secondary pointer while primary finger/pen is drawing
    if (activePointerIdRef.current !== null && activePointerIdRef.current !== e.pointerId) {
      return;
    }

    if (isPanModeRef.current || e.button === 1) {
      e.preventDefault();
      e.stopPropagation();
      try {
        e.currentTarget.setPointerCapture(e.pointerId);
      } catch {
        // ignore synthetic pointer capture errors
      }
      activePointerIdRef.current = e.pointerId;
      isPanningGestureRef.current = true;
      lastPanClientRef.current = { x: e.clientX, y: e.clientY };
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
        tool: 'PEN',
        colorArgb: selectedColorArgb,
        baseWidthPx: selectedWidthPx,
        isErased: false,
        pointsBase64: encodeUint8ArrayToBase64(packed),
      };
      decodedCacheRef.current.set(strokeId, {
        b64: initialStroke.pointsBase64,
        points: [firstPt],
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

    if (isPanningGestureRef.current && activePointerIdRef.current === e.pointerId) {
      e.preventDefault();
      e.stopPropagation();
      const prev = lastPanClientRef.current ?? { x: e.clientX, y: e.clientY };
      const dxPx = e.clientX - prev.x;
      const dyPx = e.clientY - prev.y;
      lastPanClientRef.current = { x: e.clientX, y: e.clientY };
      const rect = canvasRef.current?.getBoundingClientRect();
      const w = Math.max(1, rect?.width || canvasCssSize.width);
      const h = Math.max(1, rect?.height || canvasCssSize.height);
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

    if (activeModeRef.current === 'PEN' && activeStrokeIdRef.current && activePointsRef.current.length > 0) {
      const nowTs = e.timeStamp || performance.now();
      if (onStrokeUpdated && nowTs - lastLiveSyncMsRef.current >= 160) {
        lastLiveSyncMsRef.current = nowTs;
        const ptsSnapshot = [...activePointsRef.current];
        const packed = encodeInkPointsBlob(ptsSnapshot);
        const liveStroke: SerializedInkStroke = {
          id: activeStrokeIdRef.current,
          pageId,
          zOrder: activeStrokeZOrderRef.current,
          tool: 'PEN',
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
          const pts = getDecodedPointsForStroke(added);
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
        tool: 'PEN',
        colorArgb: selectedColorArgb,
        baseWidthPx: selectedWidthPx,
        isErased: false,
        pointsBase64: encodeUint8ArrayToBase64(packed),
      };
      decodedCacheRef.current.set(stroke.id, {
        b64: stroke.pointsBase64,
        points: [...rawPoints],
      });
      pendingCommittedRef.current.set(stroke.id, {
        stroke,
        points: [...rawPoints],
      });
      drawFrame();
      onCommitStroke(stroke);
    } else {
      drawFrame();
    }
  };

  return (
    <div
      data-testid="handwriting-workspace"
      className={
        isMaximizedEdgeToEdge
          ? 'relative w-full h-full flex-1 overflow-hidden'
          : 'flex flex-col gap-3 w-full'
      }
    >
      {/* Pen, Animated Eraser / Color / Brush Size Circle Dropdowns & Paper Style Dropdown */}
      {!isReadOnly && !isFullscreenFocus && (
        <div
          data-testid="handwriting-palette-bar"
          style={isMaximizedEdgeToEdge ? { top: `${topOverlayPaddingPx}px` } : undefined}
          className={
            isMaximizedEdgeToEdge
              ? 'pointer-events-none absolute inset-x-0 z-20 px-3 py-1 flex flex-wrap items-center justify-between gap-2 bg-transparent'
              : 'rounded-2xl bg-white/95 dark:bg-[#1B1524]/95 border border-[#EADBFC] dark:border-[#322742] px-2.5 py-2 shadow-sm flex flex-wrap items-center justify-between gap-2'
          }
        >
          {/* Tool, Eraser, Color & Brush Size Controls */}
          <div className="pointer-events-auto flex items-center gap-1.5">
            <button
              type="button"
              data-testid="handwriting-tool-pen"
              onClick={() => {
                setIsPanMode(false);
                setShowEraserMenu(false);
                setShowColorMenu(false);
                setShowWidthMenu(false);
                setShowPaperMenu(false);
                onSelectTool('PEN');
              }}
              aria-pressed={!isPanMode && selectedTool === 'PEN'}
              className={`h-8 px-2.5 rounded-full text-[11px] font-semibold flex items-center gap-1 border backdrop-blur-sm shadow-xs transition-all cursor-pointer ${
                !isPanMode && selectedTool === 'PEN'
                  ? 'bg-[#F4EBFF]/95 dark:bg-[#2B1E3E]/95 border-[#5925DC] dark:border-[#9D5AF5] text-[#5925DC] dark:text-[#C296FD]'
                  : 'bg-white/92 dark:bg-[#1B1524]/92 border-[#EADBFC] dark:border-[#322742] text-[#484455] dark:text-[#A39BAC]'
              }`}
            >
              <PenTool className="w-3 h-3" />
              <span>Pen</span>
            </button>

            {/* Single Circle Dropdown Button for Eraser & Size */}
            <div ref={eraserDropdownRef} className="relative">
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
                  setShowColorMenu(false);
                  setShowWidthMenu(false);
                  setShowPaperMenu(false);
                  setShowEraserMenu((prev) => !prev);
                }}
                className={`w-8 h-8 rounded-full flex items-center justify-center border backdrop-blur-sm shadow-xs transition-all cursor-pointer active:scale-95 ${
                  (!isPanMode && selectedTool === 'ERASER') || showEraserMenu
                    ? 'bg-[#F4EBFF]/95 dark:bg-[#2B1E3E]/95 border-[#5925DC] dark:border-[#9D5AF5] text-[#5925DC] dark:text-[#C296FD]'
                    : 'bg-white/92 dark:bg-[#1B1524]/92 border-[#EADBFC] dark:border-[#322742] text-[#484455] dark:text-[#A39BAC]'
                }`}
              >
                <Eraser className="w-4 h-4" />
              </button>

              <AnimatePresence>
                {showEraserMenu && (
                  <motion.div
                    role="menu"
                    data-testid="handwriting-eraser-menu"
                    initial={{ opacity: 0, scale: 0.9, y: -6 }}
                    animate={{ opacity: 1, scale: 1, y: 0 }}
                    exit={{ opacity: 0, scale: 0.94, y: -4 }}
                    transition={{ duration: 0.17, ease: [0.22, 1, 0.36, 1] }}
                    style={{ transformOrigin: 'top left' }}
                    className="absolute left-0 top-10 z-50 min-w-[144px] rounded-xl bg-white dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742] shadow-xl py-1"
                  >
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
                          className={`w-full px-3 py-2 text-left text-xs flex items-center justify-between gap-2.5 transition-colors cursor-pointer hover:bg-[#F4EBFF] dark:hover:bg-[#2B1E3E] ${
                            isSizeSelected
                              ? 'bg-[#F4EBFF]/70 dark:bg-[#2B1E3E]/70 font-bold text-[#5925DC] dark:text-[#C296FD]'
                              : 'font-medium text-[#1E1A24] dark:text-[#F7EEFC]'
                          }`}
                        >
                          <span className="flex items-center gap-2.5">
                            <span className="w-5 flex items-center justify-center shrink-0">
                              <span
                                className="rounded-full border-[1.7px] border-current block"
                                style={{
                                  width: `${dotSize}px`,
                                  height: `${dotSize}px`,
                                  backgroundColor: isSizeSelected
                                    ? 'rgba(89, 37, 220, 0.22)'
                                    : 'transparent',
                                }}
                              />
                            </span>
                            <span>{preset.label}</span>
                          </span>
                          {isSizeSelected && <Check className="w-3.5 h-3.5 shrink-0" />}
                        </button>
                      );
                    })}
                  </motion.div>
                )}
              </AnimatePresence>
            </div>

            {/* Single Colorful Circle Dropdown Button for Colors */}
            <div ref={colorDropdownRef} className="relative">
              <button
                type="button"
                data-testid="handwriting-color-dropdown-btn"
                aria-label="Choose ink color"
                aria-haspopup="menu"
                aria-expanded={showColorMenu}
                title="Ink Color"
                onClick={() => {
                  setShowEraserMenu(false);
                  setShowWidthMenu(false);
                  setShowPaperMenu(false);
                  setShowColorMenu((prev) => !prev);
                }}
                className="w-8 h-8 rounded-full p-[2.5px] flex items-center justify-center transition-transform hover:scale-105 active:scale-95 cursor-pointer shadow-xs"
                style={{
                  background:
                    'conic-gradient(#ef4444, #f59e0b, #10b981, #3b82f6, #8b5cf6, #ec4899, #ef4444)',
                }}
              >
                <span className="w-full h-full rounded-full bg-white dark:bg-[#1B1524] p-[1.5px] flex items-center justify-center">
                  <span
                    className="w-full h-full rounded-full block"
                    style={{ backgroundColor: argbToCssHex(selectedColorArgb) }}
                  />
                </span>
              </button>

              <AnimatePresence>
                {showColorMenu && (
                  <motion.div
                    role="menu"
                    data-testid="handwriting-color-menu"
                    initial={{ opacity: 0, scale: 0.9, y: -6 }}
                    animate={{ opacity: 1, scale: 1, y: 0 }}
                    exit={{ opacity: 0, scale: 0.94, y: -4 }}
                    transition={{ duration: 0.17, ease: [0.22, 1, 0.36, 1] }}
                    style={{ transformOrigin: 'top left' }}
                    className="absolute left-0 top-10 z-50 min-w-[164px] rounded-xl bg-white dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742] shadow-xl py-1"
                  >
                    {HANDWRITING_INK_PALETTE.map((swatch, idx) => {
                      const isSelected = selectedColorArgb === swatch.argb;
                      return (
                        <button
                          key={swatch.label}
                          type="button"
                          role="menuitem"
                          data-testid={`handwriting-color-${idx}`}
                          onClick={() => {
                            setIsPanMode(false);
                            onSelectColor(swatch.argb);
                            onSelectTool('PEN');
                            setShowColorMenu(false);
                          }}
                          className={`w-full px-3 py-2 text-left text-xs flex items-center justify-between gap-2.5 transition-colors cursor-pointer hover:bg-[#F4EBFF] dark:hover:bg-[#2B1E3E] ${
                            isSelected
                              ? 'bg-[#F4EBFF]/70 dark:bg-[#2B1E3E]/70 font-bold text-[#5925DC] dark:text-[#C296FD]'
                              : 'font-medium text-[#1E1A24] dark:text-[#F7EEFC]'
                          }`}
                        >
                          <span className="flex items-center gap-2.5">
                            <span
                              className={`w-4 h-4 rounded-full shrink-0 border ${
                                isSelected
                                  ? 'border-[#5925DC] dark:border-[#C296FD] ring-1 ring-[#5925DC]/40'
                                  : 'border-black/20 dark:border-white/20'
                              }`}
                              style={{ backgroundColor: swatch.hex }}
                            />
                            <span>{swatch.label}</span>
                          </span>
                          {isSelected && <Check className="w-3.5 h-3.5 shrink-0" />}
                        </button>
                      );
                    })}
                  </motion.div>
                )}
              </AnimatePresence>
            </div>

            {/* Single Circle Dropdown Button for Brush Sizes */}
            <div ref={widthDropdownRef} className="relative">
              <button
                type="button"
                data-testid="handwriting-width-dropdown-btn"
                aria-label="Choose brush size"
                aria-haspopup="menu"
                aria-expanded={showWidthMenu}
                title="Brush Size"
                onClick={() => {
                  setShowEraserMenu(false);
                  setShowColorMenu(false);
                  setShowPaperMenu(false);
                  setShowWidthMenu((prev) => !prev);
                }}
                className={`w-8 h-8 rounded-full flex items-center justify-center border backdrop-blur-sm shadow-xs transition-all cursor-pointer active:scale-95 ${
                  selectedTool === 'PEN' || showWidthMenu
                    ? 'bg-white/95 dark:bg-[#1B1524]/95 border-[#5925DC] dark:border-[#9D5AF5]'
                    : 'bg-white/92 dark:bg-[#1B1524]/92 border-[#EADBFC] dark:border-[#322742]'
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
                    role="menu"
                    data-testid="handwriting-width-menu"
                    initial={{ opacity: 0, scale: 0.9, y: -6 }}
                    animate={{ opacity: 1, scale: 1, y: 0 }}
                    exit={{ opacity: 0, scale: 0.94, y: -4 }}
                    transition={{ duration: 0.17, ease: [0.22, 1, 0.36, 1] }}
                    style={{ transformOrigin: 'top left' }}
                    className="absolute left-0 top-10 z-50 min-w-[116px] rounded-xl bg-white dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742] shadow-xl py-1"
                  >
                    {HANDWRITING_WIDTH_PRESETS.map((preset) => {
                      const isSelected = Math.abs(selectedWidthPx - preset.widthPx) < 0.2;
                      const strokePreviewPx = Math.min(9.5, Math.max(1.8, preset.widthPx * 0.78));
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
                            onSelectTool('PEN');
                            setShowWidthMenu(false);
                          }}
                          className={`w-full px-2.5 py-2 flex items-center justify-between gap-2 transition-colors cursor-pointer hover:bg-[#F4EBFF] dark:hover:bg-[#2B1E3E] ${
                            isSelected ? 'bg-[#F4EBFF]/70 dark:bg-[#2B1E3E]/70 text-[#5925DC] dark:text-[#C296FD]' : ''
                          }`}
                        >
                          <svg
                            width="64"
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
                              strokeLinecap="round"
                              strokeLinejoin="round"
                            />
                          </svg>
                          {isSelected && <Check className="w-3.5 h-3.5 shrink-0 text-[#5925DC] dark:text-[#C296FD]" />}
                        </button>
                      );
                    })}
                  </motion.div>
                )}
              </AnimatePresence>
            </div>
          </div>

          {/* Paper Style Dropdown Selector (Blank, Ruled, Grid) */}
          <div ref={paperDropdownRef} className="pointer-events-auto relative">
            <button
              type="button"
              data-testid="handwriting-paper-dropdown-btn"
              aria-label="Choose paper style"
              aria-haspopup="menu"
              aria-expanded={showPaperMenu}
              title="Paper Style"
              onClick={() => {
                setShowEraserMenu(false);
                setShowColorMenu(false);
                setShowWidthMenu(false);
                setShowPaperMenu((prev) => !prev);
              }}
              className={`h-8 px-2.5 rounded-full text-[11px] font-semibold flex items-center gap-1.5 border backdrop-blur-sm shadow-xs transition-all cursor-pointer active:scale-95 ${
                showPaperMenu
                  ? 'bg-[#F4EBFF]/95 dark:bg-[#2B1E3E]/95 border-[#5925DC] dark:border-[#9D5AF5] text-[#5925DC] dark:text-[#C296FD]'
                  : 'bg-white/92 dark:bg-[#1B1524]/92 border-[#EADBFC] dark:border-[#322742] text-[#484455] dark:text-[#A39BAC]'
              }`}
            >
              {background === 'BLANK' ? (
                <File className="w-3.5 h-3.5 shrink-0" />
              ) : background === 'RULED' ? (
                <AlignJustify className="w-3.5 h-3.5 shrink-0" />
              ) : (
                <Grid3x3 className="w-3.5 h-3.5 shrink-0" />
              )}
              <span>
                {background === 'BLANK' ? 'Blank' : background === 'RULED' ? 'Ruled' : 'Grid'}
              </span>
              <ChevronDown
                className={`w-3.5 h-3.5 shrink-0 transition-transform duration-200 ${
                  showPaperMenu ? 'rotate-180' : ''
                }`}
              />
            </button>

            <AnimatePresence>
              {showPaperMenu && (
                <motion.div
                  role="menu"
                  data-testid="handwriting-paper-menu"
                  initial={{ opacity: 0, scale: 0.9, y: -6 }}
                  animate={{ opacity: 1, scale: 1, y: 0 }}
                  exit={{ opacity: 0, scale: 0.94, y: -4 }}
                  transition={{ duration: 0.17, ease: [0.22, 1, 0.36, 1] }}
                  style={{ transformOrigin: 'top right' }}
                  className="absolute right-0 top-10 z-50 min-w-[136px] rounded-xl bg-white dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742] shadow-xl py-1"
                >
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
                        className={`w-full px-3 py-2 text-left text-xs flex items-center justify-between gap-2.5 transition-colors cursor-pointer hover:bg-[#F4EBFF] dark:hover:bg-[#2B1E3E] ${
                          isSelected
                            ? 'bg-[#F4EBFF]/70 dark:bg-[#2B1E3E]/70 font-bold text-[#5925DC] dark:text-[#C296FD]'
                            : 'font-medium text-[#1E1A24] dark:text-[#F7EEFC]'
                        }`}
                      >
                        <span className="flex items-center gap-2.5">
                          {bg === 'BLANK' ? (
                            <File className="w-3.5 h-3.5 shrink-0" />
                          ) : bg === 'RULED' ? (
                            <AlignJustify className="w-3.5 h-3.5 shrink-0" />
                          ) : (
                            <Grid3x3 className="w-3.5 h-3.5 shrink-0" />
                          )}
                          <span>{label}</span>
                        </span>
                        {isSelected && <Check className="w-3.5 h-3.5 shrink-0" />}
                      </button>
                    );
                  })}
                </motion.div>
              )}
            </AnimatePresence>
          </div>
        </div>
      )}

      {/* Paper Canvas Sheet */}
      <div
        ref={containerRef}
        className={
          isMaximizedEdgeToEdge
            ? 'relative w-full h-full overflow-hidden'
            : 'relative w-full rounded-2xl overflow-hidden border border-[#E6DDF5] dark:border-[#3A2D4F] shadow-[0_10px_30px_rgba(30,26,36,0.08)]'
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
              : selectedTool === 'ERASER'
              ? 'crosshair'
              : 'crosshair',
          }}
          className="block select-none"
        />

        <div
          data-testid="handwriting-zoom-controls"
          className="absolute bottom-2.5 left-3 flex items-center gap-0.5 rounded-xl bg-white/95 dark:bg-[#1B1524]/95 border border-[#EADBFC] dark:border-[#322742] px-1 py-0.5 shadow-sm"
        >
          <button
            type="button"
            data-testid="handwriting-pan-btn"
            aria-label={isPanMode ? 'Exit pan canvas' : 'Pan canvas'}
            aria-pressed={isPanMode}
            title="Pan canvas"
            onClick={() => setIsPanMode((prev) => !prev)}
            className={`w-6.5 h-6.5 rounded-lg flex items-center justify-center transition-colors cursor-pointer ${
              isPanMode
                ? 'bg-[#5925DC] text-white'
                : 'text-[#484455] dark:text-[#A39BAC] hover:bg-[#F4EBFF] dark:hover:bg-[#2B1E3E]'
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
            className="w-6.5 h-6.5 rounded-lg flex items-center justify-center text-[#484455] dark:text-[#A39BAC] hover:bg-[#F4EBFF] dark:hover:bg-[#2B1E3E] disabled:opacity-35 disabled:cursor-not-allowed cursor-pointer"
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
            className="h-6.5 px-1.5 rounded-lg text-[10.5px] font-bold tabular-nums text-[#5925DC] dark:text-[#C296FD] hover:bg-[#F4EBFF] dark:hover:bg-[#2B1E3E] cursor-pointer"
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
            className="w-6.5 h-6.5 rounded-lg flex items-center justify-center text-[#484455] dark:text-[#A39BAC] hover:bg-[#F4EBFF] dark:hover:bg-[#2B1E3E] disabled:opacity-35 disabled:cursor-not-allowed cursor-pointer"
          >
            <Plus className="w-3.5 h-3.5" />
          </button>
        </div>

        {!isMaximizedEdgeToEdge && (
          <div className="pointer-events-none absolute bottom-2.5 right-3 flex items-center gap-2">
            <span className="px-2 py-0.5 rounded-md bg-white/85 dark:bg-[#1B1524]/85 border border-[#EADBFC] dark:border-[#322742] text-[10px] font-semibold text-[#5925DC] dark:text-[#C296FD] shadow-2xs">
              Finger &amp; Stylus Ink • {visibleStrokes.length} stroke{visibleStrokes.length === 1 ? '' : 's'}
            </span>
          </div>
        )}
      </div>
    </div>
  );
};
