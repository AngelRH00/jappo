package dev.jappo

import android.content.Intent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.jappo.domain.*
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReaderNavigationTest {
    @Test
    fun dpadKeyNavigatesBeforeComposeFocus() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val activity =
            instrumentation.startActivitySync(
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        val state = (context.applicationContext as JappoApplication).state
        try {
            instrumentation.runOnMainSync {
                state.detail = false
                state.status = ""
                state.scan =
                    Scan(
                        901,
                        1080,
                        1920,
                        (0 until 3).map { TextRegion("Phrase $it", Box(0f, 0f, 10f, 10f)) },
                    )
                state.selected = 0
            }
            instrumentation.waitForIdleSync()
            instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_DPAD_DOWN)
            instrumentation.waitForIdleSync()
            assertEquals(1, state.selected)
            Thread.sleep(250)
            instrumentation.runOnMainSync {
                val now = android.os.SystemClock.uptimeMillis()
                val properties = android.view.MotionEvent.PointerProperties().apply { id = 0 }
                val coords =
                    android.view.MotionEvent.PointerCoords().apply {
                        setAxisValue(android.view.MotionEvent.AXIS_HAT_Y, 1f)
                    }
                val event =
                    android.view.MotionEvent.obtain(
                        now,
                        now,
                        android.view.MotionEvent.ACTION_MOVE,
                        1,
                        arrayOf(properties),
                        arrayOf(coords),
                        0,
                        0,
                        1f,
                        1f,
                        0,
                        0,
                        android.view.InputDevice.SOURCE_DPAD,
                        0,
                    )
                try {
                    activity.window.callback.dispatchGenericMotionEvent(event)
                } finally {
                    event.recycle()
                }
            }
            assertEquals(2, state.selected)
        } finally {
            instrumentation.runOnMainSync {
                state.scan = null
                activity.finish()
            }
        }
    }

    @Test
    fun selectedListItemBecomesVisible() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val activity =
            instrumentation.startActivitySync(
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        val state = (context.applicationContext as JappoApplication).state
        try {
            instrumentation.runOnMainSync {
                state.detail = false
                state.status = ""
                state.scan =
                    Scan(
                        900,
                        1080,
                        1920,
                        (0 until 30).map { TextRegion("Test line $it", Box(0f, 0f, 20f, 20f)) },
                    )
                state.selected = 0
            }
            instrumentation.waitForIdleSync()
            instrumentation.runOnMainSync { state.selected = 29 }
            fun visible(node: AccessibilityNodeInfo?): Boolean {
                if (node == null) return false
                if (node.text?.contains("30. Test line 29") == true && node.isVisibleToUser)
                    return true
                return (0 until node.childCount).any { visible(node.getChild(it)) }
            }
            val deadline = android.os.SystemClock.uptimeMillis() + 7000
            while (
                !visible(instrumentation.uiAutomation.rootInActiveWindow) &&
                    android.os.SystemClock.uptimeMillis() < deadline
            ) Thread.sleep(100)
            assertTrue(
                "Selected bottom item must scroll into view",
                visible(instrumentation.uiAutomation.rootInActiveWindow),
            )
        } finally {
            instrumentation.runOnMainSync {
                state.scan = null
                activity.finish()
            }
        }
    }

    @Test
    fun diagnosticProviderOnlySharesReportDirectory() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.cacheDir, "diagnostics").apply { mkdirs() }
        val report = File(directory, "test.txt").apply { writeText(ScanDiagnostics().report()) }
        val uri =
            androidx.core.content.FileProvider.getUriForFile(
                context,
                context.packageName + ".diagnostics",
                report,
            )
        assertTrue(
            context.contentResolver
                .openInputStream(uri)!!
                .bufferedReader()
                .use { it.readText() }
                .contains("No images")
        )
        try {
            androidx.core.content.FileProvider.getUriForFile(
                context,
                context.packageName + ".diagnostics",
                File(context.filesDir, "private.txt"),
            )
            fail("Other app files must not be shareable")
        } catch (_: IllegalArgumentException) {}
        report.delete()
    }
}
