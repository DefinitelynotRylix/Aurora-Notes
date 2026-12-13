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
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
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
import com.aurora.notes.ui.components.SelectionActionBarState
import com.aurora.notes.ui.components.rememberAuroraAdaptiveLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Security
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.aurora.notes.ui.components.FloatingSelectionActionBar
import com.aurora.notes.ui.screens.NoteEditorScreen
import com.aurora.notes.ui.screens.NotesScreen
import com.aurora.notes.ui.screens.SettingsScreen
import com.aurora.notes.ui.screens.TrashScreen
import com.aurora.notes.ui.theme.AuroraDangerRed
import com.aurora.notes.ui.theme.AuroraRoyalViolet
import com.aurora.notes.ui.theme.AuroraTheme
import com.aurora.notes.util.NoteShareHelper
import com.aurora.notes.viewmodel.NotesViewModel

class MainActivity : FragmentActivity() {

    companion object {
        const val ACTION_CREATE_NOTE = "com.aurora.notes.action.CREATE_NOTE"
        const val ACTION_CREATE_HANDWRITING_NOTE = "com.aurora.notes.action.CREATE_HANDWRITING_NOTE"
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
            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = when (themeMode.lowercase()) {
                "dark" -> true
                "light" -> false
                else -> systemDark
            }

            AuroraTheme(darkTheme = useDarkTheme) {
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
            ACTION_CREATE_HANDWRITING_NOTE -> {
                incoming.action = null
                viewModel.requestCreateHandwritingNoteFromShortcut()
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

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == NoteShareHelper.REQUEST_CODE_SAVE_TO_FOLDER && resultCode == Activity.RESULT_OK) {
            NoteShareHelper.handlePendingSafResult(this, data?.data)
        }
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
    val filteredTrashedNotes by viewModel.filteredTrashedNotes.collectAsState()
    val allActiveNotes by viewModel.allActiveNotes.collectAsState()
    val allHiddenNotes by viewModel.allHiddenNotes.collectAsState()
    val allArchivedNotes by viewModel.allArchivedNotes.collectAsState()
    val userTags by viewModel.userTags.collectAsState()
    val hiddenUserTags by viewModel.hiddenUserTags.collectAsState()
    val hiddenSearchQuery by viewModel.hiddenSearchQuery.collectAsState()
    val selectedHiddenCategory by viewModel.selectedHiddenCategory.collectAsState()
    val isHiddenSpaceUnlocked by viewModel.isHiddenSpaceUnlocked.collectAsState()
    val hasHiddenPin by viewModel.hasHiddenPin.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()

    val isBiometricEnabled by viewModel.isBiometricEnabled.collectAsState()
    val isAppLocked by viewModel.isAppLocked.collectAsState()
    val isWelcomeOpen by viewModel.isWelcomeOpen.collectAsState()
    val isWhatsNewOpen by viewModel.isWhatsNewOpen.collectAsState()
    val isHapticsEnabled by viewModel.isHapticsEnabled.collectAsState()
    val isDbEncryptionEnabled by viewModel.isDbEncryptionEnabled.collectAsState()
    val isTagsRailExpanded by viewModel.isTagsRailExpanded.collectAsState()

    // Synchronously compute Active Notes (Tab 0) and Archived Notes (Tab 1)
    val allFilteredNotes = remember(allActiveNotes, searchQuery, selectedCategory) {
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
        list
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

    val archivedFilteredNotes = remember(allArchivedNotes, searchQuery, selectedArchiveCategory) {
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
        list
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

    if (isAppLocked) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = AuroraRoyalViolet.copy(alpha = 0.15f),
                        modifier = Modifier.size(72.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Fingerprint,
                                contentDescription = null,
                                tint = AuroraRoyalViolet,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }

                    Text(
                        text = "Aurora Notes Locked",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )

                    Text(
                        text = "Authenticate with biometric fingerprint, face unlock, or device PIN to continue",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                        ),
                        textAlign = TextAlign.Center
                    )

                    Button(
                        onClick = {
                            onTriggerBiometricAuth(
                                { viewModel.unlockApp() },
                                { /* keep locked */ }
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AuroraRoyalViolet),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Unlock App", color = Color.White, fontWeight = FontWeight.Bold)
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
        var showHiddenUnlockDialog by remember { mutableStateOf(false) }

        // Screenshot & screen-recording protection (FLAG_SECURE) whenever Hidden Space or a hidden note is open
        val activityContext = LocalContext.current
        val isCaptureProtectionActive = isHiddenSpaceUnlocked || displayedEditorNote?.isHidden == true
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
                    animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                )
                isOpeningReveal = false
            } else if (displayedEditorNote != null && !isClosingEditor) {
                isClosingEditor = true
                isOpeningReveal = false
                editorCloseProgress.snapTo(0f)
                editorCloseProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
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
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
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

        if (showHiddenUnlockDialog) {
            HiddenSpaceUnlockDialog(
                hasPin = hasHiddenPin,
                onDismiss = { showHiddenUnlockDialog = false },
                onTriggerBiometricAuth = onTriggerBiometricAuth,
                onSetPinAndUnlock = { pin ->
                    val ok = viewModel.setHiddenPin(pin)
                    if (ok) {
                        showHiddenUnlockDialog = false
                        viewModel.unlockHiddenSpace()
                    }
                    ok
                },
                onVerifyPinAndUnlock = { pin ->
                    val ok = viewModel.verifyHiddenPin(pin)
                    if (ok) {
                        showHiddenUnlockDialog = false
                        viewModel.unlockHiddenSpace()
                    }
                    ok
                },
                onBiometricUnlockSuccess = {
                    showHiddenUnlockDialog = false
                    viewModel.unlockHiddenSpace()
                }
            )
        }

        val isEditorFullyCoveringScreen =
            displayedEditorNote != null &&
                editorRevealProgress.value >= 0.999f &&
                editorBackProgress <= 0.001f &&
                !isClosingEditor

        val liveSwipeTabPos = remember { mutableStateOf<Float?>(null) }

        Box(modifier = Modifier.fillMaxSize()) {
            if (!isEditorFullyCoveringScreen) {
            if (isHiddenSpaceUnlocked) {
                BackHandler(enabled = displayedEditorNote == null && !hiddenSelectionBarState.isVisible) {
                    viewModel.lockHiddenSpace()
                }
                val hiddenAdaptive = rememberAuroraAdaptiveLayout()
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
                                isHapticsEnabled = isHapticsEnabled
                            )
                        }
                    }
                ) { hiddenPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(hiddenPadding)
                    ) {
                        // Bare-minimal Hidden Space header: Lock/Exit button + Capture Protection badge (no Archive/Trash/Settings)
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = hiddenAdaptive.gridMaxWidth)
                                    .padding(
                                        horizontal = hiddenAdaptive.horizontalPadding,
                                        vertical = if (hiddenAdaptive.isCompactHeightLandscape) 6.dp else 10.dp
                                    ),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = AuroraRoyalViolet.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, AuroraRoyalViolet.copy(alpha = 0.45f)),
                                        modifier = Modifier.clickable { viewModel.lockHiddenSpace() }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Lock,
                                                contentDescription = "Lock Hidden Space",
                                                tint = AuroraRoyalViolet,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = "Lock",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = AuroraRoyalViolet
                                            )
                                        }
                                    }

                                    Text(
                                        text = "Hidden Space",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 18.sp
                                        )
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = AuroraRoyalViolet.copy(alpha = 0.10f),
                                    border = BorderStroke(1.dp, AuroraRoyalViolet.copy(alpha = 0.3f))
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Security,
                                            contentDescription = null,
                                            tint = AuroraRoyalViolet,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "Capture Protected",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = AuroraRoyalViolet
                                        )
                                    }
                                }
                            }
                        }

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
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }
            } else {
            Scaffold(
                floatingActionButton = {
                    AuroraFabHost(
                        selectedTabFlow = viewModel.selectedTab,
                        isSelectionVisible = selectionBarState.isVisible,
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
                        swipeTabPositionProvider = { liveSwipeTabPos.value }
                    )
                }
            ) { paddingValues ->
                PreloadedTabViewport(
                    selectedTabFlow = viewModel.selectedTab,
                    tabBackProgressProvider = { tabBackProgress },
                    isSwipeEnabledProvider = { !selectionBarState.isVisible && displayedEditorNote == null },
                    onSwipeToTab = { targetTab -> viewModel.setSelectedTab(targetTab) },
                    onLiveSwipeTabPositionChange = { pos -> liveSwipeTabPos.value = pos },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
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
                            onSelectNote = { viewModel.openEditNote(it) },
                            onTogglePin = { viewModel.togglePin(it) },
                            onDeleteNote = { viewModel.moveToTrash(it) },
                            onDeleteNotesBatch = { ids -> viewModel.moveToTrashBatch(ids) },
                            onArchiveNotesBatch = { ids -> viewModel.archiveNotesBatch(ids) },
                            onHideNote = { id -> viewModel.hideNote(id) },
                            onHideNotesBatch = { ids -> viewModel.hideNotesBatch(ids) },
                            onTriggerHiddenSpaceUnlock = { showHiddenUnlockDialog = true },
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
                        SettingsScreen(
                            themeMode = themeMode,
                            onSelectThemeMode = { mode -> viewModel.setThemeMode(mode) },
                            isHapticsEnabled = isHapticsEnabled,
                            onSetHapticsEnabled = { enabled -> viewModel.setHapticsEnabled(enabled) },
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
                            onTriggerBiometricAuth = onTriggerBiometricAuth
                        )
                    }
                )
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
        "Fast Rich Editor & Reordering",
        "Offline Encryption & Safe Viewers",
        "Biometric Lock & Data Deletion"
    )
    val subtitles = listOf(
        "Swipe Menus, Stretch Pill & Rollable Layout Views",
        "Finger & Stylus Ink • Instant Save • 3-Size Circular Eraser",
        "Word-Aware Undo/Redo, .md Files, Checklists & Tagging",
        "Read-Only Archive & Trash • .png / .md / .txt Exports",
        "Native Device Unlock + Danger Zone Roll-Down Guard"
    )
    val descriptions = listOf(
        "Aurora Notes scales cleanly across phones and tablets with preloaded pages, interactive finger-swipe navigation, a hold-to-thicken floating pill, and rollable Grid-to-Column morphing.",
        "Tap the Paintbrush button on any phone or tablet to draw with your finger or stylus on Blank, Ruled, or Grid paper. Lines save instantly on touch down with a 3-size circular area eraser, zero text conversion, and .png-only export.",
        "Write faster with word-aware Undo & Redo, 3 text sizes, clickable purple links, line-isolated checklists, opening .md files directly, home-screen New Note shortcuts, and hold-to-drag note reordering.",
        "Every note, checklist, and vector ink stroke stays 100% offline under AES-256-GCM cryptography. Archived and trashed notes open safely in read-only mode with one-tap Restore and Delete.",
        "Enable Biometric / System PIN Lock in Settings to protect app launch with your fingerprint, face unlock, or PIN—plus a collapsible Danger Zone Data Deletion box guarding Wipe All Data."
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
                title = "Hidden Space & Screen Capture Protection",
                badge = "PRIVACY VAULT",
                description = "Hide sensitive notes into an AES-256 encrypted second space. Pull down on Notes until the lock circle appears, unlock with biometrics or your 4–6 digit PIN, and create regular or handwritten notes, filter by isolated tags, or restore notes anytime—with FLAG_SECURE screenshot & screen-recording prevention.",
                icon = Icons.Default.Lock
            ),
            WhatsNewFeatureItem(
                title = "Cleaner Interface & Trash Confirmations",
                badge = "UI UPDATE",
                description = "Removed extra subtitles from the header, Share window, and Read-Only archive badges, fixed the horizontal Share close button, renamed selection delete to Trash, and added per-note delete confirmations in Trash.",
                icon = Icons.Default.CheckCircle
            ),
            WhatsNewFeatureItem(
                title = "Collapsible TAGS Rail & Synced Bouncy Pill",
                badge = "NAVIGATION",
                description = "Collapse or expand the left TAGS sidebar anytime in tablet and landscape mode, and swipe smoothly across menus with the bouncy navigation pill synced right to your finger.",
                icon = Icons.Default.Tag
            ),
            WhatsNewFeatureItem(
                title = "Handwriting Mode (Phone & Tablet)",
                badge = "INK & ERASER",
                description = "Tap the Paintbrush button on any phone or tablet to write naturally with your finger or stylus on blank, ruled, or grid paper—with instant canvas saving, a 3-size circular area eraser, and .png-only export.",
                icon = Icons.Default.Edit
            ),
            WhatsNewFeatureItem(
                title = "Read-Only Trashed Note Viewer",
                badge = "TRASH",
                description = "Tap any note in Trash to open and read its full content safely in read-only mode—complete with one-tap Restore and confirmed permanent Delete actions, just like Archived notes.",
                icon = Icons.Default.Lock
            ),
            WhatsNewFeatureItem(
                title = "Instant, Lag-Free Startup",
                badge = "PERFORMANCE",
                description = "Eliminated multi-second cold-start lag by caching the hardware KeyStore key in memory, skipping redundant startup storage rewrites, and warming up secondary menus right after the first frame draws.",
                icon = Icons.Default.AutoAwesome
            ),
            WhatsNewFeatureItem(
                title = "Open .md Files & Quick Create Shortcut",
                badge = "SHORTCUTS",
                description = "Open saved Markdown (.md) files directly from your file manager with Aurora Notes, or long-press the app icon on your home screen to launch straight into a new note.",
                icon = Icons.Default.Add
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
                            text = "MAJOR UPDATE • v${NotesViewModel.CURRENT_MAJOR_UPDATE_ID}",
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
    onCreateTextNote: () -> Unit,
    onCreateHandwritingNote: () -> Unit,
    onFabPositioned: (Float, Float, Float) -> Unit
) {
    val selectedTab by selectedTabFlow.collectAsState()
    val adaptive = rememberAuroraAdaptiveLayout()
    var isExpanded by remember { mutableStateOf(false) }

    if (selectedTab == 0 && !isSelectionVisible) {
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
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, AuroraRoyalViolet.copy(alpha = 0.5f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier.clickable {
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
                            Surface(
                                shape = CircleShape,
                                color = AuroraRoyalViolet,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.Brush,
                                        contentDescription = "Handwritten Note",
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Text Note Option
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, AuroraRoyalViolet.copy(alpha = 0.5f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier.clickable {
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
                            Surface(
                                shape = CircleShape,
                                color = AuroraRoyalViolet,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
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
            }

            FloatingActionButton(
                onClick = { isExpanded = !isExpanded },
                containerColor = AuroraRoyalViolet,
                contentColor = Color.White,
                shape = CircleShape,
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
            ) {
                Icon(
                    imageVector = if (isExpanded) Icons.Default.Close else Icons.Default.Add,
                    contentDescription = if (isExpanded) "Close Menu" else "New Note"
                )
            }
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
    swipeTabPositionProvider: () -> Float? = { null }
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
        swipeTabPositionProvider = swipeTabPositionProvider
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
    modifier: Modifier = Modifier,
    tab0: @Composable () -> Unit,
    tab1: @Composable () -> Unit,
    tab2: @Composable () -> Unit,
    tab3: @Composable () -> Unit
) {
    // Frame 0 composes ONLY the active home tab so cold start paints instantaneously with zero lag.
    // Right after the first frame renders, hidden tabs warm up staggered one by one (~180ms total)
    // and then stay permanently loaded in memory for zero-recomposition GPU menu transitions.
    var fromTab by remember { mutableIntStateOf(selectedTabFlow.value) }
    var toTab by remember { mutableIntStateOf(selectedTabFlow.value) }
    var tab1Mounted by remember { mutableStateOf(selectedTabFlow.value == 1) }
    var tab2Mounted by remember { mutableStateOf(selectedTabFlow.value == 2) }
    var tab3Mounted by remember { mutableStateOf(selectedTabFlow.value == 3) }
    val slideProgress = remember { Animatable(1f) }
    val smoothMenuEasing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
    val currentOnSwipeToTab by rememberUpdatedState(onSwipeToTab)
    val currentOnLiveSwipePos by rememberUpdatedState(onLiveSwipeTabPositionChange)
    val currentIsSwipeEnabled by rememberUpdatedState(isSwipeEnabledProvider)

    // Interactive finger-tracking swipe state (read inside graphicsLayer to avoid recomposition per frame)
    var isDraggingTabs by remember { mutableStateOf(false) }
    var isSettlingSwipe by remember { mutableStateOf(false) }
    var liveDragPos by remember { mutableFloatStateOf(selectedTabFlow.value.toFloat()) }
    val swipeSettleAnim = remember { Animatable(selectedTabFlow.value.toFloat()) }
    var skipNextFlowSlideForTab by remember { mutableIntStateOf(-1) }
    val swipeScope = rememberCoroutineScope()
    var swipeSettleJob by remember { mutableStateOf<Job?>(null) }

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

    LaunchedEffect(selectedTabFlow) {
        selectedTabFlow.collectLatest { targetTab ->
            if (targetTab == 1 && !tab1Mounted) tab1Mounted = true
            if (targetTab == 2 && !tab2Mounted) tab2Mounted = true
            if (targetTab == 3 && !tab3Mounted) tab3Mounted = true
            if (targetTab == skipNextFlowSlideForTab) {
                skipNextFlowSlideForTab = -1
                fromTab = targetTab
                toTab = targetTab
                slideProgress.snapTo(1f)
                return@collectLatest
            }
            if (targetTab != toTab) {
                swipeSettleJob?.cancel()
                isDraggingTabs = false
                isSettlingSwipe = false
                currentOnLiveSwipePos(null)
                fromTab = toTab
                toTab = targetTab
                slideProgress.snapTo(0f)
                slideProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = 280,
                        easing = smoothMenuEasing
                    )
                )
                fromTab = toTab
            }
        }
    }

    fun Modifier.preloadedTabLayer(tabIndex: Int): Modifier = this.graphicsLayer {
        val widthPx = size.width.coerceAtLeast(1f)
        val interactivePos: Float? = when {
            isDraggingTabs -> liveDragPos
            isSettlingSwipe -> swipeSettleAnim.value
            else -> null
        }

        if (interactivePos != null) {
            val offsetPages = tabIndex.toFloat() - interactivePos
            if (abs(offsetPages) < 1.02f) {
                translationX = offsetPages * widthPx
                val s = 1f - (0.014f * abs(offsetPages).coerceIn(0f, 1f))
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

        val progress = slideProgress.value
        val curFrom = fromTab
        val curTo = toTab
        val slideDir = if (curTo >= curFrom) 1f else -1f
        val slideSpan = widthPx * 0.26f

        when {
            tabIndex == curTo -> {
                if (curFrom == curTo || progress >= 0.999f) {
                    translationX = 0f
                    scaleX = 1f
                    scaleY = 1f
                    alpha = 1f
                } else {
                    val incomingScale = 0.972f + (0.028f * progress)
                    translationX = (1f - progress) * slideDir * slideSpan
                    scaleX = incomingScale
                    scaleY = incomingScale
                    alpha = progress.coerceIn(0f, 1f)
                }
            }
            tabIndex == curFrom && progress < 0.999f -> {
                val outgoingScale = 1f - (0.018f * progress)
                translationX = -progress * slideDir * (slideSpan * 0.65f)
                scaleX = outgoingScale
                scaleY = outgoingScale
                alpha = (1f - progress).coerceIn(0f, 1f)
            }
            else -> {
                translationX = widthPx * 2.5f
                scaleX = 1f
                scaleY = 1f
                alpha = 0f
            }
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
                            currentOnLiveSwipePos(releasePos)
                            if (targetTab != selectedTabFlow.value) {
                                skipNextFlowSlideForTab = targetTab
                                currentOnSwipeToTab(targetTab)
                            }
                            swipeSettleJob?.cancel()
                            swipeSettleJob = swipeScope.launch {
                                swipeSettleAnim.snapTo(liveDragPos)
                                isSettlingSwipe = true
                                isDraggingTabs = false
                                withFrameNanos { }
                                currentOnLiveSwipePos(null)
                                val remaining = abs(targetTab.toFloat() - releasePos).coerceIn(0f, 1f)
                                val settleMs = (110f + remaining * 150f).toInt().coerceIn(110, 260)
                                swipeSettleAnim.animateTo(
                                    targetValue = targetTab.toFloat(),
                                    animationSpec = tween(
                                        durationMillis = settleMs,
                                        easing = smoothMenuEasing
                                    )
                                )
                                fromTab = targetTab
                                toTab = targetTab
                                slideProgress.snapTo(1f)
                                isSettlingSwipe = false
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
    var isExpanded by remember { mutableStateOf(false) }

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
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, AuroraRoyalViolet.copy(alpha = 0.5f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier.clickable {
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
                            Surface(
                                shape = CircleShape,
                                color = AuroraRoyalViolet,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.Brush,
                                        contentDescription = "Handwritten Note",
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, AuroraRoyalViolet.copy(alpha = 0.5f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier.clickable {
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
                            Surface(
                                shape = CircleShape,
                                color = AuroraRoyalViolet,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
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
            }

            FloatingActionButton(
                onClick = { isExpanded = !isExpanded },
                containerColor = AuroraRoyalViolet,
                contentColor = Color.White,
                shape = CircleShape,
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
            ) {
                Icon(
                    imageVector = if (isExpanded) Icons.Default.Close else Icons.Default.Add,
                    contentDescription = if (isExpanded) "Close Menu" else "New Hidden Note"
                )
            }
        }
    }
}

@Composable
private fun HiddenSpaceUnlockDialog(
    hasPin: Boolean,
    onDismiss: () -> Unit,
    onTriggerBiometricAuth: (onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onSetPinAndUnlock: (String) -> Boolean,
    onVerifyPinAndUnlock: (String) -> Boolean,
    onBiometricUnlockSuccess: () -> Unit
) {
    val context = LocalContext.current
    val adaptive = rememberAuroraAdaptiveLayout()
    val canBiometric = remember(context) {
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    var pinInput by remember { mutableStateOf("") }
    var confirmPinInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(canBiometric) {
        if (canBiometric) {
            onTriggerBiometricAuth(
                { onBiometricUnlockSuccess() },
                { msg ->
                    if (msg.isNotBlank()) {
                        errorMessage = msg
                    }
                }
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.2.dp, AuroraRoyalViolet.copy(alpha = 0.45f)),
            tonalElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .widthIn(max = adaptive.dialogMaxWidth)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = AuroraRoyalViolet.copy(alpha = 0.14f),
                    modifier = Modifier.size(54.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.LockOpen,
                            contentDescription = null,
                            tint = AuroraRoyalViolet,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Text(
                    text = if (hasPin) "Unlock Hidden Space" else "Set Hidden Space PIN",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )

                Text(
                    text = if (hasPin) {
                        "Use biometric / device PIN or enter your 4–6 digit Hidden Space PIN."
                    } else {
                        "Create a 4–6 digit PIN to unlock Hidden Space anytime (or use biometrics)."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    ),
                    textAlign = TextAlign.Center
                )

                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { next ->
                        val digits = next.filter { it.isDigit() }.take(6)
                        pinInput = digits
                        errorMessage = null
                    },
                    label = { Text(if (hasPin) "4–6 Digit PIN" else "Create 4–6 Digit PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )

                if (!hasPin) {
                    OutlinedTextField(
                        value = confirmPinInput,
                        onValueChange = { next ->
                            confirmPinInput = next.filter { it.isDigit() }.take(6)
                            errorMessage = null
                        },
                        label = { Text("Confirm 4–6 Digit PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage!!,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AuroraDangerRed,
                        textAlign = TextAlign.Center
                    )
                }

                if (canBiometric) {
                    OutlinedButton(
                        onClick = {
                            errorMessage = null
                            onTriggerBiometricAuth(
                                { onBiometricUnlockSuccess() },
                                { msg -> errorMessage = msg }
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            tint = AuroraRoyalViolet,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Use Biometric / Device Unlock", color = AuroraRoyalViolet, fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (pinInput.length !in 4..6) {
                                errorMessage = "Enter a 4–6 digit PIN."
                                return@Button
                            }
                            if (hasPin) {
                                if (!onVerifyPinAndUnlock(pinInput)) {
                                    errorMessage = "Incorrect PIN. Please try again."
                                }
                            } else {
                                if (pinInput != confirmPinInput) {
                                    errorMessage = "PINs do not match."
                                    return@Button
                                }
                                if (!onSetPinAndUnlock(pinInput)) {
                                    errorMessage = "Enter a valid 4–6 digit PIN."
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AuroraRoyalViolet),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = if (hasPin) "Unlock" else "Save & Unlock",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}



