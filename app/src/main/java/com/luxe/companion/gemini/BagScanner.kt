package com.luxe.companion.gemini

import android.util.Base64
import com.luxe.companion.data.BagScan
import com.luxe.companion.ui.theme.langEnglishName
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

/**
 * Reads a coffee bag's label with Gemini (photo → name, roaster, origin, roast level, roast date, notes). Same model
 * cascade and time limits as the puck check; a strict responseSchema, and [BagScan.parse] checks the answer again.
 * Without a key the editor never calls this: the photo is kept as the bag's thumbnail only.
 */
object BagScanner {
    private val MODELS = listOf(
        "gemini-3.1-flash-lite" to 25_000,
        "gemini-3.5-flash" to 45_000,
        "gemini-flash-latest" to 45_000,
    )

    /** Why a scan gave nothing; the editor shows one sentence per reason. */
    enum class Failure { KEY, LIMIT, BUSY, TIMEOUT, UNREADABLE, ERROR }

    class Outcome(val scan: BagScan?, val failure: Failure?)

    internal fun prompt(lang: String, today: LocalDate): String {
        val out = langEnglishName(lang)
        return """
You read the label of a bag of coffee beans in this photo. Today is $today.
Fill the JSON fields only from what is printed on the bag; use null for anything not printed. Never guess.
- name: the coffee's product name as printed (not the roaster), at most 32 characters.
- roaster: the roaster or brand.
- origin: countries or regions, or "blend" in $out when it is a blend without origins.
- roastLevel: "light", "medium" or "dark" only if the bag states it (words, a scale or "espresso roast" = dark); else null.
- roastDate: the ROAST date as YYYY-MM-DD, only if printed as a roast date ("roasted on", "tostato il", "geröstet am"…). A best-before / expiry date is NOT a roast date: null.
- notes: the tasting notes printed on the bag, comma separated, at most 6 short items, in $out.
If the photo shows no coffee bag, return every field as null.
""".trimIndent()
    }

    internal fun schema(): JSONObject {
        fun str(desc: String) = JSONObject().put("type", "string").put("nullable", true).put("description", desc)
        val props = JSONObject()
            .put("name", str("product name"))
            .put("roaster", str("roaster or brand"))
            .put("origin", str("origin"))
            .put("roastLevel", JSONObject().put("type", "string").put("nullable", true).put("enum", JSONArray(listOf("light", "medium", "dark"))))
            .put("roastDate", str("YYYY-MM-DD or null"))
            .put("notes", str("tasting notes"))
        return JSONObject().put("type", "object").put("properties", props)
            .put("required", JSONArray(listOf("name", "roaster", "origin", "roastLevel", "roastDate", "notes")))
            .put("propertyOrdering", JSONArray(listOf("name", "roaster", "origin", "roastLevel", "roastDate", "notes")))
    }

    internal fun body(jpeg: ByteArray, lang: String, today: LocalDate): ByteArray = JSONObject()
        .put(
            "contents",
            JSONArray().put(
                JSONObject().put(
                    "parts",
                    JSONArray()
                        .put(JSONObject().put("text", prompt(lang, today)))
                        .put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", Base64.encodeToString(jpeg, Base64.NO_WRAP)))),
                ),
            ),
        )
        .put(
            "generationConfig",
            JSONObject().put("response_mime_type", "application/json").put("response_schema", schema())
                .put("temperature", 0.1).put("thinkingConfig", JSONObject().put("thinkingLevel", "low")),
        )
        .toString().toByteArray()

    /** Network call: run off the main thread. */
    fun scan(photo: File, key: String, lang: String, today: LocalDate = LocalDate.now()): Outcome {
        val body = body(photo.readBytes(), lang, today)
        var failure = Failure.TIMEOUT
        for (attempt in 0 until 2) {
            if (attempt > 0) Thread.sleep(3_000)
            for ((model, timeout) in MODELS) {
                val res = runCatching { call(model, body, key, timeout) }.getOrNull()
                if (res is String) {
                    val scan = BagScan.parse(res, today)
                    // A readable answer with nothing in it means the label could not be read: the next model will not do better.
                    return Outcome(scan, if (scan == null) Failure.UNREADABLE else null)
                }
                failure = when (res as? Int) {
                    null -> Failure.TIMEOUT
                    400, 401, 403 -> return Outcome(null, Failure.KEY)
                    429 -> Failure.LIMIT
                    503 -> Failure.BUSY
                    else -> Failure.ERROR
                }
            }
        }
        return Outcome(null, failure)
    }

    /** The answer's text, or the HTTP status when it failed. */
    private fun call(model: String, body: ByteArray, key: String, timeout: Int): Any {
        val conn = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 15_000
        conn.readTimeout = timeout
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("x-goog-api-key", key)
        conn.outputStream.use { it.write(body) }
        if (conn.responseCode != 200) return conn.responseCode
        return textOf(conn.inputStream.bufferedReader().readText())
    }

    /** The non-thought text of the first candidate ("" when there is none). */
    internal fun textOf(response: String): String {
        val parts = JSONObject(response).optJSONArray("candidates")?.optJSONObject(0)
            ?.optJSONObject("content")?.optJSONArray("parts") ?: return ""
        return (0 until parts.length()).map { parts.getJSONObject(it) }.filter { !it.optBoolean("thought") }.joinToString("") { it.optString("text") }
    }
}
