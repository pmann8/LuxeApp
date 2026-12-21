package com.luxe.companion.data

import com.luxe.companion.data.db.ShotEntity
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.MachineProfile

/**
 * "Your usual" on Home (owner chose A · Counter, 2026-12-15): the five drinks made most in the last 30 days.
 *
 * A drink counts when it is finished: a saved shot (brew guide + timer) or a recipe / froth / filter guide walked to its
 * last step. Shots are in the log already; finished guides go in a small "made" list in the setting table
 * (`made` = `id@millis;id@millis…`, last [DAYS] days only), so the shot log is untouched. A shot timed from a recipe
 * (`recipeId`) counts for the recipe, and the recipe's own "made" mark within an hour of it is the same drink.
 * Ties go to the one made last. Empty slots are filled with starters, marked as suggestions.
 */
object Usual {
    const val MADE_KEY = "made"
    const val DAYS = 30
    const val SLOTS = 5
    private const val DAY_MS = 86_400_000L
    private const val SAME_DRINK_MS = 3_600_000L

    data class Pick(val drink: Drink, val count: Int, val lastMillis: Long?, val suggested: Boolean = false)

    fun parseMade(raw: String?): List<Pair<String, Long>> =
        raw.orEmpty().split(';').mapNotNull { e ->
            val at = e.lastIndexOf('@')
            if (at <= 0) null else e.substring(at + 1).toLongOrNull()?.let { e.substring(0, at) to it }
        }

    /** The "made" list with [id] added at [now], older than [DAYS] days dropped. */
    fun addMade(raw: String?, id: String, now: Long): String =
        (parseMade(raw).filter { now - it.second <= DAYS * DAY_MS } + (id to now))
            .joinToString(";") { "${it.first}@${it.second}" }

    fun picks(
        shots: List<ShotEntity>,
        made: List<Pair<String, Long>>,
        now: Long,
        profile: MachineProfile,
        lookup: (String) -> Drink? = { MachineFacts.drink(it) },
    ): List<Pick> {
        val since = now - DAYS * DAY_MS
        val recent = shots.filter { it.atMillis >= since }
        val events = recent.map { (it.recipeId ?: it.drinkId) to it.atMillis } +
            made.filter { (id, at) ->
                at >= since && recent.none { s -> s.recipeId == id && at >= s.atMillis && at - s.atMillis <= SAME_DRINK_MS }
            }
        val ranked = events.groupBy({ it.first }, { it.second })
            .mapNotNull { (id, times) ->
                lookup(id)?.takeIf { profile.supports(it) }?.let { Pick(it, times.size, times.max()) }
            }
            .sortedWith(compareByDescending<Pick> { it.count }.thenByDescending { it.lastMillis })
            .take(SLOTS)
        if (ranked.size >= SLOTS) return ranked
        val taken = ranked.map { it.drink.id }.toMutableSet()
        val fill = starters(profile, lookup).filter { taken.add(it.id) }.map { Pick(it, 0, null, suggested = true) }
        return (ranked + fill).take(SLOTS)
    }

    /** What a first-time Home offers: the machine's espresso, an americano, the manual's cappuccino and latte, cold-pressed. */
    fun starters(profile: MachineProfile, lookup: (String) -> Drink? = { MachineFacts.drink(it) }): List<Drink> {
        val single = profile.hasSingleBasket
        return listOf(
            if (single) "espresso_single" else "espresso_double",
            "espresso_double",
            "recipe_cappuccino",
            if (single) "americano_single" else "americano_double",
            "recipe_latte",
            "cold_pressed_double",
            "froth_thick",
        ).distinct().mapNotNull { lookup(it) }.filter { profile.supports(it) }
    }
}
