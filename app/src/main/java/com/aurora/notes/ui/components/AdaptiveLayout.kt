package com.aurora.notes.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Responsive layout metrics derived from the current Android window width & height in dp.
 * Supports portrait phones (< 600dp), horizontal phones / medium tablets (600dp..839dp),
 * and landscape/expanded tablets & foldables (>= 840dp) including split-screen & freeform windows.
 */
@Immutable
data class AuroraAdaptiveLayout(
    val screenWidthDp: Int,
    val screenHeightDp: Int,
    val isTablet: Boolean,
    val isExpandedTablet: Boolean,
    val isCompactHeightLandscape: Boolean,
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
    val config = LocalConfiguration.current
    val widthDp = config.screenWidthDp
    val heightDp = config.screenHeightDp
    return remember(widthDp, heightDp) {
        val isCompactLandscapeWindow = widthDp > heightDp && heightDp in 1..519
        val isTablet = widthDp >= 600 || isCompactLandscapeWindow
        val isExpandedTablet = widthDp >= 840
        val isCompactHeightLandscape = isCompactLandscapeWindow || (isTablet && heightDp in 1..519)
        AuroraAdaptiveLayout(
            screenWidthDp = widthDp,
            screenHeightDp = heightDp,
            isTablet = isTablet,
            isExpandedTablet = isExpandedTablet,
            isCompactHeightLandscape = isCompactHeightLandscape,
            horizontalPadding = when {
                isCompactHeightLandscape -> 14.dp
                isExpandedTablet -> 28.dp
                isTablet -> 22.dp
                else -> 14.dp
            },
            gridSpacing = if (isCompactHeightLandscape) 10.dp else if (isTablet) 14.dp else 10.dp,
            gridMaxWidth = 1200.dp,
            singleColumnMaxWidth = 760.dp,
            editorMaxWidth = 840.dp,
            settingsMaxWidth = 780.dp,
            dialogMaxWidth = if (isTablet) 480.dp else 380.dp
        )
    }
}
