package com.aurora.notes

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.aurora.notes.model.Note
import com.aurora.notes.model.NoteType
import com.aurora.notes.ui.components.AnimatedBottomPillBar
import com.aurora.notes.ui.components.AuroraBackdropState
import com.aurora.notes.ui.components.FrostedAuroraFab
import com.aurora.notes.ui.components.FrostedGlassVariant
import com.aurora.notes.ui.components.frostedAuroraSurface
import com.aurora.notes.ui.components.LocalAuroraBackdropState
import com.aurora.notes.ui.components.SelectionActionBarState
import com.aurora.notes.ui.components.rememberAuroraAdaptiveLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.platform.LocalContext
import com.aurora.notes.ui.components.FloatingSelectionActionBar
import com.aurora.notes.ui.screens.NoteEditorScreen
import com.aurora.notes.ui.screens.NotesScreen
import com.aurora.notes.ui.screens.SettingsScreen
import com.aurora.notes.ui.screens.TrashScreen
import com.aurora.notes.ui.theme.AuroraRoyalViolet
import com.aurora.notes.ui.theme.AuroraTheme
import com.aurora.notes.model.ChecklistItem
import com.aurora.notes.ui.theme.LocalAuroraDarkTheme
import com.aurora.notes.ui.theme.LocalAuroraDynamicColors
import com.aurora.notes.ui.theme.LocalAuroraPerformanceMode
import com.aurora.notes.util.NoteShareHelper
import com.aurora.notes.util.ReminderHelper
import com.aurora.notes.util.sortNotesForDisplay
import com.aurora.notes.viewmodel.NotesViewModel

class MainActivity : FragmentActivity() {

    companion object {
        const val ACTION_CREATE_NOTE = "com.aurora.notes.action.CREATE_NOTE"
        const val ACTION_CREATE_CHECKLIST_NOTE = "com.aurora.notes.action.CREATE_CHECKLIST_NOTE"
        const val ACTION_CREATE_HANDWRITING_NOTE = "com.aurora.notes.action.CREATE_HANDWRITING_NOTE"
        const val ACTION_OPEN_NOTE = "com.aurora.notes.action.OPEN_NOTE"
        const val EXTRA_NOTE_ID = "com.aurora.notes.extra.NOTE_ID"
    }

    private val viewModel: NotesViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.decorView.isForceDarkAllowed = false
        }
        handleIncomingIntent(intent)
        setContent {
            val themeMode by viewModel.themeMode.collectAsState()
            val followSystemColors by viewModel.followSystemColors.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = when (themeMode.lowercase()) {
                "dark" -> true
                "light" -> false
                else -> systemDark
            }

            AuroraTheme(darkTheme = useDarkTheme, followSystemColors = followSystemColors) {
                AuroraApp(
                    viewModel = viewModel,
                    onTriggerBiometricAuth = { onSuccess, onError ->
                        showBiometricPrompt(this, onSuccess, onError)
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(incoming: Intent?) {
        if (incoming == null) return

        if (incoming.getBooleanExtra("extra_updated_restarted", false)) {
            incoming.removeExtra("extra_updated_restarted")
            viewModel.onAppUpdatedRestart()
            Toast.makeText(
                this,
                "Aurora Notes updated & restarted (v${BuildConfig.VERSION_NAME})",
                Toast.LENGTH_LONG
            ).show()
        }

        when (incoming.action) {
            ACTION_CREATE_NOTE -> {
                incoming.action = null
                viewModel.requestCreateNoteFromShortcut()
            }
            ACTION_CREATE_CHECKLIST_NOTE -> {
                incoming.action = null
                viewModel.requestCreateChecklistNoteFromShortcut()
            }
            ACTION_CREATE_HANDWRITING_NOTE -> {
                incoming.action = null
                viewModel.requestCreateHandwritingNoteFromShortcut()
            }
            ACTION_OPEN_NOTE -> {
                val noteId = incoming.getStringExtra(EXTRA_NOTE_ID)
                incoming.action = null
                incoming.removeExtra(EXTRA_NOTE_ID)
                if (!noteId.isNullOrBlank()) {
                    viewModel.requestOpenNoteById(noteId)
                }
            }
            Intent.ACTION_VIEW, Intent.ACTION_EDIT -> {
                val fileUri = incoming.data
                if (fileUri != null) {
                    incoming.action = null
                    incoming.data = null
                    viewModel.requestOpenMarkdownUri(fileUri) { _, message ->
                        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResumed()
    }

    override fun onPause() {
        viewModel.onAppPaused()
        super.onPause()
    }

    private fun showBiometricPrompt(
        activity: FragmentActivity,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val biometricPrompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    onError(errString.toString())
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    onError("Authentication failed")
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Aurora Notes Security")
            .setSubtitle("Verify your identity with biometric or device PIN")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()

        try {
            biometricPrompt.authenticate(promptInfo)
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Biometric prompt error")
        }
    }
}

@Composable
fun AuroraApp(
    viewModel: NotesViewModel,
    onTriggerBiometricAuth: (onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { _, _ -> }
) {
    val activeEditingNote by viewModel.activeEditingNote.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val selectedArchiveCategory by viewModel.selectedArchiveCategory.collectAsState()
    val isGridView by viewModel.isGridView.collectAsState()
    val sortOption by viewModel.sortOption.collectAsState()
    val pendingUndo by viewModel.pendingUndo.collectAsState()
    val filteredTrashedNotes by viewModel.filteredTrashedNotes.collectAsState()
    val allActiveNotes by viewModel.allActiveNotes.collectAsState()
    val allHiddenNotes by viewModel.allHiddenNotes.collectAsState()
    val allArchivedNotes by viewModel.allArchivedNotes.collectAsState()
    val userTags by viewModel.userTags.collectAsState()
    val hiddenUserTags by viewModel.hiddenUserTags.collectAsState()
    val hiddenSearchQuery by viewModel.hiddenSearchQuery.collectAsState()
    val selectedHiddenCategory by viewModel.selectedHiddenCategory.collectAsState()
    val isHiddenSpaceUnlocked by viewModel.isHiddenSpaceUnlocked.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val followSystemColors by viewModel.followSystemColors.collectAsState()

    val isBiometricEnabled by viewModel.isBiometricEnabled.collectAsState()
    val isAppLocked by viewModel.isAppLocked.collectAsState()
    val isWelcomeOpen by viewModel.isWelcomeOpen.collectAsState()
    val isWhatsNewOpen by viewModel.isWhatsNewOpen.collectAsState()
    val isHapticsEnabled by viewModel.isHapticsEnabled.collectAsState()
    val isPerformanceModeEnabled by viewModel.isPerformanceModeEnabled.collectAsState()
    val isDbEncryptionEnabled by viewModel.isDbEncryptionEnabled.collectAsState()
    val isTagsRailExpanded by viewModel.isTagsRailExpanded.collectAsState()

    // Synchronously compute Active Notes (Tab 0) and Archived Notes (Tab 1)
    val allFilteredNotes = remember(allActiveNotes, searchQuery, selectedCategory, sortOption) {
        var list = allActiveNotes
        if (selectedCategory != "All") {
            list = list.filter { note ->
                note.tags.any { it.equals(selectedCategory, ignoreCase = true) } ||
                    note.category.equals(selectedCategory, ignoreCase = true)
            }
        }
        if (searchQuery.isNotBlank()) {
            val q = searchQuery.trim().lowercase()
            list = list.filter { note ->
                note.title.lowercase().contains(q) ||
                    note.content.lowercase().contains(q) ||
                    note.tags.any { it.lowercase().contains(q) } ||
                    note.checklist.any { it.text.lowercase().contains(q) }
            }
        }
        sortNotesForDisplay(list, sortOption, keepPinnedFirst = true)
    }

    val archiveAvailableTags = remember(allArchivedNotes) {
        allArchivedNotes
            .flatMap { note ->
                val cat = note.category.trim().removePrefix("#").trim()
                val catTag = if (cat.isNotBlank() &&
                    !cat.equals("All", ignoreCase = true) &&
                    !cat.equals("General", ignoreCase = true)
                ) {
                    listOf(cat)
                } else {
                    emptyList()
                }
                note.tags + catTag
            }
            .map { it.trim().removePrefix("#").trim() }
            .filter { it.isNotBlank() && !it.equals("All", ignoreCase = true) }
            .distinctBy { it.lowercase() }
    }

    LaunchedEffect(archiveAvailableTags, selectedArchiveCategory) {
        if (!selectedArchiveCategory.equals("All", ignoreCase = true) &&
            archiveAvailableTags.none { it.equals(selectedArchiveCategory, ignoreCase = true) }
        ) {
            viewModel.setSelectedArchiveCategory("All")
        }
    }

    val archivedFilteredNotes = remember(allArchivedNotes, searchQuery, selectedArchiveCategory, sortOption) {
        var list = allArchivedNotes
        if (selectedArchiveCategory != "All") {
            list = list.filter { note ->
                note.tags.any { it.equals(selectedArchiveCategory, ignoreCase = true) } ||
                    note.category.equals(selectedArchiveCategory, ignoreCase = true)
            }
        }
        if (searchQuery.isNotBlank()) {
            val q = searchQuery.trim().lowercase()
            list = list.filter { note ->
                note.title.lowercase().contains(q) ||
                    note.content.lowercase().contains(q) ||
                    note.tags.any { it.lowercase().contains(q) } ||
                    note.checklist.any { it.text.lowercase().contains(q) }
            }
        }
        sortNotesForDisplay(list, sortOption, keepPinnedFirst = false)
    }

    val hiddenFilteredNotes = remember(allHiddenNotes, hiddenSearchQuery, selectedHiddenCategory) {
        var list = allHiddenNotes
        if (selectedHiddenCategory != "All") {
            list = list.filter { note ->
                note.tags.any { it.equals(selectedHiddenCategory, ignoreCase = true) } ||
                    note.category.equals(selectedHiddenCategory, ignoreCase = true)
            }
        }
        if (hiddenSearchQuery.isNotBlank()) {
            val q = hiddenSearchQuery.trim().lowercase()
            list = list.filter { note ->
                note.title.lowercase().contains(q) ||
                    note.content.lowercase().contains(q) ||
                    note.tags.any { it.lowercase().contains(q) } ||
                    note.checklist.any { it.text.lowercase().contains(q) }
            }
        }
        list
    }

    val archivedCount = remember(allArchivedNotes) { allArchivedNotes.size }
    val trashCount = remember(filteredTrashedNotes) { filteredTrashedNotes.size }

    LaunchedEffect(isAppLocked) {
        if (isAppLocked) {
            onTriggerBiometricAuth(
                { viewModel.unlockApp() },
                { /* keep locked on failure */ }
            )
        }
    }

    // Screenshot & screen-recording protection (FLAG_SECURE) when locked, in Hidden Space, or viewing a hidden note
    val activityContext = LocalContext.current
    val isCaptureProtectionActive = isAppLocked || isHiddenSpaceUnlocked || activeEditingNote?.isHidden == true
    DisposableEffect(isCaptureProtectionActive, activityContext) {
        val window = (activityContext as? Activity)?.window
        if (window != null) {
            if (isCaptureProtectionActive) {
                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    if (isAppLocked) {
        val isDarkTheme = LocalAuroraDarkTheme.current
        val isDynamicColors = LocalAuroraDynamicColors.current
        val lockAccent = if (isDynamicColors) MaterialTheme.colorScheme.primary else AuroraRoyalViolet
        val lockAccentText = if (isDynamicColors) {
            MaterialTheme.colorScheme.primary
        } else if (isDarkTheme) {
            Color(0xFFC296FD)
        } else {
            AuroraRoyalViolet
        }

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = if (isDarkTheme) Color(0xFF1C1921) else Color.White,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 32.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = lockAccent.copy(alpha = if (isDarkTheme) 0.16f else 0.11f),
                            border = BorderStroke(0.8.dp, lockAccent.copy(alpha = 0.20f)),
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Fingerprint,
                                    contentDescription = null,
                                    tint = lockAccentText,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Text(
                            text = "Aurora Notes Locked",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "Verify with fingerprint, face unlock, or device PIN to continue",
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        Button(
                            onClick = {
                                onTriggerBiometricAuth(
                                    { viewModel.unlockApp() },
                                    { /* keep locked */ }
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = lockAccent),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        ) {
                            Text(
                                "Unlock App",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }
    } else {
        val coroutineScope = rememberCoroutineScope()
        val inkPreviews by viewModel.inkPreviews.collectAsState()
        val isActiveNoteTypeLocked by viewModel.isActiveNoteTypeLocked.collectAsState()
        var displayedEditorNote by remember { mutableStateOf<Note?>(activeEditingNote) }
        val editorRevealProgress = remember { Animatable(if (activeEditingNote != null) 1f else 0f) }
        val editorCloseProgress = remember { Animatable(0f) }
        var isOpeningReveal by remember { mutableStateOf(false) }
        var isClosingEditor by remember { mutableStateOf(false) }

        // Bottom selection action navbar state when holding down a note
        var selectionBarState by remember { mutableStateOf(SelectionActionBarState()) }
        var hiddenSelectionBarState by remember { mutableStateOf(SelectionActionBarState(isHiddenSpace = true)) }

        LaunchedEffect(isHiddenSpaceUnlocked) {
            if (!isHiddenSpaceUnlocked) {
                hiddenSelectionBarState = SelectionActionBarState(isHiddenSpace = true)
            }
        }

        // Clear bottom selection action bar whenever the user switches tabs without recomposing AuroraApp
        LaunchedEffect(viewModel.selectedTab) {
            viewModel.selectedTab.collect {
                selectionBarState = SelectionActionBarState()
            }
        }

        // Coordinates of the circular + FloatingActionButton in root space
        var fabCenterX by remember { mutableFloatStateOf(0f) }
        var fabCenterY by remember { mutableFloatStateOf(0f) }
        var fabRadiusPx by remember { mutableFloatStateOf(0f) }

        // Predictive back state for NoteEditorScreen and non-home tabs
        var editorBackProgress by remember { mutableFloatStateOf(0f) }
        var editorBackSwipeEdge by remember { mutableIntStateOf(0) }
        var tabBackProgress by remember { mutableFloatStateOf(0f) }

        LaunchedEffect(activeEditingNote) {
            if (activeEditingNote != null) {
                isClosingEditor = false
                isOpeningReveal = true
                displayedEditorNote = activeEditingNote
                editorBackProgress = 0f
                editorCloseProgress.snapTo(0f)
                editorRevealProgress.snapTo(0f)
                editorRevealProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 310, easing = FastOutSlowInEasing)
                )
                isOpeningReveal = false
            } else if (displayedEditorNote != null && !isClosingEditor) {
                isClosingEditor = true
                isOpeningReveal = false
                editorCloseProgress.snapTo(0f)
                editorCloseProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                )
                displayedEditorNote = null
                editorBackProgress = 0f
                editorCloseProgress.snapTo(0f)
                isClosingEditor = false
            }
        }

        fun animateCloseEditor(onBeforeClose: () -> Unit = {}) {
            if (isClosingEditor) return
            isClosingEditor = true
            isOpeningReveal = false
            onBeforeClose()
            coroutineScope.launch {
                editorCloseProgress.snapTo(0f)
                editorCloseProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                )
                displayedEditorNote = null
                editorBackProgress = 0f
                editorCloseProgress.snapTo(0f)
                isClosingEditor = false
                viewModel.closeEditor()
            }
        }

        // Predictive Back for non-Notes tabs (isolated so switching tabs never recomposes AuroraApp)
        TabPredictiveBackEffect(
            selectedTabFlow = viewModel.selectedTab,
            isEditorClosed = displayedEditorNote == null,
            isSelectionHidden = !selectionBarState.isVisible,
            onBackProgress = { tabBackProgress = it },
            onReturnHome = { viewModel.setSelectedTab(0) }
        )

        if (displayedEditorNote == null) {
            if (isWelcomeOpen) {
                WelcomeTourDialog(
                    onDismiss = { viewModel.dismissWelcome() }
                )
            } else if (isWhatsNewOpen) {
                WhatsNewDialog(
                    onDismiss = { viewModel.dismissWhatsNew() }
                )
            }
        }

        val isEditorFullyCoveringScreen =
            displayedEditorNote != null &&
                editorRevealProgress.value >= 0.999f &&
                editorBackProgress <= 0.001f &&
                !isClosingEditor

        val liveSwipeTabPos = remember { mutableStateOf<Float?>(null) }
        val livePillScrubPos = remember { mutableStateOf<Float?>(null) }
        val pillScrubLandedTab = remember { mutableStateOf<Int?>(null) }

        Box(modifier = Modifier.fillMaxSize()) {
            if (!isEditorFullyCoveringScreen) {
            if (isHiddenSpaceUnlocked) {
                BackHandler(enabled = displayedEditorNote == null && !hiddenSelectionBarState.isVisible) {
                    viewModel.lockHiddenSpace()
                }
                val hiddenBackdropBgColor = MaterialTheme.colorScheme.background
                val hiddenBackdropLayer = rememberGraphicsLayer()
                val hiddenBackdropState = remember(hiddenBackdropLayer) {
                    AuroraBackdropState(hiddenBackdropLayer, hiddenBackdropBgColor)
                }
                val effectiveHiddenBackdropState = if (isPerformanceModeEnabled) null else hiddenBackdropState
                SideEffect {
                    if (!isPerformanceModeEnabled && hiddenBackdropState.backgroundColor != hiddenBackdropBgColor) {
                        hiddenBackdropState.backgroundColor = hiddenBackdropBgColor
                        hiddenBackdropState.invalidate()
                    }
                }
                CompositionLocalProvider(
                    LocalAuroraPerformanceMode provides isPerformanceModeEnabled,
                    LocalAuroraBackdropState provides effectiveHiddenBackdropState
                ) {
                Scaffold(
                    floatingActionButton = {
                        HiddenSpaceFabHost(
                            isSelectionVisible = hiddenSelectionBarState.isVisible,
                            onCreateTextNote = {
                                viewModel.openNewHiddenNote(NoteType.TEXT, lockMethodImmediately = true)
                            },
                            onCreateHandwritingNote = {
                                viewModel.openNewHiddenNote(NoteType.HANDWRITING, lockMethodImmediately = true)
                            },
                            onFabPositioned = { cx, cy, r ->
                                fabCenterX = cx
                                fabCenterY = cy
                                fabRadiusPx = r
                            }
                        )
                    },
                    bottomBar = {
                        AnimatedVisibility(
                            visible = hiddenSelectionBarState.isVisible,
                            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                        ) {
                            FloatingSelectionActionBar(
                                state = hiddenSelectionBarState,
                                isHapticsEnabled = isHapticsEnabled,
                                backdropState = effectiveHiddenBackdropState
                            )
                        }
                    }
                ) { hiddenPadding ->
                    NotesScreen(
                        notes = hiddenFilteredNotes,
                        userTags = hiddenUserTags,
                        searchQuery = hiddenSearchQuery,
                        onSearchChange = { viewModel.setHiddenSearchQuery(it) },
                        selectedCategory = selectedHiddenCategory,
                        onSelectCategory = { viewModel.setSelectedHiddenCategory(it) },
                        isGridView = isGridView,
                        onSelectGridView = { viewModel.setGridView(it) },
                        onSelectNote = { viewModel.openEditNote(it) },
                        onTogglePin = { viewModel.togglePin(it) },
                        onDeleteNote = {},
                        onRestoreHiddenNote = { id -> viewModel.unhideNote(id) },
                        onRestoreHiddenNotesBatch = { ids -> viewModel.unhideNotesBatch(ids) },
                        onToggleCheckItem = { noteId, itemId ->
                            viewModel.toggleChecklistItem(noteId, itemId)
                        },
                        onSaveNoteDetails = { updatedNote -> viewModel.saveNote(updatedNote) },
                        onReorderNotes = { orderedIds -> viewModel.reorderNotes(orderedIds, isHidden = true) },
                        onTagNotesBatch = { ids, tags -> viewModel.tagNotesBatch(ids, tags, isHidden = true) },
                        onCreateTag = { newTag -> viewModel.addHiddenUserTag(newTag) },
                        onDeleteTag = { tag -> viewModel.deleteHiddenTagAndDetach(tag) },
                        isArchiveTab = false,
                        isHiddenSpace = true,
                        isActiveTab = true,
                        inkPreviews = inkPreviews,
                        onLoadInkForNote = { noteId -> viewModel.loadInkForNote(noteId) },
                        isTagsRailExpanded = isTagsRailExpanded,
                        onSetTagsRailExpanded = { viewModel.setTagsRailExpanded(it) },
                        onSelectionBarStateChange = { state -> hiddenSelectionBarState = state },
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { coords ->
                                if (!isPerformanceModeEnabled) {
                                    val pos = coords.positionInWindow()
                                    if (abs(hiddenBackdropState.originInWindow.x - pos.x) > 0.5f ||
                                        abs(hiddenBackdropState.originInWindow.y - pos.y) > 0.5f
                                    ) {
                                        hiddenBackdropState.originInWindow = pos
                                        hiddenBackdropState.invalidate()
                                    }
                                }
                            }
                            .drawWithContent {
                                if (isPerformanceModeEnabled) {
                                    drawContent()
                                    return@drawWithContent
                                }
                                @Suppress("UNUSED_VARIABLE")
                                val version = hiddenBackdropState.frameVersion
                                val bgColor = hiddenBackdropState.backgroundColor
                                hiddenBackdropState.layer.record {
                                    drawRect(color = bgColor)
                                    this@drawWithContent.drawContent()
                                }
                                hiddenBackdropState.isReady = true
                                drawLayer(hiddenBackdropState.layer)
                            }
                            .padding(hiddenPadding)
                    )
                }
                }
            } else {
            val backdropBgColor = MaterialTheme.colorScheme.background
            val backdropLayer = rememberGraphicsLayer()
            val backdropState = remember(backdropLayer) {
                AuroraBackdropState(backdropLayer, backdropBgColor)
            }
            val effectiveBackdropState = if (isPerformanceModeEnabled) null else backdropState
            SideEffect {
                if (!isPerformanceModeEnabled && backdropState.backgroundColor != backdropBgColor) {
                    backdropState.backgroundColor = backdropBgColor
                    backdropState.invalidate()
                }
            }
            CompositionLocalProvider(
                LocalAuroraPerformanceMode provides isPerformanceModeEnabled,
                LocalAuroraBackdropState provides effectiveBackdropState
            ) {
            Scaffold(
                floatingActionButton = {
                    AuroraFabHost(
                        selectedTabFlow = viewModel.selectedTab,
                        isSelectionVisible = selectionBarState.isVisible,
                        isUndoVisible = pendingUndo != null,
                        onCreateTextNote = { viewModel.openNewNote(NoteType.TEXT, lockMethodImmediately = true) },
                        onCreateHandwritingNote = { viewModel.openNewNote(NoteType.HANDWRITING, lockMethodImmediately = true) },
                        onFabPositioned = { cx, cy, r ->
                            fabCenterX = cx
                            fabCenterY = cy
                            fabRadiusPx = r
                        }
                    )
                },
                bottomBar = {
                    AuroraBottomBarHost(
                        selectedTabFlow = viewModel.selectedTab,
                        onTabSelected = { viewModel.setSelectedTab(it) },
                        archivedCount = archivedCount,
                        trashCount = trashCount,
                        isHapticsEnabled = isHapticsEnabled,
                        selectionState = selectionBarState,
                        swipeTabPositionProvider = { liveSwipeTabPos.value },
                        onPillScrubPositionChange = { pos ->
                            if (pos != null) {
                                pillScrubLandedTab.value = null
                            }
                            livePillScrubPos.value = pos
                        },
                        onPillScrubEnded = { landedTab ->
                            pillScrubLandedTab.value = landedTab
                        },
                        backdropState = effectiveBackdropState
                    )
                }
            ) { paddingValues ->
                PreloadedTabViewport(
                    selectedTabFlow = viewModel.selectedTab,
                    tabBackProgressProvider = { tabBackProgress },
                    isSwipeEnabledProvider = { !selectionBarState.isVisible && displayedEditorNote == null },
                    onSwipeToTab = { targetTab -> viewModel.setSelectedTab(targetTab) },
                    onLiveSwipeTabPositionChange = { pos -> liveSwipeTabPos.value = pos },
                    pillScrubPositionProvider = { livePillScrubPos.value },
                    pillScrubLandedTabProvider = { pillScrubLandedTab.value },
                    onClearPillScrubLandedTab = { pillScrubLandedTab.value = null },
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coords ->
                            if (!isPerformanceModeEnabled) {
                                val pos = coords.positionInWindow()
                                if (abs(backdropState.originInWindow.x - pos.x) > 0.5f ||
                                    abs(backdropState.originInWindow.y - pos.y) > 0.5f
                                ) {
                                    backdropState.originInWindow = pos
                                    backdropState.invalidate()
                                }
                            }
                        }
                        .drawWithContent {
                            if (isPerformanceModeEnabled) {
                                drawContent()
                                return@drawWithContent
                            }
                            @Suppress("UNUSED_VARIABLE")
                            val version = backdropState.frameVersion
                            val bgColor = backdropState.backgroundColor
                            backdropState.layer.record {
                                drawRect(color = bgColor)
                                this@drawWithContent.drawContent()
                            }
                            backdropState.isReady = true
                            drawLayer(backdropState.layer)
                        }
                        .padding(top = paddingValues.calculateTopPadding()),
                    tab0 = {
                        NotesScreen(
                            notes = allFilteredNotes,
                            userTags = userTags,
                            searchQuery = searchQuery,
                            onSearchChange = { viewModel.setSearchQuery(it) },
                            selectedCategory = selectedCategory,
                            onSelectCategory = { viewModel.setSelectedCategory(it) },
                            isGridView = isGridView,
                            onSelectGridView = { viewModel.setGridView(it) },
                            sortOption = sortOption,
                            onSelectSortOption = { viewModel.setSortOption(it) },
                            onSelectNote = { viewModel.openEditNote(it) },
                            onTogglePin = { viewModel.togglePin(it) },
                            onDeleteNote = { viewModel.moveToTrash(it) },
                            onDeleteNotesBatch = { ids -> viewModel.moveToTrashBatch(ids) },
                            onArchiveNotesBatch = { ids -> viewModel.archiveNotesBatch(ids) },
                            onHideNote = { id -> viewModel.hideNote(id) },
                            onHideNotesBatch = { ids -> viewModel.hideNotesBatch(ids) },
                            onTriggerHiddenSpaceUnlock = {
                                val canDeviceAuth = BiometricManager.from(activityContext).canAuthenticate(
                                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                                ) == BiometricManager.BIOMETRIC_SUCCESS
                                if (canDeviceAuth) {
                                    onTriggerBiometricAuth(
                                        { viewModel.unlockHiddenSpace() },
                                        { /* Cancelled or failed: stay in Notes */ }
                                    )
                                } else {
                                    Toast.makeText(
                                        activityContext,
                                        "Set a screen lock (PIN, pattern, or biometric) in Android Settings to unlock.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            onToggleCheckItem = { noteId, itemId ->
                                viewModel.toggleChecklistItem(noteId, itemId)
                            },
                            onSaveNoteDetails = { updatedNote -> viewModel.saveNote(updatedNote) },
                            onReorderNotes = { orderedIds -> viewModel.reorderNotes(orderedIds, isArchive = false) },
                            onTagNotesBatch = { ids, tags -> viewModel.tagNotesBatch(ids, tags, isArchive = false) },
                            onCreateTag = { newTag -> viewModel.addUserTag(newTag) },
                            onDeleteTag = { tag -> viewModel.deleteTagAndDetachFromNotes(tag) },
                            isArchiveTab = false,
                            selectedTabFlow = viewModel.selectedTab,
                            tabIndex = 0,
                            inkPreviews = inkPreviews,
                            onLoadInkForNote = { noteId -> viewModel.loadInkForNote(noteId) },
                            isTagsRailExpanded = isTagsRailExpanded,
                            onSetTagsRailExpanded = { viewModel.setTagsRailExpanded(it) },
                            onQuickSaveNote = { draft ->
                                val lines = draft.content.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
                                val checklist = if (draft.isChecklist) lines.map { ChecklistItem(text = it) } else emptyList()
                                val plainContent = if (draft.isChecklist) "" else draft.content.trim()
                                val fallbackTitle = draft.title.ifBlank {
                                    if (draft.isChecklist) checklist.firstOrNull()?.text?.take(60).orEmpty() else ""
                                }
                                if (fallbackTitle.isNotBlank() || plainContent.isNotBlank() || checklist.isNotEmpty()) {
                                    val now = System.currentTimeMillis()
                                    viewModel.saveNote(
                                        Note(
                                            title = fallbackTitle.ifBlank { "Untitled Note" },
                                            content = plainContent,
                                            checklist = checklist,
                                            tags = if (draft.tag.isNotBlank()) listOf(draft.tag) else emptyList(),
                                            category = draft.tag,
                                            createdAt = now,
                                            updatedAt = now
                                        )
                                    )
                                }
                            },
                            onExpandQuickDraft = { draft ->
                                val lines = draft.content.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
                                val checklist = if (draft.isChecklist) lines.map { ChecklistItem(text = it) } else emptyList()
                                val plainContent = if (draft.isChecklist) "" else draft.content.trim()
                                val now = System.currentTimeMillis()
                                viewModel.openEditNote(
                                    Note(
                                        title = draft.title,
                                        content = plainContent,
                                        checklist = checklist,
                                        tags = if (draft.tag.isNotBlank()) listOf(draft.tag) else emptyList(),
                                        category = draft.tag,
                                        createdAt = now,
                                        updatedAt = now
                                    )
                                )
                            },
                            onCompleteReminder = { targetNote ->
                                val now = System.currentTimeMillis()
                                val (nextAt, nextRepeat) = ReminderHelper.applyCompleteReminder(targetNote, now)
                                viewModel.saveNote(
                                    targetNote.copy(
                                        reminderAt = nextAt,
                                        reminderRepeat = nextRepeat,
                                        updatedAt = now
                                    )
                                )
                            },
                            onSnoozeReminder = { targetNote, preset ->
                                val now = System.currentTimeMillis()
                                val nextAt = ReminderHelper.computeSnoozeTime(preset, now)
                                viewModel.saveNote(
                                    targetNote.copy(
                                        reminderAt = nextAt,
                                        updatedAt = now
                                    )
                                )
                            },
                            onSelectionBarStateChange = { state ->
                                if (viewModel.selectedTab.value == 0) selectionBarState = state
                            }
                        )
                    },
                    tab1 = {
                        NotesScreen(
                            notes = archivedFilteredNotes,
                            userTags = archiveAvailableTags,
                            searchQuery = searchQuery,
                            onSearchChange = { viewModel.setSearchQuery(it) },
                            selectedCategory = selectedArchiveCategory,
                            onSelectCategory = { viewModel.setSelectedArchiveCategory(it) },
                            isGridView = isGridView,
                            onSelectGridView = { viewModel.setGridView(it) },
                            sortOption = sortOption,
                            onSelectSortOption = { viewModel.setSortOption(it) },
                            onSelectNote = { viewModel.openEditNote(it) },
                            onTogglePin = { viewModel.togglePin(it) },
                            onDeleteNote = { viewModel.moveToTrash(it) },
                            onDeleteNotesBatch = { ids -> viewModel.moveToTrashBatch(ids) },
                            onUnarchiveNote = { id -> viewModel.unarchiveNote(id) },
                            onUnarchiveNotesBatch = { ids -> viewModel.unarchiveNotesBatch(ids) },
                            onToggleCheckItem = { noteId, itemId ->
                                viewModel.toggleChecklistItem(noteId, itemId)
                            },
                            onReorderNotes = { orderedIds -> viewModel.reorderNotes(orderedIds, isArchive = true) },
                            onTagNotesBatch = { ids, tags -> viewModel.tagNotesBatch(ids, tags, isArchive = true) },
                            onCreateTag = { newTag -> viewModel.addUserTag(newTag) },
                            onDeleteTag = null,
                            isArchiveTab = true,
                            selectedTabFlow = viewModel.selectedTab,
                            tabIndex = 1,
                            inkPreviews = inkPreviews,
                            onLoadInkForNote = { noteId -> viewModel.loadInkForNote(noteId) },
                            isTagsRailExpanded = isTagsRailExpanded,
                            onSetTagsRailExpanded = { viewModel.setTagsRailExpanded(it) },
                            onSelectionBarStateChange = { state ->
                                if (viewModel.selectedTab.value == 1) selectionBarState = state
                            }
                        )
                    },
                    tab2 = {
                        TrashScreen(
                            trashedNotes = filteredTrashedNotes,
                            searchQuery = searchQuery,
                            onSearchChange = { viewModel.setSearchQuery(it) },
                            isGridView = isGridView,
                            onSelectGridView = { viewModel.setGridView(it) },
                            onSelectNote = { viewModel.openEditNote(it) },
                            onRestoreNote = { viewModel.restoreFromTrash(it) },
                            onDeletePermanently = { viewModel.deletePermanently(it) },
                            onEmptyTrash = { viewModel.emptyTrash() },
                            inkPreviews = inkPreviews,
                            selectedTabFlow = viewModel.selectedTab
                        )
                    },
                    tab3 = {
                        val settingsStorageStats by viewModel.storageStats.collectAsState()
                        val settingsLastCleanupSummary by viewModel.lastCleanupSummary.collectAsState()
                        val allTrashedNotesForBackup by viewModel.allTrashedNotes.collectAsState()
                        val totalNoteCount =
                            allActiveNotes.size +
                                allArchivedNotes.size +
                                allHiddenNotes.size +
                                allTrashedNotesForBackup.size
                        SettingsScreen(
                            themeMode = themeMode,
                            onSelectThemeMode = { mode -> viewModel.setThemeMode(mode) },
                            isFollowSystemColorsEnabled = followSystemColors,
                            onSetFollowSystemColors = { enabled -> viewModel.setFollowSystemColors(enabled) },
                            isHapticsEnabled = isHapticsEnabled,
                            onSetHapticsEnabled = { enabled -> viewModel.setHapticsEnabled(enabled) },
                            isPerformanceModeEnabled = isPerformanceModeEnabled,
                            onSetPerformanceMode = { enabled -> viewModel.setPerformanceModeEnabled(enabled) },
                            isDbEncryptionEnabled = isDbEncryptionEnabled,
                            onSetDatabaseEncryption = { enabled ->
                                viewModel.setDatabaseEncryptionEnabled(enabled)
                            },
                            storageStats = settingsStorageStats,
                            lastCleanupSummary = settingsLastCleanupSummary,
                            onCleanUpOrphanedFiles = { onComplete ->
                                viewModel.cleanUpOrphanedFiles(onComplete)
                            },
                            userTags = userTags,
                            onAddTag = { newTag -> viewModel.addUserTag(newTag) },
                            onRemoveTag = { tag -> viewModel.deleteTagAndDetachFromNotes(tag) },
                            onWipeAllData = { viewModel.wipeAllData() },
                            isBiometricEnabled = isBiometricEnabled,
                            onSetBiometricLock = { enabled ->
                                viewModel.setBiometricLockEnabled(enabled)
                            },
                            onOpenWelcomeTour = { viewModel.reopenWelcome() },
                            onOpenWhatsNew = { viewModel.reopenWhatsNew() },
                            totalNoteCount = totalNoteCount,
                            onExportBackupJson = { passphrase -> viewModel.exportBackupJson(passphrase) },
                            onImportBackupPayload = { payload, mode, onComplete ->
                                viewModel.importBackupPayload(payload, mode, onComplete)
                            },
                            onTriggerBiometricAuth = onTriggerBiometricAuth
                        )
                    }
                )
            }
            }
            }
            }

            val currentUndo = pendingUndo
            AnimatedVisibility(
                visible = currentUndo != null && displayedEditorNote == null,
                enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 104.dp)
            ) {
                if (currentUndo != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF211B2B),
                        border = BorderStroke(1.dp, AuroraRoyalViolet.copy(alpha = 0.55f)),
                        shadowElevation = 10.dp,
                        modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = currentUndo.message,
                                color = Color(0xFFF7EEFC),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            TextButton(
                                onClick = { viewModel.undoPendingAction() },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Undo",
                                    color = Color(0xFFC296FD),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }

            // Full-Screen Note Editor Overlay:
            // - Opening: keeps circular reveal expanding from the Create Note circle button
            // - Predictive Back: preserves the phone's original rectangular shape with smooth rounded corners
            // - Closing: shrinks & glides back toward the Create Note circle button without a circular closing clip
            val currentEditorNote = displayedEditorNote
            if (currentEditorNote != null) {
                val openProgress = editorRevealProgress.value.coerceIn(0f, 1f)
                val closeProgress = if (isClosingEditor) editorCloseProgress.value.coerceIn(0f, 1f) else 0f
                val showCircleOpenReveal =
                    isOpeningReveal && !isClosingEditor && editorBackProgress <= 0.001f && openProgress < 0.999f
                val purpleCircleTintAlpha = if (showCircleOpenReveal) {
                    ((1f - (openProgress / 0.28f)).coerceIn(0f, 1f)) * 0.85f
                } else {
                    0f
                }
                val roundedBackDp = when {
                    closeProgress > 0f -> (28f * closeProgress + editorBackProgress * 28f).coerceAtMost(32f)
                    editorBackProgress > 0f -> editorBackProgress * 28f
                    else -> 0f
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (closeProgress > 0f) {
                                val startScale = 1f - (editorBackProgress * 0.12f)
                                val currentScale = startScale + (0.16f - startScale) * closeProgress
                                scaleX = currentScale
                                scaleY = currentScale
                                val targetX = if (fabCenterX > 0f) fabCenterX else size.width - 72f
                                val targetY = if (fabCenterY > 0f) fabCenterY else size.height - 140f
                                val edgeDir = if (editorBackSwipeEdge == 0) 1f else -1f
                                val startTx = edgeDir * editorBackProgress * 36f
                                translationX = startTx + ((targetX - size.width * 0.5f) - startTx) * closeProgress
                                translationY = (targetY - size.height * 0.5f) * closeProgress
                                alpha = (1f - closeProgress * 1.12f).coerceIn(0f, 1f)
                            } else if (editorBackProgress > 0f) {
                                val backScale = 1f - (editorBackProgress * 0.12f)
                                scaleX = backScale
                                scaleY = backScale
                                val edgeDir = if (editorBackSwipeEdge == 0) 1f else -1f
                                translationX = edgeDir * editorBackProgress * 36f
                            }
                        }
                        .clip(
                            if (showCircleOpenReveal) {
                                CircularRevealShape(
                                    progress = openProgress,
                                    originX = fabCenterX,
                                    originY = fabCenterY,
                                    minRadiusPx = fabRadiusPx
                                )
                            } else {
                                RoundedCornerShape(roundedBackDp.dp)
                            }
                        )
                ) {
                    val allKnownTags = remember(userTags, allActiveNotes, allArchivedNotes) {
                        (userTags +
                            allActiveNotes.flatMap { it.tags } +
                            allArchivedNotes.flatMap { it.tags })
                            .map { it.trim().removePrefix("#").trim() }
                            .filter { it.isNotBlank() && !it.equals("All", ignoreCase = true) }
                            .distinctBy { it.lowercase() }
                    }
                    val hiddenKnownTags = remember(hiddenUserTags, allHiddenNotes) {
                        (hiddenUserTags + allHiddenNotes.flatMap { it.tags })
                            .map { it.trim().removePrefix("#").trim() }
                            .filter { it.isNotBlank() && !it.equals("All", ignoreCase = true) }
                            .distinctBy { it.lowercase() }
                    }
                    val isHiddenNote = currentEditorNote.isHidden
                    NoteEditorScreen(
                        note = currentEditorNote,
                        userTags = if (isHiddenNote) hiddenKnownTags else allKnownTags,
                        initialSearchQuery = if (isHiddenNote) hiddenSearchQuery else searchQuery,
                        isMethodLockedInitially = isActiveNoteTypeLocked,
                        isRevealAnimating = showCircleOpenReveal,
                        onSaveAndClose = { updatedNote ->
                            animateCloseEditor {
                                viewModel.saveNote(updatedNote)
                            }
                        },
                        onSaveInPlace = { updatedNote ->
                            viewModel.saveNote(updatedNote)
                        },
                        onDiscardAndClose = {
                            animateCloseEditor()
                        },
                        onUnarchiveNote = if (isHiddenNote) null else { noteId ->
                            viewModel.unarchiveNote(noteId)
                        },
                        onDeleteNote = if (isHiddenNote) null else { noteId ->
                            viewModel.moveToTrash(noteId)
                        },
                        onRestoreFromTrash = if (isHiddenNote) null else { noteId ->
                            viewModel.restoreFromTrash(noteId)
                        },
                        onDeletePermanently = if (isHiddenNote) null else { noteId ->
                            viewModel.deletePermanently(noteId)
                        },
                        onDeleteTagGlobal = { tag ->
                            if (isHiddenNote) {
                                viewModel.deleteHiddenTagAndDetach(tag)
                            } else {
                                viewModel.deleteTagAndDetachFromNotes(tag)
                            }
                        },
                        onCreateTagGlobal = { tag ->
                            if (isHiddenNote) {
                                viewModel.addHiddenUserTag(tag)
                            } else {
                                viewModel.addUserTag(tag)
                            }
                        },
                        onLoadInkForNote = { noteId ->
                            viewModel.loadInkForNote(noteId)
                        },
                        onSaveInkBatch = { updatedNote, page, upsertStrokes, erasedIds, restoredIds ->
                            viewModel.saveInkBatch(updatedNote, page, upsertStrokes, erasedIds, restoredIds)
                        },
                        onPredictiveBackProgress = { progress, swipeEdge ->
                            editorBackProgress = progress
                            editorBackSwipeEdge = swipeEdge
                        }
                    )

                    if (purpleCircleTintAlpha > 0.01f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(AuroraRoyalViolet.copy(alpha = purpleCircleTintAlpha))
                        )
                    }
                }
            }
        }
    }
}

private class CircularRevealShape(
    private val progress: Float,
    private val originX: Float,
    private val originY: Float,
    private val minRadiusPx: Float
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val p = progress.coerceIn(0f, 1f)
        val cx = if (originX > 0f) originX else size.width - with(density) { 44.dp.toPx() }
        val cy = if (originY > 0f) originY else size.height - with(density) { 116.dp.toPx() }
        val maxDx = max(cx, size.width - cx)
        val maxDy = max(cy, size.height - cy)
        val maxRadius = hypot(maxDx, maxDy) * 1.04f
        val startRadius = minRadiusPx.coerceAtLeast(with(density) { 28.dp.toPx() })
        val currentRadius = startRadius + (maxRadius - startRadius) * p

        val path = Path().apply {
            addOval(
                Rect(
                    left = cx - currentRadius,
                    top = cy - currentRadius,
                    right = cx + currentRadius,
                    bottom = cy + currentRadius
                )
            )
        }
        return Outline.Generic(path)
    }
}

@Composable
private fun WelcomeTourDialog(
    onDismiss: () -> Unit
) {
    var currentPage by remember { mutableStateOf(0) }

    val titles = listOf(
        "Welcome to Aurora Notes",
        "Handwriting Mode (Phone & Tablet)",
        "Fast Rich Editor, Sort & Quick Undo",
        "Offline Encryption & Portable Backups",
        "Biometric Lock & Manage Data Guard"
    )
    val subtitles = listOf(
        "Swipe Menus, Moving Pill Glow & Rollable Views",
        "Finger & Stylus Ink • Instant Save • 3-Size Circular Eraser",
        "Word-Aware Undo/Redo, Sorting, Checklists & Undo Bar",
        "Optional Encrypted Backup • Auto Passphrase • Safe Exports",
        "Native Device Unlock + Danger Zone Roll-Down Guard"
    )
    val descriptions = listOf(
        "Aurora Notes scales cleanly across phones and tablets with preloaded pages, interactive finger-swipe navigation, a smooth moving glow on the floating pill, and instant Grid-to-Column morphing.",
        "Tap the Paintbrush button on any phone or tablet to draw with your finger or stylus on Blank, Ruled, or Grid paper. Lines save instantly on touch down with a 3-size circular area eraser, zero text conversion, and color-matched .png export.",
        "Write faster with word-aware Undo & Redo, 3 text sizes, clickable purple links, line-isolated checklists, opening .md files directly, a rollable Sort menu (date, title, color), hold-to-drag reordering, and an Undo snackbar after archiving or trashing notes.",
        "Every note, checklist, and vector ink stroke stays 100% offline under device encryption. Export or restore full backups in Settings as plain JSON or encrypted files using generated-only passphrases—save the passphrase .txt file first to unlock Export Encrypted.",
        "Enable Biometric / System PIN Lock in Settings to protect app launch with your fingerprint, face unlock, or PIN—plus a collapsible Danger Zone Manage Data box guarding Erase Everything."
    )
    val icons = listOf(
        Icons.Default.AutoAwesome,
        Icons.Default.Brush,
        Icons.Default.Edit,
        Icons.Default.CheckCircle,
        Icons.Default.Lock
    )

    val adaptive = rememberAuroraAdaptiveLayout()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, AuroraRoyalViolet.copy(alpha = 0.45f)),
            tonalElevation = 12.dp,
            shadowElevation = 24.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = adaptive.dialogMaxWidth)
                .heightIn(max = (LocalConfiguration.current.screenHeightDp.dp * 0.90f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = AuroraRoyalViolet.copy(alpha = 0.14f),
                    modifier = Modifier.size(60.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icons[currentPage],
                            contentDescription = null,
                            tint = AuroraRoyalViolet,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "STEP ${currentPage + 1} OF ${titles.size}",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = AuroraRoyalViolet
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = titles[currentPage],
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    ),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = subtitles[currentPage],
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        fontWeight = FontWeight.SemiBold
                    ),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = descriptions[currentPage],
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
                        ),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Page Indicator Dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (i in titles.indices) {
                        Box(
                            modifier = Modifier
                                .height(7.dp)
                                .width(if (i == currentPage) 22.dp else 7.dp)
                                .background(
                                    color = if (i == currentPage) AuroraRoyalViolet else AuroraRoyalViolet.copy(alpha = 0.25f),
                                    shape = CircleShape
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentPage > 0) {
                        OutlinedButton(
                            onClick = { currentPage-- },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Previous", fontSize = 12.sp)
                        }
                    } else {
                        TextButton(onClick = onDismiss) {
                            Text("Skip", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                        }
                    }

                    Button(
                        onClick = {
                            if (currentPage < titles.lastIndex) {
                                currentPage++
                            } else {
                                onDismiss()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AuroraRoyalViolet)
                    ) {
                        Text(
                            text = if (currentPage < titles.lastIndex) "Next" else "Get Started",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

private data class WhatsNewFeatureItem(
    val title: String,
    val badge: String,
    val description: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

@Composable
private fun WhatsNewDialog(
    onDismiss: () -> Unit
) {
    val features = remember {
        listOf(
            WhatsNewFeatureItem(
                title = "Rich Formatting Toolbar & Auto-Scrolling Editor",
                badge = "EDITOR",
                description = "Added Underline, Strikethrough, and auto-continuing Numbered Lists (1., 2., 3.) to the single-row formatting toolbar with gentle horizontal scrolling on compact screens, solid Highlight and Alignment popovers, refreshed Title & Tags dialog, and automatic scroll-while-typing so your cursor stays above the toolbar and keyboard.",
                icon = Icons.Default.Edit
            ),
            WhatsNewFeatureItem(
                title = "Distinct Brushes & Single-Row Ink Palette",
                badge = "INK",
                description = "Reworked handwriting brushes so each stands apart: bold square-capped Marker, seamless translucent Highlighter without dark seams, textured graphite Pencil, and gap-free Calligraphy with updated previews—plus a streamlined single row of 6 basic colors above the custom color picker.",
                icon = Icons.Default.Brush
            ),
            WhatsNewFeatureItem(
                title = "Frosted Controls & Redesigned Dialogs",
                badge = "UI",
                description = "Frosted glass styling now covers view/sort dropdowns and Hidden Space create-note buttons while keeping calm matte note cards, alongside cleaner Share/Export and Reminder picker dialogs.",
                icon = Icons.Default.AutoAwesome
            ),
            WhatsNewFeatureItem(
                title = "Security Hardening & Verification",
                badge = "SECURITY",
                description = "Disabled OS cloud backups for private data, added background auto-lock for App Lock and Hidden Space, extended lock-screen capture protection, hardened links, backups, storage paths, and updater downloads, and kept SHA-256 + GPG release verification.",
                icon = Icons.Default.OpenWith
            )
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val adaptive = rememberAuroraAdaptiveLayout()
        val configuration = LocalConfiguration.current
        val screenHeight = configuration.screenHeightDp.dp
        val maxDialogHeight = (screenHeight * 0.88f).coerceAtLeast(320.dp)

        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, AuroraRoyalViolet.copy(alpha = 0.45f)),
            tonalElevation = 12.dp,
            shadowElevation = 24.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = adaptive.dialogMaxWidth)
                .heightIn(max = maxDialogHeight)
                .padding(vertical = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Row with App Icon, Version Badge, Title, and Close Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = AuroraRoyalViolet,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "LATEST UPDATE • v${NotesViewModel.CURRENT_MAJOR_UPDATE_ID}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = AuroraRoyalViolet,
                            letterSpacing = 0.5.sp
                        )
                        Text(
                            text = "What's New in Aurora Notes",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            ),
                            maxLines = 1
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                    thickness = 0.8.dp
                )
                Spacer(modifier = Modifier.height(10.dp))

                // Scrollable Feature Items Column (Dynamically shrinks & scrolls on compact or landscape phones)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    features.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.background,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = AuroraRoyalViolet.copy(alpha = 0.14f),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = null,
                                            tint = AuroraRoyalViolet,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.5.sp
                                            )
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = item.description,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 11.5.sp,
                                            lineHeight = 16.sp,
                                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f)
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Anchored Bottom Action Button (ALWAYS 100% visible and clickable on every phone screen)
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AuroraRoyalViolet),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Got It, Let's Go",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun AuroraFabHost(
    selectedTabFlow: StateFlow<Int>,
    isSelectionVisible: Boolean,
    isUndoVisible: Boolean = false,
    onCreateTextNote: () -> Unit,
    onCreateHandwritingNote: () -> Unit,
    onFabPositioned: (Float, Float, Float) -> Unit
) {
    val selectedTab by selectedTabFlow.collectAsState()
    val adaptive = rememberAuroraAdaptiveLayout()
    val backdropState = LocalAuroraBackdropState.current
    var isExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(isExpanded, backdropState) {
        if (isExpanded) {
            backdropState?.invalidate()
        }
    }

    if (selectedTab == 0 && !isSelectionVisible) {
        val baseBottom = if (adaptive.isCompactHeightLandscape) 2.dp else if (adaptive.isTablet) 6.dp else 0.dp
        val undoOffset = if (isUndoVisible && !adaptive.isTablet) 68.dp else 0.dp
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(
                end = if (adaptive.isTablet) 12.dp else 0.dp,
                bottom = baseBottom + undoOffset
            )
        ) {
            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom)
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Handwritten Note Option
                    Box(
                        modifier = Modifier
                            .frostedAuroraSurface(
                                shape = RoundedCornerShape(16.dp),
                                variant = FrostedGlassVariant.NEUTRAL,
                                borderWidth = 0.85.dp,
                                useBackdropBlur = true
                            )
                            .clickable {
                                isExpanded = false
                                onCreateHandwritingNote()
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                "Handwritten Note",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .frostedAuroraSurface(
                                        shape = CircleShape,
                                        variant = FrostedGlassVariant.ACCENT,
                                        borderWidth = 0.75.dp
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Brush,
                                    contentDescription = "Handwritten Note",
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }

                    // Text Note Option
                    Box(
                        modifier = Modifier
                            .frostedAuroraSurface(
                                shape = RoundedCornerShape(16.dp),
                                variant = FrostedGlassVariant.NEUTRAL,
                                borderWidth = 0.85.dp,
                                useBackdropBlur = true
                            )
                            .clickable {
                                isExpanded = false
                                onCreateTextNote()
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                "Text Note",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .frostedAuroraSurface(
                                        shape = CircleShape,
                                        variant = FrostedGlassVariant.ACCENT,
                                        borderWidth = 0.75.dp
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Text Note",
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }

            FrostedAuroraFab(
                onClick = { isExpanded = !isExpanded },
                isExpanded = isExpanded,
                contentDescription = if (isExpanded) "Close Menu" else "New Note",
                modifier = Modifier
                    .size(if (adaptive.isCompactHeightLandscape) 46.dp else 56.dp)
                    .onGloballyPositioned { coords ->
                        val pos = coords.positionInRoot()
                        onFabPositioned(
                            pos.x + coords.size.width / 2f,
                            pos.y + coords.size.height / 2f,
                            coords.size.width / 2f
                        )
                    }
            )
        }
    }
}

@Composable
private fun AuroraBottomBarHost(
    selectedTabFlow: StateFlow<Int>,
    onTabSelected: (Int) -> Unit,
    archivedCount: Int,
    trashCount: Int,
    isHapticsEnabled: Boolean,
    selectionState: SelectionActionBarState,
    swipeTabPositionProvider: () -> Float? = { null },
    onPillScrubPositionChange: (Float?) -> Unit = {},
    onPillScrubEnded: (Int) -> Unit = {},
    backdropState: AuroraBackdropState? = null
) {
    val selectedTab by selectedTabFlow.collectAsState()
    AnimatedBottomPillBar(
        selectedTab = selectedTab,
        pendingTab = selectedTab,
        isNavTransitionPending = false,
        onTabSelected = onTabSelected,
        archivedCount = archivedCount,
        trashCount = trashCount,
        isHapticsEnabled = isHapticsEnabled,
        selectionState = selectionState,
        swipeTabPositionProvider = swipeTabPositionProvider,
        onPillScrubPositionChange = onPillScrubPositionChange,
        onPillScrubEnded = onPillScrubEnded,
        backdropState = backdropState
    )
}

@Composable
private fun TabPredictiveBackEffect(
    selectedTabFlow: StateFlow<Int>,
    isEditorClosed: Boolean,
    isSelectionHidden: Boolean,
    onBackProgress: (Float) -> Unit,
    onReturnHome: () -> Unit
) {
    val selectedTab by selectedTabFlow.collectAsState()
    PredictiveBackHandler(enabled = isEditorClosed && selectedTab != 0 && isSelectionHidden) { progress ->
        try {
            progress.collect { backEvent ->
                onBackProgress(backEvent.progress)
            }
            onBackProgress(0f)
            onReturnHome()
        } catch (_: CancellationException) {
            onBackProgress(0f)
        }
    }
}

@Composable
private fun PreloadedTabViewport(
    selectedTabFlow: StateFlow<Int>,
    tabBackProgressProvider: () -> Float,
    isSwipeEnabledProvider: () -> Boolean,
    onSwipeToTab: (Int) -> Unit,
    onLiveSwipeTabPositionChange: (Float?) -> Unit = {},
    pillScrubPositionProvider: () -> Float? = { null },
    pillScrubLandedTabProvider: () -> Int? = { null },
    onClearPillScrubLandedTab: () -> Unit = {},
    modifier: Modifier = Modifier,
    tab0: @Composable () -> Unit,
    tab1: @Composable () -> Unit,
    tab2: @Composable () -> Unit,
    tab3: @Composable () -> Unit
) {
    // Frame 0 composes ONLY the active home tab so cold start paints instantaneously with zero lag.
    // Right after the first frame renders, hidden tabs warm up staggered one by one (~180ms total)
    // and then stay permanently loaded in memory for zero-recomposition GPU menu transitions.
    val initialTab = remember { selectedTabFlow.value.coerceIn(0, 3) }
    var fromTab by remember { mutableIntStateOf(initialTab) }
    var toTab by remember { mutableIntStateOf(initialTab) }
    var tab1Mounted by remember { mutableStateOf(initialTab == 1) }
    var tab2Mounted by remember { mutableStateOf(initialTab == 2) }
    var tab3Mounted by remember { mutableStateOf(initialTab == 3) }
    val slideProgress = remember { Animatable(1f) }
    val tabAlphas = remember { Array(4) { idx -> Animatable(if (idx == initialTab) 1f else 0f) } }
    val tabOffsets = remember { Array(4) { Animatable(0f) } }
    val tabAnimJobs = remember { arrayOfNulls<Job>(4) }
    val smoothMenuEasing = remember { CubicBezierEasing(0.25f, 0.46f, 0.45f, 0.94f) }
    val currentOnSwipeToTab by rememberUpdatedState(onSwipeToTab)
    val currentOnLiveSwipePos by rememberUpdatedState(onLiveSwipeTabPositionChange)
    val currentPillScrubPos by rememberUpdatedState(pillScrubPositionProvider)
    val currentPillScrubLandedTab by rememberUpdatedState(pillScrubLandedTabProvider)
    val currentOnClearPillScrubLandedTab by rememberUpdatedState(onClearPillScrubLandedTab)
    val currentIsSwipeEnabled by rememberUpdatedState(isSwipeEnabledProvider)

    // Interactive finger-tracking swipe state (read inside graphicsLayer to avoid recomposition per frame)
    var isDraggingTabs by remember { mutableStateOf(false) }
    var isSettlingSwipe by remember { mutableStateOf(false) }
    var liveDragPos by remember { mutableFloatStateOf(selectedTabFlow.value.toFloat()) }
    val swipeSettleAnim = remember { Animatable(selectedTabFlow.value.toFloat()) }

    // Navigation pill hold-drag & button-tap straight-slide state (zero fade, zero scale)
    var isPillScrubbing by remember { mutableStateOf(false) }
    var isSettlingPillScrub by remember { mutableStateOf(false) }
    val pillScrubAnim = remember { Animatable(selectedTabFlow.value.toFloat()) }
    var isTabSliding by remember { mutableStateOf(false) }
    val tabSlideAnim = remember { Animatable(selectedTabFlow.value.toFloat()) }

    var skipNextFlowSlideForTab by remember { mutableIntStateOf(-1) }
    val swipeScope = rememberCoroutineScope()
    var swipeSettleJob by remember { mutableStateOf<Job?>(null) }
    var pillScrubJob by remember { mutableStateOf<Job?>(null) }
    var tabSlideJob by remember { mutableStateOf<Job?>(null) }
    val backdropState = LocalAuroraBackdropState.current

    LaunchedEffect(backdropState) {
        if (backdropState == null) return@LaunchedEffect
        snapshotFlow {
            val alphaSum = tabAlphas[0].value + tabAlphas[1].value + tabAlphas[2].value + tabAlphas[3].value
            val dragPack = liveDragPos + swipeSettleAnim.value + pillScrubAnim.value + tabSlideAnim.value
            Pair(alphaSum, dragPack)
        }.collect {
            backdropState.invalidate()
        }
    }

    LaunchedEffect(backdropState, tab1Mounted, tab2Mounted, tab3Mounted) {
        backdropState?.invalidate()
    }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        delay(60L)
        tab1Mounted = true
        withFrameNanos { }
        delay(60L)
        tab2Mounted = true
        withFrameNanos { }
        delay(60L)
        tab3Mounted = true
    }

    // Hold-and-drag & button-tap straight horizontal slide driven by the floating navigation pill
    val snappyPillSlideEasing = remember { CubicBezierEasing(0.26f, 0.56f, 0.28f, 1f) }
    val adjacentSpamSlideEasing = remember { CubicBezierEasing(0.27f, 0.55f, 0.36f, 1f) }
    val farSpamSlideEasing = remember { CubicBezierEasing(0.28f, 0.54f, 0.44f, 1f) }
    val pillHoldSlideEasing = remember { CubicBezierEasing(0.28f, 0.54f, 0.36f, 1f) }
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTappedTab by remember { mutableIntStateOf(initialTab) }

    LaunchedEffect(Unit) {
        snapshotFlow {
            currentPillScrubPos()?.coerceIn(0f, 3f)?.roundToInt()?.coerceIn(0, 3)
        }.distinctUntilChanged().collect { hoveredTab ->
            if (hoveredTab != null) {
                if (!tab1Mounted) tab1Mounted = true
                if (!tab2Mounted) tab2Mounted = true
                if (!tab3Mounted) tab3Mounted = true
                swipeSettleJob?.cancel()
                pillScrubJob?.cancel()
                tabSlideJob?.cancel()
                isDraggingTabs = false
                isSettlingSwipe = false
                for (i in 0..3) {
                    tabAnimJobs[i]?.cancel()
                }
                if (!isPillScrubbing && !isSettlingPillScrub) {
                    val resumePos = if (isTabSliding) tabSlideAnim.value else selectedTabFlow.value.toFloat()
                    pillScrubAnim.snapTo(resumePos.coerceIn(0f, 3f))
                }
                isTabSliding = false
                isSettlingPillScrub = false
                isPillScrubbing = true

                if (hoveredTab != selectedTabFlow.value) {
                    skipNextFlowSlideForTab = hoveredTab
                    currentOnSwipeToTab(hoveredTab)
                }

                val targetFloat = hoveredTab.toFloat()
                val dist = abs(targetFloat - pillScrubAnim.value)
                if (dist > 0.003f) {
                    val slideMs = (455f + dist.coerceAtMost(1.5f) * 135f).toInt().coerceIn(460, 660)
                    pillScrubJob = swipeScope.launch {
                        pillScrubAnim.animateTo(
                            targetValue = targetFloat,
                            animationSpec = tween(durationMillis = slideMs, easing = pillHoldSlideEasing)
                        )
                    }
                } else {
                    pillScrubAnim.snapTo(targetFloat)
                }
            } else if (isPillScrubbing) {
                val landedTab = (currentPillScrubLandedTab() ?: selectedTabFlow.value).coerceIn(0, 3)
                currentOnClearPillScrubLandedTab()
                if (landedTab != selectedTabFlow.value) {
                    skipNextFlowSlideForTab = landedTab
                    currentOnSwipeToTab(landedTab)
                }
                isSettlingPillScrub = true
                isPillScrubbing = false
                pillScrubJob?.cancel()
                pillScrubJob = swipeScope.launch {
                    val remaining = abs(landedTab.toFloat() - pillScrubAnim.value).coerceIn(0f, 1.5f)
                    if (remaining > 0.003f) {
                        val settleMs = (330f + remaining * 130f).toInt().coerceIn(330, 525)
                        pillScrubAnim.animateTo(
                            targetValue = landedTab.toFloat(),
                            animationSpec = tween(durationMillis = settleMs, easing = pillHoldSlideEasing)
                        )
                    } else {
                        pillScrubAnim.snapTo(landedTab.toFloat())
                    }
                    for (i in 0..3) {
                        tabAnimJobs[i]?.cancel()
                        tabAlphas[i].snapTo(if (i == landedTab) 1f else 0f)
                        tabOffsets[i].snapTo(0f)
                    }
                    fromTab = landedTab
                    toTab = landedTab
                    tabSlideAnim.snapTo(landedTab.toFloat())
                    slideProgress.snapTo(1f)
                    isSettlingPillScrub = false
                }
            }
        }
    }

    LaunchedEffect(selectedTabFlow) {
        selectedTabFlow.collectLatest { rawTargetTab ->
            val targetTab = rawTargetTab.coerceIn(0, 3)
            if (!tab1Mounted) tab1Mounted = true
            if (!tab2Mounted) tab2Mounted = true
            if (!tab3Mounted) tab3Mounted = true
            if (isDraggingTabs || isSettlingSwipe || swipeSettleJob?.isActive == true) {
                if (targetTab == skipNextFlowSlideForTab) {
                    skipNextFlowSlideForTab = -1
                }
                return@collectLatest
            }
            if (isPillScrubbing || currentPillScrubPos() != null) {
                skipNextFlowSlideForTab = -1
                fromTab = targetTab
                toTab = targetTab
                tabSlideJob?.cancel()
                isTabSliding = false
                tabSlideAnim.snapTo(targetTab.toFloat())
                return@collectLatest
            }
            if (targetTab == skipNextFlowSlideForTab) {
                skipNextFlowSlideForTab = -1
                if (isSettlingPillScrub) {
                    return@collectLatest
                }
                pillScrubJob?.cancel()
                swipeSettleJob?.cancel()
                tabSlideJob?.cancel()
                isDraggingTabs = false
                isSettlingSwipe = false
                isSettlingPillScrub = false
                isTabSliding = false
                currentOnLiveSwipePos(null)
                fromTab = targetTab
                toTab = targetTab
                tabSlideAnim.snapTo(targetTab.toFloat())
                pillScrubAnim.snapTo(targetTab.toFloat())
                swipeSettleAnim.snapTo(targetTab.toFloat())
                slideProgress.snapTo(1f)
                for (i in 0..3) {
                    tabAnimJobs[i]?.cancel()
                    tabAlphas[i].snapTo(if (i == targetTab) 1f else 0f)
                    tabOffsets[i].snapTo(0f)
                }
                return@collectLatest
            }
            val targetFloat = targetTab.toFloat()
            val needsSlide =
                isSettlingPillScrub ||
                    targetTab != toTab ||
                    (!isTabSliding && abs(tabSlideAnim.value - targetFloat) > 0.003f)
            if (needsSlide) {
                val startPos = when {
                    isSettlingPillScrub -> pillScrubAnim.value
                    isSettlingSwipe -> swipeSettleAnim.value
                    isTabSliding -> tabSlideAnim.value
                    else -> toTab.toFloat()
                }.coerceIn(0f, 3f)
                val wasInFlight = isTabSliding || isSettlingSwipe || isSettlingPillScrub
                pillScrubJob?.cancel()
                swipeSettleJob?.cancel()
                tabSlideJob?.cancel()
                isDraggingTabs = false
                isSettlingSwipe = false
                isSettlingPillScrub = false
                currentOnLiveSwipePos(null)
                for (i in 0..3) {
                    tabAnimJobs[i]?.cancel()
                }
                fromTab = toTab
                toTab = targetTab
                val dist = abs(targetFloat - startPos)
                val nowMs = android.os.SystemClock.uptimeMillis()
                lastTapTimeMs = nowMs
                lastTappedTab = targetTab
                if (dist > 0.003f) {
                    tabSlideJob = swipeScope.launch {
                        tabSlideAnim.snapTo(startPos)
                        isTabSliding = true
                        val slideMs = (230f + dist.coerceAtMost(3f) * 150f).toInt().coerceIn(360, 680)
                        val easing = if (dist >= 1.5f) farSpamSlideEasing else adjacentSpamSlideEasing
                        tabSlideAnim.animateTo(
                            targetValue = targetFloat,
                            animationSpec = tween(durationMillis = slideMs, easing = easing)
                        )
                        for (i in 0..3) {
                            tabAlphas[i].snapTo(if (i == targetTab) 1f else 0f)
                            tabOffsets[i].snapTo(0f)
                        }
                        fromTab = targetTab
                        toTab = targetTab
                        slideProgress.snapTo(1f)
                        isTabSliding = false
                    }
                } else {
                    tabSlideAnim.snapTo(targetFloat)
                    for (i in 0..3) {
                        tabAlphas[i].snapTo(if (i == targetTab) 1f else 0f)
                        tabOffsets[i].snapTo(0f)
                    }
                    fromTab = targetTab
                    toTab = targetTab
                    slideProgress.snapTo(1f)
                    isTabSliding = false
                }
            }
        }
    }

    // Reconcile any rare cancelled transition so the displayed menu can never stay stuck out of sync with the pill
    LaunchedEffect(selectedTabFlow) {
        snapshotFlow {
            val idle =
                !isDraggingTabs &&
                    !isSettlingSwipe &&
                    !isPillScrubbing &&
                    !isSettlingPillScrub &&
                    !isTabSliding &&
                    currentPillScrubPos() == null
            if (idle) selectedTabFlow.value.coerceIn(0, 3) else -1
        }.collect { authoritativeTab ->
            if (authoritativeTab >= 0) {
                val alphaMismatch =
                    abs(tabAlphas[authoritativeTab].value - 1f) > 0.01f ||
                        (0..3).any { idx -> idx != authoritativeTab && tabAlphas[idx].value > 0.01f }
                if (toTab != authoritativeTab || fromTab != authoritativeTab || alphaMismatch) {
                    for (i in 0..3) {
                        tabAnimJobs[i]?.cancel()
                        tabAlphas[i].snapTo(if (i == authoritativeTab) 1f else 0f)
                        tabOffsets[i].snapTo(0f)
                    }
                    fromTab = authoritativeTab
                    toTab = authoritativeTab
                    tabSlideAnim.snapTo(authoritativeTab.toFloat())
                    slideProgress.snapTo(1f)
                }
            }
        }
    }

    fun Modifier.preloadedTabLayer(tabIndex: Int): Modifier = this.graphicsLayer {
        val widthPx = size.width.coerceAtLeast(1f)
        val scrubPos: Float? = when {
            isPillScrubbing || isSettlingPillScrub -> pillScrubAnim.value
            isTabSliding -> tabSlideAnim.value
            else -> null
        }
        if (scrubPos != null) {
            val offsetPages = tabIndex.toFloat() - scrubPos
            if (abs(offsetPages) < 1.02f) {
                translationX = offsetPages * widthPx
                scaleX = 1f
                scaleY = 1f
                alpha = 1f
            } else {
                translationX = widthPx * 2.5f
                scaleX = 1f
                scaleY = 1f
                alpha = 0f
            }
            return@graphicsLayer
        }

        val interactivePos: Float? = when {
            isDraggingTabs -> liveDragPos
            isSettlingSwipe -> swipeSettleAnim.value
            else -> null
        }

        if (interactivePos != null) {
            val offsetPages = tabIndex.toFloat() - interactivePos
            if (abs(offsetPages) < 1.02f) {
                translationX = offsetPages * widthPx
                val s = 1f - (0.010f * abs(offsetPages).coerceIn(0f, 1f))
                scaleX = s
                scaleY = s
                alpha = 1f
            } else {
                translationX = widthPx * 2.5f
                scaleX = 1f
                scaleY = 1f
                alpha = 0f
            }
            return@graphicsLayer
        }

        val a = tabAlphas[tabIndex].value.coerceIn(0f, 1f)
        if (a <= 0.002f && tabIndex != toTab) {
            translationX = widthPx * 2.5f
            scaleX = 1f
            scaleY = 1f
            alpha = 0f
        } else {
            val s = 0.986f + (0.014f * a)
            translationX = tabOffsets[tabIndex].value * widthPx
            scaleX = s
            scaleY = s
            alpha = a
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                val edgeGuardPx = 32.dp.toPx()
                val touchSlopPx = viewConfiguration.touchSlop
                val flingVelocityThresholdPxPerSec = 320.dp.toPx()

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!currentIsSwipeEnabled()) return@awaitEachGesture
                    val widthPx = size.width.toFloat().coerceAtLeast(1f)
                    // Ignore touches inside system edge-back gesture zones
                    if (down.position.x <= edgeGuardPx || down.position.x >= widthPx - edgeGuardPx) {
                        return@awaitEachGesture
                    }

                    val startTab = selectedTabFlow.value.coerceIn(0, 3)
                    var lastLiveHoveredTab = startTab
                    var totalDx = 0f
                    var totalDy = 0f
                    var aborted = false
                    var isHorizontalSwipeLocked = false
                    var lastPos = down.position
                    var lastTimeMs = down.uptimeMillis
                    var smoothedVelocityPxPerSec = 0f
                    var lastEffectiveDelta = 0f

                    // Warm all preloaded tabs on first touch so swiping immediately shows adjacent pages
                    if (!tab1Mounted) tab1Mounted = true
                    if (!tab2Mounted) tab2Mounted = true
                    if (!tab3Mounted) tab3Mounted = true

                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) {
                                if (isHorizontalSwipeLocked) {
                                    change?.consume()
                                }
                                break
                            }
                            // Respect horizontal scrolls (e.g. tag filter bar) or note drag-reordering
                            if (change.isConsumed || !currentIsSwipeEnabled()) {
                                aborted = true
                                break
                            }
                            val stepDx = change.position.x - lastPos.x
                            val stepDy = change.position.y - lastPos.y
                            val nowMs = change.uptimeMillis
                            val dtMs = (nowMs - lastTimeMs).coerceAtLeast(1L)
                            if (abs(stepDx) > 0.25f) {
                                val instantVel = (stepDx / dtMs.toFloat()) * 1000f
                                smoothedVelocityPxPerSec = smoothedVelocityPxPerSec * 0.45f + instantVel * 0.55f
                            }
                            lastPos = change.position
                            lastTimeMs = nowMs
                            totalDx += stepDx
                            totalDy += stepDy

                            if (!isHorizontalSwipeLocked && abs(totalDy) > touchSlopPx && abs(totalDy) > abs(totalDx) * 1.15f) {
                                aborted = true
                                break
                            }
                            if (!isHorizontalSwipeLocked && abs(totalDx) > touchSlopPx * 1.1f && abs(totalDx) > abs(totalDy) * 1.2f) {
                                isHorizontalSwipeLocked = true
                                swipeSettleJob?.cancel()
                                pillScrubJob?.cancel()
                                tabSlideJob?.cancel()
                                isPillScrubbing = false
                                isSettlingPillScrub = false
                                isTabSliding = false
                                isSettlingSwipe = false
                                isDraggingTabs = true
                            }
                            if (isHorizontalSwipeLocked) {
                                change.consume()
                                val rawDelta = -totalDx / widthPx
                                val rawPagePos = startTab.toFloat() + rawDelta
                                val continuousPos = when {
                                    rawPagePos < 0f -> (rawPagePos * 0.22f).coerceAtLeast(-0.14f)
                                    rawPagePos > 3f -> 3f + ((rawPagePos - 3f) * 0.22f).coerceAtMost(0.14f)
                                    else -> rawPagePos
                                }
                                lastEffectiveDelta = continuousPos - startTab.toFloat()
                                liveDragPos = continuousPos
                                val clampedPillPos = continuousPos.coerceIn(0f, 3f)
                                currentOnLiveSwipePos(clampedPillPos)

                                // Live-load and activate hovered page BEFORE releasing finger
                                val hoveredTab = clampedPillPos.roundToInt().coerceIn(0, 3)
                                if (hoveredTab != lastLiveHoveredTab) {
                                    lastLiveHoveredTab = hoveredTab
                                    skipNextFlowSlideForTab = hoveredTab
                                    currentOnSwipeToTab(hoveredTab)
                                }
                            }
                        }
                    } finally {
                        if (isHorizontalSwipeLocked) {
                            val clampedPos = liveDragPos.coerceIn(0f, 3f)
                            val targetTab = if (aborted || !currentIsSwipeEnabled()) {
                                startTab
                            } else if (abs(lastEffectiveDelta) >= 0.5f) {
                                when {
                                    smoothedVelocityPxPerSec <= -flingVelocityThresholdPxPerSec ->
                                        ceil(clampedPos).toInt().coerceIn(0, 3)
                                    smoothedVelocityPxPerSec >= flingVelocityThresholdPxPerSec ->
                                        floor(clampedPos).toInt().coerceIn(0, 3)
                                    else -> clampedPos.roundToInt().coerceIn(0, 3)
                                }
                            } else {
                                val forwardCommit =
                                    lastEffectiveDelta >= 0.22f ||
                                        (lastEffectiveDelta > 0.04f && smoothedVelocityPxPerSec <= -flingVelocityThresholdPxPerSec)
                                val backwardCommit =
                                    lastEffectiveDelta <= -0.22f ||
                                        (lastEffectiveDelta < -0.04f && smoothedVelocityPxPerSec >= flingVelocityThresholdPxPerSec)
                                when {
                                    forwardCommit && startTab < 3 -> startTab + 1
                                    backwardCommit && startTab > 0 -> startTab - 1
                                    else -> startTab
                                }
                            }

                            val releasePos = liveDragPos.coerceIn(0f, 3f)
                            val releaseLiveDragPos = liveDragPos
                            currentOnLiveSwipePos(releasePos)
                            swipeSettleJob?.cancel()
                            swipeSettleJob = swipeScope.launch {
                                swipeSettleAnim.snapTo(releaseLiveDragPos)
                                isSettlingSwipe = true
                                isDraggingTabs = false
                                withFrameNanos { }
                                currentOnLiveSwipePos(null)
                                val remaining = abs(targetTab.toFloat() - releasePos).coerceIn(0f, 1f)
                                val settleMs = (185f + remaining * 145f).toInt().coerceIn(185, 330)
                                swipeSettleAnim.animateTo(
                                    targetValue = targetTab.toFloat(),
                                    animationSpec = tween(
                                        durationMillis = settleMs,
                                        easing = smoothMenuEasing
                                    )
                                )
                                for (i in 0..3) {
                                    tabAnimJobs[i]?.cancel()
                                    tabAlphas[i].snapTo(if (i == targetTab) 1f else 0f)
                                    tabOffsets[i].snapTo(0f)
                                }
                                fromTab = targetTab
                                toTab = targetTab
                                tabSlideAnim.snapTo(targetTab.toFloat())
                                slideProgress.snapTo(1f)
                                isSettlingSwipe = false
                            }
                            if (targetTab != selectedTabFlow.value) {
                                skipNextFlowSlideForTab = targetTab
                                currentOnSwipeToTab(targetTab)
                            }
                        } else if (isDraggingTabs) {
                            isDraggingTabs = false
                            currentOnLiveSwipePos(null)
                        }
                    }
                }
            }
            .graphicsLayer {
                val backProgress = tabBackProgressProvider()
                if (backProgress > 0f) {
                    val s = 1f - (backProgress * 0.08f)
                    scaleX = s
                    scaleY = s
                    alpha = (1f - backProgress * 0.25f).coerceIn(0.6f, 1f)
                }
            }
    ) {
        Box(modifier = Modifier.fillMaxSize().preloadedTabLayer(0)) { tab0() }
        if (tab1Mounted) {
            Box(modifier = Modifier.fillMaxSize().preloadedTabLayer(1)) { tab1() }
        }
        if (tab2Mounted) {
            Box(modifier = Modifier.fillMaxSize().preloadedTabLayer(2)) { tab2() }
        }
        if (tab3Mounted) {
            Box(modifier = Modifier.fillMaxSize().preloadedTabLayer(3)) { tab3() }
        }
    }
}

@Composable
private fun HiddenSpaceFabHost(
    isSelectionVisible: Boolean,
    onCreateTextNote: () -> Unit,
    onCreateHandwritingNote: () -> Unit,
    onFabPositioned: (Float, Float, Float) -> Unit
) {
    val adaptive = rememberAuroraAdaptiveLayout()
    val backdropState = LocalAuroraBackdropState.current
    var isExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(isExpanded, backdropState) {
        if (isExpanded) {
            backdropState?.invalidate()
        }
    }

    if (!isSelectionVisible) {
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(
                end = if (adaptive.isTablet) 12.dp else 0.dp,
                bottom = if (adaptive.isCompactHeightLandscape) 2.dp else if (adaptive.isTablet) 6.dp else 0.dp
            )
        ) {
            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom)
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Handwritten Note Option
                    Box(
                        modifier = Modifier
                            .frostedAuroraSurface(
                                shape = RoundedCornerShape(16.dp),
                                variant = FrostedGlassVariant.NEUTRAL,
                                borderWidth = 0.85.dp,
                                useBackdropBlur = true
                            )
                            .clickable {
                                isExpanded = false
                                onCreateHandwritingNote()
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                "Handwritten Note",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .frostedAuroraSurface(
                                        shape = CircleShape,
                                        variant = FrostedGlassVariant.ACCENT,
                                        borderWidth = 0.75.dp
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Brush,
                                    contentDescription = "Handwritten Note",
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }

                    // Text Note Option
                    Box(
                        modifier = Modifier
                            .frostedAuroraSurface(
                                shape = RoundedCornerShape(16.dp),
                                variant = FrostedGlassVariant.NEUTRAL,
                                borderWidth = 0.85.dp,
                                useBackdropBlur = true
                            )
                            .clickable {
                                isExpanded = false
                                onCreateTextNote()
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                "Text Note",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .frostedAuroraSurface(
                                        shape = CircleShape,
                                        variant = FrostedGlassVariant.ACCENT,
                                        borderWidth = 0.75.dp
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Text Note",
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }

            FrostedAuroraFab(
                onClick = { isExpanded = !isExpanded },
                isExpanded = isExpanded,
                contentDescription = if (isExpanded) "Close Menu" else "New Hidden Note",
                modifier = Modifier
                    .size(if (adaptive.isCompactHeightLandscape) 46.dp else 56.dp)
                    .onGloballyPositioned { coords ->
                        val pos = coords.positionInRoot()
                        onFabPositioned(
                            pos.x + coords.size.width / 2f,
                            pos.y + coords.size.height / 2f,
                            coords.size.width / 2f
                        )
                    }
            )
        }
    }
}



