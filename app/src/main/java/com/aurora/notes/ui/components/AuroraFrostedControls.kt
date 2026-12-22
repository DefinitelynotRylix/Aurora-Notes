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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aurora.notes.ui.theme.AuroraDangerRed
import com.aurora.notes.ui.theme.AuroraRoyalViolet
import com.aurora.notes.ui.theme.LocalAuroraDarkTheme
import com.aurora.notes.ui.theme.LocalAuroraPerformanceMode

enum class FrostedGlassVariant {
    NEUTRAL,
    TINTED,
    ACCENT,
    DANGER
}

/**
 * Shared subtle frosted glass styling modifier for buttons, chips, pills, and icon containers.
 * Uses a light, airy single-gradient translucent tint with a delicate uniform hairline border
 * (avoiding harsh mid-band highlights or heavy glossy rims). Automatically collapses to flat
 * solid surfaces when Performance Mode is ON.
 */
@Composable
fun Modifier.frostedAuroraSurface(
    shape: Shape,
    variant: FrostedGlassVariant = FrostedGlassVariant.NEUTRAL,
    borderWidth: Dp = 0.85.dp
): Modifier {
    val isDarkTheme = LocalAuroraDarkTheme.current
    val isPerformanceMode = LocalAuroraPerformanceMode.current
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

    val fillBrush = remember(variant, isDarkTheme, supportsLiveBlur) {
        when (variant) {
            FrostedGlassVariant.NEUTRAL -> if (isDarkTheme) {
                if (supportsLiveBlur) {
                    Brush.verticalGradient(
                        listOf(Color(0x6E2C223D), Color(0x5A231B32))
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(Color(0xBA281F38), Color(0xB021192E))
                    )
                }
            } else {
                if (supportsLiveBlur) {
                    Brush.verticalGradient(
                        listOf(Color(0x9EFFFFFF), Color(0x80FBF8FF))
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(Color(0xD9FFFFFF), Color(0xC9F9F5FF))
                    )
                }
            }

            FrostedGlassVariant.TINTED -> if (isDarkTheme) {
                if (supportsLiveBlur) {
                    Brush.verticalGradient(
                        listOf(Color(0x369D5AF5), Color(0x247B35E8))
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(Color(0x3D9D5AF5), Color(0x2E7B35E8))
                    )
                }
            } else {
                if (supportsLiveBlur) {
                    Brush.verticalGradient(
                        listOf(Color(0xBDF5EEFF), Color(0x99ECE0FF))
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(Color(0xD9F4ECFF), Color(0xC7EBDDFF))
                    )
                }
            }

            FrostedGlassVariant.ACCENT -> if (isDarkTheme) {
                Brush.linearGradient(
                    listOf(Color(0xC26D32F0), Color(0xB88B4FF0))
                )
            } else {
                Brush.linearGradient(
                    listOf(Color(0xBD6929F5), Color(0xB38B4CF0))
                )
            }

            FrostedGlassVariant.DANGER -> if (isDarkTheme) {
                Brush.verticalGradient(
                    listOf(Color(0x2CE11D48), Color(0x1FE11D48))
                )
            } else {
                Brush.verticalGradient(
                    listOf(Color(0xC2FFF0F4), Color(0xA6FFE5EC))
                )
            }
        }
    }

    val subtleSheenColor = when (variant) {
        FrostedGlassVariant.ACCENT -> Color.White.copy(alpha = if (isDarkTheme) 0.08f else 0.12f)
        FrostedGlassVariant.DANGER -> Color.White.copy(alpha = if (isDarkTheme) 0.03f else 0.22f)
        else -> Color.White.copy(alpha = if (isDarkTheme) 0.04f else 0.28f)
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
            FrostedGlassVariant.NEUTRAL -> if (isDarkTheme) Color.White.copy(alpha = 0.09f) else Color(0xFFD6C6EC).copy(alpha = 0.56f)
            FrostedGlassVariant.TINTED -> if (isDarkTheme) Color(0xFFC296FD).copy(alpha = 0.24f) else AuroraRoyalViolet.copy(alpha = 0.24f)
            FrostedGlassVariant.ACCENT -> Color.White.copy(alpha = if (isDarkTheme) 0.14f else 0.18f)
            FrostedGlassVariant.DANGER -> if (isDarkTheme) Color(0xFFFB7185).copy(alpha = 0.24f) else AuroraDangerRed.copy(alpha = 0.22f)
        }
    }

    return this
        .clip(shape)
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
