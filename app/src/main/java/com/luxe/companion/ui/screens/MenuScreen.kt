package com.luxe.companion.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.luxe.companion.ui.components.fitOneLine
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.data.Ingredient
import com.luxe.companion.data.MenuKind
import com.luxe.companion.data.Pantry
import com.luxe.companion.data.Shelf
import com.luxe.companion.data.machine.Category
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.MyDrinks
import com.luxe.companion.ui.components.DrinkGlass
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.LinkAction
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.drinkName
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.glassOf
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.Jakarta
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LocalMachineProfile
import kotlinx.coroutines.launch

/** Every composed drink this machine can make: the manual's recipes, the community's and the owner's own. */
@Composable
fun menuDrinks(): List<Drink> {
    val profile = LocalMachineProfile.current
    val mine = MyDrinks.all
    return remember(profile, mine) {
        mine.filter { profile.supports(it) } +
            MachineFacts.drinksIn(Category.RECIPES, profile) + MachineFacts.drinksIn(Category.COMMUNITY, profile)
    }
}

/** "4 more with vanilla syrup · 2 with chai": the quiet line at the end of the Menu, or null when nothing waits. */
@Composable
private fun unlockLine(unlocks: List<Pair<Ingredient, List<Drink>>>): String? {
    if (unlocks.isEmpty()) return null
    val parts = unlocks.take(2).mapIndexed { i, (ing, ds) ->
        val name = stringResource(ing.nameRes).lowercase()
        if (i == 0) stringResource(R.string.menu_more_with, ds.size, name) else stringResource(R.string.menu_with, ds.size, name)
    }
    return parts.joinToString(" · ").replaceFirstChar { it.uppercase() }
}

/**
 * The Menu (owner, 2026-12-15, revised after the first test on the dock): opens in place on Home, under the same
 * chip bar, and scrolls sideways like every other list. Drinks are grouped by kind, never by source; a row of small
 * kind chips jumps to a group and follows the scroll. Drinks missing an ingredient are hidden; the last card says what
 * would bring some back and opens the unlock view.
 */
@Composable
fun MenuPanel(
    vm: LuxeViewModel, modifier: Modifier, onDrink: (Drink) -> Unit, onInventory: () -> Unit, onUnlock: () -> Unit,
    onNewDrink: () -> Unit = {},
) {
    val c = LocalLuxe.current
    val settings by vm.settings.collectAsState()
    val all = menuDrinks()
    val have = remember(settings) { Pantry.have(settings) }
    val shown = all.filter { Pantry.missing(it, have).isEmpty() }
    val unlocks = remember(all, have) { Pantry.unlocks(all, have) }
    val sections = MenuKind.entries.map { k -> k to shown.filter { Pantry.kind(it) == k } }.filter { it.second.isNotEmpty() }
    // Columns of two tiles; each kind starts a new column so a chip can jump to it.
    val columns = sections.flatMap { (k, ds) -> ds.chunked(2).map { k to it } }
    // Item 0 is the tile for a new drink of your own ("Mine" moved here from Home, 2026-12-15).
    val startCol = sections.map { (k, _) -> 1 + columns.indexOfFirst { it.first == k } }
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val current by remember(columns) {
        derivedStateOf { columns.getOrNull(state.firstVisibleItemIndex - 1)?.first ?: sections.firstOrNull()?.first }
    }
    val gap = 12.dp
    val pad = 14.dp

    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().height(40.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(sections.size) { i ->
                    val (k, ds) = sections[i]
                    KindChip(stringResource(k.nameRes), ds.size, k == current) {
                        scope.launch { state.animateScrollToItem(startCol[i]) }
                    }
                }
            }
        }
        if (shown.isEmpty()) {
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
                PantryCard(have.size, unlocks, Modifier.weight(1f).fillMaxHeight(), onInventory, onUnlock, empty = true)
                NewDrinkTile(Modifier.width(220.dp).fillMaxHeight(), onNewDrink)
            }
            return@Column
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val density = LocalDensity.current
            val tileW = (maxWidth - gap * 3) / 3.4f
            val textW = with(density) { (tileW - pad * 2).roundToPx() }
            val names = shown.map { drinkName(it) }
            val specs = shown.map { tileSpec(it).text }
            val nameOne = fitOneLine(names, textW, 17.sp, 15.sp)
            val nameSize = nameOne ?: 16.sp
            val nameLines = if (nameOne != null) 1 else 2
            val specOne = fitOneLine(specs, textW, 14.sp, 13.sp, heading = false)
            val specSize = specOne ?: 14.sp
            val specLines = if (specOne != null) 1 else 2
            val tileH = (maxHeight - gap) / 2
            val textH = (nameSize.value * 1.15f * nameLines).dp + 3.dp + (specSize.value * 1.25f * specLines).dp
            val stage = tileH - 12.dp - 14.dp - textH - 6.dp
            val tallest = shown.maxOfOrNull { glassOf(it).h } ?: 1f
            val scale = ((stage.value - 14f) / tallest).coerceIn(.4f, 1.25f)
            val back = state.canScrollBackward
            val more = state.canScrollForward
            LazyRow(
                Modifier.fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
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
                state = state,
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                item(key = "pantry") { PantryCard(have.size, unlocks, Modifier.width(tileW * 1.4f).fillMaxHeight(), onInventory, onUnlock) }
                item(key = "new") { NewDrinkTile(Modifier.width(tileW * .8f).fillMaxHeight(), onNewDrink) }
                itemsIndexed(columns, key = { _, col -> col.second.first().id }) { ci, (_, col) ->
                    Column(Modifier.width(tileW).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                        col.forEachIndexed { k, d ->
                            DrinkTile(
                                d, (ci * 2 + k) % 8, scale, nameSize, nameLines, specSize, specLines,
                                Modifier.fillMaxWidth().weight(1f), eyebrow = stringResource(Pantry.source(d).nameRes),
                            ) { onDrink(d) }
                        }
                        if (col.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** A small kind chip of the Menu: name and count; lit while its group is in view. */
@Composable
private fun KindChip(label: String, count: Int, on: Boolean, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .press(onClick = onClick)
            .height(40.dp)
            .then(if (on) Modifier.clip(shape).background(c.inv) else Modifier.glass(shape))
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(label, size = 15.sp, weight = FontWeight.SemiBold, color = if (on) c.onInv else c.ink, maxLines = 1)
        H(count.toString(), 14.sp, color = if (on) c.acc else c.mute, tabular = true, maxLines = 1)
    }
}

/**
 * My inventory and One item away in one card, first in the Menu (owner, 2026-12-16: "they talk about the same thing").
 * How many items are ticked, what one more would bring back, and both ways in.
 */
@Composable
private fun PantryCard(
    ticked: Int, unlocks: List<Pair<Ingredient, List<Drink>>>, modifier: Modifier,
    onInventory: () -> Unit, onUnlock: () -> Unit, empty: Boolean = false,
) {
    val c = LocalLuxe.current
    Column(modifier.glass(24.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Lab(stringResource(R.string.menu_inventory), Modifier.weight(1f), color = c.acc)
            Txt(stringResource(R.string.inv_count, ticked), size = 14.sp, color = c.mute, maxLines = 1, minSize = 12.sp)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val line = unlockLine(unlocks)
            if (!empty && line != null) Txt(stringResource(R.string.unlock_title), size = 14.sp, color = c.mute, maxLines = 1)
            Txt(
                if (empty) stringResource(R.string.menu_empty) else line ?: stringResource(R.string.unlock_none),
                size = 17.sp, weight = FontWeight.SemiBold, color = c.ink, lineHeight = 23.sp, minSize = 14.sp,
            )
        }
        Ghost(stringResource(R.string.inv_edit), height = 48.dp, icon = Icons.ShoppingList, onClick = onInventory)
        if (unlocks.isNotEmpty()) LinkAction(stringResource(R.string.menu_unlock), onClick = onUnlock)
    }
}

/**
 * One item away (owner, 2026-12-15): each ingredient that would bring hidden drinks onto the Menu, most drinks first,
 * with "I have it" that ticks it in My inventory.
 */
@Composable
fun UnlockScreen(vm: LuxeViewModel, onBack: () -> Unit, onInventory: () -> Unit) {
    val c = LocalLuxe.current
    val settings by vm.settings.collectAsState()
    val all = menuDrinks()
    val have = remember(settings) { Pantry.have(settings) }
    val unlocks = remember(all, have) { Pantry.unlocks(all, have) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            BackButton(onBack)
            Spacer(Modifier.width(12.dp))
            H(stringResource(R.string.unlock_title), 26.sp, maxLines = 1)
            Spacer(Modifier.width(14.dp))
            Txt(stringResource(R.string.unlock_sub), Modifier.weight(1f), size = 14.sp, color = c.mute, maxLines = 1, minSize = 12.sp)
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (unlocks.isEmpty()) item { Txt(stringResource(R.string.unlock_none), size = 16.sp, color = c.soft) }
            items(unlocks, key = { it.first.id }) { (ing, ds) ->
                Row(
                    Modifier.fillMaxWidth().glass(22.dp).padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(52.dp).clip(CircleShape).background(c.chip), contentAlignment = Alignment.Center) {
                        H("+${ds.size}", 18.sp, color = c.acc, tabular = true, maxLines = 1)
                    }
                    Column(Modifier.weight(1f)) {
                        H(stringResource(ing.nameRes), 20.sp, maxLines = 1, minSize = 15.sp)
                        Txt(ds.map { drinkName(it) }.joinToString(" · "), size = 14.sp, color = c.soft, maxLines = 2)
                    }
                    Ghost(stringResource(R.string.unlock_have), icon = Icons.Check) { vm.put(ing.key, "1") }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Txt(stringResource(R.string.unlock_foot), Modifier.weight(1f), size = 14.sp, color = c.mute, maxLines = 2)
            LinkAction(stringResource(R.string.menu_inventory), onClick = onInventory)
        }
    }
}

/**
 * My inventory: generic ingredients in three groups, a tick each; a long press adds a brand or a note. The coffee in
 * the hopper heads the list as one read-only row that opens Beans.
 */
@OptIn(ExperimentalFoundationApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun InventoryScreen(vm: LuxeViewModel, onBack: () -> Unit, onBeans: () -> Unit) {
    val c = LocalLuxe.current
    val settings by vm.settings.collectAsState()
    val have = remember(settings) { Pantry.have(settings) }
    val bean by vm.activeBean.collectAsState()
    var editing by remember { mutableStateOf<Ingredient?>(null) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                BackButton(onBack)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    H(stringResource(R.string.inv_title), 26.sp, maxLines = 1)
                    Txt(stringResource(R.string.inv_sub), size = 14.sp, color = c.mute, maxLines = 1, minSize = 12.sp)
                }
                // The coffee in use: read-only here, Beans owns it.
                Row(
                    Modifier.width(300.dp).height(52.dp).press(onClick = onBeans).glass(26.dp).padding(start = 10.dp, end = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val day = bean?.let { beanDay(it) }
                    FreshRing(if (day == null) 0f else day.toFloat() / BrewPrefs.BEAN_OK_DAYS, 30.dp)
                    Column(Modifier.weight(1f)) {
                        Lab(stringResource(R.string.inv_bean))
                        Txt(
                            listOfNotNull(bean?.name ?: stringResource(R.string.bean_none), day?.let { stringResource(R.string.bean_day_of, it, BrewPrefs.BEAN_OK_DAYS) })
                                .joinToString(" · "),
                            size = 14.sp, weight = FontWeight.SemiBold, maxLines = 1, minSize = 12.sp,
                        )
                    }
                    LuxeIcon(Icons.Arrow, 16.dp, c.mute)
                }
            }
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (shelf in Shelf.entries) {
                    Column(
                        Modifier.weight(if (shelf == Shelf.EXTRAS) 1.5f else 1f).fillMaxHeight().glass(22.dp)
                            .padding(12.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Lab(stringResource(shelf.nameRes), Modifier.padding(start = 6.dp, bottom = 2.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (ing in Ingredient.entries.filter { it.shelf == shelf }) {
                                TickChip(
                                    stringResource(ing.nameRes), Pantry.note(settings, ing), ing in have,
                                    onTap = { vm.put(ing.key, if (ing in have) "0" else "1") },
                                    onLong = { editing = ing },
                                )
                            }
                        }
                    }
                }
            }
        }
        editing?.let { ing ->
            NoteEditor(
                stringResource(ing.nameRes), Pantry.note(settings, ing).orEmpty(),
                onSave = { vm.put(ing.noteKey, it.trim()); if (it.isNotBlank()) vm.put(ing.key, "1"); editing = null },
                onDismiss = { editing = null },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TickChip(label: String, note: String?, on: Boolean, onTap: () -> Unit, onLong: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .height(if (note != null) 48.dp else 40.dp)
            .clip(shape)
            .combinedClickable(remember { MutableInteractionSource() }, null, onLongClick = onLong, onClick = onTap)
            .then(if (on) Modifier.background(c.inv) else Modifier.border(1.dp, c.line, shape))
            .padding(start = 6.dp, end = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(28.dp).clip(CircleShape).background(if (on) c.fill else c.chip),
            contentAlignment = Alignment.Center,
        ) { if (on) LuxeIcon(Icons.Check, 16.dp, c.onFill) }
        Column {
            Txt(label, size = 15.sp, weight = FontWeight.SemiBold, color = if (on) c.onInv else c.soft, maxLines = 1)
            if (note != null) Txt(note, size = 12.sp, color = if (on) c.onInv.copy(alpha = .7f) else c.mute, maxLines = 1)
        }
    }
}

@Composable
private fun NoteEditor(title: String, start: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val c = LocalLuxe.current
    var text by remember { mutableStateOf(start) }
    Box(
        Modifier.fillMaxSize().background(c.bg0.copy(alpha = .72f)).press(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.width(460.dp).press { }.glass(26.dp).background(c.bg0.copy(alpha = .6f)).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            H(title, 22.sp, maxLines = 1)
            Box(
                Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(18.dp)).background(c.well)
                    .border(1.dp, c.line, RoundedCornerShape(18.dp)).padding(horizontal = 18.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (text.isEmpty()) Txt(stringResource(R.string.inv_note_hint), size = 18.sp, color = c.mute)
                BasicTextField(
                    value = text,
                    onValueChange = { text = it.take(32) },
                    singleLine = true,
                    textStyle = TextStyle(color = c.ink, fontSize = 18.sp, fontFamily = Jakarta, fontWeight = FontWeight.Bold),
                    cursorBrush = SolidColor(c.acc),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSave(text) }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Spacer(Modifier.weight(1f))
                Ghost(stringResource(R.string.inv_note_clear)) { onSave("") }
                Ghost(stringResource(R.string.inv_note_save), icon = Icons.Check) { onSave(text) }
            }
        }
    }
}

/** Round glass "back" button at the start of a sub-screen's header. */
@Composable
internal fun BackButton(onBack: () -> Unit) {
    val c = LocalLuxe.current
    val desc = stringResource(R.string.rc_back)
    Box(
        Modifier.size(48.dp).semantics { contentDescription = desc }.press(onClick = onBack).glass(CircleShape),
        contentAlignment = Alignment.Center,
    ) { LuxeIcon(Icons.Back, 20.dp, c.ink) }
}
