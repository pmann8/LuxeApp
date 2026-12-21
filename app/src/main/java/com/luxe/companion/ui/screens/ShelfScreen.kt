package com.luxe.companion.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.Canvas
import com.luxe.companion.ui.components.tasteColor
import com.luxe.companion.ui.components.drinkName
import com.luxe.companion.data.Taste
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.core
import com.luxe.companion.ui.components.luxeBackground
import com.luxe.companion.ui.components.steel
import com.luxe.companion.ui.components.CtaKnob
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalClock24h
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LocalMachineProfile
import com.luxe.companion.ui.theme.formatClockParts
import com.luxe.companion.ui.theme.formatClockTime
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ShelfScreen(vm: LuxeViewModel) {
    val c = LocalLuxe.current
    val locale = LocalAppLocale.current
    val use24h = LocalClock24h.current
    val profile = LocalMachineProfile.current
    val dateFmt = remember(locale) { DateTimeFormatter.ofPattern("EEEE d MMMM", locale) }
    val bean by vm.activeBean.collectAsState()
    val settings by vm.settings.collectAsState()
    val usualId by vm.usualDrinkId.collectAsState()
    val shots by vm.shots.collectAsState()

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(60_000 - now % 60_000 + 50)
        }
    }
    val minute = now / 60_000
    // Pseudo-random walk inside ±14 × ±9 dp, one step per minute.
    val dx by animateFloatAsState(((minute * 7919 % 29) - 14).toFloat(), tween(4000), label = "dx")
    val dy by animateFloatAsState(((minute * 104729 % 19) - 9).toFloat(), tween(4000), label = "dy")

    val at = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), ZoneId.systemDefault())

    Box(
        Modifier
            .fillMaxSize()
            .luxeBackground(c)
            .background(c.dim),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = dx.dp.toPx()
                    translationY = dy.dp.toPx()
                }
                .padding(start = 84.dp, top = 30.dp, end = 44.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Lab(stringResource(R.string.shelf_label))
                Lab(at.format(dateFmt))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val (clockDigits, clockPeriod) = formatClockParts(at, locale, use24h)
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        H(
                            clockDigits, 128.sp, tabular = true, maxLines = 1,
                            letterSpacing = (-0.05).em,
                        )
                        if (clockPeriod != null) {
                            H(
                                clockPeriod, 34.sp,
                                modifier = Modifier.padding(bottom = 22.dp),
                                color = c.soft, maxLines = 1,
                            )
                        }
                    }
                    val b = bean
                    val scope = BrewPrefs.scope(b)
                    if (b != null) {
                        val day = beanDay(b)
                        Txt(
                            b.name + " · " + (
                                if (day == null) stringResource(R.string.roast_unknown_short)
                                else stringResource(R.string.shelf_day, day, BrewPrefs.BEAN_OK_DAYS)
                                ),
                            Modifier.padding(start = 6.dp), size = 18.sp, color = c.soft, maxLines = 1, minSize = 14.sp,
                        )
                    }
                    // The last shot with its taste as a coloured dot (amber ring: not rated yet).
                    shots.firstOrNull()?.let { last ->
                        val taste = Taste.of(last.taste)
                        Row(
                            Modifier.padding(start = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Canvas(Modifier.size(12.dp)) {
                                if (taste == null) drawCircle(c.acc, radius = size.minDimension / 2f - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
                                else drawCircle(tasteColor(taste, c))
                            }
                            Txt(
                                lastShot(last.atMillis, at.toLocalDate()) + " · " +
                                    (taste?.let { tasteLabel(it) } ?: stringResource(R.string.log_to_rate)).lowercase(),
                                size = 16.sp, color = c.soft, maxLines = 1, minSize = 13.sp,
                            )
                        }
                    }
                    val usual = MachineFacts.drink(usualId)?.takeIf { profile.supports(it) } ?: MachineFacts.defaultDrink(profile)
                    val grind = BrewPrefs.mine(settings, scope, usual.id, profile.grindMax) ?: BrewPrefs.rec(settings, scope, usual.id, profile.grindMax)
                    val temp = BrewPrefs.temp(settings, scope).label
                    Txt(
                        if (grind == null) stringResource(R.string.shelf_usual_nogrind, drinkName(usual), temp)
                        else stringResource(R.string.shelf_usual, drinkName(usual), grind, temp),
                        Modifier.padding(start = 6.dp),
                        size = 15.sp, color = c.mute, maxLines = 1, minSize = 13.sp,
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CtaKnob(76.dp, Icons.Cup, turning = false)
                    Txt(stringResource(R.string.shelf_wake), size = 14.sp, color = c.mute, weight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun lastShot(atMillis: Long, today: LocalDate): String {
    val locale = LocalAppLocale.current
    val use24h = LocalClock24h.current
    val t = LocalDateTime.ofInstant(Instant.ofEpochMilli(atMillis), ZoneId.systemDefault())
    val time = formatClockTime(t, locale, use24h)
    return when (t.toLocalDate()) {
        today -> stringResource(R.string.shelf_last_today, time)
        today.minusDays(1) -> stringResource(R.string.shelf_last_yesterday, time)
        else -> stringResource(R.string.shelf_last_date, roastLabel(t.toLocalDate().toEpochDay(), locale))
    }
}
