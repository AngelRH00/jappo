package dev.sangurasu.capture

import android.app.*
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import android.view.Display
import dev.sangurasu.MainActivity
import dev.sangurasu.SangurasuApplication
import dev.sangurasu.domain.StabilityGate

class CaptureService : Service() {
    private val state get() = (application as SangurasuApplication).state
    private val handler = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private lateinit var overlays: OverlayController
    private var requested = false
    private var automaticRequest = false
    private var readyAt = 0L
    private var lastAuto = 0L
    private var gate = StabilityGate()
    private var width = 0
    private var height = 0
    private var stopped = false
    private val callback = object : MediaProjection.Callback() { override fun onStop() { stopSelf() } }
    private val expireOverlays = Runnable { overlays.clear() }
    override fun onBind(intent: Intent?) = null
    override fun onCreate() {
        super.onCreate()
        overlays = OverlayController(this) { state.select(it) }
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("capture", "Screen capture", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stop = PendingIntent.getService(this, 1, Intent(this, CaptureService::class.java).setAction("STOP"), PendingIntent.FLAG_IMMUTABLE)
        startForeground(1, Notification.Builder(this, "capture").setContentTitle("Sangurasu capture active").setContentText("Tap to consult; stop when finished.").setSmallIcon(android.R.drawable.ic_menu_camera).setContentIntent(open).addAction(Notification.Action.Builder(null, "Stop", stop).build()).setOngoing(true).build())
        state.captureAction = { requestFrame(false) }
        state.stopAction = { stopSelf() }
        state.overlayAction = { overlays.show(it); handler.removeCallbacks(expireOverlays); handler.postDelayed(expireOverlays, 3500) }
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP") { stopSelf(); return START_NOT_STICKY }
        if (projection != null) return START_NOT_STICKY
        @Suppress("DEPRECATION")
        val data = intent?.getParcelableExtra<Intent>("permission")
        if (data == null) { stopSelf(); return START_NOT_STICKY }
        try {
            projection = getSystemService(MediaProjectionManager::class.java).getMediaProjection(Activity.RESULT_OK, data)
            projection!!.registerCallback(callback, handler)
            configureReader()
            state.capturing = true
            state.status = "Capture active. Move Sangurasu to the lower display and Eden to the upper display."
        } catch (error: Exception) { state.status = "Capture failed: ${error.message}"; stopSelf() }
        return START_NOT_STICKY
    }
    private fun configureReader() {
        val display = getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        val metrics = android.util.DisplayMetrics()
        @Suppress("DEPRECATION")
        display.getRealMetrics(metrics)
        width = metrics.widthPixels; height = metrics.heightPixels
        reader?.close()
        reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2).apply {
            setOnImageAvailableListener({ source -> consume(source) }, handler)
        }
        if (virtualDisplay == null) {
            virtualDisplay = projection!!.createVirtualDisplay("Sangurasu", width, height, metrics.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader!!.surface, null, handler)
        } else { virtualDisplay!!.resize(width, height, metrics.densityDpi); virtualDisplay!!.surface = reader!!.surface }
        gate = StabilityGate()
    }
    private fun requestFrame(automatic: Boolean) {
        if (state.busy) return
        overlays.clear()
        requested = true
        automaticRequest = automatic
        readyAt = SystemClock.elapsedRealtime() + 180
        state.status = "Waiting for a fresh frame…"
    }
    private fun consume(source: ImageReader) {
        val image = try { source.acquireLatestImage() } catch (_: IllegalStateException) { null } ?: return
        try {
            val now = SystemClock.elapsedRealtime()
            if (state.busy) return
            val manual = requested && now >= readyAt
            val automatic = state.auto && now - lastAuto >= 900
            if (!manual && !automatic) return
            if (automatic && !requested) { lastAuto = now; requestFrame(true); return }
            if (now < readyAt) return
            val plane = image.planes[0]
            val paddedWidth = plane.rowStride / plane.pixelStride
            val padded = Bitmap.createBitmap(paddedWidth, height, Bitmap.Config.ARGB_8888)
            padded.copyPixelsFromBuffer(plane.buffer)
            val bitmap = if (paddedWidth == width) padded else Bitmap.createBitmap(padded, 0, 0, width, height).also { padded.recycle() }
            requested = false
            if (automaticRequest) {
                val top = if (state.lowerRegion) height / 2 else 0
                val area = Bitmap.createBitmap(bitmap, 0, top, width, height - top)
                val small = Bitmap.createScaledBitmap(area, 32, 16, true)
                val pixels = IntArray(32 * 16)
                small.getPixels(pixels, 0, 32, 0, 0, 32, 16)
                for (i in pixels.indices) { val c = pixels[i]; pixels[i] = (((c shr 16) and 255) + ((c shr 8) and 255) + (c and 255)) / 3 }
                if (small !== area) small.recycle()
                if (area !== bitmap) area.recycle()
                if (!gate.accept(pixels)) { bitmap.recycle(); return }
            }
            state.process(bitmap)
        } catch (error: Exception) { state.status = "Frame unavailable: ${error.message}" }
        finally { image.close() }
    }
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        overlays.clear()
        if (projection != null) try { configureReader() } catch (error: Exception) { state.status = "Display changed: restart capture. ${error.message}"; stopSelf() }
    }
    override fun onDestroy() {
        if (!stopped) {
            stopped = true; handler.removeCallbacksAndMessages(null); state.capturing = false; state.auto = false
            state.captureAction = null; state.stopAction = null; state.overlayAction = null
            overlays.clear(); reader?.close(); virtualDisplay?.release()
            projection?.unregisterCallback(callback); projection?.stop()
        }
        super.onDestroy()
    }
}
