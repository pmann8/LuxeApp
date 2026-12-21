package com.luxe.companion.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalContext
import com.luxe.companion.data.machine.MachineModel
import com.luxe.companion.data.machine.MachineProfile
import com.luxe.companion.ui.components.Clip
import com.luxe.companion.ui.components.ClipAssets
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalMachineProfile
import androidx.annotation.StringRes
import androidx.compose.ui.unit.Dp
import kotlin.math.max
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.BackNext
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.QrCode
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.components.fadeBottom
import com.luxe.companion.ui.components.NoteCard
import com.luxe.companion.ui.components.NumberDisc
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Setting key: epoch day the first-time setup guide was finished. */
const val SETUP_DONE_KEY = "setup.done"

/** Interactive extra under a step's text. */
private enum class Extra { NONE, VIDEO, ACCESSORIES, HARDNESS, DATE }

private class Timer(@StringRes val label: Int, val seconds: Int)

private class SetupStep(
    @StringRes val title: Int,
    val art: Art,
    @StringRes val body: Int? = null,
    val points: List<Int> = emptyList(),
    val timers: List<Timer> = emptyList(),
    val extra: Extra = Extra.NONE,
)

/** What the stage shows; its ordinal is the clip number (res/raw/setup_<theme>_<NN>.webp). */
private enum class Art { MACHINE, LEVEL, TAPE, WASH, STRIP, HD, FILTER, DATE, TANK, BEANS, LOCK, FLUSH, READY }

/** First-time setup, in the order of the manual's "Getting started" (printed pages 68–75). */
private val STEPS = listOf(
    SetupStep(R.string.ob_intro_t, Art.MACHINE, body = R.string.ob_intro_b, extra = Extra.VIDEO),
    SetupStep(R.string.ob_place_t, Art.LEVEL, points = listOf(R.string.ob_place_1, R.string.ob_place_2, R.string.ob_place_3)),
    SetupStep(R.string.ob_unbox_t, Art.TAPE, body = R.string.ob_unbox_b, extra = Extra.ACCESSORIES),
    SetupStep(R.string.ob_wash_t, Art.WASH, body = R.string.ob_wash_b),
    SetupStep(
        R.string.ob_strip_t, Art.STRIP,
        points = listOf(R.string.ob_strip_1, R.string.ob_strip_2, R.string.ob_strip_3),
        timers = listOf(Timer(R.string.ob_timer_dip, 10), Timer(R.string.ob_timer_wait, 60)),
        extra = Extra.HARDNESS,
    ),
    SetupStep(R.string.ob_hd_t, Art.HD, points = listOf(R.string.ob_hd_1, R.string.ob_hd_2, R.string.ob_hd_3, R.string.ob_hd_4)),
    SetupStep(
        R.string.ob_filter_t, Art.FILTER,
        points = listOf(R.string.ob_filter_1, R.string.ob_filter_2, R.string.ob_filter_3),
        timers = listOf(Timer(R.string.ob_timer_soak, 300), Timer(R.string.ob_timer_rinse, 60)),
    ),
    SetupStep(R.string.ob_date_t, Art.DATE, points = listOf(R.string.ob_date_1, R.string.ob_date_2), extra = Extra.DATE),
    SetupStep(R.string.ob_tank_t, Art.TANK, points = listOf(R.string.ob_tank_1, R.string.ob_tank_2)),
    SetupStep(R.string.ob_beans_t, Art.BEANS, points = listOf(R.string.ob_beans_1, R.string.ob_beans_2, R.string.ob_beans_3)),
    SetupStep(R.string.ob_lock_t, Art.LOCK, points = listOf(R.string.ob_lock_1, R.string.ob_lock_2, R.string.ob_lock_3)),
    SetupStep(R.string.ob_flush_t, Art.FLUSH, points = listOf(R.string.ob_flush_1, R.string.ob_flush_2, R.string.ob_flush_3, R.string.ob_flush_4)),
    SetupStep(R.string.ob_ready_t, Art.READY, body = R.string.ob_ready_b),
)

private fun accessoriesFor(profile: MachineProfile): List<Int> = buildList {
    if (profile.hasSingleBasket) add(R.string.ob_acc_single)
    add(R.string.ob_acc_double)
    if (profile.hasLuxeBasket) add(R.string.ob_acc_luxe)
    add(R.string.ob_acc_portafilter)
    if (profile.hasIntegratedTamper) {
        add(R.string.ob_acc_tamper_pro)
        add(R.string.ob_acc_jug_xl)
    } else {
        add(R.string.ob_acc_funnel)
        add(R.string.ob_acc_tamper)
    }
    add(R.string.ob_acc_disc)
    add(R.string.ob_acc_brush)
    add(R.string.ob_acc_tablets)
    add(R.string.ob_acc_descale)
    add(R.string.ob_acc_strip)
    add(R.string.ob_acc_filter)
    add(R.string.ob_acc_housing)
}

/** The water filter's date dial runs two months (manual: "set date 2 months ahead"). */
private const val FILTER_MONTHS = 2L


/**
 * First-time setup of the machine, step by step from the manual, each step with a looping
 * studio clip (rendered by tools/setup-art). Hardness and the filter date go straight into Care.
 */
@Composable
fun SetupScreen(vm: LuxeViewModel, onExit: () -> Unit, onAddBean: () -> Unit) {
    val settings by vm.settings.collectAsState()
    SetupScreen(settings, vm::put, onExit, onAddBean)
}

/** @param startAt first step shown (screenshot tests). */
@Composable
fun SetupScreen(
    settings: Map<String, String>, put: (String, String) -> Unit, onExit: () -> Unit, onAddBean: () -> Unit, startAt: Int = 0,
) {
    val c = LocalLuxe.current
    var step by rememberSaveable { mutableIntStateOf(startAt) }
    val hd = settings[CareKeys.HD]?.toIntOrNull()
    val today = LocalDate.now()
    val filterDue = today.plusMonths(FILTER_MONTHS)
    val last = STEPS.lastIndex

    fun forward() {
        when (STEPS[step].extra) {
            // Leaving the filter step forward means the filter went in today.
            Extra.DATE -> put(CareKeys.FILTER, today.toEpochDay().toString())
            else -> Unit
        }
        if (step == last) {
            put(SETUP_DONE_KEY, today.toEpochDay().toString())
            onExit()
        } else step++
    }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        /* ----- the stage ----- */
        Box(Modifier.width(300.dp).fillMaxHeight().glass(24.dp)) {
            AnimatedContent(
                step,
                transitionSpec = { fadeIn(tween(320, delayMillis = 80)) togetherWith fadeOut(tween(140)) },
                label = "stage",
            ) { i ->
                val st = STEPS[i]
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp))) {
                    // Timers float over the bottom of the clip of what they time (strip, filter); the clip moves up for them.
                    val lift = if (st.timers.isEmpty()) 0.dp else (st.timers.size * 50 + 10).dp / 2
                    Stage(st, lift = lift)
                    if (st.timers.isNotEmpty()) {
                        Column(
                            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) { st.timers.forEach { StepTimer(it, Modifier.fillMaxWidth()) } }
                    }
                }
            }
        }

        /* ----- the words ----- */
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
                Lab(stringResource(R.string.ob_lab) + " · " + stringResource(R.string.ob_step_of, step + 1, STEPS.size), Modifier.weight(1f))
                // Quiet way out: the guide can be reopened from Care.
                Row(
                    Modifier.press(onClick = onExit).height(36.dp).padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LuxeIcon(Icons.Back, 14.dp, c.mute)
                    Txt(stringResource(R.string.ob_exit), size = 14.sp, weight = FontWeight.SemiBold, color = c.mute, maxLines = 1)
                }
            }
            Progress(step, STEPS.size) { step = it }
            AnimatedContent(
                step,
                Modifier.weight(1f).fillMaxWidth().padding(top = 14.dp),
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(tween(320)) { it / 6 * dir } + fadeIn(tween(320))) togetherWith
                        (slideOutHorizontally(tween(180)) { -it / 8 * dir } + fadeOut(tween(140)))
                },
                label = "words",
            ) { i ->
                Words(STEPS[i], hd = hd, filterDue = filterDue) { put(CareKeys.HD, it.toString()) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                if (step == last) {
                    Ghost(stringResource(R.string.ob_add_bean), Modifier.width(200.dp), icon = Icons.Plus) {
                        put(SETUP_DONE_KEY, today.toEpochDay().toString())
                        onAddBean()
                    }
                    Cta(stringResource(R.string.ob_finish), Modifier.width(200.dp)) { forward() }
                } else {
                    // The same back / forward row as the brew guide and the recipes.
                    BackNext(stringResource(R.string.ob_next), if (step > 0) { { step-- } } else null, { forward() })
                }
            }
        }
    }
}

/** One segment per step; tap a segment to jump there. */
@Composable
private fun Progress(step: Int, count: Int, onPick: (Int) -> Unit) {
    val c = LocalLuxe.current
    Row(Modifier.fillMaxWidth().height(18.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until count) {
            val on by animateFloatAsState(if (i <= step) 1f else 0f, tween(300), label = "seg$i")
            Box(
                Modifier.weight(1f).height(18.dp).press { onPick(i) },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.fillMaxWidth().height(if (i == step) 5.dp else 3.dp).clip(RoundedCornerShape(3.dp)).background(c.track))
                Box(
                    Modifier.fillMaxWidth().height(if (i == step) 5.dp else 3.dp).clip(RoundedCornerShape(3.dp))
                        .background(c.fill.copy(alpha = on * if (i == step) 1f else .55f)),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Words(s: SetupStep, hd: Int?, filterDue: LocalDate, onHardness: (Int) -> Unit) {
    val c = LocalLuxe.current
    val locale = LocalAppLocale.current
    val dateLabel = filterDue.format(DateTimeFormatter.ofPattern("d MMMM yyyy", locale))
    val scroll = rememberScrollState()
    Column(
        Modifier.fillMaxSize().then(if (scroll.canScrollForward) Modifier.fadeBottom(.82f) else Modifier).verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        H(stringResource(s.title), 26.sp)
        s.body?.let { Txt(stringResource(it), size = 18.sp, lineHeight = 25.sp, color = c.soft) }
        if (s.points.isNotEmpty()) {
            val tight = s.points.size >= 4
            Column(verticalArrangement = Arrangement.spacedBy(if (tight) 6.dp else 10.dp)) {
                s.points.forEachIndexed { n, res ->
                    val text = when (res) {
                        R.string.ob_hd_3 -> if (hd != null) stringResource(res, hd) else stringResource(R.string.ob_hd_3_unknown)
                        R.string.ob_date_1 -> stringResource(res, dateLabel)
                        else -> stringResource(res)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        NumberDisc((n + 1).toString(), 26.dp)
                        Txt(
                            text, Modifier.padding(top = if (tight) 2.dp else 1.dp),
                            size = if (tight) 16.sp else 17.sp, lineHeight = if (tight) 21.sp else 23.sp, color = c.ink,
                        )
                    }
                }
            }
        }
        if (s.art == Art.WASH) NoteCard(stringResource(R.string.ob_wash_warn), inline = true)
        when (s.extra) {
            Extra.VIDEO -> VideoCard()
            Extra.ACCESSORIES -> Accessories()
            Extra.HARDNESS -> HardnessPicker(hd, onHardness)
            Extra.DATE -> Txt(stringResource(R.string.ob_date_note), size = 14.sp, color = c.mute, lineHeight = 19.sp)
            Extra.NONE -> Unit
        }
    }
}

@Composable
private fun VideoCard() {
    val c = LocalLuxe.current
    val profile = LocalMachineProfile.current
    Row(
        Modifier.fillMaxWidth().glass(20.dp).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QrCode(profile.model.officialVideoUrl, 76.dp)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(c.fill), contentAlignment = Alignment.Center) { LuxeIcon(Icons.Play, 13.dp, c.onFill) }
                Txt(stringResource(R.string.ob_video_t), size = 16.sp, weight = FontWeight.Bold)
            }
            Txt(stringResource(R.string.ob_video_b), size = 14.sp, lineHeight = 19.sp, color = c.soft)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Accessories() {
    val c = LocalLuxe.current
    val profile = LocalMachineProfile.current
    val items = remember(profile) { accessoriesFor(profile) }
    var found by rememberSaveable { mutableStateOf(setOf<Int>()) }
    val matched = found.count { it in items }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Lab(stringResource(R.string.ob_unbox_count, matched, items.size), color = if (matched == items.size) c.acc else c.mute)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items.forEach { res ->
                val on = res in found
                val shape = RoundedCornerShape(18.dp)
                Row(
                    Modifier.press { found = if (on) found - res else found + res }
                        .height(36.dp).clip(shape)
                        .background(if (on) c.inv else c.chip)
                        .border(1.dp, if (on) c.inv else c.line, shape)
                        .padding(start = if (on) 8.dp else 14.dp, end = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (on) LuxeIcon(Icons.Check, 16.dp, c.acc)
                    Txt(stringResource(res), size = 14.sp, weight = FontWeight.SemiBold, color = if (on) c.onInv else c.soft, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun HardnessPicker(hd: Int?, onPick: (Int) -> Unit) {
    val c = LocalLuxe.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Lab(stringResource(R.string.ob_strip_4), color = if (hd != null) StripPurple else c.mute)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (n in 0..5) {
                val on = n == hd
                Box(
                    Modifier.press { onPick(n) }.size(44.dp).clip(CircleShape)
                        .background(if (on) StripPurple else Color.Transparent)
                        .border(1.5.dp, if (on) StripPurple else c.edge, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { H(n.toString(), 18.sp, color = if (on) Color.White else c.ink, tabular = true, maxLines = 1) }
            }
        }
    }
}

/** Countdown pill: tap to start, tap again to stop; a ring empties as the time runs. */
@Composable
private fun StepTimer(t: Timer, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    val haptic = LocalHapticFeedback.current
    var startedAt by remember { mutableLongStateOf(0L) }
    var left by remember { mutableIntStateOf(t.seconds) }
    var done by remember { mutableStateOf(false) }
    val running = startedAt > 0L && !done
    LaunchedEffect(startedAt) {
        if (startedAt == 0L) return@LaunchedEffect
        while (true) {
            val l = t.seconds - ((System.currentTimeMillis() - startedAt) / 1000).toInt()
            left = l.coerceAtLeast(0)
            if (l <= 0) {
                done = true
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                break
            }
            delay(200)
        }
    }
    val label = stringResource(t.label)
    val clock = "%d:%02d".format(left / 60, left % 60)
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier.press {
            when {
                running -> { startedAt = 0L; left = t.seconds }
                done -> { done = false; left = t.seconds; startedAt = 0L }
                else -> startedAt = System.currentTimeMillis()
            }
        }
            .height(44.dp).clip(shape)
            .background(if (done) c.fill else c.chip)
            .border(1.dp, if (running) c.acc else if (done) c.fill else c.edge, shape)
            .padding(start = 8.dp, end = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val frac = left / t.seconds.toFloat()
        Canvas(Modifier.size(24.dp)) {
            val sw = 2.5.dp.toPx()
            drawCircle(if (done) c.onFill.copy(alpha = .3f) else c.track, radius = size.minDimension / 2 - sw / 2, style = Stroke(sw))
            if (!done) drawArc(c.acc, -90f, 360f * frac, false, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), style = Stroke(sw, cap = StrokeCap.Round))
            else drawPath(
                Path().apply { moveTo(size.width * .28f, size.height * .52f); lineTo(size.width * .44f, size.height * .68f); lineTo(size.width * .74f, size.height * .34f) },
                c.onFill, style = Stroke(sw, cap = StrokeCap.Round),
            )
        }
        Txt(
            if (done) stringResource(R.string.ob_timer_done, label) else stringResource(R.string.ob_timer_start, label, clock),
            size = 14.sp, weight = FontWeight.Bold, color = if (done) c.onFill else if (running) c.acc else c.ink, maxLines = 1, minSize = 12.sp,
        )
    }
}

/* ============================== the stage ============================== */

/** Purple of a test-strip pad at the highest hardness (the picker uses it). */
private val StripPurple = Color(0xFF9A63D6)

private const val CLIP_W = 660f
private const val CLIP_H = 792f

/**
 * The step's optional local clip (generated by `tools/setup-video/build_clips.py`), or a clean Vetrina
 * visual card with the model badge and step icon when clips aren't bundled in the APK.
 */
@Composable
private fun Stage(s: SetupStep, lift: Dp) {
    val ctx = LocalContext.current
    val c = LocalLuxe.current
    val profile = LocalMachineProfile.current
    val i = s.art.ordinal
    val clipName = "setup_%02d".format(Locale.US, i)
    val clipRev = ClipAssets.revision
    val hasClip = remember(profile.model, clipName, clipRev) { ClipAssets.hasClip(ctx, profile.model, clipName) }
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }

    if (hasClip) {
        BoxWithConstraints(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = enter.value
                scaleX = 1.04f - .04f * enter.value
                scaleY = 1.04f - .04f * enter.value
            },
            contentAlignment = Alignment.Center,
        ) {
            val k = max(maxWidth.value / CLIP_W, (maxHeight.value + lift.value) / CLIP_H)
            Box(Modifier.offset(y = -lift / 2).requiredSize((CLIP_W * k).dp, (CLIP_H * k).dp)) {
                Clip(clipName, profile.model, CLIP_W, CLIP_H, playing = true, modifier = Modifier.matchParentSize())
            }
        }
    } else {
        val icon = when (s.art) {
            Art.MACHINE -> Icons.Espresso
            Art.LEVEL -> Icons.Clock
            Art.TAPE -> Icons.Bag
            Art.WASH -> Icons.Water
            Art.STRIP -> Icons.Water
            Art.HD -> Icons.Dial
            Art.FILTER -> Icons.Filter
            Art.DATE -> Icons.Clock
            Art.TANK -> Icons.Water
            Art.BEANS -> Icons.BeanSmall
            Art.LOCK -> Icons.Espresso
            Art.FLUSH -> Icons.Water
            Art.READY -> Icons.Check
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 22.dp)
                .padding(bottom = lift * 1.4f)
                .graphicsLayer { alpha = enter.value },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            Lab(stringResource(profile.model.shortRes) + " · " + profile.code, color = c.acc)
            Box(
                Modifier
                    .size(104.dp)
                    .clip(CircleShape)
                    .background(c.chip)
                    .border(1.5.dp, c.acc.copy(alpha = .45f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                LuxeIcon(icon, 44.dp, c.acc)
            }
            H(stringResource(R.string.ob_step_of, i + 1, STEPS.size), 22.sp, color = c.ink, tabular = true)
            Txt(
                stringResource(s.title),
                size = 15.sp,
                color = c.soft,
                lineHeight = 20.sp,
                maxLines = 2,
                align = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

