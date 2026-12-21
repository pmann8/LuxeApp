package com.luxe.companion

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.navArgument
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.luxe.companion.data.machine.AppPrefs
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.kiosk.DockLight
import com.luxe.companion.kiosk.Kiosk
import com.luxe.companion.ui.components.CtaStyle
import com.luxe.companion.ui.components.LocalCtaStyle
import com.luxe.companion.ui.components.GuestRail
import com.luxe.companion.ui.components.NavRail
import com.luxe.companion.ui.components.Section
import com.luxe.companion.ui.components.luxeBackground
import com.luxe.companion.ui.screens.BeansScreen
import com.luxe.companion.ui.screens.GuestScreen
import com.luxe.companion.ui.screens.InventoryScreen
import com.luxe.companion.ui.screens.UnlockScreen
import com.luxe.companion.ui.screens.BrewScreen
import com.luxe.companion.ui.screens.CareScreen
import com.luxe.companion.ui.screens.CoachScreen
import com.luxe.companion.ui.screens.LogScreen
import com.luxe.companion.ui.screens.MainScreen
import com.luxe.companion.ui.screens.MyDrinkScreen
import com.luxe.companion.ui.screens.OnboardingScreen
import com.luxe.companion.ui.screens.PuckScreen
import com.luxe.companion.ui.screens.RecipeScreen
import com.luxe.companion.ui.screens.SETUP_DONE_KEY
import com.luxe.companion.ui.screens.SettingsScreen
import com.luxe.companion.ui.screens.SupportScreen
import com.luxe.companion.ui.screens.SetupScreen
import com.luxe.companion.ui.screens.ShelfScreen
import com.luxe.companion.ui.screens.SoonScreen
import com.luxe.companion.ui.screens.TimerScreen
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalClock24h
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LocalMachineProfile
import com.luxe.companion.ui.theme.LocalMicGranted
import com.luxe.companion.ui.theme.LocalRequestMic
import com.luxe.companion.ui.theme.LuxeTheme
import com.luxe.companion.ui.theme.appLocaleFor
import com.luxe.companion.ui.theme.numberLocale
import com.luxe.companion.ui.theme.hasMicPermission
import com.luxe.companion.ui.theme.localizedContext
import com.luxe.companion.update.Updater
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val DESIGN_WIDTH_DP = 829f
private const val DESIGN_HEIGHT_DP = 390f

/** Default idle duration before shelf mode (dim clock). */
private const val SHELF_AFTER_MS = 10 * 60_000L

/** Default idle duration before screen off. */
private const val SLEEP_AFTER_MS = 12 * 60 * 60_000L

class MainActivity : ComponentActivity() {
    private val vm: LuxeViewModel by viewModels()
    private lateinit var light: DockLight

    private var shelf by mutableStateOf(false)
    private var micGranted by mutableStateOf(false)
    private var system24h by mutableStateOf(true)
    private var forceOnboarding by mutableStateOf(false)
    private var lastTouch = SystemClock.elapsedRealtime()
    private var swallowGesture = false
    private var asleep = false
    private var shelfAfterOverride: Long? = null
    private var sleepAfter = SLEEP_AFTER_MS

    private val micLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        micGranted = granted
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        micGranted = hasMicPermission(this)
        system24h = android.text.format.DateFormat.is24HourFormat(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()
        light = DockLight(this)
        handleExtras(intent)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    checkIdle()
                    // Update check every 4 h; silent auto-install only when Device Owner and on the shelf.
                    Updater.tick(this@MainActivity, quiet = shelf && vm.phase != TimerPhase.RUNNING)
                    val wait = shelfAfterOverride ?: (AppPrefs.shelfMinutes(vm.settings.value) * 60_000L)
                    delay(if (wait < 60_000) 1_000 else 5_000)
                }
            }
        }

        setContent {
            // Clamp density by both width and height so 16:9/19:9 phones match the 829×390 dp canvas,
            // ultra-wide 21:9 phones never clip vertically, and tablets stay proportional.
            val base = LocalDensity.current
            val widthPx = maxOf(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
            val heightPx = minOf(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
            val designDensity = Density(minOf(widthPx / DESIGN_WIDTH_DP, heightPx / DESIGN_HEIGHT_DP), base.fontScale)

            val settings by vm.settings.collectAsState()
            val settingsReady by vm.settingsReady.collectAsState()
            val beans by vm.beans.collectAsState()
            val shots by vm.shots.collectAsState()

            val langCode = AppPrefs.effectiveLang(settings)
            val appLocale = remember(langCode) { appLocaleFor(langCode).also { numberLocale = it } }
            val locCtx = remember(langCode) { localizedContext(this@MainActivity, langCode) }
            val profile = remember(settings) { AppPrefs.profile(settings) }
            val ctaStyle = if (settings[AppPrefs.CTA_STYLE] == "turned") CtaStyle.Turned else CtaStyle.Ring
            val use24h = AppPrefs.use24HourClock(settings, system24h)

            // Sync keep-screen-on preference live.
            val keepOn = AppPrefs.keepScreenOn(settings)
            LaunchedEffect(keepOn) {
                if (keepOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }

            // Show first-launch onboarding only on truly fresh installs (existing dock upgrades skip it).
            val needsOnboarding = forceOnboarding || (
                settingsReady &&
                    settings[AppPrefs.ONBOARDING_DONE] == null &&
                    settings[SETUP_DONE_KEY] == null &&
                    beans.isEmpty() &&
                    shots.isEmpty()
                )

            CompositionLocalProvider(
                LocalDensity provides designDensity,
                LocalContext provides locCtx,
                LocalConfiguration provides locCtx.resources.configuration,
                // locCtx comes from createConfigurationContext, so it no longer wraps MainActivity;
                // provide the activity owners explicitly so rememberLauncherForActivityResult (PuckScreen) works.
                LocalActivityResultRegistryOwner provides this@MainActivity,
                LocalOnBackPressedDispatcherOwner provides this@MainActivity,
                LocalAppLocale provides appLocale,
                LocalClock24h provides use24h,
                LocalMachineProfile provides profile,
                LocalMicGranted provides micGranted,
                LocalRequestMic provides { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                LocalCtaStyle provides ctaStyle,
            ) {
            LuxeTheme(light = settings["theme"] == "light") {
                if (needsOnboarding) {
                    Box(Modifier.fillMaxSize().luxeBackground(LocalLuxe.current)) {
                        OnboardingScreen(vm) { forceOnboarding = false }
                    }
                    return@LuxeTheme
                }

                val nav = rememberNavController()
                val entry by nav.currentBackStackEntryAsState()
                val route = entry?.destination?.route.orEmpty()
                val section = when {
                    route == "beans" -> Section.BEANS
                    route == "log" || route.startsWith("coach/") -> Section.LOG
                    route == "care" || route == "settings" -> Section.CARE
                    route.startsWith("soon/") -> runCatching {
                        Section.valueOf(entry?.arguments?.getString("section").orEmpty())
                    }.getOrDefault(Section.DRINKS)
                    else -> Section.DRINKS
                }
                val labels = mapOf(
                    Section.DRINKS to stringResource(R.string.nav_drinks),
                    Section.BEANS to stringResource(R.string.nav_beans),
                    Section.LOG to stringResource(R.string.nav_log),
                    Section.CARE to stringResource(R.string.nav_care),
                )
                fun home() {
                    nav.popBackStack("main", inclusive = false)
                }
                fun beansRoute() {
                    nav.navigate("beans") { launchSingleTop = true }
                }
                fun logRoute() {
                    nav.navigate("log") { launchSingleTop = true }
                }
                fun settingsRoute() {
                    nav.navigate("settings") { launchSingleTop = true }
                }
                fun supportRoute() {
                    nav.navigate("support") { launchSingleTop = true }
                }
                fun openDrink(d: com.luxe.companion.data.machine.Drink) {
                    vm.recipeFor = null
                    if (d.hasBrewGuide) nav.navigate("brew/${d.id}")
                    else nav.navigate("recipe/${d.id}")
                }

                // Guest / Airbnb mode: the guest home instead of Home, a rail with only the way back, and home after 2 min without a touch.
                val guestOn = com.luxe.companion.data.Guest.isOn(settings)
                val currentRoute by rememberUpdatedState(route)
                LaunchedEffect(guestOn) {
                    if (!guestOn) return@LaunchedEffect
                    home()
                    while (true) {
                        delay(5_000)
                        val idle = SystemClock.elapsedRealtime() - lastTouch
                        if (idle >= com.luxe.companion.data.Guest.IDLE_MS && currentRoute != "main" && vm.phase != TimerPhase.RUNNING) home()
                    }
                }

                // No notch spacer: the rail sits on the left edge with two icons above and two below the notch.
                Box(Modifier.fillMaxSize()) {
                Row(
                    Modifier
                        .fillMaxSize()
                        .luxeBackground(LocalLuxe.current),
                ) {
                    // The drink editor takes the whole screen (owner, 2026-12-15: "the space must be maximised"); the
                    // inset keeps it clear of the notch.
                    val editing = route.startsWith("mydrink/")
                    if (!editing && !guestOn) NavRail(section, labels, onSecret = { Kiosk.leave(this@MainActivity) }) { s ->
                        home()
                        when (s) {
                            Section.DRINKS -> Unit
                            Section.BEANS -> beansRoute()
                            Section.LOG -> logRoute()
                            Section.CARE -> nav.navigate("care") { launchSingleTop = true }
                        }
                    }
                    // A guest's guides have no way out of their own (the rail is it): back, and the host's menu.
                    val guestHome = guestOn && route == "main"
                    if (guestOn && !guestHome && route.isNotEmpty()) GuestRail(onBack = { if (nav.previousBackStackEntry != null) nav.popBackStack() }, onHome = ::home)
                    // In reverse landscape (sensorLandscape, cable on the left) the cutout moves to the right edge.
                    val cutoutEnd = WindowInsets.displayCutout.asPaddingValues().calculateEndPadding(LayoutDirection.Ltr)
                    // Without a rail the content itself has to clear the notch.
                    val cutoutStart = WindowInsets.displayCutout.asPaddingValues().calculateStartPadding(LayoutDirection.Ltr)
                    val start = if (editing || guestHome) maxOf(34.dp, cutoutStart + 8.dp) else 10.dp
                    NavHost(
                        navController = nav,
                        startDestination = "main",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(start = start, top = 16.dp, end = maxOf(20.dp, cutoutEnd + 8.dp), bottom = 16.dp),
                        enterTransition = { fadeIn(tween(160)) },
                        exitTransition = { fadeOut(tween(90)) },
                        popEnterTransition = { fadeIn(tween(160)) },
                        popExitTransition = { fadeOut(tween(90)) },
                    ) {
                        composable("main") {
                            if (guestOn) GuestScreen(vm, onDrink = ::openDrink)
                            else MainScreen(
                                vm,
                                onDrink = ::openDrink,
                                onBeans = ::beansRoute,
                                onSetup = { nav.navigate("setup") },
                                onNewDrink = { nav.navigate("mydrink/new") },
                                onInventory = { nav.navigate("inventory") { launchSingleTop = true } },
                                onUnlock = { nav.navigate("unlock") { launchSingleTop = true } },
                                onSupport = ::supportRoute,
                            )
                        }
                        composable("unlock") {
                            UnlockScreen(vm, onBack = { nav.popBackStack() }, onInventory = { nav.navigate("inventory") { launchSingleTop = true } })
                        }
                        composable("inventory") { InventoryScreen(vm, onBack = { nav.popBackStack() }, onBeans = ::beansRoute) }
                        composable("mydrink/{id}") { e ->
                            val id = e.arguments?.getString("id")?.takeIf { it != "new" }
                            MyDrinkScreen(
                                vm, id,
                                onSaved = { saved -> nav.navigate("recipe/$saved") { popUpTo("main") } },
                                onCancel = { nav.popBackStack() },
                                onDeleted = { home() },
                            )
                        }
                        composable("brew/{drinkId}") { e ->
                            val drink = MachineFacts.drink(e.arguments?.getString("drinkId"))
                            if (drink == null) LaunchedEffect(Unit) { home() }
                            else BrewScreen(
                                vm, drink, onStartTimer = { nav.navigate("timer") }, onPuck = { if (!guestOn) nav.navigate("puck/false") },
                                onRecipe = { nav.popBackStack() },
                            )
                        }
                        composable("beans") {
                            BeansScreen(vm, onDrink = ::openDrink)
                        }
                        composable("timer") {
                            val setup = vm.setup
                            if (setup == null) LaunchedEffect(Unit) { home() }
                            else {
                                DisposableEffect(micGranted) {
                                    if (micGranted) vm.startProbe()
                                    onDispose { vm.stopProbe() }
                                }
                                TimerScreen(
                                    vm, setup,
                                    // A guest goes back to the host's menu: no puck check, no coach changing the host's settings.
                                    onPuck = { if (guestOn) home() else nav.navigate("puck/${vm.phase == TimerPhase.DONE}") },
                                    onTaste = { if (guestOn) home() else vm.shotId?.let { nav.navigate("coach/$it") } },
                                    onRecipe = {
                                        vm.recipeBack = vm.recipeFor?.id
                                        if (!nav.popBackStack("recipe/{id}", inclusive = false)) home()
                                    },
                                )
                            }
                        }
                        composable("care") {
                            CareScreen(
                                vm,
                                onSetup = { nav.navigate("setup") },
                                onSettings = ::settingsRoute,
                            )
                        }
                        composable("settings") {
                            SettingsScreen(
                                vm,
                                onBack = { nav.popBackStack() },
                                onRerunOnboarding = { forceOnboarding = true },
                                onSupport = ::supportRoute,
                            )
                        }
                        composable("support") {
                            SupportScreen(vm, onBack = { nav.popBackStack() })
                        }
                        composable("setup") { SetupScreen(vm, onExit = { home() }, onAddBean = { home(); beansRoute() }) }
                        composable(
                            "puck/{after}?shot={shot}",
                            arguments = listOf(navArgument("shot") { type = NavType.StringType; nullable = true; defaultValue = null }),
                        ) { e ->
                            PuckScreen(
                                vm, afterShot = e.arguments?.getString("after") == "true", onContinue = { nav.popBackStack() },
                                forShot = e.arguments?.getString("shot")?.toLongOrNull(),
                            )
                        }
                        composable("recipe/{id}") { e ->
                            val r = MachineFacts.drink(e.arguments?.getString("id"))
                            if (r == null) LaunchedEffect(Unit) { home() }
                            else RecipeScreen(vm, r, onGuide = { b -> nav.navigate("brew/${b.id}") }, onDone = { vm.markMade(r.id); home() }, onEdit = { d -> nav.navigate("mydrink/${d.id}") })
                        }
                        composable("log") {
                            LogScreen(vm, onShot = { nav.navigate("coach/$it") })
                        }
                        composable("coach/{shotId}") { e ->
                            val id = e.arguments?.getString("shotId")?.toLongOrNull() ?: -1L
                            CoachScreen(
                                vm, id,
                                onSaved = { home(); logRoute() },
                                onGone = { home(); logRoute() },
                                onPuck = { nav.navigate("puck/true?shot=$id") },
                                onSupport = ::supportRoute,
                            )
                        }
                        composable("soon/{section}/{title}") { e ->
                            SoonScreen(e.arguments?.getString("title").orEmpty()) { home() }
                        }
                    }
                }
                // Drawn over the app, so waking returns exactly to the screen that was open.
                AnimatedVisibility(shelf, enter = fadeIn(tween(600)), exit = fadeOut(tween(250))) {
                    ShelfScreen(vm)
                }
                }
            }
            }
        }
    }

    /**
     * Every touch counts as use. A touch on the shelf only wakes it: the whole gesture is
     * swallowed so it cannot also press whatever sits underneath.
     */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        lastTouch = SystemClock.elapsedRealtime()
        if (ev.actionMasked == MotionEvent.ACTION_DOWN && shelf) {
            showShelf(false)
            swallowGesture = true
        }
        if (swallowGesture) {
            if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) swallowGesture = false
            return true
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun checkIdle() {
        val s = vm.settings.value
        if (!AppPrefs.shelfOn(s)) {
            if (shelf) showShelf(false)
            return
        }
        // A running shot timer is use, even with no touches.
        if (vm.phase == TimerPhase.RUNNING) lastTouch = SystemClock.elapsedRealtime()
        val idle = SystemClock.elapsedRealtime() - lastTouch
        val shelfAfter = shelfAfterOverride ?: (AppPrefs.shelfMinutes(s) * 60_000L)
        when {
            idle >= sleepAfter -> if (!asleep) {
                asleep = true
                Kiosk.sleep(this)
            }
            idle >= shelfAfter -> if (!shelf) showShelf(true)
        }
    }

    private fun showShelf(on: Boolean) {
        shelf = on
        light.shelf = on
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleExtras(intent)
    }

    /**
     * Development aids (adb shell am start -n com.luxe.companion/.MainActivity …):
     * `--es theme light|dark`; `--es lang en|it`; `--es model es501|es601|es701`;
     * `--ei shelf_s 20 --ei sleep_s 60`; `--ez shelf true`.
     */
    private fun handleExtras(i: Intent) {
        i.getStringExtra("gemini_key")?.let { vm.put(GEMINI_KEY, it.trim()) }
        i.getStringExtra("theme")?.let { if (it == "light" || it == "dark") vm.put("theme", it) }
        i.getStringExtra("lang")?.let { if (it in listOf("en", "it", "de", "cs", "es", "pt", "fr", "system")) vm.put(AppPrefs.LANG, it) }
        i.getStringExtra("model")?.let { vm.put(AppPrefs.MODEL, it) }
        if (i.hasExtra("shelf_s")) shelfAfterOverride = i.getIntExtra("shelf_s", 600) * 1000L
        if (i.hasExtra("sleep_s")) sleepAfter = i.getIntExtra("sleep_s", 43_200) * 1000L
        if (i.getBooleanExtra("shelf", false)) {
            val wait = shelfAfterOverride ?: SHELF_AFTER_MS
            lastTouch = SystemClock.elapsedRealtime() - wait
            showShelf(true)
        }
    }

    override fun onPause() {
        super.onPause()
        light.stop()
    }

    override fun onResume() {
        super.onResume()
        micGranted = hasMicPermission(this)
        system24h = android.text.format.DateFormat.is24HourFormat(this)
        if (AppPrefs.keepScreenOn(vm.settings.value)) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        if (asleep) {
            asleep = false
            lastTouch = SystemClock.elapsedRealtime()
            showShelf(false)
        }
        light.start()
        // Device owner only (no-op otherwise): re-apply policies and re-enter lock task.
        Kiosk.applyPolicies(this)
        Kiosk.enter(this)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}
