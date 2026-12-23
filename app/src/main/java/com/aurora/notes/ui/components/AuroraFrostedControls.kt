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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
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
import com.aurora.notes.ui.theme.LocalAuroraDynamicColors
import com.aurora.notes.ui.theme.LocalAuroraPerformanceMode
import kotlin.math.abs

enum class FrostedGlassVariant {
    NEUTRAL,
    TINTED,
    ACCENT,
    DANGER
}

/**
 * Builds an Android 12+ RenderEffect combining Gaussian backdrop blur with a color-saturation
 * boost (matching Web CSS `backdrop-filter: blur(...) saturate(...)`), so colors behind glass
 * glow gently instead of looking washed out.
 */
fun createAuroraBackdropRenderEffect(
    blurRadiusPx: Float,
    saturation: Float = 1.42f
): RenderEffect? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val safeRadius = blurRadiusPx.coerceAtLeast(1f)
    val blur = android.graphics.RenderEffect.createBlurEffect(
        safeRadius,
        safeRadius,
        android.graphics.Shader.TileMode.CLAMP
    )
    if (abs(saturation - 1f) < 0.01f) {
        return blur.asComposeRenderEffect()
    }
    val saturationMatrix = android.graphics.ColorMatrix().apply {
        setSaturation(saturation)
    }
    return android.graphics.RenderEffect
        .createColorFilterEffect(
            android.graphics.ColorMatrixColorFilter(saturationMatrix),
            blur
        )
        .asComposeRenderEffect()
}

/**
 * Draws a feathered Gaussian outer glow/shadow around [shape] without triggering Compose's
 * hardware shadow-caster octagon artifacts on translucent glass fills.
 * Uses BlurMaskFilter on Android 9+ (API 28+) and a soft radial fallback on API 26-27.
 */
internal fun DrawScope.drawAuroraSoftGlow(
    shape: Shape,
    color: Color,
    blurRadiusPx: Float,
    yOffsetPx: Float = 0f,
    spreadPx: Float = 0f,
    cachedPaint: android.graphics.Paint? = null,
    cachedMaskFilter: android.graphics.BlurMaskFilter? = null
) {
    if (color.alpha <= 0.001f || blurRadiusPx <= 0.5f) return
    val outline = shape.createOutline(size, layoutDirection, this)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val paint = (cachedPaint ?: android.graphics.Paint()).apply {
            isAntiAlias = true
            style = android.graphics.Paint.Style.FILL
            setColor(color.toArgb())
            maskFilter = cachedMaskFilter ?: android.graphics.BlurMaskFilter(
                blurRadiusPx.coerceAtLeast(1f),
                android.graphics.BlurMaskFilter.Blur.NORMAL
            )
        }
        drawIntoCanvas { canvas ->
            val nativeCanvas = canvas.nativeCanvas
            when (outline) {
                is Outline.Rounded -> {
                    val rr = outline.roundRect
                    val rx = (rr.topLeftCornerRadius.x + spreadPx).coerceAtLeast(0f)
                    val ry = (rr.topLeftCornerRadius.y + spreadPx).coerceAtLeast(0f)
                    nativeCanvas.drawRoundRect(
                        rr.left - spreadPx,
                        rr.top + yOffsetPx - spreadPx,
                        rr.right + spreadPx,
                        rr.bottom + yOffsetPx + spreadPx,
                        rx,
                        ry,
                        paint
                    )
                }
                is Outline.Rectangle -> {
                    val r = outline.rect
                    nativeCanvas.drawRect(
                        r.left - spreadPx,
                        r.top + yOffsetPx - spreadPx,
                        r.right + spreadPx,
                        r.bottom + yOffsetPx + spreadPx,
                        paint
                    )
                }
                is Outline.Generic -> {
                    nativeCanvas.save()
                    if (yOffsetPx != 0f) {
                        nativeCanvas.translate(0f, yOffsetPx)
                    }
                    nativeCanvas.drawPath(outline.path.asAndroidPath(), paint)
                    nativeCanvas.restore()
                }
            }
        }
    } else {
        val expand = blurRadiusPx * 0.72f + spreadPx
        val glowCenter = Offset(center.x, center.y + yOffsetPx)
        val radius = (size.maxDimension * 0.5f + expand).coerceAtLeast(1f)
        val fallbackBrush = Brush.radialGradient(
            0.0f to color.copy(alpha = (color.alpha * 0.78f).coerceIn(0f, 1f)),
            0.58f to color.copy(alpha = (color.alpha * 0.34f).coerceIn(0f, 1f)),
            1.0f to Color.Transparent,
            center = glowCenter,
            radius = radius
        )
        when (outline) {
            is Outline.Rounded -> {
                val rr = outline.roundRect
                val rx = (rr.topLeftCornerRadius.x + expand * 0.5f).coerceAtLeast(0f)
                val ry = (rr.topLeftCornerRadius.y + expand * 0.5f).coerceAtLeast(0f)
                drawRoundRect(
                    brush = fallbackBrush,
                    topLeft = Offset(rr.left - expand * 0.5f, rr.top + yOffsetPx - expand * 0.5f),
                    size = Size(
                        (rr.width + expand).coerceAtLeast(1f),
                        (rr.height + expand).coerceAtLeast(1f)
                    ),
                    cornerRadius = CornerRadius(rx, ry)
                )
            }
            is Outline.Rectangle -> {
                val r = outline.rect
                drawRect(
                    brush = fallbackBrush,
                    topLeft = Offset(r.left - expand * 0.5f, r.top + yOffsetPx - expand * 0.5f),
                    size = Size(
                        (r.width + expand).coerceAtLeast(1f),
                        (r.height + expand).coerceAtLeast(1f)
                    )
                )
            }
            is Outline.Generic -> {
                drawPath(path = outline.path, brush = fallbackBrush)
            }
        }
    }
}

/**
 * Shared frosted glass styling modifier for buttons, chips, pills, and floating overlays.
 * Uses a milky/smoky translucent gradient with high legibility, a top-weighted specular glass rim,
 * soft Gaussian outer glow/elevation without octagon artifacts, and optional saturated live
 * backdrop blur on Android 12+ when [useBackdropBlur] is true.
 * Automatically collapses to flat solid surfaces when Performance Mode is ON.
 */
@Composable
fun Modifier.frostedAuroraSurface(
    shape: Shape,
    variant: FrostedGlassVariant = FrostedGlassVariant.NEUTRAL,
    borderWidth: Dp = 0.85.dp,
    useBackdropBlur: Boolean = false,
    enableGlow: Boolean = (variant == FrostedGlassVariant.ACCENT || variant == FrostedGlassVariant.TINTED || useBackdropBlur)
): Modifier {
    val isDarkTheme = LocalAuroraDarkTheme.current
    val isPerformanceMode = LocalAuroraPerformanceMode.current
    val isDynamicColors = LocalAuroraDynamicColors.current
    val scheme = MaterialTheme.colorScheme
    val backdropState = if (useBackdropBlur && !isPerformanceMode) LocalAuroraBackdropState.current else null
    val supportsLiveBlur = !isPerformanceMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    if (isPerformanceMode) {
        val solidBg = when (variant) {
            FrostedGlassVariant.NEUTRAL -> if (isDynamicColors) scheme.surfaceContainerHigh else if (isDarkTheme) Color(0xFF271F35) else Color(0xFFFFFFFF)
            FrostedGlassVariant.TINTED -> if (isDynamicColors) scheme.secondaryContainer else if (isDarkTheme) Color(0xFF34244E) else Color(0xFFF3EBFF)
            FrostedGlassVariant.ACCENT -> if (isDynamicColors) scheme.primary else if (isDarkTheme) Color(0xFF8347F0) else Color(0xFF6929F5)
            FrostedGlassVariant.DANGER -> if (isDarkTheme) Color(0xFF3A1D28) else Color(0xFFFFEBF0)
        }
        val solidBorder = when (variant) {
            FrostedGlassVariant.NEUTRAL -> if (isDynamicColors) scheme.outlineVariant else if (isDarkTheme) Color(0xFF423557) else Color(0xFFDCD0EE)
            FrostedGlassVariant.TINTED -> if (isDynamicColors) scheme.primary.copy(alpha = 0.55f) else if (isDarkTheme) Color(0xFF7B4EC9) else AuroraRoyalViolet.copy(alpha = 0.65f)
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
    val blurRadiusPx = with(density) { 14.dp.toPx() }
    val blurEffect = remember(blurRadiusPx, canDrawLiveBlur) {
        if (canDrawLiveBlur) {
            createAuroraBackdropRenderEffect(blurRadiusPx = blurRadiusPx, saturation = 1.48f)
        } else {
            null
        }
    }

    val glowColor = remember(variant, isDarkTheme, useBackdropBlur, isDynamicColors, scheme.primary) {
        when (variant) {
            FrostedGlassVariant.ACCENT -> if (isDynamicColors) {
                scheme.primary.copy(alpha = if (isDarkTheme) 0.34f else 0.26f)
            } else if (isDarkTheme) Color(0xFF8B4FF0).copy(alpha = 0.34f) else Color(0xFF6929F5).copy(alpha = 0.26f)
            FrostedGlassVariant.TINTED -> if (isDynamicColors) {
                scheme.primary.copy(alpha = if (isDarkTheme) 0.16f else 0.10f)
            } else if (isDarkTheme) Color(0xFF9D5AF5).copy(alpha = 0.16f) else Color(0xFF6929F5).copy(alpha = 0.10f)
            FrostedGlassVariant.DANGER -> if (isDarkTheme) Color(0xFFFB7185).copy(alpha = 0.18f) else AuroraDangerRed.copy(alpha = 0.12f)
            FrostedGlassVariant.NEUTRAL -> if (useBackdropBlur) {
                if (isDarkTheme) Color.Black.copy(alpha = 0.34f) else Color(0xFF1E1A24).copy(alpha = 0.12f)
            } else {
                Color.Transparent
            }
        }
    }
    val glowBlurRadiusPx = with(density) {
        when {
            useBackdropBlur -> 9.dp.toPx()
            variant == FrostedGlassVariant.ACCENT -> 6.5.dp.toPx()
            else -> 4.5.dp.toPx()
        }
    }
    val glowYOffsetPx = with(density) {
        when {
            useBackdropBlur -> 2.5.dp.toPx()
            variant == FrostedGlassVariant.ACCENT -> 1.5.dp.toPx()
            else -> 1.dp.toPx()
        }
    }
    val shouldDrawGlow = enableGlow && glowColor.alpha > 0.001f
    val glowPaint = if (shouldDrawGlow && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        remember { android.graphics.Paint().apply { isAntiAlias = true } }
    } else {
        null
    }
    val glowMaskFilter = if (shouldDrawGlow && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        remember(glowBlurRadiusPx) {
            android.graphics.BlurMaskFilter(
                glowBlurRadiusPx.coerceAtLeast(1f),
                android.graphics.BlurMaskFilter.Blur.NORMAL
            )
        }
    } else {
        null
    }

    val fillBrush = remember(variant, isDarkTheme, canDrawLiveBlur, isDynamicColors, scheme.primary, scheme.tertiary, scheme.secondaryContainer, scheme.surfaceContainerHigh) {
        when (variant) {
            FrostedGlassVariant.NEUTRAL -> when {
                isDynamicColors && canDrawLiveBlur -> Brush.verticalGradient(
                    listOf(scheme.surfaceContainerHigh.copy(alpha = 0.72f), scheme.surface.copy(alpha = 0.62f))
                )
                isDynamicColors -> Brush.verticalGradient(
                    listOf(scheme.surfaceContainerHigh.copy(alpha = 0.94f), scheme.surface.copy(alpha = 0.90f))
                )
                canDrawLiveBlur && isDarkTheme -> Brush.verticalGradient(
                    listOf(Color(0xA3261D38), Color(0x8F191228))
                )
                canDrawLiveBlur -> Brush.verticalGradient(
                    listOf(Color(0xB3FFFFFF), Color(0xA1F7F1FF))
                )
                isDarkTheme -> Brush.verticalGradient(
                    listOf(Color(0xEB2A203B), Color(0xE221192F))
                )
                else -> Brush.verticalGradient(
                    listOf(Color(0xF5FFFFFF), Color(0xECF8F3FF))
                )
            }

            FrostedGlassVariant.TINTED -> when {
                isDynamicColors && canDrawLiveBlur -> Brush.verticalGradient(
                    listOf(scheme.secondaryContainer.copy(alpha = 0.76f), scheme.secondaryContainer.copy(alpha = 0.64f))
                )
                isDynamicColors -> Brush.verticalGradient(
                    listOf(scheme.secondaryContainer.copy(alpha = 0.94f), scheme.secondaryContainer.copy(alpha = 0.86f))
                )
                canDrawLiveBlur && isDarkTheme -> Brush.verticalGradient(
                    listOf(Color(0xA8392657), Color(0x962B1D44))
                )
                canDrawLiveBlur -> Brush.verticalGradient(
                    listOf(Color(0xB8F5EEFF), Color(0xA6ECE0FF))
                )
                isDarkTheme -> Brush.verticalGradient(
                    listOf(Color(0xE0392657), Color(0xD62B1D44))
                )
                else -> Brush.verticalGradient(
                    listOf(Color(0xF2F5EEFF), Color(0xE8ECE0FF))
                )
            }

            FrostedGlassVariant.ACCENT -> if (isDynamicColors) {
                Brush.linearGradient(
                    listOf(scheme.primary.copy(alpha = 0.94f), scheme.tertiary.copy(alpha = 0.88f))
                )
            } else if (isDarkTheme) {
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
        FrostedGlassVariant.ACCENT -> Color.White.copy(alpha = if (isDarkTheme) 0.10f else 0.15f)
        FrostedGlassVariant.DANGER -> Color.White.copy(alpha = if (isDarkTheme) 0.04f else 0.24f)
        else -> Color.White.copy(alpha = if (isDarkTheme) 0.07f else 0.26f)
    }

    val sheenBrush = remember(subtleSheenColor) {
        Brush.verticalGradient(
            0.0f to subtleSheenColor,
            0.48f to Color.Transparent,
            1.0f to Color.Transparent
        )
    }

    val borderBrush = remember(variant, isDarkTheme, isDynamicColors, scheme.primary, scheme.outlineVariant) {
        val (topEdge, midEdge, bottomEdge) = when (variant) {
            FrostedGlassVariant.NEUTRAL -> if (isDynamicColors) {
                Triple(
                    Color.White.copy(alpha = if (isDarkTheme) 0.18f else 0.78f),
                    scheme.outlineVariant.copy(alpha = 0.65f),
                    scheme.primary.copy(alpha = 0.14f)
                )
            } else if (isDarkTheme) {
                Triple(
                    Color.White.copy(alpha = 0.22f),
                    Color.White.copy(alpha = 0.11f),
                    Color(0xFFC296FD).copy(alpha = 0.09f)
                )
            } else {
                Triple(
                    Color.White.copy(alpha = 0.85f),
                    Color(0xFFD6C6EC).copy(alpha = 0.65f),
                    Color(0xFF9D5AF5).copy(alpha = 0.20f)
                )
            }
            FrostedGlassVariant.TINTED -> if (isDynamicColors) {
                Triple(
                    scheme.primary.copy(alpha = if (isDarkTheme) 0.42f else 0.36f),
                    scheme.primary.copy(alpha = 0.26f),
                    scheme.primary.copy(alpha = 0.20f)
                )
            } else if (isDarkTheme) {
                Triple(
                    Color(0xFFE9D5FF).copy(alpha = 0.36f),
                    Color(0xFFC296FD).copy(alpha = 0.26f),
                    Color(0xFF7C3AED).copy(alpha = 0.20f)
                )
            } else {
                Triple(
                    Color.White.copy(alpha = 0.72f),
                    AuroraRoyalViolet.copy(alpha = 0.26f),
                    AuroraRoyalViolet.copy(alpha = 0.30f)
                )
            }
            FrostedGlassVariant.ACCENT -> Triple(
                Color.White.copy(alpha = if (isDarkTheme) 0.28f else 0.36f),
                Color.White.copy(alpha = if (isDarkTheme) 0.14f else 0.18f),
                (if (isDynamicColors) scheme.tertiary else Color(0xFFD8B4FE)).copy(alpha = if (isDarkTheme) 0.16f else 0.18f)
            )
            FrostedGlassVariant.DANGER -> if (isDarkTheme) {
                Triple(
                    Color(0xFFFFB3C1).copy(alpha = 0.32f),
                    Color(0xFFFB7185).copy(alpha = 0.26f),
                    Color(0xFFE11D48).copy(alpha = 0.20f)
                )
            } else {
                Triple(
                    Color.White.copy(alpha = 0.70f),
                    AuroraDangerRed.copy(alpha = 0.22f),
                    AuroraDangerRed.copy(alpha = 0.28f)
                )
            }
        }
        Brush.verticalGradient(listOf(topEdge, midEdge, bottomEdge))
    }

    return this
        .let { base ->
            if (shouldDrawGlow) {
                base.drawBehind {
                    drawAuroraSoftGlow(
                        shape = shape,
                        color = glowColor,
                        blurRadiusPx = glowBlurRadiusPx,
                        yOffsetPx = glowYOffsetPx,
                        cachedPaint = glowPaint,
                        cachedMaskFilter = glowMaskFilter
                    )
                }
            } else {
                base
            }
        }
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
            else base.border(borderWidth, borderBrush, shape)
        }
}

/**
 * Box-free leading icon used beside section rows (Backup, Help, Danger Zone).
 * Keeps the icon's original shape with no surrounding container box in either mode.
 * In non-Performance Mode, applies a soft frosted glass gradient mask directly onto the glyph
 * plus a subtle stroke-hugging drop-shadow glow matching Web's CSS filter drop-shadow.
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
    val density = LocalDensity.current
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
        val glyphShadowColor = remember(isDanger, isDarkTheme) {
            when {
                isDanger && isDarkTheme -> Color(0xFFFB7185).copy(alpha = 0.28f)
                isDanger -> Color(0xFFE11D48).copy(alpha = 0.20f)
                isDarkTheme -> Color(0xFFC296FD).copy(alpha = 0.30f)
                else -> Color(0xFF5925DC).copy(alpha = 0.22f)
            }
        }
        val shadowBlurPx = with(density) { 1.75.dp.toPx() }
        val glyphShadowBlurEffect = remember(shadowBlurPx) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                android.graphics.RenderEffect
                    .createBlurEffect(shadowBlurPx, shadowBlurPx, android.graphics.Shader.TileMode.DECAL)
                    .asComposeRenderEffect()
            } else {
                null
            }
        }

        Box(
            modifier = modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (glyphShadowBlurEffect != null) glyphShadowColor else glyphShadowColor.copy(alpha = glyphShadowColor.alpha * 0.55f),
                modifier = Modifier
                    .size(iconSize)
                    .offset(y = 0.75.dp)
                    .graphicsLayer {
                        clip = false
                        if (glyphShadowBlurEffect != null) {
                            renderEffect = glyphShadowBlurEffect
                        } else {
                            scaleX = 1.07f
                            scaleY = 1.07f
                        }
                    }
            )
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
 * Uses pure Box + Gaussian BlurMaskFilter glow (no Surface shadowElevation) to avoid octagon
 * artifacts on translucent fills. Collapses to flat solid fills when Performance Mode is ON.
 */
@Composable
fun FrostedAuroraSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val density = LocalDensity.current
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
    val isDynamicColors = LocalAuroraDynamicColors.current
    val glowColor = if (isDynamicColors) MaterialTheme.colorScheme.primary else if (isDarkTheme) Color(0xFF9D5AF5) else Color(0xFF6929F5)
    val switchGlowBlurPx = with(density) { 6.5.dp.toPx() }
    val switchGlowYOffsetPx = with(density) { 1.5.dp.toPx() }
    val switchGlowPaint = if (!isPerformanceMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        remember { android.graphics.Paint().apply { isAntiAlias = true } }
    } else {
        null
    }
    val switchGlowMaskFilter = if (!isPerformanceMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        remember(switchGlowBlurPx) {
            android.graphics.BlurMaskFilter(
                switchGlowBlurPx.coerceAtLeast(1f),
                android.graphics.BlurMaskFilter.Blur.NORMAL
            )
        }
    } else {
        null
    }
    val thumbShadowBlurPx = with(density) { 3.dp.toPx() }
    val thumbShadowYOffsetPx = with(density) { 1.dp.toPx() }
    val thumbShadowMaskFilter = if (!isPerformanceMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        remember(thumbShadowBlurPx) {
            android.graphics.BlurMaskFilter(
                thumbShadowBlurPx.coerceAtLeast(1f),
                android.graphics.BlurMaskFilter.Blur.NORMAL
            )
        }
    } else {
        null
    }

    val trackVariant = if (checked) FrostedGlassVariant.ACCENT else FrostedGlassVariant.NEUTRAL

    Box(
        modifier = modifier
            .size(width = trackWidth, height = trackHeight)
            .let { base ->
                if (!isPerformanceMode && checked) {
                    base.drawBehind {
                        drawAuroraSoftGlow(
                            shape = CircleShape,
                            color = glowColor.copy(alpha = if (isDarkTheme) 0.36f else 0.28f),
                            blurRadiusPx = switchGlowBlurPx,
                            yOffsetPx = switchGlowYOffsetPx,
                            cachedPaint = switchGlowPaint,
                            cachedMaskFilter = switchGlowMaskFilter
                        )
                    }
                } else {
                    base
                }
            }
            .frostedAuroraSurface(
                shape = CircleShape,
                variant = trackVariant,
                borderWidth = if (checked && isPerformanceMode) 0.dp else 0.85.dp,
                enableGlow = false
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
                            drawAuroraSoftGlow(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = if (isDarkTheme) 0.24f else 0.14f),
                                blurRadiusPx = thumbShadowBlurPx,
                                yOffsetPx = thumbShadowYOffsetPx,
                                cachedPaint = switchGlowPaint,
                                cachedMaskFilter = thumbShadowMaskFilter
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

