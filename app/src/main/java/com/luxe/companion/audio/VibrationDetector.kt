package com.luxe.companion.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Feels the machine's pump through the accelerometer. The dock phone stands on the machine, so the
 * vibratory pump shakes it: on the first two recorded shots (2026-12-15, Mi A2 Lite, BMI120 at 202 Hz)
 * vibration rose ~34–35 dB while the pump ran, as much as the mic's 50 Hz hum, in a quiet and a noisy
 * kitchen alike. It needs no permission and hears no voices.
 *
 * Every 100 ms (by the sensor's timestamps) it takes the spread (standard deviation) of the
 * acceleration's magnitude within that frame: gravity and slow tilts are constant over 100 ms and drop
 * out, and a jolt leaves nothing behind in the next frame (a running mean did: a knocked cup rang on
 * for half a second). In dB, it is compared with the room's floor (the quieter tenth of the last 10 s while off). [FRAMES] frames in
 * a row over [RISE_DB] *and* tonal switch it on; as many failing either switch it off. Tonal: over the
 * last 200 ms, power at [mainsHz] at least [TONE_DB] above its neighbours ±15 Hz. On the first shots the
 * pump's vibration was one narrow line at exactly 50 Hz (+62 dB over the median bin, its 100 Hz harmonic
 * ~30 dB lower), while knocks and handling (0.3–1 s jolts that fooled the level alone) were broadband. Events carry the timestamp (ns,
 * the sensor's clock) where the change began. Thresholds are first guesses from those two shots:
 * replay recordings with `tools/dock/vibe_edges.py` before trusting it with the timer.
 */
class VibrationDetector(
    private val mainsHz: Double = PumpDetector.DEFAULT_MAINS_HZ,
    private val onChange: (on: Boolean, atNs: Long) -> Unit,
) {
    private var started = false
    private var frameStartNs = 0L
    private var sum = 0.0
    private var sumSq = 0.0
    private var count = 0
    /** The last [WIN_NS] of readings (timestamp, |a| − g), for the tone test. */
    private val recent = ArrayDeque<Pair<Long, Double>>()
    private val history = ArrayDeque<Double>()
    private var floor = Double.NaN
    var on = false
        private set
    private var streak = 0

    /** dB of vibration over the floor in the last frame, for a meter (read from any thread). */
    @Volatile var overFloor = 0.0
        private set

    /** One accelerometer reading (m/s²) with its timestamp in ns. */
    fun feed(tNs: Long, x: Float, y: Float, z: Float) {
        // Offset by g so the sums stay small and the variance keeps its precision.
        val m = sqrt((x * x + y * y + z * z).toDouble()) - G
        if (!started) { started = true; frameStartNs = tNs }
        if (tNs - frameStartNs >= HOP_NS) {
            frame(tNs)
            frameStartNs = tNs
            sum = 0.0
            sumSq = 0.0
            count = 0
        }
        sum += m
        sumSq += m * m
        count++
        recent.addLast(tNs to m)
        while (tNs - recent.first().first > WIN_NS) recent.removeFirst()
    }

    private fun frame(tNs: Long) {
        if (count < 2) return
        val mean = sum / count
        val sd = sqrt((sumSq / count - mean * mean).coerceAtLeast(0.0))
        // dB of milli-g; +1e-3 keeps log10 finite on a perfectly still sensor.
        val db = 20 * log10(sd / G * 1000 + 1e-3)
        if (!on) {
            history.addLast(db)
            if (history.size > FLOOR_FRAMES) history.removeFirst()
            floor = history.sorted()[history.size / 10]
        }
        overFloor = db - floor
        // Until a second of quiet has been seen there is no floor to rise over.
        val loud = history.size >= MIN_FLOOR_FRAMES && db > floor + RISE_DB && tonal()
        streak = if (loud != on) streak + 1 else 0
        if (streak >= FRAMES) {
            on = loud
            streak = 0
            // The change began about FRAMES hops before this frame's end.
            onChange(on, tNs - FRAMES * HOP_NS)
        }
    }

    /** The last 200 ms carry a line at the mains frequency, well over its neighbours. */
    private fun tonal(): Boolean {
        if (recent.size < 8) return false
        val t0 = recent.first().first
        val span = (recent.last().first - t0).toDouble().coerceAtLeast(1.0)
        val mean = recent.sumOf { it.second } / recent.size
        fun power(f: Double): Double {
            var re = 0.0
            var im = 0.0
            for ((t, m) in recent) {
                val u = (t - t0) / span
                val w = (0.5 - 0.5 * cos(2 * PI * u)) * (m - mean)
                val ph = 2 * PI * f * (t - t0) / 1e9
                re += w * cos(ph)
                im -= w * sin(ph)
            }
            return re * re + im * im
        }
        val line = power(mainsHz)
        val side = (power(mainsHz - SIDE_OFFSET_HZ) + power(mainsHz + SIDE_OFFSET_HZ)) / 2
        return 10 * log10((line + 1e-12) / (side + 1e-12)) > TONE_DB
    }

    companion object {
        private const val G = 9.80665
        private const val HOP_NS = 100_000_000L
        private const val WIN_NS = 200_000_000L
        private const val SIDE_OFFSET_HZ = 15.0
        /** The mains line over its neighbours. */
        const val TONE_DB = 10.0
        private const val FRAMES = 3
        private const val FLOOR_FRAMES = 100
        private const val MIN_FLOOR_FRAMES = 10
        /** Over the floor; the pump measured ~34 dB over it. */
        const val RISE_DB = 15.0
    }
}
