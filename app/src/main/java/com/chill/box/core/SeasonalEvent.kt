package com.chill.box.core

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import java.time.LocalDate
import java.time.MonthDay
import kotlin.math.sin

enum class HolidayTheme(val labelRu: String, val labelEn: String) {
    NONE("Обычный режим", "Standard"),
    NEW_YEAR("Новый год", "New Year"),
    SPRING_FEST("Весна / Наурыз", "Spring / Nowruz"),
    AUTUMN_CHILL("Осень", "Autumn")
}

object SeasonalCalendar {
    /**
     * Resolves the active holiday for [date].
     * New Year window is active Dec 15 – Jan 15 so it works right now and after Jan 1.
     */
    fun activeHoliday(date: LocalDate = LocalDate.now()): HolidayTheme {
        val md = MonthDay.from(date)
        return when {
            WinterEvent.visible(date) -> HolidayTheme.NEW_YEAR
            md in MonthDay.of(3, 15)..MonthDay.of(4, 15) -> HolidayTheme.SPRING_FEST
            md in MonthDay.of(10, 15)..MonthDay.of(11, 15) -> HolidayTheme.AUTUMN_CHILL
            else -> HolidayTheme.NONE
        }
    }
}

/**
 * Lightweight, removable top-layer seasonal overlay.
 * Automatically respects ECO mode and "effects enabled" so weak GPUs stay smooth.
 */
@Composable
fun SeasonalOverlayLayer(
    holiday: HolidayTheme,
    palette: AppPalette,
    modifier: Modifier = Modifier
) {
    if (holiday == HolidayTheme.NONE || holiday == HolidayTheme.NEW_YEAR || !palette.areEffectsEnabled) return
    val isEco = palette.warm || palette.powerProfile == PowerProfile.ECO
    val flakeCount = if (isEco) 12 else 28

    var nowNs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(holiday, isEco) {
        if (isEco) return@LaunchedEffect
        while (true) {
            withFrameNanos { frame -> nowNs = frame }
            kotlinx.coroutines.delay(40L)
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val tSec = (nowNs % 60_000_000_000L) / 1_000_000_000f
        when (holiday) {
            HolidayTheme.SPRING_FEST -> {
                drawPetals(tSec, flakeCount / 2, Color(0xFFFFB7C5).copy(alpha = 0.65f))
            }
            HolidayTheme.AUTUMN_CHILL -> {
                drawPetals(tSec, flakeCount / 2, Color(0xFFE07A38).copy(alpha = 0.62f))
            }
            HolidayTheme.NONE, HolidayTheme.NEW_YEAR -> Unit
        }
    }
}

private fun DrawScope.drawPetals(tSec: Float, count: Int, color: Color) {
    val w = size.width
    val h = size.height
    for (i in 0 until count) {
        val seed = i * 53 + 7
        val speed = 0.035f + (seed % 13) * 0.003f
        val yProg = ((seed * 0.091f) + tSec * speed) % 1f
        val x = (((seed * 43) % 1000) / 1000f) * w + sin(tSec * 0.9f + i) * 12f * density
        val y = yProg * h
        val sz = 5f * density
        drawRect(color = color, topLeft = Offset(x, y), size = Size(sz, sz * 0.65f))
    }
}

