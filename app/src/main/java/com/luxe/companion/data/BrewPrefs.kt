package com.luxe.companion.data

import com.luxe.companion.data.db.BeanEntity
import com.luxe.companion.data.db.ShotEntity
import com.luxe.companion.data.machine.BrewTemp
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.MachineFacts

/**
 * Per-coffee settings kept in the key/value `setting` table.
 *
 * Grind and brew temperature belong to the coffee in the hopper, not to the moment of
 * brewing: each bean keeps its own "my grind" per drink, the grind the machine
 * recommended (as typed by the owner), and its _h06 temperature. Without an active bean
 * the scope is "none". Keys from the first slice (grind.used.*, grind.rec.*, h06) are
 * read as a fallback so nothing set earlier is lost.
 */
object BrewPrefs {
    fun scope(bean: BeanEntity?): String = bean?.id?.toString() ?: "none"

    private fun suffix(scale: Int): String = if (scale == MachineFacts.GRIND_COARSEST) "" else "@$scale"

    fun mineKey(scope: String, drinkId: String, scale: Int = MachineFacts.GRIND_COARSEST) = "grind.mine.$scope.$drinkId${suffix(scale)}"
    fun recKey(scope: String, drinkId: String, scale: Int = MachineFacts.GRIND_COARSEST) = "grind.rec.$scope.$drinkId${suffix(scale)}"
    fun tempKey(scope: String) = "temp.$scope"

    /** When the current bag went into the hopper (epoch millis): settling shots count from here. */
    fun bagKey(scope: String) = "bag.$scope"

    /**
     * How long after roasting the owner still counts a bag as good (owner, 2026-12-09: three months).
     * The manual says "use within 20 days of roast date" ([com.luxe.companion.data.machine.MachineFacts.BEAN_FRESH_DAYS]):
     * the screens show this window and quote the manual's figure beside it.
     */
    const val BEAN_OK_DAYS = 90

    /** The manual: a new bean or a refill can take 2–3 brews before the recommendation settles. */
    const val SETTLING_SHOTS = 3

    fun mine(s: Map<String, String>, scope: String, drinkId: String, scale: Int = MachineFacts.GRIND_COARSEST): Int? {
        val raw = s[mineKey(scope, drinkId, scale)]?.toIntOrNull()
            ?: if (scale == MachineFacts.GRIND_COARSEST) s["grind.used.$drinkId"]?.toIntOrNull() else null
        return raw?.takeIf { it in MachineFacts.GRIND_FINEST..scale }
    }

    fun rec(s: Map<String, String>, scope: String, drinkId: String, scale: Int = MachineFacts.GRIND_COARSEST): Int? {
        val raw = s[recKey(scope, drinkId, scale)]?.toIntOrNull()
            ?: if (scale == MachineFacts.GRIND_COARSEST) s["grind.rec.$drinkId"]?.toIntOrNull() else null
        return raw?.takeIf { it in MachineFacts.GRIND_FINEST..scale }
    }

    fun temp(s: Map<String, String>, scope: String): BrewTemp = BrewTemp.of(s[tempKey(scope)] ?: s["h06"])

    /** Espresso shots since the current bag went in; null when no bag date (first bean: no settling). */
    fun settlingDone(bean: BeanEntity, s: Map<String, String>, shots: List<ShotEntity>): Int? {
        val since = s[bagKey(bean.id.toString())]?.toLongOrNull() ?: return null
        return shots.count { sh ->
            sh.beanId == bean.id && sh.atMillis >= since && MachineFacts.drink(sh.drinkId)?.kind == DrinkKind.ESPRESSO
        }
    }

    /** Known-good settings per bean and drink, saved when a shot is rated balanced: "grind|dots|temp". */
    fun goodKey(scope: String, drinkId: String, scale: Int = MachineFacts.GRIND_COARSEST) = "good.$scope.$drinkId${suffix(scale)}"
}
