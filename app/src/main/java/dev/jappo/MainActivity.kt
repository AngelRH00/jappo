package dev.jappo

import android.app.Activity
import android.app.ActivityOptions
import android.content.Intent
import android.hardware.display.DisplayManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import dev.jappo.capture.CaptureService
import dev.jappo.domain.imageSampleSize
import dev.jappo.domain.wrapIndex
import dev.jappo.ui.JappoScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val state
        get() = (application as JappoApplication).state

    private var lastAxis = 0L
    private var imageImport: Job? = null
    private val capturePermission =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK && result.data != null) {
                startForegroundService(
                    Intent(this, CaptureService::class.java).putExtra("permission", result.data)
                )
            } else state.status = "Screen capture permission was not granted."
        }
    private val notifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
    private val imagePicker =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                lifecycleScopeLaunchImage(uri)
            }
        }

    private fun lifecycleScopeLaunchImage(uri: Uri) {
        imageImport?.cancel()
        imageImport =
            lifecycleScope.launch {
                var bitmap: android.graphics.Bitmap? = null
                try {
                    withContext(Dispatchers.IO) {
                        val options =
                            android.graphics.BitmapFactory.Options().apply {
                                inJustDecodeBounds = true
                            }
                        contentResolver.openInputStream(uri).use {
                            android.graphics.BitmapFactory.decodeStream(it, null, options)
                        }
                        options.inSampleSize = imageSampleSize(options.outWidth, options.outHeight)
                        options.inJustDecodeBounds = false
                        bitmap =
                            contentResolver.openInputStream(uri).use {
                                android.graphics.BitmapFactory.decodeStream(it, null, options)
                            }
                    }
                    val decoded = bitmap ?: error("Unsupported image")
                    state.overlayAction?.invoke(null)
                    state.process(decoded, showOverlay = false)
                    bitmap = null
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (error: Exception) {
                    state.status = "Image import failed: ${error.message}"
                } finally {
                    bitmap?.recycle()
                }
            }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= 33)
            notifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        val displays = getSystemService(DisplayManager::class.java).displays.toList()
        setContent {
            JappoScreen(
                state,
                onControllerKey = { handleControllerKey(it) },
                onStart = {
                    capturePermission.launch(
                        getSystemService(MediaProjectionManager::class.java)
                            .createScreenCaptureIntent()
                    )
                },
                onOverlay = {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName"),
                        )
                    )
                },
                onImport = { imagePicker.launch("image/*") },
                diagnostics =
                    displays.joinToString("\n") {
                        "Display ${it.displayId}: ${it.name} (${it.mode.physicalWidth} × ${it.mode.physicalHeight})"
                    },
                displays = displays.map { it.displayId to it.name },
                onMove = { id ->
                    try {
                        val options = ActivityOptions.makeBasic().setLaunchDisplayId(id)
                        startActivity(
                            Intent(this, MainActivity::class.java)
                                .addFlags(
                                    Intent.FLAG_ACTIVITY_NEW_TASK or
                                        Intent.FLAG_ACTIVITY_MULTIPLE_TASK
                                ),
                            options.toBundle(),
                        )
                        finish()
                    } catch (error: Exception) {
                        state.status =
                            "Cannot move to this display: ${error.message}. Use the Thor launcher."
                    }
                },
            )
        }
    }

    override fun onStart() {
        super.onStart()
        state.readerOpened()
    }

    override fun onStop() {
        state.readerClosed()
        super.onStop()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean =
        handleControllerKey(event) || super.onKeyDown(keyCode, event)

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        handleControllerKey(event) || super.onKeyUp(keyCode, event)

    private fun handleControllerKey(event: KeyEvent): Boolean {
        val controller =
            event.source and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
                event.source and InputDevice.SOURCE_DPAD == InputDevice.SOURCE_DPAD ||
                event.device?.sources?.and(InputDevice.SOURCE_JOYSTICK) ==
                    InputDevice.SOURCE_JOYSTICK
        if (!controller) return false
        val supported =
            event.keyCode in
                setOf(
                    KeyEvent.KEYCODE_BUTTON_R1,
                    KeyEvent.KEYCODE_DPAD_UP,
                    KeyEvent.KEYCODE_DPAD_DOWN,
                    KeyEvent.KEYCODE_DPAD_LEFT,
                    KeyEvent.KEYCODE_DPAD_RIGHT,
                    KeyEvent.KEYCODE_BUTTON_A,
                    KeyEvent.KEYCODE_BUTTON_B,
                    KeyEvent.KEYCODE_BUTTON_L1,
                )
        if (!supported) return false
        if (event.action == KeyEvent.ACTION_DOWN) {
            state.inputStatus = "Button ${event.keyCode} (${event.device?.name ?: "controller"})"
            when (event.keyCode) {
                KeyEvent.KEYCODE_BUTTON_R1 -> if (event.repeatCount == 0) state.capture()
                KeyEvent.KEYCODE_DPAD_UP,
                KeyEvent.KEYCODE_DPAD_LEFT -> state.move(-1)
                KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_DPAD_RIGHT -> state.move(1)
                KeyEvent.KEYCODE_BUTTON_A ->
                    if (!state.detail) state.select(state.selected) else state.tab = 1
                KeyEvent.KEYCODE_BUTTON_B -> state.back()
                KeyEvent.KEYCODE_BUTTON_L1 -> state.tab = wrapIndex(state.tab, 1, 3)
            }
        }
        return true
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (
            event.source and InputDevice.SOURCE_JOYSTICK != InputDevice.SOURCE_JOYSTICK ||
                event.action != MotionEvent.ACTION_MOVE
        )
            return super.onGenericMotionEvent(event)
        val now = SystemClock.elapsedRealtime()
        if (now - lastAxis < 220) return true
        fun axis(id: Int) =
            event.getAxisValue(id).let {
                if (kotlin.math.abs(it) > 0.55f) if (it > 0) 1 else -1 else 0
            }
        val left = axis(MotionEvent.AXIS_Y).takeIf { it != 0 } ?: axis(MotionEvent.AXIS_X)
        val rightX = axis(MotionEvent.AXIS_Z)
        val rightY = axis(MotionEvent.AXIS_RZ)
        if (left != 0) state.move(left)
        if (rightX != 0) state.tab = wrapIndex(state.tab, rightX, 3)
        if (rightY != 0) state.scrollAction?.invoke(rightY)
        if (left != 0 || rightX != 0 || rightY != 0) {
            lastAxis = now
            state.inputStatus = "Sticks: left=$left right=$rightX,$rightY"
        }
        return true
    }
}
