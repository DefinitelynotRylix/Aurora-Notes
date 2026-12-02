package com.aurora.notes.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Responsive layout metrics derived from the current Android window width in dp.
 * Supports phones (< 600dp), portrait/medium tablets (600dp..839dp), and
 * landscape/expanded tablets & foldables (>= 840dp) including split-screen & freeform windows.
 */
@Immutable
data class AuroraAdaptiveLayout(
    val screenWidthDp: Int,
    val isTablet: Boolean,
    val isExpandedTablet: Boolean,
    val horizontalPadding: Dp,
    val gridSpacing: Dp,
    val gridMaxWidth: Dp,
    val singleColumnMaxWidth: Dp,
    val editorMaxWidth: Dp,
    val settingsMaxWidth: Dp,
    val dialogMaxWidth: Dp
)

/**
 * Computes the adaptive Masonry grid column count from available container width in dp.
 * - Single Column mode: always 1
 * - Compact phones (< 600dp): 2 columns
 * - Medium tablets / foldables (600dp..879dp): 3 columns
 * - Expanded landscape tablets (>= 880dp): 4 columns
 */
fun computeAdaptiveGridColumnsDp(availableWidthDp: Float, isGridView: Boolean): Int {
    if (!isGridView) return 1
    return when {
        availableWidthDp >= 880f -> 4
        availableWidthDp >= 600f -> 3
        else -> 2
    }
}

@Composable
fun rememberAuroraAdaptiveLayout(): AuroraAdaptiveLayout {
    val widthDp = LocalConfiguration.current.screenWidthDp
    return remember(widthDp) {
        val isTablet = widthDp >= 600
        val isExpandedTablet = widthDp >= 840
        AuroraAdaptiveLayout(
            screenWidthDp = widthDp,
            isTablet = isTablet,
            isExpandedTablet = isExpandedTablet,
            horizontalPadding = when {
                isExpandedTablet -> 28.dp
                isTablet -> 22.dp
                else -> 14.dp
            },
            gridSpacing = if (isTablet) 14.dp else 10.dp,
            gridMaxWidth = 1200.dp,
            singleColumnMaxWidth = 760.dp,
            editorMaxWidth = 840.dp,
            settingsMaxWidth = 780.dp,
            dialogMaxWidth = if (isTablet) 520.dp else 430.dp
        )
    }
}
