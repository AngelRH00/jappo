package dev.jappo.domain

import com.atilika.kuromoji.ipadic.Tokenizer
import org.junit.Assert.*
import org.junit.Test

class ReadingTest {
    @Test
    fun recognizesJapaneseBaseFormAndReading() {
        val tokens = Tokenizer().tokenize("感じた")
        assertTrue(tokens.any { it.baseForm == "感じる" && it.reading == "カンジ" })
    }

    @Test
    fun doesNotLoseOriginalText() {
        val input = "私、殴る前に挨拶する習慣ないの。"
        assertEquals(input, Tokenizer().tokenize(input).joinToString("") { it.surface })
    }
}
