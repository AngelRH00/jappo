package dev.jappo.capture

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.*
import dev.jappo.domain.OcrRegion
import kotlin.math.*

class RegionSelector(context: Context, private val selected: (OcrRegion) -> Unit) {
    private val display =
        context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
    private val target =
        context.applicationContext.createDisplayContext(display).let {
            if (Build.VERSION.SDK_INT >= 30)
                it.createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
            else it
        }
    private val windows = target.getSystemService(WindowManager::class.java)
    private val geometry = CaptureDisplaySource(context)
    private var view: View? = null

    fun close() {
        view?.let { runCatching { windows.removeView(it) } }
        view = null
    }

    fun open() {
        close()
        val size = geometry.read()
        val selector =
            object : View(target) {
                private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                private var startX = 0f
                private var startY = 0f
                private var endX = 0f
                private var endY = 0f
                private var dragging = false

                override fun onDraw(canvas: Canvas) {
                    canvas.drawColor(0x33000000)
                    paint.color = Color.CYAN
                    paint.strokeWidth = 3f
                    paint.style = Paint.Style.STROKE
                    if (dragging)
                        canvas.drawRect(
                            min(startX, endX),
                            min(startY, endY),
                            max(startX, endX),
                            max(startY, endY),
                            paint,
                        )
                    paint.style = Paint.Style.FILL
                    paint.textSize = 24 * resources.displayMetrics.scaledDensity
                    canvas.drawText("Drag one text region · release to apply", 24f, 60f, paint)
                }

                override fun performClick(): Boolean {
                    super.performClick()
                    return true
                }

                override fun onTouchEvent(event: MotionEvent): Boolean {
                    val x = event.x.coerceIn(0f, width.toFloat())
                    val y = event.y.coerceIn(0f, height.toFloat())
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            startX = x
                            startY = y
                            endX = x
                            endY = y
                            dragging = true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            endX = x
                            endY = y
                        }
                        MotionEvent.ACTION_UP -> {
                            endX = x
                            endY = y
                            if (
                                abs(endX - startX) >= 24f &&
                                    abs(endY - startY) >= 24f &&
                                    width > 0 &&
                                    height > 0
                            ) {
                                val region =
                                    OcrRegion(
                                        min(startX, endX) / width,
                                        min(startY, endY) / height,
                                        max(startX, endX) / width,
                                        max(startY, endY) / height,
                                    )
                                performClick()
                                close()
                                selected(region)
                            }
                            dragging = false
                        }
                        MotionEvent.ACTION_CANCEL -> {
                            dragging = false
                        }
                    }
                    invalidate()
                    return true
                }
            }
        val params =
            WindowManager.LayoutParams(
                    size.width,
                    size.height,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT,
                )
                .apply {
                    gravity = Gravity.TOP or Gravity.LEFT
                    if (Build.VERSION.SDK_INT >= 30) {
                        setFitInsetsTypes(0)
                        layoutInDisplayCutoutMode =
                            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    }
                }
        windows.addView(selector, params)
        view = selector
    }
}
