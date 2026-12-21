package com.luxe.companion.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.State
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import com.luxe.companion.data.machine.CommunityAdvice
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.GemState
import com.luxe.companion.gemini.BeanInfo
import com.luxe.companion.gemini.ruleChange
import com.luxe.companion.R
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.data.Coach
import com.luxe.companion.data.CoachAdvice
import com.luxe.companion.data.CoachNote
import com.luxe.companion.data.CoachStep
import com.luxe.companion.data.BandKind
import com.luxe.companion.data.Level
import com.luxe.companion.data.PuckIssue
import com.luxe.companion.data.db.PuckEntity
import com.luxe.companion.data.db.file
import com.luxe.companion.data.Reading
import com.luxe.companion.data.Reason
import com.luxe.companion.data.Source
import com.luxe.companion.data.Support
import com.luxe.companion.data.db.BeanEntity
import com.luxe.companion.data.Taste
import com.luxe.companion.data.db.ShotEntity
import com.luxe.companion.data.machine.BrewTemp
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.Strength
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.MetalRing
import com.luxe.companion.ui.components.LinkAction
import com.luxe.companion.ui.components.NoteCard
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.core
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.luxe.companion.ui.components.steel
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LocalMachineProfile
import com.luxe.companion.ui.components.Gap
import com.luxe.companion.ui.components.fadeBottom
import java.util.Locale
import kotlin.math.roundToInt

/** Rate a shot and get one next step (manual first, community tip apart). */
@Composable
fun CoachScreen(
    vm: LuxeViewModel, shotId: Long, onSaved: () -> Unit, onGone: () -> Unit, startDetails: Boolean = false,
    onPuck: (() -> Unit)? = null, onSupport: (() -> Unit)? = null,
) {
    val shots by vm.shots.collectAsState()
    val pucks by vm.pucks.collectAsState()
    val beans by vm.beans.collectAsState()
    val settings by vm.settings.collectAsState()
    val shot = shots.firstOrNull { it.id == shotId }
    if (shot == null) {
        // The list may still be loading right after the timer saved the shot.
        LaunchedEffect(shots) { if (shots.isNotEmpty()) onGone() }
        return
    }
    val c = LocalLuxe.current
    var pick by rememberSaveable(shotId) { mutableStateOf(shot.taste) }
    val taste = Taste.of(pick)
    val bean = beans.firstOrNull { it.id == shot.beanId }
    val drink = MachineFacts.drink(shot.drinkId)
    val earlier = shots.filter { it.beanId == shot.beanId && it.drinkId == shot.drinkId && it.atMillis < shot.atMillis }
    // For the newest shot of this coffee and drink, the machine's RECOMMENDED value entered since then wins.
    val newest = shots.none { it.beanId == shot.beanId && it.drinkId == shot.drinkId && it.atMillis > shot.atMillis }
    val scale = shot.scale
    val recNow = if (newest) BrewPrefs.rec(settings, shot.beanId?.toString() ?: "none", shot.drinkId, scale) else null
    // The after-brew puck photo of this shot: its class counts in the advice, and updates it when Gemini answers.
    val after = pucks.filter { it.shotId == shot.id && it.stage == "after" }.maxByOrNull { it.atMillis }
    val puck = PuckIssue.of(after?.issue)
    val advice = taste?.let {
        Coach.advise(
            shot, it, earlier,
            settlingDone = bean?.let { b -> BrewPrefs.settlingDone(b, settings, shots.filter { s -> s.atMillis <= shot.atMillis }) },
            beanDay = bean?.let { b -> beanDay(b) },
            kind = drink?.kind,
            recNow = recNow,
            history = shots,
            puck = puck,
            grindMax = scale,
            clicks = if (scale > MachineFacts.GRIND_COARSEST) 2 else 1,
        )
    }
    val just = System.currentTimeMillis() - shot.atMillis < 10 * 60_000
    val label = stringResource(R.string.coach_when, shotDrinkName(shot), if (just) stringResource(R.string.coach_just_now) else whenLabel(shot.atMillis))
    val reading = Coach.read(shot, shots)
    // Two steps: the question alone, then the evaluation slides in. A shot already rated opens on the evaluation.
    var evaluated by rememberSaveable(shotId) { mutableStateOf(shot.taste != null) }
    var armed by remember(shotId) { mutableStateOf<String?>(null) }
    var details by rememberSaveable(shotId) { mutableStateOf(startDetails) }
    LaunchedEffect(armed) {
        if (armed != null) {
            delay(800)
            evaluated = true
            armed = null
        }
    }
    // Gemini reads the shot once the evaluation is on screen; the coach's step stays, Gemini agrees or offers its own.
    val sig = if (taste != null && advice != null) vm.gemSig(shot, taste, advice) else null
    LaunchedEffect(evaluated, sig) { if (evaluated && taste != null && advice != null) vm.readShot(shot, taste, advice) }
    val gem = sig?.let { vm.gemFor(shot.id, it) }
    val gemDone = (gem as? GemState.Done)?.reading
    val differs = gemDone?.agrees == false && gemDone.change != null
    var useGemini by rememberSaveable(sig) { mutableStateOf(settings["gem.${shot.id}.pick"] == "gemini") }
    val chosen = if (differs && useGemini) gemDone!!.change else null
    val beanInfo = bean?.let { BeanInfo.fromJson(settings["bean.info.${it.id}"]) }
    val t by animateFloatAsState(if (evaluated) 1f else 0f, tween(750, easing = CubicBezierEasing(.22f, 1f, .36f, 1f)), label = "steps")

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        if (t < 1f) {
            Box(Modifier.fillMaxSize().graphicsLayer { translationX = -.28f * w * t; alpha = 1f - t }) {
                Ask(label, reading, pick, armed) { key -> if (armed == null) { pick = key; armed = key } }
            }
        }
        if (t > 0f) {
            // Only the newest shot of this coffee and drink sets the next guide: an old row reopened from the
            // log must not overwrite what was set since.
            val next = if (newest && advice != null) chosen?.let { changeSettings(it, shot) } ?: nextSettings(advice, shot) else emptyList()
            val save = {
                pick?.let { vm.rate(shot, it, next) }
                if (differs) vm.put("gem.${shot.id}.pick", if (useGemini) "gemini" else "manual")
                onSaved()
            }
            val retry = { if (taste != null && advice != null) vm.readShot(shot, taste, advice, force = true) }
            Box(Modifier.fillMaxSize().graphicsLayer { translationX = .45f * w * (1f - t); alpha = t }) {
                AnimatedContent(details, transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) }, label = "details") { open ->
                    if (open) {
                        Details(
                            vm, shot, label, reading, taste, advice, bean, gem, beanInfo, after, retry,
                            onBack = { details = false }, onGone = onGone, onPuck = onPuck,
                        )
                    } else {
                        val balancedCount = shots.count { it.id != shot.id && it.taste == "balanced" } +
                            (if (taste == Taste.BALANCED) 1 else 0)
                        val showMilestone = onSupport != null && taste == Taste.BALANCED &&
                            Support.shouldShowMilestone(balancedCount, settings)
                        Verdict(
                            shot, label, reading, taste, advice, bean, gem, useGemini, { useGemini = it }, after,
                            analysing = after != null && after.id in vm.analysing, t = t,
                            saveLabel = stringResource(if (next.isNotEmpty()) R.string.coach_save_apply else R.string.coach_save),
                            onChange = { evaluated = false }, onDetails = { details = true }, onSave = save,
                            setStrength = { dots -> vm.setShotStrength(shot.id, dots) }, reanalyse = { vm.reanalyse(it) },
                            onPuck = onPuck,
                            milestoneBalanced = if (showMilestone) balancedCount else null,
                            onOpenSupport = { vm.put(Support.NUDGE_KEY, "dismissed"); onSupport?.invoke() },
                            onDismissSupport = { vm.put(Support.NUDGE_KEY, "dismissed") },
                        )
                    }
                }
            }
        }
    }
}

/**
 * The evaluation (owner chose "calmer, Gemini visible", 2026-12-16): one number on the left (flow against the owner's
 * balanced shots, or seconds when not weighed), and on the right one verdict, the one lever that moves, one line of why
 * (Gemini's when it agrees), Gemini's other idea in one line when it differs, and one button. The rest is in Details.
 */
@Composable
private fun Verdict(
    shot: ShotEntity, label: String, r: Reading, taste: Taste?, a: CoachAdvice?, bean: BeanEntity?,
    gem: GemState?, useGemini: Boolean, onUse: (Boolean) -> Unit, puck: PuckEntity?, analysing: Boolean, t: Float,
    saveLabel: String, onChange: () -> Unit, onDetails: () -> Unit, onSave: () -> Unit,
    setStrength: (Int) -> Unit, reanalyse: (PuckEntity) -> Unit, onPuck: (() -> Unit)?,
    milestoneBalanced: Int? = null, onOpenSupport: () -> Unit = {}, onDismissSupport: () -> Unit = {},
) {
    val c = LocalLuxe.current
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        // The left keeps the shot's numbers (owner, 2026-12-16: the column felt empty without them); it scrolls under a
        // fade when the puck does not fit.
        val left = rememberScrollState()
        Column(
            Modifier.width(340.dp).fillMaxHeight()
                .then(if (left.canScrollForward) Modifier.fadeBottom(.88f) else Modifier)
                .verticalScroll(left),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.rise(t, 0), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Txt(label, Modifier.weight(1f), size = 14.sp, weight = FontWeight.SemiBold, color = c.soft, lineHeight = 18.sp, maxLines = 2)
                taste?.let { ShotTaste(it) }
                LinkAction(stringResource(R.string.coach_change), arrow = false, onClick = onChange)
            }
            Measure(r, calm = taste == Taste.BALANCED, modifier = Modifier.rise(t, 1))
            if (taste != null) {
                Summary(shot, r, t, calm = taste == Taste.BALANCED, setStrength = setStrength)
                PuckTile(puck, analysing, Modifier.rise(t, 3), reanalyse, onPuck)
            } else {
                Txt(facts(shot, r), Modifier.rise(t, 2).padding(start = 4.dp), size = 14.sp, color = c.mute, maxLines = 2, lineHeight = 19.sp)
            }
        }
        Column(
            Modifier.weight(1f).fillMaxHeight().rise(t, 2).glass(24.dp).padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Lab(stringResource(R.string.coach_next), Modifier.weight(1f), color = c.mute, maxLines = 1)
                GemBadge(gem)
            }
            val scroll = rememberScrollState()
            Column(
                Modifier.weight(1f).fillMaxWidth()
                    .then(if (scroll.canScrollForward) Modifier.fadeBottom(.85f) else Modifier)
                    .verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (a == null || taste == null) {
                    Txt(stringResource(R.string.coach_pick), size = 16.sp, color = c.soft, lineHeight = 22.sp)
                } else {
                    Step(shot, taste, a, bean, gem, useGemini, onUse)
                    if (milestoneBalanced != null) {
                        SupportMilestonePill(milestoneBalanced, onOpen = onOpenSupport, onDismiss = onDismissSupport)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                LinkAction(stringResource(R.string.coach_details), arrow = false, onClick = onDetails)
                Cta(saveLabel, Modifier.weight(1f), onClick = onSave)
            }
        }
    }
}

/** The one number: flow on a g/s bar when the cup was weighed, else the main run on the seconds bar. */
@Composable
private fun Measure(r: Reading, calm: Boolean, modifier: Modifier) {
    val c = LocalLuxe.current
    val fl = r.flowGs
    val band = r.flowBand
    val off = !calm && r.time != null && r.time != Level.OK
    Column(modifier.fillMaxWidth().glass(20.dp).padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Lab(stringResource(if (fl != null) R.string.coach_eyebrow_flow else R.string.coach_eyebrow_time))
        val m = r.mainS
        if (fl != null && band != null) {
            Bar(fl, off, band.start, band.endInclusive, from = 1.0, to = 3.0)
            Row { Txt(stringResource(R.string.coach_axis_slow), Modifier.weight(1f), size = 12.sp, color = c.mute); Txt(stringResource(R.string.coach_axis_fast), size = 12.sp, color = c.mute) }
            val mine = r.bandKind == BandKind.PERSONAL_FLOW
            // Fewer seconds for the cup = a faster flow.
            // A balanced shot is never "off": its flow joins the owner's range.
            val res = if (calm) R.string.coach_m_flow_calm else when (r.time) {
                Level.LOW -> if (mine) R.string.coach_m_flow_fast else R.string.coach_m_flow_fast_ref
                Level.HIGH -> if (mine) R.string.coach_m_flow_slow else R.string.coach_m_flow_slow_ref
                else -> if (mine) R.string.coach_m_flow_ok else R.string.coach_m_flow_ok_ref
            }
            Txt(stringResource(res, s1(fl), s1(band.start), s1(band.endInclusive)), size = 15.sp, lineHeight = 20.sp, color = c.ink, maxLines = 3)
        } else if (m != null) {
            Bar(m, off, r.timeLow, r.timeHigh, from = 10.0, to = 40.0)
            val where = if (r.timeBand != null) {
                stringResource(
                    when (r.time) { Level.LOW -> R.string.coach_time_low_mine; Level.HIGH -> R.string.coach_time_high_mine; else -> R.string.coach_time_ok_mine },
                    s1(r.timeLow), s1(r.timeHigh),
                )
            } else {
                stringResource(when (r.time) { Level.LOW -> R.string.coach_time_low; Level.HIGH -> R.string.coach_time_high; else -> R.string.coach_time_ok })
            }
            Txt(stringResource(if (r.timeEstimated) R.string.coach_time_est else R.string.coach_time, s1(m), where), size = 15.sp, lineHeight = 20.sp, color = c.ink, maxLines = 3)
        } else {
            Txt(stringResource(R.string.coach_m_none), size = 15.sp, lineHeight = 20.sp, color = c.soft, maxLines = 3)
        }
    }
}

/** "9 g → 39 g · 1:4.3 · 23 s · grind 14 · •• M": everything else measured, in one quiet line. */
@Composable
private fun facts(shot: ShotEntity, r: Reading): String {
    val parts = mutableListOf<String>()
    val cup = r.yieldG?.let { stringResource(R.string.value_g, num(it)) }
    parts += when {
        r.doseG != null && cup != null -> stringResource(R.string.value_g, num(r.doseG)) + " → " + cup
        cup != null -> cup
        else -> stringResource(R.string.coach_tile_not_weighed)
    }
    r.ratio?.let { parts += "1:" + s1(it) }
    r.mainS?.let { parts += (if (r.timeEstimated) "~" else "") + s1(it) + " s" }
    parts += stringResource(R.string.coach_facts_grind, shot.grindUsed)
    parts += listOfNotNull(Strength.ofDots(shot.strengthDots)?.glyph, shot.brewTemp?.let { BrewTemp.of(it).label }).joinToString(" ")
    return parts.filter { it.isNotBlank() }.joinToString(" · ")
}

/** A value on its scale [from]..[to], the band it is judged against, the value as a dot (amber when off). */
@Composable
private fun Bar(v: Double, off: Boolean, low: Double, high: Double, from: Double, to: Double) {
    val c = LocalLuxe.current
    Canvas(Modifier.fillMaxWidth().height(20.dp)) {
        fun x(d: Double) = (((d - from) / (to - from)).coerceIn(0.0, 1.0) * size.width).toFloat()
        val y = size.height / 2
        val h = 4.dp.toPx()
        drawRoundRect(c.track, Offset(0f, y - h / 2), Size(size.width, h), CornerRadius(h / 2))
        val bh = 8.dp.toPx()
        drawRoundRect(c.band, Offset(x(low), y - bh / 2), Size(x(high) - x(low), bh), CornerRadius(bh / 2))
        drawCircle(if (off) c.acc else c.ink, 8.dp.toPx(), Offset(x(v), y))
    }
}

/** The verdict: head, the one lever drawn from → to, one line of why, and Gemini's other idea when it has one. */
@Composable
private fun Step(shot: ShotEntity, taste: Taste, a: CoachAdvice, bean: BeanEntity?, gem: GemState?, useGemini: Boolean, onUse: (Boolean) -> Unit) {
    val c = LocalLuxe.current
    val done = (gem as? GemState.Done)?.reading
    val differs = done?.agrees == false && done.change != null
    val strength = Strength.ofDots(shot.strengthDots)
    val temp = shot.brewTemp?.let { BrewTemp.of(it) }
    val head = if (differs && useGemini) changeHead(done!!.change!!, shot) else stepHead(shot, a)
    H(head, 28.sp, maxLines = 2, minSize = 20.sp)
    val change = if (differs && useGemini) done!!.change else ruleChange(a)
    when {
        change != null -> FromTo(fromValue(change, shot), toValue(change), leverWord(change.lever))
        a.step == CoachStep.PUCK_PREP || a.step == CoachStep.REPEAT -> {
            val items = if (a.step == CoachStep.PUCK_PREP) listOf(R.string.coach_prep_1, R.string.coach_prep_2, R.string.coach_prep_3)
            else listOf(R.string.coach_repeat_1, R.string.coach_repeat_2, R.string.coach_repeat_3)
            Box(Modifier.fillMaxWidth().height(80.dp)) {
                Options(items.mapIndexed { i, s -> (i + 1).toString() to stringResource(s) }, current = -1, target = -1, all = true)
            }
        }
        else -> {}
    }
    // Gemini differs: its idea in one line, and a way to take it (or go back to the coach's).
    if (differs) {
        val g = done!!.change!!
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Txt(
                if (useGemini) stringResource(R.string.gem_chosen) else stringResource(R.string.gem_would, leverWord(g.lever), fromValue(g, shot), toValue(g)),
                Modifier.weight(1f), size = 14.sp, color = c.acc, maxLines = 2, lineHeight = 19.sp, minSize = 12.sp,
            )
            LinkAction(stringResource(if (useGemini) R.string.gem_use_coach else R.string.gem_use), arrow = false) { onUse(!useGemini) }
        }
    }
    // One line of why: Gemini's own sentence when it agrees (it reads this coffee), else the coach's short reason.
    val gemLine = done?.reading?.takeIf { done.agrees != false }
    when {
        gemLine != null -> Txt(stringResource(R.string.gem_says, gemLine), size = 16.sp, lineHeight = 22.sp, color = c.soft)
        gem is GemState.Reading -> Txt(shortWhy(shot, taste, a, bean, strength, temp), size = 16.sp, lineHeight = 22.sp, color = c.soft)
        else -> Txt(shortWhy(shot, taste, a, bean, strength, temp), size = 16.sp, lineHeight = 22.sp, color = c.soft)
    }
}

@Composable
private fun stepHead(shot: ShotEntity, a: CoachAdvice): String {
    val way = { to: Int -> if (to > shot.grindUsed) R.string.coach_way_coarser else R.string.coach_way_finer }
    return when (a.step) {
        CoachStep.PUCK_PREP -> stringResource(R.string.coach_prep_head)
        CoachStep.REPEAT -> stringResource(R.string.coach_repeat_head)
        CoachStep.MATCH_GRIND, CoachStep.GRIND_NUDGE -> stringResource(R.string.coach_head_grind, a.grindTo ?: 0, stringResource(way(a.grindTo ?: 0)))
        CoachStep.CONFLICT -> stringResource(R.string.coach_conflict_head)
        CoachStep.STRENGTH -> stringResource(R.string.coach_head_strength, a.strengthTo?.glyph ?: "")
        CoachStep.TEMP -> stringResource(R.string.coach_head_temp, a.tempTo?.label ?: "")
        CoachStep.DONE_ALL -> stringResource(R.string.coach_done_head)
        CoachStep.KEEP -> stringResource(R.string.coach_keep_head)
    }
}

/** The coach's reason alone, without restating the numbers the left side already shows. */
@Composable
private fun shortWhy(shot: ShotEntity, taste: Taste, a: CoachAdvice, bean: BeanEntity?, strength: Strength?, temp: BrewTemp?): String {
    val locale = LocalAppLocale.current
    return when (a.step) {
        CoachStep.KEEP -> if (bean != null) stringResource(R.string.coach_keep_body, shotDrinkName(shot), bean.name, shot.grindUsed, strength?.glyph ?: "—", temp?.label ?: "—")
            else stringResource(R.string.coach_keep_body_nobean, shotDrinkName(shot), shot.grindUsed, strength?.glyph ?: "—", temp?.label ?: "—")
        CoachStep.CONFLICT -> stringResource(R.string.coach_conflict_body, a.grindTo ?: 0, stringResource(if ((a.grindTo ?: 0) > shot.grindUsed) R.string.coach_way_coarser else R.string.coach_way_finer), tasteLabel(taste).lowercase(locale))
        CoachStep.DONE_ALL -> stringResource(R.string.coach_done_body)
        CoachStep.REPEAT -> stringResource(R.string.coach_repeat_short)
        CoachStep.PUCK_PREP -> stringResource(if (a.puck == PuckIssue.UNEVEN) R.string.coach_prep_why_uneven else R.string.coach_prep_why_channeling)
        else -> when (a.reason) {
            Reason.MACHINE_AGREES -> stringResource(R.string.coach_why_machine, a.grindTo ?: 0)
            Reason.TIME_AND_TASTE -> stringResource(R.string.coach_why_time_taste)
            Reason.PUCK_AND_TASTE -> stringResource(R.string.coach_why_puck_taste)
            Reason.BITTER_SHORTER -> stringResource(R.string.coach_why_bitter_shorter)
            Reason.SOUR_LONGER -> stringResource(R.string.coach_why_sour_longer)
            Reason.SOUR_TOO_MUCH -> stringResource(R.string.coach_why_sour_too_much)
            Reason.OTHER_SIDE_TRIED -> stringResource(
                R.string.coach_why_tried, a.triedGrind ?: 0,
                tasteLabel(if (taste == Taste.SOUR) Taste.BITTER else Taste.SOUR).lowercase(locale), shot.grindUsed,
            )
            Reason.TEMP_FOR_TASTE -> stringResource(if (taste == Taste.SOUR) R.string.coach_why_temp_up else R.string.coach_why_temp_down)
            Reason.NONE -> stringResource(R.string.coach_why_levers_done)
        }
    }
}

/** The one lever: what it reads now, dimmed, → what to set, ringed. */
@Composable
private fun FromTo(from: String, to: String, word: String) {
    val c = LocalLuxe.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        H(from, 30.sp, color = c.mute, tabular = true, maxLines = 1)
        LuxeIcon(Icons.Arrow, 24.dp, c.acc)
        MetalRing(64.dp) { H(to, 22.sp, color = c.ink, tabular = true, maxLines = 1, minSize = 14.sp) }
        Txt(word, size = 15.sp, color = c.soft, maxLines = 1)
    }
}

/** Everything else: the four tiles, the puck, the coach's full reading and notes, Gemini's whole reading, delete. */
@Composable
private fun Details(
    vm: LuxeViewModel, shot: ShotEntity, label: String, r: Reading, taste: Taste?, a: CoachAdvice?, bean: BeanEntity?,
    gem: GemState?, beanInfo: BeanInfo?, puck: PuckEntity?, onRetry: () -> Unit, onBack: () -> Unit, onGone: () -> Unit,
    onPuck: (() -> Unit)?,
) {
    val c = LocalLuxe.current
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.width(340.dp).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BackButton(onBack)
                Txt(label, Modifier.weight(1f), size = 14.sp, weight = FontWeight.SemiBold, color = c.soft, maxLines = 2, lineHeight = 18.sp)
            }
            Summary(shot, r, 1f, calm = taste == Taste.BALANCED) { dots -> vm.setShotStrength(shot.id, dots) }
            PuckTile(puck, puck != null && puck.id in vm.analysing, Modifier, { vm.reanalyse(it) }, onPuck)
            DeleteLink(onDelete = { vm.deleteShot(shot); onGone() })
        }
        val scroll = rememberScrollState()
        Column(
            Modifier.weight(1f).fillMaxHeight().glass(24.dp)
                .then(if (scroll.canScrollForward) Modifier.fadeBottom(.85f) else Modifier)
                .verticalScroll(scroll).padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (taste != null && a != null) {
                Lab(stringResource(if (a.source == Source.COMMUNITY) R.string.coach_src_community else R.string.coach_src_manual), color = if (a.source == Source.COMMUNITY) c.acc else c.mute, maxLines = 2)
                Txt(readingSentence(taste, r, a.puck), size = 16.sp, lineHeight = 22.sp, color = c.soft)
                notes(shot, taste, a, bean).forEach { NoteCard(it, inline = true) }
                Txt(nextText(taste, a), size = 14.sp, lineHeight = 19.sp, color = c.mute)
            }
            if (gem != null) {
                Gap(h = 4.dp)
                Lab(stringResource(R.string.gem_section), color = c.mute)
                GeminiPart(gem, beanInfo, bean?.name, onRetry = onRetry)
            }
        }
    }
}

@Composable
private fun notes(shot: ShotEntity, taste: Taste, a: CoachAdvice, bean: BeanEntity?): List<String> = a.notes.map { n ->
    when (n) {
        CoachNote.DOSE_OFF -> stringResource(R.string.coach_note_dose, num(shot.doseG ?: 0.0), num(MachineFacts.drink(shot.drinkId)?.doseG ?: 0.0))
        CoachNote.PUCK_CHANNELING -> stringResource(R.string.coach_note_puck_channeling)
        CoachNote.PUCK_UNEVEN -> stringResource(R.string.coach_note_puck_uneven)
        CoachNote.PUCK_WET -> stringResource(R.string.coach_note_puck_wet)
        CoachNote.PUCK_WET_SOUR -> stringResource(R.string.coach_note_puck_wet_sour)
        CoachNote.MIXED -> stringResource(if (taste == Taste.SOUR) R.string.coach_note_mixed_sour else R.string.coach_note_mixed_bitter)
        CoachNote.OVER_YIELD -> stringResource(R.string.coach_note_over, num(a.reading.usualG ?: 0.0))
        CoachNote.UNDER_YIELD -> a.reading.usualG?.let { stringResource(R.string.coach_note_under_usual, num(it)) }
            ?: stringResource(R.string.coach_note_under)
        CoachNote.STALE -> stringResource(R.string.coach_note_stale, bean?.let { beanDay(it) } ?: 0, BrewPrefs.BEAN_OK_DAYS, MachineFacts.BEAN_FRESH_DAYS)
        CoachNote.SETTLING -> stringResource(R.string.coach_settling, (a.settlingDone ?: 0), BrewPrefs.SETTLING_SHOTS)
        CoachNote.TIME_ESTIMATED -> stringResource(R.string.coach_note_estimated)
    }
}

@Composable
private fun nextText(taste: Taste, a: CoachAdvice): String {
    val w = tasteLabel(taste).lowercase(LocalAppLocale.current)
    return when (a.step) {
        CoachStep.PUCK_PREP -> stringResource(R.string.coach_prep_next, w)
        CoachStep.REPEAT -> stringResource(R.string.coach_repeat_next, w)
        CoachStep.MATCH_GRIND, CoachStep.GRIND_NUDGE -> stringResource(R.string.coach_next_strength, w)
        CoachStep.CONFLICT -> stringResource(R.string.coach_conflict_next, w)
        CoachStep.STRENGTH -> LocalMachineProfile.current.codes(stringResource(R.string.coach_next_temp, w))
        CoachStep.TEMP -> stringResource(R.string.coach_next_grind, w)
        CoachStep.DONE_ALL -> stringResource(R.string.coach_done_next)
        CoachStep.KEEP -> stringResource(R.string.coach_keep_next)
    }
}

/** The settings the advice changes for the next shot of this drink (and coffee): grind, intensity or temperature. */
private fun nextSettings(a: CoachAdvice, shot: ShotEntity): List<Pair<String, String>> {
    val scope = shot.beanId?.toString() ?: "none"
    return when (a.step) {
        CoachStep.MATCH_GRIND, CoachStep.GRIND_NUDGE, CoachStep.CONFLICT ->
            listOfNotNull(a.grindTo?.let { BrewPrefs.mineKey(scope, shot.drinkId, shot.scale) to it.toString() })
        CoachStep.STRENGTH -> listOfNotNull(a.strengthTo?.let { "strength.${shot.drinkId}" to it.dots.toString() })
        CoachStep.TEMP -> listOfNotNull(a.tempTo?.let { BrewPrefs.tempKey(scope) to it.name })
        else -> emptyList()
    }
}

@Composable
private fun nextLabel(a: CoachAdvice): String = when (a.step) {
    CoachStep.STRENGTH -> stringResource(R.string.coach_applies_strength, a.strengthTo?.glyph ?: "")
    CoachStep.TEMP -> stringResource(R.string.coach_applies_temp, a.tempTo?.label ?: "")
    else -> stringResource(R.string.coach_applies_grind, a.grindTo ?: 0)
}

@Composable
private fun s1(v: Double) = String.format(LocalAppLocale.current, "%.1f", v)

/** Step 2's pieces rise in one after the other as the evaluation slides in. */
private fun Modifier.rise(t: Float, i: Int): Modifier = graphicsLayer {
    val p = ((t - i * .06f) / .6f).coerceIn(0f, 1f)
    alpha = p
    translationY = (1f - p) * 16.dp.toPx()
}

/* ----- step 1: the question ----- */

@Composable
private fun Ask(label: String, r: Reading, pick: String?, armed: String?, onPick: (String) -> Unit) {
    val c = LocalLuxe.current
    // One slow breath drives the glow and the cards; read only while drawing, so it never recomposes.
    val phase = rememberInfiniteTransition(label = "breath").animateFloat(0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "phase")
    val stats = listOfNotNull(
        label,
        r.mainS?.let { (if (r.timeEstimated) "~" else "") + s1(it) + " s" },
        r.yieldG?.let { num(it) + " g" },
    ).joinToString(" · ")
    val chosen = armed ?: pick
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
    ) {
        Box(contentAlignment = Alignment.Center) {
            // The amber glow behind the question.
            Box(
                // Sized to the question; the glow spills past it.
                Modifier.matchParentSize().drawBehind {
                    val b = .5f + .5f * sin(2f * PI.toFloat() * phase.value)
                    val rad = size.height * (1.5f + .7f * b)
                    drawCircle(
                        Brush.radialGradient(listOf(c.fillSh.copy(alpha = c.fillSh.alpha * (.5f + .5f * b)), Color.Transparent), center, rad),
                        rad, center,
                    )
                },
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Txt(stats, size = 15.sp, weight = FontWeight.SemiBold, color = c.soft, maxLines = 1)
                H(stringResource(R.string.coach_ask_short), 46.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(CARD_GAP)) {
            Taste.entries.forEachIndexed { i, tt ->
                TasteCard(tt, phase, i, on = chosen == tt.key, dim = armed != null && armed != tt.key) { onPick(tt.key) }
            }
        }
    }
}

private val CARD_W = 200.dp
private val CARD_GAP = 14.dp

/** One taste: its own wave in a steel knob, the word, what it feels like. Breathes until one is chosen. */
@Composable
private fun TasteCard(t: Taste, phase: State<Float>, i: Int, on: Boolean, dim: Boolean, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val lift by animateDpAsState(if (on) (-8).dp else 0.dp, spring(dampingRatio = .55f, stiffness = Spring.StiffnessMediumLow), label = "lift")
    val fade by animateFloatAsState(if (dim) .28f else 1f, tween(450), label = "fade")
    val shrink by animateFloatAsState(if (dim) .95f else 1f, spring(dampingRatio = .7f, stiffness = Spring.StiffnessMediumLow), label = "shrink")
    val turn by animateFloatAsState(if (on) -20f else 0f, spring(dampingRatio = .5f, stiffness = Spring.StiffnessMediumLow), label = "turn")
    val shape = RoundedCornerShape(26.dp)
    Column(
        Modifier
            .size(CARD_W, 190.dp)
            .offset(y = lift)
            .graphicsLayer { alpha = fade; scaleX = shrink; scaleY = shrink }
            .drawBehind {
                // A soft amber ring that swells and fades, each card a little after the one before.
                if (!on && !dim) {
                    val b = .5f + .5f * sin(2f * PI.toFloat() * (phase.value - i * .14f))
                    val sw = 6.dp.toPx() * b
                    drawRoundRect(
                        c.fillSh.copy(alpha = c.fillSh.alpha * b),
                        topLeft = Offset(-sw / 2, -sw / 2), size = Size(size.width + sw, size.height + sw),
                        cornerRadius = CornerRadius(26.dp.toPx() + sw / 2), style = Stroke(sw),
                    )
                }
            }
            .press(onClick = onClick)
            .glass(shape)
            .then(if (on) Modifier.border(2.dp, c.fill, shape) else Modifier)
            .padding(horizontal = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        // The primary action's metal (owner, 2026-12-12); the picked one turns, the wave lights up.
        Box(Modifier.padding(bottom = 6.dp).size(72.dp), contentAlignment = Alignment.Center) {
            MetalRing(72.dp, Modifier.graphicsLayer { rotationZ = turn }) {}
            TasteWave(t, if (on) c.acc else c.soft)
        }
        H(tasteLabel(t), 21.sp, maxLines = 1)
        Txt(stringResource(tasteFeel(t)), size = 14.sp, color = c.soft, maxLines = 1)
    }
}

/** Sour is jagged, balanced a round wave, bitter a heavy dip that lingers. */
@Composable
private fun TasteWave(t: Taste, color: Color) {
    Canvas(Modifier.size(34.dp, 21.dp)) {
        val k = size.width / 40f
        fun x(v: Float) = v * k
        val path = Path().apply {
            when (t) {
                Taste.SOUR -> {
                    moveTo(x(2f), x(17f))
                    listOf(8f to 6f, 14f to 17f, 20f to 6f, 26f to 17f, 32f to 6f, 38f to 17f).forEach { (a, b) -> lineTo(x(a), x(b)) }
                }
                Taste.BALANCED -> {
                    moveTo(x(2f), x(12f)); cubicTo(x(8f), x(2f), x(14f), x(2f), x(20f), x(12f)); cubicTo(x(26f), x(22f), x(32f), x(22f), x(38f), x(12f))
                }
                Taste.BITTER -> {
                    moveTo(x(3f), x(6f)); cubicTo(x(13f), x(6f), x(14f), x(19f), x(20f), x(19f)); cubicTo(x(26f), x(19f), x(28f), x(14f), x(37f), x(14f))
                }
            }
        }
        val width = when (t) { Taste.SOUR -> 2.6f; Taste.BALANCED -> 2.8f; Taste.BITTER -> 4.2f }
        drawPath(path, color, style = Stroke(x(width), cap = StrokeCap.Round, join = if (t == Taste.SOUR) StrokeJoin.Miter else StrokeJoin.Round))
    }
}

private fun tasteFeel(t: Taste) = when (t) {
    Taste.SOUR -> R.string.coach_feel_sour
    Taste.BALANCED -> R.string.coach_feel_balanced
    Taste.BITTER -> R.string.coach_feel_bitter
}


/* ----- step 2: the shot in brief ----- */

/** Time on the 25–30 s window, yield, grind, intensity and temperature: four tiles. */
@Composable
private fun Summary(shot: ShotEntity, r: Reading, t: Float, calm: Boolean, setStrength: (Int) -> Unit) {
    val strength = Strength.ofDots(shot.strengthDots)
    val temp = shot.brewTemp?.let { BrewTemp.of(it) }
    // The taste is the verdict: on a balanced shot nothing is drawn as "off", whatever time and yield say.
    Row(Modifier.rise(t, 2), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        val m = r.mainS
        val timeOff = !calm && r.time != null && r.time != Level.OK
        Tile(
            stringResource(if (m != null) R.string.coach_tile_time else R.string.coach_tile_total),
            (if (m != null && r.timeEstimated) "~" else "") + s1(m ?: shot.seconds) + " s",
            Modifier.weight(1f), off = timeOff,
        ) { if (m != null) WindowBar(m, timeOff, r.timeLow, r.timeHigh) }
        val yOff = !calm && r.yield != null && r.yield != Level.OK
        val pct = r.yieldPct?.takeIf { yOff }?.let { p -> " · " + (if (p > 0) "+" else "−") + kotlin.math.abs(p * 100).roundToInt() + " %" } ?: ""
        val ratio = r.ratio
        Tile(
            stringResource(R.string.coach_tile_yield), r.yieldG?.let { stringResource(R.string.value_g, num(it)) } ?: "—",
            Modifier.weight(1f), off = yOff,
        ) {
            Sub(
                when {
                    r.yieldG == null -> stringResource(R.string.coach_tile_not_weighed)
                    // With a weighed dose the ratio says more than any preset.
                    r.doseG != null && ratio != null -> stringResource(R.string.coach_tile_ratio_dose, num(r.doseG), s1(ratio))
                    r.usualG != null -> stringResource(R.string.coach_tile_usual, num(r.usualG)) + pct
                    ratio != null -> stringResource(R.string.coach_tile_ratio, s1(ratio))
                    else -> ""
                },
            )
        }
    }
    Row(Modifier.rise(t, 3), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Tile(stringResource(R.string.coach_tile_grind), shot.grindUsed.toString(), Modifier.weight(1f)) {
            Sub(shot.grindRec?.let { stringResource(R.string.coach_tile_rec, it) } ?: "")
        }
        // The app logs its own intensity, not the machine's: a tap corrects it (cycles • → •• → •••).
        val fix = stringResource(R.string.coach_strength_fix)
        Tile(
            stringResource(R.string.coach_tile_strength),
            listOfNotNull(strength?.glyph, temp?.label).joinToString(" · ").ifEmpty { "—" },
            Modifier.weight(1f).semantics { contentDescription = fix }.press { setStrength(shot.strengthDots % 3 + 1) },
        ) { Sub(strength?.let { stringResource(strengthRatio(it)) } ?: "") }
    }
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier, off: Boolean = false, below: @Composable () -> Unit) {
    val c = LocalLuxe.current
    Column(modifier.glass(18.dp).padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Lab(label)
        H(value, 22.sp, color = if (off) c.acc else c.ink, tabular = true, maxLines = 1)
        Box(Modifier.height(16.dp), contentAlignment = Alignment.CenterStart) { below() }
    }
}

@Composable
private fun Sub(text: String) = Txt(text, size = 14.sp, color = LocalLuxe.current.mute, maxLines = 1)

/** 10–40 s, the band the time is judged against (the owner's balanced shots, else 25–30 s), this shot's main run as a mark. */
@Composable
private fun WindowBar(s: Double, off: Boolean, low: Double, high: Double) {
    val c = LocalLuxe.current
    Canvas(Modifier.fillMaxWidth().height(14.dp)) {
        val lo = 10f
        val span = 30f
        fun x(v: Float) = ((v - lo) / span).coerceIn(0f, 1f) * size.width
        val y = size.height / 2
        val h = 4.dp.toPx()
        drawRoundRect(c.track, Offset(0f, y - h / 2), Size(size.width, h), CornerRadius(h / 2))
        val a = x(low.toFloat())
        drawRoundRect(c.band, Offset(a, y - h / 2), Size(x(high.toFloat()) - a, h), CornerRadius(h / 2))
        val mw = 3.dp.toPx()
        drawRoundRect(if (off) c.acc else c.ink, Offset(x(s.toFloat()) - mw / 2, 0f), Size(mw, size.height), CornerRadius(mw / 2))
    }
}

/**
 * The after-brew puck: photo, Gemini's class, its first warning (e.g. "troppo fine"), and "Rianalizza"
 * when the photo has no class yet (an older photo, or a Gemini call that failed). With no photo, [onAdd] offers
 * "Take photo": the puck screen for this shot (issue #25: the after photo was missed and the timer left behind).
 */
@Composable
private fun PuckTile(p: PuckEntity?, analysing: Boolean, modifier: Modifier, reanalyse: (PuckEntity) -> Unit, onAdd: (() -> Unit)? = null) {
    val c = LocalLuxe.current
    val issue = PuckIssue.of(p?.issue)
    val off = issue?.badPrep == true || issue == PuckIssue.WET
    val filesDir = androidx.compose.ui.platform.LocalContext.current.filesDir
    val bmp by produceState<ImageBitmap?>(null, p?.path) {
        value = p?.let {
            withContext(Dispatchers.IO) {
                BitmapFactory.decodeFile(it.file(filesDir).path, BitmapFactory.Options().apply { inSampleSize = 8 })?.asImageBitmap()
            }
        }
    }
    val title = when {
        p == null -> stringResource(R.string.coach_chip_no_puck)
        analysing || p.verdict == null -> stringResource(R.string.coach_chip_puck_busy)
        issue != null -> stringResource(R.string.coach_chip_puck, stringResource(puckWord(issue)))
        // Gemini's own title often starts with "Puck" already ("Puck troppo umido"): don't say it twice.
        p.verdict.trim().startsWith("puck", ignoreCase = true) -> p.verdict.trim()
        else -> stringResource(R.string.coach_chip_puck, p.verdict)
    }
    val warning = if (analysing) null else p?.checks?.lineSequence()?.firstOrNull { it.startsWith("!") }?.removePrefix("!")?.trim()
    val canRetry = !analysing && p != null && p.issue == null && p.verdict != null && remember(p.path) { p.file(filesDir).exists() }
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier.fillMaxWidth().glass(shape).then(if (off) Modifier.border(1.dp, c.fill, shape) else Modifier)
            .then(if (p == null && onAdd != null) Modifier.press(onClick = onAdd) else Modifier)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(46.dp).steel(), contentAlignment = Alignment.Center) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(c.track)) {
                bmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            // Never cut: a long verdict takes a second line, then shrinks (owner, 2026-12-10: "Puck troppo umi…").
            H(title, 16.sp, color = if (off) c.acc else if (p == null) c.mute else c.ink, maxLines = 2, minSize = 13.sp)
            warning?.let { Txt(it, size = 14.sp, color = c.soft, lineHeight = 1.2.em, maxLines = 2, minSize = 11.sp) }
        }
        if (canRetry) {
            Txt(
                stringResource(R.string.coach_puck_retry), Modifier.press { reanalyse(p!!) }.padding(vertical = 6.dp),
                size = 14.sp, weight = FontWeight.Bold, color = c.acc, maxLines = 1,
            )
        }
        if (p == null && onAdd != null) {
            Txt(
                stringResource(R.string.coach_puck_add), Modifier.press(onClick = onAdd).padding(vertical = 6.dp),
                size = 14.sp, weight = FontWeight.Bold, color = c.acc, maxLines = 1,
            )
        }
    }
}

fun puckWord(p: PuckIssue) = when (p) {
    PuckIssue.OK -> R.string.coach_puck_ok
    PuckIssue.CHANNELING -> R.string.coach_puck_channeling
    PuckIssue.UNEVEN -> R.string.coach_puck_uneven
    PuckIssue.WET -> R.string.coach_puck_wet
    PuckIssue.UNCLEAR -> R.string.coach_puck_unclear
}

@Composable
private fun DeleteLink(onDelete: () -> Unit) {
    val c = LocalLuxe.current
    var armed by rememberSaveable { mutableStateOf(false) }
    // Two taps: the first arms it (amber), the second deletes.
    Row(
        Modifier.press { if (armed) onDelete() else armed = true }.height(40.dp).padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LuxeIcon(Icons.Trash, 18.dp, if (armed) c.acc else c.mute)
        Txt(
            stringResource(if (armed) R.string.coach_delete_confirm else R.string.coach_delete),
            size = 14.sp, color = if (armed) c.acc else c.mute, weight = FontWeight.SemiBold, maxLines = 1,
        )
    }
}

/** "Acido: 23,5 s di estrazione, sotto i 25–30 s, 31 g invece dei soliti 27." */
@Composable
private fun readingSentence(taste: Taste, r: Reading, puck: PuckIssue?): String {
    val parts = mutableListOf<String>()
    r.mainS?.let { m ->
        val band = r.timeBand
        val ref = r.bandKind == BandKind.REFERENCE_FLOW
        val where = if (band != null) {
            stringResource(
                when (r.time) {
                    Level.LOW -> if (ref) R.string.coach_time_low_ref else R.string.coach_time_low_mine
                    Level.HIGH -> if (ref) R.string.coach_time_high_ref else R.string.coach_time_high_mine
                    else -> if (ref) R.string.coach_time_ok_ref else R.string.coach_time_ok_mine
                },
                s1(band.start), s1(band.endInclusive),
            ) + (r.flowGs?.let { " · " + stringResource(R.string.coach_flow, s1(it)) } ?: "")
        } else {
            stringResource(
                when (r.time) {
                    Level.LOW -> R.string.coach_time_low
                    Level.HIGH -> R.string.coach_time_high
                    else -> R.string.coach_time_ok
                },
            )
        }
        parts += stringResource(if (r.timeEstimated) R.string.coach_time_est else R.string.coach_time, s1(m), where)
    }
    r.yieldG?.let { y ->
        parts += when {
            r.usualG != null && r.yield == Level.OK -> stringResource(R.string.coach_yield_usual_ok, num(y))
            r.usualG != null -> stringResource(R.string.coach_yield_vs_usual, num(y), num(r.usualG))
            r.targetMl != null && r.yield == Level.LOW -> stringResource(R.string.coach_yield_vs, num(y), num(r.targetMl))
            else -> stringResource(R.string.coach_yield_plain, num(y))
        }
    }
    when (puck) {
        PuckIssue.OK -> R.string.coach_sentence_puck_ok
        PuckIssue.CHANNELING -> R.string.coach_sentence_puck_channeling
        PuckIssue.UNEVEN -> R.string.coach_sentence_puck_uneven
        PuckIssue.WET -> R.string.coach_sentence_puck_wet
        PuckIssue.UNCLEAR, null -> null
    }?.let { parts += stringResource(it) }
    val head = tasteLabel(taste)
    return if (parts.isEmpty()) "$head." else head + ": " + parts.joinToString(", ") + "."
}

private fun strengthRatio(s: Strength) = when (s) {
    Strength.ONE -> R.string.coach_ratio_1
    Strength.TWO -> R.string.coach_ratio_2
    Strength.THREE -> R.string.coach_ratio_3
}

private fun tempWord(t: BrewTemp) = when (t) {
    BrewTemp.LO -> R.string.coach_temp_lo
    BrewTemp.M -> R.string.coach_temp_m
    BrewTemp.HI -> R.string.coach_temp_hi
}

/** The machine's options for one lever: the current one ringed ("adesso"), the one to set filled. [all] shows every tile as set. */
@Composable
private fun Options(items: List<Pair<String, String>>, current: Int, target: Int, all: Boolean = false) {
    val c = LocalLuxe.current
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEachIndexed { i, (big, small) ->
            val isTarget = i == target
            val shape = RoundedCornerShape(20.dp)
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(shape)
                    .then(if (isTarget) Modifier.background(c.fill, shape) else Modifier)
                    .border(if (i == current) 2.dp else 1.dp, if (i == current) c.fill else c.edge, shape)
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            ) {
                val ink = if (isTarget) c.onFill else if (all || i == current) c.ink else c.mute
                H(big, 28.sp, color = ink, tabular = true, maxLines = 1)
                Txt(
                    when {
                        isTarget -> stringResource(R.string.coach_set_this)
                        i == current -> stringResource(R.string.coach_now)
                        else -> small
                    },
                    size = 14.sp, color = if (isTarget) c.onFill else if (i == current) c.acc else c.mute,
                    weight = if (isTarget || i == current) FontWeight.Bold else FontWeight.Normal, maxLines = 1, minSize = 12.sp,
                )
            }
        }
    }
}
