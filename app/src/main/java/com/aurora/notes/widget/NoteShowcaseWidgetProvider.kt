package com.aurora.notes.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.aurora.notes.MainActivity
import com.aurora.notes.R
import com.aurora.notes.data.AuroraDatabase
import com.aurora.notes.model.Note
import com.aurora.notes.model.NoteType
import com.aurora.notes.ui.theme.NoteCardColor
import com.aurora.notes.util.PrivateStorageManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Resizable zero-polling Note Showcase home-screen widget.
 * Displays a user-selected note while strictly preserving its chosen NoteCardColor,
 * adapting text density, padding, and footer cleanly to any launcher resize dimension.
 */
class NoteShowcaseWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                for (appWidgetId in appWidgetIds) {
                    updateWidgetNow(
                        context = context,
                        appWidgetManager = appWidgetManager,
                        appWidgetId = appWidgetId,
                        options = appWidgetManager.getAppWidgetOptions(appWidgetId)
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateWidgetNow(context, appWidgetManager, appWidgetId, newOptions)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        for (appWidgetId in appWidgetIds) {
            prefs.remove(noteKey(appWidgetId))
        }
        prefs.apply()
    }

    companion object {
        private const val PREFS_NAME = "aurora_note_widgets"
        private const val APP_PREFS_NAME = "aurora_notes_preferences"
        private const val KEY_THEME_MODE = "key_theme_mode_v1"
        private val HTML_TAG_REGEX = Regex("<[^>]*>")
        private val MULTI_BLANK_LINE_REGEX = Regex("\\n{3,}")

        private fun noteKey(appWidgetId: Int): String = "widget_$appWidgetId"

        fun saveWidgetNoteId(context: Context, appWidgetId: Int, noteId: String) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(noteKey(appWidgetId), noteId)
                .apply()
        }

        fun getWidgetNoteId(context: Context, appWidgetId: Int): String? {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(noteKey(appWidgetId), null)
        }

        suspend fun refreshAllWidgets(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(ComponentName(appContext, NoteShowcaseWidgetProvider::class.java))
            if (ids.isEmpty()) return
            for (appWidgetId in ids) {
                updateWidgetNow(
                    context = appContext,
                    appWidgetManager = manager,
                    appWidgetId = appWidgetId,
                    options = manager.getAppWidgetOptions(appWidgetId)
                )
            }
        }

        suspend fun updateSingleWidgetAsync(context: Context, appWidgetId: Int) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            updateWidgetNow(
                context = appContext,
                appWidgetManager = manager,
                appWidgetId = appWidgetId,
                options = manager.getAppWidgetOptions(appWidgetId)
            )
        }

        private suspend fun updateWidgetNow(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            options: Bundle?
        ) {
            val noteId = getWidgetNoteId(context, appWidgetId)
            val note: Note? = if (!noteId.isNullOrBlank()) {
                try {
                    val dao = AuroraDatabase.getDatabase(context.applicationContext).noteDao()
                    val raw = dao.getNoteById(noteId)
                    raw?.let { PrivateStorageManager.decryptNoteFromRoom(it) }
                        ?.takeIf { !it.isDeleted && !it.isHidden }
                } catch (_: Exception) {
                    null
                }
            } else {
                null
            }

            val isDark = resolveIsDarkTheme(context)
            val widthDp = (options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160) ?: 160).coerceIn(100, 520)
            val heightDp = (options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 140) ?: 140).coerceIn(64, 520)

            val isCompactHeight = heightDp < 130
            val isLarge = heightDp >= 210 || (widthDp >= 260 && heightDp >= 170)
            val paddingDp = when {
                isCompactHeight -> 11
                isLarge -> 16
                else -> 13
            }
            val density = context.resources.displayMetrics.density
            val padPx = (paddingDp * density).toInt()

            val views = RemoteViews(context.packageName, R.layout.widget_note_showcase)
            views.setViewPadding(R.id.widget_showcase_content, padPx, padPx, padPx, (padPx * 0.85f).toInt())

            val cardToken = NoteCardColor.fromId(note?.cardColor)
            val bgArgb = cardToken.cardSurface(isDark).toArgb()
            val borderArgb = cardToken.cardBorder(isDark).toArgb()
            val titleColor = if (isDark) 0xFFF7EEFC.toInt() else 0xFF1E1A24.toInt()
            val bodyColor = if (isDark) 0xFFD0C7DE.toInt() else 0xFF4A4258.toInt()
            val footerColor = if (isDark) 0xFFA39BAC.toInt() else 0xFF797487.toInt()

            val bgBitmap = buildCardBackgroundBitmap(
                widthDp = widthDp,
                heightDp = heightDp,
                fillArgb = bgArgb,
                borderArgb = borderArgb,
                density = density
            )
            views.setImageViewBitmap(R.id.widget_showcase_bg, bgBitmap)

            views.setTextColor(R.id.widget_note_title, titleColor)
            views.setTextColor(R.id.widget_note_body, bodyColor)
            views.setTextColor(R.id.widget_note_footer, footerColor)

            val titleSp = when {
                isCompactHeight -> 13f
                isLarge -> 16f
                else -> 14.5f
            }
            val bodySp = when {
                isCompactHeight -> 11f
                isLarge -> 13f
                else -> 12f
            }
            val titleMaxLines = if (isCompactHeight) 1 else 2
            val bodyMaxLines = when {
                heightDp < 100 -> 2
                heightDp < 140 -> 3
                heightDp < 185 -> 5
                heightDp < 245 -> 8
                else -> 14
            }

            views.setTextViewTextSize(R.id.widget_note_title, TypedValue.COMPLEX_UNIT_SP, titleSp)
            views.setTextViewTextSize(R.id.widget_note_body, TypedValue.COMPLEX_UNIT_SP, bodySp)
            views.setInt(R.id.widget_note_title, "setMaxLines", titleMaxLines)
            views.setInt(R.id.widget_note_body, "setMaxLines", bodyMaxLines)

            if (note != null) {
                val displayTitle = note.title.trim().ifEmpty {
                    if (note.noteType == NoteType.HANDWRITING) "Handwritten note" else "Untitled note"
                }
                val preview = formatNotePreview(note)
                views.setTextViewText(R.id.widget_note_title, displayTitle)
                if (preview.isNotEmpty()) {
                    views.setTextViewText(R.id.widget_note_body, preview)
                    views.setViewVisibility(R.id.widget_note_body, View.VISIBLE)
                } else {
                    views.setViewVisibility(R.id.widget_note_body, View.GONE)
                }

                if (isCompactHeight) {
                    views.setViewVisibility(R.id.widget_note_footer, View.GONE)
                } else {
                    val dateLabel = SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(note.updatedAt))
                    val doneCount = note.checklist.count { it.completed }
                    val footerText = if (note.checklist.isNotEmpty()) {
                        "$doneCount/${note.checklist.size} tasks • $dateLabel"
                    } else if (note.tags.isNotEmpty()) {
                        "#${note.tags.first()} • $dateLabel"
                    } else {
                        dateLabel
                    }
                    views.setTextViewText(R.id.widget_note_footer, footerText)
                    views.setViewVisibility(R.id.widget_note_footer, View.VISIBLE)
                }

                val openIntent = Intent(context, MainActivity::class.java).apply {
                    action = MainActivity.ACTION_OPEN_NOTE
                    putExtra(MainActivity.EXTRA_NOTE_ID, note.id)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    2000 + appWidgetId,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_showcase_root, pendingIntent)
            } else {
                views.setTextViewText(
                    R.id.widget_note_title,
                    context.getString(R.string.widget_note_showcase_empty_title)
                )
                views.setTextViewText(
                    R.id.widget_note_body,
                    context.getString(R.string.widget_note_showcase_empty_body)
                )
                views.setViewVisibility(R.id.widget_note_body, View.VISIBLE)
                views.setViewVisibility(R.id.widget_note_footer, View.GONE)

                val configIntent = Intent(context, NoteWidgetConfigActivity::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    3000 + appWidgetId,
                    configIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_showcase_root, pendingIntent)
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun resolveIsDarkTheme(context: Context): Boolean {
            val prefs = context.getSharedPreferences(APP_PREFS_NAME, Context.MODE_PRIVATE)
            return when (prefs.getString(KEY_THEME_MODE, "system")?.lowercase()) {
                "dark" -> true
                "light" -> false
                else -> {
                    val nightMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                    nightMode == Configuration.UI_MODE_NIGHT_YES
                }
            }
        }

        private fun formatNotePreview(note: Note): String {
            val plainContent = note.content
                .replace("<br>", "\n", ignoreCase = true)
                .replace("<br/>", "\n", ignoreCase = true)
                .replace("<br />", "\n", ignoreCase = true)
                .replace("</p>", "\n", ignoreCase = true)
                .replace("</div>", "\n", ignoreCase = true)
                .replace(HTML_TAG_REGEX, "")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace(MULTI_BLANK_LINE_REGEX, "\n\n")
                .trim()

            val checklistLines = note.checklist
                .filter { it.text.isNotBlank() }
                .take(10)
                .joinToString("\n") { item ->
                    val marker = if (item.completed) "☑" else "☐"
                    "$marker ${item.text.trim()}"
                }

            return when {
                plainContent.isNotEmpty() && checklistLines.isNotEmpty() -> "$plainContent\n$checklistLines"
                plainContent.isNotEmpty() -> plainContent
                checklistLines.isNotEmpty() -> checklistLines
                note.noteType == NoteType.HANDWRITING -> "Handwritten note • Tap to view"
                else -> ""
            }
        }

        private fun buildCardBackgroundBitmap(
            widthDp: Int,
            heightDp: Int,
            fillArgb: Int,
            borderArgb: Int,
            density: Float
        ): Bitmap {
            val targetScale = (density).coerceIn(1.5f, 2.5f)
            val maxDim = 640f
            var bmpW = widthDp * targetScale
            var bmpH = heightDp * targetScale
            val maxSide = maxOf(bmpW, bmpH)
            if (maxSide > maxDim) {
                val ratio = maxDim / maxSide
                bmpW *= ratio
                bmpH *= ratio
            }
            val w = bmpW.toInt().coerceAtLeast(160)
            val h = bmpH.toInt().coerceAtLeast(100)
            val effectiveScale = w.toFloat() / widthDp.toFloat()
            val radius = (20f * effectiveScale).coerceAtMost(minOf(w, h) * 0.35f)
            val stroke = (1f * effectiveScale).coerceAtLeast(1.5f)
            val inset = stroke / 2f

            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val rect = RectF(inset, inset, w - inset, h - inset)

            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = fillArgb
            }
            canvas.drawRoundRect(rect, radius, radius, fillPaint)

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                color = borderArgb
            }
            canvas.drawRoundRect(rect, radius, radius, borderPaint)
            return bitmap
        }
    }
}
