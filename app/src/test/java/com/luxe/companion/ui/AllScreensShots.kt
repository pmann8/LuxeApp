package com.luxe.companion.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.luxe.companion.BrewSetup
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.GemState
import com.luxe.companion.gemini.Cause
import com.luxe.companion.gemini.Change
import com.luxe.companion.gemini.Lever
import com.luxe.companion.gemini.ShotReading
import com.luxe.companion.gemini.Tip
import com.luxe.companion.TimerPhase
import com.luxe.companion.data.db.BeanEntity
import com.luxe.companion.data.db.LuxeDatabase
import com.luxe.companion.data.db.PuckEntity
import com.luxe.companion.data.db.SettingEntity
import com.luxe.companion.data.db.ShotEntity
import com.luxe.companion.data.machine.BrewTemp
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.Strength
import com.luxe.companion.ui.components.GuestRail
import com.luxe.companion.ui.components.NavRail
import com.luxe.companion.ui.components.Section
import com.luxe.companion.ui.components.luxeBackground
import com.luxe.companion.ui.screens.BeansScreen
import com.luxe.companion.ui.screens.BrewScreen
import com.luxe.companion.ui.screens.CareScreen
import com.luxe.companion.ui.screens.CoachScreen
import com.luxe.companion.ui.screens.LogScreen
import com.luxe.companion.ui.screens.MainScreen
import com.luxe.companion.ui.screens.MyDrinkScreen
import com.luxe.companion.ui.screens.MyPage
import com.luxe.companion.ui.screens.PuckScreen
import com.luxe.companion.ui.screens.RecipeScreen
import com.luxe.companion.ui.screens.SetupScreen
import com.luxe.companion.ui.screens.ShelfScreen
import com.luxe.companion.ui.screens.TimerScreen
import com.luxe.companion.ui.theme.DarkSteel
import com.luxe.companion.ui.theme.LuxeTheme
import com.luxe.companion.ui.theme.NordicLight
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/** The community recipes added on 2026-12-11 and 2026-12-21, rendered at their third step (the glass part filled). */
private val NEW_RECIPES = listOf(
    "cr_cortado", "cr_marocchino", "cr_mocha", "cr_honey_cinnamon", "cr_caramel_macchiato", "cr_affogato", "cr_shakerato",
    "cr_freddo_cappuccino", "cr_spanish_latte", "cr_oatmeal_cookie", "cr_espresso_tonic", "cr_dirty_chai", "cr_london_fog",
    "cr_cookie_butter", "cr_white_mocha", "cr_pistachio_latte", "cr_dirty_matcha", "cr_proffee", "cr_espresso_martini",
    "cr_maple_latte", "cr_cheesecake_foam", "cr_vietnamese_iced", "cr_salted_caramel_cold", "cr_pumpkin_cream",
    "cr_vanilla_sweet_cold_brew", "cr_lavender_oat", "cr_cinnamon_dolce", "cr_iced_mocha", "cr_flat_white_cafe", "cr_irish_cream",
).map { "rc_$it" }

/**
 * Every screen inside the app's chrome (rail + paddings) with a lived-in database: two beans, a week of
 * shots, a puck. For design reviews. Only with -Pshots → app/build/shots/all_<screen>_<theme>.png.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29], qualifiers = "w829dp-h393dp-land-xhdpi")
class AllScreensShots {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val out = System.getProperty("luxe.shots")?.let { File(it) }

    @Test fun everyScreen() {
        assumeTrue(out != null)
        out!!.mkdirs()
        val app = ApplicationProvider.getApplicationContext<Application>()
        val photo = File(app.filesDir, "puck_all.jpg")
        Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888).also { b ->
            val cv = Canvas(b)
            cv.drawColor(Color.rgb(60, 60, 62))
            cv.drawCircle(200f, 200f, 170f, Paint().apply { color = Color.rgb(74, 52, 38) })
            photo.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }
        val dao = LuxeDatabase.get(app).dao()
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        val shotId = runBlocking {
            val other = dao.insertBean(BeanEntity(name = "Lavazza Tierra", roastEpochDay = LocalDate.now().minusDays(60).toEpochDay(), active = false))
            val bean = dao.insertBean(BeanEntity(name = "Mokador 100% Arabica", roastEpochDay = LocalDate.now().minusDays(24).toEpochDay(), active = true))
            // What the bags say (BeanMeta): one with a roaster + roast level + notes, one with only a roast level.
            dao.put(SettingEntity(com.luxe.companion.data.BeanMeta.key(bean), com.luxe.companion.data.BeanMeta(roaster = "Mokador", roastLevel = com.luxe.companion.data.RoastLevel.MEDIUM, origin = "Blend", notes = "Cocoa, hazelnut").toJson()))
            dao.put(SettingEntity(com.luxe.companion.data.BeanMeta.key(other), com.luxe.companion.data.BeanMeta(roaster = "Lavazza", roastLevel = com.luxe.companion.data.RoastLevel.DARK).toJson()))
            val tastes = listOf("sour", "sour", "balanced", "bitter", "balanced", "balanced", null)
            var last = 0L
            tastes.forEachIndexed { i, t ->
                last = dao.insertShot(
                    ShotEntity(
                        atMillis = now - (tastes.size - i) * day / 2, drinkId = if (i % 3 == 2) "espresso_double" else "espresso_single",
                        beanId = bean, grindUsed = 14 - i / 2, grindRec = 12, strengthDots = 2, brewTemp = "M",
                        seconds = 33.0 + i * 1.7, firstDripSeconds = 13.5, yieldMl = 26.0 + i, taste = t, mainStartS = 10.4,
                    ),
                )
            }
            dao.insertPuck(
                PuckEntity(
                    atMillis = now, shotId = last, stage = "after", path = photo.path,
                    verdict = "Compact puck", checks = "+Dry surface\n!Dirty rim at 3 o'clock", source = "gemini", issue = "ok",
                ),
            )
            listOf("espresso_single" to (13 to 12), "espresso_double" to (11 to 10), "americano_single" to (null to 14)).forEach { (d, g) ->
                g.first?.let { dao.put(SettingEntity("grind.mine.$bean.$d", it.toString())) }
                dao.put(SettingEntity("grind.rec.$bean.$d", g.second.toString()))
            }
            val today = LocalDate.now().toEpochDay()
            dao.put(SettingEntity("care.filter", (today - 40).toString()))
            dao.put(SettingEntity("care.clean", (today - 12).toString()))
            dao.put(SettingEntity("care.hd", "3"))
            // A kitchen: oat milk and a few sauces in, vanilla syrup not (the Menu's unlock line names it).
            listOf("oat", "caramel", "chocolate", "honey", "cinnamon", "cocoa", "cream", "tonic").forEach { dao.put(SettingEntity("inv.$it", "1")) }
            dao.put(SettingEntity("inv.oat.note", "Oatly Barista"))
            dao.put(SettingEntity("inv.chocolate.note", "Lindt 70%"))
            // Finished recipe / froth guides for Home's usual five.
            var made: String? = null
            listOf("recipe_cappuccino" to 3, "cr_cortado" to 2, "froth_thick" to 1).forEach { (id, n) ->
                repeat(n) { k -> made = com.luxe.companion.data.Usual.addMade(made, id, now - (k + 1) * day / 3) }
            }
            dao.put(SettingEntity(com.luxe.companion.data.Usual.MADE_KEY, made!!))
            last
        }
        System.getenv("LUXE_PHOTOS")?.let { src ->
            File(src).listFiles()?.forEach { f ->
                val model = f.name.substringBefore('_')
                File(app.filesDir, "photos/$model").apply { mkdirs() }.let { f.copyTo(File(it, f.name), overwrite = true) }
            }
        }
        val vm = LuxeViewModel(app)
        val single = MachineFacts.drink("espresso_single")!!
        var screen by mutableStateOf("main")
        var light by mutableStateOf(false)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            // Mini renders: "m301eu_care" is the care screen on an ES301 set to EU/UK (m351us_, m352eu_ …).
            val mini = Regex("^m(301|351|352)(eu|us)_").find(screen)
            val base = if (mini != null) screen.substring(mini.value.length) else screen
            // Mic granted, as on a set-up dock: no "Enable microphone" prompts in the renders.
            androidx.compose.runtime.CompositionLocalProvider(
                com.luxe.companion.ui.theme.LocalMicGranted provides true,
                com.luxe.companion.ui.theme.LocalMachineProfile provides com.luxe.companion.data.machine.MachineProfile(
                    when {
                        mini != null -> com.luxe.companion.data.machine.MachineModel.of("es" + mini.groupValues[1])
                        screen.endsWith("_es701") -> com.luxe.companion.data.machine.MachineModel.ES701
                        screen.endsWith("_es501") -> com.luxe.companion.data.machine.MachineModel.ES501
                        else -> com.luxe.companion.data.machine.MachineModel.ES601
                    },
                    if (mini?.groupValues?.get(2) == "us") com.luxe.companion.data.machine.MachineRegion.US_CA else com.luxe.companion.data.machine.MachineRegion.EU_UK,
                ),
            ) {
            LuxeTheme(light) {
                val c = if (light) NordicLight else DarkSteel
                Box(Modifier.size(829.dp, 393.dp).luxeBackground(c)) {
                    if (screen == "shelf") ShelfScreen(vm)
                    else Row {
                        val section = when (base) {
                            "beans", "beans_bag", "beans_new", "beans_edit", "beans_scan", "beans_nokey" -> Section.BEANS
                            "log", "coach_ask", "coach", "coach_gem_stream", "coach_gem_agree", "coach_gem_differ", "coach_gem_fail", "coach_bitter", "coach_bitter_differ", "coach_details" -> Section.LOG
                            "care", "care_filter", "care_clean", "care_menu" -> Section.CARE
                            else -> Section.DRINKS
                        }
                        val editor = screen in MY_EDITOR || screen == "guest_home" || screen == "guest_pin"
                        if (screen.startsWith("guest_") && !editor) GuestRail({}, {})
                        else if (!editor) NavRail(section, emptyMap()) {}
                        Box(Modifier.weight(1f).fillMaxHeight().padding(start = if (editor) 34.dp else 10.dp, top = 16.dp, end = 20.dp, bottom = 16.dp)) {
                            androidx.compose.runtime.key(screen) {
                                when (base) {
                                    "main", "main_es701" -> MainScreen(vm, {}, {}, {})
                                    "guest_home" -> com.luxe.companion.ui.screens.GuestScreen(vm) {}
                                    "guest_pin" -> com.luxe.companion.ui.screens.GuestScreen(vm, startPin = true) {}
                                    "guest_brew" -> BrewScreen(vm, single, {}, {})
                                    "guest_recipe" -> RecipeScreen(vm, MachineFacts.drink("recipe_cappuccino")!!, {}, {}, startStep = 1)
                                    "home_iced" -> MainScreen(vm, {}, {}, {}, startCategory = com.luxe.companion.data.machine.Category.COLD)
                                    "mine_new" -> MyDrinkScreen(vm, null, {}, {}, {})
                                    "mine_edit" -> MyDrinkScreen(vm, null, {}, {}, {}, start = MY_LATTE)
                                    "mine_coffee" -> MyDrinkScreen(vm, null, {}, {}, {}, start = MY_LATTE, startPage = MyPage.COFFEE)
                                    "mine_milk" -> MyDrinkScreen(vm, null, {}, {}, {}, start = MY_LATTE, startPage = MyPage.MILK)
                                    "mine_glass" -> MyDrinkScreen(vm, null, {}, {}, {}, start = MY_ICED, startPage = MyPage.GLASS)
                                    "mine_top" -> MyDrinkScreen(vm, null, {}, {}, {}, start = MY_ICED, startPage = MyPage.TOP)
                                    "mine_top_cream" -> MyDrinkScreen(vm, null, {}, {}, {}, start = MY_ICED.copy(top = listOf(com.luxe.companion.data.machine.Extra(com.luxe.companion.data.machine.ExtraKind.WHIPPED_CREAM), com.luxe.companion.data.machine.Extra(com.luxe.companion.data.machine.ExtraKind.CARAMEL_DRIZZLE))), startPage = MyPage.TOP)
                                    "mine_milk_cold" -> MyDrinkScreen(vm, null, {}, {}, {}, start = MY_LATTE.copy(froth = null, top = listOf(com.luxe.companion.data.machine.Extra(com.luxe.companion.data.machine.ExtraKind.CHOCOLATE_SHAVINGS))), startPage = MyPage.MILK)
                                    "mine_name" -> MyDrinkScreen(vm, null, {}, {}, {}, start = MY_ICED.copy(name = ""), startPage = MyPage.NAME)
                                    "mine_recipe" -> RecipeScreen(vm, com.luxe.companion.data.machine.MyDrinks.toDrink(MY_LATTE), {}, {}, onEdit = {})
                                    "mine_recipe_froth" -> RecipeScreen(vm, com.luxe.companion.data.machine.MyDrinks.toDrink(MY_LATTE), {}, {}, startStep = 4, onEdit = {})
                                    "mine_iced" -> RecipeScreen(vm, com.luxe.companion.data.machine.MyDrinks.toDrink(MY_ICED), {}, {}, startStep = 1, onEdit = {})
                                    "brew" -> BrewScreen(vm, single, {}, {})
                                    "brew_grind" -> BrewScreen(vm, single, {}, {}, startStep = 2)
                                    "brew_grind_video" -> BrewScreen(vm, single, {}, {}, startStep = 2, startPlaying = true)
                                    "brew_tamp_video" -> BrewScreen(vm, single, {}, {}, startStep = 3, startPlaying = true)
                                    "brew_select" -> BrewScreen(vm, single, {}, {}, startStep = 5)
                                    // Ninja's photos in place of a clip (copied in from LUXE_PHOTOS when set).
                                    "brew_basket_photo", "brew_basket_photo_es701" -> BrewScreen(vm, single, {}, {}, startStep = 1)
                                    "brew_grind_photo", "brew_grind_photo_es701" -> BrewScreen(vm, single, {}, {}, startStep = 2, startPlaying = true)
                                    "brew_tamp_photo", "brew_tamp_photo_es701" -> BrewScreen(vm, single, {}, {}, startStep = 3)
                                    "brew_lock_photo", "brew_lock_photo_es701", "brew_lock_photo_es501" -> BrewScreen(vm, single, {}, {}, startStep = 4)
                                    "brew_select_photo", "brew_select_photo_es701", "brew_select_photo_es501" -> BrewScreen(vm, single, {}, {}, startStep = 5)
                                    "brew_pour_photo" -> BrewScreen(vm, single, {}, {}, startStep = 6)
                                    "brew_pour" -> BrewScreen(vm, single, {}, {}, startStep = 6)
                                    "timer", "timer_done" -> vm.setup?.let { TimerScreen(vm, it, {}, {}) }
                                    "brew_recipe" -> BrewScreen(vm, MachineFacts.drink("espresso_double")!!, {}, {}, startStep = 2, onRecipe = {})
                                    "timer_recipe" -> vm.setup?.let { TimerScreen(vm, it, {}, {}, onRecipe = {}) }
                                    "beans" -> BeansScreen(vm) {}
                                    "beans_bag" -> BeansScreen(vm, startIn = "bag") {}
                                    "beans_new" -> BeansScreen(vm, startIn = "new") {}
                                    "beans_edit" -> BeansScreen(vm, startIn = "edit") {}
                                    // The bag scanned: label read (fields filled) / no Gemini key (photo only).
                                    "beans_scan", "beans_nokey" -> {
                                        // After the previous editor's dispose (which clears the scan).
                                        androidx.compose.runtime.LaunchedEffect(base) {
                                            vm.bagScan.value = if (base == "beans_scan") LuxeViewModel.BagScanUi(
                                                thumb = photo, seq = 1,
                                                scan = com.luxe.companion.data.BagScan(
                                                    name = "Kiambu AA", roaster = "Torrefazione Rubra", origin = "Kenya",
                                                    roastLevel = com.luxe.companion.data.RoastLevel.LIGHT,
                                                    roastDate = LocalDate.now().minusDays(9), notes = "Blackcurrant, grapefruit",
                                                ),
                                            ) else LuxeViewModel.BagScanUi(thumb = photo, noKey = true, seq = 1)
                                        }
                                        BeansScreen(vm, startIn = "new") {}
                                    }
                                    "log" -> LogScreen(vm) {}
                                    "coach_ask" -> CoachScreen(vm, shotId, {}, {}, onPuck = {})
                                    "coach" -> CoachScreen(vm, shotId - 1, {}, {}, onPuck = {})
                                    "coach_gem_stream", "coach_gem_agree", "coach_gem_differ", "coach_gem_fail" -> CoachScreen(vm, shotId - 1, {}, {}, onPuck = {})
                                    "coach_bitter", "coach_bitter_differ" -> CoachScreen(vm, shotId - 3, {}, {}, onPuck = {})
                                    "coach_details" -> CoachScreen(vm, shotId - 3, {}, {}, startDetails = true, onPuck = {})
                                    "care" -> CareScreen(vm)
                                    "care_filter" -> CareScreen(vm, startHelp = "filter")
                                    "care_clean" -> CareScreen(vm, startHelp = "clean")
                                    "care_menu" -> CareScreen(vm, startHelp = "menu")
                                    "recipe" -> RecipeScreen(vm, MachineFacts.drink("recipe_flat_white")!!, {}, {})
                                    "menu" -> MainScreen(vm, {}, {}, {}, startMenu = true)
                                    "unlock" -> com.luxe.companion.ui.screens.UnlockScreen(vm, {}) {}
                                    "inventory" -> com.luxe.companion.ui.screens.InventoryScreen(vm, {}) {}
                                    in NEW_RECIPES -> RecipeScreen(vm, MachineFacts.drink(screen.removePrefix("rc_"))!!, {}, {}, startStep = 2)
                                    "community" -> RecipeScreen(vm, MachineFacts.drink("cr_matcha_cloud")!!, {}, {})
                                    "aulait" -> RecipeScreen(vm, MachineFacts.drink("recipe_cafe_au_lait")!!, {}, {})
                                    "aulait_fill" -> RecipeScreen(vm, MachineFacts.drink("recipe_cafe_au_lait")!!, {}, {}, startStep = 1)
                                    "brownsugar_fill" -> RecipeScreen(vm, MachineFacts.drink("cr_brown_sugar")!!, {}, {}, startStep = 2)
                                    "filter" -> RecipeScreen(vm, MachineFacts.drink("filter_classic")!!, {}, {})
                                    "froth" -> RecipeScreen(vm, MachineFacts.drink("froth_thin")!!, {}, {})
                                    "froth_go" -> RecipeScreen(vm, MachineFacts.drink("froth_thin")!!, {}, {}, startStep = 2)
                                    "recipe_froth" -> RecipeScreen(vm, MachineFacts.drink("recipe_cappuccino")!!, {}, {}, startStep = 3)
                                    "puck", "puck_cam", "puck_after", "puck_receiving", "puck_nokey" -> {
                                        // puck: the dock (no camera here); the others as on a phone with a camera and Wi-Fi.
                                        val phone = screen != "puck"
                                        com.luxe.companion.ui.screens.PreviewHooks.forceCamera = phone
                                        com.luxe.companion.ui.screens.PreviewHooks.fakeUrl = if (phone) "http://192.168.1.42:8765/p/3f9a1c0be27d45a8e1" else null
                                        com.luxe.companion.ui.screens.PreviewHooks.incoming = if (screen == "puck_receiving") "receiving" else null
                                        com.luxe.companion.ui.screens.PreviewHooks.hasKey = screen != "puck_nokey"
                                        PuckScreen(vm, afterShot = screen == "puck_after") {}
                                    }
                                    "setup" -> SetupScreen(emptyMap(), { _, _ -> }, {}, {}, startAt = 3)
                                    "setup_first" -> SetupScreen(emptyMap(), { _, _ -> }, {}, {}, startAt = 0)
                                }
                            }
                        }
                    }
                }
            }
            }
        }
        fun settle() {
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
            repeat(25) { Thread.sleep(60); rule.mainClock.advanceTimeByFrame() }
            rule.mainClock.advanceTimeBy(2500)
        }
        fun shoot(name: String) {
            settle()
            val view = rule.activity.window.decorView
            val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            rule.runOnUiThread { view.draw(Canvas(bmp)) }
            File(out, "all_${name}_${if (light) "light" else "dark"}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        val screens = listOf("main", "main_es701", "home_iced", "mine_new", "mine_edit", "mine_coffee", "mine_milk", "mine_glass", "mine_top", "mine_top_cream", "mine_milk_cold", "mine_name", "mine_recipe", "mine_recipe_froth", "mine_iced", "brew", "brew_basket_photo", "brew_basket_photo_es701", "brew_grind", "brew_grind_photo", "brew_grind_photo_es701", "brew_tamp_photo", "brew_tamp_photo_es701", "brew_grind_video", "brew_tamp_video", "brew_select", "brew_lock_photo", "brew_lock_photo_es701", "brew_lock_photo_es501", "brew_select_photo", "brew_select_photo_es701", "brew_select_photo_es501", "brew_pour_photo", "brew_pour", "timer", "timer_done", "beans", "beans_bag", "beans_new", "beans_edit", "beans_scan", "beans_nokey", "log", "coach_ask", "coach", "coach_gem_stream", "coach_gem_agree", "coach_gem_differ", "coach_gem_fail", "coach_bitter", "coach_bitter_differ", "coach_details", "care", "care_filter", "care_clean", "care_menu", "recipe", "community", "menu", "unlock", "inventory", "aulait", "aulait_fill", "brownsugar_fill", "filter", "froth", "froth_go", "recipe_froth", "puck", "puck_cam", "puck_after", "puck_receiving", "puck_nokey", "brew_recipe", "timer_recipe") + NEW_RECIPES + listOf("setup", "setup_first", "shelf") + MINI + listOf("guest_home", "guest_pin", "guest_brew", "guest_recipe")
        val only = System.getProperty("luxe.screens")?.split(",")?.map { it.trim() }
        for (l in listOf(false, true)) {
            light = l
            for (s in screens) {
                if (s == "timer") rule.runOnUiThread { vm.startTimerFor(BrewSetup(single, 13, 12, Strength.TWO, BrewTemp.M)) }
                if (s == "timer_done") rule.runOnUiThread { fakeDone(vm) }
                // Inside a recipe: the cappuccino's espresso, its guide (from grinding) and its timer.
                if (s == "brew_recipe") rule.runOnUiThread { vm.recipeFor = MachineFacts.drink("recipe_cappuccino") }
                if (s == "timer_recipe") rule.runOnUiThread {
                    vm.startTimerFor(BrewSetup(MachineFacts.drink("espresso_double")!!, 12, 12, Strength.TWO, BrewTemp.M))
                    fakeDone(vm)
                }
                if (s == "setup") rule.runOnUiThread { vm.recipeFor = null }
                // Gemini's reading of the coach's shot, in its four states (no network here).
                val reading = ShotReading(
                    agrees = true, reading = "Balanced at 13. Time is in the window and yield is your usual, so change nothing.",
                    causes = listOf(Cause("30.6 s · in the window", false), Cause("yield 31 g", false)),
                    tip = Tip("Warm the cup first. The first sip stays sweeter.", community = false),
                )
                vm.gemPreview = when (s) {
                    "coach_gem_stream" -> GemState.Reading(ShotReading(agrees = true, reading = reading.reading))
                    "coach_gem_agree" -> GemState.Done(reading)
                    "coach_gem_differ" -> GemState.Done(
                        reading.copy(
                            agrees = false, change = Change(Lever.TEMP, "HI"), tip = null,
                            reading = "Balanced but a bit flat for an arabica. More heat brings out aroma without a longer shot.",
                        ),
                    )
                    "coach_gem_fail" -> GemState.Failed("no answer in 45 s")
                    "coach_bitter", "coach_details" -> GemState.Done(
                        ShotReading(
                            agrees = true, reading = "Bitter and slow with a long cup: the tail of the shot is over-extracting.",
                            causes = listOf(Cause("slow flow", true), Cause("long ratio", true)),
                            tip = Tip("Warm the cup first so the shot holds its temperature.", community = false),
                        ),
                    )
                    "coach_bitter_differ" -> GemState.Done(
                        ShotReading(agrees = false, change = Change(Lever.GRIND, "15"), reading = "Slow and bitter: a coarser grind lets it run faster."),
                    )
                    else -> null
                }
                // "Mine" starts empty; from its home with drinks on, three are there.
                if (s == "mine_empty") rule.runOnUiThread {
                    listOf(MY_SHORT, MY_ICED, MY_LATTE).forEach { com.luxe.companion.data.machine.MyDrinks.remove(it.id) }
                }
                if (s == "mine_home") rule.runOnUiThread {
                    listOf(MY_SHORT, MY_ICED, MY_LATTE).forEach { com.luxe.companion.data.machine.MyDrinks.upsert(it) }
                }
                if (only != null && s !in only) continue
                rule.runOnUiThread { vm.put(com.luxe.companion.data.Guest.ON, if (s.startsWith("guest_")) "on" else "off") }
                screen = s
                shoot(s)
            }
        }
    }

    /** A finished 34 s shot without running the ticker (setters are private). */
    private fun fakeDone(vm: LuxeViewModel) {
        fun set(name: String, v: Any?, type: Class<*>) =
            LuxeViewModel::class.java.getDeclaredMethod(name, type).apply { isAccessible = true }.invoke(vm, v)
        set("setPhase", TimerPhase.DONE, TimerPhase::class.java)
        set("setElapsedS", 34.2, Double::class.javaPrimitiveType!!)
        set("setFirstDripS", 14.1, java.lang.Double::class.java)
    }
}

/* ----- the owner's own drinks, as a household would write them down ----- */
private val MY_LATTE = com.luxe.companion.data.machine.MyDrink(
    "my_c", "Vanilla oat latte", "espresso_double", 180, com.luxe.companion.data.machine.Froth.STEAMED,
    plant = true, cup = listOf(com.luxe.companion.data.machine.Extra(com.luxe.companion.data.machine.ExtraKind.VANILLA_SYRUP, 1)), top = listOf(com.luxe.companion.data.machine.Extra(com.luxe.companion.data.machine.ExtraKind.CINNAMON)),
)

/** The Ninja Luxe Café Mini screens that differ from the full-size ones, per model and region. */
private val MINI = listOf(
    "m301eu_main", "m301eu_care", "m301eu_care_menu", "m301eu_filter", "m301eu_froth", "m301eu_froth_go", "m301eu_recipe_froth", "m301eu_brew_grind", "m301eu_beans",
    "m301us_filter", "m352eu_main", "m352eu_care", "m352eu_care_menu", "m352eu_froth_go", "m352eu_recipe", "m352eu_filter", "m351us_care",
)

/** The drink editor's screens: no rail, as in the app. */
private val MY_EDITOR = setOf("mine_new", "mine_edit", "mine_coffee", "mine_milk", "mine_glass", "mine_top", "mine_top_cream", "mine_milk_cold", "mine_name")
private val MY_ICED = com.luxe.companion.data.machine.MyDrink(
    "my_b", "Iced caramel latte", "espresso_double", 160, null, ice = true,
    cup = listOf(com.luxe.companion.data.machine.Extra(com.luxe.companion.data.machine.ExtraKind.CARAMEL_SAUCE, 2)), top = listOf(com.luxe.companion.data.machine.Extra(com.luxe.companion.data.machine.ExtraKind.CARAMEL_DRIZZLE), com.luxe.companion.data.machine.Extra(com.luxe.companion.data.machine.ExtraKind.OTHER, text = "a few sea salt flakes")),
)
private val MY_SHORT = com.luxe.companion.data.machine.MyDrink(
    "my_a", "Saturday macchiato", "espresso_single", 40, com.luxe.companion.data.machine.Froth.THICK,
)
