package com.luxe.companion.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.guide.PhotoSpot
import com.luxe.companion.guide.SpotMotion
import com.luxe.companion.ui.theme.LocalLuxe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/** Decodes a downloaded guide photo off the main thread (null while loading or if it fails). */
@Composable
fun rememberPhoto(file: File?): ImageBitmap? {
    val bmp by produceState<ImageBitmap?>(null, file?.path) {
        value = file?.let { f -> withContext(Dispatchers.IO) { runCatching { BitmapFactory.decodeFile(f.path)?.asImageBitmap() }.getOrNull() } }
    }
    return bmp
}

/**
 * Ninja's photo of the owner's machine, zoomed on the control a step is about, which takes the clip's place when
 * the step has no clip (owner, 2026-12-15). It moves: the view drifts slowly toward the control, the amber ring
 * draws itself and then pulses, the label rises in, and the motion hint shows what the hand does (a dial turned
 * back and forth, or the portafilter swinging from insert to lock).
 */
@Composable
fun GuidePhotoView(photo: ImageBitmap, spot: PhotoSpot, modifier: Modifier = Modifier, animate: Boolean = true) {
    val c = LocalLuxe.current
    val amber = c.acc
    val inf = rememberInfiniteTransition(label = "photo")
    val drift by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(7000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "drift")
    val ping by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "ping")
    val rock by inf.animateFloat(-1f, 1f, infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "rock")
    val sweep by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing)), label = "sweep")
    val draw = remember(spot) { Animatable(if (animate) 0f else 1f) }
    val label = remember(spot) { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(spot) {
        if (animate) {
            draw.animateTo(1f, tween(900, 300, FastOutSlowInEasing))
            label.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
        }
    }
    val z = if (animate) drift else .5f

    BoxWithConstraints(modifier) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        if (w <= 0f || h <= 0f) return@BoxWithConstraints
        val iw = photo.width.toFloat()
        val ih = photo.height.toFloat()
        // The window of the photo the card shows: [spot.win] of its width, 9% tighter at the end of the drift.
        val ww = (spot.win * iw * (1f - .09f * z)).coerceAtMost(iw)
        val wh = (ww * h / w).coerceAtMost(ih)
        val left = (spot.fx * iw - ww / 2f).coerceIn(0f, iw - ww)
        val top = (spot.fy * ih - wh / 2f).coerceIn(0f, ih - wh)
        val k = w / ww
        val cx = (spot.fx * iw - left) * k
        val cy = (spot.fy * ih - top) * k
        val r = spot.r * iw * k

        Canvas(Modifier.fillMaxSize()) {
            drawImage(
                photo,
                srcOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                srcSize = IntSize(ww.roundToInt(), wh.roundToInt()),
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
            )
            // Everything but the control a little darker, so the eye goes there.
            drawRect(Color.Black.copy(alpha = .28f))
            val centre = Offset(cx, cy)
            if (draw.value >= 1f && animate) {
                drawCircle(amber.copy(alpha = (1f - ping) * .7f), r * (1f + .6f * ping), centre, style = Stroke(2.dp.toPx()))
            }
            drawArc(
                amber, -90f, 360f * draw.value, false, Offset(cx - r, cy - r), Size(r * 2, r * 2),
                style = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round),
            )
            if (draw.value >= 1f) when (spot.motion) {
                SpotMotion.TURN -> turnHint(centre, r * 1.35f, if (animate) rock * 28f else 0f, c.ink)
                SpotMotion.LOCK -> lockHint(centre, r, if (animate) sweep else 1f, c.ink, amber)
                SpotMotion.PULSE -> Unit
            }
        }
        val dens = androidx.compose.ui.platform.LocalDensity.current.density
        val chipY = (cy + r * 1.5f).coerceAtMost(h - 48f * dens)
        Box(
            Modifier
                .align(Alignment.TopStart)
                .offset { IntOffset(0, chipY.roundToInt()) }
                .graphicsLayer { alpha = label.value; translationY = (1f - label.value) * 10.dp.toPx() }
                .fillMaxSize(),
        ) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 14.dp)
                    .background(Color(0xE6111315), RoundedCornerShape(50))
                    .border(1.dp, amber.copy(alpha = .6f), RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Txt(stringResource(spot.label), size = 14.sp, weight = FontWeight.Bold, color = Color(0xFFF2EFEA), maxLines = 1)
            }
        }
        Txt(
            stringResource(com.luxe.companion.R.string.photo_credit), Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 6.dp),
            size = 11.sp, color = Color.White.copy(alpha = .6f), maxLines = 1,
        )
    }
}

/** An arc with an arrowhead over the dial, rocking back and forth: "turn this". */
private fun DrawScope.turnHint(centre: Offset, radius: Float, degrees: Float, ink: Color) {
    rotate(degrees, centre) {
        val sw = 3.dp.toPx()
        drawArc(ink, -140f, 100f, false, Offset(centre.x - radius, centre.y - radius), Size(radius * 2, radius * 2), style = Stroke(sw, cap = StrokeCap.Round))
        val a = Math.toRadians(-40.0)
        val tip = Offset(centre.x + radius * kotlin.math.cos(a).toFloat(), centre.y + radius * kotlin.math.sin(a).toFloat())
        val head = 9.dp.toPx()
        val p = Path().apply {
            moveTo(tip.x - head, tip.y - head * .35f)
            lineTo(tip.x, tip.y)
            lineTo(tip.x - head * .15f, tip.y - head)
        }
        drawPath(p, ink, style = Stroke(sw, cap = StrokeCap.Round))
    }
}

/** A swing under the group head, drawn from the insert mark to lock: "in at the left, turn to the right". */
private fun DrawScope.lockHint(centre: Offset, r: Float, t: Float, ink: Color, amber: Color) {
    val span = r * 1.9f
    val from = Offset(centre.x - span, centre.y + r * .55f)
    val to = Offset(centre.x + span, centre.y + r * .55f)
    val ctrl = Offset(centre.x, centre.y + r * 2.1f)
    val p = Path().apply { moveTo(from.x, from.y); quadraticTo(ctrl.x, ctrl.y, to.x, to.y) }
    val m = androidx.compose.ui.graphics.PathMeasure().apply { setPath(p, false) }
    val part = Path()
    val shown = (t / .6f).coerceIn(0f, 1f)
    m.getSegment(0f, m.length * shown, part, true)
    drawPath(part, ink, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
    drawCircle(amber, 5.dp.toPx(), from)
    if (shown >= 1f) {
        val head = 9.dp.toPx()
        val ap = Path().apply {
            moveTo(to.x - head, to.y - head * .2f)
            lineTo(to.x, to.y)
            lineTo(to.x - head * .5f, to.y + head * .8f)
        }
        drawPath(ap, ink, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
    }
}
