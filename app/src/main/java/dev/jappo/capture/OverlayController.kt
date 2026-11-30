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

class OverlayController(context: Context, private val onSelect: (Int) -> Unit) {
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
        val size = android.graphics.Point()
        @Suppress("DEPRECATION") display.getRealSize(size)
        if (size.x != scan.width || size.y != scan.height) return
        scan.regions.take(30).forEachIndexed { index, region ->
            val box = region.box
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
                            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                        android.graphics.PixelFormat.TRANSLUCENT,
                    )
                    .apply {
                        gravity = Gravity.TOP or Gravity.LEFT
                        x = box.left.toInt()
                        y = box.top.toInt()
                    }
            try {
                manager.addView(view, params)
                views.add(view)
            } catch (_: RuntimeException) {
                clear()
                return
            }
        }
    }
}
