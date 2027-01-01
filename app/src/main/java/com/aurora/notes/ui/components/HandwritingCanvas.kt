package com.aurora.notes.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Color as AndroidColor
import android.graphics.Path as AndroidPath
import android.view.MotionEvent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Draw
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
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
import androidx.compose.foundation.Canvas
import androidx.input.motionprediction.MotionEventPredictor
import com.aurora.notes.model.InkPoint
import com.aurora.notes.model.InkPointBlobCodec
import com.aurora.notes.model.InkStroke
import com.aurora.notes.model.PageBackground
import com.aurora.notes.model.StrokeTool
import com.aurora.notes.ui.theme.AuroraRoyalViolet
import com.aurora.notes.ui.theme.LocalAuroraDarkTheme
import com.aurora.notes.ui.theme.LocalAuroraDynamicColors
import com.aurora.notes.util.InkStrokeBounds
import com.aurora.notes.util.InkStrokeRenderer
import com.aurora.notes.util.InkStrokeRenderer.drawInkStroke
import com.aurora.notes.util.InkStrokeRenderer.drawPaperBackground
import com.aurora.notes.util.SmoothedRenderSample
import com.aurora.notes.util.StylusDetector
import java.util.EnumMap
import java.util.UUID
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

private class InkStaticBackingCache {
    var bitmap: Bitmap? = null
    var androidCanvas: AndroidCanvas? = null
    var imageBitmap: ImageBitmap? = null
    var widthPx: Int = 0
    var heightPx: Int = 0
    var background: PageBackground? = null
    var zoomScale: Float = -1f
    var panXNorm: Float = -1f
    var panYNorm: Float = -1f
    val renderedEntries: MutableList<Triple<String, ByteArray, StrokeTool>> = ArrayList()
    val renderedIdSet: HashSet<String> = HashSet()

    val bgPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG)
    val grainPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG)
    val marginPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG)
    val rulePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG)
    val gridPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG)
    val strokePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        style = AndroidPaint.Style.STROKE
        strokeCap = AndroidPaint.Cap.ROUND
        strokeJoin = AndroidPaint.Join.ROUND
    }
    val dotPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        style = AndroidPaint.Style.FILL
    }
    val pathBuffer = AndroidPath()

    fun ensureBitmap(w: Int, h: Int): Bitmap? {
        if (w <= 0 || h <= 0) return null
        val cur = bitmap
        if (cur != null && !cur.isRecycled && widthPx == w && heightPx == h) {
            return cur
        }
        cur?.recycle()
        val created = runCatching { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) }.getOrNull()
        bitmap = created
        androidCanvas = created?.let { AndroidCanvas(it) }
        imageBitmap = null
        widthPx = if (created != null) w else 0
        heightPx = if (created != null) h else 0
        renderedEntries.clear()
        renderedIdSet.clear()
        return created
    }

    fun recycle() {
        bitmap?.recycle()
        bitmap = null
        androidCanvas = null
        imageBitmap = null
        widthPx = 0
        heightPx = 0
        renderedEntries.clear()
        renderedIdSet.clear()
    }
}

private data class CachedUnitSamplesEntry(
    val points: ByteArray,
    val baseWidthPx: Float,
    val tool: StrokeTool,
    val samples: List<SmoothedRenderSample>
)

private data class PendingStrokeOverlay(
    val points: List<InkPoint>,
    val colorArgb: Int,
    val baseWidthPx: Float,
    val tool: StrokeTool,
    val minPointCount: Int
)

private enum class HandwritingRollableMenu {
    BRUSH,
    ERASER,
    COLOR,
    WIDTH,
    PAPER
}

private fun brushIconFor(tool: StrokeTool): ImageVector = when (tool) {
    StrokeTool.MARKER -> Icons.Default.Brush
    StrokeTool.HIGHLIGHTER -> Icons.Default.BorderColor
    StrokeTool.PENCIL -> Icons.Default.Create
    StrokeTool.CALLIGRAPHY -> Icons.Default.Draw
    else -> Icons.Default.Edit
}

private fun argbLuminance(argb: Int): Double {
    val r = (argb ushr 16) and 0xFF
    val g = (argb ushr 8) and 0xFF
    val b = argb and 0xFF
    return 0.299 * r + 0.587 * g + 0.114 * b
}

private fun isLightArgbColor(argb: Int): Boolean = argbLuminance(argb) > 186.0

private fun isDarkArgbColor(argb: Int): Boolean = argbLuminance(argb) < 60.0

private fun formatHexColor(argb: Int): String {
    return String.format("#%06X", argb and 0xFFFFFF)
}

private val PAPER_MENU_OPTIONS: List<Triple<PageBackground, String, ImageVector>> = listOf(
    Triple(PageBackground.BLANK, "Blank", Icons.Default.LayersClear),
    Triple(PageBackground.RULED, "Ruled", Icons.Default.HorizontalRule),
    Triple(PageBackground.GRID, "Grid", Icons.Default.GridOn)
)

private val ROLLABLE_MENU_CARD_SHAPE = RoundedCornerShape(18.dp)

@Stable
class HandwritingToolState(
    initialTool: StrokeTool = StrokeTool.PEN,
    initialColorArgb: Int = InkStrokeRenderer.COLOR_PRESETS.first().argb,
    initialWidthPx: Float = InkStrokeRenderer.WIDTH_PRESETS[1].widthPx,
    initialEraserRadiusDp: Float = InkStrokeRenderer.ERASER_SIZE_PRESETS[1].radiusDp
) {
    var selectedTool by mutableStateOf(initialTool)
    var lastBrushTool by mutableStateOf(if (initialTool.isDrawingBrush()) initialTool else StrokeTool.PEN)
    var selectedColorArgb by mutableIntStateOf(initialColorArgb)
    var selectedWidthPx by mutableFloatStateOf(initialWidthPx)
    var selectedEraserRadiusDp by mutableFloatStateOf(initialEraserRadiusDp)
}

@Stable
private class HandwritingRollableMenuController {
    var mountedMenu by mutableStateOf<HandwritingRollableMenu?>(null)
    var isOpen by mutableStateOf(false)

    // Plain layout-phase fields (read only in .offset { ... } so layout changes never recompose the menu)
    var rootBoxSize: IntSize = IntSize(1, 1)
    var rootBoxBoundsInRoot: Rect? = null
    private val anchorRects = EnumMap<HandwritingRollableMenu, Rect>(HandwritingRollableMenu::class.java)

    fun setAnchorRect(menu: HandwritingRollableMenu, rect: Rect) {
        anchorRects[menu] = rect
    }

    fun getAnchorRect(menu: HandwritingRollableMenu): Rect? = anchorRects[menu]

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
    selectedTool: StrokeTool = StrokeTool.PEN,
    selectedColorArgb: Int = InkStrokeRenderer.COLOR_PRESETS.first().argb,
    selectedWidthPx: Float = InkStrokeRenderer.WIDTH_PRESETS[1].widthPx,
    selectedEraserRadiusDp: Float = InkStrokeRenderer.ERASER_SIZE_PRESETS[1].radiusDp,
    toolState: HandwritingToolState? = null,
    isReadOnly: Boolean = false,
    isFullscreenFocus: Boolean = false,
    isOpeningTransitionActive: Boolean = false,
    topBarOverlayPadding: Dp = 0.dp,
    noteTitle: String = "Handwritten Note",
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

    val fallbackToolState = remember {
        HandwritingToolState(
            initialTool = selectedTool,
            initialColorArgb = selectedColorArgb,
            initialWidthPx = selectedWidthPx,
            initialEraserRadiusDp = selectedEraserRadiusDp
        )
    }
    val effectiveToolState = toolState ?: fallbackToolState
    if (toolState == null) {
        LaunchedEffect(selectedTool, selectedColorArgb, selectedWidthPx, selectedEraserRadiusDp) {
            fallbackToolState.selectedTool = selectedTool
            fallbackToolState.selectedColorArgb = selectedColorArgb
            fallbackToolState.selectedWidthPx = selectedWidthPx
            fallbackToolState.selectedEraserRadiusDp = selectedEraserRadiusDp
        }
    }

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
    val isHardwareEraserActiveState = remember { mutableStateOf(false) }
    var isHardwareEraserActive by isHardwareEraserActiveState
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
    val isPanModeActiveState = remember { mutableStateOf(false) }
    var isPanModeActive by isPanModeActiveState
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

    // Incremental decode, bounding box, & normalized spline sample caches immune to SnapshotStateList identity reuse
    val decodedStrokeCache = remember { mutableMapOf<String, Pair<ByteArray, List<InkPoint>>>() }
    val strokeBoundsCache = remember { mutableMapOf<String, Pair<ByteArray, InkStrokeBounds?>>() }
    val smoothedUnitSampleCache = remember { mutableMapOf<String, CachedUnitSamplesEntry>() }

    fun decodeCachedPoints(stroke: InkStroke): List<InkPoint> {
        val existing = decodedStrokeCache[stroke.id]
        if (existing != null && (existing.first === stroke.points || existing.first.contentEquals(stroke.points))) {
            return existing.second
        }
        val decoded = InkPointBlobCodec.decode(stroke.points)
        decodedStrokeCache[stroke.id] = stroke.points to decoded
        strokeBoundsCache[stroke.id] = stroke.points to InkStrokeRenderer.computeInkPointsBounds(decoded)
        return decoded
    }

    fun getCachedStrokeBounds(stroke: InkStroke): InkStrokeBounds? {
        val existing = strokeBoundsCache[stroke.id]
        if (existing != null && (existing.first === stroke.points || existing.first.contentEquals(stroke.points))) {
            return existing.second
        }
        val pts = decodeCachedPoints(stroke)
        val bounds = InkStrokeRenderer.computeInkPointsBounds(pts)
        strokeBoundsCache[stroke.id] = stroke.points to bounds
        return bounds
    }

    fun getCachedUnitSamples(stroke: InkStroke, pts: List<InkPoint>): List<SmoothedRenderSample> {
        val existing = smoothedUnitSampleCache[stroke.id]
        if (existing != null &&
            existing.baseWidthPx == stroke.baseWidthPx &&
            existing.tool == stroke.tool &&
            (existing.points === stroke.points || existing.points.contentEquals(stroke.points))
        ) {
            return existing.samples
        }
        val unitSamples = InkStrokeRenderer.buildCatmullRomRenderSamples(
            rawPoints = pts,
            canvasWidthPx = 1f,
            baseWidthPx = stroke.baseWidthPx,
            subdivisionsPerSegment = 4,
            tool = stroke.tool
        )
        smoothedUnitSampleCache[stroke.id] = CachedUnitSamplesEntry(
            points = stroke.points,
            baseWidthPx = stroke.baseWidthPx,
            tool = stroke.tool,
            samples = unitSamples
        )
        return unitSamples
    }

    val currentOnStrokeStarted by rememberUpdatedState(onStrokeStarted)
    val currentOnStrokeUpdated by rememberUpdatedState(onStrokeUpdated)
    val currentOnStrokeFinished by rememberUpdatedState(onStrokeFinished)
    val currentOnEraseSplitApplied by rememberUpdatedState(onEraseSplitApplied)
    val currentOnEraseComplete by rememberUpdatedState(onEraseGestureComplete)
    val currentStrokes by rememberUpdatedState(strokes)
    val currentZoomScale by rememberUpdatedState(canvasZoomScale)
    val currentPanXNorm by rememberUpdatedState(canvasPanXNorm)
    val currentPanYNorm by rememberUpdatedState(canvasPanYNorm)
    val currentIsPanMode by rememberUpdatedState(isPanModeActive)

    // Clean up pending overlay entries cleanly in coroutine without triggering composition-time iterations
    LaunchedEffect(strokes.size, pendingCommittedStrokes.size) {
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
                    effectiveToolState.selectedColorArgb,
                    effectiveToolState.selectedWidthPx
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
                                val currentEraserPx = with(density) { effectiveToolState.selectedEraserRadiusDp.dp.toPx() }
                                val eraserRadiusNorm = currentEraserPx / max(1f, pixelsPerUnit)

                                // Handle hover events for stylus palm rejection & hardware eraser circle preview
                                when (event.actionMasked) {
                                    MotionEvent.ACTION_HOVER_ENTER,
                                    MotionEvent.ACTION_HOVER_MOVE -> {
                                        if (StylusDetector.isStylusOrEraserEvent(event, 0)) {
                                            isStylusHoveringOrActive = true
                                            val tool = event.getToolType(0)
                                            isHardwareEraserActive = tool == MotionEvent.TOOL_TYPE_ERASER
                                            if (!currentIsPanMode && (isHardwareEraserActive || effectiveToolState.selectedTool == StrokeTool.ERASER)) {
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
                                        effectiveToolState.selectedTool == StrokeTool.ERASER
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
                                        canvasWidthPx = pixelsPerUnit,
                                        boundsLookup = { s -> getCachedStrokeBounds(s) }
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
                                            val decodedAdded = InkPointBlobCodec.decode(added.points)
                                            decodedStrokeCache[added.id] = added.points to decodedAdded
                                            strokeBoundsCache[added.id] = added.points to InkStrokeRenderer.computeInkPointsBounds(decodedAdded)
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
                                            val strokeColorNow = effectiveToolState.selectedColorArgb
                                            val strokeWidthNow = effectiveToolState.selectedWidthPx
                                            val strokeToolNow = if (effectiveToolState.selectedTool.isDrawingBrush()) {
                                                effectiveToolState.selectedTool
                                            } else {
                                                effectiveToolState.lastBrushTool
                                            }
                                            pendingCommittedStrokes[finalizedId] = PendingStrokeOverlay(
                                                points = finalizedPts,
                                                colorArgb = strokeColorNow,
                                                baseWidthPx = strokeWidthNow,
                                                tool = strokeToolNow,
                                                minPointCount = finalizedPts.size
                                            )
                                            currentOnStrokeFinished(
                                                finalizedId,
                                                finalizedPts,
                                                strokeColorNow,
                                                strokeWidthNow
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
                                                effectiveToolState.selectedColorArgb,
                                                effectiveToolState.selectedWidthPx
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
                                                        pressure = event.getHistoricalPressure(pIdx, h).let { p -> if (p.isFinite() && p > 0f) p.coerceIn(0.05f, 1f) else 0.5f },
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
                                                    effectiveToolState.selectedColorArgb,
                                                    effectiveToolState.selectedWidthPx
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
            val getBoundsStable = remember { { s: InkStroke -> getCachedStrokeBounds(s) } }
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
                toolState = effectiveToolState,
                canvasZoomScaleState = canvasZoomScaleState,
                canvasPanXNormState = canvasPanXNormState,
                canvasPanYNormState = canvasPanYNormState,
                decodeCachedPoints = decodePointsStable,
                getCachedBounds = getBoundsStable,
                getCachedUnitSamples = getUnitSamplesStable,
                modifier = pointerModifier
            )
            }

            val showEmptyHint by remember(strokes, isReadOnly, isOpeningTransitionActive) {
                derivedStateOf {
                    !isOpeningTransitionActive &&
                        !isReadOnly &&
                        strokes.none { !it.isErased } &&
                        activeRawPoints.isEmpty() &&
                        pendingCommittedStrokes.isEmpty()
                }
            }
            if (showEmptyHint) {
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
            val isDynamicColorsZoom = LocalAuroraDynamicColors.current
            val zoomSurfaceBg = if (isDynamicColorsZoom) {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
            } else if (isDarkTheme) {
                Color(0xFF1C1921).copy(alpha = 0.96f)
            } else {
                Color.White.copy(alpha = 0.96f)
            }
            val zoomBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDarkTheme) 0.10f else 0.09f)
            val zoomAccentPrimary = if (isDynamicColorsZoom) MaterialTheme.colorScheme.primary else AuroraRoyalViolet
            val zoomAccentText = if (isDynamicColorsZoom) {
                MaterialTheme.colorScheme.primary
            } else if (isDarkTheme) {
                Color(0xFFC296FD)
            } else {
                AuroraRoyalViolet
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = zoomSurfaceBg,
                border = BorderStroke(0.8.dp, zoomBorderColor),
                shadowElevation = 0.dp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    .padding(start = 12.dp, bottom = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(4.dp)
                ) {
                    if (!isReadOnly) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isPanModeActive) zoomAccentPrimary else Color.Transparent
                                )
                                .clickable { isPanModeActive = !isPanModeActive }
                        ) {
                            Icon(
                                imageVector = Icons.Default.OpenWith,
                                contentDescription = if (isPanModeActive) "Exit canvas pan mode" else "Pan canvas",
                                tint = if (isPanModeActive) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    val canZoomOut = canvasZoomScale > InkStrokeRenderer.MIN_CANVAS_ZOOM + 0.01f
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = canZoomOut) {
                                applyZoomStep(canvasZoomScale - InkStrokeRenderer.CANVAS_ZOOM_STEP)
                            }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Zoom out canvas",
                            tint = if (canZoomOut) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    Text(
                        text = "${(canvasZoomScale * 100f).roundToInt()}%",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (kotlin.math.abs(canvasZoomScale - 1f) > 0.02f) zoomAccentText else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                canvasZoomScale = InkStrokeRenderer.DEFAULT_CANVAS_ZOOM
                                canvasPanXNorm = 0f
                                canvasPanYNorm = 0f
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )

                    val canZoomIn = canvasZoomScale < InkStrokeRenderer.MAX_CANVAS_ZOOM - 0.01f
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = canZoomIn) {
                                applyZoomStep(canvasZoomScale + InkStrokeRenderer.CANVAS_ZOOM_STEP)
                            }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Zoom in canvas",
                            tint = if (canZoomIn) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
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
                toolState = effectiveToolState,
                pageBackground = pageBackground,
                isHardwareEraserActiveState = isHardwareEraserActiveState,
                isPanModeActiveState = isPanModeActiveState,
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

            // Rollable overlay host (reads controller + toolState at leaf nodes only)
            HandwritingRollableMenuOverlay(
                controller = menuController,
                toolState = effectiveToolState,
                isDarkTheme = isDarkTheme,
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
    toolState: HandwritingToolState,
    canvasZoomScaleState: State<Float>,
    canvasPanXNormState: State<Float>,
    canvasPanYNormState: State<Float>,
    decodeCachedPoints: (InkStroke) -> List<InkPoint>,
    getCachedBounds: (InkStroke) -> InkStrokeBounds?,
    getCachedUnitSamples: (InkStroke, List<InkPoint>) -> List<SmoothedRenderSample>,
    modifier: Modifier = Modifier
) {
    // Only filter !isErased and preserve zOrder without re-sorting when already monotonic;
    // do not read activeStrokeIdState here so pointer down/up never triggers an O(N log N) sort.
    val visibleCommittedStrokes by remember(strokes) {
        derivedStateOf {
            var isAscending = true
            var prevZ = Int.MIN_VALUE
            val out = ArrayList<InkStroke>(strokes.size)
            for (i in strokes.indices) {
                val s = strokes[i]
                if (!s.isErased) {
                    if (s.zOrder < prevZ) {
                        isAscending = false
                    }
                    prevZ = s.zOrder
                    out.add(s)
                }
            }
            if (!isAscending) {
                out.sortBy { it.zOrder }
            }
            out
        }
    }

    val staticCache = remember { InkStaticBackingCache() }
    val liveStrokePath = remember { Path() }
    DisposableEffect(Unit) {
        onDispose { staticCache.recycle() }
    }

    Canvas(modifier = modifier) {
        clipRect {
            val wPx = size.width.roundToInt().coerceAtLeast(1)
            val hPx = size.height.roundToInt().coerceAtLeast(1)
            val zoomNow = canvasZoomScaleState.value
            val panXNow = canvasPanXNormState.value
            val panYNow = canvasPanYNormState.value
            val safeZoom = InkStrokeRenderer.clampContinuousCanvasZoom(zoomNow)
            val pixelsPerUnit = max(1f, size.width * safeZoom)
            val widthScale = (size.width / 800f).coerceIn(0.45f, 2.2f)
            val widthScaleMul = widthScale * safeZoom
            val offsetXPx = -panXNow * pixelsPerUnit
            val offsetYPx = -panYNow * pixelsPerUnit
            val viewMinX = panXNow
            val viewMaxX = panXNow + (size.width / pixelsPerUnit)
            val viewMinY = panYNow
            val viewMaxY = panYNow + (size.height / pixelsPerUnit)

            val currentLiveId = activeStrokeIdState.value
            val allVisible = visibleCommittedStrokes

            // Exclude the in-progress stroke (and any stroke still shadowed by a richer pending overlay)
            // so mid-stroke saves never invalidate the static backing bitmap of previous strokes.
            val staticStrokes = ArrayList<InkStroke>(allVisible.size)
            for (i in allVisible.indices) {
                val s = allVisible[i]
                if (s.id == currentLiveId) continue
                val pending = pendingCommittedStrokes[s.id]
                if (pending != null && decodeCachedPoints(s).size < pending.minPointCount) {
                    continue
                }
                staticStrokes.add(s)
            }

            val bmp = staticCache.ensureBitmap(wPx, hPx)
            val backingCanvas = staticCache.androidCanvas
            if (bmp != null && backingCanvas != null) {
                val sameTransformAndBg = staticCache.imageBitmap != null &&
                    staticCache.background == pageBackground &&
                    staticCache.zoomScale == safeZoom &&
                    staticCache.panXNorm == panXNow &&
                    staticCache.panYNorm == panYNow

                var needsFullRedraw = !sameTransformAndBg
                var appendStartIdx = 0

                if (sameTransformAndBg) {
                    val prevCount = staticCache.renderedEntries.size
                    val currCount = staticStrokes.size
                    if (currCount == prevCount) {
                        var exactMatch = true
                        for (i in 0 until prevCount) {
                            val prevEntry = staticCache.renderedEntries[i]
                            val curStroke = staticStrokes[i]
                            if (prevEntry.first != curStroke.id ||
                                prevEntry.third != curStroke.tool ||
                                (prevEntry.second !== curStroke.points && !prevEntry.second.contentEquals(curStroke.points))
                            ) {
                                exactMatch = false
                                break
                            }
                        }
                        if (exactMatch) {
                            appendStartIdx = currCount
                        } else {
                            needsFullRedraw = true
                        }
                    } else if (currCount > prevCount) {
                        var prefixMatch = true
                        for (i in 0 until prevCount) {
                            val prevEntry = staticCache.renderedEntries[i]
                            val curStroke = staticStrokes[i]
                            if (prevEntry.first != curStroke.id ||
                                prevEntry.third != curStroke.tool ||
                                (prevEntry.second !== curStroke.points && !prevEntry.second.contentEquals(curStroke.points))
                            ) {
                                prefixMatch = false
                                break
                            }
                        }
                        if (prefixMatch) {
                            // Incremental O(1) append: draw ONLY the newly finished stroke(s) onto existing bitmap
                            appendStartIdx = prevCount
                        } else {
                            needsFullRedraw = true
                        }
                    } else {
                        needsFullRedraw = true
                    }
                }

                if (needsFullRedraw) {
                    InkStrokeRenderer.drawPaperBackgroundToAndroidCanvas(
                        canvas = backingCanvas,
                        width = wPx.toFloat(),
                        height = hPx.toFloat(),
                        background = pageBackground,
                        zoomScale = safeZoom,
                        panXNorm = panXNow,
                        panYNorm = panYNow,
                        bgPaint = staticCache.bgPaint,
                        grainPaint = staticCache.grainPaint,
                        marginPaint = staticCache.marginPaint,
                        rulePaint = staticCache.rulePaint,
                        gridPaint = staticCache.gridPaint
                    )
                    staticCache.renderedEntries.clear()
                    staticCache.renderedIdSet.clear()
                    appendStartIdx = 0
                }

                if (needsFullRedraw || appendStartIdx < staticStrokes.size) {
                    for (i in appendStartIdx until staticStrokes.size) {
                        val stroke = staticStrokes[i]
                        staticCache.renderedEntries.add(Triple(stroke.id, stroke.points, stroke.tool))
                        staticCache.renderedIdSet.add(stroke.id)
                        val bounds = getCachedBounds(stroke)
                        val padNorm = max(0.02f, (stroke.baseWidthPx * widthScaleMul * 1.8f) / pixelsPerUnit)
                        if (!InkStrokeRenderer.isStrokeBoundsVisible(bounds, viewMinX, viewMinY, viewMaxX, viewMaxY, padNorm)) {
                            continue
                        }
                        val pts = decodeCachedPoints(stroke)
                        val unitSamples = getCachedUnitSamples(stroke, pts)
                        InkStrokeRenderer.drawUnitSamplesToAndroidCanvas(
                            canvas = backingCanvas,
                            unitSamples = unitSamples,
                            colorArgb = stroke.colorArgb,
                            pixelsPerUnit = pixelsPerUnit,
                            offsetXPx = offsetXPx,
                            offsetYPx = offsetYPx,
                            widthScaleMul = widthScaleMul,
                            strokePaint = staticCache.strokePaint,
                            dotPaint = staticCache.dotPaint,
                            pathBuffer = staticCache.pathBuffer,
                            minSegmentStepPx = 1.2f,
                            tool = stroke.tool
                        )
                    }
                    staticCache.background = pageBackground
                    staticCache.zoomScale = safeZoom
                    staticCache.panXNorm = panXNow
                    staticCache.panYNorm = panYNow
                    bmp.prepareToDraw()
                    staticCache.imageBitmap = bmp.asImageBitmap()
                }

                staticCache.imageBitmap?.let { cachedImg ->
                    drawImage(image = cachedImg)
                }
            } else {
                drawPaperBackground(
                    background = pageBackground,
                    zoomScale = safeZoom,
                    panXNorm = panXNow,
                    panYNorm = panYNow
                )
            }

            // Draw any recently-finished strokes until parent state catches up (prevents disappearing lines)
            for ((pendingId, overlay) in pendingCommittedStrokes) {
                if (!staticCache.renderedIdSet.contains(pendingId)) {
                    drawInkStroke(
                        rawPoints = overlay.points,
                        colorArgb = overlay.colorArgb,
                        baseWidthPx = overlay.baseWidthPx,
                        zoomScale = safeZoom,
                        panXNorm = panXNow,
                        panYNorm = panYNow,
                        tool = overlay.tool
                    )
                }
            }

            // Draw active live stroke + ephemeral predicted tip matching selected brush style
            if (activeRawPoints.isNotEmpty()) {
                val combinedPreview = if (predictedPreviewPoints.isNotEmpty()) {
                    activeRawPoints + predictedPreviewPoints
                } else {
                    activeRawPoints
                }
                val liveTool = if (toolState.selectedTool.isDrawingBrush()) {
                    toolState.selectedTool
                } else {
                    toolState.lastBrushTool
                }
                val livePreset = InkStrokeRenderer.getBrushPreset(liveTool)
                if (livePreset.isCalligraphy || livePreset.isPencil || livePreset.useMultiplyBlend || livePreset.isSquareCap) {
                    drawInkStroke(
                        rawPoints = combinedPreview,
                        colorArgb = toolState.selectedColorArgb,
                        baseWidthPx = toolState.selectedWidthPx,
                        zoomScale = safeZoom,
                        panXNorm = panXNow,
                        panYNorm = panYNow,
                        tool = liveTool
                    )
                } else {
                    val liveColor = Color(toolState.selectedColorArgb).copy(alpha = livePreset.opacity)
                    val liveCap = when {
                        livePreset.isButtCap -> StrokeCap.Butt
                        livePreset.isSquareCap -> StrokeCap.Square
                        else -> StrokeCap.Round
                    }
                    val liveBlend = if (livePreset.useMultiplyBlend) BlendMode.Multiply else BlendMode.SrcOver
                    val samples = InkStrokeRenderer.buildCatmullRomRenderSamples(
                        rawPoints = combinedPreview,
                        canvasWidthPx = pixelsPerUnit,
                        baseWidthPx = toolState.selectedWidthPx * widthScale * safeZoom,
                        subdivisionsPerSegment = 2,
                        tool = liveTool
                    )
                    if (samples.size == 1) {
                        val s = samples[0]
                        val cx = s.xPx + offsetXPx
                        val cy = s.yPx + offsetYPx
                        if (livePreset.useMultiplyBlend) {
                            val half = max(1.6f, s.widthPx * 0.5f)
                            drawRect(
                                color = liveColor,
                                topLeft = Offset(cx - half * 0.45f, cy - half),
                                size = Size(half * 0.9f, half * 2f),
                                blendMode = liveBlend
                            )
                        } else {
                            drawCircle(
                                color = liveColor,
                                radius = s.widthPx * 0.5f,
                                center = Offset(cx, cy),
                                blendMode = liveBlend
                            )
                        }
                    } else if (samples.size >= 2) {
                        fun qWidth(w: Float): Float = (max(0.65f, w) * 5f).roundToInt() * 0.2f
                        var lastX = samples[0].xPx + offsetXPx
                        var lastY = samples[0].yPx + offsetYPx
                        var bucketW = qWidth((samples[0].widthPx + samples[1].widthPx) * 0.5f)
                        liveStrokePath.reset()
                        liveStrokePath.moveTo(lastX, lastY)
                        var segs = 0
                        val lastIdx = samples.lastIndex
                        for (i in 1..lastIdx) {
                            val cur = samples[i]
                            val cx = cur.xPx + offsetXPx
                            val cy = cur.yPx + offsetYPx
                            val dx = cx - lastX
                            val dy = cy - lastY
                            val segW = qWidth(cur.widthPx)
                            if (i < lastIdx && dx * dx + dy * dy < 1.44f && segW == bucketW) {
                                continue
                            }
                            if (segW != bucketW && segs > 0) {
                                liveStrokePath.lineTo(cx, cy)
                                drawPath(
                                    path = liveStrokePath,
                                    color = liveColor,
                                    style = Stroke(width = bucketW, cap = liveCap, join = StrokeJoin.Round),
                                    blendMode = liveBlend
                                )
                                liveStrokePath.reset()
                                liveStrokePath.moveTo(cx, cy)
                                bucketW = segW
                                segs = 0
                            } else {
                                liveStrokePath.lineTo(cx, cy)
                                segs++
                            }
                            lastX = cx
                            lastY = cy
                        }
                        if (segs > 0) {
                            drawPath(
                                path = liveStrokePath,
                                color = liveColor,
                                style = Stroke(width = bucketW, cap = liveCap, join = StrokeJoin.Round),
                                blendMode = liveBlend
                            )
                        }
                    }
                }
            }

            // Accurate circular eraser area reticle matching selected size
            eraserHoverNormState.value?.let { normPos ->
                val eraserRadiusPx = toolState.selectedEraserRadiusDp.dp.toPx()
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
    toolState: HandwritingToolState,
    pageBackground: PageBackground,
    isHardwareEraserActiveState: State<Boolean>,
    isPanModeActiveState: State<Boolean>,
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
    val isDynamicColors = LocalAuroraDynamicColors.current
    val floatingPillBg = if (isDynamicColors) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
    } else if (isDarkTheme) {
        Color(0xFF1C1921).copy(alpha = 0.96f)
    } else {
        Color.White.copy(alpha = 0.96f)
    }
    val floatingPillBorder = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDarkTheme) 0.10f else 0.09f)
    val floatingDisabledBg = floatingPillBg
    val floatingDisabledBorder = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    val accentPrimary = if (isDynamicColors) MaterialTheme.colorScheme.primary else AuroraRoyalViolet
    val accentText = if (isDynamicColors) {
        MaterialTheme.colorScheme.primary
    } else if (isDarkTheme) {
        Color(0xFFC296FD)
    } else {
        AuroraRoyalViolet
    }
    val adaptiveBrushColor = if (isDarkTheme) Color.White else Color(0xFF1E1A24)
    val currentPaperOption = PAPER_MENU_OPTIONS.firstOrNull { it.first == pageBackground } ?: PAPER_MENU_OPTIONS[1]

    val currentOnSelectTool by rememberUpdatedState(onSelectTool)
    val handlePenClick = remember(onClearPanMode, menuController, toolState) {
        {
            onClearPanMode()
            if (!toolState.selectedTool.isDrawingBrush()) {
                currentOnSelectTool(toolState.lastBrushTool)
                if (menuController.mountedMenu != HandwritingRollableMenu.BRUSH || !menuController.isOpen) {
                    menuController.toggle(HandwritingRollableMenu.BRUSH)
                }
            } else {
                menuController.toggle(HandwritingRollableMenu.BRUSH)
            }
        }
    }
    val handleEraserClick = remember(onClearPanMode, menuController, toolState) {
        {
            onClearPanMode()
            if (toolState.selectedTool != StrokeTool.ERASER) {
                currentOnSelectTool(StrokeTool.ERASER)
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
            val showTitleText = maxWidth >= 420.dp
            val controlHeight = if (isWide) 30.dp else 28.dp

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (isWide) 16.dp else 10.dp,
                            vertical = 8.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isWide) 8.dp else 5.dp)
                ) {
                    // Back + Title Pill (collapses to clean icon button on narrow portrait so tools never clip or truncate to 1 letter)
                    Row(
                        modifier = Modifier.weight(1f, fill = true),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (isWide) 6.dp else 4.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = floatingPillBg,
                            border = BorderStroke(0.8.dp, floatingPillBorder),
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .size(controlHeight)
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
                            shape = RoundedCornerShape(10.dp),
                            color = floatingPillBg,
                            border = BorderStroke(0.8.dp, floatingPillBorder),
                            shadowElevation = 0.dp,
                            modifier = if (showTitleText) {
                                Modifier
                                    .weight(1f, fill = false)
                                    .height(controlHeight)
                                    .widthIn(max = if (isWide) 185.dp else 120.dp)
                                    .clickable { onTitleClick() }
                            } else {
                                Modifier
                                    .size(controlHeight)
                                    .clickable { onTitleClick() }
                            }
                        ) {
                            if (showTitleText) {
                                Row(
                                    modifier = Modifier.padding(horizontal = if (isWide) 9.dp else 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "Edit Note Title & Tags",
                                        tint = accentText,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = noteTitle.ifBlank { "Handwritten Note" },
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 11.sp
                                        )
                                    )
                                }
                            } else {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "Edit Note Title & Tags",
                                        tint = accentText,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }

                        // Integrated Handwriting Tools in the transparent Topbar
                        Spacer(modifier = Modifier.width(if (isWide) 4.dp else 2.dp))
                        PenButtonChip(
                            menuController = menuController,
                            toolState = toolState,
                            isHardwareEraserActiveState = isHardwareEraserActiveState,
                            isPanModeActiveState = isPanModeActiveState,
                            floatingPillBg = floatingPillBg,
                            floatingPillBorder = floatingPillBorder,
                            accentPrimary = accentPrimary,
                            buttonHeight = controlHeight,
                            compact = !isWide,
                            showLabel = showTitleText,
                            onClick = handlePenClick
                        )
                        EraserButtonChip(
                            menuController = menuController,
                            toolState = toolState,
                            isHardwareEraserActiveState = isHardwareEraserActiveState,
                            isPanModeActiveState = isPanModeActiveState,
                            floatingPillBg = floatingPillBg,
                            floatingPillBorder = floatingPillBorder,
                            accentPrimary = accentPrimary,
                            buttonSize = controlHeight,
                            onClick = handleEraserClick
                        )
                        ColorPickerButtonChip(
                            menuController = menuController,
                            toolState = toolState,
                            ringGapBg = floatingPillBg,
                            buttonSize = controlHeight,
                            onClick = handleColorClick
                        )
                        BrushSizeButtonChip(
                            menuController = menuController,
                            toolState = toolState,
                            isHardwareEraserActiveState = isHardwareEraserActiveState,
                            isPanModeActiveState = isPanModeActiveState,
                            adaptiveBrushColor = adaptiveBrushColor,
                            floatingPillBg = floatingPillBg,
                            floatingPillBorder = floatingPillBorder,
                            accentPrimary = accentPrimary,
                            buttonSize = controlHeight,
                            onClick = handleBrushClick
                        )
                        if (isWide) {
                            PaperBackgroundButtonChip(
                                menuController = menuController,
                                currentPaperOption = currentPaperOption,
                                floatingPillBg = floatingPillBg,
                                floatingPillBorder = floatingPillBorder,
                                accentPrimary = accentPrimary,
                                accentText = accentText,
                                buttonHeight = controlHeight,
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
                                shape = RoundedCornerShape(10.dp),
                                color = floatingPillBg,
                                border = BorderStroke(0.8.dp, floatingPillBorder),
                                shadowElevation = 0.dp,
                                modifier = Modifier.height(controlHeight)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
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
                            shape = RoundedCornerShape(10.dp),
                            color = if (canUndo) floatingPillBg else floatingDisabledBg,
                            border = BorderStroke(
                                0.8.dp,
                                if (canUndo) floatingPillBorder else floatingDisabledBorder
                            ),
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .size(controlHeight)
                                .clickable(enabled = canUndo) { onUndoClick() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Undo,
                                    contentDescription = "Undo",
                                    modifier = Modifier.size(14.dp),
                                    tint = if (canUndo) accentText else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (canRedo) floatingPillBg else floatingDisabledBg,
                            border = BorderStroke(
                                0.8.dp,
                                if (canRedo) floatingPillBorder else floatingDisabledBorder
                            ),
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .size(controlHeight)
                                .clickable(enabled = canRedo) { onRedoClick() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Redo,
                                    contentDescription = "Redo",
                                    modifier = Modifier.size(14.dp),
                                    tint = if (canRedo) accentText else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
                                )
                            }
                        }

                        val isDirtySave = !isSavedClean
                        val isJustSaved = isSavedClean && showSavedIndicator
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = when {
                                isDirtySave -> accentPrimary
                                isJustSaved -> Color(0xFF10B981).copy(alpha = 0.14f)
                                else -> floatingDisabledBg
                            },
                            border = when {
                                isDirtySave -> null
                                isJustSaved -> BorderStroke(0.8.dp, Color(0xFF10B981).copy(alpha = 0.36f))
                                else -> BorderStroke(0.8.dp, floatingDisabledBorder)
                            },
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .size(controlHeight)
                                .clickable(enabled = isDirtySave) { onSaveClick() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = when {
                                        isDirtySave -> "Save Note"
                                        isJustSaved -> "Saved"
                                        else -> "Nothing to save"
                                    },
                                    modifier = Modifier.size(15.dp),
                                    tint = when {
                                        isDirtySave -> Color.White
                                        isJustSaved -> Color(0xFF10B981)
                                        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)
                                    }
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
                            .padding(end = 10.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        PaperBackgroundButtonChip(
                            menuController = menuController,
                            currentPaperOption = currentPaperOption,
                            floatingPillBg = floatingPillBg,
                            floatingPillBorder = floatingPillBorder,
                            accentPrimary = accentPrimary,
                            accentText = accentText,
                            buttonHeight = controlHeight,
                            onClick = handlePaperClick
                        )
                    }
                }
            }
        }

        // Bottom-Right Floating Share + Fullscreen Cluster (matching Bottom-Left Zoom Cluster)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = floatingPillBg,
            border = BorderStroke(0.8.dp, floatingPillBorder),
            shadowElevation = 0.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .padding(end = 12.dp, bottom = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(4.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onShareClick() }
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share Note",
                        tint = accentText,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggleFullscreen() }
                ) {
                    Icon(
                        imageVector = Icons.Default.OpenInFull,
                        contentDescription = "Fullscreen Focus",
                        tint = accentText,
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
            val standaloneHeight = 30.dp
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PenButtonChip(
                        menuController = menuController,
                        toolState = toolState,
                        isHardwareEraserActiveState = isHardwareEraserActiveState,
                        isPanModeActiveState = isPanModeActiveState,
                        floatingPillBg = floatingPillBg,
                        floatingPillBorder = floatingPillBorder,
                        accentPrimary = accentPrimary,
                        buttonHeight = standaloneHeight,
                        compact = !isWide,
                        showLabel = isWide,
                        onClick = handlePenClick
                    )
                    EraserButtonChip(
                        menuController = menuController,
                        toolState = toolState,
                        isHardwareEraserActiveState = isHardwareEraserActiveState,
                        isPanModeActiveState = isPanModeActiveState,
                        floatingPillBg = floatingPillBg,
                        floatingPillBorder = floatingPillBorder,
                        accentPrimary = accentPrimary,
                        buttonSize = standaloneHeight,
                        onClick = handleEraserClick
                    )
                    ColorPickerButtonChip(
                        menuController = menuController,
                        toolState = toolState,
                        ringGapBg = floatingPillBg,
                        buttonSize = standaloneHeight,
                        onClick = handleColorClick
                    )
                    BrushSizeButtonChip(
                        menuController = menuController,
                        toolState = toolState,
                        isHardwareEraserActiveState = isHardwareEraserActiveState,
                        isPanModeActiveState = isPanModeActiveState,
                        adaptiveBrushColor = adaptiveBrushColor,
                        floatingPillBg = floatingPillBg,
                        floatingPillBorder = floatingPillBorder,
                        accentPrimary = accentPrimary,
                        buttonSize = standaloneHeight,
                        onClick = handleBrushClick
                    )
                }
                PaperBackgroundButtonChip(
                    menuController = menuController,
                    currentPaperOption = currentPaperOption,
                    floatingPillBg = floatingPillBg,
                    floatingPillBorder = floatingPillBorder,
                    accentPrimary = accentPrimary,
                    accentText = accentText,
                    buttonHeight = standaloneHeight,
                    onClick = handlePaperClick
                )
            }
        }
    }
}

@Composable
private fun PenButtonChip(
    menuController: HandwritingRollableMenuController,
    toolState: HandwritingToolState,
    isHardwareEraserActiveState: State<Boolean>,
    isPanModeActiveState: State<Boolean>,
    floatingPillBg: Color,
    floatingPillBorder: Color,
    accentPrimary: Color,
    buttonHeight: Dp,
    compact: Boolean,
    showLabel: Boolean,
    onClick: () -> Unit
) {
    val activeBrush = if (toolState.selectedTool.isDrawingBrush()) {
        toolState.selectedTool
    } else {
        toolState.lastBrushTool
    }
    val brushPreset = InkStrokeRenderer.getBrushPreset(activeBrush)
    val isSelected = !isPanModeActiveState.value &&
        toolState.selectedTool.isDrawingBrush() &&
        !isHardwareEraserActiveState.value
    val isMenuActive = menuController.mountedMenu == HandwritingRollableMenu.BRUSH && menuController.isOpen
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isSelected) accentPrimary else floatingPillBg,
        border = BorderStroke(
            if (isSelected || isMenuActive) 1.dp else 0.8.dp,
            if (isSelected || isMenuActive) accentPrimary else floatingPillBorder
        ),
        shadowElevation = 0.dp,
        modifier = Modifier
            .height(buttonHeight)
            .onGloballyPositioned { coords ->
                menuController.setAnchorRect(HandwritingRollableMenu.BRUSH, coords.boundsInRoot())
            }
            .semantics { contentDescription = "Brush type: ${brushPreset.label}" }
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = if (showLabel) (if (compact) 8.dp else 10.dp) else 7.dp)
        ) {
            Icon(
                imageVector = brushIconFor(activeBrush),
                contentDescription = null,
                tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                modifier = Modifier.size(13.dp)
            )
            if (showLabel) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = brushPreset.label,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                    maxLines = 1,
                    softWrap = false
                )
            }
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
                imageVector = if (isMenuActive) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = (if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface).copy(alpha = 0.78f),
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
private fun EraserButtonChip(
    menuController: HandwritingRollableMenuController,
    toolState: HandwritingToolState,
    isHardwareEraserActiveState: State<Boolean>,
    isPanModeActiveState: State<Boolean>,
    floatingPillBg: Color,
    floatingPillBorder: Color,
    accentPrimary: Color,
    buttonSize: Dp,
    onClick: () -> Unit
) {
    val isSelected = !isPanModeActiveState.value &&
        (toolState.selectedTool == StrokeTool.ERASER || isHardwareEraserActiveState.value)
    val isMenuActive = menuController.mountedMenu == HandwritingRollableMenu.ERASER && menuController.isOpen
    Surface(
        shape = CircleShape,
        color = if (isSelected) accentPrimary else floatingPillBg,
        border = BorderStroke(
            if (isSelected || isMenuActive) 1.2.dp else 0.8.dp,
            if (isSelected || isMenuActive) accentPrimary else floatingPillBorder
        ),
        shadowElevation = 0.dp,
        modifier = Modifier
            .size(buttonSize)
            .onGloballyPositioned { coords ->
                menuController.setAnchorRect(HandwritingRollableMenu.ERASER, coords.boundsInRoot())
            }
            .semantics { contentDescription = "Circular Area Eraser" }
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.AutoFixNormal,
                contentDescription = null,
                tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun ColorPickerButtonChip(
    menuController: HandwritingRollableMenuController,
    toolState: HandwritingToolState,
    ringGapBg: Color,
    buttonSize: Dp,
    onClick: () -> Unit
) {
    Spacer(
        modifier = Modifier
            .size(buttonSize)
            .onGloballyPositioned { coords ->
                menuController.setAnchorRect(HandwritingRollableMenu.COLOR, coords.boundsInRoot())
            }
            .drawWithCache {
                val rainbowBrush = Brush.sweepGradient(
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
                val outerR = size.minDimension * 0.5f
                val innerGapR = (outerR - 2.5.dp.toPx()).coerceAtLeast(1f)
                val centerDotR = (outerR - 4.0.dp.toPx()).coerceAtLeast(1f)
                onDrawBehind {
                    drawCircle(brush = rainbowBrush, radius = outerR)
                    drawCircle(color = ringGapBg, radius = innerGapR)
                    drawCircle(color = Color(toolState.selectedColorArgb), radius = centerDotR)
                }
            }
            .semantics { contentDescription = "Choose ink color" }
            .clickable(onClick = onClick)
    )
}

@Composable
private fun BrushSizeButtonChip(
    menuController: HandwritingRollableMenuController,
    toolState: HandwritingToolState,
    isHardwareEraserActiveState: State<Boolean>,
    isPanModeActiveState: State<Boolean>,
    adaptiveBrushColor: Color,
    floatingPillBg: Color,
    floatingPillBorder: Color,
    accentPrimary: Color,
    buttonSize: Dp,
    onClick: () -> Unit
) {
    val isPenSelected = !isPanModeActiveState.value &&
        toolState.selectedTool.isDrawingBrush() &&
        !isHardwareEraserActiveState.value
    val isMenuActive = menuController.mountedMenu == HandwritingRollableMenu.WIDTH && menuController.isOpen
    Surface(
        shape = CircleShape,
        color = floatingPillBg,
        border = BorderStroke(
            if (isPenSelected || isMenuActive) 1.2.dp else 0.8.dp,
            if (isPenSelected || isMenuActive) accentPrimary.copy(alpha = 0.68f) else floatingPillBorder
        ),
        shadowElevation = 0.dp,
        modifier = Modifier
            .size(buttonSize)
            .onGloballyPositioned { coords ->
                menuController.setAnchorRect(HandwritingRollableMenu.WIDTH, coords.boundsInRoot())
            }
            .semantics { contentDescription = "Choose brush size" }
            .clickable(onClick = onClick)
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val dotRadiusPx = ((toolState.selectedWidthPx * 1.15f).coerceIn(4f, 15f) * 0.5f).dp.toPx()
                    drawCircle(
                        color = adaptiveBrushColor,
                        radius = dotRadiusPx
                    )
                }
        )
    }
}

@Composable
private fun PaperStyleSwatch(
    background: PageBackground,
    modifier: Modifier = Modifier,
    isMini: Boolean = false
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cornerPx = if (isMini) 2.5.dp.toPx() else 9.dp.toPx()
        drawRoundRect(
            color = InkStrokeRenderer.PAPER_BG_COLOR,
            cornerRadius = CornerRadius(cornerPx, cornerPx)
        )
        when (background) {
            PageBackground.BLANK -> Unit
            PageBackground.RULED -> {
                val marginX = if (isMini) w * 0.28f else 11.dp.toPx()
                val strokeW = if (isMini) 0.75.dp.toPx() else 0.9.dp.toPx()
                drawLine(
                    color = InkStrokeRenderer.PAPER_MARGIN_COLOR,
                    start = Offset(marginX, 0f),
                    end = Offset(marginX, h),
                    strokeWidth = strokeW
                )
                val rows = if (isMini) 3 else 5
                for (i in 1..rows) {
                    val y = h * (i.toFloat() / (rows + 1))
                    drawLine(
                        color = InkStrokeRenderer.PAPER_RULE_COLOR,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = strokeW
                    )
                }
            }
            PageBackground.GRID -> {
                val strokeW = if (isMini) 0.65.dp.toPx() else 0.85.dp.toPx()
                val rows = if (isMini) 3 else 4
                val cols = if (isMini) 2 else 4
                for (i in 1..rows) {
                    val y = h * (i.toFloat() / (rows + 1))
                    drawLine(
                        color = InkStrokeRenderer.PAPER_GRID_COLOR,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = strokeW
                    )
                }
                for (j in 1..cols) {
                    val x = w * (j.toFloat() / (cols + 1))
                    drawLine(
                        color = InkStrokeRenderer.PAPER_GRID_COLOR,
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = strokeW
                    )
                }
            }
        }
        drawRoundRect(
            color = Color(0xFF1E1A24).copy(alpha = if (isMini) 0.20f else 0.12f),
            cornerRadius = CornerRadius(cornerPx, cornerPx),
            style = Stroke(width = if (isMini) 0.7.dp.toPx() else 0.85.dp.toPx())
        )
    }
}

@Composable
private fun PaperBackgroundButtonChip(
    menuController: HandwritingRollableMenuController,
    currentPaperOption: Triple<PageBackground, String, ImageVector>,
    floatingPillBg: Color,
    floatingPillBorder: Color,
    accentPrimary: Color,
    accentText: Color,
    buttonHeight: Dp,
    onClick: () -> Unit
) {
    val isMenuActive = menuController.mountedMenu == HandwritingRollableMenu.PAPER && menuController.isOpen
    val chevronAnim = remember { Animatable(if (isMenuActive) 180f else 0f) }
    LaunchedEffect(isMenuActive) {
        chevronAnim.animateTo(
            targetValue = if (isMenuActive) 180f else 0f,
            animationSpec = tween(durationMillis = 175)
        )
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = floatingPillBg,
        border = BorderStroke(
            if (isMenuActive) 1.25.dp else 0.8.dp,
            if (isMenuActive) accentPrimary.copy(alpha = 0.72f) else floatingPillBorder
        ),
        shadowElevation = 0.dp,
        modifier = Modifier
            .height(buttonHeight)
            .onGloballyPositioned { coords ->
                menuController.setAnchorRect(HandwritingRollableMenu.PAPER, coords.boundsInRoot())
            }
            .semantics { contentDescription = "Choose paper style" }
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 9.dp)
        ) {
            PaperStyleSwatch(
                background = currentPaperOption.first,
                isMini = true,
                modifier = Modifier
                    .size(width = 13.dp, height = 15.dp)
                    .clip(RoundedCornerShape(2.5.dp))
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = currentPaperOption.second,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isMenuActive) accentText else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                maxLines = 1,
                softWrap = false
            )
            Spacer(modifier = Modifier.width(3.dp))
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = if (isMenuActive) accentText else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f),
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
    toolState: HandwritingToolState,
    isDarkTheme: Boolean,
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
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val adaptiveBrushColor = if (isDarkTheme) Color.White else Color(0xFF1E1A24)
    val currentPaperOption = PAPER_MENU_OPTIONS.firstOrNull { it.first == pageBackground } ?: PAPER_MENU_OPTIONS[1]

    val rollOpenEasing = remember { CubicBezierEasing(0.22f, 0.86f, 0.30f, 1.0f) }
    val rollCloseEasing = remember { CubicBezierEasing(0.32f, 0.0f, 0.68f, 1.0f) }
    val rollProgress = remember { Animatable(0f) }
    val scrollState = rememberScrollState()

    LaunchedEffect(activeMenu) {
        scrollState.scrollTo(0)
    }

    LaunchedEffect(isMenuOpen, activeMenu) {
        if (isMenuOpen) {
            // Wait one vsync when freshly opening from closed so initial measure/layout doesn't consume animation clock
            if (rollProgress.value <= 0.02f) {
                rollProgress.snapTo(0f)
                withFrameNanos { }
            }
            rollProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 205, easing = rollOpenEasing)
            )
        } else {
            rollProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 155, easing = rollCloseEasing)
            )
            if (!controller.isOpen) {
                controller.mountedMenu = null
            }
        }
    }

    val isDynamicColors = LocalAuroraDynamicColors.current
    val purpleAccent = if (isDynamicColors) {
        MaterialTheme.colorScheme.primary
    } else if (isDarkTheme) {
        Color(0xFFC296FD)
    } else {
        AuroraRoyalViolet
    }
    val cardBackground = if (isDynamicColors) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.98f)
    } else if (isDarkTheme) {
        Color(0xFF1C1921).copy(alpha = 0.98f)
    } else {
        Color.White.copy(alpha = 0.98f)
    }
    val cardBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDarkTheme) 0.10f else 0.09f)
    val cardBorderStroke = remember(cardBorderColor) { BorderStroke(0.8.dp, cardBorderColor) }
    val primaryText = if (isDarkTheme) Color(0xFFF5F2F8) else Color(0xFF1E1A24)
    val secondaryText = if (isDarkTheme) Color(0xFF9E97A8) else Color(0xFF6B6575)
    val dividerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDarkTheme) 0.08f else 0.07f)
    val selectedRowTint = purpleAccent.copy(alpha = if (isDarkTheme) 0.14f else 0.08f)

    val menuWidthDp = when (activeMenu) {
        HandwritingRollableMenu.BRUSH -> 248.dp
        HandwritingRollableMenu.ERASER -> 176.dp
        HandwritingRollableMenu.COLOR -> 248.dp
        HandwritingRollableMenu.WIDTH -> 164.dp
        HandwritingRollableMenu.PAPER -> 240.dp
    }

    val marginPx = with(density) { 10.dp.toPx() }
    val verticalGapPx = with(density) { 8.dp.toPx() }
    val dropDistancePx = with(density) { 8.dp.toPx() }
    val menuWidthPx = with(density) { menuWidthDp.toPx() }
    val fallbackAnchorYPx = with(density) { 64.dp.toPx() }
    val maxMenuHeightDp = (screenHeightDp - 104).coerceAtLeast(140).dp
    val isCompactMenuHeight = screenHeightDp < 440
    val rowVerticalPad = if (isCompactMenuHeight) 7.dp else 9.5.dp
    val pivotXFraction = if (activeMenu == HandwritingRollableMenu.PAPER) 0.85f else 0.5f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(20f)
    ) {
        // Zero-allocation outside tap scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(controller) {
                    detectTapGestures(onPress = { controller.close() })
                }
        )

        Box(
            modifier = Modifier
                .offset {
                    val liveAnchorRect = controller.getAnchorRect(activeMenu)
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
                        fallbackAnchorYPx
                    }
                    IntOffset(anchorX.roundToInt(), anchorY.roundToInt())
                }
                .width(menuWidthDp)
                .heightIn(max = maxMenuHeightDp)
                .graphicsLayer {
                    val p = rollProgress.value.coerceIn(0f, 1f)
                    alpha = p
                    scaleX = 0.96f + 0.04f * p
                    scaleY = 0.86f + 0.14f * p
                    translationY = -dropDistancePx * (1f - p)
                    transformOrigin = TransformOrigin(pivotXFraction, 0f)
                }
        ) {
            Surface(
                shape = ROLLABLE_MENU_CARD_SHAPE,
                color = cardBackground,
                border = cardBorderStroke,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectTapGestures { }
                    }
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
                        val selectedTool = toolState.selectedTool
                        val selectedColorArgb = toolState.selectedColorArgb
                        val selectedWidthPx = toolState.selectedWidthPx
                        val selectedEraserRadiusDp = toolState.selectedEraserRadiusDp
                        val (headerTitle, headerSub) = when (activeMenu) {
                            HandwritingRollableMenu.BRUSH -> {
                                val brush = if (selectedTool.isDrawingBrush()) selectedTool else toolState.lastBrushTool
                                "Brush type" to InkStrokeRenderer.getBrushPreset(brush).label
                            }
                            HandwritingRollableMenu.ERASER -> "Eraser" to (
                                InkStrokeRenderer.ERASER_SIZE_PRESETS.firstOrNull {
                                    kotlin.math.abs(selectedEraserRadiusDp - it.radiusDp) < 1f
                                }?.label ?: "Medium"
                            )
                            HandwritingRollableMenu.COLOR -> "Ink color" to (
                                InkStrokeRenderer.COLOR_PRESETS.firstOrNull {
                                    it.argb == selectedColorArgb
                                }?.label ?: formatHexColor(selectedColorArgb)
                            )
                            HandwritingRollableMenu.WIDTH -> "Brush size" to (
                                InkStrokeRenderer.WIDTH_PRESETS.firstOrNull {
                                    kotlin.math.abs(selectedWidthPx - it.widthPx) < 0.2f
                                }?.label ?: "Medium"
                            )
                            HandwritingRollableMenu.PAPER -> "Paper style" to "${currentPaperOption.second} sheet selected"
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
                        thickness = 0.8.dp,
                        color = dividerColor
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(scrollState)
                    ) {
                        when (activeMenu) {
                            HandwritingRollableMenu.BRUSH -> {
                                val currentTool = toolState.selectedTool
                                val activeBrush = if (currentTool.isDrawingBrush()) currentTool else toolState.lastBrushTool
                                val previewInkColor = if (
                                    (isDarkTheme && isDarkArgbColor(toolState.selectedColorArgb)) ||
                                    (!isDarkTheme && isLightArgbColor(toolState.selectedColorArgb))
                                ) {
                                    primaryText
                                } else {
                                    Color(toolState.selectedColorArgb)
                                }
                                InkStrokeRenderer.BRUSH_PRESETS.forEach { preset ->
                                    val isSelected = activeBrush == preset.tool && currentTool != StrokeTool.ERASER
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (isSelected) selectedRowTint else Color.Transparent)
                                            .semantics { contentDescription = "${preset.label} brush" }
                                            .clickable {
                                                toolState.lastBrushTool = preset.tool
                                                onClearPanMode()
                                                onSelectTool(preset.tool)
                                                controller.close()
                                            }
                                            .padding(horizontal = 12.dp, vertical = rowVerticalPad),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = brushIconFor(preset.tool),
                                                contentDescription = null,
                                                tint = if (isSelected) purpleAccent else primaryText.copy(alpha = 0.8f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = preset.label,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                                    color = if (isSelected) purpleAccent else primaryText,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = preset.description,
                                                    fontSize = 9.5.sp,
                                                    color = secondaryText,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Spacer(
                                            modifier = Modifier
                                                .width(48.dp)
                                                .height(18.dp)
                                                .drawWithCache {
                                                    val w = size.width
                                                    val h = size.height
                                                    val strokeW = (4.2f * 0.62f * preset.widthMultiplier).coerceIn(1.8f, 11.5f).dp.toPx()
                                                    val strokeCap = when {
                                                        preset.isButtCap -> StrokeCap.Butt
                                                        preset.isSquareCap -> StrokeCap.Square
                                                        else -> StrokeCap.Round
                                                    }
                                                    val curvePath = Path().apply {
                                                        moveTo(w * 0.06f, h * 0.66f)
                                                        cubicTo(
                                                            w * 0.30f, h * 0.14f,
                                                            w * 0.68f, h * 0.90f,
                                                            w * 0.94f, h * 0.36f
                                                        )
                                                    }
                                                    val calligraphyRibbon = if (preset.isCalligraphy) {
                                                        Path().apply {
                                                            moveTo(w * 0.07f, h * 0.72f)
                                                            cubicTo(w * 0.22f, h * 0.22f, w * 0.35f, h * 0.16f, w * 0.46f, h * 0.44f)
                                                            cubicTo(w * 0.56f, h * 0.70f, w * 0.72f, h * 0.80f, w * 0.93f, h * 0.31f)
                                                            lineTo(w * 0.90f, h * 0.23f)
                                                            cubicTo(w * 0.72f, h * 0.62f, w * 0.58f, h * 0.50f, w * 0.50f, h * 0.29f)
                                                            cubicTo(w * 0.37f, h * 0.01f, w * 0.20f, h * 0.12f, w * 0.05f, h * 0.67f)
                                                            close()
                                                        }
                                                    } else null
                                                    val pencilUpperPath = if (preset.isPencil) {
                                                        Path().apply {
                                                            moveTo(w * 0.05f, h * 0.72f)
                                                            cubicTo(w * 0.29f, h * 0.20f, w * 0.67f, h * 0.96f, w * 0.93f, h * 0.42f)
                                                        }
                                                    } else null
                                                    val pencilLowerPath = if (preset.isPencil) {
                                                        Path().apply {
                                                            moveTo(w * 0.07f, h * 0.60f)
                                                            cubicTo(w * 0.31f, h * 0.08f, w * 0.69f, h * 0.84f, w * 0.95f, h * 0.30f)
                                                        }
                                                    } else null
                                                    onDrawBehind {
                                                        if (calligraphyRibbon != null) {
                                                            drawPath(
                                                                path = calligraphyRibbon,
                                                                color = previewInkColor.copy(alpha = preset.opacity)
                                                            )
                                                        } else if (preset.isPencil) {
                                                            drawPath(
                                                                path = curvePath,
                                                                color = previewInkColor.copy(alpha = preset.opacity * 0.58f),
                                                                style = Stroke(
                                                                    width = max(1.5f, strokeW * 0.9f),
                                                                    cap = StrokeCap.Round,
                                                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.6f, 2.3f, 1.8f, 2.7f), 0f)
                                                                )
                                                            )
                                                            pencilUpperPath?.let { p ->
                                                                drawPath(
                                                                    path = p,
                                                                    color = previewInkColor.copy(alpha = preset.opacity * 0.44f),
                                                                    style = Stroke(
                                                                        width = max(1.0f, strokeW * 0.65f),
                                                                        cap = StrokeCap.Round,
                                                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.8f, 4.0f), 2.2f)
                                                                    )
                                                                )
                                                            }
                                                            pencilLowerPath?.let { p ->
                                                                drawPath(
                                                                    path = p,
                                                                    color = previewInkColor.copy(alpha = preset.opacity * 0.36f),
                                                                    style = Stroke(
                                                                        width = max(0.9f, strokeW * 0.58f),
                                                                        cap = StrokeCap.Round,
                                                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.2f, 4.6f), 4.8f)
                                                                    )
                                                                )
                                                            }
                                                        } else {
                                                            drawPath(
                                                                path = curvePath,
                                                                color = previewInkColor.copy(alpha = preset.opacity),
                                                                style = Stroke(width = strokeW, cap = strokeCap, join = StrokeJoin.Round)
                                                            )
                                                        }
                                                    }
                                                }
                                        )
                                        if (isSelected) {
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected brush",
                                                tint = purpleAccent,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            HandwritingRollableMenu.ERASER -> {
                                val selectedEraserRadiusDp = toolState.selectedEraserRadiusDp
                                val currentTool = toolState.selectedTool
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
                                                if (currentTool != StrokeTool.ERASER) {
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
                                                val fillCol = if (isSizeSelected) purpleAccent.copy(alpha = 0.22f) else Color.Transparent
                                                val strokeCol = if (isSizeSelected) purpleAccent else primaryText.copy(alpha = 0.7f)
                                                Spacer(
                                                    modifier = Modifier
                                                        .size(circleDiameter)
                                                        .drawBehind {
                                                            val r = size.minDimension * 0.5f
                                                            if (fillCol.alpha > 0f) {
                                                                drawCircle(color = fillCol, radius = r)
                                                            }
                                                            drawCircle(
                                                                color = strokeCol,
                                                                radius = r,
                                                                style = Stroke(width = 1.6.dp.toPx())
                                                            )
                                                        }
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
                                val selectedColorArgb = toolState.selectedColorArgb
                                val currentTool = toolState.selectedTool
                                val returnBrush = if (currentTool.isDrawingBrush()) currentTool else toolState.lastBrushTool
                                var showCustomSliders by remember {
                                    mutableStateOf(
                                        InkStrokeRenderer.COLOR_PRESETS.none { it.argb == selectedColorArgb }
                                    )
                                }
                                val initialHsv = remember(selectedColorArgb) {
                                    FloatArray(3).also { AndroidColor.colorToHSV(selectedColorArgb, it) }
                                }
                                var hue by remember(showCustomSliders) { mutableFloatStateOf(initialHsv[0]) }
                                var sat by remember(showCustomSliders) { mutableFloatStateOf(initialHsv[1]) }
                                var value by remember(showCustomSliders) { mutableFloatStateOf(initialHsv[2]) }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    InkStrokeRenderer.COLOR_PRESETS.forEach { preset ->
                                        val isSelected = selectedColorArgb == preset.argb
                                        val isLight = isLightArgbColor(preset.argb)
                                        val dotFill = Color(preset.argb)
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .semantics { contentDescription = preset.label }
                                                .clickable {
                                                    onSelectColor(preset.argb)
                                                    onClearPanMode()
                                                    if (!currentTool.isDrawingBrush()) {
                                                        onSelectTool(returnBrush)
                                                    }
                                                    controller.close()
                                                }
                                        ) {
                                            if (isSelected) {
                                                Spacer(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .drawBehind {
                                                            drawCircle(
                                                                color = purpleAccent,
                                                                radius = size.minDimension * 0.5f,
                                                                style = Stroke(width = 2.dp.toPx())
                                                            )
                                                        }
                                                )
                                            }
                                            Spacer(
                                                modifier = Modifier
                                                    .size(if (isSelected) 26.dp else 29.dp)
                                                    .drawBehind {
                                                        val r = size.minDimension * 0.5f
                                                        drawCircle(color = dotFill, radius = r)
                                                        drawCircle(
                                                            color = primaryText.copy(alpha = if (isLight) 0.26f else 0.14f),
                                                            radius = r,
                                                            style = Stroke(width = 0.9.dp.toPx())
                                                        )
                                                    }
                                            )
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = "Selected color",
                                                    tint = if (isLight) Color(0xFF1E1A24) else Color.White,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp),
                                    thickness = 0.8.dp,
                                    color = dividerColor
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showCustomSliders = !showCustomSliders }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(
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
                                                )
                                                .padding(2.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(CircleShape)
                                                    .background(Color(selectedColorArgb))
                                            )
                                        }
                                        Text(
                                            text = "Custom",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = primaryText
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = formatHexColor(selectedColorArgb),
                                            fontSize = 11.sp,
                                            color = secondaryText
                                        )
                                        Icon(
                                            imageVector = if (showCustomSliders) {
                                                Icons.Default.KeyboardArrowUp
                                            } else {
                                                Icons.Default.KeyboardArrowDown
                                            },
                                            contentDescription = null,
                                            tint = secondaryText,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                if (showCustomSliders) {
                                    val applyHsv = { h: Float, s: Float, v: Float ->
                                        val argb = AndroidColor.HSVToColor(floatArrayOf(h, s, v)) or 0xFF000000.toInt()
                                        onSelectColor(argb)
                                        onClearPanMode()
                                        if (!toolState.selectedTool.isDrawingBrush()) {
                                            onSelectTool(returnBrush)
                                        }
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 2.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text("Hue", fontSize = 10.sp, color = secondaryText)
                                        Slider(
                                            value = hue,
                                            onValueChange = {
                                                hue = it
                                                applyHsv(hue, sat, value)
                                            },
                                            valueRange = 0f..360f,
                                            colors = SliderDefaults.colors(
                                                thumbColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f))),
                                                activeTrackColor = purpleAccent
                                            ),
                                            modifier = Modifier.height(24.dp)
                                        )
                                        Text("Saturation", fontSize = 10.sp, color = secondaryText)
                                        Slider(
                                            value = sat,
                                            onValueChange = {
                                                sat = it
                                                applyHsv(hue, sat, value)
                                            },
                                            valueRange = 0f..1f,
                                            colors = SliderDefaults.colors(
                                                thumbColor = Color(selectedColorArgb),
                                                activeTrackColor = purpleAccent
                                            ),
                                            modifier = Modifier.height(24.dp)
                                        )
                                        Text("Brightness", fontSize = 10.sp, color = secondaryText)
                                        Slider(
                                            value = value,
                                            onValueChange = {
                                                value = it
                                                applyHsv(hue, sat, value)
                                            },
                                            valueRange = 0f..1f,
                                            colors = SliderDefaults.colors(
                                                thumbColor = Color(selectedColorArgb),
                                                activeTrackColor = purpleAccent
                                            ),
                                            modifier = Modifier.height(24.dp)
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                    }
                                }
                            }

                            HandwritingRollableMenu.WIDTH -> {
                                val selectedWidthPx = toolState.selectedWidthPx
                                val currentTool = toolState.selectedTool
                                val activeBrush = if (currentTool.isDrawingBrush()) currentTool else toolState.lastBrushTool
                                val activeBrushPreset = InkStrokeRenderer.getBrushPreset(activeBrush)
                                InkStrokeRenderer.WIDTH_PRESETS.forEach { preset ->
                                    val isSelected = kotlin.math.abs(selectedWidthPx - preset.widthPx) < 0.2f
                                    val strokeStrokePx = preset.widthPx * minOf(1.5f, activeBrushPreset.widthMultiplier)
                                    val strokeCap = when {
                                        activeBrushPreset.isButtCap -> StrokeCap.Butt
                                        activeBrushPreset.isSquareCap -> StrokeCap.Square
                                        else -> StrokeCap.Round
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (isSelected) selectedRowTint else Color.Transparent)
                                            .semantics { contentDescription = "${preset.label} brush size" }
                                            .clickable {
                                                onSelectWidth(preset.widthPx)
                                                onClearPanMode()
                                                if (!currentTool.isDrawingBrush()) {
                                                    onSelectTool(activeBrush)
                                                }
                                                controller.close()
                                            }
                                            .padding(horizontal = 14.dp, vertical = rowVerticalPad),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Spacer(
                                            modifier = Modifier
                                                .width(84.dp)
                                                .height(22.dp)
                                                .drawWithCache {
                                                    val w = size.width
                                                    val h = size.height
                                                    val curvePath = Path().apply {
                                                        moveTo(w * 0.08f, h * 0.66f)
                                                        cubicTo(
                                                            w * 0.30f, h * 0.14f,
                                                            w * 0.68f, h * 0.90f,
                                                            w * 0.92f, h * 0.34f
                                                        )
                                                    }
                                                    val widthPx = strokeStrokePx.dp.toPx().coerceIn(2f, 15.dp.toPx())
                                                    val strokeStyle = Stroke(
                                                        width = widthPx,
                                                        cap = strokeCap,
                                                        join = StrokeJoin.Round
                                                    )
                                                    val previewColor = adaptiveBrushColor.copy(alpha = activeBrushPreset.opacity)
                                                    onDrawBehind {
                                                        drawPath(
                                                            path = curvePath,
                                                            color = previewColor,
                                                            style = strokeStyle
                                                        )
                                                    }
                                                }
                                        )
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
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PAPER_MENU_OPTIONS.forEach { (bg, label, _) ->
                                        val isSelected = pageBackground == bg
                                        val cardTileBg = if (isSelected) {
                                            if (isDarkTheme) Color(0xFF2B1E3E) else Color(0xFFF4EBFF)
                                        } else {
                                            if (isDarkTheme) Color(0xFF24202B) else Color(0xFFF8F7FA)
                                        }
                                        val cardTileBorder = if (isSelected) {
                                            purpleAccent.copy(alpha = 0.78f)
                                        } else {
                                            if (isDarkTheme) Color.White.copy(alpha = 0.08f) else Color(0xFF1E1A24).copy(alpha = 0.07f)
                                        }
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(cardTileBg)
                                                .border(
                                                    width = if (isSelected) 1.35.dp else 0.8.dp,
                                                    color = cardTileBorder,
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                                .semantics { contentDescription = "$label paper" }
                                                .clickable {
                                                    onSelectBackground(bg)
                                                    controller.close()
                                                }
                                                .padding(6.dp)
                                        ) {
                                            Box(modifier = Modifier.fillMaxWidth()) {
                                                PaperStyleSwatch(
                                                    background = bg,
                                                    isMini = false,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(54.dp)
                                                        .clip(RoundedCornerShape(9.dp))
                                                )
                                                if (isSelected) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .padding(4.dp)
                                                            .size(16.dp)
                                                            .clip(CircleShape)
                                                            .background(purpleAccent)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = "Selected paper style",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(10.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = label,
                                                fontSize = 11.5.sp,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                                color = if (isSelected) purpleAccent else primaryText.copy(alpha = 0.86f),
                                                maxLines = 1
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
        pressure = event.getPressure(pointerIndex).let { p -> if (p.isFinite() && p > 0f) p.coerceIn(0.05f, 1f) else 0.5f },
        tilt = event.getAxisValue(MotionEvent.AXIS_TILT, pointerIndex),
        orientation = event.getAxisValue(MotionEvent.AXIS_ORIENTATION, pointerIndex)
    )
}
