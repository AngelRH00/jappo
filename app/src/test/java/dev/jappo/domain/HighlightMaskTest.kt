package dev.jappo.domain

import org.junit.Assert.*
import org.junit.Test

class HighlightMaskTest {
    @Test
    fun borderHasNoFillAndExactTwoPixelEdges() {
        val mask = HighlightMask(40, 40, listOf(PixelRect(5, 5, 25, 25)))
        for (y in 0 until 40) for (x in 0 until 40) assertEquals(
            x in 5..24 && y in 5..24 && (x < 7 || x >= 23 || y < 7 || y >= 23),
            mask.contains(x, y),
        )
    }

    @Test
    fun overlappingAndDuplicateBoxesOwnEachPixelOnlyOnce() {
        val boxes =
            listOf(PixelRect(5, 5, 25, 25), PixelRect(15, 15, 35, 35), PixelRect(5, 5, 25, 25))
        val mask = HighlightMask(40, 40, boxes)
        val counts = IntArray(1600)
        mask.parts.flatten().forEach { r ->
            for (y in r.top until r.bottom) for (x in r.left until r.right) counts[y * 40 + x]++
        }
        for (y in 0 until 40) for (x in 0 until 40) {
            assertEquals(if (mask.contains(x, y)) 1 else 0, counts[y * 40 + x])
        }
        assertTrue(mask.parts[2].isEmpty())
    }

    @Test
    fun clippingAndTinyRectsAreSafe() {
        val mask =
            HighlightMask(
                10,
                10,
                listOf(PixelRect(-5, -5, 4, 4), PixelRect(8, 8, 15, 15), PixelRect(5, 5, 6, 6)),
            )
        mask.parts.flatten().forEach {
            assertTrue(it.left >= 0 && it.top >= 0 && it.right <= 10 && it.bottom <= 10)
        }
        assertTrue(mask.contains(5, 5))
        assertFalse(mask.contains(-1, 5))
        assertFalse(mask.contains(10, 5))
    }

    @Test
    fun lookupRecoversEveryEightBitChannelWithinOneLevel() {
        for (value in 0..255) {
            val r = kotlin.math.round(value * 191.0 / 255).toInt()
            val gb = kotlin.math.round(64 + value * 191.0 / 255).toInt()
            assertTrue(kotlin.math.abs(HighlightInverse.red(r) - value) <= 1)
            assertTrue(kotlin.math.abs(HighlightInverse.cyan(gb) - value) <= 1)
        }
    }

    @Test
    fun emptyMaskDoesNotTouchSource() {
        val mask = HighlightMask(10, 10, emptyList())
        assertTrue(mask.parts.isEmpty())
        assertFalse(mask.contains(0, 0))
    }

    @Test
    fun alphaIsPreservedByPixelCorrection() {
        assertEquals(0x7f000000, HighlightInverse.pixel(0x7f556677) and -0x1000000)
    }

    @Test
    fun resetInvalidatesChangeGateEvenForSameFrame() {
        val gate = FrameChangeGate()
        val frame = IntArray(16)
        assertTrue(gate.shouldRecognize(frame, "a", 1, false))
        assertFalse(gate.shouldRecognize(frame, "a", 2, false))
        gate.reset()
        assertTrue(gate.shouldRecognize(frame, "a", 3, false))
    }
}
