package dev.jappo.domain

import android.view.KeyEvent
import dev.jappo.input.ControllerBindings
import org.junit.Assert.*
import org.junit.Test

class ControllerBindingsTest {
    @Test
    fun startHasMediaActionAndShouldersKeepTheirActions() {
        val bindings = ControllerBindings()
        assertEquals(ReaderAction.MEDIA_PLAY_PAUSE, bindings.action(KeyEvent.KEYCODE_BUTTON_START))
        assertEquals(ReaderAction.CAPTURE, bindings.action(KeyEvent.KEYCODE_BUTTON_R1))
        assertEquals(ReaderAction.TOGGLE_HIGHLIGHTS, bindings.action(KeyEvent.KEYCODE_BUTTON_L1))
    }

    @Test
    fun alternateBindingsDoNotChangeActionImplementations() {
        val custom = ControllerBindings(mapOf(KeyEvent.KEYCODE_BUTTON_X to ReaderAction.CAPTURE))
        assertEquals(ReaderAction.CAPTURE, custom.action(KeyEvent.KEYCODE_BUTTON_X))
        assertNull(custom.action(KeyEvent.KEYCODE_BUTTON_START))
    }
}
