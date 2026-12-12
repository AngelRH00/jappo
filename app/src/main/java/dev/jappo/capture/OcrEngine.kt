package dev.jappo.capture

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import dev.jappo.domain.*
import dev.jappo.language.awaitNativeCompletion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class OcrEngine(context: android.content.Context? = null) {
    private val paddle = context?.let { PaddleDialogue(it.applicationContext) }

    private fun readHorizontal(
        frame: Bitmap,
        lines: List<com.google.mlkit.vision.text.Text.Line>,
        fallback: String,
    ): String {
        val engine = paddle?.takeIf { it.available } ?: return fallback
        return try {
            lines
                .map { line ->
                    val bounds = line.boundingBox
                    if (bounds == null || line.text.length < 3) line.text
                    else engine.read(frame, bounds).ifBlank { line.text }
                }
                .takeIf { it.isNotEmpty() }
                ?.joinToString("\n") ?: fallback
        } catch (_: Exception) {
            fallback
        } catch (_: LinkageError) {
            fallback
        }
    }

    private val recognizer =
        ManagedResource(
            create = { TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build()) },
            close = { it.close() },
        )

    suspend fun recognize(
        bitmap: Bitmap,
        lowerRegion: Boolean,
        region: OcrRegion? = null,
        vertical: Boolean = false,
        manga: Boolean = false,
    ): List<TextRegion> =
        withContext(Dispatchers.Default) {
            val area =
                (region ?: OcrRegion(0f, if (lowerRegion) 0.5f else 0f, 1f, 1f)).pixels(
                    bitmap.width,
                    bitmap.height,
                )
            var cropped: Bitmap? = null
            try {
                val x = area.left.toInt()
                val y = area.top.toInt()
                val w = (area.right - area.left).toInt()
                val h = (area.bottom - area.top).toInt()
                val input =
                    if (x != 0 || y != 0 || w != bitmap.width || h != bitmap.height)
                        Bitmap.createBitmap(bitmap, x, y, w, h).also { cropped = it }
                    else bitmap
                recognizer.use { client ->
                    val result =
                        client.process(InputImage.fromBitmap(input, 0)).awaitNativeCompletion()
                    fun box(bounds: android.graphics.Rect) =
                        Box(
                            (bounds.left + x).toFloat(),
                            (bounds.top + y).toFloat(),
                            (bounds.right + x).toFloat(),
                            (bounds.bottom + y).toFloat(),
                        )
                    if (vertical && region != null) {
                        val lines =
                            result.textBlocks
                                .flatMap { it.lines }
                                .mapNotNull { line ->
                                    line.boundingBox?.let { bounds -> line.text to box(bounds) }
                                }
                                .sortedWith(
                                    compareByDescending<Pair<String, Box>> {
                                            (it.second.left + it.second.right) / 2f
                                        }
                                        .thenBy { it.second.top }
                                )
                        if (lines.isEmpty()) emptyList()
                        else
                            listOf(
                                TextRegion(
                                    lines.joinToString("\n") { it.first },
                                    Box(
                                        lines.minOf { it.second.left },
                                        lines.minOf { it.second.top },
                                        lines.maxOf { it.second.right },
                                        lines.maxOf { it.second.bottom },
                                    ),
                                    lines.map { it.second },
                                )
                            )
                    } else
                        result.textBlocks.mapNotNull { block ->
                            block.boundingBox?.let { bounds ->
                                TextRegion(
                                    if (manga) block.text
                                    else readHorizontal(input, block.lines, block.text),
                                    box(bounds),
                                    block.lines.mapNotNull { line ->
                                        line.boundingBox?.let { box(it) }
                                    },
                                    if (manga)
                                        block.lines.mapNotNull { line ->
                                            line.boundingBox?.let { TextLine(line.text, box(it)) }
                                        }
                                    else emptyList(),
                                )
                            }
                        }
                }
            } finally {
                cropped?.recycle()
            }
        }

    suspend fun release() =
        withContext(Dispatchers.Default) {
            recognizer.release()
            paddle?.close()
        }
}
