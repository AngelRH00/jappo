package dev.jappo.capture

import android.graphics.Bitmap
import android.media.Image
import dev.jappo.domain.StabilityGate
import dev.jappo.domain.sampleFrameRgb

class FrameDecoder {
    private var gate = StabilityGate()
    private var lastRegion: Boolean? = null

    fun reset() {
        gate = StabilityGate()
        lastRegion = null
    }

    fun decode(image: Image, automatic: Boolean, lowerRegion: Boolean): Bitmap? {
        val plane = image.planes[0]
        if (lastRegion != lowerRegion) {
            reset()
            lastRegion = lowerRegion
        }
        if (automatic) {
            val sample =
                sampleFrameRgb(
                    plane.buffer,
                    image.width,
                    image.height,
                    plane.rowStride,
                    plane.pixelStride,
                    if (lowerRegion) image.height / 2 else 0,
                )
            if (!gate.accept(sample)) return null
        }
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
