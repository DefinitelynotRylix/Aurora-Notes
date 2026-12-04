package com.aurora.notes.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.aurora.notes.model.InkPage
import com.aurora.notes.model.InkPoint
import com.aurora.notes.model.InkPointBlobCodec
import com.aurora.notes.model.InkStroke
import com.aurora.notes.model.PageBackground
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class SmoothedRenderSample(
    val xPx: Float,
    val yPx: Float,
    val widthPx: Float
)

data class InkColorPreset(
    val label: String,
    val argb: Int
)

data class InkWidthPreset(
    val label: String,
    val widthPx: Float
)

data class InkEraserPreset(
    val label: String,
    val radiusDp: Float
)

data class CircleEraseResult(
    val removedStrokeIds: List<String>,
    val addedStrokes: List<InkStroke>
)

object InkStrokeRenderer {
    val COLOR_PRESETS = listOf(
        InkColorPreset("Obsidian", 0xFF1E1A24.toInt()),
        InkColorPreset("Royal Violet", 0xFF5925DC.toInt()),
        InkColorPreset("Cobalt Blue", 0xFF2563EB.toInt()),
        InkColorPreset("Emerald", 0xFF059669.toInt()),
        InkColorPreset("Crimson", 0xFFDC2626.toInt()),
        InkColorPreset("Amber", 0xFFD97706.toInt())
    )

    val WIDTH_PRESETS = listOf(
        InkWidthPreset("Fine", 2.4f),
        InkWidthPreset("Medium", 4.4f),
        InkWidthPreset("Bold", 7.6f),
        InkWidthPreset("Marker", 12.2f)
    )

    val ERASER_SIZE_PRESETS = listOf(
        InkEraserPreset("Small", 10f),
        InkEraserPreset("Medium", 22f),
        InkEraserPreset("Large", 40f)
    )

    val PAPER_BG_COLOR = Color(0xFFFBF9F5)
    val PAPER_RULE_COLOR = Color(0xFFD7D3EC)
    val PAPER_MARGIN_COLOR = Color(0xFFE7B8C8)
    val PAPER_GRID_COLOR = Color(0xFFDFDCF0)
    val PAPER_GRAIN_COLOR = Color(0x146C5FA0)

    fun computeDynamicStrokeWidthPx(
        baseWidthPx: Float,
        pressure: Float,
        velocityNormPerSec: Float
    ): Float {
        val safePressure = pressure.coerceIn(0.05f, 1.0f)
        val pressureScale = 0.55f + safePressure * 0.85f
        val safeVel = max(0f, velocityNormPerSec)
        val velocityFactor = 1.0f - min(0.28f, safeVel * 0.14f)
        return max(0.8f, baseWidthPx * pressureScale * velocityFactor)
    }

    /**
     * Evaluates Catmull-Rom spline samples and pressure+velocity variable stroke widths at render time.
     * Never modifies raw captured points.
     */
    fun buildCatmullRomRenderSamples(
        rawPoints: List<InkPoint>,
        canvasWidthPx: Float,
        baseWidthPx: Float,
        subdivisionsPerSegment: Int = 4
    ): List<SmoothedRenderSample> {
        if (rawPoints.isEmpty() || canvasWidthPx <= 0f) return emptyList()

        if (rawPoints.size == 1) {
            val p = rawPoints[0]
            return listOf(
                SmoothedRenderSample(
                    xPx = p.x * canvasWidthPx,
                    yPx = p.y * canvasWidthPx,
                    widthPx = computeDynamicStrokeWidthPx(baseWidthPx, p.pressure, 0f)
                )
            )
        }

        val rawWidths = FloatArray(rawPoints.size)
        for (i in rawPoints.indices) {
            val curr = rawPoints[i]
            var vel = 0f
            if (i > 0) {
                val prev = rawPoints[i - 1]
                val dtSec = max(0.001f, (curr.t - prev.t) / 1000f)
                val dist = hypot(curr.x - prev.x, curr.y - prev.y)
                vel = dist / dtSec
            }
            val targetW = computeDynamicStrokeWidthPx(baseWidthPx, curr.pressure, vel)
            rawWidths[i] = if (i == 0) targetW else rawWidths[i - 1] * 0.45f + targetW * 0.55f
        }

        if (rawPoints.size == 2) {
            return listOf(
                SmoothedRenderSample(rawPoints[0].x * canvasWidthPx, rawPoints[0].y * canvasWidthPx, rawWidths[0]),
                SmoothedRenderSample(rawPoints[1].x * canvasWidthPx, rawPoints[1].y * canvasWidthPx, rawWidths[1])
            )
        }

        val steps = max(1, subdivisionsPerSegment)
        val samples = ArrayList<SmoothedRenderSample>((rawPoints.size - 1) * steps + 1)
        for (i in 0 until rawPoints.size - 1) {
            val p0 = rawPoints[max(0, i - 1)]
            val p1 = rawPoints[i]
            val p2 = rawPoints[i + 1]
            val p3 = rawPoints[min(rawPoints.size - 1, i + 2)]
            val w1 = rawWidths[i]
            val w2 = rawWidths[i + 1]

            val stepStart = if (i == 0) 0 else 1
            for (s in stepStart..steps) {
                val u = s.toFloat() / steps.toFloat()
                val u2 = u * u
                val u3 = u2 * u

                val xNorm = 0.5f * (
                    2f * p1.x +
                        (-p0.x + p2.x) * u +
                        (2f * p0.x - 5f * p1.x + 4f * p2.x - p3.x) * u2 +
                        (-p0.x + 3f * p1.x - 3f * p2.x + p3.x) * u3
                    )
                val yNorm = 0.5f * (
                    2f * p1.y +
                        (-p0.y + p2.y) * u +
                        (2f * p0.y - 5f * p1.y + 4f * p2.y - p3.y) * u2 +
                        (-p0.y + 3f * p1.y - 3f * p2.y + p3.y) * u3
                    )
                samples.add(
                    SmoothedRenderSample(
                        xPx = xNorm * canvasWidthPx,
                        yPx = yNorm * canvasWidthPx,
                        widthPx = w1 + (w2 - w1) * u
                    )
                )
            }
        }
        return samples
    }

    fun DrawScope.drawPaperBackground(background: PageBackground) {
        drawRect(color = PAPER_BG_COLOR)

        // Deterministic subtle paper fiber grain speckles
        val step = 42f
        var gx = 16f
        var row = 0
        while (gx < size.width) {
            var gy = 18f + ((row % 3) * 11f)
            while (gy < size.height) {
                drawCircle(
                    color = PAPER_GRAIN_COLOR,
                    radius = 0.7f,
                    center = Offset(gx, gy)
                )
                gy += step
            }
            gx += step
            row++
        }

        when (background) {
            PageBackground.BLANK -> Unit
            PageBackground.RULED -> {
                val spacing = max(30f, size.width * 0.044f)
                val marginX = size.width * 0.11f
                drawLine(
                    color = PAPER_MARGIN_COLOR,
                    start = Offset(marginX, 0f),
                    end = Offset(marginX, size.height),
                    strokeWidth = 1.4f
                )
                var y = spacing * 1.4f
                while (y < size.height) {
                    drawLine(
                        color = PAPER_RULE_COLOR,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.1f
                    )
                    y += spacing
                }
            }
            PageBackground.GRID -> {
                val cell = max(24f, size.width * 0.036f)
                var x = cell
                while (x < size.width) {
                    drawLine(
                        color = PAPER_GRID_COLOR,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1f
                    )
                    x += cell
                }
                var y = cell
                while (y < size.height) {
                    drawLine(
                        color = PAPER_GRID_COLOR,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f
                    )
                    y += cell
                }
            }
        }
    }

    fun DrawScope.drawInkStroke(
        rawPoints: List<InkPoint>,
        colorArgb: Int,
        baseWidthPx: Float,
        alpha: Float = 1f
    ) {
        if (rawPoints.isEmpty() || size.width <= 0f) return
        val strokeColor = Color(colorArgb).copy(alpha = alpha)
        val widthScale = (size.width / 800f).coerceIn(0.45f, 2.2f)
        val samples = buildCatmullRomRenderSamples(
            rawPoints = rawPoints,
            canvasWidthPx = size.width,
            baseWidthPx = baseWidthPx * widthScale,
            subdivisionsPerSegment = 4
        )
        if (samples.isEmpty()) return
        if (samples.size == 1) {
            val s = samples[0]
            drawCircle(
                color = strokeColor,
                radius = s.widthPx * 0.5f,
                center = Offset(s.xPx, s.yPx)
            )
            return
        }
        for (i in 0 until samples.size - 1) {
            val a = samples[i]
            val b = samples[i + 1]
            drawLine(
                color = strokeColor,
                start = Offset(a.xPx, a.yPx),
                end = Offset(b.xPx, b.yPx),
                strokeWidth = (a.widthPx + b.widthPx) * 0.5f,
                cap = StrokeCap.Round
            )
        }
    }

    private fun lerpInkPoint(a: InkPoint, b: InkPoint, t: Float): InkPoint {
        val clamped = t.coerceIn(0f, 1f)
        val tilt = if (a.tilt != null || b.tilt != null) {
            val at = a.tilt ?: b.tilt ?: 0f
            val bt = b.tilt ?: a.tilt ?: 0f
            at + (bt - at) * clamped
        } else {
            null
        }
        val orientation = if (a.orientation != null || b.orientation != null) {
            val ao = a.orientation ?: b.orientation ?: 0f
            val bo = b.orientation ?: a.orientation ?: 0f
            ao + (bo - ao) * clamped
        } else {
            null
        }
        return InkPoint(
            x = a.x + (b.x - a.x) * clamped,
            y = a.y + (b.y - a.y) * clamped,
            t = a.t + (b.t - a.t) * clamped,
            pressure = a.pressure + (b.pressure - a.pressure) * clamped,
            tilt = tilt,
            orientation = orientation
        )
    }

    private fun appendDistinctPoint(target: MutableList<InkPoint>, pt: InkPoint) {
        if (target.isEmpty()) {
            target.add(pt)
            return
        }
        val last = target[target.lastIndex]
        val dx = pt.x - last.x
        val dy = pt.y - last.y
        if (dx * dx + dy * dy > 1e-10f) {
            target.add(pt)
        }
    }

    fun clipPolylineOutsideCircle(
        points: List<InkPoint>,
        cx: Float,
        cy: Float,
        radius: Float
    ): List<List<InkPoint>> {
        if (points.isEmpty()) return emptyList()
        val rSq = radius * radius

        if (points.size == 1) {
            val p = points[0]
            val dx = p.x - cx
            val dy = p.y - cy
            return if (dx * dx + dy * dy <= rSq) emptyList() else listOf(listOf(p))
        }

        val out = mutableListOf<List<InkPoint>>()
        var current = mutableListOf<InkPoint>()

        fun flushCurrent() {
            if (current.size >= 2) {
                out.add(current)
            }
            current = mutableListOf()
        }

        for (i in 0 until points.size - 1) {
            val a = points[i]
            val b = points[i + 1]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val lenSq = dx * dx + dy * dy
            val fx = a.x - cx
            val fy = a.y - cy

            if (lenSq <= 1e-12f) {
                if (fx * fx + fy * fy > rSq) {
                    appendDistinctPoint(current, a)
                } else {
                    flushCurrent()
                }
                continue
            }

            val bCoef = 2f * (fx * dx + fy * dy)
            val cCoef = fx * fx + fy * fy - rSq
            val disc = bCoef * bCoef - 4f * lenSq * cCoef

            if (disc <= 0f) {
                appendDistinctPoint(current, a)
                appendDistinctPoint(current, b)
                continue
            }

            val sqrtDisc = sqrt(disc)
            val t1 = (-bCoef - sqrtDisc) / (2f * lenSq)
            val t2 = (-bCoef + sqrtDisc) / (2f * lenSq)

            if (t2 <= 0f || t1 >= 1f) {
                appendDistinctPoint(current, a)
                appendDistinctPoint(current, b)
                continue
            }

            if (t1 <= 0f && t2 >= 1f) {
                flushCurrent()
                continue
            }

            if (t1 > 0f) {
                appendDistinctPoint(current, a)
                appendDistinctPoint(current, lerpInkPoint(a, b, t1))
                flushCurrent()
            } else {
                flushCurrent()
            }

            if (t2 < 1f) {
                current = mutableListOf(lerpInkPoint(a, b, t2))
                appendDistinctPoint(current, b)
            }
        }

        flushCurrent()
        return out
    }

    /**
     * Erases only the portions of strokes falling inside the swept circular eraser path,
     * splitting partially erased strokes into clean intact sub-strokes.
     */
    fun eraseStrokesInCircle(
        strokes: List<InkStroke>,
        decodedLookup: (InkStroke) -> List<InkPoint>,
        fromXNorm: Float,
        fromYNorm: Float,
        toXNorm: Float,
        toYNorm: Float,
        eraserRadiusNorm: Float,
        canvasWidthPx: Float
    ): CircleEraseResult {
        val safeW = max(1f, canvasWidthPx)
        val safeRadius = max(1e-4f, eraserRadiusNorm)
        val sweepDist = hypot(toXNorm - fromXNorm, toYNorm - fromYNorm)
        val stepSize = max(0.002f, safeRadius * 0.35f)
        val steps = max(1, ceil((sweepDist / stepSize).toDouble()).toInt())

        val sweepCenters = ArrayList<Offset>(steps + 1)
        for (s in 0..steps) {
            val u = if (steps == 0) 0f else s.toFloat() / steps.toFloat()
            sweepCenters.add(
                Offset(
                    fromXNorm + (toXNorm - fromXNorm) * u,
                    fromYNorm + (toYNorm - fromYNorm) * u
                )
            )
        }

        val sweepMinX = min(fromXNorm, toXNorm) - safeRadius
        val sweepMaxX = max(fromXNorm, toXNorm) + safeRadius
        val sweepMinY = min(fromYNorm, toYNorm) - safeRadius
        val sweepMaxY = max(fromYNorm, toYNorm) + safeRadius

        val removedIds = mutableListOf<String>()
        val addedStrokes = mutableListOf<InkStroke>()

        for (stroke in strokes) {
            if (stroke.isErased) continue
            val pts = decodedLookup(stroke)
            if (pts.isEmpty()) continue

            val halfStrokeNorm = (stroke.baseWidthPx * 0.25f) / safeW
            val effectiveRadius = safeRadius + halfStrokeNorm

            var minX = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY
            for (p in pts) {
                if (p.x < minX) minX = p.x
                if (p.x > maxX) maxX = p.x
                if (p.y < minY) minY = p.y
                if (p.y > maxY) maxY = p.y
            }
            if (
                maxX < sweepMinX - halfStrokeNorm ||
                minX > sweepMaxX + halfStrokeNorm ||
                maxY < sweepMinY - halfStrokeNorm ||
                minY > sweepMaxY + halfStrokeNorm
            ) {
                continue
            }

            var pieces: List<List<InkPoint>> = listOf(pts)
            var touched = false

            for (c in sweepCenters) {
                val nextPieces = mutableListOf<List<InkPoint>>()
                for (piece in pieces) {
                    val clipped = clipPolylineOutsideCircle(piece, c.x, c.y, effectiveRadius)
                    val unchanged = clipped.size == 1 &&
                        clipped[0].size == piece.size &&
                        clipped[0].indices.all { idx -> clipped[0][idx] === piece[idx] }
                    if (unchanged) {
                        nextPieces.add(piece)
                    } else {
                        touched = true
                        nextPieces.addAll(clipped)
                    }
                }
                pieces = nextPieces
                if (pieces.isEmpty()) break
            }

            if (!touched) continue

            removedIds.add(stroke.id)
            for (piece in pieces) {
                if (piece.isEmpty()) continue
                addedStrokes.add(
                    InkStroke(
                        id = UUID.randomUUID().toString(),
                        pageId = stroke.pageId,
                        zOrder = stroke.zOrder,
                        tool = stroke.tool,
                        colorArgb = stroke.colorArgb,
                        baseWidthPx = stroke.baseWidthPx,
                        isErased = false,
                        points = InkPointBlobCodec.encode(piece)
                    )
                )
            }
        }

        return CircleEraseResult(
            removedStrokeIds = removedIds,
            addedStrokes = addedStrokes
        )
    }

    fun renderInkPageOnAndroidCanvas(
        canvas: Canvas,
        rect: RectF,
        background: PageBackground,
        strokes: List<InkStroke>
    ) {
        val width = rect.width()
        val height = rect.height()
        if (width <= 0f || height <= 0f) return

        canvas.save()
        canvas.translate(rect.left, rect.top)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.rgb(251, 249, 245)
        }
        canvas.drawRect(0f, 0f, width, height, bgPaint)

        when (background) {
            PageBackground.BLANK -> Unit
            PageBackground.RULED -> {
                val spacing = max(24f, width * 0.044f)
                val marginPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = AndroidColor.rgb(231, 184, 200)
                    strokeWidth = max(1f, width * 0.002f)
                }
                val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = AndroidColor.rgb(215, 211, 236)
                    strokeWidth = max(1f, width * 0.0016f)
                }
                val marginX = width * 0.11f
                canvas.drawLine(marginX, 0f, marginX, height, marginPaint)
                var y = spacing * 1.4f
                while (y < height) {
                    canvas.drawLine(0f, y, width, y, rulePaint)
                    y += spacing
                }
            }
            PageBackground.GRID -> {
                val cell = max(20f, width * 0.036f)
                val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = AndroidColor.rgb(223, 220, 240)
                    strokeWidth = max(0.8f, width * 0.0014f)
                }
                var x = cell
                while (x < width) {
                    canvas.drawLine(x, 0f, x, height, gridPaint)
                    x += cell
                }
                var y = cell
                while (y < height) {
                    canvas.drawLine(0f, y, width, y, gridPaint)
                    y += cell
                }
            }
        }

        val widthScale = (width / 800f).coerceIn(0.35f, 2.2f)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        val visibleStrokes = strokes
            .filter { !it.isErased }
            .sortedBy { it.zOrder }

        for (stroke in visibleStrokes) {
            val pts = InkPointBlobCodec.decode(stroke.points)
            if (pts.isEmpty()) continue
            val samples = buildCatmullRomRenderSamples(
                rawPoints = pts,
                canvasWidthPx = width,
                baseWidthPx = stroke.baseWidthPx * widthScale,
                subdivisionsPerSegment = 4
            )
            if (samples.isEmpty()) continue
            if (samples.size == 1) {
                dotPaint.color = stroke.colorArgb
                canvas.drawCircle(samples[0].xPx, samples[0].yPx, samples[0].widthPx * 0.5f, dotPaint)
                continue
            }
            strokePaint.color = stroke.colorArgb
            for (i in 0 until samples.size - 1) {
                val a = samples[i]
                val b = samples[i + 1]
                strokePaint.strokeWidth = (a.widthPx + b.widthPx) * 0.5f
                canvas.drawLine(a.xPx, a.yPx, b.xPx, b.yPx, strokePaint)
            }
        }
        canvas.restore()
    }

    /**
     * Generates a compact ~256px PNG thumbnail stored on InkPage.previewPng for NoteCard grid rendering.
     */
    fun generatePreviewPngBytes(
        background: PageBackground,
        strokes: List<InkStroke>,
        widthPx: Int = 256,
        heightPx: Int = 180
    ): ByteArray? {
        val visible = strokes.filter { !it.isErased }
        if (visible.isEmpty()) return null
        return runCatching {
            val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            renderInkPageOnAndroidCanvas(
                canvas = canvas,
                rect = RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()),
                background = background,
                strokes = visible
            )
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 90, out)
            bmp.recycle()
            out.toByteArray()
        }.getOrNull()
    }

    fun computeInkPageExportHeight(
        strokes: List<InkStroke>,
        targetWidthPx: Float,
        minHeightPx: Int = 640
    ): Int {
        var maxYNorm = 0.65f
        for (s in strokes) {
            if (s.isErased) continue
            val pts = InkPointBlobCodec.decode(s.points)
            for (p in pts) {
                if (p.y > maxYNorm) maxYNorm = p.y
            }
        }
        return max(minHeightPx, ((maxYNorm + 0.08f) * targetWidthPx).roundToInt()).coerceAtMost(2400)
    }
}
