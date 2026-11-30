package dev.jappo.capture

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import dev.jappo.domain.Box
import dev.jappo.domain.ManagedResource
import dev.jappo.domain.TextRegion
import dev.jappo.language.awaitNativeCompletion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class OcrEngine {
    private val recognizer =
        ManagedResource(
            create = { TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build()) },
            close = { it.close() },
        )

    suspend fun recognize(bitmap: Bitmap, lowerRegion: Boolean): List<TextRegion> =
        withContext(Dispatchers.Default) {
            var cropped: Bitmap? = null
            try {
                val top = if (lowerRegion) bitmap.height / 2 else 0
                val input =
                    if (top > 0)
                        Bitmap.createBitmap(bitmap, 0, top, bitmap.width, bitmap.height - top)
                            .also { cropped = it }
                    else bitmap
                recognizer.use { client ->
                    val result =
                        client.process(InputImage.fromBitmap(input, 0)).awaitNativeCompletion()
                    result.textBlocks.mapNotNull { block ->
                        block.boundingBox?.let { box ->
                            TextRegion(
                                block.text,
                                Box(
                                    box.left.toFloat(),
                                    (box.top + top).toFloat(),
                                    box.right.toFloat(),
                                    (box.bottom + top).toFloat(),
                                ),
                                block.lines.mapNotNull { line ->
                                    line.boundingBox?.let { bounds ->
                                        Box(
                                            bounds.left.toFloat(),
                                            (bounds.top + top).toFloat(),
                                            bounds.right.toFloat(),
                                            (bounds.bottom + top).toFloat(),
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            } finally {
                cropped?.recycle()
            }
        }

    suspend fun release() = withContext(Dispatchers.Default) { recognizer.release() }
}
