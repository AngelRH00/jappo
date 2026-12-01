package dev.jappo.capture

import android.graphics.Bitmap
import android.media.Image

class FrameDecoder {
    fun decode(image: Image): Bitmap {
        val plane = image.planes[0]
        var padded: Bitmap? = null
        try {
            padded =
                Bitmap.createBitmap(
                    plane.rowStride / plane.pixelStride,
                    image.height,
                    Bitmap.Config.ARGB_8888,
                )
            plane.buffer.rewind()
            padded.copyPixelsFromBuffer(plane.buffer)
            val decoded = padded
            if (decoded.width == image.width) {
                padded = null
                return decoded
            }
            return Bitmap.createBitmap(decoded, 0, 0, image.width, image.height)
        } finally {
            padded?.recycle()
        }
    }
}
