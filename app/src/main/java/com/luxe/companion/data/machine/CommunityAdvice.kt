package com.luxe.companion.data.machine

import com.luxe.companion.R

/**
 * Community layer (ninja_luxe_es601eu_reddit_guide.md). Optional advice only:
 * the manual gives no shot-time targets, so anything from here must be shown
 * with a "community" label and must never override MachineFacts.
 */
object CommunityAdvice {
    /** Total shot time window in seconds, espresso only. */
    const val SHOT_MIN_S = 25
    const val SHOT_MAX_S = 30

    /**
     * Community recipes, shown under their own "Community" pill. The first six come from section 5 of the guide;
     * the rest (2026-12-11) from the owner's Antigravity catalogue (Reddit, unverified: the owner picked the ones
     * with nothing but milk or cream in the jug and no filter sizes to verify) and one from Ninja's own site.
     */
    private fun r(id: String, name: Int, froth: Froth?, meta: CommunityRecipe = CommunityRecipe()) =
        Drink(id, name, Category.COMMUNITY, DrinkKind.RECIPE, froth = froth, community = meta)

    private const val DOUBLE = "espresso_double"
    private const val COLD_BREW = "filter_cold_brew"
    private const val OVER_ICE = "filter_over_ice"

    val RECIPES: List<Drink> = listOf(
        r("cr_cortado", R.string.drink_cr_cortado, Froth.THIN, CommunityRecipe(DOUBLE, 50)),
        r("cr_marocchino", R.string.drink_cr_marocchino, Froth.THIN, CommunityRecipe(DOUBLE, 50)),
        r("cr_mocha", R.string.drink_cr_mocha, Froth.THIN, CommunityRecipe(DOUBLE, 180)),
        r("cr_honey_cinnamon", R.string.drink_cr_honey_cinnamon, Froth.THIN, CommunityRecipe(DOUBLE, 180)),
        r("cr_caramel_macchiato", R.string.drink_cr_caramel_macchiato, Froth.THIN, CommunityRecipe(DOUBLE, 180)),
        r("cr_affogato", R.string.drink_cr_affogato, null, CommunityRecipe(DOUBLE, tagRes = R.string.tag_gelato)),
        r("cr_shakerato", R.string.drink_cr_shakerato, null, CommunityRecipe(DOUBLE, tagRes = R.string.tag_ice)),
        r("cr_freddo_cappuccino", R.string.drink_cr_freddo_cappuccino, Froth.COLD_FOAM, CommunityRecipe(DOUBLE, 100)),
        r("cr_spanish_latte", R.string.drink_cr_spanish_latte, null, CommunityRecipe(DOUBLE, 170)),
        r("cr_brown_sugar", R.string.drink_cr_brown_sugar, null, CommunityRecipe(DOUBLE, 165)),
        r(
            "cr_oatmeal_cookie", R.string.drink_cr_oatmeal_cookie, null,
            CommunityRecipe(
                "cold_pressed_double", 240, sourceRes = R.string.rc_source_ninja_site,
                url = "https://www.sharkninja.com/silk-iced-oatmeal-cookie-latte/REC16130.html",
            ),
        ),
        r("cr_espresso_tonic", R.string.drink_cr_espresso_tonic, null, CommunityRecipe(DOUBLE, tagRes = R.string.tag_tonic)),
        r("cr_dirty_chai", R.string.drink_cr_dirty_chai, null, CommunityRecipe(DOUBLE, 150)),
        r("cr_sweet_cream", R.string.drink_cr_sweet_cream, Froth.COLD_FOAM, CommunityRecipe(tagRes = R.string.tag_cold_foam)),
        r("cr_ice_cubes", R.string.drink_cr_ice_cubes, null, CommunityRecipe(tagRes = R.string.tag_freeze)),
        r("cr_london_fog", R.string.drink_cr_london_fog, Froth.THIN, CommunityRecipe(null, 120, tagRes = R.string.tag_tea)),
        r("cr_matcha_hot", R.string.drink_cr_matcha_hot, Froth.STEAMED, CommunityRecipe(tagRes = R.string.tag_hot_milk)),
        r("cr_matcha_iced", R.string.drink_cr_matcha_iced, Froth.COLD_FOAM, CommunityRecipe(tagRes = R.string.tag_cold_foam)),
        r("cr_matcha_cloud", R.string.drink_cr_matcha_cloud, Froth.COLD_FOAM, CommunityRecipe(tagRes = R.string.tag_cold_foam)),
        // Second batch (2026-12-21) from the same catalogue, adapted to the rule above: the catalogue's cookie butter
        // (spread in the jug), cheesecake and pumpkin foams (pudding mix / purée in the jug) and salted caramel foam
        // (syrup in the jug) keep their flavourings in the cup, or folded into the foam after frothing. The filter
        // drinks use a filter base, so MachineProfile.supports hides them where that style is missing (Cold Brew on
        // the ES501 and the Minis).
        r("cr_cookie_butter", R.string.drink_cr_cookie_butter, Froth.THIN, CommunityRecipe(DOUBLE, 180)),
        r("cr_white_mocha", R.string.drink_cr_white_mocha, Froth.THIN, CommunityRecipe(DOUBLE, 180)),
        r("cr_pistachio_latte", R.string.drink_cr_pistachio_latte, null, CommunityRecipe(DOUBLE, 180)),
        r("cr_dirty_matcha", R.string.drink_cr_dirty_matcha, null, CommunityRecipe(DOUBLE, 170)),
        r("cr_proffee", R.string.drink_cr_proffee, null, CommunityRecipe(DOUBLE, tagRes = R.string.tag_protein)),
        r("cr_espresso_martini", R.string.drink_cr_espresso_martini, null, CommunityRecipe(DOUBLE, tagRes = R.string.tag_cocktail)),
        r("cr_maple_latte", R.string.drink_cr_maple_latte, Froth.THIN, CommunityRecipe(DOUBLE, 180)),
        r("cr_cheesecake_foam", R.string.drink_cr_cheesecake_foam, Froth.COLD_FOAM, CommunityRecipe(DOUBLE, tagRes = R.string.tag_cold_foam)),
        r("cr_vietnamese_iced", R.string.drink_cr_vietnamese_iced, null, CommunityRecipe(COLD_BREW, tagRes = R.string.tag_cold_brew)),
        r("cr_salted_caramel_cold", R.string.drink_cr_salted_caramel_cold, Froth.COLD_FOAM, CommunityRecipe(OVER_ICE, tagRes = R.string.tag_over_ice)),
        r("cr_pumpkin_cream", R.string.drink_cr_pumpkin_cream, Froth.COLD_FOAM, CommunityRecipe(COLD_BREW, tagRes = R.string.tag_cold_brew)),
        r("cr_vanilla_sweet_cold_brew", R.string.drink_cr_vanilla_sweet_cold_brew, Froth.COLD_FOAM, CommunityRecipe(COLD_BREW, tagRes = R.string.tag_cold_brew)),
        r("cr_lavender_oat", R.string.drink_cr_lavender_oat, Froth.THIN, CommunityRecipe(DOUBLE, 180)),
        r("cr_cinnamon_dolce", R.string.drink_cr_cinnamon_dolce, Froth.THIN, CommunityRecipe(DOUBLE, 180)),
        r("cr_iced_mocha", R.string.drink_cr_iced_mocha, null, CommunityRecipe(DOUBLE, 180)),
        r("cr_flat_white_cafe", R.string.drink_cr_flat_white_cafe, Froth.THIN, CommunityRecipe(DOUBLE, 120)),
        r("cr_irish_cream", R.string.drink_cr_irish_cream, Froth.THIN, CommunityRecipe(DOUBLE, 150)),
    )
}
