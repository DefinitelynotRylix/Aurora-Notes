package com.aurora.notes.util

import android.view.MotionEvent

object StylusDetector {
    fun isStylusOrEraserEvent(event: MotionEvent, pointerIndex: Int = 0): Boolean {
        val toolType = event.getToolType(pointerIndex)
        return toolType == MotionEvent.TOOL_TYPE_STYLUS ||
            toolType == MotionEvent.TOOL_TYPE_ERASER
    }
}
