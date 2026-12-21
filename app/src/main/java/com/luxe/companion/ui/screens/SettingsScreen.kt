package com.luxe.companion.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.GEMINI_KEY
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.audio.PumpProbe
import com.luxe.companion.data.Guest
import com.luxe.companion.data.Support
import com.luxe.companion.data.machine.AppPrefs
import com.luxe.companion.data.machine.Category
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.MachineModel
import com.luxe.companion.data.machine.MachineRegion
import com.luxe.companion.gemini.ShotReader
import com.luxe.companion.geminiKey
import com.luxe.companion.kiosk.Kiosk
import com.luxe.companion.ui.components.ClipAssets
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.Pill
import com.luxe.companion.ui.components.QrCode
import com.luxe.companion.ui.components.Segmented
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.fadeBottom
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.DmSans
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LocalMachineProfile
import com.luxe.companion.ui.theme.LocalMicGranted
import com.luxe.companion.ui.theme.LocalRequestMic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dedicated Settings screen: Machine & region, App & audio sensing, AI (Gemini) & Dock/Kiosk mode.
 */
@Composable
fun SettingsScreen(vm: LuxeViewModel, onBack: () -> Unit, onRerunOnboarding: () -> Unit, onSupport: () -> Unit = {}) {
    val c = LocalLuxe.current
    val settings by vm.settings.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        /* ----- header with tabs ----- */
        Row(
            Modifier.fillMaxWidth().height(44.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                Modifier.press(onClick = onBack).height(40.dp).padding(end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LuxeIcon(Icons.Back, 18.dp, c.acc)
                H(stringResource(R.string.set_title), 24.sp, maxLines = 1)
            }
            Spacer(Modifier.width(6.dp))
            Pill(stringResource(R.string.set_tab_machine), on = tab == 0, icon = Icons.Espresso) { tab = 0 }
            Pill(stringResource(R.string.set_tab_app), on = tab == 1, icon = Icons.Dial) { tab = 1 }
            Pill(stringResource(R.string.set_tab_ai), on = tab == 2, icon = Icons.Clock) { tab = 2 }
            Pill(stringResource(R.string.set_tab_guest), on = tab == 3, icon = Icons.People) { tab = 3 }
        }

        /* ----- tab content ----- */
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                0 -> MachineTab(vm, settings)
                1 -> AppAudioTab(vm, settings, onSupport)
                2 -> AiDockTab(vm, settings, onRerunOnboarding)
                else -> GuestTab(vm, settings)
            }
        }
    }
}

@Composable
private fun MachineTab(vm: LuxeViewModel, s: Map<String, String>) {
    val c = LocalLuxe.current
    val ctx = LocalContext.current
    val profile = LocalMachineProfile.current
    val clipRev = ClipAssets.revision
    val clipCount = remember(profile.model, clipRev) { ClipAssets.installedCount(ctx, profile.model) }
    var receivingClips by rememberSaveable { mutableStateOf(false) }
    var clipsUrl by remember { mutableStateOf<String?>(null) }

    DisposableEffect(receivingClips, profile.model) {
        if (receivingClips) {
            vm.startPuckServer()
            clipsUrl = vm.clipsUploadUrl(profile.model.id)
        } else {
            clipsUrl = null
        }
        onDispose { if (receivingClips) vm.stopPuckServer() }
    }

    var showScaleNote by remember { mutableStateOf(false) }
    val familyMini = profile.isMini
    val familyModels = remember(familyMini) { MachineModel.entries.filter { it.isMini == familyMini } }
    fun pickModel(m: MachineModel) {
        if (m.isMini != profile.isMini) showScaleNote = true
        vm.put(AppPrefs.MODEL, m.id)
    }

    Column(
        Modifier.fillMaxSize().fadeBottom(.92f).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Lab(stringResource(R.string.set_machine_model))
            Segmented(
                listOf(stringResource(R.string.onb_family_full), stringResource(R.string.onb_family_mini)),
                if (familyMini) 1 else 0,
                Modifier.width(260.dp),
                fill = true,
            ) { idx ->
                val wantMini = idx == 1
                if (wantMini != familyMini) pickModel(if (wantMini) MachineModel.ES351 else MachineModel.ES601)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            familyModels.forEach { m ->
                val on = m == profile.model
                val shape = RoundedCornerShape(18.dp)
                Column(
                    Modifier
                        .weight(1f)
                        .height(114.dp)
                        .glass(shape)
                        .then(if (on) Modifier.border(2.dp, c.acc, shape) else Modifier)
                        .press { pickModel(m) }
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Lab(m.code, color = if (on) c.acc else c.mute)
                        if (on) {
                            Box(Modifier.size(20.dp).clip(CircleShape).background(c.fill), contentAlignment = Alignment.Center) {
                                LuxeIcon(Icons.Check, 12.dp, c.onFill)
                            }
                        }
                    }
                    H(stringResource(m.shortRes), 18.sp, color = if (on) c.acc else c.ink, maxLines = 1)
                    Txt(stringResource(m.summaryRes), size = 12.sp, color = c.soft, lineHeight = 16.sp, maxLines = 2)
                }
            }
        }
        if (showScaleNote) {
            com.luxe.companion.ui.components.NoteCard(stringResource(R.string.set_grind_scale_note), inline = true, size = 13.sp)
        }

        SettingRow(stringResource(R.string.set_machine_region)) {
            Segmented(
                MachineRegion.entries.map { stringResource(it.labelRes) },
                MachineRegion.entries.indexOf(profile.region),
                Modifier.width(340.dp),
                fill = true,
            ) { vm.put(AppPrefs.REGION, MachineRegion.entries[it].id) }
        }

        val singleIdx = when (s[AppPrefs.SINGLE_BASKET]) { "on" -> 1; "off" -> 2; else -> 0 }
        SettingRow(stringResource(R.string.set_single_basket)) {
            Segmented(
                listOf(stringResource(R.string.set_single_auto), stringResource(R.string.set_on), stringResource(R.string.set_off)),
                singleIdx,
                Modifier.width(280.dp),
                fill = true,
            ) { vm.put(AppPrefs.SINGLE_BASKET, listOf("auto", "on", "off")[it]) }
        }

        val unitIdx = when (s[AppPrefs.UNITS]) { "ml" -> 1; "oz" -> 2; else -> 0 }
        SettingRow(stringResource(R.string.set_units)) {
            Segmented(
                listOf(stringResource(R.string.set_units_auto), "ml", "oz"),
                unitIdx,
                Modifier.width(240.dp),
                fill = true,
            ) { vm.put(AppPrefs.UNITS, listOf("auto", "ml", "oz")[it]) }
        }

        /* ----- Ninja's photos for the guides: downloaded at onboarding, retried in the background ----- */
        val photoSt by vm.photos.status.collectAsState()
        LaunchedEffect(profile.model) { vm.photos.refresh(profile.model) }
        if (com.luxe.companion.guide.GuidePhotos.photos(profile.model).isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().glass(18.dp).padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Txt(stringResource(R.string.set_photos), size = 15.sp, weight = FontWeight.SemiBold)
                    Txt(stringResource(R.string.set_photos_sub), size = 13.sp, color = c.mute)
                    PhotoProgress(vm)
                }
                if (!photoSt.complete && !photoSt.running) {
                    Ghost(stringResource(R.string.set_photos_retry), height = 38.dp, icon = Icons.Wifi) { vm.syncPhotos(profile.model) }
                }
            }
        }

        /* ----- Optional persistent step video clips (pushed over Wi-Fi; survive OTA updates) ----- */
        Column(
            Modifier.fillMaxWidth().glass(18.dp).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Txt(stringResource(R.string.set_clips_title), size = 15.sp, weight = FontWeight.SemiBold)
                    Txt(
                        if (clipCount > 0) stringResource(R.string.set_clips_count, clipCount, profile.code)
                        else stringResource(R.string.set_clips_none),
                        size = 13.sp,
                        color = if (clipCount > 0) c.acc else c.mute,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (clipCount > 0) {
                        Ghost(stringResource(R.string.set_clips_clear), height = 38.dp, icon = Icons.Trash) {
                            ClipAssets.clearLocal(ctx, profile.model)
                        }
                    }
                    Ghost(
                        stringResource(if (receivingClips) R.string.set_clips_stop else R.string.set_clips_receive),
                        height = 38.dp,
                        icon = Icons.Wifi,
                    ) { receivingClips = !receivingClips }
                }
            }
            if (receivingClips) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (clipsUrl != null) {
                        QrCode(clipsUrl!!, 112.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            H(clipsUrl!!.removePrefix("http://"), 18.sp, color = c.acc, tabular = true, maxLines = 1, minSize = 14.sp)
                            Txt(
                                stringResource(R.string.set_clips_hint, profile.model.id, clipsUrl!!),
                                size = 12.sp,
                                color = c.soft,
                                lineHeight = 17.sp,
                            )
                        }
                    } else {
                        Txt(stringResource(R.string.set_ai_qr_nowifi), size = 13.sp, color = c.mute)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun AppAudioTab(vm: LuxeViewModel, s: Map<String, String>, onSupport: () -> Unit) {
    val c = LocalLuxe.current
    val micGranted = LocalMicGranted.current
    val requestMic = LocalRequestMic.current
    Column(
        Modifier.fillMaxSize().fadeBottom(.92f).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val langCodes = listOf("system", "en", "it", "de", "cs", "es", "pt", "fr")
        val langIdx = langCodes.indexOf(s[AppPrefs.LANG]).let { if (it < 0) 0 else it }
        SettingRow(stringResource(R.string.set_lang)) {
            Segmented(
                listOf(stringResource(R.string.set_lang_sys), "EN", "IT", "DE", "CS", "ES", "PT", "FR"),
                langIdx,
            ) { vm.put(AppPrefs.LANG, langCodes[it]) }
        }

        val light = s["theme"] == "light"
        SettingRow(stringResource(R.string.set_theme)) {
            Segmented(
                listOf(stringResource(R.string.set_theme_dark), stringResource(R.string.set_theme_light)),
                if (light) 1 else 0,
                Modifier.width(220.dp),
                fill = true,
            ) { vm.put("theme", if (it == 1) "light" else "dark") }
        }

        val turned = s[AppPrefs.CTA_STYLE] == "turned"
        SettingRow(stringResource(R.string.set_cta)) {
            Segmented(
                listOf(stringResource(R.string.set_cta_ring), stringResource(R.string.set_cta_turned)),
                if (turned) 1 else 0,
                Modifier.width(280.dp),
                fill = true,
            ) { vm.put(AppPrefs.CTA_STYLE, if (it == 1) "turned" else "ring") }
        }

        val clockIdx = when (s[AppPrefs.CLOCK]) { "12" -> 1; "24" -> 2; else -> 0 }
        SettingRow(stringResource(R.string.set_clock)) {
            Segmented(
                listOf(stringResource(R.string.set_units_auto), stringResource(R.string.set_clock_12), stringResource(R.string.set_clock_24)),
                clockIdx,
                Modifier.width(260.dp),
                fill = true,
            ) { vm.put(AppPrefs.CLOCK, listOf("auto", "12", "24")[it]) }
        }

        val appCtx = LocalContext.current
        SettingRow(stringResource(R.string.set_clock_system_hint)) {
            Ghost(stringResource(R.string.set_clock_system), height = 38.dp, icon = Icons.Clock) {
                runCatching {
                    appCtx.startActivity(
                        android.content.Intent(android.provider.Settings.ACTION_DATE_SETTINGS)
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            }
        }

        Lab(stringResource(R.string.set_audio_sec), Modifier.padding(top = 6.dp))

        SettingRow(stringResource(R.string.set_mic_perm)) {
            if (micGranted) {
                Txt(stringResource(R.string.set_mic_ok), size = 15.sp, weight = FontWeight.Bold, color = c.acc)
            } else {
                Ghost(stringResource(R.string.set_mic_off), height = 38.dp, icon = Icons.Mic, onClick = requestMic)
            }
        }

        ToggleRow(stringResource(R.string.set_audio_pump), AppPrefs.audioPumpOn(s)) {
            vm.put(AppPrefs.AUDIO_PUMP, if (it) "on" else "off")
        }
        ToggleRow(stringResource(R.string.set_audio_grind), AppPrefs.audioGrindOn(s)) {
            vm.put(AppPrefs.AUDIO_GRIND, if (it) "on" else "off")
        }
        ToggleRow(stringResource(R.string.set_audio_beep), AppPrefs.audioBeepOn(s)) {
            vm.put(AppPrefs.AUDIO_BEEP, if (it) "on" else "off")
        }
        ToggleRow(stringResource(R.string.set_audio_debug), AppPrefs.audioProbeSaveOn(s)) {
            vm.put(PumpProbe.SETTING, if (it) "on" else "off")
        }
        // A release build's recordings are private files: this is how they leave the phone (issue #24, tuning the
        // grinder's ear on someone else's machine). Zipped off the main thread, then the system share sheet.
        val ctx = LocalContext.current
        val scope = rememberCoroutineScope()
        val count by produceState(0, s) { value = withContext(Dispatchers.IO) { vm.recordingsCount() } }
        var zipping by remember { mutableStateOf(false) }
        val failText = stringResource(R.string.set_audio_share_failed)
        if (count > 0) {
            SettingRow(stringResource(R.string.set_audio_share_hint)) {
                Ghost(
                    stringResource(if (zipping) R.string.set_audio_sharing else R.string.set_audio_share, count), height = 38.dp,
                    onClick = {
                        if (!zipping) {
                            zipping = true
                            scope.launch {
                                val zip = withContext(Dispatchers.IO) { runCatching { vm.recordingsZip() }.getOrNull() }
                                zipping = false
                                val shared = zip != null && runCatching { shareZip(ctx, zip) }.isSuccess
                                if (!shared) android.widget.Toast.makeText(ctx, failText, android.widget.Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                )
            }
        }
        if (Support.enabled) {
            Lab(stringResource(R.string.support_sec), Modifier.padding(top = 6.dp))
            SettingRow(stringResource(R.string.support_settings_hint)) {
                Ghost(stringResource(R.string.support_cta), height = 38.dp, icon = Icons.Bean, onClick = onSupport)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun AiDockTab(vm: LuxeViewModel, s: Map<String, String>, onRerunOnboarding: () -> Unit) {
    val c = LocalLuxe.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedKey = geminiKey(s)
    var keyDraft by rememberSaveable(s[GEMINI_KEY]) { mutableStateOf(s[GEMINI_KEY].orEmpty()) }
    var testStatus by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }
    var showQr by rememberSaveable { mutableStateOf(savedKey == null) }
    var qrUrl by remember { mutableStateOf<String?>(null) }
    var homeEnabled by remember { mutableStateOf(Kiosk.isHomeEnabled(ctx)) }
    val okText = stringResource(R.string.set_ai_ok)

    DisposableEffect(showQr) {
        if (showQr) {
            vm.startPuckServer()
            qrUrl = vm.keyQrUrl()
        } else {
            qrUrl = null
        }
        onDispose { if (showQr) vm.stopPuckServer() }
    }

    Column(
        Modifier.fillMaxSize().fadeBottom(.92f).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Lab(stringResource(R.string.set_ai_sec))
        Column(
            Modifier.fillMaxWidth().glass(18.dp).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Txt(stringResource(R.string.set_ai_key), size = 16.sp, weight = FontWeight.SemiBold)
                Txt(
                    testStatus ?: stringResource(if (savedKey != null) R.string.set_ai_key_set else R.string.set_ai_key_unset),
                    size = 13.sp,
                    color = if (testStatus == okText || (testStatus == null && savedKey != null)) c.acc else c.mute,
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val fieldShape = RoundedCornerShape(12.dp)
                Box(
                    Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(fieldShape)
                        .background(c.chip)
                        .border(1.dp, c.edge, fieldShape)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (keyDraft.isEmpty()) Txt(stringResource(R.string.onb_ai_placeholder), size = 14.sp, color = c.mute)
                    BasicTextField(
                        value = keyDraft,
                        onValueChange = { keyDraft = it; testStatus = null },
                        singleLine = true,
                        textStyle = TextStyle(color = c.ink, fontSize = 14.sp, fontFamily = DmSans),
                        cursorBrush = SolidColor(c.acc),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Ghost(stringResource(R.string.ed_save), height = 42.dp) {
                    vm.put(GEMINI_KEY, keyDraft.trim())
                    testStatus = null
                }
                val activeForTest = keyDraft.trim().ifBlank { savedKey.orEmpty() }
                Ghost(
                    stringResource(if (testing) R.string.set_ai_testing else R.string.set_ai_test),
                    height = 42.dp,
                    enabled = activeForTest.isNotBlank() && !testing,
                ) {
                    testing = true
                    testStatus = null
                    scope.launch {
                        val err = withContext(Dispatchers.IO) { ShotReader.testKey(activeForTest, vm.activeLang()) }
                        testing = false
                        testStatus = err ?: okText
                    }
                }
                Ghost(
                    stringResource(if (showQr) R.string.set_ai_qr_hide else R.string.set_ai_qr_show),
                    height = 42.dp,
                    icon = Icons.Wifi,
                ) { showQr = !showQr }
            }
            if (showQr) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (qrUrl != null) {
                        QrCode(qrUrl!!, 112.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Txt(stringResource(R.string.set_ai_qr_title), size = 15.sp, weight = FontWeight.Bold, color = c.acc)
                            Txt(stringResource(R.string.set_ai_qr_body), size = 13.sp, color = c.soft, lineHeight = 18.sp)
                        }
                    } else {
                        Txt(stringResource(R.string.set_ai_qr_nowifi), size = 13.sp, color = c.mute)
                    }
                }
            }
        }

        ToggleRow(stringResource(R.string.set_ai_shot), AppPrefs.aiShotOn(s)) {
            vm.put(AppPrefs.AI_SHOT, if (it) "on" else "off")
        }

        Lab(stringResource(R.string.set_dock_sec), Modifier.padding(top = 6.dp))

        ToggleRow(stringResource(R.string.set_dock_keep_on), AppPrefs.keepScreenOn(s)) {
            vm.put(AppPrefs.DOCK_KEEP_ON, if (it) "on" else "off")
        }
        ToggleRow(stringResource(R.string.set_dock_shelf), AppPrefs.shelfOn(s)) {
            vm.put(AppPrefs.DOCK_SHELF, if (it) "on" else "off")
        }
        val shelfMin = AppPrefs.shelfMinutes(s)
        val minOptions = listOf(5, 10, 30)
        SettingRow(stringResource(R.string.set_dock_timeout)) {
            Segmented(
                minOptions.map { "$it min" },
                minOptions.indexOf(shelfMin).coerceAtLeast(0),
                Modifier.width(240.dp),
                fill = true,
            ) { vm.put(AppPrefs.DOCK_SHELF_MIN, minOptions[it].toString()) }
        }
        ToggleRow(stringResource(R.string.set_dock_home), homeEnabled) { enabled ->
            Kiosk.setHomeEnabled(ctx, enabled)
            homeEnabled = enabled
        }
        SettingRow(stringResource(R.string.set_dock_owner)) {
            val owner = Kiosk.isOwner(ctx)
            Txt(
                stringResource(if (owner) R.string.set_dock_owner_yes else R.string.set_dock_owner_no),
                size = 14.sp,
                weight = FontWeight.SemiBold,
                color = if (owner) c.acc else c.mute,
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End) {
            Ghost(stringResource(R.string.set_onb_rerun), height = 42.dp, icon = Icons.Refresh, onClick = onRerunOnboarding)
        }
        Spacer(Modifier.height(12.dp))
    }
}

/**
 * Guest / Airbnb mode (Guest.kt): the exit PIN, the drinks guests see, a welcome line, the countertop QR menu (the
 * host's setup as a web link, read-only) and the switch that locks the app into the guest home.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun GuestTab(vm: LuxeViewModel, s: Map<String, String>) {
    val c = LocalLuxe.current
    val ctx = LocalContext.current
    val profile = LocalMachineProfile.current
    val bean by vm.activeBean.collectAsState()
    var pinDraft by rememberSaveable { mutableStateOf("") }
    var pinMsg by remember { mutableStateOf<Int?>(null) }
    var noteDraft by rememberSaveable(s[Guest.NOTE]) { mutableStateOf(s[Guest.NOTE].orEmpty()) }
    val allowed = remember(s[Guest.DRINKS], profile) { Guest.allowedDrinks(s[Guest.DRINKS], profile) }
    val choices = remember(profile) {
        listOf(Category.ESPRESSO, Category.COLD, Category.COFFEE, Category.MILK, Category.RECIPES, Category.COMMUNITY)
            .flatMap { MachineFacts.drinksIn(it, profile) }
    }
    val url = remember(s, profile, bean) { Guest.url(Guest.configOf(s, profile, vm.activeLang(), bean?.id, bean?.name)) }

    Column(
        Modifier.fillMaxSize().fadeBottom(.92f).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Lab(stringResource(R.string.guest_sec))
        Txt(stringResource(R.string.guest_body), size = 14.sp, color = c.soft, lineHeight = 19.sp)

        /* ----- the exit PIN ----- */
        SettingRow(stringResource(R.string.guest_pin)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt(
                    pinMsg?.let { stringResource(it) } ?: stringResource(R.string.guest_pin_hint),
                    size = 13.sp, color = if (pinMsg == R.string.guest_pin_bad) c.acc else c.mute, maxLines = 1,
                )
                val fieldShape = RoundedCornerShape(12.dp)
                Box(
                    Modifier.width(96.dp).height(42.dp).clip(fieldShape).background(c.chip).border(1.dp, c.edge, fieldShape)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (pinDraft.isEmpty()) Txt("••••", size = 16.sp, color = c.mute)
                    BasicTextField(
                        value = pinDraft,
                        onValueChange = { v -> pinDraft = v.filter { it.isDigit() }.take(4); pinMsg = null },
                        singleLine = true,
                        textStyle = TextStyle(color = c.ink, fontSize = 18.sp, fontFamily = DmSans, letterSpacing = 4.sp),
                        cursorBrush = SolidColor(c.acc),
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Ghost(stringResource(R.string.ed_save), height = 42.dp) {
                    if (Guest.validPin(pinDraft)) { vm.put(Guest.PIN, pinDraft); pinDraft = ""; pinMsg = R.string.guest_pin_saved }
                    else pinMsg = R.string.guest_pin_bad
                }
            }
        }

        /* ----- the drinks a guest sees ----- */
        Column(Modifier.fillMaxWidth().glass(18.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Txt(stringResource(R.string.guest_drinks), size = 15.sp, weight = FontWeight.SemiBold)
                Txt(stringResource(R.string.guest_drinks_count, allowed.size), size = 13.sp, color = c.acc)
            }
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                choices.forEach { d ->
                    Pill(com.luxe.companion.ui.components.drinkName(d), on = d.id in allowed) {
                        vm.put(Guest.DRINKS, Guest.toggle(s[Guest.DRINKS], profile, d.id))
                    }
                }
            }
        }

        /* ----- the welcome line ----- */
        SettingRow(stringResource(R.string.guest_note)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val fieldShape = RoundedCornerShape(12.dp)
                Box(
                    Modifier.width(360.dp).height(42.dp).clip(fieldShape).background(c.chip).border(1.dp, c.edge, fieldShape)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (noteDraft.isEmpty()) Txt(stringResource(R.string.guest_note_ph), size = 14.sp, color = c.mute, maxLines = 1)
                    BasicTextField(
                        value = noteDraft,
                        onValueChange = { noteDraft = it.take(Guest.NOTE_MAX) },
                        singleLine = true,
                        textStyle = TextStyle(color = c.ink, fontSize = 14.sp, fontFamily = DmSans),
                        cursorBrush = SolidColor(c.acc),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Ghost(stringResource(R.string.ed_save), height = 42.dp, enabled = noteDraft != s[Guest.NOTE].orEmpty()) {
                    vm.put(Guest.NOTE, noteDraft.trim())
                }
            }
        }

        /* ----- the countertop QR menu ----- */
        Row(
            Modifier.fillMaxWidth().glass(18.dp).padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QrCode(url, 132.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Txt(stringResource(R.string.guest_qr), size = 16.sp, weight = FontWeight.Bold, color = c.acc)
                Txt(stringResource(R.string.guest_qr_body), size = 13.sp, color = c.soft, lineHeight = 18.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Ghost(stringResource(R.string.guest_share), height = 42.dp, icon = Icons.Share) { shareText(ctx, url) }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End) {
            com.luxe.companion.ui.components.Cta(stringResource(R.string.guest_start), Modifier.width(300.dp)) { vm.put(Guest.ON, "on") }
        }
        Spacer(Modifier.height(12.dp))
    }
}

/** A link to the system share sheet; a new task because [ctx] is the locale context, not the activity (issue #24). */
internal fun shareText(ctx: android.content.Context, text: String) {
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
        .putExtra(android.content.Intent.EXTRA_TEXT, text)
    ctx.startActivity(android.content.Intent.createChooser(send, null).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
}

@Composable
private fun SettingRow(label: String, control: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().glass(16.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(label, Modifier.weight(1f).padding(end = 12.dp), size = 15.sp, weight = FontWeight.Medium)
        control()
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    SettingRow(label) {
        Segmented(
            listOf(stringResource(R.string.set_off), stringResource(R.string.set_on)),
            if (checked) 1 else 0,
            Modifier.width(148.dp),
            fill = true,
        ) { onChange(it == 1) }
    }
}

/**
 * Hands the recordings zip to the system share sheet. [ctx] is the locale context from createConfigurationContext, not
 * the activity (issue #24: without FLAG_ACTIVITY_NEW_TASK the start threw and the button did nothing), so the chooser
 * starts a new task; the read grant travels on the ClipData to whichever app is picked.
 */
internal fun shareZip(ctx: android.content.Context, zip: java.io.File) {
    val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", zip)
    val send = android.content.Intent(android.content.Intent.ACTION_SEND)
        .setType("application/zip")
        .putExtra(android.content.Intent.EXTRA_STREAM, uri)
        .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = android.content.ClipData.newRawUri(zip.name, uri)
    ctx.startActivity(
        android.content.Intent.createChooser(send, null)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION),
    )
}
