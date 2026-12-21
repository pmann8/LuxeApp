package com.luxe.companion.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.luxe.companion.ui.components.QrCode
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.Extra
import com.luxe.companion.data.machine.ExtraKind
import com.luxe.companion.data.machine.Froth
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.MyDrink
import com.luxe.companion.data.machine.MyDrinks
import com.luxe.companion.data.machine.MyLayer
import com.luxe.companion.ui.components.BackNext
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.DimReason
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.LinkAction
import com.luxe.companion.ui.components.Liquid
import com.luxe.companion.ui.components.Pill
import com.luxe.companion.ui.components.RoundButton
import com.luxe.companion.ui.components.StagedGlass
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.myGlass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.DmSans
import com.luxe.companion.ui.theme.Jakarta
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LocalMachineProfile

/** The coffee part of the editor: a kind, then a size. */
private enum class CoffeeKind(val prefix: String?, val res: Int) {
    NONE(null, R.string.my_coffee_none),
    ESPRESSO("espresso_", R.string.my_coffee_espresso),
    AMERICANO("americano_", R.string.my_coffee_americano),
    COLD_PRESSED("cold_pressed_", R.string.my_coffee_cold_pressed),
}

private val SIZES = listOf("single" to R.string.basket_single_short, "double" to R.string.basket_double_short, "quad" to R.string.basket_luxe_short)

/** One screen per layer (owner, 2026-12-15, canvas DKrjynYuowDqZncpA1HoDm row A), in the order they are edited. */
enum class MyPage(val res: Int) {
    COFFEE(R.string.my_step_coffee), MILK(R.string.my_step_milk), GLASS(R.string.my_step_glass), TOP(R.string.my_step_top), NAME(R.string.my_step_name)
}

/** "2 tsp caramel sauce", "cinnamon", or the owner's own words. Lower case: it sits inside a sentence. */
@Composable
fun extraText(e: Extra): String = when {
    e.kind == ExtraKind.OTHER -> e.text.trim()
    e.kind.measured && e.tsp > 0 -> pluralStringResource(R.plurals.my_x_tsp, e.tsp, e.tsp, stringResource(e.kind.nameRes))
    else -> stringResource(e.kind.nameRes)
}

/**
 * Write down a drink the way you like it (issue #1). Owner, 2026-12-15: "every layer or type (espresso, milk…) shown
 * on its own when editing, the space maximised with only the essential info". A new drink walks the layers one screen
 * each (coffee → milk → in the glass → on top → name); a saved one opens on its summary, where each layer is a row that
 * opens its screen. The rail is hidden meanwhile (MainActivity). Left on every layer screen: the glass, with the layer
 * being edited lit. [start] prefills it and [startPage] picks the screen (renders; null page = the summary).
 */
@Composable
fun MyDrinkScreen(
    vm: LuxeViewModel,
    id: String?,
    onSaved: (String) -> Unit,
    onCancel: () -> Unit,
    onDeleted: () -> Unit,
    start: MyDrink? = null,
    startPage: MyPage? = null,
) {
    val profile = LocalMachineProfile.current
    val existing = remember(id) { start ?: MyDrinks.find(id) }
    val fresh = remember { MyDrink(MyDrinks.newId(), "", MachineFacts.defaultDrink(profile).id) }
    var d by remember(id) { mutableStateOf(existing ?: fresh) }
    // -1 = the summary (saved drinks only).
    var page by rememberSaveable { mutableIntStateOf(startPage?.ordinal ?: if (existing != null) -1 else 0) }
    val saved = existing != null

    fun save() {
        val clean = MyDrinks.clean(d)
        vm.saveMyDrink(clean)
        onSaved(clean.id)
    }
    BackHandler(enabled = page > 0 || (page == 0 && saved)) { page = if (saved) -1 else page - 1 }

    var sharing by rememberSaveable { mutableStateOf(false) }
    if (page < 0) {
        Box(Modifier.fillMaxSize()) {
            Summary(
                d, canDelete = saved && start == null, onPage = { page = it.ordinal }, onDelete = { vm.deleteMyDrink(d.id); onDeleted() },
                onCancel = onCancel, onSave = ::save, onShare = { sharing = true }.takeIf { saved && why(d) == null },
            )
            if (sharing) ShareDrinkSheet(d) { sharing = false }
        }
    } else {
        val p = MyPage.entries[page]
        LayerPage(
            d, p,
            onPage = { page = it.ordinal },
            onClose = { if (saved) page = -1 else onCancel() },
            onBack = { page = if (page == 0) -1 else page - 1 }.takeIf { page > 0 || saved },
            onNext = { page += 1 },
            onSave = ::save,
        ) {
            when (p) {
                MyPage.COFFEE -> CoffeePage(d) { d = it }
                MyPage.MILK -> MilkPage(d) { d = it }
                MyPage.GLASS -> ExtrasPage(d, top = false) { d = it }
                MyPage.TOP -> ExtrasPage(d, top = true) { d = it }
                MyPage.NAME -> NamePage(d) { d = it }
            }
        }
    }
}

/* ------------------------------------------------------------------ summary */

@Composable
private fun Summary(
    d: MyDrink, canDelete: Boolean, onPage: (MyPage) -> Unit, onDelete: () -> Unit, onCancel: () -> Unit, onSave: () -> Unit,
    onShare: (() -> Unit)? = null,
) {
    val c = LocalLuxe.current
    var askDelete by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        GlassPanel(d, null, Modifier.width(270.dp)) {
            Lab(stringResource(R.string.my_eyebrow_edit), color = c.acc)
            H(d.name.ifBlank { stringResource(R.string.my_name_placeholder) }, 24.sp, maxLines = 2, minSize = 18.sp)
        }
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryRow(null, MyPage.NAME, d.name.ifBlank { "—" }, onPage)
            SummaryRow(Liquid.Coffee, MyPage.COFFEE, coffeeLine(d), onPage)
            SummaryRow(Liquid.Milk, MyPage.MILK, milkLine(d), onPage)
            SummaryRow(Liquid.Syrup, MyPage.GLASS, glassLine(d), onPage)
            SummaryRow(c.acc, MyPage.TOP, topLine(d), onPage)
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (canDelete) {
                    LinkAction(stringResource(if (askDelete) R.string.my_delete_sure else R.string.my_delete), arrow = false) {
                        if (askDelete) onDelete() else askDelete = true
                    }
                }
                if (onShare != null) LinkAction(stringResource(R.string.my_share), arrow = false, onClick = onShare)
                Spacer(Modifier.weight(1f))
                val why = why(d)
                if (why != null) DimReason(why, Modifier.weight(1.4f)) else LinkAction(stringResource(R.string.my_cancel), arrow = false, onClick = onCancel)
                Cta(stringResource(R.string.my_save), Modifier.width(210.dp), enabled = why == null, onClick = onSave)
            }
        }
    }
}

/** The drink as a QR and a link (#drink=…): the web app opens it on a preview with "Add to my drinks". */
@Composable
internal fun ShareDrinkSheet(d: MyDrink, onClose: () -> Unit) {
    val c = LocalLuxe.current
    val ctx = LocalContext.current
    val url = remember(d) { MyDrinks.shareUrl(d) }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = .55f)).press(onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.width(560.dp).glass(26.dp).press { }.padding(22.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White).padding(8.dp)) { QrCode(url, 170.dp) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Lab(stringResource(R.string.my_share), color = c.acc)
                H(stringResource(R.string.my_share_title, d.name.trim()), 22.sp, maxLines = 2, minSize = 16.sp)
                Txt(stringResource(R.string.my_share_body), size = 15.sp, color = c.soft, lineHeight = 20.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ghost(stringResource(R.string.my_share_link), icon = Icons.Share) { shareText(ctx, url) }
                    LinkAction(stringResource(R.string.my_close), arrow = false, onClick = onClose)
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(dot: Color?, page: MyPage, value: String, onPage: (MyPage) -> Unit) {
    val c = LocalLuxe.current
    Row(
        Modifier.fillMaxWidth().height(52.dp).press { onPage(page) }.glass(18.dp).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(14.dp).clip(CircleShape).background(dot ?: Color.Transparent).border(1.5.dp, if (dot == null) c.edge else Color.Transparent, CircleShape))
        Lab(stringResource(page.res), Modifier.width(116.dp))
        H(value, 17.sp, Modifier.weight(1f), maxLines = 1, minSize = 13.sp)
        Txt("›", size = 22.sp, color = c.mute)
    }
}

/* ------------------------------------------------------------------ the frame of a layer screen */

@Composable
private fun LayerPage(
    d: MyDrink,
    page: MyPage,
    onPage: (MyPage) -> Unit,
    onClose: () -> Unit,
    onBack: (() -> Unit)?,
    onNext: () -> Unit,
    onSave: () -> Unit,
    content: @Composable () -> Unit,
) {
    val c = LocalLuxe.current
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // The steps: tap any to jump there; done ones are ticked.
        Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LinkAction("✕  " + stringResource(R.string.my_close), arrow = false, onClick = onClose)
            Spacer(Modifier.weight(1f))
            MyPage.entries.forEach { p ->
                val label = (if (p.ordinal < page.ordinal) "✓ " else "${p.ordinal + 1} · ") + stringResource(p.res)
                Pill(label, on = p == page) { onPage(p) }
            }
            Spacer(Modifier.weight(1f))
        }
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            GlassPanel(d, page, Modifier.width(190.dp)) {}
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // The layer's own content takes every bit of height the actions leave (owner, 2026-12-15).
                Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
                if (page == MyPage.NAME) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        LinkAction("←  " + stringResource(R.string.my_back), arrow = false) { onBack?.invoke() }
                        val why = why(d)
                        if (why != null) DimReason(why, Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
                        Cta(stringResource(R.string.my_save), Modifier.width(230.dp), enabled = why == null, onClick = onSave)
                    }
                } else {
                    val next = MyPage.entries[page.ordinal + 1]
                    BackNext(stringResource(R.string.my_next, stringResource(next.res).lowercase()), onBack, onNext)
                }
            }
        }
    }
}

/** Why it can't be saved yet, or null. */
@Composable
private fun why(d: MyDrink): String? = when {
    d.base == null && !d.hasMilk -> stringResource(R.string.my_why_parts)
    d.name.isBlank() -> stringResource(R.string.my_name_to_save)
    else -> null
}

/** The glass as it will look, the layer of [page] lit, and a line on that layer underneath. */
@Composable
private fun GlassPanel(d: MyDrink, page: MyPage?, modifier: Modifier, header: @Composable () -> Unit) {
    val c = LocalLuxe.current
    val panel = RoundedCornerShape(24.dp)
    Column(
        modifier.fillMaxHeight().clip(panel).glass(panel).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = if (page == null) Alignment.Start else Alignment.CenterHorizontally,
    ) {
        header()
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            if (d.base != null || d.hasMilk || d.cup.isNotEmpty()) {
                val spec = myGlass(d)
                val layers = MyDrinks.layers(d)
                val lit = when (page) {
                    MyPage.COFFEE -> layers.indexOf(MyLayer.COFFEE)
                    MyPage.MILK -> layers.indexOf(MyLayer.MILK)
                    MyPage.GLASS -> layers.indexOf(MyLayer.CUP)
                    else -> -1
                }
                val k = minOf((maxHeight.value - 30f) / spec.h, (maxWidth.value - 20f) / spec.outerW, 200f / spec.outerW).coerceAtLeast(.4f)
                StagedGlass(spec, k, spec.layers.map { 1f }, lit, Modifier.padding(bottom = 8.dp))
            } else {
                Txt(stringResource(R.string.my_glass_empty), Modifier.padding(bottom = 40.dp), size = 15.sp, color = c.mute, align = TextAlign.Center)
            }
        }
        if (page != null) {
            val line = when (page) {
                MyPage.COFFEE -> coffeeLine(d)
                MyPage.MILK -> milkLine(d) + if (d.hasMilk && d.ice && d.froth == null) "\n" + stringResource(R.string.my_cold_first) else ""
                MyPage.GLASS -> glassLine(d)
                MyPage.TOP -> topLine(d)
                MyPage.NAME -> listOf(coffeeLine(d), milkLine(d)).joinToString(" · ")
            }
            Txt(line, size = 14.sp, color = c.soft, align = TextAlign.Center, maxLines = 3, minSize = 12.sp)
        }
    }
}

/* ------------------------------------------------------------------ the layers */

@Composable
private fun CoffeePage(d: MyDrink, set: (MyDrink) -> Unit) {
    val profile = LocalMachineProfile.current
    val bases = MyDrinks.BASES.mapNotNull { MachineFacts.drink(it) }.filter { profile.supports(it) }
    val kind = CoffeeKind.entries.firstOrNull { k -> k.prefix != null && d.base?.startsWith(k.prefix) == true } ?: CoffeeKind.NONE
    val kinds = CoffeeKind.entries.filter { k -> k == CoffeeKind.NONE || bases.any { it.id.startsWith(k.prefix!!) } }
    Lab(stringResource(R.string.my_q_coffee))
    Row(Modifier.fillMaxWidth().height(96.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        kinds.forEach { k ->
            Choice(stringResource(k.res), if (k == CoffeeKind.NONE) stringResource(R.string.my_coffee_none_sub) else null, k == kind) {
                // Keep the size when switching kind, where that kind has it.
                val size = d.base?.substringAfterLast('_')
                set(d.copy(base = if (k == CoffeeKind.NONE) null else bases.firstOrNull { it.id == k.prefix + size }?.id ?: bases.first { it.id.startsWith(k.prefix!!) }.id))
            }
        }
    }
    if (kind != CoffeeKind.NONE) {
        Lab(stringResource(R.string.my_q_size), Modifier.padding(top = 4.dp))
        Row(Modifier.fillMaxWidth().height(80.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SIZES.forEach { (size, res) ->
                val b = bases.firstOrNull { it.id == kind.prefix + size }
                if (b != null) Choice(stringResource(res), baseSpec(b), d.base == b.id) { set(d.copy(base = b.id)) }
            }
        }
    }
}

@Composable
private fun MilkPage(d: MyDrink, set: (MyDrink) -> Unit) {
    val c = LocalLuxe.current
    val profile = LocalMachineProfile.current
    val frothMax = profile.jugMaxMl
    val milkMax = if (d.froth == null) 400 else frothMax
    Lab(stringResource(R.string.my_q_milk))
    Row(Modifier.fillMaxWidth().height(66.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Choice(stringResource(R.string.my_none), null, !d.hasMilk, labelSize = 16.sp) { set(d.copy(milkMl = 0, froth = null)) }
        Choice(stringResource(R.string.my_milk_cold_short), null, d.hasMilk && d.froth == null, labelSize = 16.sp) {
            set(d.copy(milkMl = if (d.hasMilk) d.milkMl else 150, froth = null))
        }
        Froth.entries.filter { it in profile.frothChoices }.forEach { f ->
            Choice(stringResource(f.nameRes).replaceFirstChar { it.uppercase() }, null, d.hasMilk && d.froth == f, labelSize = 16.sp) {
                set(d.copy(milkMl = (if (d.hasMilk) d.milkMl else 120).coerceIn(20, frothMax), froth = f))
            }
        }
    }
    if (d.hasMilk) {
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundButton("−", stringResource(R.string.my_less_milk), repeat = true, size = 60.dp) { set(d.copy(milkMl = (d.milkMl - 10).coerceAtLeast(20))) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                H(stringResource(R.string.value_ml, d.milkMl.toString()), 40.sp, tabular = true, maxLines = 1)
                if (d.froth != null) JugBar(d.milkMl, profile.jugMinMl, frothMax)
                else Txt(stringResource(R.string.my_milk_cold_note), size = 14.sp, color = c.mute, maxLines = 1)
            }
            RoundButton("+", stringResource(R.string.my_more_milk), repeat = true, size = 60.dp) { set(d.copy(milkMl = (d.milkMl + 10).coerceAtMost(milkMax))) }
        }
        if (profile.frothMode == com.luxe.companion.data.machine.FrothMode.AUTO) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Lab(stringResource(R.string.my_q_milk_type), Modifier.padding(end = 6.dp))
                Pill(stringResource(R.string.my_dairy), on = !d.plant) { set(d.copy(plant = false)) }
                Pill(stringResource(R.string.my_plant), on = d.plant) { set(d.copy(plant = true)) }
            }
        }
    }
}

/** Where the amount sits between the jug's MIN and MAX lines. */
@Composable
private fun JugBar(ml: Int, min: Int, max: Int) {
    val c = LocalLuxe.current
    val top = max + 40f
    BoxWithConstraints(Modifier.fillMaxWidth().height(30.dp)) {
        val w = maxWidth
        Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(c.track))
        Box(Modifier.width(w * (ml / top).coerceIn(0f, 1f)).height(10.dp).clip(RoundedCornerShape(5.dp)).background(c.fill))
        for ((v, res) in listOf(min to R.string.my_jug_min, max to R.string.my_jug_max)) {
            val x = w * (v / top)
            Box(Modifier.offset(x = x - 1.dp, y = (-3).dp).width(2.dp).height(16.dp).background(c.tick2))
            Txt(stringResource(res, v), Modifier.offset(x = x - 60.dp, y = 15.dp).width(120.dp), size = 12.sp, color = c.mute, align = TextAlign.Center, maxLines = 1)
        }
    }
}

/** In the glass (syrups, sauces, ice) or on top: tiles to pick any of; a picked measured one shows its teaspoons. */
@Composable
private fun ExtrasPage(d: MyDrink, top: Boolean, set: (MyDrink) -> Unit) {
    val list = if (top) d.top else d.cup
    fun put(l: List<Extra>) = set(if (top) d.copy(top = l) else d.copy(cup = l))
    Lab(stringResource(if (top) R.string.my_q_top else R.string.my_q_glass))
    val kinds = ExtraKind.entries.filter { it != ExtraKind.OTHER && if (top) it.onTop else it.inCup }
    val tiles = buildList<@Composable RowScope.() -> Unit> {
        if (top) add { Choice(stringResource(R.string.my_x_nothing), null, list.isEmpty()) { put(emptyList()) } }
        kinds.forEach { k ->
            add {
                val e = list.firstOrNull { it.kind == k }
                ExtraTile(k, e, onToggle = { put(if (e == null) list + Extra(k) else list - e) }, onAmount = { t -> put(list.map { if (it.kind == k) it.copy(tsp = t) else it }) })
            }
        }
        if (!top) add { Choice(stringResource(R.string.my_x_ice), stringResource(R.string.my_x_ice_sub), d.ice) { set(d.copy(ice = !d.ice)) } }
        add {
            val e = list.firstOrNull { it.kind == ExtraKind.OTHER }
            OtherTile(e, onToggle = { put(if (e == null) list + Extra(ExtraKind.OTHER) else list - e) }, onText = { t -> put(list.map { if (it.kind == ExtraKind.OTHER) it.copy(text = t) else it }) })
        }
    }
    // The rows share the height down to the buttons (owner, 2026-12-15: the cards were short, space was left over).
    Column(Modifier.fillMaxSize().padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth().weight(1f).heightIn(max = 150.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { it() }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun RowScope.ExtraTile(k: ExtraKind, e: Extra?, onToggle: () -> Unit, onAmount: (Int) -> Unit) {
    val name = stringResource(k.nameRes).replaceFirstChar { it.uppercase() }
    if (e == null || !k.measured) {
        Choice(name, null, e != null, onClick = onToggle)
        return
    }
    TileBox(true, Modifier.weight(1f)) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
            H(name, 17.sp, Modifier.press(onClick = onToggle).padding(horizontal = 8.dp), maxLines = 1, minSize = 12.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                RoundButton("−", stringResource(R.string.my_less_x, name), size = 38.dp) { onAmount((e.tsp - 1).coerceAtLeast(1)) }
                H(pluralStringResource(R.plurals.my_tsp, e.tsp, e.tsp), 16.sp, Modifier.width(46.dp), maxLines = 1, minSize = 11.sp, align = TextAlign.Center)
                RoundButton("+", stringResource(R.string.my_more_x, name), size = 38.dp) { onAmount((e.tsp + 1).coerceAtMost(12)) }
            }
        }
    }
}

/** "Your own": picked, it becomes a field for the owner's words. */
@Composable
private fun RowScope.OtherTile(e: Extra?, onToggle: () -> Unit, onText: (String) -> Unit) {
    val c = LocalLuxe.current
    if (e == null) {
        Choice("+ " + stringResource(R.string.my_other_title), stringResource(R.string.my_other_hint), false, onClick = onToggle)
        return
    }
    val focus = remember { FocusRequester() }
    val inspection = LocalInspectionMode.current
    TileBox(true, Modifier.weight(1f)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Lab(stringResource(R.string.my_other_title), Modifier.weight(1f), color = c.acc)
                Txt("✕", Modifier.press(onClick = onToggle).padding(horizontal = 6.dp), size = 15.sp, color = c.mute)
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (e.text.isEmpty()) Txt(stringResource(R.string.my_other_hint), size = 15.sp, color = c.mute, maxLines = 2)
                BasicTextField(
                    value = e.text,
                    onValueChange = { onText(it.take(40)) },
                    textStyle = TextStyle(color = c.ink, fontSize = 15.sp, fontFamily = DmSans, fontWeight = FontWeight.Medium),
                    cursorBrush = SolidColor(c.acc),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxSize().focusRequester(focus),
                )
            }
        }
    }
    if (!inspection) LaunchedEffect(Unit) { if (e.text.isEmpty()) runCatching { focus.requestFocus() } }
}

@Composable
private fun NamePage(d: MyDrink, set: (MyDrink) -> Unit) {
    val c = LocalLuxe.current
    val focusManager = LocalFocusManager.current
    val focus = remember { FocusRequester() }
    val inspection = LocalInspectionMode.current
    Lab(stringResource(R.string.my_q_name))
    Box(
        Modifier.fillMaxWidth().height(66.dp).clip(RoundedCornerShape(20.dp)).background(c.well)
            .border(1.5.dp, c.acc, RoundedCornerShape(20.dp)).padding(horizontal = 20.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (d.name.isEmpty()) Txt(stringResource(R.string.my_name_hint), size = 24.sp, color = c.mute, maxLines = 1)
        BasicTextField(
            value = d.name,
            onValueChange = { set(d.copy(name = it.take(32))) },
            singleLine = true,
            textStyle = TextStyle(color = c.ink, fontSize = 24.sp, fontFamily = Jakarta, fontWeight = FontWeight.Bold),
            cursorBrush = SolidColor(c.acc),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )
    }
    if (!inspection) LaunchedEffect(Unit) { if (d.name.isEmpty()) runCatching { focus.requestFocus() } }
}

/* ------------------------------------------------------------------ tiles */

@Composable
private fun TileBox(on: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier.fillMaxHeight().clip(shape)
            .then(if (on) Modifier.background(c.fill.copy(alpha = .16f)).border(2.dp, c.fill, shape) else Modifier.glass(shape)),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** A big choice: a word, maybe a line under it; picked = amber rim. */
@Composable
private fun RowScope.Choice(label: String, sub: String?, on: Boolean, labelSize: TextUnit = 17.sp, onClick: () -> Unit) {
    val c = LocalLuxe.current
    TileBox(on, Modifier.weight(1f).press(onClick = onClick)) {
        Column(Modifier.padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            H(label, labelSize, maxLines = 2, minSize = 11.sp, align = TextAlign.Center)
            if (sub != null) Txt(sub, size = 13.sp, color = c.mute, maxLines = 1, minSize = 10.sp, align = TextAlign.Center)
        }
    }
}

/* ------------------------------------------------------------------ lines */

@Composable
private fun coffeeLine(d: MyDrink): String = d.base?.let { MachineFacts.drink(it) }?.let { com.luxe.companion.ui.components.drinkName(it) }
    ?: stringResource(R.string.my_coffee_none)

@Composable
private fun milkLine(d: MyDrink): String = if (!d.hasMilk) stringResource(R.string.my_milk_none) else listOfNotNull(
    (d.froth?.let { stringResource(it.nameRes) } ?: stringResource(R.string.my_milk_cold)).replaceFirstChar { it.uppercase() },
    stringResource(R.string.value_ml, d.milkMl.toString()).replace(' ', ' '),
    if (d.plant) stringResource(R.string.my_plant).lowercase() else null,
).joinToString(" · ")

@Composable
private fun glassLine(d: MyDrink): String = (d.cup.map { extraText(it) }.filter { it.isNotEmpty() } + listOfNotNull(if (d.ice) stringResource(R.string.my_x_ice).lowercase() else null))
    .joinToString(" · ").replaceFirstChar { it.uppercase() }.ifEmpty { stringResource(R.string.my_x_nothing) }

@Composable
private fun topLine(d: MyDrink): String = d.top.map { extraText(it) }.filter { it.isNotEmpty() }
    .joinToString(" · ").replaceFirstChar { it.uppercase() }.ifEmpty { stringResource(R.string.my_x_nothing) }

/** "18 g → 45 ml" for an espresso, "216 ml" for an americano. */
@Composable
private fun baseSpec(b: Drink): String {
    val out = b.outputMl[b.defaultStrength] ?: b.outputMl.values.firstOrNull()
    return when {
        b.kind == DrinkKind.AMERICANO && out != null -> stringResource(R.string.value_ml, num(out))
        b.doseG != null && out != null -> stringResource(R.string.value_g, num(b.doseG)) + " → " + stringResource(R.string.value_ml, num(out))
        else -> ""
    }
}
