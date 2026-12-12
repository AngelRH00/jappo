package dev.jappo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.jappo.capture.OcrEngine
import dev.jappo.domain.mangaReadingOrder
import java.io.File
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OcrEvaluationTest {
    @Test
    fun evaluateProvidedImageAndRegions() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val source = File(context.filesDir, "ocr-evaluation.png")
        val spec = File(context.filesDir, "ocr-evaluation-regions.json")
        assumeTrue(
            "Provide a private local fixture and region specification",
            source.exists() && spec.exists(),
        )
        val original = BitmapFactory.decodeFile(source.path)
        assertNotNull(original)
        val engine =
            OcrEngine(
                if (InstrumentationRegistry.getArguments().getString("paddle") == "true") context
                else null
            )
        val output = JSONArray()
        suspend fun evaluate(
            name: String,
            bitmap: Bitmap,
            vertical: Boolean = false,
            manga: Boolean = false,
        ) {
            val start = System.nanoTime()
            val recognized =
                engine.recognize(
                    bitmap,
                    false,
                    if (vertical) dev.jappo.domain.OcrRegion(0f, 0f, 1f, 1f) else null,
                    vertical,
                    manga,
                )
            val regions = if (manga) mangaReadingOrder(recognized) else recognized
            output.put(
                JSONObject()
                    .put("variant", name)
                    .put("width", bitmap.width)
                    .put("height", bitmap.height)
                    .put("milliseconds", (System.nanoTime() - start) / 1_000_000)
                    .put(
                        "blocks",
                        JSONArray().apply {
                            regions.forEach { region ->
                                put(
                                    JSONObject()
                                        .put("text", region.text)
                                        .put(
                                            "box",
                                            JSONArray(
                                                listOf(
                                                    region.box.left,
                                                    region.box.top,
                                                    region.box.right,
                                                    region.box.bottom,
                                                )
                                            ),
                                        )
                                )
                            }
                        },
                    )
            )
        }
        try {
            evaluate("full", original)
            evaluate("full-manga", original, manga = true)
            val regions = JSONArray(spec.readText())
            for (i in 0 until regions.length()) {
                val region = regions.getJSONObject(i)
                val x = region.getInt("left")
                val y = region.getInt("top")
                val crop =
                    Bitmap.createBitmap(
                        original,
                        x,
                        y,
                        region.getInt("right") - x,
                        region.getInt("bottom") - y,
                    )
                try {
                    val name = region.getString("name")
                    File(context.filesDir, "ocr-crop-$i.png").outputStream().use {
                        crop.compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                    evaluate("$name-1x", crop)
                    evaluate("$name-vertical", crop, true)
                    val selected =
                        engine.recognize(
                            original,
                            false,
                            dev.jappo.domain.OcrRegion(
                                x.toFloat() / original.width,
                                y.toFloat() / original.height,
                                region.getInt("right").toFloat() / original.width,
                                region.getInt("bottom").toFloat() / original.height,
                            ),
                            true,
                        )
                    assertTrue(selected.isNotEmpty())
                    selected.forEach { block ->
                        assertTrue(block.box.left >= x && block.box.top >= y)
                        assertTrue(block.box.right <= region.getInt("right"))
                        assertTrue(block.box.bottom <= region.getInt("bottom"))
                    }
                    for (scale in listOf(2, 4)) {
                        val enlarged =
                            Bitmap.createScaledBitmap(
                                crop,
                                crop.width * scale,
                                crop.height * scale,
                                true,
                            )
                        try {
                            evaluate("$name-${scale}x", enlarged)
                        } finally {
                            enlarged.recycle()
                        }
                    }
                } finally {
                    if (crop !== original) crop.recycle()
                }
            }
            File(context.filesDir, "ocr-evaluation-result.json").writeText(output.toString(2))
            assertEquals(2 + regions.length() * 4, output.length())
        } finally {
            engine.release()
            original.recycle()
        }
    }
}
