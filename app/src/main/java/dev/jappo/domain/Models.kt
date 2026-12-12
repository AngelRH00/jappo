package dev.jappo.domain

import kotlin.math.abs

data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float)

data class TextLine(val text: String, val box: Box)

data class TextRegion(
    val text: String,
    val box: Box,
    val lines: List<Box> = emptyList(),
    val recognizedLines: List<TextLine> = emptyList(),
)

data class Reading(val surface: String, val base: String, val kana: String)

data class Scan(val id: Long, val width: Int, val height: Int, val regions: List<TextRegion>)

class StabilityGate(private val threshold: Double = 8.0, private val requiredStable: Int = 2) {
    private var previous: IntArray? = null
    private var emitted: IntArray? = null
    private var stable = 0

    fun accept(sample: IntArray): Boolean {
        if (sample.isEmpty()) return false
        val prior = previous
        stable = if (prior != null && distance(prior, sample) < threshold) stable + 1 else 0
        previous = sample.copyOf()
        if (stable < requiredStable) return false
        val last = emitted
        if (last != null && distance(last, sample) < threshold) return false
        emitted = sample.copyOf()
        return true
    }

    private fun distance(a: IntArray, b: IntArray): Double =
        if (a.size != b.size) Double.MAX_VALUE
        else a.indices.sumOf { abs(a[it] - b[it]).toDouble() } / a.size
}

fun wrapIndex(index: Int, delta: Int, size: Int): Int =
    if (size <= 0) 0 else ((index + delta) % size + size) % size
