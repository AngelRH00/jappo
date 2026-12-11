package dev.jappo.capture

import ai.onnxruntime.*
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import dev.jappo.domain.TextRegion
import java.io.File
import java.nio.FloatBuffer
import java.nio.LongBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class MangaRefiner(private val context: Context) {
    private val lock = Mutex()
    private var sessions: Models? = null
    val available = context.assets.list("manga-ocr")?.toList()?.containsAll(files) == true

    private class Models(val encoder: OrtSession, val decoder: OrtSession, val vocab: List<String>)

    suspend fun release() =
        withContext(Dispatchers.IO) {
            lock.withLock {
                sessions?.let {
                    it.decoder.close()
                    it.encoder.close()
                }
                sessions = null
            }
        }

    private fun load(env: OrtEnvironment): Models {
        val dir = File(context.noBackupFilesDir, "manga-ocr-v1").apply { mkdirs() }
        for (name in files) {
            val file = File(dir, name)
            if (!file.isFile) {
                val temp = File(dir, name + ".tmp")
                context.assets.open("manga-ocr/" + name).use { input ->
                    temp.outputStream().use { input.copyTo(it) }
                }
                check(temp.renameTo(file))
            }
        }
        return OrtSession.SessionOptions().use { opts ->
            opts.setIntraOpNumThreads(4)
            val encoder = env.createSession(File(dir, files[0]).path, opts)
            try {
                Models(
                    encoder,
                    env.createSession(File(dir, files[1]).path, opts),
                    File(dir, files[2]).readLines(),
                )
            } catch (e: Exception) {
                encoder.close()
                throw e
            }
        }
    }

    suspend fun recognize(gray: ByteArray): String =
        withContext(Dispatchers.IO) {
            lock.withLock {
                val env = OrtEnvironment.getEnvironment()
                val m = sessions ?: load(env).also { sessions = it }
                val values =
                    FloatArray(gray.size * 3) {
                        (gray[it % gray.size].toInt() and 255) / 127.5f - 1f
                    }
                val ids = mutableListOf(2L)
                OnnxTensor.createTensor(env, FloatBuffer.wrap(values), longArrayOf(1, 3, 224, 224))
                    .use { image ->
                        m.encoder.run(mapOf("pixel_values" to image)).use { features ->
                            val hidden = features[0] as OnnxTensor
                            repeat(96) {
                                if (ids.last() == 3L) return@repeat
                                OnnxTensor.createTensor(
                                        env,
                                        LongBuffer.wrap(ids.toLongArray()),
                                        longArrayOf(1, ids.size.toLong()),
                                    )
                                    .use { tokens ->
                                        m.decoder
                                            .run(
                                                mapOf(
                                                    "input_ids" to tokens,
                                                    "encoder_hidden_states" to hidden,
                                                )
                                            )
                                            .use { result ->
                                                val output = result[0] as OnnxTensor
                                                val scores = output.floatBuffer
                                                val size = output.info.shape.last().toInt()
                                                val offset = (ids.size - 1) * size
                                                var best = 0
                                                for (i in 1 until size) if (
                                                    scores.get(offset + i) >
                                                        scores.get(offset + best)
                                                )
                                                    best = i
                                                ids.add(best.toLong())
                                            }
                                    }
                            }
                        }
                    }
                if (ids.last() != 3L) return@withLock ""
                ids.drop(1)
                    .takeWhile { it != 3L }
                    .filter { it > 4L }
                    .joinToString("") { m.vocab.getOrElse(it.toInt()) { "" }.removePrefix("##") }
            }
        }

    companion object {
        private val files = listOf("encoder_model_q4.onnx", "decoder_model_int8.onnx", "vocab.txt")

        fun eligible(r: TextRegion) =
            r.text.count { it in '\u3040'..'\u30ff' || it in '\u4e00'..'\u9fff' } >= 3 &&
                r.lines.any { it.bottom - it.top > (it.right - it.left) * 1.5f }

        fun crops(frame: Bitmap, regions: List<TextRegion>): Map<Int, ByteArray> {
            val thumb = Bitmap.createBitmap(224, 224, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(thumb)
            val target = Rect(0, 0, 224, 224)
            val pixels = IntArray(224 * 224)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            return try {
                regions.indices
                    .asSequence()
                    .filter { eligible(regions[it]) }
                    .take(40)
                    .associateWith { index ->
                        val b = regions[index].box
                        val x = (b.left.toInt() - 5).coerceIn(0, frame.width - 1)
                        val y = (b.top.toInt() - 5).coerceIn(0, frame.height - 1)
                        val src =
                            Rect(
                                x,
                                y,
                                (b.right.toInt() + 5).coerceIn(x + 1, frame.width),
                                (b.bottom.toInt() + 5).coerceIn(y + 1, frame.height),
                            )
                        canvas.drawBitmap(frame, src, target, paint)
                        thumb.getPixels(pixels, 0, 224, 0, 0, 224, 224)
                        ByteArray(pixels.size) { i ->
                            val c = pixels[i]
                            ((77 * ((c shr 16) and 255) +
                                    150 * ((c shr 8) and 255) +
                                    29 * (c and 255)) shr 8)
                                .toByte()
                        }
                    }
            } finally {
                thumb.recycle()
            }
        }
    }
}
