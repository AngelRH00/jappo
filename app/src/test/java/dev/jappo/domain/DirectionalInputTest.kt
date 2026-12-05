package dev.jappo.domain

import org.junit.Assert.*
import org.junit.Test

class DirectionalInputTest {
    @Test
    fun keyHatDuplicatesAndHeldRepeat() {
        val gate = DirectionRepeatGate()
        assertTrue(gate.accept(Direction(0, 1), 100))
        assertFalse(gate.accept(Direction(0, 1), 110))
        assertTrue(gate.accept(Direction(0, 1), 320))
        assertTrue(gate.accept(Direction(0, -1), 330))
        assertFalse(gate.accept(Direction(0, 0), 500))
    }
}
