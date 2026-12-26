package com.chill.box.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.Window
import android.view.FrameMetrics
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.core.content.ContextCompat

internal val LocalMotionSignal = staticCompositionLocalOf<() -> Unit> { {} }

// All events run on the main thread. No temperature polling or idle frame loop.
internal class PowerMonitor(private val context: Context, private val window: Window) {
    private val power = context.getSystemService(PowerManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var selected = PowerProfile.BALANCED
    var effective by mutableStateOf(selected)
        private set
    private var saver = power.isPowerSaveMode
    private var hot = false
    private var visible = false
    private val cooled = Runnable {
        if (visible) {
            hot = false
            update()
        }
    }
    private var stopThermal: (() -> Unit)? = null
    private var rates = emptyList<Float>()
    private var lastMotion = 0L
    private var boosting = false
    private val budget = FrameBudget()
    private var observing = false
    private val frames = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
        if (visible && observing && boosting && selected == PowerProfile.BALANCED &&
            !saver && !hot && metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 0L &&
            budget.sample(metrics.getMetric(FrameMetrics.TOTAL_DURATION), SystemClock.uptimeMillis())) {
            update()
        }
    }
    private val idle = object : Runnable {
        override fun run() {
            val left = lastMotion + 420L - SystemClock.uptimeMillis()
            if (left > 0L) handler.postDelayed(this, left)
            else {
                boosting = false
                applyRate()
            }
        }
    }

    private val powerChanges = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            saver = power.isPowerSaveMode
            update()
        }
    }

    @RequiresApi(29)
    private fun watchHeat(): () -> Unit {
        val listener = PowerManager.OnThermalStatusChangedListener { level ->
            if (visible) {
                // Restore only after 15 seconds below the threshold.
                handler.removeCallbacks(cooled)
                if (level >= PowerManager.THERMAL_STATUS_MODERATE) {
                    hot = true
                    update()
                } else if (hot) {
                    handler.postDelayed(cooled, 15_000L)
                }
            }
        }
        power.addThermalStatusListener(context.mainExecutor, listener)
        return { power.removeThermalStatusListener(listener) }
    }

    fun start(supportedRates: List<Float>) {
        if (visible) return
        visible = true
        rates = supportedRates
        saver = power.isPowerSaveMode
        ContextCompat.registerReceiver(context, powerChanges,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        if (Build.VERSION.SDK_INT >= 29) stopThermal = runCatching { watchHeat() }.getOrNull()
        update()
    }

    fun stop() {
        if (!visible) return
        visible = false
        if (observing) {
            observing = false
            runCatching { window.removeOnFrameMetricsAvailableListener(frames) }
        }
        budget.reset()
        context.unregisterReceiver(powerChanges)
        stopThermal?.invoke()
        stopThermal = null
        boosting = false
        handler.removeCallbacks(idle)
        handler.removeCallbacks(cooled)
        applyRate()
    }

    fun select(profile: PowerProfile) {
        if (profile != selected) budget.reset()
        selected = profile
        update()
    }

    fun motion() {
        if (!visible || selected == PowerProfile.ECO || hot || saver) return
        lastMotion = SystemClock.uptimeMillis()
        if (!boosting) {
            boosting = true
            applyRate()
            handler.postDelayed(idle, 420L)
        }
    }

    private fun update() {
        val monitor = visible && selected == PowerProfile.BALANCED && !saver && !hot
        if (monitor && !observing) {
            observing = runCatching { window.addOnFrameMetricsAvailableListener(frames, handler) }.isSuccess
        } else if (!monitor && observing) {
            observing = false
            runCatching { window.removeOnFrameMetricsAvailableListener(frames) }
        }
        effective = if (monitor && budget.limited) PowerProfile.ECO else selected.effective(saver, hot)
        applyRate()
    }

    private fun applyRate() {
        val request = if (visible) effective.displayRequest(rates, boosting) else 0f
        val attrs = window.attributes
        if (attrs.preferredRefreshRate != request || attrs.preferredDisplayModeId != 0) {
            attrs.preferredDisplayModeId = 0
            attrs.preferredRefreshRate = request
            window.attributes = attrs
        }
    }
}
