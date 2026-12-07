package dev.jappo.capture

import android.app.*
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import dev.jappo.JappoApplication
import dev.jappo.MainActivity
import dev.jappo.domain.CaptureBudget

class CaptureService : Service() {
    private data class FrameRequest(
        val generation: Long,
        val automatic: Boolean,
        val consultationVersion: Long,
        val mask: dev.jappo.domain.HighlightMask? = null,
        val notBeforeNs: Long = 0,
    )

    private val state
        get() = (application as JappoApplication).state

    private val main = Handler(Looper.getMainLooper())
    private val worker = HandlerThread("Jappo-frame-decoder")
    private lateinit var frames: Handler
    private lateinit var overlays: OverlayController
    private lateinit var regionSelector: RegionSelector
    private val decoder = FrameDecoder()
    private val changeGate = dev.jappo.domain.FrameChangeGate()
    @Volatile private var captureStartedAt = 0L
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    @Volatile private var reader: ImageReader? = null
    @Volatile private var pending: FrameRequest? = null
    private var scheduled: FrameRequest? = null
    private var generation = 0L
    private var requestActive = false
    private var stopped = false
    private val captureGeometry by lazy { CaptureDisplaySource(this) }
    private var geometry: CaptureDisplay? = null
    private var manualVersion: Long? = null
    private val displayListener =
        object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(id: Int) {
                if (id == android.view.Display.DEFAULT_DISPLAY) ensureGeometry()
            }

            override fun onDisplayChanged(id: Int) {
                if (id == android.view.Display.DEFAULT_DISPLAY) ensureGeometry()
            }

            override fun onDisplayRemoved(id: Int) {
                if (id == android.view.Display.DEFAULT_DISPLAY) stopSelf()
            }
        }

    private fun ensureGeometry(): Boolean {
        if (stopped || projection == null) return false
        return try {
            val next = captureGeometry.read()
            val previous = geometry
            if (
                previous == null ||
                    next.id != previous.id ||
                    next.width != previous.width ||
                    next.height != previous.height ||
                    next.rotation != previous.rotation ||
                    next.densityDpi != previous.densityDpi
            ) {
                regionSelector.close()
                state.selectingRegion = false
                state.setRegion(null)
                overlayScan = null
                overlays.clear()
                configureReader()
            }
            true
        } catch (error: Exception) {
            state.status = "Display unavailable: restart capture. ${error.message}"
            stopSelf()
            false
        }
    }

    private val revealAfterFrame =
        android.view.Choreographer.FrameCallback {
            if (!stopped && scheduled != null) {
                android.view.Choreographer.getInstance().postFrameCallback(attachAfterHiddenFrame)
            }
        }
    private val attachAfterHiddenFrame =
        android.view.Choreographer.FrameCallback {
            if (!stopped && scheduled != null) attachSurface.run()
        }

    private val projectionCallback =
        object : MediaProjection.Callback() {
            override fun onStop() {
                stopSelf()
            }
        }
    private var overlayScan: dev.jappo.domain.Scan? = null

    private fun restoreOverlays() {
        if (!stopped && !requestActive) {
            overlays.setCompensated(state.steadyHighlights)
            overlays.show(if (state.highlights) overlayScan else null)
            if (state.highlights) overlays.resumeAfterCapture()
        }
    }

    private val attachSurface = Runnable {
        val request = scheduled
        val source = reader
        if (!stopped && request != null && source != null) {
            frames.post {
                runCatching { source.acquireLatestImage()?.close() }
                main.post {
                    if (!stopped && request.generation == generation && source === reader) {
                        scheduled = null
                        try {
                            pending =
                                request.copy(
                                    notBeforeNs = System.nanoTime(),
                                    mask =
                                        if (state.steadyHighlights && state.highlights)
                                            overlays.captureMask()
                                        else null,
                                )
                            virtualDisplay?.surface = source.surface
                        } catch (error: Exception) {
                            if (state.steadyHighlights) {
                                state.auto = false
                                main.removeCallbacks(autoTick)
                            }
                            failRequest("Cannot attach capture surface: ${error.message}")
                        }
                    }
                }
            }
        }
    }
    private val frameTimeout = Runnable {
        if (requestActive) {
            state.diagnostics.add("frame_timeouts")
            if (state.steadyHighlights) {
                state.auto = false
                main.removeCallbacks(autoTick)
            }
            failRequest("No fresh frame received. Try Capture again.")
        }
    }
    private val autoTick =
        object : Runnable {
            override fun run() {
                if (stopped) return
                if (projection != null && !ensureGeometry()) return
                val power = getSystemService(PowerManager::class.java)
                val thermal = thermalStatus(power)
                val queued = manualVersion
                if (queued != null && queued != state.consultationVersion) manualVersion = null
                if (manualVersion != null && !state.busy && !requestActive) {
                    requestFrame(automatic = false)
                } else if (
                    state.auto &&
                        CaptureBudget.automaticAllowed(
                            power.isInteractive && state.readerVisible,
                            state.busy || requestActive,
                            thermal,
                        )
                ) {
                    requestFrame(automatic = true)
                }
                main.postDelayed(this, CaptureBudget.interval(thermal))
            }
        }

    override fun onBind(intent: Intent?) = null

    override fun onCreate() {
        super.onCreate()
        worker.start()
        frames = Handler(worker.looper)
        val readerState = state
        overlays =
            OverlayController(this, { readerState.overlayDiagnostics = it }) { snapshot, index ->
                manualVersion = null
                readerState.selectSnapshot(snapshot, index)
            }
        getSystemService(DisplayManager::class.java).registerDisplayListener(displayListener, main)
        regionSelector =
            RegionSelector(this) { region ->
                state.selectingRegion = false
                state.setRegion(region)
            }
        state.selectRegionAction = {
            if (!android.provider.Settings.canDrawOverlays(this))
                state.status = "Allow upper-screen highlights first."
            else {
                invalidateRequest()
                state.invalidateDetection()
                overlays.clear()
                try {
                    state.selectingRegion = true
                    regionSelector.open()
                } catch (error: RuntimeException) {
                    state.selectingRegion = false
                    state.status = "Cannot select region: ${error.message}"
                }
            }
        }
        state.cancelRegionAction = {
            regionSelector.close()
            state.selectingRegion = false
        }
        state.highlightAction = {
            invalidateRequest()
            if (state.highlights) restoreOverlays() else overlays.clear()
        }
        state.steadyHighlightsAction = {
            invalidateRequest()
            changeGateReset()
            restoreOverlays()
        }
        startCaptureNotification()
        state.automaticAction = {
            main.removeCallbacks(autoTick)
            if (!state.auto) invalidateRequest()
            if (!state.auto) {
                state.invalidateDetection()
                overlayScan = null
                overlays.clear()
            }
            main.post(autoTick)
        }
        state.captureAction = {
            manualVersion = state.consultationVersion
            if (state.busy || requestActive)
                state.status = "Capture queued until current recognition finishes."
            requestFrame(automatic = false)
        }
        state.stopAction = { stopSelf() }
        state.overlayAction = { scan ->
            overlayScan = scan
            restoreOverlays()
        }
    }

    private fun startCaptureNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("capture", "Screen capture", NotificationManager.IMPORTANCE_LOW)
        )
        val open =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        val stop =
            PendingIntent.getService(
                this,
                1,
                Intent(this, CaptureService::class.java).setAction("STOP"),
                PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            Notification.Builder(this, "capture")
                .setContentTitle("Jappo capture active")
                .setContentText("Capture is sampled, not recorded. Stop when finished.")
                .setSmallIcon(android.R.drawable.ic_menu_camera)
                .setContentIntent(open)
                .addAction(Notification.Action.Builder(null, "Stop", stop).build())
                .setOngoing(true)
                .build()
        startForeground(1, notification)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP") {
            stopSelf()
            return START_NOT_STICKY
        }
        if (projection != null) return START_NOT_STICKY
        @Suppress("DEPRECATION") val permission = intent?.getParcelableExtra<Intent>("permission")
        if (permission == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            projection =
                getSystemService(MediaProjectionManager::class.java)
                    .getMediaProjection(Activity.RESULT_OK, permission)
            projection!!.registerCallback(projectionCallback, main)
            configureReader()
            state.captureDisplayId = virtualDisplay?.display?.displayId ?: -1
            state.capturing = true
            state.status = "Capture ready. R1 captures when Jappo has focus."
            main.removeCallbacks(autoTick)
            main.post(autoTick)
        } catch (error: Exception) {
            state.status = "Capture failed: ${error.message}"
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun configureReader() {
        invalidateRequest()
        val metrics = captureGeometry.read()
        geometry = metrics
        val previous = reader
        previous?.setOnImageAvailableListener(null, null)
        frames.post { cleanup { previous?.close() } }
        reader =
            ImageReader.newInstance(metrics.width, metrics.height, PixelFormat.RGBA_8888, 2).apply {
                setOnImageAvailableListener({ source -> consume(source) }, frames)
            }
        if (virtualDisplay == null) {
            virtualDisplay =
                projection!!.createVirtualDisplay(
                    "Jappo",
                    metrics.width,
                    metrics.height,
                    metrics.densityDpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    null,
                    null,
                    main,
                )
        } else {
            virtualDisplay!!.resize(metrics.width, metrics.height, metrics.densityDpi)
        }
    }

    private fun requestFrame(automatic: Boolean) {
        if (stopped || projection == null || !ensureGeometry()) return
        if (state.busy || requestActive || state.selectingRegion) return
        if (thermalStatus(getSystemService(PowerManager::class.java)) >= 4) {
            state.status = "Capture paused: Android reports critical thermal pressure."
            manualVersion = null
            return
        }
        state.diagnostics.add(if (automatic) "automatic_requests" else "manual_requests")
        state.diagnostics.add(
            if (state.highlights) "requests_with_highlights" else "requests_without_highlights"
        )
        captureStartedAt = android.os.SystemClock.elapsedRealtime()
        state.diagnostics.set(
            "thermal_status",
            thermalStatus(getSystemService(PowerManager::class.java)).toLong(),
        )
        state.diagnostics.set("source_rotation", (geometry?.rotation ?: -1).toLong())
        state.diagnostics.add(
            if (state.steadyHighlights) "steady_capture_requests" else "hide_capture_requests"
        )
        if (!state.steadyHighlights) overlays.suspendForCapture()
        requestActive = true
        val version =
            if (automatic) state.consultationVersion else manualVersion ?: state.consultationVersion
        if (!automatic) manualVersion = null
        scheduled = FrameRequest(++generation, automatic, version)
        android.view.Choreographer.getInstance().postFrameCallback(revealAfterFrame)
        main.postDelayed(frameTimeout, 2500)
        if (!automatic) state.status = "Waiting for a fresh frame…"
    }

    private fun consume(source: ImageReader) {
        val image =
            try {
                source.acquireLatestImage()
            } catch (_: IllegalStateException) {
                null
            } ?: return
        var bitmap: android.graphics.Bitmap? = null
        var requestGeneration: Long? = null
        try {
            val request = pending ?: return
            requestGeneration = request.generation
            if (source !== reader) return
            // Virtual-display image timestamps are monotonic. Reject stale or unknown
            // timestamps rather than compensate a frame from before this mask was frozen.
            if (request.mask != null && image.timestamp < request.notBeforeNs) {
                state.diagnostics.add("stale_compensation_frames")
                return
            }
            pending = null
            main.post {
                if (!stopped && request.generation == generation) {
                    runCatching { virtualDisplay?.surface = null }
                    if (state.highlights) overlays.resumeAfterCapture()
                }
            }
            state.diagnostics.add("frames_received")
            state.diagnostics.add(
                "capture_ms_total",
                android.os.SystemClock.elapsedRealtime() - captureStartedAt,
            )
            state.diagnostics.set("capture_width", image.width.toLong())
            state.diagnostics.set("capture_height", image.height.toLong())
            val area =
                (state.ocrRegion
                        ?: dev.jappo.domain.OcrRegion(
                            0f,
                            if (state.lowerRegion) .5f else 0f,
                            1f,
                            1f,
                        ))
                    .pixels(image.width, image.height)
            if (request.mask != null) state.diagnostics.add("compensated_samples")
            val plane = image.planes[0]
            val sample = IntArray(128 * 128)
            for (row in 0 until 128) for (column in 0 until 128) {
                val x = area.left.toInt() + column * (area.right - area.left).toInt() / 128
                val y = area.top.toInt() + row * (area.bottom - area.top).toInt() / 128
                val offset = y * plane.rowStride + x * plane.pixelStride
                val r = plane.buffer.get(offset).toInt() and 255
                val g = plane.buffer.get(offset + 1).toInt() and 255
                val b = plane.buffer.get(offset + 2).toInt() and 255
                sample[row * 128 + column] =
                    if (request.mask?.contains(x, y) == true)
                        (dev.jappo.domain.HighlightInverse.red(r) +
                            dev.jappo.domain.HighlightInverse.cyan(g) +
                            dev.jappo.domain.HighlightInverse.cyan(b)) / 3
                    else (r + g + b) / 3
            }
            val key = "${image.width}:${image.height}:$area:${state.verticalRegion}"
            if (
                !changeGate.shouldRecognize(
                    sample,
                    key,
                    android.os.SystemClock.elapsedRealtime(),
                    !request.automatic,
                )
            ) {
                state.diagnostics.add("unchanged_frames_skipped")
                main.post {
                    if (!stopped && request.generation == generation) {
                        requestActive = false
                        main.removeCallbacks(frameTimeout)
                    }
                }
                return
            }
            bitmap = decoder.decode(image)
            request.mask?.let {
                val begin = SystemClock.elapsedRealtime()
                compensateHighlights(bitmap!!, it)
                state.diagnostics.add("compensated_frames")
                state.diagnostics.add(
                    "compensation_ms_total",
                    SystemClock.elapsedRealtime() - begin,
                )
            }
            val delivered = bitmap
            if (
                main.post {
                    if (stopped || request.generation != generation) {
                        delivered.recycle()
                    } else {
                        requestActive = false
                        main.removeCallbacks(frameTimeout)
                        state.process(
                            delivered,
                            automatic = request.automatic,
                            expectedConsultation = request.consultationVersion,
                        )
                    }
                }
            )
                bitmap = null
        } catch (error: Exception) {
            main.post {
                if (!stopped && requestGeneration == generation)
                    failRequest("Frame unavailable: ${error.message}")
            }
        } finally {
            bitmap?.recycle()
            image.close()
        }
    }

    private fun changeGateReset() {
        frames.post { changeGate.reset() }
    }

    private fun invalidateRequest() {
        generation++
        scheduled = null
        pending = null
        requestActive = false
        main.removeCallbacks(attachSurface)
        android.view.Choreographer.getInstance().removeFrameCallback(revealAfterFrame)
        android.view.Choreographer.getInstance().removeFrameCallback(attachAfterHiddenFrame)
        main.removeCallbacks(frameTimeout)
        runCatching { virtualDisplay?.surface = null }
    }

    private fun failRequest(message: String) {
        invalidateRequest()
        state.status = message
        restoreOverlays()
    }

    private fun thermalStatus(power: PowerManager): Int =
        if (Build.VERSION.SDK_INT >= 29) power.currentThermalStatus else 0

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        ensureGeometry()
    }

    private fun cleanup(action: () -> Unit) {
        runCatching(action).onFailure {
            android.util.Log.w("JappoCapture", "Resource cleanup failed", it)
        }
    }

    override fun onDestroy() {
        stopped = true
        regionSelector.close()
        state.selectingRegion = false
        state.selectRegionAction = null
        state.cancelRegionAction = null
        getSystemService(DisplayManager::class.java).unregisterDisplayListener(displayListener)
        manualVersion = null
        state.ocrRegion = null
        state.verticalRegion = false
        state.invalidateDetection()
        main.removeCallbacks(autoTick)
        state.highlightAction = null
        state.steadyHighlightsAction = null
        overlayScan = null
        invalidateRequest()
        state.captureDisplayId = -1
        state.capturing = false
        state.auto = false
        state.automaticAction = null
        state.captureAction = null
        state.stopAction = null
        state.overlayAction = null
        overlays.clear()
        cleanup { reader?.setOnImageAvailableListener(null, null) }
        val finalReader = reader
        reader = null
        cleanup { virtualDisplay?.release() }
        virtualDisplay = null
        cleanup { projection?.unregisterCallback(projectionCallback) }
        cleanup { projection?.stop() }
        projection = null
        frames.post {
            cleanup { finalReader?.close() }
            worker.quitSafely()
        }
        state.releaseIdleResources()
        super.onDestroy()
    }
}
