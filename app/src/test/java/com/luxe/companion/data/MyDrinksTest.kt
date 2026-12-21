package com.luxe.companion.data

import com.luxe.companion.data.machine.Extra
import com.luxe.companion.data.machine.ExtraKind
import com.luxe.companion.data.machine.Froth
import com.luxe.companion.data.machine.MyDrink
import com.luxe.companion.data.machine.MyDrinks
import com.luxe.companion.data.machine.MyStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class MyDrinksTest {
    private val latte = MyDrink(
        "my_a", "Vanilla oat latte", "espresso_double", 180, Froth.STEAMED, plant = true,
        cup = listOf(Extra(ExtraKind.VANILLA_SYRUP, 1)), top = listOf(Extra(ExtraKind.CINNAMON), Extra(ExtraKind.OTHER, text = "sea salt")),
    )
    private val iced = MyDrink("my_b", "Iced latte", "espresso_double", 160, null, ice = true)

    @Test fun roundTrip() {
        assertEquals(latte, MyDrinks.decode(latte.id, MyDrinks.encode(latte)))
        assertEquals(iced, MyDrinks.decode(iced.id, MyDrinks.encode(iced)))
    }

    @Test fun badJsonIsSkipped() {
        assertEquals(null, MyDrinks.decode("my_x", "{not json"))
    }

    @Test fun frothedDrinkBrewsThenFroths() {
        val s = MyDrinks.steps(latte)
        assertTrue(s.indexOf(MyStep.BREW) < s.indexOf(MyStep.FROTH))
        assertTrue(MyStep.FINISH in s)
    }

    @Test fun icedColdMilkGoesFirst() {
        val s = MyDrinks.steps(iced)
        assertTrue(s.indexOf(MyStep.COLD_MILK_FIRST) < s.indexOf(MyStep.BREW))
        assertFalse(MyStep.FROTH in s)
    }

    @Test fun needsNameAndSomething() {
        assertFalse(MyDrinks.valid(latte.copy(name = " ")))
        assertFalse(MyDrinks.valid(latte.copy(base = null, milkMl = 0, froth = null)))
        assertTrue(MyDrinks.valid(latte))
    }

    @Test fun firstSliceTextStillLoads() {
        val m = MyDrinks.decode("my_old", """{"name":"Old","base":"espresso_double","milk":120,"froth":"THIN","ice":false,"cup":"1 tsp honey","finish":""}""")!!
        assertEquals(listOf(Extra(ExtraKind.OTHER, text = "1 tsp honey")), m.cup)
        assertTrue(m.top.isEmpty())
        assertFalse(m.plant)
    }

    @Test fun cleanDropsEmptyOwnWords() {
        val m = MyDrinks.clean(latte.copy(name = "  Latte ", top = listOf(Extra(ExtraKind.OTHER, text = "  "), Extra(ExtraKind.COCOA))))
        assertEquals("Latte", m.name)
        assertEquals(listOf(Extra(ExtraKind.COCOA)), m.top)
    }

    @Test fun unknownKindIsSkipped() {
        val m = MyDrinks.decode("my_x", """{"name":"X","base":"espresso_double","milk":0,"cupx":[{"k":"UNICORN","t":1,"x":""},{"k":"HONEY","t":3,"x":""}]}""")!!
        assertEquals(listOf(Extra(ExtraKind.HONEY, 3)), m.cup)
    }
}
