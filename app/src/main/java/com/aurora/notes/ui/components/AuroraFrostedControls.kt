package com.aurora.notes.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.aurora.notes.ui.theme.AuroraDangerRed
import com.aurora.notes.ui.theme.AuroraRoyalViolet
import com.aurora.notes.ui.theme.LocalAuroraDarkTheme
import com.aurora.notes.ui.theme.LocalAuroraPerformanceMode
import kotlin.math.abs

enum class FrostedGlassVariant {
    NEUTRAL,
    TINTED,
    ACCENT,
    DANGER
}

/**
 * Shared frosted glass styling modifier for buttons, chips, pills, and floating overlays.
 * Uses a milky/smoky translucent gradient with high legibility so underlying card text never
 * bleeds starkly through floating menus, plus a delicate uniform hairline border. Optionally blurs
 * the captured backdrop layer on Android 12+ for floating overlays when [useBackdropBlur] is true.
 * Automatically collapses to flat solid surfaces when Performance Mode is ON.
 */
@Composable
fun Modifier.frostedAuroraSurface(
    shape: Shape,
    variant: FrostedGlassVariant = FrostedGlassVariant.NEUTRAL,
    borderWidth: Dp = 0.85.dp,
    useBackdropBlur: Boolean = false
): Modifier {
    val isDarkTheme = LocalAuroraDarkTheme.current
    val isPerformanceMode = LocalAuroraPerformanceMode.current
    val backdropState = if (useBackdropBlur && !isPerformanceMode) LocalAuroraBackdropState.current else null
    val supportsLiveBlur = !isPerformanceMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    if (isPerformanceMode) {
        val solidBg = when (variant) {
            FrostedGlassVariant.NEUTRAL -> if (isDarkTheme) Color(0xFF271F35) else Color(0xFFFFFFFF)
            FrostedGlassVariant.TINTED -> if (isDarkTheme) Color(0xFF34244E) else Color(0xFFF3EBFF)
            FrostedGlassVariant.ACCENT -> if (isDarkTheme) Color(0xFF8347F0) else Color(0xFF6929F5)
            FrostedGlassVariant.DANGER -> if (isDarkTheme) Color(0xFF3A1D28) else Color(0xFFFFEBF0)
        }
        val solidBorder = when (variant) {
            FrostedGlassVariant.NEUTRAL -> if (isDarkTheme) Color(0xFF423557) else Color(0xFFDCD0EE)
            FrostedGlassVariant.TINTED -> if (isDarkTheme) Color(0xFF7B4EC9) else AuroraRoyalViolet.copy(alpha = 0.65f)
            FrostedGlassVariant.ACCENT -> Color.Transparent
            FrostedGlassVariant.DANGER -> AuroraDangerRed.copy(alpha = if (isDarkTheme) 0.45f else 0.35f)
        }
        return this
            .clip(shape)
            .background(solidBg, shape)
            .let { base ->
                if (solidBorder == Color.Transparent || borderWidth <= 0.dp) base
                else base.border(borderWidth, solidBorder, shape)
            }
    }

    val density = LocalDensity.current
    val canDrawLiveBlur = backdropState != null && supportsLiveBlur
    val blurLayer = if (canDrawLiveBlur) rememberGraphicsLayer() else null
    val surfaceWindowOrigin = if (canDrawLiveBlur) remember { FloatArray(2) } else null
    val blurRadiusPx = with(density) { 10.dp.toPx() }
    val blurEffect = remember(blurRadiusPx, canDrawLiveBlur) {
        if (canDrawLiveBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            android.graphics.RenderEffect
                .createBlurEffect(blurRadiusPx, blurRadiusPx, android.graphics.Shader.TileMode.CLAMP)
                .asComposeRenderEffect()
        } else {
            null
        }
    }

    val fillBrush = remember(variant, isDarkTheme) {
        when (variant) {
            FrostedGlassVariant.NEUTRAL -> if (isDarkTheme) {
                Brush.verticalGradient(
                    listOf(Color(0xEB2A203B), Color(0xE221192F))
                )
            } else {
                Brush.verticalGradient(
                    listOf(Color(0xF5FFFFFF), Color(0xECF8F3FF))
                )
            }

            FrostedGlassVariant.TINTED -> if (isDarkTheme) {
                Brush.verticalGradient(
                    listOf(Color(0xE0392657), Color(0xD62B1D44))
                )
            } else {
                Brush.verticalGradient(
                    listOf(Color(0xF2F5EEFF), Color(0xE8ECE0FF))
                )
            }

            FrostedGlassVariant.ACCENT -> if (isDarkTheme) {
                Brush.linearGradient(
                    listOf(Color(0xEE6D32F0), Color(0xE68B4FF0))
                )
            } else {
                Brush.linearGradient(
                    listOf(Color(0xEE6929F5), Color(0xE68B4CF0))
                )
            }

            FrostedGlassVariant.DANGER -> if (isDarkTheme) {
                Brush.verticalGradient(
                    listOf(Color(0xE63B1B28), Color(0xDC2E141F))
                )
            } else {
                Brush.verticalGradient(
                    listOf(Color(0xF2FFF0F4), Color(0xE8FFE5EC))
                )
            }
        }
    }

    val subtleSheenColor = when (variant) {
        FrostedGlassVariant.ACCENT -> Color.White.copy(alpha = if (isDarkTheme) 0.08f else 0.12f)
        FrostedGlassVariant.DANGER -> Color.White.copy(alpha = if (isDarkTheme) 0.03f else 0.22f)
        else -> Color.White.copy(alpha = if (isDarkTheme) 0.05f else 0.24f)
    }

    val sheenBrush = remember(subtleSheenColor) {
        Brush.verticalGradient(
            0.0f to subtleSheenColor,
            0.48f to Color.Transparent,
            1.0f to Color.Transparent
        )
    }

    val borderColor = remember(variant, isDarkTheme) {
        when (variant) {
            FrostedGlassVariant.NEUTRAL -> if (isDarkTheme) Color.White.copy(alpha = 0.12f) else Color(0xFFD6C6EC).copy(alpha = 0.65f)
            FrostedGlassVariant.TINTED -> if (isDarkTheme) Color(0xFFC296FD).copy(alpha = 0.28f) else AuroraRoyalViolet.copy(alpha = 0.26f)
            FrostedGlassVariant.ACCENT -> Color.White.copy(alpha = if (isDarkTheme) 0.16f else 0.20f)
            FrostedGlassVariant.DANGER -> if (isDarkTheme) Color(0xFFFB7185).copy(alpha = 0.28f) else AuroraDangerRed.copy(alpha = 0.24f)
        }
    }

    return this
        .let { base ->
            if (backdropState != null && blurLayer != null && surfaceWindowOrigin != null && blurEffect != null) {
                base
                    .onGloballyPositioned { coords ->
                        val pos = coords.positionInWindow()
                        if (abs(surfaceWindowOrigin[0] - pos.x) > 0.5f ||
                            abs(surfaceWindowOrigin[1] - pos.y) > 0.5f
                        ) {
                            surfaceWindowOrigin[0] = pos.x
                            surfaceWindowOrigin[1] = pos.y
                            backdropState.invalidate()
                        }
                    }
                    .clip(shape)
                    .drawBehind {
                        if (backdropState.isReady) {
                            @Suppress("UNUSED_VARIABLE")
                            val version = backdropState.frameVersion
                            val wPx = size.width.toInt().coerceAtLeast(1)
                            val hPx = size.height.toInt().coerceAtLeast(1)
                            val origin = backdropState.originInWindow
                            val dx = -(surfaceWindowOrigin[0] - origin.x)
                            val dy = -(surfaceWindowOrigin[1] - origin.y)
                            blurLayer.renderEffect = blurEffect
                            blurLayer.record(size = IntSize(wPx, hPx)) {
                                drawRect(color = backdropState.backgroundColor)
                                translate(left = dx, top = dy) {
                                    drawLayer(backdropState.layer)
                                }
                            }
                            drawLayer(blurLayer)
                        }
                    }
            } else {
                base.clip(shape)
            }
        }
        .background(fillBrush, shape)
        .background(sheenBrush, shape)
        .let { base ->
            if (borderWidth <= 0.dp) base
            else base.border(borderWidth, borderColor, shape)
        }
}

/**
 * Box-free leading icon used beside section rows (Backup, Help, Danger Zone).
 * Keeps the icon's original shape with no surrounding container box in either mode.
 * In non-Performance Mode, applies a soft frosted glass gradient mask directly onto the glyph itself.
 */
@Composable
fun FrostedAuroraIconBadge(
    icon: ImageVector,
    contentDescription: String? = null,
    tint: Color,
    isDanger: Boolean = false,
    size: Dp = 24.dp,
    iconSize: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val isDarkTheme = LocalAuroraDarkTheme.current
    val isPerformanceMode = LocalAuroraPerformanceMode.current

    if (isPerformanceMode) {
        Box(
            modifier = modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize)
            )
        }
    } else {
        val glyphBrush = remember(isDanger, isDarkTheme) {
            when {
                isDanger && isDarkTheme -> Brush.verticalGradient(
                    listOf(
                        Color(0xF0FFD0DA),
                        Color(0xCCF45B7A),
                        Color(0x9EC81E45)
                    )
                )
                isDanger -> Brush.verticalGradient(
                    listOf(
                        Color(0xE8F4718E),
                        Color(0xCCE11D48),
                        Color(0xAD9F1239)
                    )
                )
                isDarkTheme -> Brush.verticalGradient(
                    listOf(
                        Color(0xF2F3E8FF),
                        Color(0xC9C296FD),
                        Color(0x998C52E8)
                    )
                )
                else -> Brush.verticalGradient(
                    listOf(
                        Color(0xE8A77BF0),
                        Color(0xCC6929F5),
                        Color(0xAB4C1DC4)
                    )
                )
            }
        }

        Box(
            modifier = modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = glyphBrush,
                            blendMode = BlendMode.SrcAtop
                        )
                    }
            )
        }
    }
}

/**
 * Lightly frosted glass capsule toggle switch matching the Aurora violet glass language.
 * Uses pure Box + subtle drawBehind glow (no Surface shadowElevation) to avoid octagon artifacts
 * on translucent fills. Collapses to flat solid fills when Performance Mode is ON.
 */
@Composable
fun FrostedAuroraSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val isDarkTheme = LocalAuroraDarkTheme.current
    val isPerformanceMode = LocalAuroraPerformanceMode.current
    val trackWidth = 52.dp
    val trackHeight = 30.dp
    val thumbSize = 22.dp
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) trackWidth - thumbSize - 4.dp else 4.dp,
        animationSpec = tween(durationMillis = 220),
        label = "frosted_switch_thumb_offset"
    )
    val thumbColor by animateColorAsState(
        targetValue = when {
            isPerformanceMode && checked -> Color.White
            isPerformanceMode && isDarkTheme -> Color(0xFF9185A6)
            isPerformanceMode -> Color(0xFF7D7294)
            checked -> Color(0xF7FFFFFF)
            isDarkTheme -> Color(0x9E9E8EC0)
            else -> Color(0xEBFFFFFF)
        },
        animationSpec = tween(durationMillis = 200),
        label = "frosted_switch_thumb_color"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val glowColor = if (isDarkTheme) Color(0xFF9D5AF5) else Color(0xFF6929F5)

    val trackVariant = if (checked) FrostedGlassVariant.ACCENT else FrostedGlassVariant.NEUTRAL

    Box(
        modifier = modifier
            .size(width = trackWidth, height = trackHeight)
            .let { base ->
                if (!isPerformanceMode && checked) {
                    base.drawBehind {
                        val cr = size.height / 2f
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                0.0f to glowColor.copy(alpha = if (isDarkTheme) 0.22f else 0.16f),
                                0.72f to glowColor.copy(alpha = if (isDarkTheme) 0.08f else 0.06f),
                                1.0f to Color.Transparent,
                                center = center,
                                radius = size.width * 0.62f
                            ),
                            topLeft = Offset(-2.dp.toPx(), -2.dp.toPx()),
                            size = size.copy(
                                width = size.width + 4.dp.toPx(),
                                height = size.height + 4.dp.toPx()
                            ),
                            cornerRadius = CornerRadius(cr + 2.dp.toPx(), cr + 2.dp.toPx())
                        )
                    }
                } else {
                    base
                }
            }
            .frostedAuroraSurface(
                shape = CircleShape,
                variant = trackVariant,
                borderWidth = if (checked && isPerformanceMode) 0.dp else 0.85.dp
            )
            .clickable(
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null
            ) {
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(thumbSize)
                .let { base ->
                    if (isPerformanceMode) {
                        base
                    } else {
                        base.drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    0.0f to Color.Black.copy(alpha = if (isDarkTheme) 0.20f else 0.11f),
                                    0.72f to Color.Black.copy(alpha = 0.04f),
                                    1.0f to Color.Transparent,
                                    center = Offset(center.x, center.y + 1.dp.toPx()),
                                    radius = size.minDimension * 0.58f
                                ),
                                radius = size.minDimension * 0.58f,
                                center = Offset(center.x, center.y + 1.dp.toPx())
                            )
                        }
                    }
                }
                .clip(CircleShape)
                .background(thumbColor, CircleShape)
                .let { base ->
                    if (isPerformanceMode) {
                        base
                    } else {
                        base.border(
                            width = 0.5.dp,
                            color = if (checked) {
                                Color.White.copy(alpha = 0.65f)
                            } else if (isDarkTheme) {
                                Color.White.copy(alpha = 0.14f)
                            } else {
                                Color(0xFFD6C6EC).copy(alpha = 0.58f)
                            },
                            shape = CircleShape
                        )
                    }
                }
        )
    }
}
