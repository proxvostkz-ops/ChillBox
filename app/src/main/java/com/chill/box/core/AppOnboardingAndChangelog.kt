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
    const val CURRENT_VERSION_CODE = 82
    const val CURRENT_VERSION_NAME = "3.0.41"
}

data class ChangelogEntry(
    val versionCode: Int,
    val versionName: String,
    val title: String,
    val dateLabel: String,
    val highlights: List<String>
)

val CHILL_CHANGELOG: List<ChangelogEntry> = listOf(
    ChangelogEntry(82, "3.0.41", "Бустеры и баланс звёзд", "Декабрь 2026", listOf("Пересчитали цены и награды, обновили иконки бустеров и убрали отмену хода.", "В «Стрелках» три ошибки перезапускают уровень. В «Три в ряд» бонусный самоцвет срабатывает по тапу.")),
    ChangelogEntry(81, "3.0.40", "Подарок из любой игры", "Декабрь 2026", listOf("Счётчик звёзд открывает доступный подарок отовсюду. После получения открывается прогресс, а полосы режимов без уровней заполнены целиком.")),
    ChangelogEntry(80, "3.0.39", "Прогресс под рукой", "Декабрь 2026", listOf("Счётчик звёзд открывает прогресс во всех играх. Шкалы есть у каждого режима.")),
    ChangelogEntry(79, "3.0.38", "Компактный прогресс", "Декабрь 2026", listOf("Карточки игр собраны в сетку, а в заголовках появились тематические иконки.")),
    ChangelogEntry(78, "3.0.37", "Мой прогресс", "Декабрь 2026", listOf("Когда ежедневный подарок уже забран, счётчик звёзд открывает прогресс всех восьми игр.")),
    ChangelogEntry(77, "3.0.36", "Точный номер уровня", "Декабрь 2026", listOf("Лисёнок отличает пройденный уровень от следующего. Прогресс одиночной игры сохраняется отдельно от дуэлей.")),
    ChangelogEntry(76, "3.0.35", "Плавный старт кампаний", "Декабрь 2026", listOf("Сложность «Колб», «Стрелок», «Раскопок» и «Льда» растёт позже. Новые колбы строятся от готового решения.")),
    ChangelogEntry(75, "3.0.34", "Плавнее в Гекса-стопках", "Декабрь 2026", listOf("Ранние уровни начинают с меньшим числом цветов и замков. Сложность растёт постепенно по всей кампании.")),
    ChangelogEntry(74, "3.0.33", "Золотая кнопка кофе", "Декабрь 2026", listOf("Кнопка «Угостить автора кофе» золотая во всех темах. Экран Freedom Bank использует активную палитру и стиль.")),
    ChangelogEntry(73, "3.0.32", "Игровые материалы", "Декабрь 2026", listOf("Обновлён внешний вид шести оставшихся игр: блоков, стрелок, числовых плиток, шаров, самоцветов и гекса-стопок.")),
    ChangelogEntry(72, "3.0.31", "Блоки и колбы", "Декабрь 2026", listOf("Новые материалы блоков и лотка, более тонкие блики стекла и чёткие границы жидкости.")),
    ChangelogEntry(71, "3.0.30", "Обновление интерфейса", "Декабрь 2026", listOf("У карточек и кнопок спокойнее освещение. Эмаль, пиксельные фаски и грани теперь лучше различаются.")),
    ChangelogEntry(70, "3.0.29", "Понятные бустеры", "Декабрь 2026", listOf("Подписи бустеров объясняют их назначение. Кнопка «Угостить автора кофе» использует цвета и форму текущей темы.")),
    ChangelogEntry(69, "3.0.28", "Поддержка автора", "Декабрь 2026", listOf("В настройках новая кнопка, которая открывает отдельный экран с карточкой Freedom Bank.")),
    ChangelogEntry(68, "3.0.27", "Новогодний ChillBox", "Декабрь 2026", listOf("Карточка Freedom Bank открывается из настроек. Добавлены зимние украшения и исправлен выбор тарифа Premium.")),
    ChangelogEntry(
        67,
        "3.0.26",
        "Фиксы компиляции CampaignProgression, SeasonalEvent и HexGameViewModel",
        "Декабрь 2026",
        listOf(
            "Исправлен вызов записи в CampaignProgressStore (writeBatch вместо kv.edit()).",
            "Убран лишний параметр style из drawLine() в SeasonalEvent.kt.",
            "В HexGameViewModel.kt заменено несуществующее поле highestCompletedLevel на attemptLevel."
        )
    ),
    ChangelogEntry(
        66,
        "3.0.25",
        "Временный праздничный слой (Новый год, весна, осень)",
        "Декабрь 2026",
        listOf(
            "Добавлен съёмный слой праздничного оформления (SeasonalEvent.kt): гирлянда, ёлочка в углу, иней и снег на заставке и поверх всех 4 стилей без переписывания тем.",
            "Календарь автоматически включает новогодний режим с 15 декабря по 15 января и легко отключается после праздников."
        )
    ),
    ChangelogEntry(
        65,
        "3.0.24",
        "Разгрузка слабых GPU: отключение шейдеров и теней в ECO",
        "Декабрь 2026",
        listOf(
            "В профиле ECO отключены нативные AGSL-шейдеры (CRT, Ripple, Bloom) и лишние offscreen-тени .shadow() на кнопках и плавающем Лисёнке.",
            "Убран лишний delay(25L) из цикла конфетти победы для более ровного тайминга кадров."
        )
    ),
    ChangelogEntry(
        64,
        "3.0.23",
        "Пропуск за 300 ⭐, очередь ×2 и экран Лисёнка при нехватке уровней",
        "Декабрь 2026",
        listOf(
            "Пропуск уровня после 15 неудачных попыток стоит 300 ⭐ и оставляет уровень в скрытой очереди; при нехватке звёзд доступен подарок дня или совет заглянуть в другие игры.",
            "После основной кампании открывается очередь отложенных уровней с двойными звёздами (×2) и кнопками «Играть» и «Пропустить».",
            "При пропуске очереди: если апдейт вышел — продолжаем по старому циклу, если нет — смущённый Лисёнок обещает уведомление."
        )
    ),
    ChangelogEntry(
        63,
        "3.0.22",
        "Перестановка уровня «Бублик» в «Гекса-стопках»",
        "Декабрь 2026",
        listOf(
            "Уровень «Бублик» (18 клеток с пустым центром) перенесён с 4-го места на 50-е (финал 1-й главы).",
            "На 4-м месте теперь более открытое поле «Широкий кристалл» (23 клетки, 12 свободных на старте вместо 9) — старт кампании стал плавнее.",
            "Все 200 полей кампании остаются уникальными и связными."
        )
    ),
    ChangelogEntry(
        62,
        "3.0.21",
        "Точные клики бустерами и стабильное вращение в «Гекса-стопках»",
        "Декабрь 2026",
        listOf(
            "Исправлены бустеры «Молоток/Сброс» и «Перенос» в «Гекса-стопках»: попадание теперь рассчитывается по реальной высоте стопок, точному повёрнутому шестиугольнику и порядку перекрытия (спереди назад) — тап по верхушке высокой стопки больше не промахивается в клетку позади.",
            "Зафиксирован масштаб, центр вращения и высота стопок в «Гекса-стопках» на любом угле 0°–360° — стол больше не «дышит» и не уезжает при повороте.",
            "Основания стопок аккуратно посажены ровно на поверхность ячеек с компактной тенью, а траектории перелёта и угол блика синхронизированы с поворотом стола."
        )
    ),
    ChangelogEntry(
        61,
        "3.0.20",
        "Плоские кэшированные обои и фикс слоёв в «Гекса-стопках»",
        "Декабрь 2026",
        listOf(
            "Исправлен порядок слоёв в «Гекса-стопках» — фоновые элементы больше никогда не наезжают поверх поля и стопок фишек.",
            "Все фоновые обои всех 4 стилей (градиент, свечения и тематический фон) теперь один раз запекаются в лёгкую статическую картинку ImageBitmap — это убирает лишнюю нагрузку на GPU и ускоряет работу на бюджетных устройствах.",
            "Фон стиля «Лоу-Поли 3D» переработан в спокойные плоские низкополигональные обои без навязчивых островов в центре экрана."
        )
    ),
    ChangelogEntry(
        60,
        "3.0.19",
        "Новый тур по приложению и два тарифа Premium (месяц и год)",
        "Декабрь 2026",
        listOf(
            "Переработан тур по приложению: открывается главным обещанием «Никогда не будет рекламы», затем рассказывает об играх и возможностях и завершается карточкой фич Premium без указания цены в тексте и двумя кнопками — «Закрыть» и «Купить Premium».",
            "В Google Play Billing подключена поддержка подписок SUBS с двумя тарифами: месячная (500 ₸ / 100 ₽ / $1.99) и годовая (4 500 ₸ / 900 ₽ / $20).",
            "Из описательных текстов Premium убраны захардкоженные суммы — цены отображаются прямо на кнопках тарифов."
        )
    ),
    ChangelogEntry(
        59,
        "3.0.18",
        "Исправление анимации Лисёнка на заставке и окна «Угостить автора кофе»",
        "Декабрь 2026",
        listOf(
            "Восстановлен битый 21-й кадр анимации Лисёнка на загрузочном экране (mascot_splash_anim.webp) — моргание мордочки полностью устранено.",
            "Окно «Угостить автора кофе» перенесено на верхний корневой уровень MainActivity (LocalOpenCoffee) как встроенный overlay поверх Настроек без создания вложенных системных диалогов."
        )
    ),
    ChangelogEntry(
        58,
        "3.0.17",
        "Адаптация под узкие экраны, контрастный лёд и 15с таймаут в дуэлях",
        "Декабрь 2026",
        listOf(
            "Кнопка настроек и все квадратные иконки HUD переведены на фиксированный размер requiredSize — на узких экранах (360dp, крупный шрифт) в «Гекса-стопках», «Три в ряд», хабе и лобби кнопки больше не сплющиваются и не обрезают заголовки.",
            "Лёд на светлых темах в «Три в ряд» и заморозка в «Стрелках» стали высококонтрастными: насыщенный ледяной градиент, тёмно-синяя кайма и ледяные уголки поверх самоцветов (с отдельным маркером 2-го слоя).",
            "В сетевых дуэлях (Wi-Fi, Bluetooth и Онлайн) добавлен 15-секундный таймаут при сворачивании приложения или обрыве связи с обратным отсчётом в HUD и автоматическим переподключением без мгновенного поражения."
        )
    ),
    ChangelogEntry(
        57,
        "3.0.16",
        "Удаление офлайн-рекордов и выбор имени после входа в Google",
        "Декабрь 2026",
        listOf(
            "Офлайн-таблица рекордов и окно «Вот это рекорд!» полностью удалены из игры (и в бесплатной, и в Premium-версии) до запуска общих онлайн-рейтингов.",
            "До регистрации в Google игрок остаётся безымянным — редактирование имени скрыто везде.",
            "Сразу после успешного входа через Google открывается окно выбора имени игрока с защитой от нецензурной лексики и оскорблений (кириллица и латиница) и синхронизацией в Google Диск."
        )
    ),
    ChangelogEntry(
        56,
        "3.0.15",
        "Переименование города, фильтр мата и починка Wi-Fi дуэлей",
        "Декабрь 2026",
        listOf(
            "В ChillTown добавлено переименование города (по нажатию на название в шапке или из Ратуши) с синхронизацией в Google Диск и подписью на открытке.",
            "Встроен двуязычный фильтр нецензурной лексики и оскорблений (RU/EN, кириллица, латиница, транслит и замены цифр/символов) для названий города, комнат и имени игрока.",
            "Исправлены локальные дуэли по Wi-Fi: добавлен MulticastLock, привязка сокетов к Wi-Fi сети в обход мобильного интернета и VPN, активный UDP-пинг с unicast-ответом, фиксированный порт 45679 (можно вводить только IP без порта), кнопка копирования IP и переподключение хоста."
        )
    ),
    ChangelogEntry(
        55,
        "3.0.14",
        "Исправление вёрстки окон ChillTown и документация роадмапа",
        "Декабрь 2026",
        listOf(
            "Исправлено наслаивание и обрезка кнопок в окнах ChillTown: заголовок и нижняя панель с кнопкой «Закрыть» жёстко закреплены и отделены разделителями, добавлен плавный индикатор прокрутки.",
            "В карточке постройки ChillTown мини-карта и портрет здания теперь размещаются рядом (а на планшете — в 2 колонки), поэтому все кнопки действий помещаются на экране без обрезки.",
            "В окно подтверждения стройки кнопка «Подтвердить» вынесена в закреплённую нижнюю панель.",
            "В проект вшиты файлы годового роадмапа и промптов обновлений (docs/ROADMAP.ru.md и docs/ROADMAP_PROMPTS.ru.md) с планом расширения зданий во втором полугодии."
        )
    ),
    ChangelogEntry(
        54,
        "3.0.13",
        "Полноэкранные Настройки и стабильное окно «Кофе автору»",
        "Декабрь 2026",
        listOf(
            "Экран «Настройки» переведён из всплывающего диалога в полноценное обычное окно с верхним заголовком, удобной раскладкой для телефонов и планшетов и точными отступами от системной панели.",
            "Окно «Угостить автора кофе» теперь открывается как стандартное всплывающее окно поверх обычного экрана настроек, с уведомлением при копировании номера карты."
        )
    ),
    ChangelogEntry(
        53,
        "3.0.12",
        "Стабильное открытие окна «Угостить автора кофе»",
        "Декабрь 2026",
        listOf(
            "Исправлено мгновенное автозакрытие окна «Угостить автора кофе» при нажатии в настройках — теперь карточка открывается внутри того же окна без пересоздания системного диалога и не закрывается от остаточного касания."
        )
    ),
    ChangelogEntry(
        52,
        "3.0.11",
        "Бонус +3000 ⭐ за Premium, новая иконка сети и порядок в настройках",
        "Декабрь 2026",
        listOf(
            "За оформление Premium теперь сразу начисляется приветственный подарок +3000 ⭐ в общую копилку.",
            "Перерисован значок сетевой игры — вместо прежнего символа теперь понятная иконка двух игроков с волнами связи.",
            "В настройках кнопка «Игрок» заменена на «Облако Google» — лишняя строка снизу убрана, и золотая кнопка «Угостить автора кофе» снова на виду."
        )
    ),
    ChangelogEntry(
        51,
        "3.0.10",
        "Фикс Чиллтауна, Ратуши и посадки в «Гекса-стопках»",
        "Декабрь 2026",
        listOf(
            "Все окна ChillTown (Каталог 54 построек, Ратуша, Показатели, Альбом и В гости) переведены на встроенный overlay с нативным safeDrawingPadding — нижний край больше не уходит под навигацию, а вылеты при открытии Ратуши устранены.",
            "Повышена потокобезопасность рендера и расчётов казны ChillTown.",
            "В «Гекса-стопках» (включая Бесконечность) перетаскивание теперь примагничивается строго к свободным клеткам с увеличенной зоной захвата и ярким маячком поверх высоких стопок."
        )
    ),
    ChangelogEntry(
        50,
        "3.0.9",
        "Одинаковые кнопки, тупик с бустером и меню по «Назад»",
        "Декабрь 2026",
        listOf(
            "Исправлена ошибка сборки окна настроек.",
            "В каждой из 8 игр системная кнопка «Назад» открывает стилизованное окно с Лисёнком и двумя одинаковыми кнопками: «Заново» и «Выйти из игры».",
            "При тупике во всех 8 играх показываются 3 одинаковые по размеру кнопки: «Бустер» (возврат на поле к бустерам), «Заново» и «Выйти из игры».",
            "Локальная таблица рекордов полностью скрыта в бесплатной версии.",
            "Иконки в кнопках бустеров заметно увеличены во всех играх."
        )
    ),
    ChangelogEntry(
        49,
        "3.0.8",
        "Полировка планшетного и альбомного режимов",
        "Декабрь 2026",
        listOf(
            "Все окна (Настройки, Premium, Кофе, Чиллтаун, пропуск уровней и выбор поля) теперь учитывают системные отступы со всех 4 сторон — включая боковую панель навигации и вырез камеры в альбомной ориентации.",
            "Лобби сетевой игры (включая новую вкладку «Онлайн») в планшетном и альбомном режимах раскладывает список игр в 4 колонки.",
            "Меню выбора режимов (3 карточки с коралловой «Сетевой игрой») и шапка хаба с кнопкой ChillTown адаптированы под узкие альбомные экраны и планшеты без обрезки бейджей.",
            "При повороте экрана открытые подо́кна настроек (Кофе, История, Имя) больше не закрываются."
        )
    ),
    ChangelogEntry(
        48,
        "3.0.7",
        "Исправление диалогов, кофе и цвета сетевой игры",
        "Декабрь 2026",
        listOf(
            "Окна настроек и Premium теперь строго учитывают системные отступы сверху и снизу — нижняя рамка и кнопка «Готово» больше не уходят под панель навигации.",
            "Исправлено открытие окна «Угостить автора кофе» из настроек.",
            "Карточка «Сетевая игра» в меню выбора режимов получила собственный кораллово-розовый акцент и визуально отличается от классического и альтернативного режимов."
        )
    ),
    ChangelogEntry(
        47,
        "3.0.6",
        "Настройки, Premium и свободные локальные дуэли",
        "Декабрь 2026",
        listOf(
            "Исправлена вёрстка окна настроек — кнопка «Готово» больше не упирается в нижнюю панель навигации, а «Угостить автора кофе» выделена золотым на всех стилях.",
            "Локальная сетевая игра по Wi-Fi и Bluetooth снова бесплатна и доступна во всех 8 играх. Онлайн-игра и ChillTown открываются в Premium.",
            "Обновлён текст обращения Premium и добавлена кнопка «Опробовать Premium» (в релизе — «Подписка»).",
            "В бесплатной версии в шапке отображается только логотип ChillBox, а после активации Premium появляется подсвеченная кнопка ChillTown и кнопка сетевой игры с воздушным шаром."
        )
    ),
    ChangelogEntry(
        46,
        "3.0.5",
        "Пропуск сложных уровней и расширение наборов",
        "Декабрь 2026",
        listOf(
            "В 5 играх (Гекса-стопки • Классика, Блоки • Раскопки, Колбы • Классика и Загадка, Стрелки • Классика и Заморозка, Три в ряд • Лёд) после 15 неудачных попыток подряд Лисёнок предлагает пропустить сложный уровень.",
            "Пропущенные уровни попадают в скрытый список и открываются для реванша, когда пройдены все остальные.",
            "Добавлена бесшовная заглушка расширения уровней: при появлении новых наборов игрок получает уведомление от Лисёнка и продолжает без потери прогресса."
        )
    ),
    ChangelogEntry(45, "3.0.4", "Premium и сохранения", "Декабрь 2026", listOf("Город и дуэли открываются одной покупкой. Можно подключить Google Диск. В «Три в ряд» партия заканчивается, когда нет ходов.")),
    ChangelogEntry(44, "3.0.3", "Производительность", "Декабрь 2026", listOf(
        "Оптимизированы звук, отрисовка игровых полей и прокрутка карты ChillTown. Профиль «Баланс» учитывает время отрисовки кадров."
    )),
    ChangelogEntry(43, "3.0.2", "Оформление ChillTown", "Декабрь 2026", listOf(
        "Кнопки, каталог и окна Ратуши используют оформление ChillBox. Стиль и тема выбираются в общих настройках."
    )),
    ChangelogEntry(42, "3.0.1", "Город в деталях", "Декабрь 2026", listOf(
        "Приближай карту, чтобы рассмотреть фасады, крыши и улицы.",
        "В Ратуше появились таблицы экономики, энергетики и жизни горожан."
    )),
    ChangelogEntry(41, "3.0.0", "Мой город", "Декабрь 2026", listOf(
        "Исправлен сбой отрисовки игровых полей. Лисёнок болеет за тебя во всех восьми играх.",
        "Под названием ChillBox есть вход в необязательное дополнение «Мой город». Восемь игр остаются бесплатными без рекламы."
    )),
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
    ChangelogEntry(82, "3.0.41", "Boosters and star balance", "December 2026", listOf("Rebalanced prices and rewards, redesigned booster icons, and removed Undo.", "Three mistakes restart a solo Arrows level. Tap a special gem in Match Three to activate it.")),
    ChangelogEntry(81, "3.0.40", "Daily gift from any game", "December 2026", listOf("Tap the star counter anywhere to claim an available gift and see your progress. Modes without levels have full bars.")),
    ChangelogEntry(80, "3.0.39", "Progress at hand", "December 2026", listOf("Tap the star counter in any game to open progress. Every mode has a bar.")),
    ChangelogEntry(79, "3.0.38", "Compact progress", "December 2026", listOf("Game cards use a compact grid with themed header icons.")),
    ChangelogEntry(78, "3.0.37", "My progress", "December 2026", listOf("Once you claim the daily gift, the star counter opens your progress across all eight games.")),
    ChangelogEntry(77, "3.0.36", "Correct level numbers", "December 2026", listOf("The fox distinguishes the cleared level from the next one. Solo progress is saved separately from duels.")),
    ChangelogEntry(76, "3.0.35", "Smoother campaign starts", "December 2026", listOf("Flasks, Arrows, Dig and Ice ramp up more gradually. New flask layouts are built from a verified solution.")),
    ChangelogEntry(75, "3.0.34", "A gentler Hexa start", "December 2026", listOf("Early levels start with fewer colors and locks. The challenge rises gradually across the campaign.")),
    ChangelogEntry(74, "3.0.33", "Gold coffee button", "December 2026", listOf("The coffee button is gold in every theme. The Freedom Bank screen follows the active palette and style.")),
    ChangelogEntry(73, "3.0.32", "Puzzle materials", "December 2026", listOf("Updated the tiles, arrows, numbers, marbles, gems and hex stacks in the six remaining games.")),
    ChangelogEntry(72, "3.0.31", "Blocks and Flasks", "December 2026", listOf("New block and tray finishes, subtler glass highlights, and clearer liquid boundaries.")),
    ChangelogEntry(71, "3.0.30", "Interface update", "December 2026", listOf("Cards and buttons have softer lighting with distinct enamel, pixel bevels, and facets.")),
    ChangelogEntry(70, "3.0.29", "Clearer booster labels", "December 2026", listOf("Booster labels describe what they do. The coffee button follows your current theme and graphic style.")),
    ChangelogEntry(69, "3.0.28", "Support the developer", "December 2026", listOf("A new button in Settings opens the Freedom Bank card on a separate screen.")),
    ChangelogEntry(68, "3.0.27", "Winter ChillBox", "December 2026", listOf("Coffee opens the Freedom Bank card from Settings. Added winter decorations and corrected Premium plan selection.")),
    ChangelogEntry(
        63,
        "3.0.22",
        "Reordered Hexa Stacks Donut Board to Level 50",
        "Dec 2026",
        listOf(
            "Moved the tricky Donut ring board (18 cells, hollow center) from Level 4 to Level 50 as the Chapter 1 finale.",
            "Level 4 now uses the roomier Wide Crystal board (23 cells, 12 empty tiles at start instead of 9) for a smoother opening curve.",
            "All 200 campaign boards remain unique and connected."
        )
    ),
    ChangelogEntry(
        62,
        "3.0.21",
        "Accurate Booster Hit-Testing & Stable Board Rotation in Hexa Stacks",
        "Dec 2026",
        listOf(
            "Fixed Hammer/Smash and Move booster targeting in Hexa Stacks: taps now hit-test the actual 2.5D stack silhouette front-to-back using exact rotated hex geometry instead of only flat floor centers.",
            "Locked board scale, pivot origin, and stack height across all 0°–360° rotation angles so the grid no longer shifts or breathes while rotating.",
            "Seated stack bottoms flush onto cell tops with compact shadows and synced flying/clearing offsets and specular lighting to the current board angle."
        )
    ),
    ChangelogEntry(
        61,
        "3.0.20",
        "Pre-Baked Static Wallpapers & Hexa Layer Fix",
        "Dec 2026",
        listOf(
            "Fixed Hexa Stacks layer order so background artwork is strictly behind the board and stacks.",
            "Pre-baked all 4 style backdrops (gradients, glows, and scenic motifs) once into a lightweight cached ImageBitmap wallpaper for smoother frame rates on entry-level GPUs.",
            "Refined Low-Poly 3D into a clean flat geometric wallpaper without intrusive floating islands."
        )
    ),
    ChangelogEntry(
        60,
        "3.0.19",
        "Redesigned App Tour & Monthly/Yearly Premium Plans",
        "Dec 2026",
        listOf(
            "Redesigned the 5-card App Tour starting with the zero-ads promise, followed by games and features, and ending on a price-free Premium overview with two buttons: Close and Get Premium.",
            "Upgraded Google Play Billing to SUBS with Monthly (500 KZT / 100 RUB / $1.99) and Yearly (4,500 KZT / 900 RUB / $20) plans.",
            "Removed hardcoded prices from descriptive copy; localized prices are shown cleanly on the plan buttons."
        )
    ),
    ChangelogEntry(
        59,
        "3.0.18",
        "Splash Fox Animation Fix & Root-Level Coffee Overlay",
        "Dec 2026",
        listOf(
            "Repaired corrupted frame 21 in mascot_splash_anim.webp so Foxy’s face no longer flickers on the splash screen.",
            "Moved Buy the Author a Coffee to a root-level in-Activity overlay in MainActivity via LocalOpenCoffee so it opens reliably over Settings on every device."
        )
    ),
    ChangelogEntry(
        58,
        "3.0.17",
        "Narrow Screen HUD Fix, High-Contrast Ice & 15s Duel Grace Timeout",
        "Dec 2026",
        listOf(
            "Locked HUD icon buttons with requiredSize and made top bars adaptive down to 320–360dp displays so the Settings gear is never squished.",
            "Boosted ice tile visibility on light themes in Match 3 and frozen tiles in Arrows with deep glacial borders, frost sheen, and over-gem corner markers.",
            "Added a 15-second grace timeout with live HUD countdown and automatic reconnection across Wi-Fi, Bluetooth, and Online duels when minimizing the app or losing signal."
        )
    ),
    ChangelogEntry(
        57,
        "3.0.16",
        "Removed Offline Leaderboards & Google-Gated Player Name",
        "Dec 2026",
        listOf(
            "Completely removed the legacy offline leaderboard and record-entry popup across both Free and Premium builds.",
            "Players remain anonymous (no name input anywhere) until registered with Google.",
            "Added an automatic Player Name selection window immediately after Google sign-in with Cyrillic/Latin profanity filtering and Google Drive sync."
        )
    ),
    ChangelogEntry(
        56,
        "3.0.15",
        "City Renaming, Profanity Filter & Wi-Fi Multiplayer Fix",
        "Dec 2026",
        listOf(
            "Added custom city renaming in ChillTown (from the header or City Hall) with Google Drive backup and custom postcard titles.",
            "Added bilingual RU/EN profanity & insult filtering across Cyrillic, Latin, transliteration, and leetspeak for city, room, and player names.",
            "Fixed local Wi-Fi multiplayer: added WifiManager.MulticastLock, Wi-Fi Network socket binding (bypassing cellular/VPN), active UDP ping + unicast reply discovery, predictable port 45679 (IP-only entry supported), one-tap IP copy, and resilient host accept loop."
        )
    ),
    ChangelogEntry(
        55,
        "3.0.14",
        "ChillTown Modal Layout Fix & Embedded Roadmap",
        "Dec 2026",
        listOf(
            "Fixed button overlapping and clipping in ChillTown modals with pinned headers, dividers, scroll fade cues, and fixed action footers.",
            "Placed the mini-map and building portrait side by side in the ChillTown inspection sheet (and 2-column layout on tablets) so all action buttons fit cleanly.",
            "Pinned the Confirm action in the ChillTown trade confirmation footer.",
            "Embedded the 12-month product roadmap and per-release prompts in docs/ROADMAP.ru.md and docs/ROADMAP_PROMPTS.ru.md."
        )
    ),
    ChangelogEntry(
        54,
        "3.0.13",
        "Full-Screen Settings & Reliable Coffee Popup",
        "Dec 2026",
        listOf(
            "Converted Settings from a popup dialog into a full-screen window with native safe drawing insets and adaptive phone/tablet layout.",
            "Buy the Author a Coffee now opens as a standard popup dialog cleanly over the regular Settings screen with copy confirmation."
        )
    ),
    ChangelogEntry(
        53,
        "3.0.12",
        "Stable Buy the Author a Coffee Modal",
        "Dec 2026",
        listOf(
            "Fixed the Buy the Author a Coffee window closing immediately on open by rendering it in place inside the Settings dialog without window-swap touch bleed."
        )
    ),
    ChangelogEntry(
        52,
        "3.0.11",
        "+3000 ⭐ Premium Gift, Clear Network Icon & Settings Polish",
        "Dec 2026",
        listOf(
            "Activating Premium now immediately grants a +3000 ⭐ welcome gift.",
            "Redesigned the multiplayer icon into a clear two-player wireless link symbol.",
            "Replaced the Player button in Settings with Google Cloud so the golden coffee button stays clearly visible without scrolling."
        )
    ),
    ChangelogEntry(
        51,
        "3.0.10",
        "ChillTown Insets, City Hall Stability & Hexa Magnetic Drop",
        "Dec 2026",
        listOf(
            "Moved all ChillTown modals (Catalog, City Hall, Statistics, Album, Visit) to an in-Activity overlay with native safeDrawingPadding — eliminating bottom navigation clipping and City Hall crashes.",
            "Hardened ChillTown tile renderer concurrency and treasury math.",
            "Hexa Stacks dragging now snaps exclusively to empty open cells with an enlarged magnetic capture radius and a clear drop beacon visible above tall stacks."
        )
    ),
    ChangelogEntry(
        50,
        "3.0.9",
        "Uniform Buttons, Booster Rescue & Back Menu",
        "Dec 2026",
        listOf(
            "Fixed a Settings dialog build issue.",
            "Pressing system Back in any of the 8 games opens a styled Foxy popup with equal-sized Restart and Exit Game buttons.",
            "Deadlock dialogs across all 8 games now feature 3 uniform buttons: Booster (returns to the board to pick a booster), Restart, and Exit Game.",
            "Removed the legacy leaderboard from the free version.",
            "Enlarged booster button icons across all games."
        )
    ),
    ChangelogEntry(
        49,
        "3.0.8",
        "Tablet & Landscape Mode Polish",
        "Dec 2026",
        listOf(
            "All dialogs (Settings, Premium, Coffee, ChillTown, Campaign Skip, and Board Picker) now respect 4-sided safe drawing insets including landscape navigation bars and cutouts.",
            "Multiplayer Lobby (including the new Online tab) uses a wide 4-column game grid on tablets and landscape screens.",
            "Mode selection menus (3 cards with coral-rose Multiplayer) and the Hub ChillTown header adapt cleanly to landscape and tablet layouts without badge clipping.",
            "Sub-dialogs inside Settings now preserve state across screen rotation."
        )
    ),
    ChangelogEntry(
        48,
        "3.0.7",
        "Dialog Insets, Coffee Button & Multiplayer Accent",
        "Dec 2026",
        listOf(
            "Settings and Premium dialogs now respect system safe drawing insets on Android 15/16 so the bottom edge never hides behind the navigation bar.",
            "Fixed the Buy the Author a Coffee button in Settings.",
            "Multiplayer mode cards now use a distinct coral-rose accent color separate from Classic and Challenge modes."
        )
    ),
    ChangelogEntry(
        47,
        "3.0.6",
        "Settings Fix, Premium Flow & Free Local Duels",
        "Dec 2026",
        listOf(
            "Fixed Settings dialog bottom clipping and highlighted Buy the Author a Coffee in gold across all themes and skins.",
            "Local Wi-Fi and Bluetooth multiplayer is free again across all 8 games; Online play and ChillTown unlock with Premium.",
            "Updated the Premium invitation copy with a Try Premium option (Subscribe in release builds).",
            "Free mode shows a static ChillBox title; activating Premium greets you, highlights the new ChillTown button, and turns the crown into a hot-air balloon Multiplayer button."
        )
    ),
    ChangelogEntry(
        46,
        "3.0.5",
        "Smart Level Skip & Seamless Level Packs",
        "Dec 2026",
        listOf(
            "In 5 games (Hexa Classic, Blocks Gem Dig, Flasks Classic & Mystery, Arrows Classic & Frost, Match 3 Ice), after 15 failed tries in a row Foxy offers to skip the tough level.",
            "Skipped levels stay in a hidden rematch list and unlock once all other levels are cleared.",
            "Added a seamless level-pack expansion hook that notifies players with Foxy whenever new levels arrive."
        )
    ),
    ChangelogEntry(45, "3.0.4", "Premium and backups", "December 2026", listOf("One purchase unlocks the town and duels. Google Drive backup is optional. Match 3 ends when you run out of moves.")),
    ChangelogEntry(44, "3.0.3", "Performance", "December 2026", listOf(
        "Optimized audio, puzzle rendering and ChillTown scrolling. Balanced mode adapts to frame times."
    )),
    ChangelogEntry(43, "3.0.2", "ChillTown interface", "December 2026", listOf(
        "ChillTown buttons, the catalogue and City Hall now follow the theme and style selected in ChillBox settings."
    )),
    ChangelogEntry(42, "3.0.1", "Town in detail", "December 2026", listOf(
        "Zoom in to explore façades, rooftops and streets.",
        "Check the economy, power grid and daily life in City Hall."
    )),
    ChangelogEntry(41, "3.0.0", "ChillTown", "Dec 2026", listOf(
        "Fixed a board drawing crash. Foxy now cheers for you in all eight games.",
        "Find the optional ChillTown expansion under the ChillBox title. All eight games stay free and ad-free."
    )),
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
    onOpenPremium: () -> Unit = {},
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
                    // --- STEP 2: 5-PAGE INTERACTIVE APP TOUR ---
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
                        onSkip = onCompleted,
                        onBuyPremium = onOpenPremium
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
// 5-PAGE INTERACTIVE APP TOUR (NO ADS -> GAMES & FEATURES -> PREMIUM)
// =========================================================================

private data class TourSlideSpec(
    val kicker: String,
    val title: String,
    val body: String,
    val punchline: String
)

private val TOUR_SLIDES = listOf(
    TourSlideSpec(
        kicker = "БЕЗ РЕКЛАМЫ • 1 / 5",
        title = "Здесь никогда не будет рекламы",
        body = "Реклама в мобильных играх всех достала. Иногда хочется просто открыть игру и спокойно провести пару партий — без 30-секундных роликов и охоты за крошечным крестиком в углу экрана.",
        punchline = "В ChillBox нет и никогда не будет рекламы. Все восемь головоломок бесплатны и работают без интернета."
    ),
    TourSlideSpec(
        kicker = "ИГРЫ И РЕЖИМЫ • 2 / 5",
        title = "8 головоломок, по 3 режима в каждой",
        body = "«Гекса-стопки», «Блоки 8×8», «Колбы», «Бриксы», «Стрелки», «Числа 2048», «Три в ряд» и «Линии 98». В каждой игре — классика, особый режим и дуэль 1 на 1.",
        punchline = "Локальные дуэли по Wi-Fi и Bluetooth тоже бесплатны — соревнуйтесь на одном раскладе даже без интернета!"
    ),
    TourSlideSpec(
        kicker = "ЗВЁЗДЫ И БУСТЕРЫ • 3 / 5",
        title = "Одна копилка на все игры",
        body = "Зарабатывай ⭐ за уровни и победы в дуэлях, плюс забирай ежедневный подарок от Лисёнка. Звёзды из одной игры свободно работают в любой другой.",
        punchline = "В каждой игре по три бустера — и никаких просмотров рекламных роликов ради подсказки или запасного хода."
    ),
    TourSlideSpec(
        kicker = "ВОЗМОЖНОСТИ И КОМФОРТ • 4 / 5",
        title = "Настрой игру под себя",
        body = "4 стиля графики (8-Бит, 16-Бит, Лоу-Поли 3D и Мульт 2D), 3 цветовые темы, офлайн-саундтрек и удобная раскладка для планшетов.",
        punchline = "Застрял на сложном уровне? После 15 попыток его можно пропустить. А режим ⚡ «Экономия» бережёт батарею."
    ),
    TourSlideSpec(
        kicker = "CHILLBOX PREMIUM • 5 / 5",
        title = "Для тех, кто хочет большего",
        body = "• Сразу +${StarEconomy.PREMIUM_GIFT} ⭐ в подарок в общую копилку\n• Градостроитель ChillTown: 54 вида зданий до 16×16\n• Онлайн-дуэли через интернет готовятся\n• Облачные сохранения в Google Диске и имя игрока",
        punchline = "Головоломки навсегда остаются бесплатными, а подписка открывает все дополнительные возможности и поддерживает развитие проекта."
    )
)

private val TOUR_SLIDES_EN = listOf(
    TourSlideSpec(
        kicker = "ZERO ADS • 1 / 5",
        title = "There will never be ads here",
        body = "Everyone is tired of mobile game ads. Sometimes you just want to open an app and enjoy a few calm rounds — no 30-second video walls and no hunting for a tiny X in the corner.",
        punchline = "ChillBox has zero ads — and never will. All eight puzzles are free and work completely offline."
    ),
    TourSlideSpec(
        kicker = "GAMES & MODES • 2 / 5",
        title = "8 puzzles, 3 ways to play each",
        body = "Hexa Stacks, Blocks 8×8, Flasks, Brix, Arrows, 2048 Numbers, Match 3, and Color Lines. Every game includes Classic, a special twist, and 1v1 duels.",
        punchline = "Local Wi-Fi and Bluetooth duels are free too — race a friend on the exact same board even offline!"
    ),
    TourSlideSpec(
        kicker = "STARS & BOOSTERS • 3 / 5",
        title = "One star bank for all 8 games",
        body = "Earn ⭐ by clearing levels and winning duels, plus claim Foxy’s daily gift. Stars you earn in one game can be spent in any other.",
        punchline = "Three boosters in every game — with zero video ads required for a hint or an extra move."
    ),
    TourSlideSpec(
        kicker = "COMFORT & STYLE • 4 / 5",
        title = "Play it your way",
        body = "4 visual styles (8-Bit, 16-Bit, Low-Poly 3D, Cartoon 2D), 3 color themes, a built-in offline soundtrack, and full tablet layout.",
        punchline = "Stuck on a tough level? Skip it after 15 tries and return later. And ⚡ Eco mode keeps battery drain low."
    ),
    TourSlideSpec(
        kicker = "CHILLBOX PREMIUM • 5 / 5",
        title = "Want something extra?",
        body = "• Instant +${StarEconomy.PREMIUM_GIFT} ⭐ welcome gift in your star bank\n• ChillTown city builder: 54 building types up to 16×16\n• Internet duels are planned\n• Google Drive cloud saves & custom player name",
        punchline = "All puzzles stay free forever — Premium unlocks the full expansion and helps keep the project growing."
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
    onSkip: () -> Unit,
    onBuyPremium: () -> Unit
) {
    val palette = LocalAppPalette.current
    val isPremium = LocalPremium.current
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
                3 -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ChillMascotImage(pose = MascotPose.GREETING, size = mSize)
                        val bSz = if (ultraCompactH) 36.dp else 44.dp
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            TourIconBadge(ChillIconType.STYLE_CARTOON, bSz, palette.accentBlue)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TourIconBadge(ChillIconType.MUSIC, bSz, palette.accentSage)
                                TourIconBadge(ChillIconType.BOLT, bSz, palette.accentRose)
                            }
                        }
                    }
                }
                else -> {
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
                            Crown()
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TourIconBadge(ChillIconType.HOME, bSz, palette.accentSage)
                                TourIconBadge(ChillIconType.NETWORK_PLAY, bSz, palette.accentBlue)
                            }
                        }
                    }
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
                textAlign = if (isLandscape || isLast) TextAlign.Start else TextAlign.Center,
                lineHeight = if (ultraCompactH) 17.sp else 20.sp,
                modifier = if (isLast) Modifier.fillMaxWidth() else Modifier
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
        // Top progress dots & Skip button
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

        // Bottom navigation buttons: on the last card -> exactly 2 buttons: "Закрыть" & "Купить Premium"
        Row(
            modifier = Modifier
                .widthIn(max = if (isLandscape) 940.dp else 480.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isLast) {
                UniformDialogButton(
                    text = tr("Закрыть", "Close"),
                    tone = UniformDialogButtonTone.NEUTRAL,
                    compactHeight = ultraCompactH,
                    onClick = onSkip,
                    modifier = Modifier.weight(1f)
                )
                if (!isPremium) {
                    UniformDialogButton(
                        text = tr("Купить Premium", "Get Premium"),
                        tone = UniformDialogButtonTone.PRIMARY,
                        compactHeight = ultraCompactH,
                        onClick = onBuyPremium,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                if (page > 0 || canGoBackToMode) {
                    TactileSecondaryButton(
                        text = if (page == 0) tr("← Режим", "← Look") else tr("← Назад", "← Back"),
                        compact = ultraCompactH,
                        onClick = onPrev
                    )
                }
                TactilePrimaryButton(
                    text = tr("Далее →", "Next →"),
                    onClick = onNext,
                    modifier = Modifier.weight(1f)
                )
            }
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
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        ),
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
