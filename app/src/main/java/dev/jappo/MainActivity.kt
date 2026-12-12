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

    private val bindings = dev.jappo.input.ControllerBindings()
    private val media by lazy { dev.jappo.input.MediaKeyDispatcher(this) }
    private var lastAxis = 0L
    private val navigationGate = dev.jappo.domain.DirectionRepeatGate()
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
        val displayManager = getSystemService(DisplayManager::class.java)
        val displays = androidx.compose.runtime.mutableStateOf(displayManager.displays.toList())
        val displayRevision = androidx.compose.runtime.mutableIntStateOf(0)
        val listener =
            object : DisplayManager.DisplayListener {
                override fun onDisplayAdded(id: Int) {
                    displays.value = displayManager.displays.toList()
                    displayRevision.intValue++
                }

                override fun onDisplayRemoved(id: Int) {
                    displays.value = displayManager.displays.toList()
                    displayRevision.intValue++
                }

                override fun onDisplayChanged(id: Int) {
                    displays.value = displayManager.displays.toList()
                    displayRevision.intValue++
                }
            }
        displayManager.registerDisplayListener(listener, android.os.Handler(mainLooper))
        lifecycle.addObserver(
            object : androidx.lifecycle.DefaultLifecycleObserver {
                override fun onDestroy(owner: androidx.lifecycle.LifecycleOwner) {
                    displayManager.unregisterDisplayListener(listener)
                }
            }
        )
        val activityCallback = window.callback
        window.callback =
            object : android.view.Window.Callback by activityCallback {
                override fun dispatchKeyEvent(event: KeyEvent): Boolean =
                    handleControllerKey(event) || activityCallback.dispatchKeyEvent(event)

                override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean =
                    if (
                        event.action == MotionEvent.ACTION_MOVE &&
                            (event.isFromSource(InputDevice.SOURCE_JOYSTICK) ||
                                event.isFromSource(InputDevice.SOURCE_DPAD))
                    )
                        onGenericMotionEvent(event)
                    else activityCallback.dispatchGenericMotionEvent(event)
            }
        setContent {
            val captured =
                androidx.compose.runtime
                    .remember(displayRevision.intValue) { displayManager.displays.toList() }
                    .firstOrNull { it.displayId == android.view.Display.DEFAULT_DISPLAY }
            val sourceRotation = captured?.rotation
            androidx.compose.runtime.LaunchedEffect(
                state.readerOrientation,
                sourceRotation,
                captured?.mode?.modeId,
            ) {
                val desired =
                    when (state.readerOrientation) {
                        "sensor" -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                        "portrait" -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        "reversePortrait" ->
                            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT
                        "landscape" -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                        "reverseLandscape" ->
                            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
                        else ->
                            if (
                                captured != null &&
                                    windowManager.defaultDisplay.displayId != captured.displayId
                            ) {
                                when (
                                    dev.jappo.domain.facingForDisplay(
                                        captured.mode.physicalWidth,
                                        captured.mode.physicalHeight,
                                        captured.rotation,
                                    )
                                ) {
                                    dev.jappo.domain.ReaderFacing.PORTRAIT ->
                                        android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                    dev.jappo.domain.ReaderFacing.LANDSCAPE ->
                                        android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                                    dev.jappo.domain.ReaderFacing.REVERSE_PORTRAIT ->
                                        android.content.pm.ActivityInfo
                                            .SCREEN_ORIENTATION_REVERSE_PORTRAIT
                                    dev.jappo.domain.ReaderFacing.REVERSE_LANDSCAPE ->
                                        android.content.pm.ActivityInfo
                                            .SCREEN_ORIENTATION_REVERSE_LANDSCAPE
                                }
                            } else android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                    }
                if (requestedOrientation != desired) requestedOrientation = desired
            }
            androidx.compose.runtime.LaunchedEffect(state.immersive) {
                val controller =
                    androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                controller.systemBarsBehavior =
                    androidx.core.view.WindowInsetsControllerCompat
                        .BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (state.immersive)
                    controller.hide(androidx.core.view.WindowInsetsCompat.Type.navigationBars())
                else controller.show(androidx.core.view.WindowInsetsCompat.Type.navigationBars())
            }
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
                    displays.value.joinToString("\n") {
                        "Display ${it.displayId}: ${it.name} (${it.mode.physicalWidth} × ${it.mode.physicalHeight})"
                    },
                displays =
                    displays.value
                        .filter {
                            it.isValid &&
                                it.displayId != state.captureDisplayId &&
                                (android.os.Build.VERSION.SDK_INT < 29 ||
                                    getSystemService(android.app.ActivityManager::class.java)
                                        .isActivityStartAllowedOnDisplay(
                                            this,
                                            it.displayId,
                                            Intent(this, MainActivity::class.java),
                                        ))
                        }
                        .map { it.displayId to it.name },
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

    private fun calibratedDirection(source: String, x: Int, y: Int): dev.jappo.domain.Direction {
        val rotation = windowManager.defaultDisplay.rotation
        val profile = state.controlProfiles[rotation]
        val basis =
            when (source) {
                "left" -> profile?.left
                "right" -> profile?.right
                else -> profile?.dpad
            }
        return basis?.map(x, y) ?: dev.jappo.domain.Direction(x, y)
    }

    private fun collectCalibration(source: String, x: Int, y: Int): Boolean {
        val current = state.calibration ?: return false
        if (current.rotation != windowManager.defaultDisplay.rotation) {
            state.calibration = null
            state.status = "Position changed. Start calibration again."
            return true
        }
        val next = current.accept(source, dev.jappo.domain.Direction(x, y))
        val profile = next.profile()
        if (profile != null) {
            state.storeControls(next.rotation, profile)
            state.calibration = null
            state.status = "Controls saved for this position."
            lastAxis = SystemClock.elapsedRealtime()
        } else state.calibration = next
        return true
    }

    private fun navigateDirection(source: String, x: Int, y: Int) {
        val profile = state.controlProfiles[windowManager.defaultDisplay.rotation]
        if (source in listOf("key", "hat") && profile != null && profile.route != source) return
        val direction = calibratedDirection(source, x, y)
        if (navigationGate.accept(direction, SystemClock.elapsedRealtime()))
            state.move(direction.step)
    }

    private fun handleControllerKey(event: KeyEvent): Boolean {
        val controller =
            event.source and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
                event.source and InputDevice.SOURCE_DPAD == InputDevice.SOURCE_DPAD ||
                event.device?.sources?.and(InputDevice.SOURCE_JOYSTICK) ==
                    InputDevice.SOURCE_JOYSTICK
        val dpad =
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> 0 to -1
                KeyEvent.KEYCODE_DPAD_DOWN -> 0 to 1
                KeyEvent.KEYCODE_DPAD_LEFT -> -1 to 0
                KeyEvent.KEYCODE_DPAD_RIGHT -> 1 to 0
                else -> null
            }
        if (!controller && dpad == null) return false
        if (dpad != null) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                state.diagnostics.add("dpad_key_events")
                state.diagnostics.set("last_dpad_key", event.keyCode.toLong())
                if (!collectCalibration("key", dpad.first, dpad.second))
                    navigateDirection("key", dpad.first, dpad.second)
            }
            return true
        }
        if (state.calibration != null) {
            if (event.keyCode == KeyEvent.KEYCODE_BUTTON_B && event.action == KeyEvent.ACTION_DOWN)
                state.calibration = null
            return true
        }
        val action = bindings.action(event.keyCode) ?: return false
        if (
            event.action == KeyEvent.ACTION_DOWN &&
                dev.jappo.domain.shouldDispatch(action, event.repeatCount)
        ) {
            state.inputStatus = "Button ${event.keyCode} → $action"
            when (action) {
                dev.jappo.domain.ReaderAction.CAPTURE -> state.capture()
                dev.jappo.domain.ReaderAction.PREVIOUS -> state.move(-1)
                dev.jappo.domain.ReaderAction.NEXT -> state.move(1)
                dev.jappo.domain.ReaderAction.CONFIRM ->
                    if (!state.detail) state.select(state.selected) else state.tab = 1
                dev.jappo.domain.ReaderAction.BACK -> state.back()
                dev.jappo.domain.ReaderAction.TOGGLE_HIGHLIGHTS -> state.toggleHighlights()
                dev.jappo.domain.ReaderAction.MEDIA_PLAY_PAUSE -> {
                    if (hasWindowFocus()) {
                        try {
                            media.playPause()
                            state.inputStatus = "Media play/pause sent; Android chooses the player"
                        } catch (error: RuntimeException) {
                            state.status = "Media control unavailable: ${error.message}"
                        }
                    }
                }
            }
        }
        return true
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (
            (!event.isFromSource(InputDevice.SOURCE_JOYSTICK) &&
                !event.isFromSource(InputDevice.SOURCE_DPAD)) ||
                event.action != MotionEvent.ACTION_MOVE
        )
            return super.onGenericMotionEvent(event)
        val now = SystemClock.elapsedRealtime()
        if (now - lastAxis < 220) return true
        fun axis(id: Int) =
            event.getAxisValue(id).let {
                if (kotlin.math.abs(it) > 0.55f) if (it > 0) 1 else -1 else 0
            }
        val hatX = axis(MotionEvent.AXIS_HAT_X)
        val hatY = axis(MotionEvent.AXIS_HAT_Y)
        val leftX = if (hatX != 0 || hatY != 0) hatX else axis(MotionEvent.AXIS_X)
        val leftY = if (hatX != 0 || hatY != 0) hatY else axis(MotionEvent.AXIS_Y)
        val rawRightX = axis(MotionEvent.AXIS_Z)
        val rawRightY = axis(MotionEvent.AXIS_RZ)
        if (state.calibration != null) {
            collectCalibration("hat", hatX, hatY)
            collectCalibration("left", axis(MotionEvent.AXIS_X), axis(MotionEvent.AXIS_Y))
            collectCalibration("right", rawRightX, rawRightY)
            return true
        }
        val right = calibratedDirection("right", rawRightX, rawRightY)
        if (leftX != 0 || leftY != 0)
            navigateDirection(if (hatX != 0 || hatY != 0) "hat" else "left", leftX, leftY)
        if (right.x != 0) state.tab = wrapIndex(state.tab, right.x, 3)
        if (right.y != 0) state.scrollAction?.invoke(right.y)
        if (hatX != 0 || hatY != 0) {
            state.diagnostics.add("hat_events")
            state.diagnostics.set("last_hat_x", hatX.toLong())
            state.diagnostics.set("last_hat_y", hatY.toLong())
        }
        if (leftX != 0 || leftY != 0 || right.step != 0) {
            lastAxis = now
            state.inputStatus = "Directions: left=$leftX,$leftY right=${right.x},${right.y}"
        }
        return true
    }
}
