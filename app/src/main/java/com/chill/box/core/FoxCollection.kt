package com.chill.box.core

internal data class Friendship(val days: Int, val last: Long, val moves: Int) {
    fun afterMove(day: Long): Friendship {
        if (day < last || (day == last && moves >= 3)) return this
        val count = if (day == last) moves + 1 else 1
        return Friendship(if (count == 3) days + 1 else days, day, count)
    }
}

internal enum class FoxRank(val days: Int, val ru: String, val en: String) {
    NEW(0, "Знакомые", "New pals"),
    PALS(3, "Приятели", "Pals"),
    FRIENDS(7, "Друзья", "Friends"),
    PARTNERS(14, "Напарники", "Partners"),
    BEST(30, "Лучшие друзья", "Best friends"),
    TEAM(60, "Проверенная команда", "Trusted team"),
    TOGETHER(100, "Неразлучные", "Inseparable"),
    LEGENDS(200, "Легендарный дуэт", "Legendary duo"),
    FAMILY(365, "Семья ChillBox", "ChillBox family")
}

internal enum class FoxGoal(val ru: String, val en: String) {
    DAYS("Дни дружбы", "Friendship days"),
    MOVES("Ходы", "Moves"),
    LEVELS("Новые уровни", "New levels"),
    GAMES("Разные игры", "Different games")
}

internal data class FoxProgress(val friendship: Friendship, val moves: Long, val levels: Long, val games: Int) {
    val rank get() = FoxRank.entries.last { friendship.days >= it.days }
    fun value(goal: FoxGoal): Long = when (goal) {
        FoxGoal.DAYS -> friendship.days.toLong()
        FoxGoal.MOVES -> moves
        FoxGoal.LEVELS -> levels
        FoxGoal.GAMES -> games.toLong()
    }
    fun owns(outfit: FoxOutfit) = value(outfit.goal) >= outfit.target
    fun resolve(key: String?) = FoxOutfit.entries.firstOrNull { it.name == key && owns(it) } ?: FoxOutfit.CLASSIC
}

internal enum class FoxOutfit(val ru: String, val en: String, val goal: FoxGoal, val target: Int) {
    CLASSIC("Классика", "Classic", FoxGoal.MOVES, 0),
    BEATS("Меломан", "Music fan", FoxGoal.MOVES, 10),
    PROFESSOR("Профессор", "Professor", FoxGoal.LEVELS, 3),
    BUILDER("Строитель", "Builder", FoxGoal.DAYS, 3),
    PIXEL("Пиксель", "Pixel", FoxGoal.GAMES, 4),
    LAB("Учёный", "Scientist", FoxGoal.MOVES, 500),
    STEPPE("В чапане", "Kazakh chapan", FoxGoal.GAMES, 8),
    WINTER("Снежок", "Snowball", FoxGoal.DAYS, 7),
    MAYOR("Мэр", "Mayor", FoxGoal.DAYS, 14),
    ORBIT("Космонавт", "Astronaut", FoxGoal.MOVES, 5000),
    SAMURAI("Самурай", "Samurai", FoxGoal.LEVELS, 100),
    ROYAL("Золотой", "Golden", FoxGoal.DAYS, 30)
}

internal fun FoxRank.greeting() = when (this) {
    FoxRank.NEW -> "Привет, я Лисёнок! Покажешь мне свою любимую игру?" to "Hi, I’m Foxy! Will you show me your favourite game?"
    FoxRank.PALS -> "Узнаю твои шаги! Я как раз разминал лапы." to "I know those footsteps! I was just warming up my paws."
    FoxRank.FRIENDS -> "Привет, друг! Оставил тебе лучшее место у окошка." to "Hey, friend! I saved you the window seat."
    FoxRank.PARTNERS -> "Как обычно, напарник? Ты за тактику, я за удачу!" to "Our usual plan, partner? You bring the tactics, I bring the luck!"
    FoxRank.BEST -> "Можно просто посидеть рядом. А можно побить наш рекорд!" to "We can just sit together. Or beat our record!"
    FoxRank.TEAM -> "У нас с тобой свой ритм. Узнаю его с первого хода!" to "We have our own rhythm. I know it from the first move!"
    FoxRank.TOGETHER -> "Чай, плед, пара ходов. Люблю наши маленькие традиции." to "Tea, a blanket, a few moves. I love our little rituals."
    FoxRank.LEGENDS -> "О нашем дуэте уже ходят легенды. Ладно, одну написал я." to "Our duo is legendary. All right, I wrote one of the legends."
    FoxRank.FAMILY -> "С возвращением домой! Тут всё по-нашему. И я рядом." to "Welcome home! Just the way we like it. I’m here."
}

internal fun FoxRank.atPlay() = when (this) {
    FoxRank.NEW -> "Потяни меня за лапу, я подвинусь!" to "Drag my paw and I’ll move!"
    FoxRank.PALS -> "Хвост не мешает? Могу подвинуться!" to "Tail in the way? Drag me aside!"
    FoxRank.FRIENDS -> "Я за тебя, друг. Даже когда ходов в обрез!" to "I’m on your side, even in a tight spot!"
    FoxRank.PARTNERS -> "Напарник, куда смотрим дальше?" to "Where do we look next, partner?"
    FoxRank.BEST -> "Я знаю этот взгляд. Что-то задумано!" to "I know that look. You’re up to something!"
    FoxRank.TEAM -> "Держу хвост за нашу команду!" to "Tail crossed for our team!"
    FoxRank.TOGETHER -> "Мы и хитрее задачки щёлкали!" to "We’ve cracked trickier puzzles together!"
    FoxRank.LEGENDS -> "А вот и новый сюжет для нашей легенды." to "Another chapter in our legend!"
    FoxRank.FAMILY -> "Хорошо вот так, рядышком." to "I like being here by your side."
}

internal fun FoxRank.celebration() =
    "Дружба • $ru! Дней вместе: $days ♥" to "Friendship • $en! $days days together ♥"
