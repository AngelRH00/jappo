package dev.jappo

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.jappo.domain.Reading
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReaderSmokeTest {
    @Test
    fun rendersKanaAndRomajiWithoutReplacingJapanese() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val activity =
            instrumentation.startActivitySync(
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        val state = (context.applicationContext as JappoApplication).state
        try {
            for (mode in listOf("kana", "romaji")) {
                instrumentation.runOnMainSync {
                    state.text = "日本語を読む。"
                    state.readings =
                        listOf(
                            Reading("日本語", "日本語", "ニホンゴ"),
                            Reading("を", "を", "ヲ"),
                            Reading("読む", "読む", "ヨム"),
                        )
                    state.wordIndex = 0
                    state.readingMode = mode
                    state.detail = true
                }
                instrumentation.waitForIdleSync()
                assertEquals("日本語を読む。", state.text)
                fun containsReading(
                    node: android.view.accessibility.AccessibilityNodeInfo?,
                    text: String,
                ): Boolean {
                    if (node == null) return false
                    if (node.text?.contains(text) == true) return true
                    return (0 until node.childCount).any {
                        containsReading(node.getChild(it), text)
                    }
                }
                val expected = if (mode == "kana") "にほんご" else "nihongo"
                val deadline = android.os.SystemClock.uptimeMillis() + 5000
                while (
                    !containsReading(instrumentation.uiAutomation.rootInActiveWindow, expected) &&
                        android.os.SystemClock.uptimeMillis() < deadline
                ) Thread.sleep(50)
                assertTrue(
                    "Reading must be visible: $expected",
                    containsReading(instrumentation.uiAutomation.rootInActiveWindow, expected),
                )
                Thread.sleep(100)
                val screen = instrumentation.uiAutomation.takeScreenshot()
                assertNotNull(screen)
                try {
                    File(context.filesDir, "reader-$mode.png").outputStream().use {
                        screen.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                    }
                } finally {
                    screen.recycle()
                }
            }
        } finally {
            instrumentation.runOnMainSync {
                state.detail = false
                activity.finish()
            }
        }
    }
}
