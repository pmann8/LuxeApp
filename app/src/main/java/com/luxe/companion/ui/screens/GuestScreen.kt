package com.luxe.companion.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.data.Guest
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.NoteCard
import com.luxe.companion.ui.components.Tag
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.drinkName
import com.luxe.companion.ui.components.fitOneLine
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.glassOf
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LocalMachineProfile

/**
 * Guest / Airbnb mode's home: the host's welcome line, the coffee in the hopper with the host's settings (read-only),
 * and only the drinks the host picked. The rail is gone; a quiet "Host" button asks for the PIN to get out.
 */
@Composable
fun GuestScreen(vm: LuxeViewModel, startPin: Boolean = false, onDrink: (Drink) -> Unit) {
    val c = LocalLuxe.current
    val settings by vm.settings.collectAsState()
    val bean by vm.activeBean.collectAsState()
    val profile = LocalMachineProfile.current
    val drinks = remember(settings[Guest.DRINKS], profile) {
        Guest.allowedDrinks(settings[Guest.DRINKS], profile).mapNotNull { MachineFacts.drink(it) }
    }
    var pinOpen by remember { mutableStateOf(startPin) }
    val note = settings[Guest.NOTE].orEmpty().trim()

    // The PIN pad takes the menu's place: over it, the tiles showed through and made it hard to read (owner, 2026-12-21).
    if (pinOpen) {
        BackHandler { pinOpen = false }
        PinPad(
            check = { Guest.checkPin(settings[Guest.PIN], it) },
            onOk = { pinOpen = false; vm.put(Guest.ON, "off") },
            onCancel = { pinOpen = false },
        )
        return
    }
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        /* ----- left: welcome, note, the coffee and its settings ----- */
        Column(Modifier.width(250.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            H(stringResource(R.string.guest_welcome), 34.sp, maxLines = 1, minSize = 24.sp)
            if (note.isNotEmpty()) NoteCard(note, size = 15.sp)
            Column(
                Modifier.fillMaxWidth().glass(20.dp).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Lab(stringResource(R.string.guest_bean))
                val b = bean
                if (b != null) {
                    H(b.name, 20.sp, maxLines = 2, minSize = 15.sp)
                    val scope = b.id.toString()
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Tag(BrewPrefs.temp(settings, scope).label, stringResource(R.string.brew_temp_tag))
                    }
                } else {
                    Txt(stringResource(R.string.guest_no_bean), size = 15.sp, color = c.soft)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    LuxeIcon(Icons.Lock, 14.dp, c.mute)
                    Txt(stringResource(R.string.guest_locked), size = 13.sp, color = c.mute, maxLines = 1)
                }
            }
            Spacer(Modifier.weight(1f))
            Ghost(stringResource(R.string.guest_host), height = 44.dp, icon = Icons.Lock) { pinOpen = true }
        }
        /* ----- right: the host's drinks, two rows that scroll sideways ----- */
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Lab(stringResource(R.string.guest_pick))
            GuestGrid(drinks, settings, Modifier.weight(1f).fillMaxWidth(), onDrink)
        }
    }
}

@Composable
private fun GuestGrid(drinks: List<Drink>, settings: Map<String, String>, modifier: Modifier, onDrink: (Drink) -> Unit) {
    val gap = 12.dp
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val rows = if (drinks.size <= 3) 1 else 2
        val colW = if (drinks.size <= 6) (maxWidth - gap * 2) / 3 else (maxWidth - gap * 2) / 3.3f
        val tileH = (maxHeight - gap * (rows - 1)) / rows
        val textW = with(density) { (colW - 28.dp).roundToPx() }
        val names = drinks.map { drinkName(it) }
        val specs = drinks.map { tileSpec(it, savedStrength(settings, it)).text }
        val nameOne = fitOneLine(names, textW, 17.sp, 15.sp)
        val specOne = fitOneLine(specs, textW, 14.sp, 13.sp, heading = false)
        val nameLines = if (nameOne != null) 1 else 2
        val specLines = if (specOne != null) 1 else 2
        val tallest = drinks.maxOfOrNull { glassOf(it).h } ?: 1f
        val stage = tileH.value - 26f - (17f * 1.15f * nameLines) - (14f * 1.25f * specLines) - 24f
        val scale = ((stage - 14f) / tallest).coerceIn(.6f, 1.5f)
        val columns = drinks.chunked(rows)
        Row(Modifier.fillMaxSize().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(gap)) {
            columns.forEachIndexed { ci, col ->
                Column(Modifier.width(colW).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                    col.forEachIndexed { ri, d ->
                        DrinkTile(
                            d, ci * rows + ri, scale, nameOne ?: 16.sp, nameLines, specOne ?: 14.sp, specLines,
                            Modifier.fillMaxWidth().height(tileH),
                            strength = savedStrength(settings, d),
                        ) { onDrink(d) }
                    }
                }
            }
        }
    }
}

/** Four dots and a keypad: the host's PIN. Checked as soon as the fourth digit is in; a wrong one clears with a word. */
@Composable
fun PinPad(check: (String) -> Boolean, onOk: () -> Unit, onCancel: () -> Unit) {
    val c = LocalLuxe.current
    var entered by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    fun type(d: Char) {
        if (entered.length >= 4) return
        entered += d
        wrong = false
        if (entered.length == 4) {
            if (check(entered)) onOk() else { wrong = true; entered = "" }
        }
    }
    Box(
        Modifier.fillMaxSize().press(onClick = onCancel),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.glass(26.dp).press { }.padding(22.dp),
            horizontalArrangement = Arrangement.spacedBy(26.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.width(220.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                H(stringResource(R.string.guest_pin_title), 24.sp, maxLines = 1)
                Txt(stringResource(R.string.guest_pin_body), size = 15.sp, color = c.soft, lineHeight = 20.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    repeat(4) { i ->
                        val on = i < entered.length
                        Box(
                            Modifier.size(16.dp).clip(CircleShape)
                                .background(if (on) c.fill else Color.Transparent)
                                .border(2.dp, if (wrong) c.acc else c.line, CircleShape),
                        )
                    }
                }
                Txt(if (wrong) stringResource(R.string.guest_pin_wrong) else " ", size = 14.sp, weight = FontWeight.Bold, color = c.acc)
                Ghost(stringResource(R.string.ed_cancel), height = 44.dp, onClick = onCancel)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("123", "456", "789", " 0<").forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { k ->
                            if (k == ' ') { Spacer(Modifier.size(58.dp, 52.dp)); return@forEach }
                            val label = if (k == '<') "⌫" else k.toString()
                            Box(
                                Modifier.size(58.dp, 52.dp).glass(16.dp).press {
                                    if (k == '<') { entered = entered.dropLast(1); wrong = false } else type(k)
                                },
                                contentAlignment = Alignment.Center,
                            ) { H(label, 22.sp, tabular = true, maxLines = 1) }
                        }
                    }
                }
            }
        }
    }
}
