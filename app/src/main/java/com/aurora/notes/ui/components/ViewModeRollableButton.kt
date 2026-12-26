package com.aurora.notes.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.aurora.notes.ui.theme.AuroraRoyalViolet
import com.aurora.notes.ui.theme.LocalAuroraDarkTheme
import com.aurora.notes.ui.theme.LocalAuroraDynamicColors
import kotlinx.coroutines.launch

private val VIEW_MODE_POPUP_SHAPE = RoundedCornerShape(22.dp)
private val VIEW_MODE_BUTTON_SHAPE = RoundedCornerShape(11.dp)

/**
 * Rollable / expandable view-mode window button replacing the direct Grid/Column toggle.
 * Uses pure GPU-layer scaling from TransformOrigin(1f, 0f) with zero per-frame shadow caster
 * re-tessellation so opening and switching Grid <-> Column stays silky-smooth even in landscape.
 */
@Composable
fun ViewModeRollableButton(
    isGridView: Boolean,
    onSelectGridView: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 36.dp
) {
    val isDarkTheme = LocalAuroraDarkTheme.current
    val isDynamicColors = LocalAuroraDynamicColors.current
    val backdropState = LocalAuroraBackdropState.current
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp

    var isPopupMounted by remember { mutableStateOf(false) }
    var isCommittingSelection by remember { mutableStateOf(false) }
    var highlightedIsGrid by remember(isGridView) { mutableStateOf(isGridView) }
    var anchorBoundsInWindow by remember { mutableStateOf(Rect.Zero) }
    val rollProgress = remember { Animatable(0f) }

    val smoothRollOpenEasing = remember { CubicBezierEasing(0.22f, 0.86f, 0.30f, 1.0f) }
    val smoothRollCloseEasing = remember { CubicBezierEasing(0.32f, 0.0f, 0.68f, 1.0f) }
    val purpleAccent = if (isDynamicColors) {
        MaterialTheme.colorScheme.primary
    } else if (isDarkTheme) Color(0xFFC296FD) else AuroraRoyalViolet
    val primaryText = if (isDarkTheme) Color(0xFFF7EEFC) else Color(0xFF1E1A24)
    val secondaryText = if (isDarkTheme) Color(0xFFA39BAC) else Color(0xFF797487)
    val dividerColor = if (isDarkTheme) {
        Color.White.copy(alpha = 0.11f)
    } else {
        Color(0xFF1E1A24).copy(alpha = 0.09f)
    }
    val selectedRowBg = if (isDynamicColors) {
        MaterialTheme.colorScheme.primary.copy(alpha = if (isDarkTheme) 0.16f else 0.10f)
    } else if (isDarkTheme) {
        Color(0xFFC296FD).copy(alpha = 0.14f)
    } else {
        Color(0xFF5925DC).copy(alpha = 0.10f)
    }

    fun openMenu() {
        if (isCommittingSelection) return
        highlightedIsGrid = isGridView
        backdropState?.invalidate()
        isPopupMounted = true
    }

    fun closeMenuGracefully() {
        if (!isPopupMounted) return
        coroutineScope.launch {
            rollProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 150, easing = smoothRollCloseEasing)
            )
            isPopupMounted = false
            isCommittingSelection = false
        }
    }

    fun selectViewMode(targetIsGrid: Boolean) {
        if (isCommittingSelection) return
        isCommittingSelection = true
        highlightedIsGrid = targetIsGrid
        if (targetIsGrid != isGridView) {
            onSelectGridView(targetIsGrid)
        }
        coroutineScope.launch {
            rollProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 150, easing = smoothRollCloseEasing)
            )
            isPopupMounted = false
            isCommittingSelection = false
        }
    }

    LaunchedEffect(isPopupMounted) {
        if (isPopupMounted) {
            rollProgress.snapTo(0f)
            withFrameNanos { }
            rollProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 200, easing = smoothRollOpenEasing)
            )
        }
    }

    Box(
        modifier = modifier.onGloballyPositioned { coords ->
            anchorBoundsInWindow = coords.boundsInWindow()
        }
    ) {
        Box(
            modifier = Modifier
                .size(buttonSize)
                .frostedAuroraSurface(
                    shape = VIEW_MODE_BUTTON_SHAPE,
                    variant = if (isPopupMounted) FrostedGlassVariant.TINTED else FrostedGlassVariant.NEUTRAL,
                    borderWidth = 0.dp
                )
                .clickable(enabled = !isCommittingSelection) {
                    if (isPopupMounted) {
                        closeMenuGracefully()
                    } else {
                        openMenu()
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isGridView) Icons.Default.GridView else Icons.AutoMirrored.Filled.ViewList,
                    contentDescription = "Switch view mode",
                    tint = if (isPopupMounted) purpleAccent else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(if (buttonSize <= 32.dp) 15.dp else if (buttonSize <= 36.dp) 17.dp else 19.dp)
                )
            }
        }

        if (isPopupMounted) {
            val popupWidthDp = 232.dp
            val popupWidthPx = with(density) { popupWidthDp.toPx() }
            val verticalGapPx = with(density) { 8.dp.toPx() }
            val verticalOffsetPx = with(density) { (buttonSize + 8.dp).roundToPx() }
            val slideLiftPx = with(density) { 8.dp.toPx() }
            val maxPopupHeight = (screenHeightDp - 80).coerceAtLeast(140).dp
            val popupOriginInMainWindow = remember(anchorBoundsInWindow, popupWidthPx, verticalGapPx, layoutDirection) {
                if (anchorBoundsInWindow == Rect.Zero) {
                    null
                } else {
                    val leftX = if (layoutDirection == LayoutDirection.Rtl) {
                        anchorBoundsInWindow.left
                    } else {
                        anchorBoundsInWindow.right - popupWidthPx
                    }
                    Offset(leftX, anchorBoundsInWindow.bottom + verticalGapPx)
                }
            }
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, verticalOffsetPx),
                onDismissRequest = {
                    if (!isCommittingSelection) {
                        closeMenuGracefully()
                    }
                },
                properties = PopupProperties(focusable = true)
            ) {
                Box(
                    modifier = Modifier
                        .width(popupWidthDp)
                        .heightIn(max = maxPopupHeight)
                        .graphicsLayer {
                            val p = rollProgress.value.coerceIn(0f, 1f)
                            transformOrigin = TransformOrigin(1f, 0f)
                            scaleX = 0.96f + (0.04f * p)
                            scaleY = 0.86f + (0.14f * p)
                            translationY = -slideLiftPx * (1f - p)
                            alpha = p
                        }
                        .frostedAuroraOverlaySurface(
                            shape = VIEW_MODE_POPUP_SHAPE,
                            windowOriginInBackdrop = popupOriginInMainWindow
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isCommittingSelection) {
                                    closeMenuGracefully()
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (highlightedIsGrid) Icons.Default.GridView else Icons.AutoMirrored.Filled.ViewList,
                                contentDescription = null,
                                tint = primaryText,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Switch view",
                                    color = primaryText,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    lineHeight = 18.sp
                                )
                                Text(
                                    text = if (highlightedIsGrid) "Grid view" else "Column view",
                                    color = secondaryText,
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowUp,
                                contentDescription = "Collapse view menu",
                                tint = secondaryText,
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer { rotationZ = 180f * (1f - rollProgress.value.coerceIn(0f, 1f)) }
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                            thickness = 1.dp,
                            color = dividerColor
                        )

                        RollableViewOptionRow(
                            label = "Grid view",
                            isSelected = highlightedIsGrid,
                            accentColor = purpleAccent,
                            defaultTextColor = primaryText,
                            selectedBg = selectedRowBg,
                            enabled = !isCommittingSelection,
                            onClick = { selectViewMode(targetIsGrid = true) }
                        )

                        RollableViewOptionRow(
                            label = "Column view",
                            isSelected = !highlightedIsGrid,
                            accentColor = purpleAccent,
                            defaultTextColor = primaryText,
                            selectedBg = selectedRowBg,
                            enabled = !isCommittingSelection,
                            onClick = { selectViewMode(targetIsGrid = false) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RollableViewOptionRow(
    label: String,
    isSelected: Boolean,
    accentColor: Color,
    defaultTextColor: Color,
    selectedBg: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isSelected) Modifier.background(selectedBg) else Modifier)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = if (isSelected) accentColor else defaultTextColor,
            fontSize = 14.5.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
        )

        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "$label selected",
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
