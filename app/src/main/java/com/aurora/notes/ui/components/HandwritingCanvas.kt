package com.aurora.notes.ui.components

import android.view.MotionEvent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixNormal
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

private data class PendingStrokeOverlay(
    val points: List<InkPoint>,
    val colorArgb: Int,
    val baseWidthPx: Float,
    val minPointCount: Int
)

private enum class HandwritingRollableMenu {
    ERASER,
    COLOR,
    WIDTH,
    PAPER
}

private val PAPER_MENU_OPTIONS: List<Triple<PageBackground, String, ImageVector>> = listOf(
    Triple(PageBackground.BLANK, "Blank", Icons.Default.LayersClear),
    Triple(PageBackground.RULED, "Ruled", Icons.Default.HorizontalRule),
    Triple(PageBackground.GRID, "Grid", Icons.Default.GridOn)
)

@Stable
private class HandwritingRollableMenuController {
    var mountedMenu by mutableStateOf<HandwritingRollableMenu?>(null)
    var isOpen by mutableStateOf(false)
    var rootBoxSize by mutableStateOf(IntSize(1, 1))
    var rootBoxBoundsInRoot by mutableStateOf<Rect?>(null)
    val anchorRects = mutableStateMapOf<HandwritingRollableMenu, Rect>()

    fun toggle(menu: HandwritingRollableMenu) {
        if (mountedMenu == menu && isOpen) {
            isOpen = false
        } else {
            mountedMenu = menu
            isOpen = true
        }
    }

    fun close() {
        isOpen = false
    }

    fun forceClear() {
        isOpen = false
        mountedMenu = null
    }
}

/**
 * Full-paper finger & stylus handwriting canvas powered by Compose Canvas + MotionEventPredictor,
 * instant stroke creation & persistence from ACTION_DOWN, zero-flicker pending stroke buffer,
 * swept circular-area erasing with 3 selectable circle sizes, render-time Catmull-Rom smoothing,
 * responsive portrait/landscape floating topbar & bottom-right actions, smooth rollable window
 * menus, and 2-pointer pinch-to-zoom when the bottom-left view/pan button is enabled.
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
    noteTitle: String = "Handwritten Note",
    noteTags: List<String> = emptyList(),
    canUndo: Boolean = false,
    canRedo: Boolean = false,
    isSavedClean: Boolean = true,
    showSavedIndicator: Boolean = false,
    showIntegratedHeader: Boolean = false,
    onBackClick: () -> Unit = {},
    onTitleClick: () -> Unit = {},
    onUndoClick: () -> Unit = {},
    onRedoClick: () -> Unit = {},
    onSaveClick: () -> Unit = {},
    onShareClick: () -> Unit = {},
    onToggleFullscreen: () -> Unit = {},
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
    val isDarkTheme = LocalAuroraDarkTheme.current
    val predictor = remember(view, isOpeningTransitionActive) {
        if (isOpeningTransitionActive) null else MotionEventPredictor.newInstance(view)
    }
    val canvasSizeState = remember { mutableStateOf(IntSize(1, 1)) }
    var canvasSize by canvasSizeState

    // Live raw active stroke points (captured without smoothing) + ephemeral predicted points
    val activeRawPoints = remember { mutableStateListOf<InkPoint>() }
    val predictedPreviewPoints = remember { mutableStateListOf<InkPoint>() }
    val pendingCommittedStrokes = remember { mutableStateMapOf<String, PendingStrokeOverlay>() }
    val activeStrokeIdState = remember { mutableStateOf<String?>(null) }
    var activeStrokeId by activeStrokeIdState
    var activeStrokeStartMs by remember { mutableLongStateOf(0L) }
    var lastLiveSyncMs by remember { mutableLongStateOf(0L) }
    var isStylusHoveringOrActive by remember { mutableStateOf(false) }
    var activePointerId by remember { mutableIntStateOf(MotionEvent.INVALID_POINTER_ID) }
    var isHardwareEraserActive by remember { mutableStateOf(false) }
    var activeGestureWasPan by remember { mutableStateOf(false) }
    val eraserHoverNormState = remember { mutableStateOf<Offset?>(null) }
    var eraserHoverNorm by eraserHoverNormState
    var lastEraserNorm by remember { mutableStateOf<Offset?>(null) }
    var workingErasePool by remember { mutableStateOf<MutableList<InkStroke>?>(null) }

    // Canvas zoom & pan state (MIN 0.40x expands writing canvas 2.5x wider, MAX 2.50x)
    val canvasZoomScaleState = remember { mutableFloatStateOf(InkStrokeRenderer.DEFAULT_CANVAS_ZOOM) }
    var canvasZoomScale by canvasZoomScaleState
    val canvasPanXNormState = remember { mutableFloatStateOf(0f) }
    var canvasPanXNorm by canvasPanXNormState
    val canvasPanYNormState = remember { mutableFloatStateOf(0f) }
    var canvasPanYNorm by canvasPanYNormState
    var isPanModeActive by remember { mutableStateOf(false) }
    var lastPanScreenPos by remember { mutableStateOf<Offset?>(null) }
    var isPinchingGesture by remember { mutableStateOf(false) }
    var pinchPointerId1 by remember { mutableIntStateOf(MotionEvent.INVALID_POINTER_ID) }
    var pinchPointerId2 by remember { mutableIntStateOf(MotionEvent.INVALID_POINTER_ID) }
    var lastPinchDistPx by remember { mutableFloatStateOf(0f) }
    var lastPinchMidPx by remember { mutableStateOf<Offset?>(null) }

    // Isolated rollable dropdown menu state (toggling menus never recomposes the ink Canvas)
    val menuController = remember { HandwritingRollableMenuController() }

    LaunchedEffect(isFullscreenFocus) {
        if (isFullscreenFocus) {
            menuController.forceClear()
        }
    }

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
    val selectedColorState = rememberUpdatedState(selectedColorArgb)
    val selectedWidthState = rememberUpdatedState(selectedWidthPx)
    val selectedEraserRadiusDpState = rememberUpdatedState(selectedEraserRadiusDp)
    val currentSelectedColor by selectedColorState
    val currentSelectedWidth by selectedWidthState
    val currentSelectedEraserRadiusDp by selectedEraserRadiusDpState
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged {
                if (menuController.rootBoxSize != it) {
                    menuController.rootBoxSize = it
                }
            }
            .onGloballyPositioned {
                val rect = it.boundsInRoot()
                if (menuController.rootBoxBoundsInRoot != rect) {
                    menuController.rootBoxBoundsInRoot = rect
                }
            }
    ) {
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
            val pointerModifier = remember(predictor, isReadOnly, density) {
                Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .onSizeChanged {
                        if (canvasSize != it) {
                            canvasSize = it
                        }
                    }
                    .then(
                        if (isReadOnly) {
                            Modifier
                        } else {
                            Modifier.pointerInteropFilter { event ->
                                if (event.pointerCount <= 0) return@pointerInteropFilter true
                                val widthPx = max(1f, canvasSize.width.toFloat())
                                val heightPx = max(1f, canvasSize.height.toFloat())
                                val zoomNow = InkStrokeRenderer.clampContinuousCanvasZoom(currentZoomScale)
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

                                // Two-pointer pinch-to-zoom (hands and/or stylus) when bottom-left View/Pan button is active
                                if (currentIsPanMode && event.actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
                                    if (event.pointerCount >= 2 && !isPinchingGesture) {
                                        val firstId = if (
                                            activePointerId != MotionEvent.INVALID_POINTER_ID &&
                                            event.findPointerIndex(activePointerId) >= 0 &&
                                            activePointerId != actionPointerId
                                        ) {
                                            activePointerId
                                        } else {
                                            var fallbackId = MotionEvent.INVALID_POINTER_ID
                                            for (i in 0 until event.pointerCount) {
                                                val candidate = event.getPointerId(i)
                                                if (candidate != actionPointerId) {
                                                    fallbackId = candidate
                                                    break
                                                }
                                            }
                                            fallbackId
                                        }
                                        val idx1 = event.findPointerIndex(firstId)
                                        val idx2 = event.findPointerIndex(actionPointerId)
                                        if (idx1 >= 0 && idx2 >= 0) {
                                            val p1 = Offset(event.getX(idx1), event.getY(idx1))
                                            val p2 = Offset(event.getX(idx2), event.getY(idx2))
                                            isPinchingGesture = true
                                            activeGestureWasPan = true
                                            pinchPointerId1 = firstId
                                            pinchPointerId2 = actionPointerId
                                            lastPinchDistPx = hypot(p2.x - p1.x, p2.y - p1.y)
                                            lastPinchMidPx = Offset((p1.x + p2.x) * 0.5f, (p1.y + p2.y) * 0.5f)
                                            lastPanScreenPos = null
                                        }
                                    }
                                    return@pointerInteropFilter true
                                }

                                // Ignore secondary fingers while drawing/erasing (when NOT in pinch/view mode)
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

                                // Smart palm rejection during drawing/erasing; disabled in view/pan mode so finger+stylus pinches work
                                if (!currentIsPanMode && toolType == MotionEvent.TOOL_TYPE_FINGER && isStylusHoveringOrActive) {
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
                                isHardwareEraserActive = !currentIsPanMode && toolType == MotionEvent.TOOL_TYPE_ERASER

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
                                    isPinchingGesture = false
                                    pinchPointerId1 = MotionEvent.INVALID_POINTER_ID
                                    pinchPointerId2 = MotionEvent.INVALID_POINTER_ID
                                    lastPinchDistPx = 0f
                                    lastPinchMidPx = null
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

                                        if (currentIsPanMode) {
                                            activeGestureWasPan = true
                                            isPinchingGesture = false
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
                                        if (currentIsPanMode && isPinchingGesture && event.pointerCount >= 2) {
                                            val idx1 = event.findPointerIndex(pinchPointerId1)
                                            val idx2 = event.findPointerIndex(pinchPointerId2)
                                            if (idx1 >= 0 && idx2 >= 0) {
                                                val p1 = Offset(event.getX(idx1), event.getY(idx1))
                                                val p2 = Offset(event.getX(idx2), event.getY(idx2))
                                                val currDist = hypot(p2.x - p1.x, p2.y - p1.y)
                                                val currMid = Offset((p1.x + p2.x) * 0.5f, (p1.y + p2.y) * 0.5f)
                                                val prevMid = lastPinchMidPx ?: currMid
                                                if (lastPinchDistPx >= 4f && currDist >= 4f) {
                                                    val res = InkStrokeRenderer.computePinchZoomAndPan(
                                                        prevDistPx = lastPinchDistPx,
                                                        currDistPx = currDist,
                                                        prevMidScreenPx = prevMid,
                                                        currMidScreenPx = currMid,
                                                        currentZoom = canvasZoomScale,
                                                        currentPanXNorm = canvasPanXNorm,
                                                        currentPanYNorm = canvasPanYNorm,
                                                        viewportWidthPx = widthPx,
                                                        viewportHeightPx = heightPx
                                                    )
                                                    canvasZoomScale = res.zoomScale
                                                    canvasPanXNorm = res.panXNorm
                                                    canvasPanYNorm = res.panYNorm
                                                }
                                                lastPinchDistPx = currDist
                                                lastPinchMidPx = currMid
                                            }
                                            return@pointerInteropFilter true
                                        }

                                        if (activePointerId == MotionEvent.INVALID_POINTER_ID) return@pointerInteropFilter true
                                        val pIdx = event.findPointerIndex(activePointerId)
                                        if (pIdx < 0 || pIdx >= event.pointerCount) return@pointerInteropFilter true

                                        if (currentIsPanMode) {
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
                                        if (isPinchingGesture && (actionPointerId == pinchPointerId1 || actionPointerId == pinchPointerId2)) {
                                            val survivingId = if (actionPointerId == pinchPointerId1) pinchPointerId2 else pinchPointerId1
                                            val survIdx = event.findPointerIndex(survivingId)
                                            isPinchingGesture = false
                                            pinchPointerId1 = MotionEvent.INVALID_POINTER_ID
                                            pinchPointerId2 = MotionEvent.INVALID_POINTER_ID
                                            lastPinchDistPx = 0f
                                            lastPinchMidPx = null
                                            if (survIdx >= 0) {
                                                activePointerId = survivingId
                                                activeGestureWasPan = true
                                                lastPanScreenPos = Offset(event.getX(survIdx), event.getY(survIdx))
                                            }
                                        } else if (actionPointerId == activePointerId) {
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
            }

            val decodePointsStable = remember { { s: InkStroke -> decodeCachedPoints(s) } }
            val getUnitSamplesStable = remember {
                { s: InkStroke, pts: List<InkPoint> -> getCachedUnitSamples(s, pts) }
            }

            HandwritingInkPaperCanvas(
                strokes = strokes,
                pageBackground = pageBackground,
                activeStrokeIdState = activeStrokeIdState,
                activeRawPoints = activeRawPoints,
                predictedPreviewPoints = predictedPreviewPoints,
                pendingCommittedStrokes = pendingCommittedStrokes,
                eraserHoverNormState = eraserHoverNormState,
                selectedColorArgbState = selectedColorState,
                selectedWidthPxState = selectedWidthState,
                selectedEraserRadiusDpState = selectedEraserRadiusDpState,
                canvasZoomScaleState = canvasZoomScaleState,
                canvasPanXNormState = canvasPanXNormState,
                canvasPanYNormState = canvasPanYNormState,
                decodeCachedPoints = decodePointsStable,
                getCachedUnitSamples = getUnitSamplesStable,
                modifier = pointerModifier
            )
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
                shadowElevation = 0.dp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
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

        // Transparent Floating Handwriting Controls Overlay (hidden in Fullscreen so selector buttons take zero space)
        if (!isReadOnly && !isFullscreenFocus) {
            val clearPanMode = remember { { isPanModeActive = false } }
            HandwritingControlsOverlay(
                menuController = menuController,
                pageBackground = pageBackground,
                selectedTool = selectedTool,
                selectedColorArgb = selectedColorArgb,
                selectedWidthPx = selectedWidthPx,
                isHardwareEraserActive = isHardwareEraserActive,
                isPanModeActive = isPanModeActive,
                isDarkTheme = isDarkTheme,
                showIntegratedHeader = showIntegratedHeader,
                topBarOverlayPadding = topBarOverlayPadding,
                noteTitle = noteTitle,
                canUndo = canUndo,
                canRedo = canRedo,
                isSavedClean = isSavedClean,
                showSavedIndicator = showSavedIndicator,
                onBackClick = onBackClick,
                onTitleClick = onTitleClick,
                onUndoClick = onUndoClick,
                onRedoClick = onRedoClick,
                onSaveClick = onSaveClick,
                onShareClick = onShareClick,
                onToggleFullscreen = onToggleFullscreen,
                onSelectTool = onSelectTool,
                onClearPanMode = clearPanMode
            )

            // Rollable overlay host (reads controller without triggering Canvas recomposition)
            HandwritingRollableMenuOverlay(
                controller = menuController,
                isDarkTheme = isDarkTheme,
                selectedTool = selectedTool,
                selectedColorArgb = selectedColorArgb,
                selectedWidthPx = selectedWidthPx,
                selectedEraserRadiusDp = selectedEraserRadiusDp,
                pageBackground = pageBackground,
                onSelectTool = onSelectTool,
                onSelectColor = onSelectColor,
                onSelectWidth = onSelectWidth,
                onSelectEraserRadius = onSelectEraserRadius,
                onSelectBackground = onSelectBackground,
                onClearPanMode = clearPanMode
            )
        }
    }
}

@Composable
private fun HandwritingInkPaperCanvas(
    strokes: List<InkStroke>,
    pageBackground: PageBackground,
    activeStrokeIdState: State<String?>,
    activeRawPoints: List<InkPoint>,
    predictedPreviewPoints: List<InkPoint>,
    pendingCommittedStrokes: Map<String, PendingStrokeOverlay>,
    eraserHoverNormState: State<Offset?>,
    selectedColorArgbState: State<Int>,
    selectedWidthPxState: State<Float>,
    selectedEraserRadiusDpState: State<Float>,
    canvasZoomScaleState: State<Float>,
    canvasPanXNormState: State<Float>,
    canvasPanYNormState: State<Float>,
    decodeCachedPoints: (InkStroke) -> List<InkPoint>,
    getCachedUnitSamples: (InkStroke, List<InkPoint>) -> List<SmoothedRenderSample>,
    modifier: Modifier = Modifier
) {
    val visibleStrokes by remember(strokes) {
        derivedStateOf {
            val currentLiveId = activeStrokeIdState.value
            strokes
                .filter { !it.isErased && it.id != currentLiveId }
                .sortedBy { it.zOrder }
        }
    }

    Canvas(modifier = modifier) {
        clipRect {
            val zoomNow = canvasZoomScaleState.value
            val panXNow = canvasPanXNormState.value
            val panYNow = canvasPanYNormState.value
            val safeZoom = InkStrokeRenderer.clampContinuousCanvasZoom(zoomNow)
            val pixelsPerUnit = max(1f, size.width * safeZoom)
            val widthScale = (size.width / 800f).coerceIn(0.45f, 2.2f)
            val offsetXPx = -panXNow * pixelsPerUnit
            val offsetYPx = -panYNow * pixelsPerUnit

            drawPaperBackground(
                background = pageBackground,
                zoomScale = safeZoom,
                panXNorm = panXNow,
                panYNorm = panYNow
            )

            val currentVisible = visibleStrokes
            val drawnStrokeIds = HashSet<String>(currentVisible.size)
            for (stroke in currentVisible) {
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
                        panXNorm = panXNow,
                        panYNorm = panYNow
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
                    colorArgb = selectedColorArgbState.value,
                    baseWidthPx = selectedWidthPxState.value,
                    zoomScale = safeZoom,
                    panXNorm = panXNow,
                    panYNorm = panYNow
                )
            }

            // Accurate circular eraser area reticle matching selected size
            eraserHoverNormState.value?.let { normPos ->
                val eraserRadiusPx = selectedEraserRadiusDpState.value.dp.toPx()
                val eraserRingStrokePx = 2.dp.toPx()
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

@Composable
private fun BoxScope.HandwritingControlsOverlay(
    menuController: HandwritingRollableMenuController,
    pageBackground: PageBackground,
    selectedTool: StrokeTool,
    selectedColorArgb: Int,
    selectedWidthPx: Float,
    isHardwareEraserActive: Boolean,
    isPanModeActive: Boolean,
    isDarkTheme: Boolean,
    showIntegratedHeader: Boolean,
    topBarOverlayPadding: Dp,
    noteTitle: String,
    canUndo: Boolean,
    canRedo: Boolean,
    isSavedClean: Boolean,
    showSavedIndicator: Boolean,
    onBackClick: () -> Unit,
    onTitleClick: () -> Unit,
    onUndoClick: () -> Unit,
    onRedoClick: () -> Unit,
    onSaveClick: () -> Unit,
    onShareClick: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onSelectTool: (StrokeTool) -> Unit,
    onClearPanMode: () -> Unit
) {
    val isEraserSelected = !isPanModeActive && (selectedTool == StrokeTool.ERASER || isHardwareEraserActive)
    val isPenSelected = !isPanModeActive && selectedTool == StrokeTool.PEN && !isHardwareEraserActive
    val floatingPillBg = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
    val floatingPillBorder = MaterialTheme.colorScheme.outline.copy(alpha = 0.58f)
    val adaptiveBrushColor = if (isDarkTheme) Color.White else Color(0xFF1E1A24)
    val triggerDotSize = (selectedWidthPx * 1.15f).coerceIn(4f, 15f).dp
    val currentPaperOption = PAPER_MENU_OPTIONS.firstOrNull { it.first == pageBackground } ?: PAPER_MENU_OPTIONS[1]

    val handlePenClick = remember(onClearPanMode, menuController, onSelectTool) {
        {
            onClearPanMode()
            menuController.close()
            onSelectTool(StrokeTool.PEN)
        }
    }
    val handleEraserClick = remember(onClearPanMode, menuController, onSelectTool, selectedTool) {
        {
            onClearPanMode()
            if (selectedTool != StrokeTool.ERASER) {
                onSelectTool(StrokeTool.ERASER)
            }
            menuController.toggle(HandwritingRollableMenu.ERASER)
        }
    }
    val handleColorClick = remember(menuController) {
        { menuController.toggle(HandwritingRollableMenu.COLOR) }
    }
    val handleBrushClick = remember(menuController) {
        { menuController.toggle(HandwritingRollableMenu.WIDTH) }
    }
    val handlePaperClick = remember(menuController) {
        { menuController.toggle(HandwritingRollableMenu.PAPER) }
    }

            if (showIntegratedHeader) {
                BoxWithConstraints(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .zIndex(4f)
                        .statusBarsPadding()
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                ) {
                    val isWide = maxWidth >= 560.dp
                    val toolChipSize = if (isWide) 28.dp else 26.dp

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = if (isWide) 16.dp else 8.dp,
                                    vertical = 6.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (isWide) 8.dp else 5.dp)
                        ) {
                            // Back + Title Pill (shrinks gracefully on narrow portrait so tools never clip)
                            Row(
                                modifier = Modifier.weight(1f, fill = true),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (isWide) 6.dp else 4.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = floatingPillBg,
                                    border = BorderStroke(1.dp, floatingPillBorder),
                                    shadowElevation = 0.dp,
                                    modifier = Modifier
                                        .size(if (isWide) 30.dp else 28.dp)
                                        .clickable { onBackClick() }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "Back",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = floatingPillBg,
                                    border = BorderStroke(1.dp, floatingPillBorder),
                                    shadowElevation = 0.dp,
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .widthIn(max = if (isWide) 185.dp else 118.dp)
                                        .clickable { onTitleClick() }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(
                                            horizontal = if (isWide) 8.dp else 6.dp,
                                            vertical = 4.dp
                                        ),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = "Edit Note Title & Tags",
                                            tint = AuroraRoyalViolet,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = noteTitle.ifBlank { "Handwritten Note" },
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp
                                            )
                                        )
                                    }
                                }

                                // Integrated Handwriting Tools in the transparent Topbar
                                Spacer(modifier = Modifier.width(if (isWide) 6.dp else 2.dp))
                                PenButtonChip(
                                    isSelected = isPenSelected,
                                    floatingPillBg = floatingPillBg,
                                    floatingPillBorder = floatingPillBorder,
                                    compact = !isWide,
                                    onClick = handlePenClick
                                )
                                EraserButtonChip(
                                    menuController = menuController,
                                    isSelected = isEraserSelected,
                                    floatingPillBg = floatingPillBg,
                                    floatingPillBorder = floatingPillBorder,
                                    buttonSize = toolChipSize,
                                    onClick = handleEraserClick
                                )
                                ColorPickerButtonChip(
                                    menuController = menuController,
                                    selectedColorArgb = selectedColorArgb,
                                    buttonSize = toolChipSize,
                                    onClick = handleColorClick
                                )
                                BrushSizeButtonChip(
                                    menuController = menuController,
                                    isPenSelected = isPenSelected,
                                    triggerDotSize = triggerDotSize,
                                    adaptiveBrushColor = adaptiveBrushColor,
                                    floatingPillBg = floatingPillBg,
                                    floatingPillBorder = floatingPillBorder,
                                    buttonSize = toolChipSize,
                                    onClick = handleBrushClick
                                )
                                if (isWide) {
                                    PaperBackgroundButtonChip(
                                        menuController = menuController,
                                        currentPaperOption = currentPaperOption,
                                        floatingPillBg = floatingPillBg,
                                        floatingPillBorder = floatingPillBorder,
                                        onClick = handlePaperClick
                                    )
                                }
                            }

                            // Right Topbar Actions: Saved? + Undo + Redo + Save
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (isWide) 6.dp else 4.dp)
                            ) {
                                if (showSavedIndicator) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = floatingPillBg,
                                        border = BorderStroke(1.dp, floatingPillBorder),
                                        shadowElevation = 0.dp
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = Color(0xFF10B981),
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Text(
                                                text = "Saved",
                                                maxLines = 1,
                                                softWrap = false,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 10.sp,
                                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                                                )
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = floatingPillBg,
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.outline.copy(alpha = if (canUndo) 0.58f else 0.30f)
                                    ),
                                    shadowElevation = 0.dp,
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clickable(enabled = canUndo) { onUndoClick() }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Undo,
                                            contentDescription = "Undo",
                                            modifier = Modifier.size(14.dp),
                                            tint = if (canUndo) AuroraRoyalViolet else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = floatingPillBg,
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.outline.copy(alpha = if (canRedo) 0.58f else 0.30f)
                                    ),
                                    shadowElevation = 0.dp,
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clickable(enabled = canRedo) { onRedoClick() }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Redo,
                                            contentDescription = "Redo",
                                            modifier = Modifier.size(14.dp),
                                            tint = if (canRedo) AuroraRoyalViolet else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isSavedClean) floatingPillBg else AuroraRoyalViolet,
                                    border = if (isSavedClean) BorderStroke(1.dp, floatingPillBorder) else null,
                                    shadowElevation = 0.dp,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clickable(enabled = !isSavedClean) { onSaveClick() }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = if (isSavedClean) "Saved" else "Save Note",
                                            modifier = Modifier.size(15.dp),
                                            tint = if (isSavedClean) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.42f) else Color.White
                                        )
                                    }
                                }
                            }
                        }

                        // On narrow Portrait phones, place Paper Style cleanly right below Undo/Redo/Save
                        if (!isWide) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = 8.dp, top = 2.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                PaperBackgroundButtonChip(
                                    menuController = menuController,
                                    currentPaperOption = currentPaperOption,
                                    floatingPillBg = floatingPillBg,
                                    floatingPillBorder = floatingPillBorder,
                                    onClick = handlePaperClick
                                )
                            }
                        }
                    }
                }

                // Bottom-Right Floating Share + Fullscreen Pill (matching Bottom-Left Zoom Pill)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                        .padding(end = 10.dp, bottom = 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable { onShareClick() }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Share Note",
                                tint = AuroraRoyalViolet,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable { onToggleFullscreen() }
                        ) {
                            Icon(
                                imageVector = Icons.Default.OpenInFull,
                                contentDescription = "Fullscreen Focus",
                                tint = AuroraRoyalViolet,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            } else {
                // Standalone palette overlay fallback when integrated header is disabled
                BoxWithConstraints(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .zIndex(2f)
                        .padding(top = topBarOverlayPadding)
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                ) {
                    val isWide = maxWidth >= 560.dp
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
                            PenButtonChip(
                                isSelected = isPenSelected,
                                floatingPillBg = floatingPillBg,
                                floatingPillBorder = floatingPillBorder,
                                compact = !isWide,
                                onClick = handlePenClick
                            )
                            EraserButtonChip(
                                menuController = menuController,
                                isSelected = isEraserSelected,
                                floatingPillBg = floatingPillBg,
                                floatingPillBorder = floatingPillBorder,
                                buttonSize = 28.dp,
                                onClick = handleEraserClick
                            )
                            ColorPickerButtonChip(
                                menuController = menuController,
                                selectedColorArgb = selectedColorArgb,
                                buttonSize = 28.dp,
                                onClick = handleColorClick
                            )
                            BrushSizeButtonChip(
                                menuController = menuController,
                                isPenSelected = isPenSelected,
                                triggerDotSize = triggerDotSize,
                                adaptiveBrushColor = adaptiveBrushColor,
                                floatingPillBg = floatingPillBg,
                                floatingPillBorder = floatingPillBorder,
                                buttonSize = 28.dp,
                                onClick = handleBrushClick
                            )
                        }
                        PaperBackgroundButtonChip(
                            menuController = menuController,
                            currentPaperOption = currentPaperOption,
                            floatingPillBg = floatingPillBg,
                            floatingPillBorder = floatingPillBorder,
                            onClick = handlePaperClick
                        )
                    }
                }
            }
}

@Composable
private fun PenButtonChip(
    isSelected: Boolean,
    floatingPillBg: Color,
    floatingPillBorder: Color,
    compact: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (isSelected) AuroraRoyalViolet else floatingPillBg,
        border = BorderStroke(
            1.dp,
            if (isSelected) AuroraRoyalViolet else floatingPillBorder
        ),
        shadowElevation = 0.dp,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(
                horizontal = if (compact) 7.dp else 10.dp,
                vertical = if (compact) 5.dp else 6.dp
            )
        ) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = "Handwriting Pen",
                tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = "Pen",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun EraserButtonChip(
    menuController: HandwritingRollableMenuController,
    isSelected: Boolean,
    floatingPillBg: Color,
    floatingPillBorder: Color,
    buttonSize: Dp,
    onClick: () -> Unit
) {
    val isMenuActive = menuController.mountedMenu == HandwritingRollableMenu.ERASER && menuController.isOpen
    Surface(
        shape = CircleShape,
        color = if (isSelected) AuroraRoyalViolet else floatingPillBg,
        border = BorderStroke(
            1.4.dp,
            if (isSelected || isMenuActive) AuroraRoyalViolet else floatingPillBorder
        ),
        shadowElevation = 0.dp,
        modifier = Modifier
            .size(buttonSize)
            .onGloballyPositioned { coords ->
                val rect = coords.boundsInRoot()
                if (menuController.anchorRects[HandwritingRollableMenu.ERASER] != rect) {
                    menuController.anchorRects[HandwritingRollableMenu.ERASER] = rect
                }
            }
            .semantics { contentDescription = "Circular Area Eraser" }
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.AutoFixNormal,
                contentDescription = null,
                tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun ColorPickerButtonChip(
    menuController: HandwritingRollableMenuController,
    selectedColorArgb: Int,
    buttonSize: Dp,
    onClick: () -> Unit
) {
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
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(buttonSize)
            .onGloballyPositioned { coords ->
                val rect = coords.boundsInRoot()
                if (menuController.anchorRects[HandwritingRollableMenu.COLOR] != rect) {
                    menuController.anchorRects[HandwritingRollableMenu.COLOR] = rect
                }
            }
            .clip(CircleShape)
            .background(rainbowBrush)
            .padding(2.5.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .padding(1.5.dp)
            .clip(CircleShape)
            .background(Color(selectedColorArgb))
            .semantics { contentDescription = "Choose ink color" }
            .clickable(onClick = onClick)
    ) {}
}

@Composable
private fun BrushSizeButtonChip(
    menuController: HandwritingRollableMenuController,
    isPenSelected: Boolean,
    triggerDotSize: Dp,
    adaptiveBrushColor: Color,
    floatingPillBg: Color,
    floatingPillBorder: Color,
    buttonSize: Dp,
    onClick: () -> Unit
) {
    val isMenuActive = menuController.mountedMenu == HandwritingRollableMenu.WIDTH && menuController.isOpen
    Surface(
        shape = CircleShape,
        color = floatingPillBg,
        border = BorderStroke(
            1.4.dp,
            if (isPenSelected || isMenuActive) AuroraRoyalViolet else floatingPillBorder
        ),
        shadowElevation = 0.dp,
        modifier = Modifier
            .size(buttonSize)
            .onGloballyPositioned { coords ->
                val rect = coords.boundsInRoot()
                if (menuController.anchorRects[HandwritingRollableMenu.WIDTH] != rect) {
                    menuController.anchorRects[HandwritingRollableMenu.WIDTH] = rect
                }
            }
            .semantics { contentDescription = "Choose brush size" }
            .clickable(onClick = onClick)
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
}

@Composable
private fun PaperBackgroundButtonChip(
    menuController: HandwritingRollableMenuController,
    currentPaperOption: Triple<PageBackground, String, ImageVector>,
    floatingPillBg: Color,
    floatingPillBorder: Color,
    onClick: () -> Unit
) {
    val isMenuActive = menuController.mountedMenu == HandwritingRollableMenu.PAPER && menuController.isOpen
    val chevronAnim = remember { Animatable(if (isMenuActive) 180f else 0f) }
    LaunchedEffect(isMenuActive) {
        chevronAnim.animateTo(
            targetValue = if (isMenuActive) 180f else 0f,
            animationSpec = tween(durationMillis = 155)
        )
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = floatingPillBg,
        border = BorderStroke(
            1.dp,
            if (isMenuActive) AuroraRoyalViolet else floatingPillBorder
        ),
        shadowElevation = 0.dp,
        modifier = Modifier
            .onGloballyPositioned { coords ->
                val rect = coords.boundsInRoot()
                if (menuController.anchorRects[HandwritingRollableMenu.PAPER] != rect) {
                    menuController.anchorRects[HandwritingRollableMenu.PAPER] = rect
                }
            }
            .semantics { contentDescription = "Choose paper style" }
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            Icon(
                imageVector = currentPaperOption.third,
                contentDescription = null,
                tint = AuroraRoyalViolet,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = currentPaperOption.second,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                modifier = Modifier
                    .size(14.dp)
                    .graphicsLayer { rotationZ = chevronAnim.value }
            )
        }
    }
}

@Composable
private fun HandwritingRollableMenuOverlay(
    controller: HandwritingRollableMenuController,
    isDarkTheme: Boolean,
    selectedTool: StrokeTool,
    selectedColorArgb: Int,
    selectedWidthPx: Float,
    selectedEraserRadiusDp: Float,
    pageBackground: PageBackground,
    onSelectTool: (StrokeTool) -> Unit,
    onSelectColor: (Int) -> Unit,
    onSelectWidth: (Float) -> Unit,
    onSelectEraserRadius: (Float) -> Unit,
    onSelectBackground: (PageBackground) -> Unit,
    onClearPanMode: () -> Unit
) {
    val activeMenu = controller.mountedMenu ?: return
    val isMenuOpen = controller.isOpen
    val density = LocalDensity.current
    val adaptiveBrushColor = if (isDarkTheme) Color.White else Color(0xFF1E1A24)
    val currentPaperOption = PAPER_MENU_OPTIONS.firstOrNull { it.first == pageBackground } ?: PAPER_MENU_OPTIONS[1]

    val rollOpenEasing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
    val rollCloseEasing = remember { CubicBezierEasing(0.4f, 0f, 1f, 1f) }
    val rollProgress = remember(activeMenu) { Animatable(0f) }

    LaunchedEffect(isMenuOpen, activeMenu) {
        if (isMenuOpen) {
            rollProgress.snapTo(0f)
            rollProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 160, easing = rollOpenEasing)
            )
        } else {
            rollProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 130, easing = rollCloseEasing)
            )
            if (!controller.isOpen) {
                controller.mountedMenu = null
            }
        }
    }

    val purpleAccent = if (isDarkTheme) Color(0xFFC296FD) else AuroraRoyalViolet
    val cardBackground = if (isDarkTheme) Color(0xFF211B2B) else Color(0xFFFFFFFF)
    val cardBorder = if (isDarkTheme) Color(0xFF3E3254) else Color(0xFFE3CFF9)
    val primaryText = if (isDarkTheme) Color(0xFFF7EEFC) else Color(0xFF1E1A24)
    val secondaryText = if (isDarkTheme) Color(0xFFA39BAC) else Color(0xFF797487)
    val dividerColor = if (isDarkTheme) Color(0xFF342A45) else Color(0xFFEDE4FA)
    val selectedRowTint = if (isDarkTheme) Color(0x732B1E3E) else Color(0x99F8F3FF)

    val menuWidthDp = when (activeMenu) {
        HandwritingRollableMenu.ERASER -> 176.dp
        HandwritingRollableMenu.COLOR -> 192.dp
        HandwritingRollableMenu.WIDTH -> 164.dp
        HandwritingRollableMenu.PAPER -> 168.dp
    }

    val anchorRect = controller.anchorRects[activeMenu]
    val rootBounds = controller.rootBoxBoundsInRoot
    val rootSize = controller.rootBoxSize
    val marginPx = with(density) { 10.dp.toPx() }
    val verticalGapPx = with(density) { 8.dp.toPx() }
    val dropDistancePx = with(density) { 6.dp.toPx() }
    val menuWidthPx = with(density) { menuWidthDp.toPx() }
    val rootW = max(1f, rootSize.width.toFloat())
    val rootH = max(1f, rootSize.height.toFloat())
    val computedAnchorY = if (anchorRect != null && rootBounds != null) {
        (anchorRect.bottom - rootBounds.top + verticalGapPx).coerceAtLeast(marginPx)
    } else {
        with(density) { 64.dp.toPx() }
    }
    val navBottomReservePx = with(density) { 14.dp.toPx() }
    val availableBelowPx = (rootH - computedAnchorY - navBottomReservePx).coerceAtLeast(with(density) { 140.dp.toPx() })
    val maxMenuHeightDp = with(density) { availableBelowPx.toDp() }
    val isCompactMenuHeight = availableBelowPx < with(density) { 295.dp.toPx() }
    val rowVerticalPad = if (isCompactMenuHeight) 7.dp else 9.5.dp
    val pivotXFraction = if (activeMenu == HandwritingRollableMenu.PAPER) 0.85f else 0.5f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(20f)
    ) {
        // Outside tap scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    controller.close()
                }
        )

        Box(
            modifier = Modifier
                .offset {
                    val liveAnchorRect = controller.anchorRects[activeMenu]
                    val liveRootBounds = controller.rootBoxBoundsInRoot
                    val liveRootW = max(1f, controller.rootBoxSize.width.toFloat())
                    val anchorX = if (liveAnchorRect != null && liveRootBounds != null) {
                        val localLeft = liveAnchorRect.left - liveRootBounds.left
                        val localRight = liveAnchorRect.right - liveRootBounds.left
                        val preferRight = activeMenu == HandwritingRollableMenu.PAPER || localLeft > liveRootW * 0.55f
                        val rawX = if (preferRight) localRight - menuWidthPx else localLeft
                        rawX.coerceIn(marginPx, max(marginPx, liveRootW - menuWidthPx - marginPx))
                    } else {
                        marginPx
                    }
                    val anchorY = if (liveAnchorRect != null && liveRootBounds != null) {
                        (liveAnchorRect.bottom - liveRootBounds.top + verticalGapPx).coerceAtLeast(marginPx)
                    } else {
                        computedAnchorY
                    }
                    IntOffset(anchorX.roundToInt(), anchorY.roundToInt())
                }
                .width(menuWidthDp)
                .heightIn(max = maxMenuHeightDp)
                .graphicsLayer {
                    val p = rollProgress.value
                    alpha = p
                    scaleY = 0.80f + 0.20f * p
                    translationY = -dropDistancePx * (1f - p)
                    transformOrigin = TransformOrigin(pivotXFraction, 0f)
                }
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = cardBackground,
                border = BorderStroke(1.2.dp, cardBorder),
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = if (isCompactMenuHeight) 5.dp else 8.dp)
                ) {
                    // Rollable Window Header Row (always visible above scrollable options)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { controller.close() }
                            .padding(
                                horizontal = 14.dp,
                                vertical = if (isCompactMenuHeight) 6.dp else 8.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val (headerTitle, headerSub) = when (activeMenu) {
                            HandwritingRollableMenu.ERASER -> "Eraser" to (
                                InkStrokeRenderer.ERASER_SIZE_PRESETS.firstOrNull {
                                    kotlin.math.abs(selectedEraserRadiusDp - it.radiusDp) < 1f
                                }?.label ?: "Medium"
                            )
                            HandwritingRollableMenu.COLOR -> "Ink color" to (
                                InkStrokeRenderer.COLOR_PRESETS.firstOrNull {
                                    it.argb == selectedColorArgb
                                }?.label ?: "Custom"
                            )
                            HandwritingRollableMenu.WIDTH -> "Brush size" to (
                                InkStrokeRenderer.WIDTH_PRESETS.firstOrNull {
                                    kotlin.math.abs(selectedWidthPx - it.widthPx) < 0.2f
                                }?.label ?: "Medium"
                            )
                            HandwritingRollableMenu.PAPER -> "Paper style" to currentPaperOption.second
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = headerTitle,
                                color = primaryText,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 17.sp
                            )
                            Text(
                                text = headerSub,
                                color = secondaryText,
                                fontSize = 11.sp,
                                lineHeight = 14.sp
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowUp,
                            contentDescription = "Collapse menu",
                            tint = secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp),
                        thickness = 1.dp,
                        color = dividerColor
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        when (activeMenu) {
                            HandwritingRollableMenu.ERASER -> {
                                InkStrokeRenderer.ERASER_SIZE_PRESETS.forEachIndexed { idx, preset ->
                                    val isSizeSelected = kotlin.math.abs(selectedEraserRadiusDp - preset.radiusDp) < 1f
                                    val circleDiameter = when (idx) {
                                        0 -> 8.dp
                                        1 -> 13.dp
                                        else -> 18.dp
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (isSizeSelected) selectedRowTint else Color.Transparent)
                                            .semantics { contentDescription = "${preset.label} eraser circle" }
                                            .clickable {
                                                onClearPanMode()
                                                onSelectEraserRadius(preset.radiusDp)
                                                if (selectedTool != StrokeTool.ERASER) {
                                                    onSelectTool(StrokeTool.ERASER)
                                                }
                                                controller.close()
                                            }
                                            .padding(horizontal = 14.dp, vertical = rowVerticalPad),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.size(20.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(circleDiameter)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isSizeSelected) purpleAccent.copy(alpha = 0.22f) else Color.Transparent
                                                        )
                                                        .border(
                                                            width = 1.6.dp,
                                                            color = if (isSizeSelected) purpleAccent else primaryText.copy(alpha = 0.7f),
                                                            shape = CircleShape
                                                        )
                                                )
                                            }
                                            Text(
                                                text = preset.label,
                                                fontSize = 13.5.sp,
                                                fontWeight = if (isSizeSelected) FontWeight.SemiBold else FontWeight.Medium,
                                                color = if (isSizeSelected) purpleAccent else primaryText
                                            )
                                        }
                                        if (isSizeSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected eraser size",
                                                tint = purpleAccent,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            HandwritingRollableMenu.COLOR -> {
                                InkStrokeRenderer.COLOR_PRESETS.forEach { preset ->
                                    val isSelected = selectedColorArgb == preset.argb
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (isSelected) selectedRowTint else Color.Transparent)
                                            .clickable {
                                                onSelectColor(preset.argb)
                                                onClearPanMode()
                                                if (selectedTool != StrokeTool.PEN) {
                                                    onSelectTool(StrokeTool.PEN)
                                                }
                                                controller.close()
                                            }
                                            .padding(horizontal = 14.dp, vertical = rowVerticalPad),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(preset.argb))
                                                    .border(
                                                        width = if (isSelected) 2.dp else 1.dp,
                                                        color = if (isSelected) purpleAccent else primaryText.copy(alpha = 0.22f),
                                                        shape = CircleShape
                                                    )
                                            )
                                            Text(
                                                text = preset.label,
                                                fontSize = 13.5.sp,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                                color = if (isSelected) purpleAccent else primaryText
                                            )
                                        }
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected color",
                                                tint = purpleAccent,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            HandwritingRollableMenu.WIDTH -> {
                                InkStrokeRenderer.WIDTH_PRESETS.forEach { preset ->
                                    val isSelected = kotlin.math.abs(selectedWidthPx - preset.widthPx) < 0.2f
                                    val strokeStrokePx = preset.widthPx
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (isSelected) selectedRowTint else Color.Transparent)
                                            .semantics { contentDescription = "${preset.label} brush size" }
                                            .clickable {
                                                onSelectWidth(preset.widthPx)
                                                onClearPanMode()
                                                if (selectedTool != StrokeTool.PEN) {
                                                    onSelectTool(StrokeTool.PEN)
                                                }
                                                controller.close()
                                            }
                                            .padding(horizontal = 14.dp, vertical = rowVerticalPad),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .width(84.dp)
                                                .height(22.dp)
                                        ) {
                                            val strokeCurvePath = remember { Path() }
                                            val strokeWidthPx = with(density) {
                                                strokeStrokePx.dp.toPx().coerceIn(2f, 15.dp.toPx())
                                            }
                                            val strokeStyle = remember(strokeWidthPx) {
                                                Stroke(
                                                    width = strokeWidthPx,
                                                    cap = StrokeCap.Round,
                                                    join = StrokeJoin.Round
                                                )
                                            }
                                            Canvas(modifier = Modifier.fillMaxSize()) {
                                                val w = size.width
                                                val h = size.height
                                                strokeCurvePath.reset()
                                                strokeCurvePath.moveTo(w * 0.08f, h * 0.66f)
                                                strokeCurvePath.cubicTo(
                                                    w * 0.30f, h * 0.14f,
                                                    w * 0.68f, h * 0.90f,
                                                    w * 0.92f, h * 0.34f
                                                )
                                                drawPath(
                                                    path = strokeCurvePath,
                                                    color = adaptiveBrushColor,
                                                    style = strokeStyle
                                                )
                                            }
                                        }
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected brush size",
                                                tint = purpleAccent,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            HandwritingRollableMenu.PAPER -> {
                                PAPER_MENU_OPTIONS.forEach { (bg, label, icon) ->
                                    val isSelected = pageBackground == bg
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (isSelected) selectedRowTint else Color.Transparent)
                                            .semantics { contentDescription = "$label paper" }
                                            .clickable {
                                                onSelectBackground(bg)
                                                controller.close()
                                            }
                                            .padding(horizontal = 14.dp, vertical = rowVerticalPad),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                tint = if (isSelected) purpleAccent else primaryText.copy(alpha = 0.72f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = label,
                                                fontSize = 13.5.sp,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                                color = if (isSelected) purpleAccent else primaryText
                                            )
                                        }
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected paper style",
                                                tint = purpleAccent,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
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
