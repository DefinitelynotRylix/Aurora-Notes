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
                intArrayOf(argb(0xFF061526), argb(0xFF0D2C44), argb(0xFF15405B), argb(0xFF072133))
            } else {
                intArrayOf(argb(0xFF70C7F2), argb(0xFFBEEBFF), argb(0xFFEFFBFF), argb(0xFFCBEFFF))
            }
            NoteTheme.BLOSSOM -> if (isDark) {
                intArrayOf(argb(0xFF2C1222), argb(0xFF3E1A30), argb(0xFF2D1526))
            } else {
                intArrayOf(argb(0xFFFFD6E8), argb(0xFFFFF2F7), argb(0xFFFFE0ED), argb(0xFFFFD0E3))
            }
            NoteTheme.MEADOW -> if (isDark) {
                intArrayOf(argb(0xFF0C1E26), argb(0xFF122E29), argb(0xFF102921), argb(0xFF0B1D17))
            } else {
                intArrayOf(argb(0xFFB8E7FA), argb(0xFFE6FAEE), argb(0xFFF1FBE4), argb(0xFFCFECC4))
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
        canvas.save()
        canvas.scale(s, s)
        fillPaint.shader = RadialGradient(
            645f,
            108f,
            145f,
            intArrayOf(
                if (isDark) argb(0xD9E0F2FE) else argb(0xEBFFFFFF),
                if (isDark) argb(0x527DD3FC) else argb(0x52E0F7FF),
                if (isDark) argb(0x000D2C44) else argb(0x00BEEBFF)
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(645f, 108f, 145f, fillPaint)
        fillPaint.shader = null
        fillPaint.color = if (isDark) argb(0xE6EBF8FF) else argb(0xEBFFFDF2)
        canvas.drawCircle(645f, 108f, if (isDark) 36f else 40f, fillPaint)

        val cf = if (isDark) argb(0xFF7FAEC7) else Color.WHITE
        val cs = if (isDark) argb(0xFF193D57) else argb(0xFFB7E5F8)
        drawFluffyCloud(canvas, 172f, 108f, 1.48f, cf, cs, if (isDark) 107 else 230, fillPaint)
        drawFluffyCloud(canvas, 472f, 152f, 1.05f, if (isDark) argb(0xFF72A0BA) else Color.WHITE, if (isDark) argb(0xFF163850) else argb(0xFFC6ECFA), if (isDark) 87 else 204, fillPaint)
        drawFluffyCloud(canvas, 292f, 206f, 0.72f, if (isDark) argb(0xFF6994AD) else Color.WHITE, if (isDark) argb(0xFF143349) else argb(0xFFD5F2FC), if (isDark) 64 else 168, fillPaint)

        strokePaint.color = if (isDark) argb(0x73BAE6FD) else argb(0x700E6BA8)
        strokePaint.strokeWidth = 2.2f
        canvas.drawPath(Path().apply {
            moveTo(352f, 96f); quadTo(364f, 85f, 376f, 96f); quadTo(388f, 85f, 400f, 96f)
        }, strokePaint)
        canvas.drawPath(Path().apply {
            moveTo(402f, 128f); quadTo(411f, 120f, 420f, 128f); quadTo(429f, 120f, 438f, 128f)
        }, strokePaint)
        canvas.drawPath(Path().apply {
            moveTo(582f, 198f); quadTo(589f, 192f, 596f, 198f); quadTo(603f, 192f, 610f, 198f)
        }, strokePaint)
        canvas.restore()

        canvas.save()
        canvas.translate(0f, bottomOffsetY)
        canvas.scale(s, s)

        // Distant misty headland
        fillPaint.color = if (isDark) argb(0x85143850) else argb(0x8596D5EA)
        canvas.drawPath(Path().apply {
            moveTo(0f, 860f); quadTo(140f, 826f, 270f, 848f); quadTo(350f, 862f, 420f, 864f)
            lineTo(0f, 864f); close()
        }, fillPaint)

        // Swell 1
        fillPaint.shader = LinearGradient(
            0f, 836f, 0f, 1100f,
            if (isDark) argb(0xFF1F5F82) else argb(0xFF7FD3EE),
            if (isDark) argb(0xFF12415E) else argb(0xFF4AB1DC),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(Path().apply {
            moveTo(0f, 862f); cubicTo(110f, 842f, 230f, 872f, 370f, 854f)
            cubicTo(510f, 836f, 655f, 866f, 800f, 848f); lineTo(800f, 1100f); lineTo(0f, 1100f); close()
        }, fillPaint)
        fillPaint.shader = null

        // Sunlit/moonlit water reflection glints
        fillPaint.color = if (isDark) argb(0xFFBAE6FD) else Color.WHITE
        fillPaint.alpha = if (isDark) 107 else 168
        canvas.drawRoundRect(RectF(604f, 870f, 688f, 873f), 1.5f, 1.5f, fillPaint)
        fillPaint.alpha = if (isDark) 84 else 131
        canvas.drawRoundRect(RectF(626f, 881f, 680f, 883.6f), 1.3f, 1.3f, fillPaint)
        fillPaint.alpha = if (isDark) 64 else 101
        canvas.drawRoundRect(RectF(592f, 892f, 694f, 895f), 1.5f, 1.5f, fillPaint)
        fillPaint.alpha = 255

        // Swell 2 + crest-only seafoam
        fillPaint.shader = LinearGradient(
            0f, 870f, 0f, 1100f,
            if (isDark) argb(0xFF164C6D) else argb(0xFF4BB3DC),
            if (isDark) argb(0xFF0E354F) else argb(0xFF258AC4),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(Path().apply {
            moveTo(0f, 906f); cubicTo(140f, 874f, 250f, 924f, 415f, 896f)
            cubicTo(570f, 870f, 675f, 918f, 800f, 894f); lineTo(800f, 1100f); lineTo(0f, 1100f); close()
        }, fillPaint)
        fillPaint.shader = null
        strokePaint.color = Color.WHITE
        strokePaint.alpha = if (isDark) 87 else 173
        strokePaint.strokeWidth = 4f
        canvas.drawPath(Path().apply { moveTo(68f, 896f); quadTo(128f, 880f, 198f, 898f) }, strokePaint)
        strokePaint.alpha = if (isDark) 77 else 158
        strokePaint.strokeWidth = 3.8f
        canvas.drawPath(Path().apply { moveTo(476f, 894f); quadTo(545f, 878f, 624f, 892f) }, strokePaint)

        // Swell 3 + crest-only seafoam
        fillPaint.shader = LinearGradient(
            0f, 920f, 0f, 1100f,
            if (isDark) argb(0xFF0F3A56) else argb(0xFF2A90C9),
            if (isDark) argb(0xFF09273B) else argb(0xFF1469A6),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(Path().apply {
            moveTo(0f, 956f); cubicTo(165f, 924f, 310f, 976f, 490f, 946f)
            cubicTo(640f, 920f, 725f, 964f, 800f, 948f); lineTo(800f, 1100f); lineTo(0f, 1100f); close()
        }, fillPaint)
        fillPaint.shader = null
        strokePaint.alpha = if (isDark) 71 else 148
        strokePaint.strokeWidth = 4.2f
        canvas.drawPath(Path().apply { moveTo(180f, 948f); quadTo(248f, 932f, 326f, 952f) }, strokePaint)
        strokePaint.alpha = if (isDark) 61 else 133
        strokePaint.strokeWidth = 3.6f
        canvas.drawPath(Path().apply { moveTo(560f, 942f); quadTo(635f, 926f, 708f, 946f) }, strokePaint)

        // Swell 4 + soft crest highlights
        fillPaint.shader = LinearGradient(
            0f, 978f, 0f, 1100f,
            if (isDark) argb(0xFF0A2C43) else argb(0xFF1870AE),
            if (isDark) argb(0xFF051A29) else argb(0xFF0B4B80),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(Path().apply {
            moveTo(0f, 1012f); cubicTo(195f, 978f, 360f, 1030f, 565f, 998f)
            cubicTo(680f, 980f, 745f, 1010f, 800f, 1002f); lineTo(800f, 1100f); lineTo(0f, 1100f); close()
        }, fillPaint)
        fillPaint.shader = null
        strokePaint.alpha = if (isDark) 56 else 112
        strokePaint.strokeWidth = 3f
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
        canvas.save()
        canvas.scale(s, s)
        fillPaint.shader = RadialGradient(
            655f,
            114f,
            142f,
            intArrayOf(
                if (isDark) argb(0xD9FDE68A) else argb(0xF0FFFFFF),
                if (isDark) argb(0x5CFBBF24) else argb(0x99FFF0A8),
                if (isDark) argb(0x00122E29) else argb(0x00E6FAEE)
            ),
            floatArrayOf(0f, 0.38f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(655f, 114f, 142f, fillPaint)
        fillPaint.shader = null
        fillPaint.color = if (isDark) argb(0xA6FDE68A) else argb(0xF0FFF7CE)
        canvas.drawCircle(655f, 114f, 42f, fillPaint)

        drawFluffyCloud(
            canvas, 176f, 112f, 1.28f,
            if (isDark) argb(0xFF4F7A70) else Color.WHITE,
            if (isDark) argb(0xFF1B3832) else argb(0xFFC5ECF8),
            if (isDark) 92 else 230, fillPaint
        )
        drawFluffyCloud(
            canvas, 462f, 160f, 0.86f,
            if (isDark) argb(0xFF486E65) else Color.WHITE,
            if (isDark) argb(0xFF1B3832) else argb(0xFFD4F2FB),
            if (isDark) 66 else 189, fillPaint
        )

        strokePaint.color = if (isDark) argb(0x6199F6E4) else argb(0x6B3C7A6E)
        strokePaint.strokeWidth = 2f
        canvas.drawPath(Path().apply {
            moveTo(538f, 118f); quadTo(547f, 109f, 556f, 118f); quadTo(565f, 109f, 574f, 118f)
        }, strokePaint)
        canvas.drawPath(Path().apply {
            moveTo(582f, 142f); quadTo(588f, 136f, 594f, 142f); quadTo(600f, 136f, 606f, 142f)
        }, strokePaint)
        canvas.restore()

        canvas.save()
        canvas.translate(0f, bottomOffsetY)
        canvas.scale(s, s)

        // Distant alpine mountain range with sunlit facets
        fillPaint.shader = LinearGradient(
            0f, 754f, 0f, 1100f,
            if (isDark) argb(0xFF1F4244) else argb(0xFF96C3BF),
            if (isDark) argb(0xFF152F2E) else argb(0xFF6DA496),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(Path().apply {
            moveTo(0f, 842f); lineTo(92f, 776f); lineTo(176f, 818f); lineTo(274f, 754f)
            lineTo(382f, 820f); lineTo(496f, 770f); lineTo(608f, 822f); lineTo(704f, 760f)
            lineTo(800f, 812f); lineTo(800f, 1100f); lineTo(0f, 1100f); close()
        }, fillPaint)
        fillPaint.shader = null

        fillPaint.color = if (isDark) argb(0xFF2B5654) else argb(0xFFC3E3DC)
        fillPaint.alpha = if (isDark) 128 else 158
        canvas.drawPath(Path().apply { moveTo(92f, 776f); lineTo(176f, 818f); lineTo(128f, 818f); close() }, fillPaint)
        canvas.drawPath(Path().apply { moveTo(274f, 754f); lineTo(382f, 820f); lineTo(318f, 820f); close() }, fillPaint)
        canvas.drawPath(Path().apply { moveTo(496f, 770f); lineTo(608f, 822f); lineTo(538f, 822f); close() }, fillPaint)
        canvas.drawPath(Path().apply { moveTo(704f, 760f); lineTo(800f, 812f); lineTo(738f, 812f); close() }, fillPaint)
        fillPaint.alpha = 255

        // Forested mountain foothills + pines tucked into mountain slopes behind foreground hills
        fillPaint.color = if (isDark) argb(0xFF194535) else argb(0xFF7EC88A)
        canvas.drawPath(Path().apply {
            moveTo(0f, 870f); quadTo(140f, 812f, 290f, 858f); quadTo(455f, 898f, 615f, 838f)
            quadTo(715f, 804f, 800f, 842f); lineTo(800f, 1100f); lineTo(0f, 1100f); close()
        }, fillPaint)

        val trunk = if (isDark) argb(0xFF3B2820) else argb(0xFF6D4C41)
        val treeShadow = if (isDark) argb(0x85040C09) else argb(0x57164A28)
        drawPineTree(canvas, 108f, 848f, 0.78f, if (isDark) argb(0xFF103125) else argb(0xFF2C7F4D), trunk, if (isDark) argb(0xFF265944) else argb(0xFF4BA36E), fillPaint)
        drawPineTree(canvas, 156f, 840f, 0.94f, if (isDark) argb(0xFF0D291F) else argb(0xFF226E42), trunk, if (isDark) argb(0xFF265944) else argb(0xFF4BA36E), fillPaint)
        drawPineTree(canvas, 208f, 858f, 0.68f, if (isDark) argb(0xFF12382A) else argb(0xFF328B56), trunk, null, fillPaint)
        drawPineTree(canvas, 620f, 854f, 0.72f, if (isDark) argb(0xFF12382A) else argb(0xFF328B56), trunk, null, fillPaint)
        drawPineTree(canvas, 672f, 838f, 0.92f, if (isDark) argb(0xFF0D291F) else argb(0xFF226E42), trunk, if (isDark) argb(0xFF265944) else argb(0xFF4BA36E), fillPaint)
        drawPineTree(canvas, 726f, 830f, 0.80f, if (isDark) argb(0xFF103125) else argb(0xFF2C7F4D), trunk, null, fillPaint)

        // Rolling foreground meadow hills overlapping hillside tree bases
        fillPaint.color = if (isDark) argb(0xFF133528) else argb(0xFF56B46B)
        canvas.drawPath(Path().apply {
            moveTo(0f, 886f); quadTo(205f, 842f, 420f, 894f); quadTo(620f, 936f, 800f, 870f)
            lineTo(800f, 1100f); lineTo(0f, 1100f); close()
        }, fillPaint)
        fillPaint.color = if (isDark) argb(0xFF0E291F) else argb(0xFF3B9654)
        canvas.drawPath(Path().apply {
            moveTo(0f, 932f); quadTo(230f, 896f, 465f, 934f); quadTo(645f, 960f, 800f, 914f)
            lineTo(800f, 1100f); lineTo(0f, 1100f); close()
        }, fillPaint)

        // Winding dirt road leading into bottom earthen dirt bank
        fillPaint.color = if (isDark) argb(0x6B2B1F16) else argb(0x6B9B754B)
        canvas.drawPath(Path().apply {
            moveTo(396f, 916f); cubicTo(428f, 944f, 332f, 978f, 264f, 1020f)
            lineTo(210f, 1100f); lineTo(535f, 1100f); cubicTo(512f, 1012f, 452f, 972f, 434f, 918f); close()
        }, fillPaint)
        fillPaint.shader = LinearGradient(
            0f, 916f, 0f, 1100f,
            if (isDark) argb(0xFF664B37) else argb(0xFFDDB989),
            if (isDark) argb(0xFF463223) else argb(0xFFBD8A54),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(Path().apply {
            moveTo(404f, 916f); cubicTo(432f, 944f, 346f, 980f, 284f, 1022f)
            lineTo(236f, 1100f); lineTo(512f, 1100f); cubicTo(490f, 1014f, 442f, 972f, 426f, 918f); close()
        }, fillPaint)
        fillPaint.shader = null
        strokePaint.color = if (isDark) argb(0x6B7B5E47) else argb(0x6BEACCA0)
        strokePaint.strokeWidth = 6f
        canvas.drawPath(Path().apply {
            moveTo(414f, 920f); cubicTo(436f, 946f, 364f, 982f, 314f, 1022f); lineTo(288f, 1068f)
        }, strokePaint)

        // Foreground pines seated in the meadow ground with contact shadows
        drawPineTree(canvas, 64f, 954f, 1.32f, if (isDark) argb(0xFF081B14) else argb(0xFF1A6138), trunk, if (isDark) argb(0xFF2A634A) else argb(0xFF4BA872), fillPaint, treeShadow)
        drawPineTree(canvas, 128f, 970f, 1.04f, if (isDark) argb(0xFF0B241B) else argb(0xFF227444), trunk, if (isDark) argb(0xFF387B5C) else argb(0xFF68BF8B), fillPaint, treeShadow)
        drawPineTree(canvas, 186f, 960f, 0.78f, if (isDark) argb(0xFF0F2E22) else argb(0xFF2B834F), trunk, null, fillPaint, treeShadow)
        drawPineTree(canvas, 738f, 936f, 1.36f, if (isDark) argb(0xFF081B14) else argb(0xFF1A6138), trunk, if (isDark) argb(0xFF2A634A) else argb(0xFF4BA872), fillPaint, treeShadow)
        drawPineTree(canvas, 668f, 954f, 1.06f, if (isDark) argb(0xFF0B241B) else argb(0xFF227444), trunk, if (isDark) argb(0xFF387B5C) else argb(0xFF68BF8B), fillPaint, treeShadow)
        drawPineTree(canvas, 606f, 958f, 0.76f, if (isDark) argb(0xFF0F2E22) else argb(0xFF2B834F), trunk, null, fillPaint, treeShadow)

        // Bottom earthen dirt bank + grass verge & pebbles
        fillPaint.shader = LinearGradient(
            0f, 992f, 0f, 1100f,
            if (isDark) argb(0xFF543C2B) else argb(0xFFB9844E),
            if (isDark) argb(0xFF38261B) else argb(0xFF8F6034),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(Path().apply {
            moveTo(0f, 1006f); quadTo(145f, 992f, 285f, 1010f); quadTo(480f, 1024f, 800f, 1000f)
            lineTo(800f, 1100f); lineTo(0f, 1100f); close()
        }, fillPaint)
        fillPaint.shader = null
        strokePaint.color = if (isDark) argb(0xB81B3E2A) else argb(0xB84BA05C)
        strokePaint.strokeWidth = 4f
        canvas.drawPath(Path().apply {
            moveTo(0f, 1006f); quadTo(145f, 992f, 285f, 1010f); quadTo(480f, 1024f, 800f, 1000f)
        }, strokePaint)

        fillPaint.color = if (isDark) argb(0xFF785A43) else argb(0xFF7B512B)
        fillPaint.alpha = if (isDark) 140 else 115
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
        strokePaint.color = if (isDark) argb(0xD12F6A4A) else argb(0xD13C8E4F)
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
        fillPaint.color = argb(0xFFFFF8DC)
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
