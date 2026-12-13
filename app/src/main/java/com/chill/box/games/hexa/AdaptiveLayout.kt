package com.chill.box.games.hexa

import androidx.compose.ui.geometry.Offset
import kotlin.math.min

data class GameLayoutMetrics(
    val isTablet: Boolean,
    val isLandscapeSplit: Boolean,
    val boardLeft: Float,
    val boardRight: Float,
    val boardTop: Float,
    val boardBottom: Float,
    val boardCenter: Offset,
    val maxHexRadiusPx: Float,
    val panelWidthDp: Float,
    val panelLeft: Float,
    val panelRight: Float,
    val panelTop: Float,
    val panelBottom: Float,
    val trayTop: Float,
    val trayBottom: Float,
    val trayCenters: List<Offset>,
    val trayRadiusPx: Float,
    val trayHitRadiusPx: Float
)

object AdaptiveLayout {

    fun isTabletScreen(widthDp: Float, heightDp: Float): Boolean =
        min(widthDp, heightDp) >= 520f

    fun isLandscapeSplitScreen(widthDp: Float, heightDp: Float): Boolean =
        widthDp >= 640f && widthDp > heightDp * 1.05f && heightDp >= 360f

    fun computeMetrics(
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        leftInsetPx: Float,
        topInsetPx: Float,
        rightInsetPx: Float,
        bottomInsetPx: Float,
        density: Float
    ): GameLayoutMetrics {
        val safeDensity = density.coerceAtLeast(0.5f)
        val wDp = canvasWidthPx / safeDensity
        val hDp = canvasHeightPx / safeDensity
        val isTablet = isTabletScreen(wDp, hDp)
        val isLandscapeSplit = isLandscapeSplitScreen(wDp, hDp)

        if (isLandscapeSplit) {
            val outerMarginPx = 16f * safeDensity
            val panelWidthDp = (wDp * 0.32f).coerceIn(260f, 360f)
            val panelWidthPx = panelWidthDp * safeDensity
            val panelRight = canvasWidthPx - rightInsetPx - outerMarginPx
            val panelLeft = (panelRight - panelWidthPx).coerceAtLeast(canvasWidthPx * 0.56f)
            val actualPanelWidthPx = (panelRight - panelLeft).coerceAtLeast(240f * safeDensity)
            val panelTop = topInsetPx + 12f * safeDensity
            val panelBottom = canvasHeightPx - bottomInsetPx - 12f * safeDensity

            val boardLeft = leftInsetPx + outerMarginPx
            val boardRight = (panelLeft - 18f * safeDensity).coerceAtLeast(boardLeft + 160f * safeDensity)
            val boardTop = topInsetPx + 20f * safeDensity
            val boardBottom = (canvasHeightPx - bottomInsetPx - 18f * safeDensity)
                .coerceAtLeast(boardTop + 160f * safeDensity)
            val boardCenter = Offset(
                x = (boardLeft + boardRight) / 2f,
                y = (boardTop + boardBottom) / 2f
            )

            // Reserve exact top HUD + rotation block and bottom booster block inside the right panel
            val panelInnerHdp = ((panelBottom - panelTop) / safeDensity).coerceAtLeast(240f)
            val ultraCompactHeight = panelInnerHdp < 440f
            val compactHeight = panelInnerHdp < 560f
            val topReservedPx = (when {
                ultraCompactHeight -> 114f
                compactHeight -> 168f
                else -> 186f
            }) * safeDensity
            val bottomReservedPx = (when {
                ultraCompactHeight -> 68f
                compactHeight -> 90f
                else -> 100f
            }) * safeDensity
            val trayTop = panelTop + topReservedPx
            val trayBottom = (panelBottom - bottomReservedPx).coerceAtLeast(trayTop + 88f * safeDensity)
            val trayAvailH = trayBottom - trayTop
            val trayCenterX = (panelLeft + panelRight) / 2f

            val trayCenters: List<Offset>
            val trayRadiusPx: Float

            if (trayAvailH >= 400f * safeDensity) {
                // Tall landscape tablet -> 3 spacious vertical stacks
                val r = ((trayAvailH - 16f * safeDensity) / 8.0f)
                    .coerceIn(28f * safeDensity, 44f * safeDensity)
                val y0 = trayTop + 8f * safeDensity + 1.95f * r
                val y2 = trayBottom - 8f * safeDensity - 0.95f * r
                val y1 = (y0 + y2) / 2f
                trayRadiusPx = r
                trayCenters = listOf(
                    Offset(trayCenterX, y0),
                    Offset(trayCenterX, y1),
                    Offset(trayCenterX, y2)
                )
            } else if (trayAvailH < 175f * safeDensity) {
                // Ultra-compact landscape height (e.g. phone landscape 360dp) -> clean horizontal 3-in-a-row!
                val maxRh = (actualPanelWidthPx - 32f * safeDensity) / 6.6f
                val maxRv = (trayAvailH - 12f * safeDensity) / 3.1f
                val r = min(maxRh, maxRv).coerceIn(17f * safeDensity, 30f * safeDensity)
                val cy = trayTop + trayAvailH * 0.62f
                val dx = (actualPanelWidthPx - 28f * safeDensity) * 0.31f
                trayRadiusPx = r
                trayCenters = listOf(
                    Offset(trayCenterX - dx, cy),
                    Offset(trayCenterX, cy),
                    Offset(trayCenterX + dx, cy)
                )
            } else {
                // Compact landscape tablet -> balanced 2 + 1 triangle with generous hex size
                val maxRv = (trayAvailH - 12f * safeDensity) / 5.35f
                val maxRh = actualPanelWidthPx * 0.21f
                val r = min(maxRv, maxRh).coerceIn(20f * safeDensity, 44f * safeDensity)
                var topY = trayTop + 6f * safeDensity + 1.95f * r
                var botY = trayBottom - 6f * safeDensity - 0.95f * r
                if (botY - topY > 3.1f * r) {
                    val mid = (topY + botY) / 2f
                    val halfGap = min((botY - topY) / 2f, 1.75f * r)
                    topY = mid - halfGap
                    botY = mid + halfGap
                }
                val dx = actualPanelWidthPx * 0.24f
                trayRadiusPx = r
                trayCenters = listOf(
                    Offset(trayCenterX - dx, topY),
                    Offset(trayCenterX + dx, topY),
                    Offset(trayCenterX, botY)
                )
            }

            return GameLayoutMetrics(
                isTablet = true,
                isLandscapeSplit = true,
                boardLeft = boardLeft,
                boardRight = boardRight,
                boardTop = boardTop,
                boardBottom = boardBottom,
                boardCenter = boardCenter,
                maxHexRadiusPx = 58f * safeDensity,
                panelWidthDp = actualPanelWidthPx / safeDensity,
                panelLeft = panelLeft,
                panelRight = panelRight,
                panelTop = panelTop,
                panelBottom = panelBottom,
                trayTop = trayTop,
                trayBottom = trayBottom,
                trayCenters = trayCenters,
                trayRadiusPx = trayRadiusPx,
                trayHitRadiusPx = (trayRadiusPx * 1.48f).coerceAtLeast(48f * safeDensity)
            )
        }

        // Portrait layout (Phone OR Tablet Portrait)
        val sidePadPx = (if (isTablet) 24f else 10f) * safeDensity
        val boardLeft = leftInsetPx + sidePadPx
        val boardRight = (canvasWidthPx - rightInsetPx - sidePadPx).coerceAtLeast(boardLeft + 140f * safeDensity)

        val topHudAllowancePx = (if (isTablet) 132f else 122f) * safeDensity
        val boardTop = (topInsetPx + topHudAllowancePx)
            .coerceIn(canvasHeightPx * 0.12f, canvasHeightPx * 0.24f)

        val boosterAllowancePx = (if (isTablet) 118f else 108f) * safeDensity
        val boosterTopY = canvasHeightPx - bottomInsetPx - boosterAllowancePx

        val trayGapAboveBoosterPx = (if (isTablet) 80f else 68f) * safeDensity
        val trayY = (boosterTopY - trayGapAboveBoosterPx)
            .coerceIn(canvasHeightPx * 0.68f, canvasHeightPx * 0.83f)

        val boardGapAboveTrayPx = (if (isTablet) 90f else 76f) * safeDensity
        val boardBottom = (trayY - boardGapAboveTrayPx)
            .coerceAtLeast(boardTop + 140f * safeDensity)

        val boardCenter = Offset(
            x = (boardLeft + boardRight) / 2f,
            y = (boardTop + boardBottom) / 2f
        )

        val traySpanPx = min((boardRight - boardLeft) * 0.62f, 440f * safeDensity)
        val trayCx = (boardLeft + boardRight) / 2f
        val trayCenters = listOf(
            Offset(trayCx - traySpanPx / 2f, trayY),
            Offset(trayCx, trayY),
            Offset(trayCx + traySpanPx / 2f, trayY)
        )
        val trayRadiusPx = if (isTablet) 46f * safeDensity else 38f * safeDensity

        return GameLayoutMetrics(
            isTablet = isTablet,
            isLandscapeSplit = false,
            boardLeft = boardLeft,
            boardRight = boardRight,
            boardTop = boardTop,
            boardBottom = boardBottom,
            boardCenter = boardCenter,
            maxHexRadiusPx = (if (isTablet) 58f else 44f) * safeDensity,
            panelWidthDp = 0f,
            panelLeft = 0f,
            panelRight = 0f,
            panelTop = 0f,
            panelBottom = 0f,
            trayTop = trayY - trayRadiusPx * 1.9f,
            trayBottom = boosterTopY,
            trayCenters = trayCenters,
            trayRadiusPx = trayRadiusPx,
            trayHitRadiusPx = (if (isTablet) 66f else 52f) * safeDensity
        )
    }
}
