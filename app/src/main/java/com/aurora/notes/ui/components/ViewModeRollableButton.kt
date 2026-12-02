package com.aurora.notes.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Rollable / expandable view-mode window button replacing the direct Grid/Column toggle.
 * Tapping opens a smooth roll-down card showing "Column view" and "Grid view".
 * Selecting an option displays a purple checkmark briefly before rolling shut and
 * smoothly morphing the notes into the selected layout (preventing rapid toggle spam).
 */
@Composable
fun ViewModeRollableButton(
    isGridView: Boolean,
    onSelectGridView: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 44.dp
) {
    val isDarkTheme = LocalAuroraDarkTheme.current
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current

    var isPopupMounted by remember { mutableStateOf(false) }
    var isMenuRolledOpen by remember { mutableStateOf(false) }
    var isCommittingSelection by remember { mutableStateOf(false) }
    var highlightedIsGrid by remember(isGridView) { mutableStateOf(isGridView) }

    val smoothRollEasing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
    val purpleAccent = if (isDarkTheme) Color(0xFFC296FD) else AuroraRoyalViolet
    val cardBackground = if (isDarkTheme) Color(0xFF211B2B) else Color(0xFFFFFFFF)
    val cardBorder = if (isDarkTheme) Color(0xFF392E4D) else Color(0xFFEADBFC)
    val primaryText = if (isDarkTheme) Color(0xFFF7EEFC) else Color(0xFF1E1A24)
    val secondaryText = if (isDarkTheme) Color(0xFFA39BAC) else Color(0xFF797487)
    val dividerColor = if (isDarkTheme) Color(0xFF342A45) else Color(0xFFEDE4FA)

    fun openMenu() {
        if (isCommittingSelection) return
        highlightedIsGrid = isGridView
        isPopupMounted = true
    }

    fun closeMenuGracefully() {
        if (!isPopupMounted) return
        coroutineScope.launch {
            isMenuRolledOpen = false
            delay(175L)
            isPopupMounted = false
            isCommittingSelection = false
        }
    }

    fun selectViewMode(targetIsGrid: Boolean) {
        if (isCommittingSelection) return
        isCommittingSelection = true
        highlightedIsGrid = targetIsGrid
        val isChanging = targetIsGrid != isGridView
        coroutineScope.launch {
            // Let the user clearly see the purple checkmark appear next to the selected item
            delay(if (isChanging) 200L else 120L)
            isMenuRolledOpen = false
            delay(175L)
            isPopupMounted = false
            isCommittingSelection = false
            if (isChanging) {
                onSelectGridView(targetIsGrid)
            }
        }
    }

    LaunchedEffect(isPopupMounted) {
        if (isPopupMounted) {
            isMenuRolledOpen = true
        }
    }

    val chevronRotation by animateFloatAsState(
        targetValue = if (isMenuRolledOpen) 0f else 180f,
        animationSpec = tween(durationMillis = 200, easing = smoothRollEasing),
        label = "view_mode_chevron_rotation"
    )

    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isPopupMounted) {
                purpleAccent.copy(alpha = if (isDarkTheme) 0.2f else 0.12f)
            } else {
                MaterialTheme.colorScheme.surface
            },
            border = BorderStroke(
                width = 1.dp,
                color = if (isPopupMounted) purpleAccent.copy(alpha = 0.65f) else cardBorder
            ),
            modifier = Modifier
                .size(buttonSize)
                .clip(RoundedCornerShape(14.dp))
                .clickable(enabled = !isCommittingSelection) {
                    if (isPopupMounted) {
                        closeMenuGracefully()
                    } else {
                        openMenu()
                    }
                }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isGridView) Icons.Default.GridView else Icons.AutoMirrored.Filled.ViewList,
                    contentDescription = "Switch view mode",
                    tint = if (isPopupMounted) purpleAccent else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (isPopupMounted) {
            val verticalOffsetPx = with(density) { (buttonSize + 8.dp).roundToPx() }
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
                AnimatedVisibility(
                    visible = isMenuRolledOpen,
                    enter = expandVertically(
                        expandFrom = Alignment.Top,
                        animationSpec = tween(durationMillis = 210, easing = smoothRollEasing)
                    ) + fadeIn(animationSpec = tween(durationMillis = 160)),
                    exit = shrinkVertically(
                        shrinkTowards = Alignment.Top,
                        animationSpec = tween(durationMillis = 175, easing = smoothRollEasing)
                    ) + fadeOut(animationSpec = tween(durationMillis = 140))
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = cardBackground,
                        border = BorderStroke(1.dp, cardBorder),
                        shadowElevation = 14.dp,
                        modifier = Modifier.width(236.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            // Header row matching rollable switch-view window design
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
                                    modifier = Modifier.size(21.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Switch view",
                                        color = primaryText,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        lineHeight = 19.sp
                                    )
                                    Text(
                                        text = if (highlightedIsGrid) "Grid view" else "Column view",
                                        color = secondaryText,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowUp,
                                    contentDescription = "Collapse view menu",
                                    tint = secondaryText,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .graphicsLayer { rotationZ = chevronRotation }
                                )
                            }

                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                                thickness = 1.dp,
                                color = dividerColor
                            )

                            // Option 1: Column view
                            RollableViewOptionRow(
                                label = "Column view",
                                isSelected = !highlightedIsGrid,
                                accentColor = purpleAccent,
                                defaultTextColor = primaryText,
                                enabled = !isCommittingSelection,
                                onClick = { selectViewMode(targetIsGrid = false) }
                            )

                            // Option 2: Grid view
                            RollableViewOptionRow(
                                label = "Grid view",
                                isSelected = highlightedIsGrid,
                                accentColor = purpleAccent,
                                defaultTextColor = primaryText,
                                enabled = !isCommittingSelection,
                                onClick = { selectViewMode(targetIsGrid = true) }
                            )
                        }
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
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = if (isSelected) accentColor else defaultTextColor,
            fontSize = 15.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
        )

        AnimatedVisibility(
            visible = isSelected,
            enter = scaleIn(initialScale = 0.45f, animationSpec = tween(150)) + fadeIn(tween(120)),
            exit = fadeOut(tween(100))
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "$label selected",
                tint = accentColor,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}
