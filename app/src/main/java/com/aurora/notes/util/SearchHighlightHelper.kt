package com.aurora.notes.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight

/**
 * Pure search match and inline highlighting utilities shared across Note Cards
 * and the in-note Find bar (kept in sync with Web searchHighlight.ts).
 */
object SearchHighlightHelper {

    fun findMatchRanges(text: String, query: String): List<IntRange> {
        val needle = query.trim()
        if (text.isEmpty() || needle.isEmpty()) return emptyList()

        val ranges = mutableListOf<IntRange>()
        var cursor = 0
        while (cursor <= text.length - needle.length) {
            val idx = text.indexOf(needle, startIndex = cursor, ignoreCase = true)
            if (idx == -1) break
            ranges.add(idx until (idx + needle.length))
            cursor = idx + needle.length
        }
        return ranges
    }

    fun stepMatchIndex(current: Int, total: Int, delta: Int): Int {
        if (total <= 0) return -1
        val safeCurrent = if (current < 0 || current >= total) {
            if (delta >= 0) -1 else 0
        } else {
            current
        }
        return ((safeCurrent + delta) % total + total) % total
    }

    fun formatMatchCounter(activeIndex: Int, total: Int): String {
        if (total <= 0) return "0 / 0"
        val clamped = activeIndex.coerceIn(0, total - 1)
        return "${clamped + 1} / $total"
    }

    fun buildHighlightedAnnotatedString(
        text: String,
        query: String,
        matchBackground: Color,
        matchTextColor: Color? = null,
        activeMatchIndex: Int = -1,
        activeMatchBackground: Color = matchBackground,
        activeMatchTextColor: Color? = matchTextColor
    ): AnnotatedString {
        val ranges = findMatchRanges(text, query)
        if (ranges.isEmpty()) return AnnotatedString(text)
        return buildAnnotatedString {
            append(text)
            ranges.forEachIndexed { idx, range ->
                val isActive = idx == activeMatchIndex
                addStyle(
                    style = SpanStyle(
                        background = if (isActive) activeMatchBackground else matchBackground,
                        color = (if (isActive) activeMatchTextColor else matchTextColor) ?: Color.Unspecified,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    start = range.first,
                    end = range.last + 1
                )
            }
        }
    }

    fun applyHighlightsToAnnotatedString(
        base: AnnotatedString,
        query: String,
        matchBackground: Color,
        matchTextColor: Color? = null,
        activeMatchIndex: Int = -1,
        activeMatchBackground: Color = matchBackground,
        activeMatchTextColor: Color? = matchTextColor
    ): AnnotatedString {
        val ranges = findMatchRanges(base.text, query)
        if (ranges.isEmpty()) return base
        return buildAnnotatedString {
            append(base)
            ranges.forEachIndexed { idx, range ->
                val isActive = idx == activeMatchIndex
                addStyle(
                    style = SpanStyle(
                        background = if (isActive) activeMatchBackground else matchBackground,
                        color = (if (isActive) activeMatchTextColor else matchTextColor) ?: Color.Unspecified,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    start = range.first,
                    end = range.last + 1
                )
            }
        }
    }
}
