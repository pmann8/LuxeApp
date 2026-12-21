package com.luxe.companion.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import com.luxe.companion.BuildConfig
import com.luxe.companion.data.db.LuxeDatabase
import com.luxe.companion.data.db.SettingEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * A GitHub release that carries a `luxe-<versionCode>.apk` asset. [assetUrl] is the API URL the dock
 * downloads from; [downloadUrl] is the public link a normal phone hands to the browser.
 */
data class Release(
    val code: Int,
    val name: String,
    val notes: String,
    val assetUrl: String,
    val size: Long,
    val downloadUrl: String = "",
)

sealed interface UpdateState {
    /** No token built in (local.properties `github.token`): nothing to check against. */
    data object NotConfigured : UpdateState
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val atMs: Long) : UpdateState
    /** A normal phone (not device owner): a newer build exists; "Download" opens it in the browser. */
    data class Available(val release: Release) : UpdateState
    data class Downloading(val release: Release, val progress: Float) : UpdateState
    /** Downloaded and verified; installs by itself at the next quiet moment, or on tap. */
    data class Ready(val release: Release, val apk: File) : UpdateState
    data class Installing(val release: Release) : UpdateState
    data class Failed(val reason: String, val ready: Ready? = null) : UpdateState
}

/** Setting keys (table `setting`). */
object UpdateKeys {
    /** Last successful check, epoch ms. */
    const val CHECKED = "update.checked"
    /** Version code handed to the installer; cleared once the app runs that version. */
    const val PENDING = "update.pending"
    /** "<versionCode>:<epoch ms>" of the last update that went in. */
    const val DONE = "update.done"
    /** Version code whose install failed: not retried by itself (a tap still can). */
    const val FAILED = "update.failed"
    /** Expiry of the GitHub token, as GitHub reports it ("2027-12-09 …"). */
    const val TOKEN_EXP = "update.tokenExp"
}

/**
 * Updates from GitHub Releases. The release workflow (.github/workflows/release.yml) builds the
 * APK signed with the same key and attaches it as `luxe-<versionCode>.apk`. The app checks every
 * 4 hours and on demand.
 *
 * - Device owner (the kiosk dock): downloads a newer build and installs it with PackageInstaller,
 *   silently (Android waives the install permission for a device owner). Android then restarts the
 *   app (it is the home app). Automatic installs wait for the shelf (nobody using the dock, no shot
 *   running).
 * - Any other phone: only says a newer build exists; "Download" opens the APK in the browser and
 *   Android's own installer takes it from there. The app never downloads or installs an APK itself
 *   and does not declare REQUEST_INSTALL_PACKAGES: an app that fetches and installs APKs is the
 *   "dropper" pattern Google Play Protect blocks as harmful (issue #20). The release workflow fails
 *   if that permission comes back.
 */
object Updater {
    const val EVERY_MS = 4 * 60 * 60_000L
    private const val RETRY_MS = 15 * 60_000L
    private const val API = "https://api.github.com"
    private val ASSET = Regex("""luxe-(\d+)\.apk""")

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow<UpdateState>(if (configured) UpdateState.Idle else UpdateState.NotConfigured)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private var job: Job? = null
    private var nextCheckAt = -1L
    private var failedCode = -1

    /** Works anonymously on public GitHub repos; optional UPDATE_TOKEN supports private repos. Disabled on twin test builds. */
    val configured: Boolean get() = BuildConfig.UPDATE_REPO.isNotBlank() && !BuildConfig.APPLICATION_ID.endsWith(".test")

    /**
     * Called every few seconds while the app is on screen. Checks when due; installs a ready
     * update only when [quiet] (shelf showing, no shot running).
     */
    fun tick(ctx: Context, quiet: Boolean) {
        if (!configured || job?.isActive == true) return
        val now = System.currentTimeMillis()
        val s = _state.value
        when {
            nextCheckAt < 0 -> job = scope.launch {
                // First tick after start: pick up where the last run left off.
                val st = settings(ctx)
                failedCode = st[UpdateKeys.FAILED]?.toIntOrNull() ?: -1
                nextCheckAt = (st[UpdateKeys.CHECKED]?.toLongOrNull() ?: 0L) + EVERY_MS
                st[UpdateKeys.PENDING]?.toIntOrNull()?.let { pending ->
                    if (pending <= BuildConfig.VERSION_CODE) {
                        put(ctx, UpdateKeys.DONE, "${BuildConfig.VERSION_CODE}:${System.currentTimeMillis()}")
                        put(ctx, UpdateKeys.PENDING, "")
                    }
                }
            }
            s is UpdateState.Ready && quiet && com.luxe.companion.kiosk.Kiosk.isOwner(ctx) && s.release.code != failedCode -> install(ctx, s)
            now >= nextCheckAt -> check(ctx)
        }
    }

    /** "Cerca aggiornamenti", and the 4-hour check. */
    fun check(ctx: Context) {
        if (!configured || job?.isActive == true) return
        val app = ctx.applicationContext
        job = scope.launch {
            val previous = _state.value
            _state.value = UpdateState.Checking
            try {
                val r = latest(app)
                put(app, UpdateKeys.CHECKED, System.currentTimeMillis().toString())
                nextCheckAt = System.currentTimeMillis() + EVERY_MS
                if (r == null || r.code <= BuildConfig.VERSION_CODE) {
                    _state.value = UpdateState.UpToDate(System.currentTimeMillis())
                    cacheDir(app).listFiles()?.forEach { it.delete() }
                    return@launch
                }
                if (!com.luxe.companion.kiosk.Kiosk.isOwner(app)) {
                    cacheDir(app).listFiles()?.forEach { it.delete() } // an APK left by an older build
                    _state.value = UpdateState.Available(r)
                    return@launch
                }
                val had = previous as? UpdateState.Ready ?: (previous as? UpdateState.Failed)?.ready
                if (had != null && had.release.code == r.code && had.apk.length() == r.size) {
                    _state.value = had
                    return@launch
                }
                _state.value = UpdateState.Ready(r, download(app, r))
            } catch (e: Exception) {
                nextCheckAt = System.currentTimeMillis() + RETRY_MS
                _state.value = UpdateState.Failed(reason(e), previous as? UpdateState.Ready)
            }
        }
    }

    /** "Download" on a normal phone: the browser fetches the APK, Android's installer opens it. */
    fun openInBrowser(ctx: Context, release: Release) {
        val url = release.downloadUrl.ifBlank { "https://github.com/${BuildConfig.UPDATE_REPO}/releases/latest" }
        runCatching {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** "Installa ora", or the quiet-moment install. Device owner only (silent, no permission needed). */
    fun install(ctx: Context, ready: UpdateState.Ready) {
        if (job?.isActive == true) return
        val app = ctx.applicationContext
        if (!com.luxe.companion.kiosk.Kiosk.isOwner(app)) return
        job = scope.launch {
            _state.value = UpdateState.Installing(ready.release)
            try {
                put(app, UpdateKeys.PENDING, ready.release.code.toString())
                val pi = app.packageManager.packageInstaller
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                    setAppPackageName(app.packageName)
                    setSize(ready.apk.length())
                }
                val id = pi.createSession(params)
                pi.openSession(id).use { session ->
                    session.openWrite("base.apk", 0, ready.apk.length()).use { out ->
                        ready.apk.inputStream().use { it.copyTo(out) }
                        session.fsync(out)
                    }
                    val status = Intent(app, UpdateReceiver::class.java).setAction(UpdateReceiver.ACTION_STATUS)
                    // The installer fills in the result extras, so the PendingIntent must be mutable.
                    val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                        (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                    session.commit(PendingIntent.getBroadcast(app, id, status, flags).intentSender)
                }
                // From here Android replaces the app and kills this process; the new version starts.
            } catch (e: Exception) {
                failed(app, ready.release.code, reason(e), ready)
            }
        }
    }

    /** The installer's answer, when this process is still alive to hear it (i.e. it failed). */
    internal fun onInstallFailed(ctx: Context, message: String) {
        val s = _state.value
        val ready = (s as? UpdateState.Failed)?.ready
            ?: (s as? UpdateState.Installing)?.let { i ->
                File(cacheDir(ctx), "luxe-${i.release.code}.apk").takeIf { it.exists() }?.let { UpdateState.Ready(i.release, it) }
            }
        val code = (s as? UpdateState.Installing)?.release?.code ?: ready?.release?.code ?: -1
        scope.launch { failed(ctx.applicationContext, code, message, ready) }
    }

    private suspend fun failed(ctx: Context, code: Int, reason: String, ready: UpdateState.Ready?) {
        failedCode = code
        put(ctx, UpdateKeys.FAILED, code.toString())
        put(ctx, UpdateKeys.PENDING, "")
        _state.value = UpdateState.Failed(reason, ready)
    }

    /* ----- GitHub ----- */

    /** The latest release with a `luxe-N.apk` asset, or null when there is no release yet. */
    private suspend fun latest(ctx: Context): Release? {
        val c = open("$API/repos/${BuildConfig.UPDATE_REPO}/releases/latest", "application/vnd.github+json")
        try {
            c.getHeaderField("github-authentication-token-expiration")?.let { put(ctx, UpdateKeys.TOKEN_EXP, it.take(10)) }
            when (c.responseCode) {
                200 -> Unit
                404 -> {
                    // No release yet, or a token that cannot see the repo: tell them apart.
                    val repo = open("$API/repos/${BuildConfig.UPDATE_REPO}", "application/vnd.github+json")
                    val code = repo.responseCode.also { repo.disconnect() }
                    if (code == 200) return null
                    throw HttpError(404)
                }
                else -> throw HttpError(c.responseCode)
            }
            val json = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            val assets = json.optJSONArray("assets") ?: return null
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                val code = ASSET.matchEntire(a.optString("name"))?.groupValues?.get(1)?.toIntOrNull() ?: continue
                return Release(
                    code = code,
                    name = json.optString("name").ifBlank { json.optString("tag_name") },
                    notes = json.optString("body"),
                    assetUrl = a.getString("url"),
                    size = a.optLong("size"),
                    downloadUrl = a.optString("browser_download_url"),
                )
            }
            return null
        } finally {
            c.disconnect()
        }
    }

    /**
     * The asset URL answers with a redirect to a signed download URL on another host, which must be
     * fetched without the token: follow it by hand.
     */
    private fun download(ctx: Context, r: Release): File {
        val dir = cacheDir(ctx)
        val apk = File(dir, "luxe-${r.code}.apk")
        if (apk.length() == r.size && verified(ctx, apk, r)) return apk
        dir.listFiles()?.forEach { it.delete() }

        var c = open(r.assetUrl, "application/octet-stream")
        if (c.responseCode in 300..399) {
            val location = c.getHeaderField("Location") ?: throw HttpError(c.responseCode)
            c.disconnect()
            c = (URL(location).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
            }
        }
        try {
            if (c.responseCode != 200) throw HttpError(c.responseCode)
            val total = r.size.takeIf { it > 0 } ?: c.contentLengthLong
            val part = File(dir, "luxe-${r.code}.part")
            part.outputStream().use { out ->
                c.inputStream.use { input ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    var shown = -1
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        val pct = if (total > 0) (done * 100 / total).toInt() else 0
                        if (pct != shown) {
                            shown = pct
                            _state.value = UpdateState.Downloading(r, pct / 100f)
                        }
                    }
                }
            }
            if (r.size > 0 && part.length() != r.size) throw IOException("download incompleto")
            if (!part.renameTo(apk)) throw IOException("impossibile salvare l'APK")
        } finally {
            c.disconnect()
        }
        if (!verified(ctx, apk, r)) {
            apk.delete()
            throw IOException("l'APK scaricato non è questa app o non è la versione ${r.code}")
        }
        return apk
    }

    /** Right package and version. The signature is checked by Android at install time. */
    private fun verified(ctx: Context, apk: File, r: Release): Boolean {
        val info = ctx.packageManager.getPackageArchiveInfo(apk.path, 0) ?: return false
        return info.packageName == ctx.packageName && info.longVersionCode == r.code.toLong()
    }

    private fun open(url: String, accept: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        instanceFollowRedirects = false
        connectTimeout = 15_000
        readTimeout = 30_000
        setRequestProperty("Accept", accept)
        if (BuildConfig.UPDATE_TOKEN.isNotBlank()) {
            setRequestProperty("Authorization", "Bearer ${BuildConfig.UPDATE_TOKEN}")
        }
        setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        setRequestProperty("User-Agent", "luxe-companion")
    }

    private fun cacheDir(ctx: Context) = File(ctx.cacheDir, "update").apply { mkdirs() }

    private class HttpError(val code: Int) : IOException("HTTP $code")

    private fun isIt() = java.util.Locale.getDefault().language.lowercase() == "it"

    private fun reason(e: Exception): String {
        val it = isIt()
        return when {
            e is HttpError && e.code == 401 -> if (it) "token GitHub non valido o scaduto" else "invalid or expired GitHub token"
            e is HttpError && (e.code == 403 || e.code == 404) -> if (it) "repository non raggiungibile (HTTP ${e.code})" else "repository not accessible (HTTP ${e.code})"
            e is HttpError -> if (it) "GitHub ha risposto HTTP ${e.code}" else "GitHub returned HTTP ${e.code}"
            e is java.net.UnknownHostException || e is java.net.ConnectException -> if (it) "rete non raggiungibile" else "network unreachable"
            e is java.net.SocketTimeoutException -> if (it) "GitHub non risponde" else "GitHub timed out"
            else -> e.message ?: e.javaClass.simpleName
        }
    }

    /* ----- settings ----- */

    private suspend fun settings(ctx: Context): Map<String, String> =
        LuxeDatabase.get(ctx).dao().settings().first().associate { it.name to it.value }

    private suspend fun put(ctx: Context, name: String, value: String) =
        LuxeDatabase.get(ctx).dao().put(SettingEntity(name, value))
}
