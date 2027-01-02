package com.aurora.notes.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aurora.notes.ui.theme.AURORA_NOTE_TEMPLATES
import com.aurora.notes.ui.theme.AuroraRoyalViolet
import com.aurora.notes.ui.theme.NoteTemplate
import com.aurora.notes.ui.theme.NoteTemplateLineKind
import com.aurora.notes.ui.theme.NoteTheme

private fun DrawScope.drawFluffyCloud(
    cx: Float,
    cy: Float,
    scaleFactor: Float,
    fill: Color,
    shadowFill: Color? = null
) {
    translate(left = cx, top = cy) {
        scale(scale = scaleFactor, pivot = Offset.Zero) {
            if (shadowFill != null) {
                val baseShadow = Path().apply {
                    moveTo(-46f, 12f)
                    cubicTo(-46f, 20f, -26f, 21f, 0f, 21f)
                    cubicTo(28f, 21f, 48f, 19f, 50f, 12f)
                    cubicTo(48f, 16f, 24f, 17f, 0f, 17f)
                    cubicTo(-24f, 17f, -44f, 16f, -46f, 12f)
                    close()
                }
                drawPath(path = baseShadow, color = shadowFill.copy(alpha = shadowFill.alpha * 0.42f))
            }
            val cloudBody = Path().apply {
                moveTo(-44f, 12f)
                cubicTo(-49f, 4f, -42f, -5f, -31f, -5f)
                cubicTo(-29f, -17f, -15f, -24f, -2f, -18f)
                cubicTo(5f, -29f, 23f, -29f, 30f, -14f)
                cubicTo(43f, -14f, 52f, -4f, 48f, 8f)
                cubicTo(47f, 14f, 38f, 16f, 28f, 16f)
                lineTo(-34f, 16f)
                cubicTo(-40f, 16f, -43f, 15f, -44f, 12f)
                close()
            }
            drawPath(path = cloudBody, color = fill)
        }
    }
}

private fun DrawScope.drawSakuraFlower(
    cx: Float,
    cy: Float,
    radius: Float,
    petalFill: Color,
    centerFill: Color,
    rotationDeg: Float = 0f
) {
    translate(left = cx, top = cy) {
        rotate(degrees = rotationDeg, pivot = Offset.Zero) {
            for (i in 0 until 5) {
                rotate(degrees = i * 72f, pivot = Offset.Zero) {
                    drawOval(
                        color = petalFill,
                        topLeft = Offset(-radius * 0.34f, -radius * 1.08f),
                        size = Size(radius * 0.68f, radius * 1.04f)
                    )
                }
            }
            drawCircle(color = centerFill, radius = radius * 0.22f, center = Offset.Zero)
        }
    }
}

private fun DrawScope.drawSakuraPetal(
    x: Float,
    y: Float,
    scaleFactor: Float,
    rotationDeg: Float,
    fill: Color
) {
    val petalPath = Path().apply {
        moveTo(0f, 0f)
        cubicTo(5f, -8f, 14f, -6f, 14f, 2f)
        cubicTo(14f, 9f, 6f, 12f, 0f, 16f)
        cubicTo(-6f, 12f, -14f, 9f, -14f, 2f)
        cubicTo(-14f, -6f, -5f, -8f, 0f, 0f)
        close()
    }
    translate(left = x, top = y) {
        rotate(degrees = rotationDeg, pivot = Offset.Zero) {
            scale(scale = scaleFactor, pivot = Offset.Zero) {
                drawPath(path = petalPath, color = fill)
            }
        }
    }
}

private fun DrawScope.drawPineTree(
    x: Float,
    baseY: Float,
    scaleFactor: Float,
    fill: Color,
    trunkFill: Color,
    highlightFill: Color? = null,
    groundShadowFill: Color? = null
) {
    translate(left = x, top = baseY) {
        scale(scale = scaleFactor, pivot = Offset.Zero) {
            if (groundShadowFill != null) {
                drawOval(
                    color = groundShadowFill,
                    topLeft = Offset(-19f, -2f),
                    size = Size(38f, 10f)
                )
            }
            drawRoundRect(
                color = trunkFill,
                topLeft = Offset(-3.5f, -16f),
                size = Size(7f, 19f),
                cornerRadius = CornerRadius(1.5f, 1.5f)
            )
            if (groundShadowFill != null) {
                val turfCollar = Path().apply {
                    moveTo(-9f, 3f)
                    quadraticBezierTo(-4f, -2.5f, 0f, 1f)
                    quadraticBezierTo(4f, -2.5f, 9f, 3f)
                    quadraticBezierTo(0f, 4.8f, -9f, 3f)
                    close()
                }
                drawPath(turfCollar, color = fill.copy(alpha = 0.92f))
            }
            val tier1 = Path().apply { moveTo(0f, -84f); lineTo(-20f, -46f); lineTo(20f, -46f); close() }
            val tier2 = Path().apply { moveTo(0f, -64f); lineTo(-26f, -24f); lineTo(26f, -24f); close() }
            val tier3 = Path().apply { moveTo(0f, -42f); lineTo(-31f, -8f); lineTo(31f, -8f); close() }
            drawPath(tier1, color = fill)
            drawPath(tier2, color = fill)
            drawPath(tier3, color = fill)
            if (highlightFill != null) {
                val h1 = Path().apply { moveTo(0f, -84f); lineTo(0f, -46f); lineTo(20f, -46f); close() }
                val h2 = Path().apply { moveTo(0f, -64f); lineTo(0f, -24f); lineTo(26f, -24f); close() }
                val h3 = Path().apply { moveTo(0f, -42f); lineTo(0f, -8f); lineTo(31f, -8f); close() }
                drawPath(h1, color = highlightFill.copy(alpha = 0.35f))
                drawPath(h2, color = highlightFill.copy(alpha = 0.28f))
                drawPath(h3, color = highlightFill.copy(alpha = 0.24f))
            }
        }
    }
}

private fun DrawScope.drawSparkleStar(
    cx: Float,
    cy: Float,
    radius: Float,
    fill: Color
) {
    val p = Path().apply {
        moveTo(cx, cy - radius)
        quadraticBezierTo(cx + radius * 0.14f, cy - radius * 0.14f, cx + radius, cy)
        quadraticBezierTo(cx + radius * 0.14f, cy + radius * 0.14f, cx, cy + radius)
        quadraticBezierTo(cx - radius * 0.14f, cy + radius * 0.14f, cx - radius, cy)
        quadraticBezierTo(cx - radius * 0.14f, cy - radius * 0.14f, cx, cy - radius)
        close()
    }
    drawPath(path = p, color = fill)
}

private fun DrawScope.drawBeachUmbrella(
    x: Float,
    baseY: Float,
    scaleFactor: Float,
    stripeColor: Color,
    poleColor: Color,
    shadowColor: Color,
    tiltDeg: Float
) {
    translate(left = x, top = baseY) {
        scale(scale = scaleFactor, pivot = Offset.Zero) {
            drawOval(color = shadowColor, topLeft = Offset(-60f, 32.5f), size = Size(88f, 15f))
            val poleStartX = if (tiltDeg > 0f) -2f else 2f
            val poleStartY = if (tiltDeg > 0f) 40f else 36f
            val poleEndX = if (tiltDeg > 0f) 10f else -8f
            val poleEndY = if (tiltDeg > 0f) -32f else -28f
            drawLine(
                color = poleColor,
                start = Offset(poleStartX, poleStartY),
                end = Offset(poleEndX, poleEndY),
                strokeWidth = 4.2f,
                cap = StrokeCap.Round
            )
            rotate(degrees = tiltDeg, pivot = Offset(poleEndX, poleEndY + 6f)) {
                val under = Path().apply {
                    moveTo(-48f, -7f)
                    quadraticBezierTo(0f, -59f, 48f, -7f)
                    quadraticBezierTo(32f, -1f, 16f, -7f)
                    quadraticBezierTo(0f, -1f, -16f, -7f)
                    quadraticBezierTo(-32f, -1f, -48f, -7f)
                    close()
                }
                val outer = Path().apply {
                    moveTo(-48f, -10f)
                    quadraticBezierTo(0f, -60f, 48f, -10f)
                    quadraticBezierTo(32f, -5f, 16f, -10f)
                    quadraticBezierTo(0f, -5f, -16f, -10f)
                    quadraticBezierTo(-32f, -5f, -48f, -10f)
                    close()
                }
                val mid = Path().apply {
                    moveTo(-28f, -10f)
                    quadraticBezierTo(0f, -58f, 28f, -10f)
                    quadraticBezierTo(14f, -6f, 0f, -10f)
                    quadraticBezierTo(-14f, -6f, -28f, -10f)
                    close()
                }
                val center = Path().apply {
                    moveTo(-12f, -10f)
                    quadraticBezierTo(0f, -55f, 12f, -10f)
                    quadraticBezierTo(0f, -7f, -12f, -10f)
                    close()
                }
                drawPath(under, color = stripeColor.copy(alpha = 0.22f))
                drawPath(outer, color = stripeColor)
                drawPath(mid, color = Color(0xFFFFF8EC))
                drawPath(center, color = stripeColor)
                drawCircle(color = Color(0xFFFFD166), radius = 2.8f, center = Offset(0f, -38f))
            }
        }
    }
}

private fun DrawScope.drawLifeguardTower(
    x: Float,
    y: Float,
    scaleFactor: Float,
    isDark: Boolean
) {
    val wood = if (isDark) Color(0xFFC7A27E) else Color(0xFF8E6239)
    val ladderWood = if (isDark) Color(0xFFE0C09F) else Color(0xFFA87449)
    val deck = if (isDark) Color(0xFFE6CCB2) else Color(0xFFD4A373)
    val cabin = if (isDark) Color(0xFFF3E8DB) else Color(0xFFFFFDF8)
    val cabinShade = if (isDark) Color(0x8CD9C3AE) else Color(0x8CEEDCC6)
    val win = if (isDark) Color(0xFF2A2542) else Color(0xFF58BFE6)
    val shadow = if (isDark) Color(0x57000000) else Color(0x3D8A5824)

    translate(left = x, top = y) {
        scale(scale = scaleFactor, pivot = Offset.Zero) {
            drawOval(color = shadow, topLeft = Offset(-28f, 125.5f), size = Size(120f, 17f))
            // Stilts & X-bracing
            drawLine(wood, Offset(20f, 68f), Offset(8f, 132f), strokeWidth = 5f, cap = StrokeCap.Round)
            drawLine(wood, Offset(60f, 68f), Offset(72f, 132f), strokeWidth = 5f, cap = StrokeCap.Round)
            drawLine(wood.copy(alpha = 0.72f), Offset(30f, 68f), Offset(26f, 128f), strokeWidth = 3.6f, cap = StrokeCap.Round)
            drawLine(wood.copy(alpha = 0.72f), Offset(50f, 68f), Offset(54f, 128f), strokeWidth = 3.6f, cap = StrokeCap.Round)
            drawLine(wood, Offset(14f, 98f), Offset(66f, 98f), strokeWidth = 3.4f, cap = StrokeCap.Round)
            drawLine(wood.copy(alpha = 0.65f), Offset(16f, 74f), Offset(66f, 124f), strokeWidth = 2.6f, cap = StrokeCap.Round)
            drawLine(wood.copy(alpha = 0.65f), Offset(64f, 74f), Offset(14f, 124f), strokeWidth = 2.6f, cap = StrokeCap.Round)
            // Slanted ladder
            drawLine(ladderWood, Offset(8f, 74f), Offset(-16f, 132f), strokeWidth = 3.2f, cap = StrokeCap.Round)
            drawLine(ladderWood, Offset(20f, 74f), Offset(-4f, 132f), strokeWidth = 3.2f, cap = StrokeCap.Round)
            drawLine(ladderWood, Offset(2f, 90f), Offset(14f, 90f), strokeWidth = 2.4f, cap = StrokeCap.Round)
            drawLine(ladderWood, Offset(-3f, 104f), Offset(9f, 104f), strokeWidth = 2.4f, cap = StrokeCap.Round)
            drawLine(ladderWood, Offset(-8f, 118f), Offset(4f, 118f), strokeWidth = 2.4f, cap = StrokeCap.Round)
            // Deck & railing
            drawRoundRect(deck, topLeft = Offset(2f, 64f), size = Size(76f, 7f), cornerRadius = CornerRadius(2f, 2f))
            val railCol = if (isDark) Color(0xFFEFE0CF) else Color(0xFFFFF8EE)
            drawLine(railCol, Offset(4f, 49f), Offset(76f, 49f), strokeWidth = 2.6f, cap = StrokeCap.Round)
            drawLine(railCol, Offset(8f, 49f), Offset(8f, 64f), strokeWidth = 2.6f, cap = StrokeCap.Round)
            drawLine(railCol, Offset(72f, 49f), Offset(72f, 64f), strokeWidth = 2.6f, cap = StrokeCap.Round)
            // Cabin, overhang shadow & glass sheen
            drawRoundRect(cabin, topLeft = Offset(16f, 24f), size = Size(48f, 40f), cornerRadius = CornerRadius(2f, 2f))
            drawRect(cabinShade, topLeft = Offset(16f, 24f), size = Size(48f, 7f))
            drawRoundRect(win, topLeft = Offset(23f, 32f), size = Size(34f, 17f), cornerRadius = CornerRadius(2f, 2f))
            val sheen = Path().apply {
                moveTo(25f, 47f); lineTo(37f, 33f); lineTo(44f, 33f); lineTo(32f, 47f); close()
            }
            drawPath(sheen, color = Color.White.copy(alpha = 0.26f))
            drawLine(Color.White.copy(alpha = 0.85f), Offset(40f, 32f), Offset(40f, 49f), strokeWidth = 1.8f)
            // Life buoy ring
            drawCircle(Color(0xFFE0433E), radius = 7f, center = Offset(62f, 54f), style = Stroke(width = 3f))
            drawCircle(
                Color.White,
                radius = 7f,
                center = Offset(62f, 54f),
                style = Stroke(width = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6.5f), 0f))
            )
            // Overhanging coral-red roof with shaded facet
            val roof = Path().apply { moveTo(3f, 26f); lineTo(40f, 2f); lineTo(77f, 26f); close() }
            val roofShade = Path().apply { moveTo(40f, 2f); lineTo(77f, 26f); lineTo(56f, 26f); close() }
            drawPath(roof, color = Color(0xFFE0433E))
            drawPath(roofShade, color = Color(0x73C4312C))
            drawRoundRect(Color(0xFFB22222), topLeft = Offset(2f, 24f), size = Size(76f, 4f), cornerRadius = CornerRadius(1.5f, 1.5f))
            // Fluttering flag
            drawLine(if (isDark) Color(0xFFEFE0CF) else Color(0xFF7F5539), Offset(40f, 2f), Offset(40f, -18f), strokeWidth = 2.2f)
            val flag = Path().apply {
                moveTo(40f, -17f)
                quadraticBezierTo(52f, -15f, 62f, -11f)
                quadraticBezierTo(50f, -8f, 40f, -5f)
                close()
            }
            drawPath(flag, color = Color(0xFFF59E0B))
        }
    }
}

@Composable
fun NoteThemeBackdropCanvas(
    theme: NoteTheme,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = theme.palette(isDarkTheme) ?: return

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w / 800f

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(palette.bgTop, palette.bgMid, palette.bgBottom)
            )
        )

        when (theme) {
            NoteTheme.PLAIN -> Unit
            NoteTheme.SUNBURST -> {
                val sunX = w * 0.84f
                val sunY = h * 0.102f
                // Soft golden-hour radial glow (no harsh polygon rays)
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to if (isDarkTheme) Color(0xF5FFF3B0) else Color(0xF5FFFFFF),
                        0.28f to if (isDarkTheme) Color(0x9EFBBF24) else Color(0x9EFFE88A),
                        0.62f to if (isDarkTheme) Color(0x38F97316) else Color(0x38FFC478),
                        1.0f to Color.Transparent,
                        center = Offset(sunX, sunY),
                        radius = w * 0.30f
                    ),
                    radius = w * 0.30f,
                    center = Offset(sunX, sunY)
                )
                drawCircle(
                    color = if (isDarkTheme) Color(0x42FBBF24) else Color(0x42FFE68C),
                    radius = w * 0.11f,
                    center = Offset(sunX, sunY)
                )
                drawCircle(
                    color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFFFF7CE),
                    radius = w * 0.058f,
                    center = Offset(sunX, sunY)
                )

                // Painterly coastal cumulus clouds
                drawFluffyCloud(
                    cx = w * 0.206f,
                    cy = h * 0.107f,
                    scaleFactor = s * 1.35f,
                    fill = if (isDarkTheme) Color(0x6BE8A598) else Color(0xE0FFFDF8),
                    shadowFill = if (isDarkTheme) Color(0xFF5C3048) else Color(0xFFB5E4F7)
                )
                drawFluffyCloud(
                    cx = w * 0.538f,
                    cy = h * 0.147f,
                    scaleFactor = s * 0.86f,
                    fill = if (isDarkTheme) Color(0x4DD48A82) else Color(0xB8FFFFFF),
                    shadowFill = if (isDarkTheme) Color(0xFF512B42) else Color(0xFFC8EDFA)
                )
                drawFluffyCloud(
                    cx = w * 0.775f,
                    cy = h * 0.18f,
                    scaleFactor = s * 0.58f,
                    fill = if (isDarkTheme) Color(0x47F5B895) else Color(0x9EFFF6E0),
                    shadowFill = if (isDarkTheme) Color(0xFF783B48) else Color(0xFFFDE2B8)
                )

                // Distant seagulls
                val birdColor = if (isDarkTheme) Color(0x75FDE68A) else Color(0x704C7A96)
                listOf(
                    Triple(0.638f, 0.098f, 0.027f),
                    Triple(0.703f, 0.124f, 0.018f),
                    Triple(0.590f, 0.126f, 0.015f)
                ).forEach { (bx, by, bw) ->
                    val bp = Path().apply {
                        moveTo(w * bx, h * by)
                        quadraticBezierTo(w * (bx + bw * 0.5f), h * (by - 0.009f), w * (bx + bw), h * by)
                        quadraticBezierTo(w * (bx + bw * 1.5f), h * (by - 0.009f), w * (bx + bw * 2f), h * by)
                    }
                    drawPath(bp, birdColor, style = Stroke(width = 2.2f * s, cap = StrokeCap.Round))
                }

                // Distant headland silhouette
                val headland = Path().apply {
                    moveTo(0f, h * 0.829f)
                    quadraticBezierTo(w * 0.119f, h * 0.796f, w * 0.269f, h * 0.815f)
                    quadraticBezierTo(w * 0.388f, h * 0.829f, w * 0.456f, h * 0.835f)
                    lineTo(0f, h * 0.835f)
                    close()
                }
                drawPath(headland, color = if (isDarkTheme) Color(0x94322949) else Color(0x948FC9DC))

                // Turquoise lagoon gradient
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to if (isDarkTheme) Color(0xFF1C4D6E) else Color(0xFF1BAAC7),
                        0.55f to if (isDarkTheme) Color(0xFF2D6B84) else Color(0xFF4CC8DC),
                        1.0f to if (isDarkTheme) Color(0xFF1D5068) else Color(0xFF7CE1E8),
                        startY = h * 0.82f,
                        endY = h * 0.885f
                    ),
                    topLeft = Offset(0f, h * 0.82f),
                    size = Size(w, h * 0.065f)
                )

                // Golden sun-path reflection bars on lagoon
                val glintCol = if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFFFFF9DB)
                val glintBase = if (isDarkTheme) 0.55f else 0.72f
                drawRoundRect(glintCol.copy(alpha = glintBase), Offset(w * 0.772f, h * 0.827f), Size(w * 0.12f, 3.5f * s), CornerRadius(2f * s, 2f * s))
                drawRoundRect(glintCol.copy(alpha = glintBase * 0.8f), Offset(w * 0.792f, h * 0.835f), Size(w * 0.085f, 3f * s), CornerRadius(1.5f * s, 1.5f * s))
                drawRoundRect(glintCol.copy(alpha = glintBase * 0.65f), Offset(w * 0.758f, h * 0.844f), Size(w * 0.142f, 3.5f * s), CornerRadius(2f * s, 2f * s))
                drawRoundRect(glintCol.copy(alpha = glintBase * 0.55f), Offset(w * 0.802f, h * 0.853f), Size(w * 0.065f, 2.8f * s), CornerRadius(1.4f * s, 1.4f * s))

                // Wet sand + lacy white foam shoreline
                val wetSand = Path().apply {
                    moveTo(0f, h * 0.851f)
                    quadraticBezierTo(w * 0.206f, h * 0.836f, w * 0.444f, h * 0.856f)
                    quadraticBezierTo(w * 0.681f, h * 0.876f, w * 0.90f, h * 0.845f)
                    lineTo(w, h * 0.849f)
                    lineTo(w, h * 0.880f)
                    lineTo(0f, h * 0.880f)
                    close()
                }
                drawPath(
                    wetSand,
                    brush = Brush.verticalGradient(
                        colors = if (isDarkTheme) listOf(Color(0xFF5C4030), Color(0xFF473022)) else listOf(Color(0xFFDFB887), Color(0xFFE9C590)),
                        startY = h * 0.836f,
                        endY = h * 0.880f
                    )
                )
                val foam1 = Path().apply {
                    moveTo(0f, h * 0.853f)
                    quadraticBezierTo(w * 0.206f, h * 0.838f, w * 0.444f, h * 0.858f)
                    quadraticBezierTo(w * 0.681f, h * 0.878f, w * 0.90f, h * 0.847f)
                    lineTo(w, h * 0.851f)
                }
                val foam2 = Path().apply {
                    moveTo(0f, h * 0.859f)
                    quadraticBezierTo(w * 0.212f, h * 0.845f, w * 0.456f, h * 0.864f)
                    quadraticBezierTo(w * 0.694f, h * 0.882f, w * 0.919f, h * 0.854f)
                }
                drawPath(foam1, Color.White.copy(alpha = if (isDarkTheme) 0.34f else 0.78f), style = Stroke(width = 5.5f * s, cap = StrokeCap.Round))
                drawPath(foam2, Color.White.copy(alpha = if (isDarkTheme) 0.20f else 0.48f), style = Stroke(width = 2.5f * s, cap = StrokeCap.Round))

                // Dry sand beach slope + foreground ridge
                val drySand = Path().apply {
                    moveTo(0f, h * 0.884f)
                    cubicTo(w * 0.238f, h * 0.851f, w * 0.488f, h * 0.876f, w * 0.738f, h * 0.860f)
                    cubicTo(w * 0.862f, h * 0.852f, w * 0.940f, h * 0.845f, w, h * 0.853f)
                    lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(
                    drySand,
                    brush = Brush.verticalGradient(
                        colors = if (isDarkTheme) listOf(Color(0xFF694730), Color(0xFF3D2719)) else listOf(Color(0xFFF8DCA5), Color(0xFFEAC07B)),
                        startY = h * 0.845f,
                        endY = h
                    )
                )
                val fgRidge = Path().apply {
                    moveTo(0f, h * 0.925f)
                    cubicTo(w * 0.275f, h * 0.893f, w * 0.588f, h * 0.922f, w, h * 0.900f)
                    lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(fgRidge, color = if (isDarkTheme) Color(0x854D3220) else Color(0x85F2CA83))

                // Coastal dune grass tufts
                val grassCol = if (isDarkTheme) Color(0xB83F624D) else Color(0xB85F9362)
                val grassStroke = Stroke(width = 3f * s, cap = StrokeCap.Round)
                drawPath(Path().apply { moveTo(w * 0.032f, h * 0.956f); quadraticBezierTo(w * 0.022f, h * 0.927f, w * 0.010f, h * 0.905f) }, grassCol, style = grassStroke)
                drawPath(Path().apply { moveTo(w * 0.038f, h * 0.956f); quadraticBezierTo(w * 0.035f, h * 0.920f, w * 0.042f, h * 0.898f) }, grassCol, style = grassStroke)
                drawPath(Path().apply { moveTo(w * 0.045f, h * 0.956f); quadraticBezierTo(w * 0.060f, h * 0.929f, w * 0.072f, h * 0.913f) }, grassCol, style = grassStroke)
                drawPath(Path().apply { moveTo(w * 0.948f, h * 0.940f); quadraticBezierTo(w * 0.938f, h * 0.911f, w * 0.928f, h * 0.893f) }, grassCol, style = grassStroke)
                drawPath(Path().apply { moveTo(w * 0.955f, h * 0.940f); quadraticBezierTo(w * 0.960f, h * 0.905f, w * 0.972f, h * 0.887f) }, grassCol, style = grassStroke)
                drawPath(Path().apply { moveTo(w * 0.962f, h * 0.940f); quadraticBezierTo(w * 0.980f, h * 0.916f, w * 0.992f, h * 0.902f) }, grassCol, style = grassStroke)

                // Scalloped beach umbrellas angled toward sun
                val poleColor = if (isDarkTheme) Color(0xFFD7B99B) else Color(0xFF85583B)
                val shadowColor = if (isDarkTheme) Color(0x57000000) else Color(0x388A5824)
                drawBeachUmbrella(
                    x = w * 0.165f,
                    baseY = h * 0.871f,
                    scaleFactor = s * 1.02f,
                    stripeColor = Color(0xFFE8534E),
                    poleColor = poleColor,
                    shadowColor = shadowColor,
                    tiltDeg = 11f
                )
                drawBeachUmbrella(
                    x = w * 0.328f,
                    baseY = h * 0.880f,
                    scaleFactor = s * 0.78f,
                    stripeColor = Color(0xFF0FA3B1),
                    poleColor = poleColor,
                    shadowColor = shadowColor.copy(alpha = shadowColor.alpha * 0.85f),
                    tiltDeg = -11f
                )

                // Refined slatted lifeguard tower on the right dune
                drawLifeguardTower(
                    x = w * 0.748f,
                    y = h * 0.787f,
                    scaleFactor = s * 1.02f,
                    isDark = isDarkTheme
                )
            }
            NoteTheme.OCEAN -> {
                // Upper sea haze (or left crescent moon + stars in Dark mode — NO top-right sun)
                drawRect(
                    brush = Brush.radialGradient(
                        0.0f to if (isDarkTheme) Color(0x3893C5FD) else Color(0x70FFFFFF),
                        0.55f to if (isDarkTheme) Color(0x1438BDF8) else Color(0x29E0F7FF),
                        1.0f to Color.Transparent,
                        center = Offset.Zero,
                        radius = w * 0.575f
                    ),
                    topLeft = Offset.Zero,
                    size = Size(w * 0.575f, h * 0.291f)
                )

                if (isDarkTheme) {
                    val moonX = w * 0.165f
                    val moonY = h * 0.098f
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to Color(0x3893C5FD),
                            0.55f to Color(0x1438BDF8),
                            1.0f to Color.Transparent,
                            center = Offset(moonX, moonY),
                            radius = w * 0.120f
                        ),
                        radius = w * 0.120f,
                        center = Offset(moonX, moonY)
                    )
                    drawCircle(Color(0xEBE0F2FE), radius = 28f * s, center = Offset(moonX, moonY))
                    drawCircle(Color(0xFF07192C), radius = 24f * s, center = Offset(w * 0.180f, h * 0.090f))
                    listOf(
                        Triple(0.400f, 0.058f, 1.8f to 0.72f),
                        Triple(0.556f, 0.087f, 1.5f to 0.62f),
                        Triple(0.702f, 0.047f, 2.1f to 0.82f),
                        Triple(0.848f, 0.107f, 1.6f to 0.68f),
                        Triple(0.910f, 0.062f, 1.4f to 0.58f),
                        Triple(0.302f, 0.135f, 1.3f to 0.52f)
                    ).forEach { (sx, sy, ra) ->
                        drawCircle(Color(0xFFE0F2FE).copy(alpha = ra.second), radius = ra.first * s, center = Offset(w * sx, h * sy))
                    }
                } else {
                    drawPath(
                        Path().apply {
                            moveTo(-20f * s, h * 0.102f)
                            quadraticBezierTo(w * 0.200f, h * 0.080f, w * 0.412f, h * 0.105f)
                            quadraticBezierTo(w * 0.538f, h * 0.120f, w * 0.650f, h * 0.098f)
                            quadraticBezierTo(w * 0.512f, h * 0.109f, w * 0.394f, h * 0.095f)
                            quadraticBezierTo(w * 0.181f, h * 0.069f, -20f * s, h * 0.087f)
                            close()
                        },
                        Color.White.copy(alpha = 0.56f)
                    )
                    drawPath(
                        Path().apply {
                            moveTo(w * 0.450f, h * 0.065f)
                            quadraticBezierTo(w * 0.650f, h * 0.045f, w * 0.869f, h * 0.075f)
                            quadraticBezierTo(w * 0.944f, h * 0.084f, w * 1.025f, h * 0.069f)
                            quadraticBezierTo(w * 0.928f, h * 0.071f, w * 0.850f, h * 0.062f)
                            quadraticBezierTo(w * 0.638f, h * 0.035f, w * 0.450f, h * 0.065f)
                            close()
                        },
                        Color.White.copy(alpha = 0.48f)
                    )
                }

                // Soft coastal clouds
                drawFluffyCloud(
                    cx = w * 0.738f,
                    cy = h * 0.133f,
                    scaleFactor = s * 1.18f,
                    fill = if (isDarkTheme) Color(0x4D58819C) else Color(0xD6FFFFFF),
                    shadowFill = if (isDarkTheme) Color(0xFF142F45) else Color(0xFFBCE3F5)
                )
                drawFluffyCloud(
                    cx = w * 0.302f,
                    cy = h * 0.165f,
                    scaleFactor = s * 0.78f,
                    fill = if (isDarkTheme) Color(0x3D4F7792) else Color(0xB3FFFFFF),
                    shadowFill = if (isDarkTheme) Color(0xFF112A3E) else Color(0xFFCAEBF9)
                )

                // Soaring seagulls
                val birdColor = if (isDarkTheme) Color(0x61BAE6FD) else Color(0x6B2C6F99)
                listOf(
                    Triple(0.435f, 0.107f, 0.025f),
                    Triple(0.492f, 0.133f, 0.0175f),
                    Triple(0.552f, 0.116f, 0.0125f)
                ).forEach { (bx, by, bw) ->
                    val bp = Path().apply {
                        moveTo(w * bx, h * by)
                        quadraticBezierTo(w * (bx + bw * 0.5f), h * (by - 0.008f), w * (bx + bw), h * by)
                        quadraticBezierTo(w * (bx + bw * 1.5f), h * (by - 0.008f), w * (bx + bw * 2f), h * by)
                    }
                    drawPath(bp, birdColor, style = Stroke(width = 2.1f * s, cap = StrokeCap.Round))
                }

                // Left coastal headland (two depth planes)
                drawPath(
                    Path().apply {
                        moveTo(0f, h * 0.784f); lineTo(0f, h * 0.733f)
                        quadraticBezierTo(w * 0.078f, h * 0.718f, w * 0.160f, h * 0.731f)
                        quadraticBezierTo(w * 0.242f, h * 0.744f, w * 0.302f, h * 0.771f)
                        quadraticBezierTo(w * 0.335f, h * 0.782f, w * 0.378f, h * 0.785f)
                        lineTo(0f, h * 0.785f); close()
                    },
                    color = if (isDarkTheme) Color(0xB8112B40) else Color(0xB878B2C9)
                )
                drawPath(
                    Path().apply {
                        moveTo(0f, h * 0.787f); lineTo(0f, h * 0.747f)
                        quadraticBezierTo(w * 0.092f, h * 0.736f, w * 0.185f, h * 0.753f)
                        quadraticBezierTo(w * 0.245f, h * 0.765f, w * 0.290f, h * 0.787f); close()
                    },
                    color = if (isDarkTheme) Color(0xD10B2032) else Color(0xD1538FA8)
                )

                // Striped coastal lighthouse with Dark-mode beam
                translate(left = w * 0.165f, top = h * 0.693f) {
                    scale(scale = s, pivot = Offset.Zero) {
                        if (isDarkTheme) {
                            drawPath(
                                Path().apply { moveTo(10f, 6f); lineTo(280f, -34f); lineTo(280f, 46f); close() },
                                brush = Brush.horizontalGradient(
                                    colors = listOf(Color(0x6BFEF3C7), Color.Transparent),
                                    startX = 10f,
                                    endX = 280f
                                )
                            )
                        }
                        drawPath(
                            Path().apply { moveTo(3f, 56f); lineTo(7f, 12f); lineTo(13f, 12f); lineTo(17f, 56f); close() },
                            color = if (isDarkTheme) Color(0xFFCBD5E1) else Color(0xFFFFFDF8)
                        )
                        drawPath(
                            Path().apply { moveTo(4.6f, 40f); lineTo(15.4f, 40f); lineTo(14.4f, 28f); lineTo(5.6f, 28f); close() },
                            color = Color(0xFFDC4C46)
                        )
                        drawPath(
                            Path().apply { moveTo(5.9f, 22f); lineTo(14.1f, 22f); lineTo(13.4f, 14f); lineTo(6.6f, 14f); close() },
                            color = Color(0xFFDC4C46)
                        )
                        drawRoundRect(
                            color = if (isDarkTheme) Color(0xFF475569) else Color(0xFF334155),
                            topLeft = Offset(4f, 10f),
                            size = Size(12f, 3.5f),
                            cornerRadius = CornerRadius(1f, 1f)
                        )
                        drawRect(
                            color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFFFE89E),
                            topLeft = Offset(6.5f, 4f),
                            size = Size(7f, 6.5f)
                        )
                        drawPath(
                            Path().apply { moveTo(5f, 4f); lineTo(10f, -2f); lineTo(15f, 4f); close() },
                            color = Color(0xFFDC4C46)
                        )
                        if (isDarkTheme) {
                            drawCircle(Color(0x57FDE68A), radius = 10f, center = Offset(10f, 7f))
                        }
                    }
                }

                // Tiny distant sailboat
                translate(left = w * 0.668f, top = h * 0.756f) {
                    scale(scale = s, pivot = Offset.Zero) {
                        drawLine(
                            color = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF475569),
                            start = Offset(0f, 0f),
                            end = Offset(0f, -40f),
                            strokeWidth = 1.8f
                        )
                        drawPath(
                            Path().apply { moveTo(1.5f, -38f); lineTo(22f, -6f); lineTo(1.5f, -6f); close() },
                            color = (if (isDarkTheme) Color(0xFFCBD5E1) else Color(0xFFFFF9F0)).copy(alpha = 0.95f)
                        )
                        drawPath(
                            Path().apply { moveTo(-1.5f, -32f); lineTo(-16f, -6f); lineTo(-1.5f, -6f); close() },
                            color = (if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFFDF7A5F)).copy(alpha = 0.92f)
                        )
                        drawPath(
                            Path().apply { moveTo(-20f, -3f); lineTo(25f, -3f); lineTo(18f, 5f); lineTo(-13f, 5f); close() },
                            color = if (isDarkTheme) Color(0xFF1E3A52) else Color(0xFF335C75)
                        )
                    }
                }

                // 4 asymmetrical cubic-Bezier ocean swells with crisp broken whitecap arcs
                val w1 = Path().apply {
                    moveTo(0f, h * 0.785f)
                    cubicTo(w * 0.148f, h * 0.767f, w * 0.294f, h * 0.795f, w * 0.472f, h * 0.778f)
                    cubicTo(w * 0.648f, h * 0.762f, w * 0.828f, h * 0.789f, w, h * 0.773f)
                    lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(
                    w1,
                    brush = Brush.verticalGradient(
                        colors = if (isDarkTheme) listOf(Color(0xFF1A5373), Color(0xFF0F3853)) else listOf(Color(0xFF73C9E8), Color(0xFF40A6D4)),
                        startY = h * 0.762f,
                        endY = h
                    )
                )
                if (isDarkTheme) {
                    drawRoundRect(Color(0x57BAE6FD), Offset(w * 0.115f, h * 0.791f), Size(w * 0.095f, 2.8f * s), CornerRadius(1.4f * s, 1.4f * s))
                    drawRoundRect(Color(0x3EBAE6FD), Offset(w * 0.135f, h * 0.801f), Size(w * 0.065f, 2.4f * s), CornerRadius(1.2f * s, 1.2f * s))
                    drawRoundRect(Color(0x2FBAE6FD), Offset(w * 0.105f, h * 0.811f), Size(w * 0.112f, 2.8f * s), CornerRadius(1.4f * s, 1.4f * s))
                } else {
                    val ripStroke = Stroke(width = 2.4f * s, cap = StrokeCap.Round)
                    drawPath(Path().apply { moveTo(w * 0.638f, h * 0.778f); quadraticBezierTo(w * 0.670f, h * 0.773f, w * 0.702f, h * 0.778f) }, Color.White.copy(alpha = 0.55f), style = ripStroke)
                    drawPath(Path().apply { moveTo(w * 0.315f, h * 0.787f); quadraticBezierTo(w * 0.372f, h * 0.778f, w * 0.432f, h * 0.789f) }, Color.White.copy(alpha = 0.55f), style = ripStroke)
                }

                val w2 = Path().apply {
                    moveTo(0f, h * 0.825f)
                    cubicTo(w * 0.178f, h * 0.798f, w * 0.331f, h * 0.842f, w * 0.532f, h * 0.816f)
                    cubicTo(w * 0.722f, h * 0.793f, w * 0.850f, h * 0.836f, w, h * 0.815f)
                    lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(
                    w2,
                    brush = Brush.verticalGradient(
                        colors = if (isDarkTheme) listOf(Color(0xFF134260), Color(0xFF0B2D45)) else listOf(Color(0xFF3DA4D2), Color(0xFF1E7CB8)),
                        startY = h * 0.793f,
                        endY = h
                    )
                )
                drawPath(
                    Path().apply { moveTo(w * 0.080f, h * 0.816f); quadraticBezierTo(w * 0.158f, h * 0.802f, w * 0.245f, h * 0.818f) },
                    Color.White.copy(alpha = if (isDarkTheme) 0.30f else 0.68f),
                    style = Stroke(width = 3.6f * s, cap = StrokeCap.Round)
                )
                drawPath(
                    Path().apply { moveTo(w * 0.590f, h * 0.813f); quadraticBezierTo(w * 0.680f, h * 0.798f, w * 0.785f, h * 0.813f) },
                    Color.White.copy(alpha = if (isDarkTheme) 0.26f else 0.62f),
                    style = Stroke(width = 3.4f * s, cap = StrokeCap.Round)
                )

                val w3 = Path().apply {
                    moveTo(0f, h * 0.869f)
                    cubicTo(w * 0.210f, h * 0.840f, w * 0.395f, h * 0.889f, w * 0.622f, h * 0.862f)
                    cubicTo(w * 0.808f, h * 0.838f, w * 0.910f, h * 0.878f, w, h * 0.862f)
                    lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(
                    w3,
                    brush = Brush.verticalGradient(
                        colors = if (isDarkTheme) listOf(Color(0xFF0D3149), Color(0xFF072033)) else listOf(Color(0xFF2483BC), Color(0xFF115D96)),
                        startY = h * 0.838f,
                        endY = h
                    )
                )
                drawPath(
                    Path().apply { moveTo(w * 0.218f, h * 0.862f); quadraticBezierTo(w * 0.308f, h * 0.847f, w * 0.408f, h * 0.865f) },
                    Color.White.copy(alpha = if (isDarkTheme) 0.26f else 0.58f),
                    style = Stroke(width = 3.8f * s, cap = StrokeCap.Round)
                )
                drawPath(
                    Path().apply { moveTo(w * 0.702f, h * 0.856f); quadraticBezierTo(w * 0.795f, h * 0.842f, w * 0.888f, h * 0.860f) },
                    Color.White.copy(alpha = if (isDarkTheme) 0.22f else 0.52f),
                    style = Stroke(width = 3.2f * s, cap = StrokeCap.Round)
                )

                val w4 = Path().apply {
                    moveTo(0f, h * 0.920f)
                    cubicTo(w * 0.248f, h * 0.889f, w * 0.455f, h * 0.936f, w * 0.710f, h * 0.907f)
                    cubicTo(w * 0.855f, h * 0.891f, w * 0.932f, h * 0.918f, w, h * 0.911f)
                    lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(
                    w4,
                    brush = Brush.verticalGradient(
                        colors = if (isDarkTheme) listOf(Color(0xFF08253A), Color(0xFF041422)) else listOf(Color(0xFF14629B), Color(0xFF093D6B)),
                        startY = h * 0.889f,
                        endY = h
                    )
                )
                val crestStroke = Stroke(width = 2.8f * s, cap = StrokeCap.Round)
                val crestAlpha = if (isDarkTheme) 0.20f else 0.44f
                drawPath(Path().apply { moveTo(w * 0.090f, h * 0.924f); quadraticBezierTo(w * 0.162f, h * 0.911f, w * 0.240f, h * 0.925f) }, Color.White.copy(alpha = crestAlpha), style = crestStroke)
                drawPath(Path().apply { moveTo(w * 0.515f, h * 0.929f); quadraticBezierTo(w * 0.600f, h * 0.915f, w * 0.690f, h * 0.927f) }, Color.White.copy(alpha = crestAlpha), style = crestStroke)
                drawPath(Path().apply { moveTo(w * 0.806f, h * 0.949f); quadraticBezierTo(w * 0.878f, h * 0.938f, w * 0.950f, h * 0.951f) }, Color.White.copy(alpha = crestAlpha), style = crestStroke)
            }
            NoteTheme.BLOSSOM -> {
                val bark = if (isDarkTheme) Color(0xFF6B3B4B) else Color(0xFF73444E)
                // Sweeping top-left sakura branch
                val mainBranch = Path().apply {
                    moveTo(-20f * s, h * 0.168f)
                    quadraticBezierTo(w * 0.16f, h * 0.127f, w * 0.34f, h * 0.087f)
                    quadraticBezierTo(w * 0.44f, h * 0.067f, w * 0.53f, h * 0.075f)
                }
                val twig1 = Path().apply {
                    moveTo(w * 0.15f, h * 0.132f)
                    quadraticBezierTo(w * 0.22f, h * 0.171f, w * 0.30f, h * 0.186f)
                }
                val twig2 = Path().apply {
                    moveTo(w * 0.31f, h * 0.093f)
                    quadraticBezierTo(w * 0.36f, h * 0.044f, w * 0.415f, h * 0.027f)
                }
                drawPath(mainBranch, bark, style = Stroke(width = 14f * s, cap = StrokeCap.Round))
                drawPath(twig1, bark, style = Stroke(width = 7.5f * s, cap = StrokeCap.Round))
                drawPath(twig2, bark, style = Stroke(width = 6f * s, cap = StrokeCap.Round))

                // Delicate bottom-right sakura branch
                val brBranch = Path().apply {
                    moveTo(w * 1.03f, h * 0.832f)
                    quadraticBezierTo(w * 0.856f, h * 0.868f, w * 0.712f, h * 0.907f)
                }
                val brTwig = Path().apply {
                    moveTo(w * 0.868f, h * 0.864f)
                    quadraticBezierTo(w * 0.818f, h * 0.816f, w * 0.765f, h * 0.802f)
                }
                drawPath(brBranch, bark, style = Stroke(width = 12f * s, cap = StrokeCap.Round))
                drawPath(brTwig, bark, style = Stroke(width = 6f * s, cap = StrokeCap.Round))

                val whiteFlower = if (isDarkTheme) Color(0xFFFFA8CF) else Color.White
                val pinkFlower = if (isDarkTheme) Color(0xFFFF87BC) else Color(0xFFFFC8DF)
                val goldCenter = Color(0xFFF59E0B)
                val roseCenter = Color(0xFFE11D48)

                // Top-left cluster
                drawSakuraFlower(w * 0.102f, h * 0.142f, 34f * s, whiteFlower, goldCenter, 10f)
                drawSakuraFlower(w * 0.207f, h * 0.116f, 28f * s, pinkFlower, roseCenter, -18f)
                drawSakuraFlower(w * 0.302f, h * 0.095f, 32f * s, whiteFlower, goldCenter, 24f)
                drawSakuraFlower(w * 0.390f, h * 0.069f, 24f * s, pinkFlower, roseCenter, -8f)
                drawSakuraFlower(w * 0.482f, h * 0.075f, 20f * s, whiteFlower, goldCenter, 32f)
                drawSakuraFlower(w * 0.281f, h * 0.180f, 22f * s, pinkFlower, roseCenter, 15f)
                drawSakuraFlower(w * 0.415f, h * 0.033f, 18f * s, whiteFlower, goldCenter, -26f)
                drawSakuraFlower(w * 0.160f, h * 0.176f, 16f * s, pinkFlower, roseCenter, 42f)

                // Bottom-right cluster
                drawSakuraFlower(w * 0.906f, h * 0.858f, 32f * s, whiteFlower, goldCenter, -12f)
                drawSakuraFlower(w * 0.806f, h * 0.884f, 26f * s, pinkFlower, roseCenter, 20f)
                drawSakuraFlower(w * 0.770f, h * 0.807f, 22f * s, whiteFlower, goldCenter, 8f)
                drawSakuraFlower(w * 0.728f, h * 0.902f, 18f * s, pinkFlower, roseCenter, -30f)

                // Drifting cherry blossom petals along edges
                val p1 = if (isDarkTheme) Color(0xD1FFA3CB) else Color(0xD1FF9AC6)
                val p2 = if (isDarkTheme) Color(0xD9FFC4DE) else Color(0xE6FFFFFF)
                drawSakuraPetal(w * 0.844f, h * 0.132f, 0.95f * s, 28f, p1)
                drawSakuraPetal(w * 0.725f, h * 0.225f, 0.68f * s, -36f, p2)
                drawSakuraPetal(w * 0.900f, h * 0.309f, 0.82f * s, 52f, p1)
                drawSakuraPetal(w * 0.110f, h * 0.324f, 0.75f * s, -22f, p1)
                drawSakuraPetal(w * 0.169f, h * 0.482f, 0.62f * s, 40f, p2)
                drawSakuraPetal(w * 0.898f, h * 0.509f, 0.74f * s, -45f, p1)
                drawSakuraPetal(w * 0.120f, h * 0.691f, 0.88f * s, 34f, p1)
                drawSakuraPetal(w * 0.248f, h * 0.805f, 0.72f * s, -28f, p2)
                drawSakuraPetal(w * 0.400f, h * 0.875f, 0.85f * s, 62f, p1)
                drawSakuraPetal(w * 0.550f, h * 0.844f, 0.58f * s, -18f, p2)
                drawSakuraPetal(w * 0.619f, h * 0.125f, 0.62f * s, 44f, p1)
                drawSakuraPetal(w * 0.819f, h * 0.632f, 0.65f * s, 24f, p2)
            }
            NoteTheme.MEADOW -> {
                // Upper twilight stars or wispy cirrus clouds (NO top-right sun)
                if (isDarkTheme) {
                    listOf(
                        Triple(0.120f, 0.065f, 1.7f to 0.72f),
                        Triple(0.265f, 0.107f, 1.4f to 0.58f),
                        Triple(0.485f, 0.053f, 1.9f to 0.78f),
                        Triple(0.682f, 0.089f, 1.4f to 0.62f),
                        Triple(0.835f, 0.058f, 1.6f to 0.66f),
                        Triple(0.928f, 0.122f, 1.3f to 0.52f)
                    ).forEach { (sx, sy, ra) ->
                        drawCircle(Color(0xFFE2E8F0).copy(alpha = ra.second), radius = ra.first * s, center = Offset(w * sx, h * sy))
                    }
                } else {
                    drawPath(
                        Path().apply {
                            moveTo(-24f * s, h * 0.116f)
                            quadraticBezierTo(w * 0.206f, h * 0.089f, w * 0.450f, h * 0.113f)
                            quadraticBezierTo(w * 0.569f, h * 0.125f, w * 0.681f, h * 0.102f)
                            quadraticBezierTo(w * 0.550f, h * 0.115f, w * 0.435f, h * 0.100f)
                            quadraticBezierTo(w * 0.198f, h * 0.076f, -24f * s, h * 0.104f)
                            close()
                        },
                        Color.White.copy(alpha = 0.58f)
                    )
                    drawFluffyCloud(w * 0.760f, h * 0.115f, s * 0.94f, Color.White.copy(alpha = 0.80f), Color(0xFFCCE9F4))
                    drawFluffyCloud(w * 0.232f, h * 0.158f, s * 0.72f, Color.White.copy(alpha = 0.66f), Color(0xFFD8F1F8))
                }

                // Distant meadow birds
                val birdColor = if (isDarkTheme) Color(0x4D94A3B8) else Color(0x7040756D)
                val birdStroke = Stroke(width = 2f * s, cap = StrokeCap.Round)
                drawPath(Path().apply {
                    moveTo(w * 0.390f, h * 0.129f)
                    quadraticBezierTo(w * 0.401f, h * 0.122f, w * 0.412f, h * 0.129f)
                    quadraticBezierTo(w * 0.424f, h * 0.122f, w * 0.435f, h * 0.129f)
                }, birdColor, style = birdStroke)
                drawPath(Path().apply {
                    moveTo(w * 0.448f, h * 0.149f)
                    quadraticBezierTo(w * 0.455f, h * 0.144f, w * 0.462f, h * 0.149f)
                    quadraticBezierTo(w * 0.470f, h * 0.144f, w * 0.478f, h * 0.149f)
                }, birdColor, style = birdStroke)

                // Soft horizon morning glow emerging behind left distant peaks
                translate(left = w * 0.210f, top = h * 0.709f) {
                    scale(scaleX = 1f, scaleY = 0.487f, pivot = Offset.Zero) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                0.0f to if (isDarkTheme) Color(0x2438BDF8) else Color(0x94FFF4C8),
                                0.55f to if (isDarkTheme) Color(0x0F1E3A5F) else Color(0x38EBFCE5),
                                1.0f to Color.Transparent,
                                center = Offset.Zero,
                                radius = w * 0.475f
                            ),
                            radius = w * 0.475f,
                            center = Offset.Zero
                        )
                    }
                }

                // Far misty snow-dusted alpine peaks
                val farMtn = Path().apply {
                    moveTo(0f, h * 0.733f)
                    lineTo(w * 0.140f, h * 0.665f)
                    lineTo(w * 0.265f, h * 0.709f)
                    lineTo(w * 0.422f, h * 0.647f)
                    lineTo(w * 0.578f, h * 0.707f)
                    lineTo(w * 0.732f, h * 0.658f)
                    lineTo(w * 0.870f, h * 0.704f)
                    lineTo(w, h * 0.662f)
                    lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(
                    farMtn,
                    brush = Brush.verticalGradient(
                        colors = if (isDarkTheme) listOf(Color(0xFF25394F), Color(0xFF182A3B)) else listOf(Color(0xFF9EC2CE), Color(0xFF79AAB1)),
                        startY = h * 0.647f,
                        endY = h
                    )
                )
                val snowCol = (if (isDarkTheme) Color(0xFF47657A) else Color(0xFFEEF8F9)).copy(alpha = if (isDarkTheme) 0.42f else 0.78f)
                listOf(
                    listOf(0.140f to 0.665f, 0.178f to 0.682f, 0.155f to 0.680f, 0.140f to 0.689f, 0.120f to 0.681f),
                    listOf(0.422f to 0.647f, 0.470f to 0.669f, 0.440f to 0.667f, 0.420f to 0.678f, 0.398f to 0.666f),
                    listOf(0.732f to 0.658f, 0.775f to 0.678f, 0.748f to 0.676f, 0.730f to 0.687f, 0.708f to 0.675f),
                    listOf(1.000f to 0.662f, 1.000f to 0.682f, 0.972f to 0.676f)
                ).forEach { pts ->
                    drawPath(Path().apply {
                        pts.forEachIndexed { idx, (px, py) ->
                            if (idx == 0) moveTo(w * px, h * py) else lineTo(w * px, h * py)
                        }
                        close()
                    }, snowCol)
                }

                // Nearer alpine mountain range with faceted light
                val mtn = Path().apply {
                    moveTo(0f, h * 0.765f)
                    lineTo(w * 0.105f, h * 0.715f)
                    lineTo(w * 0.230f, h * 0.749f)
                    lineTo(w * 0.342f, h * 0.693f)
                    lineTo(w * 0.490f, h * 0.749f)
                    lineTo(w * 0.622f, h * 0.705f)
                    lineTo(w * 0.778f, h * 0.753f)
                    lineTo(w * 0.898f, h * 0.702f)
                    lineTo(w, h * 0.744f)
                    lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(
                    mtn,
                    brush = Brush.verticalGradient(
                        colors = if (isDarkTheme) listOf(Color(0xFF1F3B42), Color(0xFF132828)) else listOf(Color(0xFF7BA8A5), Color(0xFF588D82)),
                        startY = h * 0.693f,
                        endY = h
                    )
                )
                val facetColor = (if (isDarkTheme) Color(0xFF2B4E52) else Color(0xFFBDDAD4)).copy(alpha = if (isDarkTheme) 0.44f else 0.62f)
                listOf(
                    listOf(0.105f to 0.715f, 0.230f to 0.749f, 0.185f to 0.785f, 0.148f to 0.785f),
                    listOf(0.342f to 0.693f, 0.490f to 0.749f, 0.435f to 0.795f, 0.380f to 0.795f),
                    listOf(0.622f to 0.705f, 0.778f to 0.753f, 0.720f to 0.795f, 0.660f to 0.795f),
                    listOf(0.898f to 0.702f, 1.000f to 0.744f, 1.000f to 0.785f, 0.920f to 0.785f)
                ).forEach { pts ->
                    drawPath(Path().apply {
                        moveTo(w * pts[0].first, h * pts[0].second)
                        for (idx in 1 until pts.size) {
                            lineTo(w * pts[idx].first, h * pts[idx].second)
                        }
                        close()
                    }, facetColor)
                }

                // Forested foothills + pines seated deeply into mountain slopes
                val foothill = Path().apply {
                    moveTo(0f, h * 0.791f)
                    quadraticBezierTo(w * 0.175f, h * 0.738f, w * 0.362f, h * 0.780f)
                    quadraticBezierTo(w * 0.569f, h * 0.816f, w * 0.769f, h * 0.762f)
                    quadraticBezierTo(w * 0.894f, h * 0.731f, w, h * 0.765f)
                    lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(foothill, if (isDarkTheme) Color(0xFF163D30) else Color(0xFF7BC486))

                val trunk = if (isDarkTheme) Color(0xFF36241C) else Color(0xFF68473C)
                val treeShadow = if (isDarkTheme) Color(0x8F040C09) else Color(0x57144222)
                drawPineTree(w * 0.118f, h * 0.773f, s * 0.72f, if (isDarkTheme) Color(0xFF0D2A20) else Color(0xFF287A48), trunk, if (isDarkTheme) Color(0xFF245240) else Color(0xFF4BA36E))
                drawPineTree(w * 0.178f, h * 0.765f, s * 0.92f, if (isDarkTheme) Color(0xFF0B241B) else Color(0xFF1F693E), trunk, if (isDarkTheme) Color(0xFF245240) else Color(0xFF4BA36E))
                drawPineTree(w * 0.235f, h * 0.776f, s * 0.64f, if (isDarkTheme) Color(0xFF0F3226) else Color(0xFF2F8752), trunk)
                drawPineTree(w * 0.290f, h * 0.784f, s * 0.56f, if (isDarkTheme) Color(0xFF123A2C) else Color(0xFF35915A), trunk)
                drawPineTree(w * 0.765f, h * 0.778f, s * 0.66f, if (isDarkTheme) Color(0xFF0F3226) else Color(0xFF2F8752), trunk)
                drawPineTree(w * 0.822f, h * 0.764f, s * 0.88f, if (isDarkTheme) Color(0xFF0B241B) else Color(0xFF1F693E), trunk, if (isDarkTheme) Color(0xFF245240) else Color(0xFF4BA36E))
                drawPineTree(w * 0.882f, h * 0.756f, s * 0.78f, if (isDarkTheme) Color(0xFF0D2A20) else Color(0xFF287A48), trunk)
                drawPineTree(w * 0.942f, h * 0.765f, s * 0.68f, if (isDarkTheme) Color(0xFF0F3226) else Color(0xFF2F8752), trunk)

                // Rolling meadow hills with sunlit ridge highlight
                val hillMid = Path().apply {
                    moveTo(0f, h * 0.805f)
                    quadraticBezierTo(w * 0.256f, h * 0.765f, w * 0.525f, h * 0.813f)
                    quadraticBezierTo(w * 0.775f, h * 0.851f, w, h * 0.791f)
                    lineTo(w, h); lineTo(0f, h); close()
                }
                val hillFg = Path().apply {
                    moveTo(0f, h * 0.847f)
                    quadraticBezierTo(w * 0.288f, h * 0.815f, w * 0.581f, h * 0.849f)
                    quadraticBezierTo(w * 0.806f, h * 0.873f, w, h * 0.831f)
                    lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(hillMid, if (isDarkTheme) Color(0xFF113025) else Color(0xFF53AF67))
                drawPath(
                    Path().apply { moveTo(0f, h * 0.805f); quadraticBezierTo(w * 0.256f, h * 0.765f, w * 0.525f, h * 0.813f) },
                    (if (isDarkTheme) Color(0xFF265E47) else Color(0xFF8AD986)).copy(alpha = 0.58f),
                    style = Stroke(width = 2.5f * s, cap = StrokeCap.Round)
                )
                drawPath(hillFg, if (isDarkTheme) Color(0xFF0D251C) else Color(0xFF389050))

                // Winding dirt trail disappearing over the rolling meadow hill before the mountains
                val roadShadow = Path().apply {
                    moveTo(w * 0.4975f, h * 0.8082f)
                    quadraticBezierTo(w * 0.5150f, h * 0.8109f, w * 0.5325f, h * 0.8139f)
                    cubicTo(w * 0.5600f, h * 0.8473f, w * 0.6200f, h * 0.9036f, w * 0.669f, h)
                    lineTo(w * 0.262f, h)
                    lineTo(w * 0.330f, h * 0.927f)
                    cubicTo(w * 0.4150f, h * 0.8764f, w * 0.4850f, h * 0.8436f, w * 0.4975f, h * 0.8082f); close()
                }
                drawPath(roadShadow, if (isDarkTheme) Color(0x6B261B13) else Color(0x6B966F46))
                val road = Path().apply {
                    moveTo(w * 0.5012f, h * 0.8087f)
                    quadraticBezierTo(w * 0.5150f, h * 0.8109f, w * 0.5262f, h * 0.8129f)
                    cubicTo(w * 0.5525f, h * 0.8473f, w * 0.6075f, h * 0.9055f, w * 0.640f, h)
                    lineTo(w * 0.295f, h)
                    lineTo(w * 0.352f, h * 0.929f)
                    cubicTo(w * 0.4350f, h * 0.8782f, w * 0.4925f, h * 0.8436f, w * 0.5012f, h * 0.8087f); close()
                }
                drawPath(
                    road,
                    brush = Brush.verticalGradient(
                        colors = if (isDarkTheme) listOf(Color(0xFF5C4432), Color(0xFF3E2B1E)) else listOf(Color(0xFFDFBE8E), Color(0xFFBA8852)),
                        startY = h * 0.8082f,
                        endY = h
                    )
                )
                drawPath(
                    Path().apply {
                        moveTo(w * 0.5112f, h * 0.8109f)
                        cubicTo(w * 0.5075f, h * 0.8436f, w * 0.4550f, h * 0.8782f, w * 0.392f, h * 0.929f)
                        lineTo(w * 0.360f, h * 0.971f)
                    },
                    if (isDarkTheme) Color(0x6670553E) else Color(0x66ECCFA5),
                    style = Stroke(width = 4.2f * s, cap = StrokeCap.Round)
                )

                // Rustic split-rail wooden fence curving along trail
                val fenceCol = if (isDarkTheme) Color(0xFF5A4637) else Color(0xFF8C6239)
                drawLine(fenceCol, Offset(w * 0.582f, h * 0.853f), Offset(w * 0.581f, h * 0.876f), strokeWidth = 3.6f * s, cap = StrokeCap.Round)
                drawLine(fenceCol, Offset(w * 0.620f, h * 0.871f), Offset(w * 0.618f, h * 0.898f), strokeWidth = 4.2f * s, cap = StrokeCap.Round)
                drawLine(fenceCol, Offset(w * 0.665f, h * 0.891f), Offset(w * 0.661f, h * 0.922f), strokeWidth = 4.8f * s, cap = StrokeCap.Round)
                drawLine(fenceCol, Offset(w * 0.581f, h * 0.858f), Offset(w * 0.664f, h * 0.898f), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
                drawLine(fenceCol, Offset(w * 0.581f, h * 0.868f), Offset(w * 0.662f, h * 0.910f), strokeWidth = 2.6f * s, cap = StrokeCap.Round)

                // Foreground pine trees planted in the ground with contact shadows & turf collars
                drawPineTree(w * 0.072f, h * 0.869f, s * 1.36f, if (isDarkTheme) Color(0xFF071912) else Color(0xFF185C35), trunk, if (isDarkTheme) Color(0xFF245842) else Color(0xFF49A26D), treeShadow)
                drawPineTree(w * 0.158f, h * 0.884f, s * 1.02f, if (isDarkTheme) Color(0xFF0A2219) else Color(0xFF207041), trunk, if (isDarkTheme) Color(0xFF327054) else Color(0xFF65BC87), treeShadow)
                drawPineTree(w * 0.230f, h * 0.875f, s * 0.74f, if (isDarkTheme) Color(0xFF0E2C20) else Color(0xFF2A804D), trunk, null, treeShadow)
                drawPineTree(w * 0.928f, h * 0.853f, s * 1.38f, if (isDarkTheme) Color(0xFF071912) else Color(0xFF185C35), trunk, if (isDarkTheme) Color(0xFF245842) else Color(0xFF49A26D), treeShadow)
                drawPineTree(w * 0.840f, h * 0.867f, s * 1.08f, if (isDarkTheme) Color(0xFF0A2219) else Color(0xFF207041), trunk, if (isDarkTheme) Color(0xFF327054) else Color(0xFF65BC87), treeShadow)
                drawPineTree(w * 0.762f, h * 0.873f, s * 0.74f, if (isDarkTheme) Color(0xFF0E2C20) else Color(0xFF2A804D), trunk, null, treeShadow)

                // Warm earthen dirt bottom bank + grass verge & pebbles
                val dirtBank = Path().apply {
                    moveTo(0f, h * 0.915f)
                    quadraticBezierTo(w * 0.181f, h * 0.902f, w * 0.356f, h * 0.918f)
                    quadraticBezierTo(w * 0.600f, h * 0.931f, w, h * 0.909f)
                    lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(
                    dirtBank,
                    brush = Brush.verticalGradient(
                        colors = if (isDarkTheme) listOf(Color(0xFF4E3727), Color(0xFF332218)) else listOf(Color(0xFFB57F49), Color(0xFF8A5B31)),
                        startY = h * 0.902f,
                        endY = h
                    )
                )
                drawPath(
                    Path().apply {
                        moveTo(0f, h * 0.915f)
                        quadraticBezierTo(w * 0.181f, h * 0.902f, w * 0.356f, h * 0.918f)
                        quadraticBezierTo(w * 0.600f, h * 0.931f, w, h * 0.909f)
                    },
                    if (isDarkTheme) Color(0xB81A3B28) else Color(0xB8489C59),
                    style = Stroke(width = 4f * s, cap = StrokeCap.Round)
                )

                val pebbleCol = if (isDarkTheme) Color(0x8F6D523D) else Color(0x70784E29)
                listOf(
                    Triple(0.119f, 0.935f, 3f), Triple(0.220f, 0.945f, 2.4f),
                    Triple(0.372f, 0.938f, 2.8f), Triple(0.556f, 0.944f, 3.2f),
                    Triple(0.702f, 0.935f, 2.5f), Triple(0.869f, 0.940f, 3f),
                    Triple(0.482f, 0.898f, 2.2f), Triple(0.435f, 0.916f, 2.4f)
                ).forEach { (px, py, pr) ->
                    drawCircle(pebbleCol, pr * s, Offset(w * px, h * py))
                }

                val tuftCol = if (isDarkTheme) Color(0xD12A6043) else Color(0xD13A8B4C)
                val tuftStroke = Stroke(width = 2.6f * s, cap = StrokeCap.Round)
                drawPath(Path().apply { moveTo(w * 0.055f, h * 0.913f); quadraticBezierTo(w * 0.048f, h * 0.896f, w * 0.040f, h * 0.885f) }, tuftCol, style = tuftStroke)
                drawPath(Path().apply { moveTo(w * 0.060f, h * 0.913f); quadraticBezierTo(w * 0.062f, h * 0.893f, w * 0.070f, h * 0.882f) }, tuftCol, style = tuftStroke)
                drawPath(Path().apply { moveTo(w * 0.302f, h * 0.913f); quadraticBezierTo(w * 0.295f, h * 0.898f, w * 0.285f, h * 0.889f) }, tuftCol, style = tuftStroke)
                drawPath(Path().apply { moveTo(w * 0.310f, h * 0.913f); quadraticBezierTo(w * 0.318f, h * 0.896f, w * 0.328f, h * 0.887f) }, tuftCol, style = tuftStroke)
                drawPath(Path().apply { moveTo(w * 0.678f, h * 0.920f); quadraticBezierTo(w * 0.670f, h * 0.905f, w * 0.662f, h * 0.896f) }, tuftCol, style = tuftStroke)
                drawPath(Path().apply { moveTo(w * 0.685f, h * 0.920f); quadraticBezierTo(w * 0.692f, h * 0.904f, w * 0.702f, h * 0.895f) }, tuftCol, style = tuftStroke)
                drawPath(Path().apply { moveTo(w * 0.940f, h * 0.911f); quadraticBezierTo(w * 0.932f, h * 0.895f, w * 0.925f, h * 0.884f) }, tuftCol, style = tuftStroke)
                drawPath(Path().apply { moveTo(w * 0.948f, h * 0.911f); quadraticBezierTo(w * 0.952f, h * 0.893f, w * 0.962f, h * 0.884f) }, tuftCol, style = tuftStroke)

                // Wildflowers
                val daisyCol = if (isDarkTheme) Color(0xFFE2E8F0) else Color(0xFFFFF8DC)
                drawCircle(daisyCol, 4.5f * s, Offset(w * 0.272f, h * 0.898f))
                drawCircle(Color(0xFFF59E0B), 1.8f * s, Offset(w * 0.272f, h * 0.898f))
                drawCircle(Color(0xFFFFE066), 4.0f * s, Offset(w * 0.320f, h * 0.907f))
                drawCircle(daisyCol, 4.2f * s, Offset(w * 0.650f, h * 0.904f))
                drawCircle(Color(0xFFF59E0B), 1.8f * s, Offset(w * 0.650f, h * 0.904f))
                drawCircle(Color(0xFFFFE066), 3.8f * s, Offset(w * 0.720f, h * 0.911f))
                drawCircle(Color(0xFFFFCCD5), 3.5f * s, Offset(w * 0.785f, h * 0.900f))

                // Dusk fireflies in Dark mode
                if (isDarkTheme) {
                    listOf(
                        Triple(0.192f, 0.840f, 2.2f),
                        Triple(0.262f, 0.856f, 1.8f),
                        Triple(0.738f, 0.842f, 2.1f),
                        Triple(0.802f, 0.829f, 1.6f),
                        Triple(0.605f, 0.885f, 1.9f)
                    ).forEach { (fx, fy, fr) ->
                        drawCircle(Color(0xD1FDE68A), fr * s, Offset(w * fx, h * fy))
                    }
                }
            }
            NoteTheme.AURORA -> {
                // Upper violet-magenta-teal northern lights curtain
                val curtainViolet = Path().apply {
                    moveTo(-w * 0.05f, h * 0.223f)
                    quadraticBezierTo(w * 0.175f, h * 0.082f, w * 0.40f, h * 0.205f)
                    quadraticBezierTo(w * 0.62f, h * 0.30f, w * 0.80f, h * 0.109f)
                    quadraticBezierTo(w * 0.95f, h * 0.06f, w * 1.06f, h * 0.168f)
                    lineTo(w * 1.06f, h * 0.035f)
                    quadraticBezierTo(w * 0.775f, -h * 0.02f, w * 0.45f, h * 0.065f)
                    quadraticBezierTo(w * 0.18f, h * 0.14f, -w * 0.05f, h * 0.055f)
                    close()
                }
                drawPath(
                    curtainViolet,
                    brush = Brush.verticalGradient(
                        colors = if (isDarkTheme) {
                            listOf(Color.Transparent, Color(0x47EC4899), Color(0x708B5CF6), Color(0x852DD4BF))
                        } else {
                            listOf(Color.Transparent, Color(0x2ED946EF), Color(0x4D7C3AED), Color(0x5C0EA5E9))
                        },
                        startY = 0f,
                        endY = h * 0.26f
                    )
                )

                // Main electric emerald-cyan-violet Aurora ribbon
                val curtainGreen = Path().apply {
                    moveTo(-w * 0.05f, h * 0.282f)
                    quadraticBezierTo(w * 0.225f, h * 0.109f, w * 0.50f, h * 0.255f)
                    quadraticBezierTo(w * 0.78f, h * 0.37f, w * 1.06f, h * 0.127f)
                    lineTo(w * 1.06f, h * 0.295f)
                    quadraticBezierTo(w * 0.775f, h * 0.368f, w * 0.488f, h * 0.277f)
                    quadraticBezierTo(w * 0.20f, h * 0.18f, -w * 0.05f, h * 0.382f)
                    close()
                }
                drawPath(
                    curtainGreen,
                    brush = Brush.verticalGradient(
                        colors = if (isDarkTheme) {
                            listOf(Color.Transparent, Color(0x3806B6D4), Color(0x6B10B981), Color(0x9E00F59B))
                        } else {
                            listOf(Color.Transparent, Color(0x338B5CF6), Color(0x5206B6D4), Color(0x75059669))
                        },
                        startY = h * 0.10f,
                        endY = h * 0.38f
                    )
                )

                // Subtle lower horizon emerald-cyan glow
                val lowerGlow = Path().apply {
                    moveTo(-w * 0.05f, h * 0.845f)
                    quadraticBezierTo(w * 0.25f, h * 0.786f, w * 0.55f, h * 0.836f)
                    quadraticBezierTo(w * 0.80f, h * 0.877f, w * 1.06f, h * 0.795f)
                    lineTo(w * 1.06f, h * 0.93f)
                    lineTo(-w * 0.05f, h * 0.93f)
                    close()
                }
                drawPath(
                    lowerGlow,
                    brush = Brush.verticalGradient(
                        colors = if (isDarkTheme) {
                            listOf(Color.Transparent, Color(0x2E22D3EE), Color(0x5200E676))
                        } else {
                            listOf(Color.Transparent, Color(0x2406B6D4), Color(0x3D10B981))
                        },
                        startY = h * 0.78f,
                        endY = h * 0.93f
                    )
                )

                // Twinkling starfield + 4-point sparkles
                val starWhite = if (isDarkTheme) Color(0xEBFFFFFF) else Color(0x734338CA)
                val starCyan = if (isDarkTheme) Color(0xE0E0F2FE) else Color(0x6B0F766E)
                val starViolet = if (isDarkTheme) Color(0xC7F5D0FE) else Color(0x5C6D28D9)
                drawSparkleStar(w * 0.138f, h * 0.084f, 10f * s, starWhite)
                drawSparkleStar(w * 0.850f, h * 0.071f, 9f * s, starCyan)
                drawSparkleStar(w * 0.525f, h * 0.056f, 7f * s, starViolet)
                drawSparkleStar(w * 0.319f, h * 0.159f, 6f * s, starWhite)
                drawSparkleStar(w * 0.738f, h * 0.200f, 6.5f * s, starViolet)

                val tinyStars = listOf(
                    Triple(0.078f, 0.171f, 2.2f), Triple(0.222f, 0.049f, 2.4f),
                    Triple(0.394f, 0.087f, 1.9f), Triple(0.610f, 0.107f, 2.3f),
                    Triple(0.694f, 0.044f, 2.0f), Triple(0.928f, 0.153f, 2.2f),
                    Triple(0.950f, 0.251f, 1.8f), Triple(0.058f, 0.265f, 1.9f),
                    Triple(0.445f, 0.195f, 1.7f), Triple(0.785f, 0.132f, 1.8f),
                    Triple(0.180f, 0.232f, 1.6f), Triple(0.538f, 0.164f, 1.6f)
                )
                tinyStars.forEach { (sx, sy, sr) ->
                    drawCircle(starWhite, radius = sr * s, center = Offset(w * sx, h * sy))
                }

                // Distant snowy arctic ridge
                val mtn = Path().apply {
                    moveTo(0f, h * 0.895f)
                    lineTo(w * 0.119f, h * 0.823f)
                    lineTo(w * 0.231f, h * 0.873f)
                    lineTo(w * 0.375f, h * 0.802f)
                    lineTo(w * 0.538f, h * 0.880f)
                    lineTo(w * 0.681f, h * 0.815f)
                    lineTo(w * 0.844f, h * 0.877f)
                    lineTo(w * 0.948f, h * 0.829f)
                    lineTo(w, h * 0.860f)
                    lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(mtn, if (isDarkTheme) Color(0xEB0D1E33) else Color(0xAD335C67))

                // Foreground pine silhouette horizon
                val silhouette = if (isDarkTheme) Color(0xFF040B16) else Color(0xFF0F2A3A)
                val fg = Path().apply {
                    moveTo(0f, h * 0.925f)
                    quadraticBezierTo(w * 0.275f, h * 0.889f, w * 0.55f, h * 0.92f)
                    quadraticBezierTo(w * 0.80f, h * 0.945f, w, h * 0.898f)
                    lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(fg, silhouette)
                drawPineTree(w * 0.085f, h * 0.935f, s * 1.15f, silhouette, silhouette)
                drawPineTree(w * 0.152f, h * 0.938f, s * 0.85f, silhouette, silhouette)
                drawPineTree(w * 0.898f, h * 0.924f, s * 1.25f, silhouette, silhouette)
                drawPineTree(w * 0.828f, h * 0.929f, s * 0.90f, silhouette, silhouette)
            }
        }
    }
}

@Composable
fun NoteThemeMiniPreview(
    theme: NoteTheme,
    isActive: Boolean,
    isDarkTheme: Boolean,
    accentColor: Color,
    isDisabled: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = theme.palette(isDarkTheme)
    val borderColor = if (isActive && !isDisabled) {
        accentColor
    } else if (isDarkTheme) {
        Color.White.copy(alpha = 0.16f)
    } else {
        Color(0xFF1E1A24).copy(alpha = 0.14f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(
                if (palette != null) {
                    Brush.verticalGradient(
                        colors = listOf(palette.swatchTop, palette.swatchMid, palette.swatchBottom)
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(
                            if (isDarkTheme) Color(0xFF231D2D) else Color.White,
                            if (isDarkTheme) Color(0xFF231D2D) else Color.White
                        )
                    )
                }
            )
            .border(
                width = if (isActive && !isDisabled) 1.8.dp else 0.9.dp,
                color = borderColor,
                shape = RoundedCornerShape(9.dp)
            )
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val ms = w / 96f
            when (theme) {
                NoteTheme.PLAIN -> {
                    drawLine(
                        color = if (isDarkTheme) Color.White.copy(alpha = 0.24f) else Color(0xFF1E1A24).copy(alpha = 0.18f),
                        start = Offset(w * 0.34f, h * 0.5f),
                        end = Offset(w * 0.66f, h * 0.5f),
                        strokeWidth = 2.dp.toPx()
                    )
                }
                NoteTheme.SUNBURST -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                if (isDarkTheme) Color(0xF5FFF3B0) else Color(0xF5FFFFFF),
                                if (isDarkTheme) Color(0x88FBBF24) else Color(0x88FFE68C),
                                Color.Transparent
                            ),
                            center = Offset(76f * ms, 10f * ms),
                            radius = 18f * ms
                        ),
                        radius = 18f * ms,
                        center = Offset(76f * ms, 10f * ms)
                    )
                    drawCircle(
                        color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFFFF7CE),
                        radius = 6f * ms,
                        center = Offset(76f * ms, 10f * ms)
                    )
                    // Turquoise lagoon strip + wet/dry sand
                    drawRect(
                        color = if (isDarkTheme) Color(0xFF1F5878) else Color(0xFF28B5D1),
                        topLeft = Offset(0f, h * 0.62f),
                        size = Size(w, h * 0.16f)
                    )
                    drawRoundRect(
                        color = if (isDarkTheme) Color(0x8CFCD34D) else Color(0xB8FFF9DB),
                        topLeft = Offset(68f * ms, h * 0.66f),
                        size = Size(16f * ms, 1.4f * ms),
                        cornerRadius = CornerRadius(1f * ms, 1f * ms)
                    )
                    val dune = Path().apply {
                        moveTo(0f, h * 0.74f)
                        quadraticBezierTo(w * 0.28f, h * 0.64f, w * 0.56f, h * 0.73f)
                        quadraticBezierTo(w * 0.80f, h * 0.79f, w, h * 0.70f)
                        lineTo(w, h); lineTo(0f, h); close()
                    }
                    drawPath(dune, if (isDarkTheme) Color(0xFF694730) else Color(0xFFF8DCA5))
                    val foam = Path().apply {
                        moveTo(0f, h * 0.74f)
                        quadraticBezierTo(w * 0.28f, h * 0.64f, w * 0.56f, h * 0.73f)
                        quadraticBezierTo(w * 0.80f, h * 0.79f, w, h * 0.70f)
                    }
                    drawPath(foam, Color.White.copy(alpha = if (isDarkTheme) 0.35f else 0.72f), style = Stroke(width = 1.2f * ms))
                    drawBeachUmbrella(
                        x = 24f * ms,
                        baseY = h * 0.72f,
                        scaleFactor = ms * 0.22f,
                        stripeColor = Color(0xFFE8534E),
                        poleColor = if (isDarkTheme) Color(0xFFD7B99B) else Color(0xFF85583B),
                        shadowColor = Color.Transparent,
                        tiltDeg = 8f
                    )
                    drawLifeguardTower(
                        x = 65f * ms,
                        y = h * 0.44f,
                        scaleFactor = ms * 0.19f,
                        isDark = isDarkTheme
                    )
                }
                NoteTheme.OCEAN -> {
                    // Left crescent moon in Dark mode, wispy streak in Light mode (NO top-right sun)
                    if (isDarkTheme) {
                        drawCircle(Color(0xEBE0F2FE), radius = 3.8f * ms, center = Offset(16f * ms, 9f * ms))
                        drawCircle(Color(0xFF07192C), radius = 3.2f * ms, center = Offset(17.5f * ms, 8f * ms))
                    } else {
                        drawPath(
                            Path().apply { moveTo(2f * ms, 11f * ms); quadraticBezierTo(24f * ms, 7f * ms, 46f * ms, 11f * ms) },
                            Color.White.copy(alpha = 0.62f),
                            style = Stroke(width = 1.6f * ms, cap = StrokeCap.Round)
                        )
                    }
                    drawFluffyCloud(70f * ms, 13f * ms, ms * 0.18f, if (isDarkTheme) Color(0x8858819C) else Color.White)
                    // Left headland + miniature striped lighthouse
                    drawPath(
                        Path().apply {
                            moveTo(0f, h * 0.56f); lineTo(0f, h * 0.42f)
                            quadraticBezierTo(w * 0.16f, h * 0.38f, w * 0.28f, h * 0.54f)
                            lineTo(0f, h * 0.56f); close()
                        },
                        if (isDarkTheme) Color(0xFF0E2538) else Color(0xFF5D9AB2)
                    )
                    drawPath(
                        Path().apply {
                            moveTo(15f * ms, h * 0.44f); lineTo(16f * ms, h * 0.24f)
                            lineTo(18f * ms, h * 0.24f); lineTo(19f * ms, h * 0.44f); close()
                        },
                        if (isDarkTheme) Color(0xFFCBD5E1) else Color(0xFFFFFDF8)
                    )
                    drawRect(Color(0xFFDC4C46), Offset(15.6f * ms, h * 0.30f), Size(2.8f * ms, h * 0.06f))
                    // Distant tiny sailboat
                    drawPath(
                        Path().apply { moveTo(64f * ms, h * 0.54f); lineTo(64f * ms, h * 0.36f); lineTo(70f * ms, h * 0.52f); close() },
                        if (isDarkTheme) Color(0xFFCBD5E1) else Color(0xFFFFF9F0)
                    )
                    drawPath(
                        Path().apply { moveTo(60f * ms, h * 0.54f); lineTo(71f * ms, h * 0.54f); lineTo(69f * ms, h * 0.58f); lineTo(62f * ms, h * 0.58f); close() },
                        if (isDarkTheme) Color(0xFF1E3A52) else Color(0xFF335C75)
                    )
                    val w1 = Path().apply {
                        moveTo(0f, h * 0.57f)
                        cubicTo(w * 0.18f, h * 0.44f, w * 0.35f, h * 0.67f, w * 0.54f, h * 0.54f)
                        cubicTo(w * 0.72f, h * 0.42f, w * 0.87f, h * 0.62f, w, h * 0.54f)
                        lineTo(w, h); lineTo(0f, h); close()
                    }
                    drawPath(
                        w1,
                        brush = Brush.verticalGradient(
                            colors = if (isDarkTheme) listOf(Color(0xFF1A5373), Color(0xFF0F3853)) else listOf(Color(0xFF73C9E8), Color(0xFF40A6D4)),
                            startY = h * 0.44f,
                            endY = h
                        )
                    )
                    drawPath(
                        Path().apply { moveTo(w * 0.10f, h * 0.53f); quadraticBezierTo(w * 0.20f, h * 0.46f, w * 0.31f, h * 0.54f) },
                        Color.White.copy(alpha = if (isDarkTheme) 0.34f else 0.66f),
                        style = Stroke(width = 1.0f * ms, cap = StrokeCap.Round)
                    )
                    val w2 = Path().apply {
                        moveTo(0f, h * 0.72f)
                        cubicTo(w * 0.24f, h * 0.58f, w * 0.46f, h * 0.82f, w * 0.72f, h * 0.68f)
                        cubicTo(w * 0.86f, h * 0.62f, w * 0.94f, h * 0.72f, w, h * 0.69f)
                        lineTo(w, h); lineTo(0f, h); close()
                    }
                    drawPath(
                        w2,
                        brush = Brush.verticalGradient(
                            colors = if (isDarkTheme) listOf(Color(0xFF134260), Color(0xFF0B2D45)) else listOf(Color(0xFF3DA4D2), Color(0xFF1E7CB8)),
                            startY = h * 0.60f,
                            endY = h
                        )
                    )
                    val w3 = Path().apply {
                        moveTo(0f, h * 0.86f)
                        cubicTo(w * 0.28f, h * 0.75f, w * 0.55f, h * 0.92f, w, h * 0.81f)
                        lineTo(w, h); lineTo(0f, h); close()
                    }
                    drawPath(w3, if (isDarkTheme) Color(0xFF041422) else Color(0xFF093D6B))
                }
                NoteTheme.BLOSSOM -> {
                    val bark = if (isDarkTheme) Color(0xFF703E4E) else Color(0xFF7A4C55)
                    val branch = Path().apply { moveTo(-2f * ms, 16f * ms); quadraticBezierTo(22f * ms, 10f * ms, 46f * ms, 4f * ms) }
                    val twig = Path().apply { moveTo(18f * ms, 11f * ms); quadraticBezierTo(26f * ms, 17f * ms, 34f * ms, 19f * ms) }
                    drawPath(branch, bark, style = Stroke(width = 2.2f * ms, cap = StrokeCap.Round))
                    drawPath(twig, bark, style = Stroke(width = 1.3f * ms, cap = StrokeCap.Round))
                    drawSakuraFlower(16f * ms, 12f * ms, 7f * ms, if (isDarkTheme) Color(0xFFFFA3CB) else Color.White, Color(0xFFF59E0B), 12f)
                    drawSakuraFlower(34f * ms, 7f * ms, 5.8f * ms, if (isDarkTheme) Color(0xFFFF7FB7) else Color(0xFFFFD1E4), Color(0xFFE11D48), -18f)
                    drawSakuraFlower(34f * ms, 20f * ms, 5f * ms, if (isDarkTheme) Color(0xFFFFB8D6) else Color.White, Color(0xFFF59E0B), 28f)
                    drawSakuraFlower(77f * ms, 28f * ms, 6.5f * ms, if (isDarkTheme) Color(0xFFFF8EC0) else Color(0xFFFFBCD8), Color(0xFFE11D48), 6f)
                    drawSakuraPetal(58f * ms, 13f * ms, 0.22f * ms, 32f, if (isDarkTheme) Color(0xFFFFB3D6) else Color(0xFFFF9AC6))
                    drawSakuraPetal(14f * ms, 32f * ms, 0.20f * ms, -25f, if (isDarkTheme) Color(0xFFFFA3CB) else Color.White)
                    drawSakuraPetal(50f * ms, 31f * ms, 0.18f * ms, 48f, if (isDarkTheme) Color(0xFFFF8EC0) else Color(0xFFFF9AC6))
                }
                NoteTheme.MEADOW -> {
                    // Stars in Dark mode or wispy sky cloud in Light mode (NO top-right sun)
                    if (isDarkTheme) {
                        drawCircle(Color(0xCCE2E8F0), radius = 1.0f * ms, center = Offset(22f * ms, 8f * ms))
                        drawCircle(Color(0xB8E2E8F0), radius = 0.9f * ms, center = Offset(58f * ms, 7f * ms))
                        drawCircle(Color(0xA6E2E8F0), radius = 0.8f * ms, center = Offset(78f * ms, 11f * ms))
                    } else {
                        drawFluffyCloud(70f * ms, 9f * ms, ms * 0.16f, Color.White.copy(alpha = 0.80f))
                    }
                    val farMtn = Path().apply {
                        moveTo(0f, h * 0.52f)
                        lineTo(w * 0.18f, h * 0.24f)
                        lineTo(w * 0.34f, h * 0.44f)
                        lineTo(w * 0.50f, h * 0.20f)
                        lineTo(w * 0.68f, h * 0.46f)
                        lineTo(w * 0.84f, h * 0.26f)
                        lineTo(w, h * 0.38f)
                        lineTo(w, h); lineTo(0f, h); close()
                    }
                    drawPath(farMtn, if (isDarkTheme) Color(0xFF25394F) else Color(0xFF9EC2CE))
                    val snowCol = (if (isDarkTheme) Color(0xFF47657A) else Color(0xFFEEF8F9)).copy(alpha = if (isDarkTheme) 0.45f else 0.80f)
                    drawPath(Path().apply { moveTo(w * 0.18f, h * 0.24f); lineTo(w * 0.23f, h * 0.32f); lineTo(w * 0.13f, h * 0.32f); close() }, snowCol)
                    drawPath(Path().apply { moveTo(w * 0.50f, h * 0.20f); lineTo(w * 0.56f, h * 0.30f); lineTo(w * 0.44f, h * 0.30f); close() }, snowCol)
                    val mtn = Path().apply {
                        moveTo(0f, h * 0.60f)
                        lineTo(w * 0.146f, h * 0.38f)
                        lineTo(w * 0.271f, h * 0.50f)
                        lineTo(w * 0.417f, h * 0.33f)
                        lineTo(w * 0.573f, h * 0.52f)
                        lineTo(w * 0.729f, h * 0.35f)
                        lineTo(w * 0.875f, h * 0.50f)
                        lineTo(w, h * 0.40f)
                        lineTo(w, h); lineTo(0f, h); close()
                    }
                    drawPath(mtn, if (isDarkTheme) Color(0xFF1F3B42) else Color(0xFF7BA8A5))
                    val fh = Path().apply {
                        moveTo(0f, h * 0.667f)
                        quadraticBezierTo(w * 0.229f, h * 0.476f, w * 0.458f, h * 0.643f)
                        quadraticBezierTo(w * 0.729f, h * 0.786f, w, h * 0.548f)
                        lineTo(w, h); lineTo(0f, h); close()
                    }
                    drawPath(fh, if (isDarkTheme) Color(0xFF163D30) else Color(0xFF7BC486))
                    drawPineTree(18f * ms, h * 0.595f, ms * 0.18f, if (isDarkTheme) Color(0xFF0B241B) else Color(0xFF1F693E), Color(0xFF4E342E))
                    drawPineTree(78f * ms, h * 0.571f, ms * 0.18f, if (isDarkTheme) Color(0xFF0B241B) else Color(0xFF1F693E), Color(0xFF4E342E))

                    val fgHill = Path().apply {
                        moveTo(0f, h * 0.762f)
                        quadraticBezierTo(w * 0.312f, h * 0.571f, w * 0.646f, h * 0.786f)
                        quadraticBezierTo(w * 0.823f, h * 0.833f, w, h * 0.690f)
                        lineTo(w, h); lineTo(0f, h); close()
                    }
                    drawPath(fgHill, if (isDarkTheme) Color(0xFF0D251C) else Color(0xFF389050))

                    val trail = Path().apply {
                        moveTo(w * 0.469f, h * 0.500f)
                        cubicTo(w * 0.474f, h * 0.571f, w * 0.510f, h * 0.619f, w * 0.510f, h * 0.690f)
                        cubicTo(w * 0.510f, h * 0.786f, w * 0.417f, h * 0.857f, w * 0.344f, h)
                        lineTo(w * 0.594f, h)
                        cubicTo(w * 0.562f, h * 0.857f, w * 0.542f, h * 0.762f, w * 0.521f, h * 0.667f)
                        cubicTo(w * 0.510f, h * 0.607f, w * 0.495f, h * 0.560f, w * 0.484f, h * 0.519f)
                        close()
                    }
                    drawPath(trail, if (isDarkTheme) Color(0xFF5C4432) else Color(0xFFDFBE8E))

                    val shadowCol = if (isDarkTheme) Color(0x8F040C09) else Color(0x57144222)
                    drawPineTree(13f * ms, h * 0.881f, ms * 0.25f, if (isDarkTheme) Color(0xFF071912) else Color(0xFF185C35), Color(0xFF4E342E), null, shadowCol)
                    drawPineTree(25f * ms, h * 0.905f, ms * 0.19f, if (isDarkTheme) Color(0xFF0A2219) else Color(0xFF207041), Color(0xFF4E342E))
                    drawPineTree(80f * ms, h * 0.857f, ms * 0.25f, if (isDarkTheme) Color(0xFF071912) else Color(0xFF185C35), Color(0xFF4E342E), null, shadowCol)
                    drawPineTree(68f * ms, h * 0.905f, ms * 0.19f, if (isDarkTheme) Color(0xFF0A2219) else Color(0xFF207041), Color(0xFF4E342E))

                    val bank = Path().apply {
                        moveTo(0f, h * 0.917f)
                        quadraticBezierTo(w * 0.250f, h * 0.881f, w * 0.500f, h * 0.929f)
                        quadraticBezierTo(w * 0.750f, h * 0.952f, w, h * 0.905f)
                        lineTo(w, h); lineTo(0f, h); close()
                    }
                    drawPath(bank, if (isDarkTheme) Color(0xFF3E2B1E) else Color(0xFFA97845))
                }
                NoteTheme.AURORA -> {
                    val gRibbon = Path().apply {
                        moveTo(-4f * ms, h * 0.66f)
                        quadraticBezierTo(20f * ms, h * 0.24f, 46f * ms, h * 0.52f)
                        quadraticBezierTo(72f * ms, h * 0.72f, 100f * ms, h * 0.24f)
                        lineTo(100f * ms, h * 0.66f)
                        quadraticBezierTo(68f * ms, h * 0.76f, 42f * ms, h * 0.60f)
                        lineTo(-4f * ms, h * 0.81f); close()
                    }
                    drawPath(
                        gRibbon,
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0x9906B6D4), Color(0xD900E676)),
                            startY = h * 0.15f,
                            endY = h * 0.80f
                        )
                    )
                    val vRibbon = Path().apply {
                        moveTo(-4f * ms, h * 0.43f)
                        quadraticBezierTo(28f * ms, h * 0.10f, 58f * ms, h * 0.43f)
                        quadraticBezierTo(78f * ms, h * 0.58f, 100f * ms, h * 0.10f)
                        lineTo(100f * ms, h * 0.43f)
                        quadraticBezierTo(64f * ms, h * 0.62f, 32f * ms, h * 0.38f)
                        lineTo(-4f * ms, h * 0.62f); close()
                    }
                    drawPath(
                        vRibbon,
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0x9EEC4899), Color(0x9E8B5CF6)),
                            startY = 0f,
                            endY = h * 0.60f
                        )
                    )
                    drawSparkleStar(18f * ms, 8f * ms, 2.6f * ms, Color.White)
                    drawSparkleStar(74f * ms, 9f * ms, 2.2f * ms, Color(0xFFE0F2FE))
                    drawCircle(Color.White, 1.0f * ms, Offset(38f * ms, 6f * ms))
                    drawCircle(Color.White, 0.9f * ms, Offset(54f * ms, 11f * ms))
                    drawCircle(Color.White, 0.9f * ms, Offset(84f * ms, 16f * ms))
                    val mtn = Path().apply {
                        moveTo(0f, h * 0.86f)
                        lineTo(14f * ms, h * 0.71f)
                        lineTo(28f * ms, h * 0.86f)
                        lineTo(46f * ms, h * 0.69f)
                        lineTo(64f * ms, h * 0.86f)
                        lineTo(82f * ms, h * 0.67f)
                        lineTo(w, h * 0.83f)
                        lineTo(w, h); lineTo(0f, h); close()
                    }
                    drawPath(mtn, if (isDarkTheme) Color(0xFF040B18) else Color(0xFF0F2A3A))
                }
            }
        }
        if (isActive && !isDisabled) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(8.5.dp)
                )
            }
        }
    }
}


private fun templateIconFor(id: String): ImageVector = when (id) {
    "journal" -> Icons.Default.MenuBook
    "meeting" -> Icons.Default.Groups
    "todo" -> Icons.Default.CheckBox
    "study" -> Icons.Default.School
    "weekly" -> Icons.Default.CalendarMonth
    "project" -> Icons.Default.EditNote
    else -> Icons.Default.Description
}

@Composable
fun NoteTemplatesDialog(
    hasExistingContent: Boolean,
    isDarkTheme: Boolean,
    accentColor: Color,
    onApply: (NoteTemplate, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var pendingTemplate by remember { mutableStateOf<NoteTemplate?>(null) }

    val cardBg = if (isDarkTheme) Color(0xFF1C1921) else Color.White
    val cardBorder = if (isDarkTheme) Color.White.copy(alpha = 0.12f) else Color(0xFF1E1A24).copy(alpha = 0.10f)
    val tileBg = if (isDarkTheme) Color(0xFF24202B) else Color(0xFFF8F7FA)
    val tileBorder = if (isDarkTheme) Color.White.copy(alpha = 0.08f) else Color(0xFF1E1A24).copy(alpha = 0.07f)
    val titleColor = if (isDarkTheme) Color(0xFFF5EFFB) else Color(0xFF1E1A24)
    val mutedColor = if (isDarkTheme) Color(0xFFA196B4) else Color(0xFF6E677D)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = cardBg,
            border = BorderStroke(1.dp, cardBorder),
            shadowElevation = 18.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp)
                .heightIn(max = 580.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Note Templates",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = titleColor
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Start fast with a ready-made structure",
                            fontSize = 12.sp,
                            color = mutedColor
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close templates",
                            tint = mutedColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AURORA_NOTE_TEMPLATES.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { tpl ->
                                val isPending = pendingTemplate?.id == tpl.id
                                val activeBg = if (isDarkTheme) Color(0xFF2B1E3E) else Color(0xFFF4EBFF)
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(15.dp))
                                        .background(if (isPending) activeBg else tileBg)
                                        .border(
                                            width = if (isPending) 1.4.dp else 0.85.dp,
                                            color = if (isPending) accentColor.copy(alpha = 0.8f) else tileBorder,
                                            shape = RoundedCornerShape(15.dp)
                                        )
                                        .clickable {
                                            if (hasExistingContent) {
                                                pendingTemplate = tpl
                                            } else {
                                                onApply(tpl, true)
                                            }
                                        }
                                        .padding(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(if (isDarkTheme) Color(0xFF1B1524) else Color.White)
                                                .border(0.7.dp, tileBorder, RoundedCornerShape(9.dp))
                                        ) {
                                            Icon(
                                                imageVector = templateIconFor(tpl.id),
                                                contentDescription = null,
                                                tint = accentColor,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                        Text(
                                            text = tpl.category.uppercase(),
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = mutedColor
                                        )
                                    }

                                    Column {
                                        Text(
                                            text = tpl.label,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = titleColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = tpl.subtitle,
                                            fontSize = 11.sp,
                                            color = mutedColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        tpl.lines
                                            .filter { it.kind != NoteTemplateLineKind.BLANK }
                                            .take(3)
                                            .forEach { line ->
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    when (line.kind) {
                                                        NoteTemplateLineKind.CHECKBOX -> Box(
                                                            modifier = Modifier
                                                                .size(7.dp)
                                                                .border(0.9.dp, accentColor.copy(alpha = 0.7f), RoundedCornerShape(2.dp))
                                                        )
                                                        NoteTemplateLineKind.BULLET -> Box(
                                                            modifier = Modifier
                                                                .size(4.5.dp)
                                                                .clip(CircleShape)
                                                                .background(accentColor.copy(alpha = 0.7f))
                                                        )
                                                        NoteTemplateLineKind.NUMBERED -> Text(
                                                            text = "${line.num}.",
                                                            fontSize = 8.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = accentColor.copy(alpha = 0.85f)
                                                        )
                                                        else -> Unit
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .height(3.dp)
                                                            .fillMaxWidth(if (line.kind == NoteTemplateLineKind.HEADING) 0.65f else 0.82f)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (line.kind == NoteTemplateLineKind.HEADING) {
                                                                    titleColor.copy(alpha = 0.36f)
                                                                } else {
                                                                    titleColor.copy(alpha = 0.16f)
                                                                }
                                                            )
                                                    )
                                                }
                                            }
                                    }
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                val selectedTpl = pendingTemplate
                if (selectedTpl != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isDarkTheme) Color(0xFF2B1E3E) else Color(0xFFF4EBFF))
                            .border(
                                0.9.dp,
                                accentColor.copy(alpha = 0.35f),
                                RoundedCornerShape(14.dp)
                            )
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Add ${selectedTpl.label} to this note?",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isDarkTheme) Color(0xFFEFE4FF) else Color(0xFF2A1B42)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isDarkTheme) Color(0xFF1C1921) else Color.White)
                                    .border(0.8.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                    .clickable { onApply(selectedTpl, false) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "Append below",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accentColor
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(AuroraRoyalViolet)
                                    .clickable { onApply(selectedTpl, true) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "Replace note",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
