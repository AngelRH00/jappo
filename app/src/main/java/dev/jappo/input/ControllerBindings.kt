package dev.jappo.input

import android.view.KeyEvent
import dev.jappo.domain.ReaderAction

class ControllerBindings(private val keys: Map<Int, ReaderAction> = defaults) {
    fun action(keyCode: Int): ReaderAction? = keys[keyCode]

    companion object {
        val defaults =
            mapOf(
                KeyEvent.KEYCODE_BUTTON_R1 to ReaderAction.CAPTURE,
                KeyEvent.KEYCODE_DPAD_UP to ReaderAction.PREVIOUS,
                KeyEvent.KEYCODE_DPAD_LEFT to ReaderAction.PREVIOUS,
                KeyEvent.KEYCODE_DPAD_DOWN to ReaderAction.NEXT,
                KeyEvent.KEYCODE_DPAD_RIGHT to ReaderAction.NEXT,
                KeyEvent.KEYCODE_BUTTON_A to ReaderAction.CONFIRM,
                KeyEvent.KEYCODE_BUTTON_B to ReaderAction.BACK,
                KeyEvent.KEYCODE_BUTTON_L1 to ReaderAction.TOGGLE_HIGHLIGHTS,
                KeyEvent.KEYCODE_BUTTON_START to ReaderAction.MEDIA_PLAY_PAUSE,
            )
    }
}
