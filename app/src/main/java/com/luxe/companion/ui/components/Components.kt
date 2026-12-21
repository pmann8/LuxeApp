package com.luxe.companion.ui.components

import kotlinx.coroutines.launch
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.drawscope.clipPath
import kotlinx.coroutines.delay
import androidx.compose.runtime.rememberCoroutineScope
import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.luxe.companion.R
import com.luxe.companion.ui.theme.DmSans
import com.luxe.companion.ui.theme.Jakarta
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LuxeColors

/* ---------- Text ---------- */

@Composable
fun Txt(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 14.sp,
    color: Color = LocalLuxe.current.ink,
    weight: FontWeight = FontWeight.Normal,
    lineHeight: TextUnit = TextUnit.Unspecified,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = Int.MAX_VALUE,
    minSize: TextUnit = TextUnit.Unspecified,
    shadow: Shadow? = null,
) = Txt(AnnotatedString(text), modifier, size, color, weight, lineHeight, align, maxLines, minSize, shadow)

@Composable
fun Txt(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    size: TextUnit = 14.sp,
    color: Color = LocalLuxe.current.ink,
    weight: FontWeight = FontWeight.Normal,
    lineHeight: TextUnit = TextUnit.Unspecified,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = Int.MAX_VALUE,
    minSize: TextUnit = TextUnit.Unspecified,
    /** Text laid over a photo or a clip. */
    shadow: Shadow? = null,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontSize = size,
            fontFamily = DmSans,
            fontWeight = weight,
            lineHeight = lineHeight,
            textAlign = align,
            shadow = shadow,
        ),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        autoSize = shrinkTo(minSize, size),
    )
}

/**
 * [minSize] set: the text shrinks in half-sp steps, down to it, until it fits its lines instead of being cut
 * (labels of actions and names that can be long).
 */
private fun shrinkTo(minSize: TextUnit, size: TextUnit): TextAutoSize? =
    if (minSize == TextUnit.Unspecified || minSize.value >= size.value) null
    else TextAutoSize.StepBased(minFontSize = minSize, maxFontSize = size, stepSize = 0.5.sp)

/** Heading: Plus Jakarta Sans Bold, tight tracking (.h in luxe.css). */
@Composable
fun H(
    text: String,
    size: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = LocalLuxe.current.ink,
    tabular: Boolean = false,
    letterSpacing: TextUnit = (-0.025).em,
    maxLines: Int = 2,
    minSize: TextUnit = TextUnit.Unspecified,
    shadow: Shadow? = null,
    align: TextAlign = TextAlign.Unspecified,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            shadow = shadow,
            color = color,
            textAlign = align,
            fontSize = size,
            fontFamily = Jakarta,
            fontWeight = FontWeight.Bold,
            letterSpacing = letterSpacing,
            lineHeight = 1.1.em,
            fontFeatureSettings = if (tabular) "tnum" else null,
        ),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        autoSize = shrinkTo(minSize, size),
    )
}

/** Eyebrow: small uppercase label (.t-eye, 12 px bold, .12em). */
@Composable
fun Lab(text: String, modifier: Modifier = Modifier, color: Color = LocalLuxe.current.mute, maxLines: Int = 1) {
    BasicText(
        text = text.uppercase(),
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontSize = 12.sp,
            fontFamily = DmSans,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.12.em,
        ),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/* ---------- Touch ---------- */

/** Click without ripple; a small scale-down while pressed, applied in the draw phase only. */
@Composable
fun Modifier.press(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    return this
        .graphicsLayer {
            val s = if (pressed) .96f else 1f
            scaleX = s
            scaleY = s
        }
        .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick)
}

/* ---------- Glass ---------- */

/**
 * Frosted card without real-time blur (too slow on the Snapdragon 625):
 * a translucent diagonal gradient plus a hairline border.
 */
@Composable
fun Modifier.glass(shape: Shape): Modifier {
    val c = LocalLuxe.current
    // Lit from above (proposal A): the rim is brightest along the top edge and fades towards the bottom.
    val rim = remember(c) {
        Brush.verticalGradient(
            listOf(c.glassBd.copy(alpha = (c.glassBd.alpha * 1.6f).coerceAtMost(1f)), c.glassBd.copy(alpha = c.glassBd.alpha * .55f)),
        )
    }
    return this
        .clip(shape)
        .background(remember(c) { glassFill(c) })
        .border(1.dp, rim, shape)
}

/** linear-gradient(160deg, glassA, glassB): mostly top to bottom, leaning right. */
private fun glassFill(c: LuxeColors) = object : ShaderBrush() {
    override fun createShader(size: Size) = LinearGradientShader(
        from = Offset(size.width * .32f, 0f),
        to = Offset(size.width * .68f, size.height),
        colors = listOf(c.glassA, c.glassB),
    )
}

@Composable
fun Modifier.glass(radius: Dp): Modifier = glass(RoundedCornerShape(radius))

/* ---------- Brushed steel ---------- */

private val SteelStops = listOf(
    Color(0xFFF6F7F8), Color(0xFF8B9197), Color(0xFFECEEF0), Color(0xFF6C7278),
    Color(0xFFE2E5E8), Color(0xFF9299A0), Color(0xFFF6F7F8),
)

/** Brushed-steel disc filling the draw area, with a cheap gradient drop shadow. */
fun DrawScope.steelDisc(shadow: Color, shadowDrop: Float = .09f) {
    val r = size.minDimension / 2f
    val sc = center + Offset(0f, r * shadowDrop)
    val sr = r * 1.28f
    drawCircle(
        Brush.radialGradient(0f to shadow, .74f to shadow, 1f to Color.Transparent, center = sc, radius = sr),
        radius = sr,
        center = sc,
    )
    // CSS conic-gradient(from 200deg) starts 200 deg clockwise from 12 o'clock; Compose sweeps from 3 o'clock.
    rotate(110f) { drawCircle(Brush.sweepGradient(SteelStops, center), r) }
    drawCircle(Color.White.copy(alpha = .55f), r - 0.5.dp.toPx(), style = Stroke(1.dp.toPx()))
}

@Composable
fun Modifier.steel(shadowDrop: Float = .09f): Modifier {
    val sh = LocalLuxe.current.steelSh
    return this.drawBehind { steelDisc(sh, shadowDrop) }
}

/** Dark knob centre (.core). Always dark with an amber glyph, in both themes. */
fun Modifier.core(): Modifier = this
    .clip(CircleShape)
    .drawBehind {
        val r = size.minDimension / 2f
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0xFF34393E), Color(0xFF121416)),
                center = Offset(size.width * .35f, size.height * .30f),
                radius = r * 1.5f,
            ),
        )
        drawCircle(Color.White.copy(alpha = .12f), r - 0.5.dp.toPx(), style = Stroke(1.dp.toPx()))
    }

/** Recessed dial face (.face). */
fun DrawScope.face(c: LuxeColors, radius: Float) {
    val fc = Offset(center.x, center.y - radius + radius * 2f * .28f)
    drawCircle(
        Brush.radialGradient(0f to c.faceA, c.faceStop to c.faceB, 1f to c.faceB, center = fc, radius = radius * 1.75f),
        radius = radius,
    )
    // Inset shadow hint along the top edge.
    drawCircle(
        (if (c.isLight) Color(0xFF283440) else Color.Black).copy(alpha = if (c.isLight) .10f else .45f),
        radius - 1.dp.toPx(),
        style = Stroke(2.dp.toPx()),
    )
}

/* ---------- Background ---------- */

/** radial-gradient(120% 150% at 72% -25%, ...) from .root. */
fun Modifier.luxeBackground(c: LuxeColors): Modifier = this.drawBehind {
    val centre = Offset(size.width * .72f, -size.height * .25f)
    val rx = size.width * 1.2f
    val ry = size.height * 1.5f
    drawRect(c.bg2)
    withTransform({ scale(rx / ry, 1f, centre) }) {
        drawRect(
            Brush.radialGradient(0f to c.bg0, c.bg1Stop to c.bg1, 1f to c.bg2, center = centre, radius = ry),
            topLeft = Offset(-size.width * 3f, -size.height),
            size = Size(size.width * 7f, size.height * 3f),
        )
    }
}

/* ---------- Buttons (proposal A "Vetrina") ---------- */

/**
 * Filter chip (.a-chip): 44 dp pill, an icon in a 32 dp circle, a 15 sp label.
 * Selected = inverted with the icon circle in amber. [badge] replaces the icon with a figure (a count).
 */
@Composable
fun Pill(
    label: String,
    on: Boolean,
    icon: IconSpec? = null,
    badge: String? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(22.dp)
    val bg by animateColorAsState(if (on) c.inv else c.inv.copy(alpha = 0f), tween(220), label = "pillBg")
    val fg by animateColorAsState(if (on) c.onInv else c.soft, tween(220), label = "pillFg")
    val dot by animateColorAsState(if (on) c.fill else c.chip, tween(220), label = "pillDot")
    val glyph by animateColorAsState(if (on) c.onFill else c.mute, tween(220), label = "pillGlyph")
    val hasLead = icon != null || badge != null
    Row(
        modifier
            .press(onClick = onClick)
            .height(44.dp)
            .then(if (on) Modifier.clip(shape).background(bg) else Modifier.glass(shape))
            .padding(start = if (hasLead) 5.dp else 18.dp, end = if (hasLead) 14.dp else 18.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hasLead) {
            Box(Modifier.size(32.dp).clip(CircleShape).background(dot), contentAlignment = Alignment.Center) {
                if (icon != null) LuxeIcon(icon, 18.dp, glyph)
                else H(badge!!, 14.sp, color = glyph, tabular = true, maxLines = 1)
            }
        }
        Txt(label, size = 15.sp, weight = FontWeight.SemiBold, color = fg, maxLines = 1, minSize = 13.sp)
    }
}

/**
 * Round primary action (Community pager, the shelf): the same liquid-metal ring as [Cta] on a circle,
 * a dark core and the glyph in ink (owner, 2026-12-12: "same style of the main CTA").
 */
@Composable
fun CtaKnob(
    size: Dp = 44.dp,
    icon: IconSpec = Icons.Arrow,
    style: CtaStyle = LocalCtaStyle.current,
    /** false keeps the metal still (the shelf: nothing moves there but the drift). */
    turning: Boolean = true,
) {
    val c = LocalLuxe.current
    MetalRing(size, Modifier, style, turning) {
        LuxeIcon(icon, size * (18f / 44f), if (style == CtaStyle.Turned) Color(0xFF202428) else c.ink)
    }
}

/** Any round control in the primary action's material (taste knobs, grind targets): metal rim, dark core. */
@Composable
fun MetalRing(
    size: Dp,
    modifier: Modifier = Modifier,
    style: CtaStyle = LocalCtaStyle.current,
    turning: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val c = LocalLuxe.current
    val spin = rememberCtaSpin(style, turning)
    Box(modifier.size(size).metal(style, spin, c), contentAlignment = Alignment.Center, content = content)
}

/**
 * The two steel looks of the primary action (owner, 2026-12-11, canvas 7xB5BBAqsMS6kUMbn3GNvP): one material
 * only, no amber fill, no knob, no arrow. [Ring] "Anello liquido" is in use: a dark core with a liquid-metal
 * rim whose reflection circles it every 5 s, with a warm flash. [Turned] "Acciaio tornito" is kept aside
 * (the owner likes it): the face of the machine's turned knobs, reflections turning every 14 s.
 */
enum class CtaStyle { Ring, Turned }

/** How long a primary action stays still before its metal starts turning. */
const val CTA_STILL_MS = 8000L

val LocalCtaStyle = androidx.compose.runtime.staticCompositionLocalOf { CtaStyle.Ring }

private val RING_STOPS = arrayOf(
    0f to Color(0xFF7D858C), .07f to Color.White, .18f to Color(0xFF30353A), .32f to Color(0xFFD4D8DC),
    .42f to Color(0xFFF3CF98), .56f to Color(0xFF555C63), .70f to Color.White, .84f to Color(0xFF8B9299),
    1f to Color(0xFF7D858C),
)
private val TURNED_STOPS = arrayOf(
    0f to Color(0xFFE9ECEF), .11f to Color(0xFF99A1A8), .24f to Color(0xFFF8F9FA), .37f to Color(0xFFA9B0B7),
    .50f to Color(0xFFE2E5E8), .62f to Color(0xFF8D959C), .75f to Color(0xFFF4F5F6), .88f to Color(0xFFA4ABB2),
    1f to Color(0xFFE9ECEF),
)

/** The metal's angle: still for [CTA_STILL_MS], then a turn every 5 s (Ring) or 14 s (Turned). */
@Composable
private fun rememberCtaSpin(style: CtaStyle, enabled: Boolean): androidx.compose.animation.core.Animatable<Float, androidx.compose.animation.core.AnimationVector1D> {
    val spin = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(style, enabled) {
        if (!enabled) return@LaunchedEffect
        delay(CTA_STILL_MS)
        while (true) {
            spin.animateTo(360f, tween(if (style == CtaStyle.Ring) 5000 else 14000, easing = androidx.compose.animation.core.LinearEasing))
            spin.snapTo(0f)
        }
    }
    return spin
}

/** The primary action's material on any pill or circle: halo, turning metal, dark core (Ring). */
private fun Modifier.metal(
    style: CtaStyle,
    spin: androidx.compose.animation.core.Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    c: LuxeColors,
): Modifier = this.drawBehind {
                    val r = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
                    val pill = androidx.compose.ui.graphics.Path().apply {
                        addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, r))
                    }
                    if (style == CtaStyle.Ring) {
                        // A soft silver halo instead of a real-time blur (too costly on the Snapdragon 625).
                        for (k in 3 downTo 1) {
                            val g = k * 3.dp.toPx()
                            drawRoundRect(
                                (if (c.isLight) Color(0xFF283440) else Color(0xFFDCE1E6)).copy(alpha = if (c.isLight) .05f else .045f),
                                Offset(-g, -g), Size(size.width + 2 * g, size.height + 2 * g),
                                androidx.compose.ui.geometry.CornerRadius(r.x + g),
                            )
                        }
                    } else {
                        drawRoundRect(Color.Black.copy(alpha = .28f), Offset(0f, 4.dp.toPx()), size, r)
                    }
                    // The metal: a sweep gradient turning inside the pill.
                    clipPath(pill) {
                        rotate(spin.value) {
                            val d = maxOf(size.width, size.height) * 1.2f
                            drawRect(
                                Brush.sweepGradient(*(if (style == CtaStyle.Ring) RING_STOPS else TURNED_STOPS), center = center),
                                Offset(center.x - d / 2, center.y - d / 2), Size(d, d),
                            )
                        }
                        if (style == CtaStyle.Turned) {
                            drawRect(Brush.radialGradient(
                                listOf(Color.White.copy(alpha = .5f), Color.Transparent),
                                center = Offset(center.x, 0f), radius = size.width * .55f,
                            ))
                            drawRect(Brush.verticalGradient(.6f to Color.Transparent, 1f to Color.Black.copy(alpha = .14f)))
                            drawRoundRect(Color.White.copy(alpha = .45f), cornerRadius = r, style = Stroke(1.dp.toPx()))
                        }
                    }
                    if (style == CtaStyle.Ring) {
                        // The dark (or pale) core, leaving a 2 dp rim of metal.
                        val w = 2.dp.toPx()
                        drawRoundRect(
                            Brush.verticalGradient(
                                if (c.isLight) listOf(Color(0xFFFBFBFC), Color(0xFFECEEF0)) else listOf(Color(0xFF1C2024), Color(0xFF121417)),
                            ),
                            Offset(w, w), Size(size.width - 2 * w, size.height - 2 * w),
                            androidx.compose.ui.geometry.CornerRadius(r.x - w),
                        )
                    }
                }

/**
 * Primary action: one per screen, bottom right, the label centred. [enabled] = false greys it out
 * (say why next to it with [DimReason]). [trailing] is accepted for old call sites and not drawn.
 */
@Composable
fun Cta(
    label: String,
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
    fontSize: TextUnit = 16.sp,
    @Suppress("UNUSED_PARAMETER") trailing: IconSpec? = Icons.Arrow,
    enabled: Boolean = true,
    style: CtaStyle = LocalCtaStyle.current,
    onClick: () -> Unit,
) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(height / 2)
    val spin = rememberCtaSpin(style, enabled)
    val turned = enabled && style == CtaStyle.Turned
    Box(
        modifier
            .press(enabled, onClick)
            .height(height)
            .then(
                if (!enabled) Modifier.clip(shape).background(c.hover).border(1.dp, c.line, shape)
                else Modifier.metal(style, spin, c),
            )
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Txt(
            label, Modifier.fillMaxWidth(), size = fontSize, weight = FontWeight.ExtraBold,
            color = when {
                !enabled -> c.mute
                turned -> Color(0xFF202428)
                else -> c.ink
            },
            maxLines = 1, align = TextAlign.Center, minSize = 13.sp,
            shadow = if (turned) Shadow(Color.White.copy(alpha = .75f), Offset(0f, 1.5f), 0f) else null,
        )
    }
}

/**
 * The step guides' bottom row (brew guide, recipes): "← Indietro" as a quiet grey link, then the main action
 * filling the rest of the row. Without a way back the action takes the whole row, so it never floats
 * (owner, 2026-12-12).
 */
@Composable
fun BackNext(next: String, onBack: (() -> Unit)?, onNext: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    Row(
        modifier.fillMaxWidth().height(52.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Row(
                Modifier.press(onClick = onBack).height(44.dp).padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LuxeIcon(Icons.Back, 16.dp, c.mute)
                Txt(
                    androidx.compose.ui.res.stringResource(com.luxe.companion.R.string.brew_back),
                    size = 15.sp, weight = FontWeight.SemiBold, color = c.mute, maxLines = 1,
                )
            }
        }
        Cta(next, Modifier.weight(1f), height = 52.dp, onClick = onNext)
    }
}

/** Why an action is not available yet ("dopo lo shot"), next to the dimmed action. */
@Composable
fun DimReason(text: String, modifier: Modifier = Modifier) =
    Txt(text, modifier, size = 14.sp, color = LocalLuxe.current.mute, weight = FontWeight.Medium)

/** Glass secondary action (.a-sec): 52 dp, 15 sp. */
@Composable
fun Ghost(
    label: String,
    modifier: Modifier = Modifier,
    height: Dp = 52.dp,
    enabled: Boolean = true,
    icon: IconSpec? = null,
    onClick: () -> Unit,
) {
    val c = LocalLuxe.current
    Row(
        modifier
            .press(enabled, onClick)
            .height(height)
            .glass(height / 2)
            .graphicsLayer { alpha = if (enabled) 1f else .45f }
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) LuxeIcon(icon, 18.dp, c.soft)
        Txt(label, size = 15.sp, weight = FontWeight.SemiBold, color = c.ink, maxLines = 1, minSize = 13.sp)
    }
}

/** Quiet text action (.a-link): amber, with an arrow. */
@Composable
fun LinkAction(label: String, modifier: Modifier = Modifier, arrow: Boolean = true, onClick: () -> Unit) {
    val c = LocalLuxe.current
    Row(
        modifier.press(onClick = onClick).height(44.dp).padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(label, size = 15.sp, weight = FontWeight.SemiBold, color = c.acc, maxLines = 1)
        if (arrow) LuxeIcon(Icons.Arrow, 16.dp, c.acc)
    }
}

/** Inverted solid button (.invb). */
@Composable
fun InvButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalLuxe.current
    Box(
        modifier
            .press(onClick = onClick)
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(c.inv),
        contentAlignment = Alignment.Center,
    ) {
        Txt(label, size = 15.sp, weight = FontWeight.Bold, color = c.onInv)
    }
}

/** Round glass stepper button (.rb.glass). */
@Composable
fun RoundButton(symbol: String, description: String, repeat: Boolean = false, size: Dp = 44.dp, onClick: () -> Unit) {
    val latest by rememberUpdatedState(onClick)
    val scope = rememberCoroutineScope()
    // With [repeat], holding the button keeps stepping, faster and faster (long date ranges).
    val touch = if (!repeat) Modifier.press(onClick = onClick) else Modifier.pointerInput(Unit) {
        detectTapGestures(onPress = {
            latest()
            val job = scope.launch {
                delay(400)
                var gap = 140L
                while (true) {
                    latest()
                    delay(gap)
                    gap = (gap * 85 / 100).coerceAtLeast(35L)
                }
            }
            tryAwaitRelease()
            job.cancel()
        })
    }
    Box(
        Modifier
            .then(touch)
            .size(size)
            .glass(CircleShape)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Txt(symbol, size = 22.sp * (size / 44.dp), lineHeight = 22.sp * (size / 44.dp))
    }
}

/** Label / value line with a hairline underneath (.row). */
@Composable
fun InfoRow(label: String, last: Boolean = false, onClick: (() -> Unit)? = null, value: @Composable RowScope.() -> Unit) {
    val c = LocalLuxe.current
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.press(onClick = onClick) else Modifier)
            .drawBehind {
                if (!last) drawLine(c.line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            }
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(label, Modifier.weight(1f), size = 14.sp, color = c.mute, maxLines = 1)
        value()
    }
}

@Composable
fun Strong(text: String, color: Color = LocalLuxe.current.ink) =
    Txt(text, size = 15.sp, weight = FontWeight.Bold, color = color, maxLines = 1)

/* ---------- Icons (paths copied from the design SVGs, 24 unit grid) ---------- */

class IconSpec(val paths: List<String>, val filled: Boolean = false, val stroke: Float = 1.6f, val bean: Boolean = false)

object Icons {
    val Cup = IconSpec(listOf("M5 8h11v5a5 5 0 0 1-5 5h-1a5 5 0 0 1-5-5z", "M16 9h1.5a2.5 2.5 0 0 1 0 5H16", "M4 21h13"))
    val Bean = IconSpec(listOf("M9 6c3 3 0 8 5 12"), bean = true)
    val Log = IconSpec(listOf("M8 6h12M8 12h12M8 18h12", "M4 6h.01M4 12h.01M4 18h.01"))
    val Drop = IconSpec(listOf("M12 3s6 6.5 6 11a6 6 0 0 1-12 0c0-4.5 6-11 6-11z"))
    val Play = IconSpec(listOf("M8 5.5v13l11-6.5z"), filled = true)
    val Arrow = IconSpec(listOf("M5 12h14M13 6l6 6-6 6"), stroke = 2.4f)
    val Back = IconSpec(listOf("M19 12H5M11 6l-6 6 6 6"), stroke = 2.2f)
    // Chip icons from the proposal A boards (stroke 2 at 18 dp).
    val Espresso = IconSpec(listOf("M4 8h13v5a6 6 0 0 1-6 6h-1a6 6 0 0 1-6-6z", "M17 10h1.5a2.5 2.5 0 0 1 0 5H17"), stroke = 2f)
    val Filter = IconSpec(listOf("M5 5h14l-5 7v6l-4 2v-8z"), stroke = 2f)
    val Milk = IconSpec(listOf("M7 3h10l-1.5 18h-7z", "M8 9h8"), stroke = 2f)
    val Cold = IconSpec(listOf("M12 3v18M4.2 7.5l15.6 9M4.2 16.5l15.6-9"), stroke = 2f)
    val Book = IconSpec(listOf("M5 4h10a3 3 0 0 1 3 3v13H8a3 3 0 0 1-3-3z", "M5 17a3 3 0 0 1 3-3h10"), stroke = 2f)
    val People = IconSpec(listOf("M9 11a3 3 0 1 0 0-6 3 3 0 0 0 0 6z", "M3 20a6 6 0 0 1 12 0", "M16 5.5a3 3 0 0 1 0 5.5", "M18 14.5a5 5 0 0 1 3 4.5"), stroke = 2f)
    val Chart = IconSpec(listOf("M3 17l5-5 4 3 8-8", "M15 7h5v5"), stroke = 2f)
    val BeanSmall = IconSpec(listOf("M9 6c3 3 0 8 5 12"), stroke = 2f, bean = true)
    val Help = IconSpec(listOf("M9.2 9.2a2.9 2.9 0 1 1 4.3 2.5c-.9.5-1.5 1.1-1.5 2.1v.6", "M12 17.6v.01"), stroke = 2.4f)
    val Check = IconSpec(listOf("M5 12.5l4.5 4.5L19 7.5"), stroke = 2.4f)
    val Plus = IconSpec(listOf("M12 5v14M5 12h14"), stroke = 2.2f)
    val Minus = IconSpec(listOf("M5 12h14"), stroke = 2.2f)
    val Camera = IconSpec(listOf("M4 8h3l2-3h6l2 3h3v11H4z", "M12 16.5a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7z"), stroke = 2f)
    val Trash = IconSpec(listOf("M4 7h16", "M9 7V4h6v3", "M6 7l1 13h10l1-13"), stroke = 2f)
    val More = IconSpec(listOf("M5 12h.01M12 12h.01M19 12h.01"), stroke = 3.2f)
    val Mic = IconSpec(listOf("M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3z", "M5.5 11a6.5 6.5 0 0 0 13 0", "M12 17.5V21"), stroke = 2f)
    /** The machine's side grind dial: a knob with its marker (the machine's RECOMMENDED value). */
    val Dial = IconSpec(listOf("M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z", "M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z", "M12 3v3.5"), stroke = 2.2f)
    val Wifi = IconSpec(listOf("M2.5 9a14 14 0 0 1 19 0", "M5.5 12.5a9.5 9.5 0 0 1 13 0", "M8.8 16a4.6 4.6 0 0 1 6.4 0", "M12 19.6v.01"), stroke = 2.2f)
    val Clock = IconSpec(listOf("M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z", "M12 7v5l3 2"), stroke = 2f)
    val Scale = IconSpec(listOf("M4 9h16l-2 11H6z", "M9 9V7a3 3 0 0 1 6 0v2"), stroke = 2f)
    val Thermo = IconSpec(listOf("M10 4a2 2 0 0 1 4 0v10a4 4 0 1 1-4 0z", "M12 10v6"), stroke = 2f)
    val Refresh = IconSpec(listOf("M20 11a8 8 0 1 0-2.3 5.7", "M20 5v6h-6"), stroke = 2f)
    val Edit = IconSpec(listOf("M4 20h4L19 9l-4-4L4 16z", "M13.5 6.5l4 4"), stroke = 2f)
    val Swap = IconSpec(listOf("M4 8h14l-4-4", "M20 16H6l4 4"), stroke = 2f)
    /** Shopping list (owner, 2026-12-15): La mia dispensa. */
    val ShoppingList = IconSpec(listOf("M9 3.5h6v3H9z", "M15 5h3v16H6V5h3", "M9 11h.01M12 11h4M9 15h.01M12 15h4"), stroke = 1.9f)
    val Bag = IconSpec(listOf("M6 7h12l1 14H5z", "M9 10V6a3 3 0 0 1 6 0v4"), stroke = 2f)
    val Water = IconSpec(listOf("M12 3s6 7 6 11a6 6 0 0 1-12 0c0-4 6-11 6-11z"), stroke = 2f)
    val Lock = IconSpec(listOf("M6 11h12v9H6z", "M8.5 11V8a3.5 3.5 0 0 1 7 0v3"), stroke = 2f)
    val Share = IconSpec(listOf("M12 15V4", "M8 8l4-4 4 4", "M5 13v7h14v-7"), stroke = 2f)
    val Leaf = IconSpec(listOf("M5 19c0-9 6-14 15-14 0 9-5 15-14 15", "M5 19l7-7"), stroke = 2f)
}

@Composable
fun LuxeIcon(icon: IconSpec, size: Dp, color: Color, modifier: Modifier = Modifier) {
    val paths = remember(icon) { icon.paths.map { PathParser().parsePathString(it).toPath() } }
    Canvas(modifier.size(size)) {
        val s = this.size.width / 24f
        scale(s, s, Offset.Zero) {
            val style = if (icon.filled) Fill else Stroke(icon.stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
            paths.forEach { drawPath(it, color, style = style) }
            if (icon.bean) {
                rotate(30f, Offset(12f, 12f)) {
                    drawOval(color, Offset(6f, 3.5f), Size(12f, 17f), style = style)
                }
            }
        }
    }
}

/* ---------- Left navigation rail ---------- */

enum class Section { DRINKS, BEANS, LOG, CARE }

/**
 * Rail on the very left edge. The Mi A2 Lite notch sits in the middle of that edge
 * (y 120..273 dp of 393 at the design density), so two icons go above it and two below.
 */
@Composable
fun NavRail(
    current: Section,
    labels: Map<Section, String>,
    onSecret: () -> Unit = {},
    onSelect: (Section) -> Unit,
) {
    val icons = mapOf(Section.DRINKS to Icons.Cup, Section.BEANS to Icons.Bean, Section.LOG to Icons.Log, Section.CARE to Icons.Drop)
    val secret by rememberUpdatedState(onSecret)
    Column(
        Modifier
            .width(52.dp)
            .fillMaxHeight()
            .padding(start = 6.dp, top = 18.dp, bottom = 18.dp),
    ) {
        val (top, bottom) = Section.entries.partition { it == Section.DRINKS || it == Section.BEANS }
        @Composable
        fun group(sections: List<Section>) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            sections.forEach { s -> RailButton(icons.getValue(s), labels[s].orEmpty(), s == current) { onSelect(s) } }
        }
        group(top)
        // Empty strip beside the camera notch. 7 quick taps here leave kiosk mode (see Kiosk.leave).
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    var taps = 0
                    var last = 0L
                    detectTapGestures {
                        val now = SystemClock.uptimeMillis()
                        // Each tap must follow the previous one within 1 s.
                        if (now - last > 1000) taps = 0
                        last = now
                        if (++taps >= 7) { taps = 0; secret() }
                    }
                },
        )
        group(bottom)
    }
}

/**
 * Guest mode's rail: back one screen and, under it, the host's menu, both above the notch. It is as wide as [NavRail],
 * so the guides keep their layout and stay clear of the notch.
 */
@Composable
fun GuestRail(onBack: () -> Unit, onHome: () -> Unit) {
    Column(
        Modifier.width(52.dp).fillMaxHeight().padding(start = 6.dp, top = 18.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RailButton(Icons.Back, stringResource(R.string.rc_back), true, onBack)
        RailButton(Icons.Cup, stringResource(R.string.nav_drinks), false, onHome)
    }
}

@Composable
private fun RailButton(icon: IconSpec, label: String, on: Boolean, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier
            .press(onClick = onClick)
            .size(44.dp)
            .clip(shape)
            .background(if (on) c.hover else Color.Transparent)
            .then(if (on) Modifier.border(1.dp, c.glassBd.copy(alpha = c.glassBd.alpha * .6f), shape) else Modifier)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        LuxeIcon(icon, 22.dp, if (on) c.ink else c.mute)
    }
}

/* ---------- QR code ---------- */

/** QR on a light tile (dark modules), readable by a phone camera in both themes. */
@Composable
fun QrCode(url: String, size: Dp) {
    val matrix = remember(url) {
        com.google.zxing.qrcode.QRCodeWriter().encode(
            url, com.google.zxing.BarcodeFormat.QR_CODE, 0, 0,
            mapOf(
                com.google.zxing.EncodeHintType.ERROR_CORRECTION to com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.L,
                com.google.zxing.EncodeHintType.MARGIN to 0,
            ),
        )
    }
    Canvas(Modifier.size(size).clip(RoundedCornerShape(size / 12)).background(Color(0xFFF2EFEA)).padding(size / 16)) {
        val n = matrix.width
        val cell = this.size.width / n
        for (y in 0 until n) for (x in 0 until n) {
            if (matrix[x, y]) drawRect(Color(0xFF15181B), Offset(x * cell, y * cell), Size(cell + .5f, cell + .5f))
        }
    }
}
