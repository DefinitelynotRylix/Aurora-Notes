package com.aurora.notes.ui.components

import android.content.Context
import android.view.View
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.notes.ui.theme.AuroraAmethyst
import com.aurora.notes.ui.theme.AuroraDangerRed
import com.aurora.notes.ui.theme.AuroraRoyalViolet
import com.aurora.notes.ui.theme.LocalAuroraDarkTheme
import com.aurora.notes.util.HapticHelper
import kotlin.math.abs
import kotlin.math.roundToInt

data class NavTabItem(
    val index: Int,
    val label: String,
    val icon: ImageVector,
    val badge: Int = 0
)

data class SelectionActionBarState(
    val isVisible: Boolean = false,
    val selectedCount: Int = 0,
    val isArchiveTab: Boolean = false,
    val isHiddenSpace: Boolean = false,
    val onShareSelected: () -> Unit = {},
    val onTagSelected: () -> Unit = {},
    val onArchiveOrRestoreSelected: () -> Unit = {},
    val onHideSelected: () -> Unit = {},
    val onEditSelected: () -> Unit = {},
    val onDeleteSelected: () -> Unit = {},
    val onClearSelection: () -> Unit = {}
)

fun triggerNavbarHaptic(view: View, context: Context, enabled: Boolean = true) {
    HapticHelper.triggerHaptic(view = view, context = context, enabled = enabled, durationMs = 30L)
}

/**
 * Animated bottom pill bar container that swaps between the standard 4-tab FloatingPillNavigationBar
 * and the FloatingSelectionActionBar when holding down a note.
 * When selection mode activates, the original navbar hides down under the screen and the new
 * selection navbar pops up from under the screen to take its place.
 */
@Composable
fun AnimatedBottomPillBar(
    selectedTab: Int,
    pendingTab: Int = selectedTab,
    isNavTransitionPending: Boolean = false,
    onTabSelected: (Int) -> Unit,
    archivedCount: Int = 0,
    trashCount: Int = 0,
    isHapticsEnabled: Boolean = true,
    selectionState: SelectionActionBarState = SelectionActionBarState(),
    swipeTabPositionProvider: () -> Float? = { null },
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val adaptive = rememberAuroraAdaptiveLayout()
    val slideDistancePx = with(density) { (if (adaptive.isCompactHeightLandscape) 64.dp else 104.dp).toPx() }

    // 0f = normal navigation bar visible; 1f = selection action bar visible
    // Keep as State<Float> so reads occur strictly in graphicsLayer (zero recompositions during slide).
    val selectionProgressState = animateFloatAsState(
        targetValue = if (selectionState.isVisible) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.80f,
            stiffness = 560f
        ),
        label = "bottom_bar_selection_swap"
    )
    val showNormalBar by remember { derivedStateOf { selectionProgressState.value < 0.999f } }
    val showSelectionBar by remember { derivedStateOf { selectionProgressState.value > 0.001f } }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter
    ) {
        if (showNormalBar) {
            FloatingPillNavigationBar(
                selectedTab = selectedTab,
                pendingTab = pendingTab,
                isNavTransitionPending = isNavTransitionPending,
                onTabSelected = onTabSelected,
                archivedCount = archivedCount,
                trashCount = trashCount,
                isHapticsEnabled = isHapticsEnabled,
                swipeTabPositionProvider = swipeTabPositionProvider,
                modifier = Modifier.graphicsLayer {
                    val p = selectionProgressState.value
                    translationY = p * slideDistancePx
                    alpha = (1f - p * 1.35f).coerceIn(0f, 1f)
                }
            )
        }

        if (showSelectionBar) {
            FloatingSelectionActionBar(
                state = selectionState,
                isHapticsEnabled = isHapticsEnabled,
                modifier = Modifier.graphicsLayer {
                    val p = selectionProgressState.value
                    translationY = (1f - p) * slideDistancePx
                    alpha = ((p - 0.15f) / 0.85f).coerceIn(0f, 1f)
                }
            )
        }
    }
}

@Composable
fun FloatingSelectionActionBar(
    state: SelectionActionBarState,
    isHapticsEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val context = LocalContext.current
    val isDarkTheme = LocalAuroraDarkTheme.current
    val adaptive = rememberAuroraAdaptiveLayout()
    val pillSurfaceColor = if (isDarkTheme) Color(0xFF1B1524) else Color(0xFFFFFFFF)
    val itemColor = if (isDarkTheme) Color(0xFFD8CFE8) else Color(0xFF2B194D)

    // Keep track of the last active count so the bar doesn't change width mid-exit when count drops to 0
    var lastActiveCount by remember { mutableIntStateOf(1) }
    if (state.selectedCount > 0) {
        lastActiveCount = state.selectedCount
    }
    val effectiveCount = if (state.selectedCount > 0) state.selectedCount else lastActiveCount
    val showHideButton = !state.isArchiveTab && !state.isHiddenSpace
    val showTrashButton = !state.isHiddenSpace
    val showEditButton = !state.isArchiveTab && effectiveCount == 1

    val barMaxWidth by animateDpAsState(
        targetValue = when {
            showEditButton && showHideButton ->
                if (adaptive.isCompactHeightLandscape) 388.dp else 420.dp
            showEditButton ->
                if (adaptive.isCompactHeightLandscape) 356.dp else 386.dp
            showHideButton ->
                if (adaptive.isCompactHeightLandscape) 330.dp else 360.dp
            else ->
                if (adaptive.isCompactHeightLandscape) 290.dp else 320.dp
        },
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = 500f
        ),
        label = "selection_bar_max_width"
    )

    val editButtonProgress by animateFloatAsState(
        targetValue = if (showEditButton) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.8f,
            stiffness = 520f
        ),
        label = "selection_bar_edit_btn_progress"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                horizontal = if (adaptive.isCompactHeightLandscape) 12.dp else 16.dp,
                vertical = if (adaptive.isCompactHeightLandscape) 5.dp else 12.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(100.dp),
            color = pillSurfaceColor,
            contentColor = itemColor,
            tonalElevation = 0.dp,
            shadowElevation = if (adaptive.isCompactHeightLandscape) 6.dp else 12.dp,
            border = BorderStroke(
                width = 1.5.dp,
                brush = Brush.horizontalGradient(
                    listOf(
                        AuroraRoyalViolet.copy(alpha = 0.65f),
                        AuroraAmethyst.copy(alpha = 0.85f),
                        AuroraRoyalViolet.copy(alpha = 0.65f)
                    )
                )
            ),
            modifier = Modifier
                .widthIn(max = barMaxWidth)
                .fillMaxWidth()
                .height(if (adaptive.isCompactHeightLandscape) 46.dp else 62.dp)
                .clip(RoundedCornerShape(100.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Close / Exit Hold Selection Mode pill button on the left
                Surface(
                    shape = CircleShape,
                    color = AuroraRoyalViolet.copy(alpha = 0.14f),
                    modifier = Modifier
                        .height(if (adaptive.isCompactHeightLandscape) 34.dp else 44.dp)
                        .clip(CircleShape)
                        .clickable {
                            triggerNavbarHaptic(view, context, isHapticsEnabled)
                            state.onClearSelection()
                        }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Exit Selection",
                            tint = AuroraRoyalViolet,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = effectiveCount.toString(),
                            color = AuroraRoyalViolet,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Share Button (when 1 note is selected) or Tag Together Button (when multiple notes are selected)
                val showShareButton = effectiveCount == 1
                val useCompactStack = showHideButton && !adaptive.isCompactHeightLandscape
                SelectionPillActionItem(
                    label = if (showShareButton) "Share" else "Tag",
                    icon = if (showShareButton) Icons.Default.Share else Icons.Default.Tag,
                    tint = itemColor,
                    compactStacked = useCompactStack,
                    onClick = {
                        triggerNavbarHaptic(view, context, isHapticsEnabled)
                        if (showShareButton) {
                            state.onShareSelected()
                        } else {
                            state.onTagSelected()
                        }
                    },
                    modifier = Modifier.weight(1f)
                )

                // Archive (or Restore when in Archive tab or Hidden Space) Button
                SelectionPillActionItem(
                    label = if (state.isArchiveTab || state.isHiddenSpace) "Restore" else "Archive",
                    icon = if (state.isArchiveTab || state.isHiddenSpace) Icons.Default.Unarchive else Icons.Default.Archive,
                    tint = itemColor,
                    compactStacked = useCompactStack,
                    onClick = {
                        triggerNavbarHaptic(view, context, isHapticsEnabled)
                        state.onArchiveOrRestoreSelected()
                    },
                    modifier = Modifier.weight(1f)
                )

                // Hide Button (regular Notes only)
                if (showHideButton) {
                    SelectionPillActionItem(
                        label = "Hide",
                        icon = Icons.Default.VisibilityOff,
                        tint = AuroraRoyalViolet,
                        compactStacked = useCompactStack,
                        onClick = {
                            triggerNavbarHaptic(view, context, isHapticsEnabled)
                            state.onHideSelected()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Edit Button (visible only when a single note is selected; disappears when multiple notes are selected)
                if (editButtonProgress > 0.01f) {
                    SelectionPillActionItem(
                        label = "Edit",
                        icon = Icons.Default.Edit,
                        tint = itemColor,
                        compactStacked = useCompactStack,
                        onClick = {
                            if (showEditButton) {
                                triggerNavbarHaptic(view, context, isHapticsEnabled)
                                state.onEditSelected()
                            }
                        },
                        modifier = Modifier
                            .weight(editButtonProgress.coerceAtLeast(0.01f))
                            .graphicsLayer {
                                alpha = editButtonProgress.coerceIn(0f, 1f)
                                val s = 0.8f + 0.2f * editButtonProgress.coerceIn(0f, 1f)
                                scaleX = s
                                scaleY = s
                            }
                    )
                }

                // Trash Button (hidden inside Hidden Space - notes must be restored first)
                if (showTrashButton) {
                    SelectionPillActionItem(
                        label = "Trash",
                        icon = Icons.Default.Delete,
                        tint = AuroraDangerRed,
                        compactStacked = useCompactStack,
                        onClick = {
                            triggerNavbarHaptic(view, context, isHapticsEnabled)
                            state.onDeleteSelected()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectionPillActionItem(
    label: String,
    icon: ImageVector,
    tint: Color,
    compactStacked: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(100.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (compactStacked) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 2.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = label,
                    color = tint,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = tint,
                        fontSize = 9.5.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 3.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = label,
                    color = tint,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = tint,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun FloatingPillNavigationBar(
    selectedTab: Int,
    pendingTab: Int = selectedTab,
    isNavTransitionPending: Boolean = false,
    onTabSelected: (Int) -> Unit,
    archivedCount: Int = 0,
    trashCount: Int = 0,
    isHapticsEnabled: Boolean = true,
    swipeTabPositionProvider: () -> Float? = { null },
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val context = LocalContext.current
    val isDarkTheme = LocalAuroraDarkTheme.current
    val currentOnTabSelected by rememberUpdatedState(onTabSelected)
    val currentHapticsEnabled by rememberUpdatedState(isHapticsEnabled)
    val currentIsTransitionPending by rememberUpdatedState(isNavTransitionPending)
    val activeTargetTab = if (isNavTransitionPending) pendingTab else selectedTab
    val currentActiveTargetTab by rememberUpdatedState(activeTargetTab)

    val items = remember(archivedCount, trashCount) {
        listOf(
            NavTabItem(0, "Notes", Icons.Default.Description),
            NavTabItem(1, "Archive", Icons.Default.Archive, badge = archivedCount),
            NavTabItem(2, "Trash", Icons.Default.Delete, badge = trashCount),
            NavTabItem(3, "Settings", Icons.Default.Settings)
        )
    }

    // Hold-and-slide state for dragging the purple pill across the menus, plus hold-to-thicken feedback
    var isPillPressed by remember { mutableStateOf(false) }
    var isHoldingPill by remember { mutableStateOf(false) }
    var dragTabPos by remember { mutableFloatStateOf(activeTargetTab.toFloat()) }

    val pillHoldExpandState = animateFloatAsState(
        targetValue = if (isPillPressed || isHoldingPill) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.56f,
            stiffness = 460f
        ),
        label = "pill_hold_expand"
    )

    LaunchedEffect(activeTargetTab) {
        if (!isHoldingPill) {
            dragTabPos = activeTargetTab.toFloat()
        }
    }

    // Synced Animatable pill positions (lead drop & trailing body) with bouncy liquid settle.
    // During hand swiping (`swipeTabPositionProvider != null`), both snap immediately to the finger position;
    // on release they spring smoothly forward from that exact position with zero backward jump.
    val activeTabState = rememberUpdatedState(activeTargetTab)
    val dropAnim = remember { Animatable(activeTargetTab.toFloat()) }
    val bodyAnim = remember { Animatable(activeTargetTab.toFloat()) }
    val swipeProviderState = rememberUpdatedState(swipeTabPositionProvider)
    var dropAnimJob by remember { mutableStateOf<Job?>(null) }
    var bodyAnimJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(items.size) {
        val maxIdxFloat = (items.size - 1).coerceAtLeast(0).toFloat()
        var wasHolding = false
        snapshotFlow {
            val ext = swipeProviderState.value()?.coerceIn(0f, maxIdxFloat)
            val holding = isHoldingPill
            val target = if (holding) dragTabPos else activeTabState.value.toFloat()
            Triple(ext, holding, target)
        }.collect { (extPos, holding, target) ->
            if (!holding && extPos != null) {
                wasHolding = false
                dropAnimJob?.cancel()
                bodyAnimJob?.cancel()
                dropAnim.snapTo(extPos)
                bodyAnim.snapTo(extPos)
            } else if (holding) {
                wasHolding = true
                dropAnimJob?.cancel()
                bodyAnimJob?.cancel()
                dropAnim.snapTo(target)
                bodyAnim.snapTo(target)
            } else {
                dropAnimJob?.cancel()
                bodyAnimJob?.cancel()
                if (wasHolding) {
                    wasHolding = false
                    val releasePos = dragTabPos.coerceIn(0f, maxIdxFloat)
                    dropAnim.snapTo(releasePos)
                    bodyAnim.snapTo(releasePos)
                }
                dropAnimJob = launch {
                    dropAnim.animateTo(
                        targetValue = target,
                        animationSpec = spring(
                            dampingRatio = 0.68f,
                            stiffness = 480f
                        )
                    )
                }
                bodyAnimJob = launch {
                    bodyAnim.animateTo(
                        targetValue = target,
                        animationSpec = spring(
                            dampingRatio = 0.74f,
                            stiffness = 280f
                        )
                    )
                }
            }
        }
    }

    // Highlight the hovered, swiped, or selected menu immediately
    val visualSelectedTab by remember(items.size, activeTargetTab) {
        derivedStateOf {
            val externalSwipePos = swipeTabPositionProvider()
            when {
                isHoldingPill -> dragTabPos.roundToInt().coerceIn(0, items.size - 1)
                externalSwipePos != null -> externalSwipePos.roundToInt().coerceIn(0, items.size - 1)
                else -> activeTargetTab
            }
        }
    }

    val pillSurfaceColor = if (isDarkTheme) Color(0xFF1B1524) else Color(0xFFFFFFFF)
    val unselectedItemColor = if (isDarkTheme) Color(0xFFD8CFE8) else Color(0xFF2B194D)
    val baseRimColor = if (isDarkTheme) Color(0xFFC296FD).copy(alpha = 0.18f) else AuroraRoyalViolet.copy(alpha = 0.20f)
    val rimPeakColor = if (isDarkTheme) Color(0xFFE9D5FF).copy(alpha = 0.98f) else Color(0xFFD8B4FE).copy(alpha = 0.98f)
    val rimMidColor = if (isDarkTheme) Color(0xFFC296FD).copy(alpha = 0.90f) else AuroraAmethyst.copy(alpha = 0.92f)
    val rimEdgeColor = if (isDarkTheme) Color(0xFF8B5CF6).copy(alpha = 0.62f) else AuroraRoyalViolet.copy(alpha = 0.66f)
    val haloPeakColor = if (isDarkTheme) Color(0xFFB078FF).copy(alpha = 0.44f) else Color(0xFF9D5AF5).copy(alpha = 0.42f)
    val haloMidColor = if (isDarkTheme) Color(0xFF7B35E8).copy(alpha = 0.24f) else Color(0xFF7B35E8).copy(alpha = 0.22f)
    val trackBlushPeakColor = if (isDarkTheme) Color(0xFFC296FD).copy(alpha = 0.22f) else Color(0xFF9D5AF5).copy(alpha = 0.18f)
    val trackBlushMidColor = if (isDarkTheme) Color(0xFF7B35E8).copy(alpha = 0.12f) else Color(0xFF7B35E8).copy(alpha = 0.09f)

    val adaptive = rememberAuroraAdaptiveLayout()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                horizontal = if (adaptive.isCompactHeightLandscape) 14.dp else 20.dp,
                vertical = if (adaptive.isCompactHeightLandscape) 5.dp else 12.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        val tabCountOuter = items.size.coerceAtLeast(1)
        Box(
            modifier = Modifier
                .widthIn(max = if (adaptive.isCompactHeightLandscape) 360.dp else if (adaptive.isTablet) 420.dp else 380.dp)
                .fillMaxWidth()
                .height(if (adaptive.isCompactHeightLandscape) 46.dp else 62.dp)
                .drawWithCache {
                    val w = size.width.coerceAtLeast(1f)
                    val h = size.height.coerceAtLeast(1f)
                    val trackHorizPadPx = 3.dp.toPx()
                    val trackWidthPx = (w - trackHorizPadPx * 2f).coerceAtLeast(1f)
                    val rimWidthPx = 1.5.dp.toPx()
                    val rimInsetPx = rimWidthPx * 0.5f
                    val rimStroke = Stroke(width = rimWidthPx)
                    val rimSize = Size((w - rimWidthPx).coerceAtLeast(1f), (h - rimWidthPx).coerceAtLeast(1f))
                    val rimCornerRadius = CornerRadius(h * 0.5f, h * 0.5f)
                    val rimRadiusPx = (w * 0.34f).coerceAtLeast(h * 1.4f)
                    val haloRadiusPx = (w * 0.38f).coerceAtLeast(h * 1.8f)
                    val haloPadXPx = 18.dp.toPx()
                    val haloPadYPx = 12.dp.toPx()
                    val haloSize = Size(w + haloPadXPx * 2f, h + haloPadYPx * 2f)
                    val haloCornerRadius = CornerRadius((h + haloPadYPx * 2f) * 0.5f, (h + haloPadYPx * 2f) * 0.5f)
                    val movingRimBrush = Brush.radialGradient(
                        0.0f to rimPeakColor,
                        0.32f to rimMidColor,
                        0.60f to rimEdgeColor,
                        0.92f to rimEdgeColor.copy(alpha = 0f),
                        1.0f to rimEdgeColor.copy(alpha = 0f),
                        center = Offset.Zero,
                        radius = rimRadiusPx
                    )
                    val movingHaloBrush = Brush.radialGradient(
                        0.0f to haloPeakColor,
                        0.42f to haloMidColor,
                        0.88f to haloMidColor.copy(alpha = 0f),
                        1.0f to haloMidColor.copy(alpha = 0f),
                        center = Offset.Zero,
                        radius = haloRadiusPx
                    )
                    val bounds = FloatArray(2)

                    fun resolveGlowCenterX(): Float {
                        val externalSwipePos = swipeTabPositionProvider()
                        val clampedExternal = if (!isHoldingPill) {
                            externalSwipePos?.coerceIn(0f, (tabCountOuter - 1).toFloat())
                        } else {
                            null
                        }
                        val holdingPos = if (isHoldingPill) {
                            dragTabPos.coerceIn(0f, (tabCountOuter - 1).toFloat())
                        } else {
                            null
                        }
                        val drawDropPos = holdingPos ?: clampedExternal ?: dropAnim.value
                        val drawBodyPos = holdingPos ?: clampedExternal ?: bodyAnim.value
                        FluidDropPathBuilder.computeCapsuleBounds(
                            dropPos = drawDropPos,
                            bodyPos = drawBodyPos,
                            tabCount = tabCountOuter,
                            containerWidthPx = trackWidthPx,
                            containerHeightPx = h,
                            outBounds = bounds
                        )
                        return trackHorizPadPx + (bounds[0] + bounds[1]) * 0.5f
                    }

                    onDrawWithContent {
                        val glowCenterX = resolveGlowCenterX()
                        val holdT = pillHoldExpandState.value

                        // 1) Soft outer ambient purple halo following the active pill
                        translate(left = glowCenterX, top = h * 0.5f) {
                            drawRoundRect(
                                brush = movingHaloBrush,
                                topLeft = Offset(-glowCenterX - haloPadXPx, -h * 0.5f - haloPadYPx),
                                size = haloSize,
                                cornerRadius = haloCornerRadius,
                                alpha = 0.72f + 0.28f * holdT
                            )
                        }

                        // 2) Draw the floating Surface and its contents
                        drawContent()

                        // 3) Subtle base violet border rim around the entire capsule
                        drawRoundRect(
                            color = baseRimColor,
                            topLeft = Offset(rimInsetPx, rimInsetPx),
                            size = rimSize,
                            cornerRadius = rimCornerRadius,
                            style = rimStroke
                        )

                        // 4) Luminous moving purpleish highlight sweeping smoothly along the capsule border
                        translate(left = glowCenterX, top = h * 0.5f) {
                            drawRoundRect(
                                brush = movingRimBrush,
                                topLeft = Offset(-glowCenterX + rimInsetPx, -h * 0.5f + rimInsetPx),
                                size = rimSize,
                                cornerRadius = rimCornerRadius,
                                alpha = 0.88f + 0.12f * holdT,
                                style = rimStroke
                            )
                        }
                    }
                }
        ) {
        Surface(
            shape = RoundedCornerShape(100.dp),
            color = pillSurfaceColor,
            contentColor = unselectedItemColor,
            tonalElevation = 0.dp,
            shadowElevation = if (adaptive.isCompactHeightLandscape) 6.dp else 10.dp,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(100.dp))
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 3.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(100.dp))
                    .pointerInput(items.size) {
                        val touchSlopPx = viewConfiguration.touchSlop
                        val holdTimeoutMs = 150L

                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            isPillPressed = true
                            try {

                            val trackWidthPx = size.width.toFloat().coerceAtLeast(1f)
                            val tabWidthPx = trackWidthPx / items.size.toFloat()
                            val startX = down.position.x
                            var currentX = startX
                            val initialTappedTab = (startX / tabWidthPx).toInt().coerceIn(0, items.size - 1)

                            if (initialTappedTab != currentActiveTargetTab) {
                                triggerNavbarHaptic(view, context, currentHapticsEnabled)
                                currentOnTabSelected(initialTappedTab)
                            }

                            var holdModeActive = false
                            var pointerReleased = false

                            // Optional hold/drag phase if the user keeps holding or slides across the pill
                            val preHoldResult = withTimeoutOrNull(holdTimeoutMs) {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                    if (change == null || !change.pressed) {
                                        pointerReleased = true
                                        break
                                    }
                                    currentX = change.position.x
                                    if (abs(currentX - startX) > touchSlopPx * 0.45f) {
                                        holdModeActive = true
                                        change.consume()
                                        break
                                    }
                                }
                            }

                            if (preHoldResult == null && !pointerReleased) {
                                holdModeActive = true
                            }

                            if (holdModeActive && !pointerReleased) {
                                isHoldingPill = true
                                var lastLiveHoveredTab = initialTappedTab
                                dragTabPos = ((currentX / tabWidthPx) - 0.5f)
                                    .coerceIn(0f, (items.size - 1).toFloat())
                                val initialHovered = dragTabPos.roundToInt().coerceIn(0, items.size - 1)
                                if (initialHovered != lastLiveHoveredTab) {
                                    lastLiveHoveredTab = initialHovered
                                    triggerNavbarHaptic(view, context, currentHapticsEnabled)
                                    currentOnTabSelected(initialHovered)
                                }

                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                    if (change == null || !change.pressed) {
                                        break
                                    }
                                    currentX = change.position.x
                                    change.consume()
                                    dragTabPos = ((currentX / tabWidthPx) - 0.5f)
                                        .coerceIn(0f, (items.size - 1).toFloat())
                                    val liveHovered = dragTabPos.roundToInt().coerceIn(0, items.size - 1)
                                    if (liveHovered != lastLiveHoveredTab) {
                                        lastLiveHoveredTab = liveHovered
                                        triggerNavbarHaptic(view, context, currentHapticsEnabled)
                                        currentOnTabSelected(liveHovered)
                                    }
                                }

                                val landedTab = dragTabPos.roundToInt().coerceIn(0, items.size - 1)
                                isHoldingPill = false
                                if (landedTab != lastLiveHoveredTab) {
                                    triggerNavbarHaptic(view, context, currentHapticsEnabled)
                                    currentOnTabSelected(landedTab)
                                }
                            } else {
                                isHoldingPill = false
                            }
                            } finally {
                                isPillPressed = false
                                isHoldingPill = false
                            }
                        }
                    }
            ) {
                val tabCount = items.size
                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val h = size.height
                            val tabWidthPx = (size.width / tabCount.coerceAtLeast(1)).coerceAtLeast(1f)
                            val restingVertInsetPx = (if (adaptive.isCompactHeightLandscape) 3.5.dp else 6.dp).toPx()
                            val restingHorizInsetPx = 2.dp.toPx()
                            val holdHorizGrowPx = 2.5.dp.toPx()
                            val fillBrush = Brush.horizontalGradient(
                                colors = listOf(
                                    AuroraRoyalViolet,
                                    Color(0xFF7B35E8),
                                    AuroraAmethyst
                                ),
                                startX = 0f,
                                endX = tabWidthPx * 1.15f
                            )
                            val rimBrush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.36f),
                                    Color.White.copy(alpha = 0.06f)
                                ),
                                startY = 0f,
                                endY = h
                            )
                            val rimStroke = Stroke(width = 1.dp.toPx())
                            val trackBlushRadiusPx = (tabWidthPx * 1.45f).coerceAtLeast(h * 1.3f)
                            val trackBlushBrush = Brush.radialGradient(
                                0.0f to trackBlushPeakColor,
                                0.45f to trackBlushMidColor,
                                0.85f to trackBlushMidColor.copy(alpha = 0f),
                                1.0f to trackBlushMidColor.copy(alpha = 0f),
                                center = Offset.Zero,
                                radius = trackBlushRadiusPx
                            )
                            val bounds = FloatArray(2)

                            onDrawBehind {
                                val externalSwipePos = swipeTabPositionProvider()
                                val clampedExternal = if (!isHoldingPill) {
                                    externalSwipePos?.coerceIn(0f, (tabCount - 1).toFloat())
                                } else {
                                    null
                                }
                                val holdingPos = if (isHoldingPill) {
                                    dragTabPos.coerceIn(0f, (tabCount - 1).toFloat())
                                } else {
                                    null
                                }
                                val drawDropPos = holdingPos ?: clampedExternal ?: dropAnim.value
                                val drawBodyPos = holdingPos ?: clampedExternal ?: bodyAnim.value
                                FluidDropPathBuilder.computeCapsuleBounds(
                                    dropPos = drawDropPos,
                                    bodyPos = drawBodyPos,
                                    tabCount = tabCount,
                                    containerWidthPx = size.width,
                                    containerHeightPx = h,
                                    outBounds = bounds
                                )
                                val holdT = pillHoldExpandState.value
                                val vertInset = (restingVertInsetPx * (1f - holdT)).coerceIn(0f, h * 0.25f)
                                val pillHeightPx = (h - vertInset * 2f).coerceAtLeast(1f)
                                val horizDelta = (restingHorizInsetPx * (1f - holdT)) - (holdHorizGrowPx * holdT)
                                val maxRight = size.width.coerceAtLeast(1f)
                                val minPillWidth = pillHeightPx.coerceAtMost(maxRight)
                                val clampedLeft = (bounds[0] + horizDelta)
                                    .coerceIn(0f, (maxRight - minPillWidth).coerceAtLeast(0f))
                                val clampedRight = (bounds[1] - horizDelta)
                                    .coerceIn(clampedLeft + minPillWidth, maxRight)
                                val pillWidth = (clampedRight - clampedLeft).coerceAtLeast(minPillWidth)
                                val pillSize = Size(pillWidth, pillHeightPx)
                                val dynamicCornerRadius = CornerRadius(pillHeightPx / 2f, pillHeightPx / 2f)
                                val glowCenterX = (clampedLeft + clampedRight) * 0.5f

                                // Soft amethyst blush gliding inside the glass track right behind the pill
                                translate(left = glowCenterX, top = h * 0.5f) {
                                    drawRoundRect(
                                        brush = trackBlushBrush,
                                        topLeft = Offset(-glowCenterX, -h * 0.5f),
                                        size = size,
                                        cornerRadius = CornerRadius(h * 0.5f, h * 0.5f),
                                        alpha = 0.65f + 0.35f * holdT
                                    )
                                }

                                translate(left = clampedLeft, top = vertInset) {
                                    // Single GPU-accelerated rounded rect fill (zero Path/Brush allocations per frame)
                                    drawRoundRect(
                                        brush = fillBrush,
                                        topLeft = Offset.Zero,
                                        size = pillSize,
                                        cornerRadius = dynamicCornerRadius
                                    )
                                    // Crisp rim highlight along the capsule contour
                                    drawRoundRect(
                                        brush = rimBrush,
                                        topLeft = Offset.Zero,
                                        size = pillSize,
                                        cornerRadius = dynamicCornerRadius,
                                        style = rimStroke
                                    )
                                }
                            }
                        }
                )

                // Symmetric 4-Column Tab Items
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEach { item ->
                        val isSelected = visualSelectedTab == item.index

                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) Color.White else unselectedItemColor,
                            animationSpec = tween(durationMillis = 140),
                            label = "tab_content_color"
                        )

                        val iconScaleState = animateFloatAsState(
                            targetValue = if (isSelected) 1.07f else 1.0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "tab_icon_scale"
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 2.dp)
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = contentColor,
                                    modifier = Modifier
                                        .size(if (adaptive.isCompactHeightLandscape) 15.dp else 18.dp)
                                        .graphicsLayer {
                                            val s = iconScaleState.value
                                            scaleX = s
                                            scaleY = s
                                        }
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = item.label,
                                    color = contentColor,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = contentColor,
                                        fontSize = if (adaptive.isCompactHeightLandscape) 9.5.sp else 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                                if (item.badge > 0) {
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isSelected) Color.White.copy(alpha = 0.28f) else AuroraRoyalViolet.copy(alpha = 0.15f)
                                    ) {
                                        Text(
                                            text = item.badge.toString(),
                                            color = if (isSelected) Color.White else AuroraRoyalViolet,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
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
    }
}
