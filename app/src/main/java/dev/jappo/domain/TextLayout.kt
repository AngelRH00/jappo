package dev.jappo.domain

data class WordRange(val index: Int, val start: Int, val end: Int)

fun wordRanges(text: String, surfaces: List<String>): List<WordRange> {
    var cursor = 0
    return surfaces.mapIndexedNotNull { index, surface ->
        if (surface.isEmpty()) return@mapIndexedNotNull null
        val start = text.indexOf(surface, cursor)
        if (start < 0) return@mapIndexedNotNull null
        cursor = start + surface.length
        WordRange(index, start, cursor)
    }
}

fun mapOverlayBox(
    box: Box,
    sourceWidth: Int,
    sourceHeight: Int,
    targetWidth: Int,
    targetHeight: Int,
): Box? {
    if (sourceWidth <= 0 || sourceHeight <= 0 || targetWidth <= 0 || targetHeight <= 0) return null
    val scale = minOf(targetWidth.toFloat() / sourceWidth, targetHeight.toFloat() / sourceHeight)
    val dx = (targetWidth - sourceWidth * scale) / 2f
    val dy = (targetHeight - sourceHeight * scale) / 2f
    val left = (dx + box.left * scale).coerceIn(0f, targetWidth.toFloat())
    val top = (dy + box.top * scale).coerceIn(0f, targetHeight.toFloat())
    val right = (dx + box.right * scale).coerceIn(0f, targetWidth.toFloat())
    val bottom = (dy + box.bottom * scale).coerceIn(0f, targetHeight.toFloat())
    return if (right > left && bottom > top) Box(left, top, right, bottom) else null
}
