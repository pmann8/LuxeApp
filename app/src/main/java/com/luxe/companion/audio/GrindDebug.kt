package com.luxe.companion.audio

import org.json.JSONArray
import org.json.JSONObject

/** [GrindDetector]'s near misses and thresholds as JSON, for the saved recording (issue #24). */
fun GrindDetector.debugJson(): JSONObject = JSONObject()
    .put("detector", "grind")
    .put("riseDb", GrindDetector.RISE_DB)
    .put("steadyDb", GrindDetector.STEADY_DB)
    .put("minTrebleHz", GrindDetector.MIN_TREBLE_HZ)
    .put("floorsAtOn", JSONArray(floorsAtOn.map { Math.round(it * 10) / 10.0 }))
    .put("misses", JSONArray().apply {
        misses.forEach { m ->
            put(
                JSONObject()
                    .put("s", Math.round(m.startSample * 100.0 / PumpProbe.RATE) / 100.0)
                    .put("frames", m.frames)
                    .put("maxOverDb", Math.round(m.maxOver * 10) / 10.0)
                    .put("trebleAvgHz", Math.round(m.trebleSum / m.frames))
                    .put("trebleMinHz", Math.round(m.trebleMin))
                    .put("why", JSONObject(m.reasons as Map<*, *>))
                    .put("thenOn", m.thenOn),
            )
        }
    })
