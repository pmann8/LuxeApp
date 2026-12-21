package com.luxe.companion.ui.screens

import android.os.SystemClock
import androidx.compose.ui.graphics.Shadow
import androidx.compose.animation.core.FastOutSlowInEasing
import com.luxe.companion.ui.theme.LuxeTheme
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.graphics.ImageBitmap
import com.luxe.companion.guide.GuidePhotos
import com.luxe.companion.guide.PhotoSpot
import com.luxe.companion.ui.components.GuidePhotoView
import com.luxe.companion.ui.components.rememberPhoto
import com.luxe.companion.data.machine.AppPrefs
import com.luxe.companion.data.machine.MachineModel
import com.luxe.companion.data.machine.MachineProfile
import com.luxe.companion.ui.components.Clip
import com.luxe.companion.ui.components.drinkName
import com.luxe.companion.ui.components.ClipAssets
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalMachineProfile
import com.luxe.companion.ui.theme.LocalMicGranted
import com.luxe.companion.ui.theme.LocalRequestMic
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import kotlinx.coroutines.delay
import java.util.Locale

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.luxe.companion.BrewSetup
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.TimerPhase
import com.luxe.companion.R
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.data.machine.Basket
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.Strength
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.BackNext
import com.luxe.companion.ui.components.EarRow
import com.luxe.companion.ui.components.LcdDigits
import com.luxe.companion.ui.components.Tag
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.border
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.NumberDisc
import com.luxe.companion.ui.components.markBold
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.layout.Spacer
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.face
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.components.steelDisc
import com.luxe.companion.ui.theme.LocalLuxe
import kotlin.math.atan2
import kotlin.math.roundToInt

/** Step 3 is tamping: the before-brew puck photo is offered there. */
private const val GRIND_STEP = 2
private const val TAMP_STEP = 3
/** Minimum angular drag per click so a 60-step dial stays deliberate and easy to fine-tune. */
private const val MIN_DRAG_DEG_PER_CLICK = 9f
/** The open step's width when the grind dial sits beside it (the grind step); wider on every other step. */
private val OPEN_W = 290.dp
/** The text column of the wide card keeps the narrow card's width, so nothing reflows when it widens. */
private val TEXT_W = OPEN_W
/** The vertical step list on the left. */
private val STEPS_W = 118.dp
/** Optional local clips per brew step (generated into `assets/clips/<model>/` via tools/setup-video). */
private val BREW_CLIPS = listOf("brew_01", "brew_02", "brew_03", "brew_04", "brew_05", "brew_06")
private val OVER_CLIP = Shadow(Color.Black.copy(alpha = .85f), blurRadius = 10f)
private const val CLIP_W = 600f
private const val CLIP_H = 480f

/** The open step's optional clip: asset name, machine model, whether bundled/playing. */
private class StepVideo(
    val name: String, val model: MachineModel, val available: Boolean, val playing: Boolean,
    val progress: () -> Float, val show: () -> Unit, val stop: () -> Unit,
)

@Composable
fun BrewScreen(
    vm: LuxeViewModel, drink: Drink, onStartTimer: () -> Unit, onPuck: () -> Unit,
    /** Screenshot tests: open on this step, with its clip already playing. */
    startStep: Int = 1, startPlaying: Boolean = false,
    /** Inside a recipe ("Guida e timer"): back to it from the header. */
    onRecipe: (() -> Unit)? = null,
) {
    val c = LocalLuxe.current
    val ctx = LocalContext.current
    val profile = LocalMachineProfile.current
    val micGranted = LocalMicGranted.current
    val settings by vm.settings.collectAsState()
    val bean by vm.activeBean.collectAsState()
    val scope = BrewPrefs.scope(bean)

    val scale = profile.grindMax
    val rec = BrewPrefs.rec(settings, scope, drink.id, scale)
    val mine = BrewPrefs.mine(settings, scope, drink.id, scale) ?: rec ?: profile.grindDefault
    val strength = Strength.ofDots(settings["strength.${drink.id}"]?.toIntOrNull()) ?: drink.defaultStrength
    val temp = BrewPrefs.temp(settings, scope)
    // Inside a recipe (owner, 2026-12-12) the guide is shorter: the recipe's own first step already fitted the
    // basket, so it starts at grinding. Step numbers stay the machine guide's (clips, ears), [shown] is what is listed.
    val recipe = vm.recipeFor
    val shown = if (recipe != null) (2..6).toList() else (1..6).toList()
    var step by rememberSaveable { mutableIntStateOf(startStep.coerceAtLeast(shown.first())) }
    var editingRec by rememberSaveable { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    // The grind step listens for the grinder; a full grind heard ending moves on to tamping.
    val onGrindStep = step == GRIND_STEP
    DisposableEffect(onGrindStep, micGranted) {
        if (onGrindStep && micGranted) vm.startGrindEar()
        onDispose { if (onGrindStep) vm.stopGrindEar() }
    }
    val heard = vm.grindsHeard
    var seen by remember { mutableIntStateOf(heard) }
    LaunchedEffect(heard) {
        if (heard > seen) {
            seen = heard
            if (step == GRIND_STEP) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                step = TAMP_STEP
            }
        }
    }

    // The app cannot see the machine's STRENGTH: when it differs from the last shot of this drink (a coach
    // step, a tap on the tag), the brew step says so loudly (owner, 2026-12-15: shot logged ••• on a •• machine).
    val shots by vm.shots.collectAsState()
    val guestOn = com.luxe.companion.data.Guest.isOn(settings)
    val lastDots = remember(shots, drink.id) { shots.filter { it.drinkId == drink.id }.maxByOrNull { it.atMillis }?.strengthDots }
    val lastStrength = Strength.ofDots(lastDots)?.takeIf { it != strength && (drink.kind == DrinkKind.ESPRESSO || drink.kind == DrinkKind.AMERICANO) }
    val steps = brewSteps(drink, strength, mine, rec, profile, lastStrength)
    val shortTitles = listOf(
        stringResource(R.string.step_short_basket), stringResource(R.string.step_short_grind, mine),
        stringResource(R.string.step_short_tamp), stringResource(R.string.step_short_lock),
        stringResource(R.string.step_short_select), stringResource(R.string.step_short_brew),
    )
    val setup = BrewSetup(drink, mine, rec, strength, temp.takeIf { drink.tempControl })
    val last = steps.size
    fun toTimer() {
        // The timer takes the microphone over before this screen lets it go: no gap in the recording.
        vm.startProbe("timer")
        onStartTimer()
    }
    fun advance() {
        if (step == GRIND_STEP) vm.markGrindNext()
        when {
            step < last -> step++
            vm.phase == TimerPhase.RUNNING -> toTimer()
            else -> { vm.startTimerFor(setup); toTimer() }
        }
    }

    // The brew step listens for the pump (owner, 2026-12-11): pressing START BREW without tapping
    // "Sono pronto" still times the shot. The pump's first pulse starts it, and the timer opens running.
    val onBrewStep = step == last
    DisposableEffect(onBrewStep, micGranted, strength, temp) {
        if (onBrewStep) {
            vm.startTimerFor(setup)
            if (micGranted) vm.startProbe("brew")
        }
        onDispose { if (onBrewStep) vm.stopProbe("brew") }
    }
    LaunchedEffect(onBrewStep, vm.phase) {
        if (onBrewStep && vm.phase == TimerPhase.RUNNING && vm.heard) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            toTimer()
        }
    }

    val clipName = BREW_CLIPS[step - 1]
    val clipRev = ClipAssets.revision
    val clipAvailable = remember(profile.model, clipName, clipRev) { ClipAssets.hasClip(ctx, profile.model, clipName) }
    var playing by remember(step, clipAvailable) {
        mutableStateOf(clipAvailable && (if (step == GRIND_STEP) startPlaying && step == startStep else true))
    }
    var photoOpen by remember(step) { mutableStateOf<Pair<ImageBitmap, PhotoSpot>?>(null) }
    val video = StepVideo(
        name = clipName, model = profile.model, available = clipAvailable, playing = playing && clipAvailable,
        progress = { 0f }, show = { if (clipAvailable) playing = true }, stop = { playing = false },
    )

    BoxWithConstraints(Modifier.fillMaxSize()) {
    val dialW = (maxWidth - STEPS_W - OPEN_W - 32.dp).coerceAtLeast(0.dp)
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        /* ----- the drink and its settings in one line; intensity and temperature cycle on a tap ----- */
        Row(
            Modifier.fillMaxWidth().height(36.dp).padding(start = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (recipe != null && onRecipe != null) {
                Row(
                    Modifier.press(onClick = onRecipe).height(36.dp).padding(end = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    LuxeIcon(Icons.Back, 18.dp, c.acc)
                    Txt(drinkName(recipe), size = 16.sp, weight = FontWeight.SemiBold, color = c.acc, maxLines = 1)
                }
            }
            H(drinkName(drink), 24.sp, Modifier.weight(1f), maxLines = 1, minSize = 18.sp)
            Tag(drink.basket?.let { stringResource(it.shortRes) } ?: "—")
            val dose = drink.doseG?.let { stringResource(R.string.value_g, num(it)) }
            val out = drink.outputFor(strength)?.let { stringResource(R.string.value_ml, num(it)) }
            if (dose != null || out != null) {
                Tag(listOfNotNull(dose, out).joinToString(" → "))
            }
            if (guestOn) {
                Tag(strength.glyph, valueColor = c.acc)
                if (drink.tempControl) Tag(temp.label, stringResource(R.string.brew_temp_tag))
            } else {
                SettingTag(strength.glyph, null, c.acc, stringResource(R.string.strength)) {
                    vm.put("strength.${drink.id}", strength.next().dots.toString())
                }
                if (drink.tempControl) {
                    SettingTag(temp.label, stringResource(R.string.brew_temp_tag), c.ink, stringResource(R.string.row_temp)) {
                        vm.put(BrewPrefs.tempKey(scope), temp.next().name)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().weight(1f)) {
            /* ----- the steps, top to bottom like the guide itself: the open one glows ----- */
            StepColumn(shown.map { steps[it - 1].first }, shown.map { shortTitles[it - 1] }, shown.indexOf(step), Modifier.width(STEPS_W).fillMaxHeight()) {
                step = shown[it]
            }
            Spacer(Modifier.width(16.dp))
            Box(Modifier.weight(1f).fillMaxHeight()) {
            Row(Modifier.fillMaxSize()) {
            val (title, detail) = steps[step - 1]
            // After tamping is when the before-brew puck photo makes sense.
            val extra = if (step == TAMP_STEP) stringResource(R.string.step_puck_photo) to { vm.startTimerFor(setup); onPuck() } else null
            val spot = remember(profile.model, step) { GuidePhotos.brewSpot(profile.model, step) }
            val photoDone = vm.photos.status.collectAsState().value.done
            val photoFile = remember(profile.model, spot, photoDone) { spot?.let { vm.photos.file(profile.model, it.photo) } }
            val photoBmp = rememberPhoto(photoFile)
            val photoPair = if (photoBmp != null && spot != null) photoBmp to spot else null
            LaunchedEffect(photoPair != null) {
                if (startPlaying && step == startStep && onGrindStep && !clipAvailable && photoPair != null) photoOpen = photoPair
            }
            OpenStep(
                shown.indexOf(step) + 1, title, detail, Modifier.weight(1f).fillMaxHeight(), wide = !onGrindStep, video = video, extra = extra,
                photo = photoPair,
                // Grind step without its clip: "?" opens the photo over the card and the dial instead.
                onPhotoHelp = if (onGrindStep && !clipAvailable && photoPair != null) { { photoOpen = photoPair } } else null,
                display = if (onGrindStep) { {
                    MachineDisplay(mine, rec, editingRec) { machine ->
                        if (machine && rec == null) vm.put(BrewPrefs.recKey(scope, drink.id, scale), mine.toString())
                        editingRec = machine
                    }
                } } else null,
                controls = if (onBrewStep && !guestOn && (drink.kind == DrinkKind.ESPRESSO || drink.kind == DrinkKind.AMERICANO)) {
                    {
                        StrengthPicker(drink, strength) { picked ->
                            vm.put("strength.${drink.id}", picked.dots.toString())
                        }
                    }
                } else null,
                ear = when (step) {
                    GRIND_STEP -> { { GrindEar(vm) } }
                    last -> { { PumpEar(vm) } }
                    else -> null
                },
                actions = {
                    StepActions(
                        next = stringResource(if (step == last) R.string.start_timer else R.string.brew_next),
                        onBack = if (step > shown.first()) { { step-- } } else null,
                        onNext = ::advance,
                    )
                },
                onNext = ::advance,
            )

            /* ----- grind crown: only on the grind step; after it the step card takes its room ----- */
            AnimatedVisibility(
                onGrindStep,
                enter = expandHorizontally(tween(420)) + fadeIn(tween(300, 120)),
                exit = shrinkHorizontally(tween(420)) + fadeOut(tween(160)),
            ) {
            Row(Modifier.fillMaxHeight()) {
            Spacer(Modifier.width(16.dp))
        Column(
            Modifier
                .width(dialW)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val dialVal = if (editingRec) rec ?: mine else mine
            fun saveDial(v: Int) {
                val clamped = v.coerceIn(MachineFacts.GRIND_FINEST, scale)
                vm.put(if (editingRec) BrewPrefs.recKey(scope, drink.id, scale) else BrewPrefs.mineKey(scope, drink.id, scale), clamped.toString())
            }
            GrindDial(
                value = dialVal,
                mine = mine,
                recommended = rec,
                caption = stringResource(if (editingRec) R.string.dial_rec else R.string.dial_mine),
                captionAccent = editingRec,
                diameter = 196.dp,
                max = scale,
                onChange = ::saveDial,
            )
            if (scale > MachineFacts.GRIND_COARSEST) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(c.chip)
                            .border(1.dp, c.edge, CircleShape)
                            .press(enabled = dialVal > MachineFacts.GRIND_FINEST) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                saveDial(dialVal - 1)
                            },
                        contentAlignment = Alignment.Center,
                    ) { Txt("−", size = 16.sp, weight = FontWeight.Bold, color = if (dialVal > MachineFacts.GRIND_FINEST) c.ink else c.mute) }
                    Lab(stringResource(R.string.dial_label))
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(c.chip)
                            .border(1.dp, c.edge, CircleShape)
                            .press(enabled = dialVal < scale) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                saveDial(dialVal + 1)
                            },
                        contentAlignment = Alignment.Center,
                    ) { Txt("+", size = 16.sp, weight = FontWeight.Bold, color = if (dialVal < scale) c.ink else c.mute) }
                }
            } else {
                Lab(stringResource(R.string.dial_label))
            }
            val hint = when {
                editingRec -> stringResource(R.string.hint_rec_editing)
                rec == null -> stringResource(R.string.hint_rec_unknown)
                mine == rec -> stringResource(R.string.hint_same)
                mine > rec -> pluralStringResource(R.plurals.hint_coarser_than, mine - rec, mine - rec)
                else -> pluralStringResource(R.plurals.hint_finer_than, rec - mine, rec - mine)
            }
            Txt(hint, Modifier.fillMaxWidth(), size = 14.sp, color = c.soft, lineHeight = 19.sp, align = TextAlign.Center, maxLines = 2, minSize = 12.sp)
        }
        }
        }
            }
            // The grind step's clip opens over the card and the dial (owner, 2026-12-12: not the whole
            // screen), at its own shape; a tap anywhere closes it.
            photoOpen?.takeIf { onGrindStep }?.let { (bmp, sp) ->
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp)).background(Color(0xFF0D0F11)).press { photoOpen = null }) {
                    GuidePhotoView(bmp, sp, Modifier.fillMaxSize(), animate = !LocalInspectionMode.current)
                    Txt(
                        stringResource(R.string.brew_video_close), Modifier.align(Alignment.BottomStart).padding(16.dp),
                        size = 15.sp, weight = FontWeight.SemiBold, color = Color(0xFFF2EFEA), maxLines = 1, shadow = OVER_CLIP,
                    )
                }
            }
            if (onGrindStep && video.playing) {
                Box(
                    Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp)).background(Color(0xFF0D0F11)).press(onClick = video.stop),
                    contentAlignment = Alignment.Center,
                ) {
                    Clip(video.name, video.model, CLIP_W, CLIP_H, true, Modifier.fillMaxHeight().aspectRatio(CLIP_W / CLIP_H))
                    VideoTag(Modifier.align(Alignment.TopStart).padding(12.dp))
                    Txt(
                        stringResource(R.string.brew_video_close), Modifier.align(Alignment.BottomEnd).padding(16.dp),
                        size = 15.sp, weight = FontWeight.SemiBold, color = Color(0xFFF2EFEA), maxLines = 1, shadow = OVER_CLIP,
                    )
                }
            }
            }
        }
    }
    }
}

/**
 * The grind step's two numbers the way the machine's display shows them: "grind size" above, both numbers
 * lit in seven-segment digits, "current" and "recommended" under them (owner, 2026-12-12: the machine's own
 * font). It is also the switch for the dial: tap a number to set it (amber bar under the one being set).
 */
@Composable
private fun MachineDisplay(mine: Int, rec: Int?, settingRec: Boolean, onPick: (machine: Boolean) -> Unit) {
    val label = Color(0xFFB7C3CF)
    val amber = Color(0xFFE8B26A)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF0A0C0D))
            .border(1.dp, Color.White.copy(alpha = .1f), RoundedCornerShape(12.dp)).padding(top = 6.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Txt(stringResource(R.string.brew_lcd_size), size = 12.sp, weight = FontWeight.SemiBold, color = label, maxLines = 1)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            for ((value, machine) in listOf(mine.toString().padStart(2) to false, (rec?.toString()?.padStart(2) ?: "--") to true)) {
                val on = machine == settingRec
                Column(
                    Modifier.press { onPick(machine) }.padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    LcdDigits(value, 34.dp, Modifier.padding(top = 4.dp))
                    Txt(
                        stringResource(if (machine) R.string.brew_lcd_rec else R.string.brew_lcd_current),
                        size = 12.sp, weight = FontWeight.Medium, color = if (on) amber else label, maxLines = 1,
                    )
                    Box(Modifier.width(36.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(if (on) amber else Color.Transparent))
                }
            }
        }
    }
}

/** The drink's name as the machine's ESPRESSO menu shows it on the display. */
private fun menuWord(drink: Drink) = when {
    drink.id.startsWith("ristretto_") -> R.string.menu_ristretto
    drink.id.startsWith("lungo_") -> R.string.menu_lungo
    drink.kind == DrinkKind.AMERICANO -> R.string.menu_americano
    drink.kind == DrinkKind.COLD_PRESSED -> R.string.menu_cold_pressed
    else -> R.string.menu_espresso
}

@Composable
private fun brewSteps(drink: Drink, strength: Strength, mine: Int, rec: Int?, profile: MachineProfile, changedFrom: Strength? = null): List<Pair<String, String>> {
    val basket = drink.basket ?: Basket.DOUBLE
    val grindDetail = if (rec == null || rec == mine) {
        stringResource(R.string.step_grind_detail, mine)
    } else {
        stringResource(R.string.step_grind_detail_own, mine, rec)
    }
    val tampDetail = when {
        profile.hasIntegratedTamper -> stringResource(R.string.step_tamp_detail_pro)
        basket == Basket.LUXE -> stringResource(R.string.step_tamp_detail_quad)
        else -> stringResource(R.string.step_tamp_detail)
    }
    val basketDetail = stringResource(
        if (profile.hasIntegratedTamper) R.string.step_basket_detail_pro else R.string.step_basket_detail,
    )
    return listOf(
        stringResource(R.string.step_basket_title, stringResource(basket.nameRes)) to basketDetail,
        stringResource(R.string.step_grind_title, mine) to grindDetail,
        stringResource(R.string.step_tamp_title) to tampDetail,
        stringResource(R.string.step_lock_title) to stringResource(R.string.step_lock_detail),
        // The machine keeps the last drink chosen: a leftover americano would pour 122 ml of water.
        stringResource(R.string.step_select_title, stringResource(menuWord(drink))) to
            stringResource(R.string.step_select_detail, stringResource(menuWord(drink))),
        if (changedFrom != null) {
            stringResource(R.string.step_brew_title_changed, strength.glyph) to stringResource(R.string.step_brew_detail_changed, strength.glyph, changedFrom.glyph)
        } else {
            stringResource(R.string.step_brew_title) to stringResource(R.string.step_brew_detail, strength.glyph)
        },
    )
}

/** The grind step's ear: listening, grinding with seconds, or a quiet mic-permission prompt. */
@Composable
private fun GrindEar(vm: LuxeViewModel) {
    val micGranted = LocalMicGranted.current
    val requestMic = LocalRequestMic.current
    val settings by vm.settings.collectAsState()
    if (!micGranted) {
        if (AppPrefs.audioGrindOn(settings) || AppPrefs.audioBeepOn(settings)) {
            Ghost(stringResource(R.string.mic_enable_short), height = 38.dp, icon = Icons.Mic, onClick = requestMic)
        }
        return
    }
    if (!vm.grindListening) return
    val locale = LocalAppLocale.current
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(vm.grinding) {
        while (vm.grinding) {
            now = SystemClock.elapsedRealtime()
            delay(100)
        }
    }
    val on = vm.grinding
    EarRow(
        if (on) stringResource(R.string.grind_ear_on, String.format(locale, "%.1f", (now - vm.grindStartedAt) / 1000.0))
        else stringResource(R.string.grind_ear_listening),
        heard = on, level = vm::grindLevel,
    )
}

/** The brew step's microphone, the same row as the grinder's. */
@Composable
private fun PumpEar(vm: LuxeViewModel) {
    val micGranted = LocalMicGranted.current
    val requestMic = LocalRequestMic.current
    val settings by vm.settings.collectAsState()
    if (!micGranted) {
        if (AppPrefs.audioPumpOn(settings)) {
            Ghost(stringResource(R.string.mic_enable_short), height = 38.dp, icon = Icons.Mic, onClick = requestMic)
        }
        return
    }
    if (!vm.pumpListening) return
    EarRow(stringResource(R.string.step_brew_listening), heard = vm.pumpOn, level = vm::pumpLevel)
}

/**
 * The step being done right now: number disc, title, the full instruction at 18 sp. Tap to move on.
 *
 * Wide (every step but grinding, where the dial needs the room): the text keeps the narrow card's width
 * on the left and the step's clip fills the rest of the card, fading in under the text; still and dim,
 * with the idle ring, until it plays. Narrow (grinding): a "?" ring in the corner and the machine display;
 * the clip opens over the whole screen (BrewScreen), never over the card.
 */
@Composable
private fun OpenStep(
    n: Int, title: String, detail: String, modifier: Modifier,
    wide: Boolean, video: StepVideo,
    photo: Pair<ImageBitmap, PhotoSpot>? = null,
    onPhotoHelp: (() -> Unit)? = null,
    extra: Pair<String, () -> Unit>? = null,
    controls: (@Composable () -> Unit)? = null,
    ear: (@Composable () -> Unit)? = null,
    display: (@Composable () -> Unit)? = null,
    actions: @Composable () -> Unit, onNext: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    BoxWithConstraints(modifier.fillMaxWidth().glass(shape).clip(shape)) {
        when {
            wide && video.available -> {
                val clipW = maxWidth - TEXT_W + 20.dp
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .width(clipW)
                        .fillMaxHeight()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            drawRect(Brush.horizontalGradient(0f to Color.Transparent, .42f to Color.Black), blendMode = BlendMode.DstIn)
                        }
                        .press { if (video.playing) video.stop() else video.show() },
                ) {
                    Clip(video.name, video.model, CLIP_W, CLIP_H, video.playing, Modifier.fillMaxSize(), dim = if (video.playing) 0f else 1f)
                }
                // Over the clip's opaque part: the idle ring while it waits, a "How it's done" tag while it plays.
                Box(Modifier.align(Alignment.CenterEnd).width(clipW * .58f).fillMaxHeight()) {
                    if (video.playing) VideoTag(Modifier.align(Alignment.TopEnd).padding(12.dp))
                    else IdleRing(video, 56.dp, Modifier.align(Alignment.Center), label = true)
                }
                StepText(n, title, detail, Modifier.width(TEXT_W).fillMaxHeight().press(onClick = onNext), extra, controls, ear, null, actions, endPad = 0.dp)
            }
            wide && photo != null -> {
                // No clip for this step: Ninja's photo of this machine takes its place, the control ringed (2026-12-15).
                val photoW = maxWidth - TEXT_W + 20.dp
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .width(photoW)
                        .fillMaxHeight()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            drawRect(Brush.horizontalGradient(0f to Color.Transparent, .32f to Color.Black), blendMode = BlendMode.DstIn)
                        },
                ) {
                    GuidePhotoView(photo.first, photo.second, Modifier.fillMaxSize(), animate = !LocalInspectionMode.current)
                }
                StepText(n, title, detail, Modifier.width(TEXT_W).fillMaxHeight().press(onClick = onNext), extra, controls, ear, null, actions, endPad = 0.dp)
            }
            wide -> {
                StepText(n, title, detail, Modifier.fillMaxSize().press(onClick = onNext), extra, controls, ear, null, actions, endPad = 0.dp)
            }
            else -> {
                val help = video.available || onPhotoHelp != null
                StepText(n, title, detail, Modifier.fillMaxSize().press(onClick = onNext), extra, controls, ear, display, actions, endPad = if (help) 48.dp else 0.dp)
                if (video.available) IdleRing(video, 44.dp, Modifier.align(Alignment.TopEnd).padding(10.dp))
                else if (onPhotoHelp != null) {
                    IdleRing(StepVideo(video.name, video.model, false, false, { 0f }, onPhotoHelp, {}), 44.dp, Modifier.align(Alignment.TopEnd).padding(10.dp))
                }
            }
        }
    }
}

@Composable
private fun StepText(
    n: Int, title: String, detail: String, modifier: Modifier,
    extra: Pair<String, () -> Unit>?, controls: (@Composable () -> Unit)?, ear: (@Composable () -> Unit)?, display: (@Composable () -> Unit)?,
    actions: @Composable () -> Unit, endPad: Dp,
) {
    val c = LocalLuxe.current
    Column(
        modifier.padding(
            start = 16.dp,
            top = if (controls != null) 12.dp else 14.dp,
            end = 18.dp,
            bottom = if (controls != null) 14.dp else 18.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(if (controls != null) 8.dp else 12.dp),
    ) {
        Row(
            Modifier.padding(end = endPad),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            NumberDisc(n.toString(), 38.dp)
            AnimatedContent(title, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(90)) }, label = "title") { t ->
                H(t, 22.sp, maxLines = 2, minSize = 17.sp)
            }
        }
        // The text takes all the free height, so the ear, the extra and the actions below sit at the card's
        // bottom on every step instead of following the length of the text (owner, 2026-12-11).
        // With the machine display in the card (grind step) the numbers are already there: a short line fits.
        AnimatedContent(
            if (display != null) stringResource(R.string.step_grind_detail_short) else detail,
            Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(90)) },
            contentAlignment = Alignment.TopStart,
            label = "detail",
        ) { d ->
            // Shrinks rather than cut a long instruction.
            Txt(
                markBold(d), Modifier.fillMaxWidth(),
                size = if (controls != null) 15.sp else 18.sp,
                lineHeight = if (controls != null) 1.3.em else 1.38.em,
                color = c.soft,
                minSize = if (controls != null) 12.sp else 14.sp,
            )
        }
        display?.invoke()
        controls?.invoke()
        ear?.invoke()
        extra?.let { (label, act) -> Ghost(label, Modifier.fillMaxWidth(), icon = Icons.Camera, onClick = act) }
        actions()
    }
}

/** The play ring shown while the clip is stopped (or "?" on the grind step): tap to play it. */
@Composable
private fun IdleRing(video: StepVideo, size: Dp, modifier: Modifier, label: Boolean = false) {
    val c = LocalLuxe.current
    val desc = stringResource(R.string.brew_video_show)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier
                .size(size)
                .semantics { contentDescription = desc }
                .press(onClick = video.show)
                .drawBehind {
                    val w = 3.dp.toPx()
                    val inset = w / 2
                    val arc = androidx.compose.ui.geometry.Size(this.size.width - w, this.size.height - w)
                    val tl = androidx.compose.ui.geometry.Offset(inset, inset)
                    drawArc(c.track, 0f, 360f, false, tl, arc, style = Stroke(w))
                    drawArc(c.fill, -90f, 360f * video.progress(), false, tl, arc, style = Stroke(w, cap = StrokeCap.Round))
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(size - 10.dp).clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color(0xFF34393E), Color(0xFF121416)))),
                contentAlignment = Alignment.Center,
            ) {
                if (label) LuxeIcon(Icons.Play, 18.dp, Color(0xFFE8B26A))
                else Txt("?", size = 18.sp, weight = FontWeight.ExtraBold, color = Color(0xFFE8B26A), maxLines = 1)
            }
        }
        if (label) Txt(stringResource(R.string.brew_video_label), size = 14.sp, weight = FontWeight.SemiBold, color = Color(0xFFF2EFEA), maxLines = 1)
    }
}

/** "Come si fa" over a playing clip. */
@Composable
private fun VideoTag(modifier: Modifier) {
    Row(
        modifier.height(28.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xB80D0F11)).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFE8B26A)))
        Txt(stringResource(R.string.brew_video_label).uppercase(), size = 12.sp, weight = FontWeight.Bold, color = Color(0xFFF2EFEA), maxLines = 1)
    }
}

/**
 * The steps as a column, the way they are done (owner, 2026-12-11: the steps are vertical, the dots were not).
 * One 6 dp bar per step: done ones half amber, the open one amber with a glow, the rest the track.
 * No numbers: the open card already carries its number. Tap a step to open it.
 */
@Composable
private fun StepColumn(titles: List<String>, short: List<String>, current: Int, modifier: Modifier, onPick: (Int) -> Unit) {
    val c = LocalLuxe.current
    val glow by rememberInfiniteTransition(label = "glow").animateFloat(
        .55f, 1f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "g",
    )
    Column(modifier.padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        for (i in titles.indices) {
            val on = i == current
            Row(
                // Done steps shrink, the open one grows (owner, 2026-12-12).
                Modifier.fillMaxWidth().weight(when { on -> 1.7f; i < current -> .7f; else -> 1f }).heightIn(min = 34.dp).press { onPick(i) }
                    .semantics { contentDescription = titles[i] },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.width(6.dp).fillMaxHeight().drawBehind {
                        val r = CornerRadius(3.dp.toPx())
                        if (on) {
                            // A soft halo: wider, fainter bars behind the bar itself.
                            for (k in 3 downTo 1) {
                                val g = k * 3.dp.toPx()
                                drawRoundRect(
                                    c.fill.copy(alpha = .10f * glow), Offset(-g, -g / 2), Size(size.width + 2 * g, size.height + g),
                                    CornerRadius(r.x + g),
                                )
                            }
                        }
                        drawRoundRect(
                            when {
                                on -> c.fill
                                i < current -> c.fill.copy(alpha = .55f)
                                else -> c.track
                            },
                            cornerRadius = r,
                        )
                    },
                )
                if (on) H(short[i], 19.sp, color = c.ink, maxLines = 2, minSize = 14.sp)
                else Txt(short[i], size = if (i < current) 13.sp else 15.sp, weight = FontWeight.Medium, color = if (i < current) c.mute else c.soft, maxLines = 1, minSize = 12.sp)
            }
        }
    }
}

/** Inside the open card, bottom: the shared back / forward row. */
@Composable
private fun StepActions(next: String, onBack: (() -> Unit)?, onNext: () -> Unit) = BackNext(next, onBack, onNext)

/** A header tag whose value cycles on a tap, like the machine's button: the swap glyph says so. */
@Composable
private fun SettingTag(value: String, label: String?, valueColor: Color, description: String, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.height(36.dp).clip(shape).background(c.chip).border(1.dp, c.line, shape).press(onClick = onClick)
            .semantics { contentDescription = "$description $value" }.padding(start = 12.dp, end = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (label != null) Txt(label, size = 14.sp, weight = FontWeight.Medium, color = c.mute, maxLines = 1)
        // Intensity dots get the same spacing as everywhere else.
        val text = buildAnnotatedString { withStyle(SpanStyle(letterSpacing = if (label == null) .15.em else 0.em)) { append(value) } }
        Txt(text, size = 15.sp, weight = FontWeight.Bold, color = valueColor, maxLines = 1)
        LuxeIcon(Icons.Swap, 14.dp, c.mute)
    }
}

/** Label / value line in the settings card, larger than InfoRow to use the card's height. */
@Composable
private fun ColumnScope.SetRow(label: String, value: String?, sub: String? = null, last: Boolean = false, onClick: (() -> Unit)? = null) {
    val c = LocalLuxe.current
    if (value == null) {
        SetRowBody(label, sub, last, onClick) { Txt(stringResource(R.string.value_unknown), size = 14.sp, color = c.mute, maxLines = 1) }
    } else {
        SetRowBody(label, sub, last, onClick) { H(value, 19.sp, maxLines = 1) }
    }
}

@Composable
private fun ColumnScope.SetRow(
    label: String,
    value: androidx.compose.ui.text.AnnotatedString,
    sub: String? = null,
    last: Boolean = false,
    cycles: Boolean = false,
    onClick: (() -> Unit)? = null,
) = SetRowBody(label, sub, last, onClick) {
    // A tap cycles the value, as the machine's button does: say so with the swap glyph.
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(value, size = 19.sp, weight = FontWeight.Bold, maxLines = 1)
        if (cycles) LuxeIcon(Icons.Swap, 16.dp, LocalLuxe.current.mute)
    }
}

@Composable
private fun ColumnScope.SetRowBody(label: String, sub: String?, last: Boolean, onClick: (() -> Unit)?, value: @Composable () -> Unit) {
    val c = LocalLuxe.current
    Row(
        Modifier
            .fillMaxWidth()
            .weight(1f)
            .then(if (onClick != null) Modifier.press(onClick = onClick) else Modifier)
            .drawBehind {
                if (!last) drawLine(c.line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Txt(label, size = 15.sp, color = c.soft, maxLines = 1)
            if (sub != null) Txt(sub, size = 13.sp, color = c.mute, maxLines = 1)
        }
        value()
    }
}

/** Two-way switch under the crown: which number the crown is setting. */
@Composable
private fun Segment(label: String, value: String, on: Boolean, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(21.dp)
    Row(
        Modifier
            .press(onClick = onClick)
            .height(42.dp)
            .clip(shape)
            .background(if (on) c.inv else Color.Transparent)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(label, size = 14.sp, weight = FontWeight.SemiBold, color = if (on) c.onInv else c.soft)
        H(value, 17.sp, color = if (on) c.onInv else c.ink, maxLines = 1, tabular = true)
    }
}

private fun grindAngle(v: Float, stepDeg: Float): Float = -135f + (v - 1f) * stepDeg

/**
 * The side grind dial, 1 (finest) to [max] (coarsest: 25 full-size, 60 Mini), over a 270 degree sweep.
 * Drag around it like the machine's crown with a haptic tick per click; on 60-step Mini dials, angular drag
 * sensitivity is decoupled to at least [MIN_DRAG_DEG_PER_CLICK] per click so single-click selection stays calm.
 * The knob follows the finger while dragging and the value is saved on release.
 */
@Composable
fun GrindDial(
    value: Int,
    mine: Int,
    recommended: Int?,
    caption: String,
    captionAccent: Boolean,
    diameter: Dp = 214.dp,
    max: Int = MachineFacts.GRIND_COARSEST,
    onChange: (Int) -> Unit,
) {
    val c = LocalLuxe.current
    val haptic = LocalHapticFeedback.current
    val stepDeg = 270f / (max - MachineFacts.GRIND_FINEST).coerceAtLeast(1)
    val dragDegPerClick = maxOf(stepDeg, MIN_DRAG_DEG_PER_CLICK)
    val latestValue by rememberUpdatedState(value)
    val latestOnChange by rememberUpdatedState(onChange)
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableIntStateOf(value) }
    var dragAngle by remember { mutableFloatStateOf(0f) } // free angle under the finger, for a smooth knob
    val shown = if (dragging) dragValue else value

    val springAngle by animateFloatAsState(
        grindAngle(shown.toFloat(), stepDeg),
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "knob",
    )
    val glow by animateFloatAsState(if (dragging) 1f else 0f, tween(200), label = "glow")

    Box(
        Modifier
            .size(diameter)
            .pointerInput(max) {
                fun angleAt(p: Offset): Float {
                    val dx = p.x - size.width / 2f
                    val dy = p.y - size.height / 2f
                    return Math.toDegrees(atan2(dx, -dy).toDouble()).toFloat() // 0 at 12 o'clock, clockwise
                }
                var last = 0f
                var turned = 0f
                var from = 0
                detectDragGestures(
                    onDragStart = { p ->
                        last = angleAt(p)
                        turned = 0f
                        from = latestValue
                        dragValue = from
                        dragAngle = grindAngle(from.toFloat(), stepDeg)
                        dragging = true
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val a = angleAt(change.position)
                        var d = a - last
                        if (d > 180f) d -= 360f
                        if (d < -180f) d += 360f
                        last = a
                        turned += d
                        val raw = from + turned / dragDegPerClick
                        val clamped = raw.coerceIn(MachineFacts.GRIND_FINEST.toFloat(), max.toFloat())
                        dragAngle = grindAngle(clamped, stepDeg)
                        val v = clamped.roundToInt()
                        if (v != dragValue) {
                            dragValue = v
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    onDragEnd = {
                        dragging = false
                        if (dragValue != latestValue) latestOnChange(dragValue)
                    },
                    onDragCancel = {
                        dragging = false
                        if (dragValue != latestValue) latestOnChange(dragValue)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            steelDisc(c.steelSh)
            face(c, size.minDimension / 2f - 10.dp.toPx())
            // Ticks start 17 dp inside the rim, whatever the size (they ran past it at 176 dp).
            val top = center.y - (size.minDimension / 2f - 17.dp.toPx())
            val dense = max > MachineFacts.GRIND_COARSEST
            for (v in MachineFacts.GRIND_FINEST..max) {
                val major = if (dense) (v == 1 || v % 10 == 0) else (v == 1 || v % 5 == 0)
                val mid = dense && !major && v % 5 == 0
                val isRec = v == recommended
                val isMine = v == mine && captionAccent // show "mine" as a marker while setting the machine value
                val h = when {
                    isRec || isMine -> 14f
                    major -> 9f
                    mid -> 6.5f
                    dense -> 4f
                    else -> 5f
                }.dp.toPx()
                val colour = when {
                    isRec -> c.fill
                    isMine -> c.ink
                    major -> c.tick2
                    mid -> c.tick2.copy(alpha = .7f)
                    dense -> c.tick.copy(alpha = .5f)
                    else -> c.tick
                }
                val stroke = when {
                    isRec || isMine -> 3f
                    dense && !major -> 1.25f
                    else -> 2f
                }.dp.toPx()
                rotate(grindAngle(v.toFloat(), stepDeg)) {
                    drawLine(colour, Offset(center.x, top), Offset(center.x, top + h), stroke, StrokeCap.Round)
                }
            }
        }
        // Rotating knob with grip ridges and its pointer mark.
        Box(
            Modifier
                .size(diameter * (132f / 214f))
                .graphicsLayer { rotationZ = if (dragging) dragAngle else springAngle }
                .drawBehind {
                    if (glow > 0f) drawCircle(c.fillSh.copy(alpha = c.fillSh.alpha * glow), size.minDimension / 2f + 8.dp.toPx())
                    steelDisc(c.steelSh, shadowDrop = 0f)
                    val r = size.minDimension / 2f
                    for (i in 0 until 36) {
                        rotate(i * 10f) {
                            drawLine(
                                Color.Black.copy(alpha = .10f),
                                Offset(center.x, center.y - r + 1.dp.toPx()),
                                Offset(center.x, center.y - r + 6.dp.toPx()),
                                1.dp.toPx(),
                            )
                        }
                    }
                    val w = 4.dp.toPx()
                    val tl = Offset(center.x - w / 2, 8.dp.toPx())
                    val sz = Size(w, 16.dp.toPx())
                    drawRoundRect(Color(0xFF1A1408), tl, sz, CornerRadius(w / 2))
                    drawRoundRect(Color(0xFFE8B26A).copy(alpha = .9f), tl, sz, CornerRadius(w / 2), style = Stroke(1.dp.toPx()))
                },
        )
        Column(
            Modifier
                .size(diameter * (84f / 214f))
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(c.capA, c.capB)))
                .border(1.dp, c.glassBd, CircleShape),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedContent(shown, transitionSpec = { fadeIn(tween(90)) togetherWith fadeOut(tween(60)) }, label = "v") { v ->
                H(v.toString(), 34.sp, tabular = true, maxLines = 1)
            }
            Txt(caption, size = 13.sp, color = if (captionAccent) c.acc else c.mute, maxLines = 1)
        }
    }
}

/**
 * Interactive 3-dot STRENGTH selector on the Brew step: shows each dot level alongside the resulting output
 * volume (ml) so espresso and americano shot sizes are unmistakable and one tap away.
 */
@Composable
private fun StrengthPicker(drink: Drink, current: Strength, onPick: (Strength) -> Unit) {
    val c = LocalLuxe.current
    val outer = RoundedCornerShape(16.dp)
    val pill = RoundedCornerShape(13.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(outer)
            .background(c.chip)
            .border(1.dp, c.glassBd, outer)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Strength.entries.forEach { st ->
            val on = st == current
            val ml = drink.outputFor(st)
            Column(
                Modifier
                    .weight(1f)
                    .height(if (ml != null) 40.dp else 34.dp)
                    .clip(pill)
                    .background(if (on) c.inv else Color.Transparent)
                    .press { onPick(st) }
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Txt(
                    st.glyph,
                    size = 14.sp,
                    weight = FontWeight.Bold,
                    color = if (on) c.onInv else c.acc,
                    maxLines = 1,
                )
                if (ml != null) {
                    Txt(
                        stringResource(R.string.value_ml, num(ml)),
                        size = 11.sp,
                        weight = if (on) FontWeight.Bold else FontWeight.Medium,
                        color = if (on) c.onInv.copy(alpha = .85f) else c.soft,
                        maxLines = 1,
                        minSize = 10.sp,
                    )
                }
            }
        }
    }
}
