package com.luxe.companion.data.machine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MachineProfileTest {
    @Test fun essentialOmitsColdBrewSingleAndHotWater() {
        val p = MachineProfile(MachineModel.ES501, MachineRegion.EU_UK)
        assertFalse(p.hasSingleBasket)
        assertFalse(p.hasColdBrew)
        assertFalse(p.hasColdPressed)
        assertFalse(p.hasHotWater)
        assertFalse(p.hasIntegratedTamper)
        assertFalse(p.hasRistrettoLungo)
        assertEquals(setOf(Froth.THIN, Froth.THICK), p.frothPresets)
        assertEquals(50.0, p.mainsHz, 0.01)

        val espressoIds = MachineFacts.drinksIn(Category.ESPRESSO, p).map { it.id }
        assertFalse("espresso_single" in espressoIds)
        assertTrue("espresso_double" in espressoIds)
        assertFalse("ristretto_double" in espressoIds)

        val coldIds = MachineFacts.drinksIn(Category.COLD, p).map { it.id }
        assertTrue("filter_over_ice" in coldIds)
        assertFalse("filter_cold_brew" in coldIds)
        assertFalse("cold_pressed_double" in coldIds)
        assertEquals("espresso_double", MachineFacts.defaultDrink(p).id)
    }

    @Test fun premierEuVsUsDifferences() {
        val eu = MachineProfile(MachineModel.ES601, MachineRegion.EU_UK)
        assertTrue(eu.hasSingleBasket)
        assertTrue(eu.hasHotWater)
        assertTrue(eu.hasColdBrew)
        assertFalse(eu.hasIntegratedTamper)
        assertEquals(50.0, eu.mainsHz, 0.01)
        assertEquals(235, eu.jugMaxMl)

        val us = MachineProfile(MachineModel.ES601, MachineRegion.US_CA)
        assertFalse(us.hasSingleBasket)
        assertFalse(us.hasHotWater)
        assertEquals(60.0, us.mainsHz, 0.01)
        assertTrue(us.useOz)

        val usWithSingle = us.copy(singleBasketOverride = true)
        assertTrue(usWithSingle.hasSingleBasket)
    }

    @Test fun proSupportsLeverTamperRistrettoLungoExtraThickAndXlJug() {
        val pro = MachineProfile(MachineModel.ES701, MachineRegion.US_CA)
        assertTrue(pro.hasSingleBasket)
        assertTrue(pro.hasHotWater)
        assertTrue(pro.hasIntegratedTamper)
        assertTrue(pro.hasRistrettoLungo)
        assertTrue(Froth.EXTRA_THICK in pro.frothPresets)
        assertEquals(355, pro.jugMaxMl)
        assertEquals(60.0, pro.mainsHz, 0.01)

        val espressoIds = MachineFacts.drinksIn(Category.ESPRESSO, pro).map { it.id }
        assertTrue("ristretto_double" in espressoIds)
        assertTrue("lungo_double" in espressoIds)
    }

    @Test fun appPrefsDefaultsAndParsing() {
        val empty = emptyMap<String, String>()
        assertFalse(AppPrefs.audioProbeSaveOn(empty))
        assertTrue(AppPrefs.audioPumpOn(empty))
        assertTrue(AppPrefs.shelfOn(empty))
        assertEquals(10, AppPrefs.shelfMinutes(empty))

        val parsed = AppPrefs.profile(mapOf(AppPrefs.MODEL to "es701", AppPrefs.REGION to "us"))
        assertEquals(MachineModel.ES701, parsed.model)
        assertEquals(MachineRegion.US_CA, parsed.region)
    }

    @Test fun miniManualWandKeepsHotMilkRecipesAnd60GrindScale() {
        val us = MachineProfile(MachineModel.ES301, MachineRegion.US_CA)
        assertTrue(us.isMini)
        assertEquals("ES301", us.code)
        assertEquals(60, us.grindMax)
        assertEquals(2, us.grindNudgeClicks)
        assertEquals(FrothMode.MANUAL, us.frothMode)
        assertTrue(us.frothPresets.isEmpty())
        assertEquals(setOf(Froth.STEAMED, Froth.THIN, Froth.THICK), us.frothChoices)
        assertFalse(us.hasSingleBasket)
        assertFalse(us.hasQuadBasket)
        assertFalse(us.hasColdBrew)
        assertFalse(us.hasColdPressed)
        assertFalse(us.hasHotWater)
        assertFalse(us.hasAmericano)
        assertTrue(us.hasTempButton)
        assertEquals("_h06", us.frothTempCode)
        assertEquals("_h07", us.hardnessCode)
        assertTrue(us.hasLuxeBasket)
        assertEquals(listOf("S", "S+", "M", "M+"), us.filterSizes)

        val recipes = MachineFacts.drinksIn(Category.RECIPES, us).map { it.id }
        assertTrue("recipe_cappuccino" in recipes)
        assertTrue("recipe_latte" in recipes)
        assertTrue("recipe_flat_white" in recipes)
        assertFalse("recipe_cold_brew_foam" in recipes)

        val community = MachineFacts.drinksIn(Category.COMMUNITY, us).map { it.id }
        assertTrue("cr_cortado" in community)
        assertFalse("cr_sweet_cream" in community)
        assertFalse("cr_london_fog" in community)

        val milk = MachineFacts.drinksIn(Category.MILK, us).map { it.id }
        assertTrue("froth_thin" in milk)
        assertFalse("froth_cold" in milk)
        assertFalse("froth_extra_thick" in milk)

        val espresso = MachineFacts.drinksIn(Category.ESPRESSO, us).map { it.id }
        assertTrue("espresso_double" in espresso)
        assertFalse("espresso_single" in espresso)
        assertFalse("espresso_quad" in espresso)
        assertFalse("americano_double" in espresso)

        val cold = MachineFacts.drinksIn(Category.COLD, us).map { it.id }
        assertTrue("filter_over_ice" in cold)
        assertFalse("cold_pressed_double" in cold)
        assertFalse("filter_cold_brew" in cold)
    }

    /** ES301UK guide: double basket only, coffee 175 / 235 ml in it, no hot water, no americano. */
    @Test fun miniEuHasOnlyTheDoubleBasket() {
        val eu = MachineProfile(MachineModel.ES301, MachineRegion.EU_UK)
        assertFalse(eu.hasSingleBasket)
        assertFalse(eu.hasLuxeBasket)
        assertFalse(eu.hasHotWater)
        assertEquals(listOf("S", "S+"), eu.filterSizes)
        assertEquals(listOf(175, 235), eu.filterSizes.map { MachineFacts.FILTER_SIZES_ML.getValue(it) })
        val all = MachineFacts.DRINKS + CommunityAdvice.RECIPES
        val ids = all.filter { eu.supports(it) }.map { it.id }
        assertTrue("espresso_double" in ids)
        assertTrue("filter_classic" in ids)
        assertFalse("espresso_single" in ids)
        assertFalse("americano_double" in ids)
        assertFalse("hot_water" in ids)
        assertEquals("espresso_double", MachineFacts.defaultDrink(eu).id)
    }

    /** Mini Plus: ES351 everywhere (no hot water), ES352 in the EU/UK with hot water; single basket only in the EU/UK. */
    @Test fun miniPlusAutoFrothAndHotWaterModel() {
        val us = MachineProfile(MachineModel.ES351, MachineRegion.US_CA)
        assertEquals("ES351", us.code)
        assertEquals(FrothMode.AUTO, us.frothMode)
        assertEquals(setOf(Froth.STEAMED, Froth.THIN, Froth.THICK), us.frothPresets)
        assertFalse(us.hasSingleBasket)
        assertTrue(us.hasLuxeBasket)
        assertFalse(us.hasAmericano)
        assertFalse(us.hasHotWater)
        assertTrue(us.copy(singleBasketOverride = true).hasSingleBasket)

        val eu = MachineProfile(MachineModel.ES351, MachineRegion.EU_UK)
        assertEquals("ES351", eu.code)
        assertEquals(50.0, eu.mainsHz, 0.01)
        assertTrue(eu.hasSingleBasket)
        assertFalse(eu.hasLuxeBasket)
        assertFalse(eu.hasHotWater)
        assertFalse(eu.hasAmericano)
        assertEquals(listOf("S", "S+"), eu.filterSizes)
        assertEquals(60, eu.grindMax)
        assertEquals("espresso_single", MachineFacts.defaultDrink(eu).id)
        assertEquals("espresso_double", MachineFacts.defaultDrink(us).id)

        val hw = MachineProfile(MachineModel.ES352, MachineRegion.EU_UK)
        assertEquals("ES352", hw.code)
        assertTrue(hw.hasHotWater)
        assertTrue(hw.hasSingleBasket)
        assertTrue(hw.promptDescription.contains("Mini Plus ES352"))
    }

    @Test fun miniMenuCodesAreRewritten() {
        val mini = MachineProfile(MachineModel.ES352, MachineRegion.EU_UK)
        assertEquals("Temperature · TEMP", mini.codes("Temperature · _h06"))
        assertEquals("Froth temp: _h06.", mini.codes("Froth temp: _h07."))
        val full = MachineProfile(MachineModel.ES601, MachineRegion.EU_UK)
        assertEquals("Temperature · _h06", full.codes("Temperature · _h06"))
    }

    @Test fun noRecipeRequiresExtraThickFroth() {
        val allRecipes = MachineFacts.DRINKS.filter { it.kind == DrinkKind.RECIPE } + CommunityAdvice.RECIPES
        assertTrue(allRecipes.none { it.froth == Froth.EXTRA_THICK })
    }
}
