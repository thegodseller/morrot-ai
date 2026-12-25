package com.morrot.ai.recording

import com.morrot.ai.obd.SensorReading

data class TelemetrySample(
    val timestampMs: Long,
    val readings: Map<Int, Double?>
)

data class CapturedDtcEvent(
    val dtcCode: String,
    val observedDetectionTimeMs: Long,
    val preEventSamples: List<TelemetrySample>,
    val postEventSamples: List<TelemetrySample>
)

/**
 * Bounded rolling buffer that preserves up to [windowMs] (default 30s) before
 * and up to [windowMs] after a newly observed DTC event.
 * Explicitly labels observedDetectionTimeMs (not fault origin time).
 */
class RollingEventBuffer(
    private val windowMs: Long = 30_000L,
    private val maxSamples: Int = 300
) {
    private val rolling = ArrayDeque<TelemetrySample>(maxSamples)
    private val pendingCaptures = mutableListOf<PendingCapture>()
    private val completedEvents = mutableListOf<CapturedDtcEvent>()

    private data class PendingCapture(
        val dtcCode: String,
        val observedDetectionTimeMs: Long,
        val preSamples: List<TelemetrySample>,
        val postSamples: MutableList<TelemetrySample> = mutableListOf()
    )

    fun recordSample(timestampMs: Long, readings: Map<Int, SensorReading>) {
        val sample = TelemetrySample(
            timestampMs = timestampMs,
            readings = readings.mapValues { it.value.value }
        )
        if (rolling.size >= maxSamples) {
            rolling.removeFirst()
        }
        rolling.addLast(sample)

        // Append to any active post-event captures
        val iterator = pendingCaptures.iterator()
        while (iterator.hasNext()) {
            val capture = iterator.next()
            if (timestampMs - capture.observedDetectionTimeMs <= windowMs) {
                capture.postSamples.add(sample)
            } else {
                completedEvents.add(
                    CapturedDtcEvent(
                        dtcCode = capture.dtcCode,
                        observedDetectionTimeMs = capture.observedDetectionTimeMs,
                        preEventSamples = capture.preSamples,
                        postEventSamples = capture.postSamples.toList()
                    )
                )
                iterator.remove()
            }
        }
    }

    fun onNewDtcObserved(dtcCode: String, observedAtMs: Long = System.currentTimeMillis()) {
        val pre = rolling.filter { observedAtMs - it.timestampMs in 0..windowMs }
        pendingCaptures.add(
            PendingCapture(
                dtcCode = dtcCode,
                observedDetectionTimeMs = observedAtMs,
                preSamples = pre
            )
        )
    }

    fun snapshotCompletedEvents(): List<CapturedDtcEvent> = completedEvents.toList()

    fun flushAll(): List<CapturedDtcEvent> {
        val remaining = pendingCaptures.map {
            CapturedDtcEvent(
                dtcCode = it.dtcCode,
                observedDetectionTimeMs = it.observedDetectionTimeMs,
                preEventSamples = it.preSamples,
                postEventSamples = it.postSamples.toList()
            )
        }
        pendingCaptures.clear()
        completedEvents.addAll(remaining)
        return completedEvents.toList()
    }

    fun currentBufferSize(): Int = rolling.size
}
