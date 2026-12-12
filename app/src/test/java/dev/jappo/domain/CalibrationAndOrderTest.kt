package dev.jappo.domain

import org.junit.Assert.*
import org.junit.Test

class CalibrationAndOrderTest {
    @Test
    fun allObservedOrthogonalBasesMapToScreenDirections() {
        val vectors = listOf(Direction(1, 0), Direction(-1, 0), Direction(0, 1), Direction(0, -1))
        for (up in vectors) for (right in vectors) if (up.x * right.x + up.y * right.y == 0) {
            val basis = AxisBasis(up, right)
            assertEquals(Direction(0, -1), basis.map(up.x, up.y))
            assertEquals(Direction(1, 0), basis.map(right.x, right.y))
            assertEquals(Direction(0, 1), basis.map(-up.x, -up.y))
            assertEquals(Direction(-1, 0), basis.map(-right.x, -right.y))
        }
    }

    @Test
    fun wizardRejectsDiagonalAndWrongSourceAndHeldDirection() {
        val cal = ControlCalibration(1)
        assertEquals(cal, cal.accept("left", Direction(0, -1)))
        assertEquals(cal, cal.accept("key", Direction(1, 1)))
        val first = cal.accept("key", Direction(0, -1))
        assertEquals(first, first.accept("hat", Direction(1, 0)))
        assertEquals(first, first.accept("key", Direction(0, -1)))
    }

    @Test
    fun wizardPersistsOnlyAfterSixSteps() {
        var cal = ControlCalibration(3)
        for (source in listOf("hat", "left", "right")) {
            assertNull(cal.profile())
            cal = cal.accept(source, Direction(-1, 0)).accept(source, Direction(0, -1))
        }
        val profile = requireNotNull(cal.profile())
        assertEquals(profile, ControlProfile.decode(profile.encode()))
        assertEquals("hat", profile.route)
    }

    @Test
    fun corruptSavedProfilesAreIgnored() {
        assertNull(ControlProfile.decode(null))
        assertNull(ControlProfile.decode("broken"))
        assertNull(ControlProfile.decode("key,0,0,0,0,0,0,0,0,0,0,0,0"))
    }

    private fun block(name: String, x: Float, y: Float) =
        TextRegion(name, Box(x, y, x + 30, y + 20))

    @Test
    fun mangaStartsAtTopRightNotOcrFirstBottomRight() {
        val bottomRight = block("br", 100f, 200f)
        val topLeft = block("tl", 0f, 0f)
        val topRight = block("tr", 100f, 0f)
        val bottomLeft = block("bl", 0f, 200f)
        assertEquals(
            listOf("tr", "tl", "br", "bl"),
            mangaReadingOrder(listOf(bottomRight, topLeft, bottomLeft, topRight)).map { it.text },
        )
    }

    @Test
    fun rowsTolerateSmallVerticalOffsets() {
        assertEquals(
            listOf("right", "left"),
            mangaReadingOrder(listOf(block("left", 0f, 0f), block("right", 100f, 4f))).map {
                it.text
            },
        )
    }

    @Test
    fun orderingPreservesRegionsAndDoesNotInventMissingText() {
        val blocks = listOf(block("only", 100f, 200f))
        assertEquals(blocks, mangaReadingOrder(blocks))
        assertTrue(mangaReadingOrder(emptyList()).isEmpty())
    }
}
