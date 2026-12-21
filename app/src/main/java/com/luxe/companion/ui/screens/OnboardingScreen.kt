package com.luxe.companion.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.GEMINI_KEY
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.machine.AppPrefs
import com.luxe.companion.data.machine.MachineModel
import com.luxe.companion.data.machine.MachineProfile
import com.luxe.companion.data.machine.MachineRegion
import com.luxe.companion.ui.components.BackNext
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.QrCode
import com.luxe.companion.ui.components.Segmented
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.DmSans
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LocalMachineProfile
import com.luxe.companion.ui.theme.LocalMicGranted
import com.luxe.companion.ui.theme.LocalRequestMic
import kotlin.math.PI
import kotlin.math.sin

/**
 * 4-step first-launch wizard: Language → Ninja Luxe model & region → Mic permission → Optional Gemini key.
 * Runs in landscape with zero clutter; switches language and machine profile live.
 */
@Composable
fun OnboardingScreen(vm: LuxeViewModel, onFinished: () -> Unit) {
    val c = LocalLuxe.current
    val settings by vm.settings.collectAsState()
    val profile = LocalMachineProfile.current
    val micGranted = LocalMicGranted.current
    val requestMic = LocalRequestMic.current

    var step by rememberSaveable { mutableIntStateOf(0) }
    val savedKey = settings[GEMINI_KEY].orEmpty()
    var apiKey by rememberSaveable(savedKey) { mutableStateOf(savedKey) }
    val total = 4

    fun finish() {
        val trimmed = apiKey.trim()
        if (trimmed.isNotEmpty()) vm.put(GEMINI_KEY, trimmed)
        vm.put(AppPrefs.ONBOARDING_DONE, "1")
        onFinished()
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        /* ----- top bar: brand + step progress ----- */
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Lab(stringResource(R.string.onb_eyebrow) + " · " + stringResource(R.string.onb_step_of, step + 1, total), color = c.acc)
            }
            // Ninja's photos for the guides start downloading once the machine is picked.
            if (step >= 2) {
                PhotoProgress(vm, Modifier.padding(end = 16.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 0 until total) {
                    Box(
                        Modifier
                            .width(if (i == step) 32.dp else 14.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (i <= step) c.fill else c.track),
                    )
                }
            }
        }

        /* ----- step body ----- */
        AnimatedContent(
            step,
            Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
            label = "onb",
        ) { s ->
            when (s) {
                0 -> StepLanguage(
                    current = AppPrefs.effectiveLang(settings),
                    onPick = { vm.put(AppPrefs.LANG, it) },
                )
                1 -> StepMachine(
                    model = profile.model,
                    region = profile.region,
                    singleOverride = settings[AppPrefs.SINGLE_BASKET],
                    onModel = { vm.put(AppPrefs.MODEL, it.id) },
                    onRegion = { vm.put(AppPrefs.REGION, it.id) },
                    onToggleSingle = {
                        val next = if (profile.hasSingleBasket) "off" else "on"
                        vm.put(AppPrefs.SINGLE_BASKET, next)
                    },
                )
                2 -> StepMic(micGranted, requestMic)
                else -> StepAi(vm, apiKey, hasKey = savedKey.isNotBlank()) { apiKey = it }
            }
        }

        /* ----- footer actions ----- */
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (step) {
                0 -> Cta(stringResource(R.string.ob_next), Modifier.width(220.dp)) { step = 1 }
                1 -> BackNext(stringResource(R.string.ob_next), onBack = { step = 0 }, onNext = { vm.syncPhotos(profile.model); step = 2 })
                2 -> {
                    Ghost(stringResource(R.string.ob_back), height = 48.dp, onClick = { step = 1 })
                    Spacer(Modifier.weight(1f))
                    if (!micGranted) {
                        Ghost(stringResource(R.string.onb_mic_skip), height = 48.dp, onClick = { step = 3 })
                    }
                    Cta(stringResource(R.string.ob_next), Modifier.width(200.dp)) { step = 3 }
                }
                else -> {
                    Ghost(stringResource(R.string.ob_back), height = 48.dp, onClick = { step = 2 })
                    Spacer(Modifier.weight(1f))
                    if (apiKey.isBlank()) {
                        Cta(stringResource(R.string.onb_ai_skip), Modifier.width(240.dp)) { finish() }
                    } else {
                        Cta(stringResource(R.string.onb_ai_done), Modifier.width(240.dp)) { finish() }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepLanguage(current: String, onPick: (String) -> Unit) {
    val c = LocalLuxe.current
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
        H(stringResource(R.string.onb_lang_title), 26.sp)
        Txt(stringResource(R.string.onb_lang_body), size = 15.sp, color = c.soft, lineHeight = 20.sp)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LangCard("English", "EN", selected = current == "en", Modifier.weight(1f)) { onPick("en") }
            LangCard("Italiano", "IT", selected = current == "it", Modifier.weight(1f)) { onPick("it") }
            LangCard("Deutsch", "DE", selected = current == "de", Modifier.weight(1f)) { onPick("de") }
            LangCard("Čeština", "CS", selected = current == "cs", Modifier.weight(1f)) { onPick("cs") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LangCard("Español", "ES", selected = current == "es", Modifier.weight(1f)) { onPick("es") }
            LangCard("Português", "PT", selected = current == "pt", Modifier.weight(1f)) { onPick("pt") }
            LangCard("Français", "FR", selected = current == "fr", Modifier.weight(1f)) { onPick("fr") }
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun LangCard(title: String, sub: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier
            .height(72.dp)
            .glass(shape)
            .then(if (selected) Modifier.border(2.dp, c.acc, shape) else Modifier)
            .press(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            H(title, 18.sp, color = if (selected) c.acc else c.ink, maxLines = 1)
            Txt(sub, size = 13.sp, color = c.soft)
        }
        if (selected) {
            Box(Modifier.size(28.dp).clip(CircleShape).background(c.fill), contentAlignment = Alignment.Center) {
                LuxeIcon(Icons.Check, 16.dp, c.onFill)
            }
        }
    }
}

/**
 * Hero machine selector inspired by CoachScreen's "Com'era?" (Tre manopole):
 * breathing amber aura behind the title, three elevated glass showcase cards with
 * bespoke animated brushed-steel Ninja Luxe Café illustrations (Essential / Premier / Pro).
 */
@Composable
private fun StepMachine(
    model: MachineModel,
    region: MachineRegion,
    singleOverride: String?,
    onModel: (MachineModel) -> Unit,
    onRegion: (MachineRegion) -> Unit,
    onToggleSingle: () -> Unit,
) {
    val c = LocalLuxe.current
    val profile = LocalMachineProfile.current
    val phase = rememberInfiniteTransition(label = "machineBreath").animateFloat(
        0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "phase",
    )

    val familyMini = model.isMini
    val familyModels = remember(familyMini) { MachineModel.entries.filter { it.isMini == familyMini } }

    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                Box(
                    Modifier.matchParentSize().drawBehind {
                        val b = .5f + .5f * sin(2f * PI.toFloat() * phase.value)
                        val rad = size.height * (1.7f + .6f * b)
                        drawCircle(
                            Brush.radialGradient(listOf(c.fillSh.copy(alpha = c.fillSh.alpha * (.45f + .45f * b)), Color.Transparent), center, rad),
                            rad, center,
                        )
                    },
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    H(stringResource(R.string.onb_machine_title), 24.sp, maxLines = 1)
                    Txt(stringResource(R.string.onb_machine_sub), size = 13.sp, color = c.soft, maxLines = 1)
                }
            }
            Spacer(Modifier.width(12.dp))
            Segmented(
                listOf(stringResource(R.string.onb_family_full), stringResource(R.string.onb_family_mini)),
                if (familyMini) 1 else 0,
                Modifier.width(260.dp),
                fill = true,
            ) { idx ->
                val wantMini = idx == 1
                if (wantMini != familyMini) onModel(if (wantMini) MachineModel.ES351 else MachineModel.ES601)
            }
        }

        Row(
            Modifier.fillMaxWidth().weight(1f).padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            familyModels.forEachIndexed { idx, m ->
                MachineHeroCard(
                    model = m,
                    region = region,
                    phase = phase,
                    index = idx,
                    selected = m == model,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = { onModel(m) },
                )
            }
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Lab(stringResource(R.string.onb_region_label))
            Segmented(
                MachineRegion.entries.map { stringResource(it.labelRes) },
                MachineRegion.entries.indexOf(region),
                Modifier.weight(1f),
                fill = true,
            ) { onRegion(MachineRegion.entries[it]) }
            if (!MachineProfile(model, region).hasSingleBasket || singleOverride != null) {
                val has = profile.hasSingleBasket
                val chipShape = RoundedCornerShape(18.dp)
                Row(
                    Modifier
                        .height(38.dp)
                        .clip(chipShape)
                        .background(if (has) c.inv else c.chip)
                        .border(1.dp, if (has) c.inv else c.edge, chipShape)
                        .press(onClick = onToggleSingle)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (has) LuxeIcon(Icons.Check, 15.dp, c.acc)
                    Txt(stringResource(R.string.onb_single_basket), size = 13.sp, weight = FontWeight.SemiBold, color = if (has) c.onInv else c.soft, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun MachineHeroCard(
    model: MachineModel,
    region: MachineRegion,
    phase: State<Float>,
    index: Int,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val c = LocalLuxe.current
    val lift by animateDpAsState(if (selected) (-6).dp else 0.dp, spring(dampingRatio = .55f, stiffness = Spring.StiffnessMediumLow), label = "lift")
    val scale by animateFloatAsState(if (selected) 1.01f else 0.96f, spring(dampingRatio = .65f, stiffness = Spring.StiffnessMediumLow), label = "scale")
    val fade by animateFloatAsState(if (selected) 1f else 0.68f, tween(350), label = "fade")
    val leverPull by animateFloatAsState(if (selected) 1f else 0f, spring(dampingRatio = .48f, stiffness = Spring.StiffnessLow), label = "lever")
    val shape = RoundedCornerShape(24.dp)

    val tagRes = when (model) {
        MachineModel.ES301 -> R.string.model_es301_tag
        MachineModel.ES351 -> R.string.model_es351_tag
        MachineModel.ES352 -> R.string.model_es352_tag
        MachineModel.ES501 -> R.string.model_es501_tag
        MachineModel.ES601 -> R.string.model_es601_tag
        MachineModel.ES701 -> R.string.model_es701_tag
    }

    Column(
        modifier
            .offset(y = lift)
            .graphicsLayer { alpha = fade; scaleX = scale; scaleY = scale }
            .drawBehind {
                if (selected) {
                    val b = .5f + .5f * sin(2f * PI.toFloat() * phase.value)
                    val sw = 7.dp.toPx() * (.65f + .35f * b)
                    drawRoundRect(
                        c.fillSh.copy(alpha = c.fillSh.alpha * (.55f + .45f * b)),
                        topLeft = Offset(-sw / 2, -sw / 2),
                        size = Size(size.width + sw, size.height + sw),
                        cornerRadius = CornerRadius(24.dp.toPx() + sw / 2),
                        style = Stroke(sw),
                    )
                } else {
                    val b = .5f + .5f * sin(2f * PI.toFloat() * (phase.value - index * .14f))
                    val sw = 4.dp.toPx() * b
                    drawRoundRect(
                        c.fillSh.copy(alpha = c.fillSh.alpha * .4f * b),
                        topLeft = Offset(-sw / 2, -sw / 2),
                        size = Size(size.width + sw, size.height + sw),
                        cornerRadius = CornerRadius(24.dp.toPx() + sw / 2),
                        style = Stroke(sw),
                    )
                }
            }
            .press(onClick = onClick)
            .glass(shape)
            .then(if (selected) Modifier.border(2.dp, c.fill, shape) else Modifier)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Lab(model.code, color = if (selected) c.acc else c.mute)
            if (selected) {
                Box(Modifier.size(20.dp).clip(CircleShape).background(c.fill), contentAlignment = Alignment.Center) {
                    LuxeIcon(Icons.Check, 12.dp, c.onFill)
                }
            }
        }

        // Animated brushed-steel Ninja Luxe Café illustration unique to each model.
        NinjaMachineArt(
            model = model,
            selected = selected,
            phase = phase,
            leverPull = leverPull,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 2.dp),
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            H(stringResource(model.shortRes), 19.sp, color = if (selected) c.acc else c.ink, maxLines = 1)
            Txt(
                stringResource(tagRes),
                size = 13.sp,
                weight = FontWeight.Medium,
                color = if (selected) c.ink else c.soft,
                maxLines = 1,
                align = TextAlign.Center,
            )
        }
    }
}

/**
 * Bespoke brushed-steel silhouette of each Ninja Luxe Café tier:
 *  - ES501 Essential: sleeker compact footprint, warm espresso steam wisps
 *  - ES601 Premier: standard steel body + milk jug + icy-cyan Cold Brew accent pulse
 *  - ES701 Pro: flagship body + animated side-lever tamper + dedicated hot water spout + XL jug
 */
@Composable
private fun NinjaMachineArt(
    model: MachineModel,
    selected: Boolean,
    phase: State<Float>,
    leverPull: Float,
    modifier: Modifier,
) {
    val c = LocalLuxe.current
    Canvas(modifier) {
        val h = size.height.coerceAtLeast(60f)
        val cx = size.width / 2f
        val breath = .5f + .5f * sin(2f * PI.toFloat() * phase.value)

        // Subtle spotlight behind the selected machine.
        if (selected) {
            drawCircle(
                Brush.radialGradient(
                    listOf(c.acc.copy(alpha = .24f + .10f * breath), Color.Transparent),
                    Offset(cx, h * .55f),
                    h * .65f,
                ),
                h * .65f,
                Offset(cx, h * .55f),
            )
        }

        val bodyW = h * when (model) {
            MachineModel.ES301, MachineModel.ES351, MachineModel.ES352 -> .78f
            MachineModel.ES501 -> .84f
            MachineModel.ES601 -> .98f
            MachineModel.ES701 -> 1.04f
        }
        val bodyH = h * .76f
        val left = cx - bodyW / 2f
        val top = h * .18f
        val bottom = top + bodyH
        val steelBrush = Brush.horizontalGradient(
            0f to Color(0xFF474E56),
            .20f to Color(0xFFB5BDC5),
            .42f to Color(0xFF7B838B),
            .65f to Color(0xFFD7DDE3),
            .85f to Color(0xFF7F8790),
            1f to Color(0xFF454C54),
            startX = left,
            endX = left + bodyW,
        )

        // 1. Bean hopper on top left (smoked glass + bean silhouette).
        val hopW = bodyW * .34f
        val hopH = h * .17f
        val hopX = left + bodyW * .09f
        val hopY = top - hopH + 2f
        drawRoundRect(
            Brush.verticalGradient(listOf(Color(0xFF2B231D), Color(0xFF171310)), hopY, hopY + hopH),
            Offset(hopX, hopY), Size(hopW, hopH), CornerRadius(5f, 5f),
        )
        drawRoundRect(
            Color(0xFF8B939B).copy(alpha = .45f),
            Offset(hopX, hopY), Size(hopW, hopH), CornerRadius(5f, 5f), style = Stroke(1.3f),
        )
        // Hopper lid rim
        drawRoundRect(Color(0xFF1B1E22), Offset(hopX - 2f, hopY - 2f), Size(hopW + 4f, 4f), CornerRadius(2f, 2f))

        // 2. Main brushed-steel chassis
        drawRoundRect(steelBrush, Offset(left, top), Size(bodyW, bodyH), CornerRadius(8f, 8f))
        drawRoundRect(
            Color.White.copy(alpha = if (selected) .32f else .14f),
            Offset(left, top), Size(bodyW, bodyH), CornerRadius(8f, 8f), style = Stroke(1.3f),
        )

        // 3. Dark glass upper control fascia + glowing LCD + center dial
        val panelH = bodyH * .33f
        drawRoundRect(
            Color(0xFF111417),
            Offset(left + 4f, top + 4f), Size(bodyW - 8f, panelH), CornerRadius(5f, 5f),
        )
        // Glowing LCD pill (left side of fascia)
        val lcdColor = if (selected) c.acc else Color(0xFF6D7680)
        drawRoundRect(
            lcdColor.copy(alpha = if (selected) .85f else .45f),
            Offset(left + bodyW * .12f, top + panelH * .38f),
            Size(bodyW * .22f, panelH * .30f),
            CornerRadius(2.5f, 2.5f),
        )
        // Center chrome control dial
        val dialCenter = Offset(cx, top + 4f + panelH * .54f)
        val dialR = panelH * .30f
        drawCircle(Color(0xFF2A2F35), dialR, dialCenter)
        drawCircle(if (selected) c.acc else Color(0xFFB5BDC5), dialR, dialCenter, style = Stroke(2f))
        drawCircle(Color(0xFFE5EAF0), dialR * .35f, dialCenter)

        // Cold Brew icy-blue shimmer indicator on Premier & Pro
        if (model == MachineModel.ES601 || model == MachineModel.ES701) {
            val iceAlpha = if (selected) (.55f + .45f * breath) else .30f
            drawCircle(
                Color(0xFF6EC6FF).copy(alpha = iceAlpha),
                dialR * .28f,
                Offset(left + bodyW * .78f, top + 4f + panelH * .52f),
            )
        }

        // 4. Recessed brew bay + drip tray
        val bayTop = top + panelH + 6f
        val bayH = bodyH - panelH - 15f
        drawRoundRect(
            Color(0xFF16191D),
            Offset(left + 6f, bayTop), Size(bodyW - 12f, bayH), CornerRadius(4f, 4f),
        )
        // Portafilter group + handle sticking forward/left
        val grpX = cx - bodyW * .04f
        drawRoundRect(Color(0xFF343A40), Offset(grpX - bodyW * .12f, bayTop + 2f), Size(bodyW * .24f, bayH * .20f), CornerRadius(3f, 3f))
        drawLine(
            Color(0xFF23272B),
            Offset(grpX, bayTop + bayH * .14f),
            Offset(grpX - bodyW * .20f, bayTop + bayH * .28f),
            strokeWidth = 4f, cap = StrokeCap.Round,
        )

        // Espresso cup + animated rising steam wisps
        val cupW = bodyW * .20f
        val cupH = bayH * .32f
        val cupX = grpX - cupW / 2f
        val cupY = bayTop + bayH - cupH - 2f
        drawRoundRect(Color(0xFFE8E2D8), Offset(cupX, cupY), Size(cupW, cupH), CornerRadius(3f, 3f))
        drawRect(Color(0xFF5C3A21), Offset(cupX + 2f, cupY + 1.5f), Size(cupW - 4f, 3f))

        if (selected) {
            // Animated warm steam / crema pour line
            val steamShift = (phase.value * 8f) % 8f
            val steamAlpha = (.55f * (1f - steamShift / 8f)).coerceIn(0f, .6f)
            drawLine(
                c.acc.copy(alpha = steamAlpha),
                Offset(grpX, bayTop + bayH * .24f),
                Offset(grpX, cupY - 1f),
                strokeWidth = 2f, cap = StrokeCap.Round,
            )
            for (s in -1..1 step 2) {
                drawLine(
                    Color.White.copy(alpha = steamAlpha * .7f),
                    Offset(grpX + s * 5f, cupY - 3f - steamShift * .5f),
                    Offset(grpX + s * 6f, cupY - 10f - steamShift * .5f),
                    strokeWidth = 1.4f, cap = StrokeCap.Round,
                )
            }
        }

        // 5. Steam wand + Milk Jug (right side)
        val wandX = left + bodyW * .80f
        drawLine(
            Color(0xFFC8D0D8),
            Offset(wandX, bayTop + 4f),
            Offset(wandX + 2f, bayTop + bayH * .58f),
            strokeWidth = 2.4f, cap = StrokeCap.Round,
        )
        if (model != MachineModel.ES501) {
            val jugH = bayH * (if (model == MachineModel.ES701) .64f else .48f)
            val jugW = bodyW * (if (model == MachineModel.ES701) .23f else .19f)
            val jugX = left + bodyW * .71f
            val jugY = bayTop + bayH - jugH - 2f
            drawRoundRect(
                Brush.horizontalGradient(listOf(Color(0xFF8B949D), Color(0xFFE5EAEF), Color(0xFF6B737C)), jugX, jugX + jugW),
                Offset(jugX, jugY), Size(jugW, jugH), CornerRadius(3f, 3f),
            )
        }

        // 6. Pro ES701 Signature: Dedicated hot water spout + ANIMATED Integrated Side-Lever Tamper!
        if (model == MachineModel.ES701) {
            // Hot water indicator dot in bay
            drawCircle(
                Color(0xFFFF9248).copy(alpha = if (selected) .9f else .4f),
                2.5f,
                Offset(left + bodyW * .24f, bayTop + bayH * .15f),
            )
            // Integrated mechanical tamper lever on the left outer edge, pivoting smoothly on selection!
            val pivot = Offset(left + 1f, top + bodyH * .44f)
            val swing = -22f + 46f * leverPull + if (selected) 6f * sin(2f * PI.toFloat() * phase.value) else 0f
            rotate(degrees = swing, pivot = pivot) {
                drawLine(
                    Color(0xFFD5DCE3),
                    pivot,
                    Offset(pivot.x - bodyW * .16f, pivot.y + bodyH * .22f),
                    strokeWidth = 4.2f,
                    cap = StrokeCap.Round,
                )
                drawCircle(
                    if (selected) c.acc else Color(0xFF9EA6AE),
                    4.5f,
                    Offset(pivot.x - bodyW * .16f, pivot.y + bodyH * .22f),
                )
            }
        }

        // Stainless drip tray lip at bottom
        drawRoundRect(
            Color(0xFF22262B),
            Offset(left + 2f, bottom - 8f), Size(bodyW - 4f, 8f), CornerRadius(3f, 3f),
        )
        drawLine(
            Color.White.copy(alpha = .28f),
            Offset(left + 6f, bottom - 8f), Offset(left + bodyW - 6f, bottom - 8f),
            strokeWidth = 1.2f,
        )
    }
}

@Composable
private fun StepMic(granted: Boolean, onRequest: () -> Unit) {
    val c = LocalLuxe.current
    Row(
        Modifier.fillMaxSize().glass(24.dp).padding(24.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(92.dp).clip(CircleShape).background(if (granted) c.fill else c.chip)
                .border(1.5.dp, if (granted) c.fill else c.acc.copy(alpha = .5f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            LuxeIcon(if (granted) Icons.Check else Icons.Mic, 40.dp, if (granted) c.onFill else c.acc)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            H(stringResource(R.string.onb_mic_title), 24.sp)
            Txt(stringResource(R.string.onb_mic_body), size = 15.sp, color = c.soft, lineHeight = 21.sp)
            Spacer(Modifier.height(4.dp))
            if (granted) {
                Txt(stringResource(R.string.onb_mic_granted), size = 16.sp, weight = FontWeight.Bold, color = c.acc)
            } else {
                Ghost(stringResource(R.string.onb_mic_grant), height = 46.dp, icon = Icons.Mic, onClick = onRequest)
            }
        }
    }
}

@Composable
private fun StepAi(vm: LuxeViewModel, apiKey: String, hasKey: Boolean, onKey: (String) -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(14.dp)
    var qrUrl by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) {
        vm.startPuckServer()
        qrUrl = vm.keyQrUrl()
        onDispose { vm.stopPuckServer() }
    }
    Row(
        Modifier.fillMaxSize().glass(24.dp).padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier.width(164.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (qrUrl != null) {
                QrCode(qrUrl!!, 132.dp)
                Txt(stringResource(R.string.set_ai_qr_title), size = 13.sp, weight = FontWeight.SemiBold, color = c.acc)
            } else {
                Txt(stringResource(R.string.set_ai_qr_nowifi), size = 13.sp, color = c.mute)
            }
        }
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            H(stringResource(R.string.onb_ai_title), 22.sp)
            Txt(stringResource(R.string.onb_ai_body), size = 14.sp, color = c.soft, lineHeight = 19.sp)
            if (hasKey) {
                Txt(stringResource(R.string.set_ai_key_set), size = 15.sp, weight = FontWeight.Bold, color = c.acc)
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(shape)
                    .background(c.chip)
                    .border(1.dp, c.edge, shape)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (apiKey.isEmpty()) {
                    Txt(stringResource(R.string.onb_ai_placeholder), size = 14.sp, color = c.mute)
                }
                BasicTextField(
                    value = apiKey,
                    onValueChange = onKey,
                    singleLine = true,
                    textStyle = TextStyle(color = c.ink, fontSize = 14.sp, fontFamily = DmSans),
                    cursorBrush = SolidColor(c.acc),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** "Guide photos 1 of 2", then "Guide photos ready"; on failure, that they will be fetched later. */
@Composable
fun PhotoProgress(vm: LuxeViewModel, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    val st by vm.photos.status.collectAsState()
    if (st.total == 0) return
    val text = when {
        st.complete -> stringResource(R.string.photos_ready)
        st.running -> stringResource(R.string.photos_progress, st.done, st.total)
        else -> stringResource(R.string.photos_later)
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(64.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(c.track)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(st.done.toFloat() / st.total).clip(RoundedCornerShape(2.dp)).background(c.fill))
        }
        Txt(text, size = 14.sp, color = if (st.complete) c.acc else c.soft, maxLines = 1)
    }
}
