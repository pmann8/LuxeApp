package com.luxe.companion.data.machine

import com.luxe.companion.data.Guest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** One-link custom drinks (#drink=…): same payload as web/src/mine.ts, and nothing odd gets in. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class MyDrinkShareTest {
    private val drink = MyDrink(
        "my_abc", " Nonna's latte ", "espresso_double", 180, Froth.THIN, ice = false, plant = true,
        cup = listOf(Extra(ExtraKind.VANILLA_SYRUP, 2), Extra(ExtraKind.OTHER, text = "  ")), top = listOf(Extra(ExtraKind.CINNAMON, 0)),
    )

    @Test fun matchesTheWebVector() {
        assertEquals(VECTOR, MyDrinks.shareCode(drink))
        assertEquals("https://davidmarinangeli.github.io/Luxe/#drink=$VECTOR", MyDrinks.shareUrl(drink))
    }

    @Test fun roundTripGetsANewId() {
        val back = MyDrinks.fromShareCode(MyDrinks.shareCode(drink), "my_new")!!
        assertEquals("my_new", back.id)
        assertEquals(MyDrinks.clean(drink).copy(id = "my_new"), back)
        val unicode = drink.copy(name = "Café ☕ crème", milkMl = 0, froth = null, ice = true, base = "cold_pressed_double")
        assertEquals(MyDrinks.clean(unicode).copy(id = "x"), MyDrinks.fromShareCode(MyDrinks.shareCode(unicode), "x"))
        assertNotEquals(MyDrinks.fromShareCode(VECTOR)!!.id, "my_abc")
    }

    @Test fun refusesWhatTheEditorCouldNotMake() {
        fun code(json: String) = Guest.b64(json)
        listOf(
            "", "  ", "!!!", "e30", "not-base64-%%", "x".repeat(4000),
            code("""{"name":"x","milk":100}"""), // no version
            code("""{"v":2,"name":"x","milk":100}"""), // newer
            code("""{"v":1,"name":"","milk":100}"""), // no name
            code("""{"v":1,"name":"x"}"""), // neither coffee nor milk
            code("""{"v":1,"name":"x","base":"rm -rf","milk":0}"""), // unknown coffee
            code("""{"v":1,"name":"x","milk":100,"froth":"BOILING"}"""),
            code("""{"v":1,"name":"x","milk":9000}"""),
            code("""{"v":1,"name":"x","milk":100,"cupx":[{"k":"ARSENIC","t":1,"x":""}]}"""),
            code("""{"v":1,"name":"x","milk":100,"cupx":[{"k":"HONEY","t":99,"x":""}]}"""),
            code("""{"v":1,"name":"${"n".repeat(61)}","milk":100}"""),
            code("""[1,2,3]"""),
        ).forEach { assertNull(it.take(40), MyDrinks.fromShareCode(it)) }
        assertTrue(MyDrinks.fromShareCode(code("""{"v":1,"name":"Hot milk","milk":150,"froth":"STEAMED"}""")) != null)
    }

    companion object {
        /** Also in web/src/mine.test.ts. */
        const val VECTOR = "eyJ2IjoxLCJuYW1lIjoiTm9ubmEncyBsYXR0ZSIsImJhc2UiOiJlc3ByZXNzb19kb3VibGUiLCJtaWxrIjoxODAsImZyb3RoIjoiVEhJTiIsImljZSI6ZmFsc2UsInBsYW50Ijp0cnVlLCJjdXB4IjpbeyJrIjoiVkFOSUxMQV9TWVJVUCIsInQiOjIsIngiOiIifV0sInRvcHgiOlt7ImsiOiJDSU5OQU1PTiIsInQiOjAsIngiOiIifV19"
    }
}
