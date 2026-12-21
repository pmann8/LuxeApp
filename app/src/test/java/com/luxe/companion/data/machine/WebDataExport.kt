package com.luxe.companion.data.machine

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.luxe.companion.data.Ingredient
import com.luxe.companion.data.MenuKind
import com.luxe.companion.data.Pantry
import com.luxe.companion.data.RecipeSource
import com.luxe.companion.data.Shelf
import com.luxe.companion.data.Support
import com.luxe.companion.guide.GuidePhotos
import com.luxe.companion.ui.components.recipeGlass
import com.luxe.companion.ui.screens.pourMap
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * The web app (web/) reads the machine's drinks from web/src/gen/machine.json, written from MachineFacts,
 * CommunityAdvice and MachineProfile so the phone app and the website never disagree.
 * This test fails when the JSON is out of date; `./gradlew testDebugUnitTest -Pwebdata` rewrites it.
 * Names are string resource names: the web copies strings.xml itself (web/scripts/strings.mjs).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class WebDataExport {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private fun key(res: Int?) = res?.let { ctx.resources.getResourceEntryName(it) }
    private fun r3(f: Float) = Math.round(f * 1000.0) / 1000.0

    private fun drink(d: Drink) = JSONObject().apply {
        put("id", d.id)
        put("name", key(d.nameRes))
        put("category", d.category.name.lowercase())
        put("kind", d.kind.name.lowercase())
        d.basket?.let { put("basket", it.name.lowercase()) }
        d.doseG?.let { put("doseG", it) }
        if (d.outputMl.isNotEmpty()) put("outputMl", JSONObject().apply { d.outputMl.forEach { (s, ml) -> put(s.dots.toString(), ml) } })
        put("defaultStrength", d.defaultStrength.dots)
        put("tempControl", d.tempControl)
        d.froth?.let { put("froth", it.name.lowercase()) }
        d.recipe?.let { r ->
            put("recipe", JSONObject().apply {
                put("base", r.base); r.milkMl?.let { put("milkMl", it) }; put("froth", r.froth.name.lowercase())
                r.creamMl?.let { put("creamMl", it) }
            })
        }
        d.community?.let { c ->
            put("community", JSONObject().apply {
                c.base?.let { put("base", it) }; c.milkMl?.let { put("milkMl", it) }
                key(c.tagRes)?.let { put("tag", it) }; key(c.sourceRes)?.let { put("source", it) }; c.url?.let { put("url", it) }
            })
        }
        // The Menu (Pantry): its kind, where it comes from, and what it needs (each need: any of these ingredients).
        if (d.category == Category.RECIPES || d.category == Category.COMMUNITY) {
            put("menuKind", Pantry.kind(d).name.lowercase())
            put("source", Pantry.source(d).name.lowercase())
            put("needs", JSONArray(Pantry.needs(d).map { n -> JSONArray(n.alts.map { it.id }) }))
            // Parity check for the web's own glass and step code (glass.tsx, POURS in brew.tsx): layer count and the
            // step that pours each layer, from Vetrina.recipeGlass and RecipeScreen.pourMap.
            put("glassLayers", recipeGlass(d.id).layers.size)
            pourMap(d.id)?.let { put("pours", JSONArray(it)) }
        }
    }

    private fun json(): String {
        val all = MachineFacts.DRINKS + CommunityAdvice.RECIPES
        val profiles = JSONObject()
        for (m in MachineModel.entries) for (r in MachineRegion.entries) {
            val p = MachineProfile(model = m, region = r)
            profiles.put("${m.id}-${r.id}", JSONObject().apply {
                put("code", p.code)
                put("isMini", p.isMini)
                put("grindMax", p.grindMax)
                put("grindDefault", p.grindDefault)
                put("grindNudgeClicks", p.grindNudgeClicks)
                put("drinks", JSONArray(all.filter { p.supports(it) }.map { it.id }))
                put("singleBasket", p.hasSingleBasket)
                put("quadBasket", p.hasQuadBasket)
                put("luxeBasket", p.hasLuxeBasket)
                put("hasAmericano", p.hasAmericano)
                put("hasTempButton", p.hasTempButton)
                put("hasMilkTempSetting", p.hasMilkTempSetting)
                put("frothTempCode", p.frothTempCode)
                put("hardnessCode", p.hardnessCode)
                put("integratedTamper", p.hasIntegratedTamper)
                put("jugMinMl", p.jugMinMl)
                put("jugMaxMl", p.jugMaxMl)
                put("mainsHz", p.mainsHz)
                put("frothMode", p.frothMode.name.lowercase())
                put("froths", JSONArray(Froth.entries.filter { it in p.frothPresets }.map { it.name.lowercase() }))
                put("frothChoices", JSONArray(Froth.entries.filter { it in p.frothChoices }.map { it.name.lowercase() }))
                put("filterSizes", JSONArray(p.filterSizes))
            })
        }
        val models = JSONArray(MachineModel.entries.map {
            JSONObject().put("id", it.id).put("code", it.code).put("promptName", it.promptName).put("isMini", it.isMini)
                .put("name", key(it.nameRes)).put("short", key(it.shortRes))
                .put("summary", key(it.summaryRes))
        })
        return JSONObject().apply {
            put("grind", JSONObject().put("finest", MachineFacts.GRIND_FINEST).put("coarsest", MachineFacts.GRIND_COARSEST))
            put("supportUrl", Support.URL)
            put("beanFreshDays", MachineFacts.BEAN_FRESH_DAYS)
            put("espressoRatio", JSONObject().apply { MachineFacts.ESPRESSO_RATIO.forEach { (s, r) -> put(s.dots.toString(), r) } })
            put("brewTempDefault", MachineFacts.BREW_TEMP_DEFAULT.name)
            put("filterSizesMl", JSONObject().apply { MachineFacts.FILTER_SIZES_ML.forEach { (k, v) -> put(k, v) } })
            put("hotWaterMl", MachineFacts.HOT_WATER_ML)
            put("community", JSONObject().put("shotMinS", CommunityAdvice.SHOT_MIN_S).put("shotMaxS", CommunityAdvice.SHOT_MAX_S))
            put("baskets", JSONObject().apply { Basket.entries.forEach { put(it.name.lowercase(), JSONObject().put("name", key(it.nameRes)).put("short", key(it.shortRes))) } })
            put("froths", JSONObject().apply { Froth.entries.forEach { put(it.name.lowercase(), key(it.nameRes)) } })
            put("categories", JSONObject().apply { Category.entries.forEach { put(it.name.lowercase(), key(it.nameRes)) } })
            put("models", models)
            put("ingredients", JSONArray(Ingredient.entries.map {
                JSONObject().put("id", it.id).put("name", key(it.nameRes)).put("shelf", it.shelf.name.lowercase()).put("default", it.default)
            }))
            put("shelves", JSONObject().apply { Shelf.entries.forEach { put(it.name.lowercase(), key(it.nameRes)) } })
            put("menuKinds", JSONObject().apply { MenuKind.entries.forEach { put(it.name.lowercase(), key(it.nameRes)) } })
            put("myBases", JSONArray(MyDrinks.BASES))
            put("extras", JSONArray(ExtraKind.entries.map {
                JSONObject().put("k", it.name).put("name", key(it.nameRes)).put("tsp", it.defaultTsp).put("inCup", it.inCup).put("onTop", it.onTop)
            }))
            put("sources", JSONObject().apply { RecipeSource.entries.forEach { put(it.name.lowercase(), key(it.nameRes)) } })
            put("drinks", JSONArray(all.map { drink(it) }))
            put("profiles", profiles)
            // Ninja's photos per machine (hotlinked from Ninja's image server by the web, never copied) and the control each
            // brew step (1 basket … 6 brew) points at.
            put("guidePhotos", JSONObject().apply {
                MachineModel.entries.forEach { m ->
                    put(m.id, JSONObject().apply {
                        put("photos", JSONObject().apply { GuidePhotos.photos(m).forEach { put(it.name, it.url) } })
                        put("spots", JSONObject().apply {
                            (1..6).forEach { step ->
                                GuidePhotos.brewSpot(m, step)?.let { p ->
                                    put(step.toString(), JSONObject().put("photo", p.photo).put("fx", r3(p.fx)).put("fy", r3(p.fy)).put("r", r3(p.r))
                                        .put("win", r3(p.win)).put("motion", p.motion.name.lowercase()).put("label", key(p.label)))
                                }
                            }
                        })
                    })
                }
            })
        }.toString(1) + "\n"
    }

    @Test fun webDataIsCurrent() {
        val file = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "web/src/gen/machine.json") }.firstOrNull { it.parentFile.isDirectory } ?: return
        val fresh = json()
        if (System.getProperty("luxe.webdata") != null) {
            file.writeText(fresh)
            return
        }
        assertEquals("web/src/gen/machine.json is out of date: run ./gradlew testDebugUnitTest -Pwebdata", fresh, file.readText())
    }
}
