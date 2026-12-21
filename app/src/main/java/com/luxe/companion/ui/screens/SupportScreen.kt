package com.luxe.companion.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.Support
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.QrCode
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.components.steel
import com.luxe.companion.ui.theme.LocalLuxe
import kotlin.math.PI
import kotlin.math.sin

private data class CoffeeTier(
    val titleRes: Int,
    val subRes: Int,
    val coffeeFill: Float,
    val cremaFill: Float,
)

private val TIERS = listOf(
    CoffeeTier(R.string.support_tier_1_title, R.string.support_tier_1_sub, 0.36f, 0.14f),
    CoffeeTier(R.string.support_tier_2_title, R.string.support_tier_2_sub, 0.56f, 0.16f),
    CoffeeTier(R.string.support_tier_3_title, R.string.support_tier_3_sub, 0.72f, 0.18f),
)

/**
 * Compact circular Home button showing a gift box with a roasted coffee bean gently popping out of the lid.
 */
@Composable
fun GiftBeanButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    val label = stringResource(R.string.support_cta)
    val inf = rememberInfiniteTransition(label = "giftBean")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "giftPhase",
    )
    // Gentle pop during the first ~30% of each cycle, resting smoothly in between.
    val pop = if (phase < 0.32f) sin((phase / 0.32f) * PI).toFloat() else 0f

    Box(
        modifier
            .size(46.dp)
            .press(onClick = onClick)
            .glass(CircleShape)
            .border(1.dp, c.acc.copy(alpha = 0.38f + 0.25f * pop), CircleShape)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        GiftBeanGlyph(pop = pop, size = 24.dp)
    }
}

/** Gift box with an amber coffee bean emerging from a slightly lifted lid. */
@Composable
fun GiftBeanGlyph(pop: Float = 0.35f, size: Dp = 22.dp, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    val strokeCol = c.ink.copy(alpha = 0.88f)
    val beanFill = c.acc
    val creaseCol = c.onFill

    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = (w * 0.075f).coerceAtLeast(1.3f)

        // Subtle warm glow behind the popping bean.
        if (pop > 0.05f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(beanFill.copy(alpha = 0.38f * pop), Color.Transparent),
                    center = Offset(w * 0.54f, h * (0.28f - 0.08f * pop)),
                    radius = w * 0.36f,
                ),
                radius = w * 0.36f,
                center = Offset(w * 0.54f, h * (0.28f - 0.08f * pop)),
            )
        }

        // Coffee bean popping out above the box lid.
        val beanCx = w * 0.54f
        val beanCy = h * (0.31f - 0.10f * pop)
        val beanRx = w * 0.18f
        val beanRy = h * 0.145f
        rotate(degrees = -22f - 8f * pop, pivot = Offset(beanCx, beanCy)) {
            drawOval(
                color = beanFill,
                topLeft = Offset(beanCx - beanRx, beanCy - beanRy),
                size = Size(beanRx * 2f, beanRy * 2f),
            )
            // Classic S-shaped coffee bean center crease.
            val crease = Path().apply {
                moveTo(beanCx - beanRx * 0.65f, beanCy + beanRy * 0.08f)
                cubicTo(
                    beanCx - beanRx * 0.15f, beanCy - beanRy * 0.38f,
                    beanCx + beanRx * 0.15f, beanCy + beanRy * 0.38f,
                    beanCx + beanRx * 0.65f, beanCy - beanRy * 0.08f,
                )
            }
            drawPath(crease, creaseCol.copy(alpha = 0.82f), style = Stroke(sw * 0.85f, cap = StrokeCap.Round))
        }

        // Slightly tilted open gift lid.
        val lidTop = h * 0.43f
        val lidH = h * 0.15f
        rotate(degrees = -7f - 6f * pop, pivot = Offset(w * 0.22f, lidTop + lidH)) {
            drawRoundRect(
                color = strokeCol,
                topLeft = Offset(w * 0.14f, lidTop),
                size = Size(w * 0.72f, lidH),
                cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
                style = Stroke(sw, join = StrokeJoin.Round),
            )
        }

        // Gift box body.
        val boxTop = h * 0.56f
        val boxH = h * 0.34f
        drawRoundRect(
            color = strokeCol,
            topLeft = Offset(w * 0.20f, boxTop),
            size = Size(w * 0.60f, boxH),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            style = Stroke(sw, join = StrokeJoin.Round),
        )
        // Center vertical ribbon in crema amber.
        drawLine(
            color = beanFill,
            start = Offset(w * 0.50f, boxTop + sw * 0.5f),
            end = Offset(w * 0.50f, boxTop + boxH - sw * 0.5f),
            strokeWidth = sw * 1.15f,
            cap = StrokeCap.Butt,
        )
    }
}

/**
 * Standalone "Buy me a bag of coffee" screen (Proposal A — The Countertop Pour):
 * brushed-steel espresso porthole with animated pour & steam, reactive to playful tier cards,
 * live personal stats from the user's local database, and a smooth flip to a dock QR code.
 */
@Composable
fun SupportScreen(vm: LuxeViewModel, onBack: () -> Unit, startQr: Boolean = false) {
    val c = LocalLuxe.current
    val ctx = LocalContext.current
    val shots by vm.shots.collectAsState()
    val beans by vm.beans.collectAsState()
    var tierIdx by rememberSaveable { mutableIntStateOf(1) }
    var showQr by rememberSaveable { mutableStateOf(startQr) }
    val tier = TIERS[tierIdx.coerceIn(TIERS.indices)]

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Header: compact back button + reflective eyebrow.
        Row(
            Modifier.fillMaxWidth().height(42.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BackButton(onBack)
            Lab(stringResource(R.string.support_eyebrow), color = c.acc, maxLines = 1)
        }

        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            /* ----- Left stage: steel porthole (animated espresso pour) / dock QR + personal reflection stats ----- */
            Column(
                Modifier
                    .width(268.dp)
                    .fillMaxHeight()
                    .glass(24.dp)
                    .drawBehind {
                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(c.acc.copy(alpha = 0.24f), Color.Transparent),
                                center = Offset(size.width / 2f, size.height * 0.88f),
                                radius = size.width * 0.62f,
                            ),
                            topLeft = Offset(-size.width * 0.1f, size.height * 0.45f),
                            size = Size(size.width * 1.2f, size.height * 0.7f),
                        )
                    }
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    AnimatedContent(
                        targetState = showQr,
                        transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(160)) },
                        label = "supportStage",
                    ) { qr ->
                        if (qr) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                QrCode(Support.URL, 140.dp)
                                Txt(
                                    stringResource(R.string.support_qr_hint),
                                    size = 12.sp,
                                    color = c.mute,
                                    align = TextAlign.Center,
                                    maxLines = 2,
                                )
                            }
                        } else {
                            EspressoPorthole(
                                coffeeTarget = tier.coffeeFill,
                                cremaTarget = tier.cremaFill,
                                modifier = Modifier.size(164.dp),
                            )
                        }
                    }
                }

                // Personal reflection stats strip drawn from local DB (falls back to honest zero-ads / offline pills).
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val shotCount = shots.size
                    val beanCount = beans.size
                    StatPill(
                        value = if (shotCount > 0) pluralStringResource(R.plurals.support_stat_shots, shotCount, shotCount)
                        else stringResource(R.string.support_stat_zero_ads),
                        caption = stringResource(if (shotCount > 0) R.string.support_stat_shots_sub else R.string.support_stat_forever),
                        modifier = Modifier.weight(1f),
                    )
                    StatPill(
                        value = if (beanCount > 0) pluralStringResource(R.plurals.support_stat_bags, beanCount, beanCount)
                        else stringResource(R.string.support_stat_offline),
                        caption = stringResource(if (beanCount > 0) R.string.support_stat_bags_sub else R.string.support_stat_offline_sub),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            /* ----- Right stage: reflective story, playful cup tiers, liquid-metal CTA + dock QR toggle ----- */
            Column(
                Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    H(
                        stringResource(R.string.support_headline),
                        size = 26.sp,
                        maxLines = 2,
                        minSize = 20.sp,
                    )
                    Txt(
                        stringResource(R.string.support_story),
                        size = 14.sp,
                        color = c.soft,
                        lineHeight = 20.sp,
                        maxLines = 4,
                        minSize = 12.sp,
                    )
                }

                // Interactive visual tier selector (changes cup fill & steam in the porthole).
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TIERS.forEachIndexed { idx, item ->
                        val selected = idx == tierIdx
                        val shape = RoundedCornerShape(16.dp)
                        Column(
                            Modifier
                                .weight(1f)
                                .press { tierIdx = idx; if (showQr) showQr = false }
                                .clip(shape)
                                .background(
                                    if (selected) Brush.linearGradient(
                                        listOf(c.acc.copy(alpha = 0.22f), c.acc.copy(alpha = 0.06f)),
                                    ) else Brush.linearGradient(listOf(c.chip, c.chip)),
                                )
                                .border(1.dp, if (selected) c.acc else c.glassBd, shape)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Txt(
                                stringResource(item.titleRes),
                                size = 14.sp,
                                weight = FontWeight.Bold,
                                color = if (selected) c.acc else c.ink,
                                maxLines = 1,
                                minSize = 11.sp,
                            )
                            Txt(
                                stringResource(item.subRes),
                                size = 12.sp,
                                color = c.mute,
                                maxLines = 1,
                                minSize = 10.sp,
                            )
                        }
                    }
                }

                // Bottom actions: liquid-metal ring CTA + dock QR toggle.
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Cta(
                        stringResource(R.string.support_cta),
                        Modifier.weight(1f),
                        height = 52.dp,
                    ) { Support.openInBrowser(ctx) }
                    Ghost(
                        stringResource(if (showQr) R.string.support_show_cup else R.string.support_qr_dock),
                        height = 52.dp,
                        icon = if (showQr) Icons.Espresso else Icons.Wifi,
                    ) { showQr = !showQr }
                }
            }
        }
    }
}

@Composable
private fun StatPill(value: String, caption: String, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier
            .clip(shape)
            .background(c.chip)
            .border(1.dp, c.line, shape)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Txt(value, size = 14.sp, weight = FontWeight.Bold, color = c.ink, maxLines = 1, minSize = 11.sp)
        Txt(caption, size = 11.sp, color = c.mute, maxLines = 1, minSize = 9.sp)
    }
}

/**
 * Brushed stainless-steel circular porthole housing a live espresso pour, rising crema wisps,
 * and a glass cup whose level smoothly reacts to the chosen tier.
 */
@Composable
private fun EspressoPorthole(coffeeTarget: Float, cremaTarget: Float, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    val coffeeFill by animateFloatAsState(coffeeTarget, tween(480, easing = FastOutSlowInEasing), label = "coffeeFill")
    val cremaFill by animateFloatAsState(cremaTarget, tween(480, easing = FastOutSlowInEasing), label = "cremaFill")
    val inf = rememberInfiniteTransition(label = "pourAnim")
    val steamPhase by inf.animateFloat(
        0f, 1f, infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart), label = "steam",
    )
    val streamPulse by inf.animateFloat(
        0.78f, 1.12f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "stream",
    )

    Box(modifier.steel().padding(6.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(c.faceA, c.faceB))),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val cx = w / 2f

                // Cup geometry centered near bottom of porthole.
                val cupW = w * 0.46f
                val cupH = h * 0.44f
                val cupLeft = cx - cupW / 2f
                val cupTop = h * 0.44f
                val cupBottom = cupTop + cupH

                // Rising curved crema aroma wisps above the cup.
                val wispOffsets = listOf(-0.15f, 0.01f, 0.15f)
                wispOffsets.forEachIndexed { i, dx ->
                    val p = (steamPhase + i * 0.33f) % 1f
                    val alpha = sin(p * PI).toFloat() * 0.48f
                    val wx = cx + w * dx
                    val wy = cupTop - h * 0.03f - p * h * 0.22f
                    val wisp = Path().apply {
                        moveTo(wx, wy + h * 0.12f)
                        cubicTo(
                            wx - w * 0.035f, wy + h * 0.08f,
                            wx + w * 0.045f, wy + h * 0.04f,
                            wx + w * 0.01f, wy,
                        )
                    }
                    drawPath(
                        wisp,
                        color = c.acc.copy(alpha = alpha),
                        style = Stroke(w * 0.018f, cap = StrokeCap.Round),
                    )
                }

                // Liquid fill inside cup (coffee + rich crema cap).
                val totalFrac = (coffeeFill + cremaFill).coerceIn(0.1f, 0.94f)
                val fillTop = cupBottom - cupH * totalFrac
                val cremaH = cupH * cremaFill

                // Espresso pour stream from top into crema surface.
                val streamW = w * 0.026f * streamPulse
                drawLine(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF5A2F12), Color(0xFFC57E2D), Color(0xFFF0C27B)),
                        startY = 0f,
                        endY = fillTop + cremaH * 0.35f,
                    ),
                    start = Offset(cx, 0f),
                    end = Offset(cx, fillTop + cremaH * 0.35f),
                    strokeWidth = streamW,
                    cap = StrokeCap.Round,
                )

                // Cup vessel shape; clip liquid flush to its walls and curved bottom.
                val cupPath = Path().apply {
                    moveTo(cupLeft, cupTop)
                    lineTo(cupLeft, cupBottom - cupW * 0.28f)
                    quadraticTo(cupLeft, cupBottom, cupLeft + cupW * 0.28f, cupBottom)
                    lineTo(cupLeft + cupW * 0.72f, cupBottom)
                    quadraticTo(cupLeft + cupW, cupBottom, cupLeft + cupW, cupBottom - cupW * 0.28f)
                    lineTo(cupLeft + cupW, cupTop)
                    close()
                }
                drawPath(cupPath, c.track.copy(alpha = 0.50f))
                val coffeeTop = fillTop + cremaH
                clipPath(cupPath) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFF7B431A), Color(0xFF47230D), Color(0xFF241106)),
                            startY = coffeeTop,
                            endY = cupBottom,
                        ),
                        topLeft = Offset(cupLeft, coffeeTop - 1f),
                        size = Size(cupW, (cupBottom - coffeeTop + 2f).coerceAtLeast(0f)),
                    )
                    drawRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFFF2C885), Color(0xFFC47A2A)),
                            startY = fillTop,
                            endY = coffeeTop,
                        ),
                        topLeft = Offset(cupLeft, fillTop),
                        size = Size(cupW, cremaH + 1f),
                    )
                }

                // Cup glass rim outline (open top).
                val rimPath = Path().apply {
                    moveTo(cupLeft, cupTop)
                    lineTo(cupLeft, cupBottom - cupW * 0.28f)
                    quadraticTo(cupLeft, cupBottom, cupLeft + cupW * 0.28f, cupBottom)
                    lineTo(cupLeft + cupW * 0.72f, cupBottom)
                    quadraticTo(cupLeft + cupW, cupBottom, cupLeft + cupW, cupBottom - cupW * 0.28f)
                    lineTo(cupLeft + cupW, cupTop)
                }
                drawPath(rimPath, c.edge, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/**
 * Gentle, permanently dismissible milestone nudge shown on the Coach Verdict once the user has
 * pulled 3+ balanced shots with Luxe.
 */
@Composable
fun SupportMilestonePill(balancedCount: Int, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(c.acc.copy(alpha = 0.16f), c.acc.copy(alpha = 0.05f))))
            .border(1.dp, c.acc.copy(alpha = 0.42f), shape)
            .press(onClick = onOpen)
            .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GiftBeanGlyph(pop = 0.75f, size = 22.dp)
        Txt(
            stringResource(R.string.support_milestone, balancedCount),
            Modifier.weight(1f),
            size = 13.sp,
            color = c.ink,
            lineHeight = 17.sp,
            maxLines = 2,
            minSize = 11.sp,
        )
        Txt(
            stringResource(R.string.support_milestone_open),
            size = 13.sp,
            weight = FontWeight.Bold,
            color = c.acc,
            maxLines = 1,
        )
        Box(
            Modifier
                .size(28.dp)
                .press(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Txt("×", size = 16.sp, weight = FontWeight.Bold, color = c.mute)
        }
    }
}
