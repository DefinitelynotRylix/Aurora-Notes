import test from 'node:test';
import assert from 'node:assert/strict';
import {
  HANDWRITING_ERASER_PRESETS,
  INK_BLOB_FLAG_HAS_TILT_ORIENTATION,
  INK_BLOB_VERSION,
  applyStrokeReplacement,
  argbToCssHex,
  buildCatmullRomRenderSamples,
  clipPolylineOutsideCircle,
  computeDynamicStrokeWidthPx,
  computeInkPointsBounds,
  computeSmoothedPointVelocities,
  decodeBase64ToUint8Array,
  decodeInkPointsBlob,
  encodeInkPointsBlob,
  encodeUint8ArrayToBase64,
  eraseStrokesInCircle,
  findStrokesHitByEraser,
  getAllowedShareFormats,
  getPaintbrushToggleState,
  isStrokeBoundsVisible,
  quantizeStrokeWidthPx,
  resolveCanvasPointerAction,
  resolveNoteTypeOnSave,
  setStrokesErasedState,
  type InkPoint,
  type StrokeTool,
} from './handwriting';

test('getPaintbrushToggleState is visible and enabled on both phones and tablets unless read-only', () => {
  assert.deepEqual(
    getPaintbrushToggleState({
      windowWidthDpOrPx: 390,
      isStylusAvailable: false,
      isReadOnly: false,
    }),
    { visible: true, enabled: true, showHintState: false }
  );

  assert.deepEqual(
    getPaintbrushToggleState({
      windowWidthDpOrPx: 600,
      isStylusAvailable: false,
      isReadOnly: false,
    }),
    { visible: true, enabled: true, showHintState: false }
  );

  assert.deepEqual(
    getPaintbrushToggleState({
      windowWidthDpOrPx: 1024,
      isStylusAvailable: true,
      isReadOnly: false,
    }),
    { visible: true, enabled: true, showHintState: false }
  );

  assert.deepEqual(
    getPaintbrushToggleState({
      windowWidthDpOrPx: 1024,
      isStylusAvailable: true,
      isReadOnly: true,
    }),
    { visible: false, enabled: false, showHintState: false }
  );
});

test('resolveCanvasPointerAction accepts human fingers, stylus, mouse, and rejects touch only when physical stylus is active', () => {
  // Human finger touch accepted when no stylus is actively hovering/in-range
  assert.deepEqual(
    resolveCanvasPointerAction({
      pointerType: 'touch',
      isStylusInRange: false,
      selectedTool: 'PEN',
    }),
    { accepted: true, effectiveTool: 'PEN', palmRejected: false }
  );

  // Human finger touch also works in ERASER mode
  assert.deepEqual(
    resolveCanvasPointerAction({
      pointerType: 'touch',
      isStylusInRange: false,
      selectedTool: 'ERASER',
    }),
    { accepted: true, effectiveTool: 'ERASER', palmRejected: false }
  );

  // Touch rejected as palm rest ONLY while physical stylus is in range
  assert.deepEqual(
    resolveCanvasPointerAction({
      pointerType: 'touch',
      isStylusInRange: true,
      selectedTool: 'PEN',
    }),
    { accepted: false, effectiveTool: null, palmRejected: true }
  );

  // Hardware eraser overrides PEN tool selection
  assert.deepEqual(
    resolveCanvasPointerAction({
      pointerType: 'eraser',
      isStylusInRange: true,
      selectedTool: 'PEN',
    }),
    { accepted: true, effectiveTool: 'ERASER', palmRejected: false }
  );

  // Stylus pen honors active tool (PEN or manual ERASER)
  assert.deepEqual(
    resolveCanvasPointerAction({
      pointerType: 'pen',
      isStylusInRange: true,
      selectedTool: 'ERASER',
    }),
    { accepted: true, effectiveTool: 'ERASER', palmRejected: false }
  );
});

test('circular area eraser provides 3 ascending size presets and splits partial strokes cleanly with undo/redo', () => {
  assert.equal(HANDWRITING_ERASER_PRESETS.length, 3);
  assert.deepEqual(
    HANDWRITING_ERASER_PRESETS.map((p) => p.label),
    ['Small', 'Medium', 'Large']
  );
  assert.ok(
    HANDWRITING_ERASER_PRESETS[0].radiusPx < HANDWRITING_ERASER_PRESETS[1].radiusPx &&
      HANDWRITING_ERASER_PRESETS[1].radiusPx < HANDWRITING_ERASER_PRESETS[2].radiusPx
  );

  // 2-point horizontal stroke split cleanly right through its center by a circle
  const linePts: InkPoint[] = [
    { x: 0.1, y: 0.5, t: 0, pressure: 0.6 },
    { x: 0.9, y: 0.5, t: 50, pressure: 0.6 },
  ];
  const smallClip = clipPolylineOutsideCircle(linePts, 0.5, 0.5, 0.05);
  assert.equal(smallClip.length, 2);
  assert.ok(Math.abs(smallClip[0][0].x - 0.1) < 1e-5);
  assert.ok(Math.abs(smallClip[0][1].x - 0.45) < 1e-5);
  assert.ok(Math.abs(smallClip[1][0].x - 0.55) < 1e-5);
  assert.ok(Math.abs(smallClip[1][1].x - 0.9) < 1e-5);

  const largeClip = clipPolylineOutsideCircle(linePts, 0.5, 0.5, 0.2);
  assert.equal(largeClip.length, 2);
  // Larger circle leaves smaller outside remnants
  assert.ok(largeClip[0][1].x < smallClip[0][1].x);
  assert.ok(largeClip[1][0].x > smallClip[1][0].x);

  // Full swept erase across one stroke leaves untouched second stroke intact and supports Undo/Redo
  let seq = 0;
  const stroke1 = {
    id: 'orig-1',
    pageId: 'p1',
    zOrder: 3,
    tool: 'PEN' as StrokeTool,
    colorArgb: 0xff5925dc | 0,
    baseWidthPx: 4,
    isErased: false,
    points: linePts,
  };
  const stroke2 = {
    id: 'orig-2',
    pageId: 'p1',
    zOrder: 4,
    tool: 'PEN' as StrokeTool,
    colorArgb: 0xff1e1a24 | 0,
    baseWidthPx: 4,
    isErased: false,
    points: [
      { x: 0.1, y: 0.15, t: 0, pressure: 0.5 },
      { x: 0.4, y: 0.15, t: 20, pressure: 0.5 },
    ],
  };

  const result = eraseStrokesInCircle({
    strokes: [stroke1, stroke2],
    fromXNorm: 0.5,
    fromYNorm: 0.48,
    toXNorm: 0.5,
    toYNorm: 0.52,
    eraserRadiusNorm: 0.05,
    canvasWidthPx: 800,
    createStrokeId: () => `split-${++seq}`,
  });

  assert.deepEqual(result.removedIds, ['orig-1']);
  assert.equal(result.addedStrokes.length, 2);
  assert.equal(result.addedStrokes[0].zOrder, 3);
  assert.equal(result.addedStrokes[0].colorArgb, stroke1.colorArgb);

  const afterSplit = applyStrokeReplacement(
    [stroke1, stroke2],
    result.removedIds,
    result.addedStrokes
  );
  assert.equal(afterSplit.find((s) => s.id === 'orig-1')?.isErased, true);
  assert.equal(afterSplit.find((s) => s.id === 'orig-2')?.isErased, false);
  assert.equal(afterSplit.filter((s) => !s.isErased).length, 3);

  // Undo restores orig-1 and hides split halves
  const afterUndo = applyStrokeReplacement(
    afterSplit,
    [],
    [stroke1],
    result.addedStrokes.map((s) => s.id)
  );
  assert.equal(afterUndo.find((s) => s.id === 'orig-1')?.isErased, false);
  assert.equal(afterUndo.filter((s) => !s.isErased).length, 2);

  // Redo re-hides orig-1 and restores split halves
  const afterRedo = applyStrokeReplacement(
    afterUndo,
    result.removedIds,
    result.addedStrokes
  );
  assert.equal(afterRedo.find((s) => s.id === 'orig-1')?.isErased, true);
  assert.equal(afterRedo.filter((s) => !s.isErased).length, 3);
});

test('encodeInkPointsBlob and decodeInkPointsBlob pack and unpack binary buffers cleanly', () => {
  const basicPoints: InkPoint[] = [
    { x: 0.125, y: 0.25, t: 0, pressure: 0.4 },
    { x: 0.5, y: 0.75, t: 18.5, pressure: 0.85 },
  ];
  const basicBlob = encodeInkPointsBlob(basicPoints);
  assert.equal(basicBlob[0], INK_BLOB_VERSION);
  assert.equal(basicBlob[1], 0);
  // 6 header bytes + 2 * 16 bytes
  assert.equal(basicBlob.byteLength, 38);

  const decodedBasic = decodeInkPointsBlob(basicBlob);
  assert.equal(decodedBasic.length, 2);
  assert.ok(Math.abs(decodedBasic[0].x - 0.125) < 1e-5);
  assert.ok(Math.abs(decodedBasic[1].t - 18.5) < 1e-4);
  assert.equal(decodedBasic[0].tilt, undefined);

  const fullPoints: InkPoint[] = [
    { x: 0.2, y: 0.3, t: 4, pressure: 0.6, tilt: 0.35, orientation: -1.1 },
    { x: 0.4, y: 0.6, t: 16, pressure: 0.9, tilt: 0.42, orientation: -0.9 },
  ];
  const fullBlob = encodeInkPointsBlob(fullPoints);
  assert.equal(fullBlob[1], INK_BLOB_FLAG_HAS_TILT_ORIENTATION);
  // 6 header bytes + 2 * 24 bytes
  assert.equal(fullBlob.byteLength, 54);

  const b64 = encodeUint8ArrayToBase64(fullBlob);
  const roundTripped = decodeInkPointsBlob(decodeBase64ToUint8Array(b64));
  assert.equal(roundTripped.length, 2);
  assert.ok(Math.abs((roundTripped[1].tilt ?? 0) - 0.42) < 1e-5);
  assert.ok(Math.abs((roundTripped[1].orientation ?? 0) - -0.9) < 1e-5);

  // Corrupt / truncated blobs return empty array safely
  assert.deepEqual(decodeInkPointsBlob(new Uint8Array([99, 0, 0, 0, 0, 1])), []);
  assert.deepEqual(decodeInkPointsBlob(fullBlob.subarray(0, 12)), []);
});

test('render-time smoothing and pressure/velocity width preserve raw points untouched', () => {
  const raw: InkPoint[] = [
    { x: 0.1, y: 0.1, t: 0, pressure: 0.2 },
    { x: 0.3, y: 0.15, t: 20, pressure: 0.6 },
    { x: 0.55, y: 0.35, t: 45, pressure: 0.9 },
    { x: 0.8, y: 0.4, t: 70, pressure: 0.4 },
  ];
  const rawSnapshot = structuredClone(raw);

  const samples = buildCatmullRomRenderSamples(raw, 800, 4.2, 4);
  assert.deepEqual(raw, rawSnapshot);
  // 3 segments -> 1 + 3 * 4 = 13 interpolated samples
  assert.equal(samples.length, 13);

  const slowHeavyWidth = computeDynamicStrokeWidthPx(5, 1.0, 0.05);
  const fastLightWidth = computeDynamicStrokeWidthPx(5, 0.15, 2.5);
  assert.ok(slowHeavyWidth > fastLightWidth);
});

test('stroke-level non-destructive erasing hits intersected strokes and supports undo without mutating zOrder', () => {
  const s1Blob = encodeInkPointsBlob([
    { x: 0.1, y: 0.1, t: 0, pressure: 0.5 },
    { x: 0.4, y: 0.1, t: 20, pressure: 0.5 },
  ]);
  const s2Blob = encodeInkPointsBlob([
    { x: 0.7, y: 0.7, t: 0, pressure: 0.5 },
    { x: 0.9, y: 0.9, t: 20, pressure: 0.5 },
  ]);

  const strokes = [
    { id: 's1', pageId: 'p1', zOrder: 1, tool: 'PEN' as const, colorArgb: 0xff000000, baseWidthPx: 4, isErased: false, points: s1Blob },
    { id: 's2', pageId: 'p1', zOrder: 2, tool: 'PEN' as const, colorArgb: 0xff000000, baseWidthPx: 4, isErased: false, points: s2Blob },
  ];

  const hits = findStrokesHitByEraser({
    strokes,
    xNorm: 0.25,
    yNorm: 0.105,
    eraserRadiusNorm: 0.02,
    canvasWidthPx: 800,
  });
  assert.deepEqual(hits, ['s1']);

  const afterErase = setStrokesErasedState(strokes, hits, true);
  assert.equal(afterErase.length, 2);
  assert.equal(afterErase[0].isErased, true);
  assert.equal(afterErase[0].zOrder, 1);
  assert.equal(afterErase[1].isErased, false);

  // Already-erased strokes aren't re-hit
  assert.deepEqual(
    findStrokesHitByEraser({
      strokes: afterErase,
      xNorm: 0.25,
      yNorm: 0.1,
      eraserRadiusNorm: 0.02,
      canvasWidthPx: 800,
    }),
    []
  );

  // Undo restores exact stroke and zOrder
  const afterUndo = setStrokesErasedState(afterErase, hits, false);
  assert.equal(afterUndo[0].isErased, false);
  assert.equal(afterUndo[0].zOrder, 1);
});

test('share formats restrict HANDWRITING notes strictly to PNG and resolve NoteType accurately', () => {
  assert.deepEqual(getAllowedShareFormats('HANDWRITING'), ['png']);
  assert.deepEqual(getAllowedShareFormats('MIXED'), ['md', 'png']);
  assert.deepEqual(getAllowedShareFormats('TEXT'), ['md', 'png']);
  assert.deepEqual(getAllowedShareFormats(undefined), ['md', 'png']);

  assert.equal(
    resolveNoteTypeOnSave({
      hasTextContent: false,
      hasActiveOrAnyInk: true,
      isCurrentlyHandwritingMode: true,
    }),
    'HANDWRITING'
  );
  assert.equal(
    resolveNoteTypeOnSave({
      hasTextContent: true,
      hasActiveOrAnyInk: true,
      isCurrentlyHandwritingMode: false,
    }),
    'MIXED'
  );
  assert.equal(
    resolveNoteTypeOnSave({
      hasTextContent: true,
      hasActiveOrAnyInk: false,
      isCurrentlyHandwritingMode: false,
    }),
    'TEXT'
  );
  assert.equal(argbToCssHex(0xff5925dc | 0), '#5925dc');
});

import {
  MAX_CANVAS_ZOOM,
  MIN_CANVAS_ZOOM,
  clampCanvasPan,
  clampCanvasZoom,
  computePinchZoomAndPan,
  screenPxToWorldNorm,
  stepCanvasZoom,
} from './handwriting';

test('canvas zoom out/in respects bounds and unlocks larger writing canvas area', () => {
  assert.equal(MIN_CANVAS_ZOOM, 0.4);
  assert.equal(MAX_CANVAS_ZOOM, 2.5);
  assert.equal(clampCanvasZoom(0.1), MIN_CANVAS_ZOOM);
  assert.equal(clampCanvasZoom(5.0), MAX_CANVAS_ZOOM);
  assert.equal(clampCanvasZoom(Number.NaN), 1.0);

  let z = 1.0;
  for (let i = 0; i < 10; i++) {
    z = stepCanvasZoom(z, -1);
  }
  assert.equal(z, MIN_CANVAS_ZOOM);

  // At 0.4x zoom on an 800px screen, the right edge maps to 2.5x reference width
  const rightEdge = screenPxToWorldNorm({
    screenXPx: 800,
    screenYPx: 400,
    viewportWidthPx: 800,
    zoomScale: z,
    panXNorm: 0,
    panYNorm: 0,
  });
  assert.ok(Math.abs(rightEdge.x - 2.5) < 1e-6);

  // Pan clamps smoothly within virtual canvas bounds
  const clampedAtMinZoom = clampCanvasPan({
    panXNorm: 1.0,
    panYNorm: -0.5,
    zoomScale: MIN_CANVAS_ZOOM,
    viewportAspectHeightOverWidth: 1.2,
  });
  assert.equal(clampedAtMinZoom.panXNorm, 0);
  assert.equal(clampedAtMinZoom.panYNorm, 0);

  const clampedAtDefaultZoom = clampCanvasPan({
    panXNorm: 2.2,
    panYNorm: 1.0,
    zoomScale: 1.0,
    viewportAspectHeightOverWidth: 1.0,
  });
  assert.ok(Math.abs(clampedAtDefaultZoom.panXNorm - 1.5) < 1e-6);
  assert.equal(clampedAtDefaultZoom.panYNorm, 1.0);
});

test('computePinchZoomAndPan zooms smoothly anchored on pinch centroid and clamps bounds', () => {
  // Pinch out (zoom in 1.0x -> 1.5x) centered at (400, 300) while panned at (0.3, 0.4)
  const beforeWorld = screenPxToWorldNorm({
    screenXPx: 400,
    screenYPx: 300,
    viewportWidthPx: 800,
    zoomScale: 1.0,
    panXNorm: 0.3,
    panYNorm: 0.4,
  });

  const zoomedIn = computePinchZoomAndPan({
    prevDistPx: 100,
    currDistPx: 150,
    prevMidScreenPx: { x: 400, y: 300 },
    currMidScreenPx: { x: 400, y: 300 },
    currentZoom: 1.0,
    currentPanXNorm: 0.3,
    currentPanYNorm: 0.4,
    viewportWidthPx: 800,
    viewportHeightPx: 600,
  });

  assert.ok(Math.abs(zoomedIn.zoomScale - 1.5) < 1e-6);
  const afterWorld = screenPxToWorldNorm({
    screenXPx: 400,
    screenYPx: 300,
    viewportWidthPx: 800,
    zoomScale: zoomedIn.zoomScale,
    panXNorm: zoomedIn.panXNorm,
    panYNorm: zoomedIn.panYNorm,
  });
  assert.ok(Math.abs(afterWorld.x - beforeWorld.x) < 1e-6);
  assert.ok(Math.abs(afterWorld.y - beforeWorld.y) < 1e-6);

  // Pinch in (zoom out) clamps at MIN_CANVAS_ZOOM and non-finite/tiny distance is a safe no-op
  const zoomedOutMax = computePinchZoomAndPan({
    prevDistPx: 200,
    currDistPx: 20,
    prevMidScreenPx: { x: 400, y: 300 },
    currMidScreenPx: { x: 400, y: 300 },
    currentZoom: 1.0,
    currentPanXNorm: 0,
    currentPanYNorm: 0,
    viewportWidthPx: 800,
    viewportHeightPx: 600,
  });
  assert.equal(zoomedOutMax.zoomScale, MIN_CANVAS_ZOOM);

  const safeFallback = computePinchZoomAndPan({
    prevDistPx: 1,
    currDistPx: Number.NaN,
    prevMidScreenPx: { x: 400, y: 300 },
    currMidScreenPx: { x: 400, y: 300 },
    currentZoom: 1.25,
    currentPanXNorm: 0.2,
    currentPanYNorm: 0.1,
    viewportWidthPx: 800,
    viewportHeightPx: 600,
  });
  assert.equal(safeFallback.zoomScale, 1.25);
  assert.equal(safeFallback.panXNorm, 0.2);
  assert.equal(safeFallback.panYNorm, 0.1);
});

test('eraseStrokesInCircle never spuriously splits untouched strokes with closely-spaced points', () => {
  const denseUntouchedStroke = {
    id: 'dense-1',
    pageId: 'p1',
    zOrder: 1,
    tool: 'PEN' as StrokeTool,
    colorArgb: 0xff1e1a24 | 0,
    baseWidthPx: 4,
    isErased: false,
    points: [
      { x: 0.1, y: 0.1, t: 0, pressure: 0.5 },
      { x: 0.100001, y: 0.100001, t: 1, pressure: 0.5 },
      { x: 0.25, y: 0.1, t: 15, pressure: 0.5 },
    ],
  };

  // Circle enters the stroke's AABB but misses every segment
  const res = eraseStrokesInCircle({
    strokes: [denseUntouchedStroke],
    fromXNorm: 0.18,
    fromYNorm: 0.15,
    toXNorm: 0.19,
    toYNorm: 0.15,
    eraserRadiusNorm: 0.03,
    canvasWidthPx: 800,
    createStrokeId: () => 'should-not-create',
  });
  assert.deepEqual(res.removedIds, []);
  assert.deepEqual(res.addedStrokes, []);

  // Non-finite coordinates return empty safely without throwing
  const badRes = eraseStrokesInCircle({
    strokes: [denseUntouchedStroke],
    fromXNorm: Number.NaN,
    fromYNorm: 0.1,
    toXNorm: 0.2,
    toYNorm: 0.1,
    eraserRadiusNorm: 0.03,
    canvasWidthPx: 800,
    createStrokeId: () => 'should-not-create',
  });
  assert.deepEqual(badRes.removedIds, []);
  assert.deepEqual(badRes.addedStrokes, []);
});

import {
  DEFAULT_HANDWRITING_OPTIONS,
  HANDWRITING_INK_PALETTE,
  HANDWRITING_WIDTH_PRESETS,
  LATEST_HANDWRITING_OPTIONS_STORAGE_KEY,
  loadLatestHandwritingOptions,
  resolveInitialHandwritingTool,
  sanitizeHandwritingToolOptions,
  saveLatestHandwritingOptions,
} from './handwriting';

test('latest handwriting options persist across updates and sanitize corrupt/invalid values', () => {
  const store = new Map<string, string>();
  const mockStorage = {
    getItem: (key: string) => store.get(key) ?? null,
    setItem: (key: string, value: string) => {
      store.set(key, value);
    },
  };

  // Fresh storage yields defaults
  assert.deepEqual(loadLatestHandwritingOptions(mockStorage), DEFAULT_HANDWRITING_OPTIONS);
  assert.deepEqual(loadLatestHandwritingOptions(null), DEFAULT_HANDWRITING_OPTIONS);

  // Partial saves preserve previous fields and update only specified fields
  const violetArgb = HANDWRITING_INK_PALETTE[1].argb;
  const markerWidth = HANDWRITING_WIDTH_PRESETS[3].widthPx;
  const largeEraser = HANDWRITING_ERASER_PRESETS[2].radiusPx;

  saveLatestHandwritingOptions({ colorArgb: violetArgb, widthPx: markerWidth }, mockStorage);
  assert.deepEqual(loadLatestHandwritingOptions(mockStorage), {
    tool: 'PEN',
    colorArgb: violetArgb,
    widthPx: markerWidth,
    eraserRadiusPx: DEFAULT_HANDWRITING_OPTIONS.eraserRadiusPx,
    background: 'BLANK',
  });

  saveLatestHandwritingOptions(
    { tool: 'ERASER', eraserRadiusPx: largeEraser, background: 'GRID' },
    mockStorage
  );
  assert.deepEqual(loadLatestHandwritingOptions(mockStorage), {
    tool: 'ERASER',
    colorArgb: violetArgb,
    widthPx: markerWidth,
    eraserRadiusPx: largeEraser,
    background: 'GRID',
  });

  // Malformed JSON or unknown enum/preset values fall back cleanly field-by-field
  store.set(LATEST_HANDWRITING_OPTIONS_STORAGE_KEY, '{not-valid-json');
  assert.deepEqual(loadLatestHandwritingOptions(mockStorage), DEFAULT_HANDWRITING_OPTIONS);

  assert.deepEqual(
    sanitizeHandwritingToolOptions({
      tool: 'LASER',
      colorArgb: 0x12345678,
      widthPx: 999,
      eraserRadiusPx: 500,
      background: 'GRID',
    }),
    {
      ...DEFAULT_HANDWRITING_OPTIONS,
      background: 'GRID',
    }
  );
  assert.equal(resolveInitialHandwritingTool(), 'PEN');
});

test('computeInkPointsBounds, isStrokeBoundsVisible, and quantizeStrokeWidthPx support fast spatial culling', () => {
  assert.equal(computeInkPointsBounds([]), null);

  const bounds = computeInkPointsBounds([
    { x: 0.2, y: 0.8, t: 0, pressure: 0.5 },
    { x: 0.55, y: 0.3, t: 10, pressure: 0.5 },
    { x: 0.4, y: 0.9, t: 20, pressure: 0.5 },
  ]);
  assert.deepEqual(bounds, { minX: 0.2, minY: 0.3, maxX: 0.55, maxY: 0.9 });

  assert.equal(isStrokeBoundsVisible(bounds, 0.0, 0.0, 1.0, 1.0), true);
  assert.equal(isStrokeBoundsVisible(bounds, 0.65, 0.0, 1.5, 1.0, 0.02), false);
  assert.equal(isStrokeBoundsVisible(bounds, 0.0, 1.0, 1.0, 2.0, 0.02), false);
  assert.equal(isStrokeBoundsVisible(null, 0, 0, 1, 1), false);

  assert.equal(quantizeStrokeWidthPx(4.12, 0.5), 4.0);
  assert.equal(quantizeStrokeWidthPx(4.38, 0.5), 4.5);
  assert.equal(quantizeStrokeWidthPx(0.1, 0.5), 0.5);

  const eraseRes = eraseStrokesInCircle({
    strokes: [
      {
        id: 'far',
        pageId: 'p1',
        zOrder: 1,
        tool: 'PEN',
        colorArgb: -1,
        baseWidthPx: 4,
        isErased: false,
        points: [
          { x: 2.0, y: 2.0, t: 0, pressure: 0.5 },
          { x: 2.2, y: 2.2, t: 10, pressure: 0.5 },
        ],
      },
    ],
    fromXNorm: 0.2,
    fromYNorm: 0.2,
    toXNorm: 0.3,
    toYNorm: 0.3,
    eraserRadiusNorm: 0.05,
    canvasWidthPx: 800,
    createStrokeId: () => 'new',
    boundsLookup: () => ({ minX: 2.0, minY: 2.0, maxX: 2.2, maxY: 2.2 }),
  });
  assert.deepEqual(eraseRes, { removedIds: [], addedStrokes: [] });
});

test('dynamic stroke width scales smoothly across touch pressure and drawing velocity', () => {
  const base = 6.0;

  // Monotonic pressure response with mid-pressure anchored near base width
  const light = computeDynamicStrokeWidthPx(base, 0.1, 0.5);
  const mid = computeDynamicStrokeWidthPx(base, 0.5, 0.3);
  const heavy = computeDynamicStrokeWidthPx(base, 1.0, 0.5);
  assert.ok(light < mid && mid < heavy, `Expected light(${light}) < mid(${mid}) < heavy(${heavy})`);
  assert.ok(Math.abs(mid - base) < 0.35, `Expected mid-pressure(${mid}) close to base(${base})`);
  assert.ok(heavy / light > 2.4, 'Pressure range should be clearly expressive');

  // Monotonic velocity taper even at constant pressure (finger / mouse)
  const slow = computeDynamicStrokeWidthPx(base, 0.5, 0.05);
  const normal = computeDynamicStrokeWidthPx(base, 0.5, 0.6);
  const fast = computeDynamicStrokeWidthPx(base, 0.5, 3.0);
  const veryFast = computeDynamicStrokeWidthPx(base, 0.5, 12.0);
  assert.ok(slow > normal && normal > fast && fast > veryFast);
  assert.ok(slow / fast > 1.5, 'Velocity taper should be noticeable at constant pressure');
  assert.ok(veryFast >= 0.65, 'Very fast flicks must stay above minimum visible hairline floor');

  // Non-finite inputs fall back safely without NaN
  const fallback = computeDynamicStrokeWidthPx(base, Number.NaN, Number.NaN);
  assert.ok(Number.isFinite(fallback) && fallback > 0.65);

  // Coalesced 0ms timestamp collisions do not spike velocity wildly
  const coalesced: InkPoint[] = [
    { x: 0.1, y: 0.5, t: 0, pressure: 0.5 },
    { x: 0.12, y: 0.5, t: 10, pressure: 0.5 },
    { x: 0.14, y: 0.5, t: 10, pressure: 0.5 }, // 0ms delta
    { x: 0.16, y: 0.5, t: 20, pressure: 0.5 },
    { x: 0.36, y: 0.5, t: 40, pressure: 0.5 }, // brisk flick
    { x: 0.58, y: 0.5, t: 60, pressure: 0.5 },
  ];
  const vels = computeSmoothedPointVelocities(coalesced);
  assert.equal(vels.length, coalesced.length);
  assert.ok(vels.every((v) => Number.isFinite(v) && v >= 0));
  assert.ok(vels[2] < 5.0, `Coalesced 0ms delta spiked velocity to ${vels[2]}`);
  assert.ok(vels[5] > vels[1] * 2.0, 'Fast flick segment should report higher velocity than slow start');

  // Constant-pressure stroke still tapers dynamically from slow start to fast tail
  const samples = buildCatmullRomRenderSamples(coalesced, 800, 8.0, 2);
  const startWidth = samples[0].widthPx;
  const endWidth = samples[samples.length - 1].widthPx;
  assert.ok(startWidth > endWidth, `Expected slow start(${startWidth}) > fast tail(${endWidth})`);

  // Default fine quantization preserves smooth intermediate steps
  assert.ok(Math.abs(quantizeStrokeWidthPx(4.06) - 4.05) < 1e-9);
  assert.ok(Math.abs(quantizeStrokeWidthPx(4.21) - 4.2) < 1e-9);
});

import {
  HANDWRITING_BRUSH_PRESETS,
  cssHexToOpaqueArgb,
  getBrushPreset,
  isDrawingBrushTool,
} from './handwriting';

test('expanded ink color palette and custom opaque colors validate and persist cleanly', () => {
  assert.ok(HANDWRITING_INK_PALETTE.length >= 16, 'Expected at least 16 curated ink colors');
  assert.equal(HANDWRITING_INK_PALETTE[0].label, 'Obsidian');
  assert.equal(HANDWRITING_INK_PALETTE[1].label, 'Royal Violet');

  const uniqueArgbs = new Set(HANDWRITING_INK_PALETTE.map((c) => c.argb));
  assert.equal(uniqueArgbs.size, HANDWRITING_INK_PALETTE.length, 'All palette ARGB values should be unique');

  const customArgb = cssHexToOpaqueArgb('#ff3399');
  assert.equal(customArgb, 0xffff3399 | 0);
  assert.equal(cssHexToOpaqueArgb('bad-hex'), null);

  // Custom opaque ARGB persists; translucent invalid ARGB still falls back
  assert.equal(
    sanitizeHandwritingToolOptions({ colorArgb: customArgb }).colorArgb,
    customArgb
  );
  assert.equal(
    sanitizeHandwritingToolOptions({ colorArgb: 0x80ff3399 }).colorArgb,
    DEFAULT_HANDWRITING_OPTIONS.colorArgb
  );
});

test('drawing brush types provide distinct presets, width response, and persist safely', () => {
  const expected: StrokeTool[] = ['PEN', 'MARKER', 'HIGHLIGHTER', 'PENCIL', 'CALLIGRAPHY'];
  assert.deepEqual(
    HANDWRITING_BRUSH_PRESETS.map((b) => b.tool),
    expected
  );
  for (const brush of expected) {
    assert.equal(isDrawingBrushTool(brush), true);
    assert.equal(sanitizeHandwritingToolOptions({ tool: brush }).tool, brush);
  }
  assert.equal(isDrawingBrushTool('ERASER'), false);

  const penW = computeDynamicStrokeWidthPx(5, 0.5, 0.5, 'PEN');
  const highlighterW = computeDynamicStrokeWidthPx(5, 0.5, 0.5, 'HIGHLIGHTER');
  const highlighterFastW = computeDynamicStrokeWidthPx(5, 0.5, 4.0, 'HIGHLIGHTER');
  const pencilW = computeDynamicStrokeWidthPx(5, 0.5, 0.5, 'PENCIL');
  const markerW = computeDynamicStrokeWidthPx(5, 0.5, 0.5, 'MARKER');

  assert.ok(highlighterW > markerW && markerW > penW && penW > pencilW);
  assert.ok(Math.abs(highlighterW - highlighterFastW) < 0.01, 'Highlighter width should stay steady across speed');
  assert.equal(getBrushPreset('HIGHLIGHTER').useMultiplyBlend, true);
  assert.ok(getBrushPreset('HIGHLIGHTER').opacity < 0.45);
  assert.equal(getBrushPreset('CALLIGRAPHY').isCalligraphy, true);
  assert.equal(getBrushPreset('PENCIL').isPencil, true);
});
