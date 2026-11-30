package dev.jappo.domain

import org.junit.Assert.*
import org.junit.Test

class DisplayGeometryTest {
    @Test
    fun thorUpperLandscapeUsesUpperMode() {
        assertEquals(1920 to 1080, orientedDisplaySize(1080, 1920, 1))
        assertEquals(1920 to 1080, orientedDisplaySize(1080, 1920, 3))
    }

    @Test
    fun lowerModeRemainsIndependent() {
        assertEquals(1240 to 1080, orientedDisplaySize(1080, 1240, 1))
        assertNotEquals(orientedDisplaySize(1080, 1920, 1), orientedDisplaySize(1080, 1240, 1))
    }

    @Test
    fun portraitRotationsKeepNaturalDimensions() {
        assertEquals(1080 to 1920, orientedDisplaySize(1080, 1920, 0))
        assertEquals(1080 to 1920, orientedDisplaySize(1080, 1920, 2))
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidDimensionsFail() {
        orientedDisplaySize(0, 1080, 0)
    }
}
