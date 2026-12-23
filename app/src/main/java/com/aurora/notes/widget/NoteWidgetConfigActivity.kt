package com.aurora.notes.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.notes.data.AuroraDatabase
import com.aurora.notes.model.Note
import com.aurora.notes.model.NoteType
import com.aurora.notes.ui.theme.AuroraTheme
import com.aurora.notes.ui.theme.LocalAuroraDarkTheme
import com.aurora.notes.ui.theme.NoteCardColor
import com.aurora.notes.util.PrivateStorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Configuration screen launched when placing or reconfiguring a Note Showcase home-screen widget.
 * Lets the user pick which note to display while preserving its card color.
 */
class NoteWidgetConfigActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val prefs = getSharedPreferences("aurora_notes_preferences", Context.MODE_PRIVATE)
        val themeMode = prefs.getString("key_theme_mode_v1", "system") ?: "system"
        val followSystemColors =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                prefs.getBoolean("key_follow_system_colors_v1", false)

        setContent {
            val systemDark = isSystemInDarkTheme()
            val useDark = when (themeMode.lowercase()) {
                "dark" -> true
                "light" -> false
                else -> systemDark
            }
            AuroraTheme(darkTheme = useDark, followSystemColors = followSystemColors) {
                NoteWidgetPickerScreen(
                    onCancel = {
                        setResult(Activity.RESULT_CANCELED)
                        finish()
                    },
                    onSelectNote = { note ->
                        NoteShowcaseWidgetProvider.saveWidgetNoteId(this@NoteWidgetConfigActivity, appWidgetId, note.id)
                        val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                        setResult(Activity.RESULT_OK, resultValue)
                        finish()
                    },
                    appWidgetId = appWidgetId
                )
            }
        }
    }
}

@Composable
private fun NoteWidgetPickerScreen(
    appWidgetId: Int,
    onCancel: () -> Unit,
    onSelectNote: (Note) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val isDark = LocalAuroraDarkTheme.current
    val scope = rememberCoroutineScope()
    var notes by remember { mutableStateOf<List<Note>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            try {
                AuroraDatabase.getDatabase(context.applicationContext)
                    .noteDao()
                    .getAllNotesSnapshot()
                    .filter { !it.isDeleted && !it.isHidden }
                    .map { PrivateStorageManager.decryptNoteFromRoom(it) }
                    .sortedWith(compareByDescending<Note> { it.isPinned }.thenByDescending { it.updatedAt })
            } catch (_: Exception) {
                emptyList()
            }
        }
        notes = loaded
        isLoading = false
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Choose Note for Widget",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Resize anytime on your home screen",
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onCancel, enabled = !isSaving) {
                    Text("Cancel")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            when {
                isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                notes.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No notes yet. Create a note in Aurora Notes first.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 14.sp
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(notes, key = { it.id }) { note ->
                            val cardToken = NoteCardColor.fromId(note.cardColor)
                            val previewText = remember(note.id, note.content, note.checklist, note.noteType) {
                                val stripped = note.content
                                    .replace(Regex("<[^>]*>"), " ")
                                    .replace(Regex("\\s+"), " ")
                                    .trim()
                                when {
                                    stripped.isNotEmpty() -> stripped
                                    note.checklist.isNotEmpty() ->
                                        note.checklist.take(3).joinToString(" • ") { it.text.trim() }.trim()
                                    note.noteType == NoteType.HANDWRITING -> "Handwritten note"
                                    else -> ""
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = cardToken.cardSurface(isDark),
                                border = BorderStroke(1.dp, cardToken.cardBorder(isDark)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isSaving) {
                                        isSaving = true
                                        NoteShowcaseWidgetProvider.saveWidgetNoteId(context, appWidgetId, note.id)
                                        scope.launch {
                                            withContext(Dispatchers.IO) {
                                                NoteShowcaseWidgetProvider.updateSingleWidgetAsync(context, appWidgetId)
                                            }
                                            onSelectNote(note)
                                        }
                                    }
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = note.title.trim().ifEmpty {
                                            if (note.noteType == NoteType.HANDWRITING) "Handwritten note" else "Untitled note"
                                        },
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (previewText.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = previewText,
                                            fontSize = 12.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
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
