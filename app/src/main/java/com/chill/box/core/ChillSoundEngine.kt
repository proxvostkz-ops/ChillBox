package com.chill.box.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class ChillSoundEngine(context: Context) {

    companion object {
        private const val SAMPLE_RATE = 44100
    }

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vm?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    // Warm C-major pentatonic kalimba/marimba scale (C5..A6 — 10 crisp ascending notes)
    private val frequencies = doubleArrayOf(
        523.25, 587.33, 659.25, 783.99, 880.00,
        1046.50, 1174.66, 1318.51, 1567.98, 1760.00
    )

    // The same worker owns creation, playback and release of every AudioTrack.
    private val worker = java.util.concurrent.Executors.newSingleThreadExecutor { job ->
        Thread(job, "ChillBox-Audio").apply { isDaemon = true }
    }
    @Volatile private var generation = 0L
    private var closed = false
    private val notes = Array(frequencies.size) { index ->
        lazy(LazyThreadSafetyMode.NONE) { buildKalimbaTrack(frequencies[index], 115, .38) }
    }

    @Synchronized private fun enqueue(action: () -> Unit) {
        if (closed) return
        val request = generation
        worker.execute { if (request == generation) action() }
    }

    fun warmUp(game: Boolean) {
        enqueue { clickTrack }
        if (game) {
            enqueue { notes[0].value }
            enqueue { placeTrack }
        }
    }

    private fun play(sound: () -> AudioTrack?) {
        val request = generation
        enqueue {
            val track = sound()
            if (request == generation) playStatic(track)
        }
    }

    private var placeInitialized = false
    private val placeTrack: AudioTrack? by lazy {
        placeInitialized = true
        buildWoodenTapTrack(startHz = 310.0, endHz = 185.0, durationMs = 68, gain = 0.42)
    }

    private var clickInitialized = false
    private val clickTrack: AudioTrack? by lazy {
        clickInitialized = true
        buildWoodenTapTrack(startHz = 690.0, endHz = 430.0, durationMs = 30, gain = 0.22)
    }

    private var rotateInitialized = false
    private val rotateTrack: AudioTrack? by lazy {
        rotateInitialized = true
        buildWoodenTapTrack(startHz = 480.0, endHz = 640.0, durationMs = 42, gain = 0.26)
    }

    private var clearInitialized = false
    private val clearTrack: AudioTrack? by lazy {
        clearInitialized = true
        // Sparkling C6-E6-G6 staggered marimba triad
        buildArpeggioTrack(
            notesHz = doubleArrayOf(1046.50, 1318.51, 1567.98),
            stepMs = 38,
            noteDecay = 18.0,
            tailMs = 155,
            gain = 0.34
        )
    }

    private var victoryInitialized = false
    private val victoryTrack: AudioTrack? by lazy {
        victoryInitialized = true
        // Warm joyful C5-E5-G5-C6 acoustic chime fanfare
        buildArpeggioTrack(
            notesHz = doubleArrayOf(523.25, 659.25, 783.99, 1046.50),
            stepMs = 68,
            noteDecay = 10.5,
            tailMs = 260,
            gain = 0.36
        )
    }

    private var waterInitialized = false
    private val waterTrack: AudioTrack? by lazy {
        waterInitialized = true
        buildWaterPourTrack()
    }

    private var undoInitialized = false
    private val undoTrack: AudioTrack? by lazy {
        undoInitialized = true
        // Gentle descending rewind double-pip (G5 -> D5)
        buildArpeggioTrack(
            notesHz = doubleArrayOf(783.99, 587.33),
            stepMs = 42,
            noteDecay = 24.0,
            tailMs = 100,
            gain = 0.28
        )
    }

    private var bumpInitialized = false
    private val bumpTrack: AudioTrack? by lazy {
        bumpInitialized = true
        buildWoodenTapTrack(startHz = 175.0, endHz = 112.0, durationMs = 72, gain = 0.42)
    }

    private var deadlockInitialized = false
    private val deadlockTrack: AudioTrack? by lazy {
        deadlockInitialized = true
        // Soft, sympathetic descending kalimba sigh (E5 -> C5 -> A4)
        buildArpeggioTrack(
            notesHz = doubleArrayOf(659.25, 523.25, 440.00),
            stepMs = 105,
            noteDecay = 9.5,
            tailMs = 240,
            gain = 0.34
        )
    }

    private fun buildKalimbaTrack(freqHz: Double, durationMs: Int, gain: Double): AudioTrack? {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val pcm = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val attack = (i / 110.0).coerceAtMost(1.0)
            val fund = sin(2.0 * PI * freqHz * t) * exp(-t * 24.0)
            val overtone2 = sin(2.0 * PI * freqHz * 2.0 * t) * exp(-t * 42.0) * 0.24
            val overtone3 = sin(2.0 * PI * freqHz * 3.0 * t) * exp(-t * 68.0) * 0.08
            val sample = (fund + overtone2 + overtone3) * attack
            pcm[i] = (sample * Short.MAX_VALUE * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return createStaticTrack(pcm)
    }

    private fun buildWoodenTapTrack(startHz: Double, endHz: Double, durationMs: Int, gain: Double): AudioTrack? {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val pcm = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val frac = i.toDouble() / count.coerceAtLeast(1)
            val t = i.toDouble() / SAMPLE_RATE
            val freq = startHz + (endHz - startHz) * frac
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val attack = (i / 45.0).coerceAtMost(1.0)
            val env = exp(-t * (1000.0 / durationMs.coerceAtLeast(20)) * 3.6)
            val body = sin(phase) * 0.80 + sin(phase * 2.15) * 0.20 * exp(-t * 95.0)
            val sample = body * attack * env
            pcm[i] = (sample * Short.MAX_VALUE * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return createStaticTrack(pcm)
    }

    private fun buildArpeggioTrack(
        notesHz: DoubleArray,
        stepMs: Int,
        noteDecay: Double,
        tailMs: Int,
        gain: Double
    ): AudioTrack? {
        val totalMs = stepMs * (notesHz.size - 1).coerceAtLeast(0) + tailMs
        val count = (SAMPLE_RATE * totalMs) / 1000
        val mix = DoubleArray(count)
        val stepSamples = (SAMPLE_RATE * stepMs) / 1000

        for ((idx, freq) in notesHz.withIndex()) {
            val start = idx * stepSamples
            val noteLen = count - start
            for (j in 0 until noteLen) {
                val t = j.toDouble() / SAMPLE_RATE
                val attack = (j / 140.0).coerceAtMost(1.0)
                val tone = sin(2.0 * PI * freq * t) * exp(-t * noteDecay) * 0.78 +
                    sin(2.0 * PI * freq * 2.0 * t) * exp(-t * noteDecay * 1.9) * 0.18 +
                    sin(2.0 * PI * freq * 3.0 * t) * exp(-t * noteDecay * 2.8) * 0.04
                mix[start + j] += tone * attack
            }
        }
        val pcm = ShortArray(count)
        val norm = if (notesHz.size >= 3) 0.74 else 0.85
        for (i in 0 until count) {
            val s = (mix[i] * norm * gain).coerceIn(-0.98, 0.98)
            pcm[i] = (s * Short.MAX_VALUE).toInt().toShort()
        }
        return createStaticTrack(pcm)
    }

    private fun buildWaterPourTrack(): AudioTrack? {
        val totalMs = 195
        val count = (SAMPLE_RATE * totalMs) / 1000
        val mix = DoubleArray(count)
        // Three gentle rising liquid droplet sweeps (bubble plinks!)
        val drops = arrayOf(
            Triple(0, 390.0, 740.0),
            Triple(52, 470.0, 880.0),
            Triple(105, 560.0, 1020.0)
        )
        for ((startMs, f0, f1) in drops) {
            val startIdx = (SAMPLE_RATE * startMs) / 1000
            val dropLen = (SAMPLE_RATE * 72) / 1000
            var ph = 0.0
            for (j in 0 until dropLen) {
                val pos = startIdx + j
                if (pos >= count) break
                val frac = j.toDouble() / dropLen
                val freq = f0 + (f1 - f0) * (frac * frac)
                ph += 2.0 * PI * freq / SAMPLE_RATE
                val attack = (j / 75.0).coerceAtMost(1.0)
                val env = exp(-frac * 4.4)
                mix[pos] += sin(ph) * attack * env * 0.72
            }
        }
        val pcm = ShortArray(count)
        for (i in 0 until count) {
            val s = (mix[i] * 0.42).coerceIn(-0.98, 0.98)
            pcm[i] = (s * Short.MAX_VALUE).toInt().toShort()
        }
        return createStaticTrack(pcm)
    }

    private fun createStaticTrack(pcm: ShortArray): AudioTrack? = runCatching {
        val bufferBytes = pcm.size * 2
        AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(bufferBytes)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
            .apply {
                write(pcm, 0, pcm.size)
            }
    }.getOrNull()

    fun playTileTick(stepIndex: Int, soundEnabled: Boolean, hapticEnabled: Boolean) {
        if (soundEnabled) play { notes[stepIndex.coerceIn(notes.indices)].value }
        if (hapticEnabled) vibrateLight(11L, 42)
    }

    fun playClearPop(soundEnabled: Boolean, hapticEnabled: Boolean) {
        if (soundEnabled) play { clearTrack }
        if (hapticEnabled) vibrateLight(22L, 85)
    }

    fun playVictoryChime(soundEnabled: Boolean, hapticEnabled: Boolean) {
        if (soundEnabled) play { victoryTrack }
        if (hapticEnabled) vibrateLight(30L, 110)
    }

    fun playPlaceThud(soundEnabled: Boolean, hapticEnabled: Boolean) {
        if (soundEnabled) play { placeTrack }
        if (hapticEnabled) vibrateLight(14L, 58)
    }

    fun playButtonClick(soundEnabled: Boolean, hapticEnabled: Boolean) {
        if (soundEnabled) play { clickTrack }
        if (hapticEnabled) vibrateLight(9L, 32)
    }

    fun playRotateTick(soundEnabled: Boolean, hapticEnabled: Boolean) {
        if (soundEnabled) play { rotateTrack }
        if (hapticEnabled) vibrateLight(10L, 38)
    }

    fun playWaterPour(soundEnabled: Boolean, hapticEnabled: Boolean) {
        if (soundEnabled) play { waterTrack }
        if (hapticEnabled) vibrateLight(15L, 52)
    }

    fun playUndoWhoosh(soundEnabled: Boolean, hapticEnabled: Boolean) {
        if (soundEnabled) play { undoTrack }
        if (hapticEnabled) vibrateLight(12L, 45)
    }

    fun playBlockedBump(soundEnabled: Boolean, hapticEnabled: Boolean) {
        if (soundEnabled) play { bumpTrack }
        if (hapticEnabled) vibrateLight(24L, 95)
    }

    fun playDeadlock(soundEnabled: Boolean, hapticEnabled: Boolean) {
        if (soundEnabled) play { deadlockTrack }
        if (hapticEnabled) vibrateLight(38L, 115)
    }

    private fun playStatic(track: AudioTrack?) {
        if (track == null || track.state != AudioTrack.STATE_INITIALIZED) return
        runCatching {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.stop()
            }
            track.reloadStaticData()
            track.play()
        }
    }

    private fun vibrateLight(ms: Long, amplitude: Int) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        runCatching {
            val amp = if (vib.hasAmplitudeControl()) amplitude else VibrationEffect.DEFAULT_AMPLITUDE
            vib.vibrate(VibrationEffect.createOneShot(ms, amp))
        }
    }

    private fun stopOne(track: AudioTrack?) {
        runCatching { if (track?.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop() }
    }

    @Synchronized fun stopAll() {
        if (closed) return
        generation++
        worker.execute { stopTracks() }
    }

    private fun stopTracks() {
        notes.forEach { if (it.isInitialized()) stopOne(it.value) }
        if (placeInitialized) stopOne(placeTrack)
        if (clickInitialized) stopOne(clickTrack)
        if (rotateInitialized) stopOne(rotateTrack)
        if (clearInitialized) stopOne(clearTrack)
        if (victoryInitialized) stopOne(victoryTrack)
        if (waterInitialized) stopOne(waterTrack)
        if (undoInitialized) stopOne(undoTrack)
        if (bumpInitialized) stopOne(bumpTrack)
        if (deadlockInitialized) stopOne(deadlockTrack)
    }

    @Synchronized fun release() {
        if (closed) return
        closed = true
        generation++
        worker.execute { releaseTracks() }
        worker.shutdown()
    }

    private fun releaseTracks() {
        notes.forEach { if (it.isInitialized()) runCatching { it.value?.release() } }
        if (placeInitialized) runCatching { placeTrack?.release() }
        if (clickInitialized) runCatching { clickTrack?.release() }
        if (rotateInitialized) runCatching { rotateTrack?.release() }
        if (clearInitialized) runCatching { clearTrack?.release() }
        if (victoryInitialized) runCatching { victoryTrack?.release() }
        if (waterInitialized) runCatching { waterTrack?.release() }
        if (undoInitialized) runCatching { undoTrack?.release() }
        if (bumpInitialized) runCatching { bumpTrack?.release() }
        if (deadlockInitialized) runCatching { deadlockTrack?.release() }
    }
}
