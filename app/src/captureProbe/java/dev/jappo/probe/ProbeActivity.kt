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
        startActivityForResult(
            getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent(),
            1,
        )
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1 && resultCode == RESULT_OK && data != null)
            startForegroundService(Intent(this, ProbeService::class.java).putExtra("consent", data))
    }
}
