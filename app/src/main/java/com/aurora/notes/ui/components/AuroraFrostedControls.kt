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
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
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
 * Shared frosted glass styling modifier for buttons, chips, pills, and icon containers.
 * Automatically collapses to flat solid surfaces with zero sheen or glow when Performance Mode is ON.
 */
@Composable
fun Modifier.frostedAuroraSurface(
    shape: Shape,
    variant: FrostedGlassVariant = FrostedGlassVariant.NEUTRAL,
    borderWidth: Dp = 1.dp
): Modifier {
    val isDarkTheme = LocalAuroraDarkTheme.current
    val isPerformanceMode = LocalAuroraPerformanceMode.current
    val supportsLiveBlur = !isPerformanceMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    if (isPerformanceMode) {
        val solidBg = when (variant) {
            FrostedGlassVariant.NEUTRAL -> if (isDarkTheme) Color(0xFF271F35) else Color(0xFFFFFFFF)
            FrostedGlassVariant.TINTED -> if (isDarkTheme) Color(0xFF3A2759) else Color(0xFFEFE4FF)
            FrostedGlassVariant.ACCENT -> if (isDarkTheme) Color(0xFF8347F0) else Color(0xFF6929F5)
            FrostedGlassVariant.DANGER -> if (isDarkTheme) Color(0xFF3A1D28) else Color(0xFFFFE4EA)
        }
        val solidBorder = when (variant) {
            FrostedGlassVariant.NEUTRAL -> if (isDarkTheme) Color(0xFF4A3B63) else Color(0xFFD6C6EC)
            FrostedGlassVariant.TINTED -> if (isDarkTheme) Color(0xFF9D5AF5) else AuroraRoyalViolet
            FrostedGlassVariant.ACCENT -> Color.Transparent
            FrostedGlassVariant.DANGER -> AuroraDangerRed.copy(alpha = if (isDarkTheme) 0.55f else 0.42f)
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
                        listOf(Color(0xA62F2344), Color(0x781B1429), Color(0x94261C38))
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(Color(0xE02A203D), Color(0xD41E162D), Color(0xDE261C38))
                    )
                }
            } else {
                if (supportsLiveBlur) {
                    Brush.verticalGradient(
                        listOf(Color(0xB8FFFFFF), Color(0x7AFFFFFF), Color(0x9CF8F3FF))
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(Color(0xE8FFFFFF), Color(0xDCFAF6FF), Color(0xE6F4ECFF))
                    )
                }
            }

            FrostedGlassVariant.TINTED -> if (isDarkTheme) {
                if (supportsLiveBlur) {
                    Brush.verticalGradient(
                        listOf(Color(0xB0523285), Color(0x8838225D), Color(0xA0482C74))
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(Color(0xE6462C70), Color(0xDC362159), Color(0xE2402766))
                    )
                }
            } else {
                if (supportsLiveBlur) {
                    Brush.verticalGradient(
                        listOf(Color(0xC8F6EEFF), Color(0x9AE9D8FF), Color(0xB8F0E3FF))
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(Color(0xECF4EBFF), Color(0xE2E8D6FF), Color(0xE8EEE0FF))
                    )
                }
            }

            FrostedGlassVariant.ACCENT -> if (isDarkTheme) {
                Brush.linearGradient(
                    listOf(Color(0xCC6929F5), Color(0xC27B35E8), Color(0xCCB86BFF))
                )
            } else {
                Brush.linearGradient(
                    listOf(Color(0xC26929F5), Color(0xB87B35E8), Color(0xC2B86BFF))
                )
            }

            FrostedGlassVariant.DANGER -> if (isDarkTheme) {
                Brush.verticalGradient(
                    listOf(Color(0xAA4A1C2A), Color(0x8535121D), Color(0x99401724))
                )
            } else {
                Brush.verticalGradient(
                    listOf(Color(0xCCFDE7EE), Color(0xA8FBD4E0), Color(0xBDFCDFE8))
                )
            }
        }
    }

    val sheenBrush = remember(variant, isDarkTheme) {
        when (variant) {
            FrostedGlassVariant.ACCENT -> Brush.verticalGradient(
                0.0f to Color.White.copy(alpha = if (isDarkTheme) 0.16f else 0.22f),
                0.52f to Color.Transparent,
                1.0f to Color(0xFFB86BFF).copy(alpha = if (isDarkTheme) 0.18f else 0.16f)
            )
            FrostedGlassVariant.DANGER -> Brush.verticalGradient(
                0.0f to Color.White.copy(alpha = if (isDarkTheme) 0.10f else 0.42f),
                0.55f to Color.Transparent,
                1.0f to AuroraDangerRed.copy(alpha = 0.08f)
            )
            else -> Brush.verticalGradient(
                0.0f to Color.White.copy(alpha = if (isDarkTheme) 0.14f else 0.62f),
                0.50f to Color.Transparent,
                1.0f to Color(0xFFB86BFF).copy(alpha = if (isDarkTheme) 0.09f else 0.08f)
            )
        }
    }

    val borderBrush = remember(variant, isDarkTheme) {
        when (variant) {
            FrostedGlassVariant.NEUTRAL -> Brush.verticalGradient(
                listOf(
                    if (isDarkTheme) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.85f),
                    if (isDarkTheme) Color(0xFF5D4B7A).copy(alpha = 0.45f) else Color(0xFFD6C6EC).copy(alpha = 0.72f)
                )
            )
            FrostedGlassVariant.TINTED -> Brush.verticalGradient(
                listOf(
                    if (isDarkTheme) Color(0xFFD6BBFB).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.72f),
                    if (isDarkTheme) Color(0xFF9D5AF5).copy(alpha = 0.55f) else AuroraRoyalViolet.copy(alpha = 0.48f)
                )
            )
            FrostedGlassVariant.ACCENT -> Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (isDarkTheme) 0.24f else 0.30f),
                    Color(0xFFB86BFF).copy(alpha = 0.14f)
                )
            )
            FrostedGlassVariant.DANGER -> Brush.verticalGradient(
                listOf(
                    if (isDarkTheme) Color(0xFFFDA4AF).copy(alpha = 0.30f) else Color.White.copy(alpha = 0.62f),
                    AuroraDangerRed.copy(alpha = if (isDarkTheme) 0.46f else 0.36f)
                )
            )
        }
    }

    return this
        .clip(shape)
        .background(fillBrush, shape)
        .background(sheenBrush, shape)
        .let { base ->
            if (borderWidth <= 0.dp) base
            else base.border(borderWidth, borderBrush, shape)
        }
}

/**
 * Compact frosted glass icon tile used beside section rows (Backup, Help, Danger Zone)
 * so leading icons harmonize with the frosted switches, buttons, and floating pill navbar.
 */
@Composable
fun FrostedAuroraIconBadge(
    icon: ImageVector,
    contentDescription: String? = null,
    tint: Color,
    isDanger: Boolean = false,
    size: Dp = 32.dp,
    iconSize: Dp = 16.dp,
    modifier: Modifier = Modifier
) {
    val isPerformanceMode = LocalAuroraPerformanceMode.current
    val shape = RoundedCornerShape(10.dp)
    if (isPerformanceMode) {
        Box(
            modifier = modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize + 1.dp)
            )
        }
    } else {
        Box(
            modifier = modifier
                .size(size)
                .frostedAuroraSurface(
                    shape = shape,
                    variant = if (isDanger) FrostedGlassVariant.DANGER else FrostedGlassVariant.TINTED,
                    borderWidth = 0.85.dp
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/**
 * Translucent frosted glass capsule toggle switch matching the Aurora violet glass language.
 * Uses pure Box + drawBehind radial glow (no Surface shadowElevation) to avoid octagon artifacts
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
            isDarkTheme -> Color(0xC99E8EC0)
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
                                0.0f to glowColor.copy(alpha = if (isDarkTheme) 0.42f else 0.30f),
                                0.72f to glowColor.copy(alpha = if (isDarkTheme) 0.16f else 0.12f),
                                1.0f to Color.Transparent,
                                center = center,
                                radius = size.width * 0.65f
                            ),
                            topLeft = Offset(-3.dp.toPx(), -3.dp.toPx()),
                            size = size.copy(
                                width = size.width + 6.dp.toPx(),
                                height = size.height + 6.dp.toPx()
                            ),
                            cornerRadius = CornerRadius(cr + 3.dp.toPx(), cr + 3.dp.toPx())
                        )
                    }
                } else {
                    base
                }
            }
            .frostedAuroraSurface(
                shape = CircleShape,
                variant = trackVariant,
                borderWidth = if (checked && isPerformanceMode) 0.dp else 1.dp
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
                                    0.0f to Color.Black.copy(alpha = if (isDarkTheme) 0.28f else 0.16f),
                                    0.72f to Color.Black.copy(alpha = 0.06f),
                                    1.0f to Color.Transparent,
                                    center = Offset(center.x, center.y + 1.5.dp.toPx()),
                                    radius = size.minDimension * 0.62f
                                ),
                                radius = size.minDimension * 0.62f,
                                center = Offset(center.x, center.y + 1.5.dp.toPx())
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
                        base
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.White.copy(alpha = if (checked) 0.45f else 0.32f),
                                    0.55f to Color.Transparent,
                                    1.0f to Color(0xFFB86BFF).copy(alpha = if (checked) 0.10f else 0.06f)
                                ),
                                CircleShape
                            )
                            .border(
                                width = 0.6.dp,
                                color = if (checked) {
                                    Color.White.copy(alpha = 0.8f)
                                } else if (isDarkTheme) {
                                    Color.White.copy(alpha = 0.25f)
                                } else {
                                    Color(0xFFD6C6EC).copy(alpha = 0.72f)
                                },
                                shape = CircleShape
                            )
                    }
                }
        )
    }
}
