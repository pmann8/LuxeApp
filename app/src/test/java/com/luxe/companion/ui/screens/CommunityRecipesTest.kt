package com.luxe.companion.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.luxe.companion.data.Pantry
import com.luxe.companion.data.machine.Category
import com.luxe.companion.data.machine.CommunityAdvice
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.MachineModel
import com.luxe.companion.data.machine.MachineProfile
import com.luxe.companion.data.machine.MachineRegion
import com.luxe.companion.ui.components.recipeGlass
import com.luxe.companion.ui.theme.LocalMachineProfile
import com.luxe.companion.ui.theme.LuxeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Every community recipe has its own glass, a pour step per layer inside its steps, and shows only where it can be made. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class CommunityRecipesTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val second = listOf(
        "cr_cookie_butter", "cr_white_mocha", "cr_pistachio_latte", "cr_dirty_matcha", "cr_proffee", "cr_espresso_martini",
        "cr_maple_latte", "cr_cheesecake_foam", "cr_vietnamese_iced", "cr_salted_caramel_cold", "cr_pumpkin_cream",
        "cr_vanilla_sweet_cold_brew", "cr_lavender_oat", "cr_cinnamon_dolce", "cr_iced_mocha", "cr_flat_white_cafe", "cr_irish_cream",
    )

    @Test fun secondBatchIsThere() {
        val ids = CommunityAdvice.RECIPES.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        second.forEach { assertTrue(it, it in ids) }
        assertTrue(ids.size >= 36)
    }

    @Test fun glassesAndPoursMatchTheSteps() {
        val flatWhite = recipeGlass("recipe_flat_white")
        val counts = mutableMapOf<String, Int>()
        rule.setContent {
            LuxeTheme(false) {
                CompositionLocalProvider(LocalMachineProfile provides MachineProfile()) {
                    CommunityAdvice.RECIPES.forEach { counts[it.id] = recipeStepCount(it) }
                }
            }
        }
        rule.waitForIdle()
        for (d in CommunityAdvice.RECIPES) {
            val n = counts.getValue(d.id)
            assertTrue("${d.id}: $n steps", n >= 3)
            val glass = recipeGlass(d.id)
            assertFalse("${d.id} has no glass of its own", glass.layers.size == flatWhite.layers.size && glass.vessel == flatWhite.vessel && glass.h == flatWhite.h)
            val pours = pourMap(d.id) ?: error("${d.id} has no pour map")
            assertEquals(d.id, glass.layers.size, pours.size)
            assertTrue("${d.id}: pours $pours beyond $n steps", pours.all { it in 0 until n })
            assertTrue("${d.id}: no ingredients listed", Pantry.needs(d).isNotEmpty() || d.id == "cr_ice_cubes")
        }
    }

    @Test fun capabilityFiltering() {
        fun community(m: MachineModel, r: MachineRegion = MachineRegion.EU_UK) =
            MachineFacts.drinksIn(Category.COMMUNITY, MachineProfile(m, r)).map { it.id }
        val es601 = community(MachineModel.ES601)
        second.forEach { assertTrue(it, it in es601) }
        second.forEach { assertTrue(it, it in community(MachineModel.ES701)) }
        // Cold Brew only on the ES601/701; the ES501 has Over Ice but no cold foam, so the caramel foam goes too.
        val es501 = community(MachineModel.ES501)
        listOf("cr_vietnamese_iced", "cr_pumpkin_cream", "cr_vanilla_sweet_cold_brew", "cr_salted_caramel_cold", "cr_cheesecake_foam")
            .forEach { assertFalse(it, it in es501) }
        listOf("cr_iced_mocha", "cr_cookie_butter", "cr_espresso_martini").forEach { assertTrue(it, it in es501) }
        val mini = community(MachineModel.ES301)
        listOf("cr_vietnamese_iced", "cr_pumpkin_cream", "cr_vanilla_sweet_cold_brew").forEach { assertFalse(it, it in mini) }
    }
}
