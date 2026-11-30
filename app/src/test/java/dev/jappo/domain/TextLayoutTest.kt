package dev.jappo.domain

import org.junit.Assert.*
import org.junit.Test

class TextLayoutTest {
    @Test
    fun repeatedWordsKeepOffsetsAndPunctuation() {
        val text = "猫、猫。\n犬"
        val ranges = wordRanges(text, listOf("猫", "猫", "犬"))
        assertEquals(listOf(0, 2, 5), ranges.map { it.start })
        assertEquals(listOf("猫", "猫", "犬"), ranges.map { text.substring(it.start, it.end) })
    }

    @Test
    fun missingOrEmptyTokensDoNotSelectUnrelatedText() {
        assertEquals(listOf(WordRange(2, 0, 1)), wordRanges("猫", listOf("", "犬", "猫")))
    }

    @Test
    fun identityCoordinatesStayUnchanged() {
        val box = Box(80f, 90f, 900f, 140f)
        assertEquals(box, mapOverlayBox(box, 1920, 1080, 1920, 1080))
    }

    @Test
    fun aspectFitPreservesCenterAndScale() {
        assertEquals(
            Box(0f, 50f, 200f, 150f),
            mapOverlayBox(Box(0f, 0f, 100f, 50f), 100, 50, 200, 200),
        )
    }

    @Test
    fun invalidGeometryIsRejected() {
        assertNull(mapOverlayBox(Box(2f, 2f, 1f, 1f), 10, 10, 10, 10))
        assertNull(mapOverlayBox(Box(0f, 0f, 1f, 1f), 0, 10, 10, 10))
    }
}
