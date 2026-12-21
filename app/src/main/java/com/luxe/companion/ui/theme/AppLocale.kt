package com.luxe.companion.ui.theme

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.core.content.ContextCompat
import com.luxe.companion.data.machine.MachineProfile
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAccessor
import java.util.Locale

/** Active UI locale (Locale.ITALY or Locale.US), synced with the in-app language picker. */
val LocalAppLocale = staticCompositionLocalOf<Locale> { Locale.US }

/** Whether clock times display in 24-hour format (from Settings → App, defaulting to Android's system clock format). */
val LocalClock24h = staticCompositionLocalOf { true }

/** Active Ninja Luxe Café hardware profile (model + region + basket/unit overrides). */
val LocalMachineProfile = staticCompositionLocalOf { MachineProfile() }

/** Whether Android RECORD_AUDIO runtime permission is currently granted. */
val LocalMicGranted = staticCompositionLocalOf { false }

/** Triggers the runtime RECORD_AUDIO permission request from any screen. */
val LocalRequestMic = staticCompositionLocalOf<() -> Unit> { {} }

fun appLocaleFor(langCode: String): Locale = when (langCode) {
    "it" -> Locale.ITALY
    "de" -> Locale.GERMANY
    "cs" -> Locale.forLanguageTag("cs-CZ")
    "es" -> Locale.forLanguageTag("es-ES")
    "pt" -> Locale.forLanguageTag("pt-PT")
    "fr" -> Locale.FRANCE
    else -> Locale.US
}

fun langEnglishName(langCode: String): String = when (langCode) {
    "it" -> "Italian"
    "de" -> "German"
    "cs" -> "Czech"
    "es" -> "Spanish"
    "pt" -> "Portuguese"
    "fr" -> "French"
    else -> "English"
}

/** Locale for numbers formatted outside composition (decimal comma in Italian, point in English). Set by MainActivity. */
@Volatile var numberLocale: Locale = Locale.US

fun localizedContext(base: Context, langCode: String): Context {
    val locale = appLocaleFor(langCode)
    val cfg = Configuration(base.resources.configuration)
    cfg.setLocale(locale)
    return base.createConfigurationContext(cfg)
}

fun hasMicPermission(ctx: Context): Boolean =
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

/** Formats a clock time as "14:05" (24h) or "2:05 PM" (12h). */
fun formatClockTime(time: TemporalAccessor, locale: Locale, use24h: Boolean): String =
    DateTimeFormatter.ofPattern(if (use24h) "HH:mm" else "h:mm a", locale).format(time)

/** Splits the standby clock into main digits ("14:05" / "2:05") and optional AM/PM marker (null in 24h). */
fun formatClockParts(time: TemporalAccessor, locale: Locale, use24h: Boolean): Pair<String, String?> =
    if (use24h) DateTimeFormatter.ofPattern("HH:mm", locale).format(time) to null
    else DateTimeFormatter.ofPattern("h:mm", locale).format(time) to
        DateTimeFormatter.ofPattern("a", locale).format(time)
