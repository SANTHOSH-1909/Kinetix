package com.example.kinetix

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.KeyEvent
import android.widget.Toast

/** One place that knows the phone's flashlight state. */
object Torch {
    @Volatile var isOn = false
    private var id: String? = null
    private var ready = false

    fun init(context: Context) {
        if (ready) return
        val cm = context.applicationContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        id = runCatching {
            cm.cameraIdList.firstOrNull { cid ->
                val ch = cm.getCameraCharacteristics(cid)
                ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    ch.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            }
        }.getOrNull()
        cm.registerTorchCallback(object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId == id) isOn = enabled
            }
        }, Handler(Looper.getMainLooper()))
        ready = true
    }

    /** Returns an error message, or null when it worked. */
    fun toggle(context: Context): String? {
        init(context)
        val cid = id ?: return "No flashlight found on this phone"
        val cm = context.applicationContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        return try {
            cm.setTorchMode(cid, !isOn)
            null
        } catch (e: Exception) {
            e.message ?: "Flashlight error"
        }
    }
}

object ActionRunner {
    const val NONE = 0
    const val TORCH = 1
    const val CAMERA = 2
    const val SCREENSHOT = 3
    const val OPEN_APP = 4
    const val OCR = 5
    const val MEDIA = 6
    const val LOCK = 7
    const val NOTIFICATIONS = 8
    const val QUICK_SETTINGS = 9
    const val RECENTS = 10
    const val HOME = 11

    val NAMES = listOf(
        "Do nothing",
        "Toggle flashlight",
        "Open camera",
        "Take screenshot",
        "Open an app",
        "Copy text from screen (OCR)",
        "Play / pause media",
        "Lock screen",
        "Open notification panel",
        "Open quick settings",
        "Recent apps",
        "Go to home screen"
    )

    fun toast(ctx: Context, msg: String) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(ctx.applicationContext, msg, Toast.LENGTH_SHORT).show()
        }
    }

    fun run(ctx: Context, action: Int, appPackage: String?) {
        when (action) {
            NONE -> {}
            TORCH -> Torch.toggle(ctx)?.let { toast(ctx, it) }
            CAMERA -> launch(ctx, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            OPEN_APP -> {
                val i = appPackage?.let { ctx.packageManager.getLaunchIntentForPackage(it) }
                if (i == null) toast(ctx, "Choose an app first") else launch(ctx, i)
            }
            MEDIA -> mediaPlayPause(ctx)
            else -> {
                val acc = TapAccessibilityService.instance
                if (acc == null) {
                    toast(ctx, "Turn on Kinetix in Accessibility settings first")
                    return
                }
                when (action) {
                    SCREENSHOT -> acc.screenshot()
                    OCR -> acc.copyScreenText()
                    LOCK -> acc.lockScreen()
                    NOTIFICATIONS -> acc.openNotifications()
                    QUICK_SETTINGS -> acc.openQuickSettings()
                    RECENTS -> acc.openRecents()
                    HOME -> acc.goHome()
                }
            }
        }
    }

    private fun launch(ctx: Context, intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            val c: Context = TapAccessibilityService.instance ?: ctx
            c.startActivity(intent)
        } catch (e: Exception) {
            toast(ctx, "Could not open: ${e.message}")
        }
    }

    private fun mediaPlayPause(ctx: Context) {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
    }
}
