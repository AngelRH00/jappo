package dev.jappo.domain

/**
 * Integer raster, disjoint per-window ownership. Never infer a mask from captured source pixels.
 */
data class PixelRect(val left: Int, val top: Int, val right: Int, val bottom: Int)

class HighlightMask(val width: Int, val height: Int, boxes: List<PixelRect>) {
    private val bits: LongArray
    val parts: List<List<PixelRect>>

    init {
        require(width in 1..8192 && height in 1..8192 && boxes.size <= 60)
        bits = LongArray((width * height + 63) / 64)
        parts =
            boxes.map { box ->
                val rows = mutableListOf<PixelRect>()
                val last = mutableMapOf<Pair<Int, Int>, Int>()
                fun append(left: Int, right: Int, y: Int) {
                    val key = left to right
                    val index = last[key]
                    if (index != null && rows[index].bottom == y) {
                        rows[index] = rows[index].copy(bottom = y + 1)
                    } else {
                        last[key] = rows.size
                        rows.add(PixelRect(left, y, right, y + 1))
                    }
                }
                fun stripe(left: Int, right: Int, y: Int) {
                    var start = -1
                    for (x in left.coerceAtLeast(0) until right.coerceAtMost(width)) {
                        val bit = y * width + x
                        if (!contains(x, y)) {
                            bits[bit / 64] = bits[bit / 64] or (1L shl (bit % 64))
                            if (start < 0) start = x
                        } else if (start >= 0) {
                            append(start, x, y)
                            start = -1
                        }
                    }
                    if (start >= 0) append(start, right.coerceAtMost(width), y)
                }
                for (y in box.top.coerceAtLeast(0) until box.bottom.coerceAtMost(height)) {
                    if (y < box.top + 2 || y >= box.bottom - 2) stripe(box.left, box.right, y)
                    else {
                        stripe(box.left, minOf(box.left + 2, box.right), y)
                        stripe(maxOf(box.left + 2, box.right - 2), box.right, y)
                    }
                }
                rows.toList()
            }
    }

    fun contains(x: Int, y: Int): Boolean {
        if (x !in 0 until width || y !in 0 until height) return false
        val bit = y * width + x
        return bits[bit / 64] and (1L shl (bit % 64)) != 0L
    }
}

/** Fixed 64/255 cyan source-over; no opaque pixels, labels, antialias or hidden fill. */
object HighlightInverse {
    const val COLOR: Int = 0x4000FFFF
    private val red = IntArray(256) { ((it * 255 + 95) / 191).coerceIn(0, 255) }
    private val cyan = IntArray(256) { (((it - 64) * 255 + 95) / 191).coerceIn(0, 255) }

    fun red(value: Int): Int = red[value]

    fun cyan(value: Int): Int = cyan[value]

    fun pixel(value: Int): Int =
        (value and -0x1000000) or
            (red[(value ushr 16) and 255] shl 16) or
            (cyan[(value ushr 8) and 255] shl 8) or
            cyan[value and 255]
}
