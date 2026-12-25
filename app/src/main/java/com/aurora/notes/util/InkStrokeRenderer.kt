package com.aurora.notes.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path as AndroidPath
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

data class InkStrokeBounds(
    val minX: Float,
    val minY: Float,
    val maxX: Float,
    val maxY: Float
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

    const val MIN_CANVAS_ZOOM = 0.40f
    const val MAX_CANVAS_ZOOM = 2.50f
    const val DEFAULT_CANVAS_ZOOM = 1.00f
    const val CANVAS_ZOOM_STEP = 0.15f
    const val VIRTUAL_CANVAS_MAX_X_NORM = 1f / MIN_CANVAS_ZOOM // 2.5x wider canvas
    const val VIRTUAL_CANVAS_MAX_Y_NORM = 6.0f

    fun clampCanvasZoom(zoom: Float): Float {
        if (!zoom.isFinite()) return DEFAULT_CANVAS_ZOOM
        val rounded = (zoom * 100f).roundToInt() / 100f
        return rounded.coerceIn(MIN_CANVAS_ZOOM, MAX_CANVAS_ZOOM)
    }

    fun clampContinuousCanvasZoom(zoom: Float): Float {
        if (!zoom.isFinite()) return DEFAULT_CANVAS_ZOOM
        return zoom.coerceIn(MIN_CANVAS_ZOOM, MAX_CANVAS_ZOOM)
    }

    fun clampCanvasPan(
        panXNorm: Float,
        panYNorm: Float,
        zoomScale: Float,
        viewportAspectHeightOverWidth: Float
    ): Offset {
        val safeZoom = clampContinuousCanvasZoom(zoomScale)
        val aspect = if (viewportAspectHeightOverWidth.isFinite()) max(0.25f, viewportAspectHeightOverWidth) else 1.25f
        val visibleWidthNorm = 1f / safeZoom
        val visibleHeightNorm = aspect / safeZoom
        val maxPanX = max(0f, VIRTUAL_CANVAS_MAX_X_NORM - visibleWidthNorm)
        val maxPanY = max(0f, VIRTUAL_CANVAS_MAX_Y_NORM - visibleHeightNorm)
        val safeX = if (panXNorm.isFinite()) panXNorm.coerceIn(0f, maxPanX) else 0f
        val safeY = if (panYNorm.isFinite()) panYNorm.coerceIn(0f, maxPanY) else 0f
        return Offset(safeX, safeY)
    }

    data class PinchZoomPanResult(
        val zoomScale: Float,
        val panXNorm: Float,
        val panYNorm: Float
    )

    fun computePinchZoomAndPan(
        prevDistPx: Float,
        currDistPx: Float,
        prevMidScreenPx: Offset,
        currMidScreenPx: Offset,
        currentZoom: Float,
        currentPanXNorm: Float,
        currentPanYNorm: Float,
        viewportWidthPx: Float,
        viewportHeightPx: Float
    ): PinchZoomPanResult {
        val safeCurrentZoom = clampContinuousCanvasZoom(currentZoom)
        val safeW = max(1f, if (viewportWidthPx.isFinite()) viewportWidthPx else 800f)
        val safeH = max(1f, if (viewportHeightPx.isFinite()) viewportHeightPx else 600f)
        val aspect = safeH / safeW

        if (
            !prevDistPx.isFinite() ||
            !currDistPx.isFinite() ||
            prevDistPx < 4f ||
            currDistPx <= 0f ||
            !prevMidScreenPx.x.isFinite() ||
            !prevMidScreenPx.y.isFinite() ||
            !currMidScreenPx.x.isFinite() ||
            !currMidScreenPx.y.isFinite()
        ) {
            val clampedCurrent = clampCanvasPan(currentPanXNorm, currentPanYNorm, safeCurrentZoom, aspect)
            return PinchZoomPanResult(safeCurrentZoom, clampedCurrent.x, clampedCurrent.y)
        }

        val worldMidX = prevMidScreenPx.x / (safeW * safeCurrentZoom) + currentPanXNorm
        val worldMidY = prevMidScreenPx.y / (safeW * safeCurrentZoom) + currentPanYNorm
        val nextZoom = clampContinuousCanvasZoom(safeCurrentZoom * (currDistPx / prevDistPx))
        val rawPanX = worldMidX - currMidScreenPx.x / (safeW * nextZoom)
        val rawPanY = worldMidY - currMidScreenPx.y / (safeW * nextZoom)
        val clampedPan = clampCanvasPan(rawPanX, rawPanY, nextZoom, aspect)
        return PinchZoomPanResult(nextZoom, clampedPan.x, clampedPan.y)
    }

    fun computeDynamicStrokeWidthPx(
        baseWidthPx: Float,
        pressure: Float,
        velocityNormPerSec: Float
    ): Float {
        val safeBase = if (baseWidthPx.isFinite() && baseWidthPx > 0f) baseWidthPx else 1f
        val safePressure = (if (pressure.isFinite()) pressure else 0.5f).coerceIn(0.05f, 1.0f)
        val pressureScale = 0.36f + Math.pow(safePressure.toDouble(), 0.85).toFloat() * 1.18f
        val safeVel = max(0f, if (velocityNormPerSec.isFinite()) velocityNormPerSec else 0f)
        // Smooth asymptotic velocity taper: ~1.12x slow -> ~0.85x normal -> ~0.46x fast flick
        val velocityFactor = 0.46f + 0.66f / (1f + safeVel * 0.85f)
        return max(0.65f, safeBase * pressureScale * velocityFactor)
    }

    /**
     * Computes smoothed instantaneous velocities (normalized canvas-widths per second)
     * using a minimum 4ms lookback window so coalesced events do not cause velocity spikes.
     */
    fun computeSmoothedPointVelocities(rawPoints: List<InkPoint>): FloatArray {
        val n = rawPoints.size
        if (n == 0) return FloatArray(0)
        if (n == 1) return FloatArray(1) { 0f }

        val velocities = FloatArray(n)
        var smoothedVel = 0f

        for (i in 1 until n) {
            val curr = rawPoints[i]
            var refIdx = i - 1
            var dist = 0f
            var dtSec = 0f
            val minIdx = max(0, i - 6)
            for (j in (i - 1) downTo minIdx) {
                val pNext = rawPoints[j + 1]
                val pPrev = rawPoints[j]
                dist += hypot(pNext.x - pPrev.x, pNext.y - pPrev.y)
                dtSec = (curr.t - pPrev.t) / 1000f
                refIdx = j
                if (dtSec >= 0.004f) break
            }
            val safeDt = max(0.004f, dtSec)
            val instVel = if (dist.isFinite()) dist / safeDt else 0f
            smoothedVel = if (i == 1 && refIdx == 0) {
                instVel
            } else {
                smoothedVel * 0.62f + instVel * 0.38f
            }
            velocities[i] = smoothedVel
        }

        velocities[0] = min(velocities[1] * 0.65f, 1.5f)
        return velocities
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

        val velocities = computeSmoothedPointVelocities(rawPoints)
        val rawWidths = FloatArray(rawPoints.size)
        for (i in rawPoints.indices) {
            val targetW = computeDynamicStrokeWidthPx(baseWidthPx, rawPoints[i].pressure, velocities[i])
            rawWidths[i] = if (i == 0) targetW else rawWidths[i - 1] * 0.38f + targetW * 0.62f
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

    fun computeInkPointsBounds(points: List<InkPoint>): InkStrokeBounds? {
        if (points.isEmpty()) return null
        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (i in points.indices) {
            val p = points[i]
            if (p.x < minX) minX = p.x
            if (p.x > maxX) maxX = p.x
            if (p.y < minY) minY = p.y
            if (p.y > maxY) maxY = p.y
        }
        return InkStrokeBounds(minX = minX, minY = minY, maxX = maxX, maxY = maxY)
    }

    fun isStrokeBoundsVisible(
        bounds: InkStrokeBounds?,
        viewMinX: Float,
        viewMinY: Float,
        viewMaxX: Float,
        viewMaxY: Float,
        paddingNorm: Float = 0.02f
    ): Boolean {
        if (bounds == null) return false
        return !(
            bounds.maxX + paddingNorm < viewMinX ||
                bounds.minX - paddingNorm > viewMaxX ||
                bounds.maxY + paddingNorm < viewMinY ||
                bounds.minY - paddingNorm > viewMaxY
            )
    }

    /**
     * Draws smoothed unit-space stroke samples onto a native Android Canvas using
     * sub-pixel chord skipping + quantized-width Path batching so dense strokes draw
     * in a handful of GPU paths instead of hundreds of overlapping drawLine calls.
     */
    fun drawUnitSamplesToAndroidCanvas(
        canvas: Canvas,
        unitSamples: List<SmoothedRenderSample>,
        colorArgb: Int,
        pixelsPerUnit: Float,
        offsetXPx: Float,
        offsetYPx: Float,
        widthScaleMul: Float,
        strokePaint: Paint,
        dotPaint: Paint,
        pathBuffer: AndroidPath,
        minSegmentStepPx: Float = 1.2f
    ) {
        if (unitSamples.isEmpty()) return
        if (unitSamples.size == 1) {
            val s = unitSamples[0]
            dotPaint.color = colorArgb
            canvas.drawCircle(
                s.xPx * pixelsPerUnit + offsetXPx,
                s.yPx * pixelsPerUnit + offsetYPx,
                max(0.8f, s.widthPx * widthScaleMul) * 0.5f,
                dotPaint
            )
            return
        }

        strokePaint.color = colorArgb
        val minStepSq = minSegmentStepPx * minSegmentStepPx

        fun quantizeBucket(wPx: Float): Float = (max(0.65f, wPx) * 5f).roundToInt() * 0.2f

        val first = unitSamples[0]
        var lastDrawnX = first.xPx * pixelsPerUnit + offsetXPx
        var lastDrawnY = first.yPx * pixelsPerUnit + offsetYPx
        var activeBucketW = quantizeBucket(((first.widthPx + unitSamples[1].widthPx) * 0.5f) * widthScaleMul)
        pathBuffer.rewind()
        pathBuffer.moveTo(lastDrawnX, lastDrawnY)
        var segmentCountInPath = 0

        val lastIdx = unitSamples.lastIndex
        for (i in 1..lastIdx) {
            val cur = unitSamples[i]
            val cx = cur.xPx * pixelsPerUnit + offsetXPx
            val cy = cur.yPx * pixelsPerUnit + offsetYPx
            val dx = cx - lastDrawnX
            val dy = cy - lastDrawnY
            val distSq = dx * dx + dy * dy
            val segW = quantizeBucket(cur.widthPx * widthScaleMul)

            // Skip redundant micro-points on zoomed-out scribbles unless endpoint or width changed
            if (i < lastIdx && distSq < minStepSq && segW == activeBucketW) {
                continue
            }

            if (segW != activeBucketW && segmentCountInPath > 0) {
                // Connect smoothly across width transition, flush current path, start next width bucket
                pathBuffer.lineTo(cx, cy)
                strokePaint.strokeWidth = activeBucketW
                canvas.drawPath(pathBuffer, strokePaint)
                pathBuffer.rewind()
                pathBuffer.moveTo(cx, cy)
                activeBucketW = segW
                segmentCountInPath = 0
            } else {
                pathBuffer.lineTo(cx, cy)
                segmentCountInPath++
            }
            lastDrawnX = cx
            lastDrawnY = cy
        }

        if (segmentCountInPath > 0) {
            strokePaint.strokeWidth = activeBucketW
            canvas.drawPath(pathBuffer, strokePaint)
        }
    }

    fun drawPaperBackgroundToAndroidCanvas(
        canvas: Canvas,
        width: Float,
        height: Float,
        background: PageBackground,
        zoomScale: Float = 1f,
        panXNorm: Float = 0f,
        panYNorm: Float = 0f,
        bgPaint: Paint,
        grainPaint: Paint,
        marginPaint: Paint,
        rulePaint: Paint,
        gridPaint: Paint
    ) {
        if (width <= 0f || height <= 0f) return
        bgPaint.color = 0xFFFBF9F5.toInt()
        canvas.drawRect(0f, 0f, width, height, bgPaint)

        val safeZoom = clampContinuousCanvasZoom(zoomScale)
        val pixelsPerUnit = max(1f, width * safeZoom)
        val originXPx = -panXNorm * pixelsPerUnit
        val originYPx = -panYNorm * pixelsPerUnit

        // Subtle world-locked grain dots
        grainPaint.color = 0x146C5FA0
        val step = max(18f, 42f * safeZoom)
        val startCol = kotlin.math.floor((panXNorm * pixelsPerUnit) / step).toInt()
        val endCol = kotlin.math.ceil((panXNorm * pixelsPerUnit + width) / step).toInt()
        val startRow = kotlin.math.floor((panYNorm * pixelsPerUnit) / step).toInt()
        val endRow = kotlin.math.ceil((panYNorm * pixelsPerUnit + height) / step).toInt()
        val grainR = max(0.5f, 0.7f * safeZoom)
        for (col in startCol..endCol) {
            val gx = originXPx + col * step + 16f * safeZoom
            if (gx < 0f || gx > width) continue
            val colOffset = (((col % 3) + 3) % 3) * 11f * safeZoom
            for (r in startRow..endRow) {
                val gy = originYPx + r * step + 18f * safeZoom + colOffset
                if (gy in 0f..height) {
                    canvas.drawCircle(gx, gy, grainR, grainPaint)
                }
            }
        }

        when (background) {
            PageBackground.BLANK -> Unit
            PageBackground.RULED -> {
                val worldSpacing = max(0.044f, 30f / max(1f, width))
                val screenSpacing = max(12f, worldSpacing * pixelsPerUnit)
                val marginX = originXPx + 0.11f * pixelsPerUnit
                if (marginX in -4f..(width + 4f)) {
                    marginPaint.color = 0xFFE7B8C8.toInt()
                    marginPaint.strokeWidth = max(0.8f, 1.4f * safeZoom)
                    canvas.drawLine(marginX, 0f, marginX, height, marginPaint)
                }
                rulePaint.color = 0xFFD7D3EC.toInt()
                rulePaint.strokeWidth = max(0.7f, 1.1f * safeZoom)
                val firstIdx = max(0, kotlin.math.floor((panYNorm - worldSpacing * 1.4f) / worldSpacing).toInt())
                var idx = firstIdx
                while (true) {
                    val wy = worldSpacing * 1.4f + idx * worldSpacing
                    val sy = (wy - panYNorm) * pixelsPerUnit
                    if (sy > height + screenSpacing) break
                    if (sy >= -2f) {
                        canvas.drawLine(0f, sy, width, sy, rulePaint)
                    }
                    idx++
                }
            }
            PageBackground.GRID -> {
                val worldCell = max(0.036f, 24f / max(1f, width))
                val screenCell = max(10f, worldCell * pixelsPerUnit)
                gridPaint.color = 0xFFDFDCF0.toInt()
                gridPaint.strokeWidth = max(0.6f, 1f * safeZoom)
                var colIdx = max(1, kotlin.math.floor(panXNorm / worldCell).toInt())
                while (true) {
                    val wx = colIdx * worldCell
                    val sx = (wx - panXNorm) * pixelsPerUnit
                    if (sx > width + screenCell) break
                    if (sx >= -2f) {
                        canvas.drawLine(sx, 0f, sx, height, gridPaint)
                    }
                    colIdx++
                }
                var rowIdx = max(1, kotlin.math.floor(panYNorm / worldCell).toInt())
                while (true) {
                    val wy = rowIdx * worldCell
                    val sy = (wy - panYNorm) * pixelsPerUnit
                    if (sy > height + screenCell) break
                    if (sy >= -2f) {
                        canvas.drawLine(0f, sy, width, sy, gridPaint)
                    }
                    rowIdx++
                }
            }
        }
    }

    fun DrawScope.drawPaperBackground(
        background: PageBackground,
        zoomScale: Float = 1f,
        panXNorm: Float = 0f,
        panYNorm: Float = 0f
    ) {
        drawRect(color = PAPER_BG_COLOR)
        val safeZoom = clampContinuousCanvasZoom(zoomScale)
        val pixelsPerUnit = max(1f, size.width * safeZoom)
        val originXPx = -panXNorm * pixelsPerUnit
        val originYPx = -panYNorm * pixelsPerUnit

        // Deterministic subtle paper fiber grain speckles anchored to world grid
        val step = max(18f, 42f * safeZoom)
        val startCol = kotlin.math.floor((panXNorm * pixelsPerUnit) / step).toInt()
        val endCol = kotlin.math.ceil((panXNorm * pixelsPerUnit + size.width) / step).toInt()
        val startRow = kotlin.math.floor((panYNorm * pixelsPerUnit) / step).toInt()
        val endRow = kotlin.math.ceil((panYNorm * pixelsPerUnit + size.height) / step).toInt()
        for (col in startCol..endCol) {
            val gx = originXPx + col * step + 16f * safeZoom
            if (gx < 0f || gx > size.width) continue
            val colOffset = (((col % 3) + 3) % 3) * 11f * safeZoom
            for (r in startRow..endRow) {
                val gy = originYPx + r * step + 18f * safeZoom + colOffset
                if (gy in 0f..size.height) {
                    drawCircle(
                        color = PAPER_GRAIN_COLOR,
                        radius = max(0.5f, 0.7f * safeZoom),
                        center = Offset(gx, gy)
                    )
                }
            }
        }

        when (background) {
            PageBackground.BLANK -> Unit
            PageBackground.RULED -> {
                val worldSpacing = max(0.044f, 30f / max(1f, size.width))
                val screenSpacing = max(12f, worldSpacing * pixelsPerUnit)
                val marginX = originXPx + 0.11f * pixelsPerUnit
                if (marginX in -4f..(size.width + 4f)) {
                    drawLine(
                        color = PAPER_MARGIN_COLOR,
                        start = Offset(marginX, 0f),
                        end = Offset(marginX, size.height),
                        strokeWidth = max(0.8f, 1.4f * safeZoom)
                    )
                }
                val firstIdx = max(0, kotlin.math.floor((panYNorm - worldSpacing * 1.4f) / worldSpacing).toInt())
                var idx = firstIdx
                while (true) {
                    val wy = worldSpacing * 1.4f + idx * worldSpacing
                    val sy = (wy - panYNorm) * pixelsPerUnit
                    if (sy > size.height + screenSpacing) break
                    if (sy >= -2f) {
                        drawLine(
                            color = PAPER_RULE_COLOR,
                            start = Offset(0f, sy),
                            end = Offset(size.width, sy),
                            strokeWidth = max(0.7f, 1.1f * safeZoom)
                        )
                    }
                    idx++
                }
            }
            PageBackground.GRID -> {
                val worldCell = max(0.036f, 24f / max(1f, size.width))
                val screenCell = max(10f, worldCell * pixelsPerUnit)
                var colIdx = max(1, kotlin.math.floor(panXNorm / worldCell).toInt())
                while (true) {
                    val wx = colIdx * worldCell
                    val sx = (wx - panXNorm) * pixelsPerUnit
                    if (sx > size.width + screenCell) break
                    if (sx >= -2f) {
                        drawLine(
                            color = PAPER_GRID_COLOR,
                            start = Offset(sx, 0f),
                            end = Offset(sx, size.height),
                            strokeWidth = max(0.6f, 1f * safeZoom)
                        )
                    }
                    colIdx++
                }
                var rowIdx = max(1, kotlin.math.floor(panYNorm / worldCell).toInt())
                while (true) {
                    val wy = rowIdx * worldCell
                    val sy = (wy - panYNorm) * pixelsPerUnit
                    if (sy > size.height + screenCell) break
                    if (sy >= -2f) {
                        drawLine(
                            color = PAPER_GRID_COLOR,
                            start = Offset(0f, sy),
                            end = Offset(size.width, sy),
                            strokeWidth = max(0.6f, 1f * safeZoom)
                        )
                    }
                    rowIdx++
                }
            }
        }
    }

    fun DrawScope.drawInkStroke(
        rawPoints: List<InkPoint>,
        colorArgb: Int,
        baseWidthPx: Float,
        alpha: Float = 1f,
        zoomScale: Float = 1f,
        panXNorm: Float = 0f,
        panYNorm: Float = 0f
    ) {
        if (rawPoints.isEmpty() || size.width <= 0f) return
        val safeZoom = clampContinuousCanvasZoom(zoomScale)
        val pixelsPerUnit = size.width * safeZoom
        val strokeColor = Color(colorArgb).copy(alpha = alpha)
        val widthScale = (size.width / 800f).coerceIn(0.45f, 2.2f)
        val samples = buildCatmullRomRenderSamples(
            rawPoints = rawPoints,
            canvasWidthPx = pixelsPerUnit,
            baseWidthPx = baseWidthPx * widthScale * safeZoom,
            subdivisionsPerSegment = 4
        )
        if (samples.isEmpty()) return
        val offsetXPx = -panXNorm * pixelsPerUnit
        val offsetYPx = -panYNorm * pixelsPerUnit
        if (samples.size == 1) {
            val s = samples[0]
            drawCircle(
                color = strokeColor,
                radius = s.widthPx * 0.5f,
                center = Offset(s.xPx + offsetXPx, s.yPx + offsetYPx)
            )
            return
        }
        for (i in 0 until samples.size - 1) {
            val a = samples[i]
            val b = samples[i + 1]
            drawLine(
                color = strokeColor,
                start = Offset(a.xPx + offsetXPx, a.yPx + offsetYPx),
                end = Offset(b.xPx + offsetXPx, b.yPx + offsetYPx),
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
        if (!cx.isFinite() || !cy.isFinite() || !radius.isFinite() || radius <= 0f) {
            return listOf(points)
        }
        val rSq = radius * radius

        if (points.size == 1) {
            val p = points[0]
            val dx = p.x - cx
            val dy = p.y - cy
            return if (dx * dx + dy * dy <= rSq) emptyList() else listOf(listOf(p))
        }

        // Fast intersection check: return exact original polyline untouched if no segment enters the circle
        var anyIntersection = false
        for (i in 0 until points.size - 1) {
            val a = points[i]
            val b = points[i + 1]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val lenSq = dx * dx + dy * dy
            val fx = a.x - cx
            val fy = a.y - cy
            if (lenSq <= 1e-12f) {
                if (fx * fx + fy * fy <= rSq) {
                    anyIntersection = true
                    break
                }
                continue
            }
            val bCoef = 2f * (fx * dx + fy * dy)
            val cCoef = fx * fx + fy * fy - rSq
            val disc = bCoef * bCoef - 4f * lenSq * cCoef
            if (disc > 0f) {
                val sqrtDisc = sqrt(disc)
                val t1 = (-bCoef - sqrtDisc) / (2f * lenSq)
                val t2 = (-bCoef + sqrtDisc) / (2f * lenSq)
                if (t2 > 0f && t1 < 1f) {
                    anyIntersection = true
                    break
                }
            }
        }
        if (!anyIntersection) {
            return listOf(points)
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
        canvasWidthPx: Float,
        boundsLookup: ((InkStroke) -> InkStrokeBounds?)? = null
    ): CircleEraseResult {
        if (
            !fromXNorm.isFinite() ||
            !fromYNorm.isFinite() ||
            !toXNorm.isFinite() ||
            !toYNorm.isFinite() ||
            !eraserRadiusNorm.isFinite()
        ) {
            return CircleEraseResult(emptyList(), emptyList())
        }
        val safeW = max(1f, if (canvasWidthPx.isFinite()) canvasWidthPx else 800f)
        val safeRadius = max(1e-4f, eraserRadiusNorm)
        val sweepDist = hypot(toXNorm - fromXNorm, toYNorm - fromYNorm)
        val stepSize = max(0.003f, safeRadius * 0.40f)
        val steps = ceil((sweepDist / stepSize).toDouble()).toInt().coerceIn(1, 32)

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
            val halfStrokeNorm = (stroke.baseWidthPx * 0.25f) / safeW
            val cachedBounds = boundsLookup?.invoke(stroke)
            if (cachedBounds != null) {
                if (
                    cachedBounds.maxX < sweepMinX - halfStrokeNorm ||
                    cachedBounds.minX > sweepMaxX + halfStrokeNorm ||
                    cachedBounds.maxY < sweepMinY - halfStrokeNorm ||
                    cachedBounds.minY > sweepMaxY + halfStrokeNorm
                ) {
                    continue
                }
            }
            val pts = decodedLookup(stroke)
            if (pts.isEmpty()) continue

            val effectiveRadius = safeRadius + halfStrokeNorm

            if (cachedBounds == null) {
                val computedBounds = computeInkPointsBounds(pts) ?: continue
                if (
                    computedBounds.maxX < sweepMinX - halfStrokeNorm ||
                    computedBounds.minX > sweepMaxX + halfStrokeNorm ||
                    computedBounds.maxY < sweepMinY - halfStrokeNorm ||
                    computedBounds.minY > sweepMaxY + halfStrokeNorm
                ) {
                    continue
                }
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
        strokes: List<InkStroke>,
        subdivisionsPerSegment: Int = 4,
        minSegmentStepPx: Float = 1.0f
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

        val visibleStrokes = strokes
            .filter { !it.isErased }
            .sortedBy { it.zOrder }

        var maxXNorm = 1.0f
        val decodedPairs = ArrayList<Pair<InkStroke, List<InkPoint>>>(visibleStrokes.size)
        for (stroke in visibleStrokes) {
            val pts = InkPointBlobCodec.decode(stroke.points)
            if (pts.isEmpty()) continue
            for (p in pts) {
                if (p.x > maxXNorm) maxXNorm = p.x
            }
            decodedPairs.add(stroke to pts)
        }
        val contentSpanX = max(1f, if (maxXNorm > 1.02f) min(VIRTUAL_CANVAS_MAX_X_NORM, maxXNorm + 0.05f) else 1f)
        val exportWidthPx = width / contentSpanX
        val widthScale = (exportWidthPx / 800f).coerceIn(0.35f, 2.2f)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        val pathBuffer = AndroidPath()

        for ((stroke, pts) in decodedPairs) {
            val unitSamples = buildCatmullRomRenderSamples(
                rawPoints = pts,
                canvasWidthPx = 1f,
                baseWidthPx = stroke.baseWidthPx,
                subdivisionsPerSegment = subdivisionsPerSegment
            )
            if (unitSamples.isEmpty()) continue
            drawUnitSamplesToAndroidCanvas(
                canvas = canvas,
                unitSamples = unitSamples,
                colorArgb = stroke.colorArgb,
                pixelsPerUnit = exportWidthPx,
                offsetXPx = 0f,
                offsetYPx = 0f,
                widthScaleMul = widthScale,
                strokePaint = strokePaint,
                dotPaint = dotPaint,
                pathBuffer = pathBuffer,
                minSegmentStepPx = minSegmentStepPx
            )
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
                strokes = visible,
                subdivisionsPerSegment = 1,
                minSegmentStepPx = 1.4f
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
