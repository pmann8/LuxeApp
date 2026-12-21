package com.luxe.companion.data

import androidx.annotation.StringRes
import com.luxe.companion.R
import com.luxe.companion.data.machine.Category
import com.luxe.companion.data.machine.Drink

/**
 * My inventory (owner, 2026-12-15 redesign): generic ingredients ticked in a list, a brand or note optional per item.
 * The Menu shows only the recipes whose ingredients are all ticked; the rest wait behind one quiet line that says
 * what would unlock them. Beans are not here: they keep their own section.
 *
 * Stored in the `setting` table, no schema change: `inv.<id>` = "1" in the kitchen, "0" not; absent = [Ingredient.default].
 * `inv.<id>.note` = the brand or note.
 */
enum class Shelf(@StringRes val nameRes: Int) {
    MILKS(R.string.inv_milks),
    SYRUPS(R.string.inv_syrups),
    EXTRAS(R.string.inv_extras),
}

enum class Ingredient(val id: String, @StringRes val nameRes: Int, val shelf: Shelf, val default: Boolean = false) {
    MILK("milk", R.string.ing_milk, Shelf.MILKS, default = true),
    OAT_MILK("oat", R.string.ing_oat, Shelf.MILKS),
    ALMOND_MILK("almond", R.string.ing_almond, Shelf.MILKS),
    SOY_MILK("soy", R.string.ing_soy, Shelf.MILKS),
    CREAM("cream", R.string.ing_cream, Shelf.MILKS),
    CONDENSED("condensed", R.string.ing_condensed, Shelf.MILKS),

    VANILLA("vanilla", R.string.ing_vanilla, Shelf.SYRUPS),
    CARAMEL("caramel", R.string.ing_caramel, Shelf.SYRUPS),
    CHOCOLATE("chocolate", R.string.ing_chocolate, Shelf.SYRUPS),
    HONEY("honey", R.string.ing_honey, Shelf.SYRUPS),
    BROWN_SUGAR("brown_sugar", R.string.ing_brown_sugar, Shelf.SYRUPS),
    WHITE_CHOCOLATE("white_choc", R.string.ing_white_choc, Shelf.SYRUPS),
    MAPLE("maple", R.string.ing_maple, Shelf.SYRUPS),
    LAVENDER("lavender", R.string.ing_lavender, Shelf.SYRUPS),
    COOKIE_BUTTER("cookie_butter", R.string.ing_cookie_butter, Shelf.SYRUPS),
    PISTACHIO("pistachio", R.string.ing_pistachio, Shelf.SYRUPS),
    IRISH_CREAM("irish_cream", R.string.ing_irish_cream, Shelf.SYRUPS),

    ICE("ice", R.string.ing_ice, Shelf.EXTRAS, default = true),
    COCOA("cocoa", R.string.ing_cocoa, Shelf.EXTRAS),
    HOT_CHOCOLATE("hot_choc", R.string.ing_hot_choc, Shelf.EXTRAS),
    CINNAMON("cinnamon", R.string.ing_cinnamon, Shelf.EXTRAS),
    MATCHA("matcha", R.string.ing_matcha, Shelf.EXTRAS),
    CHAI("chai", R.string.ing_chai, Shelf.EXTRAS),
    EARL_GREY("earl_grey", R.string.ing_earl_grey, Shelf.EXTRAS),
    TONIC("tonic", R.string.ing_tonic, Shelf.EXTRAS),
    GELATO("gelato", R.string.ing_gelato, Shelf.EXTRAS),
    COCONUT_WATER("coconut", R.string.ing_coconut, Shelf.EXTRAS),
    PROTEIN_SHAKE("protein", R.string.ing_protein, Shelf.EXTRAS),
    PUDDING_MIX("pudding", R.string.ing_pudding, Shelf.EXTRAS),
    PUMPKIN("pumpkin", R.string.ing_pumpkin, Shelf.EXTRAS),
    VODKA("vodka", R.string.ing_vodka, Shelf.EXTRAS),
    COFFEE_LIQUEUR("coffee_liqueur", R.string.ing_coffee_liqueur, Shelf.EXTRAS),
    ;

    val key get() = "inv.$id"
    val noteKey get() = "inv.$id.note"
}

/** One thing a recipe needs: any of [alts] will do (milk: dairy or plant). */
class Need(vararg val alts: Ingredient) {
    fun met(have: Set<Ingredient>) = alts.any { it in have }
}

/** Where a recipe comes from: a small label on its tile. */
enum class RecipeSource(@StringRes val nameRes: Int) {
    MINE(R.string.src_mine),
    MANUAL(R.string.src_manual),
    COMMUNITY(R.string.src_community),
    CAFE(R.string.src_cafe),
    NINJA(R.string.src_ninja),
}

/** The Menu's sections, in the selector column's order. A recipe sits in one. */
enum class MenuKind(@StringRes val nameRes: Int) {
    MINE(R.string.mk_mine),
    HOT_MILK(R.string.mk_hot_milk),
    ICED(R.string.mk_iced),
    SWEET(R.string.mk_sweet),
    SHORT(R.string.mk_short),
    NO_COFFEE(R.string.mk_no_coffee),
}

object Pantry {
    private val ANY_MILK = Need(Ingredient.MILK, Ingredient.OAT_MILK, Ingredient.ALMOND_MILK, Ingredient.SOY_MILK)
    private fun n(i: Ingredient) = Need(i)

    /**
     * What each recipe uses, by the (0-based) step that puts it in; the Menu reads the union. ("Finished" on the step was
     * tried and dropped, owner 2026-12-15: you untick it in My inventory.) Sugar and pinches of salt are taken for granted.
     * Cream = liquid cream (panna fresca), frothed cold for the foams; never whipped cream.
     */
    private val USES: Map<String, Map<Int, List<Need>>> = mapOf(
        "recipe_flat_white" to mapOf(2 to listOf(ANY_MILK)),
        "recipe_cappuccino" to mapOf(2 to listOf(ANY_MILK)),
        "recipe_latte" to mapOf(2 to listOf(ANY_MILK)),
        "recipe_cafe_au_lait" to mapOf(2 to listOf(ANY_MILK)),
        "recipe_cold_brew_foam" to mapOf(2 to listOf(n(Ingredient.CREAM), ANY_MILK)),
        "recipe_hot_cocoa" to mapOf(0 to listOf(Need(Ingredient.HOT_CHOCOLATE, Ingredient.COCOA)), 1 to listOf(ANY_MILK)),
        "cr_cortado" to mapOf(2 to listOf(ANY_MILK)),
        "cr_marocchino" to mapOf(0 to listOf(n(Ingredient.COCOA)), 3 to listOf(ANY_MILK)),
        "cr_mocha" to mapOf(0 to listOf(Need(Ingredient.CHOCOLATE, Ingredient.COCOA)), 3 to listOf(ANY_MILK)),
        "cr_honey_cinnamon" to mapOf(0 to listOf(n(Ingredient.HONEY), n(Ingredient.CINNAMON)), 3 to listOf(ANY_MILK)),
        "cr_caramel_macchiato" to mapOf(0 to listOf(n(Ingredient.VANILLA)), 2 to listOf(ANY_MILK), 6 to listOf(n(Ingredient.CARAMEL))),
        "cr_affogato" to mapOf(0 to listOf(n(Ingredient.GELATO))),
        "cr_shakerato" to mapOf(3 to listOf(n(Ingredient.ICE))),
        "cr_freddo_cappuccino" to mapOf(2 to listOf(ANY_MILK), 4 to listOf(n(Ingredient.ICE))),
        "cr_spanish_latte" to mapOf(0 to listOf(n(Ingredient.CONDENSED)), 3 to listOf(n(Ingredient.ICE), ANY_MILK)),
        "cr_oatmeal_cookie" to mapOf(0 to listOf(n(Ingredient.VANILLA), n(Ingredient.CINNAMON), n(Ingredient.ICE)), 3 to listOf(ANY_MILK)),
        "cr_espresso_tonic" to mapOf(0 to listOf(n(Ingredient.TONIC), n(Ingredient.ICE))),
        "cr_dirty_chai" to mapOf(0 to listOf(n(Ingredient.CHAI), n(Ingredient.ICE), ANY_MILK)),
        "cr_london_fog" to mapOf(0 to listOf(n(Ingredient.EARL_GREY)), 1 to listOf(n(Ingredient.VANILLA)), 2 to listOf(ANY_MILK)),
        "cr_matcha_cloud" to mapOf(
            0 to listOf(n(Ingredient.CREAM), ANY_MILK, n(Ingredient.MATCHA)),
            2 to listOf(n(Ingredient.COCONUT_WATER), n(Ingredient.ICE)),
        ),
        "cr_matcha_hot" to mapOf(0 to listOf(ANY_MILK, n(Ingredient.MATCHA))),
        "cr_matcha_iced" to mapOf(0 to listOf(n(Ingredient.MATCHA)), 1 to listOf(n(Ingredient.ICE), ANY_MILK)),
        "cr_brown_sugar" to mapOf(0 to listOf(n(Ingredient.BROWN_SUGAR)), 3 to listOf(n(Ingredient.ICE), ANY_MILK)),
        "cr_sweet_cream" to mapOf(0 to listOf(n(Ingredient.CREAM), ANY_MILK, n(Ingredient.VANILLA))),
        "cr_ice_cubes" to emptyMap(),
        // Second batch (2026-12-21).
        "cr_cookie_butter" to mapOf(0 to listOf(n(Ingredient.COOKIE_BUTTER)), 3 to listOf(ANY_MILK)),
        "cr_white_mocha" to mapOf(0 to listOf(Need(Ingredient.WHITE_CHOCOLATE, Ingredient.CONDENSED)), 3 to listOf(ANY_MILK)),
        "cr_pistachio_latte" to mapOf(0 to listOf(n(Ingredient.PISTACHIO)), 3 to listOf(n(Ingredient.ICE), ANY_MILK)),
        "cr_dirty_matcha" to mapOf(0 to listOf(n(Ingredient.MATCHA)), 1 to listOf(n(Ingredient.ICE), ANY_MILK)),
        "cr_proffee" to mapOf(0 to listOf(n(Ingredient.ICE), n(Ingredient.PROTEIN_SHAKE))),
        "cr_espresso_martini" to mapOf(2 to listOf(n(Ingredient.ICE), n(Ingredient.VODKA), n(Ingredient.COFFEE_LIQUEUR))),
        "cr_maple_latte" to mapOf(0 to listOf(n(Ingredient.MAPLE)), 3 to listOf(ANY_MILK)),
        "cr_cheesecake_foam" to mapOf(
            0 to listOf(n(Ingredient.ICE), n(Ingredient.VANILLA), ANY_MILK),
            3 to listOf(n(Ingredient.CREAM)),
            5 to listOf(n(Ingredient.PUDDING_MIX)),
        ),
        "cr_vietnamese_iced" to mapOf(1 to listOf(n(Ingredient.CONDENSED), n(Ingredient.ICE))),
        "cr_salted_caramel_cold" to mapOf(1 to listOf(n(Ingredient.CARAMEL), n(Ingredient.ICE)), 3 to listOf(n(Ingredient.CREAM), ANY_MILK)),
        "cr_pumpkin_cream" to mapOf(
            1 to listOf(n(Ingredient.ICE), n(Ingredient.VANILLA)),
            3 to listOf(n(Ingredient.CREAM), ANY_MILK),
            5 to listOf(n(Ingredient.PUMPKIN), n(Ingredient.MAPLE), n(Ingredient.CINNAMON)),
        ),
        "cr_vanilla_sweet_cold_brew" to mapOf(1 to listOf(n(Ingredient.ICE), n(Ingredient.VANILLA)), 3 to listOf(n(Ingredient.CREAM), ANY_MILK)),
        "cr_lavender_oat" to mapOf(0 to listOf(n(Ingredient.LAVENDER)), 3 to listOf(n(Ingredient.OAT_MILK))),
        "cr_cinnamon_dolce" to mapOf(0 to listOf(n(Ingredient.BROWN_SUGAR), n(Ingredient.CINNAMON)), 3 to listOf(ANY_MILK)),
        "cr_iced_mocha" to mapOf(0 to listOf(Need(Ingredient.CHOCOLATE, Ingredient.COCOA)), 3 to listOf(n(Ingredient.ICE), ANY_MILK)),
        "cr_flat_white_cafe" to mapOf(2 to listOf(ANY_MILK)),
        "cr_irish_cream" to mapOf(0 to listOf(n(Ingredient.IRISH_CREAM)), 3 to listOf(ANY_MILK)),
    )

    private val KIND: Map<String, MenuKind> = buildMap {
        listOf(
            "recipe_flat_white", "recipe_cappuccino", "recipe_latte", "recipe_cafe_au_lait", "cr_honey_cinnamon", "cr_maple_latte",
            "cr_lavender_oat", "cr_flat_white_cafe",
        )
            .forEach { put(it, MenuKind.HOT_MILK) }
        listOf(
            "recipe_cold_brew_foam", "cr_freddo_cappuccino", "cr_spanish_latte", "cr_brown_sugar", "cr_oatmeal_cookie",
            "cr_espresso_tonic", "cr_dirty_chai", "cr_sweet_cream", "cr_ice_cubes", "cr_pistachio_latte", "cr_dirty_matcha",
            "cr_proffee", "cr_cheesecake_foam", "cr_vietnamese_iced", "cr_salted_caramel_cold", "cr_pumpkin_cream",
            "cr_vanilla_sweet_cold_brew", "cr_iced_mocha",
        ).forEach { put(it, MenuKind.ICED) }
        listOf("cr_mocha", "cr_caramel_macchiato", "cr_cookie_butter", "cr_white_mocha", "cr_cinnamon_dolce", "cr_irish_cream")
            .forEach { put(it, MenuKind.SWEET) }
        listOf("cr_cortado", "cr_marocchino", "cr_shakerato", "cr_affogato", "cr_espresso_martini").forEach { put(it, MenuKind.SHORT) }
        listOf("recipe_hot_cocoa", "cr_london_fog", "cr_matcha_hot", "cr_matcha_iced", "cr_matcha_cloud")
            .forEach { put(it, MenuKind.NO_COFFEE) }
    }

    /** Café-chain classics remade at home. */
    private val CAFE = setOf(
        "cr_caramel_macchiato", "cr_brown_sugar", "cr_sweet_cream", "cr_dirty_chai", "cr_white_mocha", "cr_pumpkin_cream",
        "cr_vanilla_sweet_cold_brew", "cr_salted_caramel_cold", "cr_cinnamon_dolce", "cr_lavender_oat", "cr_flat_white_cafe",
    )

    fun needs(d: Drink): List<Need> = USES[d.id]?.toSortedMap()?.values?.flatten().orEmpty()

    /** The ingredients a step of [d] puts in. */
    fun usedAt(d: Drink, step: Int): List<Need> = USES[d.id]?.get(step).orEmpty()

    fun kind(d: Drink): MenuKind = when {
        d.mine != null -> MenuKind.MINE
        else -> KIND[d.id] ?: if (d.froth != null) MenuKind.HOT_MILK else MenuKind.SWEET
    }

    fun source(d: Drink): RecipeSource = when {
        d.mine != null -> RecipeSource.MINE
        d.category == Category.RECIPES -> RecipeSource.MANUAL
        d.community?.sourceRes != null -> RecipeSource.NINJA
        d.id in CAFE -> RecipeSource.CAFE
        else -> RecipeSource.COMMUNITY
    }

    /** What is in the kitchen, from the settings table. */
    fun have(settings: Map<String, String>): Set<Ingredient> =
        Ingredient.entries.filter { (settings[it.key]?.let { v -> v == "1" } ?: it.default) }.toSet()

    fun note(settings: Map<String, String>, i: Ingredient): String? = settings[i.noteKey]?.takeIf { it.isNotBlank() }

    /** Needs of [d] not met by [have]; the owner's own drinks always show. */
    fun missing(d: Drink, have: Set<Ingredient>): List<Need> = needs(d).filterNot { it.met(have) }

    /**
     * For the unlock view: each single item that would bring hidden drinks onto the Menu, with those drinks, most first.
     * Only drinks one item away count (a drink missing two things needs both).
     */
    fun unlocks(drinks: List<Drink>, have: Set<Ingredient>): List<Pair<Ingredient, List<Drink>>> {
        val byItem = linkedMapOf<Ingredient, MutableList<Drink>>()
        for (d in drinks) {
            val miss = missing(d, have)
            if (miss.size != 1) continue
            // A milk need offers its first alternative: plain milk unlocks it as well as any plant milk would.
            byItem.getOrPut(miss[0].alts.first()) { mutableListOf() } += d
        }
        return byItem.entries.map { it.key to it.value.toList() }.sortedByDescending { it.second.size }
    }
}
