package dev.jappo.domain

import java.nio.ByteBuffer

object CaptureBudget {
    const val NORMAL_INTERVAL_MS = 1_500L
    const val WARM_INTERVAL_MS = 5_000L

    fun automaticAllowed(
        interactive: Boolean,
        consulting: Boolean,
        busy: Boolean,
        thermalStatus: Int,
    ): Boolean = interactive && !consulting && !busy && thermalStatus < 3

    fun interval(thermalStatus: Int): Long =
        if (thermalStatus >= 2) WARM_INTERVAL_MS else NORMAL_INTERVAL_MS
}

fun imageSampleSize(width: Int, height: Int, maxPixels: Long = 4_194_304): Int {
    require(width > 0 && height > 0 && maxPixels > 0)
    var sample = 1
    while (
        width.toLong() / sample * (height.toLong() / sample) > maxPixels ||
            width / sample > 4096 ||
            height / sample > 4096
    ) sample *= 2
    return sample
}

fun sampleFrameRgb(
    buffer: ByteBuffer,
    width: Int,
    height: Int,
    rowStride: Int,
    pixelStride: Int,
    top: Int,
): IntArray {
    require(width > 0 && height > 0 && top in 0 until height && pixelStride >= 3)
    require(rowStride.toLong() >= width.toLong() * pixelStride)
    val sample = IntArray(32 * 16 * 3)
    var output = 0
    for (row in 0 until 16) {
        val y = top + row * (height - top) / 16
        for (column in 0 until 32) {
            val x = column * width / 32
            val offset = y.toLong() * rowStride + x.toLong() * pixelStride
            require(offset + 2 < buffer.limit())
            for (channel in 0..2) sample[output++] =
                buffer.get(offset.toInt() + channel).toInt() and 255
        }
    }
    return sample
}
