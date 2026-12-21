package com.luxe.companion.data

import com.luxe.companion.data.machine.MachineModel
import com.luxe.companion.data.machine.MachineProfile
import com.luxe.companion.data.machine.MachineRegion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class GuestTest {
    private val premier = MachineProfile(MachineModel.ES601, MachineRegion.EU_UK)
    private val mini = MachineProfile(MachineModel.ES301, MachineRegion.EU_UK)

    private val config = Guest.Config(
        model = "es601", region = "eu", lang = "it", bean = "Mokador Caffè",
        grind = mapOf("espresso_single" to 15), strength = mapOf("espresso_single" to 2), temp = "LO",
        drinks = listOf("espresso_single", "recipe_cappuccino"), note = "Ciao!",
    )

    /** The same string web/src/guest.test.ts decodes: the dock's QR opens on the web. */
    @Test fun encodesTheSharedVector() {
        assertEquals(VECTOR, Guest.encode(config))
        assertEquals("https://davidmarinangeli.github.io/Luxe/#guest=$VECTOR", Guest.url(config))
    }

    @Test fun roundTrips() {
        assertEquals(config, Guest.decode(Guest.encode(config)))
        val bare = config.copy(bean = null, grind = emptyMap(), strength = emptyMap(), temp = null, note = "")
        assertEquals(bare, Guest.decode(Guest.encode(bare)))
    }

    @Test fun survivesMalformedPayloads() {
        assertNull(Guest.decode(null))
        assertNull(Guest.decode(""))
        assertNull(Guest.decode("not base64 !!"))
        assertNull(Guest.decode("e30")) // {} : no version
        assertNull(Guest.decode(b64("""{"v":2,"m":"es601"}""")))
        assertNull(Guest.decode(b64("""{"v":1,"m":"ES 601!"}""")))
        assertNull(Guest.decode(b64("[1,2,3]")))
        assertNull(Guest.decode("A".repeat(5000)))
        // Nonsense values are dropped, the rest survives.
        val c = Guest.decode(b64("""{"v":1,"m":"es601","r":"mars","l":"xx","g":{"espresso_double":99,"bad id":3,"espresso_single":9},"s":{"espresso_single":7},"t":"HOT","d":["espresso_double","../etc",5]}""" ))
        assertNotNull(c)
        assertEquals("eu", c!!.region)
        assertEquals("en", c.lang)
        assertEquals(mapOf("espresso_single" to 9), c.grind)
        assertEquals(emptyMap<String, Int>(), c.strength)
        assertNull(c.temp)
        assertEquals(listOf("espresso_double"), c.drinks)
    }

    @Test fun checksThePin() {
        assertTrue(Guest.checkPin(null, "0000"))
        assertTrue(Guest.checkPin("12a4", "0000")) // a broken stored PIN falls back to the default
        assertTrue(Guest.checkPin("4821", "4821"))
        assertFalse(Guest.checkPin("4821", "0000"))
        assertFalse(Guest.checkPin("4821", "482"))
        assertFalse(Guest.checkPin(null, "00000"))
        assertTrue(Guest.validPin("0042"))
        assertFalse(Guest.validPin("42"))
        assertFalse(Guest.validPin("abcd"))
    }

    @Test fun filtersAllowedDrinksByMachine() {
        // Unset: the everyday starters this machine makes.
        assertEquals(
            listOf("espresso_single", "espresso_double", "americano_single", "americano_double", "recipe_cappuccino", "recipe_latte", "cr_spanish_latte"),
            Guest.allowedDrinks(null, premier),
        )
        // The ES301 EU has no single basket and no americano.
        val m = Guest.allowedDrinks(null, mini)
        assertFalse("espresso_single" in m)
        assertFalse("americano_double" in m)
        assertTrue("espresso_double" in m)
        // Picks keep their order, lose duplicates, unknown ids and what the machine cannot make.
        assertEquals(listOf("recipe_latte", "espresso_double"), Guest.allowedDrinks("recipe_latte, espresso_double,nope,recipe_latte", premier))
        assertEquals(listOf("espresso_double"), Guest.allowedDrinks("cold_pressed_double,espresso_double", mini))
        // Nothing left: the starters again.
        assertEquals(Guest.defaultDrinks(mini), Guest.allowedDrinks("cold_pressed_double", mini))
        assertEquals("espresso_single,espresso_double", Guest.toggle("espresso_single", premier, "espresso_double"))
        assertEquals("espresso_single", Guest.toggle("espresso_single,espresso_double", premier, "espresso_double"))
    }

    @Test fun locksTheHostsSettings() {
        assertTrue(Guest.isLockedKey("grind.mine.3.espresso_double"))
        assertTrue(Guest.isLockedKey("strength.espresso_double"))
        assertTrue(Guest.isLockedKey("temp.3"))
        assertFalse(Guest.isLockedKey(Guest.ON))
        assertFalse(Guest.isLockedKey("theme"))
    }

    @Test fun configCarriesTheHostsGrindForTheDrinksAllowed() {
        val s = mapOf(
            Guest.DRINKS to "espresso_single,recipe_cappuccino", Guest.NOTE to "Ciao!",
            "grind.mine.3.espresso_single" to "15", "grind.rec.3.espresso_double" to "11", "strength.espresso_single" to "2",
            "temp.3" to "LO", "grind.mine.3.espresso_quad" to "20",
        )
        val c = Guest.configOf(s, premier, "it", 3L, "Mokador")
        assertEquals(mapOf("espresso_single" to 15, "espresso_double" to 11), c.grind)
        assertEquals(mapOf("espresso_single" to 2), c.strength)
        assertEquals("LO", c.temp)
        assertEquals(listOf("espresso_single", "recipe_cappuccino"), c.drinks)
    }

    private fun b64(s: String) = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(s.toByteArray())

    companion object {
        const val VECTOR = "eyJ2IjoxLCJtIjoiZXM2MDEiLCJyIjoiZXUiLCJsIjoiaXQiLCJiIjoiTW9rYWRvciBDYWZmw6giLCJnIjp7ImVzcHJlc3NvX3NpbmdsZSI6MTV9" +
            "LCJzIjp7ImVzcHJlc3NvX3NpbmdsZSI6Mn0sInQiOiJMTyIsImQiOlsiZXNwcmVzc29fc2luZ2xlIiwicmVjaXBlX2NhcHB1Y2Npbm8iXSwibiI6IkNpYW8hIn0"
    }
}
