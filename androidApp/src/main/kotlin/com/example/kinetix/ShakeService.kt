package com.example.kinetix

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Shared live readings so the main screen can show them while tuning. */
object Monitor {
    @Volatile var shakePeak = 0f
    @Volatile var tapPeak = 0f
    @Volatile var lastEvent = 0L
}

class ShakeService : Service(), SensorEventListener {

    companion object {
        private const val CHANNEL_ID = "kinetix_channel"
        private const val NOTIF_ID = 1
        private const val TAG = "Kinetix"

        fun start(c: Context) {
            ContextCompat.startForegroundService(c, Intent(c, ShakeService::class.java))
        }

        fun stop(c: Context) {
            c.stopService(Intent(c, ShakeService::class.java))
        }
    }

    private lateinit var prefs: Prefs
    private lateinit var sm: SensorManager
    private var wakeLock: PowerManager.WakeLock? = null
    private val main = Handler(Looper.getMainLooper())

    private val gravity = FloatArray(3)
    private var gravityReady = false

    // cached settings
    private var shakeOn = true
    private var shakeThr = 12f
    private var tapOn = false
    private var tapThr = 2.6f
    private var pocketGuard = false
    private var vibrateOn = true
    private var shakeAction = 0
    private var shakeApp: String? = null
    private var dblAction = 0
    private var dblApp: String? = null
    private var triAction = 0
    private var triApp: String? = null

    // shake state
    private var shakeArmed = true
    private var lastPeakTime = 0L
    private var firstPeak = 0L
    private var peakCount = 0
    private var lastShakeTrigger = 0L

    // tap state
    private var lastTapSample = 0L
    private var lastTapTime = 0L
    private var tapCount = 0
    private var lastTapTrigger = 0L

    // pocket guard (proximity sensor)
    @Volatile private var covered = false
    private var proxRegistered = false
    private val proxListener = object : SensorEventListener {
        override fun onSensorChanged(e: SensorEvent) {
            covered = e.values[0] < min(5f, e.sensor.maximumRange)
        }
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    private val tapRunnable = Runnable {
        if (tapCount == 2) {
            lastTapTrigger = SystemClock.elapsedRealtime()
            fire(dblAction, dblApp)
        }
        tapCount = 0
    }

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        sm = getSystemService(SENSOR_SERVICE) as SensorManager
        Torch.init(this)
        createChannel()
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        // 5,000 microseconds = ~200 readings per second (needed to catch quick taps)
        sm.registerListener(this, accel, 5_000)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        loadSettings()
        startForeground(NOTIF_ID, buildNotification())
        return START_STICKY
    }

    private fun loadSettings() {
        shakeOn = prefs.shakeEnabled
        shakeThr = 26f - prefs.shakeSensitivity * 0.2f      // 26 .. 6 m/s^2
        tapOn = prefs.tapEnabled
        tapThr = 6f - prefs.tapSensitivity * 0.048f          // 6 .. 1.2 m/s^2
        pocketGuard = prefs.pocketGuard
        vibrateOn = prefs.vibrate
        shakeAction = prefs.action(Prefs.SLOT_SHAKE); shakeApp = prefs.app(Prefs.SLOT_SHAKE)
        dblAction = prefs.action(Prefs.SLOT_DOUBLE); dblApp = prefs.app(Prefs.SLOT_DOUBLE)
        triAction = prefs.action(Prefs.SLOT_TRIPLE); triApp = prefs.app(Prefs.SLOT_TRIPLE)

        if (pocketGuard && !proxRegistered) {
            sm.getDefaultSensor(Sensor.TYPE_PROXIMITY)?.let {
                sm.registerListener(proxListener, it, SensorManager.SENSOR_DELAY_NORMAL)
                proxRegistered = true
            }
        } else if (!pocketGuard && proxRegistered) {
            sm.unregisterListener(proxListener)
            proxRegistered = false
            covered = false
        }

        if (prefs.keepAwake) {
            if (wakeLock == null) {
                val pm = getSystemService(POWER_SERVICE) as PowerManager
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Kinetix::sensors").apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }
        } else {
            wakeLock?.let { if (it.isHeld) it.release() }
            wakeLock = null
        }
    }

    override fun onSensorChanged(e: SensorEvent) {
        val now = SystemClock.elapsedRealtime()
        Monitor.lastEvent = now
        val v = e.values

        if (!gravityReady) {
            for (i in 0..2) gravity[i] = v[i]
            gravityReady = true
            return
        }
        for (i in 0..2) gravity[i] = 0.9f * gravity[i] + 0.1f * v[i]

        val lx = v[0] - gravity[0]
        val ly = v[1] - gravity[1]
        val lz = v[2] - gravity[2]
        val mag = sqrt(lx * lx + ly * ly + lz * lz)
        val horiz = hypot(lx, ly)
        val zDominant = abs(lz) > horiz

        Monitor.shakePeak = max(Monitor.shakePeak, mag)
        if (zDominant) Monitor.tapPeak = max(Monitor.tapPeak, abs(lz))

        if (pocketGuard && covered) return

        // ---------- SHAKE: two strong jerks within 1 s ----------
        if (shakeOn) {
            if (mag < shakeThr * 0.6f) shakeArmed = true
            if (shakeArmed && mag > shakeThr && now - lastPeakTime > 70) {
                shakeArmed = false
                lastPeakTime = now
                if (now - firstPeak > 1000) peakCount = 0
                if (peakCount == 0) firstPeak = now
                peakCount++
                Log.d(TAG, "shake peak #$peakCount strength=$mag threshold=$shakeThr")
                if (peakCount >= 2 && now - lastShakeTrigger > 1000) {
                    peakCount = 0
                    lastShakeTrigger = now
                    Log.d(TAG, "SHAKE TRIGGERED")
                    fire(shakeAction, shakeApp)
                }
            }
        }

        // ---------- BACK TAP: sharp spikes mostly front-to-back ----------
        val isShake = shakeOn && mag > shakeThr
        if (tapOn && !isShake && zDominant && abs(lz) > tapThr) {
            if (now - lastTapSample > 60) onTapSpike(now)
            lastTapSample = now
        }
    }

    private fun onTapSpike(now: Long) {
        if (now - lastTapTrigger < 800) return
        if (tapCount > 0 && now - lastTapTime > 450) tapCount = 0
        if (tapCount > 0 && now - lastTapTime < 90) return      // echo of the same tap
        tapCount++
        lastTapTime = now
        Log.d(TAG, "tap #$tapCount")
        main.removeCallbacks(tapRunnable)
        when {
            tapCount >= 3 -> {
                tapCount = 0
                lastTapTrigger = now
                Log.d(TAG, "TRIPLE TAP TRIGGERED")
                fire(triAction, triApp)
            }
            tapCount == 2 -> {
                if (triAction == ActionRunner.NONE) {
                    tapCount = 0
                    lastTapTrigger = now
                    Log.d(TAG, "DOUBLE TAP TRIGGERED")
                    fire(dblAction, dblApp)
                } else {
                    // wait a moment to see if a third tap follows
                    main.postDelayed(tapRunnable, 450)
                }
            }
        }
    }

    private fun fire(action: Int, app: String?) {
        if (action == ActionRunner.NONE) return
        buzz()
        ActionRunner.run(this, action, app)
    }

    @Suppress("DEPRECATION")
    private fun buzz() {
        if (!vibrateOn) return
        val vib = getSystemService(VIBRATOR_SERVICE) as Vibrator
        vib.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    private fun createChannel() {
        val ch = NotificationChannel(CHANNEL_ID, "Kinetix running", NotificationManager.IMPORTANCE_LOW)
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
    }

    private fun buildNotification(): Notification {
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle("Kinetix is active")
            .setContentText("Listening for your shake and back-tap gestures")
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        sm.unregisterListener(this)
        if (proxRegistered) sm.unregisterListener(proxListener)
        main.removeCallbacks(tapRunnable)
        wakeLock?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    override fun onBind(intent: Intent?): IBinder? = null
}
