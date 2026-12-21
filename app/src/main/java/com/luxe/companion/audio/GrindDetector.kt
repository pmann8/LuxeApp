package com.luxe.companion.audio

import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.log10

/**
 * Hears the built-in grinder. Untuned first version (2026-12-09): no grinder recordings yet, so the
 * thresholds are guesses; each grind step saves `grind_<millis>.wav` + `.json` for tuning.
 *
 * The grinder's motor and burrs make a loud, steady, broadband noise, unlike the pump (a 50 Hz hum)
 * and unlike voices (they rise and fall several times a second). So every 100 ms it measures the
 * treble: the level of the sample-to-sample difference, which cuts 50 Hz by ~34 dB and lifts the
 * hiss of the burrs. On: [RISE_DB] over the room's own floor for [ON_FRAMES] frames in a row, with
 * the last [ON_FRAMES] frames within [STEADY_DB] of each other (a motor, not speech). Off: back under
 * floor + [FALL_DB] for [OFF_FRAMES] frames. Events carry the sample where the change began.
 *
 * Tone gate (2026-12-15, 27 dock recordings): real grinds sit at a spectral centroid of 1.9–5 kHz, the phantom
 * starts (talk, a podcast, knocks in a loud room) at 0.35–1.3 kHz and only +16…+22 dB. So a start also needs the
 * frames' RMS frequency (from E[Δx²]/E[x²]: 2 − 2cos ω for a tone) at [MIN_TREBLE_HZ] or more on average, and all
 * [ON_FRAMES] frames over the rise, not only the last. Replayed: keeps 6/6 grinds (lowest 2131 Hz), drops 6/7 short phantoms.
 */
class GrindDetector(private val onChange: (on: Boolean, sample: Long) -> Unit) : MicDetector {
    private var prev = 0
    private var acc = 0.0
    private var accRaw = 0.0
    private val tones = ArrayDeque<Double>()
    private var count = 0
    private var total = 0L
    private val recent = ArrayDeque<Double>()
    private val history = ArrayDeque<Double>()
    private var floor = Double.NaN
    var on = false
        private set
    private var streak = 0

    /**
     * Loud runs that did not start a grind, and why (issue #24: an ES701 grinder heard late or not at all). Each frame
     * over [RISE_DB] while off is counted under the first gate it failed: `building` (fewer than [ON_FRAMES] loud
     * frames yet), `unsteady` (the last frames spread over [STEADY_DB]), `dull` (RMS frequency under [MIN_TREBLE_HZ]).
     * Kept in the saved recording's JSON so a stranger's files say which gate to move.
     */
    class Miss(val startSample: Long) {
        var frames = 0
        var maxOver = 0.0
        var trebleSum = 0.0
        var trebleMin = Double.MAX_VALUE
        val reasons = sortedMapOf<String, Int>()
        /** The run ended with a grind heard (it started late), not with silence. */
        var thenOn = false
    }
    val misses = mutableListOf<Miss>()
    private var miss: Miss? = null
    /** The floor when each grind was heard starting (dB), to compare rooms and phones. */
    val floorsAtOn = mutableListOf<Double>()

    /** dB over the room's floor in the last frame, for a live meter (read from any thread). */
    @Volatile var overFloor = 0.0
        private set

    override fun feed(buf: ShortArray, n: Int) {
        for (i in 0 until n) {
            val x = buf[i].toInt()
            val d = (x - prev).toDouble()
            prev = x
            acc += d * d
            accRaw += x.toDouble() * x
            total++
            if (++count == HOP) {
                tones.addLast(rmsHz(acc, accRaw))
                if (tones.size > ON_FRAMES) tones.removeFirst()
                frame(10 * log10(acc / HOP + 1))
                acc = 0.0
                accRaw = 0.0
                count = 0
            }
        }
    }

    private fun frame(level: Double) {
        recent.addLast(level)
        if (recent.size > ON_FRAMES) recent.removeFirst()
        if (!on) {
            history.addLast(level)
            if (history.size > FLOOR_FRAMES) history.removeFirst()
            floor = history.sorted()[history.size / 5]
        }
        overFloor = level - floor
        // Wait for a second of room before judging anything.
        if (history.size < 10) return
        val steady = recent.size == ON_FRAMES && recent.max() - recent.min() < STEADY_DB &&
            (on || (tones.average() >= MIN_TREBLE_HZ && recent.all { it - floor > RISE_DB }))
        val want = if (on) overFloor > FALL_DB else overFloor > RISE_DB && steady
        if (!on && !want) noteMiss(overFloor > RISE_DB)
        streak = if (want != on) streak + 1 else 0
        if (streak >= (if (on) OFF_FRAMES else 1) && (on || steady)) {
            on = want
            if (on) {
                miss?.thenOn = true
                miss = null
                if (floorsAtOn.size < 50) floorsAtOn += floor
            }
            streak = 0
            val back = if (on) ON_FRAMES else OFF_FRAMES
            onChange(on, (total - back * HOP).coerceAtLeast(0))
        }
    }

    private fun noteMiss(loud: Boolean) {
        if (!loud) { miss = null; return }
        val m = miss ?: Miss((total - HOP).coerceAtLeast(0)).also { if (misses.size < MAX_MISSES) misses += it; miss = it }
        val treble = tones.average()
        val why = when {
            recent.size < ON_FRAMES || !recent.all { it - floor > RISE_DB } -> "building"
            recent.max() - recent.min() >= STEADY_DB -> "unsteady"
            treble < MIN_TREBLE_HZ -> "dull"
            else -> "other"
        }
        m.frames++
        m.maxOver = maxOf(m.maxOver, overFloor)
        m.trebleSum += treble
        m.trebleMin = minOf(m.trebleMin, treble)
        m.reasons[why] = (m.reasons[why] ?: 0) + 1
    }

    companion object {
        private const val MAX_MISSES = 200
        /** RMS frequency of a frame from its difference energy [d] and raw energy [x]: E[Δx²]/E[x²] = 2 − 2cos ω. */
        fun rmsHz(d: Double, x: Double): Double {
            if (x <= 0.0) return 0.0
            val c = (1 - d / x / 2).coerceIn(-1.0, 1.0)
            return acos(c) * PumpProbe.RATE / (2 * PI)
        }
        /** Grinder burrs are treble; voices and knocks are not (see the class note). */
        const val MIN_TREBLE_HZ = 2000.0
        private const val HOP = PumpProbe.RATE / 10
        /** The room's floor: the quieter fifth of the last 10 s heard while not grinding. */
        private const val FLOOR_FRAMES = 100
        const val RISE_DB = 15.0
        const val FALL_DB = 7.0
        const val STEADY_DB = 6.0
        const val ON_FRAMES = 6
        const val OFF_FRAMES = 5
        /** Shorter runs are not a dose being ground (a bump, a cup on the tray). */
        const val MIN_GRIND_S = 2.0
    }
}
