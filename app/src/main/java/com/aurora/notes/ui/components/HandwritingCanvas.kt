package com.aurora.notes.ui.components

import android.view.MotionEvent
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
import androidx.compose.material.icons.filled.AutoFixNormal
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.input.motionprediction.MotionEventPredictor
import com.aurora.notes.model.InkPoint
import com.aurora.notes.model.InkPointBlobCodec
import com.aurora.notes.model.InkStroke
import com.aurora.notes.model.PageBackground
import com.aurora.notes.model.StrokeTool
import com.aurora.notes.ui.theme.AuroraRoyalViolet
import com.aurora.notes.util.InkStrokeRenderer
import com.aurora.notes.util.InkStrokeRenderer.drawInkStroke
import com.aurora.notes.util.InkStrokeRenderer.drawPaperBackground
import com.aurora.notes.util.StylusDetector
import java.util.UUID
import kotlin.math.max

private data class PendingStrokeOverlay(
    val points: List<InkPoint>,
    val colorArgb: Int,
    val baseWidthPx: Float,
    val minPointCount: Int
)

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
    val predictor = remember(view) { MotionEventPredictor.newInstance(view) }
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
    var eraserHoverNorm by remember { mutableStateOf<Offset?>(null) }
    var lastEraserNorm by remember { mutableStateOf<Offset?>(null) }

    // Incremental decode cache immune to SnapshotStateList identity reuse
    val decodedStrokeCache = remember { mutableMapOf<String, Pair<ByteArray, List<InkPoint>>>() }

    fun decodeCachedPoints(stroke: InkStroke): List<InkPoint> {
        val existing = decodedStrokeCache[stroke.id]
        if (existing != null && (existing.first === stroke.points || existing.first.contentEquals(stroke.points))) {
            return existing.second
        }
        val decoded = InkPointBlobCodec.decode(stroke.points)
        decodedStrokeCache[stroke.id] = stroke.points to decoded
        return decoded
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
            if (lastEraserNorm != null) {
                currentOnEraseComplete()
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (!isReadOnly && !isFullscreenFocus) {
            val isEraserSelected = selectedTool == StrokeTool.ERASER || isHardwareEraserActive
            val isPenSelected = selectedTool == StrokeTool.PEN && !isHardwareEraserActive

            @Composable
            fun PenButtonChip(compact: Boolean) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (isPenSelected) AuroraRoyalViolet else MaterialTheme.colorScheme.background,
                    border = BorderStroke(
                        1.dp,
                        if (isPenSelected) AuroraRoyalViolet else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.clickable { onSelectTool(StrokeTool.PEN) }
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
            fun EraserButtonChip(compact: Boolean) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (isEraserSelected) AuroraRoyalViolet else MaterialTheme.colorScheme.background,
                    border = BorderStroke(
                        1.dp,
                        if (isEraserSelected) AuroraRoyalViolet else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.clickable { onSelectTool(StrokeTool.ERASER) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(
                            horizontal = if (compact) 8.dp else 10.dp,
                            vertical = if (compact) 5.dp else 6.dp
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoFixNormal,
                            contentDescription = "Circular Area Eraser",
                            tint = if (isEraserSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Eraser",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isEraserSelected) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            @Composable
            fun EraserSizePresetsRow() {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    InkStrokeRenderer.ERASER_SIZE_PRESETS.forEachIndexed { idx, preset ->
                        val isSizeSelected = kotlin.math.abs(selectedEraserRadiusDp - preset.radiusDp) < 1f
                        val circleDiameter = when (idx) {
                            0 -> 8.dp
                            1 -> 12.dp
                            else -> 17.dp
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSizeSelected) AuroraRoyalViolet.copy(alpha = 0.16f) else MaterialTheme.colorScheme.background,
                            border = BorderStroke(
                                1.2.dp,
                                if (isSizeSelected) AuroraRoyalViolet else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.clickable {
                                onSelectEraserRadius(preset.radiusDp)
                                if (selectedTool != StrokeTool.ERASER) {
                                    onSelectTool(StrokeTool.ERASER)
                                }
                            }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .height(26.dp)
                                    .padding(horizontal = 7.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(circleDiameter)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSizeSelected) {
                                                AuroraRoyalViolet.copy(alpha = 0.25f)
                                            } else {
                                                Color.Transparent
                                            }
                                        )
                                        .border(
                                            width = 1.5.dp,
                                            color = if (isSizeSelected) AuroraRoyalViolet else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                                            shape = CircleShape
                                        )
                                )
                                Text(
                                    text = preset.label,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSizeSelected) AuroraRoyalViolet else MaterialTheme.colorScheme.onSurface
                                )
                            }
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
                            .clip(CircleShape)
                            .background(rainbowBrush)
                            .padding(2.5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(1.5.dp)
                            .clip(CircleShape)
                            .background(Color(selectedColorArgb))
                            .clickable { showColorMenu = true }
                    ) {}

                    DropdownMenu(
                        expanded = showColorMenu,
                        onDismissRequest = { showColorMenu = false }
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

                Box {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                if (isPenSelected) {
                                    AuroraRoyalViolet.copy(alpha = 0.12f)
                                } else {
                                    MaterialTheme.colorScheme.background
                                }
                            )
                            .border(
                                width = 1.4.dp,
                                color = if (isPenSelected || showWidthMenu) {
                                    AuroraRoyalViolet
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                },
                                shape = CircleShape
                            )
                            .clickable { showWidthMenu = true }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(triggerDotSize)
                                .clip(CircleShape)
                                .background(Color(selectedColorArgb))
                        )
                    }

                    DropdownMenu(
                        expanded = showWidthMenu,
                        onDismissRequest = { showWidthMenu = false }
                    ) {
                        InkStrokeRenderer.WIDTH_PRESETS.forEach { preset ->
                            val isSelected = kotlin.math.abs(selectedWidthPx - preset.widthPx) < 0.2f
                            val previewDotSize = (preset.widthPx * 1.15f).coerceIn(4f, 15f).dp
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
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.size(20.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(previewDotSize)
                                                .clip(CircleShape)
                                                .background(if (isSelected) AuroraRoyalViolet else Color(selectedColorArgb))
                                        )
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
            fun PaperBackgroundRow() {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(
                        Triple(PageBackground.BLANK, "Blank", Icons.Default.LayersClear),
                        Triple(PageBackground.RULED, "Ruled", Icons.Default.HorizontalRule),
                        Triple(PageBackground.GRID, "Grid", Icons.Default.GridOn)
                    ).forEach { (bg, label, icon) ->
                        val isSelected = pageBackground == bg
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) AuroraRoyalViolet.copy(alpha = 0.16f) else MaterialTheme.colorScheme.background,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) AuroraRoyalViolet else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier.clickable { onSelectBackground(bg) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = "$label paper",
                                    tint = if (isSelected) AuroraRoyalViolet else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = label,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) AuroraRoyalViolet else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(0.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    ) {
                        val isWide = maxWidth >= 560.dp
                        if (isWide) {
                            // Landscape / Wide: ultra-slim single row so almost 100% height goes to paper
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                PenButtonChip(compact = true)
                                EraserButtonChip(compact = true)
                                if (isEraserSelected) {
                                    EraserSizePresetsRow()
                                }
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(20.dp)
                                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                                )
                                ColorPickerDropdownButton()
                                BrushSizeDropdownButton()
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(20.dp)
                                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                                )
                                PaperBackgroundRow()
                            }
                        } else {
                            // Portrait / Narrow: single-row / clean wrap with compact dropdown circles + paper options
                            Column(
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        PenButtonChip(compact = true)
                                        EraserButtonChip(compact = true)
                                        ColorPickerDropdownButton()
                                        BrushSizeDropdownButton()
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    PaperBackgroundRow()
                                }

                                if (isEraserSelected) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                    ) {
                                        Text(
                                            text = "Eraser size:",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                                        )
                                        EraserSizePresetsRow()
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                        thickness = 0.8.dp
                    )
                }
            }
        }

        // Fullscreen Edge-to-Edge Paper Sheet Surface
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val eraserRadiusPx = with(density) { selectedEraserRadiusDp.dp.toPx() }
            val eraserRingStrokePx = with(density) { 2.dp.toPx() }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { canvasSize = it }
                    .then(
                        if (isReadOnly) {
                            Modifier
                        } else {
                            Modifier.pointerInteropFilter { event ->
                                val widthPx = max(1f, canvasSize.width.toFloat())
                                val currentEraserPx = with(density) { currentSelectedEraserRadiusDp.dp.toPx() }
                                val eraserRadiusNorm = currentEraserPx / widthPx
                                StylusDetector.recordMotionEventToolType(event)

                                // Handle hover events for stylus palm rejection & hardware eraser circle preview
                                when (event.actionMasked) {
                                    MotionEvent.ACTION_HOVER_ENTER,
                                    MotionEvent.ACTION_HOVER_MOVE -> {
                                        if (StylusDetector.isStylusOrEraserEvent(event, 0)) {
                                            isStylusHoveringOrActive = true
                                            val tool = event.getToolType(0)
                                            isHardwareEraserActive = tool == MotionEvent.TOOL_TYPE_ERASER
                                            if (isHardwareEraserActive || currentSelectedTool == StrokeTool.ERASER) {
                                                eraserHoverNorm = Offset(event.x / widthPx, event.y / widthPx)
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

                                val actionIdx = event.actionIndex
                                val actionPointerId = event.getPointerId(actionIdx)

                                // Ignore secondary fingers while primary pointer is drawing/erasing
                                if (activePointerId != MotionEvent.INVALID_POINTER_ID &&
                                    event.actionMasked == MotionEvent.ACTION_POINTER_DOWN &&
                                    actionPointerId != activePointerId
                                ) {
                                    return@pointerInteropFilter true
                                }

                                val pointerIdx = if (activePointerId != MotionEvent.INVALID_POINTER_ID) {
                                    event.findPointerIndex(activePointerId).takeIf { it >= 0 } ?: actionIdx
                                } else {
                                    actionIdx
                                }
                                val toolType = event.getToolType(pointerIdx)

                                // Smart palm rejection: reject finger touch ONLY when a physical stylus is actively hovering/in-range
                                if (toolType == MotionEvent.TOOL_TYPE_FINGER && isStylusHoveringOrActive) {
                                    return@pointerInteropFilter true
                                }

                                if (toolType == MotionEvent.TOOL_TYPE_STYLUS || toolType == MotionEvent.TOOL_TYPE_ERASER) {
                                    isStylusHoveringOrActive = true
                                }

                                predictor.record(event)
                                val useEraser = toolType == MotionEvent.TOOL_TYPE_ERASER ||
                                    currentSelectedTool == StrokeTool.ERASER
                                isHardwareEraserActive = toolType == MotionEvent.TOOL_TYPE_ERASER

                                fun finishActivePointer() {
                                    predictedPreviewPoints.clear()
                                    if (useEraser || lastEraserNorm != null) {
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

                                        val xNorm = (event.x / widthPx).coerceIn(-0.1f, 1.5f)
                                        val yNorm = event.y / widthPx
                                        if (useEraser) {
                                            activeStrokeId = null
                                            val pos = Offset(xNorm, yNorm)
                                            eraserHoverNorm = pos
                                            lastEraserNorm = pos
                                            val result = InkStrokeRenderer.eraseStrokesInCircle(
                                                strokes = currentStrokes,
                                                decodedLookup = { s -> decodeCachedPoints(s) },
                                                fromXNorm = xNorm,
                                                fromYNorm = yNorm,
                                                toXNorm = xNorm,
                                                toYNorm = yNorm,
                                                eraserRadiusNorm = eraserRadiusNorm,
                                                canvasWidthPx = widthPx
                                            )
                                            if (result.removedStrokeIds.isNotEmpty() || result.addedStrokes.isNotEmpty()) {
                                                currentOnEraseSplitApplied(result.removedStrokeIds, result.addedStrokes)
                                            }
                                        } else {
                                            eraserHoverNorm = null
                                            lastEraserNorm = null
                                            val newId = UUID.randomUUID().toString()
                                            activeStrokeId = newId
                                            val firstPt = extractRawInkPoint(event, 0, activeStrokeStartMs, widthPx)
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
                                        if (pIdx < 0) return@pointerInteropFilter true

                                        // Collect every historical raw sample without capture-time smoothing
                                        for (h in 0 until event.historySize) {
                                            val hxNorm = event.getHistoricalX(pIdx, h) / widthPx
                                            val hyNorm = event.getHistoricalY(pIdx, h) / widthPx
                                            if (useEraser) {
                                                val prev = lastEraserNorm ?: Offset(hxNorm, hyNorm)
                                                val result = InkStrokeRenderer.eraseStrokesInCircle(
                                                    strokes = currentStrokes,
                                                    decodedLookup = { s -> decodeCachedPoints(s) },
                                                    fromXNorm = prev.x,
                                                    fromYNorm = prev.y,
                                                    toXNorm = hxNorm,
                                                    toYNorm = hyNorm,
                                                    eraserRadiusNorm = eraserRadiusNorm,
                                                    canvasWidthPx = widthPx
                                                )
                                                lastEraserNorm = Offset(hxNorm, hyNorm)
                                                if (result.removedStrokeIds.isNotEmpty() || result.addedStrokes.isNotEmpty()) {
                                                    currentOnEraseSplitApplied(result.removedStrokeIds, result.addedStrokes)
                                                }
                                            } else {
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
                                        }

                                        val cxNorm = event.getX(pIdx) / widthPx
                                        val cyNorm = event.getY(pIdx) / widthPx
                                        if (useEraser) {
                                            val prev = lastEraserNorm ?: Offset(cxNorm, cyNorm)
                                            val curPos = Offset(cxNorm, cyNorm)
                                            eraserHoverNorm = curPos
                                            lastEraserNorm = curPos
                                            val result = InkStrokeRenderer.eraseStrokesInCircle(
                                                strokes = currentStrokes,
                                                decodedLookup = { s -> decodeCachedPoints(s) },
                                                fromXNorm = prev.x,
                                                fromYNorm = prev.y,
                                                toXNorm = cxNorm,
                                                toYNorm = cyNorm,
                                                eraserRadiusNorm = eraserRadiusNorm,
                                                canvasWidthPx = widthPx
                                            )
                                            if (result.removedStrokeIds.isNotEmpty() || result.addedStrokes.isNotEmpty()) {
                                                currentOnEraseSplitApplied(result.removedStrokeIds, result.addedStrokes)
                                            }
                                        } else {
                                            activeRawPoints.add(
                                                extractRawInkPoint(event, pIdx, activeStrokeStartMs, widthPx)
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
                                                val predicted = predictor.predict()
                                                if (predicted != null) {
                                                    try {
                                                        val predIdx = predicted.findPointerIndex(activePointerId)
                                                            .takeIf { it >= 0 } ?: 0
                                                        if (predIdx < predicted.pointerCount) {
                                                            predictedPreviewPoints.add(
                                                                extractRawInkPoint(
                                                                    predicted,
                                                                    predIdx,
                                                                    activeStrokeStartMs,
                                                                    widthPx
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
                drawPaperBackground(pageBackground)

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
                    drawInkStroke(
                        rawPoints = pts,
                        colorArgb = stroke.colorArgb,
                        baseWidthPx = stroke.baseWidthPx
                    )
                }

                // Draw any recently-finished strokes until parent state catches up (prevents disappearing lines)
                for ((pendingId, overlay) in pendingCommittedStrokes) {
                    if (!drawnStrokeIds.contains(pendingId)) {
                        drawInkStroke(
                            rawPoints = overlay.points,
                            colorArgb = overlay.colorArgb,
                            baseWidthPx = overlay.baseWidthPx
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
                        baseWidthPx = selectedWidthPx
                    )
                }

                // Accurate circular eraser area reticle matching selected size
                eraserHoverNorm?.let { normPos ->
                    val center = Offset(normPos.x * size.width, normPos.y * size.width)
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

            if (strokes.none { !it.isErased } &&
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
                        .padding(bottom = 18.dp)
                )
            }
        }
    }
}

private fun extractRawInkPoint(
    event: MotionEvent,
    pointerIndex: Int,
    strokeStartMs: Long,
    canvasWidthPx: Float
): InkPoint {
    return InkPoint(
        x = event.getX(pointerIndex) / canvasWidthPx,
        y = event.getY(pointerIndex) / canvasWidthPx,
        t = max(0f, (event.eventTime - strokeStartMs).toFloat()),
        pressure = event.getPressure(pointerIndex).coerceIn(0.05f, 1f),
        tilt = event.getAxisValue(MotionEvent.AXIS_TILT, pointerIndex),
        orientation = event.getAxisValue(MotionEvent.AXIS_ORIENTATION, pointerIndex)
    )
}
