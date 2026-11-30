package dev.jappo.domain

import org.junit.Assert.*
import org.junit.Test

class StabilityGateTest {
    @Test
    fun waitsForStableFrameAndDeduplicates() {
        val gate = StabilityGate()
        assertFalse(gate.accept(intArrayOf(0, 0)))
        assertFalse(gate.accept(intArrayOf(0, 0)))
        assertTrue(gate.accept(intArrayOf(0, 0)))
        assertFalse(gate.accept(intArrayOf(0, 0)))
        assertFalse(gate.accept(intArrayOf(100, 100)))
        assertFalse(gate.accept(intArrayOf(100, 100)))
        assertTrue(gate.accept(intArrayOf(100, 100)))
    }

    @Test
    fun ignoresEmptySamples() {
        assertFalse(StabilityGate().accept(intArrayOf()))
    }

    @Test
    fun wrapsBothDirectionsAndEmptyLists() {
        assertEquals(2, wrapIndex(0, -1, 3))
        assertEquals(0, wrapIndex(2, 1, 3))
        assertEquals(0, wrapIndex(0, 1, 0))
    }
}
