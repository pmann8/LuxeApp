package com.luxe.companion.data.machine

import androidx.annotation.StringRes
import com.luxe.companion.R

/*
 * Every machine value in the app lives in this file.
 * Source of truth: docs/es601eu-manual-facts.md (ES600EU manual) and docs/luxe-mini-facts.md (Mini ES301/ES351/ES352).
 * Do not add community advice here: that goes in CommunityAdvice.kt.
 * A null value means "the manual does not state it" (VERIFY), never a guess.
 */

enum class Basket(@StringRes val nameRes: Int, @StringRes val shortRes: Int) {
    SINGLE(R.string.basket_single, R.string.basket_single_short),
    DOUBLE(R.string.basket_double, R.string.basket_double_short),
    LUXE(R.string.basket_luxe, R.string.basket_luxe_short),
}

/** STRENGTH button: one, two or three dots. */
enum class Strength(val dots: Int) {
    ONE(1), TWO(2), THREE(3);

    val glyph: String get() = "•".repeat(dots)
    fun next(): Strength = entries[(ordinal + 1) % entries.size]

    companion object {
        fun ofDots(d: Int?): Strength? = entries.firstOrNull { it.dots == d }
    }
}

/** Hidden menu _h06, brew temperature. */
enum class BrewTemp(val label: String) {
    LO("LO"), M("M"), HI("HI");

    fun next(): BrewTemp = entries[(ordinal + 1) % entries.size]

    companion object {
        fun of(s: String?): BrewTemp = entries.firstOrNull { it.name == s } ?: MachineFacts.BREW_TEMP_DEFAULT
    }
}

enum class Category(@StringRes val nameRes: Int) {
    ESPRESSO(R.string.cat_espresso),
    /** The owner's own drinks (MyDrinks), made in the editor. Always shown: it holds the way to make the first. */
    MINE(R.string.cat_mine),
    COFFEE(R.string.cat_coffee),
    MILK(R.string.cat_milk),
    COLD(R.string.cat_cold),
    RECIPES(R.string.cat_recipes),
    /** Community recipes (CommunityAdvice.RECIPES), kept apart from the machine's recipe card. */
    COMMUNITY(R.string.cat_community),
}

enum class DrinkKind { ESPRESSO, AMERICANO, COLD_PRESSED, FILTER, FROTH, HOT_WATER, RECIPE }

enum class Froth(@StringRes val nameRes: Int) {
    STEAMED(R.string.froth_steamed),
    THIN(R.string.froth_thin),
    THICK(R.string.froth_thick),
    EXTRA_THICK(R.string.froth_extra_thick),
    COLD_FOAM(R.string.froth_cold),
}

class Drink(
    val id: String,
    @StringRes val nameRes: Int,
    val category: Category,
    val kind: DrinkKind,
    val basket: Basket? = null,
    /** Grams ground. Null where the manual gives no figure. */
    val doseG: Double? = null,
    /** Preset output in ml per strength. Missing key: not stated by the manual. */
    val outputMl: Map<Strength, Double> = emptyMap(),
    val defaultStrength: Strength = Strength.TWO,
    /** False for over ice, cold brew and cold-pressed. */
    val tempControl: Boolean = true,
    val froth: Froth? = null,
    val recipe: OfficialRecipe? = null,
    val community: CommunityRecipe? = null,
    /** A name typed by the owner (MyDrinks); wins over [nameRes]. */
    val label: String? = null,
    val mine: MyDrink? = null,
) {
    /** True when the step-by-step brew guide with the grind dial applies. */
    val hasBrewGuide: Boolean
        get() = kind == DrinkKind.ESPRESSO || kind == DrinkKind.AMERICANO || kind == DrinkKind.COLD_PRESSED

    /**
     * Output in ml for [strength]: the manual's preset when stated (every americano strength, default espresso /
     * cold-pressed strength), else dose × the manual's water-to-grounds ratio for standard espresso drinks
     * (• 4:1, •• 2.5:1, ••• 2:1). Ristretto/lungo (empty [outputMl]) stay null so their volume is never guessed.
     */
    fun outputFor(strength: Strength): Double? = outputMl[strength]
        ?: if (kind == DrinkKind.ESPRESSO && outputMl.isNotEmpty() && doseG != null) {
            doseG * MachineFacts.ESPRESSO_RATIO.getValue(strength)
        } else null
}

/**
 * A community recipe's metadata. [base] is the machine drink it brews (null: no coffee from the machine),
 * [milkMl] the milk for the double version (halved for the single, MIN/MAX lines respected), [tagRes] the
 * tile's short word when there is no milk amount to show, [sourceRes] overrides the "Community" label.
 */
class CommunityRecipe(
    val base: String? = null,
    val milkMl: Int? = null,
    @StringRes val tagRes: Int? = null,
    @StringRes val sourceRes: Int? = null,
    val url: String? = null,
)

/** Recipe sticker shipped on the machine. Milk in ml; null where the sticker gives a proportion instead. */
class OfficialRecipe(val base: String, val milkMl: Int?, val froth: Froth, val creamMl: Int? = null)

object MachineFacts {
    /** Side grind dial: 1 is finest; coarsest is 25 on full-size (ES501/601/701) and 60 on Mini (ES301/351). Read via MachineProfile.grindMax. */
    const val GRIND_FINEST = 1
    const val GRIND_COARSEST = 25
    const val GRIND_COARSEST_MINI = 60

    /** "Use within 20 days of roast date." */
    const val BEAN_FRESH_DAYS = 20

    /** Espresso water-to-grounds ratio per strength. */
    val ESPRESSO_RATIO = mapOf(Strength.ONE to 4.0, Strength.TWO to 2.5, Strength.THREE to 2.0)

    const val BREW_TEMP_SETTING = "_h06"
    val BREW_TEMP_DEFAULT = BrewTemp.M

    /** Filter sizes in ml. Which sizes each style allows is not clear in the manual (VERIFY). */
    val FILTER_SIZES_ML = linkedMapOf("S" to 175, "S+" to 235, "M" to 295, "M+" to 355, "L" to 415, "L+" to 475, "XL" to 530)

    const val HOT_WATER_ML = 200

    /**
     * Milk jug fill lines. Standard ES501/ES601 jug: MIN 65 / MAX 235 ml; Pro ES701 XL jug: MAX ~355 ml.
     * Recipes froth at least MIN and never more than MAX.
     */
    const val JUG_MIN_ML = 65
    const val JUG_MAX_ML = 235
    const val JUG_XL_MAX_ML = 355

    private fun espresso(id: String, name: Int, basket: Basket, dose: Double, out: Double? = null) = Drink(
        id, name, Category.ESPRESSO, DrinkKind.ESPRESSO, basket, dose,
        outputMl = if (out != null) mapOf(Strength.TWO to out) else emptyMap(), defaultStrength = Strength.TWO,
    )

    // The manual gives americano volumes per strength but no dose; default strength is one dot.
    private fun americano(id: String, name: Int, basket: Basket, one: Double, two: Double, three: Double) = Drink(
        id, name, Category.ESPRESSO, DrinkKind.AMERICANO, basket, doseG = null,
        outputMl = mapOf(Strength.ONE to one, Strength.TWO to two, Strength.THREE to three),
        defaultStrength = Strength.ONE,
    )

    private fun coldPressed(id: String, name: Int, basket: Basket, dose: Double, out: Double) = Drink(
        id, name, Category.COLD, DrinkKind.COLD_PRESSED, basket, dose,
        outputMl = mapOf(Strength.TWO to out), defaultStrength = Strength.TWO, tempControl = false,
    )

    private fun filter(id: String, name: Int, category: Category, temp: Boolean) =
        Drink(id, name, category, DrinkKind.FILTER, Basket.LUXE, tempControl = temp)

    private fun froth(id: String, name: Int, f: Froth) = Drink(id, name, Category.MILK, DrinkKind.FROTH, froth = f)

    private fun recipe(id: String, name: Int, r: OfficialRecipe) =
        Drink(id, name, Category.RECIPES, DrinkKind.RECIPE, froth = r.froth, recipe = r)

    val SINGLE_ESPRESSO = espresso("espresso_single", R.string.drink_espresso_single, Basket.SINGLE, 9.0, 22.5)
    val DOUBLE_ESPRESSO = espresso("espresso_double", R.string.drink_espresso_double, Basket.DOUBLE, 18.0, 45.0)

    val DRINKS: List<Drink> = listOf(
        SINGLE_ESPRESSO,
        DOUBLE_ESPRESSO,
        espresso("espresso_quad", R.string.drink_espresso_quad, Basket.LUXE, 40.0, 90.0),
        // Pro (ES701) additional espresso styles; preset volumes depend on strength/style and are not assumed.
        espresso("ristretto_single", R.string.drink_ristretto_single, Basket.SINGLE, 9.0),
        espresso("ristretto_double", R.string.drink_ristretto_double, Basket.DOUBLE, 18.0),
        espresso("ristretto_quad", R.string.drink_ristretto_quad, Basket.LUXE, 40.0),
        espresso("lungo_single", R.string.drink_lungo_single, Basket.SINGLE, 9.0),
        espresso("lungo_double", R.string.drink_lungo_double, Basket.DOUBLE, 18.0),
        espresso("lungo_quad", R.string.drink_lungo_quad, Basket.LUXE, 40.0),
        americano("americano_single", R.string.drink_americano_single, Basket.SINGLE, 122.0, 68.0, 36.0),
        americano("americano_double", R.string.drink_americano_double, Basket.DOUBLE, 216.0, 135.0, 108.0),
        americano("americano_quad", R.string.drink_americano_quad, Basket.LUXE, 414.0, 258.0, 207.0),

        filter("filter_classic", R.string.drink_filter_classic, Category.COFFEE, temp = true),
        filter("filter_rich", R.string.drink_filter_rich, Category.COFFEE, temp = true),
        Drink("hot_water", R.string.drink_hot_water, Category.COFFEE, DrinkKind.HOT_WATER),

        froth("froth_steamed", R.string.drink_froth_steamed, Froth.STEAMED),
        froth("froth_thin", R.string.drink_froth_thin, Froth.THIN),
        froth("froth_thick", R.string.drink_froth_thick, Froth.THICK),
        froth("froth_extra_thick", R.string.drink_froth_extra_thick, Froth.EXTRA_THICK),
        froth("froth_cold", R.string.drink_froth_cold, Froth.COLD_FOAM),

        coldPressed("cold_pressed_double", R.string.drink_cold_pressed_double, Basket.DOUBLE, 18.0, 45.0),
        coldPressed("cold_pressed_quad", R.string.drink_cold_pressed_quad, Basket.LUXE, 40.0, 90.0),
        filter("filter_over_ice", R.string.drink_filter_over_ice, Category.COLD, temp = false),
        filter("filter_cold_brew", R.string.drink_filter_cold_brew, Category.COLD, temp = false),

        recipe("recipe_flat_white", R.string.drink_flat_white, OfficialRecipe("espresso_double", 120, Froth.THIN)),
        recipe("recipe_cappuccino", R.string.drink_cappuccino, OfficialRecipe("espresso_double", 150, Froth.THICK)),
        recipe("recipe_latte", R.string.drink_latte, OfficialRecipe("espresso_double", 240, Froth.THIN)),
        recipe("recipe_cafe_au_lait", R.string.drink_cafe_au_lait, OfficialRecipe("filter_classic", null, Froth.STEAMED)),
        recipe("recipe_cold_brew_foam", R.string.drink_cold_brew_foam, OfficialRecipe("filter_cold_brew", 30, Froth.COLD_FOAM, creamMl = 60)),
        recipe("recipe_hot_cocoa", R.string.drink_hot_cocoa, OfficialRecipe("cocoa_packet", 150, Froth.THICK)),
    )

    /** Lookup also finds community recipes (by id only; their content stays in CommunityAdvice). */
    fun drink(id: String?): Drink? = DRINKS.firstOrNull { it.id == id } ?: CommunityAdvice.RECIPES.firstOrNull { it.id == id }
        ?: MyDrinks.all.firstOrNull { it.id == id }

    fun drinksIn(category: Category, profile: MachineProfile = MachineProfile()): List<Drink> {
        if (category == Category.MINE) return MyDrinks.all
        val raw = if (category == Category.COMMUNITY) CommunityAdvice.RECIPES else DRINKS.filter { it.category == category }
        return raw.filter { profile.supports(it) }
    }

    fun defaultDrink(profile: MachineProfile): Drink =
        if (profile.hasSingleBasket) SINGLE_ESPRESSO else DOUBLE_ESPRESSO
}
