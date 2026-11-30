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
import android.view.Display
import dev.jappo.JappoApplication
import dev.jappo.MainActivity
import dev.jappo.domain.CaptureBudget

class CaptureService : Service() {
    private data class FrameRequest(
        val generation: Long,
        val automatic: Boolean,
        val lowerRegion: Boolean,
    )

    private val state
        get() = (application as JappoApplication).state

    private val main = Handler(Looper.getMainLooper())
    private val worker = HandlerThread("Jappo-frame-decoder")
    private lateinit var frames: Handler
    private lateinit var overlays: OverlayController
    private val decoder = FrameDecoder()
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    @Volatile private var reader: ImageReader? = null
    @Volatile private var pending: FrameRequest? = null
    private var scheduled: FrameRequest? = null
    private var generation = 0L
    private var requestActive = false
    private var stopped = false

    private val projectionCallback =
        object : MediaProjection.Callback() {
            override fun onStop() {
                stopSelf()
            }
        }
    private var overlayScan: dev.jappo.domain.Scan? = null

    private fun restoreOverlays() {
        if (!stopped && !requestActive) overlays.show(if (state.highlights) overlayScan else null)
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
                        pending = request
                        try {
                            virtualDisplay?.surface = source.surface
                        } catch (error: Exception) {
                            failRequest("Cannot attach capture surface: ${error.message}")
                        }
                    }
                }
            }
        }
    }
    private val frameTimeout = Runnable {
        if (requestActive) failRequest("No fresh frame received. Try Capture again.")
    }
    private val autoTick =
        object : Runnable {
            override fun run() {
                if (stopped) return
                val power = getSystemService(PowerManager::class.java)
                val thermal = thermalStatus(power)
                if (
                    state.auto &&
                        CaptureBudget.automaticAllowed(
                            power.isInteractive && state.readerVisible,
                            state.detail,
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
            OverlayController(this, { readerState.overlayDiagnostics = it }) {
                readerState.select(it)
            }
        state.highlightAction = { restoreOverlays() }
        startCaptureNotification()
        state.automaticAction = {
            main.removeCallbacks(autoTick)
            if (!state.auto && (pending?.automatic == true || scheduled?.automatic == true))
                invalidateRequest()
            main.post(autoTick)
        }
        state.captureAction = { requestFrame(automatic = false) }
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
        val display =
            getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        val metrics = android.util.DisplayMetrics()
        @Suppress("DEPRECATION") display.getRealMetrics(metrics)
        val previous = reader
        previous?.setOnImageAvailableListener(null, null)
        frames.post {
            cleanup { previous?.close() }
            decoder.reset()
        }
        reader =
            ImageReader.newInstance(
                    metrics.widthPixels,
                    metrics.heightPixels,
                    PixelFormat.RGBA_8888,
                    2,
                )
                .apply { setOnImageAvailableListener({ source -> consume(source) }, frames) }
        if (virtualDisplay == null) {
            virtualDisplay =
                projection!!.createVirtualDisplay(
                    "Jappo",
                    metrics.widthPixels,
                    metrics.heightPixels,
                    metrics.densityDpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    null,
                    null,
                    main,
                )
        } else {
            virtualDisplay!!.resize(metrics.widthPixels, metrics.heightPixels, metrics.densityDpi)
        }
    }

    private fun requestFrame(automatic: Boolean) {
        if (stopped || state.busy || requestActive || projection == null) return
        if (thermalStatus(getSystemService(PowerManager::class.java)) >= 4) {
            state.status = "Capture paused: Android reports critical thermal pressure."
            return
        }
        overlays.clear()
        requestActive = true
        scheduled = FrameRequest(++generation, automatic, state.lowerRegion)
        main.postDelayed(attachSurface, 180)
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
            pending = null
            main.post {
                if (request.generation == generation) runCatching { virtualDisplay?.surface = null }
            }
            bitmap = decoder.decode(image, request.automatic, request.lowerRegion)
            val delivered = bitmap
            if (
                main.post {
                    if (stopped || request.generation != generation) {
                        delivered?.recycle()
                    } else {
                        requestActive = false
                        main.removeCallbacks(frameTimeout)
                        if (delivered != null) state.process(delivered) else restoreOverlays()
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

    private fun invalidateRequest() {
        generation++
        scheduled = null
        pending = null
        requestActive = false
        main.removeCallbacks(attachSurface)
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
        overlayScan = null
        overlays.clear()
        if (projection != null) {
            try {
                configureReader()
            } catch (error: Exception) {
                state.status = "Display changed: restart capture. ${error.message}"
                stopSelf()
            }
        }
    }

    private fun cleanup(action: () -> Unit) {
        runCatching(action).onFailure {
            android.util.Log.w("JappoCapture", "Resource cleanup failed", it)
        }
    }

    override fun onDestroy() {
        stopped = true
        main.removeCallbacks(autoTick)
        state.highlightAction = null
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
            decoder.reset()
            worker.quitSafely()
        }
        state.releaseIdleResources()
        super.onDestroy()
    }
}
