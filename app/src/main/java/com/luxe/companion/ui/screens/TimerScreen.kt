package com.luxe.companion.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.luxe.companion.BrewSetup
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.TimerPhase
import com.luxe.companion.data.machine.CommunityAdvice
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.ui.components.LinkAction
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.drinkName
import com.luxe.companion.ui.components.EarRow
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.DimReason
import com.luxe.companion.data.Coach
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import com.luxe.companion.ui.components.InfoRow
import com.luxe.companion.ui.components.InvButton
import com.luxe.companion.ui.components.Lab
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.luxe.companion.ui.components.fadeBottom
import com.luxe.companion.ui.components.MetalRing
import com.luxe.companion.ui.components.Tag
import androidx.compose.foundation.layout.BoxWithConstraints
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.RoundButton
import com.luxe.companion.ui.components.Strong
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.core
import com.luxe.companion.ui.components.face
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.components.steel
import com.luxe.companion.ui.components.steelDisc
import androidx.compose.runtime.collectAsState
import com.luxe.companion.data.machine.AppPrefs
import com.luxe.companion.ui.theme.DmSans
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LocalMicGranted
import com.luxe.companion.ui.theme.LocalRequestMic
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Full ring = 40 s, so the 25 to 30 s community band sits at 225 to 270 degrees as in the design. */
private const val RING_SECONDS = 40f

@Composable
private fun sec(v: Double) = String.format(LocalAppLocale.current, "%.1f", v)

/**
 * Seconds the ring and the community window are about: the main extraction once the microphone
 * heard it start (the ES601EU's ~10 s pre-infusion is the machine's own and always the same),
 * otherwise the whole shot.
 */
private fun ringSeconds(vm: LuxeViewModel): Double = vm.mainStartS?.let { (vm.elapsedS - it).coerceAtLeast(0.0) } ?: vm.elapsedS

@Composable
fun TimerScreen(
    vm: LuxeViewModel, setup: BrewSetup, onPuck: () -> Unit, onTaste: () -> Unit,
    /** Inside a recipe: the shot is one step of it, so the main action goes back to the recipe. */
    onRecipe: (() -> Unit)? = null,
) {
    val c = LocalLuxe.current
    val drink = setup.drink
    val phase = vm.phase
    val target = setup.targetMl
    val timed = drink.kind == DrinkKind.ESPRESSO // the community window is about espresso shots only

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    /* ----- what is brewing, as the guide's header shows it (owner, 2026-12-12): the ring gets the room ----- */
    Row(
        Modifier.fillMaxWidth().height(36.dp).padding(start = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        H(drinkName(drink), 24.sp, Modifier.weight(1f), maxLines = 1, minSize = 18.sp)
        Tag(drink.basket?.let { stringResource(it.shortRes) } ?: "—")
        val dose = drink.doseG?.let { stringResource(R.string.value_g, num(it)) }
        val out = target?.let { stringResource(R.string.value_ml, num(it)) }
        if (dose != null || out != null) Tag(listOfNotNull(dose, out).joinToString(" → "))
        Tag(setup.grindUsed.toString(), stringResource(R.string.tag_grind))
        Tag(setup.strength.glyph, valueColor = c.acc)
        setup.brewTemp?.let { Tag(it.label, stringResource(R.string.brew_temp_tag)) }
    }
    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        /* ----- the shot's phases, and the hands-on buttons under them ----- */
        Column(
            Modifier
                .width(232.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .glass(22.dp)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Lab(stringResource(R.string.phases))
                val drip = vm.firstDripS
                val elapsed = vm.elapsedS
                val main = vm.mainStartS
                PhaseRow(stringResource(R.string.phase_pre), main?.let { sec(it) + " s" }, accent = false)
                PhaseRow(stringResource(R.string.phase_main), main?.let { sec((elapsed - it).coerceAtLeast(0.0)) + " s" }, accent = main != null)
                PhaseRow(stringResource(R.string.phase_drip), drip?.let { sec(it) + " s" }, accent = false)
                PhaseRow(stringResource(R.string.phase_total), if (phase == TimerPhase.READY) null else sec(elapsed) + " s", accent = false)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                // The machine's START BREW starts the timer; by hand is only the fallback.
                when (phase) {
                    TimerPhase.READY -> Ghost(stringResource(R.string.timer_manual_start), Modifier.fillMaxWidth(), icon = Icons.Play) { vm.startShot() }
                    TimerPhase.RUNNING -> {
                        DripButton(marked = vm.firstDripS != null) { vm.markFirstDrip() }
                        Cta(stringResource(R.string.timer_stop), Modifier.weight(1f), trailing = null) { vm.stopShot() }
                    }
                    // Quiet: once the shot is over the amber goes to the taste.
                    TimerPhase.DONE -> Ghost(stringResource(R.string.timer_new), Modifier.fillMaxWidth(), icon = Icons.Refresh) { vm.resetTimer() }
                }
            }
        }

        /* ----- the ring, as big as the height allows, and one line under it ----- */
        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
            val ring = minOf(maxWidth, maxHeight - 44.dp)
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ShotRing(vm, timed, ring)
                Box(Modifier.height(34.dp), contentAlignment = Alignment.Center) {
                    val micGranted = LocalMicGranted.current
                    val requestMic = LocalRequestMic.current
                    val settings by vm.settings.collectAsState()
                    if (phase != TimerPhase.DONE) {
                        when {
                            vm.pumpListening -> EarRow(stringResource(if (vm.pumpOn) R.string.pump_on else R.string.step_brew_listening), heard = vm.pumpOn, level = vm::pumpLevel, modifier = Modifier.width(300.dp))
                            !micGranted && AppPrefs.audioPumpOn(settings) -> Ghost(stringResource(R.string.mic_enable_short), height = 34.dp, icon = Icons.Mic, onClick = requestMic)
                        }
                    } else WindowLine(vm, timed)
                }
            }
        }

        /* ----- optional yield check and next steps ----- */
        Column(
            Modifier
                .width(232.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (phase == TimerPhase.READY) ReadyCard(Modifier.weight(1f)) else YieldCard(vm, target, vm.usualYieldG, Modifier.weight(1f))
            // Dim until the shot is over (and say so), then they light up one after the other.
            val done = phase == TimerPhase.DONE
            if (!done) DimReason(stringResource(R.string.timer_after_shot), Modifier.padding(start = 6.dp))
            val puckOn by animateFloatAsState(if (done) 1f else 0f, tween(450, delayMillis = if (done) 150 else 0), label = "puckOn")
            val tasteOn by animateFloatAsState(if (done) 1f else 0f, tween(450, delayMillis = if (done) 450 else 0), label = "tasteOn")
            val inRecipe = setup.recipe != null && onRecipe != null
            Ghost(
                stringResource(if (inRecipe) R.string.rate_taste else R.string.check_puck),
                Modifier.fillMaxWidth().graphicsLayer {
                    alpha = .35f + .65f * puckOn
                    val k = .94f + .06f * puckOn
                    scaleX = k; scaleY = k
                },
                enabled = done, icon = if (inRecipe) Icons.Check else Icons.Camera, onClick = if (inRecipe) onTaste else onPuck,
            )
            Box(
                Modifier.fillMaxWidth().graphicsLayer {
                    alpha = .35f + .65f * tasteOn
                    val k = .94f + .06f * tasteOn
                    scaleX = k; scaleY = k
                },
            ) {
                // In a recipe the milk is still to come: back to it first, the taste can wait (it is in the log).
                val label = if (inRecipe) stringResource(R.string.timer_back_recipe, drinkName(setup.recipe!!)) else stringResource(R.string.rate_taste)
                val go = if (inRecipe) onRecipe!! else onTaste
                if (done) Cta(label, Modifier.fillMaxWidth().then(Modifier.drawBehindPulseIf(true)), onClick = go)
                else Cta(label, Modifier.fillMaxWidth(), enabled = false) {}
            }
        }
    }
}
}

@Composable
private fun PhaseRow(label: String, value: String?, accent: Boolean) {
    val c = LocalLuxe.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Txt(label, Modifier.weight(1f), size = 15.sp, color = c.soft, maxLines = 1)
        H(value ?: "—", 19.sp, color = if (accent) c.acc else c.ink, tabular = true, maxLines = 1)
    }
}

/** Steel button with a drop: tap when the first drop reaches the cup. Sits right next to Stop. */
@Composable
private fun DripButton(marked: Boolean, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val label = stringResource(R.string.mark_drip)
    val pulse = rememberInfiniteTransition(label = "drip").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "p",
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        MetalRing(
            52.dp,
            Modifier
                .press(enabled = !marked, onClick = onClick)
                .graphicsLayer { alpha = if (marked) .5f else 1f }
                .then(if (marked) Modifier else Modifier.drawBehindPulse(c.fillSh, pulse))
                .semantics { contentDescription = label },
        ) {
            if (marked) Txt("✓", size = 18.sp, weight = FontWeight.Bold, color = c.acc)
            else LuxeIcon(Icons.Drop, 20.dp, c.acc)
        }
    }
}

private fun Modifier.drawBehindPulse(colour: androidx.compose.ui.graphics.Color, pulse: State<Float>): Modifier =
    this.drawBehind { drawCircle(colour, radius = size.minDimension / 2f + 9.dp.toPx() * pulse.value) }

@Composable
private fun ShotRing(vm: LuxeViewModel, timed: Boolean, ringSize: androidx.compose.ui.unit.Dp = 262.dp) {
    val c = LocalLuxe.current
    val phase = vm.phase
    val measurer = rememberTextMeasurer()
    // The band on the ring: the owner's balanced shots of this coffee, else the community 25–30 s.
    val bandLo = vm.timeBand?.start?.toFloat() ?: CommunityAdvice.SHOT_MIN_S.toFloat()
    val bandHi = vm.timeBand?.endInclusive?.toFloat() ?: CommunityAdvice.SHOT_MAX_S.toFloat()
    val still = remember { mutableFloatStateOf(0f) }
    val glow: State<Float> = if (phase != TimerPhase.DONE) {
        rememberInfiniteTransition(label = "breathe").animateFloat(
            0f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "g",
        )
    } else {
        still
    }
    // The drip marker pops in when the first drop is marked.
    val dripPop by animateFloatAsState(if (vm.firstDripS != null) 1f else 0f, spring(dampingRatio = .45f), label = "pop")
    val labelStyle = TextStyle(fontFamily = DmSans, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.mute)

    Box(Modifier.size(ringSize), contentAlignment = Alignment.Center) {
        // Static layer: bezel, track, community band, second ticks, band labels, face.
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            val r = size.minDimension / 2f
            steelDisc(c.steelSh)
            drawCircle(c.well, r - 9.dp.toPx())
            val w = 12.dp.toPx()
            val rr = r - 19.dp.toPx()
            val tl = Offset(center.x - rr, center.y - rr)
            val sz = Size(rr * 2, rr * 2)
            drawArc(c.track, 0f, 360f, false, tl, sz, style = Stroke(w))
            if (timed) {
                val from = bandLo / RING_SECONDS * 360f
                val sweep = (bandHi - bandLo) / RING_SECONDS * 360f
                drawArc(c.band, -90f + from, sweep, false, tl, sz, style = Stroke(w))
            }
            val fr = r - 25.dp.toPx()
            face(c, fr)
            // One tick per second just inside the face, longer every 5 s.
            for (s in 0 until RING_SECONDS.toInt()) {
                val major = s % 5 == 0
                rotate(s / RING_SECONDS * 360f) {
                    val y0 = center.y - fr + 4.dp.toPx()
                    drawLine(
                        if (major) c.tick2 else c.tick,
                        Offset(center.x, y0),
                        Offset(center.x, y0 + (if (major) 7 else 3).dp.toPx()),
                        (if (major) 1.5f else 1f).dp.toPx(),
                        StrokeCap.Round,
                    )
                }
            }
            // While waiting, the face belongs to the START BREW prompt: no second labels.
            val labels = when {
                phase == TimerPhase.READY -> emptyList()
                timed -> listOf(0, 10, 20, 30).filter { abs(it - bandLo) >= 4 && abs(it - bandHi) >= 4 } + listOf(Math.round(bandLo), Math.round(bandHi))
                else -> listOf(0, 10, 20, 30)
            }
            for (s in labels) {
                val a = Math.toRadians((s / RING_SECONDS * 360f - 90f).toDouble())
                val lr = fr - 25.dp.toPx()
                val layout = measurer.measure(s.toString(), labelStyle.copy(color = if (timed && (s == Math.round(bandLo) || s == Math.round(bandHi))) c.acc else c.mute))
                drawText(
                    layout,
                    topLeft = Offset(
                        center.x + (lr * cos(a)).toFloat() - layout.size.width / 2f,
                        center.y + (lr * sin(a)).toFloat() - layout.size.height / 2f,
                    ),
                )
            }
        }
        // Progress: dimmer before the first drop (pre-infusion), full after it, with a glowing head.
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            val r = size.minDimension / 2f
            val rr = r - 19.dp.toPx()
            val tl = Offset(center.x - rr, center.y - rr)
            val sz = Size(rr * 2, rr * 2)
            val w = 12.dp.toPx()
            val elapsed = ringSeconds(vm).toFloat()
            val deg = (elapsed / RING_SECONDS).coerceAtMost(1f) * 360f
            if (deg <= 0f) return@Canvas
            val off = (vm.mainStartS ?: 0.0).toFloat()
            val drip = vm.firstDripS?.toFloat()?.minus(off)?.takeIf { it > 0f }
            val dripDeg = drip?.let { (it / RING_SECONDS).coerceAtMost(1f) * 360f }
            if (dripDeg == null) {
                drawArc(c.fill.copy(alpha = .5f), -90f, deg, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
            } else {
                drawArc(c.fill.copy(alpha = .5f), -90f, dripDeg, false, tl, sz, style = Stroke(w))
                drawArc(c.fill, -90f + dripDeg, deg - dripDeg, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
            }
            if (phase == TimerPhase.RUNNING) {
                val a = Math.toRadians((deg - 90f).toDouble())
                val head = Offset(center.x + (rr * cos(a)).toFloat(), center.y + (rr * sin(a)).toFloat())
                drawCircle(c.fillSh, 13.dp.toPx(), head)
                drawCircle(c.fill, 7.dp.toPx(), head)
            }
        }
        // First-drop marker on the ring, and the breathing glow.
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            val r = size.minDimension / 2f
            val drip = vm.firstDripS?.minus(vm.mainStartS ?: 0.0)?.takeIf { it > 0.0 }
            if (drip != null && dripPop > 0f) {
                val rr = r - 19.dp.toPx()
                val a = Math.toRadians(((drip / RING_SECONDS).coerceAtMost(1.0) * 360.0 - 90.0))
                val p = Offset(center.x + (rr * cos(a)).toFloat(), center.y + (rr * sin(a)).toFloat())
                drawCircle(c.inv, 9.dp.toPx() * dripPop, p)
                drawCircle(c.fill, 9.dp.toPx() * dripPop, p, style = Stroke(2.dp.toPx()))
                // Tiny drop glyph inside the marker.
                val d = 3.dp.toPx() * dripPop
                drawCircle(c.fill, d, Offset(p.x, p.y + d * .4f))
                drawLine(c.fill, Offset(p.x, p.y - d * 1.6f), Offset(p.x, p.y + d * .2f), d * 1.2f, StrokeCap.Round)
            }
            val g = glow.value
            if (g > 0f) {
                val fr = r - 25.dp.toPx()
                drawCircle(c.fill.copy(alpha = .55f * g), fr - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
            }
        }
        if (phase == TimerPhase.READY) {
            // Waiting: the one thing to do is on the machine.
            Column(Modifier.padding(top = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Lab(stringResource(R.string.timer_now_machine))
                // One word per line, each centred: big enough to read from across the kitchen.
                stringResource(R.string.timer_press).split("\n").forEach { w -> H(w, 36.sp, color = c.acc, maxLines = 1) }
                Txt(stringResource(R.string.timer_press_sub), Modifier.widthIn(max = 150.dp), size = 14.sp, lineHeight = 18.sp, color = c.soft, align = TextAlign.Center)
            }
        } else Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val main = vm.mainStartS
            // Done and timed by hand: the extraction is estimated as the total less the pre-infusion,
            // as the coach does; the total stays readable underneath.
            val estimate = phase == TimerPhase.DONE && timed && main == null && vm.elapsedS - Coach.PRE_INFUSION_S > 3
            Lab(
                stringResource(
                    when {
                        main != null -> R.string.seconds_main
                        estimate -> R.string.seconds_est
                        vm.americanoWater && phase == TimerPhase.RUNNING -> R.string.seconds
                        vm.heard && phase == TimerPhase.RUNNING -> R.string.seconds_pre
                        else -> R.string.seconds
                    },
                ),
            )
            H(
                sec(if (estimate) vm.elapsedS - Coach.PRE_INFUSION_S else ringSeconds(vm)), 64.sp,
                tabular = true, letterSpacing = (-0.04).em, maxLines = 1,
            )
            if (phase == TimerPhase.DONE && (main != null || estimate)) {
                // The total is in the phases card; a long line here would run into the ring's "25" mark.
                if (estimate) Txt(stringResource(R.string.timer_total_est), size = 14.sp, color = c.soft, maxLines = 1)
                return@Column
            }
            val hint = when (phase) {
                TimerPhase.READY -> stringResource(R.string.timer_ready)
                TimerPhase.RUNNING -> stringResource(
                    when {
                        vm.americanoWater -> R.string.timer_water
                        vm.heard && main == null -> R.string.timer_pre
                        vm.heard || vm.pumpOn -> R.string.timer_main
                        else -> R.string.timer_wait_stop
                    },
                )
                TimerPhase.DONE -> stringResource(if (vm.heard) R.string.timer_heard_stop else R.string.timer_stopped)
            }
            AnimatedContent(hint, transitionSpec = { (fadeIn(tween(200)) + scaleIn(initialScale = .95f)) togetherWith fadeOut(tween(90)) }, label = "hint") { h ->
                Txt(h, Modifier.widthIn(max = 160.dp), size = 14.sp, lineHeight = 18.sp, color = c.soft, align = TextAlign.Center)
            }

        }
    }
}

/** A soft amber halo that breathes around the button once the shot is done. */
@Composable
private fun Modifier.drawBehindPulseIf(on: Boolean): Modifier {
    if (!on) return this
    val c = LocalLuxe.current
    val p = rememberInfiniteTransition(label = "halo").animateFloat(0f, 1f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "h")
    return this.drawBehind {
        val grow = 6.dp.toPx() * p.value
        drawRoundRect(
            c.fillSh,
            topLeft = androidx.compose.ui.geometry.Offset(-grow, -grow),
            size = androidx.compose.ui.geometry.Size(size.width + 2 * grow, size.height + 2 * grow),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2 + grow),
        )
    }
}

/** Under the ring once the shot is over: the community window and where this shot landed. */
@Composable
private fun WindowLine(vm: LuxeViewModel, timed: Boolean) {
    val c = LocalLuxe.current
    if (!timed) {
        Txt(stringResource(R.string.no_time_target), size = 14.sp, color = c.mute, maxLines = 1)
        return
    }
    val main = vm.mainStartS?.let { vm.elapsedS - it } ?: (vm.elapsedS - Coach.PRE_INFUSION_S)
    // The owner's balanced shots of this coffee, once there are two; else the community window.
    val band = vm.timeBand
    val lo = band?.start ?: CommunityAdvice.SHOT_MIN_S.toDouble()
    val hi = band?.endInclusive ?: CommunityAdvice.SHOT_MAX_S.toDouble()
    val verdict = when {
        main < lo -> R.string.timer_window_under
        main > hi -> R.string.timer_window_over
        else -> R.string.timer_window_in
    }
    Row(Modifier.height(34.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(18.dp, 6.dp).clip(RoundedCornerShape(3.dp)).background(c.band))
        Txt(
            buildAnnotatedString {
                append(
                    when {
                        band == null -> stringResource(R.string.timer_window, CommunityAdvice.SHOT_MIN_S, CommunityAdvice.SHOT_MAX_S)
                        vm.timeBandPersonal -> stringResource(R.string.timer_window_mine, num(Math.round(lo * 2) / 2.0), num(Math.round(hi * 2) / 2.0))
                        else -> stringResource(R.string.timer_window_expected, num(vm.usualYieldG ?: 0.0), num(Math.round(lo * 2) / 2.0), num(Math.round(hi * 2) / 2.0))
                    } + " · ",
                )
                // A time outside the band is information, not a fault: the taste decides.
                withStyle(SpanStyle(color = c.ink, fontWeight = FontWeight.Bold)) {
                    append(stringResource(verdict))
                }
            },
            size = 14.sp, color = c.mute, maxLines = 1, minSize = 11.sp,
        )
    }
}

/** Before the shot the right column says what to do now. */
@Composable
private fun ReadyCard(modifier: Modifier) {
    val c = LocalLuxe.current
    Column(
        modifier.fillMaxWidth().glass(22.dp).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Lab(stringResource(R.string.timer_now))
        Txt(stringResource(R.string.timer_ready_note), size = 16.sp, lineHeight = 22.sp, color = c.ink)
    }
}

/**
 * The machine pours a preset volume by itself, so weighing is optional: a check of what the cup
 * really got, in grams (1 g is about 1 ml; crema weighs next to nothing). Compared with what this
 * machine usually pours for the drink once there are a few weighed shots, else with the preset.
 */
@Composable
private fun YieldCard(vm: LuxeViewModel, target: Double?, usual: Double?, modifier: Modifier) {
    val c = LocalLuxe.current
    var open by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier
            .fillMaxWidth()
            .glass(22.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Lab(stringResource(R.string.yield_label))
        // The words scroll (with a fade) when the card is short, so the button keeps its full height.
        AnimatedContent(open, Modifier.weight(1f).padding(vertical = 6.dp), transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(90)) }, label = "yield") { measuring ->
            if (!measuring) {
                Column(Modifier.fadeBottom(.8f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Txt(
                        when {
                            target == null -> stringResource(R.string.yield_no_target)
                            usual != null -> stringResource(R.string.yield_explain_usual, num(target), num(usual))
                            else -> stringResource(R.string.yield_explain, num(target))
                        },
                        size = 15.sp, lineHeight = 20.sp, color = c.soft,
                    )
                    Txt(stringResource(R.string.yield_how), size = 14.sp, lineHeight = 18.sp, color = c.mute)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        RoundButton("−", stringResource(R.string.yield_less)) { vm.nudgeYield(-0.5) }
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
                            H(sec(vm.yieldMl), 26.sp, tabular = true, maxLines = 1)
                            Txt(stringResource(R.string.g), Modifier.padding(bottom = 3.dp), size = 14.sp, color = c.mute)
                        }
                        RoundButton("+", stringResource(R.string.yield_more)) { vm.nudgeYield(0.5) }
                    }
                    val ref = usual ?: target
                    val diff = ref?.let { vm.yieldMl - it }
                    val signed = diff?.let { (if (it > 0) "+" else "−") + num(abs(it)) } ?: ""
                    val text = when {
                        ref == null || diff == null -> stringResource(R.string.yield_no_target)
                        usual != null && abs(diff) < 0.01 -> stringResource(R.string.yield_on_usual, num(usual))
                        usual != null -> stringResource(R.string.yield_diff_usual, signed, num(usual))
                        abs(diff) < 0.01 -> stringResource(R.string.yield_on_target, num(ref))
                        else -> stringResource(R.string.yield_diff, signed, num(ref))
                    }
                    // The weighed dose (portafilter tared empty, weighed after grinding) turns the yield into a ratio.
                    if (vm.doseTouched) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            RoundButton("−", stringResource(R.string.dose_less)) { vm.nudgeDose(-0.1) }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                                Txt(stringResource(R.string.dose_label), Modifier.padding(bottom = 2.dp), size = 14.sp, color = c.mute)
                                H(num(vm.doseG), 20.sp, tabular = true, maxLines = 1)
                                Txt(stringResource(R.string.g), Modifier.padding(bottom = 2.dp), size = 14.sp, color = c.mute)
                            }
                            RoundButton("+", stringResource(R.string.dose_more)) { vm.nudgeDose(0.1) }
                        }
                        val ratio = if (vm.doseG > 0) String.format(LocalAppLocale.current, "%.1f", vm.yieldMl / vm.doseG) else "—"
                        Txt(
                            stringResource(R.string.dose_ratio, num(vm.doseG), num(vm.yieldMl), ratio),
                            Modifier.fillMaxWidth(), size = 14.sp, lineHeight = 18.sp, color = c.soft, align = TextAlign.Center,
                        )
                    } else {
                        Txt(text, Modifier.fillMaxWidth(), size = 14.sp, lineHeight = 18.sp, color = c.soft, align = TextAlign.Center)
                        LinkAction(stringResource(R.string.dose_add), Modifier.align(Alignment.CenterHorizontally)) { vm.touchDose() }
                    }
                }
            }
        }
        if (!open) Ghost(stringResource(R.string.yield_measured), Modifier.fillMaxWidth(), height = 46.dp, icon = Icons.Scale) { open = true; vm.touchYield() }
    }
}
