package dev.jappo.probe

import android.app.*
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.*
import android.os.*
import android.view.*
import android.widget.TextView
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/**
 * Opt-in synthetic experiment: actual MediaProjection, not UiAutomation screenshots. Fixed marker
 * counts only, no images or recognized text exported.
 */
class InverseProbeService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var display: VirtualDisplay? = null
    private var marker: TextView? = null
    private lateinit var wm: WindowManager
    private val results = JSONArray()
    private var mode = 0
    private var armed = false
    private var started = 0L
    private var attachedAt = 0L
    private var windowCallNs = 0L
    private var hideCallNs = 0L
    private var reference: IntArray? = null
    private val names =
        List(3) { listOf("baseline", "inverse25", "inverse50", "inverse75") }.flatten()
    private val params =
        WindowManager.LayoutParams(
                200,
                200,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            )
            .apply {
                gravity = Gravity.TOP or Gravity.LEFT
                x = 200
                y = 400
                setFitInsetsTypes(0)
            }

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(
                "capture_probe",
                "Capture laboratory",
                NotificationManager.IMPORTANCE_LOW,
            )
        )
        startForeground(
            97,
            Notification.Builder(this, "capture_probe")
                .setSmallIcon(android.R.drawable.ic_menu_camera)
                .setContentTitle("Synthetic capture test")
                .build(),
        )
        @Suppress("DEPRECATION") val consent = intent?.getParcelableExtra<Intent>("consent")
        if (consent == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        projection =
            getSystemService(MediaProjectionManager::class.java)
                .getMediaProjection(Activity.RESULT_OK, consent)
        projection!!.registerCallback(
            object : MediaProjection.Callback() {
                override fun onStop() {
                    stopSelf()
                }
            },
            handler,
        )
        val targetDisplay =
            getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        val context =
            createDisplayContext(targetDisplay)
                .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
        wm = context.getSystemService(WindowManager::class.java)
        val bounds = wm.maximumWindowMetrics.bounds
        marker =
            TextView(context).apply {
                setBackgroundColor(Color.CYAN)
                visibility = View.INVISIBLE
            }
        wm.addView(marker, params)
        reader = ImageReader.newInstance(bounds.width(), bounds.height(), PixelFormat.RGBA_8888, 2)
        reader!!.setOnImageAvailableListener(
            { source ->
                val image = source.acquireLatestImage()
                if (image != null) {
                    try {
                        if (armed) {
                            armed = false
                            display?.surface = null
                            var cyan = 0
                            var white = 0
                            var black = 0
                            val plane = image.planes[0]
                            val values = IntArray(160 * 160 * 3)
                            var n = 0
                            for (y in 420 until 580) for (x in 220 until 380) {
                                val i = y * plane.rowStride + x * plane.pixelStride
                                for (c in 0..2) values[n++] =
                                    plane.buffer.get(i + c).toInt() and 255
                            }
                            if (names[mode] == "baseline") reference = values
                            val alphaByte =
                                when (names[mode]) {
                                    "inverse25" -> 64
                                    "inverse50" -> 128
                                    "inverse75" -> 192
                                    else -> 0
                                }
                            val alpha = alphaByte / 255.0
                            var rawError = 0L
                            var recoveredError = 0L
                            var maximumError = 0
                            var overTwo = 0
                            val began = System.nanoTime()
                            values.forEachIndexed { index, value ->
                                val overlay = if (index % 3 == 0) 0 else 255
                                val restored =
                                    kotlin.math
                                        .round((value - alpha * overlay) / (1 - alpha))
                                        .toInt()
                                        .coerceIn(0, 255)
                                val expected = reference!![index]
                                val error = kotlin.math.abs(restored - expected)
                                rawError += kotlin.math.abs(value - expected)
                                recoveredError += error
                                maximumError = maxOf(maximumError, error)
                                if (error > 2) overTwo++
                            }
                            val inversionNs = System.nanoTime() - began
                            results.put(
                                JSONObject()
                                    .put("mode", names[mode])
                                    .put("capture_ms", SystemClock.elapsedRealtime() - started)
                                    .put("round", mode / 4 + 1)
                                    .put("raw_mae", rawError.toDouble() / values.size)
                                    .put("recovered_mae", recoveredError.toDouble() / values.size)
                                    .put("max_recovered_error", maximumError)
                                    .put("channels_error_above_2", overTwo)
                                    .put("channels", values.size)
                                    .put("inversion_ns", inversionNs)
                                    .put("wait_before_attach_ms", attachedAt - started)
                                    .put(
                                        "acquisition_ms",
                                        SystemClock.elapsedRealtime() - attachedAt,
                                    )
                                    .put("window_update_call_ns", windowCallNs)
                                    .put("hide_call_ns", hideCallNs)
                                    .put("cyan", cyan)
                                    .put("white", white)
                                    .put("black", black)
                                    .put("pixels", 25600)
                            )
                            mode++
                            handler.postDelayed({ next() }, 500)
                        }
                    } finally {
                        image.close()
                    }
                }
            },
            handler,
        )
        display =
            projection!!.createVirtualDisplay(
                "Jappo synthetic probe",
                bounds.width(),
                bounds.height(),
                resources.displayMetrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                null,
                null,
                handler,
            )
        handler.postDelayed({ next() }, 1000)
        handler.postDelayed(
            {
                if (mode < names.size) {
                    results.put(JSONObject().put("error", "Timed out").put("mode", mode))
                    finishProbe()
                }
            },
            90000,
        )
        return START_NOT_STICKY
    }

    private fun next() {
        if (mode >= names.size) {
            finishProbe()
            return
        }
        params.flags = params.flags and WindowManager.LayoutParams.FLAG_SECURE.inv()
        if (names[mode].startsWith("secure"))
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_SECURE
        marker!!.background =
            android.graphics.drawable.GradientDrawable().apply {
                val alpha =
                    when (names[mode]) {
                        "inverse25" -> 64
                        "inverse50" -> 128
                        "inverse75" -> 192
                        else -> 0
                    }
                setColor(Color.argb(alpha, 0, 255, 255))
            }
        val updateStart = System.nanoTime()
        wm.updateViewLayout(marker, params)
        marker!!.visibility = if (names[mode] == "baseline") View.INVISIBLE else View.VISIBLE
        windowCallNs = System.nanoTime() - updateStart
        handler.postDelayed(
            {
                started = SystemClock.elapsedRealtime()
                val hideStart = System.nanoTime()
                if (names[mode].startsWith("hidden")) marker!!.visibility = View.INVISIBLE
                hideCallNs = System.nanoTime() - hideStart
                if (names[mode] == "hidden_2_frames") {
                    Choreographer.getInstance().postFrameCallback {
                        Choreographer.getInstance().postFrameCallback { acquire() }
                    }
                } else
                    handler.postDelayed(
                        { acquire() },
                        if (names[mode] == "hidden_250ms") 250 else 0,
                    )
            },
            350,
        )
    }

    private fun acquire() {
        reader?.acquireLatestImage()?.close()
        armed = true
        attachedAt = SystemClock.elapsedRealtime()
        display?.surface = reader?.surface
    }

    private fun finishProbe() {
        File(filesDir, "inverse-probe.json").writeText(results.toString(2))
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        marker?.let { runCatching { wm.removeView(it) } }
        display?.release()
        reader?.close()
        projection?.stop()
        super.onDestroy()
    }
}
