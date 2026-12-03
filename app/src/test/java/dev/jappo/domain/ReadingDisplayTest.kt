package dev.jappo.domain

import org.junit.Assert.*
import org.junit.Test

class ReadingDisplayTest {
    @Test
    fun kanaNormalizesHalfWidthAndKatakana() {
        assertEquals("かんじる", hiragana("カンジル"))
        assertEquals("がっこう", hiragana("ｶﾞｯｺｳ"))
    }

    @Test
    fun transliterationHandlesDigraphsAndGemination() {
        assertEquals("kanjiru", romaji("カンジル"))
        assertEquals("gakkou", romaji("ガッコウ"))
        assertEquals("matcha", romaji("マッチャ"))
        assertEquals("shashin", romaji("シャシン"))
    }

    @Test
    fun transliterationKeepsVowelsAndUnknownCharactersHonest() {
        assertEquals("koohii", romaji("コーヒー"))
        assertEquals("shin'you", romaji("シンヨウ"))
        assertEquals("kanji?", romaji("カンジ?"))
        assertEquals("未知", romaji("未知"))
    }

    @Test
    fun missingReadingDoesNotInventFurigana() {
        assertEquals("", readingAnnotation(Reading("未知", "未知", "未知"), "kana"))
        assertEquals("", readingAnnotation(Reading("猫", "猫", "ネコ"), "hidden"))
    }

    @Test
    fun kanaAndRomajiAreAlternativeViewsOfSameReading() {
        val reading = Reading("猫", "猫", "ネコ")
        assertEquals("ねこ", readingAnnotation(reading, "kana"))
        assertEquals("neko", readingAnnotation(reading, "romaji"))
    }

    @Test
    fun segmentedRowsPreserveOriginalIncludingPunctuationAndGaps() {
        val text = "猫、 猫。\n\n犬"
        val rows =
            sentenceRows(
                text,
                listOf(Reading("猫", "猫", "ネコ"), Reading("猫", "猫", "ネコ"), Reading("犬", "犬", "イヌ")),
            )
        assertEquals(text, rows.joinToString("\n") { row -> row.joinToString("") { it.surface } })
        assertEquals(listOf(0, 1, 2), rows.flatten().mapNotNull { it.readingIndex })
    }

    @Test
    fun portraitNaturalDisplaySupportsAllFourDirections() {
        assertEquals(ReaderFacing.PORTRAIT, facingForDisplay(1080, 1920, 0))
        assertEquals(ReaderFacing.LANDSCAPE, facingForDisplay(1080, 1920, 1))
        assertEquals(ReaderFacing.REVERSE_PORTRAIT, facingForDisplay(1080, 1920, 2))
        assertEquals(ReaderFacing.REVERSE_LANDSCAPE, facingForDisplay(1080, 1920, 3))
    }

    @Test
    fun landscapeNaturalDisplayIsNotTreatedLikePortraitNatural() {
        assertEquals(ReaderFacing.LANDSCAPE, facingForDisplay(1920, 1080, 0))
        assertEquals(ReaderFacing.PORTRAIT, facingForDisplay(1920, 1080, 1))
        assertEquals(ReaderFacing.REVERSE_LANDSCAPE, facingForDisplay(1920, 1080, 2))
        assertEquals(ReaderFacing.REVERSE_PORTRAIT, facingForDisplay(1920, 1080, 3))
    }
}
