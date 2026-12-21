package com.luxe.companion.ui.screens

import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.luxe.companion.ui.components.CtaKnob
import com.luxe.companion.ui.components.drinkName
import kotlinx.coroutines.launch
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.data.db.BeanEntity
import com.luxe.companion.data.machine.Category
import com.luxe.companion.data.Usual
import com.luxe.companion.data.Pantry
import com.luxe.companion.data.Support
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.Strength
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.data.machine.MyDrinks
import com.luxe.companion.ui.components.DrinkGlass
import com.luxe.companion.ui.components.StagedGlass
import com.luxe.companion.ui.components.recipeGlass
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.IconSpec
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.LuxeIcon
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.TextAlign
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.Pill
import com.luxe.companion.ui.components.Tag
import com.luxe.companion.ui.components.TileName
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.fitOneLine
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.glassOf
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalClock24h
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LocalMachineProfile
import com.luxe.companion.ui.theme.formatClockTime
import com.luxe.companion.ui.theme.numberLocale
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val CategoryIcons = mapOf(
    Category.ESPRESSO to Icons.Espresso,
    Category.COFFEE to Icons.Filter,
    Category.MILK to Icons.Milk,
    Category.COLD to Icons.Cold,
    Category.RECIPES to Icons.Book,
    Category.COMMUNITY to Icons.People,
    Category.MINE to Icons.Edit,
)

fun categoryIcon(c: Category): IconSpec = CategoryIcons.getValue(c)

/** The Explore groups of Home, in the owner's order (2026-12-15): Espresso, Iced, Filter & water, Milk; Menu last. */
private val EXPLORE = listOf(Category.ESPRESSO, Category.COLD, Category.COFFEE, Category.MILK)

/**
 * Home, "Counter" (owner chose A, 2026-12-15): the five drinks made most in the last 30 days, one tap each, and
 * underneath the ways to explore (Espresso, Iced, Filter & water, Milk, Menu). A group opens in place under a chip
 * bar whose first chip comes back to the usual. "Mine" lives in the Menu now.
 */
@Composable
fun MainScreen(
    vm: LuxeViewModel, onDrink: (Drink) -> Unit, onBeans: () -> Unit, onSetup: () -> Unit,
    startCategory: Category? = null, onNewDrink: () -> Unit = {},
    onInventory: () -> Unit = {}, onUnlock: () -> Unit = {}, startMenu: Boolean = false,
    onSupport: () -> Unit = {},
    now: Long = System.currentTimeMillis(),
) {
    val settings by vm.settings.collectAsState()
    val shots by vm.shots.collectAsState()
    val bean by vm.activeBean.collectAsState()
    val profile = LocalMachineProfile.current
    val categories = remember(profile) { EXPLORE.filter { MachineFacts.drinksIn(it, profile).isNotEmpty() } }
    var category by rememberSaveable { mutableStateOf(startCategory ?: Category.ESPRESSO) }
    // The Menu (every composed drink) opens in place, under the same chip bar (owner, 2026-12-15).
    var menu by rememberSaveable { mutableStateOf(startMenu) }
    var counter by rememberSaveable { mutableStateOf(startCategory == null && !startMenu) }
    if (category !in categories) category = categories.firstOrNull() ?: Category.ESPRESSO
    // Until the first shot (and while the guide was never finished) the setup banner sits above the drinks.
    // The setup guide follows the full-size manual (water filter, M+ flush), so the Minis do not get it yet.
    val firstTime = shots.isEmpty() && settings[SETUP_DONE_KEY] == null && !profile.isMini
    val made = settings[Usual.MADE_KEY]
    val picks = remember(shots, made, profile, MyDrinks.all) { Usual.picks(shots, Usual.parseMade(made), now, profile) }
    val menuAll = menuDrinks()
    val menuCount = remember(menuAll, settings) { Pantry.have(settings).let { h -> menuAll.count { Pantry.missing(it, h).isEmpty() } } }

    val toggleTheme = { vm.put("theme", if (vm.settings.value["theme"] == "light") "dark" else "light") }
    val beanW = 268.dp

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (counter) {
            Row(
                Modifier.fillMaxWidth().height(52.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                H(stringResource(greeting()), 26.sp, Modifier.weight(1f), maxLines = 1)
                if (Support.enabled) GiftBeanButton(onClick = onSupport)
                BeanChip(bean, Modifier.width(beanW), onBeans, toggleTheme)
            }
            if (firstTime) SetupBanner(onSetup)
            Lab(stringResource(R.string.usual_head))
            UsualRow(picks, settings, now, Modifier.fillMaxWidth().weight(1f), onDrink)
            Lab(stringResource(R.string.explore))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (cat in categories) {
                    ExploreChip(stringResource(cat.nameRes), categoryIcon(cat), Modifier.weight(1f)) {
                        category = cat; menu = false; counter = false
                    }
                }
                ExploreChip(stringResource(R.string.menu_count_chip, menuCount), Icons.Book, Modifier.weight(1f)) {
                    menu = true; counter = false
                }
            }
            return@Column
        }
        // A group is open: one chip bar over the whole width (the coffee in use stays on the usual view), the first
        // chip back to the usual, Menu last.
        val cats = rememberLazyListState()
        val back = cats.canScrollBackward
        val more = cats.canScrollForward
        // The way back to the counter is a round back button beside the chips, not a chip (owner, 2026-12-16: it read
        // like one more kind of drink).
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        BackButton { counter = true; menu = false }
        LazyRow(
            Modifier.weight(1f).height(52.dp)
                .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val edge = 48.dp.toPx() / size.width
                    drawRect(
                        Brush.horizontalGradient(
                            0f to (if (back) Color.Transparent else Color.Black), edge to Color.Black,
                            1f - edge to Color.Black, 1f to (if (more) Color.Transparent else Color.Black),
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
            state = cats,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(categories.size) { i ->
                val cat = categories[i]
                Pill(stringResource(cat.nameRes), on = !menu && cat == category, icon = categoryIcon(cat)) { category = cat; menu = false }
            }
            item { Pill(stringResource(R.string.menu_count_chip, menuCount), on = menu, icon = Icons.Book) { menu = true } }
        }
        }
        val drinks = MachineFacts.drinksIn(category, profile)
        // The grid holds 6 tiles; a longer list (ES701 espresso: + ristretto and lungo) swipes sideways.
        if (menu) {
            MenuPanel(vm, Modifier.fillMaxWidth().weight(1f), onDrink, onInventory, onUnlock, onNewDrink)
        } else if (drinks.size > 6) {
            CommunityRow(drinks, settings, Modifier.fillMaxWidth().weight(1f), onDrink, recipes = false)
        } else {
            DrinkGrid(drinks, category, null, settings, Modifier.fillMaxWidth().weight(1f), onDrink)
        }
    }
}

/** One way to explore under the usual: a 52 dp glass pill, icon and name; the name shrinks rather than cut. */
@Composable
private fun ExploreChip(label: String, icon: IconSpec, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalLuxe.current
    Row(
        modifier.press(onClick = onClick).height(52.dp).glass(26.dp).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LuxeIcon(icon, 18.dp, c.soft)
        Txt(label, size = 15.sp, weight = FontWeight.SemiBold, color = c.ink, maxLines = 1, minSize = 11.sp)
    }
}

/**
 * The usual five as one row of tall tiles: glass, name, spec, and how often / when last. A slot with no history
 * holds a starter, marked "to try".
 */
@Composable
private fun UsualRow(picks: List<Usual.Pick>, settings: Map<String, String>, now: Long, modifier: Modifier, onDrink: (Drink) -> Unit) {
    val gap = 10.dp
    val pad = 14.dp
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val n = picks.size.coerceAtLeast(1)
        val tileW = (maxWidth - gap * (n - 1)) / n
        val textW = with(density) { (tileW - pad * 2).roundToPx() }
        val drinks = picks.map { it.drink }
        val nameOne = fitOneLine(drinks.map { drinkName(it) }, textW, 17.sp, 15.sp)
        val nameSize = nameOne ?: 16.sp
        val nameLines = if (nameOne != null) 1 else 2
        val specOne = fitOneLine(drinks.map { tileSpec(it, savedStrength(settings, it)).text }, textW, 14.sp, 13.sp, heading = false)
        val specSize = specOne ?: 14.sp
        val specLines = if (specOne != null) 1 else 2
        val textH = (nameSize.value * 1.15f * nameLines).dp + 3.dp + (specSize.value * 1.25f * specLines).dp + 20.dp
        val stage = maxHeight - 12.dp - 14.dp - textH - 6.dp
        val tallest = drinks.maxOfOrNull { glassOf(it).h } ?: 1f
        val scale = ((stage.value - 14f) / tallest).coerceIn(.5f, 1.3f)
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            picks.forEachIndexed { i, p ->
                key(p.drink.id) {
                    DrinkTile(
                        p.drink, i, scale, nameSize, nameLines, specSize, specLines,
                        Modifier.weight(1f).fillMaxHeight(),
                        strength = savedStrength(settings, p.drink),
                        eyebrow = if (p.suggested) stringResource(R.string.usual_try) else null,
                        meta = if (p.suggested) null else usualMeta(p, now),
                    ) { onDrink(p.drink) }
                }
            }
        }
    }
}

/** "18× · today 8:10", "4× · yesterday", "2× · 6 days ago". */
@Composable
private fun usualMeta(p: Usual.Pick, now: Long): String {
    val last = p.lastMillis ?: return stringResource(R.string.usual_count, p.count)
    val zone = java.time.ZoneId.systemDefault()
    val then = java.time.Instant.ofEpochMilli(last).atZone(zone)
    val days = ChronoUnit.DAYS.between(then.toLocalDate(), java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()).toInt()
    return when (days) {
        0 -> stringResource(R.string.usual_meta_today, p.count, formatClockTime(then, LocalAppLocale.current, LocalClock24h.current))
        1 -> stringResource(R.string.usual_meta_yesterday, p.count)
        else -> stringResource(R.string.usual_meta_days, p.count, days)
    }
}

/** "Mine": the tile that opens the editor for a new drink (first column of the Menu). */
@Composable
internal fun NewDrinkTile(modifier: Modifier, onClick: () -> Unit) {
    val c = LocalLuxe.current
    Column(
        modifier.glass(22.dp).press(onClick = onClick).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(c.fill), contentAlignment = Alignment.Center) {
            LuxeIcon(Icons.Plus, 30.dp, c.onFill)
        }
        TileName(stringResource(R.string.my_new), 19.sp, 2, align = TextAlign.Center)
        Txt(stringResource(R.string.my_new_sub), size = 14.sp, color = c.mute, align = TextAlign.Center, lineHeight = 19.sp)
    }
}

/** First run, until a shot is logged or the guide is finished: the way into the setup guide, above the drinks. */
@Composable
private fun SetupBanner(onSetup: () -> Unit) {
    val c = LocalLuxe.current
    Row(
        Modifier.fillMaxWidth().glass(24.dp).padding(start = 20.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            H(stringResource(R.string.ob_home_first), 20.sp)
            Txt(stringResource(R.string.home_setup_body), size = 14.sp, color = c.soft, maxLines = 1, minSize = 12.sp)
        }
        Cta(stringResource(R.string.home_setup_go), Modifier.width(180.dp), onClick = onSetup)
    }
}

private fun greeting(): Int = when (LocalTime.now().hour) {
    in 5..11 -> R.string.greet_morning
    in 12..17 -> R.string.greet_afternoon
    else -> R.string.greet_evening
}

/** Days since roast, counting the roast day as day 0; null when the bag gives no roast date. */
fun beanDay(bean: BeanEntity): Int? =
    if (!bean.roastKnown) null
    else ChronoUnit.DAYS.between(LocalDate.ofEpochDay(bean.roastEpochDay), LocalDate.now()).toInt().coerceAtLeast(0)

fun roastLabel(epochDay: Long, locale: Locale = Locale.getDefault()): String =
    LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("d MMM", locale))

/** Freshness ring: the share of the accepted window already used, amber on the track. */
@Composable
fun FreshRing(fraction: Float, size: androidx.compose.ui.unit.Dp = 32.dp, stale: Boolean = false) {
    val c = LocalLuxe.current
    Canvas(Modifier.size(size)) {
        val stroke = this.size.minDimension * .14f
        val r = this.size.minDimension / 2f - stroke / 2f
        drawCircle(c.track, radius = r, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
        drawArc(
            if (stale) c.bit else c.fill, -90f, 360f * fraction.coerceIn(0f, 1f), useCenter = false,
            topLeft = androidx.compose.ui.geometry.Offset(stroke / 2f, stroke / 2f),
            size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round),
        )
    }
}

/**
 * The coffee in use, top right of Home: ring, name, day of its window. Tap opens the beans; a long press
 * switches between the dark steel and the light Nordic theme (stopgap until a real switch).
 */
@Composable
private fun BeanChip(bean: BeanEntity?, modifier: Modifier, onClick: () -> Unit, onLongPress: () -> Unit) {
    val c = LocalLuxe.current
    val day = bean?.let { beanDay(it) }
    val fraction = if (day == null) 0f else day.toFloat() / BrewPrefs.BEAN_OK_DAYS
    Row(
        modifier
            .height(52.dp)
            .glass(RoundedCornerShape(26.dp))
            .pointerInput(Unit) { detectTapGestures(onTap = { onClick() }, onLongPress = { onLongPress() }) }
            .padding(start = 10.dp, end = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FreshRing(fraction, 32.dp, stale = day != null && day > BrewPrefs.BEAN_OK_DAYS)
        Column(Modifier.weight(1f)) {
            Txt(bean?.name ?: stringResource(R.string.bean_none), size = 15.sp, weight = FontWeight.Bold, maxLines = 1, minSize = 12.sp)
            val sub = when {
                bean == null -> stringResource(R.string.bean_none_sub)
                day == null -> stringResource(R.string.roast_unknown_short)
                else -> stringResource(R.string.bean_day_of, day, BrewPrefs.BEAN_OK_DAYS)
            }
            Txt(sub, size = 14.sp, color = c.mute, maxLines = 1, minSize = 12.sp)
        }
    }
}

/**
 * Three by two drink tiles. The names (and the spec lines) of one grid share one size and one line count,
 * taken from the longest text, so every tile has the same layout (owner, 2026-12-09).
 */
@Composable
private fun DrinkGrid(drinks: List<Drink>, category: Category, usualId: String?, settings: Map<String, String>, modifier: Modifier, onDrink: (Drink) -> Unit) {
    val gap = 12.dp
    val pad = 14.dp
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val tileW = (maxWidth - gap * 2) / 3
        val textW = with(density) { (tileW - pad * 2).roundToPx() }
        val names = drinks.map { drinkName(it) }
        val specs = drinks.map { tileSpec(it, savedStrength(settings, it)).text }
        val nameOne = fitOneLine(names, textW, 17.sp, 15.sp)
        val nameSize = nameOne ?: 16.sp
        val nameLines = if (nameOne != null) 1 else 2
        val specOne = fitOneLine(specs, textW, 14.sp, 13.sp, heading = false)
        val specSize = specOne ?: 14.sp
        val specLines = if (specOne != null) 1 else 2
        val tileH = (maxHeight - gap) / 2
        val textH = (nameSize.value * 1.15f * nameLines).dp + 3.dp + (specSize.value * 1.25f * specLines).dp
        // Room left for the glass, the steam above it and the floor glow under it.
        val stage = tileH - 12.dp - 14.dp - textH - 6.dp
        val tallest = drinks.maxOfOrNull { glassOf(it).h } ?: 1f
        val scale = ((stage.value - 14f) / tallest).coerceIn(.6f, 1.5f)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
            for (r in 0..1) {
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    for (col in 0..2) {
                        val i = r * 3 + col
                        val d = drinks.getOrNull(i)
                        val cell = Modifier.weight(1f).fillMaxHeight()
                        // Keyed by category so every switch replays the staggered entrance and the pour.
                        if (d != null) {
                            key(category, d.id) {
                                DrinkTile(d, i, scale, nameSize, nameLines, specSize, specLines, cell, usual = d.id == usualId, strength = savedStrength(settings, d)) { onDrink(d) }
                            }
                        } else {
                            Spacer(cell)
                        }
                    }
                }
            }
        }
    }
}

/**
 * The community recipes as a sideways row: columns of two tiles, the next column peeking at the right edge,
 * both edges fading while there is more that way, a steel knob that pages on, and a progress bar with a count.
 */
@Composable
private fun CommunityRow(drinks: List<Drink>, settings: Map<String, String>, modifier: Modifier, onDrink: (Drink) -> Unit, recipes: Boolean = true) {
    val c = LocalLuxe.current
    val gap = 12.dp
    val pad = 14.dp
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val columns = drinks.chunked(2)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val density = LocalDensity.current
            // 3.4 columns in view: the fourth one, cut, shows it goes on.
            val tileW = (maxWidth - gap * 3) / 3.4f
            val textW = with(density) { (tileW - pad * 2).roundToPx() }
            val names = drinks.map { drinkName(it) }
            val specs = drinks.map { tileSpec(it, savedStrength(settings, it)).text }
            val nameOne = fitOneLine(names, textW, 17.sp, 15.sp)
            val nameSize = nameOne ?: 16.sp
            val nameLines = if (nameOne != null) 1 else 2
            val specOne = fitOneLine(specs, textW, 14.sp, 13.sp, heading = false)
            val specSize = specOne ?: 14.sp
            val specLines = if (specOne != null) 1 else 2
            val tileH = (maxHeight - gap) / 2
            val textH = (nameSize.value * 1.15f * nameLines).dp + 3.dp + (specSize.value * 1.25f * specLines).dp
            val stage = tileH - 12.dp - 14.dp - textH - 6.dp
            val tallest = drinks.maxOfOrNull { glassOf(it).h } ?: 1f
            val scale = ((stage.value - 14f) / tallest).coerceIn(.4f, 1.25f)
            val back = state.canScrollBackward
            val more = state.canScrollForward
            LazyRow(
                Modifier.fillMaxSize()
                    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        val edge = 64.dp.toPx() / size.width
                        drawRect(
                            Brush.horizontalGradient(
                                0f to (if (back) Color.Transparent else Color.Black), edge to Color.Black,
                                1f - edge * 1.6f to Color.Black, 1f to (if (more) Color.Transparent else Color.Black),
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
                state = state,
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                itemsIndexed(columns, key = { _, col -> col.first().id }) { ci, col ->
                    Column(Modifier.width(tileW).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                        col.forEachIndexed { k, d ->
                            DrinkTile(
                                d, (ci * 2 + k) % 8, scale, nameSize, nameLines, specSize, specLines,
                                Modifier.fillMaxWidth().weight(1f),
                                strength = savedStrength(settings, d),
                            ) { onDrink(d) }
                        }
                        if (col.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            if (more) {
                val desc = stringResource(R.string.community_more)
                Box(
                    Modifier.align(Alignment.CenterEnd).padding(end = 6.dp).size(52.dp)
                        .semantics { contentDescription = desc }
                        .press { scope.launch { state.animateScrollBy(with(density) { (tileW + gap).toPx() } * 3f) } },
                    contentAlignment = Alignment.Center,
                ) { CtaKnob(52.dp) }
            }
        }
        // How far along, and how many: the bar fills as the row scrolls.
        val progress by remember {
            derivedStateOf {
                val info = state.layoutInfo
                val total = info.totalItemsCount.coerceAtLeast(1)
                val seen = info.visibleItemsInfo.lastOrNull()?.let { last ->
                    val cut = (last.offset + last.size - info.viewportEndOffset).coerceAtLeast(0)
                    last.index + 1 - cut.toFloat() / last.size.coerceAtLeast(1)
                } ?: 0f
                (seen / total).coerceIn(0f, 1f)
            }
        }
        Row(Modifier.fillMaxWidth().height(22.dp).padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(c.track)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(progress).clip(RoundedCornerShape(2.dp)).background(c.fill))
            }
            Spacer(Modifier.width(14.dp))
            Txt(stringResource(if (recipes) R.string.community_count else R.string.drinks_count, drinks.size), size = 14.sp, color = c.soft, maxLines = 1)
        }
    }
}

@Composable
internal fun DrinkTile(
    drink: Drink,
    index: Int,
    scale: Float,
    nameSize: TextUnit,
    nameLines: Int,
    specSize: TextUnit,
    specLines: Int,
    modifier: Modifier,
    usual: Boolean = false,
    strength: Strength = drink.defaultStrength,
    /** Small top-left label (the Menu shows where a recipe comes from). */
    eyebrow: String? = null,
    /** Quiet third line (Home's usual: "18× · today 8:10"). */
    meta: String? = null,
    onClick: () -> Unit,
) {
    val c = LocalLuxe.current
    val profile = LocalMachineProfile.current
    val unsupported = drink.mine != null && !profile.supports(drink)
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(50L * index)
        enter.animateTo(1f, spring(dampingRatio = .75f, stiffness = Spring.StiffnessLow))
    }
    Column(
        modifier
            .graphicsLayer {
                alpha = enter.value.coerceIn(0f, 1f) * if (unsupported) .48f else 1f
                translationY = (1f - enter.value) * 18.dp.toPx()
                val s = .94f + .06f * enter.value
                scaleX = s
                scaleY = s
            }
            .press(onClick = onClick)
            .glass(24.dp)
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp),
    ) {
        Box(Modifier.weight(1f).fillMaxWidth().padding(bottom = 12.dp), contentAlignment = Alignment.BottomCenter) {
            DrinkGlass(glassOf(drink), scale = scale, delayMs = 160L + 70L * index)
            // The drink made most often lost its hero card (2026-12-12); its tile says so instead.
            if (usual) Lab(stringResource(R.string.usual), Modifier.align(Alignment.TopStart), color = c.acc)
            else if (eyebrow != null) Lab(eyebrow, Modifier.align(Alignment.TopStart), color = c.mute)
        }
        TileName(drinkName(drink), nameSize, nameLines)
        Spacer(Modifier.height(3.dp))
        Txt(
            if (unsupported) AnnotatedString(stringResource(R.string.my_base_unsupported)) else tileSpec(drink, strength),
            size = specSize, color = c.soft, weight = FontWeight.Medium,
            lineHeight = specSize * 1.25f, maxLines = specLines,
        )
        if (meta != null) {
            Spacer(Modifier.height(4.dp))
            Txt(meta, size = 14.sp, color = c.mute, maxLines = 1, minSize = 12.sp)
        }
    }
}

/** The owner's saved strength for [d], falling back to the machine's default for that drink. */
internal fun savedStrength(settings: Map<String, String>, d: Drink): Strength =
    Strength.ofDots(settings["strength.${d.id}"]?.toIntOrNull()) ?: d.defaultStrength

/** "9 g → 22,5 ml", "108 ml · double · •••", "doppio · 120 ml latte": the amount that matters in amber. */
@Composable
fun tileSpec(d: Drink, strength: Strength = d.defaultStrength): AnnotatedString {
    val c = LocalLuxe.current
    val amber = SpanStyle(color = c.acc, fontWeight = FontWeight.Bold)
    val out = d.outputFor(strength)
    val showDots = strength != d.defaultStrength && (d.kind == DrinkKind.ESPRESSO || d.kind == DrinkKind.AMERICANO)
    return when (d.kind) {
        DrinkKind.ESPRESSO, DrinkKind.COLD_PRESSED -> buildAnnotatedString {
            // Ristretto and lungo (ES701) have no preset volume in the manual: the dose alone, never "0 ml".
            if (out == null) {
                d.doseG?.let { append(stringResource(R.string.value_g, num(it))) }
            } else {
                d.doseG?.let { append(stringResource(R.string.spec_arrow, num(it))) }
                withStyle(amber) { append(stringResource(R.string.spec_ml, num(out))) }
            }
            if (showDots) {
                append(" · ")
                withStyle(amber) { append(strength.glyph) }
            }
        }
        DrinkKind.AMERICANO -> buildAnnotatedString {
            withStyle(amber) { append(stringResource(R.string.spec_ml, num(out ?: 0.0))) }
            append(" · " + stringResource(d.basket!!.shortRes).lowercase(numberLocale))
            if (showDots) {
                append(" · ")
                withStyle(amber) { append(strength.glyph) }
            }
        }
        DrinkKind.FILTER -> AnnotatedString(stringResource(if (d.tempControl) R.string.spec_filter else R.string.spec_filter_ice))
        DrinkKind.HOT_WATER -> buildAnnotatedString {
            withStyle(amber) { append(stringResource(R.string.spec_ml, MachineFacts.HOT_WATER_ML.toString())) }
            append(" · " + stringResource(R.string.spec_hot_water))
        }
        DrinkKind.FROTH -> AnnotatedString(stringResource(if (LocalMachineProfile.current.isMini) R.string.spec_froth_mini else R.string.spec_froth))
        DrinkKind.RECIPE -> {
            val r = d.recipe
            val m = d.community
            val mine = d.mine
            if (mine != null) buildAnnotatedString {
                // "double · ice · 180 ml milk", "americano", "120 ml milk".
                val b = mine.base?.let { MachineFacts.drink(it) }
                val parts = listOfNotNull(
                    when (b?.kind) {
                        null -> null
                        DrinkKind.AMERICANO -> stringResource(R.string.my_spec_americano)
                        DrinkKind.COLD_PRESSED -> stringResource(R.string.spec_base_cold_pressed)
                        else -> stringResource(b.basket!!.shortRes).lowercase(numberLocale)
                    },
                    if (mine.ice) stringResource(R.string.tag_ice) else null,
                )
                append(parts.joinToString(" · "))
                if (mine.hasMilk) {
                    if (parts.isNotEmpty()) append(" · ")
                    withStyle(amber) { append(stringResource(R.string.spec_milk, mine.milkMl.toString())) }
                }
            } else if (r == null && m != null) buildAnnotatedString {
                // "doppio · 50 ml latte", "doppio · tonica", "tè · 120 ml latte", "schiuma fredda".
                val parts = listOfNotNull(
                    when {
                        m.base == "espresso_double" -> stringResource(R.string.spec_base_double)
                        m.base?.startsWith("cold_pressed") == true -> stringResource(R.string.spec_base_cold_pressed)
                        else -> null
                    },
                    m.tagRes?.let { stringResource(it) },
                )
                append(parts.joinToString(" · "))
                if (m.milkMl != null) {
                    if (parts.isNotEmpty()) append(" · ")
                    withStyle(amber) { append(stringResource(R.string.spec_milk, m.milkMl.toString())) }
                }
            } else if (r == null) {
                AnnotatedString(stringResource(R.string.spec_community))
            } else buildAnnotatedString {
                val base = when (r.base) {
                    "espresso_double" -> R.string.spec_base_double
                    "filter_cold_brew" -> R.string.spec_base_cold_brew
                    "cocoa_packet" -> R.string.spec_base_cocoa
                    else -> R.string.spec_base_filter
                }
                append(stringResource(base) + " · ")
                if (r.milkMl != null) withStyle(amber) { append(stringResource(R.string.spec_milk, r.milkMl.toString())) }
                else append(stringResource(r.froth.nameRes).lowercase(Locale.ITALY))
            }
        }
    }
}

/** Number in the app language (decimal comma in Italian), no trailing ".0". */
fun num(v: Double): String =
    if (v % 1.0 == 0.0) v.toLong().toString() else String.format(com.luxe.companion.ui.theme.numberLocale, "%.1f", v)


