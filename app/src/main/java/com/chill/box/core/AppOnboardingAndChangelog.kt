package com.chill.box.core

import android.graphics.Paint
import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties

object ChillVersionInfo {
    const val CURRENT_VERSION_CODE = 40
    const val CURRENT_VERSION_NAME = "2.9.9"
}

data class ChangelogEntry(
    val versionCode: Int,
    val versionName: String,
    val title: String,
    val dateLabel: String,
    val highlights: List<String>
)

val CHILL_CHANGELOG: List<ChangelogEntry> = listOf(
    ChangelogEntry(40, "2.9.9", "Профили энергопотребления", "Декабрь 2026", listOf(
        "В настройках нажмите ⚡ и выберите «Экономия», «Баланс» или «Максимум».",
        "При нагреве или системном энергосбережении игра временно снижает нагрузку."
    )),
    ChangelogEntry(
        versionCode = 39,
        versionName = "2.9.8",
        title = "Обновлённый тур с разделом о совместных играх",
        dateLabel = "Декабрь 2026",
        highlights = listOf(
            "В интерактивный тур по приложению добавлен отдельный слайд про совместные игры и дуэли 1 на 1 по Wi-Fi и Bluetooth (с иконками дуэли, Wi-Fi и Bluetooth во всех 4 стилях).",
            "Обновлены тексты остальных слайдов тура (RU и EN): указаны 3 режима в каждой игре, общий банк звёзд, выбор имени, язык и виджет-Лисёнок."
        )
    ),
    ChangelogEntry(
        versionCode = 38,
        versionName = "2.9.7",
        title = "Единый чистый экран выбора режимов в «Гекса-стопках»",
        dateLabel = "Декабрь 2026",
        highlights = listOf(
            "Убраны лишние нижние кнопки «Рекорды» и «Настройки» в лобби «Гекса-стопок» — экран теперь оформлен в едином стиле со всеми остальными играми (звёзды ⭐ и ⚙️ в верхней панели, а «Рекорды» доступны внутри настроек).",
            "Лисёнок и логотип в шапке лобби больше не прижимаются к верхнему краю экрана."
        )
    ),
    ChangelogEntry(
        versionCode = 37,
        versionName = "2.9.6",
        title = "Чистый контур Лисёнка на заставке",
        dateLabel = "Декабрь 2026",
        highlights = listOf(
            "Анимированный Лисёнок на загрузочном экране пересобран с нуля: убраны белая кайма, шум GIF, рваные карандашные контуры и серое пятно под ногами.",
            "Добавлено мягкое ровное свечение вокруг пазла в лапе и аккуратная тень под кроссовками — заставка чисто смотрится на Светлой, Тёмной и Контрастной темах, а вес файла снизился почти вдвое."
        )
    ),
    ChangelogEntry(
        versionCode = 36,
        versionName = "2.9.5",
        title = "Отступы диалогов и плавное воспроизведение музыки",
        dateLabel = "Декабрь 2026",
        highlights = listOf(
            "Во все диалоговые окна (включая Настройки) добавлен учёт системных панелей Android (safeDrawingPadding) — кнопки «Готово» и «Заново» больше не налезают на нижнюю панель навигации и статус-бар, а сетка настроек стала компактнее.",
            "Исправлена логика саундтрека: музыка теперь переключается только при входе в игру или выходе из неё; при открытии настроек и любых окон текущий трек спокойно доигрывает до конца, а затем автоматически включается следующий."
        )
    ),
    ChangelogEntry(
        versionCode = 35,
        versionName = "2.9.4",
        title = "Умный Bluetooth LE в лобби дуэлей",
        dateLabel = "Декабрь 2026",
        highlights = listOf(
            "Поиск по Bluetooth полностью переведён на аппаратный фильтр Bluetooth LE (BLE GATT): в лобби теперь отображаются строго созданные комнаты ChillBox — с названием комнаты, выбранной игрой и статусом 1/2 или 2/2, без наушников, часов и чужих устройств.",
            "Больше не нужно сопрягать телефоны или нажимать «Сделать видимым», а энергопотребление поиска снижено примерно в 10 раз."
        )
    ),
    ChangelogEntry(
        versionCode = 33,
        versionName = "2.9.2",
        title = "Чистая шапка, виджет-Лисёнок и HD-заставка",
        dateLabel = "Декабрь 2026",
        highlights = listOf(
            "Наведён порядок в верхней панели главного экрана: убрана лишняя кнопка, выровнены отступы — шестерёнка ⚙️ и название больше не сжимаются на узких экранах.",
            "Лисёнок переехал в плавающий виджет-помощник на главной (как скрепка в Office): его можно перетаскивать пальцем в любое место, открывать советы по тапу или закрыть крестиком (и вернуть через «Настройки → Лисёнок на главной»). В играх виджет не появляется.",
            "Пересобрана заставка с анимированным Лисёнком в HD (480×550) с мягким Color-to-Alpha сглаживанием — убраны белая обводка и пикселизация на тёмном фоне."
        )
    ),
    ChangelogEntry(
        versionCode = 32,
        versionName = "2.9.1",
        title = "Анимированный Лисёнок при запуске!",
        dateLabel = "Декабрь 2026",
        highlights = listOf(
            "На загрузочном экране при старте приложения теперь встречает живой анимированный Лисёнок на 2 секунды (на 20% крупнее прежнего, с прозрачным фоном для всех 3 тем).",
            "Анимация встроена в лёгкий Animated WebP и автоматически останавливается сразу после перехода в меню без нагрузки на батарею."
        )
    ),
    ChangelogEntry(
        versionCode = 31,
        versionName = "2.9",
        title = "Дуэль 1 на 1 (Wi-Fi / Bluetooth) и Английский язык!",
        dateLabel = "Декабрь 2026",
        highlights = listOf(
            "Во всех 8 играх появился режим «Дуэль 1 на 1» по локальной Wi-Fi сети и Bluetooth — с общим полем, живой строкой соперника, атаками и окном реванша.",
            "Единое лобби во всех 4 стилях сканирует сразу Wi-Fi и Bluetooth: на каждой комнате горит значок типа подключения (Wi-Fi / BT) и статус места (1/2 Войти или 2/2 Занято), а если один из модулей выключен — появляется подсказка.",
            "В настройках добавлены выбор имени игрока и мгновенное переключение языка Русский / English на лету; поиск комнат автоматически останавливается в фоне для экономии заряда."
        )
    ),
    ChangelogEntry(
        versionCode = 30,
        versionName = "2.8.1",
        title = "Эмбиент для меню и настроек",
        dateLabel = "Декабрь 2026",
        highlights = listOf(
            "Для главного меню, экранов выбора режима и окна настроек выделена отдельная спокойная эмбиент-тема с бесшовным повтором.",
            "При открытии настроек прямо во время игры текущий трек плавно ставится на паузу с сохранением позиции, включается эмбиент, а после закрытия настроек музыка игры продолжается с того же места.",
            "8 основных треков играют в случайном порядке без повторов во время партий, а из настроек их можно сразу пролистать кнопкой «⏭ Эмбиент • К трекам»."
        )
    ),
    ChangelogEntry(
        versionCode = 29,
        versionName = "2.8",
        title = "Собственный саундтрек (8 треков)",
        dateLabel = "Декабрь 2026",
        highlights = listOf(
            "Добавлен встроенный офлайн-саундтрек из 8 треков: музыка плавно сменяется без повторов, не обрывается при переходе между хабом и всеми 8 играми и автоматически ставится на паузу при сворачивании приложения.",
            "В настройках появился отдельный тумблер «Музыка» (независимо от звуков ходов) и кнопка быстрого переключения трека «⏭ Трек • Далее».",
            "Умная работа со звуком телефона: музыка сама ставится на паузу при звонке или запуске другого плеера и мягко приглушается во время подсказок навигатора."
        )
    ),
    ChangelogEntry(
        versionCode = 28,
        versionName = "2.7.1",
        title = "Полировка экранов, кнопок и жестов",
        dateLabel = "Декабрь 2026",
        highlights = listOf(
            "На стартовом экране выбора темы и стиля кнопка «Продолжить →» закреплена внизу экрана и всегда видна при любом размере шрифта, а названия всех 4 стилей больше не обрезаются.",
            "Добавлена безопасная прокрутка в тур по проекту, настройки, правила, подарки и меню режимов; повторный тур из настроек теперь можно закрыть кнопкой «Назад».",
            "Исправлены бустеры в «Числах 2048» (тап не конфликтует со свайпом), диалог тупика в «Колбах», раскладка бустеров в ландшафте «Блоков 8×8» и объединена общая копилка ⭐ с «Гекса-стопками»."
        )
    ),
    ChangelogEntry(
        versionCode = 27,
        versionName = "2.7",
        title = "Маскот Лисёнок (12 поз) и Подарки!",
        dateLabel = "Декабрь 2026",
        highlights = listOf(
            "В проект интегрирован дружелюбный маскот Лисёнок в 12 живых эмоциях и позах: приветствие, тур, приглашение в игру, подсказки, переход на новый уровень, победа, поддержка при тупике, пауза, награды и уведомления.",
            "Добавлен офлайн «Ежедневный подарок» (+100…240 ⭐) с 5-дневной серией и кнопкой маскота на главном экране.",
            "Все спрайты аккуратно вырезаны с прозрачным фоном в компактном WebP и работают во всех 4 стилях и 3 темах."
        )
    ),
    ChangelogEntry(
        versionCode = 26,
        versionName = "2.6",
        title = "Все 4 стиля графики!",
        dateLabel = "Декабрь 2026",
        highlights = listOf(
            "Добавлены два новых полноценных стиля графики во все 8 игр и интерфейс: «16-Бит Аркада» (джунгли-руины, металлические заклёпки и 4-тоновые самоцветы) и «Лоу-Поли 3D» (гранёные 3D-блоки, срезанные полигональные кнопки, парящие острова и кристаллы).",
            "Глубоко прокачаны «8-Бит Классика» (кирпичный пол, пиксельные холмы, облака и труба NES) и «Мультяшный 2D» (праздничные флажки, кусты и сочный глянец).",
            "Все 4 стиля работают в связке со Светлой, Тёмной и Контрастной темой (12 оформлений) при нулевом расходе батареи в простое."
        )
    ),
    ChangelogEntry(
        versionCode = 25,
        versionName = "2.5",
        title = "Тур, История и Энергосбережение",
        dateLabel = "Декабрь 2026",
        highlights = listOf(
            "Переработано энергопотребление: убраны 9 бесконечных 120 Гц циклов фона и превью, закешированы AGSL-шейдеры — LTPO-экраны теперь засыпают на 10–24 Гц в покое.",
            "Добавлен стартовый выбор темы и стиля с обязательным подтверждением и весёлый тур по приложению.",
            "Добавлены экран «Что нового» после обновления и полная «История изменений» в настройках."
        )
    ),
    ChangelogEntry(
        versionCode = 24,
        versionName = "2.4",
        title = "Android 16 и чистота релизов",
        dateLabel = "Декабрь 2026",
        highlights = listOf(
            "Поддержка Android 16 (API 36), Predictive Back и свободного поворота на планшетах (≥600dp).",
            "Обновлены оригинальные названия игр: «Бриксы», «Блоки 8×8», «Гекса-стопки», «Линии 98», «Числа 2048».",
            "Добавлена страница политики конфиденциальности: 0 сетевых разрешений и 0 трекеров."
        )
    ),
    ChangelogEntry(
        versionCode = 23,
        versionName = "2.3",
        title = "По 2 режима в каждой игре",
        dateLabel = "Декабрь 2026",
        highlights = listOf(
            "Во всех 8 играх добавлен второй режим-вызов: «Лёд 8×8», «Раскопки» (Блоки и Бриксы), «Фибоначчи», «Вслепую ×1.5 ⭐», «Загадка (?)» и «Заморозка».",
            "Единый экран выбора режима с раздельными сохранениями и рекордами."
        )
    ),
    ChangelogEntry(
        versionCode = 22,
        versionName = "2.2",
        title = "Единые бустеры и звёзды ⭐",
        dateLabel = "Ноябрь 2026",
        highlights = listOf(
            "По 3 тактических бустера в каждой из 8 игр и общая копилка звёзд ⭐.",
            "Единый студийный HUD, всплывающие комбо-очки и праздничное конфетти."
        )
    ),
    ChangelogEntry(
        versionCode = 21,
        versionName = "2.1",
        title = "Мультяшный 2D и 8-Бит Ретро",
        dateLabel = "Ноябрь 2026",
        highlights = listOf(
            "Два полноценных стиля графики: объёмный 2D и пиксельный 8-Бит Ретро.",
            "Три цветовые темы: Светлая, Тёмная и Высокий контраст."
        )
    ),
    ChangelogEntry(
        versionCode = 20,
        versionName = "2.0",
        title = "Запуск сборника ChillBox",
        dateLabel = "Октябрь 2026",
        highlights = listOf(
            "8 спокойных офлайн-головоломок в одном приложении без рекламы, таймеров и подписок.",
            "Адаптация под планшеты и автосохранение всех партий."
        )
    )
)


val CHILL_CHANGELOG_EN: List<ChangelogEntry> = listOf(
    ChangelogEntry(40, "2.9.9", "Power profiles", "Dec 2026", listOf(
        "Choose Eco, Balanced or Maximum under ⚡ in Settings.",
        "The game temporarily reduces effects when the device gets hot or Battery Saver is active."
    )),
    ChangelogEntry(
        versionCode = 39,
        versionName = "2.9.8",
        title = "Updated App Tour with 2P Multiplayer Slide",
        dateLabel = "Dec 2026",
        highlights = listOf(
            "Added a dedicated 2P Local Multiplayer slide (Wi-Fi & Bluetooth duels) to the interactive App Tour with custom 4-style icons.",
            "Updated all tour slides (RU & EN) to reflect all 3 modes per game, player names, language switching, and the Home Foxy widget."
        )
    ),
    ChangelogEntry(
        versionCode = 38,
        versionName = "2.9.7",
        title = "Cleaner Hexa Stacks Lobby",
        dateLabel = "Dec 2026",
        highlights = listOf(
            "Removed the redundant bottom Scores and Settings buttons from the Hexa Stacks lobby to match all other 7 games (stars ⭐ and ⚙️ are now in the top bar, with Scores inside Settings).",
            "Added extra breathing room so the Foxy mascot and logo are never clipped at the top."
        )
    ),
    ChangelogEntry(
        versionCode = 37,
        versionName = "2.9.6",
        title = "Studio-Clean Splash Fox Animation",
        dateLabel = "Dec 2026",
        highlights = listOf(
            "Rebuilt the animated splash Foxy from scratch with ink-edge color bleeding, full GIF dither removal, and clean removal of white halos and paper smudges.",
            "Added a smooth radial glow around the floating puzzle piece and a clean native ground shadow — crisp on Light, Dark, and High Contrast themes at nearly half the file size."
        )
    ),
    ChangelogEntry(
        versionCode = 36,
        versionName = "2.9.5",
        title = "Safe-Area Dialogs & Uninterrupted Soundtrack",
        dateLabel = "Dec 2026",
        highlights = listOf(
            "Added full Android Edge-to-Edge safe-area insets to every dialog (including Settings) and tightened the 2-column grid so bottom buttons never overlap the navigation bar.",
            "Music now switches only when entering or exiting a game — opening Settings or dialogs never interrupts the current track, which plays to completion before advancing."
        )
    ),
    ChangelogEntry(
        versionCode = 35,
        versionName = "2.9.4",
        title = "Smart Filtered Bluetooth LE Lobby",
        dateLabel = "Dec 2026",
        highlights = listOf(
            "Upgraded Bluetooth duels to hardware-filtered BLE Advertising & GATT: the lobby now shows strictly active ChillBox rooms (room name, game, and 1/2 vs 2/2 slots) — never random headphones, watches, or unrelated devices.",
            "No pairing or discoverability prompts needed, with ~10× lower battery usage."
        )
    ),
    ChangelogEntry(
        versionCode = 33,
        versionName = "2.9.2",
        title = "Clean Header, Foxy Widget & HD Splash",
        dateLabel = "Dec 2026",
        highlights = listOf(
            "Fixed the Home top bar layout so the Settings gear ⚙️, Star pill, 2P button, and title never crowd or clip on narrow phones.",
            "Turned Foxy into a draggable Clippy-style floating assistant on the Home screen only: drag anywhere, tap for contextual tips & gifts, or dismiss with × (restore anytime in Settings).",
            "Re-rendered the animated splash Foxy in supersampled HD (480×550) with smooth Color-to-Alpha matting — eliminating pixelation and white edge halos on dark themes."
        )
    ),
    ChangelogEntry(
        versionCode = 32,
        versionName = "2.9.1",
        title = "Animated Foxy Splash Screen!",
        dateLabel = "Dec 2026",
        highlights = listOf(
            "The launch screen now greets you with a lively 2-second animated Foxy mascot (+20% larger, cleanly matted for Light, Dark, and High Contrast themes).",
            "Encoded as a compact Animated WebP that stops automatically on splash exit with zero idle battery drain."
        )
    ),
    ChangelogEntry(
        versionCode = 31,
        versionName = "2.9",
        title = "2P Duels (Wi-Fi / Bluetooth) & English UI!",
        dateLabel = "Dec 2026",
        highlights = listOf(
            "All 8 games now feature 2P Duels over local Wi-Fi or Bluetooth with shared seeds, live rival HUD, combo attacks, and instant rematches.",
            "Unified 4-style Lobby scans both Wi-Fi & Bluetooth at once, displays Wi-Fi/BT transport badges and slot availability (1/2 Join vs 2/2 Full), and prompts you if a radio is turned off.",
            "Added Player Name in Settings, live Russian/English language switching, and automatic background radio shutdown for battery efficiency."
        )
    ),
    ChangelogEntry(
        versionCode = 30,
        versionName = "2.8.1",
        title = "Menu & Settings Ambient Track",
        dateLabel = "Dec 2026",
        highlights = listOf(
            "Dedicated calm looping ambient track (bgm_09.ogg) for the Main Menu, Mode Select, and Settings, with exact resume position for gameplay tracks."
        )
    ),
    ChangelogEntry(
        versionCode = 29,
        versionName = "2.8",
        title = "Built-in Offline Soundtrack",
        dateLabel = "Dec 2026",
        highlights = listOf(
            "8-track shuffled offline soundtrack with smooth fades, Audio Focus handling, dedicated Music toggle, and Next Track button."
        )
    )
)

fun activeChangelog(): List<ChangelogEntry> =
    if (ChillLocale.current == AppLanguage.EN) CHILL_CHANGELOG_EN else CHILL_CHANGELOG

// =========================================================================
// REUSABLE THEMED NO-ADS BADGE
// =========================================================================

@Composable
fun NoAdsBadge(size: Dp, modifier: Modifier = Modifier) {
    val palette = LocalAppPalette.current
    val studioTypeface = rememberStudioTypeface(palette.isRetro)
    val textPaint = remember(studioTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = if (palette.isRetro) studioTypeface else Typeface.create(studioTypeface, Typeface.BOLD)
        }
    }
    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension * 0.45f
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f

        if (palette.isRetro) {
            // Crisp 8-bit square badge
            val side = r * 1.88f
            val left = cx - side / 2f
            val top = cy - side / 2f
            drawRect(palette.accentSageSoft, Offset(left, top), androidx.compose.ui.geometry.Size(side, side))
            val inner = side * 0.80f
            drawRect(palette.surfaceTop, Offset(cx - inner / 2f, cy - inner / 2f), androidx.compose.ui.geometry.Size(inner, inner))
            textPaint.color = palette.textPrimary.toArgb()
            textPaint.textSize = r * 0.68f
            drawContext.canvas.nativeCanvas.drawText("AD", cx, cy + textPaint.textSize * 0.35f, textPaint)
            val strokeW = r * 0.16f
            drawRect(
                color = palette.accentRose,
                topLeft = Offset(cx - inner / 2f, cy - inner / 2f),
                size = androidx.compose.ui.geometry.Size(inner, inner),
                style = Stroke(width = strokeW)
            )
            val diag = inner * 0.42f
            drawLine(
                color = palette.accentRose,
                start = Offset(cx - diag, cy - diag),
                end = Offset(cx + diag, cy + diag),
                strokeWidth = strokeW,
                cap = StrokeCap.Square
            )
        } else {
            drawCircle(
                color = palette.accentSageSoft.copy(alpha = if (palette.isHighContrast) 1f else 0.78f),
                radius = r,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = palette.surfaceTop,
                radius = r * 0.76f,
                center = Offset(cx, cy)
            )
            textPaint.color = if (palette.isHighContrast) palette.textPrimary.toArgb() else palette.textSecondary.toArgb()
            textPaint.textSize = r * 0.76f
            drawContext.canvas.nativeCanvas.drawText("AD", cx, cy + textPaint.textSize * 0.35f, textPaint)
            val slashColor = palette.accentRose
            val strokeW = r * 0.16f
            drawCircle(
                color = slashColor,
                radius = r * 0.76f,
                center = Offset(cx, cy),
                style = Stroke(width = strokeW)
            )
            val diag = r * 0.52f
            drawLine(
                color = slashColor,
                start = Offset(cx - diag, cy - diag),
                end = Offset(cx + diag, cy + diag),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }
    }
}

// =========================================================================
// FIRST-LAUNCH FLOW: THEME/STYLE CHOOSER (+ MANDATORY CONFIRMATION) -> APP TOUR
// =========================================================================

@Composable
fun FirstLaunchExperienceOverlay(
    hubVm: HubSettingsViewModel,
    requireModeSelection: Boolean = true,
    allowDismiss: Boolean = false,
    onDismiss: () -> Unit = {},
    onCompleted: () -> Unit
) {
    val settings by hubVm.settings.collectAsState()
    val palette = LocalAppPalette.current

    var modeConfirmed by rememberSaveable { mutableStateOf(!requireModeSelection) }
    var showConfirmDialog by rememberSaveable { mutableStateOf(false) }
    var tourPage by rememberSaveable { mutableIntStateOf(0) }

    BackHandler(enabled = true) {
        when {
            showConfirmDialog -> showConfirmDialog = false
            modeConfirmed && tourPage > 0 -> tourPage--
            modeConfirmed && tourPage == 0 && requireModeSelection -> modeConfirmed = false
            allowDismiss -> onDismiss()
            !requireModeSelection -> onCompleted()
        }
    }

    val themeTitle = when (settings.theme) {
        GameTheme.PASTEL -> tr("Светлая", "Light")
        GameTheme.DARK -> tr("Тёмная", "Dark")
        GameTheme.HIGH_CONTRAST -> tr("Контрастная", "High Contrast")
    }
    val styleTitle = settings.visualStyle.fullTitle

    TactileBackground {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            val wDp = maxWidth.value
            val hDp = maxHeight.value
            val isLandscape = wDp > hDp && wDp >= 560f
            val compactH = hDp < 680f
            val ultraCompactH = hDp < 460f

            AnimatedContent(
                targetState = modeConfirmed,
                transitionSpec = {
                    fadeIn(tween(260, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(180, easing = FastOutSlowInEasing))
                },
                label = "onboarding_stage"
            ) { confirmed ->
                if (!confirmed) {
                    // --- STEP 1: THEME & VISUAL STYLE SELECTION ---
                    ModeSelectionContent(
                        settings = settings,
                        isLandscape = isLandscape,
                        compactH = compactH,
                        ultraCompactH = ultraCompactH,
                        allowDismiss = allowDismiss,
                        onDismiss = onDismiss,
                        onSelectTheme = { hubVm.setTheme(it) },
                        onSelectStyle = { hubVm.setVisualStyle(it) },
                        onSelectLanguage = { hubVm.setLanguage(it) },
                        onRequestConfirm = { showConfirmDialog = true }
                    )
                } else {
                    // --- STEP 2: 4-PAGE INTERACTIVE APP TOUR ---
                    AppTourContent(
                        page = tourPage,
                        isLandscape = isLandscape,
                        compactH = compactH,
                        ultraCompactH = ultraCompactH,
                        canGoBackToMode = requireModeSelection,
                        onPrev = {
                            if (tourPage > 0) tourPage--
                            else if (requireModeSelection) modeConfirmed = false
                        },
                        onNext = {
                            if (tourPage < TOUR_SLIDES.lastIndex) tourPage++ else onCompleted()
                        },
                        onSkip = onCompleted
                    )
                }
            }

            // MANDATORY CONFIRMATION DIALOG FOR CHOSEN THEME & STYLE
            if (showConfirmDialog) {
                AlertDialog(
                    onDismissRequest = { showConfirmDialog = false },
                    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
                    modifier = TabletDialogModifier(),
                    containerColor = palette.surface,
                    titleContentColor = palette.textPrimary,
                    textContentColor = palette.textPrimary,
                    shape = palette.shape(26.dp),
                    title = {
                        MascotDialogTitle(
                            pose = MascotPose.GREETING,
                            title = tr("Ну как тебе?", "How does it look?"),
                            subtitle = tr("Текст легко читать?", "Can you read everything easily?"),
                            mascotSize = 68.dp
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = tr("Примеряем тему «$themeTitle» и стиль «$styleTitle».", "You’re trying the $themeTitle theme with the $styleTitle style."),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = tr("Если всё хорошо видно, оставим так. Захочется перемен — загляни в настройки ⚙️.", "If it feels right, let’s keep it. You can always try a new look in Settings ⚙️."),
                                fontSize = 14.sp,
                                color = palette.textSecondary,
                                lineHeight = 19.sp
                            )
                        }
                    },
                    confirmButton = {
                        TactilePrimaryButton(
                            text = tr("Да, оставим!", "Let’s keep it!"),
                            onClick = {
                                showConfirmDialog = false
                                modeConfirmed = true
                                tourPage = 0
                            },
                            modifier = Modifier.widthIn(min = 140.dp)
                        )
                    },
                    dismissButton = {
                        TactileSecondaryButton(
                            text = tr("Изменить", "Change"),
                            compact = true,
                            onClick = { showConfirmDialog = false }
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun ModeSelectionContent(
    settings: HubSettingsState,
    isLandscape: Boolean,
    compactH: Boolean,
    ultraCompactH: Boolean,
    allowDismiss: Boolean,
    onDismiss: () -> Unit,
    onSelectTheme: (GameTheme) -> Unit,
    onSelectStyle: (VisualStyle) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onRequestConfirm: () -> Unit
) {
    val palette = LocalAppPalette.current
    val previewShape = palette.shape(16.dp)
    val scrollState = rememberScrollState()

    val previewBlock: @Composable (Modifier) -> Unit = { mod ->
        Column(
            modifier = mod,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            ChillMascotImage(
                pose = MascotPose.GREETING,
                size = if (ultraCompactH) 68.dp else if (compactH) 84.dp else 98.dp
            )
            Spacer(modifier = Modifier.height(if (ultraCompactH) 4.dp else 6.dp))
            Text(
                text = tr("Привет! Я Лисёнок.", "Hi! I’m Foxy."),
                color = palette.textPrimary,
                fontSize = if (ultraCompactH) 19.sp else if (compactH) 21.sp else 24.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = tr("Выбери тему и стиль. Я тут же покажу, как всё будет выглядеть.", "Pick a theme and a style. I’ll show you each new look as you go."),
                color = palette.textSecondary,
                fontSize = if (ultraCompactH) 12.sp else 13.sp,
                textAlign = TextAlign.Center,
                lineHeight = if (ultraCompactH) 16.sp else 18.sp
            )
            if (!ultraCompactH) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .clip(previewShape)
                        .background(palette.surfaceAlt)
                        .border(palette.frameBorderDp(1.5.dp), palette.border, previewShape)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GamePreviewArtwork(game = HubGame.HEXA_SORT, modifier = Modifier.size(38.dp))
                    GamePreviewArtwork(game = HubGame.BLOCK_BLAST, modifier = Modifier.size(38.dp))
                    GamePreviewArtwork(game = HubGame.WATER_SORT, modifier = Modifier.size(38.dp))
                    GamePreviewArtwork(game = HubGame.MATCH_THREE, modifier = Modifier.size(38.dp))
                }
            }
        }
    }

    val controlsBlock: @Composable (Modifier) -> Unit = { mod ->
        Column(
            modifier = mod,
            verticalArrangement = Arrangement.spacedBy(if (ultraCompactH) 7.dp else 9.dp)
        ) {
            Text(
                text = tr("1. Цветовая тема", "1. Color Theme"),
                color = palette.textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                OnboardingModeTile(
                    title = tr("Светлая", "Light"),
                    subtitle = tr("Пастель", "Pastel"),
                    swatchBg = Color(0xFFE3F5FF),
                    swatchDot = Color(0xFF5AC972),
                    selected = settings.theme == GameTheme.PASTEL,
                    compact = ultraCompactH || compactH,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectTheme(GameTheme.PASTEL) }
                )
                OnboardingModeTile(
                    title = tr("Тёмная", "Dark"),
                    subtitle = tr("Для вечера", "Evening"),
                    swatchBg = Color(0xFF1A1E36),
                    swatchDot = Color(0xFF58CA78),
                    selected = settings.theme == GameTheme.DARK,
                    compact = ultraCompactH || compactH,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectTheme(GameTheme.DARK) }
                )
                OnboardingModeTile(
                    title = tr("Контраст", "Contrast"),
                    subtitle = tr("Чёткий OLED", "Crisp OLED"),
                    swatchBg = Color(0xFF000000),
                    swatchDot = Color(0xFFFFEA00),
                    selected = settings.theme == GameTheme.HIGH_CONTRAST,
                    compact = ultraCompactH || compactH,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectTheme(GameTheme.HIGH_CONTRAST) }
                )
            }

            Text(
                text = tr("2. Стиль графики", "2. Graphic Style"),
                color = palette.textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                OnboardingStyleTile(
                    icon = ChillIconType.STYLE_RETRO,
                    title = tr("8-Бит", "8-Bit"),
                    subtitle = tr("Пиксель-арт", "Pixel Art"),
                    selected = settings.visualStyle == VisualStyle.RETRO_8BIT,
                    compact = ultraCompactH || compactH,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectStyle(VisualStyle.RETRO_8BIT) }
                )
                OnboardingStyleTile(
                    icon = ChillIconType.STYLE_ARCADE16,
                    title = tr("16-Бит", "16-Bit"),
                    subtitle = tr("SNES джунгли", "SNES Jungle"),
                    selected = settings.visualStyle == VisualStyle.ARCADE_16BIT,
                    compact = ultraCompactH || compactH,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectStyle(VisualStyle.ARCADE_16BIT) }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                OnboardingStyleTile(
                    icon = ChillIconType.STYLE_LOWPOLY,
                    title = tr("Лоу-Поли 3D", "Low-Poly 3D"),
                    subtitle = tr("Грани и 3D", "Faceted 3D"),
                    selected = settings.visualStyle == VisualStyle.LOW_POLY_3D,
                    compact = ultraCompactH || compactH,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectStyle(VisualStyle.LOW_POLY_3D) }
                )
                OnboardingStyleTile(
                    icon = ChillIconType.STYLE_CARTOON,
                    title = tr("Мульт 2D", "Cartoon 2D"),
                    subtitle = tr("Объёмные фишки", "Sculpted pieces"),
                    selected = settings.visualStyle == VisualStyle.CARTOON,
                    compact = ultraCompactH || compactH,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectStyle(VisualStyle.CARTOON) }
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                horizontal = if (isLandscape) 24.dp else 16.dp,
                vertical = if (ultraCompactH) 8.dp else 12.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = if (isLandscape) 980.dp else 460.dp)
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TactileSecondaryButton(
                text = if (settings.language == AppLanguage.RU) "🌐 Русский → EN" else "🌐 English → RU",
                compact = true,
                onClick = {
                    val next = if (settings.language == AppLanguage.RU) AppLanguage.EN else AppLanguage.RU
                    onSelectLanguage(next)
                }
            )
            if (allowDismiss) {
                TactileSecondaryButton(
                    text = tr("Закрыть", "Close"),
                    compact = true,
                    onClick = onDismiss
                )
            }
        }

        // Scrollable middle guarantees ZERO clipping on compact screens or large system font scales
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 980.dp)
                        .fillMaxWidth()
                        .verticalScroll(scrollState),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    previewBlock(Modifier.weight(0.42f))
                    Volumetric3DSurface(
                        modifier = Modifier.weight(0.58f),
                        faceTop = palette.surfaceTop,
                        faceBottom = palette.surface,
                        lipColor = palette.surfaceLip,
                        borderColor = palette.border,
                        cornerDp = 22.dp,
                        depthDp = 5.5.dp,
                        showSpecular = false,
                        contentPadding = PaddingValues(if (ultraCompactH) 12.dp else 16.dp)
                    ) {
                        controlsBlock(Modifier.fillMaxWidth())
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                        .verticalScroll(scrollState),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (compactH) 10.dp else 14.dp)
                ) {
                    previewBlock(Modifier.fillMaxWidth())
                    Volumetric3DSurface(
                        modifier = Modifier.fillMaxWidth(),
                        faceTop = palette.surfaceTop,
                        faceBottom = palette.surface,
                        lipColor = palette.surfaceLip,
                        borderColor = palette.border,
                        cornerDp = 22.dp,
                        depthDp = 5.5.dp,
                        showSpecular = false,
                        contentPadding = PaddingValues(if (compactH) 12.dp else 15.dp)
                    ) {
                        controlsBlock(Modifier.fillMaxWidth())
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(if (ultraCompactH) 6.dp else 10.dp))

        // Permanently pinned bottom primary CTA — ALWAYS visible & clickable!
        TactilePrimaryButton(
            text = tr("Продолжить →", "Continue →"),
            onClick = onRequestConfirm,
            modifier = Modifier
                .widthIn(max = if (isLandscape) 420.dp else 460.dp)
                .fillMaxWidth()
        )
    }
}

@Composable
private fun OnboardingModeTile(
    title: String,
    subtitle: String,
    swatchBg: Color,
    swatchDot: Color,
    selected: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalAppPalette.current
    val swatchShape = if (palette.isRetro) palette.shape(3.dp) else CircleShape
    Volumetric3DSurface(
        modifier = modifier,
        faceTop = if (selected) brightenForCap(palette.accentSageSoft, 0.25f) else palette.surfaceTop,
        faceBottom = if (selected) palette.accentSageSoft else palette.surfaceAlt,
        lipColor = if (selected) palette.accentSageLip else palette.surfaceLip,
        borderColor = if (selected) palette.accentSage else palette.border,
        cornerDp = 16.dp,
        depthDp = 4.5.dp,
        isAccentFace = selected,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = if (compact) 8.dp else 11.dp),
        onClick = onClick
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 24.dp else 30.dp)
                    .clip(swatchShape)
                    .background(swatchBg)
                    .border(2.dp, if (selected) palette.accentSage else palette.border, swatchShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 10.dp else 13.dp)
                        .clip(swatchShape)
                        .background(swatchDot)
                )
            }
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = if (compact) 12.sp else 13.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
            if (!compact) {
                Text(
                    text = subtitle,
                    color = palette.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun OnboardingStyleTile(
    icon: ChillIconType,
    title: String,
    subtitle: String,
    selected: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalAppPalette.current
    Volumetric3DSurface(
        modifier = modifier,
        faceTop = if (selected) brightenForCap(palette.accentSageSoft, 0.25f) else palette.surfaceTop,
        faceBottom = if (selected) palette.accentSageSoft else palette.surfaceAlt,
        lipColor = if (selected) palette.accentSageLip else palette.surfaceLip,
        borderColor = if (selected) palette.accentSage else palette.border,
        cornerDp = 16.dp,
        depthDp = 4.5.dp,
        isAccentFace = selected,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = if (compact) 7.dp else 10.dp),
        onClick = onClick
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            ChillVectorIcon(type = icon, size = if (compact) 20.dp else 24.dp, tint = palette.textPrimary)
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(
                    text = title,
                    color = palette.textPrimary,
                    fontSize = if (compact) 12.sp else 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!compact) {
                    Text(
                        text = subtitle,
                        color = palette.textSecondary,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

// =========================================================================
// 4-PAGE INTERACTIVE APP TOUR (PAGE 1 = SARCASTIC ORIGIN STORY)
// =========================================================================

private data class TourSlideSpec(
    val kicker: String,
    val title: String,
    val body: String,
    val punchline: String
)

private val TOUR_SLIDES = listOf(
    TourSlideSpec(
        kicker = "ИСТОРИЯ ПОЯВЛЕНИЯ • 1 / 5",
        title = "Куда делась реклама?",
        body = "Однажды я решил отдохнуть и сыграть партию. Через пять минут у меня был новый рекорд… по ловле крошечного крестика в углу экрана.",
        punchline = "Вот я и придумал ChillBox. Здесь нет рекламы, интернет не нужен, а сыграть ещё раз можно сразу. Крестик пусть отдыхает."
    ),
    TourSlideSpec(
        kicker = "ИГРЫ И РЕЖИМЫ • 2 / 5",
        title = "8 игр, по 3 режима в каждой",
        body = "Во что сыграем сегодня? «Гекса-стопки», «Блоки 8×8», «Колбы», «Бриксы», «Стрелки», «Числа 2048», «Три в ряд» или «Линии 98»?",
        punchline = "Начни с «Классики», попробуй особый режим или зови друга на дуэль. Мой выбор — «Раскопки». Копать у меня в крови!"
    ),
    TourSlideSpec(
        kicker = "СОВМЕСТНАЯ ИГРА • 3 / 5",
        title = "Кто кого перехитрит?",
        body = "Друг рядом? Нажми «2P» на главном экране или «Дуэль 1 на 1» в любой игре. Один из вас создаёт комнату, второй в неё заходит.",
        punchline = "Подключитесь к одной сети Wi-Fi или играйте по Bluetooth. Интернет не нужен. Оба счёта видны сразу. За кого я болею? За обоих!"
    ),
    TourSlideSpec(
        kicker = "ЗВЁЗДЫ И БУСТЕРЫ • 4 / 5",
        title = "Одна копилка на все игры",
        body = "Зарабатывай ⭐ за уровни и победы в дуэлях. Ещё я каждый день приношу подарок. Звёзды из одной игры можно потратить в другой!",
        punchline = "Например, за звёзды из «Раскопок» можно взять запасную колбу. В каждой игре по три бустера. Покупать звёзды или смотреть ролики не придётся."
    ),
    TourSlideSpec(
        kicker = "КОМФОРТ И БАТАРЕЯ • 5 / 5",
        title = "Устроимся поудобнее?",
        body = "В настройках ⚙️ тебя ждут четыре стиля, три темы и музыка. Там же можно сменить язык, выбрать имя и спрятать меня, если мой хвост мешает.",
        punchline = "Хочешь поберечь заряд? Нажми ⚡ и выбери «Экономия». А теперь твой ход. Я уже выбрал лучшее место для болельщика!"
    )
)

private val TOUR_SLIDES_EN = listOf(
    TourSlideSpec(
        kicker = "ORIGIN STORY • 1 / 5",
        title = "Where did the ads go?",
        body = "I sat down for a quick puzzle once. Five minutes later, I’d set a personal best… for tapping tiny little Xs in the corner of the screen.",
        punchline = "So I made ChillBox. No ads, no internet needed, and you can play again right away. My tapping paw finally gets a break."
    ),
    TourSlideSpec(
        kicker = "GAMES & MODES • 2 / 5",
        title = "8 games, 3 ways to play each",
        body = "What’s it going to be? Hexa Stacks, Blocks 8×8, Flasks, Brix, Arrows, 2048 Numbers, Match 3 or Color Lines?",
        punchline = "Try Classic, take on a twist or challenge a friend. My pick? Gem Dig. Digging comes naturally to me!"
    ),
    TourSlideSpec(
        kicker = "LOCAL MULTIPLAYER • 3 / 5",
        title = "Think you can outfox a friend?",
        body = "Got a friend nearby? Tap 2P on the home screen or choose 2P Duel in any game. One of you creates a room and the other joins.",
        punchline = "Use the same Wi-Fi network or play over Bluetooth. You can see both scores as you play, even offline. Who am I rooting for? Both of you!"
    ),
    TourSlideSpec(
        kicker = "STARS & BOOSTERS • 4 / 5",
        title = "One star bank for all 8 games",
        body = "Earn ⭐ by clearing levels and winning duels. I bring you a gift every day, too. Stars you earn in one game work in all the others!",
        punchline = "Try spending your Gem Dig stars on an extra flask. Each game has three boosters. No payments, no videos. Just play!"
    ),
    TourSlideSpec(
        kicker = "STYLE & SOUND • 5 / 5",
        title = "Let’s get comfy",
        body = "Head to Settings ⚙️ for four styles, three themes and music. You can also change your language, pick a name or hide me if my tail gets in the way.",
        punchline = "Want to save battery? Tap ⚡ and pick Eco. Your move! I’ve got the best seat in the house."
    )
)

@Composable
private fun AppTourContent(
    page: Int,
    isLandscape: Boolean,
    compactH: Boolean,
    ultraCompactH: Boolean,
    canGoBackToMode: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit
) {
    val palette = LocalAppPalette.current
    val slides = if (LocalAppLanguage.current == AppLanguage.EN) TOUR_SLIDES_EN else TOUR_SLIDES
    val slide = slides[page.coerceIn(0, slides.lastIndex)]
    val isLast = page >= TOUR_SLIDES.lastIndex
    val pillShape = palette.shape(14.dp)

    val graphicSlot: @Composable (Modifier) -> Unit = { mod ->
        Box(modifier = mod, contentAlignment = Alignment.Center) {
            val mSize = if (ultraCompactH) 86.dp else if (compactH) 108.dp else 132.dp
            when (page) {
                0 -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChillMascotImage(pose = MascotPose.TOUR, size = mSize)
                        NoAdsBadge(size = if (ultraCompactH) 54.dp else 68.dp)
                    }
                }
                1 -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ChillMascotImage(pose = MascotPose.PLAY_INVITE, size = mSize)
                        val iconSz = if (ultraCompactH) 38.dp else 46.dp
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TourPreviewTile(HubGame.HEXA_SORT, iconSz)
                                TourPreviewTile(HubGame.BLOCK_BLAST, iconSz)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TourPreviewTile(HubGame.WATER_SORT, iconSz)
                                TourPreviewTile(HubGame.TETRIS, iconSz)
                            }
                        }
                    }
                }
                2 -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ChillMascotImage(pose = MascotPose.REWARD, size = mSize)
                        val bSz = if (ultraCompactH) 36.dp else 44.dp
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            TourIconBadge(ChillIconType.DUEL_VS, bSz, palette.accentRose)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TourIconBadge(ChillIconType.WIFI, bSz, palette.accentSage)
                                TourIconBadge(ChillIconType.BLUETOOTH, bSz, palette.accentBlue)
                            }
                        }
                    }
                }
                3 -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChillMascotImage(pose = MascotPose.HINT, size = mSize)
                        val bSz = if (ultraCompactH) 38.dp else 46.dp
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            TourIconBadge(ChillIconType.HAMMER, bSz, palette.accentBlue)
                            TourIconBadge(ChillIconType.STAR, bSz, palette.accentSage)
                        }
                    }
                }
                else -> {
                    ChillMascotImage(pose = MascotPose.WELL_DONE, size = mSize)
                }
            }
        }
    }

    val textSlot: @Composable (Modifier) -> Unit = { mod ->
        Column(
            modifier = mod,
            horizontalAlignment = if (isLandscape) Alignment.Start else Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (ultraCompactH) 6.dp else 10.dp)
        ) {
            Text(
                text = slide.kicker,
                color = palette.accentSage,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.6.sp
            )
            Text(
                text = slide.title,
                color = palette.textPrimary,
                fontSize = if (ultraCompactH) 19.sp else if (compactH) 21.sp else 24.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = if (isLandscape) TextAlign.Start else TextAlign.Center,
                lineHeight = if (ultraCompactH) 23.sp else 29.sp
            )
            Text(
                text = slide.body,
                color = palette.textSecondary,
                fontSize = if (ultraCompactH) 12.sp else 14.sp,
                textAlign = if (isLandscape) TextAlign.Start else TextAlign.Center,
                lineHeight = if (ultraCompactH) 16.sp else 20.sp
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(pillShape)
                    .background(palette.accentSageSoft.copy(alpha = if (palette.isHighContrast) 1f else 0.72f))
                    .border(1.5.dp, palette.accentSage, pillShape)
                    .padding(horizontal = 12.dp, vertical = if (ultraCompactH) 7.dp else 10.dp)
            ) {
                Text(
                    text = slide.punchline,
                    color = palette.textPrimary,
                    fontSize = if (ultraCompactH) 12.sp else 13.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = if (isLandscape) TextAlign.Start else TextAlign.Center,
                    lineHeight = if (ultraCompactH) 16.sp else 18.sp
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = if (isLandscape) 24.dp else 16.dp, vertical = if (ultraCompactH) 8.dp else 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top skip bar
        Row(
            modifier = Modifier
                .widthIn(max = if (isLandscape) 940.dp else 480.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                TOUR_SLIDES.indices.forEach { idx ->
                    val active = idx == page
                    val dotShape = if (palette.isRetro) palette.shape(2.dp) else CircleShape
                    Box(
                        modifier = Modifier
                            .width(if (active) 24.dp else 8.dp)
                            .height(8.dp)
                            .clip(dotShape)
                            .background(if (active) palette.accentSage else palette.border.copy(alpha = 0.55f))
                    )
                }
            }
            if (!isLast) {
                TactileSecondaryButton(
                    text = tr("Пропустить", "Skip"),
                    compact = true,
                    onClick = onSkip
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Volumetric3DSurface(
                modifier = Modifier
                    .widthIn(max = if (isLandscape) 940.dp else 480.dp)
                    .fillMaxWidth(),
                faceTop = palette.surfaceTop,
                faceBottom = palette.surface,
                lipColor = palette.surfaceLip,
                borderColor = palette.border,
                cornerDp = 26.dp,
                depthDp = 6.dp,
                showSpecular = false,
                contentPadding = PaddingValues(if (ultraCompactH) 14.dp else 22.dp)
            ) {
                if (isLandscape) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(22.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        graphicSlot(Modifier.weight(0.36f))
                        textSlot(Modifier.weight(0.64f))
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (compactH) 10.dp else 14.dp)
                    ) {
                        graphicSlot(Modifier.fillMaxWidth())
                        textSlot(Modifier.fillMaxWidth())
                    }
                }
            }
        }

        // Bottom navigation buttons
        Row(
            modifier = Modifier
                .widthIn(max = if (isLandscape) 940.dp else 480.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (page > 0 || canGoBackToMode) {
                TactileSecondaryButton(
                    text = if (page == 0) tr("← Режим", "← Look") else tr("← Назад", "← Back"),
                    compact = ultraCompactH,
                    onClick = onPrev
                )
            }
            TactilePrimaryButton(
                text = if (isLast) tr("Поехали играть! →", "Let's Play! →") else tr("Далее →", "Next →"),
                onClick = onNext,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun TourPreviewTile(game: HubGame, sizeDp: Dp) {
    val palette = LocalAppPalette.current
    val shape = palette.shape(14.dp)
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(shape)
            .background(palette.surfaceAlt)
            .border(palette.frameBorderDp(1.6.dp), palette.border, shape)
            .padding(5.dp),
        contentAlignment = Alignment.Center
    ) {
        GamePreviewArtwork(game = game, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun TourIconBadge(icon: ChillIconType, sizeDp: Dp, accent: Color) {
    val palette = LocalAppPalette.current
    val shape = palette.shape(18.dp)
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(shape)
            .background(palette.surfaceAlt)
            .border(palette.frameBorderDp(2.dp), accent, shape),
        contentAlignment = Alignment.Center
    ) {
        ChillVectorIcon(type = icon, size = sizeDp * 0.54f, tint = palette.textPrimary, accent = accent)
    }
}

// =========================================================================
// WHAT'S NEW DIALOG (SHOWN ONCE AFTER AN APP UPDATE)
// =========================================================================

@Composable
fun WhatsNewDialog(
    onOpenFullHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAppPalette.current
    val latest = activeChangelog().first()
    val badgeShape = palette.shape(10.dp)
    val itemShape = palette.shape(14.dp)

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        modifier = TabletDialogModifier(widePrefer = true),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textPrimary,
        shape = palette.shape(26.dp),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChillMascotImage(pose = MascotPose.NOTIFICATION, size = 76.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = tr("Что нового!", "What's New!"),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Box(
                            modifier = Modifier
                                .clip(badgeShape)
                                .background(palette.accentSage)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "v${latest.versionName}",
                                color = palette.onAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                    Text(
                        text = latest.title,
                        color = palette.accentSage,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${latest.title} • ${latest.dateLabel}",
                    color = palette.accentSage,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                latest.highlights.forEach { bullet ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(itemShape)
                            .background(palette.surfaceAlt)
                            .border(palette.frameBorderDp(1.3.dp), palette.border, itemShape)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "✦",
                            color = palette.accentSage,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = bullet,
                            color = palette.textPrimary,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TactilePrimaryButton(
                text = tr("Отлично!", "Awesome!"),
                onClick = onDismiss,
                modifier = Modifier.widthIn(min = 128.dp)
            )
        },
        dismissButton = {
            TactileSecondaryButton(
                text = tr("Вся история", "Full Log"),
                compact = true,
                onClick = onOpenFullHistory
            )
        }
    )
}

// =========================================================================
// FULL CHANGELOG HISTORY DIALOG (ACCESSIBLE FROM SETTINGS EVERYWHERE)
// =========================================================================

@Composable
fun ChangelogDialog(
    onDismiss: () -> Unit
) {
    val palette = LocalAppPalette.current
    val cfg = LocalConfiguration.current
    val maxListH = (cfg.screenHeightDp * 0.50f).dp.coerceIn(180.dp, 400.dp)
    val cardShape = palette.shape(16.dp)
    val badgeShape = palette.shape(9.dp)

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        modifier = TabletDialogModifier(widePrefer = true),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textPrimary,
        shape = palette.shape(26.dp),
        title = {
            MascotDialogTitle(
                pose = MascotPose.NOTIFICATION,
                title = tr("История изменений", "Changelog"),
                subtitle = tr("Актуальная версия v${ChillVersionInfo.CURRENT_VERSION_NAME}", "Current version v${ChillVersionInfo.CURRENT_VERSION_NAME}"),
                mascotSize = 68.dp
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxListH),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(activeChangelog(), key = { it.versionCode }) { entry ->
                    val isCurrent = entry.versionCode == ChillVersionInfo.CURRENT_VERSION_CODE
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(if (isCurrent) palette.accentSageSoft.copy(alpha = if (palette.isHighContrast) 1f else 0.45f) else palette.surfaceAlt)
                            .border(
                                width = if (isCurrent || palette.isHighContrast) 1.8.dp else 1.2.dp,
                                color = if (isCurrent) palette.accentSage else palette.border,
                                shape = cardShape
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(badgeShape)
                                        .background(if (isCurrent) palette.accentSage else palette.accentBlue)
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "v${entry.versionName}",
                                        color = if (palette.isHighContrast) Color.Black else Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                Text(
                                    text = entry.title,
                                    color = palette.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = entry.dateLabel,
                                color = palette.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        HorizontalDivider(color = palette.border.copy(alpha = 0.25f), thickness = 1.dp)
                        entry.highlights.forEach { line ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "•",
                                    color = if (isCurrent) palette.accentSage else palette.accentBlue,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = line,
                                    color = palette.textPrimary,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TactilePrimaryButton(
                text = tr("Закрыть", "Close"),
                onClick = onDismiss,
                modifier = Modifier.widthIn(min = 128.dp)
            )
        }
    )
}
