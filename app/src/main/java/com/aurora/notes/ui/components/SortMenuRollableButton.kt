package com.aurora.notes.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.aurora.notes.ui.theme.AuroraRoyalViolet
import com.aurora.notes.ui.theme.LocalAuroraDarkTheme
import com.aurora.notes.ui.theme.LocalAuroraDynamicColors
import com.aurora.notes.util.NoteSortOption
import kotlinx.coroutines.launch

private val SORT_POPUP_SHAPE = RoundedCornerShape(22.dp)
private val SORT_BUTTON_SHAPE = RoundedCornerShape(11.dp)

/**
 * Rollable sort-mode popup button matching ViewModeRollableButton's GPU-layer scaling transition.
 */
@Composable
fun SortMenuRollableButton(
    sortOption: NoteSortOption,
    onSelectSortOption: (NoteSortOption) -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 36.dp
) {
    val isDarkTheme = LocalAuroraDarkTheme.current
    val isDynamicColors = LocalAuroraDynamicColors.current
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp

    var isPopupMounted by remember { mutableStateOf(false) }
    var isCommittingSelection by remember { mutableStateOf(false) }
    var highlightedOption by remember(sortOption) { mutableStateOf(sortOption) }
    val rollProgress = remember { Animatable(0f) }

    val smoothRollOpenEasing = remember { CubicBezierEasing(0.22f, 0.86f, 0.30f, 1.0f) }
    val smoothRollCloseEasing = remember { CubicBezierEasing(0.32f, 0.0f, 0.68f, 1.0f) }
    val purpleAccent = if (isDynamicColors) {
        MaterialTheme.colorScheme.primary
    } else if (isDarkTheme) Color(0xFFC296FD) else AuroraRoyalViolet
    val cardBackground = if (isDynamicColors) {
        MaterialTheme.colorScheme.surface
    } else if (isDarkTheme) Color(0xFF211B2B) else Color(0xFFFFFFFF)
    val cardBorder = if (isDynamicColors) {
        MaterialTheme.colorScheme.outlineVariant
    } else if (isDarkTheme) Color(0xFF3E3254) else Color(0xFFE3CFF9)
    val cardBorderStroke = remember(cardBorder) { BorderStroke(1.2.dp, cardBorder) }
    val primaryText = if (isDarkTheme) Color(0xFFF7EEFC) else Color(0xFF1E1A24)
    val secondaryText = if (isDarkTheme) Color(0xFFA39BAC) else Color(0xFF797487)
    val dividerColor = if (isDynamicColors) {
        MaterialTheme.colorScheme.outlineVariant
    } else if (isDarkTheme) Color(0xFF342A45) else Color(0xFFEDE4FA)
    val isCustomSort = sortOption != NoteSortOption.MANUAL

    fun openMenu() {
        if (isCommittingSelection) return
        highlightedOption = sortOption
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

    fun selectOption(target: NoteSortOption) {
        if (isCommittingSelection) return
        isCommittingSelection = true
        highlightedOption = target
        val isChanging = target != sortOption
        coroutineScope.launch {
            rollProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 150, easing = smoothRollCloseEasing)
            )
            isPopupMounted = false
            isCommittingSelection = false
            if (isChanging) {
                withFrameNanos { }
                onSelectSortOption(target)
            }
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

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(buttonSize)
                .frostedAuroraSurface(
                    shape = SORT_BUTTON_SHAPE,
                    variant = if (isPopupMounted || isCustomSort) FrostedGlassVariant.TINTED else FrostedGlassVariant.NEUTRAL,
                    borderWidth = 0.85.dp
                )
                .clickable(enabled = !isCommittingSelection) {
                    if (isPopupMounted) closeMenuGracefully() else openMenu()
                },
            contentAlignment = Alignment.Center
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.SwapVert,
                    contentDescription = "Sort notes (${sortOption.label})",
                    tint = if (isPopupMounted || isCustomSort) purpleAccent else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(if (buttonSize <= 32.dp) 15.dp else if (buttonSize <= 36.dp) 17.dp else 19.dp)
                )
                if (isCustomSort) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(5.dp)
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(purpleAccent)
                    )
                }
            }
        }

        if (isPopupMounted) {
            val verticalOffsetPx = with(density) { (buttonSize + 8.dp).roundToPx() }
            val slideLiftPx = with(density) { 8.dp.toPx() }
            val maxPopupHeight = (screenHeightDp - 80).coerceAtLeast(180).dp
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, verticalOffsetPx),
                onDismissRequest = {
                    if (!isCommittingSelection) closeMenuGracefully()
                },
                properties = PopupProperties(focusable = true)
            ) {
                Surface(
                    shape = SORT_POPUP_SHAPE,
                    color = cardBackground,
                    border = cardBorderStroke,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .width(232.dp)
                        .heightIn(max = maxPopupHeight)
                        .graphicsLayer {
                            val p = rollProgress.value.coerceIn(0f, 1f)
                            transformOrigin = TransformOrigin(1f, 0f)
                            scaleX = 0.96f + (0.04f * p)
                            scaleY = 0.86f + (0.14f * p)
                            translationY = -slideLiftPx * (1f - p)
                            alpha = p
                        }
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
                                .clickable(enabled = !isCommittingSelection) { closeMenuGracefully() }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapVert,
                                contentDescription = null,
                                tint = primaryText,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Sort notes",
                                    color = primaryText,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    lineHeight = 18.sp
                                )
                                Text(
                                    text = highlightedOption.label,
                                    color = secondaryText,
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowUp,
                                contentDescription = "Collapse sort menu",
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

                        NoteSortOption.entries.forEach { option ->
                            val isSelected = highlightedOption == option
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isCommittingSelection) { selectOption(option) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = option.label,
                                    color = if (isSelected) purpleAccent else primaryText,
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "${option.label} selected",
                                        tint = purpleAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
