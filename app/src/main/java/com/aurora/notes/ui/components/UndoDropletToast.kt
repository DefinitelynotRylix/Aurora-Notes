package com.aurora.notes.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.notes.ui.theme.AuroraRoyalViolet
import com.aurora.notes.ui.theme.LocalAuroraPerformanceMode
import com.aurora.notes.viewmodel.NotesViewModel.PendingUndoAction
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
 * 1. Swims up as a small circle droplet from behind the navigation bar.
 * 2. Extends smoothly above the navigation bar into a compact pill showing message + Undo chip.
 * 3. Collapses back into a circle droplet.
 * 4. Drops down beneath the navigation bar and fades away.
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
    val isPerformanceMode = LocalAuroraPerformanceMode.current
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

    val activeUndo = if (isEditorClosed) pendingUndo else null

    var renderedUndo by remember { mutableStateOf<PendingUndoAction?>(null) }
    var phase by remember { mutableStateOf(UndoDropletPhase.HIDDEN) }

    val travelY = remember { Animatable(swimOriginYPx) }
    val expandProgress = remember { Animatable(0f) }
    val shellAlpha = remember { Animatable(0f) }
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
                    launch { shellAlpha.animateTo(1f, tween(100)) }
                    launch { stretchX.animateTo(1f, tween(120)) }
                    launch { stretchY.animateTo(1f, tween(120)) }
                    launch { dropletIconAlpha.animateTo(0f, tween(90)) }
                    launch { expandProgress.animateTo(1f, tween(200, easing = DropletOvershootEasing)) }
                    launch { contentAlpha.animateTo(1f, tween(150, easing = LinearOutSlowInEasing)) }
                }
                return@LaunchedEffect
            }

            // Reset to tucked circle behind the navigation bar
            phase = UndoDropletPhase.SWIMMING_UP
            travelY.snapTo(swimOriginYPx)
            expandProgress.snapTo(0f)
            shellAlpha.snapTo(0f)
            stretchX.snapTo(0.84f)
            stretchY.snapTo(1.14f)
            contentAlpha.snapTo(0f)
            dropletIconAlpha.snapTo(1f)

            // Phase 1: Swim up as a circle droplet from behind the navigation bar
            coroutineScope {
                launch {
                    shellAlpha.animateTo(1f, tween(110, easing = LinearOutSlowInEasing))
                }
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

            // Phase 4: Dip gently then drop underneath the navigation bar and disappear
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
                    delay(115L)
                    shellAlpha.animateTo(0f, tween(170, easing = FastOutLinearInEasing))
                }
            }
            phase = UndoDropletPhase.HIDDEN
            renderedUndo = null
        }
    }

    val currentItem = renderedUndo
    if (currentItem == null || phase == UndoDropletPhase.HIDDEN) return

    val borderColor = if (isPerformanceMode) {
        Color(0xFF8E52F5).copy(alpha = 0.55f)
    } else {
        Color.White.copy(alpha = 0.18f)
    }

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = restingBottomPadding)
            .graphicsLayer {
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
                Surface(
                    shape = CircleShape,
                    color = if (isPerformanceMode) Color(0xFF211B2B) else Color.Transparent,
                    border = BorderStroke(0.9.dp, borderColor),
                    shadowElevation = if (isPerformanceMode) 4.dp else 10.dp,
                    modifier = Modifier.height(circleSizeDp)
                ) {
                    Box(
                        modifier = if (isPerformanceMode) {
                            Modifier.background(Color(0xFF211B2B))
                        } else {
                            Modifier.background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xEB36284A),
                                        Color(0xEB1C1528)
                                    )
                                )
                            )
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        if (!isPerformanceMode) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                AuroraRoyalViolet.copy(alpha = 0.14f),
                                                Color.Transparent,
                                                AuroraRoyalViolet.copy(alpha = 0.18f)
                                            )
                                        )
                                    )
                            )
                        }
                    }
                }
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
                        tint = Color(0xFFD2B0FF),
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
                            color = Color(0xFFF5EEFE),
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
