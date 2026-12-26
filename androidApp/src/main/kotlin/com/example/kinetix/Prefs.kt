package com.example.kinetix

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("kinetix_prefs", Context.MODE_PRIVATE)

    companion object {
        const val SLOT_SHAKE = 0
        const val SLOT_DOUBLE = 1
        const val SLOT_TRIPLE = 2
    }

    private fun bool(key: String, def: Boolean) = sp.getBoolean(key, def)
    private fun putBool(key: String, v: Boolean) = sp.edit().putBoolean(key, v).apply()

    var serviceEnabled: Boolean
        get() = bool("service", false)
        set(v) = putBool("service", v)

    var shakeEnabled: Boolean
        get() = bool("shake_on", true)
        set(v) = putBool("shake_on", v)

    /** 0..100, higher = easier to trigger */
    var shakeSensitivity: Int
        get() = sp.getInt("shake_sens2", 70)
        set(v) = sp.edit().putInt("shake_sens2", v).apply()

    var tapEnabled: Boolean
        get() = bool("tap_on", false)
        set(v) = putBool("tap_on", v)

    var tapSensitivity: Int
        get() = sp.getInt("tap_sens2", 70)
        set(v) = sp.edit().putInt("tap_sens2", v).apply()

    var keepAwake: Boolean
        get() = bool("keep_awake", true)
        set(v) = putBool("keep_awake", v)

    var vibrate: Boolean
        get() = bool("vibrate", true)
        set(v) = putBool("vibrate", v)

    var pocketGuard: Boolean
        get() = bool("pocket_guard", false)
        set(v) = putBool("pocket_guard", v)

    fun action(slot: Int): Int = sp.getInt(
        "action_$slot",
        when (slot) {
            SLOT_SHAKE -> ActionRunner.TORCH
            SLOT_DOUBLE -> ActionRunner.CAMERA
            else -> ActionRunner.NONE
        }
    )

    fun setAction(slot: Int, v: Int) = sp.edit().putInt("action_$slot", v).apply()
    fun app(slot: Int): String? = sp.getString("app_$slot", null)
    fun setApp(slot: Int, v: String?) = sp.edit().putString("app_$slot", v).apply()
}
