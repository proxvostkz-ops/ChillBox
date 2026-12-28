package com.chill.box.core

import kotlin.math.exp

/** Presentation time runs at 90% speed. Game clocks use ordinary elapsed time. */
internal object GameAnimation {
    private const val SPEED = 0.90

    fun millis(nominalMs: Long): Long = (nominalMs * 10L + 8L) / 9L
    fun nanos(nominalMs: Long): Long = (nominalMs * 10_000_000L + 8L) / 9L

    fun progress(nowNanos: Long, startNanos: Long, durationNanos: Long): Float =
        ((nowNanos - startNanos).toDouble() / durationNanos).coerceIn(0.0, 1.0).toFloat()

    fun seconds(elapsedNanos: Long): Double = elapsedNanos.coerceAtLeast(0L) * (SPEED / 1_000_000_000.0)

    // Exponential interpolation composes across frames, including dropped ones.
    fun blend(elapsedNanos: Long, response: Double): Float =
        (1.0 - exp(-response * seconds(elapsedNanos))).toFloat()
}
