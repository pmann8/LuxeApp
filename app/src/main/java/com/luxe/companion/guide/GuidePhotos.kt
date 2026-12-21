package com.luxe.companion.guide

import androidx.annotation.StringRes
import com.luxe.companion.R
import com.luxe.companion.data.machine.MachineModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** One of Ninja's official product photos, fetched from Ninja's own image server (never shipped in the APK or repo). */
class GuidePhoto(val name: String, val url: String)

/** How the ring over a photo moves: a pulse, a dial being turned, or the insert-to-lock swing of the portafilter. */
enum class SpotMotion { PULSE, TURN, LOCK }

/**
 * Where a guide step points on a photo. [fx], [fy]: the control, as a fraction of the photo's width and height.
 * [r]: the ring's radius as a fraction of the photo's width. [win]: how much of the photo's width the card shows
 * (the view zooms in on the control). [label]: the short line that slides in under the ring.
 */
class PhotoSpot(
    val photo: String,
    val fx: Float,
    val fy: Float,
    val r: Float,
    val win: Float,
    val motion: SpotMotion,
    @StringRes val label: Int,
)

/**
 * The official photos per machine and which control each brew step points at (owner, 2026-12-15: a step plays its
 * clip when one is installed, otherwise Ninja's photo of the owner's model with the control ringed and animated).
 * Positions were read off the photos at 1600 px; all three front shots are the same angle.
 */
object GuidePhotos {
    private const val CDN = "https://assets.sharkninja.com/image/upload/f_jpg,q_auto,w_1600/SharkNinja-NA/"

    private fun photo(id: String) = GuidePhoto(id.lowercase(), "$CDN$id.jpg")

    fun photos(model: MachineModel): List<GuidePhoto> = when (model) {
        MachineModel.ES301, MachineModel.ES351, MachineModel.ES352 -> emptyList()
        MachineModel.ES501 -> listOf(photo("ES501_01"))
        MachineModel.ES601 -> listOf(photo("ES601_01"), photo("ES601_04"), photo("ES601_05"))
        MachineModel.ES701 -> listOf(photo("ES701_01"), photo("ES701_03"), photo("ES701_06"))
    }

    /** Brew guide steps (1 basket, 2 grind, 3 tamp, 4 lock, 5 display, 6 brew) that have a spot on a photo. */
    fun brewSpot(model: MachineModel, step: Int): PhotoSpot? = when (model) {
        MachineModel.ES301, MachineModel.ES351, MachineModel.ES352 -> null
        MachineModel.ES601 -> when (step) {
            // Step 1 seats the portafilter in the grind cradle, under "grind".
            1 -> PhotoSpot("es601_01", .290f, .600f, .060f, .46f, SpotMotion.PULSE, R.string.photo_basket)
            // Grounds landing in the basket under the dosing funnel (opens from "?" beside the grind dial).
            2 -> PhotoSpot("es601_05", .400f, .300f, .150f, .90f, SpotMotion.PULSE, R.string.photo_grind)
            // The tamping lever on the left of the grind cradle.
            3 -> PhotoSpot("es601_01", .190f, .680f, .045f, .46f, SpotMotion.PULSE, R.string.photo_tamp)
            4 -> PhotoSpot("es601_01", .500f, .356f, .062f, .46f, SpotMotion.LOCK, R.string.photo_lock)
            // The panel close-up: centre dial at 2960/1720 of 3600.
            5 -> PhotoSpot("es601_04", .822f, .478f, .072f, .56f, SpotMotion.TURN, R.string.photo_display)
            6 -> PhotoSpot("es601_04", .822f, .478f, .072f, .56f, SpotMotion.PULSE, R.string.photo_brew)
            else -> null
        }
        MachineModel.ES701 -> when (step) {
            1 -> PhotoSpot("es701_01", .240f, .640f, .060f, .46f, SpotMotion.PULSE, R.string.photo_basket)
            2 -> PhotoSpot("es701_06", .470f, .520f, .070f, .80f, SpotMotion.PULSE, R.string.photo_grind)
            3 -> PhotoSpot("es701_03", .640f, .350f, .070f, .55f, SpotMotion.PULSE, R.string.photo_tamp)
            4 -> PhotoSpot("es701_01", .506f, .352f, .062f, .46f, SpotMotion.LOCK, R.string.photo_lock)
            5 -> PhotoSpot("es701_01", .517f, .232f, .034f, .40f, SpotMotion.TURN, R.string.photo_display)
            6 -> PhotoSpot("es701_01", .517f, .232f, .034f, .40f, SpotMotion.PULSE, R.string.photo_brew)
            else -> null
        }
        MachineModel.ES501 -> when (step) {
            4 -> PhotoSpot("es501_01", .500f, .366f, .060f, .46f, SpotMotion.LOCK, R.string.photo_lock)
            5 -> PhotoSpot("es501_01", .498f, .267f, .032f, .34f, SpotMotion.TURN, R.string.photo_display)
            6 -> PhotoSpot("es501_01", .498f, .267f, .032f, .34f, SpotMotion.PULSE, R.string.photo_brew)
            else -> null
        }
    }
}

/** Download state of one machine's photos. */
data class PhotoStatus(val model: MachineModel? = null, val done: Int = 0, val total: Int = 0, val running: Boolean = false, val error: String? = null) {
    val complete: Boolean get() = total > 0 && done >= total
}

/**
 * Keeps Ninja's photos in `filesDir/photos/<model>/`. They download during onboarding, right after the machine is picked
 * (owner, 2026-12-15: every asset ready before it is needed), and again in the background until complete.
 */
class GuidePhotoStore(private val root: File, private val fetch: (String) -> ByteArray = ::httpGet) {
    private val _status = MutableStateFlow(PhotoStatus())
    val status: StateFlow<PhotoStatus> = _status.asStateFlow()
    private val lock = Mutex()

    fun dir(model: MachineModel) = File(root, model.id)

    fun file(model: MachineModel, name: String): File? =
        File(dir(model), "$name.jpg").takeIf { it.isFile && it.length() > 0 }

    fun missing(model: MachineModel): List<GuidePhoto> = GuidePhotos.photos(model).filter { file(model, it.name) == null }

    fun refresh(model: MachineModel) {
        val total = GuidePhotos.photos(model).size
        _status.value = _status.value.copy(model = model, done = total - missing(model).size, total = total)
    }

    /** Downloads whatever is missing for [model]. True when every photo is on disk. */
    suspend fun sync(model: MachineModel): Boolean = lock.withLock {
        withContext(Dispatchers.IO) {
            val all = GuidePhotos.photos(model)
            var done = all.size - missing(model).size
            _status.value = PhotoStatus(model, done, all.size, running = true)
            var error: String? = null
            for (p in missing(model)) {
                try {
                    val bytes = fetch(p.url)
                    require(bytes.size > 1024) { "empty image" }
                    val d = dir(model).apply { mkdirs() }
                    val tmp = File(d, "${p.name}.part")
                    tmp.writeBytes(bytes)
                    check(tmp.renameTo(File(d, "${p.name}.jpg"))) { "rename failed" }
                    done++
                    _status.value = PhotoStatus(model, done, all.size, running = true)
                } catch (e: Exception) {
                    error = e.message ?: e.javaClass.simpleName
                }
            }
            _status.value = PhotoStatus(model, done, all.size, running = false, error = error.takeIf { done < all.size })
            done >= all.size
        }
    }

    companion object {
        fun httpGet(url: String): ByteArray {
            val c = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "LuxeCompanion")
            }
            try {
                check(c.responseCode == 200) { "HTTP ${c.responseCode}" }
                return c.inputStream.use { it.readBytes() }
            } finally {
                c.disconnect()
            }
        }
    }
}
