package com.luxe.companion.data

import com.luxe.companion.data.db.ShotEntity
import com.luxe.companion.data.machine.MachineProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Home's "your usual": top five of the last 30 days, recipes counted once, starters fill the gaps. */
class UsualTest {
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private val profile = MachineProfile()

    private fun shot(drink: String, at: Long, recipe: String? = null) = ShotEntity(
        atMillis = at, drinkId = drink, beanId = null, grindUsed = 9, grindRec = null, strengthDots = 2,
        brewTemp = null, seconds = 25.0, firstDripSeconds = null, yieldMl = null, recipeId = recipe,
    )

    @Test fun madeListRoundTripsAndForgetsOldEntries() {
        var raw: String? = null
        raw = Usual.addMade(raw, "recipe_latte", now - 40 * day)
        raw = Usual.addMade(raw, "froth_thick", now)
        assertEquals(listOf("froth_thick" to now), Usual.parseMade(raw))
    }

    @Test fun ranksByCountThenRecency() {
        val shots = listOf(
            shot("espresso_single", now - day), shot("espresso_single", now - 2 * day),
            shot("americano_double", now - 3 * day), shot("espresso_double", now - 1000),
            shot("espresso_single", now - 31 * day), // too old
        )
        val p = Usual.picks(shots, listOf("froth_thick" to now - 5 * day), now, profile)
        assertEquals(listOf("espresso_single", "espresso_double", "americano_double", "froth_thick"), p.take(4).map { it.drink.id })
        assertEquals(2, p[0].count)
        assertTrue(p.take(4).none { it.suggested })
        assertTrue(p[4].suggested)
        assertEquals(5, p.size)
    }

    @Test fun recipeTimedAndFinishedCountsOnce() {
        val shots = listOf(shot("espresso_double", now - 600_000, recipe = "recipe_cappuccino"))
        val p = Usual.picks(shots, listOf("recipe_cappuccino" to now), now, profile)
        assertEquals("recipe_cappuccino", p[0].drink.id)
        assertEquals(1, p[0].count)
    }

    @Test fun emptyHistoryGivesStartersWithoutRepeats() {
        val p = Usual.picks(emptyList(), emptyList(), now, profile)
        assertEquals(5, p.size)
        assertTrue(p.all { it.suggested })
        assertEquals(p.size, p.map { it.drink.id }.toSet().size)
    }

    @Test fun unknownDrinksAreSkipped() {
        val p = Usual.picks(emptyList(), listOf("my_deleted" to now), now, profile)
        assertTrue(p.none { it.drink.id == "my_deleted" })
    }
}
