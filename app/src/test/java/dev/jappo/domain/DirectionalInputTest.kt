package dev.jappo.domain

import org.junit.Assert.*
import org.junit.Test

class DirectionalInputTest {
    @Test
    fun allFourRotations() {
        assertEquals(Direction(1, 0), orientedDirection(1, 0, 0))
        assertEquals(Direction(0, -1), orientedDirection(1, 0, 1))
        assertEquals(Direction(-1, 0), orientedDirection(1, 0, 2))
        assertEquals(Direction(0, 1), orientedDirection(1, 0, 3))
    }

    @Test
    fun rotationAndInverseRestoreInput() {
        for (rotation in 0..3) for ((x, y) in listOf(1 to 0, 0 to 1, -1 to 0, 0 to -1)) {
            val d = orientedDirection(x, y, rotation)
            assertEquals(Direction(x, y), orientedDirection(d.x, d.y, (4 - rotation) % 4))
        }
    }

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
