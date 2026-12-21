package com.luxe.companion.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import kotlin.concurrent.thread

/**
 * The timer's ear. While the timer screen is open it listens to the microphone, runs [PumpDetector]
 * and reports pump on/off through [listener] (elapsedRealtime of the change). With [keep] it also
 * saves the audio for tuning, as below.
 *
 * While the timer screen is open it records the microphone to a 16 kHz mono WAV and notes when
 * the owner taps Start, First drip and Stop, as sample positions. Those taps are the ground truth
 * the pump detector will be tuned against. A recording with no Start tap is thrown away, so only
 * real shots are kept. Files: `filesDir/audio/shot_<millis>.wav` + `.json` (+ `.motion.csv` when a
 * [MotionLog] is given); pull them with `tools/dock/pull-audio.sh`.
 */
class PumpProbe(
    private val dir: File,
    /** File name prefix: `shot` on the timer, `grind` on the brew guide's grind step. */
    private val prefix: String = "shot",
    /** A recording is kept only if this mark was made (the owner's Start tap, or the grind step's Next). */
    private val keepMark: String = "start",
    /** Name of what the detector hears, for the marks: `pump_on` / `pump_off`, `grind_on` / ... */
    private val event: String = "pump",
    /** What listens to the audio; it reports on/off with the sample where the change began. */
    private val detector: ((on: Boolean, sample: Long) -> Unit) -> MicDetector = { PumpDetector(onChange = it) },
    /**
     * With a saved recording, also logs the motion sensors next to it (`.motion.csv`); see [MotionLog].
     * Given the probe's [vibrationMark], it marks the pump felt through the accelerometer (`vibe_on`/`vibe_off`).
     */
    motion: ((PumpProbe) -> MotionLog)? = null,
    /** Written into the recording's JSON: which machine, region etc. (tuning on other people's machines). */
    private val tags: () -> Map<String, String> = { emptyMap() },
    private val listener: (on: Boolean, atElapsed: Long) -> Unit,
) {
    private val motion: MotionLog? = motion?.invoke(this)
    private var rec: AudioRecord? = null
    private var worker: Thread? = null
    @Volatile private var running = false
    @Volatile private var samples = 0L
    private var startedAt = 0L
    private var file: File? = null
    private val marks = mutableListOf<Pair<String, Long>>()
    private var heard: MicDetector? = null

    @SuppressLint("MissingPermission") // granted with adb / device owner; failure just means no recording
    private var keep = true

    /** Recording and listening right now. */
    val listening: Boolean get() = running

    fun start(keep: Boolean) {
        if (running) return
        this.keep = keep
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (min <= 0) return
        val r = runCatching {
            // UNPROCESSED where available: no noise suppression eating the pump hum.
            AudioRecord(MediaRecorder.AudioSource.UNPROCESSED, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, min * 4)
                .takeIf { it.state == AudioRecord.STATE_INITIALIZED }
                ?: AudioRecord(MediaRecorder.AudioSource.MIC, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, min * 4)
        }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED } ?: return
        dir.mkdirs()
        val f = File(dir, "${prefix}_${System.currentTimeMillis()}.wav")
        file = f
        synchronized(marks) { marks.clear() }
        samples = 0
        startedAt = SystemClock.elapsedRealtime()
        rec = r
        running = true
        r.startRecording()
        val t0 = startedAt
        if (keep) motion?.start(motionFile(f), t0, MAX_S)
        val detector = detector { on, sample ->
            synchronized(marks) { marks += (if (on) "${event}_on" else "${event}_off") to sample }
            listener(on, t0 + sample * 1000 / RATE)
        }
        heard = detector
        worker = thread(name = "$prefix-probe", isDaemon = true) {
            val out = if (keep) RandomAccessFile(f, "rw").apply { setLength(0); write(ByteArray(44)) } else null // header on stop
            val buf = ShortArray(RATE / 10)
            val bytes = ByteArray(buf.size * 2)
            while (running) {
                val n = r.read(buf, 0, buf.size)
                if (n <= 0) continue
                detector.feed(buf, n)
                // Saving stops after MAX_S (a forgotten timer); listening goes on.
                if (out != null && samples < RATE.toLong() * MAX_S) {
                    for (i in 0 until n) {
                        bytes[2 * i] = (buf[i].toInt() and 0xFF).toByte()
                        bytes[2 * i + 1] = (buf[i].toInt() shr 8 and 0xFF).toByte()
                    }
                    out.write(bytes, 0, n * 2)
                }
                if (samples < RATE.toLong() * MAX_S) samples += n
            }
            out?.let { header(it, samples); it.close() }
        }
    }

    /** A tap: "start", "drip" or "stop" on the timer, "next" on the grind step. */
    fun mark(what: String) {
        if (!running) return
        synchronized(marks) { marks += what to samples }
    }

    /** The accelerometer felt the pump start or stop, [sinceStartNs] after the recording began. */
    fun vibrationMark(on: Boolean, sinceStartNs: Long) {
        if (!running) return
        val sample = (sinceStartNs * RATE / 1_000_000_000L).coerceAtLeast(0)
        synchronized(marks) { marks += (if (on) "vibe_on" else "vibe_off") to sample }
    }

    fun stop() {
        if (!running) return
        running = false
        worker?.join(1500)
        runCatching { rec?.stop() }
        rec?.release()
        rec = null
        val f = file ?: return
        val m = synchronized(marks) { marks.toList() }
        if (!keep) return
        val sensors = motion?.stop()
        // The grind step also keeps a recording where the grinder was heard, even with no tap.
        if (m.none { it.first == keepMark || (event != "pump" && it.first == "${event}_on") }) {
            f.delete(); motionFile(f).delete(); return
        }
        val json = JSONObject()
            .put("rate", RATE)
            .put("samples", samples)
            .put("motion", sensors)
            .put("device", "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} (API ${android.os.Build.VERSION.SDK_INT})")
            .put("tags", JSONObject(tags() as Map<*, *>))
            .put("detector", runCatching { heard?.debug() }.getOrNull())
            .put("marks", JSONArray().apply { m.forEach { (w, s) -> put(JSONObject().put("what", w).put("sample", s).put("s", s / RATE.toDouble())) } })
        File(f.path.removeSuffix(".wav") + ".json").writeText(json.toString(1))
    }

    private fun motionFile(wav: File) = File(wav.path.removeSuffix(".wav") + ".motion.csv")

    private fun header(out: RandomAccessFile, n: Long) {
        val data = (n * 2).toInt()
        fun le32(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte())
        fun le16(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte())
        out.seek(0)
        out.write("RIFF".toByteArray()); out.write(le32(36 + data)); out.write("WAVE".toByteArray())
        out.write("fmt ".toByteArray()); out.write(le32(16)); out.write(le16(1)); out.write(le16(1))
        out.write(le32(RATE)); out.write(le32(RATE * 2)); out.write(le16(2)); out.write(le16(16))
        out.write("data".toByteArray()); out.write(le32(data))
    }

    companion object {
        const val RATE = 16_000
        /** A forgotten open timer stops saving audio after 5 minutes (detection continues). */
        private const val MAX_S = 300
        /** Setting: "off" stops saving the audio (detection keeps running). */
        const val SETTING = "probe.audio"
    }
}
