package com.aurora.notes.util

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.aurora.notes.ui.theme.NoteTheme

/**
 * Pure android.graphics.Canvas renderer for all 5 illustrated Aurora Notes themes.
 * Reused directly by both Compose NoteCard previews (via drawIntoCanvas/nativeCanvas)
 * and off-main-thread NoteShareHelper PNG exports so cards and exported images stay identical.
 *
 * Sky elements anchor cleanly to [rect.top] and horizon/foreground scenery anchors to [rect.bottom]
 * so both short preview cards and tall exported notes display the entire scene without cropping.
 */
object NoteThemeCanvasRenderer {

    private fun argb(hex: Long): Int = hex.toInt()

    fun drawThemeOnCanvas(
        canvas: Canvas,
        rect: RectF,
        theme: NoteTheme,
        isDark: Boolean
    ) {
        if (theme == NoteTheme.PLAIN) return
        val w = rect.width()
        val h = rect.height()
        if (w <= 1f || h <= 1f) return

        val s = w / 800f
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        canvas.save()
        canvas.translate(rect.left, rect.top)
        canvas.clipRect(0f, 0f, w, h)

        val bgColors = when (theme) {
            NoteTheme.PLAIN -> intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT)
            NoteTheme.SUNBURST -> if (isDark) {
                intArrayOf(argb(0xFF1A173B), argb(0xFF5D2C55), argb(0xFFB85A42), argb(0xFF4A2B22))
            } else {
                intArrayOf(argb(0xFF7AD7F7), argb(0xFFC8F1FF), argb(0xFFFFF4CF), argb(0xFFFFDFB0))
            }
            NoteTheme.OCEAN -> if (isDark) {
                intArrayOf(argb(0xFF051120), argb(0xFF0B243B), argb(0xFF123750), argb(0xFF061B2B))
            } else {
                intArrayOf(argb(0xFF83CBEB), argb(0xFFC6EBFA), argb(0xFFEAF9FF), argb(0xFFC7EBF7))
            }
            NoteTheme.BLOSSOM -> if (isDark) {
                intArrayOf(argb(0xFF2C1222), argb(0xFF3E1A30), argb(0xFF2D1526))
            } else {
                intArrayOf(argb(0xFFFFD6E8), argb(0xFFFFF2F7), argb(0xFFFFE0ED), argb(0xFFFFD0E3))
            }
            NoteTheme.MEADOW -> if (isDark) {
                intArrayOf(argb(0xFF0D182C), argb(0xFF172A3D), argb(0xFF132B27), argb(0xFF0A1A15))
            } else {
                intArrayOf(argb(0xFF9ED9EC), argb(0xFFD9F3EA), argb(0xFFEEF9E2), argb(0xFFCAE7BF))
            }
            NoteTheme.AURORA -> if (isDark) {
                intArrayOf(argb(0xFF060D21), argb(0xFF0A1B33), argb(0xFF082330), argb(0xFF071422))
            } else {
                intArrayOf(argb(0xFFC7DCFF), argb(0xFFDFFAF1), argb(0xFFE8F0FF), argb(0xFFC9ECE8))
            }
        }
        fillPaint.shader = LinearGradient(0f, 0f, 0f, h, bgColors, null, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        fillPaint.shader = null

        val bottomOffsetY = h - 1100f * s

        when (theme) {
            NoteTheme.PLAIN -> Unit
            NoteTheme.SUNBURST -> drawSunburst(canvas, s, bottomOffsetY, isDark, fillPaint, strokePaint)
            NoteTheme.OCEAN -> drawOcean(canvas, s, bottomOffsetY, isDark, fillPaint, strokePaint)
            NoteTheme.BLOSSOM -> drawBlossom(canvas, s, bottomOffsetY, isDark, fillPaint, strokePaint)
            NoteTheme.MEADOW -> drawMeadow(canvas, s, bottomOffsetY, isDark, fillPaint, strokePaint)
            NoteTheme.AURORA -> drawAurora(canvas, s, bottomOffsetY, isDark, fillPaint)
        }

        // Subtle readability veil matching Web so preview/export text stays crisp
        fillPaint.shader = LinearGradient(
            0f,
            0f,
            0f,
            h,
            if (isDark) {
                intArrayOf(argb(0x2E060810), argb(0x52060810), argb(0x29060810))
            } else {
                intArrayOf(argb(0x36FFFFFF), argb(0x57FFFFFF), argb(0x24FFFFFF))
            },
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        fillPaint.shader = null

        canvas.restore()
    }

    private fun drawFluffyCloud(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        scale: Float,
        fill: Int,
        shadowFill: Int,
        alpha: Int,
        paint: Paint
    ) {
        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(scale, scale)
        paint.color = shadowFill
        paint.alpha = (alpha * 0.42f).toInt().coerceIn(0, 255)
        val baseShadow = Path().apply {
            moveTo(-46f, 12f)
            cubicTo(-46f, 20f, -26f, 21f, 0f, 21f)
            cubicTo(28f, 21f, 48f, 19f, 50f, 12f)
            cubicTo(48f, 16f, 24f, 17f, 0f, 17f)
            cubicTo(-24f, 17f, -44f, 16f, -46f, 12f)
            close()
        }
        canvas.drawPath(baseShadow, paint)

        paint.color = fill
        paint.alpha = alpha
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
        canvas.drawPath(cloudBody, paint)
        paint.alpha = 255
        canvas.restore()
    }

    private fun drawSakuraFlower(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        petalFill: Int,
        centerFill: Int,
        rotationDeg: Float,
        paint: Paint
    ) {
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(rotationDeg)
        paint.color = petalFill
        paint.alpha = 255
        val rx = r * 0.34f
        val ry = r * 0.52f
        val cyPetal = -r * 0.56f
        for (i in 0 until 5) {
            canvas.save()
            canvas.rotate(i * 72f)
            canvas.drawOval(RectF(-rx, cyPetal - ry, rx, cyPetal + ry), paint)
            canvas.restore()
        }
        paint.color = centerFill
        canvas.drawCircle(0f, 0f, r * 0.22f, paint)
        canvas.restore()
    }

    private fun drawSakuraPetal(
        canvas: Canvas,
        x: Float,
        y: Float,
        scale: Float,
        rotationDeg: Float,
        fill: Int,
        alpha: Int,
        paint: Paint
    ) {
        val path = Path().apply {
            moveTo(0f, 0f)
            cubicTo(5f, -8f, 14f, -6f, 14f, 2f)
            cubicTo(14f, 9f, 6f, 12f, 0f, 16f)
            cubicTo(-6f, 12f, -14f, 9f, -14f, 2f)
            cubicTo(-14f, -6f, -5f, -8f, 0f, 0f)
            close()
        }
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(rotationDeg)
        canvas.scale(scale, scale)
        paint.color = fill
        paint.alpha = alpha
        canvas.drawPath(path, paint)
        paint.alpha = 255
        canvas.restore()
    }

    private fun drawPineTree(
        canvas: Canvas,
        x: Float,
        baseY: Float,
        scale: Float,
        fill: Int,
        trunkFill: Int,
        highlightFill: Int?,
        paint: Paint,
        groundShadowFill: Int? = null
    ) {
        canvas.save()
        canvas.translate(x, baseY)
        canvas.scale(scale, scale)
        if (groundShadowFill != null) {
            paint.color = groundShadowFill
            canvas.drawOval(RectF(-19f, -2f, 19f, 8f), paint)
        }
        paint.color = trunkFill
        paint.alpha = 255
        canvas.drawRoundRect(RectF(-3.5f, -16f, 3.5f, 3f), 1.5f, 1.5f, paint)
        if (groundShadowFill != null) {
            paint.color = fill
            paint.alpha = 235
            canvas.drawPath(Path().apply {
                moveTo(-9f, 3f); quadTo(-4f, -2.5f, 0f, 1f); quadTo(4f, -2.5f, 9f, 3f)
                quadTo(0f, 4.8f, -9f, 3f); close()
            }, paint)
            paint.alpha = 255
        }

        val t1 = Path().apply { moveTo(0f, -84f); lineTo(-20f, -46f); lineTo(20f, -46f); close() }
        val t2 = Path().apply { moveTo(0f, -64f); lineTo(-26f, -24f); lineTo(26f, -24f); close() }
        val t3 = Path().apply { moveTo(0f, -42f); lineTo(-31f, -8f); lineTo(31f, -8f); close() }
        paint.color = fill
        canvas.drawPath(t1, paint)
        canvas.drawPath(t2, paint)
        canvas.drawPath(t3, paint)

        if (highlightFill != null) {
            paint.color = highlightFill
            paint.alpha = 88
            canvas.drawPath(Path().apply { moveTo(0f, -84f); lineTo(0f, -46f); lineTo(20f, -46f); close() }, paint)
            paint.alpha = 72
            canvas.drawPath(Path().apply { moveTo(0f, -64f); lineTo(0f, -24f); lineTo(26f, -24f); close() }, paint)
            paint.alpha = 60
            canvas.drawPath(Path().apply { moveTo(0f, -42f); lineTo(0f, -8f); lineTo(31f, -8f); close() }, paint)
            paint.alpha = 255
        }
        canvas.restore()
    }

    private fun drawSparkleStar(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        fill: Int,
        alpha: Int,
        paint: Paint
    ) {
        val p = r * 0.14f
        val path = Path().apply {
            moveTo(cx, cy - r)
            quadTo(cx + p, cy - p, cx + r, cy)
            quadTo(cx + p, cy + p, cx, cy + r)
            quadTo(cx - p, cy + p, cx - r, cy)
            quadTo(cx - p, cy - p, cx, cy - r)
            close()
        }
        paint.color = fill
        paint.alpha = alpha
        canvas.drawPath(path, paint)
        paint.alpha = 255
    }

    private fun drawSunburst(
        canvas: Canvas,
        s: Float,
        bottomOffsetY: Float,
        isDark: Boolean,
        fillPaint: Paint,
        strokePaint: Paint
    ) {
        // Top golden-hour sky anchored to y = 0
        canvas.save()
        canvas.scale(s, s)
        fillPaint.shader = RadialGradient(
            672f,
            112f,
            240f,
            intArrayOf(
                if (isDark) argb(0xF5FFF3B0) else argb(0xF5FFFFFF),
                if (isDark) argb(0x9EFBBF24) else argb(0x9EFFE88A),
                if (isDark) argb(0x38F97316) else argb(0x38FFC478),
                if (isDark) argb(0x00C2410C) else argb(0x00FFD8A8)
            ),
            floatArrayOf(0f, 0.28f, 0.62f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(672f, 112f, 240f, fillPaint)
        fillPaint.shader = null
        fillPaint.color = if (isDark) argb(0x42FBBF24) else argb(0x42FFE68C)
        canvas.drawCircle(672f, 112f, 88f, fillPaint)
        fillPaint.color = if (isDark) argb(0xFFFDE68A) else argb(0xFFFFF7CE)
        canvas.drawCircle(672f, 112f, 46f, fillPaint)

        drawFluffyCloud(
            canvas, 165f, 118f, 1.35f,
            if (isDark) argb(0xFFE8A598) else argb(0xFFFFFDF8),
            if (isDark) argb(0xFF5C3048) else argb(0xFFB5E4F7),
            if (isDark) 107 else 224, fillPaint
        )
        drawFluffyCloud(
            canvas, 430f, 162f, 0.86f,
            if (isDark) argb(0xFFD48A82) else Color.WHITE,
            if (isDark) argb(0xFF512B42) else argb(0xFFC8EDFA),
            if (isDark) 77 else 184, fillPaint
        )
        drawFluffyCloud(
            canvas, 620f, 198f, 0.58f,
            if (isDark) argb(0xFFF5B895) else argb(0xFFFFF6E0),
            if (isDark) argb(0xFF783B48) else argb(0xFFFDE2B8),
            if (isDark) 71 else 158, fillPaint
        )

        strokePaint.color = if (isDark) argb(0x75FDE68A) else argb(0x704C7A96)
        strokePaint.strokeWidth = 2.2f
        canvas.drawPath(Path().apply {
            moveTo(510f, 108f); quadTo(521f, 98f, 532f, 108f); quadTo(543f, 98f, 554f, 108f)
        }, strokePaint)
        canvas.drawPath(Path().apply {
            moveTo(562f, 136f); quadTo(569f, 129f, 576f, 136f); quadTo(583f, 129f, 590f, 136f)
        }, strokePaint)
        canvas.drawPath(Path().apply {
            moveTo(472f, 138f); quadTo(478f, 133f, 484f, 138f); quadTo(490f, 133f, 496f, 138f)
        }, strokePaint)
        canvas.restore()

        // Bottom coastal headland + lagoon + wet/dry sand + dune grass + umbrellas + tower
        canvas.save()
        canvas.translate(0f, bottomOffsetY)
        canvas.scale(s, s)

        // Distant headland silhouette
        fillPaint.color = if (isDark) argb(0x94322949) else argb(0x948FC9DC)
        canvas.drawPath(Path().apply {
            moveTo(0f, 912f); quadTo(95f, 876f, 215f, 896f); quadTo(310f, 912f, 365f, 918f)
            lineTo(0f, 918f); close()
        }, fillPaint)

        // Turquoise lagoon gradient
        fillPaint.shader = LinearGradient(
            0f, 902f, 0f, 974f,
            intArrayOf(
                if (isDark) argb(0xFF1C4D6E) else argb(0xFF1BAAC7),
                if (isDark) argb(0xFF2D6B84) else argb(0xFF4CC8DC),
                if (isDark) argb(0xFF1D5068) else argb(0xFF7CE1E8)
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 902f, 800f, 974f, fillPaint)
        fillPaint.shader = null

        // Golden sun-path reflection bars on lagoon
        fillPaint.color = if (isDark) argb(0xFFFCD34D) else argb(0xFFFFF9DB)
        fillPaint.alpha = if (isDark) 140 else 184
        canvas.drawRoundRect(RectF(618f, 910f, 714f, 913.5f), 2f, 2f, fillPaint)
        fillPaint.alpha = if (isDark) 112 else 147
        canvas.drawRoundRect(RectF(634f, 919f, 702f, 922f), 1.5f, 1.5f, fillPaint)
        fillPaint.alpha = if (isDark) 91 else 120
        canvas.drawRoundRect(RectF(606f, 928f, 720f, 931.5f), 2f, 2f, fillPaint)
        fillPaint.alpha = if (isDark) 77 else 101
        canvas.drawRoundRect(RectF(642f, 938f, 694f, 940.8f), 1.4f, 1.4f, fillPaint)
        fillPaint.alpha = 255

        // Wet sand & lacy white shoreline foam
        fillPaint.shader = LinearGradient(
            0f, 920f, 0f, 968f,
            if (isDark) argb(0xFF5C4030) else argb(0xFFDFB887),
            if (isDark) argb(0xFF473022) else argb(0xFFE9C590),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(Path().apply {
            moveTo(0f, 936f); quadTo(165f, 920f, 355f, 942f)
            quadTo(545f, 964f, 720f, 930f); lineTo(800f, 934f)
            lineTo(800f, 968f); lineTo(0f, 968f); close()
        }, fillPaint)
        fillPaint.shader = null

        strokePaint.color = Color.WHITE
        strokePaint.alpha = if (isDark) 87 else 199
        strokePaint.strokeWidth = 5.5f
        canvas.drawPath(Path().apply {
            moveTo(0f, 938f); quadTo(165f, 922f, 355f, 944f)
            quadTo(545f, 966f, 720f, 932f); lineTo(800f, 936f)
        }, strokePaint)
        strokePaint.alpha = if (isDark) 51 else 122
        strokePaint.strokeWidth = 2.5f
        canvas.drawPath(Path().apply {
            moveTo(0f, 945f); quadTo(170f, 930f, 365f, 950f)
            quadTo(555f, 970f, 735f, 939f)
        }, strokePaint)
        strokePaint.alpha = 255

        // Dry sand beach slope + foreground ridge
        fillPaint.shader = LinearGradient(
            0f, 930f, 0f, 1100f,
            if (isDark) argb(0xFF694730) else argb(0xFFF8DCA5),
            if (isDark) argb(0xFF3D2719) else argb(0xFFEAC07B),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(Path().apply {
            moveTo(0f, 972f); cubicTo(190f, 936f, 390f, 964f, 590f, 946f)
            cubicTo(690f, 937f, 752f, 930f, 800f, 938f)
            lineTo(800f, 1100f); lineTo(0f, 1100f); close()
        }, fillPaint)
        fillPaint.shader = null
        fillPaint.color = if (isDark) argb(0x854D3220) else argb(0x85F2CA83)
        canvas.drawPath(Path().apply {
            moveTo(0f, 1018f); cubicTo(220f, 982f, 470f, 1014f, 800f, 990f)
            lineTo(800f, 1100f); lineTo(0f, 1100f); close()
        }, fillPaint)

        // Coastal dune grass tufts
        strokePaint.color = if (isDark) argb(0xB83F624D) else argb(0xB85F9362)
        strokePaint.strokeWidth = 3f
        canvas.drawPath(Path().apply { moveTo(26f, 1052f); quadTo(18f, 1020f, 8f, 996f) }, strokePaint)
        canvas.drawPath(Path().apply { moveTo(30f, 1052f); quadTo(28f, 1012f, 34f, 988f) }, strokePaint)
        canvas.drawPath(Path().apply { moveTo(36f, 1052f); quadTo(48f, 1022f, 58f, 1004f) }, strokePaint)
        canvas.drawPath(Path().apply { moveTo(758f, 1034f); quadTo(750f, 1002f, 742f, 982f) }, strokePaint)
        canvas.drawPath(Path().apply { moveTo(764f, 1034f); quadTo(768f, 996f, 778f, 976f) }, strokePaint)
        canvas.drawPath(Path().apply { moveTo(770f, 1034f); quadTo(784f, 1008f, 794f, 992f) }, strokePaint)

        // Scalloped coral & teal umbrellas angled toward sun
        val poleColor = if (isDark) argb(0xFFD7B99B) else argb(0xFF85583B)
        val shadowColor = if (isDark) argb(0x57000000) else argb(0x388A5824)
        drawUmbrella(canvas, 132f, 958f, 1f, 11f, argb(0xFFE8534E), poleColor, shadowColor, fillPaint, strokePaint)
        drawUmbrella(canvas, 262f, 968f, 0.76f, -11f, argb(0xFF0FA3B1), poleColor, shadowColor, fillPaint, strokePaint)

        // Refined slatted wooden lifeguard tower
        drawLifeguardTower(canvas, 598f, 866f, isDark, fillPaint, strokePaint)
        canvas.restore()
    }

    private fun drawUmbrella(
        canvas: Canvas,
        x: Float,
        y: Float,
        scale: Float,
        tiltDeg: Float,
        stripeColor: Int,
        poleColor: Int,
        shadowColor: Int,
        fillPaint: Paint,
        strokePaint: Paint
    ) {
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(scale, scale)
        fillPaint.color = shadowColor
        canvas.drawOval(RectF(-60f, 32.5f, 28f, 47.5f), fillPaint)
        strokePaint.color = poleColor
        strokePaint.strokeWidth = 4.2f
        val poleStartX = if (tiltDeg > 0f) -2f else 2f
        val poleStartY = if (tiltDeg > 0f) 40f else 36f
        val poleEndX = if (tiltDeg > 0f) 10f else -8f
        val poleEndY = if (tiltDeg > 0f) -32f else -28f
        canvas.drawLine(poleStartX, poleStartY, poleEndX, poleEndY, strokePaint)
        canvas.save()
        canvas.rotate(tiltDeg, poleEndX, poleEndY + 6f)
        fillPaint.color = stripeColor
        fillPaint.alpha = 56
        canvas.drawPath(Path().apply {
            moveTo(-48f, -7f); quadTo(0f, -59f, 48f, -7f)
            quadTo(32f, -1f, 16f, -7f); quadTo(0f, -1f, -16f, -7f); quadTo(-32f, -1f, -48f, -7f); close()
        }, fillPaint)
        fillPaint.alpha = 255
        canvas.drawPath(Path().apply {
            moveTo(-48f, -10f); quadTo(0f, -60f, 48f, -10f)
            quadTo(32f, -5f, 16f, -10f); quadTo(0f, -5f, -16f, -10f); quadTo(-32f, -5f, -48f, -10f); close()
        }, fillPaint)
        fillPaint.color = argb(0xFFFFF8EC)
        canvas.drawPath(Path().apply {
            moveTo(-28f, -10f); quadTo(0f, -58f, 28f, -10f)
            quadTo(14f, -6f, 0f, -10f); quadTo(-14f, -6f, -28f, -10f); close()
        }, fillPaint)
        fillPaint.color = stripeColor
        canvas.drawPath(Path().apply {
            moveTo(-12f, -10f); quadTo(0f, -55f, 12f, -10f); quadTo(0f, -7f, -12f, -10f); close()
        }, fillPaint)
        fillPaint.color = argb(0xFFFFD166)
        canvas.drawCircle(0f, -38f, 2.8f, fillPaint)
        canvas.restore()
        canvas.restore()
    }

    private fun drawLifeguardTower(
        canvas: Canvas,
        x: Float,
        y: Float,
        isDark: Boolean,
        fillPaint: Paint,
        strokePaint: Paint
    ) {
        canvas.save()
        canvas.translate(x, y)
        fillPaint.color = if (isDark) argb(0x57000000) else argb(0x3D8A5824)
        canvas.drawOval(RectF(-28f, 125.5f, 92f, 142.5f), fillPaint)

        // Stilts & X-bracing
        strokePaint.color = if (isDark) argb(0xFFC7A27E) else argb(0xFF8E6239)
        strokePaint.strokeWidth = 5f
        canvas.drawLine(20f, 68f, 8f, 132f, strokePaint)
        canvas.drawLine(60f, 68f, 72f, 132f, strokePaint)
        strokePaint.strokeWidth = 3.6f
        strokePaint.alpha = 184
        canvas.drawLine(30f, 68f, 26f, 128f, strokePaint)
        canvas.drawLine(50f, 68f, 54f, 128f, strokePaint)
        strokePaint.alpha = 255
        strokePaint.strokeWidth = 3.4f
        canvas.drawLine(14f, 98f, 66f, 98f, strokePaint)
        strokePaint.strokeWidth = 2.6f
        strokePaint.alpha = 166
        canvas.drawLine(16f, 74f, 66f, 124f, strokePaint)
        canvas.drawLine(64f, 74f, 14f, 124f, strokePaint)
        strokePaint.alpha = 255

        // Slanted ladder
        strokePaint.color = if (isDark) argb(0xFFE0C09F) else argb(0xFFA87449)
        strokePaint.strokeWidth = 3.2f
        canvas.drawLine(8f, 74f, -16f, 132f, strokePaint)
        canvas.drawLine(20f, 74f, -4f, 132f, strokePaint)
        strokePaint.strokeWidth = 2.4f
        canvas.drawLine(2f, 90f, 14f, 90f, strokePaint)
        canvas.drawLine(-3f, 104f, 9f, 104f, strokePaint)
        canvas.drawLine(-8f, 118f, 4f, 118f, strokePaint)

        // Deck & railing
        fillPaint.color = if (isDark) argb(0xFFE6CCB2) else argb(0xFFD4A373)
        canvas.drawRoundRect(RectF(2f, 64f, 78f, 71f), 2f, 2f, fillPaint)
        strokePaint.color = if (isDark) argb(0xFFEFE0CF) else argb(0xFFFFF8EE)
        strokePaint.strokeWidth = 2.6f
        canvas.drawLine(4f, 49f, 76f, 49f, strokePaint)
        canvas.drawLine(8f, 49f, 8f, 64f, strokePaint)
        canvas.drawLine(72f, 49f, 72f, 64f, strokePaint)

        // Cabin, overhang shadow & lookout glass sheen
        fillPaint.color = if (isDark) argb(0xFFF3E8DB) else argb(0xFFFFFDF8)
        canvas.drawRoundRect(RectF(16f, 24f, 64f, 64f), 2f, 2f, fillPaint)
        fillPaint.color = if (isDark) argb(0x8CD9C3AE) else argb(0x8CEEDCC6)
        canvas.drawRect(16f, 24f, 64f, 31f, fillPaint)
        fillPaint.color = if (isDark) argb(0xFF2A2542) else argb(0xFF58BFE6)
        canvas.drawRoundRect(RectF(23f, 32f, 57f, 49f), 2f, 2f, fillPaint)
        fillPaint.color = argb(0x42FFFFFF)
        canvas.drawPath(Path().apply {
            moveTo(25f, 47f); lineTo(37f, 33f); lineTo(44f, 33f); lineTo(32f, 47f); close()
        }, fillPaint)
        strokePaint.color = argb(0xD9FFFFFF)
        strokePaint.strokeWidth = 1.8f
        canvas.drawLine(40f, 32f, 40f, 49f, strokePaint)

        // Life buoy ring
        strokePaint.color = argb(0xFFE0433E)
        strokePaint.strokeWidth = 3f
        canvas.drawCircle(62f, 54f, 7f, strokePaint)
        strokePaint.color = Color.WHITE
        strokePaint.pathEffect = DashPathEffect(floatArrayOf(4f, 6.5f), 0f)
        canvas.drawCircle(62f, 54f, 7f, strokePaint)
        strokePaint.pathEffect = null

        // Overhanging coral-red roof with shaded facet
        fillPaint.color = argb(0xFFE0433E)
        canvas.drawPath(Path().apply { moveTo(3f, 26f); lineTo(40f, 2f); lineTo(77f, 26f); close() }, fillPaint)
        fillPaint.color = argb(0x73C4312C)
        canvas.drawPath(Path().apply { moveTo(40f, 2f); lineTo(77f, 26f); lineTo(56f, 26f); close() }, fillPaint)
        fillPaint.color = argb(0xFFB22222)
        canvas.drawRoundRect(RectF(2f, 24f, 78f, 28f), 1.5f, 1.5f, fillPaint)

        // Flagpole & pennant
        strokePaint.color = if (isDark) argb(0xFFEFE0CF) else argb(0xFF7F5539)
        strokePaint.strokeWidth = 2.2f
        canvas.drawLine(40f, 2f, 40f, -18f, strokePaint)
        fillPaint.color = argb(0xFFF59E0B)
        canvas.drawPath(Path().apply {
            moveTo(40f, -17f); quadTo(52f, -15f, 62f, -11f); quadTo(50f, -8f, 40f, -5f); close()
        }, fillPaint)
        canvas.restore()
    }

    private fun drawOcean(
        canvas: Canvas,
        s: Float,
        bottomOffsetY: Float,
        isDark: Boolean,
        fillPaint: Paint,
        strokePaint: Paint
    ) {
        // Upper breezy sea haze (or left crescent moon + stars in Dark mode — NO top-right sun)
        canvas.save()
        canvas.scale(s, s)
        fillPaint.shader = RadialGradient(
            0f,
            0f,
            460f,
            intArrayOf(
                if (isDark) argb(0x3893C5FD) else argb(0x70FFFFFF),
                if (isDark) argb(0x1438BDF8) else argb(0x29E0F7FF),
                argb(0x00FFFFFF)
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, 460f, 320f, fillPaint)
        fillPaint.shader = null

        if (isDark) {
            fillPaint.shader = RadialGradient(
                132f,
                108f,
                96f,
                intArrayOf(argb(0x3893C5FD), argb(0x1438BDF8), argb(0x00FFFFFF)),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(132f, 108f, 96f, fillPaint)
            fillPaint.shader = null
            fillPaint.color = argb(0xEBE0F2FE)
            canvas.drawCircle(132f, 108f, 28f, fillPaint)
            fillPaint.color = argb(0xFF07192C)
            canvas.drawCircle(144f, 99f, 24f, fillPaint)

            fillPaint.color = argb(0xFFE0F2FE)
            fillPaint.alpha = 184; canvas.drawCircle(320f, 64f, 1.8f, fillPaint)
            fillPaint.alpha = 158; canvas.drawCircle(445f, 96f, 1.5f, fillPaint)
            fillPaint.alpha = 209; canvas.drawCircle(562f, 52f, 2.1f, fillPaint)
            fillPaint.alpha = 173; canvas.drawCircle(678f, 118f, 1.6f, fillPaint)
            fillPaint.alpha = 148; canvas.drawCircle(728f, 68f, 1.4f, fillPaint)
            fillPaint.alpha = 133; canvas.drawCircle(242f, 148f, 1.3f, fillPaint)
            fillPaint.alpha = 255
        } else {
            fillPaint.color = argb(0x8FFFFFFF)
            canvas.drawPath(Path().apply {
                moveTo(-20f, 112f); quadTo(160f, 88f, 330f, 116f); quadTo(430f, 132f, 520f, 108f)
                quadTo(410f, 120f, 315f, 104f); quadTo(145f, 76f, -20f, 96f); close()
            }, fillPaint)
            fillPaint.color = argb(0x7AFFFFFF)
            canvas.drawPath(Path().apply {
                moveTo(360f, 72f); quadTo(520f, 50f, 695f, 82f); quadTo(755f, 92f, 820f, 76f)
                quadTo(742f, 78f, 680f, 68f); quadTo(510f, 38f, 360f, 72f); close()
            }, fillPaint)
        }

        drawFluffyCloud(
            canvas, 590f, 146f, 1.18f,
            if (isDark) argb(0xFF58819C) else Color.WHITE,
            if (isDark) argb(0xFF142F45) else argb(0xFFBCE3F5),
            if (isDark) 77 else 214, fillPaint
        )
        drawFluffyCloud(
            canvas, 242f, 182f, 0.78f,
            if (isDark) argb(0xFF4F7792) else Color.WHITE,
            if (isDark) argb(0xFF112A3E) else argb(0xFFCAEBF9),
            if (isDark) 61 else 179, fillPaint
        )

        strokePaint.color = if (isDark) argb(0x61BAE6FD) else argb(0x6B2C6F99)
        strokePaint.strokeWidth = 2.1f
        canvas.drawPath(Path().apply {
            moveTo(348f, 118f); quadTo(358f, 109f, 368f, 118f); quadTo(378f, 109f, 388f, 118f)
        }, strokePaint)
        canvas.drawPath(Path().apply {
            moveTo(394f, 146f); quadTo(401f, 139f, 408f, 146f); quadTo(415f, 139f, 422f, 146f)
        }, strokePaint)
        canvas.drawPath(Path().apply {
            moveTo(442f, 128f); quadTo(447f, 123f, 452f, 128f); quadTo(457f, 123f, 462f, 128f)
        }, strokePaint)
        canvas.restore()

        // Lower horizon headland, lighthouse, sailboat & layered rolling swells
        canvas.save()
        canvas.translate(0f, bottomOffsetY)
        canvas.scale(s, s)

        // Left coastal headland (two depth planes)
        fillPaint.color = if (isDark) argb(0xB8112B40) else argb(0xB878B2C9)
        canvas.drawPath(Path().apply {
            moveTo(0f, 862f); lineTo(0f, 806f); quadTo(62f, 790f, 128f, 804f)
            quadTo(194f, 818f, 242f, 848f); quadTo(268f, 860f, 302f, 864f)
            lineTo(0f, 864f); close()
        }, fillPaint)
        fillPaint.color = if (isDark) argb(0xD10B2032) else argb(0xD1538FA8)
        canvas.drawPath(Path().apply {
            moveTo(0f, 866f); lineTo(0f, 822f); quadTo(74f, 810f, 148f, 828f)
            quadTo(196f, 842f, 232f, 866f); close()
        }, fillPaint)

        // Red-and-white striped lighthouse with soft Dark-mode beam
        canvas.save()
        canvas.translate(132f, 762f)
        if (isDark) {
            fillPaint.shader = LinearGradient(
                10f, 6f, 280f, 6f,
                argb(0x6BFEF3C7),
                argb(0x00FEF3C7),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(Path().apply {
                moveTo(10f, 6f); lineTo(280f, -34f); lineTo(280f, 46f); close()
            }, fillPaint)
            fillPaint.shader = null
        }
        fillPaint.color = if (isDark) argb(0xFFCBD5E1) else argb(0xFFFFFDF8)
        canvas.drawPath(Path().apply {
            moveTo(3f, 56f); lineTo(7f, 12f); lineTo(13f, 12f); lineTo(17f, 56f); close()
        }, fillPaint)
        fillPaint.color = argb(0xFFDC4C46)
        canvas.drawPath(Path().apply {
            moveTo(4.6f, 40f); lineTo(15.4f, 40f); lineTo(14.4f, 28f); lineTo(5.6f, 28f); close()
        }, fillPaint)
        canvas.drawPath(Path().apply {
            moveTo(5.9f, 22f); lineTo(14.1f, 22f); lineTo(13.4f, 14f); lineTo(6.6f, 14f); close()
        }, fillPaint)
        fillPaint.color = if (isDark) argb(0xFF475569) else argb(0xFF334155)
        canvas.drawRoundRect(RectF(4f, 10f, 16f, 13.5f), 1f, 1f, fillPaint)
        fillPaint.color = if (isDark) argb(0xFFFDE68A) else argb(0xFFFFE89E)
        canvas.drawRect(6.5f, 4f, 13.5f, 10.5f, fillPaint)
        fillPaint.color = argb(0xFFDC4C46)
        canvas.drawPath(Path().apply { moveTo(5f, 4f); lineTo(10f, -2f); lineTo(15f, 4f); close() }, fillPaint)
        if (isDark) {
            fillPaint.color = argb(0x57FDE68A)
            canvas.drawCircle(10f, 7f, 10f, fillPaint)
        }
        canvas.restore()

        // Tiny distant sailboat
        canvas.save()
        canvas.translate(534f, 832f)
        strokePaint.color = if (isDark) argb(0xFF94A3B8) else argb(0xFF475569)
        strokePaint.strokeWidth = 1.8f
        canvas.drawLine(0f, 0f, 0f, -40f, strokePaint)
        fillPaint.color = if (isDark) argb(0xF2CBD5E1) else argb(0xF2FFF9F0)
        canvas.drawPath(Path().apply { moveTo(1.5f, -38f); lineTo(22f, -6f); lineTo(1.5f, -6f); close() }, fillPaint)
        fillPaint.color = if (isDark) argb(0xEB94A3B8) else argb(0xEBDF7A5F)
        canvas.drawPath(Path().apply { moveTo(-1.5f, -32f); lineTo(-16f, -6f); lineTo(-1.5f, -6f); close() }, fillPaint)
        fillPaint.color = if (isDark) argb(0xFF1E3A52) else argb(0xFF335C75)
        canvas.drawPath(Path().apply {
            moveTo(-20f, -3f); lineTo(25f, -3f); lineTo(18f, 5f); lineTo(-13f, 5f); close()
        }, fillPaint)
        canvas.restore()

        // Swell 1
        fillPaint.shader = LinearGradient(
            0f, 838f, 0f, 1100f,
            if (isDark) argb(0xFF1A5373) else argb(0xFF73C9E8),
            if (isDark) argb(0xFF0F3853) else argb(0xFF40A6D4),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(Path().apply {
            moveTo(0f, 864f); cubicTo(118f, 844f, 235f, 874f, 378f, 856f)
            cubicTo(518f, 838f, 662f, 868f, 800f, 850f); lineTo(800f, 1100f); lineTo(0f, 1100f); close()
        }, fillPaint)
        fillPaint.shader = null

        if (isDark) {
            fillPaint.color = argb(0xFFBAE6FD)
            fillPaint.alpha = 87; canvas.drawRoundRect(RectF(92f, 870f, 168f, 872.8f), 1.4f, 1.4f, fillPaint)
            fillPaint.alpha = 62; canvas.drawRoundRect(RectF(108f, 881f, 160f, 883.4f), 1.2f, 1.2f, fillPaint)
            fillPaint.alpha = 47; canvas.drawRoundRect(RectF(84f, 892f, 174f, 894.8f), 1.4f, 1.4f, fillPaint)
            fillPaint.alpha = 255
        } else {
            strokePaint.color = argb(0x8CFFFFFF)
            strokePaint.strokeWidth = 2.4f
            canvas.drawPath(Path().apply { moveTo(510f, 856f); quadTo(536f, 850f, 562f, 856f) }, strokePaint)
            canvas.drawPath(Path().apply { moveTo(252f, 866f); quadTo(298f, 856f, 346f, 868f) }, strokePaint)
        }

        // Swell 2 + crest-only whitecap arcs
        fillPaint.shader = LinearGradient(
            0f, 872f, 0f, 1100f,
            if (isDark) argb(0xFF134260) else argb(0xFF3DA4D2),
            if (isDark) argb(0xFF0B2D45) else argb(0xFF1E7CB8),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(Path().apply {
            moveTo(0f, 908f); cubicTo(142f, 878f, 265f, 926f, 426f, 898f)
            cubicTo(578f, 872f, 680f, 920f, 800f, 896f); lineTo(800f, 1100f); lineTo(0f, 1100f); close()
        }, fillPaint)
        fillPaint.shader = null
        strokePaint.color = Color.WHITE
        strokePaint.alpha = if (isDark) 77 else 173
        strokePaint.strokeWidth = 3.6f
        canvas.drawPath(Path().apply { moveTo(64f, 898f); quadTo(126f, 882f, 196f, 900f) }, strokePaint)
        strokePaint.alpha = if (isDark) 66 else 158
        strokePaint.strokeWidth = 3.4f
        canvas.drawPath(Path().apply { moveTo(472f, 894f); quadTo(544f, 878f, 628f, 894f) }, strokePaint)

        // Swell 3 + crest-only whitecap arcs
        fillPaint.shader = LinearGradient(
            0f, 922f, 0f, 1100f,
            if (isDark) argb(0xFF0D3149) else argb(0xFF2483BC),
            if (isDark) argb(0xFF072033) else argb(0xFF115D96),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(Path().apply {
            moveTo(0f, 956f); cubicTo(168f, 924f, 316f, 978f, 498f, 948f)
            cubicTo(646f, 922f, 728f, 966f, 800f, 948f); lineTo(800f, 1100f); lineTo(0f, 1100f); close()
        }, fillPaint)
        fillPaint.shader = null
        strokePaint.alpha = if (isDark) 66 else 148
        strokePaint.strokeWidth = 3.8f
        canvas.drawPath(Path().apply { moveTo(174f, 948f); quadTo(246f, 932f, 326f, 952f) }, strokePaint)
        strokePaint.alpha = if (isDark) 56 else 133
        strokePaint.strokeWidth = 3.2f
        canvas.drawPath(Path().apply { moveTo(562f, 942f); quadTo(636f, 926f, 710f, 946f) }, strokePaint)

        // Swell 4 + soft crest highlights
        fillPaint.shader = LinearGradient(
            0f, 978f, 0f, 1100f,
            if (isDark) argb(0xFF08253A) else argb(0xFF14629B),
            if (isDark) argb(0xFF041422) else argb(0xFF093D6B),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(Path().apply {
            moveTo(0f, 1012f); cubicTo(198f, 978f, 364f, 1030f, 568f, 998f)
            cubicTo(684f, 980f, 746f, 1010f, 800f, 1002f); lineTo(800f, 1100f); lineTo(0f, 1100f); close()
        }, fillPaint)
        fillPaint.shader = null
        strokePaint.alpha = if (isDark) 51 else 112
        strokePaint.strokeWidth = 2.8f
        canvas.drawPath(Path().apply { moveTo(72f, 1016f); quadTo(130f, 1002f, 192f, 1018f) }, strokePaint)
        canvas.drawPath(Path().apply { moveTo(412f, 1022f); quadTo(480f, 1006f, 552f, 1020f) }, strokePaint)
        canvas.drawPath(Path().apply { moveTo(645f, 1044f); quadTo(702f, 1032f, 760f, 1046f) }, strokePaint)
        strokePaint.alpha = 255
        canvas.restore()
    }

    private fun drawBlossom(
        canvas: Canvas,
        s: Float,
        bottomOffsetY: Float,
        isDark: Boolean,
        fillPaint: Paint,
        strokePaint: Paint
    ) {
        val bark = if (isDark) argb(0xFF6B3B4B) else argb(0xFF73444E)
        val amber = argb(0xFFF59E0B)
        val rose = argb(0xFFE11D48)

        canvas.save()
        canvas.scale(s, s)
        strokePaint.color = bark
        strokePaint.strokeWidth = 14f
        canvas.drawPath(Path().apply {
            moveTo(-20f, 170f); quadTo(130f, 125f, 275f, 82f); quadTo(350f, 60f, 425f, 68f)
        }, strokePaint)
        strokePaint.strokeWidth = 7.5f
        canvas.drawPath(Path().apply { moveTo(120f, 130f); quadTo(175f, 172f, 238f, 188f) }, strokePaint)
        strokePaint.strokeWidth = 6f
        canvas.drawPath(Path().apply { moveTo(250f, 88f); quadTo(290f, 36f, 332f, 20f) }, strokePaint)

        drawSakuraFlower(canvas, 82f, 142f, 34f, if (isDark) argb(0xFFFFA8CF) else Color.WHITE, amber, 10f, fillPaint)
        drawSakuraFlower(canvas, 166f, 114f, 28f, if (isDark) argb(0xFFFF87BC) else argb(0xFFFFC8DF), rose, -18f, fillPaint)
        drawSakuraFlower(canvas, 242f, 90f, 32f, if (isDark) argb(0xFFFFB8D8) else Color.WHITE, amber, 24f, fillPaint)
        drawSakuraFlower(canvas, 312f, 62f, 24f, if (isDark) argb(0xFFFF8EC0) else argb(0xFFFFD6E8), rose, -8f, fillPaint)
        drawSakuraFlower(canvas, 386f, 68f, 20f, if (isDark) argb(0xFFFFA8CF) else Color.WHITE, amber, 32f, fillPaint)
        drawSakuraFlower(canvas, 225f, 182f, 22f, if (isDark) argb(0xFFFF87BC) else argb(0xFFFFBCD8), rose, 15f, fillPaint)
        drawSakuraFlower(canvas, 332f, 28f, 18f, if (isDark) argb(0xFFFFB8D8) else Color.WHITE, amber, -26f, fillPaint)

        drawSakuraPetal(canvas, 675f, 130f, 0.95f, 28f, if (isDark) argb(0xFFFFA3CB) else argb(0xFFFF9AC6), 210, fillPaint)
        drawSakuraPetal(canvas, 580f, 215f, 0.68f, -36f, if (isDark) argb(0xFFFFC4DE) else Color.WHITE, 228, fillPaint)
        drawSakuraPetal(canvas, 495f, 120f, 0.62f, 44f, if (isDark) argb(0xFFFFB8D8) else argb(0xFFFFB3D4), 184, fillPaint)
        canvas.restore()

        canvas.save()
        canvas.translate(0f, bottomOffsetY)
        canvas.scale(s, s)
        strokePaint.color = bark
        strokePaint.strokeWidth = 12f
        canvas.drawPath(Path().apply { moveTo(825f, 915f); quadTo(685f, 955f, 570f, 998f) }, strokePaint)
        strokePaint.strokeWidth = 6f
        canvas.drawPath(Path().apply { moveTo(695f, 950f); quadTo(655f, 898f, 612f, 882f) }, strokePaint)

        drawSakuraFlower(canvas, 725f, 944f, 32f, if (isDark) argb(0xFFFFA8CF) else Color.WHITE, amber, -12f, fillPaint)
        drawSakuraFlower(canvas, 645f, 972f, 26f, if (isDark) argb(0xFFFF87BC) else argb(0xFFFFC8DF), rose, 20f, fillPaint)
        drawSakuraFlower(canvas, 616f, 888f, 22f, if (isDark) argb(0xFFFFB8D8) else Color.WHITE, amber, 8f, fillPaint)
        drawSakuraFlower(canvas, 582f, 992f, 18f, if (isDark) argb(0xFFFF8EC0) else argb(0xFFFFD6E8), rose, -30f, fillPaint)

        drawSakuraPetal(canvas, 96f, 880f, 0.88f, 34f, if (isDark) argb(0xFFFF8EC0) else argb(0xFFFF9AC6), 204, fillPaint)
        drawSakuraPetal(canvas, 198f, 955f, 0.72f, -28f, if (isDark) argb(0xFFFFC4DE) else Color.WHITE, 220, fillPaint)
        drawSakuraPetal(canvas, 320f, 982f, 0.85f, 62f, if (isDark) argb(0xFFFFA3CB) else argb(0xFFFFB3D4), 198, fillPaint)
        drawSakuraPetal(canvas, 440f, 948f, 0.58f, -18f, if (isDark) argb(0xFFFF8EC0) else Color.WHITE, 210, fillPaint)
        canvas.restore()
    }

    private fun drawMeadow(
        canvas: Canvas,
        s: Float,
        bottomOffsetY: Float,
        isDark: Boolean,
        fillPaint: Paint,
        strokePaint: Paint
    ) {
        // Upper twilight stars or wispy cirrus clouds (NO top-right sun)
        canvas.save()
        canvas.scale(s, s)
        if (isDark) {
            fillPaint.color = argb(0xFFE2E8F0)
            fillPaint.alpha = 184; canvas.drawCircle(96f, 72f, 1.7f, fillPaint)
            fillPaint.alpha = 148; canvas.drawCircle(212f, 118f, 1.4f, fillPaint)
            fillPaint.alpha = 199; canvas.drawCircle(388f, 58f, 1.9f, fillPaint)
            fillPaint.alpha = 158; canvas.drawCircle(546f, 98f, 1.4f, fillPaint)
            fillPaint.alpha = 168; canvas.drawCircle(668f, 64f, 1.6f, fillPaint)
            fillPaint.alpha = 133; canvas.drawCircle(742f, 134f, 1.3f, fillPaint)
            fillPaint.alpha = 255
        } else {
            fillPaint.color = argb(0x94FFFFFF)
            canvas.drawPath(Path().apply {
                moveTo(-24f, 128f); quadTo(165f, 98f, 360f, 124f); quadTo(455f, 138f, 545f, 112f)
                quadTo(440f, 126f, 348f, 110f); quadTo(158f, 84f, -24f, 114f); close()
            }, fillPaint)
            drawFluffyCloud(canvas, 608f, 126f, 0.94f, Color.WHITE, argb(0xFFCCE9F4), 204, fillPaint)
            drawFluffyCloud(canvas, 186f, 174f, 0.72f, Color.WHITE, argb(0xFFD8F1F8), 168, fillPaint)
        }

        strokePaint.color = if (isDark) argb(0x4D94A3B8) else argb(0x7040756D)
        strokePaint.strokeWidth = 2f
        canvas.drawPath(Path().apply {
            moveTo(312f, 142f); quadTo(321f, 134f, 330f, 142f); quadTo(339f, 134f, 348f, 142f)
        }, strokePaint)
        canvas.drawPath(Path().apply {
            moveTo(358f, 164f); quadTo(364f, 158f, 370f, 164f); quadTo(376f, 158f, 382f, 164f)
        }, strokePaint)
        canvas.restore()

        canvas.save()
        canvas.translate(0f, bottomOffsetY)
        canvas.scale(s, s)

        // Soft horizon morning glow emerging behind left distant peaks
        canvas.save()
        canvas.translate(168f, 780f)
        canvas.scale(1f, 185f / 380f)
        fillPaint.shader = RadialGradient(
            0f,
            0f,
            380f,
            intArrayOf(
                if (isDark) argb(0x2438BDF8) else argb(0x94FFF4C8),
                if (isDark) argb(0x0F1E3A5F) else argb(0x38EBFCE5),
                argb(0x00FFFFFF)
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(0f, 0f, 380f, fillPaint)
        fillPaint.shader = null
        canvas.restore()

        // Far misty snow-dusted alpine peaks
        fillPaint.shader = LinearGradient(
            0f, 712f, 0f, 1100f,
            if (isDark) argb(0xFF25394F) else argb(0xFF9EC2CE),
            if (isDark) argb(0xFF182A3B) else argb(0xFF79AAB1),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(Path().apply {
            moveTo(0f, 806f); lineTo(112f, 732f); lineTo(212f, 780f); lineTo(338f, 712f)
            lineTo(462f, 778f); lineTo(586f, 724f); lineTo(696f, 774f); lineTo(800f, 728f)
            lineTo(800f, 1100f); lineTo(0f, 1100f); close()
        }, fillPaint)
        fillPaint.shader = null

        fillPaint.color = if (isDark) argb(0xFF47657A) else argb(0xFFEEF8F9)
        fillPaint.alpha = if (isDark) 107 else 199
        canvas.drawPath(Path().apply { moveTo(112f, 732f); lineTo(142f, 750f); lineTo(124f, 748f); lineTo(112f, 758f); lineTo(96f, 749f); close() }, fillPaint)
        canvas.drawPath(Path().apply { moveTo(338f, 712f); lineTo(376f, 736f); lineTo(352f, 734f); lineTo(336f, 746f); lineTo(318f, 733f); close() }, fillPaint)
        canvas.drawPath(Path().apply { moveTo(586f, 724f); lineTo(620f, 746f); lineTo(598f, 744f); lineTo(584f, 756f); lineTo(566f, 742f); close() }, fillPaint)
        canvas.drawPath(Path().apply { moveTo(800f, 728f); lineTo(800f, 750f); lineTo(778f, 744f); close() }, fillPaint)
        fillPaint.alpha = 255

        // Nearer alpine mountain range with faceted light
        fillPaint.shader = LinearGradient(
            0f, 762f, 0f, 1100f,
            if (isDark) argb(0xFF1F3B42) else argb(0xFF7BA8A5),
            if (isDark) argb(0xFF132828) else argb(0xFF588D82),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(Path().apply {
            moveTo(0f, 842f); lineTo(84f, 786f); lineTo(184f, 824f); lineTo(274f, 762f)
            lineTo(392f, 824f); lineTo(498f, 776f); lineTo(622f, 828f); lineTo(718f, 772f)
            lineTo(800f, 818f); lineTo(800f, 1100f); lineTo(0f, 1100f); close()
        }, fillPaint)
        fillPaint.shader = null

        fillPaint.color = if (isDark) argb(0xFF2B4E52) else argb(0xFFBDDAD4)
        fillPaint.alpha = if (isDark) 112 else 158
        canvas.drawPath(Path().apply { moveTo(84f, 786f); lineTo(184f, 824f); lineTo(148f, 864f); lineTo(118f, 864f); close() }, fillPaint)
        canvas.drawPath(Path().apply { moveTo(274f, 762f); lineTo(392f, 824f); lineTo(348f, 874f); lineTo(304f, 874f); close() }, fillPaint)
        canvas.drawPath(Path().apply { moveTo(498f, 776f); lineTo(622f, 828f); lineTo(576f, 874f); lineTo(528f, 874f); close() }, fillPaint)
        canvas.drawPath(Path().apply { moveTo(718f, 772f); lineTo(800f, 818f); lineTo(800f, 864f); lineTo(736f, 864f); close() }, fillPaint)
        fillPaint.alpha = 255

        // Forested foothills + pines seated deeply into mountain slopes
        fillPaint.color = if (isDark) argb(0xFF163D30) else argb(0xFF7BC486)
        canvas.drawPath(Path().apply {
            moveTo(0f, 870f); quadTo(140f, 812f, 290f, 858f); quadTo(455f, 898f, 615f, 838f)
            quadTo(715f, 804f, 800f, 842f); lineTo(800f, 1100f); lineTo(0f, 1100f); close()
        }, fillPaint)

        val trunk = if (isDark) argb(0xFF36241C) else argb(0xFF68473C)
        val treeShadow = if (isDark) argb(0x8F040C09) else argb(0x57144222)
        drawPineTree(canvas, 94f, 850f, 0.72f, if (isDark) argb(0xFF0D2A20) else argb(0xFF287A48), trunk, if (isDark) argb(0xFF245240) else argb(0xFF4BA36E), fillPaint)
        drawPineTree(canvas, 142f, 842f, 0.92f, if (isDark) argb(0xFF0B241B) else argb(0xFF1F693E), trunk, if (isDark) argb(0xFF245240) else argb(0xFF4BA36E), fillPaint)
        drawPineTree(canvas, 188f, 854f, 0.64f, if (isDark) argb(0xFF0F3226) else argb(0xFF2F8752), trunk, null, fillPaint)
        drawPineTree(canvas, 232f, 862f, 0.56f, if (isDark) argb(0xFF123A2C) else argb(0xFF35915A), trunk, null, fillPaint)
        drawPineTree(canvas, 612f, 856f, 0.66f, if (isDark) argb(0xFF0F3226) else argb(0xFF2F8752), trunk, null, fillPaint)
        drawPineTree(canvas, 658f, 840f, 0.88f, if (isDark) argb(0xFF0B241B) else argb(0xFF1F693E), trunk, if (isDark) argb(0xFF245240) else argb(0xFF4BA36E), fillPaint)
        drawPineTree(canvas, 706f, 832f, 0.78f, if (isDark) argb(0xFF0D2A20) else argb(0xFF287A48), trunk, null, fillPaint)
        drawPineTree(canvas, 754f, 842f, 0.68f, if (isDark) argb(0xFF0F3226) else argb(0xFF2F8752), trunk, null, fillPaint)

        // Rolling foreground meadow hills + sunlit ridge highlight
        fillPaint.color = if (isDark) argb(0xFF113025) else argb(0xFF53AF67)
        canvas.drawPath(Path().apply {
            moveTo(0f, 886f); quadTo(205f, 842f, 420f, 894f); quadTo(620f, 936f, 800f, 870f)
            lineTo(800f, 1100f); lineTo(0f, 1100f); close()
        }, fillPaint)
        strokePaint.color = if (isDark) argb(0x94265E47) else argb(0x948AD986)
        strokePaint.strokeWidth = 2.5f
        canvas.drawPath(Path().apply { moveTo(0f, 886f); quadTo(205f, 842f, 420f, 894f) }, strokePaint)
        fillPaint.color = if (isDark) argb(0xFF0D251C) else argb(0xFF389050)
        canvas.drawPath(Path().apply {
            moveTo(0f, 932f); quadTo(230f, 896f, 465f, 934f); quadTo(645f, 960f, 800f, 914f)
            lineTo(800f, 1100f); lineTo(0f, 1100f); close()
        }, fillPaint)

        // Winding dirt trail disappearing over the rolling meadow hill before the mountains
        fillPaint.color = if (isDark) argb(0x6B261B13) else argb(0x6B966F46)
        canvas.drawPath(Path().apply {
            moveTo(398f, 889.0f)
            quadTo(412f, 892.0f, 426f, 895.3f)
            cubicTo(448f, 932f, 496f, 994f, 535f, 1100f)
            lineTo(210f, 1100f); lineTo(264f, 1020f)
            cubicTo(332f, 964f, 388f, 928f, 398f, 889.0f); close()
        }, fillPaint)
        fillPaint.shader = LinearGradient(
            0f, 889.0f, 0f, 1100f,
            if (isDark) argb(0xFF5C4432) else argb(0xFFDFBE8E),
            if (isDark) argb(0xFF3E2B1E) else argb(0xFFBA8852),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(Path().apply {
            moveTo(401f, 889.6f)
            quadTo(412f, 892.0f, 421f, 894.2f)
            cubicTo(442f, 932f, 486f, 996f, 512f, 1100f)
            lineTo(236f, 1100f); lineTo(282f, 1022f)
            cubicTo(348f, 966f, 394f, 928f, 401f, 889.6f); close()
        }, fillPaint)
        fillPaint.shader = null
        strokePaint.color = if (isDark) argb(0x6670553E) else argb(0x66ECCFA5)
        strokePaint.strokeWidth = 4.2f
        canvas.drawPath(Path().apply {
            moveTo(409f, 892.0f)
            cubicTo(406f, 928f, 364f, 966f, 314f, 1022f); lineTo(288f, 1068f)
        }, strokePaint)

        // Rustic split-rail wooden fence curving along trail
        strokePaint.color = if (isDark) argb(0xFF5A4637) else argb(0xFF8C6239)
        strokePaint.strokeWidth = 3.6f; canvas.drawLine(466f, 938f, 465f, 964f, strokePaint)
        strokePaint.strokeWidth = 4.2f; canvas.drawLine(496f, 958f, 494f, 988f, strokePaint)
        strokePaint.strokeWidth = 4.8f; canvas.drawLine(532f, 980f, 529f, 1014f, strokePaint)
        strokePaint.strokeWidth = 2.6f
        canvas.drawLine(465f, 944f, 531f, 988f, strokePaint)
        canvas.drawLine(465f, 955f, 530f, 1001f, strokePaint)

        // Foreground pines planted in ground with contact shadows & turf collars
        drawPineTree(canvas, 58f, 956f, 1.36f, if (isDark) argb(0xFF071912) else argb(0xFF185C35), trunk, if (isDark) argb(0xFF245842) else argb(0xFF49A26D), fillPaint, treeShadow)
        drawPineTree(canvas, 126f, 972f, 1.02f, if (isDark) argb(0xFF0A2219) else argb(0xFF207041), trunk, if (isDark) argb(0xFF327054) else argb(0xFF65BC87), fillPaint, treeShadow)
        drawPineTree(canvas, 184f, 962f, 0.74f, if (isDark) argb(0xFF0E2C20) else argb(0xFF2A804D), trunk, null, fillPaint, treeShadow)
        drawPineTree(canvas, 742f, 938f, 1.38f, if (isDark) argb(0xFF071912) else argb(0xFF185C35), trunk, if (isDark) argb(0xFF245842) else argb(0xFF49A26D), fillPaint, treeShadow)
        drawPineTree(canvas, 672f, 954f, 1.08f, if (isDark) argb(0xFF0A2219) else argb(0xFF207041), trunk, if (isDark) argb(0xFF327054) else argb(0xFF65BC87), fillPaint, treeShadow)
        drawPineTree(canvas, 610f, 960f, 0.74f, if (isDark) argb(0xFF0E2C20) else argb(0xFF2A804D), trunk, null, fillPaint, treeShadow)

        // Bottom earthen dirt bank + grass verge & pebbles
        fillPaint.shader = LinearGradient(
            0f, 992f, 0f, 1100f,
            if (isDark) argb(0xFF4E3727) else argb(0xFFB57F49),
            if (isDark) argb(0xFF332218) else argb(0xFF8A5B31),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(Path().apply {
            moveTo(0f, 1006f); quadTo(145f, 992f, 285f, 1010f); quadTo(480f, 1024f, 800f, 1000f)
            lineTo(800f, 1100f); lineTo(0f, 1100f); close()
        }, fillPaint)
        fillPaint.shader = null
        strokePaint.color = if (isDark) argb(0xB81A3B28) else argb(0xB8489C59)
        strokePaint.strokeWidth = 4f
        canvas.drawPath(Path().apply {
            moveTo(0f, 1006f); quadTo(145f, 992f, 285f, 1010f); quadTo(480f, 1024f, 800f, 1000f)
        }, strokePaint)

        fillPaint.color = if (isDark) argb(0xFF6D523D) else argb(0xFF784E29)
        fillPaint.alpha = if (isDark) 143 else 112
        canvas.drawCircle(95f, 1028f, 3f, fillPaint)
        canvas.drawCircle(176f, 1040f, 2.4f, fillPaint)
        canvas.drawCircle(298f, 1032f, 2.8f, fillPaint)
        canvas.drawCircle(445f, 1038f, 3.2f, fillPaint)
        canvas.drawCircle(562f, 1028f, 2.5f, fillPaint)
        canvas.drawCircle(695f, 1034f, 3f, fillPaint)
        canvas.drawCircle(386f, 988f, 2.2f, fillPaint)
        canvas.drawCircle(348f, 1008f, 2.4f, fillPaint)
        fillPaint.alpha = 255

        // Grass tufts along dirt verge
        strokePaint.color = if (isDark) argb(0xD12A6043) else argb(0xD13A8B4C)
        strokePaint.strokeWidth = 2.6f
        canvas.drawPath(Path().apply { moveTo(44f, 1004f); quadTo(38f, 986f, 32f, 974f) }, strokePaint)
        canvas.drawPath(Path().apply { moveTo(48f, 1004f); quadTo(50f, 982f, 56f, 970f) }, strokePaint)
        canvas.drawPath(Path().apply { moveTo(242f, 1004f); quadTo(236f, 988f, 228f, 978f) }, strokePaint)
        canvas.drawPath(Path().apply { moveTo(248f, 1004f); quadTo(254f, 986f, 262f, 976f) }, strokePaint)
        canvas.drawPath(Path().apply { moveTo(542f, 1012f); quadTo(536f, 996f, 530f, 986f) }, strokePaint)
        canvas.drawPath(Path().apply { moveTo(548f, 1012f); quadTo(554f, 994f, 562f, 984f) }, strokePaint)
        canvas.drawPath(Path().apply { moveTo(752f, 1002f); quadTo(746f, 984f, 740f, 972f) }, strokePaint)
        canvas.drawPath(Path().apply { moveTo(758f, 1002f); quadTo(762f, 982f, 770f, 972f) }, strokePaint)

        // Roadside wildflowers
        fillPaint.color = if (isDark) argb(0xFFE2E8F0) else argb(0xFFFFF8DC)
        canvas.drawCircle(218f, 988f, 4.5f, fillPaint)
        canvas.drawCircle(520f, 994f, 4.2f, fillPaint)
        fillPaint.color = argb(0xFFF59E0B)
        canvas.drawCircle(218f, 988f, 1.8f, fillPaint)
        canvas.drawCircle(520f, 994f, 1.8f, fillPaint)
        fillPaint.color = argb(0xFFFFE066)
        canvas.drawCircle(256f, 998f, 4f, fillPaint)
        canvas.drawCircle(576f, 1002f, 3.8f, fillPaint)
        fillPaint.color = argb(0xFFFFCCD5)
        canvas.drawCircle(628f, 990f, 3.5f, fillPaint)

        // Dusk fireflies in Dark mode
        if (isDark) {
            fillPaint.color = argb(0xD1FDE68A)
            canvas.drawCircle(154f, 924f, 2.2f, fillPaint)
            canvas.drawCircle(210f, 942f, 1.8f, fillPaint)
            canvas.drawCircle(590f, 926f, 2.1f, fillPaint)
            canvas.drawCircle(642f, 912f, 1.6f, fillPaint)
            canvas.drawCircle(484f, 974f, 1.9f, fillPaint)
        }
        canvas.restore()
    }

    private fun drawAurora(
        canvas: Canvas,
        s: Float,
        bottomOffsetY: Float,
        isDark: Boolean,
        fillPaint: Paint
    ) {
        canvas.save()
        canvas.scale(s, s)
        fillPaint.shader = LinearGradient(
            0f, 230f, 160f, 0f,
            intArrayOf(
                if (isDark) argb(0x852DD4BF) else argb(0x5C0EA5E9),
                if (isDark) argb(0x708B5CF6) else argb(0x4D7C3AED),
                if (isDark) argb(0x47EC4899) else argb(0x2ED946EF),
                argb(0x00EC4899)
            ),
            floatArrayOf(0f, 0.48f, 0.85f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(Path().apply {
            moveTo(-40f, 230f); quadTo(140f, 80f, 320f, 210f); quadTo(480f, 320f, 640f, 105f)
            quadTo(760f, 20f, 850f, 170f); lineTo(850f, 28f); quadTo(620f, -25f, 360f, 66f)
            quadTo(160f, 130f, -40f, 50f); close()
        }, fillPaint)

        fillPaint.shader = LinearGradient(
            0f, 350f, 120f, 80f,
            intArrayOf(
                if (isDark) argb(0x9E00F59B) else argb(0x75059669),
                if (isDark) argb(0x6B10B981) else argb(0x5206B6D4),
                if (isDark) argb(0x3806B6D4) else argb(0x338B5CF6),
                argb(0x00A855F7)
            ),
            floatArrayOf(0f, 0.45f, 0.8f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(Path().apply {
            moveTo(-40f, 295f); quadTo(180f, 110f, 400f, 265f); quadTo(620f, 405f, 850f, 125f)
            lineTo(850f, 305f); quadTo(620f, 385f, 390f, 290f); quadTo(160f, 205f, -40f, 400f); close()
        }, fillPaint)
        fillPaint.shader = null

        drawSparkleStar(canvas, 110f, 82f, 10f, if (isDark) Color.WHITE else argb(0xFF4338CA), if (isDark) 235 else 115, fillPaint)
        drawSparkleStar(canvas, 680f, 68f, 9f, if (isDark) argb(0xFFE0F2FE) else argb(0xFF0F766E), if (isDark) 224 else 108, fillPaint)
        drawSparkleStar(canvas, 420f, 56f, 7f, if (isDark) argb(0xFFD1FAE5) else argb(0xFF6D28D9), if (isDark) 210 else 92, fillPaint)
        drawSparkleStar(canvas, 255f, 160f, 6f, if (isDark) Color.WHITE else argb(0xFF4338CA), if (isDark) 184 else 82, fillPaint)
        drawSparkleStar(canvas, 590f, 200f, 6.5f, if (isDark) argb(0xFFF5D0FE) else argb(0xFF7C3AED), if (isDark) 198 else 86, fillPaint)

        val starDots = listOf(
            Triple(62f, 175f, 2.2f), Triple(178f, 48f, 2.4f), Triple(315f, 88f, 1.9f),
            Triple(488f, 110f, 2.3f), Triple(555f, 44f, 2.0f), Triple(742f, 154f, 2.2f)
        )
        fillPaint.color = if (isDark) Color.WHITE else argb(0xFF334155)
        fillPaint.alpha = if (isDark) 195 else 88
        for ((sx, sy, sr) in starDots) {
            canvas.drawCircle(sx, sy, sr, fillPaint)
        }
        fillPaint.alpha = 255
        canvas.restore()

        canvas.save()
        canvas.translate(0f, bottomOffsetY)
        canvas.scale(s, s)
        fillPaint.shader = LinearGradient(
            0f, 1020f, 0f, 820f,
            intArrayOf(
                if (isDark) argb(0x5200E676) else argb(0x3D10B981),
                if (isDark) argb(0x2E22D3EE) else argb(0x2406B6D4),
                argb(0x008B5CF6)
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(Path().apply {
            moveTo(-40f, 930f); quadTo(200f, 865f, 440f, 920f); quadTo(640f, 965f, 850f, 875f)
            lineTo(850f, 1020f); lineTo(-40f, 1020f); close()
        }, fillPaint)
        fillPaint.shader = null

        fillPaint.color = if (isDark) argb(0xEB0D1E33) else argb(0xAD335C67)
        canvas.drawPath(Path().apply {
            moveTo(0f, 985f); lineTo(95f, 905f); lineTo(185f, 960f); lineTo(300f, 882f)
            lineTo(430f, 968f); lineTo(545f, 896f); lineTo(675f, 965f); lineTo(758f, 912f)
            lineTo(800f, 946f); lineTo(800f, 1100f); lineTo(0f, 1100f); close()
        }, fillPaint)

        val pineCol = if (isDark) argb(0xFF040B16) else argb(0xFF0F2A3A)
        fillPaint.color = pineCol
        canvas.drawPath(Path().apply {
            moveTo(0f, 1018f); quadTo(220f, 978f, 440f, 1012f); quadTo(620f, 1038f, 800f, 988f)
            lineTo(800f, 1100f); lineTo(0f, 1100f); close()
        }, fillPaint)
        drawPineTree(canvas, 68f, 1028f, 1.15f, pineCol, pineCol, null, fillPaint)
        drawPineTree(canvas, 122f, 1032f, 0.85f, pineCol, pineCol, null, fillPaint)
        drawPineTree(canvas, 718f, 1016f, 1.25f, pineCol, pineCol, null, fillPaint)
        drawPineTree(canvas, 662f, 1022f, 0.9f, pineCol, pineCol, null, fillPaint)
        canvas.restore()
    }
}
