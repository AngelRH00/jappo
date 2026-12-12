package dev.jappo.domain

import org.junit.Assert.*
import org.junit.Test

class OcrRegionTest {
    @Test
    fun mapsNormalizedCoordinatesWithoutLosingOffsets() {
        assertEquals(
            Box(270f, 480f, 810f, 1440f),
            OcrRegion(.25f, .25f, .75f, .75f).pixels(1080, 1920),
        )
    }

    @Test
    fun tinySelectionsAlwaysContainOnePixel() {
        assertEquals(Box(9f, 9f, 10f, 10f), OcrRegion(.999f, .999f, 1f, 1f).pixels(10, 10))
    }

    @Test
    fun coversRotatedDimensions() {
        assertEquals(Box(0f, 0f, 1920f, 1080f), OcrRegion(0f, 0f, 1f, 1f).pixels(1920, 1080))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsReversedSelection() {
        OcrRegion(.9f, 0f, .1f, 1f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonFiniteCoordinates() {
        OcrRegion(Float.NaN, 0f, 1f, 1f)
    }
}
