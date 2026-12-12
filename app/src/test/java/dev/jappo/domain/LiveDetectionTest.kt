package dev.jappo.domain

import org.junit.Assert.*
import org.junit.Test

class LiveDetectionTest {
    private fun scan(id: Long, text: String = "猫", x: Float = 0f) =
        Scan(
            id,
            1920,
            1080,
            if (text.isEmpty()) emptyList() else listOf(TextRegion(text, Box(x, 0f, x + 80f, 30f))),
        )

    @Test
    fun newTextUpdatesImmediatelyWithoutWaitingForBackgroundStability() {
        val live = LiveDetection()
        live.update(scan(1))
        assertEquals("犬", live.update(scan(2, "犬"))!!.regions.single().text)
    }

    @Test
    fun movedTextUpdatesCoordinates() {
        val live = LiveDetection()
        live.update(scan(1))
        assertEquals(40f, live.update(scan(2, x = 40f))!!.regions.single().box.left)
    }

    @Test
    fun oneMissDoesNotEraseTextButTwoMissesDo() {
        val live = LiveDetection()
        live.update(scan(1))
        assertEquals(1L, live.update(scan(2, ""))!!.id)
        assertTrue(live.update(scan(3, ""))!!.regions.isEmpty())
    }

    @Test
    fun recognizedTextResetsConsecutiveMisses() {
        val live = LiveDetection()
        live.update(scan(1))
        live.update(scan(2, ""))
        live.update(scan(3))
        assertEquals(1L, live.update(scan(4, ""))!!.id)
        assertTrue(live.update(scan(5, ""))!!.regions.isEmpty())
    }

    @Test
    fun manualEmptyFrameHasNoStaleHighlights() {
        val live = LiveDetection()
        live.update(scan(1))
        assertTrue(live.update(scan(2, ""), manual = true)!!.regions.isEmpty())
    }

    @Test
    fun capturedSelectionRemainsValidWhenLiveChanges() {
        val live = LiveDetection()
        val touched = live.update(scan(1))!!
        live.update(scan(2, "犬"))
        assertEquals("猫", touched.regions[0].text)
        assertEquals("犬", live.current!!.regions[0].text)
    }

    @Test
    fun geometryInvalidationDropsOnlyLiveSnapshot() {
        val live = LiveDetection()
        val consultation = live.update(scan(1))!!
        live.clear()
        assertNull(live.current)
        assertEquals("猫", consultation.regions.single().text)
    }

    @Test
    fun laterSelectionRejectsAnOlderManualCaptureCompletion() {
        val revision = ConsultationRevision()
        val requested = revision.value
        revision.change()
        assertFalse(revision.accepts(requested))
        assertTrue(revision.accepts(revision.value))
    }

    @Test
    fun mediaAndCaptureDoNotRepeatButNavigationDoes() {
        assertTrue(shouldDispatch(ReaderAction.MEDIA_PLAY_PAUSE, 0))
        assertFalse(shouldDispatch(ReaderAction.MEDIA_PLAY_PAUSE, 1))
        assertFalse(shouldDispatch(ReaderAction.CAPTURE, 1))
        assertFalse(shouldDispatch(ReaderAction.TOGGLE_HIGHLIGHTS, 1))
        assertTrue(shouldDispatch(ReaderAction.NEXT, 3))
        assertTrue(shouldDispatch(ReaderAction.PREVIOUS, 3))
    }
}
