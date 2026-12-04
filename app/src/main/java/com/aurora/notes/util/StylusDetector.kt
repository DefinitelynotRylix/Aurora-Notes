package com.aurora.notes.util

import android.content.Context
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object StylusDetector {
    private val _stylusDetectedFromEvent = MutableStateFlow(false)
    val stylusDetectedFromEvent = _stylusDetectedFromEvent.asStateFlow()

    fun hasPairedStylusDevice(): Boolean {
        val ids = InputDevice.getDeviceIds()
        for (id in ids) {
            val device = InputDevice.getDevice(id) ?: continue
            val sources = device.sources
            val hasStylus = (sources and InputDevice.SOURCE_STYLUS) == InputDevice.SOURCE_STYLUS ||
                (sources and InputDevice.SOURCE_BLUETOOTH_STYLUS) == InputDevice.SOURCE_BLUETOOTH_STYLUS
            if (hasStylus) return true
        }
        return false
    }

    fun isStylusOrEraserEvent(event: MotionEvent, pointerIndex: Int = 0): Boolean {
        val toolType = event.getToolType(pointerIndex)
        return toolType == MotionEvent.TOOL_TYPE_STYLUS ||
            toolType == MotionEvent.TOOL_TYPE_ERASER
    }

    fun recordMotionEventToolType(event: MotionEvent) {
        for (i in 0 until event.pointerCount) {
            if (isStylusOrEraserEvent(event, i)) {
                if (!_stylusDetectedFromEvent.value) {
                    _stylusDetectedFromEvent.value = true
                }
                break
            }
        }
    }
}

@Composable
fun rememberStylusAvailability(): State<Boolean> {
    val context = LocalContext.current
    val seenFromEvent = StylusDetector.stylusDetectedFromEvent.collectAsState()
    val pairedState = androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(StylusDetector.hasPairedStylusDevice())
    }

    DisposableEffect(context) {
        val inputManager = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) {
                pairedState.value = StylusDetector.hasPairedStylusDevice()
            }

            override fun onInputDeviceRemoved(deviceId: Int) {
                pairedState.value = StylusDetector.hasPairedStylusDevice()
            }

            override fun onInputDeviceChanged(deviceId: Int) {
                pairedState.value = StylusDetector.hasPairedStylusDevice()
            }
        }
        inputManager?.registerInputDeviceListener(listener, Handler(Looper.getMainLooper()))
        onDispose {
            inputManager?.unregisterInputDeviceListener(listener)
        }
    }

    return androidx.compose.runtime.remember(pairedState.value, seenFromEvent.value) {
        androidx.compose.runtime.derivedStateOf {
            pairedState.value || seenFromEvent.value
        }
    }
}
