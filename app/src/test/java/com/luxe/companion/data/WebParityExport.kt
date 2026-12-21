package com.luxe.companion.data

import com.luxe.companion.audio.BeepDetector
import com.luxe.companion.audio.GrindDetector
import com.luxe.companion.audio.PumpDetector
import com.luxe.companion.audio.PumpProbe
import com.luxe.companion.data.db.ShotEntity
import com.luxe.companion.data.machine.MachineFacts
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Random
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The web app ports the coach (web/src/coach.ts) and the pump ear (web/src/pump.ts). This test writes what the
 * phone's own code answers for a few hundred generated cases into web/src/gen/parity.json; the web's `npm test`
 * runs its ports on the same inputs and must give the same answers. It fails here when the JSON is stale
 * (rules changed on the phone): `./gradlew testDebugUnitTest -Pwebdata` rewrites it, then fix the web until its
 * test passes again.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class WebParityExport {

    // ------------------------------------------------------------------ coach

    private val drinks = listOf("espresso_single", "espresso_double", "espresso_quad", "americano_double", "cold_pressed_double")
    private val tastes = listOf("sour", "balanced", "bitter")

    private fun shotJson(s: ShotEntity) = JSONObject().apply {
        put("id", s.id); put("atMillis", s.atMillis); put("drinkId", s.drinkId); put("beanId", s.beanId ?: JSONObject.NULL)
        put("grindUsed", s.grindUsed); put("grindRec", s.grindRec ?: JSONObject.NULL); put("strengthDots", s.strengthDots)
        put("brewTemp", s.brewTemp ?: JSONObject.NULL); put("seconds", s.seconds); put("firstDripSeconds", s.firstDripSeconds ?: JSONObject.NULL)
        put("yieldMl", s.yieldMl ?: JSONObject.NULL); put("taste", s.taste ?: JSONObject.NULL); put("recipeId", s.recipeId ?: JSONObject.NULL)
        put("mainStartS", s.mainStartS ?: JSONObject.NULL); put("doseG", s.doseG ?: JSONObject.NULL)
        put("grindMax", s.grindMax ?: JSONObject.NULL)
    }

    private fun r1(v: Double) = (v * 10).roundToInt() / 10.0

    private fun randomShot(rnd: Random, id: Long, at: Long, drink: String): ShotEntity {
        val heard = rnd.nextInt(3) == 0
        val seconds = r1(18 + rnd.nextDouble() * 32)
        val nominal = MachineFacts.drink(drink)?.doseG
        return ShotEntity(
            id = id, atMillis = at, drinkId = drink, beanId = if (rnd.nextInt(4) == 0) 2L else 1L,
            grindUsed = 7 + rnd.nextInt(10), grindRec = if (rnd.nextInt(4) == 0) null else 8 + rnd.nextInt(8),
            strengthDots = 1 + rnd.nextInt(3), brewTemp = listOf("LO", "M", "HI", null)[rnd.nextInt(4)],
            seconds = seconds, firstDripSeconds = if (rnd.nextBoolean()) r1(10 + rnd.nextDouble() * 6) else null,
            yieldMl = if (rnd.nextInt(3) == 0) null else r1(18 + rnd.nextDouble() * 30),
            taste = if (rnd.nextInt(5) == 0) null else tastes[rnd.nextInt(3)],
            recipeId = if (rnd.nextInt(8) == 0) "recipe_cappuccino" else null,
            mainStartS = if (heard) r1(9 + rnd.nextDouble() * 3).coerceAtMost(seconds - 1) else null,
            doseG = if (nominal != null && rnd.nextInt(4) == 0) r1(nominal - 1 + rnd.nextDouble() * 2) else null,
        )
    }

    private fun range(r: ClosedFloatingPointRange<Double>?) = r?.let { JSONArray(listOf(it.start, it.endInclusive)) } ?: JSONObject.NULL
    private fun n(v: Any?) = v ?: JSONObject.NULL

    private fun readingJson(r: Reading) = JSONObject().apply {
        put("mainS", n(r.mainS)); put("timeEstimated", r.timeEstimated); put("time", n(r.time?.name)); put("yieldG", n(r.yieldG))
        put("targetMl", n(r.targetMl)); put("usualG", n(r.usualG)); put("yieldPct", n(r.yieldPct)); put("yield", n(r.yield?.name))
        put("timeBand", range(r.timeBand)); put("doseG", n(r.doseG)); put("flowGs", n(r.flowGs)); put("flowBand", range(r.flowBand))
        put("bandKind", r.bandKind.name); put("nominalDoseG", n(r.nominalDoseG)); put("ratio", n(r.ratio))
        put("timeLow", r.timeLow); put("timeHigh", r.timeHigh)
    }

    private fun coachCases(): JSONArray {
        val rnd = Random(20261216)
        val out = JSONArray()
        repeat(240) { c ->
            val drink = drinks[if (rnd.nextInt(3) == 0) rnd.nextInt(drinks.size) else rnd.nextInt(2)]
            val t0 = 1_765_000_000_000L
            val history = (0 until rnd.nextInt(12)).map { i ->
                randomShot(rnd, i + 1L, t0 + i * 3_600_000L, if (rnd.nextInt(5) == 0) drinks[rnd.nextInt(drinks.size)] else drink)
            }
            val shot = randomShot(rnd, 100L, t0 + 100 * 3_600_000L, drink)
            val earlier = history.filter { it.beanId == shot.beanId && it.drinkId == shot.drinkId && it.atMillis < shot.atMillis }
                .sortedByDescending { it.atMillis }
            val taste = tastes[rnd.nextInt(3)]
            val settling = if (rnd.nextInt(4) == 0) rnd.nextInt(3) else null
            val beanDay = if (rnd.nextInt(3) == 0) null else rnd.nextInt(130)
            val recNow = if (rnd.nextInt(4) == 0) 7 + rnd.nextInt(10) else null
            val puck = if (rnd.nextInt(3) != 0) null else PuckIssue.entries[rnd.nextInt(PuckIssue.entries.size)]
            val kind = MachineFacts.drink(drink)?.kind
            val all = history + shot
            val a = Coach.advise(shot, Taste.of(taste)!!, earlier, settling, beanDay, kind, recNow, all, puck)
            out.put(JSONObject().apply {
                put("case", c)
                put("shot", shotJson(shot)); put("taste", taste); put("earlier", JSONArray(earlier.map { shotJson(it) }))
                put("history", JSONArray(all.map { shotJson(it) })); put("settlingDone", n(settling)); put("beanDay", n(beanDay))
                put("kind", n(kind?.name?.lowercase())); put("recNow", n(recNow)); put("puck", n(puck?.key))
                put("expect", JSONObject().apply {
                    put("step", a.step.name); put("puck", n(a.puck?.key)); put("source", a.source.name); put("reason", a.reason.name)
                    put("notes", JSONArray(a.notes.map { it.name })); put("settlingDone", n(a.settlingDone)); put("grindTo", n(a.grindTo))
                    put("strengthTo", n(a.strengthTo?.dots)); put("tempTo", n(a.tempTo?.name)); put("triedGrind", n(a.triedGrind))
                    put("confidence", a.confidence.name); put("reading", readingJson(a.reading))
                    put("expectedSeconds", range(Coach.expectedSeconds(history, shot.beanId, drink, shot.yieldMl)))
                })
            })
        }
        return out
    }

    // ------------------------------------------------------------------ pump ear

    /**
     * Audio both sides can make sample for sample: an LCG for the room noise (integer maths), hum bursts at
     * [hz] with harmonics, a voice-ish tone, everything rounded to 16-bit. Same code in web/src/pump.test.ts.
     */
    private fun synth(spec: JSONObject): ShortArray {
        val rate = PumpProbe.RATE
        val n = (spec.getDouble("seconds") * rate).toInt()
        val hz = spec.getDouble("hz")
        val noise = spec.getDouble("noise")
        val bursts = spec.getJSONArray("bursts")
        val voice = spec.optDouble("voice", 0.0)
        var seed = spec.getLong("seed")
        return ShortArray(n) { i ->
            seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
            val r = seed.toDouble() / 0x7fffffffL * 2 - 1
            val t = i.toDouble() / rate
            var v = r * noise + voice * sin(2 * PI * 220 * t) * (0.5 + 0.5 * sin(2 * PI * 3 * t))
            for (b in 0 until bursts.length()) {
                val o = bursts.getJSONArray(b)
                if (t >= o.getDouble(0) && t < o.getDouble(1)) v += o.getDouble(2) * (sin(2 * PI * hz * t) + 0.3 * sin(2 * PI * 2 * hz * t))
            }
            v.coerceIn(-32768.0, 32767.0).roundToInt().toShort()
        }
    }

    private fun pumpCases(): JSONArray {
        fun burst(a: Double, b: Double, amp: Double) = JSONArray(listOf(a, b, amp))
        val specs = listOf(
            // A quiet kitchen shot: pulse, pre-infusion pause, main run.
            JSONObject().put("name", "quiet_50").put("hz", 50.0).put("seconds", 40.0).put("noise", 60.0).put("seed", 7)
                .put("bursts", JSONArray(listOf(burst(2.0, 3.3, 2500.0), burst(12.3, 34.0, 2500.0)))),
            JSONObject().put("name", "noisy_50").put("hz", 50.0).put("seconds", 40.0).put("noise", 900.0).put("voice", 1500.0).put("seed", 11)
                .put("bursts", JSONArray(listOf(burst(1.5, 2.8, 4000.0), burst(11.8, 30.0, 4000.0)))),
            JSONObject().put("name", "us_60").put("hz", 60.0).put("seconds", 35.0).put("noise", 80.0).put("seed", 3)
                .put("bursts", JSONArray(listOf(burst(2.0, 3.3, 2500.0), burst(12.3, 29.0, 2500.0)))),
            // Talk and noise only: never on.
            JSONObject().put("name", "voice_only").put("hz", 50.0).put("seconds", 20.0).put("noise", 700.0).put("voice", 3000.0).put("seed", 5)
                .put("bursts", JSONArray()),
        )
        return JSONArray(specs.map { spec ->
            val audio = synth(spec)
            val events = JSONArray()
            val det = PumpDetector(mainsHz = spec.getDouble("hz")) { on, sample -> events.put(JSONObject().put("on", on).put("sample", sample)) }
            var i = 0
            val chunk = ShortArray(1600)
            while (i < audio.size) {
                val k = minOf(chunk.size, audio.size - i)
                System.arraycopy(audio, i, chunk, 0, k)
                det.feed(chunk, k)
                i += k
            }
            JSONObject(spec.toString()).put("expect", events)
        })
    }


    // ------------------------------------------------------------------ grinder and beep ears

    /**
     * Room noise from the same LCG as [synth], plus bursts of white hiss (a second LCG draw: the grinder's burrs),
     * a 4065 Hz tone (the machine's beep) and a voice-ish tone. Same code in web/src/grind.test.ts.
     */
    private fun synthNoise(spec: JSONObject): ShortArray {
        val rate = PumpProbe.RATE
        val n = (spec.getDouble("seconds") * rate).toInt()
        val noise = spec.getDouble("noise")
        val hiss = spec.getJSONArray("hiss")
        val tones = spec.getJSONArray("tones")
        val voice = spec.optDouble("voice", 0.0)
        var seed = spec.getLong("seed")
        return ShortArray(n) { i ->
            seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
            val r = seed.toDouble() / 0x7fffffffL * 2 - 1
            seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
            val r2 = seed.toDouble() / 0x7fffffffL * 2 - 1
            val t = i.toDouble() / rate
            var v = r * noise + voice * sin(2 * PI * 220 * t) * (0.5 + 0.5 * sin(2 * PI * 3 * t))
            for (b in 0 until hiss.length()) {
                val o = hiss.getJSONArray(b)
                if (t >= o.getDouble(0) && t < o.getDouble(1)) v += o.getDouble(2) * r2
            }
            for (b in 0 until tones.length()) {
                val o = tones.getJSONArray(b)
                if (t >= o.getDouble(0) && t < o.getDouble(1)) v += o.getDouble(2) * sin(2 * PI * 4065.0 * t)
            }
            v.coerceIn(-32768.0, 32767.0).roundToInt().toShort()
        }
    }

    private fun feedAll(audio: ShortArray, feed: (ShortArray, Int) -> Unit) {
        var i = 0
        val chunk = ShortArray(1600)
        while (i < audio.size) {
            val k = minOf(chunk.size, audio.size - i)
            System.arraycopy(audio, i, chunk, 0, k)
            feed(chunk, k)
            i += k
        }
    }

    private fun earSpecs(): List<JSONObject> {
        fun burst(a: Double, b: Double, amp: Double) = JSONArray(listOf(a, b, amp))
        fun spec(name: String, seconds: Double, noise: Double, seed: Long, hiss: List<JSONArray>, tones: List<JSONArray>, voice: Double = 0.0) =
            JSONObject().put("name", name).put("seconds", seconds).put("noise", noise).put("seed", seed).put("voice", voice)
                .put("hiss", JSONArray(hiss)).put("tones", JSONArray(tones))
        return listOf(
            // A dose ground in a quiet kitchen, ending with the grinder's beep.
            spec("grind_quiet", 16.0, 80.0, 7, listOf(burst(4.0, 11.5, 6000.0)), listOf(burst(11.44, 11.92, 3000.0))),
            // Same over talk and a louder room.
            spec("grind_noisy", 18.0, 600.0, 13, listOf(burst(5.0, 12.0, 9000.0)), listOf(burst(11.94, 12.42, 4000.0)), voice = 2500.0),
            // A knock-length burst only: no grind.
            spec("bump", 12.0, 80.0, 5, listOf(burst(4.0, 4.6, 6000.0)), emptyList()),
            // The frother: start beep, steam (hiss), three end beeps a second apart.
            spec("froth", 30.0, 120.0, 3, listOf(burst(3.0, 24.0, 1500.0)),
                listOf(burst(2.5, 3.0, 3000.0), burst(24.0, 24.5, 3000.0), burst(25.0, 25.5, 3000.0), burst(26.0, 26.5, 3000.0))),
            // Talk alone.
            spec("voice_only", 15.0, 500.0, 9, emptyList(), emptyList(), voice = 4000.0),
        )
    }

    private fun earCases(): JSONArray = JSONArray(earSpecs().map { spec ->
        val audio = synthNoise(spec)
        val grind = JSONArray()
        val beep = JSONArray()
        val g = GrindDetector { on, sample -> grind.put(JSONObject().put("on", on).put("sample", sample)) }
        val b = BeepDetector { a, e -> beep.put(JSONArray(listOf(a, e))) }
        feedAll(audio) { buf, n -> g.feed(buf, n); b.feed(buf, n) }
        JSONObject(spec.toString()).put("grind", grind).put("beep", beep)
    })

    private fun json() = JSONObject().put("coach", coachCases()).put("pump", pumpCases()).put("ears", earCases()).toString() + "\n"

    @Test fun webParityIsCurrent() {
        val file = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "web/src/gen/parity.json") }.firstOrNull { it.parentFile.isDirectory } ?: return
        val fresh = json()
        if (System.getProperty("luxe.webdata") != null) {
            file.writeText(fresh)
            return
        }
        assertEquals("web/src/gen/parity.json is out of date: run ./gradlew testDebugUnitTest -Pwebdata", fresh, file.readText())
    }
}
