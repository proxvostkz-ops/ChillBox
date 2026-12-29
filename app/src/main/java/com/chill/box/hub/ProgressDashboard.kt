package com.chill.box.hub

import com.chill.box.core.hostSafePadding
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chill.box.core.*

@Composable
internal fun ProgressDashboard(progress: List<DashboardGame>, hub: HubSettingsViewModel, onBack: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf<HubGame?>(null) }
    val detail = progress.firstOrNull { it.game == selected }
    var collection by rememberSaveable { mutableStateOf(false) }
    val back = {
        when {
            collection -> collection = false
            detail != null -> selected = null
            else -> onBack()
        }
    }
    BackHandler(onBack = back)
    TactileBackground {
        Box(Modifier.fillMaxSize().hostSafePadding(), contentAlignment = Alignment.TopCenter) {
            BoxWithConstraints(Modifier.widthIn(max = 980.dp).fillMaxSize()) {
                val fontScale = LocalDensity.current.fontScale
                val columns = when {
                    maxWidth >= 700.dp * fontScale.coerceAtLeast(1f) -> 4
                    maxWidth >= 326.dp * fontScale.coerceAtLeast(1f) -> 2
                    else -> 1
                }
                val rows = remember(progress, columns) { progress.chunked(columns) }
                Column(Modifier.fillMaxSize().padding(horizontal = if (columns == 4) 16.dp else 10.dp)) {
                    val heading = if (collection) tr("Лисья коллекция", "Foxy’s collection") else detail?.game?.title
                    DashboardHeader(back, heading, collection) { collection = true }
                    if (collection) {
                        BadgeList(hub, detail?.game)
                    } else if (detail != null) {
                        GameDetails(detail, hub)
                    } else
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
                                    DashboardGameCard(entry, Modifier.weight(1f).fillMaxHeight().clickable { selected = entry.game })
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
private fun DashboardHeader(onBack: () -> Unit, title: String?, collection: Boolean, open: () -> Unit) {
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
                Text(title ?: tr("Мой прогресс", "My progress"), color = p.textPrimary,
                    fontSize = if (p.isRetro) 16.sp else 20.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        if (!collection) {
            val label = tr("Достижения", "Achievements")
            Box(Modifier.semantics { contentDescription = label }) {
                SharedIconButton(label = "🏅", buttonSize = 42.dp, onClick = open)
            }
        }
    }
}

@Composable
private fun BadgeList(hub: HubSettingsViewModel, game: HubGame?) {
    val palette = LocalAppPalette.current
    val badges = remember(game) { hub.collection().filter { game == null || it.group == game.name } }
    val unlocked = badges.count { hub.hasReward(it.id) }
    LazyColumn(Modifier.widthIn(max = 620.dp).fillMaxWidth(), contentPadding = PaddingValues(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)) {
        item {
            Text(tr("Получено $unlocked из ${badges.size}", "$unlocked of ${badges.size} earned"),
                color = palette.textPrimary, fontWeight = FontWeight.Bold)
        }
        items(badges, key = { it.id }) { badge ->
            val done = hub.hasReward(badge.id)
            val group = when (badge.group) {
                "all" -> tr("Общие", "Overall")
                "town" -> "ChillTown"
                else -> HubGame.valueOf(badge.group).title
            }
            val color = if (done) palette.accentSage else palette.accentBlue
            Column(Modifier.fillMaxWidth().clip(palette.shape(12.dp)).background(palette.surface)
                .border(1.dp, if (done) color else palette.border, palette.shape(12.dp)).padding(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(group, Modifier.weight(1f), color = color, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(if (done) tr("✓ Получено", "✓ Earned") else "+${badge.reward} ⭐", color = color, fontSize = 13.sp)
                }
                Text(tr(badge.ru, badge.en) + " · " +
                    (if (done) badge.goal.toString() else "${badge.value}/${badge.goal}"),
                    color = palette.textPrimary, fontSize = 15.sp)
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
                    fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            }
            Column(
                Modifier.fillMaxWidth().padding(start = 7.dp, end = 7.dp, top = 5.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                for (mode in entry.modes) DashboardModeRow(entry.game, mode, accent)
            }
        }
    }
}

@Composable
private fun DashboardModeRow(game: HubGame, mode: DashboardMode, accent: Color) {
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
            Text(title, Modifier.weight(1f), color = p.textSecondary, fontSize = 10.sp, lineHeight = 14.sp, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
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
        val detail = if (mode is DashboardMode.Score) {
            val next = scoreMilestones(game).firstOrNull { it > mode.best }
            if (next == null) tr("Все рубежи взяты", "All milestones reached")
                else tr("Цель ", "Next ") + next
        } else tr("Пройдено ", "Cleared ") + (mode as DashboardMode.Campaign).cleared
        Text(detail, color = p.textSecondary, fontSize = 9.sp, lineHeight = 11.sp, maxLines = 1)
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

@Composable
private fun GameDetails(entry: DashboardGame, hub: HubSettingsViewModel) {
    val p = LocalAppPalette.current
    val game = entry.game
    var days by rememberSaveable(game) { mutableStateOf(7) }
    val stats = remember(game, days) { hub.ledger.period(game, days) }
    Column(
        Modifier.widthIn(max = 600.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        DashboardGameCard(entry, Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (range in listOf(7, 30, 0)) {
                val name = if (range == 0) tr("Всё время", "All time") else tr("$range дн.", "$range days")
                Volumetric3DSurface(
                    modifier = Modifier.weight(1f), faceTop = p.surfaceTop, faceBottom = p.surface,
                    lipColor = p.surfaceLip, borderColor = if (range == days) p.accentSage else p.border,
                    cornerDp = 12.dp, depthDp = 3.dp, onClick = { days = range },
                    contentPadding = PaddingValues(6.dp)
                ) {
                    Text(name, color = if (range == days) p.accentSage else p.textPrimary,
                        fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
        val (action, peak) = when (game) {
            HubGame.HEXA_SORT -> tr("Реакции", "Reactions") to tr("Лучшая цепочка", "Longest chain")
            HubGame.BLOCK_BLAST -> tr("Линии", "Lines") to tr("Лучшее комбо", "Best combo")
            HubGame.WATER_SORT -> tr("Колбы собраны", "Flasks filled") to tr("Слоёв за ход", "Most layers poured")
            HubGame.TETRIS -> tr("Ряды", "Rows") to tr("Рядов за ход", "Most rows at once")
            HubGame.ARROWS -> tr("Стрелки выпущены", "Arrows released") to tr("Ходов на одном поле", "Most moves on one board")
            HubGame.GAME_2048 -> tr("Слияния", "Merges") to tr("Крупнейшее слияние", "Largest merge")
            HubGame.MATCH_THREE -> tr("Самоцветы", "Gems cleared") to tr("Лучший каскад", "Best cascade")
            HubGame.LINES_98 -> tr("Шары убраны ходом", "Balls cleared by moves") to tr("Больше всего за ход", "Most in one move")
        }
        val rows = buildList<Pair<String, String>> {
            add(tr("Сеансы", "Sessions") to stats.sessions.toString())
            add(tr("Дни игры", "Days played") to stats.days.toString())
            add(tr("Активное время", "Active time") to tr("${stats.seconds / 60} мин", "${stats.seconds / 60} min"))
            add(tr("Ходы", "Moves") to stats.moves.toString())
            if (entry.modes.any { it is DashboardMode.Campaign })
                add(tr("Новые уровни пройдены", "New levels cleared") to stats.levels.toString())
            add(action to stats.actions.toString())
            add(peak to stats.peak.toString())
            if (game == HubGame.TETRIS) add(tr("Четыре ряда", "Four-row clears") to stats.specials.toString())
            if (game == HubGame.ARROWS) add(tr("Без ошибок", "Flawless clears") to stats.clean.toString())
            if (game == HubGame.MATCH_THREE) {
                add(tr("Бонусные гемы", "Special gems") to stats.specials.toString())
                add(tr("Слои льда", "Ice layers") to stats.ice.toString())
            }
            add(tr("Заработано в игре", "Game earnings") to "+${stats.earned} ⭐")
            add(tr("На бустеры", "Booster costs") to "${stats.spent} ⭐")
        }
        Column(Modifier.fillMaxWidth().clip(p.shape(14.dp)).background(p.surface).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)) {
            for ((label, value) in rows) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(label, Modifier.weight(1f), color = p.textSecondary, fontSize = 14.sp)
                    Text(value, color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
        val prize = com.chill.box.city.prizes.first { it.game == game }.progress(entry)
        Column(Modifier.fillMaxWidth().background(p.surfaceAlt, p.shape(12.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("ChillTown · " + tr(prize.prize.ru, prize.prize.en), color = p.textPrimary, fontWeight = FontWeight.Bold)
            Text(tr(prize.prize.sourceRu, prize.prize.sourceEn), color = p.textSecondary)
            Text(tr(prize.status(true),prize.status(false)), color = p.textPrimary)
            Text(tr("Облики", "Designs") + " · " + prize.level + "/3 · " + prize.prize.goals.joinToString(" / "), color = p.textSecondary)
        }
        Text(tr("Одиночная игра с версии 3.0.48. Пауза дольше двух минут завершает сеанс.",
            "Solo play since 3.0.48. Pauses over two minutes end a session."),
            color = p.textSecondary, fontSize = 12.sp)
    }
}
