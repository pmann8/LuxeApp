package com.luxe.companion.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.em
import com.luxe.companion.data.Coach
import com.luxe.companion.data.Level
import com.luxe.companion.data.PuckIssue
import com.luxe.companion.data.db.PuckEntity
import com.luxe.companion.ui.components.BigFigure
import com.luxe.companion.ui.components.drinkName
import com.luxe.companion.ui.components.DayHeader
import com.luxe.companion.ui.components.fadeBottom
import com.luxe.companion.ui.components.DrinkGlass
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.TasteChip
import com.luxe.companion.ui.components.glassOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.data.Taste
import com.luxe.companion.data.db.ShotEntity
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.Pill
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalClock24h
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.formatClockTime
import com.luxe.companion.ui.theme.LocalMachineProfile
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class LogFilter(val label: Int) {
    ALL(R.string.log_all), ESPRESSO(R.string.log_espresso), MILK(R.string.log_milk), BEAN(R.string.log_bean)
}

@Composable
fun LogScreen(vm: LuxeViewModel, onShot: (Long) -> Unit) {
    val c = LocalLuxe.current
    val shots by vm.shots.collectAsState()
    val pucks by vm.pucks.collectAsState()
    val beans by vm.beans.collectAsState()
    val bean by vm.activeBean.collectAsState()
    var filter by rememberSaveable { mutableStateOf(LogFilter.ALL) }
    var trend by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
            H(stringResource(R.string.log_title), 26.sp, Modifier.padding(end = 14.dp), maxLines = 1)
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LogFilter.entries.forEach { f ->
                    Pill(
                        stringResource(f.label), on = filter == f && !trend,
                        icon = when (f) {
                            LogFilter.ALL -> null
                            LogFilter.ESPRESSO -> Icons.Espresso
                            LogFilter.MILK -> Icons.Milk
                            LogFilter.BEAN -> Icons.BeanSmall
                        },
                        badge = if (f == LogFilter.ALL) shots.size.toString() else null,
                    ) { filter = f; trend = false }
                }
            }
            // The grind drift chart: a round button that stays lit while the chart is shown.
            val desc = stringResource(R.string.log_trend)
            Box(
                Modifier
                    .press { trend = !trend }
                    .size(44.dp)
                    .then(if (trend) Modifier.clip(CircleShape).background(c.inv) else Modifier.glass(CircleShape))
                    .semantics { contentDescription = desc },
                contentAlignment = Alignment.Center,
            ) { LuxeIcon(Icons.Chart, 20.dp, if (trend) c.onInv else c.ink) }
        }
        AnimatedContent(
            trend,
            Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
            label = "logView",
        ) { showTrend ->
            if (showTrend) {
                DriftChart(vm, Modifier.fillMaxSize())
            } else {
                val list = shots.filter { s ->
                    when (filter) {
                        LogFilter.ESPRESSO -> MachineFacts.drink(s.drinkId)?.kind == DrinkKind.ESPRESSO && s.recipeId == null
                        LogFilter.MILK -> s.recipeId != null
                        LogFilter.BEAN -> bean != null && s.beanId == bean?.id
                        else -> true
                    }
                }
                if (list.isEmpty()) {
                    Box(Modifier.fillMaxSize().glass(24.dp), contentAlignment = Alignment.Center) {
                        Txt(
                            stringResource(if (shots.isEmpty()) R.string.log_empty else R.string.log_empty_filter),
                            Modifier.width(440.dp),
                            size = 16.sp, color = c.soft, lineHeight = 23.sp,
                            align = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                } else {
                    val afterPuck = remember(pucks) {
                        pucks.filter { it.stage == "after" && it.shotId != null }.associateBy { it.shotId!! }
                    }
                    val days = remember(list) {
                        list.groupBy { LocalDateTime.ofInstant(Instant.ofEpochMilli(it.atMillis), ZoneId.systemDefault()).toLocalDate() }
                    }
                    LazyColumn(
                        Modifier.fillMaxSize().fadeBottom(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 36.dp),
                    ) {
                        days.forEach { (day, dayShots) ->
                            item(key = "d$day") { DayHeader(dayLabel(day), stringResource(R.string.log_count, dayShots.size)) }
                            items(dayShots, key = { it.id }) { s ->
                                ShotRow(s, beans.firstOrNull { it.id == s.beanId }?.name, afterPuck[s.id], shots) { onShot(s.id) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Fades the last rows out, so the list reads as continuing below. */
@Composable
private fun dayLabel(d: LocalDate): String {
    val locale = LocalAppLocale.current
    val today = LocalDate.now()
    return when (d) {
        today -> stringResource(R.string.day_today)
        today.minusDays(1) -> stringResource(R.string.day_yesterday)
        else -> d.format(DateTimeFormatter.ofPattern("EEEE d MMMM", locale))
    }
}

@Composable
fun whenLabel(atMillis: Long): String {
    val locale = LocalAppLocale.current
    val use24h = LocalClock24h.current
    val t = LocalDateTime.ofInstant(Instant.ofEpochMilli(atMillis), ZoneId.systemDefault())
    val today = LocalDate.now()
    val hm = formatClockTime(t, locale, use24h)
    return when (t.toLocalDate()) {
        today -> stringResource(R.string.log_today, hm)
        today.minusDays(1) -> stringResource(R.string.log_yesterday, hm)
        else -> t.format(DateTimeFormatter.ofPattern(if (use24h) "EEE d MMM HH:mm" else "EEE d MMM h:mm a", locale)).replaceFirstChar { it.uppercase() }
    }
}

@Composable
fun tasteLabel(t: Taste): String = stringResource(
    when (t) {
        Taste.SOUR -> R.string.taste_sour
        Taste.BALANCED -> R.string.taste_balanced
        Taste.BITTER -> R.string.taste_bitter
    },
)

@Composable
fun shotDrinkName(s: ShotEntity): String {
    val drink = MachineFacts.drink(s.drinkId)?.let { drinkName(it) } ?: s.drinkId
    val recipe = MachineFacts.drink(s.recipeId)?.let { drinkName(it) }
    return if (recipe == null) drink else stringResource(R.string.log_for_recipe, recipe, drink)
}

/** Taste chip for a shot; amber outline while not rated. */
@Composable
fun ShotTaste(taste: Taste?, modifier: Modifier = Modifier) =
    TasteChip(taste, taste?.let { tasteLabel(it) } ?: stringResource(R.string.log_to_rate), modifier)

/**
 * One shot as a 76 dp glass card (roomier after the owner's "seems cramped", 2026-12-09): the glass, the drink
 * with time / coffee / puck, then the numbers that matter big: extraction (main run, amber outside 25-30 s),
 * yield, grind (amber off the recommended), and the taste chip.
 */
@Composable
private fun ShotRow(s: ShotEntity, beanName: String?, puck: PuckEntity?, history: List<ShotEntity>, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val drink = MachineFacts.drink(s.drinkId)
    val recipe = MachineFacts.drink(s.recipeId)
    val reading = remember(s, history.size) { Coach.read(s, history) }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 74.dp)
            .press(onClick = onClick)
            .glass(20.dp)
            .padding(start = 12.dp, end = 16.dp, top = 11.dp, bottom = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(52.dp).height(46.dp), contentAlignment = Alignment.Center) {
            (recipe ?: drink)?.let { d ->
                val spec = glassOf(d)
                DrinkGlass(spec, scale = (44f / maxOf(spec.h, spec.outerW)).coerceAtMost(.85f), steam = false, pour = false)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val name = recipe?.let { drinkName(it) } ?: drink?.let { drinkName(it) } ?: s.drinkId
            H(name, 17.sp, maxLines = 2, letterSpacing = (-0.015).em)
            val locale = LocalAppLocale.current
            val t = formatClockTime(LocalDateTime.ofInstant(Instant.ofEpochMilli(s.atMillis), ZoneId.systemDefault()), locale, LocalClock24h.current)
            val bean = beanName?.substringBefore(' ')?.takeIf { it.length >= 4 } ?: beanName
            val meta = listOfNotNull(
                t,
                bean,
                recipe?.let { drink?.let { d -> drinkName(d).lowercase(locale) } },
                PuckIssue.of(puck?.issue)?.let { stringResource(R.string.log_puck, stringResource(puckWord(it))) },
            ).joinToString(" · ")
            Txt(meta, size = 14.sp, color = c.soft, maxLines = 2, lineHeight = 18.sp)
        }
        val main = reading.mainS
        val locale = LocalAppLocale.current
        BigFigure(
            if (main != null) String.format(locale, "%.1f", main) else String.format(locale, "%.1f", s.seconds),
            "s",
            if (main == null) stringResource(R.string.log_total)
            else if (reading.timeEstimated) stringResource(R.string.log_extraction_est)
            else stringResource(R.string.log_extraction),
            Modifier.width(92.dp),
            // A balanced shot is never drawn as off (the taste is the verdict).
            color = if (Taste.of(s.taste) != Taste.BALANCED && reading.time != null && reading.time != Level.OK) c.acc else c.ink,
        )
        BigFigure(
            s.yieldMl?.let { num(it) } ?: "—", if (s.yieldMl != null) "g" else "",
            stringResource(if (s.yieldMl != null) R.string.log_in_cup else R.string.log_not_weighed),
            Modifier.width(78.dp),
            color = if (s.yieldMl == null) c.mute else c.ink,
        )
        val profile = LocalMachineProfile.current
        val off = s.grindRec != null && s.grindRec != s.grindUsed
        val oldScale = s.scale != profile.grindMax
        val grindSub = buildString {
            append(s.grindRec?.let { stringResource(R.string.log_grind_rec, it) } ?: stringResource(R.string.log_grind_only))
            if (oldScale) append(" · ").append(stringResource(R.string.log_grind_old_scale, s.scale))
        }
        BigFigure(
            s.grindUsed.toString(), "",
            grindSub,
            Modifier.width(84.dp),
            color = if (off) c.acc else c.ink,
        )
        Box(Modifier.width(132.dp), contentAlignment = Alignment.CenterEnd) { ShotTaste(Taste.of(s.taste)) }
    }
}

/* ---------- grind drift chart (feature 10) ---------- */

/**
 * Grind used and grind recommended for the current coffee over its shots, for the drink it
 * is brewed as most often. A dashed tick marks each new bag.
 */
@Composable
private fun DriftChart(vm: LuxeViewModel, modifier: Modifier) {
    val c = LocalLuxe.current
    val profile = LocalMachineProfile.current
    val shots by vm.shots.collectAsState()
    val bean by vm.activeBean.collectAsState()
    val settings by vm.settings.collectAsState()
    val mine = shots.filter { it.beanId == bean?.id && it.scale == profile.grindMax }.reversed() // oldest first
    val drinkId = mine.groupingBy { it.drinkId }.eachCount().maxByOrNull { it.value }?.key
    val series = mine.filter { it.drinkId == drinkId }
    val bag = bean?.let { settings[BrewPrefs.bagKey(it.id.toString())]?.toLongOrNull() }

    Column(modifier.glass(24.dp).padding(horizontal = 22.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val name = drinkId?.let { MachineFacts.drink(it) }?.let { drinkName(it) } ?: "—"
        Row(verticalAlignment = Alignment.CenterVertically) {
            Lab(stringResource(R.string.drift_title, listOfNotNull(bean?.name, name).joinToString(" · ")), Modifier.weight(1f))
            Legend(c.acc, stringResource(R.string.drift_used), dashed = false)
            Box(Modifier.width(14.dp))
            Legend(c.mute, stringResource(R.string.drift_rec), dashed = true)
        }
        if (series.size < 2) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Txt(stringResource(R.string.drift_empty), size = 16.sp, color = c.soft)
            }
        } else {
            val values = series.flatMap { listOfNotNull(it.grindUsed, it.grindRec) }
            val lo = (values.min() - 1).coerceAtLeast(MachineFacts.GRIND_FINEST)
            val hi = (values.max() + 1).coerceAtMost(profile.grindMax)
            val bagLabel = stringResource(R.string.drift_new_bag)
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.width(30.dp).fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Txt(hi.toString(), size = 14.sp, color = c.mute)
                    Txt(lo.toString(), size = 14.sp, color = c.mute)
                }
                Canvas(Modifier.weight(1f).fillMaxSize().padding(vertical = 7.dp)) {
                    val n = series.size
                    fun x(i: Int) = if (n == 1) size.width / 2 else size.width * i / (n - 1)
                    fun y(v: Int) = size.height * (hi - v) / (hi - lo).coerceAtLeast(1).toFloat()
                    for (g in lo..hi) drawLine(c.line, Offset(0f, y(g)), Offset(size.width, y(g)), 1f)
                    if (bag != null) {
                        val i = series.indexOfFirst { it.atMillis >= bag }
                        if (i > 0) drawLine(
                            c.soft, Offset(x(i), 0f), Offset(x(i), size.height), 1.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                        )
                    }
                    fun line(pick: (ShotEntity) -> Int?, colour: Color, w: Dp, dash: Boolean) {
                        val p = Path()
                        var started = false
                        series.forEachIndexed { i, s ->
                            val v = pick(s) ?: return@forEachIndexed
                            if (!started) p.moveTo(x(i), y(v)) else p.lineTo(x(i), y(v))
                            started = true
                        }
                        drawPath(p, colour, style = Stroke(w.toPx(), pathEffect = if (dash) PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) else null))
                        series.forEachIndexed { i, s -> pick(s)?.let { drawCircle(colour, (w * 2).toPx(), Offset(x(i), y(it))) } }
                    }
                    line({ it.grindRec }, c.mute, 1.5.dp, dash = true)
                    line({ it.grindUsed }, c.acc, 2.dp, dash = false)
                }
            }
            Row {
                Txt(whenLabel(series.first().atMillis), size = 14.sp, color = c.mute, modifier = Modifier.padding(start = 30.dp).weight(1f))
                if (bag != null && series.indexOfFirst { it.atMillis >= bag } > 0) Txt("┆ $bagLabel", size = 14.sp, color = c.mute, modifier = Modifier.weight(1f))
                Txt(whenLabel(series.last().atMillis), size = 14.sp, color = c.mute)
            }
        }
        Txt(stringResource(R.string.drift_note), size = 14.sp, color = c.soft)
    }
}

@Composable
private fun Legend(colour: Color, label: String, dashed: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.width(20.dp).height(8.dp)) {
            drawLine(
                colour, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2.dp.toPx(),
                pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(6f, 4f)) else null,
            )
        }
        Txt(label, size = 14.sp, color = LocalLuxe.current.soft)
    }
}
