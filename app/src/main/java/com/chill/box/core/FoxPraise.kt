package com.chill.box.core

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** One event per successful player action. Never reconstructed from score or saved board state. */
internal enum class FoxMoment(val game: HubGame, vararg val replies: Pair<String, String>) {
    STACKS(HubGame.HEXA_SORT,
        "Одна стопка — и всё пришло в движение!" to "One stack set the whole board in motion!",
        "Вот это цепочка! Я сбился со счёта!" to "What a chain! I lost count!",
        "Ловко! Стопки сами в очередь встали." to "Nice! You got those stacks to line right up."
    ),
    LINES(HubGame.BLOCK_BLAST,
        "Одной фигурой столько линий! Дай лапу!" to "All those lines with one piece! High paw!",
        "Вот куда надо было её положить!" to "So that’s where it goes! Nice find!",
        "Как точно легла! Любо смотреть." to "A perfect fit! I could watch that all day."
    ),
    STREAK(HubGame.BLOCK_BLAST,
        "Опять линия! Как ты их находишь?" to "Another line! How do you spot them?",
        "Вот это серия! Хвост сам виляет!" to "What a streak! My tail’s wagging!",
        "Линия за линией. Красиво!" to "Line after line. Beautiful!"
    ),
    FLASK(HubGame.WATER_SORT,
        "Точно до краешка! Ни капли мимо." to "Right to the brim! Not a drop spilled.",
        "Бульк — и цвет в сборе! Ловко!" to "Glug! One whole color sorted. Nice!",
        "Идеально! Хоть на полку ставь." to "Perfect! That one’s ready for the shelf."
    ),
    ROWS(HubGame.TETRIS,
        "Столько рядов одной фигурой! Ух!" to "All those rows with one piece! Wow!",
        "Вот это посадка! Дай лапу!" to "What a landing! High paw!",
        "Какой ход! Сколько места сразу!" to "Great move! Look at all that space!"
    ),
    QUAD(HubGame.TETRIS,
        "Четыре! По ряду на каждую лапу!" to "Four! One row for each paw!",
        "Четыре разом! Вот это точность!" to "Four at once! Right on target!",
        "Ух ты, сразу четыре! Я аж подпрыгнул!" to "All four! That got me out of my seat!"
    ),
    ARROWS(HubGame.ARROWS,
        "Один ход — и сразу столько путей!" to "One move opened so many paths!",
        "Вот где была пробка! Ловко!" to "You found the bottleneck! Nice!",
        "Стрелкам теперь есть где разлететься!" to "Look at all those arrows ready to fly!"
    ),
    BIG_TILE(HubGame.GAME_2048,
        "Вот это число! Растёт как на дрожжах!" to "Now that’s a big number! Nice work!",
        "Ух ты! Такую плитку издалека видно!" to "I can see that tile from here! Wow!",
        "Дай лапу! Вот это сумма!" to "That’s some serious addition! High paw!"
    ),
    MERGES(HubGame.GAME_2048,
        "Один взмах — и столько пар!" to "All those pairs in one swipe!",
        "Как ловко сошлись числа!" to "You made those numbers dance!",
        "Я моргнул, а пары уже сложились!" to "I blinked and all those pairs merged!"
    ),
    CASCADE(HubGame.MATCH_THREE,
        "Ух, какой каскад! Глаза разбегаются!" to "What a cascade! Where do I even look?",
        "Один ход — и целый водопад!" to "One move set off a whole waterfall!",
        "А самоцветы всё сыплются! Браво!" to "The gems just keep falling! Bravo!"
    ),
    GEMS(HubGame.MATCH_THREE,
        "Вот это блеск! Аж усы засверкали!" to "Brilliant! Even my whiskers are sparkling!",
        "Ух ты! Вот это ювелирный ход!" to "A real gem of a move!",
        "Такая красота за один ход!" to "All that sparkle in one move!"
    ),
    ORBS(HubGame.LINES_98,
        "Столько шаров одним ходом! Дай лапу!" to "All those orbs in one move! High paw!",
        "Вот это ход! Теперь есть где разбежаться!" to "Great move! Now we’ve got room to run!",
        "Я бы туда и не догадался! Ловко!" to "I’d never have spotted that! Nice!"
    )
}

internal object FoxMoves {
    fun stacks(reactions: Int) = FoxMoment.STACKS.takeIf { reactions >= 3 }
    fun blocks(lines: Int, streak: Int) = when {
        lines >= 2 -> FoxMoment.LINES
        lines == 1 && streak >= 3 -> FoxMoment.STREAK
        else -> null
    }
    fun flask(manual: Boolean, solved: Boolean, moved: Int, emptied: Boolean) =
        FoxMoment.FLASK.takeIf { manual && solved && (moved >= 2 || emptied) }
    fun rows(count: Int) = when {
        count >= 4 -> FoxMoment.QUAD
        count == 3 -> FoxMoment.ROWS
        else -> null
    }
    fun arrows(opened: Int) = FoxMoment.ARROWS.takeIf { opened >= 2 }
    fun numbers(merges: Int, biggest: Int, fibonacci: Boolean) = when {
        biggest >= (if (fibonacci) 233 else 256) -> FoxMoment.BIG_TILE
        merges >= 3 -> FoxMoment.MERGES
        else -> null
    }
    fun gems(cascade: Int, specialPair: Boolean, five: Boolean) = when {
        cascade >= 3 -> FoxMoment.CASCADE
        specialPair || five -> FoxMoment.GEMS
        else -> null
    }
    fun orbs(clearedByMove: Int) = FoxMoment.ORBS.takeIf { clearedByMove >= 6 }
}

/** Per-game cooldown survives rotation. Text follows the current language, not the language at launch. */
internal class FoxPraise {
    private val events = MutableSharedFlow<FoxMoment>(extraBufferCapacity = 1)
    val moves = events.asSharedFlow()
    private val lastShown = mutableMapOf<HubGame, Long>()
    private val nextReply = mutableMapOf<FoxMoment, Int>()

    fun offer(moment: FoxMoment?) {
        if (moment != null) events.tryEmit(moment)
    }

    fun reply(game: HubGame, moment: FoxMoment, nowMs: Long): Pair<String, String>? {
        if (moment.game != game) return null
        val last = lastShown[game]
        if (last != null && nowMs - last < 12_000L) return null
        val index = nextReply[moment] ?: 0
        lastShown[game] = nowMs
        nextReply[moment] = (index + 1) % moment.replies.size
        return moment.replies[index]
    }
}
