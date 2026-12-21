package com.luxe.companion.data

import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.MachineProfile
import org.json.JSONArray
import org.json.JSONObject
import java.util.Base64

/**
 * Guest / AirBnB mode: the host picks the drinks a guest may make, locks the dial-in settings, and leaves a PIN to get
 * back out. Everything sits in the `setting` table (no schema change): [ON] "on"/"off", [PIN] 4 digits ("0000" until
 * set), [DRINKS] comma-separated drink ids, [NOTE] a short welcome line.
 *
 * The countertop QR menu carries the host's read-only setup to any phone as `…/Luxe/#guest=<payload>`: base64url of a
 * small JSON (same format as web/src/guest.ts, so the web app opens what the dock encodes).
 */
object Guest {
    const val ON = "guest.on"
    const val PIN = "guest.pin"
    const val DRINKS = "guest.drinks"
    const val NOTE = "guest.note"
    const val DEFAULT_PIN = "0000"
    const val URL_BASE = "https://davidmarinangeli.github.io/Luxe/"
    const val NOTE_MAX = 140
    /** Back to the guest home after this long without a touch. */
    const val IDLE_MS = 120_000L
    private const val VERSION = 1
    private const val MAX_PAYLOAD = 4_000
    private val LANGS = setOf("en", "it", "de", "cs", "es", "pt", "fr")
    private val TEMPS = setOf("LO", "M", "HI")
    private val ID = Regex("^[a-z0-9_]{1,40}$")

    /** What a guest gets when the host has not picked: the everyday drinks this machine makes. */
    val STARTERS = listOf(
        "espresso_single", "espresso_double", "americano_single", "americano_double",
        "recipe_cappuccino", "recipe_latte", "cr_spanish_latte",
    )

    fun isOn(s: Map<String, String>) = s[ON] == "on"

    /** Settings a guest must not change: the host's grind, intensity and brew temperature. */
    fun isLockedKey(key: String) = key.startsWith("grind.") || key.startsWith("strength.") || key.startsWith("temp.") ||
        key.startsWith("good.") || key.startsWith("recipe.single.")

    fun validPin(pin: String?) = pin != null && pin.length == 4 && pin.all { it in '0'..'9' }
    fun pinOf(s: Map<String, String>): String = s[PIN]?.takeIf(::validPin) ?: DEFAULT_PIN
    fun checkPin(stored: String?, entered: String) = validPin(entered) && entered == (stored?.takeIf(::validPin) ?: DEFAULT_PIN)

    fun defaultDrinks(p: MachineProfile): List<String> = STARTERS.filter { id -> drink(id)?.let(p::supports) == true }

    /** The host's picks that this machine makes, in the order given; the starters when none is set or none is left. */
    fun allowedDrinks(csv: String?, p: MachineProfile): List<String> {
        val picked = csv.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            .filter { id -> drink(id)?.let(p::supports) == true }
        return picked.ifEmpty { defaultDrinks(p) }
    }

    fun toggle(csv: String?, p: MachineProfile, id: String): String {
        val now = allowedDrinks(csv, p)
        return (if (id in now) now - id else now + id).joinToString(",")
    }

    private fun drink(id: String) = MachineFacts.drink(id)

    /** The host's setup as a guest reads it: machine, language, the coffee in the hopper and its settings per drink. */
    data class Config(
        val model: String,
        val region: String,
        val lang: String,
        val bean: String?,
        /** Grind per espresso drink the allowed drinks brew (the host's own grind). */
        val grind: Map<String, Int>,
        val strength: Map<String, Int>,
        val temp: String?,
        val drinks: List<String>,
        val note: String,
    )

    fun encode(c: Config): String {
        val j = JSONObject()
            .put("v", VERSION).put("m", c.model).put("r", c.region).put("l", c.lang)
        c.bean?.let { j.put("b", it) }
        if (c.grind.isNotEmpty()) j.put("g", JSONObject().apply { c.grind.forEach { (k, v) -> put(k, v) } })
        if (c.strength.isNotEmpty()) j.put("s", JSONObject().apply { c.strength.forEach { (k, v) -> put(k, v) } })
        c.temp?.let { j.put("t", it) }
        j.put("d", JSONArray(c.drinks))
        if (c.note.isNotBlank()) j.put("n", c.note.trim())
        return b64(j.toString())
    }

    /** The config in a payload, or null when it is not one (bad base64, bad JSON, wrong version, nonsense values). */
    fun decode(payload: String?): Config? {
        if (payload.isNullOrBlank() || payload.length > MAX_PAYLOAD) return null
        return runCatching {
            val j = JSONObject(unb64(payload.trim()))
            if (j.optInt("v") != VERSION) return null
            val model = j.optString("m").takeIf { it.matches(Regex("^[a-z0-9]{2,8}$")) } ?: return null
            val region = j.optString("r").takeIf { it == "eu" || it == "us" } ?: "eu"
            val lang = j.optString("l").takeIf { it in LANGS } ?: "en"
            val bean = j.optString("b").trim().take(60).ifEmpty { null }
            fun ints(key: String, range: IntRange) = j.optJSONObject(key)?.let { o ->
                o.keys().asSequence().filter { it.matches(ID) }.mapNotNull { k ->
                    (o.opt(k) as? Number)?.toInt()?.takeIf { it in range }?.let { k to it }
                }.toMap()
            }.orEmpty()
            val drinks = j.optJSONArray("d")?.let { a -> (0 until a.length()).mapNotNull { a.opt(it) as? String }.filter { it.matches(ID) } }
                .orEmpty().distinct().take(40)
            Config(
                model, region, lang, bean, ints("g", 1..60), ints("s", 1..3),
                j.optString("t").takeIf { it in TEMPS }, drinks, j.optString("n").trim().take(NOTE_MAX * 2),
            )
        }.getOrNull()
    }

    fun url(c: Config) = "$URL_BASE#guest=${encode(c)}"

    /** The host's setup now: [drinks] allowed, grinds and intensities of the espressos they brew, the coffee's temperature. */
    fun configOf(s: Map<String, String>, p: MachineProfile, lang: String, beanId: Long?, beanName: String?): Config {
        val drinks = allowedDrinks(s[DRINKS], p)
        val scope = beanId?.toString() ?: "none"
        val espressos = drinks.mapNotNull { id ->
            val d = drink(id) ?: return@mapNotNull null
            when {
                d.hasBrewGuide -> d.id
                else -> (d.recipe?.base ?: d.community?.base)?.takeIf { MachineFacts.drink(it)?.hasBrewGuide == true }
            }
        }.distinct()
        val grind = espressos.mapNotNull { id ->
            (BrewPrefs.mine(s, scope, id, p.grindMax) ?: BrewPrefs.rec(s, scope, id, p.grindMax))?.let { id to it }
        }.toMap()
        val strength = espressos.mapNotNull { id -> s["strength.$id"]?.toIntOrNull()?.takeIf { it in 1..3 }?.let { id to it } }.toMap()
        return Config(
            p.model.id, p.region.id, lang, beanName, grind, strength, s[BrewPrefs.tempKey(scope)],
            drinks, s[NOTE].orEmpty().take(NOTE_MAX),
        )
    }

    internal fun b64(text: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(text.toByteArray(Charsets.UTF_8))
    internal fun unb64(text: String) = String(Base64.getUrlDecoder().decode(text.trimEnd('=')), Charsets.UTF_8)
}
