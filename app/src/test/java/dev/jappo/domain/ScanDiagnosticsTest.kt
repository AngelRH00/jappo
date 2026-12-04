package dev.jappo.domain

import org.junit.Assert.*
import org.junit.Test

class ScanDiagnosticsTest {
    @Test
    fun staticFramesSkipOcrButRefreshEventually() {
        val gate = FrameChangeGate()
        val frame = IntArray(1000) { 90 }
        assertTrue(gate.shouldRecognize(frame, "a", 0, false))
        assertFalse(gate.shouldRecognize(frame.copyOf(), "a", 1500, false))
        assertTrue(gate.shouldRecognize(frame.copyOf(), "a", 10000, false))
    }

    @Test
    fun manualAndRegionChangesAlwaysRun() {
        val gate = FrameChangeGate()
        val frame = IntArray(1000)
        gate.shouldRecognize(frame, "a", 0, false)
        assertTrue(gate.shouldRecognize(frame, "a", 1, true))
        assertTrue(gate.shouldRecognize(frame, "b", 2, false))
    }

    @Test
    fun changesTriggerImmediately() {
        val gate = FrameChangeGate()
        gate.shouldRecognize(IntArray(1000), "a", 0, false)
        assertTrue(gate.shouldRecognize(IntArray(1000) { 255 }, "a", 1500, false))
    }

    @Test
    fun countersResetAndOnlyContainSuppliedMetrics() {
        val metrics = ScanDiagnostics()
        metrics.add("frames")
        metrics.add("frames")
        metrics.set("width", 1080)
        assertTrue(metrics.report().contains("frames: 2"))
        assertTrue(metrics.report().contains("width: 1080"))
        metrics.clear()
        assertFalse(metrics.report().contains("frames:"))
    }

    @Test
    fun identicalLiveResultsRetainSnapshot() {
        val detection = LiveDetection()
        val first = Scan(1, 1080, 1920, listOf(TextRegion("test", Box(1f, 2f, 3f, 4f))))
        assertSame(first, detection.update(first))
        assertSame(first, detection.update(first.copy(id = 2)))
        assertNotSame(first, detection.update(first.copy(id = 3), true))
    }
}
