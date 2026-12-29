package com.chill.box.hub

import com.chill.box.core.hostSafePadding
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.chill.box.games.arrows.ArrowDir
import com.chill.box.games.arrows.ArrowTile
import com.chill.box.games.arrows.drawArrowBlock
import com.chill.box.games.game2048.draw2048Tile
import com.chill.box.games.watersort.drawLiquidLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chill.box.core.*

internal enum class Challenge(val reward: Int, val ru: String, val en: String) {
    ARROWS(20, "Свободный путь", "Clear the Way"),
    FLASKS(25, "Две краски", "Two Colors"),
    NUMBERS(30, "До 128", "Road to 128");

    val rewardKey: String get() = "offline_challenge_" + name
}

private enum class Direction(val glyph: String, val dc: Int, val dr: Int) {
    LEFT("←", -1, 0), UP("↑", 0, -1), RIGHT("→", 1, 0), DOWN("↓", 0, 1)
}

@Composable
private fun Direction.spoken() = when (this) {
    Direction.LEFT -> tr("Влево", "Left")
    Direction.UP -> tr("Вверх", "Up")
    Direction.RIGHT -> tr("Вправо", "Right")
    Direction.DOWN -> tr("Вниз", "Down")
}

@Composable
private fun cellLabel(i: Int, value: String): String {
    val row = i / 4 + 1
    val col = i % 4 + 1
    return tr("Строка $row, столбец $col, $value", "Row $row, column $col, $value")
}

private val arrowSaver = Saver<List<Direction?>, IntArray>(
    save = { list -> list.map { it?.ordinal ?: -1 }.toIntArray() },
    restore = { codes -> codes.map { Direction.entries.getOrNull(it) } }
)

internal fun packChallengeTubes(tubes: List<List<Int>>) =
    IntArray(16) { i -> tubes[i / 4].getOrNull(i % 4) ?: 0 }

internal fun unpackChallengeTubes(data: IntArray) =
    data.toList().chunked(4).map { tube -> tube.filter { it != 0 } }

private val tubeSaver = Saver<List<List<Int>>, IntArray>(
    save = { packChallengeTubes(it) }, restore = ::unpackChallengeTubes
)
private val numberSaver = Saver<List<Int>, IntArray>(
    save = { it.toIntArray() }, restore = { it.toList() }
)

private val arrowChallenge = List<Direction?>(16) { i ->
    when (i) {
        1, 6 -> Direction.UP
        2, 10 -> Direction.LEFT
        5 -> Direction.RIGHT
        9 -> Direction.DOWN
        else -> null
    }
}
private val flaskChallenge = listOf(listOf(1, 1, 2, 2), listOf(2, 2, 1, 1), emptyList(), emptyList())
internal val numberChallenge = listOf(16, 0, 16, 0, 0, 32, 0, 0, 16, 0, 16, 0, 0, 0, 0, 32)

@Composable
internal fun OfflineChallenges(hub: HubSettingsViewModel, onBack: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf<Challenge?>(null) }
    var restart by rememberSaveable { mutableIntStateOf(0) }
    val back: () -> Unit = { if (selected == null) onBack() else selected = null }
    BackHandler(onBack = back)
    val p = LocalAppPalette.current
    TactileBackground {
        Box(Modifier.fillMaxSize().hostSafePadding(), contentAlignment = Alignment.TopCenter) {
            val challenge = selected
            if (challenge == null) {
                Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SharedIconButton(label = "←", buttonSize = 42.dp, onClick = back)
                        Text(tr("Испытания", "Challenges"),
                            Modifier.weight(1f), color = p.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    var weekly by rememberSaveable { mutableStateOf(false) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TactileSecondaryButton(text = tr("Задачи", "Puzzles"), onClick = { weekly = false },
                            modifier = Modifier.weight(1f), compact = true, enabled = weekly)
                        TactileSecondaryButton(text = tr("Неделя", "Weekly"), onClick = { weekly = true },
                            modifier = Modifier.weight(1f), compact = true, enabled = !weekly)
                    }
                    if (weekly) WeeklyPanel(hub) else {
                        Text(tr("Короткие задачи на фиксированных полях. Повторяй в любое время.",
                            "Short puzzles on fixed boards. Play again any time."), color = p.textSecondary)
                        for (item in Challenge.entries) {
                            val status = if (hub.hasReward(item.rewardKey)) tr("Пройдено", "Solved") else "+" + item.reward + " ⭐"
                            TactilePrimaryButton(text = tr(item.ru, item.en) + " · " + status, modifier = Modifier.fillMaxWidth(),
                                onClick = { selected = item; restart++ })
                        }
                        Text(tr("Звёзды начисляются за первое решение каждой задачи.",
                            "Earn stars the first time you solve each puzzle."), color = p.textSecondary)
                    }
                }
            } else key(challenge, restart) {
                val won = when (challenge) {
                    Challenge.ARROWS -> ArrowChallengeBoard(back) { restart++ }
                    Challenge.FLASKS -> FlaskChallengeBoard(back) { restart++ }
                    Challenge.NUMBERS -> NumberChallengeBoard(back) { restart++ }
                }
                LaunchedEffect(won) {
                    if (won && hub.awardOnce(challenge.rewardKey, challenge.reward)) hub.playVictoryChime()
                }
            }
        }
    }
}

@Composable
private fun ChallengeStage(
    challenge: Challenge, message: String, counter: String, steps: Int, total: Int,
    won: Boolean, back: () -> Unit, restart: () -> Unit,
    controls: (@Composable () -> Unit)? = null, board: @Composable () -> Unit
) {
    val p = LocalAppPalette.current
    val accent = if (won || p.isHighContrast) p.accentSage else when (challenge) {
        Challenge.ARROWS -> p.accentBlue
        Challenge.FLASKS -> p.accentRose
        Challenge.NUMBERS -> p.accentSage
    }
    @Composable fun title() {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SharedIconButton(label = "←", buttonSize = 46.dp, onClick = back)
            Volumetric3DSurface(Modifier.weight(1f).heightIn(min = 46.dp), lerp(p.surfaceTop, accent, .16f),
                p.surface, p.surfaceLip, accent, contentPadding = PaddingValues(9.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChillVectorIcon(when (challenge) {
                        Challenge.ARROWS -> ChillIconType.ARROW_TILE
                        Challenge.FLASKS -> ChillIconType.TUBE_PLUS
                        Challenge.NUMBERS -> ChillIconType.NUMBERS
                    }, size = 24.dp, accent = accent)
                    Text(tr(challenge.ru, challenge.en), Modifier.weight(1f), color = p.textPrimary,
                        fontSize = if (p.isRetro) 16.sp else 19.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
    @Composable fun status() {
        Volumetric3DSurface(Modifier.fillMaxWidth(), p.surfaceTop, p.surface, p.surfaceLip, p.border,
            contentPadding = PaddingValues(14.dp), showSpecular = false) {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (won) tr("Решено!", "Solved!") else counter, Modifier.weight(1f),
                        color = p.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    if (won) ChillVectorIcon(ChillIconType.TROPHY, size = 22.dp, accent = accent)
                    Text("$steps / $total", color = p.textPrimary, fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(total) {
                        Box(Modifier.weight(1f).height(7.dp).background(if (it < steps) accent else p.recessedFill, p.shape(4.dp)))
                    }
                }
                Text(message, color = p.textSecondary, fontSize = 15.sp, lineHeight = 20.sp, minLines = 2)
            }
        }
    }
    @Composable fun actions() {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (controls != null && !won) controls()
            if (won) TactilePrimaryButton(text = tr("К испытаниям", "Challenges"), onClick = back, modifier = Modifier.fillMaxWidth())
            TactileSecondaryButton(text = tr("Сначала", "Restart"), onClick = restart,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp))
        }
    }
    @Composable fun frame(side: androidx.compose.ui.unit.Dp) {
        Volumetric3DSurface(Modifier.size(side), p.surfaceTop, p.surface, p.surfaceLip, accent,
            cornerDp = 23.dp, depthDp = 6.dp, contentPadding = PaddingValues(10.dp)) {
            Box(Modifier.fillMaxSize().clip(p.shape(16.dp)).background(p.surfaceAlt)
                .border(1.dp, p.border, p.shape(16.dp)).padding(8.dp)) { board() }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
        val h = maxHeight
        val wide = maxWidth >= 570.dp && maxWidth > h * 1.18f
        val side = minOf(maxWidth * .49f, h, 540.dp)
        val stack = Modifier.verticalScroll(rememberScrollState()).heightIn(min = h)
        if (wide) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.widthIn(max = minOf(this@BoxWithConstraints.maxWidth - side - 16.dp, 420.dp)).then(stack),
                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
                title()
                status()
                actions()
            }
            frame(side)
        } else androidx.compose.ui.layout.Layout(
            modifier = Modifier.widthIn(max = 540.dp).fillMaxWidth().then(stack),
            content = {
                Box { title() }
                Box { status() }
                Box { frame(540.dp) }
                Box { actions() }
            }
        ) { children, constraints ->
            // Scroll provides the viewport as minHeight. Measure text and controls
            // first so a wrapped hint or the second victory button gets real space.
            val width = constraints.maxWidth
            val loose = constraints.copy(minHeight = 0)
            val header = children[0].measure(loose)
            val info = children[1].measure(loose)
            val buttons = children[3].measure(loose)
            val fixed = header.height + info.height + buttons.height
            val gap = 10.dp.roundToPx()
            val field = challengeSidePx(width, constraints.minHeight, fixed, gap, 200.dp.roundToPx())
            val grid = children[2].measure(androidx.compose.ui.unit.Constraints.fixed(field, field))
            val height = maxOf(constraints.minHeight, fixed + field + gap * 3)
            val space = (height - fixed - field) / 3
            layout(width, height) {
                header.placeRelative(0, 0)
                info.placeRelative(0, header.height + space)
                grid.placeRelative((width - field) / 2, header.height + info.height + 2 * space)
                buttons.placeRelative(0, height - buttons.height)
            }
        }
    }
}

@Composable
private fun ChallengeGrid(cell: @Composable (Int, Modifier) -> Unit) {
    val p = LocalAppPalette.current
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(4) { row ->
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(4) { col ->
                    val shape = p.shape(11.dp)
                    cell(row * 4 + col, Modifier.weight(1f).fillMaxHeight().clip(shape)
                        .background(p.recessedFill).border(1.dp, p.border.copy(alpha = .42f), shape))
                }
            }
        }
    }
}

@Composable
private fun challengePaint(): android.graphics.Paint {
    val face = rememberStudioTypeface(LocalAppPalette.current.isRetro)
    return remember(face) {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            typeface = face
            textAlign = android.graphics.Paint.Align.CENTER
        }
    }
}

@Composable
private fun ArrowChallengeBoard(back: () -> Unit, restart: () -> Unit): Boolean {
    var board by rememberSaveable(stateSaver = arrowSaver) { mutableStateOf(arrowChallenge) }
    var blocked by rememberSaveable { mutableStateOf(false) }
    val p = LocalAppPalette.current
    val paint = challengePaint()
    val path = remember { Path() }
    val left = board.count { it != null }
    val total = arrowChallenge.count { it != null }
    ChallengeStage(Challenge.ARROWS,
        if (blocked) tr("Впереди другая стрелка. Сначала освободи ей путь.", "Another arrow is blocking the path. Free it first.")
        else tr("Выпусти все стрелки. Нажми на ту, у которой свободен путь.", "Free all arrows. Tap an arrow with a clear path."),
        tr("На свободе", "Released"), total - left, total, left == 0, back, restart) {
        ChallengeGrid { i, mod ->
            val dir = board[i]
            if (dir == null) Box(mod)
            else {
                val col = i % 4
                val row = i / 4
                val tile = ArrowTile(i.toLong(), col, row, ArrowDir.valueOf(dir.name), when (dir) {
                    Direction.UP -> TileColor.SAGE
                    Direction.DOWN -> TileColor.DUSTY_ROSE
                    Direction.LEFT -> TileColor.POWDER_BLUE
                    Direction.RIGHT -> TileColor.APRICOT
                })
                val label = cellLabel(i, dir.spoken())
                Canvas(mod.semantics { contentDescription = label }.clickable {
                    var c = col + dir.dc
                    var r = row + dir.dr
                    blocked = false
                    while (c in 0..3 && r in 0..3) {
                        if (board[r * 4 + c] != null) { blocked = true; break }
                        c += dir.dc
                        r += dir.dr
                    }
                    if (!blocked) board = board.toMutableList().apply { set(i, null) }
                }) { drawArrowBlock(0f, 0f, size.minDimension, tile, p, 1f, 0f, path, paint) }
            }
        }
    }
    return left == 0
}

@Composable
private fun FlaskChallengeBoard(back: () -> Unit, restart: () -> Unit): Boolean {
    var tubes by rememberSaveable(stateSaver = tubeSaver) { mutableStateOf(flaskChallenge) }
    var selected by rememberSaveable { mutableStateOf<Int?>(null) }
    val p = LocalAppPalette.current
    val full = tubes.count { it.size == 4 && it.distinct().size == 1 }
    val solved = full == 2
    ChallengeStage(Challenge.FLASKS,
        if (selected == null) tr("Собери один цвет в каждой полной колбе.", "Sort each color into its own full flask.")
        else tr("Выбери пустую колбу или колбу с таким же цветом сверху.", "Choose an empty flask or one with the same top color."),
        tr("Готовые колбы", "Sorted flasks"), full, 2, solved, back, restart) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((index, tube) in tubes.withIndex()) {
                val active = selected == index
                val layers = if (tube.isEmpty()) tr("пустая", "empty")
                    else tr("сверху вниз ", "top to bottom ") + tube.asReversed().joinToString()
                val label = tr("Колба ", "Flask ") + (index + 1) + ", " + layers
                val edge = if (active) p.accentSage else p.border
                Column(Modifier.weight(1f).fillMaxHeight().clip(p.shape(13.dp))
                    .background(if (active) p.accentSageSoft else p.surfaceAlt)
                    .semantics { this.selected = active; contentDescription = label }.clickable(enabled = !solved) {
                        val source = selected
                        if (source == null) {
                            if (tube.isNotEmpty()) selected = index
                        } else {
                            selected = null
                            if (index == source) return@clickable
                            val from = tubes[source]
                            val color = from.last()
                            if (tube.size < 4 && (tube.isEmpty() || tube.last() == color)) {
                                val count = minOf(4 - tube.size, from.asReversed().takeWhile { it == color }.size)
                                tubes = tubes.toMutableList().apply {
                                    set(source, from.dropLast(count))
                                    set(index, tube + from.takeLast(count))
                                }
                            }
                        }
                    }.padding(vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(if (active) 0.dp else 10.dp))
                    Box(Modifier.fillMaxWidth(.96f).height(11.dp).background(p.surfaceTop, p.shape(5.dp))
                        .border(2.dp, edge, p.shape(5.dp)))
                    Box(Modifier.fillMaxWidth(.82f).weight(1f).clip(p.shape(18.dp))
                        .background(p.recessedFill).border(2.dp, edge, p.shape(18.dp)).padding(4.dp)) {
                        Column(Modifier.fillMaxSize().clip(p.shape(14.dp)).padding(top = 8.dp)) {
                            for (level in 3 downTo 0) {
                                val value = tube.getOrNull(level)
                                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                    if (value != null) {
                                        val style = p.tileStyle(if (value == 1) TileColor.POWDER_BLUE else TileColor.DUSTY_ROSE)
                                        Canvas(Modifier.matchParentSize()) { drawLiquidLayer(0f, 0f, size.width, size.height, style, p) }
                                        Text(value.toString(), Modifier.clearAndSetSemantics {}, color = style.textColor, fontWeight = FontWeight.Black, fontSize = 16.sp)
                                    }
                                }
                            }
                        }
                        if (!p.isRetro && !p.isHighContrast) Box(Modifier.padding(start = 4.dp, top = 10.dp)
                            .width(3.dp).fillMaxHeight(.78f).background(Color.White.copy(alpha = .26f), p.shape(2.dp)))
                    }
                    Spacer(Modifier.height(if (active) 16.dp else 6.dp))
                    Volumetric3DSurface(Modifier.fillMaxWidth().heightIn(min = 40.dp), p.surfaceTop, p.surface,
                        p.surfaceLip, edge, depthDp = 3.dp, cornerDp = 12.dp) {
                        Text(if (active) "✓" else (index + 1).toString(), Modifier.clearAndSetSemantics {}, color = p.textPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    return solved
}

@Composable
private fun NumberChallengeBoard(back: () -> Unit, restart: () -> Unit): Boolean {
    var board by rememberSaveable(stateSaver = numberSaver) { mutableStateOf(numberChallenge) }
    var turns by rememberSaveable { mutableIntStateOf(0) }
    val solved = 128 in board
    val p = LocalAppPalette.current
    val paint = challengePaint()
    ChallengeStage(Challenge.NUMBERS,
        if (!solved && turns == 5) tr("Ходы закончились. Попробуем другой путь?", "Out of moves. Try a different route?")
        else tr("Собери 128 за пять ходов. Новые плитки не появляются.", "Reach 128 in five moves. No new tiles spawn."),
        tr("Ходы", "Moves"), turns, 5, solved, back, restart,
        controls = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                for (direction in Direction.entries) {
                    Volumetric3DSurface(Modifier.weight(1f).height(54.dp), p.surfaceTop, p.surface,
                        p.surfaceLip, p.border, enabled = turns < 5, onClick = {
                            if (!solved && turns < 5) {
                                val next = moveNumberChallenge(board, direction.ordinal)
                                if (next != board) { board = next; turns++ }
                            }
                        }) {
                        val directionLabel = direction.spoken()
                        Text(direction.glyph, Modifier.clearAndSetSemantics { contentDescription = directionLabel }, color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                    }
                }
            }
        }) {
        ChallengeGrid { i, mod ->
            val value = board[i]
            val label = cellLabel(i, value.toString())
            if (value == 0) Box(mod)
            else Canvas(mod.semantics { contentDescription = label }) {
                draw2048Tile(0f, 0f, size.minDimension, value, p, paint, 1f)
            }
        }
    }
    return solved
}

internal fun moveNumberChallenge(board: List<Int>, direction: Int): List<Int> {
    val dir = Direction.entries[direction]
    val result = board.toMutableList()
    for (line in 0..3) {
        val positions = (0..3).map { offset ->
            when (dir) {
                Direction.LEFT -> line * 4 + offset
                Direction.RIGHT -> line * 4 + 3 - offset
                Direction.UP -> offset * 4 + line
                Direction.DOWN -> (3 - offset) * 4 + line
            }
        }
        val occupied = positions.map(board::get).filter { it > 0 }
        var source = 0
        for (pos in positions) {
            val tile = occupied.getOrElse(source) { 0 }
            val merges = tile != 0 && occupied.getOrNull(source + 1) == tile
            result[pos] = if (merges) tile * 2 else tile
            source += if (merges) 2 else 1
        }
    }
    return result
}

@Composable
private fun WeeklyPanel(hub: HubSettingsViewModel) {
    val p = LocalAppPalette.current
    var week by remember(hub) { mutableStateOf(hub.week()) }
    var choosing by remember(week.start) { mutableStateOf(false) }
    LaunchedEffect(hub) {
        while (true) {
            val now = java.time.ZonedDateTime.now()
            val next = java.time.LocalDate.ofEpochDay(week.start + 7).atStartOfDay(now.zone)
            kotlinx.coroutines.delay(java.time.Duration.between(now, next).toMillis().coerceAtLeast(1000L))
            week = hub.week()
        }
    }
    Text(tr("Выполнено", "Completed") + " · ${week.completed}/5", color = p.textPrimary,
        fontWeight = FontWeight.Bold, fontSize = 18.sp)
    Text(tr("За любые три задания ещё 35 ⭐. Награды начисляются автоматически. Новая неделя начинается в понедельник.",
        "Any three goals earn an extra 35 ⭐. Rewards are automatic. Goals refresh on Monday."),
        color = p.textSecondary)
    for (task in week.tasks) {
        Column(Modifier.fillMaxWidth().background(p.surface, p.shape(14.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(tr(task.ru, task.en), color = p.textPrimary, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${minOf(task.count, task.target.toLong())}/${task.target}", color = p.textSecondary)
                Text((if (task.done) "✓ " else "") + "+${task.reward} ⭐", color = p.textPrimary)
            }
            Box(Modifier.fillMaxWidth().height(6.dp).background(p.surfaceLip, p.shape(3.dp))) {
                Box(Modifier.fillMaxWidth((task.count.toFloat() / task.target).coerceIn(0f, 1f))
                    .fillMaxHeight().background(p.accentSage, p.shape(3.dp)))
            }
            if (choosing && !task.done) TactileSecondaryButton(text = tr("Заменить", "Replace"),
                compact = true, onClick = { week = hub.replaceGoal(week.start, task.id); choosing = false })
        }
    }
    if (!week.replaced && week.completed < 5) TactileSecondaryButton(
        text = if (choosing) tr("Отмена", "Cancel") else tr("Бесплатная замена · 1", "Free replacement · 1"),
        onClick = { choosing = !choosing })
}

internal fun challengeSidePx(width: Int, viewport: Int, fixed: Int, gap: Int, minimum: Int): Int =
    minOf(width, maxOf(minimum, viewport - fixed - gap * 3))
