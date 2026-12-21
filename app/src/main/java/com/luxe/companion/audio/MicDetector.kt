package com.luxe.companion.audio

import org.json.JSONObject

/** Something that listens to microphone samples (16 kHz mono) as they arrive. */
interface MicDetector {
    fun feed(buf: ShortArray, n: Int)

    /** What it noticed, for the saved recording's JSON (tuning on someone else's machine); null: nothing to add. */
    fun debug(): JSONObject? = null
}
