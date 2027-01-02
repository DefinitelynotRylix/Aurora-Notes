package com.aurora.notes.ui.components

import android.content.Context
import android.os.Build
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.notes.ui.theme.AuroraAmethyst
import com.aurora.notes.ui.theme.AuroraDangerRed
import com.aurora.notes.ui.theme.AuroraRoyalViolet
import com.aurora.notes.ui.theme.LocalAuroraDarkTheme
import com.aurora.notes.ui.theme.LocalAuroraDynamicColors
import com.aurora.notes.ui.theme.LocalAuroraPerformanceMode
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

class AuroraBackdropState(
    val layer: GraphicsLayer,
    initialBackgroundColor: Color = Color.Transparent
) {
    var originInWindow: Offset = Offset.Zero
    var isReady: Boolean = false
    var backgroundColor: Color = initialBackgroundColor
    var frameVersion by mutableIntStateOf(0)
        private set

    fun invalidate() {
        frameVersion++
    }
}

val LocalAuroraBackdropState = compositionLocalOf<AuroraBackdropState?> { null }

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
    onPillScrubPositionChange: (Float?) -> Unit = {},
    onPillScrubEnded: (Int) -> Unit = {},
    backdropState: AuroraBackdropState? = null,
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
                onPillScrubPositionChange = onPillScrubPositionChange,
                onPillScrubEnded = onPillScrubEnded,
                backdropState = backdropState,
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
                backdropState = backdropState,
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
    backdropState: AuroraBackdropState? = null,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val isDarkTheme = LocalAuroraDarkTheme.current
    val isDynamicColors = LocalAuroraDynamicColors.current
    val dynamicPrimary = MaterialTheme.colorScheme.primary
    val dynamicTertiary = MaterialTheme.colorScheme.tertiary
    val accentPrimary = if (isDynamicColors) dynamicPrimary else AuroraRoyalViolet
    val accentSecondary = if (isDynamicColors) dynamicTertiary else AuroraAmethyst
    val isPerformanceMode = LocalAuroraPerformanceMode.current
    val adaptive = rememberAuroraAdaptiveLayout()
    val supportsLiveBlur = !isPerformanceMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val pillGlassTop = when {
        isPerformanceMode && isDarkTheme -> Color(0xFF1D152E)
        isPerformanceMode -> Color(0xFFFFFFFF)
        supportsLiveBlur && isDarkTheme -> Color(0x6B221836)
        supportsLiveBlur -> Color(0x5CFFFFFF)
        isDarkTheme -> Color(0xEA1D152E)
        else -> Color(0xEEFFFFFF)
    }
    val pillGlassMid = when {
        isPerformanceMode && isDarkTheme -> Color(0xFF1D152E)
        isPerformanceMode -> Color(0xFFFFFFFF)
        supportsLiveBlur && isDarkTheme -> Color(0x42120D1D)
        supportsLiveBlur -> Color(0x38FFFFFF)
        isDarkTheme -> Color(0xE0140F20)
        else -> Color(0xE4FAF7FF)
    }
    val pillGlassBottom = when {
        isPerformanceMode && isDarkTheme -> Color(0xFF1D152E)
        isPerformanceMode -> Color(0xFFFFFFFF)
        supportsLiveBlur && isDarkTheme -> Color(0x571A122B)
        supportsLiveBlur -> Color(0x4CFBF8FF)
        isDarkTheme -> Color(0xEA1A122B)
        else -> Color(0xEEF5EEFF)
    }
    val itemColor = if (isDarkTheme) Color(0xFFE6DEFA) else Color(0xFF2B194D)
    val selectionBlurLayer = rememberGraphicsLayer()
    val selectionCapsuleWindowOrigin = remember { FloatArray(2) }
    val blurRadiusPx = with(density) { 9.dp.toPx() }
    val selectionBlurEffect = remember(blurRadiusPx, supportsLiveBlur) {
        if (supportsLiveBlur) {
            createAuroraBackdropRenderEffect(blurRadiusPx = blurRadiusPx, saturation = 1.48f)
        } else {
            null
        }
    }
    val selectionGlowBlurPx = with(density) { 10.dp.toPx() }
    val selectionGlowYOffsetPx = with(density) { 3.dp.toPx() }
    val selectionGlowPaint = if (!isPerformanceMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        remember { android.graphics.Paint().apply { isAntiAlias = true } }
    } else {
        null
    }
    val selectionGlowMaskFilter = if (!isPerformanceMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        remember(selectionGlowBlurPx) {
            android.graphics.BlurMaskFilter(
                selectionGlowBlurPx.coerceAtLeast(1f),
                android.graphics.BlurMaskFilter.Blur.NORMAL
            )
        }
    } else {
        null
    }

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
        Box(
            modifier = Modifier
                .widthIn(max = barMaxWidth)
                .fillMaxWidth()
                .height(if (adaptive.isCompactHeightLandscape) 46.dp else 62.dp)
                .let { base ->
                    if (isPerformanceMode) {
                        base
                    } else {
                        base.drawBehind {
                            drawAuroraSoftGlow(
                                shape = RoundedCornerShape(100.dp),
                                color = if (isDarkTheme) Color.Black.copy(alpha = 0.44f) else accentPrimary.copy(alpha = 0.16f),
                                blurRadiusPx = selectionGlowBlurPx,
                                yOffsetPx = selectionGlowYOffsetPx,
                                cachedPaint = selectionGlowPaint,
                                cachedMaskFilter = selectionGlowMaskFilter
                            )
                        }
                    }
                }
        ) {
        Surface(
            shape = RoundedCornerShape(100.dp),
            color = Color.Transparent,
            contentColor = itemColor,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = if (isPerformanceMode) {
                BorderStroke(
                    width = 1.dp,
                    color = if (isDarkTheme) Color(0xFF3A2D50) else Color(0xFFDFD3F3)
                )
            } else {
                BorderStroke(
                    width = 1.5.dp,
                    brush = Brush.horizontalGradient(
                        listOf(
                            accentPrimary.copy(alpha = 0.55f),
                            accentSecondary.copy(alpha = 0.72f),
                            accentPrimary.copy(alpha = 0.55f)
                        )
                    )
                )
            },
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    val pos = coords.positionInWindow()
                    if (abs(selectionCapsuleWindowOrigin[0] - pos.x) > 0.5f ||
                        abs(selectionCapsuleWindowOrigin[1] - pos.y) > 0.5f
                    ) {
                        selectionCapsuleWindowOrigin[0] = pos.x
                        selectionCapsuleWindowOrigin[1] = pos.y
                        backdropState?.invalidate()
                    }
                }
                .clip(RoundedCornerShape(100.dp))
                .drawBehind {
                    if (backdropState != null && backdropState.isReady && selectionBlurEffect != null) {
                        @Suppress("UNUSED_VARIABLE")
                        val version = backdropState.frameVersion
                        val wPx = size.width.toInt().coerceAtLeast(1)
                        val hPx = size.height.toInt().coerceAtLeast(1)
                        val origin = backdropState.originInWindow
                        val dx = -(selectionCapsuleWindowOrigin[0] - origin.x)
                        val dy = -(selectionCapsuleWindowOrigin[1] - origin.y)
                        selectionBlurLayer.renderEffect = selectionBlurEffect
                        selectionBlurLayer.record(size = IntSize(wPx, hPx)) {
                            drawRect(color = backdropState.backgroundColor)
                            translate(left = dx, top = dy) {
                                drawLayer(backdropState.layer)
                            }
                        }
                        drawLayer(selectionBlurLayer)
                    }
                }
                .background(
                    Brush.verticalGradient(
                        listOf(pillGlassTop, pillGlassMid, pillGlassBottom)
                    )
                )
                .let { base ->
                    if (isPerformanceMode) {
                        base
                    } else {
                        base.background(
                            Brush.verticalGradient(
                                0.0f to Color.White.copy(alpha = if (isDarkTheme) 0.14f else 0.36f),
                                0.36f to Color.Transparent,
                                1.0f to Color.Transparent
                            )
                        )
                    }
                }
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
                    color = accentPrimary.copy(alpha = 0.14f),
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
                            tint = accentPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = effectiveCount.toString(),
                            color = accentPrimary,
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
                        tint = accentPrimary,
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
    onPillScrubPositionChange: (Float?) -> Unit = {},
    onPillScrubEnded: (Int) -> Unit = {},
    backdropState: AuroraBackdropState? = null,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val isDarkTheme = LocalAuroraDarkTheme.current
    val isDynamicColors = LocalAuroraDynamicColors.current
    val dynamicPrimary = MaterialTheme.colorScheme.primary
    val dynamicTertiary = MaterialTheme.colorScheme.tertiary
    val currentOnTabSelected by rememberUpdatedState(onTabSelected)
    val currentOnPillScrubPositionChange by rememberUpdatedState(onPillScrubPositionChange)
    val currentOnPillScrubEnded by rememberUpdatedState(onPillScrubEnded)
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
        var lastTargetChangeMs = 0L
        var prevTargetFloat = activeTabState.value.toFloat()
        var holdFollowJob: Job? = null
        var holdCaughtUp = false
        var latestHoldTarget = activeTabState.value.toFloat()
        snapshotFlow {
            val ext = swipeProviderState.value()?.coerceIn(0f, maxIdxFloat)
            val holding = isHoldingPill
            val target = if (holding) dragTabPos else activeTabState.value.toFloat()
            Triple(ext, holding, target)
        }.collect { (extPos, holding, target) ->
            if (!holding && extPos != null) {
                wasHolding = false
                holdCaughtUp = false
                holdFollowJob?.cancel()
                holdFollowJob = null
                dropAnimJob?.cancel()
                bodyAnimJob?.cancel()
                dropAnim.snapTo(extPos)
                bodyAnim.snapTo(extPos)
                prevTargetFloat = extPos
            } else if (holding) {
                val enteringHold = !wasHolding
                wasHolding = true
                latestHoldTarget = target
                prevTargetFloat = target
                if (enteringHold) {
                    holdCaughtUp = maxOf(abs(target - dropAnim.value), abs(target - bodyAnim.value)) < 0.12f
                    dropAnimJob?.cancel()
                    bodyAnimJob?.cancel()
                }
                if (holdCaughtUp) {
                    // Tight 1:1 finger tracking once the pill has caught up (zero lag!)
                    dropAnim.snapTo(target)
                    if (holdFollowJob?.isActive != true) {
                        holdFollowJob = launch {
                            var lastNanos = androidx.compose.runtime.withFrameNanos { it }
                            while (true) {
                                val nowNanos = androidx.compose.runtime.withFrameNanos { it }
                                val dt = ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                                lastNanos = nowNanos
                                val dest = latestHoldTarget
                                dropAnim.snapTo(dest)
                                val trailAlpha = 1f - kotlin.math.exp(-32f * dt)
                                val nextBody = bodyAnim.value + (dest - bodyAnim.value) * trailAlpha
                                if (abs(dest - nextBody) < 0.002f) {
                                    bodyAnim.snapTo(dest)
                                } else {
                                    bodyAnim.snapTo(nextBody)
                                }
                            }
                        }
                    }
                } else if (holdFollowJob?.isActive != true) {
                    // Initial hold far from current pill: glide smoothly into the finger, then lock 1:1
                    holdFollowJob = launch {
                        var lastNanos = androidx.compose.runtime.withFrameNanos { it }
                        while (true) {
                            val nowNanos = androidx.compose.runtime.withFrameNanos { it }
                            val dt = ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                            lastNanos = nowNanos
                            val dest = latestHoldTarget
                            if (!holdCaughtUp) {
                                val dist = maxOf(abs(dest - dropAnim.value), abs(dest - bodyAnim.value))
                                if (dist < 0.12f) {
                                    holdCaughtUp = true
                                    dropAnim.snapTo(dest)
                                } else {
                                    val leadAlpha = 1f - kotlin.math.exp(-19f * dt)
                                    val trailAlpha = 1f - kotlin.math.exp(-14f * dt)
                                    val nextDrop = dropAnim.value + (dest - dropAnim.value) * leadAlpha
                                    var nextBody = bodyAnim.value + (dest - bodyAnim.value) * trailAlpha
                                    val stretch = nextDrop - nextBody
                                    if (abs(stretch) > 0.24f) {
                                        nextBody = nextDrop - if (stretch > 0f) 0.24f else -0.24f
                                    }
                                    dropAnim.snapTo(nextDrop)
                                    bodyAnim.snapTo(nextBody)
                                }
                            } else {
                                dropAnim.snapTo(dest)
                                val trailAlpha = 1f - kotlin.math.exp(-32f * dt)
                                val nextBody = bodyAnim.value + (dest - bodyAnim.value) * trailAlpha
                                if (abs(dest - nextBody) < 0.002f) {
                                    bodyAnim.snapTo(dest)
                                } else {
                                    bodyAnim.snapTo(nextBody)
                                }
                            }
                        }
                    }
                }
            } else {
                val targetChanged = abs(target - prevTargetFloat) > 0.01f
                val returningFromHold = wasHolding
                if (returningFromHold) {
                    holdCaughtUp = false
                    holdFollowJob?.cancel()
                    holdFollowJob = null
                }
                if (!targetChanged && !returningFromHold && (dropAnimJob?.isActive == true || bodyAnimJob?.isActive == true)) {
                    return@collect
                }
                val hopDist = abs(target - prevTargetFloat)
                val currentDist = abs(target - dropAnim.value)
                val effectiveDist = maxOf(hopDist, currentDist)
                val isFarHop = effectiveDist >= 1.5f
                if (targetChanged) {
                    prevTargetFloat = target
                }
                if (returningFromHold) {
                    wasHolding = false
                }
                dropAnimJob?.cancel()
                bodyAnimJob?.cancel()
                val dropStiffness = if (isFarHop) 175f else 265f
                val dropDamping = if (isFarHop) 0.90f else 0.88f
                val bodyStiffness = if (isFarHop) 130f else 200f
                val bodyDamping = if (isFarHop) 0.92f else 0.90f
                dropAnimJob = launch {
                    dropAnim.animateTo(
                        targetValue = target,
                        animationSpec = spring(
                            dampingRatio = dropDamping,
                            stiffness = dropStiffness
                        )
                    )
                }
                bodyAnimJob = launch {
                    bodyAnim.animateTo(
                        targetValue = target,
                        animationSpec = spring(
                            dampingRatio = bodyDamping,
                            stiffness = bodyStiffness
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

    val isPerformanceMode = LocalAuroraPerformanceMode.current
    val supportsLiveBlur = !isPerformanceMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val glassTopColor = when {
        isPerformanceMode && isDarkTheme -> Color(0xFF1D152E)
        isPerformanceMode -> Color(0xFFFFFFFF)
        supportsLiveBlur && isDarkTheme -> Color(0x4A221836)
        supportsLiveBlur -> Color(0x40FFFFFF)
        isDarkTheme -> Color(0xEB1D152E)
        else -> Color(0xEEFFFFFF)
    }
    val glassMidColor = when {
        isPerformanceMode && isDarkTheme -> Color(0xFF1D152E)
        isPerformanceMode -> Color(0xFFFFFFFF)
        supportsLiveBlur && isDarkTheme -> Color(0x28120D1D)
        supportsLiveBlur -> Color(0x22FFFFFF)
        isDarkTheme -> Color(0xE0140F20)
        else -> Color(0xE4FAF7FF)
    }
    val glassBottomColor = when {
        isPerformanceMode && isDarkTheme -> Color(0xFF1D152E)
        isPerformanceMode -> Color(0xFFFFFFFF)
        supportsLiveBlur && isDarkTheme -> Color(0x3A1A122B)
        supportsLiveBlur -> Color(0x34FBF8FF)
        isDarkTheme -> Color(0xEB1A122B)
        else -> Color(0xEEF5EEFF)
    }
    val glassSheenBrush = remember(isDarkTheme, supportsLiveBlur, isPerformanceMode) {
        Brush.verticalGradient(listOf(glassTopColor, glassMidColor, glassBottomColor))
    }
    val accentPrimary = if (isDynamicColors) dynamicPrimary else AuroraRoyalViolet
    val innerSpecularBorder = remember(isDarkTheme, isPerformanceMode, isDynamicColors, dynamicPrimary) {
        if (isPerformanceMode) {
            BorderStroke(
                width = 1.dp,
                color = if (isDarkTheme) Color(0xFF3A2D50) else Color(0xFFDFD3F3)
            )
        } else {
            BorderStroke(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    if (isDarkTheme) {
                        listOf(
                            Color.White.copy(alpha = 0.24f),
                            Color.White.copy(alpha = 0.06f),
                            Color.Black.copy(alpha = 0.24f)
                        )
                    } else {
                        listOf(
                            Color.White.copy(alpha = 0.86f),
                            Color.White.copy(alpha = 0.22f),
                            accentPrimary.copy(alpha = 0.12f)
                        )
                    }
                )
            )
        }
    }
    val unselectedItemColor = if (isDarkTheme) Color(0xFFEBE4FA) else Color(0xFF2B194D)
    val baseRimColor = if (isDynamicColors) {
        dynamicPrimary.copy(alpha = 0.16f)
    } else if (isDarkTheme) Color(0xFFC296FD).copy(alpha = 0.14f) else AuroraRoyalViolet.copy(alpha = 0.14f)
    val rimPeakColor = if (isDynamicColors) {
        dynamicTertiary.copy(alpha = 0.80f)
    } else if (isDarkTheme) Color(0xFFDDD6FE).copy(alpha = 0.82f) else AuroraAmethyst.copy(alpha = 0.78f)
    val rimMidColor = if (isDynamicColors) {
        dynamicPrimary.copy(alpha = 0.72f)
    } else if (isDarkTheme) Color(0xFFC296FD).copy(alpha = 0.68f) else Color(0xFF7C3AED).copy(alpha = 0.66f)
    val rimEdgeColor = if (isDynamicColors) {
        dynamicPrimary.copy(alpha = 0.30f)
    } else if (isDarkTheme) Color(0xFF8B5CF6).copy(alpha = 0.32f) else AuroraRoyalViolet.copy(alpha = 0.28f)

    val pillBlurLayer = rememberGraphicsLayer()
    val capsuleWindowOrigin = remember { FloatArray(2) }
    val blurRadiusPx = with(density) { 9.dp.toPx() }
    val pillBlurEffect = remember(blurRadiusPx, supportsLiveBlur) {
        if (supportsLiveBlur) {
            createAuroraBackdropRenderEffect(blurRadiusPx = blurRadiusPx, saturation = 1.48f)
        } else {
            null
        }
    }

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
                    val glowInnerStroke = Stroke(width = 3.2.dp.toPx())
                    val glowOuterStroke = Stroke(width = 5.5.dp.toPx())
                    val rimSize = Size((w - rimWidthPx).coerceAtLeast(1f), (h - rimWidthPx).coerceAtLeast(1f))
                    val rimCornerRadius = CornerRadius(h * 0.5f, h * 0.5f)
                    val rimHalfSpanPx = (w * 0.28f).coerceAtLeast(h * 1.1f)
                    val movingRimBrush = Brush.horizontalGradient(
                        0.0f to rimEdgeColor.copy(alpha = 0f),
                        0.16f to rimEdgeColor,
                        0.34f to rimMidColor,
                        0.50f to rimPeakColor,
                        0.66f to rimMidColor,
                        0.84f to rimEdgeColor,
                        1.0f to rimEdgeColor.copy(alpha = 0f),
                        startX = -rimHalfSpanPx,
                        endX = rimHalfSpanPx
                    )
                    val useNativeBlurGlow = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                    val shadowBlurPx = 10.dp.toPx()
                    val shadowYOffsetPx = 3.dp.toPx()
                    val capsuleShadowColor = if (isDarkTheme) {
                        Color.Black.copy(alpha = 0.42f)
                    } else {
                        Color(0xFF1E1A24).copy(alpha = 0.12f)
                    }
                    val capsuleShadowPaint = if (useNativeBlurGlow) {
                        android.graphics.Paint().apply {
                            isAntiAlias = true
                            style = android.graphics.Paint.Style.FILL
                            setColor(capsuleShadowColor.toArgb())
                            maskFilter = android.graphics.BlurMaskFilter(
                                shadowBlurPx.coerceAtLeast(1f),
                                android.graphics.BlurMaskFilter.Blur.NORMAL
                            )
                        }
                    } else {
                        null
                    }
                    val rimShader = if (useNativeBlurGlow) {
                        android.graphics.LinearGradient(
                            -rimHalfSpanPx,
                            0f,
                            rimHalfSpanPx,
                            0f,
                            intArrayOf(
                                rimEdgeColor.copy(alpha = 0f).toArgb(),
                                rimEdgeColor.toArgb(),
                                rimMidColor.toArgb(),
                                rimPeakColor.toArgb(),
                                rimMidColor.toArgb(),
                                rimEdgeColor.toArgb(),
                                rimEdgeColor.copy(alpha = 0f).toArgb()
                            ),
                            floatArrayOf(0.0f, 0.16f, 0.34f, 0.50f, 0.66f, 0.84f, 1.0f),
                            android.graphics.Shader.TileMode.CLAMP
                        )
                    } else {
                        null
                    }
                    val rimShaderMatrix = if (useNativeBlurGlow) android.graphics.Matrix() else null
                    val rimGlowPaint = if (useNativeBlurGlow) {
                        android.graphics.Paint().apply {
                            isAntiAlias = true
                            style = android.graphics.Paint.Style.STROKE
                            strokeWidth = 3.4.dp.toPx()
                            shader = rimShader
                            maskFilter = android.graphics.BlurMaskFilter(
                                3.6.dp.toPx().coerceAtLeast(1f),
                                android.graphics.BlurMaskFilter.Blur.NORMAL
                            )
                        }
                    } else {
                        null
                    }
                    val bounds = FloatArray(2)

                    fun resolveGlowCenterX(): Float {
                        val externalSwipePos = swipeTabPositionProvider()
                        val clampedExternal = if (!isHoldingPill) {
                            externalSwipePos?.coerceIn(0f, (tabCountOuter - 1).toFloat())
                        } else {
                            null
                        }
                        val drawDropPos = clampedExternal ?: dropAnim.value
                        val drawBodyPos = clampedExternal ?: bodyAnim.value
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
                        if (isPerformanceMode) {
                            drawContent()
                            return@onDrawWithContent
                        }
                        val glowCenterX = resolveGlowCenterX()
                        val holdT = pillHoldExpandState.value

                        // Soft ambient drop shadow + feathered Gaussian perimeter glow around the capsule
                        if (useNativeBlurGlow && capsuleShadowPaint != null && rimGlowPaint != null && rimShader != null && rimShaderMatrix != null) {
                            drawIntoCanvas { canvas ->
                                val nativeCanvas = canvas.nativeCanvas
                                nativeCanvas.drawRoundRect(
                                    rimInsetPx,
                                    rimInsetPx + shadowYOffsetPx,
                                    w - rimInsetPx,
                                    h - rimInsetPx + shadowYOffsetPx,
                                    h * 0.5f,
                                    h * 0.5f,
                                    capsuleShadowPaint
                                )
                                rimShaderMatrix.setTranslate(glowCenterX, 0f)
                                rimShader.setLocalMatrix(rimShaderMatrix)
                                rimGlowPaint.alpha = ((0.64f + 0.20f * holdT) * 255f).roundToInt().coerceIn(0, 255)
                                nativeCanvas.drawRoundRect(
                                    rimInsetPx,
                                    rimInsetPx,
                                    w - rimInsetPx,
                                    h - rimInsetPx,
                                    h * 0.5f,
                                    h * 0.5f,
                                    rimGlowPaint
                                )
                            }
                        } else {
                            translate(left = glowCenterX, top = 0f) {
                                drawRoundRect(
                                    brush = movingRimBrush,
                                    topLeft = Offset(-glowCenterX + rimInsetPx, rimInsetPx),
                                    size = rimSize,
                                    cornerRadius = rimCornerRadius,
                                    alpha = 0.14f + 0.06f * holdT,
                                    style = glowOuterStroke
                                )
                                drawRoundRect(
                                    brush = movingRimBrush,
                                    topLeft = Offset(-glowCenterX + rimInsetPx, rimInsetPx),
                                    size = rimSize,
                                    cornerRadius = rimCornerRadius,
                                    alpha = 0.28f + 0.10f * holdT,
                                    style = glowInnerStroke
                                )
                            }
                        }

                        // Draw the floating Surface and its contents
                        drawContent()

                        // Subtle base violet border line around the entire capsule
                        drawRoundRect(
                            color = baseRimColor,
                            topLeft = Offset(rimInsetPx, rimInsetPx),
                            size = rimSize,
                            cornerRadius = rimCornerRadius,
                            style = rimStroke
                        )

                        // Softened moving purple highlight sweeping above, under, behind & in front along the 1.5dp border line
                        translate(left = glowCenterX, top = 0f) {
                            drawRoundRect(
                                brush = movingRimBrush,
                                topLeft = Offset(-glowCenterX + rimInsetPx, rimInsetPx),
                                size = rimSize,
                                cornerRadius = rimCornerRadius,
                                alpha = 0.64f + 0.14f * holdT,
                                style = rimStroke
                            )
                        }
                    }
                }
        ) {
        Surface(
            shape = RoundedCornerShape(100.dp),
            color = Color.Transparent,
            contentColor = unselectedItemColor,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = innerSpecularBorder,
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    val pos = coords.positionInWindow()
                    if (abs(capsuleWindowOrigin[0] - pos.x) > 0.5f ||
                        abs(capsuleWindowOrigin[1] - pos.y) > 0.5f
                    ) {
                        capsuleWindowOrigin[0] = pos.x
                        capsuleWindowOrigin[1] = pos.y
                        backdropState?.invalidate()
                    }
                }
                .clip(RoundedCornerShape(100.dp))
                .drawBehind {
                    val wPx = size.width.toInt().coerceAtLeast(1)
                    val hPx = size.height.toInt().coerceAtLeast(1)
                    val holdT = pillHoldExpandState.value
                    val activeIdx = if (isHoldingPill) dragTabPos else dropAnim.value
                    val tabFrac = (activeIdx + 0.5f) / items.size.coerceAtLeast(1).toFloat()
                    val flowCenterX = (tabFrac * size.width).coerceIn(0f, size.width)
                    if (backdropState != null && backdropState.isReady && pillBlurEffect != null) {
                        @Suppress("UNUSED_VARIABLE")
                        val version = backdropState.frameVersion
                        val origin = backdropState.originInWindow
                        val dx = -(capsuleWindowOrigin[0] - origin.x)
                        val dy = -(capsuleWindowOrigin[1] - origin.y)
                        val activeEffect = if (!isPerformanceMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            createAuroraLiquidFlowRenderEffect(
                                blurRadiusPx = blurRadiusPx,
                                saturation = if (holdT > 0.02f) 1.56f else 1.48f,
                                widthPx = size.width,
                                heightPx = size.height,
                                centerXPx = flowCenterX,
                                phase = activeIdx * 1.9f + holdT * 2.4f,
                                strength = 0.45f + 0.35f * holdT
                            ) ?: pillBlurEffect
                        } else {
                            pillBlurEffect
                        }
                        pillBlurLayer.renderEffect = activeEffect
                        pillBlurLayer.record(size = IntSize(wPx, hPx)) {
                            drawRect(color = backdropState.backgroundColor)
                            translate(left = dx, top = dy) {
                                drawLayer(backdropState.layer)
                            }
                        }
                        drawLayer(pillBlurLayer)
                    }
                }
                .background(glassSheenBrush)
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
                                    if (abs(currentX - startX) > touchSlopPx * 0.9f) {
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
                                var lastLiveHoveredTab = currentActiveTargetTab
                                dragTabPos = ((currentX / tabWidthPx) - 0.5f)
                                    .coerceIn(0f, (items.size - 1).toFloat())
                                currentOnPillScrubPositionChange(dragTabPos)
                                val initialHovered = dragTabPos.roundToInt().coerceIn(0, items.size - 1)
                                if (initialHovered != lastLiveHoveredTab) {
                                    lastLiveHoveredTab = initialHovered
                                    triggerNavbarHaptic(view, context, currentHapticsEnabled)
                                }

                                try {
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
                                        currentOnPillScrubPositionChange(dragTabPos)
                                        val liveHovered = dragTabPos.roundToInt().coerceIn(0, items.size - 1)
                                        if (liveHovered != lastLiveHoveredTab) {
                                            lastLiveHoveredTab = liveHovered
                                            triggerNavbarHaptic(view, context, currentHapticsEnabled)
                                        }
                                    }
                                } finally {
                                    val landedTab = dragTabPos.roundToInt().coerceIn(0, items.size - 1)
                                    isHoldingPill = false
                                    if (landedTab != lastLiveHoveredTab) {
                                        triggerNavbarHaptic(view, context, currentHapticsEnabled)
                                    }
                                    currentOnPillScrubEnded(landedTab)
                                    if (landedTab != currentActiveTargetTab) {
                                        currentOnTabSelected(landedTab)
                                    }
                                    currentOnPillScrubPositionChange(null)
                                }
                            } else {
                                isHoldingPill = false
                                if (pointerReleased && initialTappedTab != currentActiveTargetTab) {
                                    triggerNavbarHaptic(view, context, currentHapticsEnabled)
                                    currentOnTabSelected(initialTappedTab)
                                }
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
                            val holdHorizGrowPx = 0.dp.toPx()
                            val fillBrush = Brush.horizontalGradient(
                                colors = when {
                                    isDynamicColors && isPerformanceMode -> listOf(
                                        dynamicPrimary,
                                        dynamicTertiary
                                    )
                                    isDynamicColors -> listOf(
                                        dynamicPrimary.copy(alpha = 0.84f),
                                        dynamicTertiary.copy(alpha = 0.78f)
                                    )
                                    isPerformanceMode && isDarkTheme -> listOf(
                                        Color(0xFF8347F0),
                                        Color(0xFF934DF2)
                                    )
                                    isPerformanceMode -> listOf(
                                        Color(0xFF6929F5),
                                        Color(0xFF7B35E8)
                                    )
                                    isDarkTheme -> listOf(
                                        Color(0xB86929F5),
                                        Color(0xAD7B35E8),
                                        Color(0xB3B86BFF)
                                    )
                                    else -> listOf(
                                        Color(0xAD6929F5),
                                        Color(0xA37B35E8),
                                        Color(0xA8B86BFF)
                                    )
                                },
                                startX = 0f,
                                endX = tabWidthPx * 1.15f
                            )
                            val sheenBrush = if (isDarkTheme) {
                                Brush.verticalGradient(
                                    0.0f to Color.White.copy(alpha = 0.12f),
                                    0.52f to Color.Transparent,
                                    1.0f to (if (isDynamicColors) dynamicTertiary else Color(0xFFB86BFF)).copy(alpha = 0.14f),
                                    startY = 0f,
                                    endY = h
                                )
                            } else {
                                Brush.verticalGradient(
                                    0.0f to Color.White.copy(alpha = 0.14f),
                                    0.52f to Color.Transparent,
                                    1.0f to (if (isDynamicColors) dynamicTertiary else Color(0xFFB86BFF)).copy(alpha = 0.12f),
                                    startY = 0f,
                                    endY = h
                                )
                            }
                            val activePillGlowColor = if (isDynamicColors) dynamicPrimary else Color(0xFF6929F5)
                            val usePillBlurGlow = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                            val pillGlowBlurPx = 8.dp.toPx()
                            val pillGlowYOffsetPx = 1.5.dp.toPx()
                            val pillGlowPaint = if (usePillBlurGlow) {
                                android.graphics.Paint().apply {
                                    isAntiAlias = true
                                    style = android.graphics.Paint.Style.FILL
                                    maskFilter = android.graphics.BlurMaskFilter(
                                        pillGlowBlurPx.coerceAtLeast(1f),
                                        android.graphics.BlurMaskFilter.Blur.NORMAL
                                    )
                                }
                            } else {
                                null
                            }
                            val activePillRimStroke = Stroke(width = 0.85.dp.toPx())
                            val activePillRimBrush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (isDarkTheme) 0.24f else 0.34f),
                                    Color.Transparent,
                                    (if (isDynamicColors) dynamicTertiary else Color(0xFFB86BFF)).copy(alpha = 0.16f)
                                ),
                                startY = 0f,
                                endY = h
                            )
                            val bounds = FloatArray(2)

                            onDrawBehind {
                                val externalSwipePos = swipeTabPositionProvider()
                                val clampedExternal = if (!isHoldingPill) {
                                    externalSwipePos?.coerceIn(0f, (tabCount - 1).toFloat())
                                } else {
                                    null
                                }
                                val drawDropPos = clampedExternal ?: dropAnim.value
                                val drawBodyPos = clampedExternal ?: bodyAnim.value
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

                                translate(left = clampedLeft, top = vertInset) {
                                    // Soft violet outer halo dispersing through the frosted shell (skipped in Performance Mode)
                                    if (!isPerformanceMode) {
                                        val baseAlpha = (if (isDarkTheme) 0.42f else 0.34f) + 0.12f * holdT
                                        if (usePillBlurGlow && pillGlowPaint != null) {
                                            drawIntoCanvas { canvas ->
                                                pillGlowPaint.setColor(activePillGlowColor.copy(alpha = baseAlpha).toArgb())
                                                canvas.nativeCanvas.drawRoundRect(
                                                    0f,
                                                    pillGlowYOffsetPx,
                                                    pillWidth,
                                                    pillHeightPx + pillGlowYOffsetPx,
                                                    pillHeightPx * 0.5f,
                                                    pillHeightPx * 0.5f,
                                                    pillGlowPaint
                                                )
                                            }
                                        } else {
                                            val glowRadius = (pillWidth.coerceAtLeast(pillHeightPx) * 0.65f).coerceAtLeast(1f)
                                            val glowCenter = Offset(pillWidth * 0.5f, pillHeightPx * 0.5f + pillGlowYOffsetPx)
                                            drawRoundRect(
                                                brush = Brush.radialGradient(
                                                    0.0f to activePillGlowColor.copy(alpha = baseAlpha * 0.7f),
                                                    0.65f to activePillGlowColor.copy(alpha = baseAlpha * 0.25f),
                                                    1.0f to Color.Transparent,
                                                    center = glowCenter,
                                                    radius = glowRadius
                                                ),
                                                topLeft = Offset(-3.dp.toPx(), -3.dp.toPx() + pillGlowYOffsetPx),
                                                size = Size(pillWidth + 6.dp.toPx(), pillHeightPx + 6.dp.toPx()),
                                                cornerRadius = CornerRadius(pillHeightPx * 0.5f + 3.dp.toPx(), pillHeightPx * 0.5f + 3.dp.toPx())
                                            )
                                        }
                                    }
                                    // Semi-translucent vibrant Aurora violet glass tint over the blurred backdrop
                                    drawRoundRect(
                                        brush = fillBrush,
                                        topLeft = Offset.Zero,
                                        size = pillSize,
                                        cornerRadius = dynamicCornerRadius
                                    )
                                    // Soft internal vertical sheen + delicate top specular rim (skipped in Performance Mode)
                                    if (!isPerformanceMode) {
                                        drawRoundRect(
                                            brush = sheenBrush,
                                            topLeft = Offset.Zero,
                                            size = pillSize,
                                            cornerRadius = dynamicCornerRadius
                                        )
                                        drawRoundRect(
                                            brush = activePillRimBrush,
                                            topLeft = Offset.Zero,
                                            size = pillSize,
                                            cornerRadius = dynamicCornerRadius,
                                            style = activePillRimStroke
                                        )
                                    }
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
                            animationSpec = tween(durationMillis = 200),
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
                                .fillMaxHeight()
                                .padding(horizontal = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.label,
                                        tint = contentColor,
                                        modifier = Modifier
                                            .size(if (adaptive.isCompactHeightLandscape) 14.dp else 16.dp)
                                            .graphicsLayer {
                                                val s = iconScaleState.value
                                                scaleX = s
                                                scaleY = s
                                            }
                                    )
                                    if (item.badge > 0) {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (isSelected) Color.White else accentPrimary,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .offset(x = 5.dp, y = (-6).dp)
                                                .defaultMinSize(minWidth = 13.dp, minHeight = 13.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 2.5.dp)) {
                                                Text(
                                                    text = if (item.badge > 99) "99+" else item.badge.toString(),
                                                    color = if (isSelected) accentPrimary else Color.White,
                                                    fontSize = 7.5.sp,
                                                    lineHeight = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.width(if (item.badge > 0) 7.dp else 4.dp))
                                Text(
                                    text = item.label,
                                    color = contentColor,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = contentColor,
                                        fontSize = if (adaptive.isCompactHeightLandscape) 9.5.sp else 10.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                    ),
                                    maxLines = 1,
                                    softWrap = false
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

/**
 * Circular Create New Note floating action button styled with the same frosted translucent
 * Aurora violet glass finish as the active navigation pill. Uses live RenderEffect blur on
 * Android 12+ (API 31+) and a higher-opacity frosted violet fallback on older Android versions.
 */
@Composable
fun FrostedAuroraFab(
    onClick: () -> Unit,
    isExpanded: Boolean,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val isDarkTheme = LocalAuroraDarkTheme.current
    val isPerformanceMode = LocalAuroraPerformanceMode.current
    val isDynamicColors = LocalAuroraDynamicColors.current
    val dynamicPrimary = MaterialTheme.colorScheme.primary
    val dynamicTertiary = MaterialTheme.colorScheme.tertiary
    val backdropState = if (isPerformanceMode) null else LocalAuroraBackdropState.current
    val supportsLiveBlur = !isPerformanceMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val fabBlurLayer = rememberGraphicsLayer()
    val fabWindowOrigin = remember { FloatArray(2) }
    val blurRadiusPx = with(density) { 9.dp.toPx() }
    val fabBlurEffect = remember(blurRadiusPx, supportsLiveBlur) {
        if (supportsLiveBlur) {
            createAuroraBackdropRenderEffect(blurRadiusPx = blurRadiusPx, saturation = 1.50f)
        } else {
            null
        }
    }
    val fabGlowBlurPx = with(density) { 12.dp.toPx() }
    val fabGlowYOffsetPx = with(density) { 3.5.dp.toPx() }
    val fabGlowPaint = if (!isPerformanceMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        remember { android.graphics.Paint().apply { isAntiAlias = true } }
    } else {
        null
    }
    val fabGlowMaskFilter = if (!isPerformanceMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        remember(fabGlowBlurPx) {
            android.graphics.BlurMaskFilter(
                fabGlowBlurPx.coerceAtLeast(1f),
                android.graphics.BlurMaskFilter.Blur.NORMAL
            )
        }
    } else {
        null
    }

    val glassColors = when {
        isDynamicColors -> listOf(
            dynamicPrimary,
            dynamicTertiary
        )
        isPerformanceMode && isDarkTheme -> listOf(
            Color(0xFF8347F0),
            Color(0xFF7B35E8)
        )
        isPerformanceMode -> listOf(
            Color(0xFF6929F5),
            Color(0xFF7B35E8)
        )
        else -> listOf(
            Color(0xFF6929F5),
            Color(0xFF7B35E8),
            Color(0xFFB86BFF)
        )
    }
    val fillBrush = remember(glassColors) {
        Brush.linearGradient(colors = glassColors)
    }

    val fabInteractionSource = remember { MutableInteractionSource() }
    val isFabPressed by fabInteractionSource.collectIsPressedAsState()
    val coroutineScope = rememberCoroutineScope()
    val pressScale by animateFloatAsState(
        targetValue = if (isFabPressed) 0.88f else 1f,
        animationSpec = spring(
            dampingRatio = 0.52f,
            stiffness = 460f
        ),
        label = "fab_press_scale"
    )
    var iconSpinTarget by remember { mutableFloatStateOf(0f) }
    val iconSpinAngle by animateFloatAsState(
        targetValue = iconSpinTarget,
        animationSpec = spring(
            dampingRatio = 0.58f,
            stiffness = 380f
        ),
        label = "fab_icon_spin"
    )
    val rippleProgress = remember { Animatable(0f) }
    val rippleAlpha = remember { Animatable(0f) }
    val shadowBaseColor = if (isDynamicColors) dynamicPrimary else Color(0xFF6929F5)

    // Use a plain Box with a feathered Gaussian BlurMaskFilter glow instead of Surface(shadowElevation)
    // so no hardware shadow caster octagon bleeds through the translucent frosted violet circle.
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .then(
                if (isPerformanceMode) {
                    Modifier
                } else {
                    Modifier.drawBehind {
                        drawAuroraSoftGlow(
                            shape = CircleShape,
                            color = shadowBaseColor.copy(alpha = if (isDarkTheme) 0.50f else 0.42f),
                            blurRadiusPx = fabGlowBlurPx,
                            yOffsetPx = fabGlowYOffsetPx,
                            cachedPaint = fabGlowPaint,
                            cachedMaskFilter = fabGlowMaskFilter
                        )
                        val rAlpha = rippleAlpha.value
                        if (rAlpha > 0.01f) {
                            val radius = (size.minDimension * 0.5f) * (0.90f + rippleProgress.value * 0.95f)
                            drawCircle(
                                color = Color(0xFFB86BFF).copy(alpha = rAlpha),
                                radius = radius,
                                style = Stroke(width = (2.2f * (1f - rippleProgress.value * 0.55f)).dp.toPx())
                            )
                        }
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    if (backdropState != null) {
                        val pos = coords.positionInWindow()
                        if (abs(fabWindowOrigin[0] - pos.x) > 0.5f ||
                            abs(fabWindowOrigin[1] - pos.y) > 0.5f
                        ) {
                            fabWindowOrigin[0] = pos.x
                            fabWindowOrigin[1] = pos.y
                            backdropState.invalidate()
                        }
                    }
                }
                .clip(CircleShape)
                .drawBehind {
                    if (backdropState != null && backdropState.isReady && fabBlurEffect != null) {
                        @Suppress("UNUSED_VARIABLE")
                        val version = backdropState.frameVersion
                        val wPx = size.width.toInt().coerceAtLeast(1)
                        val hPx = size.height.toInt().coerceAtLeast(1)
                        val origin = backdropState.originInWindow
                        val dx = -(fabWindowOrigin[0] - origin.x)
                        val dy = -(fabWindowOrigin[1] - origin.y)
                        fabBlurLayer.renderEffect = fabBlurEffect
                        fabBlurLayer.record(size = IntSize(wPx, hPx)) {
                            drawRect(color = backdropState.backgroundColor)
                            translate(left = dx, top = dy) {
                                drawLayer(backdropState.layer)
                            }
                        }
                        drawLayer(fabBlurLayer)
                    }
                }
                .background(fillBrush)
                .clickable(
                    interactionSource = fabInteractionSource,
                    indication = null,
                    role = Role.Button
                ) {
                    if (!isPerformanceMode) {
                        iconSpinTarget += 90f
                        coroutineScope.launch {
                            rippleProgress.snapTo(0f)
                            rippleAlpha.snapTo(0.70f)
                            launch {
                                rippleProgress.animateTo(1f, tween(durationMillis = 480))
                            }
                            launch {
                                rippleAlpha.animateTo(0f, tween(durationMillis = 480))
                            }
                        }
                    }
                    onClick()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isExpanded) Icons.Default.Close else Icons.Default.Add,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.graphicsLayer {
                    rotationZ = iconSpinAngle
                }
            )
        }
    }
}

