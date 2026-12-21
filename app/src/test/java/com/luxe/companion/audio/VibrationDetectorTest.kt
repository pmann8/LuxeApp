package com.luxe.companion.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * The accelerometer pump detector on made-up readings shaped like the first real shots (BMI120 at 202 Hz,
 * pump ~34 dB over the idle floor). Real `.motion.csv` files are replayed with `tools/dock/vibe_edges.py`.
 */
class VibrationDetectorTest {
    private val hz = 202.0
    private val rnd = Random(1)

    /** Seconds of readings; [pump] says when the pump buzzes (50 Hz, aliased by the 202 Hz sampling). */
    private fun run(seconds: Double, pump: (Double) -> Boolean, noise: Double = 0.01, buzz: Double = 0.5, bump: (Double) -> Double = { 0.0 }): List<Pair<Boolean, Double>> {
        val events = mutableListOf<Pair<Boolean, Double>>()
        val d = VibrationDetector { on, ns -> events += on to ns / 1e9 }
        var i = 0
        while (i / hz < seconds) {
            val t = i / hz
            val v = noise * rnd.nextDouble(-1.0, 1.0) + (if (pump(t)) buzz * sin(2 * PI * 50 * t) else 0.0) + bump(t)
            d.feed((t * 1e9).toLong(), 0.1f, (9.81 + v).toFloat(), 0.2f)
            i++
        }
        return events
    }

    @Test fun preInfusionPulseAndMainRunAreFelt() {
        val e = run(60.0, { it in 10.0..11.3 || it in 20.0..48.0 })
        assertEquals(listOf(true, false, true, false), e.map { it.first })
        assertEquals(10.0, e[0].second, .3)
        assertEquals(11.3, e[1].second, .3)
        assertEquals(20.0, e[2].second, .3)
        assertEquals(48.0, e[3].second, .3)
    }

    @Test fun aQuietRoomFeelsNothing() {
        assertTrue(run(30.0, { false }).isEmpty())
    }

    @Test fun aSingleKnockIsNotThePump() {
        // A cup set down: one sharp jolt of 0.15 s.
        assertTrue(run(30.0, { false }, bump = { if (it in 15.0..15.15) 2.0 * sin(2 * PI * 30 * it) else 0.0 }).none { it.first })
    }

    @Test fun handlingTheMachineIsNot() {
        // Locking the portafilter: a second of strong broadband shaking (fooled the level-only detector).
        assertTrue(run(30.0, { false }, bump = { if (it in 15.0..16.0) 0.8 * rnd.nextDouble(-1.0, 1.0) else 0.0 }).none { it.first })
    }

    @Test fun aSixtyHertzPumpNeedsTheUsMains() {
        val e = mutableListOf<Boolean>()
        val d = VibrationDetector(mainsHz = 60.0) { on, _ -> e += on }
        var i = 0
        while (i / hz < 30) {
            val t = i / hz
            val v = .01 * rnd.nextDouble(-1.0, 1.0) + (if (t > 10) .5 * sin(2 * PI * 60 * t) else 0.0)
            d.feed((t * 1e9).toLong(), 0f, (9.81 + v).toFloat(), 0f)
            i++
        }
        assertEquals(listOf(true), e)
    }

    @Test fun aWeakBuzzUnderTheThresholdIsNot() {
        // ~6 dB over the floor: a fridge compressor through the counter, not the pump.
        assertTrue(run(30.0, { it > 10 }, buzz = 0.02).none { it.first })
    }
}
