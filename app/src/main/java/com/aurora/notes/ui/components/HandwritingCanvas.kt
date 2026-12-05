package com.aurora.notes.ui.components

import android.view.MotionEvent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixNormal
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import androidx.input.motionprediction.MotionEventPredictor
import com.aurora.notes.model.InkPoint
import com.aurora.notes.model.InkPointBlobCodec
import com.aurora.notes.model.InkStroke
import com.aurora.notes.model.PageBackground
import com.aurora.notes.model.StrokeTool
import com.aurora.notes.ui.theme.AuroraRoyalViolet
import com.aurora.notes.ui.theme.LocalAuroraDarkTheme
import com.aurora.notes.util.InkStrokeRenderer
import com.aurora.notes.util.InkStrokeRenderer.drawInkStroke
import com.aurora.notes.util.InkStrokeRenderer.drawPaperBackground
import com.aurora.notes.util.SmoothedRenderSample
import com.aurora.notes.util.StylusDetector
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

private data class PendingStrokeOverlay(
    val points: List<InkPoint>,
    val colorArgb: Int,
    val baseWidthPx: Float,
    val minPointCount: Int
)

@Composable
private fun AuroraAnimatedDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    anchorHeight: Dp = 32.dp,
    minWidth: Dp = 148.dp,
    alignEnd: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    var isPopupMounted by remember { mutableStateOf(expanded) }
    val animProgress = remember { Animatable(if (expanded) 1f else 0f) }
    val smoothEasing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }

    LaunchedEffect(expanded) {
        if (expanded) {
            isPopupMounted = true
            animProgress.snapTo(0f)
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 175, easing = smoothEasing)
            )
        } else if (isPopupMounted) {
            animProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 130, easing = smoothEasing)
            )
            isPopupMounted = false
        }
    }

    if (isPopupMounted) {
        val offsetY = with(density) { (anchorHeight + 6.dp).roundToPx() }
        val slideLiftPx = with(density) { 8.dp.toPx() }
        Popup(
            alignment = if (alignEnd) Alignment.TopEnd else Alignment.TopStart,
            offset = IntOffset(0, offsetY),
            onDismissRequest = onDismissRequest,
            properties = PopupProperties(focusable = true)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .widthIn(min = minWidth)
                    .graphicsLayer {
                        val p = animProgress.value.coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(if (alignEnd) 1f else 0f, 0f)
                        scaleX = 0.92f + 0.08f * p
                        scaleY = 0.80f + 0.20f * p
                        translationY = -slideLiftPx * (1f - p)
                        alpha = p
                    }
            ) {
                Column(
                    modifier = Modifier
                        .width(IntrinsicSize.Max)
                        .padding(vertical = 4.dp),
                    content = content
                )
            }
        }
    }
}

/**
 * Full-paper finger & stylus handwriting canvas powered by Compose Canvas + MotionEventPredictor,
 * instant stroke creation & persistence from ACTION_DOWN, zero-flicker pending stroke buffer,
 * swept circular-area erasing with 3 selectable circle sizes, render-time Catmull-Rom smoothing,
 * and palm rejection when a physical stylus is hovering/in-range.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun HandwritingCanvas(
    strokes: List<InkStroke>,
    pageBackground: PageBackground,
    selectedTool: StrokeTool,
    selectedColorArgb: Int,
    selectedWidthPx: Float,
    selectedEraserRadiusDp: Float = InkStrokeRenderer.ERASER_SIZE_PRESETS[1].radiusDp,
    isReadOnly: Boolean = false,
    isFullscreenFocus: Boolean = false,
    isOpeningTransitionActive: Boolean = false,
    topBarOverlayPadding: Dp = 0.dp,
    onSelectTool: (StrokeTool) -> Unit,
    onSelectColor: (Int) -> Unit,
    onSelectWidth: (Float) -> Unit,
    onSelectEraserRadius: (Float) -> Unit = {},
    onSelectBackground: (PageBackground) -> Unit,
    onStrokeStarted: (strokeId: String, points: List<InkPoint>, colorArgb: Int, baseWidthPx: Float) -> Unit = { _, _, _, _ -> },
    onStrokeUpdated: (strokeId: String, points: List<InkPoint>, colorArgb: Int, baseWidthPx: Float) -> Unit = { _, _, _, _ -> },
    onStrokeFinished: (strokeId: String, points: List<InkPoint>, colorArgb: Int, baseWidthPx: Float) -> Unit,
    onEraseSplitApplied: (removedIds: List<String>, addedStrokes: List<InkStroke>) -> Unit,
    onEraseGestureComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val predictor = remember(view, isOpeningTransitionActive) {
        if (isOpeningTransitionActive) null else MotionEventPredictor.newInstance(view)
    }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }

    // Live raw active stroke points (captured without smoothing) + ephemeral predicted points
    val activeRawPoints = remember { mutableStateListOf<InkPoint>() }
    val predictedPreviewPoints = remember { mutableStateListOf<InkPoint>() }
    val pendingCommittedStrokes = remember { mutableStateMapOf<String, PendingStrokeOverlay>() }
    var activeStrokeId by remember { mutableStateOf<String?>(null) }
    var activeStrokeStartMs by remember { mutableLongStateOf(0L) }
    var lastLiveSyncMs by remember { mutableLongStateOf(0L) }
    var isStylusHoveringOrActive by remember { mutableStateOf(false) }
    var activePointerId by remember { mutableIntStateOf(MotionEvent.INVALID_POINTER_ID) }
    var isHardwareEraserActive by remember { mutableStateOf(false) }
    var activeGestureWasPan by remember { mutableStateOf(false) }
    var eraserHoverNorm by remember { mutableStateOf<Offset?>(null) }
    var lastEraserNorm by remember { mutableStateOf<Offset?>(null) }
    var workingErasePool by remember { mutableStateOf<MutableList<InkStroke>?>(null) }

    // Canvas zoom & pan state (MIN 0.40x expands writing canvas 2.5x wider, MAX 2.50x)
    var canvasZoomScale by remember { mutableFloatStateOf(InkStrokeRenderer.DEFAULT_CANVAS_ZOOM) }
    var canvasPanXNorm by remember { mutableFloatStateOf(0f) }
    var canvasPanYNorm by remember { mutableFloatStateOf(0f) }
    var isPanModeActive by remember { mutableStateOf(false) }
    var lastPanScreenPos by remember { mutableStateOf<Offset?>(null) }

    // Incremental decode & normalized spline sample caches immune to SnapshotStateList identity reuse
    val decodedStrokeCache = remember { mutableMapOf<String, Pair<ByteArray, List<InkPoint>>>() }
    val smoothedUnitSampleCache = remember { mutableMapOf<String, Triple<ByteArray, Float, List<SmoothedRenderSample>>>() }

    fun decodeCachedPoints(stroke: InkStroke): List<InkPoint> {
        val existing = decodedStrokeCache[stroke.id]
        if (existing != null && (existing.first === stroke.points || existing.first.contentEquals(stroke.points))) {
            return existing.second
        }
        val decoded = InkPointBlobCodec.decode(stroke.points)
        decodedStrokeCache[stroke.id] = stroke.points to decoded
        return decoded
    }

    fun getCachedUnitSamples(stroke: InkStroke, pts: List<InkPoint>): List<SmoothedRenderSample> {
        val existing = smoothedUnitSampleCache[stroke.id]
        if (existing != null &&
            existing.second == stroke.baseWidthPx &&
            (existing.first === stroke.points || existing.first.contentEquals(stroke.points))
        ) {
            return existing.third
        }
        val unitSamples = InkStrokeRenderer.buildCatmullRomRenderSamples(
            rawPoints = pts,
            canvasWidthPx = 1f,
            baseWidthPx = stroke.baseWidthPx,
            subdivisionsPerSegment = 4
        )
        smoothedUnitSampleCache[stroke.id] = Triple(stroke.points, stroke.baseWidthPx, unitSamples)
        return unitSamples
    }

    val currentOnStrokeStarted by rememberUpdatedState(onStrokeStarted)
    val currentOnStrokeUpdated by rememberUpdatedState(onStrokeUpdated)
    val currentOnStrokeFinished by rememberUpdatedState(onStrokeFinished)
    val currentOnEraseSplitApplied by rememberUpdatedState(onEraseSplitApplied)
    val currentOnEraseComplete by rememberUpdatedState(onEraseGestureComplete)
    val currentStrokes by rememberUpdatedState(strokes)
    val currentSelectedTool by rememberUpdatedState(selectedTool)
    val currentSelectedColor by rememberUpdatedState(selectedColorArgb)
    val currentSelectedWidth by rememberUpdatedState(selectedWidthPx)
    val currentSelectedEraserRadiusDp by rememberUpdatedState(selectedEraserRadiusDp)
    val currentZoomScale by rememberUpdatedState(canvasZoomScale)
    val currentPanXNorm by rememberUpdatedState(canvasPanXNorm)
    val currentPanYNorm by rememberUpdatedState(canvasPanYNorm)
    val currentIsPanMode by rememberUpdatedState(isPanModeActive)

    // Clean up pending overlay entries once parent strokes list confirms them
    SideEffect {
        if (pendingCommittedStrokes.isNotEmpty()) {
            val confirmedById = strokes.associateBy { it.id }
            val toRemove = pendingCommittedStrokes.entries.mapNotNull { (id, pending) ->
                val committed = confirmedById[id]
                if (committed != null && (committed.isErased || decodeCachedPoints(committed).size >= pending.minPointCount)) {
                    id
                } else {
                    null
                }
            }
            for (id in toRemove) {
                pendingCommittedStrokes.remove(id)
            }
        }
    }

    // Safety net: if composable disposes while a stroke is active, commit it cleanly
    DisposableEffect(Unit) {
        onDispose {
            val danglingId = activeStrokeId
            if (danglingId != null && activeRawPoints.isNotEmpty()) {
                currentOnStrokeFinished(
                    danglingId,
                    activeRawPoints.toList(),
                    currentSelectedColor,
                    currentSelectedWidth
                )
            }
            if (lastEraserNorm != null || workingErasePool != null) {
                workingErasePool = null
                lastEraserNorm = null
                currentOnEraseComplete()
            }
        }
    }

    fun applyZoomStep(nextRawZoom: Float) {
        val clampedZoom = InkStrokeRenderer.clampCanvasZoom(nextRawZoom)
        val widthPx = max(1f, canvasSize.width.toFloat())
        val heightPx = max(1f, canvasSize.height.toFloat())
        val aspect = heightPx / widthPx
        // Keep viewport center anchored while zooming
        val oldVisibleW = 1f / canvasZoomScale
        val oldVisibleH = aspect / canvasZoomScale
        val centerX = canvasPanXNorm + oldVisibleW * 0.5f
        val centerY = canvasPanYNorm + oldVisibleH * 0.5f
        val newVisibleW = 1f / clampedZoom
        val newVisibleH = aspect / clampedZoom
        val clampedPan = InkStrokeRenderer.clampCanvasPan(
            panXNorm = centerX - newVisibleW * 0.5f,
            panYNorm = centerY - newVisibleH * 0.5f,
            zoomScale = clampedZoom,
            viewportAspectHeightOverWidth = aspect
        )
        canvasZoomScale = clampedZoom
        canvasPanXNorm = clampedPan.x
        canvasPanYNorm = clampedPan.y
    }

    Box(modifier = modifier.fillMaxSize().clipToBounds()) {
        // Fullscreen Edge-to-Edge Paper Sheet Surface (fills underneath transparent topbar & tool buttons)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
        ) {
            if (isOpeningTransitionActive) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(InkStrokeRenderer.PAPER_BG_COLOR)
                )
            } else {
            val eraserRadiusPx = with(density) { selectedEraserRadiusDp.dp.toPx() }
            val eraserRingStrokePx = with(density) { 2.dp.toPx() }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .onSizeChanged { canvasSize = it }
                    .then(
                        if (isReadOnly) {
                            Modifier
                        } else {
                            Modifier.pointerInteropFilter { event ->
                                if (event.pointerCount <= 0) return@pointerInteropFilter true
                                val widthPx = max(1f, canvasSize.width.toFloat())
                                val heightPx = max(1f, canvasSize.height.toFloat())
                                val zoomNow = InkStrokeRenderer.clampCanvasZoom(currentZoomScale)
                                val pixelsPerUnit = widthPx * zoomNow
                                val panXNow = currentPanXNorm
                                val panYNow = currentPanYNorm
                                val currentEraserPx = with(density) { currentSelectedEraserRadiusDp.dp.toPx() }
                                val eraserRadiusNorm = currentEraserPx / max(1f, pixelsPerUnit)
                                StylusDetector.recordMotionEventToolType(event)

                                // Handle hover events for stylus palm rejection & hardware eraser circle preview
                                when (event.actionMasked) {
                                    MotionEvent.ACTION_HOVER_ENTER,
                                    MotionEvent.ACTION_HOVER_MOVE -> {
                                        if (StylusDetector.isStylusOrEraserEvent(event, 0)) {
                                            isStylusHoveringOrActive = true
                                            val tool = event.getToolType(0)
                                            isHardwareEraserActive = tool == MotionEvent.TOOL_TYPE_ERASER
                                            if (!currentIsPanMode && (isHardwareEraserActive || currentSelectedTool == StrokeTool.ERASER)) {
                                                eraserHoverNorm = Offset(
                                                    event.x / pixelsPerUnit + panXNow,
                                                    event.y / pixelsPerUnit + panYNow
                                                )
                                            } else {
                                                eraserHoverNorm = null
                                            }
                                        }
                                        return@pointerInteropFilter true
                                    }
                                    MotionEvent.ACTION_HOVER_EXIT -> {
                                        isStylusHoveringOrActive = false
                                        isHardwareEraserActive = false
                                        eraserHoverNorm = null
                                        return@pointerInteropFilter true
                                    }
                                }

                                val actionIdx = event.actionIndex.coerceIn(0, event.pointerCount - 1)
                                val actionPointerId = event.getPointerId(actionIdx)

                                // Ignore secondary fingers while primary pointer is drawing/erasing/panning
                                if (activePointerId != MotionEvent.INVALID_POINTER_ID &&
                                    event.actionMasked == MotionEvent.ACTION_POINTER_DOWN &&
                                    actionPointerId != activePointerId
                                ) {
                                    return@pointerInteropFilter true
                                }

                                val pointerIdx = (if (activePointerId != MotionEvent.INVALID_POINTER_ID) {
                                    event.findPointerIndex(activePointerId).takeIf { it >= 0 } ?: actionIdx
                                } else {
                                    actionIdx
                                }).coerceIn(0, event.pointerCount - 1)
                                val toolType = event.getToolType(pointerIdx)

                                // Smart palm rejection: reject finger touch ONLY when a physical stylus is actively hovering/in-range
                                if (toolType == MotionEvent.TOOL_TYPE_FINGER && isStylusHoveringOrActive) {
                                    return@pointerInteropFilter true
                                }

                                if (toolType == MotionEvent.TOOL_TYPE_STYLUS || toolType == MotionEvent.TOOL_TYPE_ERASER) {
                                    isStylusHoveringOrActive = true
                                }

                                predictor?.record(event)
                                val useEraser = !currentIsPanMode && (
                                    toolType == MotionEvent.TOOL_TYPE_ERASER ||
                                        currentSelectedTool == StrokeTool.ERASER
                                    )
                                isHardwareEraserActive = toolType == MotionEvent.TOOL_TYPE_ERASER

                                fun runEraseStepAndSyncPool(
                                    fromX: Float,
                                    fromY: Float,
                                    toX: Float,
                                    toY: Float,
                                    pendingRemovedIds: MutableList<String>,
                                    pendingAddedStrokes: MutableList<InkStroke>
                                ) {
                                    val pool = workingErasePool ?: return
                                    val result = InkStrokeRenderer.eraseStrokesInCircle(
                                        strokes = pool,
                                        decodedLookup = { s -> decodeCachedPoints(s) },
                                        fromXNorm = fromX,
                                        fromYNorm = fromY,
                                        toXNorm = toX,
                                        toYNorm = toY,
                                        eraserRadiusNorm = eraserRadiusNorm,
                                        canvasWidthPx = pixelsPerUnit
                                    )
                                    if (result.removedStrokeIds.isNotEmpty() || result.addedStrokes.isNotEmpty()) {
                                        val removedSet = result.removedStrokeIds.toSet()
                                        val addedMap = pendingAddedStrokes.associateBy { it.id }
                                        pool.removeAll { it.id in removedSet }
                                        for (remId in result.removedStrokeIds) {
                                            if (addedMap.containsKey(remId)) {
                                                pendingAddedStrokes.removeAll { it.id == remId }
                                            } else if (remId !in pendingRemovedIds) {
                                                pendingRemovedIds.add(remId)
                                            }
                                        }
                                        for (added in result.addedStrokes) {
                                            pool.add(added)
                                            pendingAddedStrokes.add(added)
                                            decodedStrokeCache[added.id] = added.points to InkPointBlobCodec.decode(added.points)
                                        }
                                    }
                                }

                                fun finishActivePointer() {
                                    predictedPreviewPoints.clear()
                                    lastPanScreenPos = null
                                    if (activeGestureWasPan) {
                                        activeGestureWasPan = false
                                    } else if (workingErasePool != null || useEraser || lastEraserNorm != null) {
                                        workingErasePool = null
                                        lastEraserNorm = null
                                        eraserHoverNorm = null
                                        currentOnEraseComplete()
                                    } else {
                                        val finalizedId = activeStrokeId
                                        val finalizedPts = activeRawPoints.toList()
                                        if (finalizedId != null && finalizedPts.isNotEmpty()) {
                                            pendingCommittedStrokes[finalizedId] = PendingStrokeOverlay(
                                                points = finalizedPts,
                                                colorArgb = currentSelectedColor,
                                                baseWidthPx = currentSelectedWidth,
                                                minPointCount = finalizedPts.size
                                            )
                                            currentOnStrokeFinished(
                                                finalizedId,
                                                finalizedPts,
                                                currentSelectedColor,
                                                currentSelectedWidth
                                            )
                                        }
                                    }
                                    activeRawPoints.clear()
                                    activeStrokeId = null
                                    activePointerId = MotionEvent.INVALID_POINTER_ID
                                    isStylusHoveringOrActive = false
                                    isHardwareEraserActive = false
                                }

                                when (event.actionMasked) {
                                    MotionEvent.ACTION_DOWN -> {
                                        activePointerId = event.getPointerId(0)
                                        activeStrokeStartMs = event.eventTime
                                        lastLiveSyncMs = event.eventTime
                                        activeRawPoints.clear()
                                        predictedPreviewPoints.clear()

                                        if (currentIsPanMode && toolType != MotionEvent.TOOL_TYPE_ERASER) {
                                            activeGestureWasPan = true
                                            activeStrokeId = null
                                            workingErasePool = null
                                            lastPanScreenPos = Offset(event.x, event.y)
                                            return@pointerInteropFilter true
                                        }
                                        activeGestureWasPan = false

                                        val xNorm = (event.x / pixelsPerUnit + panXNow).coerceIn(-0.1f, InkStrokeRenderer.VIRTUAL_CANVAS_MAX_X_NORM + 0.25f)
                                        val yNorm = (event.y / pixelsPerUnit + panYNow).coerceIn(-0.1f, InkStrokeRenderer.VIRTUAL_CANVAS_MAX_Y_NORM + 0.25f)
                                        if (useEraser) {
                                            activeStrokeId = null
                                            val pos = Offset(xNorm, yNorm)
                                            eraserHoverNorm = pos
                                            lastEraserNorm = pos
                                            val initialPool = currentStrokes.filter { !it.isErased }.toMutableList()
                                            workingErasePool = initialPool
                                            val stepRemoved = mutableListOf<String>()
                                            val stepAdded = mutableListOf<InkStroke>()
                                            runEraseStepAndSyncPool(xNorm, yNorm, xNorm, yNorm, stepRemoved, stepAdded)
                                            if (stepRemoved.isNotEmpty() || stepAdded.isNotEmpty()) {
                                                currentOnEraseSplitApplied(stepRemoved, stepAdded)
                                            }
                                        } else {
                                            workingErasePool = null
                                            eraserHoverNorm = null
                                            lastEraserNorm = null
                                            val newId = UUID.randomUUID().toString()
                                            activeStrokeId = newId
                                            val firstPt = extractRawInkPoint(
                                                event = event,
                                                pointerIndex = 0,
                                                strokeStartMs = activeStrokeStartMs,
                                                pixelsPerUnit = pixelsPerUnit,
                                                panXNorm = panXNow,
                                                panYNorm = panYNow
                                            )
                                            activeRawPoints.add(firstPt)
                                            // Instant save right as pointer touches down
                                            currentOnStrokeStarted(
                                                newId,
                                                activeRawPoints.toList(),
                                                currentSelectedColor,
                                                currentSelectedWidth
                                            )
                                        }
                                        true
                                    }

                                    MotionEvent.ACTION_MOVE -> {
                                        if (activePointerId == MotionEvent.INVALID_POINTER_ID) return@pointerInteropFilter true
                                        val pIdx = event.findPointerIndex(activePointerId)
                                        if (pIdx < 0 || pIdx >= event.pointerCount) return@pointerInteropFilter true

                                        if (currentIsPanMode && toolType != MotionEvent.TOOL_TYPE_ERASER) {
                                            val curScreen = Offset(event.getX(pIdx), event.getY(pIdx))
                                            val prevScreen = lastPanScreenPos ?: curScreen
                                            val dxNorm = (prevScreen.x - curScreen.x) / pixelsPerUnit
                                            val dyNorm = (prevScreen.y - curScreen.y) / pixelsPerUnit
                                            val clamped = InkStrokeRenderer.clampCanvasPan(
                                                panXNorm = canvasPanXNorm + dxNorm,
                                                panYNorm = canvasPanYNorm + dyNorm,
                                                zoomScale = zoomNow,
                                                viewportAspectHeightOverWidth = heightPx / widthPx
                                            )
                                            canvasPanXNorm = clamped.x
                                            canvasPanYNorm = clamped.y
                                            lastPanScreenPos = curScreen
                                            return@pointerInteropFilter true
                                        }

                                        if (useEraser) {
                                            if (workingErasePool == null) {
                                                workingErasePool = currentStrokes.filter { !it.isErased }.toMutableList()
                                            }
                                            val batchRemoved = mutableListOf<String>()
                                            val batchAdded = mutableListOf<InkStroke>()
                                            for (h in 0 until event.historySize) {
                                                val hxNorm = event.getHistoricalX(pIdx, h) / pixelsPerUnit + panXNow
                                                val hyNorm = event.getHistoricalY(pIdx, h) / pixelsPerUnit + panYNow
                                                val prev = lastEraserNorm ?: Offset(hxNorm, hyNorm)
                                                runEraseStepAndSyncPool(prev.x, prev.y, hxNorm, hyNorm, batchRemoved, batchAdded)
                                                lastEraserNorm = Offset(hxNorm, hyNorm)
                                            }
                                            val cxNorm = event.getX(pIdx) / pixelsPerUnit + panXNow
                                            val cyNorm = event.getY(pIdx) / pixelsPerUnit + panYNow
                                            val prev = lastEraserNorm ?: Offset(cxNorm, cyNorm)
                                            val curPos = Offset(cxNorm, cyNorm)
                                            eraserHoverNorm = curPos
                                            lastEraserNorm = curPos
                                            runEraseStepAndSyncPool(prev.x, prev.y, cxNorm, cyNorm, batchRemoved, batchAdded)
                                            if (batchRemoved.isNotEmpty() || batchAdded.isNotEmpty()) {
                                                currentOnEraseSplitApplied(batchRemoved, batchAdded)
                                            }
                                        } else {
                                            // Collect every historical raw sample without capture-time smoothing
                                            for (h in 0 until event.historySize) {
                                                val hxNorm = event.getHistoricalX(pIdx, h) / pixelsPerUnit + panXNow
                                                val hyNorm = event.getHistoricalY(pIdx, h) / pixelsPerUnit + panYNow
                                                activeRawPoints.add(
                                                    InkPoint(
                                                        x = hxNorm,
                                                        y = hyNorm,
                                                        t = max(0f, (event.getHistoricalEventTime(h) - activeStrokeStartMs).toFloat()),
                                                        pressure = event.getHistoricalPressure(pIdx, h).coerceIn(0.05f, 1f),
                                                        tilt = event.getHistoricalAxisValue(MotionEvent.AXIS_TILT, pIdx, h),
                                                        orientation = event.getHistoricalAxisValue(MotionEvent.AXIS_ORIENTATION, pIdx, h)
                                                    )
                                                )
                                            }

                                            activeRawPoints.add(
                                                extractRawInkPoint(
                                                    event = event,
                                                    pointerIndex = pIdx,
                                                    strokeStartMs = activeStrokeStartMs,
                                                    pixelsPerUnit = pixelsPerUnit,
                                                    panXNorm = panXNow,
                                                    panYNorm = panYNow
                                                )
                                            )
                                            val liveId = activeStrokeId
                                            if (liveId != null && event.eventTime - lastLiveSyncMs >= 160L) {
                                                lastLiveSyncMs = event.eventTime
                                                currentOnStrokeUpdated(
                                                    liveId,
                                                    activeRawPoints.toList(),
                                                    currentSelectedColor,
                                                    currentSelectedWidth
                                                )
                                            }

                                            // Ephemeral prediction only when drawing with stylus for ultra-low latency
                                            predictedPreviewPoints.clear()
                                            if (toolType == MotionEvent.TOOL_TYPE_STYLUS) {
                                                val predicted = predictor?.predict()
                                                if (predicted != null) {
                                                    try {
                                                        val predIdx = predicted.findPointerIndex(activePointerId)
                                                            .takeIf { it >= 0 } ?: 0
                                                        if (predIdx < predicted.pointerCount) {
                                                            predictedPreviewPoints.add(
                                                                extractRawInkPoint(
                                                                    event = predicted,
                                                                    pointerIndex = predIdx,
                                                                    strokeStartMs = activeStrokeStartMs,
                                                                    pixelsPerUnit = pixelsPerUnit,
                                                                    panXNorm = panXNow,
                                                                    panYNorm = panYNow
                                                                )
                                                            )
                                                        }
                                                    } finally {
                                                        predicted.recycle()
                                                    }
                                                }
                                            }
                                        }
                                        true
                                    }

                                    MotionEvent.ACTION_POINTER_UP -> {
                                        if (actionPointerId == activePointerId) {
                                            finishActivePointer()
                                        }
                                        true
                                    }

                                    MotionEvent.ACTION_UP,
                                    MotionEvent.ACTION_CANCEL -> {
                                        finishActivePointer()
                                        true
                                    }

                                    else -> true
                                }
                            }
                        }
                    )
            ) {
                clipRect {
                    val safeZoom = InkStrokeRenderer.clampCanvasZoom(canvasZoomScale)
                    val pixelsPerUnit = max(1f, size.width * safeZoom)
                    val widthScale = (size.width / 800f).coerceIn(0.45f, 2.2f)
                    val offsetXPx = -canvasPanXNorm * pixelsPerUnit
                    val offsetYPx = -canvasPanYNorm * pixelsPerUnit

                    drawPaperBackground(
                        background = pageBackground,
                        zoomScale = safeZoom,
                        panXNorm = canvasPanXNorm,
                        panYNorm = canvasPanYNorm
                    )

                    val currentLiveId = activeStrokeId
                    val visibleStrokes = strokes
                        .filter { !it.isErased && it.id != currentLiveId }
                        .sortedBy { it.zOrder }

                    val drawnStrokeIds = HashSet<String>(visibleStrokes.size)
                    for (stroke in visibleStrokes) {
                        val pts = decodeCachedPoints(stroke)
                        val pendingOverlay = pendingCommittedStrokes[stroke.id]
                        if (pendingOverlay != null && pts.size < pendingOverlay.minPointCount) {
                            // Wait for pending full stroke overlay below instead of drawing partial earlier snapshot
                            continue
                        }
                        drawnStrokeIds.add(stroke.id)
                        val unitSamples = getCachedUnitSamples(stroke, pts)
                        if (unitSamples.isEmpty()) continue
                        val strokeColor = Color(stroke.colorArgb)
                        val widthScaleMul = widthScale * safeZoom
                        if (unitSamples.size == 1) {
                            val s = unitSamples[0]
                            drawCircle(
                                color = strokeColor,
                                radius = max(0.8f, s.widthPx * widthScaleMul) * 0.5f,
                                center = Offset(s.xPx * pixelsPerUnit + offsetXPx, s.yPx * pixelsPerUnit + offsetYPx)
                            )
                        } else {
                            for (i in 0 until unitSamples.size - 1) {
                                val a = unitSamples[i]
                                val b = unitSamples[i + 1]
                                drawLine(
                                    color = strokeColor,
                                    start = Offset(a.xPx * pixelsPerUnit + offsetXPx, a.yPx * pixelsPerUnit + offsetYPx),
                                    end = Offset(b.xPx * pixelsPerUnit + offsetXPx, b.yPx * pixelsPerUnit + offsetYPx),
                                    strokeWidth = max(0.8f, ((a.widthPx + b.widthPx) * 0.5f) * widthScaleMul),
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }

                    // Draw any recently-finished strokes until parent state catches up (prevents disappearing lines)
                    for ((pendingId, overlay) in pendingCommittedStrokes) {
                        if (!drawnStrokeIds.contains(pendingId)) {
                            drawInkStroke(
                                rawPoints = overlay.points,
                                colorArgb = overlay.colorArgb,
                                baseWidthPx = overlay.baseWidthPx,
                                zoomScale = safeZoom,
                                panXNorm = canvasPanXNorm,
                                panYNorm = canvasPanYNorm
                            )
                        }
                    }

                    // Draw active live stroke + ephemeral predicted tip
                    if (activeRawPoints.isNotEmpty()) {
                        val combinedPreview = if (predictedPreviewPoints.isNotEmpty()) {
                            activeRawPoints + predictedPreviewPoints
                        } else {
                            activeRawPoints
                        }
                        drawInkStroke(
                            rawPoints = combinedPreview,
                            colorArgb = selectedColorArgb,
                            baseWidthPx = selectedWidthPx,
                            zoomScale = safeZoom,
                            panXNorm = canvasPanXNorm,
                            panYNorm = canvasPanYNorm
                        )
                    }

                    // Accurate circular eraser area reticle matching selected size
                    eraserHoverNorm?.let { normPos ->
                        val center = Offset(
                            normPos.x * pixelsPerUnit + offsetXPx,
                            normPos.y * pixelsPerUnit + offsetYPx
                        )
                        drawCircle(
                            color = AuroraRoyalViolet.copy(alpha = 0.12f),
                            radius = eraserRadiusPx,
                            center = center
                        )
                        drawCircle(
                            color = AuroraRoyalViolet.copy(alpha = 0.78f),
                            radius = eraserRadiusPx,
                            center = center,
                            style = Stroke(width = eraserRingStrokePx)
                        )
                    }
                }
            }
            }

            if (!isOpeningTransitionActive &&
                strokes.none { !it.isErased } &&
                activeRawPoints.isEmpty() &&
                pendingCommittedStrokes.isEmpty() &&
                !isReadOnly
            ) {
                Text(
                    text = "Write with your finger or stylus anywhere on the page",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF7B7396).copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 52.dp)
                )
            }

            // Zoom Out / Reset / Zoom In + Pan Controls (expands canvas up to 2.5x when zoomed out to 40%)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 10.dp, bottom = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp)
                ) {
                    if (!isReadOnly) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isPanModeActive) AuroraRoyalViolet else Color.Transparent
                                )
                                .clickable { isPanModeActive = !isPanModeActive }
                        ) {
                            Icon(
                                imageVector = Icons.Default.OpenWith,
                                contentDescription = if (isPanModeActive) "Exit canvas pan mode" else "Pan canvas",
                                tint = if (isPanModeActive) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    val canZoomOut = canvasZoomScale > InkStrokeRenderer.MIN_CANVAS_ZOOM + 0.01f
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .clickable(enabled = canZoomOut) {
                                applyZoomStep(canvasZoomScale - InkStrokeRenderer.CANVAS_ZOOM_STEP)
                            }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Zoom out canvas",
                            tint = if (canZoomOut) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    Text(
                        text = "${(canvasZoomScale * 100f).roundToInt()}%",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (kotlin.math.abs(canvasZoomScale - 1f) > 0.02f) AuroraRoyalViolet else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                canvasZoomScale = InkStrokeRenderer.DEFAULT_CANVAS_ZOOM
                                canvasPanXNorm = 0f
                                canvasPanYNorm = 0f
                            }
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )

                    val canZoomIn = canvasZoomScale < InkStrokeRenderer.MAX_CANVAS_ZOOM - 0.01f
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .clickable(enabled = canZoomIn) {
                                applyZoomStep(canvasZoomScale + InkStrokeRenderer.CANVAS_ZOOM_STEP)
                            }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Zoom in canvas",
                            tint = if (canZoomIn) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        // Transparent Floating Handwriting Controls Overlay (buttons float intact over canvas)
        if (!isReadOnly && !isFullscreenFocus) {
            val isEraserSelected = !isPanModeActive && (selectedTool == StrokeTool.ERASER || isHardwareEraserActive)
            val isPenSelected = !isPanModeActive && selectedTool == StrokeTool.PEN && !isHardwareEraserActive
            val floatingPillBg = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
            val floatingPillBorder = MaterialTheme.colorScheme.outline.copy(alpha = 0.58f)

            @Composable
            fun PenButtonChip(compact: Boolean) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (isPenSelected) AuroraRoyalViolet else floatingPillBg,
                    border = BorderStroke(
                        1.dp,
                        if (isPenSelected) AuroraRoyalViolet else floatingPillBorder
                    ),
                    shadowElevation = 3.dp,
                    modifier = Modifier.clickable {
                        isPanModeActive = false
                        onSelectTool(StrokeTool.PEN)
                    }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(
                            horizontal = if (compact) 8.dp else 10.dp,
                            vertical = if (compact) 5.dp else 6.dp
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Handwriting Pen",
                            tint = if (isPenSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Pen",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isPenSelected) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            @Composable
            fun EraserDropdownButton() {
                var showEraserMenu by remember { mutableStateOf(false) }

                Box {
                    Surface(
                        shape = CircleShape,
                        color = if (isEraserSelected) AuroraRoyalViolet else floatingPillBg,
                        border = BorderStroke(
                            1.4.dp,
                            if (isEraserSelected || showEraserMenu) AuroraRoyalViolet else floatingPillBorder
                        ),
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .size(28.dp)
                            .semantics { contentDescription = "Circular Area Eraser" }
                            .clickable {
                                isPanModeActive = false
                                if (selectedTool != StrokeTool.ERASER) {
                                    onSelectTool(StrokeTool.ERASER)
                                }
                                showEraserMenu = !showEraserMenu
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.AutoFixNormal,
                                contentDescription = null,
                                tint = if (isEraserSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    AuroraAnimatedDropdownMenu(
                        expanded = showEraserMenu,
                        onDismissRequest = { showEraserMenu = false },
                        anchorHeight = 28.dp,
                        minWidth = 148.dp
                    ) {
                        InkStrokeRenderer.ERASER_SIZE_PRESETS.forEachIndexed { idx, preset ->
                            val isSizeSelected = kotlin.math.abs(selectedEraserRadiusDp - preset.radiusDp) < 1f
                            val circleDiameter = when (idx) {
                                0 -> 8.dp
                                1 -> 13.dp
                                else -> 18.dp
                            }
                            DropdownMenuItem(
                                modifier = Modifier.semantics {
                                    contentDescription = "${preset.label} eraser circle"
                                },
                                text = {
                                    Text(
                                        text = preset.label,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSizeSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSizeSelected) AuroraRoyalViolet else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                leadingIcon = {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.size(20.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(circleDiameter)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isSizeSelected) {
                                                        AuroraRoyalViolet.copy(alpha = 0.22f)
                                                    } else {
                                                        Color.Transparent
                                                    }
                                                )
                                                .border(
                                                    width = 1.6.dp,
                                                    color = if (isSizeSelected) {
                                                        AuroraRoyalViolet
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                                    },
                                                    shape = CircleShape
                                                )
                                        )
                                    }
                                },
                                trailingIcon = {
                                    if (isSizeSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Selected eraser size",
                                            tint = AuroraRoyalViolet,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                },
                                onClick = {
                                    isPanModeActive = false
                                    onSelectEraserRadius(preset.radiusDp)
                                    if (selectedTool != StrokeTool.ERASER) {
                                        onSelectTool(StrokeTool.ERASER)
                                    }
                                    showEraserMenu = false
                                }
                            )
                        }
                    }
                }
            }

            @Composable
            fun ColorPickerDropdownButton() {
                var showColorMenu by remember { mutableStateOf(false) }
                val rainbowBrush = remember {
                    Brush.sweepGradient(
                        listOf(
                            Color(0xFFEF4444),
                            Color(0xFFF59E0B),
                            Color(0xFF10B981),
                            Color(0xFF3B82F6),
                            Color(0xFF8B5CF6),
                            Color(0xFFEC4899),
                            Color(0xFFEF4444)
                        )
                    )
                }

                Box {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .shadow(3.dp, CircleShape)
                            .clip(CircleShape)
                            .background(rainbowBrush)
                            .padding(2.5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(1.5.dp)
                            .clip(CircleShape)
                            .background(Color(selectedColorArgb))
                            .semantics { contentDescription = "Choose ink color" }
                            .clickable { showColorMenu = !showColorMenu }
                    ) {}

                    AuroraAnimatedDropdownMenu(
                        expanded = showColorMenu,
                        onDismissRequest = { showColorMenu = false },
                        anchorHeight = 28.dp,
                        minWidth = 164.dp
                    ) {
                        InkStrokeRenderer.COLOR_PRESETS.forEach { preset ->
                            val isSelected = selectedColorArgb == preset.argb
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = preset.label,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) AuroraRoyalViolet else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(Color(preset.argb))
                                            .border(
                                                width = if (isSelected) 2.dp else 1.dp,
                                                color = if (isSelected) AuroraRoyalViolet else Color.Black.copy(alpha = 0.2f),
                                                shape = CircleShape
                                            )
                                    )
                                },
                                trailingIcon = {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Selected color",
                                            tint = AuroraRoyalViolet,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                },
                                onClick = {
                                    onSelectColor(preset.argb)
                                    isPanModeActive = false
                                    if (selectedTool != StrokeTool.PEN) {
                                        onSelectTool(StrokeTool.PEN)
                                    }
                                    showColorMenu = false
                                }
                            )
                        }
                    }
                }
            }

            @Composable
            fun BrushSizeDropdownButton() {
                var showWidthMenu by remember { mutableStateOf(false) }
                val triggerDotSize = (selectedWidthPx * 1.15f).coerceIn(4f, 15f).dp
                val isDarkTheme = LocalAuroraDarkTheme.current
                val adaptiveBrushColor = if (isDarkTheme) Color.White else Color(0xFF1E1A24)

                Box {
                    Surface(
                        shape = CircleShape,
                        color = floatingPillBg,
                        border = BorderStroke(
                            1.4.dp,
                            if (isPenSelected || showWidthMenu) AuroraRoyalViolet else floatingPillBorder
                        ),
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .size(28.dp)
                            .semantics { contentDescription = "Choose brush size" }
                            .clickable { showWidthMenu = !showWidthMenu }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(triggerDotSize)
                                    .clip(CircleShape)
                                    .background(adaptiveBrushColor)
                            )
                        }
                    }

                    AuroraAnimatedDropdownMenu(
                        expanded = showWidthMenu,
                        onDismissRequest = { showWidthMenu = false },
                        anchorHeight = 28.dp,
                        minWidth = 120.dp
                    ) {
                        InkStrokeRenderer.WIDTH_PRESETS.forEach { preset ->
                            val isSelected = kotlin.math.abs(selectedWidthPx - preset.widthPx) < 0.2f
                            val strokeStrokePx = preset.widthPx
                            DropdownMenuItem(
                                modifier = Modifier
                                    .background(
                                        if (isSelected) {
                                            AuroraRoyalViolet.copy(alpha = if (isDarkTheme) 0.22f else 0.10f)
                                        } else {
                                            Color.Transparent
                                        }
                                    )
                                    .semantics {
                                        contentDescription = "${preset.label} brush size"
                                    },
                                text = {
                                    // Little brushstroke illustration adapting to Dark/Light/System theme
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .width(68.dp)
                                            .height(24.dp)
                                    ) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val w = size.width
                                            val h = size.height
                                            val path = Path().apply {
                                                moveTo(w * 0.08f, h * 0.66f)
                                                cubicTo(
                                                    w * 0.30f, h * 0.14f,
                                                    w * 0.68f, h * 0.90f,
                                                    w * 0.92f, h * 0.34f
                                                )
                                            }
                                            drawPath(
                                                path = path,
                                                color = adaptiveBrushColor,
                                                style = Stroke(
                                                    width = strokeStrokePx.dp.toPx().coerceIn(2f, 15.dp.toPx()),
                                                    cap = StrokeCap.Round,
                                                    join = StrokeJoin.Round
                                                )
                                            )
                                        }
                                    }
                                },
                                trailingIcon = {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Selected brush size",
                                            tint = AuroraRoyalViolet,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                },
                                onClick = {
                                    onSelectWidth(preset.widthPx)
                                    isPanModeActive = false
                                    if (selectedTool != StrokeTool.PEN) {
                                        onSelectTool(StrokeTool.PEN)
                                    }
                                    showWidthMenu = false
                                }
                            )
                        }
                    }
                }
            }

            @Composable
            fun PaperBackgroundDropdownButton() {
                var showPaperMenu by remember { mutableStateOf(false) }
                val chevronRotation by animateFloatAsState(
                    targetValue = if (showPaperMenu) 180f else 0f,
                    animationSpec = tween(durationMillis = 175),
                    label = "paperMenuChevron"
                )
                val paperOptions = remember {
                    listOf(
                        Triple(PageBackground.BLANK, "Blank", Icons.Default.LayersClear),
                        Triple(PageBackground.RULED, "Ruled", Icons.Default.HorizontalRule),
                        Triple(PageBackground.GRID, "Grid", Icons.Default.GridOn)
                    )
                }
                val currentOption = paperOptions.firstOrNull { it.first == pageBackground } ?: paperOptions[1]

                Box {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = floatingPillBg,
                        border = BorderStroke(
                            1.dp,
                            if (showPaperMenu) AuroraRoyalViolet else floatingPillBorder
                        ),
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .semantics { contentDescription = "Choose paper style" }
                            .clickable { showPaperMenu = !showPaperMenu }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = currentOption.third,
                                contentDescription = null,
                                tint = AuroraRoyalViolet,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = currentOption.second,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .size(14.dp)
                                    .rotate(chevronRotation)
                            )
                        }
                    }

                    AuroraAnimatedDropdownMenu(
                        expanded = showPaperMenu,
                        onDismissRequest = { showPaperMenu = false },
                        anchorHeight = 28.dp,
                        minWidth = 138.dp,
                        alignEnd = true
                    ) {
                        paperOptions.forEach { (bg, label, icon) ->
                            val isSelected = pageBackground == bg
                            DropdownMenuItem(
                                modifier = Modifier.semantics {
                                    contentDescription = "$label paper"
                                },
                                text = {
                                    Text(
                                        text = label,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) AuroraRoyalViolet else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (isSelected) AuroraRoyalViolet else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                trailingIcon = {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Selected paper style",
                                            tint = AuroraRoyalViolet,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                },
                                onClick = {
                                    onSelectBackground(bg)
                                    showPaperMenu = false
                                }
                            )
                        }
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .zIndex(2f)
                    .padding(top = topBarOverlayPadding)
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
            ) {
                val isWide = maxWidth >= 560.dp
                if (isWide) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        PenButtonChip(compact = true)
                        EraserDropdownButton()
                        ColorPickerDropdownButton()
                        BrushSizeDropdownButton()
                        PaperBackgroundDropdownButton()
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PenButtonChip(compact = true)
                            EraserDropdownButton()
                            ColorPickerDropdownButton()
                            BrushSizeDropdownButton()
                        }
                        PaperBackgroundDropdownButton()
                    }
                }
            }
        }
    }
}

private fun extractRawInkPoint(
    event: MotionEvent,
    pointerIndex: Int,
    strokeStartMs: Long,
    pixelsPerUnit: Float,
    panXNorm: Float,
    panYNorm: Float
): InkPoint {
    val safePixels = max(1f, pixelsPerUnit)
    return InkPoint(
        x = event.getX(pointerIndex) / safePixels + panXNorm,
        y = event.getY(pointerIndex) / safePixels + panYNorm,
        t = max(0f, (event.eventTime - strokeStartMs).toFloat()),
        pressure = event.getPressure(pointerIndex).coerceIn(0.05f, 1f),
        tilt = event.getAxisValue(MotionEvent.AXIS_TILT, pointerIndex),
        orientation = event.getAxisValue(MotionEvent.AXIS_ORIENTATION, pointerIndex)
    )
}
