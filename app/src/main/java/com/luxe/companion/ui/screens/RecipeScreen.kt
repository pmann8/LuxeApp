package com.luxe.companion.ui.screens

import com.luxe.companion.ui.components.EarRow
import com.luxe.companion.ui.components.drinkName
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import com.luxe.companion.ui.components.Clip
import com.luxe.companion.ui.components.ClipAssets
import com.luxe.companion.ui.theme.DarkSteel
import com.luxe.companion.ui.theme.LocalMachineProfile
import com.luxe.companion.ui.theme.LocalMicGranted
import android.os.SystemClock
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.DisposableEffect
import androidx.compose.animation.core.LinearEasing
import kotlinx.coroutines.delay
import com.luxe.companion.ui.components.StagedGlass
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import com.luxe.companion.ui.components.fadeBottom
import com.luxe.companion.ui.components.GlassSpec
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.heightIn
import kotlin.math.ceil
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import com.luxe.companion.ui.components.LuxeIcon
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.data.machine.Basket
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.Froth
import com.luxe.companion.data.machine.FrothMode
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.MyDrinks
import com.luxe.companion.data.machine.MyStep
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.BackNext
import com.luxe.companion.ui.components.DrinkGlass
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.Layer
import com.luxe.companion.ui.components.LinkAction
import com.luxe.companion.ui.components.Liquid
import com.luxe.companion.ui.components.NoteCard
import com.luxe.companion.ui.components.NumberDisc
import com.luxe.companion.ui.components.Segmented
import com.luxe.companion.ui.components.Tag
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.glassOf
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.DmSans
import com.luxe.companion.ui.theme.LocalLuxe
import kotlin.math.roundToInt

/**
 * [froth]: the START FROTH step, where the mic listens for the frother's beeps. [video]: the clip from Ninja's
 * "Getting started" video the left panel plays on this step (owner chose V1, 2026-12-12).
 */
private class RStep(
    val title: String, val detail: String, val guide: Boolean = false, val froth: Boolean = false,
    val video: RecipeClip? = if (froth) RecipeClip.FROTH else null,
)

/** Optional local step clip name and aspect ratio (`assets/clips/<model>/<name>.mp4`). */
private enum class RecipeClip(val clipName: String, val w: Float, val h: Float) {
    MILK_TYPE("froth_01", 520f, 520f),
    FROTH("froth_02", 520f, 520f),
    POUR("brew_06", 600f, 480f),
}

/** The machine drink a recipe brews, when it brews one (the single variant is built from an espresso double). */
private fun espressoBase(d: Drink): Drink? {
    // A filter base (Vietnamese iced coffee, the cold-brew foams) has no espresso to scale: the recipe brews it itself.
    val id = d.recipe?.base?.takeIf { it.startsWith("espresso") } ?: d.community?.base?.takeIf { !it.startsWith("filter_") }
    return id?.let { MachineFacts.drink(it) }
}

/** Milk of the double version, used for the coffee-to-milk ratio of the single version. */
private fun baseMilk(d: Drink): Int? = d.recipe?.milkMl ?: d.community?.milkMl

/** How many steps the double version of [d] has, on the machine in LocalMachineProfile (tests: pours vs steps). */
@Composable
internal fun recipeStepCount(d: Drink): Int = recipeSteps(d, espressoBase(d), baseMilk(d), null, "M").size

@Composable
fun RecipeScreen(vm: LuxeViewModel, recipe: Drink, onGuide: (Drink) -> Unit, onDone: () -> Unit, startStep: Int = 0, onEdit: ((Drink) -> Unit)? = null) {
    val c = LocalLuxe.current
    val ctx = LocalContext.current
    val profile = LocalMachineProfile.current
    val micGranted = LocalMicGranted.current
    val settings by vm.settings.collectAsState()
    val bean by vm.activeBean.collectAsState()
    val usualId by vm.usualDrinkId.collectAsState()
    val community = recipe.recipe == null && recipe.kind == DrinkKind.RECIPE
    val doubleBase = espressoBase(recipe)
    var single by rememberSaveable(recipe.id) { mutableStateOf(false) }
    // A single only where both the manual and this machine model support a single basket.
    // The owner's own drinks name their basket themselves: no single/double switch there.
    val hasSingle = doubleBase?.id == "espresso_double" && profile.hasSingleBasket && recipe.mine == null
    val base = if (single && hasSingle) MachineFacts.SINGLE_ESPRESSO else doubleBase
    val scale = if (single) .5 else 1.0
    val milk = baseMilk(recipe)?.let { (it * scale).roundToInt() }
    val grind = base?.let { b ->
        val scope = BrewPrefs.scope(bean)
        BrewPrefs.mine(settings, scope, b.id, profile.grindMax) ?: BrewPrefs.rec(settings, scope, b.id, profile.grindMax)
    }

    val temp = BrewPrefs.temp(settings, BrewPrefs.scope(bean)).label
    val steps = recipeSteps(recipe, base, milk, grind, temp)
    val guide = recipe.kind != DrinkKind.RECIPE
    var step by rememberSaveable(recipe.id, single) { mutableIntStateOf(startStep) }
    val cur = step.coerceIn(0, steps.lastIndex)

    val usuallySingle = hasSingle && !single && usualId == MachineFacts.SINGLE_ESPRESSO.id

    // "Si riempie" (owner, 2026-12-11): the glass opens full, the finished drink, for 5 s or until the first
    // step is done; then it empties and fills layer by layer as the steps pour them.
    val hasGlass = recipe.kind != DrinkKind.FROTH
    val spec = remember(recipe.id, recipe.mine) { glassOf(recipe) }
    val pours = remember(recipe.id, recipe.mine, steps.size) { pourSteps(recipe, spec, steps.size) }
    var showcase by rememberSaveable(recipe.id) { mutableStateOf(hasGlass && startStep == 0) }
    var draining by remember { mutableStateOf(false) }
    val ring = remember(recipe.id) { Animatable(0f) }
    LaunchedEffect(showcase) {
        if (showcase) {
            ring.animateTo(1f, tween(SHOWCASE_MS, easing = LinearEasing))
            showcase = false
        }
    }
    var wasShowing by remember { mutableStateOf(showcase) }
    LaunchedEffect(showcase) {
        if (!showcase && wasShowing) { draining = true; delay(700); draining = false }
        wasShowing = showcase
    }
    // Back from the espresso's guide and timer: the step after the espresso, glass without the showcase.
    LaunchedEffect(vm.recipeBack) {
        if (vm.recipeBack == recipe.id) {
            vm.recipeBack = null
            val brewed = steps.indexOfFirst { it.guide }
            if (brewed >= 0) { showcase = false; step = (brewed + 1).coerceAtMost(steps.lastIndex) }
        }
    }
    fun forward() {
        if (showcase) showcase = false
        if (steps[cur].froth) vm.markFrothNext()
        if (cur == steps.lastIndex) onDone() else step = cur + 1
    }
    // The START FROTH step listens: one beep starts the frother, three end it and the guide moves on.
    val onFroth = steps.getOrNull(cur)?.froth == true
    DisposableEffect(onFroth, micGranted) {
        if (onFroth && micGranted) vm.startFrothEar()
        onDispose { if (onFroth) vm.stopFrothEar() }
    }
    val haptic = LocalHapticFeedback.current
    val frothed = vm.frothsDone
    var frothSeen by remember { mutableIntStateOf(frothed) }
    LaunchedEffect(frothed) {
        if (frothed > frothSeen) {
            frothSeen = frothed
            if (steps.getOrNull(cur)?.froth == true) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                forward()
            }
        }
    }
    val fills = spec.layers.indices.map { i -> if (showcase) 1f else if (draining) 0f else if (pours[i] <= cur) 1f else 0f }
    val glowAt = if (showcase || draining) -1 else pours.indices.lastOrNull { pours[it] == cur } ?: -1

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        /* ----- the glass, big, filling with the steps (the jug for the froth guides); on a machine step the
           panel plays that step's clip and the glass waits small in the corner ----- */
        val rawVideo = steps.getOrNull(cur)?.video?.takeIf { !showcase && !draining }
        val clipRev = ClipAssets.revision
        val video = rawVideo?.takeIf { remember(profile.model, it.clipName, clipRev) { ClipAssets.hasClip(ctx, profile.model, it.clipName) } }
        var stopped by remember(cur) { mutableStateOf(false) }
        val panelShape = RoundedCornerShape(26.dp)
        Box(
            Modifier.width(372.dp).fillMaxHeight().clip(panelShape).glass(panelShape)
                .then(if (video != null) Modifier.border(1.dp, Color.White.copy(alpha = .14f), panelShape) else Modifier),
        ) {
        if (video != null) {
            Clip(
                video.clipName, profile.model, video.w, video.h, playing = !stopped,
                modifier = Modifier.matchParentSize().press { stopped = !stopped }, dim = if (stopped) .6f else 0f,
            )
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(
                        0f to Color(0xE00E0F11), .36f to Color(0x260E0F11), .62f to Color.Transparent, 1f to Color(0xB30E0F11),
                    ),
                ),
            )
        }
        // Over the clip the words are always light, whatever the theme.
        CompositionLocalProvider(LocalLuxe provides if (video != null) DarkSteel else c) {
        Column(
            Modifier.matchParentSize()
                .then(if (showcase) Modifier.press { showcase = false } else Modifier)
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Lab(
                stringResource(
                    when {
                        guide -> R.string.rc_source_manual
                        recipe.community?.sourceRes != null -> recipe.community.sourceRes
                        community -> R.string.rc_source_community
                        else -> R.string.rc_source_card
                    },
                ),
                color = if (community && !guide) c.acc else c.mute,
                maxLines = 1,
            )
            if (recipe.mine != null && onEdit != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    H(drinkName(recipe), 26.sp, Modifier.weight(1f), maxLines = 2, minSize = 20.sp)
                    Row(
                        Modifier.press { onEdit(recipe) }.height(40.dp).padding(start = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LuxeIcon(Icons.Edit, 18.dp, c.acc)
                        Txt(stringResource(R.string.my_edit), size = 15.sp, weight = FontWeight.SemiBold, color = c.acc, maxLines = 1)
                    }
                }
            } else {
                H(drinkName(recipe), 26.sp, maxLines = 2, minSize = 20.sp)
            }
            if (hasGlass) {
                Box(Modifier.fillMaxWidth().height(34.dp), contentAlignment = Alignment.CenterStart) {
                    if (showcase) ShowcaseNote(ring.value)
                    else ComingTags(spec, pours, cur, base, milk)
                }
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                if (video != null) {
                    VideoChip(stopped, short = hasGlass, modifier = Modifier.align(Alignment.BottomStart))
                    if (hasGlass) key(recipe.id, single) {
                        Box(
                            Modifier.align(Alignment.BottomEnd).size(104.dp, 118.dp)
                                .background(Color(0xDB1C1E21), RoundedCornerShape(18.dp))
                                .border(1.dp, Color.White.copy(alpha = .16f), RoundedCornerShape(18.dp)),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            val k = minOf(80f / spec.h, 70f / spec.outerW)
                            val handleShift = if (spec.handle) (spec.outerW - spec.w) * k / 2f else 0f
                            StagedGlass(spec, k, fills, glowAt, Modifier.padding(bottom = 8.dp, end = (handleShift * 2).dp))
                        }
                    }
                } else if (!hasGlass) {
                    Jug(Modifier.fillMaxSize())
                } else key(recipe.id, single) {
                    // Room above for the pour stream and steam, below for the amber floor glow.
                    val k = minOf((maxHeight.value - 50f) / spec.h, 250f / spec.outerW).coerceAtLeast(.5f)
                    val handleShift = if (spec.handle) (spec.outerW - spec.w) * k / 2f else 0f
                    StagedGlass(spec, k, fills, glowAt, Modifier.padding(bottom = 14.dp, end = (handleShift * 2).dp))
                }
            }
            if (recipe.kind == DrinkKind.FILTER) DoseStepper(settings["filter.dose.${recipe.id}"]?.toDoubleOrNull()) { vm.put("filter.dose.${recipe.id}", it) }
        }
        }
        }

        /* ----- the steps as a numbered list: done ones small and ticked, the open one a card, the rest dimmed ----- */
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (hasSingle) {
                Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.weight(1f))
                    Segmented(
                        listOf(stringResource(R.string.rc_double), stringResource(R.string.rc_single)),
                        if (single) 1 else 0,
                    ) { single = it == 1 }
                }
            }
            val scroll = rememberScrollState()
            // When the list runs past the bottom, it fades there: there is more below.
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().then(if (scroll.canScrollForward) Modifier.fadeBottom(.88f) else Modifier)) {
                val open = remember { BringIntoViewRequester() }
                var cardH by remember { mutableIntStateOf(0) }
                val fadePx = with(LocalDensity.current) { 40.dp.toPx() }
                // The open card comes fully into view, clear of the fade at the bottom.
                LaunchedEffect(cur, cardH) { delay(60); open.bringIntoView(Rect(0f, 0f, 1f, cardH + fadePx)) }
                Column(
                    Modifier.fillMaxWidth().verticalScroll(scroll).heightIn(min = maxHeight),
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                ) {
                    steps.forEachIndexed { i, s ->
                        when {
                            i < cur -> DoneStep(s.title) { step = i }
                            i == cur -> OpenRecipeStep(
                                i + 1, s,
                                note = if (i == 0 && usuallySingle) stringResource(R.string.rc_usually_single) else null,
                                modifier = Modifier.bringIntoViewRequester(open).onSizeChanged { cardH = it.height },
                                next = stringResource(if (cur == steps.lastIndex) R.string.rc_done else R.string.rc_next),
                                onBack = if (cur > 0) { { step = cur - 1 } } else null,
                                onGuide = { base?.let { vm.recipeFor = recipe; onGuide(it) } },
                                onNext = ::forward,
                                ear = if (s.froth) { { FrothEar(vm) } } else null,
                            )
                            else -> UpcomingStep(i + 1, s.title) { if (showcase) showcase = false; step = i }
                        }
                    }
                }
            }
        }
    }
}

private const val SHOWCASE_MS = 5000

/** Over a step's clip: where it comes from, and that a tap stops it (or starts it again); [short] beside the glass. */
@Composable
private fun VideoChip(stopped: Boolean, short: Boolean, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    Row(
        modifier.height(34.dp).background(Color(0xB8141518), RoundedCornerShape(17.dp))
            .border(1.dp, Color.White.copy(alpha = .16f), RoundedCornerShape(17.dp)).padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(10.dp)) {
            if (stopped) drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width, size.height / 2); lineTo(0f, size.height); close() }, c.acc)
            else { val w = size.width * .32f; drawRect(c.acc, Offset.Zero, Size(w, size.height)); drawRect(c.acc, Offset(size.width - w, 0f), Size(w, size.height)) }
        }
        Txt(stringResource(if (short) R.string.rc_video_short else if (stopped) R.string.rc_video_play else R.string.rc_video_stop), size = 14.sp, color = c.ink)
    }
}

/**
 * Which step pours each layer of the recipe's glass (bottom-up, as in [recipeGlass]). A layer is poured at the
 * step that puts it in the glass; unknown recipes pour everything at the last step.
 */
private fun pourSteps(d: Drink, spec: GlassSpec, n: Int): List<Int> {
    val last = n - 1
    d.mine?.let { m -> return MyDrinks.pours(m).map { it.coerceIn(0, last) } }
    val map = pourMap(d.id)
    return spec.layers.indices.map { i -> (map?.getOrNull(i) ?: last).coerceIn(0, last) }
}

/** The step (0-based) that pours each layer of [recipeGlass], bottom-up; exported to the web's machine.json for parity. */
internal fun pourMap(id: String): List<Int>? = when (id) {
    "recipe_flat_white", "recipe_cappuccino", "recipe_latte" -> listOf(1, 4, 4)
    "recipe_cafe_au_lait" -> listOf(1, 4)
    "recipe_cold_brew_foam" -> listOf(1, 4)
    "recipe_hot_cocoa" -> listOf(3, 3)
    "cr_matcha_cloud" -> listOf(2, 3)
    "cr_matcha_hot" -> listOf(2, 2)
    "cr_matcha_iced" -> listOf(0, 1, 2)
    "cr_brown_sugar" -> listOf(0, 3, 2)
    "cr_sweet_cream" -> listOf(0, 2)
    "cr_ice_cubes" -> listOf(1)
    "cr_cortado" -> listOf(1, 4, 4)
    "cr_marocchino" -> listOf(0, 2, 5, 5)
    "cr_mocha" -> listOf(0, 2, 5, 5)
    "cr_honey_cinnamon" -> listOf(0, 2, 5, 5)
    "cr_caramel_macchiato" -> listOf(0, 5, 6, 5)
    "cr_affogato" -> listOf(0, 3)
    "cr_shakerato" -> listOf(4, 4)
    "cr_freddo_cappuccino" -> listOf(4, 4)
    "cr_spanish_latte" -> listOf(0, 2, 3)
    "cr_oatmeal_cookie" -> listOf(0, 2, 3)
    "cr_espresso_tonic" -> listOf(0, 3)
    "cr_dirty_chai" -> listOf(0, 0, 3)
    "cr_london_fog" -> listOf(0, 4, 4)
    "cr_cookie_butter", "cr_white_mocha", "cr_maple_latte", "cr_lavender_oat", "cr_cinnamon_dolce", "cr_irish_cream" -> listOf(0, 2, 5, 5)
    "cr_pistachio_latte", "cr_iced_mocha" -> listOf(0, 2, 3)
    "cr_dirty_matcha" -> listOf(0, 1, 4)
    "cr_proffee" -> listOf(0, 3)
    "cr_espresso_martini" -> listOf(4, 4)
    "cr_cheesecake_foam" -> listOf(0, 0, 2, 6)
    "cr_vietnamese_iced" -> listOf(1, 2)
    "cr_salted_caramel_cold", "cr_vanilla_sweet_cold_brew" -> listOf(1, 2, 5)
    "cr_pumpkin_cream" -> listOf(1, 2, 6)
    "cr_flat_white_cafe" -> listOf(1, 4, 4)
    else -> null
}

/** While the glass shows the finished drink: a ring that empties it in 5 s, and what it means. */
@Composable
private fun ShowcaseNote(p: Float) {
    val c = LocalLuxe.current
    val left = ceil(SHOWCASE_MS / 1000f * (1f - p)).toInt().coerceAtLeast(1)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(28.dp)) {
            val w = 3.dp.toPx()
            drawArc(c.track, 0f, 360f, false, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), style = Stroke(w))
            drawArc(c.fill, -90f, 360f * (1f - p), false, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), style = Stroke(w, cap = StrokeCap.Round))
        }
        Txt(stringResource(R.string.rc_showcase, left), size = 14.sp, color = c.soft, maxLines = 1)
    }
}

/** The layers still to pour, by step: "2 · 45 ml singolo, ora", "5 · latte". */
@Composable
private fun ComingTags(spec: GlassSpec, pours: List<Int>, cur: Int, base: Drink?, milk: Int?) {
    val c = LocalLuxe.current
    val labels = spec.layers.map { layerLabel(it, base, milk)?.text }
    val byStep = pours.indices.filter { pours[it] >= cur && labels[it] != null }.groupBy { pours[it] }.toSortedMap()
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        byStep.entries.take(2).forEach { (stepIdx, layers) ->
            // Bottom-up, as they go in; foam poured with its milk is implied ("50 ml latte", not "schiuma + 50 ml latte").
            val shown = if (layers.any { spec.layers[it].color == Liquid.Milk }) layers.filter { spec.layers[it].color != Liquid.Foam } else layers
            val text = shown.joinToString(" + ") { labels[it]!!.trim() }
            val now = stepIdx == cur
            Box(
                Modifier.height(32.dp).clip(RoundedCornerShape(16.dp))
                    .background(if (now) c.fillSh else c.chip)
                    .border(1.dp, if (now) Color.Transparent else c.line, RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Txt(
                    stringResource(if (now) R.string.rc_tag_now else R.string.rc_tag_step, stepIdx + 1, text),
                    size = 14.sp, weight = FontWeight.SemiBold, color = c.ink, maxLines = 1, minSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun recipeSteps(d: Drink, base: Drink?, milk: Int?, grind: Int?, temp: String): List<RStep> {
    @Composable fun s(t: Int, dt: Int) = RStep(stringResource(t), stringResource(dt))
    val baseName = base?.let { drinkName(it).lowercase() } ?: ""
    val profile = LocalMachineProfile.current

    @Composable fun basketStep(): RStep = RStep(
        stringResource(R.string.rs_basket, stringResource(base!!.basket!!.nameRes).lowercase()),
        stringResource(R.string.rs_basket_detail_esp, baseName, num(base.doseG ?: 0.0), num(base.outputMl.values.firstOrNull() ?: 0.0)),
    )

    /** Filter coffee's basket: the Luxe basket on full-size models; on the Minis the double (and Luxe for 10–12 oz in the US). */
    @Composable fun filterBasketStep(): RStep = when {
        !profile.isMini -> s(R.string.rs_filter_basket, R.string.rs_filter_basket_detail)
        profile.hasLuxeBasket -> s(R.string.rs_filter_basket_size, R.string.rs_filter_basket_detail_mini_us)
        else -> RStep(
            stringResource(R.string.rs_basket, stringResource(Basket.DOUBLE.nameRes).lowercase()),
            stringResource(R.string.rs_filter_basket_detail_mini_eu),
        )
    }

    /** Brew straight onto what is in the cup (a spread, sauce or syrup): the hot shot melts it. */
    @Composable fun brewOver(): RStep = RStep(stringResource(R.string.cs_brew_over, baseName), stringResource(R.string.cs_melt), guide = true)

    @Composable fun brewStep(): RStep = RStep(
        stringResource(R.string.rs_brew, baseName),
        if (grind != null) stringResource(R.string.rs_brew_detail, grind.toString()) else stringResource(R.string.rs_brew_detail_nogrind),
        guide = true, video = RecipeClip.POUR,
    )

    val jugMin = profile.jugMinMl
    val jugMax = profile.jugMaxMl

    /** Fill the jug between its MIN and MAX lines (65–235 ml standard, 65–355 ml Pro XL). */
    @Composable fun jugStep(m: Int): RStep = when {
        m < jugMin -> RStep(stringResource(R.string.rs_jug_min), stringResource(R.string.rs_jug_min_detail, m, jugMin))
        m > jugMax -> RStep(stringResource(R.string.rs_jug_max), stringResource(if (profile.isMini) R.string.rs_jug_max_detail_mini else R.string.rs_jug_max_detail, m, jugMax))
        else -> RStep(stringResource(R.string.rs_jug, m), stringResource(if (profile.isMini) R.string.gs_froth_jug_detail_mini else R.string.rs_jug_detail))
    }

    @Composable fun manualStretchRes(f: Froth): Pair<Int, Int> = when (f) {
        Froth.STEAMED -> R.string.gs_wand_stretch_steamed to R.string.gs_wand_stretch_steamed_detail
        Froth.THICK, Froth.EXTRA_THICK -> R.string.gs_wand_stretch_thick to R.string.gs_wand_stretch_thick_detail
        Froth.THIN, Froth.COLD_FOAM -> R.string.gs_wand_stretch_thin to R.string.gs_wand_stretch_thin_detail
    }

    @Composable fun frothStep(f: Froth): RStep = if (profile.frothMode == FrothMode.MANUAL) {
        val (titleRes, detailRes) = manualStretchRes(f)
        RStep(
            stringResource(titleRes),
            listOf(
                stringResource(R.string.gs_wand_purge_detail),
                stringResource(detailRes),
                stringResource(R.string.gs_wand_heat_detail),
                stringResource(R.string.gs_wand_clean_detail),
            ).joinToString(" "),
            froth = false,
            video = null,
        )
    } else {
        RStep(
            stringResource(R.string.rs_froth, stringResource(f.nameRes)),
            stringResource(if (profile.isMini) R.string.rs_froth_detail_plus else R.string.rs_froth_detail), froth = true,
        )
    }

    /** Pour the frothed milk; below the MIN line only part of the jug goes in. */
    @Composable fun pourStep(m: Int) = RStep(
        stringResource(R.string.rs_pour),
        if (m < MachineFacts.JUG_MIN_ML) stringResource(R.string.rs_pour_part, m) else stringResource(R.string.rs_pour_detail),
    )

    d.mine?.let { m ->
        val milkMl = m.milkMl
        return MyDrinks.steps(m).map { k ->
            when (k) {
                MyStep.CUP -> RStep(
                    stringResource(R.string.my_s_cup),
                    (m.cup.map { extraText(it) } + listOfNotNull(if (m.ice) stringResource(R.string.my_s_ice) else null))
                        .joinToString(" + ").replaceFirstChar { it.uppercase() } + ".",
                )
                MyStep.COLD_MILK_FIRST, MyStep.COLD_MILK -> RStep(stringResource(R.string.my_s_cold_milk, milkMl), stringResource(R.string.my_s_cold_milk_detail))
                MyStep.BASKET -> RStep(
                    stringResource(R.string.rs_basket, stringResource(base!!.basket!!.nameRes).lowercase()),
                    stringResource(R.string.my_s_basket_detail, baseName),
                )
                MyStep.BREW -> brewStep()
                MyStep.JUG -> jugStep(milkMl)
                MyStep.FROTH -> if (profile.frothMode == FrothMode.MANUAL) {
                    frothStep(m.froth!!)
                } else {
                    RStep(
                        stringResource(R.string.rs_froth, stringResource(m.froth!!.nameRes)),
                        stringResource(if (m.plant) R.string.my_s_froth_plant else R.string.my_s_froth_dairy), froth = true,
                    )
                }
                MyStep.POUR -> pourStep(milkMl)
                MyStep.FINISH -> RStep(stringResource(R.string.my_s_finish), m.top.map { extraText(it) }.joinToString(", ").replaceFirstChar { it.uppercase() } + ".")
            }
        }
    }
    return when (d.id) {
        "recipe_flat_white", "recipe_cappuccino", "recipe_latte" -> buildList {
            add(basketStep()); add(brewStep()); add(jugStep(milk!!)); add(frothStep(d.froth!!))
            val partial = milk < MachineFacts.JUG_MIN_ML
            add(RStep(stringResource(R.string.rs_pour), if (partial) stringResource(R.string.rs_pour_part, milk) else stringResource(R.string.rs_pour_detail)))
        }
        "recipe_cafe_au_lait" -> listOf(
            filterBasketStep(),
            s(R.string.rs_filter_classic, R.string.rs_filter_classic_detail),
            s(R.string.rs_aulait_jug, if (profile.isMini) R.string.rs_aulait_jug_detail_mini else R.string.rs_aulait_jug_detail),
            frothStep(Froth.STEAMED),
            RStep(stringResource(R.string.rs_pour), stringResource(R.string.rs_aulait_pour_detail)),
        )
        "recipe_cold_brew_foam" -> listOf(
            filterBasketStep(),
            s(R.string.rs_coldbrew, R.string.rs_coldbrew_detail),
            s(R.string.rs_cream_jug, R.string.rs_cream_jug_detail),
            frothStep(Froth.COLD_FOAM),
            RStep(stringResource(R.string.rs_pour), stringResource(R.string.rs_foam_top)),
        )
        "recipe_hot_cocoa" -> listOf(
            s(R.string.rs_cocoa_cup, R.string.rs_cocoa_cup_detail),
            RStep(stringResource(R.string.rs_jug, 150), stringResource(R.string.rs_jug_detail)),
            frothStep(Froth.THICK),
            RStep(stringResource(R.string.rs_pour), stringResource(R.string.rs_cocoa_pour)),
        )
        // ----- first batch from the owner's catalogue (2026-12-11): flavourings in the cup, only milk in the jug -----
        "cr_cortado" -> listOf(
            basketStep(), brewStep(), jugStep(milk!!), frothStep(Froth.THIN),
            RStep(stringResource(R.string.rs_pour), stringResource(R.string.cs_cortado_pour, milk)),
        )
        "cr_marocchino" -> listOf(
            s(R.string.cs_maro_glass, R.string.cs_maro_glass_detail),
            basketStep(),
            RStep(stringResource(R.string.cs_brew_into, baseName), stringResource(R.string.cs_maro_brew_detail), guide = true),
            jugStep(milk!!), frothStep(Froth.THIN),
            RStep(stringResource(R.string.cs_maro_pour), stringResource(R.string.cs_maro_pour_detail, milk)),
        )
        "cr_mocha" -> listOf(
            s(R.string.cs_mocha_cup, R.string.cs_mocha_cup_detail),
            basketStep(),
            RStep(stringResource(R.string.cs_brew_on_chocolate, baseName), stringResource(R.string.cs_stir_smooth), guide = true),
            jugStep(milk!!), frothStep(Froth.THIN), pourStep(milk),
        )
        "cr_honey_cinnamon" -> listOf(
            s(R.string.cs_honey_cup, R.string.cs_honey_cup_detail),
            basketStep(),
            RStep(stringResource(R.string.cs_brew_on_honey, baseName), stringResource(R.string.cs_honey_brew_detail), guide = true),
            jugStep(milk!!), frothStep(Froth.THIN),
            RStep(stringResource(R.string.cs_honey_pour), stringResource(R.string.cs_honey_pour_detail)),
        )
        "cr_caramel_macchiato" -> listOf(
            s(R.string.cs_cm_glass, R.string.cs_cm_glass_detail),
            basketStep(),
            jugStep(milk!!),
            RStep(stringResource(R.string.cs_brew_aside, baseName), stringResource(R.string.cs_cm_brew_detail), guide = true),
            frothStep(Froth.THIN),
            RStep(stringResource(R.string.cs_cm_milk), stringResource(R.string.cs_cm_milk_detail)),
            RStep(stringResource(R.string.cs_cm_top), stringResource(R.string.cs_cm_top_detail)),
        )
        "cr_affogato" -> listOf(
            s(R.string.cs_aff_cup, R.string.cs_aff_cup_detail),
            basketStep(),
            RStep(stringResource(R.string.cs_brew_aside, baseName), stringResource(R.string.cs_aff_brew_detail), guide = true),
            s(R.string.cs_aff_pour, R.string.cs_aff_pour_detail),
        )
        "cr_shakerato" -> listOf(
            s(R.string.cs_shk_sugar, R.string.cs_shk_sugar_detail),
            basketStep(),
            RStep(stringResource(R.string.cs_brew_on_sugar, baseName), stringResource(R.string.cs_strong_stir), guide = true),
            s(R.string.cs_shk_shake, R.string.cs_shk_shake_detail),
            s(R.string.cs_shk_pour, R.string.cs_shk_pour_detail),
        )
        "cr_freddo_cappuccino" -> listOf(
            basketStep(),
            RStep(stringResource(R.string.cs_brew_on_sugar, baseName), stringResource(R.string.cs_freddo_brew_detail), guide = true),
            jugStep(milk!!), frothStep(Froth.COLD_FOAM),
            s(R.string.cs_freddo_glass, R.string.cs_freddo_glass_detail),
        )
        "cr_spanish_latte" -> listOf(
            s(R.string.cs_sp_glass, R.string.cs_sp_glass_detail),
            basketStep(),
            RStep(stringResource(R.string.cs_brew_on_condensed, baseName), stringResource(R.string.cs_strong_stir), guide = true),
            RStep(stringResource(R.string.cs_ice_milk, milk ?: 170), stringResource(R.string.cs_sp_milk_detail)),
        )
        "cr_oatmeal_cookie" -> listOf(
            s(R.string.cs_oat_glass, R.string.cs_oat_glass_detail),
            basketStep(),
            RStep(stringResource(R.string.cs_oat_brew), stringResource(R.string.cs_oat_brew_detail), guide = true),
            RStep(stringResource(R.string.cs_oat_milk, milk ?: 240), stringResource(R.string.cs_oat_milk_detail)),
        )
        "cr_espresso_tonic" -> listOf(
            s(R.string.cs_tonic_glass, R.string.cs_tonic_glass_detail),
            basketStep(),
            RStep(stringResource(R.string.cs_brew_aside, baseName), stringResource(R.string.cs_tonic_brew_detail), guide = true),
            s(R.string.cs_tonic_pour, R.string.cs_tonic_pour_detail),
        )
        "cr_dirty_chai" -> listOf(
            RStep(stringResource(R.string.cs_chai_glass), stringResource(R.string.cs_chai_glass_detail, milk ?: 150)),
            basketStep(),
            RStep(stringResource(R.string.cs_brew_aside, baseName), stringResource(R.string.cs_chai_brew_detail), guide = true),
            s(R.string.cs_chai_pour, R.string.cs_chai_pour_detail),
        )
        "cr_london_fog" -> listOf(
            s(R.string.cs_fog_tea, R.string.cs_fog_tea_detail),
            s(R.string.cs_fog_vanilla, R.string.cs_fog_vanilla_detail),
            jugStep(milk ?: 120), frothStep(Froth.THIN),
            RStep(stringResource(R.string.rs_pour), stringResource(R.string.cs_fog_pour)),
        )
        "cr_matcha_cloud" -> listOf(
            s(R.string.cs_cloud_jug, R.string.cs_cloud_jug_detail),
            frothStep(Froth.COLD_FOAM),
            s(R.string.cs_cloud_glass, R.string.cs_cloud_glass_detail),
            RStep(stringResource(R.string.rs_pour), stringResource(R.string.cs_cloud_pour)),
        )
        "cr_matcha_hot" -> listOf(
            s(R.string.cs_hot_jug, R.string.cs_hot_jug_detail),
            frothStep(Froth.STEAMED),
            RStep(stringResource(R.string.rs_pour), stringResource(R.string.cs_hot_pour)),
        )
        "cr_matcha_iced" -> listOf(
            s(R.string.cs_iced_paste, R.string.cs_iced_paste_detail),
            s(R.string.cs_iced_milk, R.string.cs_iced_milk_detail),
            s(R.string.cs_iced_foam, R.string.cs_iced_foam_detail),
        )
        "cr_brown_sugar" -> listOf(
            s(R.string.cs_bs_glass, R.string.cs_bs_glass_detail),
            basketStep(),
            RStep(stringResource(R.string.cs_bs_brew, baseName), stringResource(R.string.cs_bs_brew_detail), guide = true),
            RStep(stringResource(R.string.cs_bs_milk, milk ?: 165), stringResource(R.string.cs_bs_milk_detail)),
        )
        "cr_sweet_cream" -> listOf(
            s(R.string.cs_sc_jug, R.string.cs_sc_jug_detail),
            frothStep(Froth.COLD_FOAM),
            RStep(stringResource(R.string.rs_pour), stringResource(R.string.cs_on_top)),
            s(R.string.cs_sc_clean, R.string.cs_sc_clean_detail),
        )
        "cr_ice_cubes" -> listOf(
            filterBasketStep(),
            s(R.string.cs_ice_brew, R.string.cs_ice_brew_detail),
            s(R.string.cs_ice_tray, R.string.cs_ice_tray_detail),
        )
        // ----- second batch (2026-12-21): flavourings in the cup (or folded into the foam after), only milk/cream in the jug -----
        "cr_cookie_butter" -> listOf(
            s(R.string.cs_cb_cup, R.string.cs_cb_cup_detail), basketStep(), brewOver(), jugStep(milk!!), frothStep(Froth.THIN),
            s(R.string.cs_cb_pour, R.string.cs_cb_pour_detail),
        )
        "cr_white_mocha" -> listOf(
            s(R.string.cs_wm_cup, R.string.cs_wm_cup_detail), basketStep(),
            RStep(stringResource(R.string.cs_brew_on_chocolate, baseName), stringResource(R.string.cs_stir_smooth), guide = true),
            jugStep(milk!!), frothStep(Froth.THIN), pourStep(milk),
        )
        "cr_pistachio_latte" -> listOf(
            s(R.string.cs_pi_cup, R.string.cs_pi_cup_detail), basketStep(), brewOver(),
            RStep(stringResource(R.string.cs_ice_milk, milk ?: 180), stringResource(R.string.cs_pi_milk_detail)),
            s(R.string.cs_pi_top, R.string.cs_pi_top_detail),
        )
        "cr_dirty_matcha" -> listOf(
            s(R.string.cs_dm_paste, R.string.cs_dm_paste_detail),
            RStep(stringResource(R.string.cs_ice_milk, milk ?: 170), stringResource(R.string.cs_dm_milk_detail)),
            basketStep(),
            RStep(stringResource(R.string.cs_brew_aside, baseName), stringResource(R.string.cs_dm_brew_detail), guide = true),
            s(R.string.cs_dm_pour, R.string.cs_dm_pour_detail),
        )
        "cr_proffee" -> listOf(
            s(R.string.cs_pf_glass, R.string.cs_pf_glass_detail), basketStep(),
            RStep(stringResource(R.string.cs_brew_aside, baseName), stringResource(R.string.cs_pf_brew_detail), guide = true),
            s(R.string.cs_pf_pour, R.string.cs_pf_pour_detail),
        )
        "cr_espresso_martini" -> listOf(
            basketStep(),
            RStep(stringResource(R.string.cs_brew_aside, baseName), stringResource(R.string.cs_em_brew_detail), guide = true),
            s(R.string.cs_em_shaker, R.string.cs_em_shaker_detail),
            s(R.string.cs_em_shake, R.string.cs_em_shake_detail),
            s(R.string.cs_em_strain, R.string.cs_em_strain_detail),
        )
        "cr_maple_latte" -> listOf(
            s(R.string.cs_mp_cup, R.string.cs_mp_cup_detail), basketStep(), brewOver(), jugStep(milk!!), frothStep(Froth.THIN), pourStep(milk),
        )
        "cr_cheesecake_foam" -> listOf(
            s(R.string.cs_ck_glass, R.string.cs_ck_glass_detail), basketStep(),
            RStep(stringResource(R.string.cs_brew_aside, baseName), stringResource(R.string.cs_ck_brew_detail), guide = true),
            s(R.string.cs_ck_jug, R.string.cs_ck_jug_detail), frothStep(Froth.COLD_FOAM),
            s(R.string.cs_ck_mix, R.string.cs_ck_mix_detail),
            s(R.string.cs_spoon_top, R.string.cs_ck_top_detail),
        )
        "cr_vietnamese_iced" -> listOf(
            filterBasketStep(), s(R.string.cs_vn_glass, R.string.cs_vn_glass_detail),
            s(R.string.cs_vn_brew, R.string.cs_vn_brew_detail), s(R.string.cs_vn_stir, R.string.cs_vn_stir_detail),
        )
        "cr_salted_caramel_cold" -> listOf(
            filterBasketStep(), s(R.string.cs_sco_glass, R.string.cs_sco_glass_detail), s(R.string.cs_sco_brew, R.string.cs_sco_brew_detail),
            s(R.string.rs_cream_jug, R.string.rs_cream_jug_detail), frothStep(Froth.COLD_FOAM), s(R.string.cs_sco_top, R.string.cs_sco_top_detail),
        )
        "cr_pumpkin_cream" -> listOf(
            filterBasketStep(), s(R.string.cs_ice_vanilla, R.string.cs_pk_glass_detail), s(R.string.rs_coldbrew, R.string.rs_coldbrew_detail),
            s(R.string.rs_cream_jug, R.string.rs_cream_jug_detail), frothStep(Froth.COLD_FOAM),
            s(R.string.cs_pk_mix, R.string.cs_pk_mix_detail), s(R.string.cs_spoon_top, R.string.cs_pk_top_detail),
        )
        "cr_vanilla_sweet_cold_brew" -> listOf(
            filterBasketStep(), s(R.string.cs_ice_vanilla, R.string.cs_vs_glass_detail), s(R.string.rs_coldbrew, R.string.rs_coldbrew_detail),
            s(R.string.rs_cream_jug, R.string.rs_cream_jug_detail), frothStep(Froth.COLD_FOAM), s(R.string.cs_vs_top, R.string.cs_vs_top_detail),
        )
        "cr_lavender_oat" -> listOf(
            s(R.string.cs_lv_cup, R.string.cs_lv_cup_detail), basketStep(), brewOver(), jugStep(milk!!), frothStep(Froth.THIN), pourStep(milk),
        )
        "cr_cinnamon_dolce" -> listOf(
            s(R.string.cs_cd_cup, R.string.cs_cd_cup_detail), basketStep(), brewOver(), jugStep(milk!!), frothStep(Froth.THIN),
            s(R.string.cs_honey_pour, R.string.cs_cd_pour_detail),
        )
        "cr_iced_mocha" -> listOf(
            s(R.string.cs_im_glass, R.string.cs_im_glass_detail), basketStep(),
            RStep(stringResource(R.string.cs_brew_on_chocolate, baseName), stringResource(R.string.cs_stir_smooth), guide = true),
            RStep(stringResource(R.string.cs_ice_milk, milk ?: 180), stringResource(R.string.cs_im_milk_detail)),
        )
        "cr_flat_white_cafe" -> listOf(
            basketStep(),
            RStep(stringResource(R.string.rs_brew, baseName), stringResource(R.string.cs_fw_brew_detail, grind?.toString() ?: "RECOMMENDED"), guide = true, video = RecipeClip.POUR),
            jugStep(milk!!), frothStep(Froth.THIN), s(R.string.cs_fw_pour, R.string.cs_fw_pour_detail),
        )
        "cr_irish_cream" -> listOf(
            s(R.string.cs_ir_cup, R.string.cs_ir_cup_detail), basketStep(), brewOver(), jugStep(milk!!), frothStep(Froth.THIN), pourStep(milk),
        )
        else -> when (d.kind) {
            DrinkKind.FILTER -> buildList {
                val minKey = profile.filterSizes.first()
                val maxKey = profile.filterSizes.last()
                // The Mini guides name sizes by volume only (175 / 235 ml), not by the full-size S…XL letters.
                fun label(k: String) = profile.formatMl(MachineFacts.FILTER_SIZES_ML.getValue(k)).let { if (profile.isMini) it else "$k ($it)" }
                val minLabel = label(minKey)
                val maxLabel = label(maxKey)
                add(filterBasketStep())
                add(RStep(stringResource(R.string.gs_filter_size), stringResource(R.string.gs_filter_size_detail_range, drinkName(d), minLabel, maxLabel)))
                add(s(R.string.gs_filter_strength, R.string.gs_filter_strength_detail))
                add(s(R.string.gs_filter_grind, R.string.gs_filter_grind_detail))
                add(s(R.string.gs_filter_tamp, if (profile.isMini) R.string.gs_filter_tamp_detail_mini else R.string.gs_filter_tamp_detail))
                if (!d.tempControl) add(s(R.string.gs_ice, R.string.gs_ice_detail))
                add(
                    RStep(
                        stringResource(R.string.gs_filter_brew),
                        if (d.tempControl) profile.codes(stringResource(R.string.gs_filter_brew_detail_temp, temp)) else stringResource(R.string.gs_filter_brew_detail),
                    ),
                )
            }
            DrinkKind.FROTH -> if (profile.frothMode == FrothMode.MANUAL) {
                val (stretchTitle, stretchDetail) = manualStretchRes(d.froth!!)
                listOf(
                    s(R.string.gs_froth_jug, R.string.gs_froth_jug_detail_mini),
                    s(R.string.gs_wand_purge, R.string.gs_wand_purge_detail),
                    s(stretchTitle, stretchDetail),
                    s(R.string.gs_wand_heat, R.string.gs_wand_heat_detail),
                    s(R.string.gs_wand_clean, R.string.gs_wand_clean_detail),
                )
            } else {
                val mini = profile.isMini // Mini Plus: no whisk, FROTH button, froth temperature on _h06
                listOf(
                    s(R.string.gs_froth_jug, if (mini) R.string.gs_froth_jug_detail_mini else R.string.gs_froth_jug_detail),
                    RStep(stringResource(R.string.gs_froth_type), stringResource(R.string.gs_froth_type_detail, stringResource(d.froth!!.nameRes)), video = RecipeClip.MILK_TYPE),
                    RStep(
                        stringResource(if (mini) R.string.gs_froth_go_plus else R.string.gs_froth_go),
                        stringResource(
                            when {
                                d.froth == Froth.COLD_FOAM -> R.string.gs_froth_go_cold
                                mini -> R.string.gs_froth_go_detail_plus
                                else -> R.string.gs_froth_go_detail
                            },
                        ),
                        froth = true,
                    ),
                )
            }
            DrinkKind.HOT_WATER -> listOf(
                s(R.string.gs_hw_cup, R.string.gs_hw_cup_detail),
                s(R.string.gs_hw_temp, R.string.gs_hw_temp_detail),
                s(R.string.gs_hw_go, R.string.gs_hw_go_detail),
            )
            else -> emptyList()
        }
    }
}

/** Filter dose as weighed by the owner (portafilter after minus before grinding); the manual gives none. */
@Composable
private fun DoseStepper(dose: Double?, onChange: (String) -> Unit) {
    val c = LocalLuxe.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Lab(stringResource(R.string.gs_dose))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            com.luxe.companion.ui.components.RoundButton("−", "−") { onChange(((dose ?: 20.0) - 0.5).coerceAtLeast(5.0).toString()) }
            H(dose?.let { num(it) + " g" } ?: stringResource(R.string.gs_dose_unknown), 22.sp, tabular = true)
            com.luxe.companion.ui.components.RoundButton("+", "+") { onChange(((dose ?: 19.5) + 0.5).toString()) }
        }
    }
}

/** The open step: amber number, title, the instruction with amounts in bold, notes, and the step's actions inside. */
@Composable
private fun OpenRecipeStep(
    n: Int, s: RStep, note: String?, modifier: Modifier, next: String,
    onBack: (() -> Unit)?, onGuide: () -> Unit, onNext: () -> Unit,
    ear: (@Composable () -> Unit)? = null,
) {
    val c = LocalLuxe.current
    Column(
        modifier.fillMaxWidth().glass(22.dp).press(onClick = onNext).padding(start = 20.dp, end = 22.dp, top = 18.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            NumberDisc(n.toString(), 34.dp)
            H(s.title, 21.sp, maxLines = 2, minSize = 17.sp)
        }
        Txt(markAmounts(s.detail), Modifier.padding(start = 46.dp), size = 17.sp, color = c.soft, lineHeight = 24.sp)
        if (note != null) NoteCard(note, Modifier.padding(start = 46.dp), inline = true)
        if (s.guide) Ghost(stringResource(R.string.rc_guide), Modifier.padding(start = 46.dp), icon = Icons.Play, onClick = onGuide)
        if (ear != null) Box(Modifier.padding(start = 46.dp)) { ear() }
        BackNext(next, onBack, onNext, Modifier.padding(start = 46.dp))
    }
}

/** The frother's ear, the same row as the grinder's and the pump's. Shown only when the mic is open. */
@Composable
private fun FrothEar(vm: LuxeViewModel) {
    if (!vm.frothListening) return
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(vm.frothing) {
        while (vm.frothing) {
            now = SystemClock.elapsedRealtime()
            delay(250)
        }
    }
    EarRow(
        if (vm.frothing) stringResource(R.string.froth_ear_on, ((now - vm.frothStartedAt) / 1000).toInt())
        else stringResource(R.string.froth_ear_listening),
        heard = vm.frothing, level = vm::frothLevel,
    )
}

/** A step already done: ticked, small, tap to go back to it. */
@Composable
private fun DoneStep(title: String, onClick: () -> Unit) {
    val c = LocalLuxe.current
    Row(
        Modifier.fillMaxWidth().press(onClick = onClick).heightIn(min = 34.dp).padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(c.fillSh), contentAlignment = Alignment.Center) {
            LuxeIcon(Icons.Check, 14.dp, c.acc)
        }
        // Never cut: a long title takes a second line.
        Txt(title, size = 15.sp, weight = FontWeight.Medium, color = c.mute, maxLines = 2, lineHeight = 19.sp)
    }
}

/** A step still to come: its number in a ring and its title, dimmed. Tap to jump to it. */
@Composable
private fun UpcomingStep(n: Int, title: String, onClick: () -> Unit) {
    val c = LocalLuxe.current
    Row(
        Modifier.fillMaxWidth().press(onClick = onClick).height(34.dp).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(26.dp).border(1.5.dp, c.edge, CircleShape), contentAlignment = Alignment.Center) {
            H(n.toString(), 13.sp, color = c.mute, maxLines = 1)
        }
        H(title, 17.sp, color = c.mute, maxLines = 1, minSize = 14.sp)
    }
}

/** Amounts ("120 ml", "18 g", "MIN", "MAX") in bold ink inside an instruction. */
@Composable
private fun markAmounts(text: String): AnnotatedString {
    val ink = LocalLuxe.current.ink
    val re = Regex("""\d+(?:[.,]\d+)?\s?(?:ml|g|s|°C|min)\b|\bMIN\b|\bMAX\b""")
    return buildAnnotatedString {
        var at = 0
        re.findAll(text).forEach { m ->
            append(text.substring(at, m.range.first))
            withStyle(SpanStyle(color = ink, fontWeight = FontWeight.Bold)) { append(m.value) }
            at = m.range.last + 1
        }
        append(text.substring(at))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Facts(recipe: Drink, base: Drink?, milk: Int?) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (base != null) {
            Tag(
                stringResource(R.string.rc_basket_dose, stringResource(base.basket!!.shortRes).lowercase(), num(base.doseG ?: 0.0)),
                stringResource(R.string.rc_tag_basket),
            )
        }
        if (milk != null || recipe.kind == DrinkKind.FROTH || recipe.froth != null) {
            val profile = LocalMachineProfile.current
            Tag(stringResource(R.string.rc_jug_range, profile.jugMinMl, profile.jugMaxMl), stringResource(R.string.rc_tag_jug))
        }
    }
}

/**
 * The recipe's glass, big, with a leader line and a label for each layer: "schiuma", "120 ml latte",
 * "45 ml doppio". Labels keep at least one line apart.
 */
@Composable
private fun LabelledGlass(recipe: Drink, base: Drink?, milk: Int?) {
    val c = LocalLuxe.current
    val spec = glassOf(recipe)
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val maxH = 150f
        val scale = minOf(maxH / spec.h, 80f / spec.outerW)
        val gh = spec.h * scale
        val gw = spec.outerW * scale
        val labels = spec.layers.map { layerLabel(it, base, milk) }
        Box(Modifier.fillMaxWidth().height((gh + 14f).dp)) {
            DrinkGlass(spec, scale, Modifier.padding(start = 6.dp, top = 10.dp), steam = spec.hot, delayMs = 120)
            // Centre of each layer, bottom-up, then pushed apart so two labels never touch.
            val total = spec.layers.sumOf { it.f.toDouble() }.toFloat()
            var acc = 0f
            val centres = spec.layers.map { l -> val y = gh - gh * (acc + l.f / 2f); acc += l.f; y }.toMutableList()
            for (i in 1 until centres.size) if (centres[i - 1] - centres[i] < 22f) centres[i] = centres[i - 1] - 22f
            labels.forEachIndexed { i, label ->
                if (label == null) return@forEachIndexed
                val y = centres[i] + 10f - 10f
                Row(
                    Modifier.padding(start = (gw + 16f).dp, top = (y + 10f - 9f).coerceAtLeast(0f).dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(14.dp).height(1.dp).background(c.edge))
                    Txt(label, size = 14.sp, color = c.ink, maxLines = 1)
                }
            }
            if (total <= 0f) Spacer(Modifier)
        }
    }
}

@Composable
private fun layerLabel(l: Layer, base: Drink?, milk: Int?): AnnotatedString? {
    val ink = LocalLuxe.current.ink
    fun bold(amount: String, rest: String) = buildAnnotatedString {
        withStyle(SpanStyle(color = ink, fontWeight = FontWeight.Bold)) { append(amount) }
        append(rest)
    }
    l.text?.let { return AnnotatedString(it) }
    l.label?.let { res ->
        // Milk-like layers named on purpose still get their amount.
        return if (l.color == Liquid.Milk && milk != null) bold(stringResource(R.string.rc_l_milk_ml, milk), stringResource(res)) else AnnotatedString(stringResource(res))
    }
    return when (l.color) {
        Liquid.Foam -> AnnotatedString(stringResource(R.string.rc_l_foam))
        Liquid.Milk -> if (milk != null) bold(stringResource(R.string.rc_l_milk_ml, milk), stringResource(R.string.rc_l_milk)) else AnnotatedString(stringResource(R.string.rc_l_milk))
        Liquid.Coffee, Liquid.Filter, Liquid.ColdBrew, Liquid.Americano -> {
            val out = base?.outputMl?.values?.firstOrNull()
            if (out != null) bold(num(out) + " ml ", stringResource(base.basket!!.shortRes).lowercase()) else AnnotatedString(stringResource(R.string.rc_l_coffee))
        }
        Liquid.Matcha -> AnnotatedString(stringResource(R.string.rc_l_matcha))
        Liquid.Cocoa -> AnnotatedString(stringResource(R.string.rc_l_cocoa))
        Liquid.Syrup -> AnnotatedString(stringResource(R.string.rc_l_syrup))
        else -> if (l.ice) AnnotatedString(stringResource(R.string.rc_l_ice)) else null
    }
}

/**
 * The milk jug as it is (Ninja's video, owner 2026-12-12: "the lattiera is not made like this"): brushed
 * steel, nearly straight sides, a spout on the left, a black handle on the right, a ring near the base.
 * The milk shows through the steel like an X-ray, between the MIN and MAX lines (owner-measured 65 / 235 ml).
 */
@Composable
private fun Jug(modifier: Modifier) {
    val c = LocalLuxe.current
    val profile = LocalMachineProfile.current
    val jugMin = profile.jugMinMl
    val jugMax = profile.jugMaxMl
    val jugCap = (jugMax * 1.24f)
    val minLabel = stringResource(R.string.rc_jug_min, jugMin)
    val maxLabel = stringResource(R.string.rc_jug_max, jugMax)
    val measurer = rememberTextMeasurer()
    val style = TextStyle(fontFamily = DmSans, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.ink)
    val level = remember { Animatable(0f) }
    LaunchedEffect(Unit) { level.animateTo(1f, tween(1400)) }
    Canvas(modifier) {
        val h = size.height.coerceAtMost(170.dp.toPx())
        val top = size.height - h
        val bw = 84.dp.toPx() // bottom width
        val tw = 78.dp.toPx() // top width: barely narrower
        val x0 = 14.dp.toPx() // room for the spout on the left
        val r = 6.dp.toPx()
        val lip = 9.dp.toPx()
        val tl = x0 + (bw - tw) / 2f
        val tr = x0 + bw - (bw - tw) / 2f
        val body = Path().apply {
            // Spout: the rim rises and juts out at the top left.
            moveTo(tl - lip, top - 3.dp.toPx())
            quadraticTo(tl - 1.dp.toPx(), top + 4.dp.toPx(), tl, top + 14.dp.toPx())
            lineTo(x0, size.height - r)
            quadraticTo(x0, size.height, x0 + r, size.height)
            lineTo(x0 + bw - r, size.height)
            quadraticTo(x0 + bw, size.height, x0 + bw, size.height - r)
            lineTo(tr, top)
            close()
        }
        fun yFor(ml: Int) = size.height - h * ml / jugCap
        // Handle first, behind the body: a thick black bar out from the rim, then down.
        val hTop = top + h * .10f
        val hBot = top + h * .62f
        val handle = Path().apply {
            moveTo(tr - 2.dp.toPx(), hTop)
            lineTo(tr + 22.dp.toPx(), hTop + 2.dp.toPx())
            quadraticTo(tr + 30.dp.toPx(), hTop + 4.dp.toPx(), tr + 30.dp.toPx(), hTop + 14.dp.toPx())
            lineTo(tr + 27.dp.toPx(), hBot)
        }
        drawPath(handle, Color(0xFF15171A), style = Stroke(9.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawPath(handle, Color.White.copy(alpha = .10f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        clipPath(body) {
            // Inside: dark, then the milk, then the steel over both, thin enough for the milk to show.
            drawRect(Color(0xFF1A1D21))
            val milkTop = yFor(((jugMin + jugMax) / 2f * level.value).toInt())
            drawRect(Liquid.Milk, Offset(0f, milkTop), Size(size.width, size.height - milkTop))
            drawRect(Liquid.Foam, Offset(0f, milkTop), Size(size.width, 8.dp.toPx()))
            drawRect(
                Brush.horizontalGradient(
                    0f to Color(0xFF5B636B), .22f to Color(0xFFDDE2E7), .40f to Color(0xFF8E979F),
                    .62f to Color(0xFFF1F3F5), .82f to Color(0xFF9AA3AB), 1f to Color(0xFF59616A),
                    startX = x0, endX = x0 + bw,
                ),
                alpha = .62f,
            )
            // Brushed grain and the ring near the base.
            var gy = top
            while (gy < size.height) {
                drawLine(Color.White.copy(alpha = .05f), Offset(0f, gy), Offset(size.width, gy), 1f)
                gy += 3.dp.toPx()
            }
            val ring = size.height - h * .16f
            drawLine(Color.Black.copy(alpha = .35f), Offset(0f, ring), Offset(size.width, ring), 1.5f.dp.toPx())
            drawLine(Color.White.copy(alpha = .35f), Offset(0f, ring + 1.5f.dp.toPx()), Offset(size.width, ring + 1.5f.dp.toPx()), 1.dp.toPx())
        }
        drawPath(body, Color(0xFFB9C0C7).copy(alpha = if (c.isLight) .9f else .55f), style = Stroke(1.5f.dp.toPx()))
        // MIN and MAX: a line across and a label to the right.
        listOf(jugMax to maxLabel, jugMin to minLabel).forEach { (ml, label) ->
            val y = yFor(ml)
            drawLine(c.fill, Offset(x0 + 6.dp.toPx(), y), Offset(x0 + bw + 44.dp.toPx(), y), 2.dp.toPx(), StrokeCap.Round)
            val t = measurer.measure(label, style)
            drawText(t, topLeft = Offset(x0 + bw + 50.dp.toPx(), y - t.size.height / 2f))
        }
    }
}

