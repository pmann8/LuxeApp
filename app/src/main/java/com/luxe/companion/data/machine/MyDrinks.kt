package com.luxe.companion.data.machine

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.luxe.companion.R
import com.luxe.companion.data.Guest
import org.json.JSONArray
import org.json.JSONObject

/**
 * A drink the owner wrote down (issue #1 and the Reddit thread, 2026-12-14: "my husband writes down my drink
 * recipes"). Built from parts the machine knows: an optional coffee from the machine, an optional milk (frothed in
 * one of the machine's styles, or poured cold), ice, what goes in the cup first and a finishing touch. The steps
 * and the glass are generated from these parts, so the brew guide, the timer and the froth ear all work as for
 * the other recipes.
 */
data class MyDrink(
    val id: String,
    val name: String,
    /** A machine drink id (espresso_double, americano_single, cold_pressed_double…), or null: no coffee. */
    val base: String? = "espresso_double",
    /** Milk in ml; 0 is none. */
    val milkMl: Int = 0,
    /** How the milk is frothed; null with milk = poured cold, straight from the fridge. */
    val froth: Froth? = null,
    val ice: Boolean = false,
    /** Plant milk: the froth step says MILK TYPE plant instead of dairy. */
    val plant: Boolean = false,
    /** What goes in the glass before anything else (syrups, sauces), in the order picked. */
    val cup: List<Extra> = emptyList(),
    /** The last touch (drizzle, cocoa, cinnamon…), in the order picked. */
    val top: List<Extra> = emptyList(),
) {
    val hasMilk: Boolean get() = milkMl > 0
}

/**
 * The things that are not coffee or milk, offered as tiles in the editor (owner, 2026-12-15: one screen per layer, big
 * targets, only what that layer needs). [defaultTsp] > 0: measured in teaspoons; 0: no amount (a drizzle, a dusting).
 * [OTHER] carries the owner's own words in [Extra.text].
 */
enum class ExtraKind(val nameRes: Int, val defaultTsp: Int, val inCup: Boolean, val onTop: Boolean) {
    VANILLA_SYRUP(R.string.my_x_vanilla_syrup, 2, true, false),
    CARAMEL_SYRUP(R.string.my_x_caramel_syrup, 2, true, false),
    CARAMEL_SAUCE(R.string.my_x_caramel_sauce, 2, true, false),
    CHOCOLATE(R.string.my_x_chocolate, 2, true, false),
    HAZELNUT_SYRUP(R.string.my_x_hazelnut_syrup, 2, true, false),
    HONEY(R.string.my_x_honey, 1, true, false),
    CARAMEL_DRIZZLE(R.string.my_x_caramel_drizzle, 0, false, true),
    COCOA(R.string.my_x_cocoa, 0, false, true),
    CINNAMON(R.string.my_x_cinnamon, 0, false, true),
    WHIPPED_CREAM(R.string.my_x_whipped_cream, 0, false, true),
    CHOCOLATE_SHAVINGS(R.string.my_x_chocolate_shavings, 0, false, true),
    PISTACHIOS(R.string.my_x_pistachios, 0, false, true),
    OTHER(R.string.my_x_other, 0, true, true),
    ;
    val measured: Boolean get() = defaultTsp > 0
}

/** One extra: a kind, teaspoons where it is measured, and the owner's words for [ExtraKind.OTHER]. */
data class Extra(val kind: ExtraKind, val tsp: Int = kind.defaultTsp, val text: String = "")

/** The steps a [MyDrink] is made of, in order. */
enum class MyStep { CUP, COLD_MILK_FIRST, BASKET, BREW, JUG, FROTH, POUR, COLD_MILK, FINISH }

/** The bands of its glass, bottom-up. */
enum class MyLayer { CUP, COFFEE, MILK, FOAM }

object MyDrinks {
    const val ID_PREFIX = "my_"
    private const val KEY_PREFIX = "mydrink."

    fun key(id: String) = KEY_PREFIX + id

    fun newId(now: Long = System.currentTimeMillis()) = ID_PREFIX + now.toString(36)

    /** Coffee bases offered in the editor, in this order; the machine profile filters them. */
    val BASES = listOf(
        "espresso_single", "espresso_double", "espresso_quad",
        "americano_single", "americano_double",
        "cold_pressed_double", "cold_pressed_quad",
    )

    /** The owner's drinks as [Drink]s, newest first. Compose state, so Home and the recipe screen follow edits. */
    var all: List<Drink> by mutableStateOf(emptyList())
        private set

    /** Rebuilds [all] from the settings table (one JSON row per drink). */
    fun sync(settings: Map<String, String>) {
        val list = settings.entries
            .filter { it.key.startsWith(KEY_PREFIX) }
            .mapNotNull { (k, v) -> decode(k.removePrefix(KEY_PREFIX), v) }
            .sortedByDescending { it.id }
            .map(::toDrink)
        if (list.map { it.mine } != all.map { it.mine }) all = list
    }

    /** Right away, before the database round trip: the screen that opens next must find it. */
    fun upsert(m: MyDrink) {
        all = (listOf(toDrink(m)) + all.filter { it.id != m.id }).sortedByDescending { it.id }
    }

    fun remove(id: String) {
        all = all.filter { it.id != id }
    }

    fun find(id: String?): MyDrink? = all.firstOrNull { it.id == id }?.mine

    /** Iced with cold milk: milk and ice go in first and the coffee floats on top, like an iced latte. */
    private fun milkFirst(m: MyDrink) = m.ice && m.hasMilk && m.froth == null

    fun steps(m: MyDrink): List<MyStep> = buildList {
        if (m.cup.isNotEmpty() || m.ice) add(MyStep.CUP)
        if (milkFirst(m)) add(MyStep.COLD_MILK_FIRST)
        if (m.base != null) { add(MyStep.BASKET); add(MyStep.BREW) }
        if (m.hasMilk && m.froth != null) { add(MyStep.JUG); add(MyStep.FROTH); add(MyStep.POUR) }
        else if (m.hasMilk && !milkFirst(m)) add(MyStep.COLD_MILK)
        if (m.top.isNotEmpty()) add(MyStep.FINISH)
    }

    fun layers(m: MyDrink): List<MyLayer> = buildList {
        if (m.cup.isNotEmpty()) add(MyLayer.CUP)
        if (milkFirst(m)) { add(MyLayer.MILK); if (m.base != null) add(MyLayer.COFFEE) }
        else {
            if (m.base != null) add(MyLayer.COFFEE)
            if (m.hasMilk) add(MyLayer.MILK)
            if (m.hasMilk && m.froth != null) add(MyLayer.FOAM)
        }
    }

    /** The step that pours each layer of [layers]. */
    fun pours(m: MyDrink): List<Int> {
        val st = steps(m)
        fun at(vararg k: MyStep) = k.map { st.indexOf(it) }.firstOrNull { it >= 0 } ?: st.lastIndex
        return layers(m).map {
            when (it) {
                MyLayer.CUP -> at(MyStep.CUP)
                MyLayer.COFFEE -> at(MyStep.BREW)
                MyLayer.MILK -> at(MyStep.COLD_MILK_FIRST, MyStep.POUR, MyStep.COLD_MILK)
                MyLayer.FOAM -> at(MyStep.POUR)
            }
        }
    }

    /** What the editor checks before saving: a name, and coffee or milk. */
    fun valid(m: MyDrink) = m.name.isNotBlank() && (m.base != null || m.hasMilk)

    /** As saved: trimmed words, and no "other" left without any. */
    fun clean(m: MyDrink): MyDrink {
        fun List<Extra>.tidy() = map { it.copy(text = it.text.trim()) }.filter { it.kind != ExtraKind.OTHER || it.text.isNotEmpty() }
        return m.copy(name = m.name.trim(), cup = m.cup.tidy(), top = m.top.tidy())
    }

    fun encode(d: MyDrink): String = JSONObject().apply {
        put("name", d.name)
        d.base?.let { put("base", it) }
        put("milk", d.milkMl)
        d.froth?.let { put("froth", it.name) }
        put("ice", d.ice)
        put("plant", d.plant)
        put("cupx", extras(d.cup))
        put("topx", extras(d.top))
    }.toString()

    private fun extras(l: List<Extra>) = JSONArray().apply {
        l.forEach { e -> put(JSONObject().put("k", e.kind.name).put("t", e.tsp).put("x", e.text)) }
    }

    /** The new list, or the first slice's free text ("cup" / "finish") as one [ExtraKind.OTHER]. */
    private fun extras(o: JSONObject, key: String, legacy: String): List<Extra> {
        val a = o.optJSONArray(key) ?: return o.optString(legacy).trim().takeIf { it.isNotEmpty() }
            ?.let { listOf(Extra(ExtraKind.OTHER, text = it)) }.orEmpty()
        return (0 until a.length()).mapNotNull { i ->
            val e = a.optJSONObject(i) ?: return@mapNotNull null
            val k = ExtraKind.entries.firstOrNull { it.name == e.optString("k") } ?: return@mapNotNull null
            Extra(k, e.optInt("t", k.defaultTsp), e.optString("x"))
        }
    }

    fun decode(id: String, json: String): MyDrink? = runCatching {
        val o = JSONObject(json)
        MyDrink(
            id = id,
            name = o.optString("name").ifBlank { return null },
            base = o.optString("base").takeIf { it.isNotBlank() },
            milkMl = o.optInt("milk", 0),
            froth = o.optString("froth").takeIf { it.isNotBlank() }?.let { f -> Froth.entries.firstOrNull { it.name == f } },
            ice = o.optBoolean("ice", false),
            plant = o.optBoolean("plant", false),
            cup = extras(o, "cupx", "cup"),
            top = extras(o, "topx", "finish"),
        )
    }.getOrNull()

    /*
     * Share link (2026-12-21): https://davidmarinangeli.github.io/Luxe/#drink=<payload>, the payload being base64url (no
     * padding) of the stored JSON with "v":1 first. The web app opens it on a preview with "Add to my drinks"; web/src/mine.ts
     * reads and writes the same payload (shared test vector in MyDrinkShareTest / mine.test.ts).
     */
    const val SHARE_VERSION = 1
    private const val SHARE_MAX = 3000

    fun shareCode(d: MyDrink): String = Guest.b64("{\"v\":$SHARE_VERSION," + encode(clean(d)).removePrefix("{"))

    fun shareUrl(d: MyDrink): String = Guest.URL_BASE + "#drink=" + shareCode(d)

    /**
     * The drink in a share payload under a fresh [id], or null when the payload is broken, from a newer version, or
     * holds something the editor could not have made (unknown coffee or froth, odd amounts, too many extras).
     */
    fun fromShareCode(code: String, id: String = newId()): MyDrink? = runCatching {
        val p = code.trim()
        if (p.isEmpty() || p.length > SHARE_MAX || !p.all { it.isLetterOrDigit() || it == '-' || it == '_' }) return null
        val json = Guest.unb64(p)
        val o = JSONObject(json)
        if (o.optInt("v", -1) != SHARE_VERSION) return null
        val base = o.optString("base").takeIf { it.isNotBlank() }
        if (base != null && base !in BASES) return null
        val froth = o.optString("froth").takeIf { it.isNotBlank() }
        if (froth != null && Froth.entries.none { it.name == froth }) return null
        val milk = o.optInt("milk", 0)
        if (milk !in 0..500) return null
        for (k in listOf("cupx", "topx")) {
            val a = o.optJSONArray(k) ?: continue
            if (a.length() > 8) return null
            for (i in 0 until a.length()) {
                val e = a.optJSONObject(i) ?: return null
                if (ExtraKind.entries.none { it.name == e.optString("k") } || e.optInt("t", 0) !in 0..12 || e.optString("x").length > 80) return null
            }
        }
        val d = clean(decode(id, json) ?: return null)
        if (d.name.length > 60 || !valid(d)) return null
        d
    }.getOrNull()

    fun toDrink(m: MyDrink): Drink = Drink(
        m.id, R.string.my_drink, Category.MINE, DrinkKind.RECIPE,
        froth = m.froth.takeIf { m.hasMilk },
        community = CommunityRecipe(m.base, m.milkMl.takeIf { it > 0 }, sourceRes = R.string.my_source),
        label = m.name.trim(),
        mine = m,
    )
}
