package com.luxe.companion.gemini

import com.luxe.companion.data.Taste
import com.luxe.companion.data.machine.BrewTemp
import com.luxe.companion.data.machine.MachineFacts
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** The settings Gemini may move: the three levers the coach knows. */
enum class Lever(val key: String) {
    GRIND("grind"), STRENGTH("strength"), TEMP("temp");

    companion object {
        fun of(s: String?): Lever? = entries.firstOrNull { it.key == s?.trim()?.lowercase() }
    }
}

/** One setting change, checked against the machine: grind 1..grindMax (25 full-size, 60 Mini), intensity 1–3 dots, temperature LO / M / HI. */
data class Change(val lever: Lever, val to: String)

data class Cause(val label: String, val warn: Boolean)

/** A value on its range: the main run against 25–30 s, or the yield against the usual. */
data class Compare(val metric: String, val value: Double, val low: Double, val high: Double)

data class Tip(val text: String, val community: Boolean)

/**
 * Gemini's reading of a shot, made of the pieces of the catalog (canvas "Luxe · video guides and Gemini shot
 * reading", owner approved 2026-12-12). While the answer streams in, pieces not yet arrived are null.
 */
data class ShotReading(
    val agrees: Boolean? = null,
    val reading: String? = null,
    val causes: List<Cause> = emptyList(),
    val change: Change? = null,
    val compare: Compare? = null,
    val tip: Tip? = null,
    val puck: String? = null,
) {
    fun toJson(): String = JSONObject().apply {
        agrees?.let { put("agrees", it) }
        reading?.let { put("reading", it) }
        put("causes", JSONArray().apply { causes.forEach { put(JSONObject().put("label", it.label).put("warn", it.warn)) } })
        change?.let { put("change", JSONObject().put("lever", it.lever.key).put("to", it.to)) }
        compare?.let { put("compare", JSONObject().put("metric", it.metric).put("value", it.value).put("low", it.low).put("high", it.high)) }
        tip?.let { put("tip", JSONObject().put("text", it.text).put("source", if (it.community) "Community" else "Gemini")) }
        puck?.let { put("puck", it) }
    }.toString()

    companion object {
        fun fromJson(s: String?): ShotReading? = s?.let { runCatching { ShotReader.pieces(JSONObject(it)) }.getOrNull() }
    }
}

/** What Google says about a coffee: looked up once per bean and kept (setting `bean.info.<id>`). */
data class BeanInfo(val species: String?, val roast: String?, val origin: String?, val notes: String?, val sources: List<String>) {
    fun toJson(): String = JSONObject().put("species", species).put("roast", roast).put("origin", origin).put("notes", notes)
        .put("sources", JSONArray(sources)).toString()

    /** One line for the shot prompt. */
    fun facts(): String = listOfNotNull(species?.let { "species $it" }, roast?.let { "roast $it" }, origin?.let { "origin $it" }, notes?.let { "notes $it" })
        .joinToString("; ")

    companion object {
        fun fromJson(s: String?): BeanInfo? = s?.let {
            runCatching {
                val j = JSONObject(it)
                val src = j.optJSONArray("sources")
                BeanInfo(j.str("species"), j.str("roast"), j.str("origin"), j.str("notes"), (0 until (src?.length() ?: 0)).map { i -> src!!.getString(i) })
            }.getOrNull()
        }
    }
}

private fun JSONObject.str(k: String): String? = if (isNull(k)) null else optString(k).trim().takeIf { it.isNotEmpty() }

/** The settings of the shot as brewed, to check a change against. */
data class Current(val grind: Int, val strengthDots: Int, val temp: BrewTemp?, val grindMax: Int = MachineFacts.GRIND_COARSEST)

/**
 * The Gemini calls behind the coach's reading: [lookup] (Google Search, once per coffee) and [read] (the shot,
 * streamed, structured). Network calls: run off the main thread. The rule coach answers first and stays: these
 * only add to it, and any failure leaves it alone ([lastError] says why).
 */
object ShotReader {
    /** Same order and limits as the puck check: lite answers in seconds, the larger ones can take long. */
    private val MODELS = listOf(
        "gemini-3.1-flash-lite" to 25_000,
        "gemini-3.5-flash" to 45_000,
        "gemini-flash-latest" to 45_000,
    )

    @Volatile var lastError: String? = null
        private set

    /* ----- the coffee ----- */

    private fun lookupPrompt(name: String, lang: String): String = if (lang == "it") """
        Cerca con Google il caffè in grani «$name». Rispondi in italiano con
        esattamente quattro righe, senza altro testo:
        species: <per esempio "100% arabica", "80% arabica, 20% robusta", oppure "unknown">
        roast: <chiara, media, medio-scura, scura, oppure "unknown">
        origin: <paesi o "miscela", breve, oppure "unknown">
        notes: <aromi dichiarati dal produttore, al massimo sei parole, oppure "unknown">
        Scrivi solo ciò che trovi nelle fonti; se il prodotto non si trova, scrivi "unknown" ovunque.
    """.trimIndent() else """
        Search Google for the whole-bean coffee "$name". Reply in ${com.luxe.companion.ui.theme.langEnglishName(lang)} with
        exactly four lines and no extra text:
        species: <e.g. "100% arabica", "80% arabica, 20% robusta", or "unknown">
        roast: <light, medium, medium-dark, dark, or "unknown">
        origin: <countries or "blend", short, or "unknown">
        notes: <roaster tasting notes, max 6 words, or "unknown">
        Only state what appears in sources; if not found, write "unknown" everywhere.
    """.trimIndent()

    /** Quick connectivity check for a Gemini API key (for Settings). Returns null on success, or an error string. */
    fun testKey(key: String, lang: String = "en"): String? {
        val it = lang == "it"
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", "Reply OK")))))
            .put("generationConfig", JSONObject().put("maxOutputTokens", 4))
            .toString().toByteArray()
        for ((model, _) in MODELS) {
            val res = runCatching { post(model, "generateContent", body, key, 15_000) }.getOrNull()
            if (res is String) return null
            val code = res as? Int
            if (code in setOf(400, 401, 403)) return if (it) "Chiave non valida (HTTP $code)" else "Invalid API key (HTTP $code)"
            if (code == 429) return if (it) "Limite gratuito raggiunto (HTTP 429)" else "Rate limit reached (HTTP 429)"
        }
        return if (it) "Gemini non raggiungibile" else "Cannot reach Gemini"
    }

    /** Species, roast and origin of a coffee from Google Search; null when nothing could be found. */
    fun lookup(name: String, key: String, lang: String = "en"): BeanInfo? {
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", lookupPrompt(name, lang))))))
            .put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
            .put("generationConfig", JSONObject().put("temperature", 0.1).put("thinkingConfig", JSONObject().put("thinkingLevel", "low")))
            .toString().toByteArray()
        for ((model, timeout) in MODELS) {
            val res = runCatching { post(model, "generateContent", body, key, timeout) }.getOrNull()
            if (res !is String) { if (res == 400 || res == 401 || res == 403) return null; continue }
            return runCatching { parseLookup(JSONObject(res)) }.getOrNull()
        }
        return null
    }

    internal fun parseLookup(j: JSONObject): BeanInfo? {
        val cand = j.getJSONArray("candidates").getJSONObject(0)
        val text = textOf(cand)
        val fields = text.lines().mapNotNull { l ->
            val i = l.indexOf(':')
            if (i < 0) null else l.substring(0, i).trim().trimStart('*', '-', ' ').lowercase() to l.substring(i + 1).trim().trim('*', ' ')
        }.toMap()
        fun f(vararg keys: String) = keys.firstNotNullOfOrNull { fields[it] }
            ?.takeUnless { it.isEmpty() || it.lowercase().startsWith("sconosciut") || it.lowercase().startsWith("unknown") }
        val chunks = cand.optJSONObject("groundingMetadata")?.optJSONArray("groundingChunks")
        val sources = (0 until (chunks?.length() ?: 0)).mapNotNull { i ->
            chunks!!.getJSONObject(i).optJSONObject("web")?.let { w -> w.optString("title").ifBlank { w.optString("uri") } }
        }.distinct().take(3)
        val info = BeanInfo(
            f("species", "specie"),
            f("roast", "tostatura"),
            f("origin", "origine"),
            f("notes", "note"),
            sources,
        )
        return info.takeIf { it.species != null || it.roast != null || it.origin != null }
    }

    /* ----- the shot ----- */

    private val SCHEMA: JSONObject = JSONObject(
        """
        {"type":"OBJECT","properties":{
          "agrees":{"type":"BOOLEAN"},
          "reading":{"type":"STRING"},
          "causes":{"type":"ARRAY","items":{"type":"OBJECT","properties":{"label":{"type":"STRING"},"warn":{"type":"BOOLEAN"}},"required":["label","warn"]}},
          "change":{"type":"OBJECT","nullable":true,"properties":{"lever":{"type":"STRING","enum":["grind","strength","temp"]},"to":{"type":"STRING"}},"required":["lever","to"]},
          "compare":{"type":"OBJECT","nullable":true,"properties":{"metric":{"type":"STRING","enum":["time","yield"]},"value":{"type":"NUMBER"},"low":{"type":"NUMBER"},"high":{"type":"NUMBER"}},"required":["metric","value","low","high"]},
          "tip":{"type":"OBJECT","nullable":true,"properties":{"text":{"type":"STRING"},"source":{"type":"STRING","enum":["Gemini","Community"]}},"required":["text","source"]},
          "puck":{"type":"STRING","nullable":true}
        },
        "required":["agrees","reading","causes"],
        "propertyOrdering":["agrees","reading","causes","change","compare","tip","puck"]}
        """.trimIndent(),
    )

    /**
     * Reads the shot described in [prompt], calling [onPartial] each time another piece has arrived.
     * Returns the checked reading, or null ([lastError] says why).
     */
    fun read(
        prompt: String, current: Current, ruleChange: Change?, key: String, lang: String = "en", taste: Taste? = null,
        onPartial: (ShotReading) -> Unit,
    ): ShotReading? {
        val it = lang == "it"
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
            .put(
                "generationConfig",
                JSONObject().put("responseMimeType", "application/json").put("responseSchema", SCHEMA).put("temperature", 0.3)
                    .put("thinkingConfig", JSONObject().put("thinkingLevel", "low")),
            )
            .toString().toByteArray()
        var error = if (it) "nessuna risposta" else "no response"
        for ((model, timeout) in MODELS) {
            var shown = ShotReading()
            val res = runCatching {
                stream(model, body, key, timeout) { text ->
                    val p = partial(text) ?: return@stream
                    if (p != shown) { shown = p; onPartial(p) }
                }
            }
            val out = res.getOrNull()
            if (out is String) {
                val r = runCatching { check(pieces(JSONObject(out)), current, ruleChange, taste) }.getOrNull()
                if (r != null) { lastError = null; return r }
                error = if (it) "risposta non valida" else "invalid response"
                continue
            }
            val code = out as? Int
            error = when (code) {
                null -> if (it) "nessuna risposta in tempo" else "timed out"
                400, 401, 403 -> if (it) "chiave Gemini non valida ($code)" else "invalid Gemini key ($code)"
                429 -> if (it) "limite gratuito raggiunto, riprova più tardi" else "rate limit reached, try again later"
                503 -> if (it) "Gemini occupato, riprova tra poco" else "Gemini busy, try again shortly"
                else -> if (it) "errore Gemini $code" else "Gemini error $code"
            }
            if (code in setOf(400, 401, 403)) break
        }
        lastError = error
        return null
    }

    /**
     * The rules the app enforces on an answer: a reading is required; agreeing drops any change; disagreeing needs
     * one valid change, different from the shot's setting (and from the coach's, or it is agreement after all).
     * The taste leads (owner's log, 2026-12-15: Gemini moved the grind on a balanced shot, and went finer on one
     * bitter shot and coarser on the next): a balanced shot is never changed, and a change must go the way the
     * taste asks (bitter: coarser, more dots = shorter, cooler; sour: the opposite). Null when the answer breaks them.
     */
    internal fun check(r: ShotReading, cur: Current, ruleChange: Change?, taste: Taste? = null): ShotReading? {
        if (r.agrees == null || r.reading.isNullOrBlank()) return null
        val base = r.copy(reading = r.reading.trim().take(240), causes = r.causes.filter { it.label.isNotBlank() }.take(3))
        if (r.agrees) return base.copy(change = null)
        if (taste == Taste.BALANCED) return null
        val ch = r.change?.let { valid(it, cur) }?.takeIf { taste == null || towardTaste(it, cur, taste) } ?: return null
        if (ruleChange != null && ch == ruleChange) return base.copy(agrees = true, change = null)
        return base.copy(change = ch)
    }

    /** Whether [c] moves the way [taste] needs: bitter wants coarser, shorter (more dots) or cooler; sour the opposite. */
    internal fun towardTaste(c: Change, cur: Current, taste: Taste): Boolean {
        val up = when (c.lever) {
            Lever.GRIND -> (c.to.toIntOrNull() ?: return false) > cur.grind
            Lever.STRENGTH -> (c.to.toIntOrNull() ?: return false) > cur.strengthDots
            Lever.TEMP -> BrewTemp.of(c.to).ordinal > (cur.temp ?: MachineFacts.BREW_TEMP_DEFAULT).ordinal
        }
        return when (taste) {
            Taste.BITTER -> if (c.lever == Lever.TEMP) !up else up
            Taste.SOUR -> if (c.lever == Lever.TEMP) up else !up
            Taste.BALANCED -> false
        }
    }

    /** The change in the app's own terms, or null when it is not a setting this machine has or changes nothing. */
    internal fun valid(c: Change, cur: Current): Change? = when (c.lever) {
        Lever.GRIND -> c.to.trim().toIntOrNull()?.takeIf { it in MachineFacts.GRIND_FINEST..cur.grindMax && it != cur.grind }
            ?.let { Change(Lever.GRIND, it.toString()) }
        Lever.STRENGTH -> (c.to.trim().toIntOrNull() ?: c.to.count { it == '•' }.takeIf { it > 0 })
            ?.takeIf { it in 1..3 && it != cur.strengthDots }?.let { Change(Lever.STRENGTH, it.toString()) }
        Lever.TEMP -> when (c.to.trim().uppercase()) {
            "LO", "L", "LOW", "BASSA" -> BrewTemp.LO
            "M", "MEDIUM", "MEDIA" -> BrewTemp.M
            "HI", "H", "HIGH", "ALTA" -> BrewTemp.HI
            else -> null
        }?.takeIf { it != (cur.temp ?: MachineFacts.BREW_TEMP_DEFAULT) }?.let { Change(Lever.TEMP, it.name) }
    }

    internal fun pieces(j: JSONObject): ShotReading {
        val causes = j.optJSONArray("causes")?.let { a ->
            (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { Cause(it.optString("label").trim(), it.optBoolean("warn")) } }
        } ?: emptyList()
        val change = j.optJSONObject("change")?.let { c -> Lever.of(c.optString("lever"))?.let { Change(it, c.optString("to")) } }
        val compare = j.optJSONObject("compare")?.let { c ->
            val v = c.optDouble("value"); val lo = c.optDouble("low"); val hi = c.optDouble("high")
            if (v.isFinite() && lo.isFinite() && hi.isFinite() && hi > lo) Compare(c.optString("metric"), v, lo, hi) else null
        }
        val tip = j.optJSONObject("tip")?.let { t -> t.optString("text").trim().takeIf { it.isNotEmpty() }?.let { Tip(it, t.optString("source") == "Community") } }
        return ShotReading(
            agrees = if (j.has("agrees") && !j.isNull("agrees")) j.optBoolean("agrees") else null,
            reading = j.str("reading"),
            causes = causes,
            change = change,
            compare = compare,
            tip = tip,
            puck = j.str("puck"),
        )
    }

    /**
     * The pieces complete so far in a JSON object still arriving: the text up to the last top-level value that
     * has closed, closed with "}". Null before the first one.
     */
    internal fun partial(text: String): ShotReading? {
        val start = text.indexOf('{').takeIf { it >= 0 } ?: return null
        var depth = 0
        var inStr = false
        var esc = false
        var lastEnd = -1
        for (i in start until text.length) {
            val ch = text[i]
            if (inStr) {
                if (esc) esc = false else if (ch == '\\') esc = true else if (ch == '"') inStr = false
                continue
            }
            when (ch) {
                '"' -> inStr = true
                '{', '[' -> depth++
                '}', ']' -> { depth--; if (depth == 0) return runCatching { pieces(JSONObject(text.substring(start, i + 1))) }.getOrNull() }
                ',' -> if (depth == 1) lastEnd = i
            }
        }
        if (lastEnd < 0) return null
        return runCatching { pieces(JSONObject(text.substring(start, lastEnd) + "}")) }.getOrNull()
    }

    /* ----- HTTP ----- */

    private fun textOf(cand: JSONObject): String {
        val parts = cand.optJSONObject("content")?.optJSONArray("parts") ?: return ""
        return (0 until parts.length()).map { parts.getJSONObject(it) }.filter { !it.optBoolean("thought") }.joinToString("") { it.optString("text") }
    }

    /** One request: the response body, or the HTTP status when it failed. */
    private fun post(model: String, method: String, body: ByteArray, key: String, timeout: Int): Any {
        val conn = open(model, method, key, timeout)
        conn.outputStream.use { it.write(body) }
        if (conn.responseCode != 200) return conn.responseCode
        return conn.inputStream.bufferedReader().readText()
    }

    /** A streamed request (server-sent events): [onText] gets all the text so far after each chunk; returns it all, or the status. */
    private fun stream(model: String, body: ByteArray, key: String, timeout: Int, onText: (String) -> Unit): Any {
        val conn = open(model, "streamGenerateContent?alt=sse", key, timeout)
        conn.outputStream.use { it.write(body) }
        if (conn.responseCode != 200) return conn.responseCode
        val sb = StringBuilder()
        conn.inputStream.bufferedReader().useLines { lines ->
            for (line in lines) {
                if (!line.startsWith("data:")) continue
                val j = runCatching { JSONObject(line.removePrefix("data:").trim()) }.getOrNull() ?: continue
                val cand = j.optJSONArray("candidates")?.optJSONObject(0) ?: continue
                val t = textOf(cand)
                if (t.isNotEmpty()) { sb.append(t); onText(sb.toString()) }
            }
        }
        return sb.toString()
    }

    private fun open(model: String, method: String, key: String, timeout: Int): HttpURLConnection {
        val conn = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:$method").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 15_000
        conn.readTimeout = timeout
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("x-goog-api-key", key)
        return conn
    }
}
