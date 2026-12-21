package com.luxe.companion.data

import androidx.annotation.StringRes
import com.luxe.companion.R
import com.luxe.companion.data.machine.BrewTemp
import org.json.JSONObject
import java.time.LocalDate

/** How dark the bag says the coffee is roasted; the manual's _h06 advice maps it to a brew temperature. */
enum class RoastLevel(val key: String, @StringRes val nameRes: Int, val temp: BrewTemp) {
    // Manual: lighter roasts want more heat to extract, darker ones less (HI for light, LO for dark).
    LIGHT("light", R.string.roast_light, BrewTemp.HI),
    MEDIUM("medium", R.string.roast_medium, BrewTemp.M),
    DARK("dark", R.string.roast_dark, BrewTemp.LO),
    ;

    companion object {
        fun of(s: String?): RoastLevel? = entries.firstOrNull { it.key == s?.trim()?.lowercase() }

        /** Lenient read of what a label or a model says: "Medium-dark" and "dunkel" count as dark, "blonde" as light. */
        fun guess(s: String?): RoastLevel? {
            val v = s?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
            of(v)?.let { return it }
            return when {
                listOf("dark", "scur", "dunkel", "tmav", "oscur", "escur", "fonc", "fort", "espresso").any { it in v } -> DARK
                listOf("light", "chiar", "hell", "svět", "svet", "clar", "blond", "cinnamon").any { it in v } -> LIGHT
                listOf("medium", "medi", "mittel", "střed", "stred", "moyen").any { it in v } -> MEDIUM
                else -> null
            }
        }
    }
}

/**
 * What a coffee's bag says, beside the [com.luxe.companion.data.db.BeanEntity] row (no schema change): setting
 * `bean.meta.<id>` = this as JSON. [photo] is a file name under `filesDir/beans` on the phone (`bag_<id>.jpg`), or a
 * `data:image/jpeg;base64,…` thumbnail written by the web app (a backup can carry either).
 */
data class BeanMeta(
    val roaster: String? = null,
    val roastLevel: RoastLevel? = null,
    val origin: String? = null,
    val notes: String? = null,
    val photo: String? = null,
) {
    val isEmpty: Boolean get() = roaster == null && roastLevel == null && origin == null && notes == null && photo == null

    fun toJson(): String = JSONObject().apply {
        roaster?.let { put("roaster", it) }
        roastLevel?.let { put("roastLevel", it.key) }
        origin?.let { put("origin", it) }
        notes?.let { put("notes", it) }
        photo?.let { put("photo", it) }
    }.toString()

    /** Trimmed, length-capped, blanks dropped (what the editor saves). */
    fun clean(): BeanMeta = BeanMeta(
        roaster = roaster.tidy(ROASTER_MAX), roastLevel = roastLevel, origin = origin.tidy(ORIGIN_MAX),
        notes = notes.tidy(NOTES_MAX), photo = photo?.takeIf { it.isNotBlank() },
    )

    companion object {
        const val ROASTER_MAX = 40
        const val ORIGIN_MAX = 60
        const val NOTES_MAX = 140
        const val PHOTO_DIR = "beans"

        fun key(beanId: Long) = "bean.meta.$beanId"
        fun photoName(beanId: Long) = "bag_$beanId.jpg"

        fun fromJson(s: String?): BeanMeta? = s?.let {
            runCatching {
                val o = JSONObject(it)
                fun str(k: String) = if (o.isNull(k)) null else o.optString(k).trim().takeIf { v -> v.isNotEmpty() }
                BeanMeta(str("roaster"), RoastLevel.of(str("roastLevel")), str("origin"), str("notes"), str("photo")).clean()
            }.getOrNull()
        }

        fun of(settings: Map<String, String>, beanId: Long): BeanMeta = fromJson(settings[key(beanId)]) ?: BeanMeta()
    }
}

private fun String?.tidy(max: Int): String? = this?.replace(Regex("\\s+"), " ")?.trim()?.take(max)?.trim()?.takeIf { it.isNotEmpty() }

/**
 * What Gemini read off a bag (BagScanner): every field optional. [roastDate] only when the label prints a real roast
 * date that is not in the future and not older than two years (a best-before date is not a roast date).
 */
data class BagScan(
    val name: String? = null,
    val roaster: String? = null,
    val origin: String? = null,
    val roastLevel: RoastLevel? = null,
    val roastDate: LocalDate? = null,
    val notes: String? = null,
) {
    /** The _h06 temperature the roast level suggests, if the bag says how dark it is. */
    val temp: BrewTemp? get() = roastLevel?.temp

    companion object {
        const val NAME_MAX = 32

        /**
         * The model's JSON answer, checked: a broken or empty answer is null, odd fields are dropped one by one, so a
         * partial read still fills what it can.
         */
        fun parse(text: String?, today: LocalDate = LocalDate.now()): BagScan? = runCatching {
            val raw = text?.trim()?.removePrefix("```json")?.removePrefix("```")?.removeSuffix("```")?.trim() ?: return null
            val o = JSONObject(raw)
            fun str(k: String, max: Int) = if (o.isNull(k)) null else o.optString(k).tidy(max)?.takeUnless { it.equals("null", true) || it == "-" }
            val date = str("roastDate", 10)?.let { s ->
                runCatching { LocalDate.parse(s) }.getOrNull()?.takeIf { s.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) && !it.isAfter(today) && !it.isBefore(today.minusYears(2)) }
            }
            BagScan(
                name = str("name", NAME_MAX),
                roaster = str("roaster", BeanMeta.ROASTER_MAX),
                origin = str("origin", BeanMeta.ORIGIN_MAX),
                roastLevel = RoastLevel.guess(str("roastLevel", 20)),
                roastDate = date,
                notes = str("notes", BeanMeta.NOTES_MAX),
            ).takeIf { it.name != null || it.roaster != null || it.origin != null || it.roastLevel != null || it.roastDate != null || it.notes != null }
        }.getOrNull()
    }
}
