package com.chill.box.hub

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chill.box.core.*

@Composable
internal fun ProgressDashboard(progress: List<DashboardGame>, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    TactileBackground {
        Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            BoxWithConstraints(Modifier.widthIn(max = 980.dp).fillMaxSize()) {
                val fontScale = LocalDensity.current.fontScale
                val columns = when {
                    maxWidth >= 640.dp && fontScale <= 1.3f -> 4
                    maxWidth >= 310.dp && fontScale <= 1.55f -> 2
                    else -> 1
                }
                val rows = remember(progress, columns) { progress.chunked(columns) }
                Column(Modifier.fillMaxSize().padding(horizontal = if (columns == 4) 16.dp else 10.dp)) {
                    DashboardHeader(onBack)
                    LazyColumn(
                        Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(top = 6.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        items(rows, key = { it.first().game.name }) { row ->
                            Row(
                                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                for (entry in row) {
                                    DashboardGameCard(entry, Modifier.weight(1f).fillMaxHeight())
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardHeader(onBack: () -> Unit) {
    val p = LocalAppPalette.current
    Row(
        Modifier.fillMaxWidth().padding(top = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SharedIconButton(label = "←", buttonSize = 42.dp, onClick = onBack)
        Volumetric3DSurface(
            modifier = Modifier.weight(1f),
            faceTop = if (p.isHighContrast) p.surfaceTop else lerp(p.surfaceTop, p.accentBlue, .24f),
            faceBottom = p.surface,
            lipColor = p.surfaceLip,
            borderColor = if (p.isHighContrast) p.border else p.accentBlue,
            cornerDp = 15.dp,
            depthDp = 3.dp,
            contentAlignment = Alignment.CenterStart,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                ChillVectorIcon(ChillIconType.TROPHY, size = 22.dp, accent = p.accentBlue)
                Text(tr("Мой прогресс", "My progress"), color = p.textPrimary,
                    fontSize = if (p.isRetro) 16.sp else 20.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

private fun HubGame.dashboardIcon(): ChillIconType = when (this) {
    HubGame.HEXA_SORT -> ChillIconType.MOVE_STACK
    HubGame.BLOCK_BLAST -> ChillIconType.GRID_BLOCKS
    HubGame.WATER_SORT -> ChillIconType.TUBE_PLUS
    HubGame.TETRIS -> ChillIconType.TETRIS_BRICK
    HubGame.ARROWS -> ChillIconType.ARROW_TILE
    HubGame.GAME_2048 -> ChillIconType.NUMBERS
    HubGame.MATCH_THREE -> ChillIconType.GEM
    HubGame.LINES_98 -> ChillIconType.ORB
}

@Composable
private fun DashboardGameCard(entry: DashboardGame, modifier: Modifier) {
    val p = LocalAppPalette.current
    val accent = if (p.isHighContrast) p.accentSage else when (entry.game) {
        HubGame.HEXA_SORT, HubGame.WATER_SORT, HubGame.LINES_98 -> p.accentBlue
        HubGame.BLOCK_BLAST, HubGame.ARROWS, HubGame.MATCH_THREE -> p.accentRose
        HubGame.TETRIS, HubGame.GAME_2048 -> p.accentSage
    }
    Volumetric3DSurface(
        modifier = modifier,
        faceTop = p.surfaceTop,
        faceBottom = p.surface,
        lipColor = p.surfaceLip,
        borderColor = p.border,
        cornerDp = 13.dp,
        depthDp = 3.dp,
        showSpecular = false,
        contentAlignment = Alignment.TopStart
    ) {
        Column(Modifier.fillMaxWidth()) {
            val bandShape = p.shape(8.dp)
            Row(
                Modifier.fillMaxWidth().padding(start = 3.dp, end = 3.dp, top = 3.dp)
                    .clip(bandShape)
                    .background(if (p.isHighContrast) p.surfaceAlt else lerp(p.surfaceTop, accent, .19f))
                    .studioSurfaceFinish(p, 8.dp)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                ChillVectorIcon(entry.game.dashboardIcon(), size = 17.dp, accent = accent)
                Text(entry.game.title, color = p.textPrimary,
                    fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.ExtraBold)
            }
            Column(
                Modifier.fillMaxWidth().padding(start = 7.dp, end = 7.dp, top = 5.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                for (mode in entry.modes) DashboardModeRow(mode, accent)
            }
        }
    }
}

@Composable
private fun DashboardModeRow(mode: DashboardMode, accent: Color) {
    val p = LocalAppPalette.current
    val title = tr(mode.titleRu, mode.titleEn)
    val value = when (mode) {
        is DashboardMode.Score -> mode.best.toString()
        is DashboardMode.Campaign -> "${mode.level}/${mode.total}"
    }
    val description = when (mode) {
        is DashboardMode.Score -> tr("Лучший счёт: ${mode.best}", "Best score: ${mode.best}")
        is DashboardMode.Campaign -> when {
            mode.complete -> tr("Кампания пройдена, ${mode.total} уровней", "Campaign cleared, ${mode.total} levels")
            mode.milestone -> tr("Уровень ${mode.level}, рубеж ${mode.total}", "Level ${mode.level}, milestone ${mode.total}")
            else -> tr("Уровень ${mode.level} из ${mode.total}", "Level ${mode.level} of ${mode.total}")
        }
    }
    Column(Modifier.semantics(mergeDescendants = true) { stateDescription = description }) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(title, Modifier.weight(1f), color = p.textSecondary, fontSize = 10.sp, lineHeight = 13.sp,
                fontWeight = FontWeight.Bold)
            val icon = when {
                mode is DashboardMode.Score -> ChillIconType.TROPHY
                mode is DashboardMode.Campaign && mode.complete -> ChillIconType.STAR
                mode is DashboardMode.Campaign && mode.milestone -> ChillIconType.TARGET
                else -> null
            }
            if (icon != null) ChillVectorIcon(icon, size = 11.dp, accent = accent)
            Text(value, color = p.textPrimary, fontSize = 11.sp, lineHeight = 14.sp,
                fontWeight = FontWeight.ExtraBold, softWrap = false)
        }
        Spacer(Modifier.height(3.dp))
        val isCampaign = mode is DashboardMode.Campaign
        val fraction = mode.fraction
        val shape = p.shape(3.dp)
        Box(
            Modifier.fillMaxWidth().height(6.dp).clip(shape)
                .background(p.recessedFill).border(1.dp, p.border, shape)
                .then(if (isCampaign) Modifier.semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                } else Modifier)
        ) {
            Canvas(Modifier.matchParentSize().padding(1.dp)) {
                val fillWidth = (size.width * fraction).coerceIn(minOf(4.dp.toPx(), size.width), size.width)
                drawRect(accent, size = Size(fillWidth, size.height))
            }
        }
    }
}
