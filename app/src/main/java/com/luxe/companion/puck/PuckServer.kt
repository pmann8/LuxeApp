package com.luxe.companion.puck

import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread
import org.json.JSONObject

/**
 * Tiny HTTP server on the local Wi-Fi for puck photos (decided direction in CLAUDE.md).
 *
 * The dock shows a QR code with `http://<lan ip>:PORT/p/<token>`. The owner scans it with the
 * Pixel's camera; the page (served from here) opens the rear camera through a file input,
 * shrinks the photo in the browser and POSTs the JPEG to `/u/<token>`. Each token is tied to one
 * stage (before/after), works once and expires after [TOKEN_TTL_MS]. No app on the Pixel.
 * Runs only while the puck screen is open.
 *
 * Every page is the companion web build (`web/companion.html`, same design system as the app and the web app),
 * served from the APK's assets under `/a/`. After an upload the page polls `/s/<token>`: the dock reports the
 * puck verdict, or the key test, there with [report].
 */
class PuckServer(
    private val dir: File,
    private val clipsDir: File = File(dir.parentFile ?: dir, "clips"),
    private val langProvider: () -> String = { "en" },
    /** Files under the APK's assets (the companion build), null when missing. */
    private val asset: (String) -> ByteArray? = { null },
    private val onKey: (token: String, key: String) -> Unit = { _, _ -> },
    private val onClip: (model: String, name: String) -> Unit = { _, _ -> },
    /** A puck upload started (true) or broke off before a photo came of it (false). */
    private val onIncoming: (Boolean) -> Unit = {},
    /** The address the QR codes point at: the Wi-Fi one (tests pass the loopback). */
    private val address: () -> String? = { lanAddress() },
    private val onPhoto: (token: String, stage: String, file: File) -> Unit,
) {
    private class Token(val stage: String, val created: Long)
    private class Status(val json: String, val at: Long)

    private val tokens = ConcurrentHashMap<String, Token>()
    /** What the dock made of an upload, by the token it came with: read by the page at `/s/<token>`. */
    private val statuses = ConcurrentHashMap<String, Status>()

    /** The dock's answer for the upload made with [token] (JSON with a `state`), shown on the phone's page. */
    fun report(token: String, json: JSONObject) {
        statuses.entries.removeIf { System.currentTimeMillis() - it.value.at > TOKEN_TTL_MS }
        statuses[token] = Status(json.toString(), System.currentTimeMillis())
    }
    private var socket: ServerSocket? = null
    private val random = SecureRandom()

    val running: Boolean get() = socket?.isClosed == false

    fun start() {
        if (running) return
        val s = runCatching { ServerSocket(PORT) }.getOrNull() ?: return
        socket = s
        thread(name = "puck-server", isDaemon = true) {
            while (!s.isClosed) {
                val client = try { s.accept() } catch (_: SocketException) { break }
                thread(name = "puck-client", isDaemon = true) { runCatching { handle(client) }; runCatching { client.close() } }
            }
        }
    }

    fun stop() {
        runCatching { socket?.close() }
        socket = null
        tokens.clear()
        statuses.clear()
    }

    /** New one-time upload URL for [stage], or null without a Wi-Fi address. */
    fun newUrl(stage: String): String? {
        val ip = address() ?: return null
        tokens.entries.removeIf { it.value.stage == stage }
        val bytes = ByteArray(9).also { random.nextBytes(it) }
        val t = bytes.joinToString("") { "%02x".format(it) }
        tokens[t] = Token(stage, System.currentTimeMillis())
        return "http://$ip:$PORT/p/$t"
    }

    /** New one-time URL to paste a Gemini API key from a pocket phone over local Wi-Fi. */
    fun newKeyUrl(): String? {
        val ip = address() ?: return null
        tokens.entries.removeIf { it.value.stage == STAGE_KEY }
        val bytes = ByteArray(9).also { random.nextBytes(it) }
        val t = bytes.joinToString("") { "%02x".format(it) }
        tokens[t] = Token(STAGE_KEY, System.currentTimeMillis())
        return "http://$ip:$PORT/k/$t"
    }

    /** Multi-file upload URL (15 min TTL, easy 4-digit PIN) to push step video clips + posters over Wi-Fi. */
    fun newClipsUrl(modelId: String): String? {
        val ip = address() ?: return null
        val stage = "$STAGE_CLIPS$modelId"
        tokens.entries.removeIf { it.value.stage.startsWith(STAGE_CLIPS) }
        val pin = "%04d".format(random.nextInt(10_000))
        tokens[pin] = Token(stage, System.currentTimeMillis())
        return "http://$ip:$PORT/c/$pin"
    }

    private fun valid(token: String): Token? {
        val t = tokens[token] ?: return null
        if (System.currentTimeMillis() - t.created > TOKEN_TTL_MS) { tokens.remove(token); return null }
        return t
    }

    private fun handle(client: Socket) {
        client.soTimeout = 30_000
        val input = BufferedInputStream(client.getInputStream())
        val out = client.getOutputStream()
        val request = readLine(input) ?: return
        val headers = mutableMapOf<String, String>()
        while (true) {
            val line = readLine(input) ?: return
            if (line.isEmpty()) break
            val i = line.indexOf(':')
            if (i > 0) headers[line.substring(0, i).trim().lowercase()] = line.substring(i + 1).trim()
        }
        val parts = request.split(" ")
        if (parts.size < 2) return respond(out, 400, "text/plain", "bad request")
        val method = parts[0]
        val rawPath = parts[1]
        val path = rawPath.substringBefore('?')
        val query = rawPath.substringAfter('?', "")
        when {
            // Connectivity check: http://<dock>:8765/ answers while the puck screen is open.
            method == "GET" && path == "/" -> companion(out, 200, JSONObject().put("kind", "home"))
            method == "GET" && path.startsWith("/a/") -> serveAsset(out, path.removePrefix("/a/"))
            method == "GET" && path.startsWith("/s/") -> {
                val st = statuses[path.removePrefix("/s/")]
                if (st == null) respond(out, 404, "application/json", """{"state":"unknown"}""")
                else respond(out, 200, "application/json", st.json)
            }
            method == "GET" && path.startsWith("/c/") -> {
                val token = path.removePrefix("/c/")
                val t = valid(token)?.takeIf { it.stage.startsWith(STAGE_CLIPS) }
                    ?: return companion(out, 410, JSONObject().put("kind", "expired").put("what", "clips"))
                val model = t.stage.removePrefix(STAGE_CLIPS)
                companion(out, 200, JSONObject().put("kind", "clips").put("token", token).put("model", model))
            }
            method == "POST" && path.startsWith("/c/") -> {
                val token = path.removePrefix("/c/")
                val t = valid(token)?.takeIf { it.stage.startsWith(STAGE_CLIPS) }
                    ?: return respond(out, 410, "application/json", """{"ok":false,"error":"expired"}""")
                val model = t.stage.removePrefix(STAGE_CLIPS)
                val fileName = query.split('&')
                    .firstOrNull { it.startsWith("file=") }
                    ?.substringAfter("file=")
                    ?.let { java.net.URLDecoder.decode(it, "UTF-8") }
                    ?.trim()
                    .orEmpty()
                if (!CLIP_NAME.matches(fileName)) return respond(out, 400, "text/plain", "invalid clip filename")
                val length = headers["content-length"]?.toIntOrNull() ?: return respond(out, 411, "text/plain", "length required")
                if (length <= 0 || length > MAX_CLIP_BYTES) return respond(out, 413, "text/plain", "too large")
                val bytes = readFully(input, length) ?: return respond(out, 400, "text/plain", "short body")
                val targetDir = File(clipsDir, model).apply { mkdirs() }
                val tmp = File(targetDir, "$fileName.part")
                val dest = File(targetDir, fileName)
                tmp.writeBytes(bytes)
                if (!tmp.renameTo(dest)) { dest.writeBytes(bytes); tmp.delete() }
                respond(out, 200, "application/json", """{"ok":true,"file":"$fileName"}""")
                onClip(model, fileName)
            }
            method == "GET" && path.startsWith("/k/") -> {
                val token = path.removePrefix("/k/")
                valid(token)?.takeIf { it.stage == STAGE_KEY }
                    ?: return companion(out, 410, JSONObject().put("kind", "expired").put("what", "key"))
                companion(out, 200, JSONObject().put("kind", "key").put("token", token))
            }
            method == "POST" && path.startsWith("/k/") -> {
                val token = path.removePrefix("/k/")
                val t = valid(token)?.takeIf { it.stage == STAGE_KEY }
                    ?: return respond(out, 410, "application/json", """{"ok":false,"error":"expired"}""")
                val length = headers["content-length"]?.toIntOrNull() ?: return respond(out, 411, "text/plain", "length required")
                if (length <= 0 || length > 512) return respond(out, 413, "text/plain", "too large")
                val bytes = readFully(input, length) ?: return respond(out, 400, "text/plain", "short body")
                val key = bytes.toString(Charsets.UTF_8).trim()
                if (key.length < 10) return respond(out, 400, "text/plain", "key too short")
                tokens.remove(token)
                report(token, JSONObject().put("state", "testing"))
                respond(out, 200, "application/json", """{"ok":true}""")
                onKey(token, key)
            }
            method == "GET" && path.startsWith("/p/") -> {
                val token = path.removePrefix("/p/")
                val t = valid(token)?.takeIf { it.stage in PHOTO_STAGES }
                    ?: return companion(out, 410, JSONObject().put("kind", "expired").put("what", "puck"))
                companion(out, 200, JSONObject().put("kind", "puck").put("token", token).put("stage", t.stage).put("maxPx", MAX_PX))
            }
            method == "POST" && path.startsWith("/u/") -> {
                val token = path.removePrefix("/u/")
                val t = valid(token)?.takeIf { it.stage in PHOTO_STAGES } ?: return respond(out, 410, "application/json", """{"ok":false,"error":"expired"}""")
                val length = headers["content-length"]?.toIntOrNull() ?: return respond(out, 411, "text/plain", "length required")
                if (length <= 0 || length > MAX_BYTES) return respond(out, 413, "text/plain", "too large")
                onIncoming(true)
                val bytes = readFully(input, length) ?: return onIncoming(false).also { respond(out, 400, "text/plain", "short body") }
                // JPEG starts with FF D8; anything else is refused.
                if (bytes.size < 3 || bytes[0] != 0xFF.toByte() || bytes[1] != 0xD8.toByte()) {
                    onIncoming(false)
                    return respond(out, 415, "text/plain", "jpeg only")
                }
                tokens.remove(token)
                dir.mkdirs()
                val f = File(dir, "${if (t.stage == "bag") "bag" else "puck"}_${System.currentTimeMillis()}_${t.stage}.jpg")
                f.writeBytes(bytes)
                report(token, JSONObject().put("state", "analysing"))
                respond(out, 200, "application/json", """{"ok":true}""")
                onPhoto(token, t.stage, f)
            }
            method == "GET" && path == "/favicon.ico" -> respond(out, 404, "text/plain", "")
            else -> respond(out, 404, "text/plain", "not found")
        }
    }

    private fun readLine(input: InputStream): String? {
        val sb = StringBuilder()
        while (true) {
            val b = input.read()
            if (b == -1) return if (sb.isEmpty()) null else sb.toString()
            if (b == '\n'.code) return sb.toString().trimEnd('\r')
            sb.append(b.toChar())
            if (sb.length > 8192) return null
        }
    }

    private fun readFully(input: InputStream, n: Int): ByteArray? {
        val buf = ByteArray(n)
        var off = 0
        while (off < n) {
            val r = input.read(buf, off, n - off)
            if (r < 0) return null
            off += r
        }
        return buf
    }

    private fun respond(out: OutputStream, code: Int, type: String, body: String) =
        respondBytes(out, code, type, body.toByteArray(Charsets.UTF_8))

    private fun respondBytes(out: OutputStream, code: Int, type: String, bytes: ByteArray, cache: String = "no-store") {
        val status = when (code) { 200 -> "OK"; 404 -> "Not Found"; 410 -> "Gone"; else -> "Error" }
        out.write(
            ("HTTP/1.1 $code $status\r\nContent-Type: $type\r\nContent-Length: ${bytes.size}\r\n" +
                "Cache-Control: $cache\r\nConnection: close\r\n\r\n").toByteArray(),
        )
        out.write(bytes)
        out.flush()
    }

        /**
     * The companion page: one web build (web/companion.html, the same design system as the web app) bundled in
     * the APK's assets; [cfg] tells it what to show (puck stage, key, clips, expired, or the reachability page).
     */
    private fun companion(out: OutputStream, code: Int, cfg: JSONObject) {
        val html = asset("$ASSET_DIR/companion.html")?.toString(Charsets.UTF_8)
            ?: return respond(out, code, "text/plain", "Luxe companion page missing from this build")
        cfg.put("lang", langProvider())
        // "</" inside an inline script would end it: the JSON never needs a raw one.
        val json = cfg.toString().replace("</", "<\\/")
        respond(out, code, HTML, html.replace(CFG_PLACEHOLDER, json))
    }

    /** Files of the companion build (`/a/...`): scripts, styles, fonts, all content-hashed, so cached for long. */
    private fun serveAsset(out: OutputStream, path: String) {
        if (!ASSET_PATH.matches(path) || ".." in path) return respond(out, 404, "text/plain", "not found")
        val bytes = asset("$ASSET_DIR/$path") ?: return respond(out, 404, "text/plain", "not found")
        val type = when (path.substringAfterLast('.')) {
            "js" -> "text/javascript; charset=utf-8"
            "css" -> "text/css; charset=utf-8"
            "ttf" -> "font/ttf"
            "svg" -> "image/svg+xml"
            "png" -> "image/png"
            else -> "application/octet-stream"
        }
        respondBytes(out, 200, type, bytes, cache = "public, max-age=31536000, immutable")
    }

    companion object {
        const val PORT = 8765
        private val PHOTO_STAGES = setOf("before", "after", "bag")
        private const val STAGE_KEY = "key"
        private const val STAGE_CLIPS = "clips:"
        private val CLIP_NAME = Regex("""^[a-z0-9_]+\.(mp4|jpg)$""")
        private const val HTML = "text/html; charset=utf-8"
        private const val MAX_BYTES = 8 * 1024 * 1024
        private const val MAX_CLIP_BYTES = 12 * 1024 * 1024
        private const val TOKEN_TTL_MS = 15 * 60_000L
        /** The page shrinks a photo to this many pixels on its long side before sending it. */
        private const val MAX_PX = 1600
        private const val ASSET_DIR = "companion"
        private const val CFG_PLACEHOLDER = "\"__LUXE_CFG__\""
        private val ASSET_PATH = Regex("""^[A-Za-z0-9_.-]+(/[A-Za-z0-9_.-]+)*$""")

        fun lanAddress(): String? = runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback }
                .sortedBy { if (it.name.startsWith("wlan")) 0 else 1 }
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }?.hostAddress
        }.getOrNull()
    }
}
