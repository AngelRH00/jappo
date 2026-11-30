package dev.jappo.capture

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.provider.Settings
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import dev.jappo.domain.Scan

class OverlayController(
    context: Context,
    private val diagnostics: (String) -> Unit,
    private val onSelect: (Int) -> Unit,
) {
    private val sourceContext = context.applicationContext
    private val display =
        sourceContext
            .getSystemService(DisplayManager::class.java)
            .getDisplay(Display.DEFAULT_DISPLAY)
    private val displayContext = sourceContext.createDisplayContext(display)
    private val windowContext =
        if (android.os.Build.VERSION.SDK_INT >= 30)
            displayContext.createWindowContext(
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                null,
            )
        else displayContext
    private val manager = windowContext.getSystemService(WindowManager::class.java)
    private val views = mutableListOf<TextView>()

    fun clear() {
        views.forEach { runCatching { manager.removeView(it) } }
        views.clear()
    }

    @android.annotation.SuppressLint("RtlHardcoded")
    fun show(scan: Scan?) {
        clear()
        if (scan == null || !Settings.canDrawOverlays(sourceContext)) return
        val geometry = captureDisplay(sourceContext)
        val size = android.graphics.Point(geometry.width, geometry.height)
        val geometryInfo =
            "Target ${geometry.id}, rotation ${geometry.rotation}; physical oriented ${size.x}×${size.y}; target window ${geometry.windowWidth}×${geometry.windowHeight}"
        diagnostics(geometryInfo)
        if (size.x != scan.width || size.y != scan.height) {
            diagnostics(
                "Capture/display dimensions changed; capture again. Image ${scan.width}×${scan.height}; $geometryInfo"
            )
            return
        }
        scan.regions
            .flatMapIndexed { index, region ->
                region.lines.ifEmpty { listOf(region.box) }.map { Triple(index, region, it) }
            }
            .take(60)
            .forEach { (index, region, lineBox) ->
                val box =
                    dev.jappo.domain.mapOverlayBox(lineBox, scan.width, scan.height, size.x, size.y)
                        ?: return@forEach
                val view =
                    TextView(windowContext).apply {
                        text = windowContext.getString(dev.jappo.R.string.region_number, index + 1)
                        setTextColor(Color.CYAN)
                        textSize = 11f
                        background =
                            GradientDrawable().apply {
                                setColor(0x0822DDCC)
                                setStroke(2, Color.CYAN)
                                cornerRadius = 4f
                            }
                        contentDescription = region.text
                        setOnClickListener { onSelect(index) }
                    }
                val params =
                    WindowManager.LayoutParams(
                            (box.right - box.left).toInt().coerceAtLeast(24),
                            (box.bottom - box.top).toInt().coerceAtLeast(24),
                            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                            android.graphics.PixelFormat.TRANSLUCENT,
                        )
                        .apply {
                            if (android.os.Build.VERSION.SDK_INT >= 30) {
                                setFitInsetsTypes(0)
                                layoutInDisplayCutoutMode =
                                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                            }
                            gravity = Gravity.TOP or Gravity.LEFT
                            x = box.left.toInt()
                            y = box.top.toInt()
                        }
                try {
                    manager.addView(view, params)
                    views.add(view)
                    if (index == 0)
                        view.post {
                            if (view.isAttachedToWindow) {
                                val location = IntArray(2)
                                view.getLocationOnScreen(location)
                                diagnostics(
                                    "Capture ${scan.width}×${scan.height}; $geometryInfo; first box requested ${params.x},${params.y} ${params.width}×${params.height}; actual ${location[0]},${location[1]} ${view.width}×${view.height}"
                                )
                            }
                        }
                } catch (error: RuntimeException) {
                    diagnostics("Highlights unavailable: ${error.message}")
                    clear()
                    return
                }
            }
    }
}
