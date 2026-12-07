package dev.jappo.capture

import android.graphics.*
import android.graphics.drawable.Drawable
import dev.jappo.domain.*

/** Draw exactly the same disjoint integer rectangles that the decoder will compensate. */
class HighlightDrawable(
    private val parts: List<PixelRect>,
    private val originX: Int,
    private val originY: Int,
) : Drawable() {
    private val paint =
        Paint().apply {
            color = HighlightInverse.COLOR
            isAntiAlias = false
        }

    var hasDrawn = false
        private set

    override fun draw(canvas: Canvas) {
        hasDrawn = true
        parts.forEach {
            canvas.drawRect(
                (it.left - originX).toFloat(),
                (it.top - originY).toFloat(),
                (it.right - originX).toFloat(),
                (it.bottom - originY).toFloat(),
                paint,
            )
        }
    }

    override fun setAlpha(alpha: Int) {}

    override fun setColorFilter(filter: ColorFilter?) {}

    @Deprecated("Deprecated in Android") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

fun compensateHighlights(bitmap: Bitmap, mask: HighlightMask) {
    require(bitmap.width == mask.width && bitmap.height == mask.height)
    // Only touched border pixels; bounded reusable row buffer, no second full-size bitmap.
    val row = IntArray(mask.width)
    for (parts in mask.parts) for (rect in parts) {
        val width = rect.right - rect.left
        for (y in rect.top until rect.bottom) {
            bitmap.getPixels(row, 0, width, rect.left, y, width, 1)
            for (x in 0 until width) row[x] = HighlightInverse.pixel(row[x])
            bitmap.setPixels(row, 0, width, rect.left, y, width, 1)
        }
    }
}
