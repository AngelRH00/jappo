package dev.jappo

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.runtime.*
import dev.jappo.capture.OcrEngine
import dev.jappo.domain.*
import dev.jappo.language.LanguageEngine
import kotlinx.coroutines.*

class AppState(application: Application) {
    private val prefs = application.getSharedPreferences("settings", 0)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val ocr = OcrEngine(application)
    private val mangaRefiner = dev.jappo.capture.MangaRefiner(application)
    val mangaRefinementAvailable
        get() = mangaRefiner.available

    var mangaRefinement by mutableStateOf(prefs.getBoolean("mangaRefinement", true))
        private set

    var refining by mutableStateOf(false)
        private set

    private var refineJob: Job? = null
    private val crops = linkedMapOf<Long, Map<Int, ByteArray>>()
    private val refined = linkedMapOf<Pair<Long, Int>, String>()

    fun updateMangaRefinement(enabled: Boolean) {
        mangaRefinement = enabled
        prefs.edit().putBoolean("mangaRefinement", enabled).apply()
        cancelRefinement()
        if (!enabled) {
            crops.clear()
            refined.clear()
            scope.launch { mangaRefiner.release() }
        }
        invalidateDetection()
    }

    fun cancelRefinement() {
        refineJob?.cancel()
        refining = false
    }

    private fun refine(snapshot: Scan, index: Int, original: String) {
        val inputs = crops[snapshot.id] ?: return
        val version = consultationVersion
        fun valid() =
            detail &&
                scan === snapshot &&
                selected == index &&
                consultationRevision.accepts(version) &&
                mangaPage &&
                mangaRefinement
        refining = index in inputs && (snapshot.id to index) !in refined
        refineJob =
            scope.launch {
                try {
                    for (i in listOf(index, index + 1)) {
                        if (!valid()) break
                        val input = inputs[i] ?: continue
                        val key = snapshot.id to i
                        val source = snapshot.regions[i].text
                        val candidate =
                            refined[key]
                                ?: mangaRefiner
                                    .recognize(input)
                                    .let {
                                        if (
                                            it.isNotBlank() &&
                                                it.length in
                                                    (source.length / 2)..(source.length * 2)
                                        )
                                            it
                                        else source
                                    }
                                    .also {
                                        if (refined.size >= 80) refined.remove(refined.keys.first())
                                        refined[key] = it
                                    }
                        if (i == index && valid()) {
                            refining = false
                            if (text == original && text != candidate) {
                                text = candidate
                                analyze()
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    diagnostics.add("manga_refine_failed")
                } finally {
                    if (valid()) refining = false
                }
            }
    }

    val diagnostics = ScanDiagnostics()
    private var readerCount = 0
    private var idleRelease: Job? = null
    val readerVisible: Boolean
        get() = readerCount > 0

    private var ocrGeneration = 0L
    val language = LanguageEngine(application)
    var status by
        mutableStateOf("Start capture to read another app. R1 captures when Jappo has focus.")
    var capturing by mutableStateOf(false)
    var captureDisplayId by mutableIntStateOf(-1)
    var immersive by mutableStateOf(prefs.getBoolean("immersive", false))
    var highlights by mutableStateOf(true)
    var steadyHighlights by mutableStateOf(prefs.getBoolean("steadyHighlights", true))
    var steadyHighlightsAction: (() -> Unit)? = null
    var overlayDiagnostics by mutableStateOf("No overlay geometry yet")
    var highlightAction: (() -> Unit)? = null

    fun toggleHighlights() {
        highlights = !highlights
        highlightAction?.invoke()
    }

    var busy by mutableStateOf(false)
    var auto by mutableStateOf(false)
    var followLiveReader by mutableStateOf(prefs.getBoolean("followLiveReader", false))
        private set

    private var followJob: Job? = null

    fun updateFollowLiveReader(enabled: Boolean) {
        followLiveReader = enabled
        prefs.edit().putBoolean("followLiveReader", enabled).apply()
        followJob?.cancel()
        consultationRevision.change()
        if (enabled && auto) liveScan?.let { scheduleFollow(it, consultationVersion) }
    }

    private fun scheduleFollow(snapshot: Scan, version: Long) {
        followJob?.cancel()
        if (snapshot.regions.isEmpty()) return
        followJob =
            scope.launch {
                // Unchanged frames are intentionally not sent to OCR a second time.
                delay(450)
                if (
                    !auto ||
                        !followLiveReader ||
                        liveScan !== snapshot ||
                        !consultationRevision.accepts(version)
                )
                    return@launch
                val previous = scan?.takeIf { detail }?.regions?.getOrNull(selected)
                val normal = followRegionIndex(snapshot.regions, previous)
                val eligible = crops[snapshot.id]
                val index =
                    if (eligible.isNullOrEmpty() || normal in eligible) normal
                    else eligible.keys.first()
                if (index < 0) return@launch
                val updated = snapshot.regions[index].text != text || !detail
                scan = snapshot
                if (updated) select(index)
                else {
                    selected = index
                    if (mangaPage && mangaRefinement) {
                        cancelRefinement()
                        refine(snapshot, index, text)
                    }
                }
            }
    }

    var lowerRegion by mutableStateOf(prefs.getBoolean("lowerRegion", false))
    var scan by mutableStateOf<Scan?>(null)
    var liveScan by mutableStateOf<Scan?>(null)
    var liveStatus by mutableStateOf("Live detection idle")
    var readerOrientation by
        mutableStateOf(
            (prefs.getString("orientation", "follow") ?: "follow").let {
                if (it == "system") "follow" else it
            }
        )
    var calibration by mutableStateOf<ControlCalibration?>(null)
    val controlProfiles =
        mutableStateMapOf<Int, ControlProfile>().apply {
            for (rotation in 0..3) ControlProfile.decode(
                    prefs.getString("controls_$rotation", null)
                )
                ?.let { put(rotation, it) }
        }

    fun resetControls(rotation: Int) {
        controlProfiles.remove(rotation)
        prefs.edit().remove("controls_$rotation").apply()
    }

    fun storeControls(rotation: Int, profile: ControlProfile) {
        controlProfiles[rotation] = profile
        prefs.edit().putString("controls_$rotation", profile.encode()).apply()
    }

    var mangaPage by mutableStateOf(prefs.getBoolean("mangaPage", false))
    var ocrRegion by mutableStateOf<OcrRegion?>(null)
    var verticalRegion by mutableStateOf(false)
    var selectingRegion by mutableStateOf(false)
    var selectRegionAction: (() -> Unit)? = null
    var cancelRegionAction: (() -> Unit)? = null

    fun setRegion(region: OcrRegion?) {
        ocrRegion = region
        if (region == null) verticalRegion = false
        invalidateDetection()
        status =
            if (region == null) "OCR region cleared." else "OCR region selected. R1 registers it."
    }

    var readingMode by mutableStateOf(prefs.getString("readingMode", "kana") ?: "kana")
    private val liveDetection = LiveDetection()
    private val consultationRevision = ConsultationRevision()

    fun invalidateDetection() {
        ocrGeneration++
        followJob?.cancel()
        cancelRefinement()
        liveDetection.clear()
        liveScan = null
        liveStatus = "Waiting for a new frame"
        overlayAction?.invoke(null)
    }

    fun selectSnapshot(snapshot: Scan, index: Int) {
        if (snapshot.regions.getOrNull(index) == null) return
        scan = snapshot
        select(index)
    }

    var selected by mutableIntStateOf(0)
    var detail by mutableStateOf(false)
    var text by mutableStateOf("")
    var translated by mutableStateOf("")
    var readings by mutableStateOf<List<Reading>>(emptyList())
    var wordIndex by mutableIntStateOf(0)
    var definition by mutableStateOf("")
    var kanji by mutableStateOf("")
    var tab by mutableIntStateOf(0)
    var target by mutableStateOf(prefs.getString("target", "en") ?: "en")
    var wifiOnly by mutableStateOf(prefs.getBoolean("wifi", true))
    var hideDownloadPrompt by mutableStateOf(prefs.getBoolean("hideDownload", false))
    var downloading by mutableStateOf(false)
    var inputStatus by mutableStateOf("No controller input yet")
    var automaticAction: (() -> Unit)? = null
    var captureAction: (() -> Unit)? = null
    var stopAction: (() -> Unit)? = null
    var overlayAction: ((Scan?) -> Unit)? = null
    var scrollAction: ((Int) -> Unit)? = null
    private var lookupJob: Job? = null
    private var wordJob: Job? = null
    private var sequence = 0L

    fun saveSettings() {
        prefs
            .edit()
            .putString("orientation", readerOrientation)
            .putBoolean("mangaPage", mangaPage)
            .putBoolean("steadyHighlights", steadyHighlights)
            .putString("readingMode", readingMode)
            .putBoolean("immersive", immersive)
            .putBoolean("lowerRegion", lowerRegion)
            .putString("target", target)
            .putBoolean("wifi", wifiOnly)
            .putBoolean("hideDownload", hideDownloadPrompt)
            .apply()
    }

    fun setAutomatic(enabled: Boolean) {
        auto = enabled
        automaticAction?.invoke()
    }

    fun capture() {
        val action = captureAction
        if (action == null) status = "Start screen capture first."
        else {
            consultationRevision.change()
            cancelRefinement()
            action()
        }
    }

    val consultationVersion: Long
        get() = consultationRevision.value

    fun process(
        bitmap: Bitmap,
        showOverlay: Boolean = true,
        automatic: Boolean = false,
        expectedConsultation: Long = consultationRevision.value,
    ) {
        if (busy) {
            bitmap.recycle()
            return
        }
        busy = true
        val generation = ocrGeneration
        val region = lowerRegion
        val area = if (showOverlay) ocrRegion else null
        val vertical = showOverlay && verticalRegion
        val manga = mangaPage
        scope.launch {
            try {
                val started = android.os.SystemClock.elapsedRealtime()
                diagnostics.add("ocr_started")
                val recognized = ocr.recognize(bitmap, region, area, vertical, manga)
                val regions = if (manga) mangaReadingOrder(recognized) else recognized
                diagnostics.add("ocr_ms_total", android.os.SystemClock.elapsedRealtime() - started)
                diagnostics.add("ocr_completed")
                if (generation != ocrGeneration) return@launch
                val next = Scan(++sequence, bitmap.width, bitmap.height, regions)
                if (
                    manga &&
                        mangaRefinement &&
                        mangaRefinementAvailable &&
                        (!automatic || liveScan?.regions != regions)
                ) {
                    val inputs =
                        withContext(Dispatchers.Default) {
                            dev.jappo.capture.MangaRefiner.crops(bitmap, regions)
                        }
                    if (generation != ocrGeneration) return@launch
                    crops[next.id] = inputs
                    val retained = setOf(next.id, scan?.id, liveScan?.id)
                    crops.keys.retainAll(retained)
                    refined.keys.retainAll { it.first in retained }
                }
                if (showOverlay) {
                    val previous = liveScan
                    liveScan = liveDetection.update(next, manual = !automatic)
                    liveStatus =
                        "${liveScan?.regions?.size ?: 0} live blocks · R1 registers; tap a highlight to consult"
                    if (previous !== liveScan) {
                        diagnostics.add("overlay_result_updates")
                        overlayAction?.invoke(liveScan)
                        followJob?.cancel()
                    }
                    if (
                        automatic &&
                            auto &&
                            followLiveReader &&
                            consultationRevision.accepts(expectedConsultation) &&
                            (previous !== liveScan || followJob == null)
                    ) {
                        liveScan?.let { scheduleFollow(it, expectedConsultation) }
                    }
                }
                if (!automatic && consultationRevision.accepts(expectedConsultation))
                    applyScan(next)
            } catch (error: Exception) {
                if (automatic) liveStatus = "Live OCR unavailable: ${error.message}"
                else status = "OCR failed: ${error.message}"
            } finally {
                bitmap.recycle()
                busy = false
            }
        }
    }

    private fun applyScan(value: Scan) {
        consultationRevision.change()
        cancelRefinement()
        lookupJob?.cancel()
        wordJob?.cancel()
        scan = value
        selected = 0
        detail = false
        status = "${value.regions.size} text blocks registered. Select a block to consult."
    }

    fun select(index: Int) {
        val region = scan?.regions?.getOrNull(index) ?: return
        consultationRevision.change()
        cancelRefinement()
        selected = index
        detail = true
        val snapshot = scan ?: return
        val canRefine = mangaPage && mangaRefinement && mangaRefinementAvailable
        text = if (canRefine) refined[snapshot.id to index] ?: region.text else region.text
        tab = 0
        analyze()
        if (canRefine) refine(snapshot, index, region.text)
    }

    fun analyze() {
        lookupJob?.cancel()
        wordJob?.cancel()
        val query = text
        val destination = target
        readings = emptyList()
        translated = "Processing…"
        definition = ""
        kanji = ""
        lookupJob =
            scope.launch {
                try {
                    readings = language.readings(query)
                    wordIndex = 0
                    lookupWord()
                    translated = language.translate(query, destination)
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (error: Exception) {
                    translated = "Analysis unavailable: ${error.message}"
                }
            }
    }

    fun lookupWord() {
        wordJob?.cancel()
        val word = readings.getOrNull(wordIndex) ?: return
        definition = "Loading…"
        kanji = ""
        wordJob =
            scope.launch {
                try {
                    definition = language.definition(word)
                    kanji = language.kanji(word.surface)
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (error: Exception) {
                    definition = "Dictionary unavailable: ${error.message}"
                }
            }
    }

    fun movePhrase(delta: Int) {
        val size = scan?.regions?.size ?: 0
        if (size == 0) return
        val next = (selected + delta).coerceIn(0, size - 1)
        if (next != selected) select(next)
    }

    fun move(delta: Int) {
        if (detail) {
            wordIndex = wrapIndex(wordIndex, delta, readings.size)
            lookupWord()
        } else selected = wrapIndex(selected, delta, scan?.regions?.size ?: 0)
    }

    fun back(): Boolean {
        if (!detail) return false
        consultationRevision.change()
        cancelRefinement()
        detail = false
        lookupJob?.cancel()
        wordJob?.cancel()
        return true
    }

    fun download() {
        if (downloading) return
        downloading = true
        scope.launch {
            try {
                language.download(target, wifiOnly)
                status = "Translation models ready for offline use."
                if (detail) analyze()
            } catch (error: Exception) {
                status = "Download failed: ${error.message}"
            } finally {
                downloading = false
            }
        }
    }

    fun deleteModels() {
        scope.launch {
            try {
                language.deleteModels()
                status = "Translation models removed."
            } catch (error: Exception) {
                status = "Could not remove models: ${error.message}"
            }
        }
    }

    fun readerOpened() {
        readerCount++
        idleRelease?.cancel()
    }

    fun readerClosed() {
        readerCount = (readerCount - 1).coerceAtLeast(0)
        if (readerCount == 0) {
            idleRelease?.cancel()
            idleRelease =
                scope.launch {
                    delay(30_000)
                    if (readerCount == 0) releaseIdleResources()
                }
        }
    }

    fun releaseIdleResources() {
        ocrGeneration++
        if (readerCount == 0) {
            lookupJob?.cancel()
            wordJob?.cancel()
            cancelRefinement()
            crops.clear()
            refined.clear()
        }
        scope.launch {
            try {
                try {
                    ocr.release()
                } finally {
                    if (readerCount == 0) {
                        mangaRefiner.release()
                        language.release()
                    }
                }
            } catch (error: Exception) {
                status = "Resource release failed: ${error.message}"
            }
        }
    }
}

class JappoApplication : Application() {
    val state by lazy { AppState(this) }
}
