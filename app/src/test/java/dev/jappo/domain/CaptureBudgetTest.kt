package dev.jappo.domain

import java.nio.ByteBuffer
import org.junit.Assert.*
import org.junit.Test

class CaptureBudgetTest {
    @Test
    fun skipsBackgroundBusyConsultationAndSevereHeat() {
        assertTrue(CaptureBudget.automaticAllowed(true, false, false, 0))
        assertFalse(CaptureBudget.automaticAllowed(false, false, false, 0))
        assertFalse(CaptureBudget.automaticAllowed(true, true, false, 0))
        assertFalse(CaptureBudget.automaticAllowed(true, false, true, 0))
        assertFalse(CaptureBudget.automaticAllowed(true, false, false, 3))
    }

    @Test
    fun moderateHeatReducesSamplingRate() {
        assertEquals(1500L, CaptureBudget.interval(0))
        assertEquals(5000L, CaptureBudget.interval(2))
    }

    @Test
    fun boundsImportedImagePixelsWithoutUpscaling() {
        assertEquals(1, imageSampleSize(1920, 1080))
        assertEquals(2, imageSampleSize(4096, 4096))
        val sample = imageSampleSize(20000, 12000)
        assertTrue(20000L / sample * (12000L / sample) <= 4_194_304)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnknownImageDimensions() {
        imageSampleSize(-1, 1)
    }

    @Test
    fun readsRgbWithoutMovingBufferPositionAndIgnoresPadding() {
        val frame = ByteBuffer.allocate(24)
        frame.put(0, 10)
        frame.put(1, 20)
        frame.put(2, 30)
        frame.put(12, 40)
        frame.put(13, 50)
        frame.put(14, 60)
        frame.position(7)
        val sample = sampleFrameRgb(frame, 1, 2, 12, 4, 1)
        assertArrayEquals(intArrayOf(40, 50, 60), sample.take(3).toIntArray())
        assertEquals(7, frame.position())
        assertEquals(1536, sample.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsTruncatedFrame() {
        sampleFrameRgb(ByteBuffer.allocate(1), 1, 1, 4, 4, 0)
    }

    @Test
    fun detectsChangesInColorNotOnlyBrightness() {
        val red = ByteBuffer.wrap(byteArrayOf(-1, 0, 0, -1))
        val green = ByteBuffer.wrap(byteArrayOf(0, -1, 0, -1))
        val a = sampleFrameRgb(red, 1, 1, 4, 4, 0)
        val b = sampleFrameRgb(green, 1, 1, 4, 4, 0)
        val gate = StabilityGate()
        repeat(3) { gate.accept(a) }
        assertFalse(gate.accept(b))
        assertFalse(gate.accept(b))
        assertTrue(gate.accept(b))
    }
}
