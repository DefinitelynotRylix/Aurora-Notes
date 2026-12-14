package com.aurora.notes.ui.components

import kotlin.math.max
import kotlin.math.min

/**
 * Computes single stretching capsule geometry for Aurora Notes' floating pill navigation bar.
 *
 * Visual behavior:
 * - Exactly ONE solid continuous pill capsule (no waist thinning, no middle pinching, no detached droplets).
 * - During travel, the pill stretches slightly along the motion axis (clamped to max ~28% expansion)
 *   and contracts back to normal resting width at the destination button.
 * - Strictly clamped within [0f, containerWidthPx] so it never clips outside the navbar.
 */
object FluidDropPathBuilder {

    /**
     * Zero-allocation capsule bounds computation for high-refresh (60/120fps) draw-phase rendering.
     * Writes `[leftPx, rightPx]` directly into `outBounds` without allocating Path, RoundRect, or wrapper objects.
     */
    fun computeCapsuleBounds(
        dropPos: Float,
        bodyPos: Float,
        tabCount: Int,
        containerWidthPx: Float,
        containerHeightPx: Float,
        outBounds: FloatArray
    ) {
        val safeTabCount = max(1, tabCount)
        val tabWidthPx = containerWidthPx / safeTabCount.toFloat()
        val h = containerHeightPx

        val maxTabIndex = (safeTabCount - 1).toFloat()
        val leadPos = dropPos.coerceIn(-0.08f, maxTabIndex + 0.08f)
        val trailPos = bodyPos.coerceIn(-0.08f, maxTabIndex + 0.08f)

        val minSlot = min(leadPos, trailPos)
        val maxSlot = max(leadPos, trailPos)

        // Single continuous pill stretches slightly along the travel axis (max 24% stretch)
        val naturalSpan = (maxSlot - minSlot) + 1f
        val clampedSpan = naturalSpan.coerceAtMost(1.24f)

        val leftSlot: Float
        val rightSlot: Float
        if (leadPos >= trailPos) {
            val right = minSlot + clampedSpan
            val left = right - clampedSpan
            leftSlot = left
            rightSlot = right
        } else {
            val left = maxSlot + 1f - clampedSpan
            val right = left + clampedSpan
            leftSlot = left
            rightSlot = right
        }

        val minWidthPx = max(h, tabWidthPx * 0.92f).coerceAtMost(containerWidthPx)
        val leftPx = (leftSlot * tabWidthPx).coerceIn(0f, (containerWidthPx - minWidthPx).coerceAtLeast(0f))
        val rightPx = (rightSlot * tabWidthPx).coerceIn(leftPx + minWidthPx, containerWidthPx)
        outBounds[0] = leftPx
        outBounds[1] = rightPx
    }
}
