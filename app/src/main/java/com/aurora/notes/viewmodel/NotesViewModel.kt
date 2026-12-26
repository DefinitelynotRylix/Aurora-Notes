package com.aurora.notes.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aurora.notes.BuildConfig
import com.aurora.notes.data.AuroraDatabase
import com.aurora.notes.data.AuroraRepository
import com.aurora.notes.data.InkNotePreviewTuple
import com.aurora.notes.model.InkPage
import com.aurora.notes.model.InkStroke
import com.aurora.notes.model.Note
import com.aurora.notes.model.NoteType
import com.aurora.notes.util.BackupImportMode
import com.aurora.notes.util.BackupManager
import com.aurora.notes.util.BackupPayload
import com.aurora.notes.util.MarkdownNoteParser
import com.aurora.notes.util.NoteSortOption
import com.aurora.notes.util.PrivateStorageStats
import com.aurora.notes.util.ReminderScheduler
import com.aurora.notes.util.StorageCleanupReport
import com.aurora.notes.widget.NoteShowcaseWidgetProvider
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NotesViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val PREFS_NAME = "aurora_notes_preferences"
        private const val KEY_BIOMETRIC_LOCK = "key_biometric_lock_enabled"
        private const val KEY_WELCOME_SEEN = "key_welcome_tour_seen_v1"
        private const val KEY_WHATS_NEW_SEEN_VERSION = "key_whats_new_seen_version_v1"
        val CURRENT_MAJOR_UPDATE_ID: String
            get() = BuildConfig.VERSION_NAME.ifBlank { "1.4.0" }
        private const val KEY_USER_TAGS = "key_user_created_tags_v1"
        private const val KEY_HIDDEN_USER_TAGS = "key_hidden_user_tags_v1"
        private const val KEY_THEME_MODE = "key_theme_mode_v1"
        private const val KEY_FOLLOW_SYSTEM_COLORS = "key_follow_system_colors_v1"
        private const val KEY_HAPTICS_ENABLED = "key_haptics_enabled_v1"
        private const val KEY_PERFORMANCE_MODE = "key_performance_mode_v1"
        private const val KEY_DB_ENCRYPTION_ENABLED = "key_room_db_encryption_enabled_v1"
        private const val KEY_TAGS_RAIL_EXPANDED = "key_tags_rail_expanded_v1"
        private const val KEY_SORT_OPTION = "key_sort_option_v1"
        private val HTML_TAG_REGEX = Regex("<[^>]*>")
    }

    enum class UndoActionKind {
        TRASH,
        ARCHIVE
    }

    data class PendingUndoAction(
        val id: Long,
        val kind: UndoActionKind,
        val message: String,
        val previousNotes: List<Note>,
        val previousUserTags: List<String>,
        val previousSelectedCategory: String
    )

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    private val repository: AuroraRepository

    val allActiveNotes: StateFlow<List<Note>>
    val allHiddenNotes: StateFlow<List<Note>>
    val allArchivedNotes: StateFlow<List<Note>>
    val allTrashedNotes: StateFlow<List<Note>>
    val inkPreviews: StateFlow<Map<String, InkNotePreviewTuple>>

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory = _selectedCategory.asStateFlow()

    private val _selectedArchiveCategory = MutableStateFlow("All")
    val selectedArchiveCategory = _selectedArchiveCategory.asStateFlow()

    private val _hiddenSearchQuery = MutableStateFlow("")
    val hiddenSearchQuery = _hiddenSearchQuery.asStateFlow()

    private val _selectedHiddenCategory = MutableStateFlow("All")
    val selectedHiddenCategory = _selectedHiddenCategory.asStateFlow()

    private val _isHiddenSpaceUnlocked = MutableStateFlow(false)
    val isHiddenSpaceUnlocked = _isHiddenSpaceUnlocked.asStateFlow()

    private val _selectedTab = MutableStateFlow(0) // 0: Notes, 1: Archive, 2: Trash, 3: Settings
    val selectedTab = _selectedTab.asStateFlow()

    private val _pendingNavTab = MutableStateFlow(0)
    val pendingNavTab: StateFlow<Int> = _pendingNavTab.asStateFlow()

    private val _isNavTransitionPending = MutableStateFlow(false)
    val isNavTransitionPending: StateFlow<Boolean> = _isNavTransitionPending.asStateFlow()

    private val _activeEditingNote = MutableStateFlow<Note?>(null)
    val activeEditingNote = _activeEditingNote.asStateFlow()

    private val _isActiveNoteTypeLocked = MutableStateFlow(true)
    val isActiveNoteTypeLocked = _isActiveNoteTypeLocked.asStateFlow()

    private val _isGridView = MutableStateFlow(true)
    val isGridView = _isGridView.asStateFlow()

    private val _isBiometricEnabled = MutableStateFlow(prefs.getBoolean(KEY_BIOMETRIC_LOCK, false))
    val isBiometricEnabled = _isBiometricEnabled.asStateFlow()

    private val _isAppLocked = MutableStateFlow(prefs.getBoolean(KEY_BIOMETRIC_LOCK, false))
    val isAppLocked = _isAppLocked.asStateFlow()

    private val _isWelcomeOpen = MutableStateFlow(!prefs.getBoolean(KEY_WELCOME_SEEN, false))
    val isWelcomeOpen = _isWelcomeOpen.asStateFlow()

    private val _isWhatsNewOpen = MutableStateFlow(false)
    val isWhatsNewOpen = _isWhatsNewOpen.asStateFlow()

    private val _userTags = MutableStateFlow<List<String>>(loadSavedTags())
    val userTags = _userTags.asStateFlow()

    private val _hiddenUserTags = MutableStateFlow<List<String>>(loadSavedHiddenTags())
    val hiddenUserTags = _hiddenUserTags.asStateFlow()

    private val _themeMode = MutableStateFlow<String>(prefs.getString(KEY_THEME_MODE, "system") ?: "system")
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val isDynamicColorsSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    private val _followSystemColors = MutableStateFlow(
        isDynamicColorsSupported && prefs.getBoolean(KEY_FOLLOW_SYSTEM_COLORS, false)
    )
    val followSystemColors: StateFlow<Boolean> = _followSystemColors.asStateFlow()

    private val _isHapticsEnabled = MutableStateFlow(prefs.getBoolean(KEY_HAPTICS_ENABLED, true))
    val isHapticsEnabled: StateFlow<Boolean> = _isHapticsEnabled.asStateFlow()

    private val _isPerformanceModeEnabled = MutableStateFlow(prefs.getBoolean(KEY_PERFORMANCE_MODE, false))
    val isPerformanceModeEnabled: StateFlow<Boolean> = _isPerformanceModeEnabled.asStateFlow()

    private val _isDbEncryptionEnabled = MutableStateFlow(true)
    val isDbEncryptionEnabled: StateFlow<Boolean> = _isDbEncryptionEnabled.asStateFlow()

    private val _isTagsRailExpanded = MutableStateFlow(prefs.getBoolean(KEY_TAGS_RAIL_EXPANDED, true))
    val isTagsRailExpanded: StateFlow<Boolean> = _isTagsRailExpanded.asStateFlow()

    private val _sortOption = MutableStateFlow(NoteSortOption.fromId(prefs.getString(KEY_SORT_OPTION, null)))
    val sortOption: StateFlow<NoteSortOption> = _sortOption.asStateFlow()

    private val _pendingUndo = MutableStateFlow<PendingUndoAction?>(null)
    val pendingUndo: StateFlow<PendingUndoAction?> = _pendingUndo.asStateFlow()
    private var undoDismissJob: Job? = null

    private val _storageStats = MutableStateFlow(
        PrivateStorageStats(
            directoryPath = "",
            syncedFileCount = 0,
            orphanedFileCount = 0,
            totalBytes = 0L,
            isEncrypted = true
        )
    )
    val storageStats: StateFlow<PrivateStorageStats> = _storageStats.asStateFlow()

    @Volatile
    private var lastStorageSweepAtMs: Long = System.currentTimeMillis()
    @Volatile
    private var isAppInForeground: Boolean = true
    @Volatile
    private var lastPausedAtMs: Long = 0L
    private var foregroundReminderJob: Job? = null
    private var foregroundStorageSweepJob: Job? = null

    private val _lastCleanupSummary = MutableStateFlow<String?>(null)
    val lastCleanupSummary: StateFlow<String?> = _lastCleanupSummary.asStateFlow()

    private sealed class PendingLaunchAction {
        data object CreateNote : PendingLaunchAction()
        data object CreateChecklistNote : PendingLaunchAction()
        data object CreateHandwritingNote : PendingLaunchAction()
        data class OpenNoteById(val noteId: String) : PendingLaunchAction()
        data class OpenMarkdownUri(val uri: Uri, val onResult: (Boolean, String) -> Unit) : PendingLaunchAction()
    }

    private var pendingLaunchAction: PendingLaunchAction? = null

    init {
        prefs.edit().putBoolean(KEY_DB_ENCRYPTION_ENABLED, true).apply()
        val database = AuroraDatabase.getDatabase(application)
        val noteDao = database.noteDao()
        val inkDao = database.inkDao()
        repository = AuroraRepository(
            context = application.applicationContext,
            noteDao = noteDao,
            inkDao = inkDao,
            initialEncryptionEnabled = true
        )

        allActiveNotes = repository.activeNotes.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

        allHiddenNotes = repository.hiddenNotes.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

        allArchivedNotes = repository.archivedNotes.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

        allTrashedNotes = repository.trashedNotes.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

        inkPreviews = repository.firstPageInkPreviews.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyMap()
        )

        ReminderScheduler.ensureChannel(application.applicationContext)

        // Schedule existing local alarms once on startup; AlarmManager handles closed-app wakeups with zero polling.
        viewModelScope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(1200L)
            val startupReminders = noteDao.getNotesWithActiveReminders()
                .map { com.aurora.notes.util.PrivateStorageManager.decryptNoteFromRoom(it) }
            ReminderScheduler.rescheduleAll(application.applicationContext, startupReminders)
        }

        // Let the first frames render before running one startup storage maintenance sweep.
        viewModelScope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(2500L)
            lastStorageSweepAtMs = System.currentTimeMillis()
            val (report, stats) = repository.syncAndCleanupOnStartup()
            _storageStats.value = stats
            val totalCleaned = report.orphanedFilesRemoved + report.tempFilesRemoved
            if (totalCleaned > 0) {
                _lastCleanupSummary.value =
                    "Auto-cleaned ${report.orphanedFilesRemoved} orphaned file(s) & ${report.tempFilesRemoved} temp file(s)"
            }
        }

        startForegroundMaintenanceLoops(application.applicationContext, noteDao)
    }

    private fun startForegroundMaintenanceLoops(
        context: android.content.Context,
        noteDao: com.aurora.notes.data.NoteDao
    ) {
        if (!isAppInForeground) return

        // Foreground-only reminder safety net: sleeps unless a reminder is actually due/soon, and stops when backgrounded.
        if (foregroundReminderJob?.isActive != true) {
            foregroundReminderJob = viewModelScope.launch(Dispatchers.IO) {
                while (isAppInForeground) {
                    val now = System.currentTimeMillis()
                    val upcoming = allActiveNotes.value.mapNotNull { note ->
                        if (note.isArchived || note.isDeleted || note.isHidden) return@mapNotNull null
                        com.aurora.notes.util.ReminderHelper.normalizeAt(note.reminderAt)
                            ?.takeIf { it >= now - 10 * 60 * 1000L }
                    }.minOrNull()

                    if (upcoming == null) {
                        // Nothing due or scheduled in memory — sleep longer without touching Room/AES.
                        kotlinx.coroutines.delay(60_000L)
                        continue
                    }

                    if (upcoming <= now) {
                        checkAndFireDueLocalReminders(context, noteDao)
                        kotlinx.coroutines.delay(30_000L)
                    } else {
                        // Sleep directly until the next reminder fires (capped at 5 minutes so edits feel fresh).
                        val waitMs = (upcoming - now + 250L).coerceIn(1_000L, 5 * 60 * 1000L)
                        kotlinx.coroutines.delay(waitMs)
                    }
                }
            }
        }

        // Foreground-only storage sweep (cancels immediately when app enters background).
        if (foregroundStorageSweepJob?.isActive != true) {
            foregroundStorageSweepJob = viewModelScope.launch(Dispatchers.IO) {
                while (isAppInForeground) {
                    kotlinx.coroutines.delay(3 * 60 * 1000L)
                    if (!isAppInForeground) break
                    lastStorageSweepAtMs = System.currentTimeMillis()
                    runAutomaticStorageSweepInternal()
                }
            }
        }
    }

    private suspend fun checkAndFireDueLocalReminders(
        context: android.content.Context,
        noteDao: com.aurora.notes.data.NoteDao
    ) {
        try {
            val now = System.currentTimeMillis()
            val activeReminders = noteDao.getNotesWithActiveReminders()
            activeReminders.forEach { raw ->
                val note = com.aurora.notes.util.PrivateStorageManager.decryptNoteFromRoom(raw)
                if (note.isArchived || note.isDeleted || note.isHidden) return@forEach
                val remAt = com.aurora.notes.util.ReminderHelper.normalizeAt(note.reminderAt) ?: return@forEach
                // Only auto-fire reminders due now or within the last 10 minutes
                if (remAt <= now && remAt >= now - 10 * 60 * 1000L) {
                    val posted = ReminderScheduler.postNotification(
                        context = context,
                        noteId = note.id,
                        title = note.title,
                        reminderAt = remAt,
                        repeatRaw = note.reminderRepeat
                    )
                    if (posted) {
                        val repeat = com.aurora.notes.util.ReminderHelper.normalizeRepeat(note.reminderRepeat)
                        if (repeat != com.aurora.notes.util.ReminderRepeat.NONE) {
                            val nextAt = com.aurora.notes.util.ReminderHelper.computeNextRepeatOccurrence(
                                remAt,
                                repeat.id,
                                now
                            )
                            if (nextAt != null) {
                                noteDao.updateReminder(note.id, nextAt, repeat.id, now)
                                ReminderScheduler.schedule(
                                    context,
                                    note.copy(reminderAt = nextAt, reminderRepeat = repeat.id)
                                )
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Keep background ticker resilient.
        }
    }

    fun onAppResumed() {
        val now = System.currentTimeMillis()
        if (lastPausedAtMs > 0L) {
            val awayMs = now - lastPausedAtMs
            lastPausedAtMs = 0L
            if (_isHiddenSpaceUnlocked.value && awayMs >= 5_000L) {
                lockHiddenSpace()
            }
            if (_isBiometricEnabled.value && !_isAppLocked.value && awayMs >= 30_000L) {
                _isAppLocked.value = true
            }
        }
        isAppInForeground = true
        val appContext = getApplication<Application>().applicationContext
        val noteDao = AuroraDatabase.getDatabase(appContext).noteDao()
        startForegroundMaintenanceLoops(appContext, noteDao)

        viewModelScope.launch(Dispatchers.IO) {
            val reminders = allActiveNotes.value.filter { it.reminderAt != null }
            if (reminders.isNotEmpty()) {
                ReminderScheduler.rescheduleAll(appContext, reminders)
                checkAndFireDueLocalReminders(appContext, noteDao)
            }
        }
        if (now - lastStorageSweepAtMs < 3 * 60 * 1000L) return
        lastStorageSweepAtMs = now
        viewModelScope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(800L)
            runAutomaticStorageSweepInternal()
        }
    }

    fun onAppPaused() {
        isAppInForeground = false
        lastPausedAtMs = System.currentTimeMillis()
        foregroundReminderJob?.cancel()
        foregroundReminderJob = null
        foregroundStorageSweepJob?.cancel()
        foregroundStorageSweepJob = null
    }

    private suspend fun runAutomaticStorageSweepInternal() {
        val report = repository.cleanupOrphanedStorageFiles()
        _storageStats.value = repository.getStorageStats()
        val totalCleaned = report.orphanedFilesRemoved + report.tempFilesRemoved
        if (totalCleaned > 0) {
            _lastCleanupSummary.value =
                "Auto-cleaned ${report.orphanedFilesRemoved} orphaned file(s) & ${report.tempFilesRemoved} temp file(s)"
        }
    }

    private fun loadSavedTags(): List<String> {
        val json = prefs.getString(KEY_USER_TAGS, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<String>>() {}.type
            gson.fromJson<List<String>>(json, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistUserTags(tags: List<String>) {
        _userTags.value = tags
        prefs.edit().putString(KEY_USER_TAGS, gson.toJson(tags)).apply()
    }

    private fun loadSavedHiddenTags(): List<String> {
        val json = prefs.getString(KEY_HIDDEN_USER_TAGS, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<String>>() {}.type
            gson.fromJson<List<String>>(json, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistHiddenUserTags(tags: List<String>) {
        _hiddenUserTags.value = tags
        prefs.edit().putString(KEY_HIDDEN_USER_TAGS, gson.toJson(tags)).apply()
    }

    val filteredTrashedNotes: StateFlow<List<Note>> = combine(
        allTrashedNotes,
        _searchQuery
    ) { notes, query ->
        if (query.isBlank()) {
            notes
        } else {
            val q = query.trim().lowercase()
            notes.filter { note ->
                note.title.lowercase().contains(q) ||
                    note.content.lowercase().contains(q) ||
                    note.tags.any { it.lowercase().contains(q) } ||
                    note.checklist.any { it.text.lowercase().contains(q) }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedCategory(category: String) {
        _selectedCategory.value = category
    }

    fun setSelectedArchiveCategory(category: String) {
        _selectedArchiveCategory.value = category
    }

    fun setHiddenSearchQuery(query: String) {
        _hiddenSearchQuery.value = query
    }

    fun setSelectedHiddenCategory(category: String) {
        _selectedHiddenCategory.value = category
    }

    fun unlockHiddenSpace() {
        _isHiddenSpaceUnlocked.value = true
    }

    fun lockHiddenSpace() {
        _isHiddenSpaceUnlocked.value = false
        _hiddenSearchQuery.value = ""
        if (_activeEditingNote.value?.isHidden == true) {
            _activeEditingNote.value = null
        }
    }

    fun setSelectedTab(tab: Int) {
        if (_selectedTab.value == tab) return
        _selectedTab.value = tab
        _pendingNavTab.value = tab
        _isNavTransitionPending.value = false
    }

    fun setGridView(isGrid: Boolean) {
        if (_isGridView.value != isGrid) {
            _isGridView.value = isGrid
        }
    }

    fun setTagsRailExpanded(expanded: Boolean) {
        if (_isTagsRailExpanded.value != expanded) {
            _isTagsRailExpanded.value = expanded
        }
        prefs.edit().putBoolean(KEY_TAGS_RAIL_EXPANDED, expanded).apply()
    }

    fun setSortOption(option: NoteSortOption) {
        if (_sortOption.value != option) {
            _sortOption.value = option
        }
        prefs.edit().putString(KEY_SORT_OPTION, option.id).apply()
    }

    private fun pushUndoAction(
        kind: UndoActionKind,
        affectedNotes: List<Note>,
        previousTags: List<String>,
        previousCategory: String
    ) {
        if (affectedNotes.isEmpty()) return
        undoDismissJob?.cancel()
        val count = affectedNotes.size
        val hasHidden = affectedNotes.any { it.isHidden }
        val message = when (kind) {
            UndoActionKind.ARCHIVE -> when {
                hasHidden -> if (count == 1) "Note archived" else "$count notes archived"
                else -> if (count == 1) "Moved to Archive" else "$count notes archived"
            }
            UndoActionKind.TRASH -> when {
                hasHidden -> if (count == 1) "Note moved to Trash" else "$count notes moved to Trash"
                else -> if (count == 1) "Moved to Trash" else "$count notes moved to Trash"
            }
        }
        val action = PendingUndoAction(
            id = System.currentTimeMillis(),
            kind = kind,
            message = message,
            previousNotes = affectedNotes,
            previousUserTags = previousTags,
            previousSelectedCategory = previousCategory
        )
        _pendingUndo.value = action
        undoDismissJob = viewModelScope.launch {
            delay(5200L)
            if (_pendingUndo.value?.id == action.id) {
                _pendingUndo.value = null
            }
        }
    }

    fun dismissPendingUndo() {
        undoDismissJob?.cancel()
        undoDismissJob = null
        _pendingUndo.value = null
    }

    fun undoPendingAction() {
        val action = _pendingUndo.value ?: return
        dismissPendingUndo()
        if (action.kind == UndoActionKind.ARCHIVE) {
            persistUserTags(action.previousUserTags)
            _selectedCategory.value = action.previousSelectedCategory
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.restoreNotesSnapshot(action.previousNotes)
            _storageStats.value = repository.getStorageStats()
        }
    }

    private fun checkAndConsumeWhatsNewOnce(): Boolean {
        val lastSeenVersion = prefs.getString(KEY_WHATS_NEW_SEEN_VERSION, null)
        if (lastSeenVersion != CURRENT_MAJOR_UPDATE_ID) {
            prefs.edit().putString(KEY_WHATS_NEW_SEEN_VERSION, CURRENT_MAJOR_UPDATE_ID).apply()
        }
        return false
    }

    fun onAppUpdatedRestart() {
        checkAndConsumeWhatsNewOnce()
    }

    fun dismissWhatsNew() {
        prefs.edit().putString(KEY_WHATS_NEW_SEEN_VERSION, CURRENT_MAJOR_UPDATE_ID).apply()
        _isWhatsNewOpen.value = false
    }

    fun dismissWelcome() {
        prefs.edit().putBoolean(KEY_WELCOME_SEEN, true).apply()
        _isWelcomeOpen.value = false
    }

    fun reopenWelcome() {
        _isWelcomeOpen.value = true
    }

    fun reopenWhatsNew() {
        _isWhatsNewOpen.value = true
    }

    fun addUserTag(rawTag: String) {
        val clean = rawTag.trim().removePrefix("#").trim()
        if (clean.isBlank() || clean.equals("All", ignoreCase = true)) return
        val current = _userTags.value
        if (current.none { it.equals(clean, ignoreCase = true) }) {
            persistUserTags(current + clean)
        }
    }

    fun addHiddenUserTag(rawTag: String) {
        val clean = rawTag.trim().removePrefix("#").trim()
        if (clean.isBlank() || clean.equals("All", ignoreCase = true)) return
        val current = _hiddenUserTags.value
        if (current.none { it.equals(clean, ignoreCase = true) }) {
            persistHiddenUserTags(current + clean)
        }
    }

    fun openNewNote(noteType: NoteType = NoteType.TEXT, lockMethodImmediately: Boolean = true) {
        val activeTag = _selectedCategory.value
        val initialTags = if (activeTag != "All" && activeTag.isNotBlank()) listOf(activeTag) else emptyList()
        _isActiveNoteTypeLocked.value = lockMethodImmediately
        _activeEditingNote.value = Note(
            title = "",
            noteType = noteType,
            content = "",
            tags = initialTags,
            category = if (activeTag != "All") activeTag else "",
            isHidden = false
        )
    }

    fun openNewHiddenNote(noteType: NoteType = NoteType.TEXT, lockMethodImmediately: Boolean = true) {
        val activeTag = _selectedHiddenCategory.value
        val initialTags = if (activeTag != "All" && activeTag.isNotBlank()) listOf(activeTag) else emptyList()
        _isActiveNoteTypeLocked.value = lockMethodImmediately
        _activeEditingNote.value = Note(
            title = "",
            noteType = noteType,
            content = "",
            tags = initialTags,
            category = if (activeTag != "All") activeTag else "",
            isHidden = true
        )
    }

    /**
     * Triggered when the user taps "Create Note" from the Android Home Screen app icon long-press menu.
     * Instantly switches to Notes and opens a fresh blank note (or queues until unlocked if Biometric Lock is on).
     */
    fun requestCreateNoteFromShortcut() {
        if (_isAppLocked.value) {
            pendingLaunchAction = PendingLaunchAction.CreateNote
            return
        }
        executeCreateNoteFromShortcut()
    }

    private fun executeCreateNoteFromShortcut() {
        _isWelcomeOpen.value = false
        _isWhatsNewOpen.value = false
        setSelectedTab(0)
        _isActiveNoteTypeLocked.value = false
        _activeEditingNote.value = Note(
            title = "",
            noteType = NoteType.TEXT,
            content = "",
            tags = emptyList(),
            category = ""
        )
    }

    /**
     * Triggered from the Home Screen Quick Capture widget checklist button.
     */
    fun requestCreateChecklistNoteFromShortcut() {
        if (_isAppLocked.value) {
            pendingLaunchAction = PendingLaunchAction.CreateChecklistNote
            return
        }
        executeCreateChecklistNoteFromShortcut()
    }

    private fun executeCreateChecklistNoteFromShortcut() {
        _isWelcomeOpen.value = false
        _isWhatsNewOpen.value = false
        setSelectedTab(0)
        _isActiveNoteTypeLocked.value = false
        _activeEditingNote.value = Note(
            title = "",
            noteType = NoteType.TEXT,
            content = "",
            checklist = listOf(com.aurora.notes.model.ChecklistItem(text = "")),
            tags = emptyList(),
            category = ""
        )
    }

    /**
     * Triggered when the user taps "Handwritten Note" from the Android Home Screen app icon long-press menu.
     * Instantly switches to Notes and opens a fresh empty handwritten note (or queues until unlocked).
     */
    fun requestCreateHandwritingNoteFromShortcut() {
        if (_isAppLocked.value) {
            pendingLaunchAction = PendingLaunchAction.CreateHandwritingNote
            return
        }
        executeCreateHandwritingNoteFromShortcut()
    }

    private fun executeCreateHandwritingNoteFromShortcut() {
        _isWelcomeOpen.value = false
        _isWhatsNewOpen.value = false
        setSelectedTab(0)
        _isActiveNoteTypeLocked.value = true
        _activeEditingNote.value = Note(
            title = "",
            noteType = NoteType.HANDWRITING,
            content = "",
            tags = emptyList(),
            category = ""
        )
    }

    /**
     * Triggered when the user taps a Note Showcase home-screen widget.
     * Opens that note in the editor (or queues until unlocked if Biometric Lock is on).
     */
    fun requestOpenNoteById(noteId: String) {
        if (noteId.isBlank()) return
        if (_isAppLocked.value) {
            pendingLaunchAction = PendingLaunchAction.OpenNoteById(noteId)
            return
        }
        executeOpenNoteById(noteId)
    }

    private fun executeOpenNoteById(noteId: String) {
        _isWelcomeOpen.value = false
        _isWhatsNewOpen.value = false
        viewModelScope.launch(Dispatchers.IO) {
            val found = (allActiveNotes.value + allArchivedNotes.value)
                .firstOrNull { it.id == noteId && !it.isDeleted && !it.isHidden }
            if (found != null) {
                withContext(Dispatchers.Main) {
                    setSelectedTab(if (found.isArchived) 1 else 0)
                    _isActiveNoteTypeLocked.value = true
                    _activeEditingNote.value = found
                }
            }
        }
    }

    /**
     * Triggered when the user opens a `.md` file with Aurora Notes from an Android File Manager.
     * Parses, saves, and immediately opens the imported note in the editor (or queues until unlocked).
     */
    fun requestOpenMarkdownUri(uri: Uri, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        if (_isAppLocked.value) {
            pendingLaunchAction = PendingLaunchAction.OpenMarkdownUri(uri, onResult)
            return
        }
        importAndOpenMarkdownUri(uri, onResult)
    }

    private fun importAndOpenMarkdownUri(uri: Uri, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val importedNote = withContext(Dispatchers.IO) {
                val parsed = MarkdownNoteParser.readNoteFromUri(getApplication(), uri) ?: return@withContext null
                repository.saveNote(parsed)
                _storageStats.value = repository.getStorageStats()
                parsed
            }

            if (importedNote == null) {
                onResult(false, "Could not open Markdown file.")
                return@launch
            }

            if (importedNote.tags.isNotEmpty()) {
                val current = _userTags.value.toMutableList()
                var changed = false
                importedNote.tags.forEach { tag ->
                    val clean = tag.trim().removePrefix("#")
                    if (clean.isNotBlank() && current.none { it.equals(clean, ignoreCase = true) }) {
                        current.add(clean)
                        changed = true
                    }
                }
                if (changed) {
                    persistUserTags(current)
                }
            }

            _isWelcomeOpen.value = false
            _isWhatsNewOpen.value = false
            setSelectedTab(0)
            _isActiveNoteTypeLocked.value = true
            _activeEditingNote.value = importedNote
            onResult(true, "Opened \"${importedNote.title}\" in Aurora Notes")
        }
    }

    fun openEditNote(note: Note) {
        _isActiveNoteTypeLocked.value = true
        _activeEditingNote.value = note
    }

    fun closeEditor() {
        _activeEditingNote.value = null
    }

    suspend fun loadInkForNote(noteId: String): Pair<InkPage?, List<InkStroke>> {
        return withContext(Dispatchers.IO) {
            repository.getInkForNote(noteId)
        }
    }

    fun saveInkBatch(
        note: Note,
        page: InkPage,
        strokesToUpsert: List<InkStroke>,
        erasedStrokeIds: List<String> = emptyList(),
        restoredStrokeIds: List<String> = emptyList()
    ) {
        if (note.isArchived || note.isDeleted) return
        val cleanTitle = note.title.trim()
        val normalizedNote = note.copy(
            title = cleanTitle.ifBlank { "Untitled Note" },
            noteType = NoteType.HANDWRITING
        )
        registerTagsFromNote(normalizedNote)
        viewModelScope.launch(Dispatchers.IO + NonCancellable) {
            repository.saveInkPageAndStrokesBatch(
                note = normalizedNote,
                page = page,
                strokesToUpsert = strokesToUpsert,
                erasedStrokeIds = erasedStrokeIds,
                restoredStrokeIds = restoredStrokeIds
            )
            _storageStats.value = repository.getStorageStats()
        }
    }

    private fun registerTagsFromNote(finalNote: Note) {
        if (finalNote.tags.isNotEmpty()) {
            if (finalNote.isHidden) {
                val current = _hiddenUserTags.value.toMutableList()
                var changed = false
                finalNote.tags.forEach { t ->
                    val clean = t.trim().removePrefix("#")
                    if (clean.isNotBlank() && current.none { it.equals(clean, ignoreCase = true) }) {
                        current.add(clean)
                        changed = true
                    }
                }
                if (changed) {
                    persistHiddenUserTags(current)
                }
            } else {
                val current = _userTags.value.toMutableList()
                var changed = false
                finalNote.tags.forEach { t ->
                    val clean = t.trim().removePrefix("#")
                    if (clean.isNotBlank() && current.none { it.equals(clean, ignoreCase = true) }) {
                        current.add(clean)
                        changed = true
                    }
                }
                if (changed) {
                    persistUserTags(current)
                }
            }
        }
    }

    fun saveNote(note: Note) {
        if (note.isArchived || note.isDeleted) return
        val cleanTitle = note.title.trim()
        val cleanContent = note.content
            .replace(HTML_TAG_REGEX, "")
            .replace("[ ]", "")
            .replace("[x]", "")
            .trim()
        val hasChecklistContent = note.checklist.any { it.text.trim().isNotBlank() }

        if (cleanTitle.isBlank() &&
            cleanContent.isBlank() &&
            !hasChecklistContent &&
            note.images.isEmpty() &&
            note.cardColor.isBlank() &&
            note.reminderAt == null &&
            note.noteType == NoteType.TEXT
        ) {
            return
        }

        val finalNote = note.copy(
            title = cleanTitle.ifBlank { "Untitled Note" }
        )

        // Do not overwrite updatedAt or re-save to Room if an existing note was not modified at all
        val existingNote = (allActiveNotes.value + allHiddenNotes.value).firstOrNull { it.id == finalNote.id }
        val (onlyPinChanged, noteToPersist) = if (
            existingNote != null &&
            existingNote.title == finalNote.title &&
            existingNote.noteType == finalNote.noteType &&
            existingNote.content == finalNote.content &&
            existingNote.styleSpansJson == finalNote.styleSpansJson &&
            existingNote.checklist == finalNote.checklist &&
            existingNote.images == finalNote.images &&
            existingNote.tags == finalNote.tags &&
            existingNote.category == finalNote.category &&
            existingNote.cardColor == finalNote.cardColor &&
            existingNote.reminderAt == finalNote.reminderAt &&
            existingNote.reminderRepeat == finalNote.reminderRepeat &&
            existingNote.isHidden == finalNote.isHidden
        ) {
            if (existingNote.isPinned == finalNote.isPinned) {
                return
            }
            true to finalNote.copy(updatedAt = existingNote.updatedAt)
        } else {
            false to finalNote
        }

        registerTagsFromNote(noteToPersist)
        // Hand the exact alarm to Android AlarmManager immediately before async disk IO only when reminder fields changed.
        val reminderStateChanged = existingNote == null ||
            existingNote.reminderAt != noteToPersist.reminderAt ||
            existingNote.reminderRepeat != noteToPersist.reminderRepeat ||
            existingNote.title != noteToPersist.title ||
            existingNote.isArchived != noteToPersist.isArchived ||
            existingNote.isDeleted != noteToPersist.isDeleted ||
            existingNote.isHidden != noteToPersist.isHidden
        if (reminderStateChanged) {
            if (existingNote?.reminderAt != noteToPersist.reminderAt) {
                ReminderScheduler.clearAlertFiredForNote(getApplication(), noteToPersist.id)
            }
            if (noteToPersist.reminderAt != null || existingNote?.reminderAt != null) {
                ReminderScheduler.schedule(getApplication(), noteToPersist)
            }
        }

        viewModelScope.launch(Dispatchers.IO + NonCancellable) {
            repository.saveNote(noteToPersist, preserveUpdatedAt = onlyPinChanged)
            NoteShowcaseWidgetProvider.refreshAllWidgets(getApplication())
            _storageStats.value = repository.getStorageStats()
        }
    }

    fun togglePin(note: Note) {
        if (note.isArchived || note.isDeleted) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.togglePin(note)
            _storageStats.value = repository.getStorageStats()
        }
    }

    fun reorderNotes(orderedIds: List<String>, isArchive: Boolean = false, isHidden: Boolean = false) {
        if (orderedIds.isEmpty()) return
        val sourceList = when {
            isHidden -> allHiddenNotes.value
            isArchive -> allArchivedNotes.value
            else -> allActiveNotes.value
        }
        val byId = sourceList.associateBy { it.id }

        // Pinned notes reorder among pinned notes; unpinned notes reorder among unpinned notes
        val pinnedOrderedIds = orderedIds.filter { id ->
            val note = byId[id]
            note != null && note.isPinned
        }
        val unpinnedOrderedIds = orderedIds.filter { id ->
            val note = byId[id]
            note != null && !note.isPinned
        }

        val visiblePinnedSet = pinnedOrderedIds.toSet()
        val visibleUnpinnedSet = unpinnedOrderedIds.toSet()

        val pinnedQueue = ArrayDeque(pinnedOrderedIds.mapNotNull { byId[it] })
        val unpinnedQueue = ArrayDeque(unpinnedOrderedIds.mapNotNull { byId[it] })

        val changedSortNotes = sourceList.map { note ->
            if (note.isPinned && note.id in visiblePinnedSet && pinnedQueue.isNotEmpty()) {
                pinnedQueue.removeFirst()
            } else if (!note.isPinned && note.id in visibleUnpinnedSet && unpinnedQueue.isNotEmpty()) {
                unpinnedQueue.removeFirst()
            } else {
                note
            }
        }.mapIndexedNotNull { globalIdx, note ->
            val nextOrder = globalIdx + 1
            if (note.sortOrder != nextOrder) note.copy(sortOrder = nextOrder) else null
        }

        if (changedSortNotes.isNotEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.reorderNotes(changedSortNotes)
            }
        }
    }

    fun tagNotesBatch(
        noteIds: List<String>,
        tagsToApply: List<String>,
        isArchive: Boolean = false,
        isHidden: Boolean = false
    ) {
        val cleanTags = tagsToApply
            .map { it.trim().removePrefix("#").trim() }
            .filter { it.isNotBlank() && !it.equals("All", ignoreCase = true) }
            .distinctBy { it.lowercase() }
        if (noteIds.isEmpty() || cleanTags.isEmpty()) return

        // Register all applied tags into the isolated tag list for this space
        if (isHidden) {
            val currentTags = _hiddenUserTags.value.toMutableList()
            var tagsChanged = false
            cleanTags.forEach { tag ->
                if (currentTags.none { it.equals(tag, ignoreCase = true) }) {
                    currentTags.add(tag)
                    tagsChanged = true
                }
            }
            if (tagsChanged) {
                persistHiddenUserTags(currentTags)
            }
        } else {
            val currentTags = _userTags.value.toMutableList()
            var tagsChanged = false
            cleanTags.forEach { tag ->
                if (currentTags.none { it.equals(tag, ignoreCase = true) }) {
                    currentTags.add(tag)
                    tagsChanged = true
                }
            }
            if (tagsChanged) {
                persistUserTags(currentTags)
            }
        }

        val sourceList = when {
            isHidden -> allHiddenNotes.value
            isArchive -> allArchivedNotes.value
            else -> allActiveNotes.value
        }
        val idSet = noteIds.toSet()
        val updatedNotes = sourceList.filter { it.id in idSet }.map { note ->
            val combinedTags = (note.tags + cleanTags)
                .map { it.trim().removePrefix("#").trim() }
                .filter { it.isNotBlank() }
                .distinctBy { it.lowercase() }
            note.copy(
                tags = combinedTags,
                category = combinedTags.firstOrNull() ?: note.category
            )
        }

        if (updatedNotes.isNotEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.saveNotesBatch(updatedNotes)
                _storageStats.value = repository.getStorageStats()
            }
        }
    }

    fun toggleChecklistItem(noteId: String, itemId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.toggleChecklistItem(noteId, itemId)
            _storageStats.value = repository.getStorageStats()
        }
    }

    private fun reconcileTagsOnArchive(archivedIds: Set<String>) {
        if (archivedIds.isEmpty()) return
        val activePool = allActiveNotes.value
        val archivingNotes = activePool.filter { it.id in archivedIds }
        val movedTags = archivingNotes
            .flatMap { n ->
                val catList = if (n.category.isNotBlank() && !n.category.equals("General", ignoreCase = true)) {
                    listOf(n.category)
                } else emptyList()
                n.tags + catList
            }
            .map { it.trim().removePrefix("#").trim() }
            .filter { it.isNotBlank() && !it.equals("All", ignoreCase = true) }
            .distinctBy { it.lowercase() }
        if (movedTags.isEmpty()) return

        val remainingActiveLowers = activePool
            .filter { it.id !in archivedIds }
            .flatMap { n ->
                val catList = if (n.category.isNotBlank() && !n.category.equals("General", ignoreCase = true)) {
                    listOf(n.category)
                } else emptyList()
                n.tags + catList
            }
            .map { it.trim().removePrefix("#").trim().lowercase() }
            .toSet()

        val movedLowers = movedTags.map { it.lowercase() }.toSet()
        val updatedRegularTags = _userTags.value.filter { tag ->
            val lower = tag.trim().removePrefix("#").trim().lowercase()
            lower !in movedLowers || lower in remainingActiveLowers
        }
        persistUserTags(updatedRegularTags)
        if (_selectedCategory.value != "All" &&
            updatedRegularTags.none { it.equals(_selectedCategory.value, ignoreCase = true) }
        ) {
            _selectedCategory.value = "All"
        }
    }

    private fun reconcileTagsOnUnarchive(restoredIds: Set<String>) {
        if (restoredIds.isEmpty()) return
        val archivedPool = allArchivedNotes.value
        val restoringNotes = archivedPool.filter { it.id in restoredIds }
        val movedTags = restoringNotes
            .flatMap { n ->
                val catList = if (n.category.isNotBlank() && !n.category.equals("General", ignoreCase = true)) {
                    listOf(n.category)
                } else emptyList()
                n.tags + catList
            }
            .map { it.trim().removePrefix("#").trim() }
            .filter { it.isNotBlank() && !it.equals("All", ignoreCase = true) }
            .distinctBy { it.lowercase() }
        if (movedTags.isEmpty()) return

        val updatedRegularTags = _userTags.value.toMutableList()
        var changed = false
        movedTags.forEach { tag ->
            if (updatedRegularTags.none { it.equals(tag, ignoreCase = true) }) {
                updatedRegularTags.add(tag)
                changed = true
            }
        }
        if (changed) {
            persistUserTags(updatedRegularTags)
        }
    }

    fun archiveNote(id: String) {
        val snapshot = allActiveNotes.value.filter { it.id == id }
        val prevTags = _userTags.value
        val prevCategory = _selectedCategory.value
        if (snapshot.isNotEmpty()) {
            pushUndoAction(UndoActionKind.ARCHIVE, snapshot, prevTags, prevCategory)
        }
        reconcileTagsOnArchive(setOf(id))
        viewModelScope.launch(Dispatchers.IO) {
            repository.archiveNote(id)
            ReminderScheduler.cancel(getApplication(), id)
            _storageStats.value = repository.getStorageStats()
        }
    }

    fun archiveNotesBatch(ids: List<String>) {
        if (ids.isEmpty()) return
        val idSet = ids.toSet()
        val snapshot = allActiveNotes.value.filter { it.id in idSet }
        val prevTags = _userTags.value
        val prevCategory = _selectedCategory.value
        if (snapshot.isNotEmpty()) {
            pushUndoAction(UndoActionKind.ARCHIVE, snapshot, prevTags, prevCategory)
        }
        reconcileTagsOnArchive(idSet)
        viewModelScope.launch(Dispatchers.IO) {
            repository.archiveNotesBatch(ids)
            ids.forEach { ReminderScheduler.cancel(getApplication(), it) }
            _storageStats.value = repository.getStorageStats()
        }
    }

    fun unarchiveNote(id: String) {
        reconcileTagsOnUnarchive(setOf(id))
        viewModelScope.launch(Dispatchers.IO) {
            repository.unarchiveNote(id)
            allArchivedNotes.value.firstOrNull { it.id == id }?.let {
                ReminderScheduler.schedule(getApplication(), it.copy(isArchived = false))
            }
            _storageStats.value = repository.getStorageStats()
        }
    }

    fun unarchiveNotesBatch(ids: List<String>) {
        if (ids.isEmpty()) return
        reconcileTagsOnUnarchive(ids.toSet())
        viewModelScope.launch(Dispatchers.IO) {
            repository.unarchiveNotesBatch(ids)
            _storageStats.value = repository.getStorageStats()
        }
    }

    fun setNotesCardColorBatch(ids: List<String>, cardColor: String) {
        if (ids.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.setNotesCardColorBatch(ids, cardColor)
            NoteShowcaseWidgetProvider.refreshAllWidgets(getApplication())
        }
    }

    private fun reconcileTagsOnHide(hiddenIds: Set<String>) {
        if (hiddenIds.isEmpty()) return
        val activePool = allActiveNotes.value
        val hidingNotes = activePool.filter { it.id in hiddenIds }
        val movedTags = hidingNotes
            .flatMap { n ->
                val catList = if (n.category.isNotBlank() && !n.category.equals("General", ignoreCase = true)) {
                    listOf(n.category)
                } else emptyList()
                n.tags + catList
            }
            .map { it.trim().removePrefix("#").trim() }
            .filter { it.isNotBlank() && !it.equals("All", ignoreCase = true) }
            .distinctBy { it.lowercase() }
        if (movedTags.isEmpty()) return

        val remainingRegularLowers = (activePool + allArchivedNotes.value)
            .filter { it.id !in hiddenIds }
            .flatMap { n ->
                val catList = if (n.category.isNotBlank() && !n.category.equals("General", ignoreCase = true)) {
                    listOf(n.category)
                } else emptyList()
                n.tags + catList
            }
            .map { it.trim().removePrefix("#").trim().lowercase() }
            .toSet()

        val movedLowers = movedTags.map { it.lowercase() }.toSet()
        val updatedRegularTags = _userTags.value.filter { tag ->
            val lower = tag.trim().removePrefix("#").trim().lowercase()
            lower !in movedLowers || lower in remainingRegularLowers
        }
        persistUserTags(updatedRegularTags)
        if (_selectedCategory.value != "All" &&
            updatedRegularTags.none { it.equals(_selectedCategory.value, ignoreCase = true) }
        ) {
            _selectedCategory.value = "All"
        }

        val updatedHiddenTags = _hiddenUserTags.value.toMutableList()
        movedTags.forEach { tag ->
            if (updatedHiddenTags.none { it.equals(tag, ignoreCase = true) }) {
                updatedHiddenTags.add(tag)
            }
        }
        persistHiddenUserTags(updatedHiddenTags)
    }

    private fun reconcileTagsOnUnhide(restoredIds: Set<String>) {
        if (restoredIds.isEmpty()) return
        val hiddenPool = allHiddenNotes.value
        val restoringNotes = hiddenPool.filter { it.id in restoredIds }
        val movedTags = restoringNotes
            .flatMap { n ->
                val catList = if (n.category.isNotBlank() && !n.category.equals("General", ignoreCase = true)) {
                    listOf(n.category)
                } else emptyList()
                n.tags + catList
            }
            .map { it.trim().removePrefix("#").trim() }
            .filter { it.isNotBlank() && !it.equals("All", ignoreCase = true) }
            .distinctBy { it.lowercase() }
        if (movedTags.isEmpty()) return

        val remainingHiddenLowers = hiddenPool
            .filter { it.id !in restoredIds }
            .flatMap { n ->
                val catList = if (n.category.isNotBlank() && !n.category.equals("General", ignoreCase = true)) {
                    listOf(n.category)
                } else emptyList()
                n.tags + catList
            }
            .map { it.trim().removePrefix("#").trim().lowercase() }
            .toSet()

        val movedLowers = movedTags.map { it.lowercase() }.toSet()
        val updatedHiddenTags = _hiddenUserTags.value.filter { tag ->
            val lower = tag.trim().removePrefix("#").trim().lowercase()
            lower !in movedLowers || lower in remainingHiddenLowers
        }
        persistHiddenUserTags(updatedHiddenTags)
        if (_selectedHiddenCategory.value != "All" &&
            _selectedHiddenCategory.value.trim().lowercase() in movedLowers &&
            _selectedHiddenCategory.value.trim().lowercase() !in remainingHiddenLowers
        ) {
            _selectedHiddenCategory.value = "All"
        }

        val updatedRegularTags = _userTags.value.toMutableList()
        movedTags.forEach { tag ->
            if (updatedRegularTags.none { it.equals(tag, ignoreCase = true) }) {
                updatedRegularTags.add(tag)
            }
        }
        persistUserTags(updatedRegularTags)
    }

    fun hideNote(id: String) {
        reconcileTagsOnHide(setOf(id))
        viewModelScope.launch(Dispatchers.IO) {
            repository.hideNote(id)
            ReminderScheduler.cancel(getApplication(), id)
            _storageStats.value = repository.getStorageStats()
        }
    }

    fun hideNotesBatch(ids: List<String>) {
        if (ids.isEmpty()) return
        reconcileTagsOnHide(ids.toSet())
        viewModelScope.launch(Dispatchers.IO) {
            repository.hideNotesBatch(ids)
            ids.forEach { ReminderScheduler.cancel(getApplication(), it) }
            _storageStats.value = repository.getStorageStats()
        }
    }

    fun unhideNote(id: String) {
        reconcileTagsOnUnhide(setOf(id))
        viewModelScope.launch(Dispatchers.IO) {
            repository.unhideNote(id)
            _storageStats.value = repository.getStorageStats()
        }
    }

    fun unhideNotesBatch(ids: List<String>) {
        if (ids.isEmpty()) return
        reconcileTagsOnUnhide(ids.toSet())
        viewModelScope.launch(Dispatchers.IO) {
            repository.unhideNotesBatch(ids)
            _storageStats.value = repository.getStorageStats()
        }
    }

    fun moveToTrash(id: String) {
        val snapshot = (allActiveNotes.value + allArchivedNotes.value + allHiddenNotes.value)
            .filter { it.id == id && !it.isDeleted }
        if (snapshot.isNotEmpty()) {
            pushUndoAction(UndoActionKind.TRASH, snapshot, _userTags.value, _selectedCategory.value)
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.moveToTrash(id)
            ReminderScheduler.cancel(getApplication(), id)
            NoteShowcaseWidgetProvider.refreshAllWidgets(getApplication())
            _storageStats.value = repository.getStorageStats()
        }
    }

    fun moveToTrashBatch(ids: List<String>) {
        if (ids.isEmpty()) return
        val idSet = ids.toSet()
        val snapshot = (allActiveNotes.value + allArchivedNotes.value + allHiddenNotes.value)
            .filter { it.id in idSet && !it.isDeleted }
        if (snapshot.isNotEmpty()) {
            pushUndoAction(UndoActionKind.TRASH, snapshot, _userTags.value, _selectedCategory.value)
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.moveToTrashBatch(ids)
            NoteShowcaseWidgetProvider.refreshAllWidgets(getApplication())
            _storageStats.value = repository.getStorageStats()
        }
    }

    suspend fun exportBackupJson(passphrase: String): Pair<String, Boolean> =
        withContext(Dispatchers.IO) {
            val allNotesSnapshot = repository.getAllNotesDecryptedSnapshot()
            val inkSnapshot = repository.getAllInkSnapshot()
            val payload = BackupPayload(
                notes = allNotesSnapshot,
                customCategories = _userTags.value,
                hiddenCategories = _hiddenUserTags.value,
                inkData = inkSnapshot
            )
            BackupManager.exportBackupToJson(payload, passphrase)
        }

    fun importBackupPayload(
        payload: BackupPayload,
        mode: BackupImportMode,
        onComplete: (String) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val existingNotes = repository.getAllNotesDecryptedSnapshot()
            val mergeResult = BackupManager.mergeNotes(existingNotes, payload.notes, mode)
            val nextRegularTags = BackupManager.mergeTags(_userTags.value, payload.customCategories, mode)
            val nextHiddenTags = BackupManager.mergeTags(_hiddenUserTags.value, payload.hiddenCategories, mode)

            val existingInk = if (mode == BackupImportMode.REPLACE) {
                com.aurora.notes.util.BackupInkData()
            } else {
                repository.getAllInkSnapshot()
            }
            val combinedPages = (existingInk.pages + payload.inkData.pages).distinctBy { it.id }
            val combinedStrokes = (existingInk.strokes + payload.inkData.strokes).distinctBy { it.id }

            repository.importBackupNotesAndInk(
                notes = mergeResult.notes,
                inkData = com.aurora.notes.util.BackupInkData(
                    pages = combinedPages,
                    strokes = combinedStrokes
                ),
                mode = mode
            )
            val stats = repository.getStorageStats()

            withContext(Dispatchers.Main) {
                persistUserTags(nextRegularTags)
                persistHiddenUserTags(nextHiddenTags)
                _storageStats.value = stats
                if (mode == BackupImportMode.REPLACE) {
                    _selectedCategory.value = "All"
                    _selectedArchiveCategory.value = "All"
                    _selectedHiddenCategory.value = "All"
                    dismissPendingUndo()
                    onComplete(
                        "Replaced with ${mergeResult.addedCount} ${if (mergeResult.addedCount == 1) "note" else "notes"} from backup."
                    )
                } else {
                    onComplete(
                        "Merged backup: ${mergeResult.addedCount} added, ${mergeResult.updatedCount} updated, ${mergeResult.keptExistingCount} kept."
                    )
                }
            }
        }
    }

    fun restoreFromTrash(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.restoreFromTrash(id)
            NoteShowcaseWidgetProvider.refreshAllWidgets(getApplication())
            _storageStats.value = repository.getStorageStats()
        }
    }

    fun deletePermanently(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deletePermanently(id)
            ReminderScheduler.cancel(getApplication(), id)
            NoteShowcaseWidgetProvider.refreshAllWidgets(getApplication())
            _storageStats.value = repository.getStorageStats()
        }
    }

    fun emptyTrash() {
        val trashedIds = allTrashedNotes.value.map { it.id }
        viewModelScope.launch(Dispatchers.IO) {
            repository.emptyTrash()
            trashedIds.forEach { ReminderScheduler.cancel(getApplication(), it) }
            NoteShowcaseWidgetProvider.refreshAllWidgets(getApplication())
            _storageStats.value = repository.getStorageStats()
        }
    }

    fun setThemeMode(mode: String) {
        val normalized = when (mode.lowercase()) {
            "light", "dark", "system" -> mode.lowercase()
            else -> "system"
        }
        prefs.edit().putString(KEY_THEME_MODE, normalized).apply()
        _themeMode.value = normalized
        viewModelScope.launch(Dispatchers.IO) {
            NoteShowcaseWidgetProvider.refreshAllWidgets(getApplication())
        }
    }

    fun setFollowSystemColors(enabled: Boolean) {
        val next = isDynamicColorsSupported && enabled
        prefs.edit().putBoolean(KEY_FOLLOW_SYSTEM_COLORS, next).apply()
        _followSystemColors.value = next
    }

    fun setHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, enabled).apply()
        _isHapticsEnabled.value = enabled
    }

    fun setPerformanceModeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PERFORMANCE_MODE, enabled).apply()
        _isPerformanceModeEnabled.value = enabled
    }

    fun setDatabaseEncryptionEnabled(@Suppress("UNUSED_PARAMETER") enabled: Boolean) {
        // Encryption is permanently enabled by default and cannot be disabled
        prefs.edit().putBoolean(KEY_DB_ENCRYPTION_ENABLED, true).apply()
        _isDbEncryptionEnabled.value = true
    }

    fun cleanUpOrphanedFiles(onComplete: (StorageCleanupReport) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val report = repository.cleanupOrphanedStorageFiles()
            val stats = repository.getStorageStats()
            _storageStats.value = stats
            _lastCleanupSummary.value =
                "Cleaned ${report.orphanedFilesRemoved} orphaned file(s) & ${report.tempFilesRemoved} temp file(s) (${report.bytesFreed} bytes freed)"
            withContext(Dispatchers.Main) {
                onComplete(report)
            }
        }
    }

    fun wipeAllData() {
        persistUserTags(emptyList())
        persistHiddenUserTags(emptyList())
        _selectedCategory.value = "All"
        _selectedArchiveCategory.value = "All"
        _selectedHiddenCategory.value = "All"
        _hiddenSearchQuery.value = ""
        _isHiddenSpaceUnlocked.value = false
        viewModelScope.launch(Dispatchers.IO) {
            repository.wipeAllNotes()
            _storageStats.value = repository.getStorageStats()
            _lastCleanupSummary.value = "Wiped all notes and cleaned private external storage"
        }
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_LOCK, enabled).apply()
        _isBiometricEnabled.value = enabled
        if (!enabled) {
            _isAppLocked.value = false
        }
    }

    fun unlockApp() {
        _isAppLocked.value = false
        val queued = pendingLaunchAction
        pendingLaunchAction = null
        when (queued) {
            is PendingLaunchAction.CreateNote -> executeCreateNoteFromShortcut()
            is PendingLaunchAction.CreateChecklistNote -> executeCreateChecklistNoteFromShortcut()
            is PendingLaunchAction.CreateHandwritingNote -> executeCreateHandwritingNoteFromShortcut()
            is PendingLaunchAction.OpenNoteById -> executeOpenNoteById(queued.noteId)
            is PendingLaunchAction.OpenMarkdownUri -> importAndOpenMarkdownUri(queued.uri, queued.onResult)
            null -> Unit
        }
    }

    fun deleteTagAndDetachFromNotes(tagToDelete: String) {
        val updatedUserTags = _userTags.value.filterNot { it.equals(tagToDelete, ignoreCase = true) }
        persistUserTags(updatedUserTags)

        if (_selectedCategory.value.equals(tagToDelete, ignoreCase = true)) {
            _selectedCategory.value = "All"
        }
        if (_selectedArchiveCategory.value.equals(tagToDelete, ignoreCase = true)) {
            _selectedArchiveCategory.value = "All"
        }

        viewModelScope.launch {
            val activeNotes = allActiveNotes.value
            activeNotes.forEach { note ->
                val hasTag = note.tags.any { it.equals(tagToDelete, ignoreCase = true) }
                val hasCat = note.category.equals(tagToDelete, ignoreCase = true)
                if (hasTag || hasCat) {
                    val updatedTags = note.tags.filterNot { it.equals(tagToDelete, ignoreCase = true) }
                    val updatedCat = if (hasCat) (updatedTags.firstOrNull() ?: "") else note.category
                    repository.saveNote(
                        note.copy(
                            tags = updatedTags,
                            category = updatedCat
                        )
                    )
                }
            }
        }
    }

    fun deleteHiddenTagAndDetach(tagToDelete: String) {
        val updatedHiddenTags = _hiddenUserTags.value.filterNot { it.equals(tagToDelete, ignoreCase = true) }
        persistHiddenUserTags(updatedHiddenTags)

        if (_selectedHiddenCategory.value.equals(tagToDelete, ignoreCase = true)) {
            _selectedHiddenCategory.value = "All"
        }

        viewModelScope.launch {
            val hiddenNotes = allHiddenNotes.value
            hiddenNotes.forEach { note ->
                val hasTag = note.tags.any { it.equals(tagToDelete, ignoreCase = true) }
                val hasCat = note.category.equals(tagToDelete, ignoreCase = true)
                if (hasTag || hasCat) {
                    val updatedTags = note.tags.filterNot { it.equals(tagToDelete, ignoreCase = true) }
                    val updatedCat = if (hasCat) (updatedTags.firstOrNull() ?: "") else note.category
                    repository.saveNote(
                        note.copy(
                            tags = updatedTags,
                            category = updatedCat
                        )
                    )
                }
            }
        }
    }
}
