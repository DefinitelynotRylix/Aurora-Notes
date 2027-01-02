package com.aurora.notes.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.notes.ui.theme.LocalAuroraDarkTheme
import com.aurora.notes.ui.theme.LocalAuroraPerformanceMode
import com.aurora.notes.viewmodel.NotesViewModel.PendingUndoAction
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class UndoDropletPhase {
    HIDDEN,
    SWIMMING_UP,
    EXTENDED,
    COLLAPSING,
    DROPPING
}

private val DropletOvershootEasing = CubicBezierEasing(0.22f, 1.18f, 0.36f, 1f)
private val DropletSwimEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val DropletPlungeEasing = CubicBezierEasing(0.55f, 0.04f, 0.76f, 0.35f)

/**
 * Compact liquid-droplet Undo toast designed to render inside Scaffold's content
 * (strictly **underneath** the bottom navigation bar):
 * 1. Swims up as a small frosted glass circle droplet from behind the navigation bar.
 * 2. Extends smoothly above the navigation bar into a compact frosted pill showing message + Undo chip.
 * 3. Collapses back into a frosted circle droplet.
 * 4. Drops down beneath the navigation bar while preserving live frosted blur until tucked away.
 */
@Composable
fun UndoDropletToast(
    pendingUndo: PendingUndoAction?,
    isEditorClosed: Boolean,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val adaptive = rememberAuroraAdaptiveLayout()
    val isDarkTheme = LocalAuroraDarkTheme.current
    val isPerformanceMode = LocalAuroraPerformanceMode.current
    val backdropState = if (isPerformanceMode) null else LocalAuroraBackdropState.current
    val supportsLiveBlur = !isPerformanceMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val undoInteractionSource = remember { MutableInteractionSource() }

    val compact = adaptive.isCompactHeightLandscape
    val circleSizeDp = if (compact) 32.dp else 36.dp
    val maxPillWidthDp = if (compact) 268.dp else 284.dp
    // Rest cleanly above the bottom pill navigation bar:
    // Normal: 12dp bottom + 62dp bar + 12dp top = 86dp (bottom edge sits at 84dp).
    // Compact landscape: 5dp bottom + 46dp bar + 5dp top = 56dp (bottom edge sits at 54dp).
    val restingBottomPadding = if (compact) 54.dp else 84.dp

    val circleSizePx = with(density) { circleSizeDp.toPx() }
    val swimOriginYPx = with(density) { (if (compact) 46.dp else 58.dp).toPx() }
    val overshootYPx = with(density) { (-5.dp).toPx() }
    val dipBeforeDropYPx = with(density) { (-4.dp).toPx() }
    val dropTargetYPx = with(density) { (if (compact) 58.dp else 76.dp).toPx() }

    val blurLayer = if (supportsLiveBlur && backdropState != null) rememberGraphicsLayer() else null
    val toastOriginInWindow = remember { FloatArray(2) }
    val blurRadiusPx = with(density) { 12.dp.toPx() }
    val blurEffect = remember(blurRadiusPx, supportsLiveBlur) {
        if (supportsLiveBlur) {
            createAuroraBackdropRenderEffect(blurRadiusPx = blurRadiusPx, saturation = 1.55f)
        } else {
            null
        }
    }

    val glowBlurRadiusPx = with(density) { 10.dp.toPx() }
    val glowYOffsetPx = with(density) { 3.dp.toPx() }
    val glowPaint = if (!isPerformanceMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        remember { android.graphics.Paint().apply { isAntiAlias = true } }
    } else {
        null
    }
    val glowMaskFilter = if (!isPerformanceMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        remember(glowBlurRadiusPx) {
            android.graphics.BlurMaskFilter(
                glowBlurRadiusPx.coerceAtLeast(1f),
                android.graphics.BlurMaskFilter.Blur.NORMAL
            )
        }
    } else {
        null
    }

    val activeUndo = if (isEditorClosed) pendingUndo else null

    var renderedUndo by remember { mutableStateOf<PendingUndoAction?>(null) }
    var phase by remember { mutableStateOf(UndoDropletPhase.HIDDEN) }

    val travelY = remember { Animatable(swimOriginYPx) }
    val expandProgress = remember { Animatable(0f) }
    val shellAlpha = remember { Animatable(1f) }
    val stretchX = remember { Animatable(0.84f) }
    val stretchY = remember { Animatable(1.14f) }
    val contentAlpha = remember { Animatable(0f) }
    val dropletIconAlpha = remember { Animatable(1f) }

    LaunchedEffect(activeUndo?.id, activeUndo != null) {
        if (activeUndo != null) {
            val isAlreadyVisible = renderedUndo != null &&
                (phase == UndoDropletPhase.EXTENDED || phase == UndoDropletPhase.SWIMMING_UP)
            renderedUndo = activeUndo
            if (isAlreadyVisible) {
                phase = UndoDropletPhase.EXTENDED
                coroutineScope {
                    launch { travelY.animateTo(0f, tween(160, easing = DropletSwimEasing)) }
                    launch { shellAlpha.animateTo(1f, tween(60)) }
                    launch { stretchX.animateTo(1f, tween(120)) }
                    launch { stretchY.animateTo(1f, tween(120)) }
                    launch { dropletIconAlpha.animateTo(0f, tween(90)) }
                    launch { expandProgress.animateTo(1f, tween(200, easing = DropletOvershootEasing)) }
                    launch { contentAlpha.animateTo(1f, tween(150, easing = LinearOutSlowInEasing)) }
                }
                return@LaunchedEffect
            }

            // Reset to tucked circle behind the navigation bar with full frosted glass opacity
            phase = UndoDropletPhase.SWIMMING_UP
            travelY.snapTo(swimOriginYPx)
            expandProgress.snapTo(0f)
            shellAlpha.snapTo(1f)
            stretchX.snapTo(0.84f)
            stretchY.snapTo(1.14f)
            contentAlpha.snapTo(0f)
            dropletIconAlpha.snapTo(1f)

            // Phase 1: Swim up as a circle droplet from behind the navigation bar
            coroutineScope {
                launch {
                    travelY.animateTo(
                        targetValue = 0f,
                        animationSpec = keyframes {
                            durationMillis = 270
                            swimOriginYPx at 0 using DropletSwimEasing
                            overshootYPx at 195 using DropletSwimEasing
                            0f at 270
                        }
                    )
                }
                launch {
                    stretchX.animateTo(
                        targetValue = 1f,
                        animationSpec = keyframes {
                            durationMillis = 270
                            0.84f at 0 using DropletSwimEasing
                            1.05f at 195 using DropletSwimEasing
                            1f at 270
                        }
                    )
                }
                launch {
                    stretchY.animateTo(
                        targetValue = 1f,
                        animationSpec = keyframes {
                            durationMillis = 270
                            1.14f at 0 using DropletSwimEasing
                            0.94f at 195 using DropletSwimEasing
                            1f at 270
                        }
                    )
                }
            }

            // Phase 2: Extend horizontally from circle into compact pill
            phase = UndoDropletPhase.EXTENDED
            coroutineScope {
                launch {
                    dropletIconAlpha.animateTo(0f, tween(110, easing = FastOutLinearInEasing))
                }
                launch {
                    expandProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(260, easing = DropletOvershootEasing)
                    )
                }
                launch {
                    delay(55L)
                    contentAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(170, easing = LinearOutSlowInEasing)
                    )
                }
            }
        } else if (renderedUndo != null && phase != UndoDropletPhase.HIDDEN) {
            // Phase 3: Collapse smoothly back into a circle droplet above the navigation bar
            phase = UndoDropletPhase.COLLAPSING
            coroutineScope {
                launch {
                    contentAlpha.animateTo(0f, tween(110, easing = FastOutLinearInEasing))
                }
                launch {
                    expandProgress.animateTo(0f, tween(195, easing = FastOutSlowInEasing))
                }
                launch {
                    delay(65L)
                    dropletIconAlpha.animateTo(1f, tween(115, easing = LinearOutSlowInEasing))
                }
            }

            // Phase 4: Dip gently then drop underneath the navigation bar while preserving frosted blur
            phase = UndoDropletPhase.DROPPING
            coroutineScope {
                launch {
                    stretchX.animateTo(
                        targetValue = 0.82f,
                        animationSpec = keyframes {
                            durationMillis = 285
                            1f at 0
                            1.06f at 68
                            0.82f at 285
                        }
                    )
                }
                launch {
                    stretchY.animateTo(
                        targetValue = 1.16f,
                        animationSpec = keyframes {
                            durationMillis = 285
                            1f at 0
                            0.92f at 68
                            1.16f at 285
                        }
                    )
                }
                launch {
                    travelY.animateTo(
                        targetValue = dropTargetYPx,
                        animationSpec = keyframes {
                            durationMillis = 285
                            0f at 0
                            dipBeforeDropYPx at 68 using FastOutSlowInEasing
                            dropTargetYPx at 285 using DropletPlungeEasing
                        }
                    )
                }
                launch {
                    // Keep full frosted glass alpha until the droplet is tucking behind the nav bar
                    delay(215L)
                    shellAlpha.animateTo(0f, tween(70, easing = FastOutLinearInEasing))
                }
            }
            phase = UndoDropletPhase.HIDDEN
            renderedUndo = null
        }
    }

    val currentItem = renderedUndo
    if (currentItem == null || phase == UndoDropletPhase.HIDDEN) return

    val glassFillBrush = remember(isDarkTheme, isPerformanceMode, supportsLiveBlur) {
        when {
            isPerformanceMode && isDarkTheme -> Brush.verticalGradient(
                listOf(Color(0xFF211B2B), Color(0xFF211B2B))
            )
            isPerformanceMode -> Brush.verticalGradient(
                listOf(Color.White, Color.White)
            )
            supportsLiveBlur && isDarkTheme -> Brush.verticalGradient(
                listOf(Color(0x942C2040), Color(0x6B181126), Color(0x85221734))
            )
            supportsLiveBlur -> Brush.verticalGradient(
                listOf(Color(0x9EFFFFFF), Color(0x70F8F2FF), Color(0x84F2E9FF))
            )
            isDarkTheme -> Brush.verticalGradient(
                listOf(Color(0xD62C2040), Color(0xC9181126), Color(0xD1221734))
            )
            else -> Brush.verticalGradient(
                listOf(Color(0xE0FFFFFF), Color(0xCCF8F2FF), Color(0xD8F2E9FF))
            )
        }
    }
    val topSheenBrush = remember(isDarkTheme) {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = if (isDarkTheme) 0.16f else 0.56f),
            0.44f to Color.Transparent,
            1.0f to Color.Transparent
        )
    }
    val borderColor = when {
        isPerformanceMode && isDarkTheme -> Color(0xFF8E52F5).copy(alpha = 0.55f)
        isPerformanceMode -> Color(0xFFDFD3F3)
        isDarkTheme -> Color.White.copy(alpha = 0.19f)
        else -> Color.White.copy(alpha = 0.78f)
    }
    val labelTextColor = if (isDarkTheme) Color(0xFFF7EEFC) else Color(0xFF2B194D)
    val dropletIconTint = if (isDarkTheme) Color(0xFFD2B0FF) else Color(0xFF5925DC)
    val glowColor = if (isDarkTheme) {
        Color.Black.copy(alpha = 0.44f)
    } else {
        Color(0xFF1E1430).copy(alpha = 0.18f)
    }

    // Outer non-translated anchor keeps exact un-shifted resting window origin for live backdrop sampling
    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = restingBottomPadding)
            .onGloballyPositioned { coords ->
                if (backdropState != null) {
                    val pos = coords.positionInWindow()
                    if (abs(toastOriginInWindow[0] - pos.x) > 0.5f ||
                        abs(toastOriginInWindow[1] - pos.y) > 0.5f
                    ) {
                        toastOriginInWindow[0] = pos.x
                        toastOriginInWindow[1] = pos.y
                        backdropState.invalidate()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                translationY = travelY.value
                scaleX = stretchX.value
                scaleY = stretchY.value
                alpha = shellAlpha.value.coerceIn(0f, 1f)
            },
            contentAlignment = Alignment.Center
        ) {
            SubcomposeLayout { constraints ->
                val maxContentPx = maxPillWidthDp.roundToPx().coerceAtMost(constraints.maxWidth)
                val circlePx = circleSizePx.roundToInt()

                val measurePlaceable = subcompose("measure") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
                        modifier = Modifier
                            .widthIn(max = maxPillWidthDp)
                            .height(circleSizeDp)
                            .padding(
                                start = if (compact) 12.dp else 14.dp,
                                end = if (compact) 4.dp else 6.dp
                            )
                    ) {
                        Text(
                            text = currentItem.message,
                            fontSize = if (compact) 11.sp else 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .height(if (compact) 22.dp else 24.dp)
                                .padding(horizontal = if (compact) 8.dp else 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = null,
                                modifier = Modifier.size(if (compact) 11.dp else 12.5.dp)
                            )
                            Text(
                                text = "Undo",
                                fontSize = if (compact) 10.5.sp else 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }.first().measure(
                    Constraints(
                        minWidth = 0,
                        maxWidth = maxContentPx,
                        minHeight = circlePx,
                        maxHeight = circlePx
                    )
                )

                val targetWidthPx = measurePlaceable.width.coerceIn(circlePx, maxContentPx)
                val p = expandProgress.value.coerceIn(0f, 1.25f)
                val animatedWidthPx = (circlePx + (targetWidthPx - circlePx) * p)
                    .roundToInt()
                    .coerceIn(circlePx, maxContentPx)

                val surfacePlaceable = subcompose("surface") {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .let { base ->
                                if (isPerformanceMode) {
                                    base
                                } else {
                                    base.drawBehind {
                                        drawAuroraSoftGlow(
                                            shape = CircleShape,
                                            color = glowColor,
                                            blurRadiusPx = glowBlurRadiusPx,
                                            yOffsetPx = glowYOffsetPx,
                                            cachedPaint = glowPaint,
                                            cachedMaskFilter = glowMaskFilter
                                        )
                                    }
                                }
                            }
                            .clip(CircleShape)
                            .drawBehind {
                                if (backdropState != null && backdropState.isReady && blurLayer != null && blurEffect != null) {
                                    @Suppress("UNUSED_VARIABLE")
                                    val version = backdropState.frameVersion
                                    val wPx = size.width.toInt().coerceAtLeast(1)
                                    val hPx = size.height.toInt().coerceAtLeast(1)
                                    val origin = backdropState.originInWindow
                                    val dx = -(toastOriginInWindow[0] - origin.x)
                                    val dy = -((toastOriginInWindow[1] + travelY.value) - origin.y)
                                    blurLayer.renderEffect = blurEffect
                                    blurLayer.record(size = IntSize(wPx, hPx)) {
                                        drawRect(color = backdropState.backgroundColor)
                                        androidx.compose.ui.graphics.drawscope.translate(
                                            left = dx,
                                            top = dy
                                        ) {
                                            drawLayer(backdropState.layer)
                                        }
                                    }
                                    drawLayer(blurLayer)
                                }
                            }
                            .background(glassFillBrush, CircleShape)
                            .let { base ->
                                if (isPerformanceMode) base
                                else base.background(topSheenBrush, CircleShape)
                            }
                            .border(0.95.dp, borderColor, CircleShape)
                    )
                }.first().measure(Constraints.fixed(animatedWidthPx, circlePx))

                val iconPlaceable = subcompose("icon") {
                    Box(
                        modifier = Modifier
                            .size(circleSizeDp)
                            .graphicsLayer {
                                val ia = dropletIconAlpha.value.coerceIn(0f, 1f)
                                alpha = ia
                                val s = 0.65f + 0.35f * ia
                                scaleX = s
                                scaleY = s
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = null,
                            tint = dropletIconTint,
                            modifier = Modifier.size(if (compact) 14.dp else 16.dp)
                        )
                    }
                }.first().measure(Constraints.fixed(circlePx, circlePx))

                val contentClipPlaceable = subcompose("content") {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(
                                width = with(density) { animatedWidthPx.toDp() },
                                height = circleSizeDp
                            )
                            .clip(CircleShape)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
                            modifier = Modifier
                                .widthIn(max = maxPillWidthDp)
                                .height(circleSizeDp)
                                .padding(
                                    start = if (compact) 12.dp else 14.dp,
                                    end = if (compact) 4.dp else 6.dp
                                )
                                .graphicsLayer {
                                    val a = contentAlpha.value.coerceIn(0f, 1f)
                                    alpha = a
                                    val s = 0.88f + 0.12f * a
                                    scaleX = s
                                    scaleY = s
                                }
                        ) {
                            Text(
                                text = currentItem.message,
                                color = labelTextColor,
                                fontSize = if (compact) 11.sp else 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            val isInteractive = phase == UndoDropletPhase.EXTENDED
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .height(if (compact) 22.dp else 24.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF7B35E8))
                                    .clickable(
                                        enabled = isInteractive,
                                        interactionSource = undoInteractionSource,
                                        indication = null
                                    ) {
                                        onUndo()
                                    }
                                    .padding(horizontal = if (compact) 8.dp else 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Undo,
                                    contentDescription = "Undo",
                                    tint = Color.White,
                                    modifier = Modifier.size(if (compact) 11.dp else 12.5.dp)
                                )
                                Text(
                                    text = "Undo",
                                    color = Color.White,
                                    fontSize = if (compact) 10.5.sp else 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }.first().measure(Constraints.fixed(animatedWidthPx, circlePx))

                layout(animatedWidthPx, circlePx) {
                    surfacePlaceable.placeRelative(0, 0)
                    iconPlaceable.placeRelative((animatedWidthPx - circlePx) / 2, 0)
                    contentClipPlaceable.placeRelative(0, 0)
                }
            }
        }
    }
}

