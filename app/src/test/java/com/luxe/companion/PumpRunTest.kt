package com.luxe.companion

import org.junit.Assert.assertEquals
import org.junit.Test

class PumpRunTest {
    @Test fun espressoPulseThenMain() {
        assertEquals(PumpRun.PULSE, pumpRun(1_300, pulses = 0, americano = false, waterDone = false))
        assertEquals(PumpRun.MAIN, pumpRun(20_000, pulses = 1, americano = false, waterDone = false))
    }

    @Test fun espressoWithMissedPulseStillEnds() {
        assertEquals(PumpRun.MAIN, pumpRun(20_000, pulses = 0, americano = false, waterDone = false))
    }

    @Test fun americanoWaterFirstDoesNotEndTheShot() {
        assertEquals(PumpRun.WATER, pumpRun(40_000, pulses = 0, americano = true, waterDone = false))
        assertEquals(PumpRun.PULSE, pumpRun(1_300, pulses = 0, americano = true, waterDone = true))
        assertEquals(PumpRun.MAIN, pumpRun(20_000, pulses = 1, americano = true, waterDone = true))
    }

    @Test fun americanoSecondLongRunEndsEvenWithoutAPulse() {
        assertEquals(PumpRun.MAIN, pumpRun(20_000, pulses = 0, americano = true, waterDone = true))
    }

    @Test fun americanoEspressoFirstEndsOnTheEspresso() {
        assertEquals(PumpRun.MAIN, pumpRun(20_000, pulses = 1, americano = true, waterDone = false))
    }
}
