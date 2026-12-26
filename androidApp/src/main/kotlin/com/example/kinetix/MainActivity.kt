package com.example.kinetix

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private val ui = Handler(Looper.getMainLooper())
    private var loading = true

    private lateinit var swService: MaterialSwitch
    private lateinit var swShake: MaterialSwitch
    private lateinit var swTap: MaterialSwitch
    private lateinit var swPocket: MaterialSwitch
    private lateinit var swAwake: MaterialSwitch
    private lateinit var swVibrate: MaterialSwitch
    private lateinit var sbShake: Slider
    private lateinit var sbTap: Slider
    private lateinit var tvMasterTitle: TextView
    private lateinit var tvMasterSub: TextView
    private lateinit var tvShakeAction: TextView
    private lateinit var tvDoubleAction: TextView
    private lateinit var tvTripleAction: TextView
    private lateinit var stAcc: TextView
    private lateinit var stOverlay: TextView
    private lateinit var stBattery: TextView
    private lateinit var tvLive: TextView

    private var lastShakeShown = 0f
    private var lastTapShown = 0f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = Prefs(this)
        Torch.init(this)

        swService = findViewById(R.id.swService)
        swShake = findViewById(R.id.swShake)
        swTap = findViewById(R.id.swTap)
        swPocket = findViewById(R.id.swPocket)
        swAwake = findViewById(R.id.swAwake)
        swVibrate = findViewById(R.id.swVibrate)
        sbShake = findViewById(R.id.sbShake)
        sbTap = findViewById(R.id.sbTap)
        tvMasterTitle = findViewById(R.id.tvMasterTitle)
        tvMasterSub = findViewById(R.id.tvMasterSub)
        tvShakeAction = findViewById(R.id.tvShakeAction)
        tvDoubleAction = findViewById(R.id.tvDoubleAction)
        tvTripleAction = findViewById(R.id.tvTripleAction)
        stAcc = findViewById(R.id.stAcc)
        stOverlay = findViewById(R.id.stOverlay)
        stBattery = findViewById(R.id.stBattery)
        tvLive = findViewById(R.id.tvLive)

        swService.isChecked = prefs.serviceEnabled
        swShake.isChecked = prefs.shakeEnabled
        swTap.isChecked = prefs.tapEnabled
        swPocket.isChecked = prefs.pocketGuard
        swAwake.isChecked = prefs.keepAwake
        swVibrate.isChecked = prefs.vibrate
        sbShake.value = prefs.shakeSensitivity.toFloat()
        sbTap.value = prefs.tapSensitivity.toFloat()
        refreshActionLabels()
        loading = false

        listOf(swService, swShake, swTap, swPocket, swAwake, swVibrate).forEach {
            it.setOnCheckedChangeListener { _, _ -> saveAndApply() }
        }
        sbShake.addOnChangeListener { _, _, fromUser -> if (fromUser) saveAndApply() }
        sbTap.addOnChangeListener { _, _, fromUser -> if (fromUser) saveAndApply() }

        findViewById<View>(R.id.rowShake).setOnClickListener { chooseAction(Prefs.SLOT_SHAKE, "When I shake") }
        findViewById<View>(R.id.rowDouble).setOnClickListener { chooseAction(Prefs.SLOT_DOUBLE, "When I double-tap the back") }
        findViewById<View>(R.id.rowTriple).setOnClickListener { chooseAction(Prefs.SLOT_TRIPLE, "When I triple-tap the back") }

        findViewById<Button>(R.id.btnAccessibility).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        findViewById<Button>(R.id.btnOverlay).setOnClickListener {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        findViewById<Button>(R.id.btnBattery).setOnClickListener {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        }


        findViewById<Button>(R.id.btnTestTorch).setOnClickListener {
            Torch.toggle(this)?.let { Toast.makeText(this, it, Toast.LENGTH_LONG).show() }
        }
        findViewById<Button>(R.id.btnTestDouble).setOnClickListener {
            ActionRunner.run(this, prefs.action(Prefs.SLOT_DOUBLE), prefs.app(Prefs.SLOT_DOUBLE))
        }

        val version = try {
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (e: Exception) {
            ""
        }
        findViewById<TextView>(R.id.tvVersion).text = "Kinetix v$version · open source · no internet permission"

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    private fun saveAndApply() {
        if (loading) return
        prefs.serviceEnabled = swService.isChecked
        prefs.shakeEnabled = swShake.isChecked
        prefs.tapEnabled = swTap.isChecked
        prefs.pocketGuard = swPocket.isChecked
        prefs.keepAwake = swAwake.isChecked
        prefs.vibrate = swVibrate.isChecked
        prefs.shakeSensitivity = sbShake.value.toInt()
        prefs.tapSensitivity = sbTap.value.toInt()
        if (prefs.serviceEnabled) ShakeService.start(this) else ShakeService.stop(this)
    }

    private fun chooseAction(slot: Int, title: String) {
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setSingleChoiceItems(ActionRunner.NAMES.toTypedArray(), prefs.action(slot)) { d, which ->
                d.dismiss()
                prefs.setAction(slot, which)
                if (which == ActionRunner.OPEN_APP) {
                    pickApp(slot)
                } else {
                    refreshActionLabels()
                    saveAndApply()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun pickApp(slot: Int) {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(intent, 0)
            .map { it.loadLabel(pm).toString() to it.activityInfo.packageName }
            .distinctBy { it.second }
            .sortedBy { it.first.lowercase() }
        MaterialAlertDialogBuilder(this)
            .setTitle("Choose an app")
            .setItems(apps.map { it.first }.toTypedArray()) { _, i ->
                prefs.setApp(slot, apps[i].second)
                refreshActionLabels()
                saveAndApply()
            }
            .setOnCancelListener {
                refreshActionLabels()
                saveAndApply()
            }
            .show()
    }

    private fun label(slot: Int): String {
        val a = prefs.action(slot)
        var t = ActionRunner.NAMES[a]
        if (a == ActionRunner.OPEN_APP) {
            t += " · " + (prefs.app(slot)?.let { appLabel(it) } ?: "none chosen")
        }
        return t
    }

    private fun refreshActionLabels() {
        tvShakeAction.text = label(Prefs.SLOT_SHAKE)
        tvDoubleAction.text = label(Prefs.SLOT_DOUBLE)
        tvTripleAction.text = label(Prefs.SLOT_TRIPLE)
    }

    private fun appLabel(pkg: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) {
        pkg
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            Toast.makeText(this, "No browser found", Toast.LENGTH_SHORT).show()
        }
    }

    // ---------- live status, refreshed ~2-3 times a second ----------
    private val poll = object : Runnable {
        override fun run() {
            refreshStatus()
            ui.postDelayed(this, 400)
        }
    }

    private fun setStatus(tv: TextView, ok: Boolean, good: String, bad: String) {
        tv.text = if (ok) "✔ $good" else "✘ $bad"
        tv.setTextColor(ContextCompat.getColor(this, if (ok) R.color.st_ok else R.color.st_bad))
    }

    private fun refreshStatus() {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        val running = SystemClock.elapsedRealtime() - Monitor.lastEvent < 1500
        val on = swService.isChecked

        tvMasterTitle.text = if (on) "Kinetix is ON" else "Kinetix is OFF"
        tvMasterSub.text = when {
            !on -> "Turn on to enable your gestures"
            running -> "Listening for your gestures"
            else -> "Starting… (if this stays, see Setup below)"
        }

        setStatus(stAcc, TapAccessibilityService.instance != null, "Enabled", "Not enabled (needed for most actions)")
        setStatus(stOverlay, Settings.canDrawOverlays(this), "Allowed", "Not allowed (helps open apps in background)")
        setStatus(stBattery, pm.isIgnoringBatteryOptimizations(packageName), "Unrestricted", "Restricted (service may be killed)")

        if (Monitor.shakePeak > 1f) lastShakeShown = Monitor.shakePeak
        if (Monitor.tapPeak > 1f) lastTapShown = Monitor.tapPeak
        Monitor.shakePeak = 0f
        Monitor.tapPeak = 0f
        tvLive.text = "Last movement strength: %.1f\nLast tap-like spike: %.1f".format(lastShakeShown, lastTapShown)
    }

    override fun onResume() {
        super.onResume()
        ui.post(poll)
    }

    override fun onPause() {
        super.onPause()
        ui.removeCallbacks(poll)
    }
}
