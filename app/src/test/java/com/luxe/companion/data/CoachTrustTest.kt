package com.luxe.companion.data

import com.luxe.companion.data.db.ShotEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The owner's Doi Inthanon shots from the dock's log (2026-12-12 to 12-15): balanced at 15–20 s of main run,
 * which the community 25–30 s window called "too fast" every time. Once two balanced shots exist, the time is
 * judged against them.
 */
class CoachTrustTest {
    private fun shot(id: Long, total: Double, mainStart: Double?, y: Double?, taste: String?, bean: Long = 3, drink: String = "espresso_single", dose: Double? = null) =
        ShotEntity(
            id = id, atMillis = id * 1000, drinkId = drink, beanId = bean, grindUsed = 15, grindRec = 14, strengthDots = 2,
            brewTemp = "M", seconds = total, firstDripSeconds = null, yieldMl = y, taste = taste, mainStartS = mainStart, doseG = dose,
        )

    private val log = listOf(
        shot(29, 31.9, 16.4, 36.0, "sour"),
        shot(30, 31.9, 16.9, 33.0, "balanced"), // 15.0 s
        shot(31, 29.5, 11.2, 40.0, "sour"),
        shot(35, 36.6, 16.8, null, "balanced"), // 19.8 s
        shot(37, 30.7, 12.0, null, "balanced"), // 18.7 s
    )

    @Test fun noBandBeforeTwoBalancedShots() {
        assertNull(Coach.timeBand(log, 3, "espresso_single", before = 35_000))
        // Not weighed, no band yet: the community window still applies, 15 s reads as fast.
        val r = Coach.read(shot(31, 29.5, 11.2, null, "sour"), log.filter { it.id < 31 })
        assertEquals(BandKind.COMMUNITY, r.bandKind)
        assertEquals(Level.LOW, r.time)
    }

    @Test fun handTimedShotThatMissedTheShotIsNotJudged() {
        // Shot 41 on 2026-12-15: started by hand, pump never heard, 64 s total. Not a time to judge.
        val r = Coach.read(shot(41, 64.0, null, null, "bitter"), log)
        assertNull(r.mainS)
        assertNull(r.time)
        // A believable hand-timed shot is still read (total minus 10 s).
        assertEquals(20.0, Coach.read(shot(42, 30.0, null, null, "bitter"), log).mainS!!, 1e-6)
    }

    @Test fun bandIsTheBalancedRangeWidened() {
        val b = Coach.timeBand(log, 3, "espresso_single")!!
        assertEquals(15.0 - Coach.BAND_MARGIN_S, b.start, 1e-6)
        assertEquals(19.8 + Coach.BAND_MARGIN_S, b.endInclusive, 1e-6)
    }

    @Test fun unweighedShotUsesTheBalancedSeconds() {
        val next = shot(38, 31.7, 12.0, null, "bitter") // 19.7 s, as the balanced ones
        val r = Coach.read(next, log)
        assertEquals(BandKind.PERSONAL_TIME, r.bandKind)
        assertEquals(Level.OK, r.time)
        assertEquals(15.0 - Coach.BAND_MARGIN_S, r.timeLow, 1e-6)
    }

    @Test fun weighedShotIsJudgedOnFlowAgainstTheReferences() {
        // 36 g in 19.7 s = 1.83 g/s: inside 1.3–2.3, i.e. 15.7–27.7 s for this cup.
        val r = Coach.read(shot(38, 31.7, 12.0, 36.0, "bitter"), log)
        assertEquals(BandKind.REFERENCE_FLOW, r.bandKind)
        assertEquals(36.0 / 19.7, r.flowGs!!, 1e-6)
        assertEquals(Level.OK, r.time)
        assertEquals(36.0 / 2.3, r.timeLow, 1e-6)
    }

    @Test fun flowBandFromBalancedNeatShotsOnly() {
        val more = log + shot(40, 33.0, 12.0, 34.0, "balanced") + shot(41, 32.0, 12.0, 30.0, "balanced").copy(recipeId = "recipe_cappuccino")
        val b = Coach.flowBand(more, 3, "espresso_single")!!
        assertEquals(34.0 / 21.0 - Coach.FLOW_MARGIN, b.start, 1e-6) // 1.62
        assertEquals(33.0 / 15.0 + Coach.FLOW_MARGIN, b.endInclusive, 1e-6) // 2.2; the milk shot is left out
        // A sour shot flowing faster than every balanced one: the flow backs the taste, high confidence, a grind click.
        val sour = shot(42, 27.0, 12.0, 40.0, "sour") // 2.67 g/s
        val a = Coach.advise(sour, Taste.SOUR, more.sortedByDescending { it.atMillis }, null, null, null, recNow = 15, history = more)
        assertEquals(BandKind.PERSONAL_FLOW, a.reading.bandKind)
        assertEquals(Level.LOW, a.reading.time)
        assertEquals(Confidence.HIGH, a.confidence)
        assertEquals(CoachStep.GRIND_NUDGE, a.step)
    }

    @Test fun flowAgainstTheTasteAsksForARepeat() {
        val more = log + shot(40, 33.0, 12.0, 34.0, "balanced")
        // Sour but slow (1.2 g/s, under 1.62): flow says over-extracted, taste says under.
        val slow = shot(43, 40.0, 10.0, 36.0, "sour")
        val earlier = more.sortedByDescending { it.atMillis }
        val a = Coach.advise(slow, Taste.SOUR, earlier, null, null, null, recNow = 15, history = more)
        assertEquals(Confidence.LOW, a.confidence)
        assertEquals(CoachStep.REPEAT, a.step)
        // Tasted sour again right after: the levers, as usual.
        val again = Coach.advise(slow.copy(id = 44, atMillis = 44_000), Taste.SOUR, listOf(slow) + earlier, null, null, null, recNow = 15, history = more + slow)
        assertEquals(false, again.step == CoachStep.REPEAT)
    }

    @Test fun doseFarOffNominalIsNoted() {
        val a = Coach.advise(shot(45, 31.0, 12.0, 34.0, "bitter", dose = 10.2), Taste.BITTER, emptyList(), null, null, null)
        assertEquals(true, a.notes.contains(CoachNote.DOSE_OFF))
        val b = Coach.advise(shot(46, 31.0, 12.0, 34.0, "bitter", dose = 9.3), Taste.BITTER, emptyList(), null, null, null)
        assertEquals(false, b.notes.contains(CoachNote.DOSE_OFF))
    }

    @Test fun otherCoffeesAndDrinksDoNotCount() {
        val other = log.map { it.copy(beanId = 2) }
        assertNull(Coach.timeBand(other, 3, "espresso_single"))
        assertNull(Coach.timeBand(log, 3, "espresso_double"))
    }

    @Test fun americanoHasNoTime() {
        val a = shot(36, 14.4, 0.0, 82.0, "balanced", drink = "americano_single")
        assertNull(Coach.read(a, log).time)
    }

    @Test fun ratioFromWeighedDoseElseNominal() {
        val weighed = Coach.read(shot(40, 31.0, 12.0, 34.0, "balanced", dose = 8.5), log)
        assertEquals(4.0, weighed.ratio!!, 1e-6)
        val nominal = Coach.read(shot(41, 31.0, 12.0, 36.0, "balanced"), log)
        assertEquals(4.0, nominal.ratio!!, 1e-6) // 36 / 9
    }
}
