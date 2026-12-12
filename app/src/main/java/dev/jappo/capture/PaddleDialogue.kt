package dev.jappo.capture

import ai.onnxruntime.*
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import java.io.File
import java.nio.FloatBuffer
import kotlin.math.*

internal class PaddleDialogue(private val context: Context) {
    val available = context.assets.list("paddle-dialogue")?.contains("inference.onnx") == true
    private var session: OrtSession? = null
    private val chars by lazy {
        listOf("") +
            context.assets.open("paddle-dialogue/dict.txt").bufferedReader().use {
                it.readLines()
            } +
            " "
    }

    @Synchronized
    fun close() {
        session?.close()
        session = null
    }

    @Synchronized
    fun read(frame: Bitmap, box: Rect): String {
        if (!available || box.height() <= 0 || box.width() < box.height() * 2) return ""
        val pad = (box.height() / 4).coerceIn(5, 24)
        val x = (box.left - pad).coerceAtLeast(0)
        val y = (box.top - pad).coerceAtLeast(0)
        val w = (box.right + pad).coerceAtMost(frame.width) - x
        val h = (box.bottom + pad).coerceAtMost(frame.height) - y
        if (w <= 0 || h <= 0) return ""
        val scaledWidth = ceil(w * 48.0 / h).toInt().coerceIn(1, 3200)
        val width = max(320, scaledWidth)
        val crop = Bitmap.createBitmap(frame, x, y, w, h)
        val resized = Bitmap.createScaledBitmap(crop, scaledWidth, 48, true)
        val pixels = IntArray(scaledWidth * 48)
        try {
            resized.getPixels(pixels, 0, scaledWidth, 0, 0, scaledWidth, 48)
        } finally {
            if (resized !== crop) resized.recycle()
            if (crop !== frame) crop.recycle()
        }
        val data = FloatArray(3 * 48 * width)
        for (row in 0 until 48) for (col in 0 until scaledWidth) {
            val p = pixels[row * scaledWidth + col]
            for (c in 0..2) data[(c * 48 + row) * width + col] =
                ((p shr (8 * c)) and 255) / 127.5f - 1f
        }
        val env = OrtEnvironment.getEnvironment()
        val model =
            session
                ?: run {
                    val file = File(context.noBackupFilesDir, "paddle-dialogue-v5-ed152b8b.onnx")
                    if (!file.isFile) {
                        val temp = File(file.parentFile, file.name + ".tmp")
                        context.assets.open("paddle-dialogue/inference.onnx").use { input ->
                            temp.outputStream().use { input.copyTo(it) }
                        }
                        check(temp.renameTo(file))
                    }
                    OrtSession.SessionOptions()
                        .use {
                            it.setIntraOpNumThreads(2)
                            env.createSession(file.path, it)
                        }
                        .also { session = it }
                }
        return OnnxTensor.createTensor(
                env,
                FloatBuffer.wrap(data),
                longArrayOf(1, 3, 48, width.toLong()),
            )
            .use { tensor ->
                model.run(mapOf("x" to tensor)).use { output ->
                    val t = output[0] as OnnxTensor
                    val count = t.info.shape.last().toInt()
                    check(count == chars.size)
                    val steps = t.info.shape[1].toInt()
                    val scores = t.floatBuffer
                    buildString {
                        var previous = 0
                        for (step in 0 until steps) {
                            val offset = step * count
                            var best = 0
                            for (i in 1 until count) if (
                                scores.get(offset + i) > scores.get(offset + best)
                            )
                                best = i
                            if (best != 0 && best != previous) append(chars[best])
                            previous = best
                        }
                    }
                }
            }
    }
}
