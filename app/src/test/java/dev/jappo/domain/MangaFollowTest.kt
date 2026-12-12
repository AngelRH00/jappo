package dev.jappo.domain

import org.junit.Assert.*
import org.junit.Test

class MangaFollowTest {
    private fun line(text: String, x: Float, y: Float, h: Float = 60f) =
        TextLine(text, Box(x, y, x + 20f, y + h))

    private fun block(vararg lines: TextLine) =
        TextRegion(
            lines.joinToString(" ") { it.text },
            Box(
                lines.minOf { it.box.left },
                lines.minOf { it.box.top },
                lines.maxOf { it.box.right },
                lines.maxOf { it.box.bottom },
            ),
            recognizedLines = lines.toList(),
        )

    @Test
    fun sortsColumnsAndFragments() {
        val left = line("左", 20f, 10f)
        val bottom = line("下", 51f, 85f)
        val top = line("上", 50f, 8f)
        val result = mangaReadingOrder(listOf(block(left, bottom, top))).single()
        assertEquals("上\n下\n左", result.text)
        assertEquals(listOf(top.box, bottom.box, left.box), result.lines)
    }

    @Test
    fun joinsAdjacentColumnsButNotSeparateBubbles() {
        val right = block(line("右", 90f, 8f))
        val left = block(line("左", 60f, 9f))
        val separate = block(line("別", 20f, 10f))
        assertEquals(
            listOf("右\n左", "別"),
            mangaReadingOrder(listOf(separate, left, right)).map { it.text },
        )
    }

    @Test
    fun joinsDespiteAnInterveningPanelAndTinyBoxOverlap() {
        val right = block(line("右", 90f, 10f))
        val elsewhere = block(line("別", 85f, 180f))
        val left = block(line("左", 73f, 11f))
        assertEquals(
            listOf("右\n左", "別"),
            mangaReadingOrder(listOf(right, elsewhere, left)).map { it.text },
        )
    }

    @Test
    fun shortGlyphContinuesTheAlignedColumnButNotUnrelatedText() {
        val head = block(line("遊び", 90f, 10f))
        val tail = block(line("で", 90f, 72f, 16f))
        val separate = block(line("音", 89f, 120f, 19f))
        assertEquals(
            listOf("遊びで", "音"),
            mangaReadingOrder(listOf(tail, separate, head)).map { it.text },
        )
    }

    @Test
    fun keepsHorizontalAndEmptyResultsSafe() {
        val horizontal = TextLine("横", Box(4f, 4f, 80f, 24f))
        val original = block(horizontal)
        assertEquals(original, mangaReadingOrder(listOf(original)).single())
        val first = block(line("一", 90f, 8f))
        val active = block(line("二", 20f, 10f))
        assertEquals(1, followRegionIndex(listOf(first, active), active))
        assertEquals(0, followRegionIndex(listOf(first), active))
        assertEquals(-1, followRegionIndex(emptyList(), active))
    }
}
