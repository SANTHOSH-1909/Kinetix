package com.example.kinetix

import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/**
 * Used only to perform system actions (screenshot, lock, notifications...) and to grab the
 * screen once for on-device text recognition. It never reads or stores screen content otherwise.
 */
class TapAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: TapAccessibilityService? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    fun screenshot() { performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT) }
    fun lockScreen() { performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) }
    fun openNotifications() { performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) }
    fun openQuickSettings() { performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS) }
    fun openRecents() { performGlobalAction(GLOBAL_ACTION_RECENTS) }
    fun goHome() { performGlobalAction(GLOBAL_ACTION_HOME) }

    /** Takes a screenshot silently, reads the text on it (on-device) and copies it to the clipboard. */
    fun copyScreenText() {
        if (Build.VERSION.SDK_INT < 30) {
            ActionRunner.toast(this, "Copy-text needs Android 11 or newer")
            return
        }
        takeScreenshot(
            Display.DEFAULT_DISPLAY,
            mainExecutor,
            object : AccessibilityService.TakeScreenshotCallback {
                override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                    val buffer = result.hardwareBuffer
                    val bmp = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)
                        ?.copy(Bitmap.Config.ARGB_8888, false)
                    buffer.close()
                    if (bmp == null) {
                        ActionRunner.toast(this@TapAccessibilityService, "Could not read the screen")
                        return
                    }
                    recognise(bmp)
                }

                override fun onFailure(errorCode: Int) {
                    ActionRunner.toast(this@TapAccessibilityService, "Screenshot failed (code $errorCode)")
                }
            }
        )
    }

    private fun recognise(bmp: Bitmap) {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(InputImage.fromBitmap(bmp, 0))
            .addOnSuccessListener { result ->
                val text = result.text.trim()
                if (text.isEmpty()) {
                    ActionRunner.toast(this, "No text found on screen")
                } else {
                    val cb = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cb.setPrimaryClip(ClipData.newPlainText("Kinetix", text))
                    ActionRunner.toast(this, "Copied ${text.length} characters")
                }
            }
            .addOnFailureListener { ActionRunner.toast(this, "Text recognition failed") }
    }
}
