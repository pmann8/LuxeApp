package com.luxe.companion.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.BuildConfig
import com.luxe.companion.GEMINI_KEY
import com.luxe.companion.geminiKey
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.db.PuckEntity
import com.luxe.companion.data.db.file
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.Ghost
import androidx.compose.ui.graphics.graphicsLayer
import com.luxe.companion.ui.components.LinkAction
import com.luxe.companion.puck.CameraPhoto
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import java.io.File
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.components.steel
import com.luxe.companion.ui.theme.DmSans
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalClock24h
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.formatClockTime
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import com.luxe.companion.ui.components.BangDisc
import com.luxe.companion.ui.components.Pill
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.Icons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

/**
 * Puck check, one stage at a time: before brewing from the guide, after brewing from the timer (the other stage is
 * never shown). Left: how the photo gets here, a one-time QR for another phone and, on a phone that has one, this
 * phone's own camera (the screen's one Cta). Right: what is happening, waiting → receiving or preparing → analysing →
 * the verdict. Leaving is the round back button, not an action. The upload server runs only while this screen is open.
 */
@Composable
fun PuckScreen(vm: LuxeViewModel, afterShot: Boolean, forShot: Long? = null, onContinue: () -> Unit) {
    val c = LocalLuxe.current
    val pucks by vm.pucks.collectAsState()
    val settings by vm.settings.collectAsState()
    val incomingNow by vm.puckIncoming.collectAsState()
    val incoming = PreviewHooks.incoming ?: incomingNow
    val opened = remember { System.currentTimeMillis() - 30 * 60_000L }
    val stage = if (afterShot) "after" else "before"

    DisposableEffect(Unit) {
        // Opened for an earlier shot (the coach's "Take photo"): the after photo goes to that shot, not the one just timed.
        vm.puckShot = forShot
        vm.startPuckServer()
        onDispose { vm.stopPuckServer(); vm.puckShot = null }
    }
    val cur = pucks.firstOrNull { it.atMillis >= opened && it.stage == stage }
    // A new URL whenever the last one was used.
    var url by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(cur?.id) {
        kotlinx.coroutines.delay(150) // let the server socket open
        url = PreviewHooks.fakeUrl ?: vm.puckUrl(stage)
    }
    // A photo in: the left card shows it; "Retake" brings the QR and the camera back.
    var retake by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(cur?.id) { retake = false }
    val capture = cur == null || retake || incoming != null

    // One device: take the photo with this phone's camera instead of scanning our own QR. Not on a kiosk dock
    // (lock task blocks the camera app, and the dock's camera is too weak for pucks anyway).
    val ctx = LocalContext.current
    val camera = remember { canUseCamera(ctx) }
    var camFile by rememberSaveable { mutableStateOf<String?>(null) }
    val shoot = rememberLauncherForActivityResult(TakePuckPhoto) { ok ->
        val f = camFile?.let(::File)
        camFile = null
        if (ok && f != null) vm.addCameraPuck(stage, f)
    }
    val takePhoto = {
        runCatching {
            val (f, uri) = CameraPhoto.target(ctx)
            camFile = f.path
            shoot.launch(uri)
        }
        Unit
    }
    val hasKey = PreviewHooks.hasKey ?: (geminiKey(settings) != null)

    // Without Gemini the check has nothing to say (photo quality alone is no verdict): it is switched off and the
    // snackbar says why and takes the key. An existing verdict still shows.
    val off = !hasKey && capture

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        /* ----- header: back + title; the no-key snackbar on the right ----- */
        Box(Modifier.fillMaxWidth().height(52.dp)) {
            Row(Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BackButton(onContinue)
                H(stringResource(if (afterShot) R.string.pk_after_brew else R.string.pk_before_brew), 24.sp, maxLines = 1, minSize = 18.sp)
            }
            androidx.compose.animation.AnimatedVisibility(
                !hasKey, Modifier.align(Alignment.CenterEnd),
                enter = fadeIn(tween(300)) + androidx.compose.animation.slideInVertically { -it }, exit = fadeOut(tween(150)),
            ) { NoKeyBar(Modifier.width(470.dp)) { vm.put(GEMINI_KEY, it.trim()) } }
        }

        /* ----- two cards of the same height: how the photo gets here | what is happening + the action ----- */
        Row(
            Modifier.weight(1f).fillMaxWidth().graphicsLayer { alpha = if (off) .45f else 1f },
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(Modifier.width(300.dp).fillMaxHeight()) {
                if (capture) QrCard(if (off) null else url, off) else PhotoCard(cur!!)
            }
            Column(Modifier.weight(1f).fillMaxHeight().glass(24.dp).padding(start = 22.dp, end = 14.dp, top = 18.dp, bottom = 14.dp)) {
                Column(Modifier.weight(1f).fillMaxWidth().padding(end = 8.dp)) {
                    when {
                        incoming != null -> Status(
                            stringResource(if (incoming == "preparing") R.string.pk_preparing else R.string.pk_receiving), null, busy = true,
                        )
                        capture -> Status(
                            stringResource(if (afterShot) R.string.pk_waiting_after else R.string.pk_waiting_before),
                            stringResource(if (camera) R.string.pk_hint_qr_cam else R.string.pk_hint_qr), busy = !off,
                        )
                        cur!!.verdict == null || cur.id in vm.analysing -> Status(stringResource(R.string.pk_analysing), null, busy = true)
                        else -> Verdict(cur, hasKey)
                    }
                }
                // The one action sits inside the card, bottom right.
                if ((camera && incoming == null) || !capture) {
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
                        if (!capture) Ghost(stringResource(R.string.pk_retake), icon = Icons.Camera, enabled = hasKey) { retake = true }
                        if (camera && capture && incoming == null) Cta(stringResource(R.string.pk_this_phone), Modifier.width(300.dp), enabled = hasKey, onClick = takePhoto)
                    }
                }
            }
        }
    }
}

/** No Gemini key: why the check is off, and the key itself (pasted here, or in Settings → Gemini). */
@Composable
private fun NoKeyBar(modifier: Modifier = Modifier, onSave: (String) -> Unit) {
    val c = LocalLuxe.current
    var open by rememberSaveable { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    com.luxe.companion.ui.components.Snackbar(modifier) {
        if (!open) {
            Txt(stringResource(R.string.pk_nokey_bar), Modifier.weight(1f), size = 14.sp, color = c.ink, lineHeight = 18.sp, maxLines = 2, minSize = 12.sp)
            LinkAction(stringResource(R.string.pk_key_add), arrow = false) { open = true }
        } else {
            Box(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(14.dp)).background(c.well).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                if (text.isEmpty()) Txt(stringResource(R.string.pk_key_hint), size = 14.sp, color = c.mute, maxLines = 1)
                BasicTextField(
                    text, { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(color = c.ink, fontSize = 14.sp, fontFamily = DmSans),
                    cursorBrush = SolidColor(c.acc),
                )
            }
            LinkAction(stringResource(R.string.pk_key_save), arrow = false) { if (text.isNotBlank()) onSave(text) else open = false }
        }
    }
}

/** The QR another phone scans (same Wi-Fi), or why there is none. */
@Composable
private fun QrCard(url: String?, off: Boolean = false) {
    val c = LocalLuxe.current
    Column(
        Modifier.fillMaxSize().glass(24.dp).padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Lab(stringResource(R.string.pk_scan))
        if (off) {
            // Same footprint as the QR, so nothing jumps when the key arrives.
            Box(
                Modifier.size(188.dp).drawBehind {
                    drawRoundRect(
                        c.edge, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(18.dp.toPx()),
                    )
                },
            )
            Txt(stringResource(R.string.pk_qr_off), size = 13.sp, lineHeight = 17.sp, color = c.mute, maxLines = 2, align = androidx.compose.ui.text.style.TextAlign.Center)
        } else if (url == null) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(c.chip), contentAlignment = Alignment.Center) { LuxeIcon(Icons.Wifi, 26.dp, c.mute) }
            Txt(
                stringResource(R.string.pk_no_wifi), size = 15.sp, color = c.soft, lineHeight = 20.sp,
                align = androidx.compose.ui.text.style.TextAlign.Center,
            )
        } else {
            AnimatedContent(url, transitionSpec = { (fadeIn(tween(300)) + scaleIn(initialScale = .92f)) togetherWith fadeOut(tween(120)) }, label = "qr") { Qr(it, 188.dp) }
            // The other phone must reach this address: same Wi-Fi, not mobile data.
            Txt(
                stringResource(R.string.pk_same_wifi, url.substringAfter("//").substringBefore("/p/")),
                size = 13.sp, lineHeight = 17.sp, color = c.mute, maxLines = 2, minSize = 11.sp,
                align = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

/** The right panel while there is no verdict yet: one icon, one line, maybe one hint, a pulse while it waits. */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.Status(title: String, hint: String?, busy: Boolean) {
    val c = LocalLuxe.current
    Column(
        Modifier.weight(1f).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(c.chip), contentAlignment = Alignment.Center) { LuxeIcon(Icons.Camera, 28.dp, c.soft) }
        H(title, 24.sp, maxLines = 2, minSize = 18.sp)
        if (hint != null) Txt(hint, size = 16.sp, color = c.soft, lineHeight = 22.sp, maxLines = 2, align = androidx.compose.ui.text.style.TextAlign.Center)
        if (busy) Dots()
    }
}

/** The verdict: Gemini's (or the photo checks') headline and up to five checks. */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.Verdict(p: PuckEntity, hasKey: Boolean) {
    val c = LocalLuxe.current
    Lab(stringResource(R.string.pk_verdict))
    Column(Modifier.weight(1f).padding(top = 6.dp).verticalScroll(rememberScrollState())) {
        H(p.verdict.orEmpty(), 22.sp, Modifier.padding(bottom = 6.dp), maxLines = 3, minSize = 16.sp)
        p.checks.orEmpty().lines().filter { it.isNotBlank() }.take(5).forEach { Check(it) }
    }
    if (hasKey) Txt(stringResource(R.string.pk_rules), Modifier.padding(top = 8.dp), size = 13.sp, color = c.mute, lineHeight = 17.sp, maxLines = 2, minSize = 11.sp)
}

@Composable
private fun Qr(url: String, size: androidx.compose.ui.unit.Dp) = com.luxe.companion.ui.components.QrCode(url, size)

/** Explicit URI grant flags keep ACTION_IMAGE_CAPTURE working across strict Android 15–17 camera apps. */
internal object TakePuckPhoto : ActivityResultContracts.TakePicture() {
    override fun createIntent(context: Context, input: android.net.Uri): Intent =
        super.createIntent(context, input).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
}

/** A camera app is there and the phone is not locked into the kiosk (lock task would block it). */
internal fun canUseCamera(ctx: Context): Boolean {
    if (PreviewHooks.forceCamera != null) return PreviewHooks.forceCamera == true
    val am = ctx.getSystemService(ActivityManager::class.java)
    if (am != null && am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE) return false
    return Intent(MediaStore.ACTION_IMAGE_CAPTURE).resolveActivity(ctx.packageManager) != null
}

/** Screenshot tests: Robolectric has no camera app. */
object PreviewHooks { var forceCamera: Boolean? = null; var fakeUrl: String? = null; var incoming: String? = null; var hasKey: Boolean? = null }

@Composable
private fun Dots() {
    val c = LocalLuxe.current
    val t = rememberInfiniteTransition(label = "dots")
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (i in 0..2) {
            val a by t.animateFloat(.25f, 1f, infiniteRepeatable(tween(600, delayMillis = i * 200), RepeatMode.Reverse), label = "d$i")
            Box(Modifier.size(5.dp).clip(CircleShape).background(c.acc.copy(alpha = a)))
        }
    }
}

/** The photo that came in, round in the steel bezel, with when it arrived. */
@Composable
private fun PhotoCard(p: PuckEntity) {
    val c = LocalLuxe.current
    val filesDir = LocalContext.current.filesDir
    val bmp by produceState<ImageBitmap?>(null, p.path) {
        value = withContext(Dispatchers.IO) {
            val o = BitmapFactory.Options().apply { inSampleSize = 2 }
            BitmapFactory.decodeFile(p.file(filesDir).path, o)?.asImageBitmap()
        }
    }
    Column(
        Modifier.fillMaxSize().glass(24.dp).padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val time = formatClockTime(Instant.ofEpochMilli(p.atMillis).atZone(ZoneId.systemDefault()), LocalAppLocale.current, LocalClock24h.current)
        Txt(stringResource(R.string.pk_received, time), size = 14.sp, color = c.mute, maxLines = 1)
        // The photo takes all the height that is left.
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
            val d = minOf(maxWidth, maxHeight)
            Box(Modifier.size(d).steel(), contentAlignment = Alignment.Center) {
                bmp?.let { Image(it, null, Modifier.size(d * .86f).clip(CircleShape), contentScale = ContentScale.Crop) }
            }
        }
    }
}

@Composable
private fun Check(line: String) {
    val c = LocalLuxe.current
    val ok = line.startsWith("+")
    Row(
        Modifier.fillMaxWidth().drawBehind { drawLine(c.line, Offset(0f, size.height), Offset(size.width, size.height), 1f) }.padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (ok) Box(Modifier.padding(top = 1.dp).size(18.dp), contentAlignment = Alignment.Center) { LuxeIcon(Icons.Check, 16.dp, c.soft) }
        else Box(Modifier.padding(top = 1.dp)) { BangDisc(18.dp) }
        Txt(line.drop(1), size = 14.sp, color = if (ok) c.soft else c.ink, weight = if (ok) FontWeight.Normal else FontWeight.SemiBold, lineHeight = 19.sp)
    }
}
