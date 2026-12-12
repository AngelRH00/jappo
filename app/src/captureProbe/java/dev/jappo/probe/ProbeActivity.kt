package dev.jappo.probe

import android.app.*
import android.content.*
import android.graphics.Color
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.widget.TextView

/** Synthetic local laboratory screen. Never captures a user's source content. */
class ProbeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(
            TextView(this).apply {
                text = "Jappo synthetic capture laboratory"
                setTextColor(Color.BLACK)
                setBackgroundColor(Color.WHITE)
                textSize = 20f
            }
        )
        if (intent.getBooleanExtra("inverse", false)) {
            setContentView(
                object : android.view.View(this) {
                    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)

                    override fun onDraw(canvas: android.graphics.Canvas) {
                        // Stable grayscale/color gradients and Japanese strokes beneath marker.
                        for (y in 0 until height step 8) {
                            val v = (y / 8 * 17) % 256
                            paint.color = Color.rgb(v, (v * 3) % 256, (v * 7) % 256)
                            canvas.drawRect(
                                0f,
                                y.toFloat(),
                                width.toFloat(),
                                (y + 8).toFloat(),
                                paint,
                            )
                        }
                        paint.textSize = 32f
                        for (y in 40 until height step 48) {
                            paint.color = Color.BLACK
                            canvas.drawText("日本語 漢字 画面 ABC 123", 190f, y.toFloat(), paint)
                        }
                    }
                }
            )
        }
        startActivityForResult(
            getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent(),
            1,
        )
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1 && resultCode == RESULT_OK && data != null)
            startForegroundService(
                Intent(
                        this,
                        if (intent.getBooleanExtra("inverse", false))
                            InverseProbeService::class.java
                        else ProbeService::class.java,
                    )
                    .putExtra("consent", data)
            )
    }
}
