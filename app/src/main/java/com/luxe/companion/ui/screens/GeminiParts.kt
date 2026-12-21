package com.luxe.companion.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.GemState
import com.luxe.companion.R
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.data.db.ShotEntity
import com.luxe.companion.data.machine.BrewTemp
import com.luxe.companion.gemini.BeanInfo
import com.luxe.companion.gemini.Change
import com.luxe.companion.gemini.Compare
import com.luxe.companion.gemini.Lever
import com.luxe.companion.gemini.ShotReading
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.LinkAction
import com.luxe.companion.ui.components.NoteCard
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalLuxe
import java.util.Locale

/* The pieces Gemini's reading is drawn with (catalog on the canvas "Luxe · video guides and Gemini shot reading"). */

/** The setting a change moves, as it reads now on the shot. */
fun fromValue(c: Change, shot: ShotEntity): String = when (c.lever) {
    Lever.GRIND -> shot.grindUsed.toString()
    Lever.STRENGTH -> "•".repeat(shot.strengthDots)
    Lever.TEMP -> BrewTemp.of(shot.brewTemp).label
}

fun toValue(c: Change): String = when (c.lever) {
    Lever.GRIND -> c.to
    Lever.STRENGTH -> "•".repeat(c.to.toIntOrNull() ?: 0)
    Lever.TEMP -> BrewTemp.of(c.to).label
}

@Composable
fun leverWord(l: Lever): String = stringResource(
    when (l) {
        Lever.GRIND -> R.string.gem_lever_grind
        Lever.STRENGTH -> R.string.gem_lever_strength
        Lever.TEMP -> R.string.gem_lever_temp
    },
)

/** The coach's own head line, for a change Gemini proposes. */
@Composable
fun changeHead(c: Change, shot: ShotEntity): String = when (c.lever) {
    Lever.GRIND -> {
        val to = c.to.toIntOrNull() ?: shot.grindUsed
        stringResource(R.string.coach_head_grind, to, stringResource(if (to > shot.grindUsed) R.string.coach_way_coarser else R.string.coach_way_finer))
    }
    Lever.STRENGTH -> stringResource(R.string.coach_head_strength, toValue(c))
    Lever.TEMP -> stringResource(R.string.coach_head_temp, toValue(c))
}

/** "Il prossimo … parte con …": the label of a change. */
@Composable
fun changeLabel(c: Change): String = when (c.lever) {
    Lever.GRIND -> stringResource(R.string.coach_applies_grind, c.to.toIntOrNull() ?: 0)
    Lever.STRENGTH -> stringResource(R.string.coach_applies_strength, toValue(c))
    Lever.TEMP -> stringResource(R.string.coach_applies_temp, toValue(c))
}

/** The settings a change writes for the next guide of this drink (and coffee), as the coach's own step does. */
fun changeSettings(c: Change, shot: ShotEntity): List<Pair<String, String>> {
    val scope = shot.beanId?.toString() ?: "none"
    return when (c.lever) {
        Lever.GRIND -> listOf(BrewPrefs.mineKey(scope, shot.drinkId, shot.scale) to c.to)
        Lever.STRENGTH -> listOf("strength.${shot.drinkId}" to c.to)
        Lever.TEMP -> listOf(BrewPrefs.tempKey(scope) to c.to)
    }
}

/** Beside the panel's label: where Gemini stands. Nothing when it failed (the line at the bottom says why). */
@Composable
fun GemBadge(gem: GemState?) {
    val c = LocalLuxe.current
    val (text, pulse) = when (gem) {
        is GemState.Reading -> stringResource(R.string.gem_reading) to true
        is GemState.Done -> stringResource(if (gem.reading.agrees == false && gem.reading.change != null) R.string.gem_differs else R.string.gem_agrees) to false
        else -> return
    }
    val a by rememberInfiniteTransition(label = "gemBadge").animateFloat(
        .35f, 1f, infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Reverse), label = "dot",
    )
    Row(
        Modifier.height(26.dp).clip(RoundedCornerShape(13.dp)).background(c.acc.copy(alpha = .14f)).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(6.dp).alpha(if (pulse) a else 1f).background(c.acc, CircleShape))
        Txt(text, size = 12.sp, color = c.acc, weight = FontWeight.Bold, maxLines = 1)
    }
}

/** Gemini disagrees: the coach's step and Gemini's side by side; the one selected is what "Salva e imposta" applies. */
@Composable
fun TwoWays(shot: ShotEntity, rule: Change?, ruleHead: String, gemini: Change, useGemini: Boolean, onUse: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().height(96.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        WayCard(stringResource(R.string.gem_way_manual), rule, ruleHead, shot, on = !useGemini, Modifier.weight(1f)) { onUse(false) }
        WayCard(stringResource(R.string.gem_way_gemini), gemini, "", shot, on = useGemini, Modifier.weight(1f)) { onUse(true) }
    }
}

@Composable
private fun WayCard(label: String, change: Change?, fallback: String, shot: ShotEntity, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.fillMaxHeight().clip(shape).background(c.ink.copy(alpha = .05f))
            .border(if (on) 2.dp else 1.dp, if (on) c.acc else c.edge, shape)
            .alpha(if (on) 1f else .7f).press(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Lab(label, color = if (on) c.acc else c.mute)
        if (change != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                H(fromValue(change, shot), 22.sp, color = c.mute, tabular = true, maxLines = 1)
                Txt("→", size = 18.sp, color = c.acc, weight = FontWeight.Bold)
                H(toValue(change), 22.sp, tabular = true, maxLines = 1)
            }
            Txt(leverWord(change.lever), size = 14.sp, color = c.mute, maxLines = 1)
        } else {
            Txt(fallback, size = 14.sp, color = c.ink, weight = FontWeight.SemiBold, maxLines = 2, lineHeight = 18.sp)
        }
    }
}

/**
 * Gemini's part of the panel, under the step: while it reads, the pieces that have arrived and a shimmer for the
 * rest; when done, the causes, the comparison, a tip and a puck line; when it failed, why and "Riprova".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeminiPart(gem: GemState?, info: BeanInfo?, coffee: String?, onRetry: () -> Unit) {
    val c = LocalLuxe.current
    when (gem) {
        null -> {}
        is GemState.Failed -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(6.dp).background(c.mute, CircleShape))
            Txt(stringResource(R.string.gem_failed, gem.why), Modifier.weight(1f), size = 14.sp, color = c.mute, maxLines = 2, lineHeight = 18.sp)
            LinkAction(stringResource(R.string.gem_retry), arrow = false, onClick = onRetry)
        }
        is GemState.Reading, is GemState.Done -> {
            val r: ShotReading = if (gem is GemState.Done) gem.reading else (gem as GemState.Reading).partial
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val gemDone = gem is GemState.Done
                if (r.reading != null) {
                    Txt(stringResource(R.string.gem_says, r.reading), size = 16.sp, lineHeight = 22.sp, color = c.soft)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    r.causes.forEach { GemChip(it.label, it.warn) }
                    if (info != null && coffee != null) GemChip(listOfNotNull(coffee, info.species, info.roast?.let { stringResource(R.string.gem_roast, it) }).joinToString(" · "), false)
                }
                r.compare?.let { CompareBar(it) }
                r.tip?.let { NoteCard(stringResource(if (it.community) R.string.gem_tip_community else R.string.gem_tip_gemini, it.text), inline = true, size = 14.sp) }
                r.puck?.let { Txt(stringResource(R.string.gem_puck, it), size = 14.sp, color = c.mute, lineHeight = 18.sp) }
                if (!gemDone) Shimmer(lines = if (r.reading == null) 3 else 1)
            }
        }
    }
}

@Composable
private fun GemChip(text: String, warn: Boolean) {
    val c = LocalLuxe.current
    Box(
        Modifier.height(28.dp).clip(RoundedCornerShape(14.dp)).background(c.ink.copy(alpha = .06f))
            .border(1.dp, c.edge, RoundedCornerShape(14.dp)).padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Txt(text, size = 14.sp, color = if (warn) c.acc else c.soft, maxLines = 1, minSize = 12.sp) }
}

/** Grey lines that breathe where the rest of the reading will appear. */
@Composable
private fun Shimmer(lines: Int) {
    val c = LocalLuxe.current
    val a by rememberInfiniteTransition(label = "shimmer").animateFloat(
        .05f, .16f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse), label = "a",
    )
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        listOf(.96f, .88f, .54f).take(lines).forEach { w ->
            Box(Modifier.fillMaxWidth(w).height(12.dp).clip(RoundedCornerShape(6.dp)).background(c.ink.copy(alpha = a)))
        }
    }
}

/** A value on its range, as on the left's extraction tile: band = range, amber mark = the value. */
@Composable
private fun CompareBar(cmp: Compare) {
    val c = LocalLuxe.current
    val locale = LocalAppLocale.current
    val unit = if (cmp.metric == "yield") " g" else " s"
    val lo = minOf(cmp.low, cmp.value) - (cmp.high - cmp.low) * .6
    val hi = maxOf(cmp.high, cmp.value) + (cmp.high - cmp.low) * .6
    fun x(v: Double) = ((v - lo) / (hi - lo)).toFloat().coerceIn(0f, 1f)
    fun n(v: Double) = String.format(locale, if (v % 1.0 == 0.0) "%.0f" else "%.1f", v)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.fillMaxWidth().height(16.dp)) {
            val y = size.height / 2
            drawRoundRect(c.ink.copy(alpha = .14f), Offset(0f, y - 3.dp.toPx()), Size(size.width, 6.dp.toPx()), CornerRadius(3.dp.toPx()))
            drawRect(c.acc.copy(alpha = .45f), Offset(size.width * x(cmp.low), y - 3.dp.toPx()), Size(size.width * (x(cmp.high) - x(cmp.low)), 6.dp.toPx()))
            drawRoundRect(c.acc, Offset(size.width * x(cmp.value) - 1.5.dp.toPx(), 0f), Size(3.dp.toPx(), size.height), CornerRadius(1.5.dp.toPx()))
        }
        Txt(
            stringResource(if (cmp.metric == "yield") R.string.gem_cmp_yield else R.string.gem_cmp_time, n(cmp.value) + unit, n(cmp.low), n(cmp.high) + unit),
            size = 14.sp, color = c.mute, maxLines = 1,
        )
    }
}
