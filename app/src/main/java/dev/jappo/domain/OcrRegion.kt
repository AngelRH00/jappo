package dev.jappo.domain

data class OcrRegion(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    init {
        require(
            left >= 0f && top >= 0f && right <= 1f && bottom <= 1f && right > left && bottom > top
        )
    }

    fun pixels(width: Int, height: Int): Box {
        require(width > 0 && height > 0)
        val x = (left * width).toInt().coerceIn(0, width - 1)
        val y = (top * height).toInt().coerceIn(0, height - 1)
        return Box(
            x.toFloat(),
            y.toFloat(),
            (right * width).toInt().coerceIn(x + 1, width).toFloat(),
            (bottom * height).toInt().coerceIn(y + 1, height).toFloat(),
        )
    }
}
