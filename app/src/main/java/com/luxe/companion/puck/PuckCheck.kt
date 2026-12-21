package com.luxe.companion.puck

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * One analysed photo: a short headline, check lines ("+" ok, "!" warning, first character) and,
 * from Gemini, the puck's class ([com.luxe.companion.data.PuckIssue] key) for the coach.
 */
class PuckResult(val verdict: String, val checks: List<String>, val source: String, val issue: String? = null)

/**
 * Puck checks. The manual has no puck criteria, so every rule here is ours (or Gemini's):
 * - on the device: is the photo usable at all (exposure, sharpness);
 * - with a Gemini key: a verdict on the puck itself, using the rules in [prompt].
 */
object PuckCheck {
    /**
     * Free-tier models with image input, tried in order. gemini-2.5-flash is closed to new keys
     * (404, 2026-11); "latest" follows Google's current Flash, the others cover a busy (503) or retired one.
     */
    private val MODELS = listOf(
        // Measured 2026-11-12 on a real puck photo: lite answers in ~2 s every time, 3.5 Flash took
        // 12–200 s under load and flash-latest was often "busy". So lite first, each with a time limit.
        "gemini-3.1-flash-lite" to 25_000,
        "gemini-3.5-flash" to 45_000,
        "gemini-flash-latest" to 45_000,
    )

    /** Why the last Gemini call failed (shown under the on-device checks), null after a success. */
    @Volatile var lastError: String? = null
        private set

    fun basic(file: File, lang: String = "en"): PuckResult {
        val it = lang == "it"
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, opts)
        var sample = 1
        while (maxOf(opts.outWidth, opts.outHeight) / (sample * 2) >= 320) sample *= 2
        val bmp = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return PuckResult(
                if (it) "Foto non leggibile" else "Unreadable photo",
                listOf(if (it) "!Il file ricevuto non è un'immagine valida" else "!The uploaded file is not a valid image"),
                "device",
            )
        val (mean, sharp) = stats(bmp)
        bmp.recycle()
        val checks = buildList {
            add(
                when {
                    mean < 45 -> if (it) "!Foto troppo scura: accendi una luce" else "!Photo too dark: add light"
                    mean > 215 -> if (it) "!Foto troppo chiara o con riflessi" else "!Photo too bright or washed out"
                    else -> if (it) "+Esposizione buona" else "+Good exposure"
                },
            )
            add(
                if (sharp < 60) {
                    if (it) "!Foto mossa o sfocata: riprova più fermo" else "!Blurry photo: hold steadier and retry"
                } else {
                    if (it) "+Foto nitida" else "+Sharp focus"
                },
            )
        }
        val ok = checks.all { it.startsWith("+") }
        return PuckResult(
            if (ok) (if (it) "Foto ricevuta" else "Photo received") else (if (it) "Rifai la foto" else "Retake photo"),
            checks,
            "device",
        )
    }

    /** Mean luminance (0..255) and variance of the Laplacian (sharpness) on a small grey copy. */
    private fun stats(b: Bitmap): Pair<Double, Double> {
        val w = b.width
        val h = b.height
        val px = IntArray(w * h)
        b.getPixels(px, 0, w, 0, 0, w, h)
        val g = DoubleArray(px.size) { i ->
            val p = px[i]
            .299 * (p shr 16 and 0xFF) + .587 * (p shr 8 and 0xFF) + .114 * (p and 0xFF)
        }
        val mean = g.average()
        var sum = 0.0
        var sum2 = 0.0
        var n = 0
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            val lap = g[i - 1] + g[i + 1] + g[i - w] + g[i + w] - 4 * g[i]
            sum += lap
            sum2 += lap * lap
            n++
        }
        val m = sum / n
        return mean to (sum2 / n - m * m)
    }

    private fun prompt(stage: String, context: String, lang: String): String {
        val outLang = com.luxe.companion.ui.theme.langEnglishName(lang)
        return """
You are an espresso specialist. Inspect this portafilter photo (Ninja Luxe Café machine).
Stage: ${if (stage == "before") "BEFORE brewing, ground and tamped coffee bed" else "AFTER brewing, spent espresso puck"}.
Context: $context
Judge only what is visible. Criteria ${if (stage == "before")
            "before: flat level surface, even tamp, clean basket rim with no loose grounds, no clumps or cracks."
        else
            "after: compact intact puck, no channeling pinholes or craters, no cracks, even colour, no standing water (some water on top of a quad/Luxe basket is normal per manual)."}
If the context describes the shot, connect what you see to the numbers (e.g. muddy/wet puck + slow shot: grind too fine; holes/cracks + fast shot: channeling) and use one check for the main takeaway. Never invent facts not visible.
If the photo does not show a portafilter, say so.
Classify the puck in "issue" using a single word:
- "ok": ${if (stage == "before") "flat surface, even tamp, clean rim" else "compact intact puck, no holes or cracks, even colour"};
- "channeling": holes, pinholes, cracks or gaps pulled away from the basket wall;
- "uneven": tilted or unlevel tamp, grounds piled on one side, loose coffee on the rim;
- "wet": muddy puck or standing water on top${if (stage == "after") " (some water on a quad/Luxe basket is normal: do not use wet for that)" else ""};
- "unclear": photo does not allow judgement.
Reply in JSON only, with all user-facing text in $outLang: {"verdict": "2-4 word title in $outLang, max 28 chars", "issue": "ok|channeling|uneven|wet|unclear", "checks": [{"ok": true|false, "text": "short $outLang phrase, max 6 words, use clock position if helpful"}]} with 3-5 checks.
""".trimIndent()
    }

    /** Gemini verdict. Network call: run off the main thread. Null on any failure ([lastError] says why). */
    fun gemini(file: File, stage: String, context: String, key: String, lang: String = "en"): PuckResult? {
        val it = lang == "it"
        val img = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
        val body = JSONObject()
            .put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray()
                            .put(JSONObject().put("text", prompt(stage, context, lang)))
                            .put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", img))),
                    ),
                ),
            )
            .put(
                "generationConfig",
                JSONObject().put("response_mime_type", "application/json").put("temperature", 0.2)
                    // Low thinking: a short visual check does not need long reasoning, and it cut 80 s to 3 s.
                    .put("thinkingConfig", JSONObject().put("thinkingLevel", "low")),
            )
            .toString().toByteArray()
        var error = if (it) "nessuna risposta" else "no response"
        for (attempt in 0 until 2) {
          if (attempt > 0) Thread.sleep(3_000)
          for ((model, timeout) in MODELS) {
            val r = runCatching { call(model, body, key, timeout, it) }
            val res = r.getOrNull()
            if (res is PuckResult) { lastError = null; return res }
            val code = res as? Int
            error = when (code) {
                null -> if (it) "nessuna risposta in tempo" else "timed out"
                400, 401, 403 -> if (it) "chiave Gemini non valida ($code)" else "invalid Gemini key ($code)"
                429 -> if (it) "limite gratuito raggiunto, riprova più tardi" else "rate limit reached, try again later"
                503 -> if (it) "Gemini occupato, riprova tra poco" else "Gemini busy, try again shortly"
                else -> if (it) "errore Gemini $code" else "Gemini error $code"
            }
            if (code in setOf(400, 401, 403)) { lastError = error; return null }
          }
        }
        lastError = error
        return null
    }

    /** One request: a [PuckResult], or the HTTP status when it failed. */
    private fun call(model: String, body: ByteArray, key: String, timeout: Int, italian: Boolean): Any {
        val conn = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 15_000
        conn.readTimeout = timeout
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("x-goog-api-key", key)
        conn.outputStream.use { it.write(body) }
        if (conn.responseCode != 200) return conn.responseCode
        val text = JSONObject(conn.inputStream.bufferedReader().readText())
            .getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
        val j = JSONObject(text)
        val arr = j.getJSONArray("checks")
        val checks = (0 until arr.length()).map { i ->
            val c = arr.getJSONObject(i)
            (if (c.optBoolean("ok")) "+" else "!") + c.optString("text")
        }
        val issue = j.optString("issue").lowercase().trim().takeIf { it in setOf("ok", "channeling", "uneven", "wet", "unclear") }
        return PuckResult(j.optString("verdict", if (italian) "Verdetto" else "Verdict"), checks, "gemini", issue)
    }
}
