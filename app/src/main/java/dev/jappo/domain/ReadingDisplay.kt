package dev.jappo.domain

import java.text.Normalizer

fun hiragana(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFKC)
        .map { if (it in 'ァ'..'ヶ') (it.code - 0x60).toChar() else it }
        .joinToString("")

private val syllables: Map<String, String> = buildMap {
    fun row(kana: String, latin: List<String>) {
        kana.forEachIndexed { i, c -> put(c.toString(), latin[i]) }
    }
    row("あいうえお", listOf("a", "i", "u", "e", "o"))
    row("かきくけこ", listOf("ka", "ki", "ku", "ke", "ko"))
    row("がぎぐげご", listOf("ga", "gi", "gu", "ge", "go"))
    row("さしすせそ", listOf("sa", "shi", "su", "se", "so"))
    row("ざじずぜぞ", listOf("za", "ji", "zu", "ze", "zo"))
    row("たちつてと", listOf("ta", "chi", "tsu", "te", "to"))
    row("だぢづでど", listOf("da", "ji", "zu", "de", "do"))
    row("なにぬねの", listOf("na", "ni", "nu", "ne", "no"))
    row("はひふへほ", listOf("ha", "hi", "fu", "he", "ho"))
    row("ばびぶべぼ", listOf("ba", "bi", "bu", "be", "bo"))
    row("ぱぴぷぺぽ", listOf("pa", "pi", "pu", "pe", "po"))
    row("まみむめも", listOf("ma", "mi", "mu", "me", "mo"))
    row("やゆよ", listOf("ya", "yu", "yo"))
    row("らりるれろ", listOf("ra", "ri", "ru", "re", "ro"))
    row("わゐゑをんゔ", listOf("wa", "wi", "we", "o", "n", "vu"))
    row("ぁぃぅぇぉゃゅょゎ", listOf("a", "i", "u", "e", "o", "ya", "yu", "yo", "wa"))
    mapOf(
            "き" to "ky",
            "ぎ" to "gy",
            "し" to "sh",
            "じ" to "j",
            "ち" to "ch",
            "ぢ" to "j",
            "に" to "ny",
            "ひ" to "hy",
            "び" to "by",
            "ぴ" to "py",
            "み" to "my",
            "り" to "ry",
        )
        .forEach { (k, v) ->
            put(k + "ゃ", v + "a")
            put(k + "ゅ", v + "u")
            put(k + "ょ", v + "o")
        }
    putAll(
        mapOf(
            "しぇ" to "she",
            "じぇ" to "je",
            "ちぇ" to "che",
            "てぃ" to "ti",
            "でぃ" to "di",
            "とぅ" to "tu",
            "どぅ" to "du",
            "ふぁ" to "fa",
            "ふぃ" to "fi",
            "ふぇ" to "fe",
            "ふぉ" to "fo",
            "うぃ" to "wi",
            "うぇ" to "we",
            "うぉ" to "wo",
            "ゔぁ" to "va",
            "ゔぃ" to "vi",
            "ゔぇ" to "ve",
            "ゔぉ" to "vo",
        )
    )
}

fun romaji(reading: String): String {
    val kana = hiragana(reading)
    val result = StringBuilder()
    var i = 0
    fun syllable(at: Int): Pair<String, Int> {
        val pair = kana.substring(at, minOf(at + 2, kana.length))
        return if (pair.length == 2 && syllables.containsKey(pair)) syllables.getValue(pair) to 2
        else (syllables[kana[at].toString()] ?: kana[at].toString()) to 1
    }
    while (i < kana.length) {
        val c = kana[i]
        when {
            c == 'っ' -> {
                val next = if (i + 1 < kana.length) syllable(i + 1).first else ""
                result.append(
                    if (next.startsWith("ch")) "t"
                    else if ((next.firstOrNull() ?: ' ') in "bcdfghjklmpqrstvwxyz") next.take(1)
                    else "っ"
                )
                i++
            }
            c == 'ー' -> {
                result.append(result.lastOrNull()?.takeIf { it in "aeiou" } ?: 'ー')
                i++
            }
            c == 'ん' -> {
                val next = if (i + 1 < kana.length) syllable(i + 1).first else ""
                result.append(if ((next.firstOrNull() ?: ' ') in "aeiouy") "n'" else "n")
                i++
            }
            else -> {
                val (text, length) = syllable(i)
                result.append(text)
                i += length
            }
        }
    }
    return result.toString()
}

fun readingAnnotation(reading: Reading, mode: String): String {
    val kana = hiragana(reading.kana)
    if (mode == "hidden" || kana.none { it in 'ぁ'..'ゖ' }) return ""
    return if (mode == "romaji") romaji(kana) else kana
}

data class SentenceToken(val surface: String, val readingIndex: Int?)

fun sentenceRows(text: String, readings: List<Reading>): List<List<SentenceToken>> {
    val ranges = wordRanges(text, readings.map { it.surface })
    var cursor = 0
    val tokens = mutableListOf<SentenceToken>()
    ranges.forEach { range ->
        if (range.start > cursor)
            tokens.add(SentenceToken(text.substring(cursor, range.start), null))
        tokens.add(SentenceToken(text.substring(range.start, range.end), range.index))
        cursor = range.end
    }
    if (cursor < text.length) tokens.add(SentenceToken(text.substring(cursor), null))
    val rows = mutableListOf(mutableListOf<SentenceToken>())
    tokens.forEach { token ->
        token.surface.split('\n').forEachIndexed { index, piece ->
            if (index > 0) rows.add(mutableListOf())
            if (piece.isNotEmpty()) rows.last().add(SentenceToken(piece, token.readingIndex))
        }
    }
    return rows
}
