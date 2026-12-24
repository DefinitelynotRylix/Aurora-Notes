package com.aurora.notes.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aurora.notes.ui.theme.LocalAuroraDarkTheme
import com.aurora.notes.ui.theme.LocalAuroraPerformanceMode
import kotlinx.coroutines.launch

private val PopEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val RingEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/**
 * Tactile rounded-square checkbox with a springy pop, subtle expanding halo ring,
 * and left-to-right stroke-drawn checkmark when marked completed.
 * Never replays on initial composition; respects [LocalAuroraPerformanceMode].
 */
@Composable
fun AuroraAnimatedCheckbox(
    checked: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 15.dp,
    enabled: Boolean = true
) {
    val isDark = LocalAuroraDarkTheme.current
    val isPerformanceMode = LocalAuroraPerformanceMode.current

    var prevChecked by remember { mutableStateOf(checked) }
    val scaleAnim = remember { Animatable(1f) }
    val checkProgress = remember { Animatable(if (checked) 1f else 0f) }
    val ringProgress = remember { Animatable(1f) }

    val bgColor by animateColorAsState(
        targetValue = when {
            checked -> accentColor.copy(alpha = if (enabled) 1f else 0.72f)
            isDark -> Color(0xFF1B1524)
            else -> Color.White
        },
        animationSpec = tween(durationMillis = 170),
        label = "aurora_cb_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            checked -> accentColor.copy(alpha = if (enabled) 1f else 0.72f)
            isDark -> Color(0xFF4A3B60)
            else -> Color(0xFFCAC3D8)
        },
        animationSpec = tween(durationMillis = 170),
        label = "aurora_cb_border"
    )

    LaunchedEffect(checked) {
        if (checked == prevChecked) return@LaunchedEffect
        prevChecked = checked
        if (checked) {
            scaleAnim.snapTo(0.84f)
            checkProgress.snapTo(0f)
            ringProgress.snapTo(0f)
            launch {
                scaleAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = keyframes {
                        durationMillis = 340
                        0.84f at 0
                        1.26f at 136 using PopEasing
                        0.93f at 238 using PopEasing
                        1.0f at 340 using PopEasing
                    }
                )
            }
            launch {
                checkProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = 250,
                        delayMillis = 40,
                        easing = PopEasing
                    )
                )
            }
            if (!isPerformanceMode) {
                launch {
                    ringProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = 400,
                            easing = RingEasing
                        )
                    )
                }
            } else {
                ringProgress.snapTo(1f)
            }
        } else {
            ringProgress.snapTo(1f)
            launch {
                scaleAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = keyframes {
                        durationMillis = 210
                        0.86f at 0
                        1.06f at 120 using PopEasing
                        1.0f at 210 using PopEasing
                    }
                )
            }
            launch {
                checkProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 110)
                )
            }
        }
    }

    val checkPath = remember { Path() }
    val drawnPath = remember { Path() }
    val pathMeasure = remember { PathMeasure() }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                }
        ) {
            val w = this.size.width
            val h = this.size.height
            val corner = w * 0.30f

            // Subtle expanding completion ring
            val rp = ringProgress.value
            if (!isPerformanceMode && rp < 0.99f) {
                val expand = rp * (w * 0.42f)
                val ringAlpha = (1f - rp) * 0.56f
                drawRoundRect(
                    color = accentColor.copy(alpha = ringAlpha),
                    topLeft = Offset(-expand, -expand),
                    size = Size(w + expand * 2f, h + expand * 2f),
                    cornerRadius = CornerRadius(corner + expand * 0.6f, corner + expand * 0.6f),
                    style = Stroke(width = 2.dp.toPx() * (1f - rp * 0.35f))
                )
            }

            // Rounded box fill
            drawRoundRect(
                color = bgColor,
                cornerRadius = CornerRadius(corner, corner)
            )

            // Box border
            if (!checked) {
                drawRoundRect(
                    color = borderColor,
                    cornerRadius = CornerRadius(corner, corner),
                    style = Stroke(width = 1.4.dp.toPx())
                )
            }

            // Animated stroke-drawn checkmark
            val cp = checkProgress.value
            if (cp > 0.01f) {
                checkPath.reset()
                checkPath.moveTo(w * 0.22f, h * 0.52f)
                checkPath.lineTo(w * 0.42f, h * 0.72f)
                checkPath.lineTo(w * 0.79f, h * 0.30f)

                pathMeasure.setPath(checkPath, forceClosed = false)
                drawnPath.reset()
                pathMeasure.getSegment(
                    startDistance = 0f,
                    stopDistance = pathMeasure.length * cp,
                    destination = drawnPath,
                    startWithMoveTo = true
                )
                drawPath(
                    path = drawnPath,
                    color = Color.White.copy(alpha = if (enabled) 1f else 0.85f),
                    style = Stroke(
                        width = (w * 0.16f).coerceAtLeast(1.8.dp.toPx()),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}

/**
 * Ephemeral pop + halo ring + checkmark draw-on burst overlay used when tapping
 * an inline `☐ ` checkbox prefix inside [com.aurora.notes.ui.screens.NoteEditorScreen].
 */
@Composable
fun AuroraCheckboxPopBurst(
    triggerToken: Int,
    accentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp
) {
    val isPerformanceMode = LocalAuroraPerformanceMode.current
    val surfaceBg = MaterialTheme.colorScheme.primary
    val scaleAnim = remember { Animatable(1f) }
    val checkProgress = remember { Animatable(0f) }
    val ringProgress = remember { Animatable(0f) }
    val fadeOut = remember { Animatable(1f) }

    LaunchedEffect(triggerToken) {
        if (triggerToken <= 0) return@LaunchedEffect
        scaleAnim.snapTo(0.84f)
        checkProgress.snapTo(0f)
        ringProgress.snapTo(0f)
        fadeOut.snapTo(1f)

        launch {
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = keyframes {
                    durationMillis = 330
                    0.84f at 0
                    1.32f at 125 using PopEasing
                    0.95f at 225 using PopEasing
                    1.0f at 330 using PopEasing
                }
            )
        }
        launch {
            checkProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 230, delayMillis = 30, easing = PopEasing)
            )
        }
        if (!isPerformanceMode) {
            launch {
                ringProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 400, easing = RingEasing)
                )
            }
        } else {
            ringProgress.snapTo(1f)
        }
        fadeOut.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 150, delayMillis = 300)
        )
    }

    val checkPath = remember { Path() }
    val drawnPath = remember { Path() }
    val pathMeasure = remember { PathMeasure() }

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scaleAnim.value
                scaleY = scaleAnim.value
                alpha = fadeOut.value
            }
    ) {
        val w = this.size.width
        val h = this.size.height
        val corner = w * 0.28f
        val tint = if (accentColor.alpha > 0f) accentColor else surfaceBg

        val rp = ringProgress.value
        if (!isPerformanceMode && rp < 0.99f) {
            val expand = rp * (w * 0.52f)
            val ringAlpha = (1f - rp) * 0.62f
            drawRoundRect(
                color = tint.copy(alpha = ringAlpha),
                topLeft = Offset(-expand, -expand),
                size = Size(w + expand * 2f, h + expand * 2f),
                cornerRadius = CornerRadius(corner + expand * 0.6f, corner + expand * 0.6f),
                style = Stroke(width = 2.dp.toPx() * (1f - rp * 0.35f))
            )
        }

        drawRoundRect(
            color = tint,
            cornerRadius = CornerRadius(corner, corner)
        )

        val cp = checkProgress.value
        if (cp > 0.01f) {
            checkPath.reset()
            checkPath.moveTo(w * 0.22f, h * 0.52f)
            checkPath.lineTo(w * 0.42f, h * 0.72f)
            checkPath.lineTo(w * 0.79f, h * 0.30f)

            pathMeasure.setPath(checkPath, forceClosed = false)
            drawnPath.reset()
            pathMeasure.getSegment(
                startDistance = 0f,
                stopDistance = pathMeasure.length * cp,
                destination = drawnPath,
                startWithMoveTo = true
            )
            drawPath(
                path = drawnPath,
                color = Color.White,
                style = Stroke(
                    width = (w * 0.16f).coerceAtLeast(1.8.dp.toPx()),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}
