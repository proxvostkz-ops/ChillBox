package com.chill.box.games.hexa

import com.chill.box.core.StarEconomy

import com.chill.box.core.AppLanguage
import com.chill.box.core.ChillLocale
import com.chill.box.core.t

import com.chill.box.core.CampaignPackCatalog
import com.chill.box.core.CampaignTrack
import com.chill.box.core.TileColor

import kotlin.math.abs
import kotlin.math.roundToInt

object LevelRepository {

    const val BASE_LEVELS = 200
    val TOTAL_LEVELS: Int get() = CampaignPackCatalog.totalLevels(CampaignTrack.HEXA_CLASSIC)
    const val LEVEL_TARGET_SCORE = 1000
    const val INFINITY_BOOSTER_STEP = 5000
    const val BOOSTER_PRICE = StarEconomy.HEX

    private data class BoardTemplate(
        val name: String,
        val coords: Set<HexCoord>
    )

    private enum class SymMode { ROT2, MIRROR_V, EXACT }

    private val gridR2: Set<HexCoord> by lazy { generateHexRingGrid(2) }
    private val gridR3: Set<HexCoord> by lazy { generateHexRingGrid(3) }
    private val gridR4: Set<HexCoord> by lazy { generateHexRingGrid(4) }

    private val gridTall: Set<HexCoord> by lazy {
        buildSet {
            for (q in -2..2) {
                for (r in -3..3) {
                    if (abs(q + r) <= 3 && abs(r) <= 3) {
                        add(HexCoord(q, r))
                    }
                }
            }
        }
    }

    private val gridR4Tall: Set<HexCoord> by lazy {
        gridR4.filterTo(LinkedHashSet()) { abs(it.q) <= 3 }
    }

    private val gridR4TrimA: Set<HexCoord> by lazy {
        gridR4.filterTo(LinkedHashSet()) { abs(it.q) <= 3 && abs(it.r) <= 3 }
    }

    private val gridR4TrimB: Set<HexCoord> by lazy {
        gridR4.filterTo(LinkedHashSet()) { abs(it.q) <= 3 && abs(it.q + it.r) <= 3 }
    }

    private val gridR4TrimC: Set<HexCoord> by lazy {
        gridR4.filterTo(LinkedHashSet()) { abs(it.r) <= 3 && abs(it.q + it.r) <= 3 }
    }

    /**
     * Flat-top 7x8 hex grid (7 columns x 8 rows = 56 open cells) for Infinity mode.
     */
    private val infinityGrid: Set<HexCoord> by lazy {
        val result = LinkedHashSet<HexCoord>(56)
        for (col in -3..3) {
            for (row in -4..3) {
                val q = col
                val r = row - (col - (col and 1)) / 2
                result.add(HexCoord(q, r))
            }
        }
        result
    }

    private val templates: List<BoardTemplate> by lazy { build200Templates() }

    fun getLevelName(levelNumber: Int): String {
        if (ChillLocale.current == AppLanguage.EN) return "Board #$levelNumber"
        return getLevelNameRu(levelNumber)
    }
    private fun getLevelNameRu(levelNumber: Int): String {
        val clamped = levelNumber.coerceIn(1, TOTAL_LEVELS)
        return if (clamped <= templates.size) {
            templates[clamped - 1].name
        } else {
            "Доп. поле #$clamped"
        }
    }

    fun getTierSubtitle(tierIndex: Int): String = when (tierIndex) {
        0 -> t("Глава 1 (1–50): Спокойный старт • 3–5 цветов", "Chapter 1 (1–50): Calm Start • 3–5 colors")
        1 -> t("Глава 2 (51–100): Геометрия и мосты • 5–7 цветов", "Chapter 2 (51–100): Bridges & Shapes • 5–7 colors")
        2 -> t("Глава 3 (101–150): Сложные лабиринты • 7–8 цветов", "Chapter 3 (101–150): Tricky Mazes • 7–8 colors")
        3 -> t("Глава 4 (151–200): Мастер-поля • 8–10 цветов", "Chapter 4 (151–200): Master Boards • 8–10 colors")
        else -> {
            val start = tierIndex * 50 + 1
            val end = (tierIndex + 1) * 50
            t("Глава ${tierIndex + 1} ($start–$end): Новые поля • Все 10 цветов", "Chapter ${tierIndex + 1} ($start–$end): Bonus Boards • All 10 colors")
        }
    }

    fun getLevel(levelNumber: Int, mode: HexGameMode): LevelConfig {
        if (mode == HexGameMode.INFINITY) return infinityConfig(0)
        val original = buildClassicBoard(levelNumber)
        return if (original.number <= BASE_LEVELS) rebalanceCampaign(original) else original
    }

    // Retain the original deterministic board and deals for local multiplayer peers.
    internal fun getDuelLevel(): LevelConfig = buildClassicBoard(15)

    private fun buildClassicBoard(levelNumber: Int): LevelConfig {
        val clamped = levelNumber.coerceIn(1, TOTAL_LEVELS)
        val template = if (clamped <= templates.size) {
            templates[clamped - 1]
        } else {
            val baseIdx = 150 + ((clamped - BASE_LEVELS - 1) % 50)
            templates[baseIdx].copy(name = getLevelName(clamped))
        }
        val progress = ((clamped - 1) / (BASE_LEVELS - 1).toFloat()).coerceIn(0f, 1f)

        // Tactical, engaging difficulty progression across 200 levels (5 up to all 10 distinct colors)
        val colorCount = when {
            clamped <= 10 -> 5
            clamped <= 35 -> 6
            clamped <= 75 -> 7
            clamped <= 120 -> 8
            clamped <= 165 -> 9
            else -> TileColor.entries.size // All 10 colors
        }

        // Multi-color stacks appear right from Level 1, ramping up to 4-color stacks in the second half
        val maxColorsPerStack = when {
            clamped <= 85 -> 3
            else -> 4
        }

        // Never drop below 2 colors in mixed stacks (single-color stacks are strictly governed by monochromeChance)
        val minColorsInMixed = 2

        // Rare monochrome stacks: 15% on Level 1 smoothly tightening down to 4% on Level 200
        val monochromeChance = (0.15f - progress * 0.11f).coerceIn(0.04f, 0.15f)

        val maxTilesPerGroup = when {
            clamped <= 60 -> 3
            else -> 4
        }

        val starterStacksCount = when {
            clamped <= 25 -> 4
            clamped <= 100 -> 5
            else -> 6
        }

        val ordered = bfsOrderFromCenter(template.coords)
        // Initial open ratio tightens smoothly from 70% (L1) down to 38% (L200), always >= 10 open hexes
        val openFraction = 0.70f - progress * 0.32f
        val openInitialCount = (ordered.size * openFraction).roundToInt().coerceAtLeast(10)

        val lockedCount = (ordered.size - openInitialCount).coerceAtLeast(0)
        // Locked hexes unlock across 40..360 pts on L1, stretching up to 80..880 pts on L200
        val minUnlock = (40 + progress * 40).roundToInt()
        val maxUnlock = (360 + progress * 520).roundToInt()

        val cells = LinkedHashMap<HexCoord, Int>(ordered.size)
        ordered.forEachIndexed { index, coord ->
            val threshold = if (index < openInitialCount || lockedCount == 0) {
                0
            } else {
                val step = index - openInitialCount
                val frac = if (lockedCount == 1) 0.5f else step.toFloat() / (lockedCount - 1).toFloat()
                val raw = minUnlock + frac * (maxUnlock - minUnlock)
                (((raw / 10f).roundToInt()) * 10).coerceIn(40, LEVEL_TARGET_SCORE - 100)
            }
            cells[coord] = threshold
        }

        return LevelConfig(
            number = clamped,
            name = template.name,
            targetScore = LEVEL_TARGET_SCORE,
            availableColors = TileColor.entries.take(colorCount),
            cells = cells,
            minColorsInMixed = minColorsInMixed,
            maxColorsPerStack = maxColorsPerStack,
            monochromeChance = monochromeChance,
            maxTilesPerGroup = maxTilesPerGroup,
            starterStacksCount = starterStacksCount
        )
    }

    private fun rebalanceCampaign(board: LevelConfig): LevelConfig {
        val level = board.number
        val progress = (level - 1) / (BASE_LEVELS - 1f)
        val lockedProgress = progress * progress
        val colorCount = when (level) {
            in 1..10 -> 3
            in 11..28 -> 4
            in 29..55 -> 5
            in 56..85 -> 6
            in 86..120 -> 7
            in 121..159 -> 8
            in 160..184 -> 9
            else -> TileColor.entries.size
        }
        val openRatio = when (level) {
            in 1..10 -> 1f
            in 11..50 -> 1f - (level - 10) / 40f * .18f
            in 51..100 -> .82f - (level - 50) / 50f * .18f
            in 101..150 -> .64f - (level - 100) / 50f * .15f
            else -> .49f - (level - 150) / 50f * .11f
        }
        val minimumOpen = when {
            level <= 50 -> 16
            level <= 100 -> 14
            else -> 10
        }
        val openCount = (board.cells.size * openRatio).roundToInt().coerceIn(minimumOpen, board.cells.size)
        val lockedCount = board.cells.size - openCount
        val firstLock = 10f + 70f * lockedProgress
        val lastLock = 40f + 840f * lockedProgress
        val cells = board.cells.keys.withIndex().associateTo(LinkedHashMap(board.cells.size)) { (i, coord) ->
            val threshold = if (i < openCount) {
                0
            } else {
                val fromFirst = (i - openCount).toFloat() / (lockedCount - 1).coerceAtLeast(1)
                ((firstLock + (lastLock - firstLock) * fromFirst) / 10f).roundToInt() * 10
            }
            coord to threshold
        }
        return board.copy(
            availableColors = TileColor.entries.take(colorCount),
            cells = cells,
            maxColorsPerStack = when {
                level <= 36 -> 2
                level <= 110 -> 3
                else -> 4
            },
            monochromeChance = (.62f - progress * .58f).coerceAtLeast(.04f),
            starterStacksCount = when (level) {
                in 1..8 -> 1
                in 9..25 -> 2
                in 26..50 -> 3
                in 51..85 -> 4
                in 86..125 -> 5
                else -> 6
            },
            starterMixedChance = (.18f + progress * .90f).coerceAtMost(.85f)
        )
    }

    private val infinityStages by lazy {
        val start = buildInfinityBoard()
        listOf(start, start.copy(availableColors = TileColor.entries.take(6), maxColorsPerStack = 3),
            start.copy(availableColors = TileColor.entries.take(7), maxColorsPerStack = 3))
    }

    internal fun infinityConfig(score: Int): LevelConfig = infinityStages[when {
        score < 5_000 -> 0
        score < 15_000 -> 1
        else -> 2
    }]

    private fun buildInfinityBoard(): LevelConfig {
        val cells = LinkedHashMap<HexCoord, Int>(infinityGrid.size)
        for (coord in infinityGrid) {
            cells[coord] = 0 // All 56 cells (7x8) open from the start
        }
        return LevelConfig(
            number = 0,
            name = "Бесконечность",
            targetScore = Int.MAX_VALUE,
            availableColors = TileColor.entries.take(5),
            cells = cells,
            minColorsInMixed = 2,
            maxColorsPerStack = 2,
            monochromeChance = 0.18f,
            maxTilesPerGroup = 4,
            starterStacksCount = 7
        )
    }

    private fun rem(base: Set<HexCoord>, vararg holes: Pair<Int, Int>): Set<HexCoord> {
        val drop = holes.mapTo(HashSet()) { HexCoord(it.first, it.second) }
        return base.filterTo(LinkedHashSet()) { it !in drop }
    }

    private fun symRem(
        base: Set<HexCoord>,
        mode: SymMode,
        vararg seeds: Pair<Int, Int>
    ): Set<HexCoord> {
        val holes = HashSet<HexCoord>()
        for ((q, r) in seeds) {
            when (mode) {
                SymMode.ROT2 -> {
                    holes.add(HexCoord(q, r))
                    holes.add(HexCoord(-q, -r))
                }
                SymMode.MIRROR_V -> {
                    holes.add(HexCoord(q, r))
                    holes.add(HexCoord(-q, q + r))
                }
                SymMode.EXACT -> holes.add(HexCoord(q, r))
            }
        }
        return base.filterTo(LinkedHashSet()) { it !in holes }
    }

    private fun rot60(cells: Set<HexCoord>, steps: Int): Set<HexCoord> {
        var cur = cells
        repeat(((steps % 6) + 6) % 6) {
            cur = cur.mapTo(LinkedHashSet(cur.size)) { HexCoord(-it.r, it.q + it.r) }
        }
        return cur
    }

    private fun mirrorQ(cells: Set<HexCoord>): Set<HexCoord> =
        cells.mapTo(LinkedHashSet(cells.size)) { HexCoord(-it.q, it.q + it.r) }

    private fun isConnected(cells: Set<HexCoord>): Boolean {
        if (cells.isEmpty()) return false
        val start = cells.first()
        val visited = HashSet<HexCoord>(cells.size)
        val queue = ArrayDeque<HexCoord>()
        visited.add(start)
        queue.addLast(start)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            for (nb in cur.neighbors()) {
                if (nb in cells && nb !in visited) {
                    visited.add(nb)
                    queue.addLast(nb)
                }
            }
        }
        return visited.size == cells.size
    }

    private fun buildInterleavedTier(
        seeds: List<BoardTemplate>,
        minCells: Int,
        maxCells: Int,
        limit: Int,
        used: MutableSet<Set<HexCoord>>
    ): List<BoardTemplate> {
        val pool = ArrayList<BoardTemplate>(limit)

        fun tryAdd(name: String, coords: Set<HexCoord>) {
            if (pool.size >= limit) return
            if (coords.size !in minCells..maxCells) return
            if (coords in used || !isConnected(coords)) return
            used.add(coords)
            pool.add(BoardTemplate(name, coords))
        }

        val transforms: List<Pair<String, (Set<HexCoord>) -> Set<HexCoord>>> = listOf(
            "" to { it },
            " II" to { rot60(it, 1) },
            " • Зеркало" to { mirrorQ(it) },
            " III" to { rot60(it, 2) },
            " IV" to { rot60(it, 3) },
            " V" to { rot60(mirrorQ(it), 1) }
        )

        for ((suffix, transform) in transforms) {
            for (seed in seeds) {
                if (pool.size >= limit) break
                tryAdd("${seed.name}$suffix", transform(seed.coords))
            }
        }
        return pool
    }

    private fun build200Templates(): List<BoardTemplate> {
        val tallCol = gridR3.filterTo(LinkedHashSet()) { abs(it.q) <= 2 }
        val used = HashSet<Set<HexCoord>>(220)

        // Этап 1 (1–50): Классические, компактные и чистые формы (18–29 клеток)
        val tier1Seeds = listOf(
            BoardTemplate("Классический гекс", gridR2),
            BoardTemplate("Вытянутый гекс", gridR3.filterTo(LinkedHashSet()) { abs(it.q) <= 2 && abs(it.q + it.r) <= 2 }),
            BoardTemplate("Ромб", gridR3.filterTo(LinkedHashSet()) { abs(it.q) <= 2 && abs(it.r) <= 2 }),
            BoardTemplate("Широкий кристалл", gridR3.filterTo(LinkedHashSet()) { abs(it.r) <= 2 && abs(it.q + it.r) <= 2 }),
            BoardTemplate("Песочные часы", rem(tallCol, -2 to 1, 2 to -1, -2 to 2, 2 to -2, -2 to 0, 2 to 0)),
            BoardTemplate("Две вершины", rem(gridTall, 0 to -3, 0 to 3, -2 to 2, 2 to -2)),
            BoardTemplate("Щит", rem(gridTall, -2 to 0, 2 to 0, -1 to -2, 1 to 2, 0 to -3, 0 to 3)),
            BoardTemplate("Бабочка", rem(tallCol, 0 to -2, 0 to 2, 0 to -3, 0 to 3)),
            BoardTemplate("Вертикальная колонна", tallCol),
            BoardTemplate("Два окна", rem(tallCol, -1 to 0, 1 to 0)),
            BoardTemplate("Три окна", rem(tallCol, 0 to -1, -1 to 1, 1 to 0)),
            BoardTemplate("Мост", rem(tallCol, -1 to 0, -2 to 1, 1 to 0, 2 to -1)),
            BoardTemplate("Сердце", rem(gridR3, 0 to -3, -3 to 0, 3 to 0, -3 to 1, 3 to -1, -3 to 2, 3 to -2, -3 to 3, 3 to -3, 0 to -2, -2 to 3, 2 to 1)),
            BoardTemplate("Диагональный разлом", rem(tallCol, -1 to 1, 0 to 0, 1 to -1)),
            BoardTemplate("Пчелиное гнездо", symRem(tallCol, SymMode.ROT2, 1 to -1, 0 to 2)),
            BoardTemplate("Капля", rem(tallCol, 0 to -3, -1 to -2, 1 to -3, 2 to -2, -2 to 0)),
            BoardTemplate("Малый мост", symRem(tallCol, SymMode.ROT2, 1 to 0, 0 to 2)),
            BoardTemplate("Рамка", symRem(tallCol, SymMode.ROT2, 0 to 0, 0 to 1))
        )

        // Этап 2 (51–100): Арки, кольца, лепестки и мосты (24–34 клетки)
        val tier2Seeds = listOf(
            BoardTemplate("Корона", rem(gridR3, -3 to 0, 3 to 0, -3 to 1, 3 to -1, -3 to 2, 3 to -2, -3 to 3, 3 to -3, -1 to -2, 1 to -3, 0 to 3, -2 to 3, 2 to 1)),
            BoardTemplate("Крест", rem(gridR3, -3 to 1, -3 to 2, -2 to 3, -1 to 3, 3 to -1, 3 to -2, 2 to -3, 1 to -3, -2 to -1, -1 to -2, 2 to 1, 1 to 2)),
            BoardTemplate("Арка", rem(tallCol, 0 to 1, 0 to 2, 0 to 3)),
            BoardTemplate("Обратная арка", rem(tallCol, 0 to -1, 0 to -2, 0 to -3)),
            BoardTemplate("Шестиконечная звезда", rem(gridR3, -2 to -1, 2 to 1, -1 to 3, 1 to -3, 3 to -2, -3 to 2)),
            BoardTemplate("Большой бублик", rem(gridR3, 0 to 0, 0 to -1, 0 to 1, -1 to 0, 1 to 0, -1 to 1, 1 to -1)),
            BoardTemplate("Мост через кольцо", rem(gridR3, 1 to -1, 1 to 0, -1 to 1, -1 to 0, -3 to 0, 3 to 0)),
            BoardTemplate("Око", rem(gridR3, -1 to 0, 1 to 0, 0 to -1, 0 to 1, -3 to 0, 3 to 0, -3 to 3, 3 to -3)),
            BoardTemplate("Клевер", rem(gridR3, -2 to 0, 2 to 0, 0 to -2, 0 to 2, -2 to 2, 2 to -2)),
            BoardTemplate("Снежинка", rem(gridR3, -2 to 1, 2 to -1, -1 to -1, 1 to 1, 1 to -2, -1 to 2, 0 to 0)),
            BoardTemplate("Волна", rem(gridR3, -3 to 0, -3 to 1, -2 to -1, -1 to -2, 3 to 0, 3 to -1, 2 to 1, 1 to 2)),
            BoardTemplate("Двойная петля", rem(gridR3, -1 to 0, -1 to 1, 1 to 0, 1 to -1, -3 to 2, 3 to -2)),
            BoardTemplate("Стрела", rem(gridR3, -3 to 2, -3 to 3, -2 to 3, 3 to -1, 3 to 0, 2 to 1, -1 to -2, 1 to -3, 0 to 3)),
            BoardTemplate("Галстук-бабочка", rem(gridR3, 0 to -3, 0 to -2, 0 to 2, 0 to 3, -1 to -2, 1 to 2)),
            BoardTemplate("Камертон", rem(gridR3, 0 to -3, 0 to -2, 0 to -1, -3 to 3, 3 to 0, -2 to 3, 2 to 1)),
            BoardTemplate("Соты с просветами", rem(gridR3, -2 to 1, 0 to -1, 2 to -1, 0 to 2, -1 to 2)),
            BoardTemplate("Три лепестка", rem(gridR3, -2 to 0, -3 to 1, 2 to -2, 3 to -2, 0 to 2, 0 to 3))
        )

        // Этап 3 (101–150): Сложные лабиринты, спирали и бастионы (28–41 клетка)
        val tier3Seeds = listOf(
            BoardTemplate("Винт", rem(gridR3, -2 to 0, -1 to -1, 2 to 0, 1 to 1, 0 to -2, 0 to 2)),
            BoardTemplate("Лабиринт I", rem(gridR3, -2 to 1, -1 to 1, 0 to -1, 1 to -1, 2 to -1, -1 to -2, 1 to 2)),
            BoardTemplate("Диагональный перевал", rem(gridR3, -2 to 2, -1 to 1, 1 to -1, 2 to -2, 0 to -3, 0 to 3)),
            BoardTemplate("Оазис", rem(gridR3, -1 to -1, 1 to -2, 2 to -1, 1 to 1, -1 to 2, -2 to 1)),
            BoardTemplate("Две башни", rem(gridR3, 0 to -3, 0 to -2, 0 to 1, 0 to 2, 0 to 3, -3 to 0, 3 to 0)),
            BoardTemplate("Крылья", rem(gridR3, 0 to -3, 0 to 3, -1 to -2, 1 to 2, -1 to 2, 1 to -2, -2 to 1, 2 to -1)),
            BoardTemplate("Решётка", rem(gridR3, -2 to 0, 0 to -1, 2 to -1, -1 to 2, 1 to 1, 0 to 1)),
            BoardTemplate("Полумесяц", rem(gridR3, 1 to -1, 2 to -1, 2 to -2, 3 to -2, 3 to -1, 3 to 0, 1 to 0, 2 to 0, 0 to 0)),
            BoardTemplate("Каскад", rem(gridR3, -3 to 0, -3 to 3, 3 to -3, 3 to 0, -1 to 0, 1 to 0)),
            BoardTemplate("Гекса-крепость", rem(gridR3, -2 to 2, 2 to -2, 0 to -2, 0 to 2, -2 to 0, 2 to 0, 0 to 0)),
            BoardTemplate("Четыре опоры", rem(gridR3, -1 to -1, 1 to -1, -1 to 1, 1 to 1, 0 to -3, 0 to 3)),
            BoardTemplate("Спираль", rem(gridR3, -2 to 0, -1 to 0, 0 to -1, 1 to -1, 1 to 0, 0 to 2, -1 to 2)),
            BoardTemplate("Тройной мост", rem(gridR3, -2 to 1, -1 to 0, 1 to 0, 2 to -1, 0 to -2, 0 to 2)),
            BoardTemplate("Зеркальный зал", rem(gridR3, -3 to 1, -3 to 2, 3 to -1, 3 to -2, 0 to -1, 0 to 1)),
            BoardTemplate("Октава", rem(gridR3, -2 to -1, 2 to 1, -2 to 2, 2 to -2, 0 to 0)),
            BoardTemplate("Драгоценный камень", rem(gridR3, -3 to 0, 3 to 0, 0 to -3, 0 to 3)),
            BoardTemplate("Арена", symRem(gridR4TrimA, SymMode.ROT2, 0 to 0, 1 to 0, 0 to 1)),
            BoardTemplate("Северный бастион", symRem(gridR4TrimA, SymMode.ROT2, 2 to 0, 0 to 2, 1 to -2)),
            BoardTemplate("Янтарный щит", symRem(gridR4TrimB, SymMode.ROT2, 1 to 1, 2 to -2, 0 to 0)),
            BoardTemplate("Каньон", symRem(gridR4TrimC, SymMode.ROT2, 0 to 1, 1 to -1, 3 to -2))
        )

        // Этап 4 (151–200): Крупные архитектурные крепости и гранд-финал (35–51 клетка)
        val tier4Seeds = listOf(
            BoardTemplate("Великий круг", rem(gridR3, 0 to 0)),
            BoardTemplate("Монолит", gridR3),
            BoardTemplate("Цитадель", symRem(gridR4TrimA, SymMode.ROT2, 0 to 0, 2 to -1)),
            BoardTemplate("Двойное кольцо", symRem(gridR4Tall, SymMode.ROT2, 0 to 0, 1 to 0, 0 to 1, 1 to -1, 3 to -2)),
            BoardTemplate("Солнечный диск", symRem(gridR4Tall, SymMode.ROT2, 2 to 0, 0 to 2, 2 to -2)),
            BoardTemplate("Триумфальная арка", symRem(gridR4Tall, SymMode.MIRROR_V, 0 to 2, 0 to 3, 0 to 4, 3 to -2, 3 to -3)),
            BoardTemplate("Лабиринт титанов", symRem(gridR4Tall, SymMode.ROT2, 1 to 0, 1 to 1, 2 to -2, 0 to -3, 3 to 0)),
            BoardTemplate("Звёздная крепость", symRem(gridR4Tall, SymMode.ROT2, 2 to 1, 1 to -3, 3 to -1, 0 to 0)),
            BoardTemplate("Хрустальный мост", symRem(gridR4Tall, SymMode.ROT2, 1 to -1, 2 to -1, 1 to 1, 2 to 0)),
            BoardTemplate("Большие весы", symRem(gridR4Tall, SymMode.ROT2, 0 to -2, 0 to -3, 0 to 2, 0 to 3, 2 to -1)),
            BoardTemplate("Шестигранный зал", symRem(gridR4TrimA, SymMode.ROT2, 1 to -1, 2 to 1, 0 to 2)),
            BoardTemplate("Ожерелье", symRem(gridR4Tall, SymMode.EXACT, 0 to 0, 0 to 1, 0 to -1, 1 to 0, -1 to 0, 2 to -2, -2 to 2)),
            BoardTemplate("Горный перевал", symRem(gridR4Tall, SymMode.ROT2, 1 to -2, 2 to -2, 0 to 0, 3 to -3)),
            BoardTemplate("Четыре зала", symRem(gridR4Tall, SymMode.ROT2, 0 to 1, 0 to 2, 2 to -1, 3 to -1)),
            BoardTemplate("Тронный зал", symRem(gridR4TrimB, SymMode.ROT2, 0 to 0, 1 to -2, 2 to 0)),
            BoardTemplate("Сад камней", symRem(gridR4TrimC, SymMode.ROT2, 1 to 0, 2 to -2, 0 to 2)),
            BoardTemplate("Врата ветров", symRem(gridR4Tall, SymMode.ROT2, 1 to 0, 2 to 0, 0 to -3, 3 to -3)),
            BoardTemplate("Крылатый бастион", symRem(gridR4Tall, SymMode.ROT2, 0 to -4, 0 to 4, 1 to -3, 1 to 2, 2 to -1)),
            BoardTemplate("Атлант", symRem(gridR4Tall, SymMode.ROT2, 2 to -1, 2 to 0, 0 to -2, 1 to 2)),
            BoardTemplate("Пантеон", symRem(gridR4Tall, SymMode.ROT2, 1 to -1, 1 to 1, 0 to -3, 3 to -2)),
            BoardTemplate("Корона вершины", symRem(gridR4Tall, SymMode.ROT2, 0 to 0, 2 to 1, 1 to -2)),
            BoardTemplate("Большой алмаз", gridR4TrimA),
            BoardTemplate("Великий монолит", rem(gridR4Tall, 0 to 0))
        )

        val donutTemplate = BoardTemplate("Бублик", rem(gridR2, 0 to 0))
        val tier1Base = buildInterleavedTier(tier1Seeds, 18, 29, 49, used)
        val tier1 = if (used.add(donutTemplate.coords)) {
            tier1Base + donutTemplate
        } else {
            tier1Base
        }
        val tier2 = buildInterleavedTier(tier2Seeds, 24, 34, 50, used)
        val tier3 = buildInterleavedTier(tier3Seeds, 28, 41, 50, used)
        val tier4 = buildInterleavedTier(tier4Seeds, 35, 50, 49, used) + BoardTemplate("Абсолют", gridR4Tall)

        return tier1 + tier2 + tier3 + tier4
    }

    private fun generateHexRingGrid(radius: Int): Set<HexCoord> {
        val result = LinkedHashSet<HexCoord>()
        for (q in -radius..radius) {
            val r1 = (-radius).coerceAtLeast(-q - radius)
            val r2 = radius.coerceAtMost(-q + radius)
            for (r in r1..r2) {
                result.add(HexCoord(q, r))
            }
        }
        return result
    }

    private fun bfsOrderFromCenter(cells: Set<HexCoord>): List<HexCoord> {
        if (cells.isEmpty()) return emptyList()
        val seed = cells.minWith(
            compareBy<HexCoord> { hexDistance(HexCoord(0, 0), it) }
                .thenBy { abs(it.q) }
                .thenBy { abs(it.r) }
        )
        val visited = HashSet<HexCoord>(cells.size)
        val order = ArrayList<HexCoord>(cells.size)
        val queue = ArrayDeque<HexCoord>()
        visited.add(seed)
        order.add(seed)
        queue.addLast(seed)

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            val neighbors = current.neighbors()
                .filter { it in cells && it !in visited }
                .sortedWith(
                    compareBy<HexCoord> { hexDistance(HexCoord(0, 0), it) }
                        .thenBy { abs(it.q) }
                        .thenBy { abs(it.r) }
                )
            for (nb in neighbors) {
                visited.add(nb)
                order.add(nb)
                queue.addLast(nb)
            }
        }
        return order
    }

    private fun hexDistance(a: HexCoord, b: HexCoord): Int {
        val dq = a.q - b.q
        val dr = a.r - b.r
        return (abs(dq) + abs(dq + dr) + abs(dr)) / 2
    }
}
