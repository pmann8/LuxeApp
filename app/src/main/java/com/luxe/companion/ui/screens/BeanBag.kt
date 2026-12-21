package com.luxe.companion.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.RoastLevel
import com.luxe.companion.gemini.BagScanner
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.LinkAction
import com.luxe.companion.ui.components.QrCode
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.DmSans
import com.luxe.companion.ui.theme.LocalLuxe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/** The bag's tint by roast level: what the badge shows when there is no photo. */
internal fun roastTint(level: RoastLevel?): Color? = when (level) {
    RoastLevel.LIGHT -> Color(0xFFC89A68)
    RoastLevel.MEDIUM -> Color(0xFF8C5A36)
    RoastLevel.DARK -> Color(0xFF4A2E22)
    null -> null
}

/** Decodes a bag photo ([LuxeViewModel.beanPhoto]: a File or a data URL) off the main thread, long edge ≤ 480 px. */
@Composable
internal fun rememberBagBitmap(src: Any?): ImageBitmap? {
    val key = (src as? File)?.let { it.path + ":" + it.lastModified() } ?: src
    val state = produceState<ImageBitmap?>(null, key) {
        value = withContext(Dispatchers.IO) { runCatching { decodeBag(src) }.getOrNull() }
    }
    return state.value
}

private fun decodeBag(src: Any?): ImageBitmap? {
    val bytes = when (src) {
        is File -> src.takeIf { it.exists() }?.readBytes()
        is String -> src.substringAfter("base64,", "").takeIf { it.isNotEmpty() }?.let { Base64.decode(it, Base64.DEFAULT) }
        else -> null
    } ?: return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 480) sample *= 2
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}

/** The bag: its photo, else a drawn bag in the roast's colour (outlined when the roast is unknown). */
@Composable
internal fun BagThumb(photo: Any?, level: RoastLevel?, width: Dp, height: Dp, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    val bmp = rememberBagBitmap(photo)
    val shape = RoundedCornerShape(width * .22f)
    if (bmp != null) {
        Image(
            bmp, stringResource(R.string.bean_photo),
            modifier.size(width, height).clip(shape).border(1.dp, c.line, shape),
            contentScale = ContentScale.Crop,
        )
        return
    }
    val tint = roastTint(level)
    Canvas(modifier.size(width, height)) {
        val w = size.width
        val h = size.height
        val body = tint ?: c.chip
        val r = CornerRadius(w * .14f)
        // Body, a slightly lighter top fold, the one-way valve.
        drawRoundRect(
            Brush.verticalGradient(listOf(body.copy(alpha = .92f), body), 0f, h),
            Offset(w * .06f, h * .12f), Size(w * .88f, h * .86f), r,
        )
        drawRoundRect(
            if (tint == null) c.line else Color.White.copy(alpha = .16f),
            Offset(w * .02f, h * .02f), Size(w * .96f, h * .16f), CornerRadius(w * .08f),
        )
        if (tint == null) drawRoundRect(c.edge, Offset(w * .06f, h * .12f), Size(w * .88f, h * .86f), r, style = Stroke(1.dp.toPx()))
        val v = Offset(w * .5f, h * .38f)
        drawCircle(Color.White.copy(alpha = if (tint == null) .0f else .22f), w * .09f, v)
        drawCircle(if (tint == null) c.mute else Color.White.copy(alpha = .5f), w * .09f, v, style = Stroke(1.2.dp.toPx()))
        // A label band.
        drawRoundRect(
            if (tint == null) c.line else Color.White.copy(alpha = .78f),
            Offset(w * .2f, h * .58f), Size(w * .6f, h * .2f), CornerRadius(w * .04f),
        )
    }
}

/** One line of text in the editor (roaster, origin, notes): a well like the name's, smaller type. */
@Composable
internal fun MetaInput(value: String, hint: String, max: Int, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier.fillMaxWidth().height(46.dp).clip(shape).background(c.well).border(1.dp, c.line, shape).padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) Txt(hint, size = 16.sp, color = c.mute, maxLines = 1)
        BasicTextField(
            value = value,
            onValueChange = { onChange(it.take(max)) },
            singleLine = true,
            textStyle = TextStyle(color = c.ink, fontSize = 16.sp, fontFamily = DmSans, fontWeight = FontWeight.Medium),
            cursorBrush = SolidColor(c.acc),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { }),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** What the editor says under "Scan the bag". */
@Composable
internal fun scanStatus(ui: LuxeViewModel.BagScanUi?): String? = when {
    ui == null -> null
    ui.busy && (ui.noKey || ui.thumb == null) -> stringResource(R.string.scan_saving)
    ui.busy -> stringResource(R.string.scan_reading)
    ui.noKey && ui.thumb != null -> stringResource(R.string.scan_no_key)
    ui.failure == BagScanner.Failure.KEY -> stringResource(R.string.scan_fail_key)
    ui.failure == BagScanner.Failure.LIMIT -> stringResource(R.string.scan_fail_limit)
    ui.failure == BagScanner.Failure.BUSY -> stringResource(R.string.scan_fail_busy)
    ui.failure == BagScanner.Failure.UNREADABLE -> stringResource(R.string.scan_fail_unreadable)
    ui.failure != null -> stringResource(R.string.scan_fail_other)
    ui.scan != null -> stringResource(R.string.scan_done)
    else -> null
}

/**
 * "Scan the bag": this phone's camera app when there is one and the phone is not a kiosk; on the dock (lock task
 * blocks the camera, and its camera is weak) a QR opens the companion page on the phone in your hand.
 */
@Composable
internal fun ScanBagButton(vm: LuxeViewModel, hasPhoto: Boolean, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val camera = remember { canUseCamera(ctx) }
    var camFile by rememberSaveable { mutableStateOf<String?>(null) }
    var qr by remember { mutableStateOf(false) }
    val shoot = rememberLauncherForActivityResult(TakePuckPhoto) { ok ->
        val f = camFile?.let(::File)
        camFile = null
        if (ok && f != null) vm.scanBag(f)
    }
    val busy = vm.bagScan.collectAsState().value?.busy == true
    Ghost(
        stringResource(if (hasPhoto) R.string.scan_again else R.string.scan_bag), modifier, height = 46.dp,
        icon = Icons.Camera, enabled = !busy,
    ) {
        if (camera) {
            runCatching {
                val (f, uri) = com.luxe.companion.puck.CameraPhoto.target(ctx)
                camFile = f.path
                shoot.launch(uri)
            }
        } else qr = true
    }
    if (qr) BagQrSheet(vm) { qr = false }
}

/** The dock's way in: a one-time upload QR (same server and companion page as the puck photo). */
@Composable
private fun BagQrSheet(vm: LuxeViewModel, onClose: () -> Unit) {
    val c = LocalLuxe.current
    val url = remember { vm.bagQrUrl() }
    val incoming by vm.puckIncoming.collectAsState()
    val seq = vm.bagScan.collectAsState().value?.seq
    val opened = remember { seq }
    DisposableEffect(Unit) { onDispose { vm.stopBagServer() } }
    // The photo arrived: back to the editor, which shows it and the reading.
    LaunchedEffect(seq) { if (seq != null && seq != opened) onClose() }
    androidx.compose.ui.window.Popup(alignment = Alignment.Center, onDismissRequest = onClose) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .55f)).press(onClick = onClose), contentAlignment = Alignment.Center) {
            Row(
                Modifier.width(560.dp).glass(26.dp).press { }.padding(22.dp),
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (url != null) Box(Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White).padding(8.dp)) { QrCode(url, 170.dp) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Lab(stringResource(R.string.scan_bag), color = c.acc)
                    H(stringResource(R.string.scan_qr_title), 22.sp, maxLines = 2, minSize = 16.sp)
                    Txt(
                        stringResource(if (url == null) R.string.pk_no_wifi else if (incoming != null) R.string.pk_receiving else R.string.scan_qr_body),
                        size = 15.sp, color = if (incoming != null) c.acc else c.soft, lineHeight = 20.sp,
                    )
                    LinkAction(stringResource(R.string.my_close), arrow = false, onClick = onClose)
                }
            }
        }
    }
}

/** Light / Medium / Dark as pills; tapping the one that is on clears it. */
@Composable
internal fun RoastLevelPills(value: RoastLevel?, modifier: Modifier = Modifier, onPick: (RoastLevel?) -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        RoastLevel.entries.forEach { r ->
            val on = r == value
            com.luxe.companion.ui.components.Pill(
                stringResource(r.nameRes), on = on,
                icon = null,
            ) { onPick(if (on) null else r) }
        }
    }
}
