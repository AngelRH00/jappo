package dev.jappo

import android.graphics.BitmapFactory
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class MangaRefinementTest {
    @Test
    fun automaticRefinesAndKeepsExplicitSelection() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as JappoApplication
        val fixture = File(app.filesDir, "manga-refinement-fixture.png")
        val s = AppState(app)
        assumeTrue(s.mangaRefinementAvailable && fixture.isFile)
        withContext(Dispatchers.Main) {
            val prefs = app.getSharedPreferences("settings", 0)
            val old = prefs.getBoolean("followLiveReader", false)
            try {
                s.mangaPage = true
                s.setAutomatic(true)
                s.updateFollowLiveReader(true)
                s.process(BitmapFactory.decodeFile(fixture.path), automatic = true)
                withTimeout(12000) { while (!s.detail || s.refining || s.busy) delay(30) }
                assertTrue(s.text.contains("黙って降参しろよ"))
                val snapshot = checkNotNull(s.scan)
                delay(750)
                s.movePhrase(1)
                assertFalse("Next region should already be cached", s.refining)
                assertTrue(s.text.contains("納得出来るか"))
                s.selectSnapshot(snapshot, 4)
                s.selectSnapshot(snapshot, 3)
                withTimeout(8000) { while (s.refining) delay(30) }
                assertTrue(s.text.contains("プロじゃないもん"))
                s.updateFollowLiveReader(false)
                val pinned = s.text
                s.process(BitmapFactory.decodeFile(fixture.path), automatic = true)
                withTimeout(8000) { while (s.busy) delay(30) }
                delay(600)
                assertEquals(pinned, s.text)
            } finally {
                s.back()
                prefs.edit().putBoolean("followLiveReader", old).apply()
                s.releaseIdleResources()
            }
        }
    }
}
