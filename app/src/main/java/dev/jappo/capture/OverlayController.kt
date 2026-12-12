package dev.jappo.capture

import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.provider.Settings
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import dev.jappo.domain.Scan
import dev.jappo.domain.mapOverlayBox

class OverlayController(
    context: Context,
    private val diagnostics: (String) -> Unit,
    private val onSelect: (Scan, Int) -> Unit,
) {
    private val sourceContext = context.applicationContext
    private val captureGeometry = CaptureDisplaySource(sourceContext)
    private val display =
        sourceContext
            .getSystemService(DisplayManager::class.java)
            .getDisplay(Display.DEFAULT_DISPLAY)
    private val displayContext = sourceContext.createDisplayContext(display)
    private val windowContext =
        if (Build.VERSION.SDK_INT >= 30)
            displayContext.createWindowContext(
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                null,
            )
        else displayContext
    private val manager = windowContext.getSystemService(WindowManager::class.java)

    private class Entry(val view: View, var snapshot: Scan, var index: Int) {
        var pressed: Pair<Scan, Int>? = null
    }

    private val entries = mutableListOf<Entry>()
    private var mask: dev.jappo.domain.HighlightMask? = null
    private var boxes: List<dev.jappo.domain.PixelRect> = emptyList()

    fun captureMask(): dev.jappo.domain.HighlightMask? {
        if (entries.isEmpty()) return null
        check(entries.size == boxes.size) { "Highlight layout not ready" }
        entries.forEachIndexed { index, entry ->
            val position = IntArray(2)
            entry.view.getLocationOnScreen(position)
            val box = boxes[index]
            check((entry.view.background as? HighlightDrawable)?.hasDrawn == true) {
                "Highlight raster is not drawn yet"
            }
            check(
                entry.view.isAttachedToWindow &&
                    entry.view.visibility == View.VISIBLE &&
                    position[0] == box.left &&
                    position[1] == box.top &&
                    entry.view.width == box.right - box.left &&
                    entry.view.height == box.bottom - box.top
            ) {
                "Highlight geometry differs from capture mask"
            }
        }
        return mask
    }

    fun clear() {
        entries.forEach { runCatching { manager.removeView(it.view) } }
        entries.clear()
        mask = null
        boxes = emptyList()
    }

    @Suppress("ClickableViewAccessibility")
    private fun createEntry(scan: Scan, index: Int): Entry {
        val view = View(windowContext)
        val entry = Entry(view, scan, index)
        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> entry.pressed = entry.snapshot to entry.index
                MotionEvent.ACTION_CANCEL -> entry.pressed = null
            }
            false
        }
        view.setOnClickListener {
            val selected = entry.pressed ?: (entry.snapshot to entry.index)
            entry.pressed = null
            onSelect(selected.first, selected.second)
        }
        return entry
    }

    @android.annotation.SuppressLint("RtlHardcoded")
    fun show(scan: Scan?) {
        if (scan == null || !Settings.canDrawOverlays(sourceContext)) {
            clear()
            return
        }
        val geometry = captureGeometry.read()
        val info =
            "Target ${geometry.id}, rotation ${geometry.rotation}; physical oriented ${geometry.width}×${geometry.height}; target window ${geometry.windowWidth}×${geometry.windowHeight}"
        if (geometry.width != scan.width || geometry.height != scan.height) {
            clear()
            diagnostics(
                "Capture/display changed; recapture. Image ${scan.width}×${scan.height}; $info"
            )
            return
        }
        val lines =
            scan.regions
                .flatMapIndexed { index, region ->
                    region.lines
                        .ifEmpty { listOf(region.box) }
                        .mapNotNull { box ->
                            mapOverlayBox(
                                    box,
                                    scan.width,
                                    scan.height,
                                    geometry.width,
                                    geometry.height,
                                )
                                ?.let { Triple(index, region.text, it) }
                        }
                }
                .take(60)
        val nextBoxes =
            lines.map { (_, _, box) ->
                dev.jappo.domain.PixelRect(
                    box.left.toInt(),
                    box.top.toInt(),
                    box.left.toInt() + (box.right - box.left).toInt().coerceAtLeast(24),
                    box.top.toInt() + (box.bottom - box.top).toInt().coerceAtLeast(24),
                )
            }
        if (mask == null || boxes != nextBoxes) {
            mask = dev.jappo.domain.HighlightMask(scan.width, scan.height, nextBoxes)
        }
        boxes = nextBoxes
        while (entries.size > lines.size) {
            val last = entries.removeAt(entries.lastIndex)
            runCatching { manager.removeView(last.view) }
        }
        lines.forEachIndexed { slot, (index, text, box) ->
            val isNew = slot >= entries.size
            val entry = if (isNew) createEntry(scan, index) else entries[slot]
            entry.snapshot = scan
            entry.index = index
            val view = entry.view
            view.background =
                HighlightDrawable(mask!!.parts[slot], boxes[slot].left, boxes[slot].top)
            view.contentDescription = text
            val params =
                WindowManager.LayoutParams(
                        (box.right - box.left).toInt().coerceAtLeast(24),
                        (box.bottom - box.top).toInt().coerceAtLeast(24),
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                        PixelFormat.TRANSLUCENT,
                    )
                    .apply {
                        if (Build.VERSION.SDK_INT >= 30) {
                            setFitInsetsTypes(0)
                            layoutInDisplayCutoutMode =
                                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                        }
                        gravity = Gravity.TOP or Gravity.LEFT
                        x = box.left.toInt()
                        y = box.top.toInt()
                    }
            try {
                if (isNew) {
                    manager.addView(view, params)
                    entries.add(entry)
                } else {
                    val old = view.layoutParams as WindowManager.LayoutParams
                    if (
                        old.x != params.x ||
                            old.y != params.y ||
                            old.width != params.width ||
                            old.height != params.height
                    )
                        manager.updateViewLayout(view, params)
                }
                if (slot == 0)
                    view.post {
                        if (view.isAttachedToWindow) {
                            val location = IntArray(2)
                            view.getLocationOnScreen(location)
                            diagnostics(
                                "Capture ${scan.width}×${scan.height}; $info; first box requested ${params.x},${params.y} ${params.width}×${params.height}; actual ${location[0]},${location[1]} ${view.width}×${view.height}"
                            )
                        }
                    }
            } catch (error: RuntimeException) {
                clear()
                diagnostics("Highlights unavailable: ${error.message}")
                return
            }
        }
        if (lines.isEmpty()) diagnostics("No live text; $info")
    }
}
