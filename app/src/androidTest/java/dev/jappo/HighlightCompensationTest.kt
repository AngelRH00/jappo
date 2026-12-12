package dev.jappo

import android.graphics.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.jappo.capture.HighlightDrawable
import dev.jappo.capture.compensateHighlights
import dev.jappo.domain.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HighlightCompensationTest {
    @Test
    fun disjointDrawableAndDecoderAgreeIncludingCrossings() {
        val original = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
        val values = IntArray(160 * 160) { i -> Color.rgb(i % 256, (i * 3) % 256, (i * 7) % 256) }
        original.setPixels(values, 0, 160, 0, 0, 160, 160)
        val image = original.copy(Bitmap.Config.ARGB_8888, true)
        val boxes =
            listOf(
                PixelRect(10, 10, 110, 110),
                PixelRect(50, 50, 150, 150),
                PixelRect(10, 10, 110, 110),
            )
        val mask = HighlightMask(160, 160, boxes)
        val canvas = Canvas(image)
        mask.parts.forEach { HighlightDrawable(it, 0, 0).draw(canvas) }
        compensateHighlights(image, mask)
        val restored = IntArray(values.size)
        image.getPixels(restored, 0, 160, 0, 0, 160, 160)
        for (i in values.indices) for (shift in listOf(0, 8, 16)) {
            val error =
                kotlin.math.abs(
                    ((values[i] ushr shift) and 255) - ((restored[i] ushr shift) and 255)
                )
            assertTrue("Pixel $i channel $shift error $error", error <= 1)
        }
        image.recycle()
        original.recycle()
    }

    @Test
    fun compensatedJapaneseOcrMatchesOriginalFixture() =
        kotlinx.coroutines.runBlocking {
            val original = Bitmap.createBitmap(800, 300, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(original)
            canvas.drawColor(Color.WHITE)
            val paint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 54f
                }
            canvas.drawText("日本語の文章です", 30f, 90f, paint)
            canvas.drawText("画面の文字を読みます", 30f, 190f, paint)
            val corrected = original.copy(Bitmap.Config.ARGB_8888, true)
            val mask =
                HighlightMask(
                    800,
                    300,
                    listOf(PixelRect(45, 50, 360, 195), PixelRect(180, 70, 650, 210)),
                )
            val drawn = Canvas(corrected)
            mask.parts.forEach { HighlightDrawable(it, 0, 0).draw(drawn) }
            compensateHighlights(corrected, mask)
            val engine = dev.jappo.capture.OcrEngine()
            try {
                val baseline = engine.recognize(original, false).map { it.text }
                val result = engine.recognize(corrected, false).map { it.text }
                assertTrue(
                    "Fixture must actually recognize Japanese",
                    baseline.any { it.contains("日本") },
                )
                assertEquals(baseline, result)
            } finally {
                engine.release()
                original.recycle()
                corrected.recycle()
            }
        }
}
