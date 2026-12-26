package com.chill.box.core

import androidx.compose.ui.graphics.Color

enum class GameTheme { PASTEL, DARK, HIGH_CONTRAST }

enum class VisualStyle(
    val shortTitleRu: String,
    val shortTitleEn: String,
    val fullTitleRu: String,
    val fullTitleEn: String,
    val subtitleRu: String,
    val subtitleEn: String,
    val badgeTag: String
) {
    RETRO_8BIT("8-Бит", "8-Bit", "8-Бит Классика", "8-Bit Classic", "Пиксель-арт NES", "NES Pixel Art", "8-BIT"),
    ARCADE_16BIT("16-Бит", "16-Bit", "16-Бит Аркада", "16-Bit Arcade", "SNES джунгли", "SNES Jungle", "16-BIT"),
    LOW_POLY_3D("Лоу-Поли", "Low-Poly", "Лоу-Поли 3D", "Low-Poly 3D", "Грани и 3D", "Faceted 3D", "3D-POLY"),
    CARTOON("Мульт 2D", "Cartoon", "Мультяшный 2D", "Modern Cartoon", "Яркий вектор", "Crisp Vector", "2D-ART");

    val shortTitle: String get() = t(shortTitleRu, shortTitleEn)
    val fullTitle: String get() = t(fullTitleRu, fullTitleEn)
    val subtitle: String get() = t(subtitleRu, subtitleEn)
}

enum class HubGame(
    val titleRu: String,
    val titleEn: String,
    val subtitleRu: String,
    val subtitleEn: String,
    val icon: String
) {
    HEXA_SORT(
        titleRu = "Гекса-стопки",
        titleEn = "Hexa Stacks",
        subtitleRu = "200 полей + Бесконечность 7×8",
        subtitleEn = "200 boards + Infinity 7×8",
        icon = "⬢"
    ),
    BLOCK_BLAST(
        titleRu = "Блоки 8×8",
        titleEn = "Blocks 8×8",
        subtitleRu = "Сетка 8×8 • Линии и комбо без таймера",
        subtitleEn = "8×8 grid • Relaxed line combos",
        icon = "▣"
    ),
    WATER_SORT(
        titleRu = "Колбы",
        titleEn = "Flasks",
        subtitleRu = "Сортировка цветов • Бесконечные уровни",
        subtitleEn = "Color sorting • Endless levels",
        icon = "🧪"
    ),
    TETRIS(
        titleRu = "Бриксы",
        titleEn = "Brix",
        subtitleRu = "Классика 10×20 • Запас и проекция",
        subtitleEn = "10×20 classic • Hold & ghost",
        icon = "🧱"
    ),
    ARROWS(
        titleRu = "Стрелки",
        titleEn = "Arrows",
        subtitleRu = "Освободи поле • От 4×4 до 7×7",
        subtitleEn = "Clear the board • 4×4 to 7×7",
        icon = "➤"
    ),
    GAME_2048(
        titleRu = "Числа 2048",
        titleEn = "2048 Numbers",
        subtitleRu = "Слияние чисел • С отменой хода",
        subtitleEn = "Merge tiles • With Undo",
        icon = "🔢"
    ),
    MATCH_THREE(
        titleRu = "Три в ряд",
        titleEn = "Match 3",
        subtitleRu = "Самоцветы 8×8 • Комбо и супер-фишки",
        subtitleEn = "8×8 gems • Combos & boosters",
        icon = "💎"
    ),
    LINES_98(
        titleRu = "Линии 98",
        titleEn = "Color Lines",
        subtitleRu = "Классика 9×9 • Собери 5 шаров в ряд",
        subtitleEn = "9×9 classic • Match 5 orbs",
        icon = "⚪"
    );

    val title: String get() = t(titleRu, titleEn)
    val subtitle: String get() = t(subtitleRu, subtitleEn)
}

enum class TileColor(
    val top: Color,
    val side: Color,
    val rim: Color
) {
    SAGE(Color(0xFF7FD96B), Color(0xFF52A843), Color(0xFFB7F5A6)),
    DUSTY_ROSE(Color(0xFFFF7CA3), Color(0xFFD14F77), Color(0xFFFFB8CE)),
    BUTTER(Color(0xFFFFE259), Color(0xFFD6B224), Color(0xFFFFF4B3)),
    LAVENDER(Color(0xFFC084FC), Color(0xFF8D52CC), Color(0xFFE3C2FF)),
    POWDER_BLUE(Color(0xFF60A5FA), Color(0xFF3576CC), Color(0xFFAAD2FF)),
    APRICOT(Color(0xFFFF9F5A), Color(0xFFD4722C), Color(0xFFFFCFA8)),
    CLAY(Color(0xFF4FDAD3), Color(0xFF28A49E), Color(0xFFA2F4F0)),
    CRIMSON(Color(0xFFE63946), Color(0xFFA81D29), Color(0xFFFF99A1)),
    INDIGO(Color(0xFF3548D8), Color(0xFF1E2D9C), Color(0xFF9AA7FF)),
    COCOA(Color(0xFF8F5636), Color(0xFF61361F), Color(0xFFD9A689))
}

data class HubSettingsState(
    val isSoundEnabled: Boolean = true,
    val isMusicEnabled: Boolean = true,
    val isHapticEnabled: Boolean = true,
    val powerProfile: PowerProfile = PowerProfile.BALANCED,
    val isTabletModeEnabled: Boolean = false,
    val visualStyle: VisualStyle = VisualStyle.CARTOON,
    val areEffectsEnabled: Boolean = true,
    val theme: GameTheme = GameTheme.PASTEL,
    val language: AppLanguage = AppLanguage.RU,
    val isGoogleRegistered: Boolean = false,
    val playerName: String = "",
    val isMascotWidgetVisible: Boolean = true,
    val mascotWidgetX: Float = 0.96f,
    val mascotWidgetY: Float = 0.90f
) {
    val effectivePlayerName: String
        get() = if (isGoogleRegistered) playerName.trim().ifEmpty { t("Игрок", "Player") } else t("Игрок", "Player")
}

data class HubProgressSummary(
    val hexaLevel: Int = 1,
    val hexaInfinityBest: Int = 0,
    val blockBlastBest: Int = 0,
    val waterSortLevel: Int = 1,
    val tetrisBest: Int = 0,
    val arrowsLevel: Int = 1,
    val game2048Best: Int = 0,
    val match3Best: Int = 0,
    val lines98Best: Int = 0
)
