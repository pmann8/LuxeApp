package com.luxe.companion.data

import com.luxe.companion.BrewSetup
import com.luxe.companion.data.machine.AppPrefs
import com.luxe.companion.data.machine.BrewTemp
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.Strength
import com.luxe.companion.ui.theme.formatClockParts
import com.luxe.companion.ui.theme.formatClockTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime
import java.util.Locale

class StrengthAndClockTest {
    @Test fun americanoOutputReflectsStrength() {
        val dbl = MachineFacts.drink("americano_double")!!
        assertEquals(216.0, dbl.outputFor(Strength.ONE)!!, 0.01)
        assertEquals(135.0, dbl.outputFor(Strength.TWO)!!, 0.01)
        assertEquals(108.0, dbl.outputFor(Strength.THREE)!!, 0.01)

        val sgl = MachineFacts.drink("americano_single")!!
        assertEquals(122.0, sgl.outputFor(Strength.ONE)!!, 0.01)
        assertEquals(68.0, sgl.outputFor(Strength.TWO)!!, 0.01)
        assertEquals(36.0, sgl.outputFor(Strength.THREE)!!, 0.01)

        val setup = BrewSetup(dbl, 12, 12, Strength.THREE, BrewTemp.M)
        assertEquals(108.0, setup.targetMl!!, 0.01)
    }

    @Test fun espressoOutputFollowsManualRatiosPerStrength() {
        val dbl = MachineFacts.drink("espresso_double")!!
        assertEquals(72.0, dbl.outputFor(Strength.ONE)!!, 0.01)
        assertEquals(45.0, dbl.outputFor(Strength.TWO)!!, 0.01)
        assertEquals(36.0, dbl.outputFor(Strength.THREE)!!, 0.01)

        val sgl = MachineFacts.drink("espresso_single")!!
        assertEquals(36.0, sgl.outputFor(Strength.ONE)!!, 0.01)
        assertEquals(22.5, sgl.outputFor(Strength.TWO)!!, 0.01)
        assertEquals(18.0, sgl.outputFor(Strength.THREE)!!, 0.01)

        val setup = BrewSetup(dbl, 11, 11, Strength.THREE, BrewTemp.M)
        assertEquals(36.0, setup.targetMl!!, 0.01)
    }

    @Test fun ristrettoAndLungoNeverGuessVolume() {
        assertNull(MachineFacts.drink("ristretto_double")!!.outputFor(Strength.TWO))
        assertNull(MachineFacts.drink("lungo_double")!!.outputFor(Strength.ONE))
    }

    @Test fun clockPrefFollowsOverrideOrSystem() {
        assertTrue(AppPrefs.use24HourClock(emptyMap(), system24h = true))
        assertFalse(AppPrefs.use24HourClock(emptyMap(), system24h = false))
        assertFalse(AppPrefs.use24HourClock(mapOf(AppPrefs.CLOCK to "12"), system24h = true))
        assertTrue(AppPrefs.use24HourClock(mapOf(AppPrefs.CLOCK to "24"), system24h = false))
    }

    @Test fun clockFormattingSupports12hAnd24h() {
        val pm = LocalTime.of(14, 5)
        val am = LocalTime.of(2, 5)
        assertEquals("14:05", formatClockTime(pm, Locale.US, use24h = true))
        assertEquals("2:05 PM", formatClockTime(pm, Locale.US, use24h = false))
        assertEquals("2:05 AM", formatClockTime(am, Locale.US, use24h = false))
        assertEquals("14:05" to null, formatClockParts(pm, Locale.US, use24h = true))
        assertEquals("2:05" to "PM", formatClockParts(pm, Locale.US, use24h = false))
        assertEquals("2:05" to "AM", formatClockParts(am, Locale.US, use24h = false))
    }
}
