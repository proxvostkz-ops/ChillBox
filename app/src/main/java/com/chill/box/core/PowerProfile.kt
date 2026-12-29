package com.chill.box.core

enum class PowerProfile(val targetHz: Int, val confetti: Int, val shards: Int) {
    ECO(60, 13, 2),
    BALANCED(60, 31, 4),
    MAXIMUM(Int.MAX_VALUE, 44, 6);

    val animationFps get() = if (this == ECO) 30 else targetHz

    companion object {
        fun load(saved: String?, legacyHighRefresh: Boolean): PowerProfile =
            entries.firstOrNull { it.name == saved }
                ?: if (legacyHighRefresh) BALANCED else ECO
    }

    fun effective(powerSaver: Boolean, hot: Boolean, calling: Boolean = false, warm: Boolean = false): PowerProfile =
        when {
            powerSaver || hot || calling -> ECO
            warm && this == MAXIMUM -> BALANCED
            else -> this
        }

    // Zero releases the refresh preference to Android. Do not select a fixed display mode.
    fun displayRequest(rates: List<Float>, active: Boolean): Float {
        if (!active && this != ECO) return 0f
        return rates.filter { it > 0f && it <= targetHz.toFloat() + .5f }.maxOrNull()
            ?: if (rates.isEmpty()) 0f else targetHz.toFloat()
    }
}


// A display hint alone cannot cap redraws in multi-window mode. Keep deadlines
// on the vsync timeline so 90 Hz panels can alternate 1 and 2 ticks at 60 fps.
internal class AnimationCadence {
    private var due = 0L
    private var previousFps = 0

    fun accept(vsyncNs: Long, fps: Int): Boolean {
        if (fps == Int.MAX_VALUE) {
            previousFps = fps
            return true
        }
        val period = 1_000_000_000L / fps
        if (fps != previousFps || vsyncNs - due >= period) {
            previousFps = fps
            due = vsyncNs + period
            return true
        }
        if (vsyncNs + 500_000L < due) return false
        due += period
        return true
    }
}

internal class BoardClock(private val fps: androidx.compose.runtime.State<Int>) {
    private val cadence = AnimationCadence()
    private var last = 0L

    suspend fun next(publish: (Long) -> Unit): Long {
        // Sleep through the first tick at 60 Hz in Eco. Never add this delay
        // to an already throttled hint pulse or to the first frame after idle.
        if (fps.value == 30 && last != 0L) {
            val wait = 18L - (System.nanoTime() - last) / 1_000_000L
            if (wait > 0L) kotlinx.coroutines.delay(wait)
        }
        while (true) {
            val now = androidx.compose.runtime.withFrameNanos { vsync ->
                if (cadence.accept(vsync, fps.value)) System.nanoTime().also(publish) else null
            }
            if (now != null) {
                last = now
                return now
            }
        }
    }
}

@androidx.compose.runtime.Composable
internal fun rememberBoardClock(): BoardClock {
    val fps = androidx.compose.runtime.rememberUpdatedState(LocalAppPalette.current.powerProfile.animationFps)
    return androidx.compose.runtime.remember { BoardClock(fps) }
}
