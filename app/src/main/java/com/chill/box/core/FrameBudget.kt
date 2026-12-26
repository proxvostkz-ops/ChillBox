package com.chill.box.core

/** Uses completed frames only. Does not run a timer or request frames. */
internal class FrameBudget {
    var limited = false
        private set
    private var count = 0
    private var late = 0
    private var healthy = 0
    private var reducedAt = 0L
    private var lastMs = -1L

    fun reset() {
        limited = false
        lastMs = -1
        clearSamples()
    }

    private fun clearSamples() {
        count = 0
        late = 0
        healthy = 0
    }

    fun sample(durationNs: Long, nowMs: Long): Boolean {
        if (durationNs <= 0L) return false
        if (lastMs >= 0L && nowMs - lastMs > 1_500L) clearSamples()
        lastMs = nowMs
        if (!limited) {
            if (durationNs > 18_000_000L) late++
            if (++count < 36) return false
            val reduce = late >= 9
            clearSamples()
            if (!reduce) return false
            limited = true
            reducedAt = nowMs
            return true
        }
        // Leave the reduced profile only after sustained headroom.
        healthy = when {
            durationNs < 11_000_000L -> (healthy + 1).coerceAtMost(180)
            durationNs > 18_000_000L -> (healthy - 12).coerceAtLeast(0)
            else -> (healthy - 1).coerceAtLeast(0)
        }
        if (healthy < 180 || nowMs - reducedAt < 15_000L) return false
        reset()
        return true
    }
}
