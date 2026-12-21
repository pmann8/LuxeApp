package com.luxe.companion.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.BeanMeta
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.data.RoastLevel
import com.luxe.companion.data.db.BeanEntity
import com.luxe.companion.data.machine.Basket
import com.luxe.companion.data.machine.BrewTemp
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.ui.components.CardHead
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.Gap
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.NoteCard
import com.luxe.companion.ui.components.NumberDisc
import com.luxe.companion.ui.components.Pill
import com.luxe.companion.ui.components.RoundIcon
import com.luxe.companion.ui.components.Segmented
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.RoundButton
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.fadeBottom
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.Jakarta
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LocalMachineProfile
import java.time.LocalDate

/** What the right-hand editor is doing; null shows the overview. */
private sealed interface BeanEdit {
    data object New : BeanEdit
    data class Bag(val bean: BeanEntity) : BeanEdit
    data class Edit(val bean: BeanEntity) : BeanEdit
    data class Switch(val bean: BeanEntity) : BeanEdit
}

@Composable
fun BeansScreen(vm: LuxeViewModel, startIn: String? = null, onDrink: (Drink) -> Unit) {
    val beans by vm.beans.collectAsState()
    val active by vm.activeBean.collectAsState()
    val settings by vm.settings.collectAsState()
    val shots by vm.shots.collectAsState()
    // [startIn] "bag" or "new": start on that editor (screenshot tests).
    var edit by remember {
        mutableStateOf<BeanEdit?>(
            when (startIn) {
                "bag" -> active?.let { BeanEdit.Bag(it) }
                "new" -> BeanEdit.New
                "edit" -> active?.let { BeanEdit.Edit(it) }
                else -> null
            },
        )
    }

    // First visit with no beans at all: go straight to adding the one in the hopper.
    LaunchedEffect(beans.isEmpty(), active) {
        if (beans.isEmpty() && active == null && edit == null) edit = BeanEdit.New
    }

    AnimatedContent(
        targetState = edit,
        transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(90)) },
        label = "beanEdit",
    ) { e ->
        if (e == null) {
            Overview(
                vm, beans, active, settings,
                settled = active?.let { b -> BrewPrefs.settlingDone(b, settings, shots) },
                onDrink = onDrink,
                onEdit = { edit = it },
            )
        } else {
            Editor(vm, e, settings, canCancel = beans.isNotEmpty(), onSwitch = { edit = it }) { edit = null }
        }
    }
}

/* ======================= overview ======================= */

@Composable
private fun Overview(
    vm: LuxeViewModel,
    beans: List<BeanEntity>,
    active: BeanEntity?,
    settings: Map<String, String>,
    settled: Int?,
    onDrink: (Drink) -> Unit,
    onEdit: (BeanEdit) -> Unit,
) {
    // A page that scrolls (owner, 2026-12-12: "too cramped"): the coffee in use and its grind fill the first
    // view, the other coffees follow below. "Nuovo sacchetto" lives in the coffee's own editor now.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val first = maxHeight
        Column(
            Modifier.fillMaxSize().fadeBottom(.92f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(Modifier.fillMaxWidth().height(first - 34.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                CurrentBean(vm, active, settings, Modifier.width(330.dp).fillMaxHeight(), onEdit)
                GrindGrid(active, settings, settled, Modifier.weight(1f).fillMaxHeight(), onDrink)
            }
            Column(
                Modifier.fillMaxWidth().glass(24.dp).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Lab(stringResource(R.string.beans_list), Modifier.padding(start = 4.dp))
                val rows: List<BeanEntity?> = beans + listOf(null)
                rows.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { b ->
                            val cell = Modifier.weight(1f).fillMaxHeight()
                            if (b == null) AddItem(cell) { onEdit(BeanEdit.New) }
                            else {
                                val meta = BeanMeta.of(settings, b.id)
                                BeanItem(b, meta, vm.beanPhoto(meta.photo), cell) { onEdit(if (b.active) BeanEdit.Edit(b) else BeanEdit.Switch(b)) }
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** Hero card of the coffee in the hopper: name, freshness ring, its _h06. */
@Composable
private fun CurrentBean(vm: LuxeViewModel, active: BeanEntity?, settings: Map<String, String>, modifier: Modifier, onEdit: (BeanEdit) -> Unit) {
    val c = LocalLuxe.current
    Column(
        modifier
            .glass(24.dp)
            .padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 16.dp),
    ) {
        CardHead(stringResource(R.string.beans_current), Modifier.height(36.dp)) {
            if (active != null) RoundIcon(Icons.Edit, stringResource(R.string.beans_edit), size = 36.dp) { onEdit(BeanEdit.Edit(active)) }
        }
        if (active == null) {
            H(stringResource(R.string.bean_none), 24.sp, maxLines = 2)
            Gap(h = 10.dp)
            Txt(stringResource(R.string.beans_empty_body), size = 16.sp, color = c.soft, lineHeight = 22.sp)
            Spacer(Modifier.weight(1f))
            Cta(stringResource(R.string.beans_add_short), Modifier.fillMaxWidth()) { onEdit(BeanEdit.New) }
            return@Column
        }
        val meta = BeanMeta.of(settings, active.id)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            BagThumb(vm.beanPhoto(meta.photo), meta.roastLevel, 44.dp, 54.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                H(active.name, 22.sp, maxLines = 2, modifier = Modifier.padding(end = 4.dp), minSize = 16.sp)
                MetaLine(meta, 14.sp)
            }
        }
        meta.notes?.let { Txt(it, Modifier.padding(top = 6.dp), size = 14.sp, color = c.soft, maxLines = 1) }
        Gap(h = 10.dp)
        FreshRow(active)
        Spacer(Modifier.weight(1f))
        val scope = BrewPrefs.scope(active)
        val profile = LocalMachineProfile.current
        Lab(profile.codes(stringResource(R.string.beans_temp)), Modifier.padding(bottom = 8.dp))
        TempPills(BrewPrefs.temp(settings, scope)) { vm.put(BrewPrefs.tempKey(scope), it.name) }
        Txt(
            stringResource(if (profile.hasTempButton) R.string.brew_temp_how_button else R.string.beans_temp_hint),
            Modifier.padding(top = 8.dp),
            size = 14.sp,
            color = c.mute,
            lineHeight = 19.sp,
        )
    }
}

@Composable
private fun FreshRow(bean: BeanEntity) {
    val c = LocalLuxe.current
    val day = beanDay(bean)
    val max = BrewPrefs.BEAN_OK_DAYS
    val stale = day != null && day > max
    val target = if (day == null) 0f else (day.toFloat() / max).coerceIn(0f, 1f)
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(target) { sweep.animateTo(target, tween(900)) }
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(88.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val w = 9.dp.toPx()
                val tl = Offset(w / 2, w / 2)
                val sz = Size(size.width - w, size.height - w)
                drawArc(c.track, 0f, 360f, false, tl, sz, style = Stroke(w))
                if (sweep.value > 0f) {
                    drawArc(if (stale) c.bit else c.fill, -90f, 360f * sweep.value, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                H(day?.toString() ?: "—", 26.sp, tabular = true, maxLines = 1)
                Txt(stringResource(R.string.beans_ring_of, max), size = 13.sp, color = c.mute, maxLines = 1)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (day == null) {
                Lab(stringResource(R.string.beans_roasted))
                H("—", 20.sp, maxLines = 1, color = c.mute)
                Txt(stringResource(R.string.roast_unknown_short), size = 14.sp, color = c.mute, lineHeight = 18.sp)
            } else {
                Lab(stringResource(R.string.beans_roasted))
                H(roastLabel(bean.roastEpochDay, LocalAppLocale.current), 20.sp, maxLines = 1)
                Txt(
                    if (stale) stringResource(R.string.beans_stale_short, max)
                    else stringResource(R.string.beans_fresh_short, max, MachineFacts.BEAN_FRESH_DAYS),
                    size = 14.sp, color = if (stale) c.acc else c.mute, lineHeight = 18.sp,
                )
            }
        }
    }
}

@Composable
private fun TempPills(value: BrewTemp, onPick: (BrewTemp) -> Unit) {
    Segmented(
        BrewTemp.entries.map { it.label },
        BrewTemp.entries.indexOf(value),
        Modifier.fillMaxWidth(),
        fill = true,
    ) { onPick(BrewTemp.entries[it]) }
}

/**
 * Grind per drink for this coffee, as a drink × basket grid: the big number is "my grind" (the machine's
 * recommended while none is set), the caption the machine's. Every cell has the same size; tap opens the guide.
 */
@Composable
private fun GrindGrid(active: BeanEntity?, settings: Map<String, String>, settled: Int?, modifier: Modifier, onDrink: (Drink) -> Unit) {
    val c = LocalLuxe.current
    val profile = LocalMachineProfile.current
    val scope = BrewPrefs.scope(active)
    val families = buildList {
        add(R.string.beans_fam_espresso to DrinkKind.ESPRESSO)
        if (profile.hasAmericano) add(R.string.beans_fam_americano to DrinkKind.AMERICANO)
        if (profile.hasColdPressed) add(R.string.beans_fam_cold to DrinkKind.COLD_PRESSED)
    }
    val baskets = buildList {
        if (profile.hasSingleBasket) add(Basket.SINGLE to R.string.beans_col_single)
        add(Basket.DOUBLE to R.string.beans_col_double)
        if (profile.hasQuadBasket) add(Basket.LUXE to R.string.beans_col_quad)
    }
    Column(
        modifier
            .glass(24.dp)
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        CardHead(stringResource(R.string.beans_grind), Modifier.padding(start = 2.dp)) {
            LuxeIcon(Icons.Dial, 15.dp, c.mute)
            Gap(w = 5.dp)
            Txt(stringResource(R.string.beans_legend_machine), size = 13.sp, weight = FontWeight.Medium, color = c.mute, maxLines = 1)
        }
        if (settled != null && settled < BrewPrefs.SETTLING_SHOTS) {
            NoteCard(
                stringResource(R.string.beans_settling_short, settled, BrewPrefs.SETTLING_SHOTS),
                Modifier.padding(top = 10.dp), inline = true, size = 14.sp,
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(top = 10.dp)) {
            val gap = 6.dp
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    baskets.forEach { (_, colRes) ->
                        Txt(stringResource(colRes), Modifier.weight(1f), size = 14.sp, weight = FontWeight.SemiBold, color = c.mute, align = TextAlign.Center, maxLines = 1)
                    }
                }
                families.forEach { (name, kind) ->
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Txt(stringResource(name), Modifier.padding(start = 2.dp), size = 15.sp, weight = FontWeight.Bold, color = c.soft, maxLines = 1)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                            baskets.forEach { (b, _) ->
                                val d = MachineFacts.DRINKS.firstOrNull {
                                    it.kind == kind && it.basket == b && !it.id.startsWith("ristretto_") && !it.id.startsWith("lungo_") && profile.supports(it)
                                }
                                if (d == null) Spacer(Modifier.weight(1f))
                                else GrindCell(
                                    mine = BrewPrefs.mine(settings, scope, d.id, profile.grindMax),
                                    rec = BrewPrefs.rec(settings, scope, d.id, profile.grindMax),
                                    modifier = Modifier.weight(1f),
                                ) { onDrink(d) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GrindCell(mine: Int?, rec: Int?, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(16.dp)
    val set = mine != null || rec != null
    Column(
        modifier
            .press(onClick = onClick)
            .height(62.dp)
            .clip(shape)
            .background(if (set) c.chip else Color.Transparent)
            .border(1.dp, c.line, shape),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (!set) {
            H("—", 22.sp, color = c.mute, maxLines = 1)
            Txt(stringResource(R.string.beans_cell_set), size = 14.sp, weight = FontWeight.SemiBold, color = c.acc, maxLines = 1)
        } else {
            H((mine ?: rec).toString(), 24.sp, tabular = true, maxLines = 1, color = if (mine != null) c.ink else c.soft)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                LuxeIcon(Icons.Dial, 13.dp, c.mute)
                Txt(rec?.toString() ?: "?", size = 14.sp, weight = FontWeight.SemiBold, color = c.mute, maxLines = 1)
            }
        }
    }
}

@Composable
private fun BeanItem(b: BeanEntity, meta: BeanMeta, photo: Any?, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(18.dp)
    val day = beanDay(b)
    Row(
        modifier
            .press(onClick = onClick)
            .clip(shape)
            .background(if (b.active) c.hover else c.chip)
            .border(1.dp, if (b.active) c.acc.copy(alpha = .6f) else c.line, shape)
            .padding(start = 10.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BagThumb(photo, meta.roastLevel, 34.dp, 42.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Txt(b.name, size = 15.sp, weight = FontWeight.Bold, maxLines = 2, lineHeight = 19.sp)
            (meta.roaster ?: meta.notes)?.let { Txt(it, size = 13.sp, color = c.soft, maxLines = 1) }
            Txt(
                when {
                    b.active && day != null -> stringResource(R.string.beans_in_use_day, day)
                    b.active -> stringResource(R.string.beans_in_use)
                    day != null -> stringResource(R.string.beans_day, day)
                    else -> stringResource(R.string.roast_unknown_list)
                },
                size = 14.sp, color = if (b.active) c.acc else c.mute, maxLines = 1,
            )
        }
        FreshRing(
            if (day == null) 0f else day.toFloat() / BrewPrefs.BEAN_OK_DAYS,
            size = 26.dp,
            stale = day != null && day > BrewPrefs.BEAN_OK_DAYS,
        )
    }
}

/** "Roaster · origin" with the roast level as a small pill in its colour. */
@Composable
private fun MetaLine(meta: BeanMeta, size: androidx.compose.ui.unit.TextUnit) {
    val c = LocalLuxe.current
    val text = listOfNotNull(meta.roaster, meta.origin).joinToString(" · ")
    if (text.isEmpty() && meta.roastLevel == null) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        meta.roastLevel?.let { r ->
            val shape = RoundedCornerShape(10.dp)
            Row(
                Modifier.height(22.dp).clip(shape).background(c.chip).border(1.dp, c.line, shape).padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(roastTint(r) ?: c.mute))
                Txt(stringResource(r.nameRes), size = 13.sp, weight = FontWeight.SemiBold, color = c.soft, maxLines = 1)
            }
        }
        if (text.isNotEmpty()) Txt(text, Modifier.weight(1f, fill = false), size = size, color = c.mute, maxLines = 1)
    }
}

/** Last row of the list: another coffee. */
@Composable
private fun AddItem(modifier: Modifier, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier
            .press(onClick = onClick)
            .heightIn(min = 64.dp)
            .clip(shape)
            .border(1.dp, c.line, shape)
            .padding(start = 12.dp, end = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(c.chip), contentAlignment = Alignment.Center) {
            LuxeIcon(Icons.Plus, 16.dp, c.acc)
        }
        Txt(stringResource(R.string.beans_add_other), size = 15.sp, weight = FontWeight.SemiBold, color = c.soft, maxLines = 1)
    }
}

/* ======================= editor ======================= */

@Composable
private fun Editor(vm: LuxeViewModel, e: BeanEdit, settings: Map<String, String>, canCancel: Boolean, onSwitch: (BeanEdit) -> Unit, onDone: () -> Unit) {
    val c = LocalLuxe.current
    val focus = LocalFocusManager.current
    val today = LocalDate.now().toEpochDay()
    val start = when (e) {
        is BeanEdit.Edit -> e.bean.roastEpochDay
        is BeanEdit.Switch -> e.bean.roastEpochDay
        else -> today - 3
    }
    var name by rememberSaveable { mutableStateOf((e as? BeanEdit.Edit)?.bean?.name.orEmpty()) }
    var roast by rememberSaveable { mutableLongStateOf(if (start >= 0) start else today - 3) }
    var roastKnown by rememberSaveable { mutableStateOf(start >= 0) }
    // The first bean takes over the temperature set before beans existed (e.g. LO for Mokador); an edit starts on the bean's.
    val startTemp = if (e is BeanEdit.Edit) BrewPrefs.temp(settings, BrewPrefs.scope(e.bean)) else BrewPrefs.temp(settings, "none")
    var temp by rememberSaveable { mutableStateOf(startTemp) }
    var confirmDelete by remember { mutableStateOf(false) }

    // What the bag says (New / Edit): roaster, roast level, origin, notes, photo (BeanMeta).
    val withMeta = e is BeanEdit.New || e is BeanEdit.Edit
    val meta0 = remember(e) { (e as? BeanEdit.Edit)?.let { BeanMeta.of(settings, it.bean.id) } ?: BeanMeta() }
    var roaster by rememberSaveable { mutableStateOf(meta0.roaster.orEmpty()) }
    var origin by rememberSaveable { mutableStateOf(meta0.origin.orEmpty()) }
    var notes by rememberSaveable { mutableStateOf(meta0.notes.orEmpty()) }
    var level by rememberSaveable { mutableStateOf(meta0.roastLevel?.key) }
    var tempFromRoast by rememberSaveable { mutableStateOf(false) }
    val scanUi by vm.bagScan.collectAsState()
    DisposableEffect(Unit) { onDispose { vm.clearBagScan() } }
    // A label read: its fields go in (the owner just asked for it); a name already typed on an edit stays.
    LaunchedEffect(scanUi?.seq, scanUi?.scan) {
        val r = scanUi?.scan ?: return@LaunchedEffect
        r.name?.let { if (e is BeanEdit.New || name.isBlank()) name = it }
        r.roaster?.let { roaster = it }
        r.origin?.let { origin = it }
        r.notes?.let { notes = it }
        r.roastDate?.let { roast = it.toEpochDay().coerceAtMost(today); roastKnown = true }
        r.roastLevel?.let { level = it.key; temp = it.temp; tempFromRoast = true }
    }
    val photo: Any? = scanUi?.thumb ?: vm.beanPhoto(meta0.photo)

    val title = when (e) {
        BeanEdit.New -> stringResource(R.string.ed_new)
        is BeanEdit.Bag -> stringResource(R.string.ed_bag, e.bean.name)
        is BeanEdit.Edit -> stringResource(R.string.ed_edit)
        is BeanEdit.Switch -> stringResource(R.string.ed_switch, e.bean.name)
    }
    val roastValue = if (roastKnown) roast else BeanEntity.ROAST_UNKNOWN
    val canSave = (e !is BeanEdit.New && e !is BeanEdit.Edit) || name.isNotBlank()

    fun save() {
        focus.clearFocus()
        val meta = BeanMeta(roaster, RoastLevel.of(level), origin, notes, meta0.photo).clean()
        val newPhoto = scanUi?.thumb
        when (e) {
            BeanEdit.New -> vm.addBean(name, roastValue, temp, meta, newPhoto)
            is BeanEdit.Bag -> vm.newBag(e.bean, roastValue)
            is BeanEdit.Edit -> vm.editBean(e.bean, name, roastValue, meta, newPhoto, temp.takeIf { it != startTemp })
            is BeanEdit.Switch -> vm.switchTo(e.bean)
        }
        onDone()
    }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .glass(24.dp)
                .padding(start = 22.dp, end = 18.dp, top = 16.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (withMeta) {
                // Header: title, the bag's photo (or its drawn badge) and "Scan the bag".
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Lab(title, Modifier.weight(1f), color = c.acc, maxLines = 2)
                    BagThumb(photo, RoastLevel.of(level), 38.dp, 46.dp)
                    ScanBagButton(vm, hasPhoto = photo != null)
                }
                val status = scanStatus(scanUi)
                if (status != null) {
                    Txt(status, size = 14.sp, color = if (scanUi?.busy == true || scanUi?.scan != null) c.acc else c.mute, lineHeight = 19.sp, maxLines = 2)
                }
                Column(
                    Modifier.weight(1f).fillMaxWidth().fadeBottom(.9f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Field(stringResource(R.string.ed_name)) {
                        NameInput(name, { name = it }) { focus.clearFocus() }
                    }
                    Field(stringResource(R.string.ed_roast)) {
                        RoastPicker(roast, roastKnown, today, onShift = { roast = (roast + it).coerceAtMost(today); roastKnown = true }) {
                            roastKnown = !roastKnown
                        }
                    }
                    Field(stringResource(R.string.ed_roast_level)) {
                        RoastLevelPills(RoastLevel.of(level)) { r ->
                            level = r?.key
                            if (r != null) { temp = r.temp; tempFromRoast = true }
                        }
                    }
                    Field(LocalMachineProfile.current.codes(stringResource(R.string.beans_temp))) {
                        TempPills(temp) { temp = it; tempFromRoast = false }
                        if (tempFromRoast) Txt(stringResource(R.string.ed_temp_from_roast, temp.label), size = 14.sp, color = c.mute, maxLines = 1)
                    }
                    Field(stringResource(R.string.ed_roaster)) {
                        MetaInput(roaster, stringResource(R.string.ed_roaster_hint), BeanMeta.ROASTER_MAX) { roaster = it }
                    }
                    Field(stringResource(R.string.ed_origin)) {
                        MetaInput(origin, stringResource(R.string.ed_origin_hint), BeanMeta.ORIGIN_MAX) { origin = it }
                    }
                    Field(stringResource(R.string.ed_notes)) {
                        MetaInput(notes, stringResource(R.string.ed_notes_hint), BeanMeta.NOTES_MAX) { notes = it }
                    }
                    Spacer(Modifier.height(18.dp))
                }
            } else {
                Lab(title, color = c.acc, maxLines = 2)
                if (e is BeanEdit.Switch) {
                    H(e.bean.name, 26.sp, maxLines = 2)
                    Txt(stringResource(R.string.ed_switch_body), size = 16.sp, color = c.soft, lineHeight = 22.sp)
                } else {
                    Field(stringResource(R.string.ed_roast)) {
                        RoastPicker(roast, roastKnown, today, onShift = { roast = (roast + it).coerceAtMost(today); roastKnown = true }) {
                            roastKnown = !roastKnown
                        }
                    }
                }
            }
            if (!withMeta) Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (e is BeanEdit.Edit) {
                    Row(
                        Modifier
                            .press { if (confirmDelete) { vm.deleteBean(e.bean); onDone() } else confirmDelete = true }
                            .height(48.dp)
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LuxeIcon(Icons.Trash, 18.dp, if (confirmDelete) c.acc else c.mute)
                        Txt(
                            stringResource(if (confirmDelete) R.string.ed_delete_confirm else R.string.ed_delete),
                            size = 14.sp, weight = FontWeight.SemiBold, color = if (confirmDelete) c.acc else c.mute, maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                if (canCancel) Ghost(stringResource(R.string.ed_cancel), Modifier.width(130.dp)) { focus.clearFocus(); onDone() }
                val cta = when (e) {
                    is BeanEdit.Switch -> R.string.ed_use
                    is BeanEdit.Bag -> R.string.ed_bag_save
                    BeanEdit.New -> R.string.ed_add
                    else -> R.string.ed_save
                }
                Cta(stringResource(cta), Modifier.width(220.dp), enabled = canSave) { save() }
            }
        }

        /* ----- the coffee in use: a new bag of the same coffee starts here (owner, 2026-12-12) ----- */
        if (e is BeanEdit.Edit && e.bean.active) {
            Column(
                Modifier
                    .width(318.dp)
                    .fillMaxHeight()
                    .glass(24.dp)
                    .padding(start = 18.dp, end = 16.dp, top = 18.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Lab(stringResource(R.string.beans_new_bag))
                Txt(stringResource(R.string.ed_bag_panel_body), size = 16.sp, color = c.soft, lineHeight = 22.sp)
                NoteCard(stringResource(R.string.steps_settle_short), inline = true, size = 14.sp)
                Spacer(Modifier.weight(1f))
                Ghost(stringResource(R.string.beans_new_bag), Modifier.fillMaxWidth()) { focus.clearFocus(); onSwitch(BeanEdit.Bag(e.bean)) }
            }
        }

        /* ----- what to do at the machine, from the manual ----- */
        if (e !is BeanEdit.Edit) {
            Column(
                Modifier
                    .width(318.dp)
                    .fillMaxHeight()
                    .glass(24.dp)
                    .padding(start = 18.dp, end = 16.dp, top = 18.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Lab(stringResource(R.string.steps_title))
                val steps = if (e is BeanEdit.Bag) {
                    listOf(R.string.steps_bag_1, R.string.steps_bag_2)
                } else {
                    listOf(R.string.steps_switch_1, R.string.steps_switch_2, R.string.steps_switch_3, R.string.steps_switch_4)
                }
                steps.forEachIndexed { i, s -> MachineStep(i + 1, stringResource(s)) }
                Spacer(Modifier.weight(1f))
                NoteCard(
                    stringResource(if (e is BeanEdit.Bag) R.string.steps_settle_short else R.string.steps_settle_h04),
                    inline = true, size = 14.sp,
                )
            }
        }
    }
}

@Composable
private fun Field(label: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Lab(label)
        content()
    }
}

@Composable
private fun NameInput(value: String, onChange: (String) -> Unit, onDone: () -> Unit) {
    val c = LocalLuxe.current
    Box(
        Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(c.well)
            .border(1.dp, c.line, RoundedCornerShape(18.dp))
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) Txt(stringResource(R.string.ed_name_hint), size = 20.sp, color = c.mute)
        BasicTextField(
            value = value,
            onValueChange = { onChange(it.take(32)) },
            singleLine = true,
            textStyle = TextStyle(color = c.ink, fontSize = 20.sp, fontFamily = Jakarta, fontWeight = FontWeight.Bold),
            cursorBrush = SolidColor(c.acc),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun RoastPicker(roast: Long, known: Boolean, today: Long, onShift: (Long) -> Unit, onToggleUnknown: () -> Unit) {
    val c = LocalLuxe.current
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundButton("−", stringResource(R.string.ed_day_back), repeat = true) { onShift(-1) }
        Column(Modifier.width(118.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            H(if (known) roastLabel(roast, LocalAppLocale.current) else "—", 24.sp, maxLines = 1, color = if (known) c.ink else c.mute)
            val ago = (today - roast).toInt()
            Txt(
                when {
                    !known -> stringResource(R.string.roast_unknown_short)
                    ago == 0 -> stringResource(R.string.ed_today)
                    else -> pluralStringResource(R.plurals.ed_days_ago, ago, ago)
                },
                size = 14.sp, color = c.mute, maxLines = 1,
            )
        }
        RoundButton("+", stringResource(R.string.ed_day_fwd), repeat = true) { onShift(1) }
        Spacer(Modifier.width(4.dp))
        Pill(stringResource(R.string.ed_roast_none), on = !known, icon = if (known) null else Icons.Check, onClick = onToggleUnknown)
    }
}

@Composable
private fun MachineStep(n: Int, text: String) {
    val c = LocalLuxe.current
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        NumberDisc(n.toString(), 28.dp)
        Txt(text, Modifier.weight(1f).padding(top = 3.dp), size = 15.sp, color = c.ink, lineHeight = 20.sp)
    }
}


