package com.aurora.notes.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.aurora.notes.MainActivity
import com.aurora.notes.R

/**
 * Zero-polling home-screen quick-capture widget for Aurora Notes.
 * Launches directly into a new text note, checklist note, or handwritten note with zero background battery draw.
 */
class QuickNoteWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_quick_capture)

            views.setOnClickPendingIntent(
                R.id.widget_btn_new_note,
                buildLaunchPendingIntent(context, MainActivity.ACTION_CREATE_NOTE, 1001)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_checklist,
                buildLaunchPendingIntent(context, MainActivity.ACTION_CREATE_CHECKLIST_NOTE, 1002)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_handwriting,
                buildLaunchPendingIntent(context, MainActivity.ACTION_CREATE_HANDWRITING_NOTE, 1003)
            )

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    private fun buildLaunchPendingIntent(
        context: Context,
        action: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            this.action = action
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
