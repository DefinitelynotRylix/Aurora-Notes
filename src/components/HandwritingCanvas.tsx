import React, { useEffect, useMemo, useRef, useState, useCallback } from 'react';
import { PenTool, Eraser, Check } from 'lucide-react';
import {
  InkPoint,
  PageBackground,
  StrokeTool,
  SerializedInkStroke,
} from '../types';
import {
  HANDWRITING_ERASER_PRESETS,
  HANDWRITING_INK_PALETTE,
  HANDWRITING_WIDTH_PRESETS,
  argbToCssHex,
  buildCatmullRomRenderSamples,
  decodeBase64ToUint8Array,
  decodeInkPointsBlob,
  encodeInkPointsBlob,
  encodeUint8ArrayToBase64,
  eraseStrokesInCircle,
  resolveCanvasPointerAction,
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
  background: PageBackground
): void {
  ctx.fillStyle = PAPER_BG_COLOR;
  ctx.fillRect(0, 0, widthPx, heightPx);

  // Subtle paper texture specks
  ctx.fillStyle = 'rgba(30, 26, 36, 0.018)';
  const grainStep = Math.max(16, Math.round(widthPx / 38));
  for (let gx = grainStep / 2; gx < widthPx; gx += grainStep) {
    for (let gy = grainStep / 2; gy < heightPx; gy += grainStep) {
      if (((Math.round(gx) * 31 + Math.round(gy) * 17) & 3) === 0) {
        ctx.fillRect(gx, gy, 1.1, 1.1);
      }
    }
  }

  if (background === 'RULED') {
    const lineSpacing = Math.max(22, widthPx * 0.048);
    const topMargin = lineSpacing * 1.6;
    ctx.strokeStyle = PAPER_LINE_COLOR;
    ctx.lineWidth = Math.max(1, widthPx / 760);
    for (let y = topMargin; y < heightPx - 8; y += lineSpacing) {
      ctx.beginPath();
      ctx.moveTo(0, y);
      ctx.lineTo(widthPx, y);
      ctx.stroke();
    }
    const marginX = Math.max(28, widthPx * 0.095);
    ctx.strokeStyle = PAPER_MARGIN_COLOR;
    ctx.lineWidth = Math.max(1.2, widthPx / 620);
    ctx.beginPath();
    ctx.moveTo(marginX, 0);
    ctx.lineTo(marginX, heightPx);
    ctx.stroke();
  } else if (background === 'GRID') {
    const gridSpacing = Math.max(18, widthPx * 0.038);
    ctx.strokeStyle = PAPER_GRID_COLOR;
    ctx.lineWidth = Math.max(0.9, widthPx / 800);
    for (let x = gridSpacing; x < widthPx; x += gridSpacing) {
      ctx.beginPath();
      ctx.moveTo(x, 0);
      ctx.lineTo(x, heightPx);
      ctx.stroke();
    }
    for (let y = gridSpacing; y < heightPx; y += gridSpacing) {
      ctx.beginPath();
      ctx.moveTo(0, y);
      ctx.lineTo(widthPx, y);
      ctx.stroke();
    }
  }
}

function drawDecodedStroke(
  ctx: CanvasRenderingContext2D,
  points: ReadonlyArray<InkPoint>,
  colorArgb: number,
  baseWidthPx: number,
  widthPx: number
): void {
  if (points.length === 0) return;
  const widthScale = widthPx / 720;
  const scaledBase = Math.max(1.0, baseWidthPx * Math.max(0.32, widthScale));
  const samples = buildCatmullRomRenderSamples(points, widthPx, scaledBase, 4);
  if (samples.length === 0) return;

  const strokeColor = argbToCssHex(colorArgb);
  ctx.fillStyle = strokeColor;
  ctx.strokeStyle = strokeColor;
  ctx.lineCap = 'round';
  ctx.lineJoin = 'round';

  if (samples.length === 1) {
    const s = samples[0];
    ctx.beginPath();
    ctx.arc(s.xPx, s.yPx, Math.max(0.75, s.widthPx * 0.5), 0, Math.PI * 2);
    ctx.fill();
    return;
  }

  for (let i = 0; i < samples.length - 1; i++) {
    const a = samples[i];
    const b = samples[i + 1];
    ctx.lineWidth = Math.max(0.8, (a.widthPx + b.widthPx) * 0.5);
    ctx.beginPath();
    ctx.moveTo(a.xPx, a.yPx);
    ctx.lineTo(b.xPx, b.yPx);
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
  } = params;

  drawPaperSurface(ctx, widthPx, heightPx, background);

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
    drawDecodedStroke(ctx, pts, stroke.colorArgb, stroke.baseWidthPx, widthPx);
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
      drawDecodedStroke(ctx, item.points, item.stroke.colorArgb, item.stroke.baseWidthPx, widthPx);
    }
  }

  if (
    inProgressPoints &&
    inProgressPoints.length > 0 &&
    typeof inProgressColorArgb === 'number' &&
    typeof inProgressWidthPx === 'number'
  ) {
    drawDecodedStroke(ctx, inProgressPoints, inProgressColorArgb, inProgressWidthPx, widthPx);
  }

  if (eraserCursor) {
    const cx = eraserCursor.xNorm * widthPx;
    const cy = eraserCursor.yNorm * widthPx;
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
  const colorDropdownRef = useRef<HTMLDivElement | null>(null);
  const widthDropdownRef = useRef<HTMLDivElement | null>(null);
  const [showColorMenu, setShowColorMenu] = useState(false);
  const [showWidthMenu, setShowWidthMenu] = useState(false);
  const [canvasCssSize, setCanvasCssSize] = useState<{ width: number; height: number }>({
    width: 720,
    height: 620,
  });
  const [palmRejectedCount, setPalmRejectedCount] = useState(0);

  useEffect(() => {
    if (!showColorMenu && !showWidthMenu) return;
    const handleOutside = (ev: MouseEvent) => {
      const target = ev.target as Node | null;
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
    };
    const handleEscape = (ev: KeyboardEvent) => {
      if (ev.key === 'Escape') {
        setShowColorMenu(false);
        setShowWidthMenu(false);
      }
    };
    document.addEventListener('mousedown', handleOutside);
    document.addEventListener('keydown', handleEscape);
    return () => {
      document.removeEventListener('mousedown', handleOutside);
      document.removeEventListener('keydown', handleEscape);
    };
  }, [showColorMenu, showWidthMenu]);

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
      const height = Math.max(460, Math.round(width * 0.92));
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
  }, []);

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
      strokes: pageStrokes,
      decodedPointsCache: decodedCacheRef.current,
      pendingStrokesMap: pendingCommittedRef.current,
      skipStrokeId: activeModeRef.current === 'PEN' ? activeStrokeIdRef.current : null,
      inProgressPoints:
        activeModeRef.current === 'PEN' ? activePointsRef.current : undefined,
      inProgressColorArgb: selectedColorArgb,
      inProgressWidthPx: selectedWidthPx,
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
      x: localX / w,
      y: localY / w,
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
    const eraserRadiusNorm = selectedEraserRadiusPx / canvasW;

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
    const ptType = resolveEffectivePointerType(e);
    if (ptType === 'pen' || ptType === 'eraser') {
      isStylusInRangeRef.current = true;
    }

    if (activePointerIdRef.current !== e.pointerId || !activeModeRef.current) {
      // Hover preview circle for mouse/pen when ERASER tool is selected
      if (selectedTool === 'ERASER' && activePointerIdRef.current === null) {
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
      className="flex flex-col gap-3 w-full"
    >
      {/* Pen Palette, 3-Size Circular Eraser & Paper Controls */}
      {!isReadOnly && !isFullscreenFocus && (
        <div
          data-testid="handwriting-palette-bar"
          className="rounded-2xl bg-white/95 dark:bg-[#1B1524]/95 border border-[#EADBFC] dark:border-[#322742] px-2.5 py-2 shadow-sm flex flex-wrap items-center justify-between gap-2"
        >
          {/* Tool Selector (Pen vs Circular Area Eraser + 3 Size Circles) */}
          <div className="flex flex-wrap items-center gap-1">
            <button
              type="button"
              data-testid="handwriting-tool-pen"
              onClick={() => onSelectTool('PEN')}
              aria-pressed={selectedTool === 'PEN'}
              className={`h-7.5 px-2 rounded-lg text-[11px] font-semibold flex items-center gap-1 border transition-all cursor-pointer ${
                selectedTool === 'PEN'
                  ? 'bg-[#F4EBFF] dark:bg-[#2B1E3E] border-[#5925DC] dark:border-[#9D5AF5] text-[#5925DC] dark:text-[#C296FD]'
                  : 'bg-[#FAF8FB] dark:bg-[#120E17] border-[#EADBFC] dark:border-[#322742] text-[#484455] dark:text-[#A39BAC]'
              }`}
            >
              <PenTool className="w-3 h-3" />
              <span>Pen</span>
            </button>

            <button
              type="button"
              data-testid="handwriting-tool-eraser"
              onClick={() => onSelectTool('ERASER')}
              aria-pressed={selectedTool === 'ERASER'}
              className={`h-7.5 px-2 rounded-lg text-[11px] font-semibold flex items-center gap-1 border transition-all cursor-pointer ${
                selectedTool === 'ERASER'
                  ? 'bg-[#F4EBFF] dark:bg-[#2B1E3E] border-[#5925DC] dark:border-[#9D5AF5] text-[#5925DC] dark:text-[#C296FD]'
                  : 'bg-[#FAF8FB] dark:bg-[#120E17] border-[#EADBFC] dark:border-[#322742] text-[#484455] dark:text-[#A39BAC]'
              }`}
            >
              <Eraser className="w-3 h-3" />
              <span>Eraser</span>
            </button>

            {selectedTool === 'ERASER' && (
              <div
                data-testid="handwriting-eraser-sizes"
                className="flex items-center gap-1 pl-0.5"
              >
                {HANDWRITING_ERASER_PRESETS.map((preset, idx) => {
                  const isSizeSelected = Math.abs(selectedEraserRadiusPx - preset.radiusPx) < 1;
                  const dotSize = idx === 0 ? 8 : idx === 1 ? 13 : 18;
                  return (
                    <button
                      key={preset.label}
                      type="button"
                      data-testid={`handwriting-eraser-size-${preset.label}`}
                      onClick={() => {
                        onSelectEraserRadius(preset.radiusPx);
                        onSelectTool('ERASER');
                      }}
                      aria-label={`${preset.label} eraser circle`}
                      aria-pressed={isSizeSelected}
                      title={`${preset.label} circular eraser`}
                      className={`h-7.5 px-2 rounded-lg text-[10.5px] font-semibold flex items-center gap-1.5 border transition-all cursor-pointer ${
                        isSizeSelected
                          ? 'bg-[#F4EBFF] dark:bg-[#2B1E3E] border-[#5925DC] dark:border-[#9D5AF5] text-[#5925DC] dark:text-[#C296FD]'
                          : 'bg-[#FAF8FB] dark:bg-[#120E17] border-[#EADBFC] dark:border-[#322742] text-[#484455] dark:text-[#A39BAC]'
                      }`}
                    >
                      <span
                        className="rounded-full border-[1.6px] border-current shrink-0"
                        style={{
                          width: `${dotSize}px`,
                          height: `${dotSize}px`,
                          backgroundColor: isSizeSelected ? 'rgba(89, 37, 220, 0.2)' : 'transparent',
                        }}
                      />
                      <span>{preset.label}</span>
                    </button>
                  );
                })}
              </div>
            )}
          </div>

          {/* Compact Ink Color Circle Dropdown + Brush Size Circle Dropdown */}
          <div className="flex items-center gap-2">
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
                  setShowWidthMenu(false);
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

              {showColorMenu && (
                <div
                  role="menu"
                  data-testid="handwriting-color-menu"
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
                          onSelectColor(swatch.argb);
                          onSelectTool('PEN');
                          setShowColorMenu(false);
                        }}
                        className={`w-full px-3 py-2 text-left text-xs flex items-center justify-between gap-2.5 transition-colors cursor-pointer hover:bg-[#F4EBFF] dark:hover:bg-[#2B1E3E] ${
                          isSelected
                            ? 'font-bold text-[#5925DC] dark:text-[#C296FD]'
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
                </div>
              )}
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
                  setShowColorMenu(false);
                  setShowWidthMenu((prev) => !prev);
                }}
                className={`w-8 h-8 rounded-full flex items-center justify-center border transition-all cursor-pointer active:scale-95 ${
                  selectedTool === 'PEN' || showWidthMenu
                    ? 'bg-[#F4EBFF] dark:bg-[#2B1E3E] border-[#5925DC] dark:border-[#9D5AF5] shadow-xs'
                    : 'bg-[#FAF8FB] dark:bg-[#120E17] border-[#EADBFC] dark:border-[#322742]'
                }`}
              >
                <span
                  className="rounded-full block"
                  style={{
                    width: `${Math.min(15, Math.max(4, Math.round(selectedWidthPx * 1.15)))}px`,
                    height: `${Math.min(15, Math.max(4, Math.round(selectedWidthPx * 1.15)))}px`,
                    backgroundColor: argbToCssHex(selectedColorArgb),
                  }}
                />
              </button>

              {showWidthMenu && (
                <div
                  role="menu"
                  data-testid="handwriting-width-menu"
                  className="absolute left-0 top-10 z-50 min-w-[148px] rounded-xl bg-white dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742] shadow-xl py-1"
                >
                  {HANDWRITING_WIDTH_PRESETS.map((preset) => {
                    const isSelected = Math.abs(selectedWidthPx - preset.widthPx) < 0.2;
                    const dotPx = Math.min(15, Math.max(4, Math.round(preset.widthPx * 1.15)));
                    return (
                      <button
                        key={preset.label}
                        type="button"
                        role="menuitem"
                        data-testid={`handwriting-width-${preset.label}`}
                        onClick={() => {
                          onSelectWidth(preset.widthPx);
                          onSelectTool('PEN');
                          setShowWidthMenu(false);
                        }}
                        className={`w-full px-3 py-2 text-left text-xs flex items-center justify-between gap-2.5 transition-colors cursor-pointer hover:bg-[#F4EBFF] dark:hover:bg-[#2B1E3E] ${
                          isSelected
                            ? 'font-bold text-[#5925DC] dark:text-[#C296FD]'
                            : 'font-medium text-[#1E1A24] dark:text-[#F7EEFC]'
                        }`}
                      >
                        <span className="flex items-center gap-2.5">
                          <span className="w-5 h-5 flex items-center justify-center shrink-0">
                            <span
                              className="rounded-full block"
                              style={{
                                width: `${dotPx}px`,
                                height: `${dotPx}px`,
                                backgroundColor: isSelected
                                  ? '#5925DC'
                                  : argbToCssHex(selectedColorArgb),
                              }}
                            />
                          </span>
                          <span>{preset.label}</span>
                        </span>
                        {isSelected && <Check className="w-3.5 h-3.5 shrink-0" />}
                      </button>
                    );
                  })}
                </div>
              )}
            </div>
          </div>

          {/* Paper Style Selector (Blank, Ruled, Grid only — no duplicate fullscreen button here) */}
          <div className="flex items-center p-0.5 rounded-xl bg-[#FAF8FB] dark:bg-[#120E17] border border-[#EADBFC] dark:border-[#322742]">
            {(['BLANK', 'RULED', 'GRID'] as PageBackground[]).map((bg) => (
              <button
                key={bg}
                type="button"
                data-testid={`handwriting-bg-${bg}`}
                onClick={() => onChangeBackground(bg)}
                className={`h-6.5 px-2 rounded-lg text-[10.5px] font-semibold transition-all cursor-pointer ${
                  background === bg
                    ? 'bg-[#F4EBFF] dark:bg-[#2B1E3E] text-[#5925DC] dark:text-[#C296FD] border border-[#D6BBFB] dark:border-[#7D49D4]'
                    : 'text-[#484455] dark:text-[#A39BAC]'
                }`}
              >
                {bg === 'BLANK' ? 'Blank' : bg === 'RULED' ? 'Ruled' : 'Grid'}
              </button>
            ))}
          </div>
        </div>
      )}

      {/* Paper Canvas Sheet */}
      <div
        ref={containerRef}
        className="relative w-full rounded-2xl overflow-hidden border border-[#E6DDF5] dark:border-[#3A2D4F] shadow-[0_10px_30px_rgba(30,26,36,0.08)]"
      >
        <canvas
          ref={canvasRef}
          data-testid="handwriting-canvas"
          data-background={background}
          data-stroke-count={visibleStrokes.length}
          data-eraser-radius={selectedEraserRadiusPx}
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
              : selectedTool === 'ERASER'
              ? 'crosshair'
              : 'crosshair',
          }}
          className="block select-none"
        />

        <div className="pointer-events-none absolute bottom-2.5 right-3 flex items-center gap-2">
          <span className="px-2 py-0.5 rounded-md bg-white/85 border border-[#EADBFC] text-[10px] font-semibold text-[#5925DC] shadow-2xs">
            Finger &amp; Stylus Ink • {visibleStrokes.length} stroke{visibleStrokes.length === 1 ? '' : 's'}
          </span>
        </div>
      </div>
    </div>
  );
};
