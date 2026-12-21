package com.luxe.companion.audio

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedWriter
import java.io.File
import java.util.Locale

/**
 * Probe for the phone's other sensors, saved next to a [PumpProbe] recording (2026-12-15, owner: "the
 * accelerometer is pretty neat"). The phone stands on the machine, so the pump and the grinder should
 * shake it; this collects the data to find out how clearly, before any detector is written.
 *
 * While running it writes `<recording>.motion.csv`: one row per reading, `t_s,s,x,y,z`, where `t_s` is
 * seconds from the recording's start (the same zero as the WAV's sample 0, within the recorder's
 * latency) and `s` is the sensor: `a` accelerometer (m/s²), `g` gyroscope (rad/s), `m` magnetometer (µT),
 * `p` proximity (cm, in x), `b` battery temperature (°C, in x, polled once a second). Every sensor
 * runs at its fastest rate. [stop] returns what each sensor is and the rate it actually delivered,
 * for the recording's JSON.
 */
class MotionLog(
    private val context: Context,
    /** Pump vibration felt by [VibrationDetector], live: on/off and the time from the recording's start (ns). */
    private val onVibration: ((on: Boolean, sinceStartNs: Long) -> Unit)? = null,
    /** The pump buzzes at the mains frequency (50 Hz EU/UK, 60 Hz US/CA); read at each start. */
    private val mainsHz: () -> Double = { PumpDetector.DEFAULT_MAINS_HZ },
) : SensorEventListener {
    private val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager?
    private val sensors: List<Pair<String, Sensor>> = listOfNotNull(
        sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { "a" to it },
        sm?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)?.let { "g" to it },
        sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)?.let { "m" to it },
        sm?.getDefaultSensor(Sensor.TYPE_PROXIMITY)?.let { "p" to it },
    )
    private val codes = sensors.associate { (c, s) -> s.type to c }

    private var worker: HandlerThread? = null
    private var handler: Handler? = null
    private var out: BufferedWriter? = null
    private var t0Ns = 0L
    private var maxNs = 0L
    private val counts = mutableMapOf<String, Int>()
    private val firstNs = mutableMapOf<String, Long>()
    private val lastNs = mutableMapOf<String, Long>()
    /**
     * Accelerometer timestamp minus elapsedRealtimeNanos when its first reading arrived: checks the clock base.
     * (Not proximity's: an on-change sensor first replays its last value with that old timestamp.)
     */
    private var clockSkewNs: Long? = null
    private var vibration: VibrationDetector? = null
    private var batteryStart: Float? = null
    private var batteryEnd: Float? = null

    /** Starts logging to [file]; [t0Elapsed] is the recording's start (elapsedRealtime, ms). */
    fun start(file: File, t0Elapsed: Long, maxS: Int) {
        if (worker != null || sm == null) return
        t0Ns = t0Elapsed * 1_000_000
        maxNs = maxS * 1_000_000_000L
        counts.clear(); firstNs.clear(); lastNs.clear(); clockSkewNs = null
        vibration = onVibration?.let { cb -> VibrationDetector(mainsHz()) { on, at -> cb(on, at - t0Ns) } }
        out = runCatching { file.bufferedWriter().apply { write("t_s,s,x,y,z\n") } }.getOrNull() ?: return
        val w = HandlerThread("motion-probe").apply { start() }
        worker = w
        val h = Handler(w.looper)
        handler = h
        // Callbacks arrive on the worker thread, which also owns the writer: no locking.
        sensors.forEach { (_, s) -> sm.registerListener(this, s, SensorManager.SENSOR_DELAY_FASTEST, h) }
        batteryStart = batteryC()
        h.post(object : Runnable {
            override fun run() {
                val now = SystemClock.elapsedRealtimeNanos()
                batteryC()?.let { batteryEnd = it; row("b", now, it, 0f, 0f) }
                if (worker != null) h.postDelayed(this, 1000)
            }
        })
    }

    override fun onSensorChanged(e: SensorEvent) {
        val c = codes[e.sensor.type] ?: return
        val v = e.values
        if (c == "a") {
            if (clockSkewNs == null) clockSkewNs = e.timestamp - SystemClock.elapsedRealtimeNanos()
            vibration?.feed(e.timestamp, v[0], v[1], v[2])
        }
        if (row(c, e.timestamp, v[0], v.getOrElse(1) { 0f }, v.getOrElse(2) { 0f })) {
            counts[c] = (counts[c] ?: 0) + 1
            firstNs.getOrPut(c) { e.timestamp }
            lastNs[c] = e.timestamp
        }
    }

    private fun row(c: String, ns: Long, x: Float, y: Float, z: Float): Boolean {
        val dt = ns - t0Ns
        if (dt > maxNs) return false // same cap as the audio: a forgotten screen stops growing the file
        val o = out ?: return false
        runCatching { o.write(String.format(Locale.ROOT, "%.4f,%s,%.5g,%.5g,%.5g\n", dt / 1e9, c, x, y, z)) }
        return true
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    /** Stops and returns the sensors, their rates and the battery temperature, for the recording's JSON. */
    fun stop(): JSONObject? {
        val w = worker ?: return null
        sm?.unregisterListener(this)
        worker = null
        // Close on the worker so no callback writes after the file is closed.
        handler?.post { runCatching { out?.close() }; out = null }
        w.quitSafely()
        w.join(1500)
        handler = null
        return JSONObject()
            .put("clockSkewMs", clockSkewNs?.let { it / 1e6 })
            .put("batteryStartC", batteryStart)
            .put("batteryEndC", batteryEnd)
            .put("sensors", JSONArray().apply {
                sensors.forEach { (c, s) ->
                    val n = counts[c] ?: 0
                    val span = ((lastNs[c] ?: 0L) - (firstNs[c] ?: 0L)) / 1e9
                    put(JSONObject()
                        .put("code", c).put("name", s.name).put("vendor", s.vendor)
                        .put("minDelayUs", s.minDelay).put("maxDelayUs", s.maxDelay)
                        .put("fifo", s.fifoMaxEventCount).put("resolution", s.resolution.toDouble())
                        .put("maxRange", s.maximumRange.toDouble())
                        .put("events", n)
                        .put("hz", if (n > 1 && span > 0) (n - 1) / span else 0.0))
                }
            })
    }

    private fun batteryC(): Float? = runCatching {
        val i: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)?.takeIf { it != Int.MIN_VALUE }?.div(10f)
    }.getOrNull()
}
