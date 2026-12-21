package com.luxe.companion.data

import com.luxe.companion.data.db.ShotEntity
import com.luxe.companion.data.machine.DrinkKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoachGrindScaleTest {
    private fun shot(
        id: Long = 1L,
        at: Long = 10_000L,
        grind: Int = 18,
        rec: Int? = grind,
        seconds: Double = 46.0,
        mainStart: Double? = 10.0,
        taste: String? = null,
        grindMax: Int? = 60,
    ) = ShotEntity(
        id = id, atMillis = at, drinkId = "espresso_double", beanId = 1L,
        grindUsed = grind, grindRec = rec, strengthDots = 2, brewTemp = "M",
        seconds = seconds, firstDripSeconds = 12.0, yieldMl = null,
        taste = taste, mainStartS = mainStart, grindMax = grindMax,
    )

    @Test fun mini60StepNudgesByTwoAndClampsAt60() {
        val mid = shot(grind = 18, rec = 18, seconds = 46.0, grindMax = 60) // main 36 s (> 30 s) + bitter
        val aMid = Coach.advise(mid, Taste.BITTER, emptyList(), null, 10, DrinkKind.ESPRESSO, grindMax = 60, clicks = 2)
        assertEquals(CoachStep.GRIND_NUDGE, aMid.step)
        assertEquals(20, aMid.grindTo)

        val nearMax = shot(grind = 59, rec = 59, seconds = 46.0, grindMax = 60)
        val aMax = Coach.advise(nearMax, Taste.BITTER, emptyList(), null, 10, DrinkKind.ESPRESSO, grindMax = 60, clicks = 2)
        assertEquals(CoachStep.GRIND_NUDGE, aMax.step)
        assertEquals(60, aMax.grindTo)
    }

    @Test fun legacy25ScaleShotDoesNotBlock60ScaleNudge() {
        val old25 = shot(id = 1, at = 5_000L, grind = 20, rec = 20, taste = "sour", grindMax = null)
        val cur60 = shot(id = 2, at = 10_000L, grind = 18, rec = 18, seconds = 46.0, grindMax = 60)
        val advice = Coach.advise(cur60, Taste.BITTER, listOf(old25), null, 10, DrinkKind.ESPRESSO, grindMax = 60, clicks = 2)
        assertEquals(CoachStep.GRIND_NUDGE, advice.step)
        assertEquals(20, advice.grindTo)
    }

    @Test fun brewPrefsSeparates25And60Scales() {
        val map = mapOf(
            BrewPrefs.mineKey("1", "espresso_double", 25) to "14",
            BrewPrefs.mineKey("1", "espresso_double", 60) to "38",
            "grind.used.espresso_double" to "12",
        )
        assertEquals(14, BrewPrefs.mine(map, "1", "espresso_double", 25))
        assertEquals(38, BrewPrefs.mine(map, "1", "espresso_double", 60))
        // Legacy fallback only applies to the 25 scale, never 60.
        assertEquals(12, BrewPrefs.mine(mapOf("grind.used.espresso_double" to "12"), "2", "espresso_double", 25))
        assertNull(BrewPrefs.mine(mapOf("grind.used.espresso_double" to "12"), "2", "espresso_double", 60))
        // Out-of-range values are discarded.
        assertNull(BrewPrefs.mine(mapOf(BrewPrefs.mineKey("1", "espresso_double", 25) to "40"), "1", "espresso_double", 25))
    }
}
