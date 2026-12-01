package dev.jappo.capture

import android.content.Context
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.WindowManager
import dev.jappo.domain.orientedDisplaySize

data class CaptureDisplay(
    val id: Int,
    val width: Int,
    val height: Int,
    val densityDpi: Int,
    val rotation: Int,
    val windowWidth: Int,
    val windowHeight: Int,
)

class CaptureDisplaySource(context: Context) {
    private val manager = context.applicationContext.getSystemService(DisplayManager::class.java)
    private val target =
        context.applicationContext.createDisplayContext(
            manager.getDisplay(Display.DEFAULT_DISPLAY)
                ?: error("Default capture display is unavailable")
        )
    private val windowContext =
        if (android.os.Build.VERSION.SDK_INT >= 30)
            target.createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
        else target
    private val windows = windowContext.getSystemService(WindowManager::class.java)

    fun read(): CaptureDisplay {
        val display =
            manager.getDisplay(Display.DEFAULT_DISPLAY)
                ?: error("Default capture display is unavailable")
        val mode = display.mode
        val rotation = display.rotation
        val size = orientedDisplaySize(mode.physicalWidth, mode.physicalHeight, rotation)
        val window =
            if (android.os.Build.VERSION.SDK_INT >= 30) windows.maximumWindowMetrics.bounds
            else null
        return CaptureDisplay(
            display.displayId,
            size.first,
            size.second,
            target.resources.configuration.densityDpi.coerceAtLeast(1),
            rotation,
            window?.width() ?: size.first,
            window?.height() ?: size.second,
        )
    }
}
