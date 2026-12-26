package com.chill.box.core

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

const val SKIP_OFFER_ATTEMPT_THRESHOLD = 15
const val SKIP_OFFER_COST_STARS = 180

enum class CampaignTrack(
    val prefPrefix: String,
    val titleRu: String,
    val titleEn: String,
    val unitRu: String,
    val unitEn: String
) {
    HEXA_CLASSIC("cp_classic_", "Гекса-стопки • Классика", "Hexa Stacks • Classic", "поле", "board"),
    BLOCK_BLAST_DIG("cp_dig_", "Блоки • Раскопки", "Blocks • Gem Dig", "уровень", "level"),
    WATER_SORT_CLASSIC("cp_classic_", "Колбы • Классика", "Flasks • Classic", "уровень", "level"),
    WATER_SORT_MYSTERY("cp_mystery_", "Колбы • Загадка", "Flasks • Mystery", "уровень", "level"),
    ARROWS_CLASSIC("cp_classic_", "Стрелки • Классика", "Arrows • Classic", "уровень", "level"),
    ARROWS_FROZEN("cp_frozen_", "Стрелки • Заморозка", "Arrows • Frost", "уровень", "level"),
    MATCH3_ICE("cp_ice_", "Три в ряд • Лёд", "Match 3 • Ice", "уровень", "level");

    val title: String get() = t(titleRu, titleEn)
}

data class CampaignLevelPack(
    val packId: String,
    val levelCount: Int,
    val titleRu: String,
    val titleEn: String
)

/**
 * Единая заглушка бесшовного расширения уровней для всех кампаний.
 *
 * Чтобы добавить новые уровни в будущей версии:
 * - добавьте новый CampaignLevelPack(...) в список нужного трека ниже
 *   ИЛИ вызовите registerDynamicPack(track, pack) при загрузке обновления.
 * Игроки автоматически получат стилизованное уведомление с Лисёнком и смогут играть дальше
 * без потери прогресса.
 */
object CampaignPackCatalog {
    private val basePacks: Map<CampaignTrack, List<CampaignLevelPack>> = mapOf(
        CampaignTrack.HEXA_CLASSIC to listOf(
            CampaignLevelPack("hexa_vol1", 200, "Базовый набор (1–200)", "Base Pack (1–200)")
        ),
        CampaignTrack.BLOCK_BLAST_DIG to listOf(
            CampaignLevelPack("bb_dig_vol1", 200, "Базовый набор (1–200)", "Base Pack (1–200)")
        ),
        CampaignTrack.WATER_SORT_CLASSIC to listOf(
            CampaignLevelPack("ws_classic_vol1", 200, "Базовый набор (1–200)", "Base Pack (1–200)")
        ),
        CampaignTrack.WATER_SORT_MYSTERY to listOf(
            CampaignLevelPack("ws_mystery_vol1", 200, "Базовый набор (1–200)", "Base Pack (1–200)")
        ),
        CampaignTrack.ARROWS_CLASSIC to listOf(
            CampaignLevelPack("ar_classic_vol1", 200, "Базовый набор (1–200)", "Base Pack (1–200)")
        ),
        CampaignTrack.ARROWS_FROZEN to listOf(
            CampaignLevelPack("ar_frozen_vol1", 200, "Базовый набор (1–200)", "Base Pack (1–200)")
        ),
        CampaignTrack.MATCH3_ICE to listOf(
            CampaignLevelPack("m3_ice_vol1", 200, "Базовый набор (1–200)", "Base Pack (1–200)")
        )
    )

    private val dynamicPacks: MutableMap<CampaignTrack, MutableList<CampaignLevelPack>> = mutableMapOf()

    @Synchronized
    fun registerDynamicPack(track: CampaignTrack, pack: CampaignLevelPack) {
        if (pack.levelCount <= 0) return
        val list = dynamicPacks.getOrPut(track) { mutableListOf() }
        if (list.none { it.packId == pack.packId } && basePacks[track].orEmpty().none { it.packId == pack.packId }) {
            list.add(pack)
        }
    }

    @Synchronized
    fun clearDynamicPacks() {
        dynamicPacks.clear()
    }

    @Synchronized
    fun packsFor(track: CampaignTrack): List<CampaignLevelPack> =
        basePacks[track].orEmpty() + dynamicPacks[track].orEmpty()

    fun totalLevels(track: CampaignTrack): Int =
        packsFor(track).sumOf { it.levelCount }.coerceAtLeast(1)
}

/** Простой адаптер хранилища (Android SharedPreferences в проде, Map в юнит-тестах). */
interface CampaignKeyValueStore {
    fun getInt(key: String, defaultValue: Int): Int
    fun getBoolean(key: String, defaultValue: Boolean): Boolean
    fun getString(key: String, defaultValue: String): String
    fun writeBatch(
        ints: Map<String, Int> = emptyMap(),
        booleans: Map<String, Boolean> = emptyMap(),
        strings: Map<String, String> = emptyMap()
    )
}

class SharedPrefsCampaignStore(private val prefs: SharedPreferences) : CampaignKeyValueStore {
    override fun getInt(key: String, defaultValue: Int): Int = prefs.getInt(key, defaultValue)
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = prefs.getBoolean(key, defaultValue)
    override fun getString(key: String, defaultValue: String): String = prefs.getString(key, defaultValue) ?: defaultValue
    override fun writeBatch(
        ints: Map<String, Int>,
        booleans: Map<String, Boolean>,
        strings: Map<String, String>
    ) {
        val editor = prefs.edit()
        ints.forEach { (k, v) -> editor.putInt(k, v) }
        booleans.forEach { (k, v) -> editor.putBoolean(k, v) }
        strings.forEach { (k, v) -> editor.putString(k, v) }
        editor.apply()
    }
}

sealed interface CampaignDialogEvent {
    data class OfferSkip(
        val levelNumber: Int,
        val attempts: Int,
        val costStars: Int = SKIP_OFFER_COST_STARS
    ) : CampaignDialogEvent
    data class SkippedQueueUnlocked(
        val skippedLevels: List<Int>,
        val nextLevel: Int,
        val doubleStars: Boolean = true
    ) : CampaignDialogEvent
    data class NoMoreLevelsFox(
        val track: CampaignTrack,
        val skippedCount: Int
    ) : CampaignDialogEvent
    data class CampaignAllCleared(val totalLevels: Int) : CampaignDialogEvent
    data class NewLevelsAdded(
        val addedCount: Int,
        val fromLevel: Int,
        val toLevel: Int,
        val resumeLevel: Int
    ) : CampaignDialogEvent
}

data class CampaignSnapshot(
    val attemptLevel: Int = 1,
    val consecutiveFails: Int = 0,
    val skippedLevels: List<Int> = emptyList(),
    val inSkippedCleanup: Boolean = false,
    val allLevelsCompleted: Boolean = false,
    val lastSeenTotalLevels: Int = 0,
    val hasPlayed: Boolean = false
)

data class LevelAdvancePlan(
    val nextLevel: Int?,
    val event: CampaignDialogEvent?
)

/**
 * Конечный автомат прогрессии для всех 5 игр (7 уровневых режимов).
 * Сохраняет примитивные ключи в SharedPreferences игры -> автоматически попадает в DriveSave!
 */
class CampaignProgressStore(
    private val kv: CampaignKeyValueStore,
    val track: CampaignTrack
) {
    constructor(prefs: SharedPreferences, track: CampaignTrack) : this(SharedPrefsCampaignStore(prefs), track)

    private val pfx = track.prefPrefix
    private val kAttemptLevel = "${pfx}attempt_lvl"
    private val kFails = "${pfx}consec_fails"
    private val kSkipped = "${pfx}skipped_queue"
    private val kCleanup = "${pfx}in_cleanup"
    private val kAllDone = "${pfx}all_done"
    private val kSeenTotal = "${pfx}seen_total"
    private val kPlayed = "${pfx}has_played"

    fun totalLevels(): Int = CampaignPackCatalog.totalLevels(track)

    fun read(): CampaignSnapshot {
        val rawSkipped = kv.getString(kSkipped, "")
        val skipped = if (rawSkipped.isBlank()) {
            emptyList()
        } else {
            rawSkipped.split(",").mapNotNull { it.trim().toIntOrNull() }.filter { it >= 1 }.distinct()
        }
        return CampaignSnapshot(
            attemptLevel = kv.getInt(kAttemptLevel, 1).coerceAtLeast(1),
            consecutiveFails = kv.getInt(kFails, 0).coerceAtLeast(0),
            skippedLevels = skipped,
            inSkippedCleanup = kv.getBoolean(kCleanup, false),
            allLevelsCompleted = kv.getBoolean(kAllDone, false),
            lastSeenTotalLevels = kv.getInt(kSeenTotal, 0).coerceAtLeast(0),
            hasPlayed = kv.getBoolean(kPlayed, false)
        )
    }

    private fun write(s: CampaignSnapshot) {
        kv.writeBatch(
            ints = mapOf(
                kAttemptLevel to s.attemptLevel,
                kFails to s.consecutiveFails,
                kSeenTotal to s.lastSeenTotalLevels
            ),
            booleans = mapOf(
                kCleanup to s.inSkippedCleanup,
                kAllDone to s.allLevelsCompleted,
                kPlayed to s.hasPlayed
            ),
            strings = mapOf(
                kSkipped to s.skippedLevels.joinToString(",")
            )
        )
    }

    /**
     * Вызывается при открытии режима.
     * - Если в CampaignPackCatalog появились новые уровни -> возвращает NewLevelsAdded.
     * - Если все уровни уже пройдены и новых пока нет -> возвращает CampaignAllCleared.
     */
    fun onModeOpened(currentSavedLevel: Int): CampaignDialogEvent? {
        val catalogTotal = totalLevels()
        val s = read()

        if (s.lastSeenTotalLevels == 0) {
            write(s.copy(lastSeenTotalLevels = catalogTotal, hasPlayed = true))
            return null
        }

        if (!s.hasPlayed) {
            write(s.copy(hasPlayed = true, lastSeenTotalLevels = maxOf(s.lastSeenTotalLevels, catalogTotal)))
            return null
        }

        if (catalogTotal > s.lastSeenTotalLevels) {
            val prevTotal = s.lastSeenTotalLevels
            val added = catalogTotal - prevTotal
            val fromLvl = prevTotal + 1
            val resumeLevel = if (s.allLevelsCompleted) {
                fromLvl
            } else {
                currentSavedLevel.coerceIn(1, catalogTotal)
            }
            write(
                s.copy(
                    allLevelsCompleted = false,
                    inSkippedCleanup = if (s.allLevelsCompleted) false else s.inSkippedCleanup,
                    lastSeenTotalLevels = catalogTotal
                )
            )
            return CampaignDialogEvent.NewLevelsAdded(
                addedCount = added,
                fromLevel = fromLvl,
                toLevel = catalogTotal,
                resumeLevel = resumeLevel
            )
        }

        if (s.allLevelsCompleted) {
            return CampaignDialogEvent.CampaignAllCleared(totalLevels = catalogTotal)
        }
        return null
    }

    fun canSkipLevel(levelNumber: Int, s: CampaignSnapshot = read()): Boolean {
        val maxLvl = totalLevels()
        return if (!s.inSkippedCleanup) {
            levelNumber < maxLvl || s.skippedLevels.any { it != levelNumber }
        } else {
            s.skippedLevels.count { it != levelNumber } > 0
        }
    }

    fun recordFailedAttempt(levelNumber: Int): CampaignDialogEvent.OfferSkip? {
        val s = read()
        val nextFails = if (s.attemptLevel == levelNumber) s.consecutiveFails + 1 else 1
        val updated = s.copy(
            attemptLevel = levelNumber,
            consecutiveFails = nextFails,
            hasPlayed = true,
            lastSeenTotalLevels = if (s.lastSeenTotalLevels == 0) totalLevels() else s.lastSeenTotalLevels
        )
        write(updated)
        return if (nextFails >= SKIP_OFFER_ATTEMPT_THRESHOLD && canSkipLevel(levelNumber, updated)) {
            CampaignDialogEvent.OfferSkip(levelNumber = levelNumber, attempts = nextFails)
        } else {
            null
        }
    }

    fun declineSkipOffer(levelNumber: Int) {
        val s = read()
        write(s.copy(attemptLevel = levelNumber, consecutiveFails = 0))
    }

    fun acceptSkipLevel(levelNumber: Int): Pair<Int, CampaignDialogEvent.SkippedQueueUnlocked?> {
        val s = read()
        val maxLvl = totalLevels()
        val queueWithoutCurrent = s.skippedLevels.filterNot { it == levelNumber }
        val nextQueue = queueWithoutCurrent + levelNumber

        return if (!s.inSkippedCleanup) {
            if (levelNumber < maxLvl) {
                val nextLvl = levelNumber + 1
                write(
                    s.copy(
                        attemptLevel = nextLvl,
                        consecutiveFails = 0,
                        skippedLevels = nextQueue
                    )
                )
                nextLvl to null
            } else {
                val firstSkipped = nextQueue.first()
                write(
                    s.copy(
                        attemptLevel = firstSkipped,
                        consecutiveFails = 0,
                        skippedLevels = nextQueue,
                        inSkippedCleanup = true
                    )
                )
                firstSkipped to CampaignDialogEvent.SkippedQueueUnlocked(
                    skippedLevels = nextQueue,
                    nextLevel = firstSkipped
                )
            }
        } else {
            val nextSkipped = nextQueue.first()
            write(
                s.copy(
                    attemptLevel = nextSkipped,
                    consecutiveFails = 0,
                    skippedLevels = nextQueue
                )
            )
            nextSkipped to null
        }
    }

    fun onLevelCompleted(levelNumber: Int): LevelAdvancePlan {
        val s = read()
        val maxLvl = totalLevels()
        val remainingSkipped = s.skippedLevels.filterNot { it == levelNumber }
        val baseSeen = if (s.lastSeenTotalLevels == 0) maxLvl else s.lastSeenTotalLevels

        return if (!s.inSkippedCleanup) {
            if (levelNumber < maxLvl) {
                val nextLvl = levelNumber + 1
                write(
                    s.copy(
                        attemptLevel = nextLvl,
                        consecutiveFails = 0,
                        skippedLevels = remainingSkipped,
                        allLevelsCompleted = false,
                        lastSeenTotalLevels = baseSeen,
                        hasPlayed = true
                    )
                )
                LevelAdvancePlan(nextLevel = nextLvl, event = null)
            } else if (remainingSkipped.isNotEmpty()) {
                val firstSkipped = remainingSkipped.first()
                write(
                    s.copy(
                        attemptLevel = firstSkipped,
                        consecutiveFails = 0,
                        skippedLevels = remainingSkipped,
                        inSkippedCleanup = true,
                        allLevelsCompleted = false,
                        lastSeenTotalLevels = baseSeen,
                        hasPlayed = true
                    )
                )
                LevelAdvancePlan(
                    nextLevel = firstSkipped,
                    event = CampaignDialogEvent.SkippedQueueUnlocked(
                        skippedLevels = remainingSkipped,
                        nextLevel = firstSkipped
                    )
                )
            } else {
                write(
                    s.copy(
                        attemptLevel = maxLvl,
                        consecutiveFails = 0,
                        skippedLevels = emptyList(),
                        inSkippedCleanup = false,
                        allLevelsCompleted = true,
                        lastSeenTotalLevels = baseSeen,
                        hasPlayed = true
                    )
                )
                LevelAdvancePlan(
                    nextLevel = null,
                    event = CampaignDialogEvent.CampaignAllCleared(totalLevels = maxLvl)
                )
            }
        } else {
            if (remainingSkipped.isNotEmpty()) {
                val nextSkipped = remainingSkipped.first()
                write(
                    s.copy(
                        attemptLevel = nextSkipped,
                        consecutiveFails = 0,
                        skippedLevels = remainingSkipped,
                        inSkippedCleanup = true,
                        lastSeenTotalLevels = baseSeen,
                        hasPlayed = true
                    )
                )
                LevelAdvancePlan(nextLevel = nextSkipped, event = null)
            } else {
                write(
                    s.copy(
                        attemptLevel = maxLvl,
                        consecutiveFails = 0,
                        skippedLevels = emptyList(),
                        inSkippedCleanup = false,
                        allLevelsCompleted = true,
                        lastSeenTotalLevels = baseSeen,
                        hasPlayed = true
                    )
                )
                LevelAdvancePlan(
                    nextLevel = null,
                    event = CampaignDialogEvent.CampaignAllCleared(totalLevels = maxLvl)
                )
            }
        }
    }

    fun isLevelInSkippedQueue(levelNumber: Int, s: CampaignSnapshot = read()): Boolean =
        levelNumber in s.skippedLevels

    fun hasNewUpdateAvailable(currentTotalLevels: Int): Boolean {
        val lastKnown = kv.getInt("${pfx}last_known_total_levels", currentTotalLevels)
        return currentTotalLevels > lastKnown
    }

    fun acknowledgeUpdateContent(currentTotalLevels: Int) {
        kv.writeBatch(
            ints = mapOf("${pfx}last_known_total_levels" to currentTotalLevels)
        )
    }

    fun markContentExhaustedNotified(currentTotalLevels: Int) {
        kv.writeBatch(
            ints = mapOf("${pfx}last_known_total_levels" to currentTotalLevels),
            booleans = mapOf("${pfx}awaiting_update_push" to true)
        )
    }

    fun resetForReplayFromLevel1() {
        val s = read()
        write(
            s.copy(
                attemptLevel = 1,
                consecutiveFails = 0,
                inSkippedCleanup = false,
                allLevelsCompleted = false
            )
        )
    }
}

@Composable
private fun CampaignModalFrame(
    pose: MascotPose,
    title: String,
    subtitle: String,
    body: @Composable () -> Unit,
    confirmText: String,
    onConfirm: () -> Unit,
    dismissText: String? = null,
    onDismissAction: (() -> Unit)? = null
) {
    val palette = LocalAppPalette.current
    val cfg = LocalConfiguration.current
    val isShortH = cfg.screenHeightDp < 520
    val safePad = rememberSafeDialogPadding()
    val maxW = rememberDialogMaxWidth()
    val shape = palette.shape(28.dp)

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(safePad),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = maxW)
                    .fillMaxWidth()
                    .clip(shape)
                    .background(palette.surface)
                    .border(palette.frameBorderDp(2.2.dp), palette.border, shape)
                    .padding(horizontal = 18.dp, vertical = if (isShortH) 12.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(if (isShortH) 8.dp else 12.dp)
            ) {
                MascotDialogTitle(
                    pose = pose,
                    title = title,
                    subtitle = subtitle,
                    mascotSize = if (isShortH) 56.dp else 80.dp
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    body()
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UniformDialogButton(
                        text = confirmText,
                        tone = UniformDialogButtonTone.PRIMARY,
                        compactHeight = isShortH,
                        onClick = onConfirm
                    )
                    if (dismissText != null && onDismissAction != null) {
                        UniformDialogButton(
                            text = dismissText,
                            tone = UniformDialogButtonTone.NEUTRAL,
                            compactHeight = isShortH,
                            onClick = onDismissAction
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CampaignDialogHost(
    event: CampaignDialogEvent?,
    track: CampaignTrack,
    currentStars: Int = 0,
    dailyBonusAvailable: Boolean = false,
    dailyBonusReward: Int = 0,
    hasUpdateAvailable: Boolean = false,
    onClaimDailyBonus: () -> Unit = {},
    onAcceptSkip: () -> Unit,
    onDeclineSkip: () -> Unit,
    onStartSkippedCleanup: (Int) -> Unit,
    onSkipSkippedQueue: () -> Unit = {},
    onAcceptNewLevels: (Int) -> Unit,
    onReplayFromStart: () -> Unit,
    onBackToMenu: () -> Unit
) {
    if (event == null) return
    val palette = LocalAppPalette.current

    when (event) {
        is CampaignDialogEvent.OfferSkip -> {
            val needStars = event.costStars
            val hasEnough = currentStars >= needStars
            val missing = (needStars - currentStars).coerceAtLeast(0)
            val bodyText = if (hasEnough) {
                tr(
                    "После ${event.attempts} попыток можно отложить ${track.unitRu} №${event.levelNumber} в скрытую очередь за $needStars ⭐. Когда пройдёшь остальные уровни, мы вернёмся к нему за двойные звёзды.",
                    "After ${event.attempts} tries you can move ${track.unitEn} #${event.levelNumber} to the hidden queue for $needStars ⭐. Once you clear the rest, we’ll come back for double stars."
                )
            } else {
                val hintLine = if (dailyBonusAvailable) {
                    tr(
                        "Забери сегодняшний подарок (+$dailyBonusReward ⭐) прямо здесь или дофарми звёзды в других играх.",
                        "Claim today’s gift (+$dailyBonusReward ⭐) right here or earn stars in other games."
                    )
                } else {
                    tr(
                        "Загляни в другие игры сборника за звёздами или возвращайся завтра за ежедневным подарком.",
                        "Play other games in ChillBox to earn stars, or come back tomorrow for your daily gift."
                    )
                }
                tr(
                    "После ${event.attempts} попыток доступен пропуск за $needStars ⭐ (не хватает ещё $missing ⭐). $hintLine",
                    "Skipping costs $needStars ⭐ ($missing ⭐ short). $hintLine"
                )
            }
            val confirmLabel = when {
                hasEnough -> tr("Пропустить • $needStars ⭐", "Skip • $needStars ⭐")
                dailyBonusAvailable -> tr("Забрать подарок (+$dailyBonusReward ⭐)", "Claim gift (+$dailyBonusReward ⭐)")
                else -> tr("Ещё попытку", "Try again")
            }
            val confirmAction = when {
                hasEnough -> onAcceptSkip
                dailyBonusAvailable -> onClaimDailyBonus
                else -> onDeclineSkip
            }
            CampaignModalFrame(
                pose = if (hasEnough) MascotPose.HINT else MascotPose.TRY_AGAIN,
                title = tr("Вы очень старались!", "You tried so hard!"),
                subtitle = tr(
                    "Попыток подряд: ${event.attempts} • ${track.title}",
                    "${event.attempts} tries in a row • ${track.title}"
                ),
                body = {
                    Text(
                        text = bodyText,
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    )
                },
                confirmText = confirmLabel,
                onConfirm = confirmAction,
                dismissText = if (hasEnough || dailyBonusAvailable) tr("Ещё попытку", "Try again") else tr("В меню", "Menu"),
                onDismissAction = if (hasEnough || dailyBonusAvailable) onDeclineSkip else onBackToMenu
            )
        }

        is CampaignDialogEvent.SkippedQueueUnlocked -> {
            CampaignModalFrame(
                pose = MascotPose.NOTIFICATION,
                title = tr("Отложенные уровни • ×2 ⭐", "Skipped Queue • 2× ⭐"),
                subtitle = tr(
                    "Пропущенных уровней: ${event.skippedLevels.size} • Двойные звёзды",
                    "Skipped levels: ${event.skippedLevels.size} • Double stars"
                ),
                body = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = tr(
                                "Все остальные уровни позади! За прохождение отложенных уровней начисляются двойные звёзды (×2). Сыграем их или пропустим?",
                                "You cleared every other level! Skipped levels reward double stars (2×). Play them or skip?"
                            ),
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            lineHeight = 21.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            event.skippedLevels.take(18).forEach { lvl ->
                                Box(
                                    modifier = Modifier
                                        .clip(palette.shape(10.dp))
                                        .background(palette.accentBlueSoft)
                                        .border(1.dp, palette.accentBlue, palette.shape(10.dp))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "#$lvl",
                                        color = palette.textPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                            if (event.skippedLevels.size > 18) {
                                Text(
                                    text = "+${event.skippedLevels.size - 18}",
                                    color = palette.textSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                },
                confirmText = tr("Играть", "Play"),
                onConfirm = { onStartSkippedCleanup(event.nextLevel) },
                dismissText = tr("Пропустить", "Skip"),
                onDismissAction = onSkipSkippedQueue
            )
        }

        is CampaignDialogEvent.NoMoreLevelsFox -> {
            val bodyText = if (hasUpdateAvailable) {
                tr(
                    "Новое обновление уже вышло! Продолжим кампанию дальше по старому циклу.",
                    "A new update is already out! Let’s continue the campaign as usual."
                )
            } else {
                tr(
                    "Ой, неловко вышло… В этой игре уровней сейчас больше нет, но новые уже на подходе. Я обязательно сообщу тебе, когда они появятся — а пока можно поиграть в другие игры!",
                    "Oh, how awkward… There are no more levels in this game right now, but new ones are on the way. I’ll notify you as soon as they arrive — try the other games in the meantime!"
                )
            }
            CampaignModalFrame(
                pose = MascotPose.TRY_AGAIN,
                title = if (hasUpdateAvailable) tr("Новые уровни готовы!", "New levels ready!") else tr("Уровни на подходе…", "More levels coming…"),
                subtitle = track.title,
                body = {
                    Text(
                        text = bodyText,
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    )
                },
                confirmText = if (hasUpdateAvailable) tr("Продолжить →", "Continue →") else tr("В меню", "Menu"),
                onConfirm = if (hasUpdateAvailable) {
                    { onAcceptNewLevels(event.skippedCount) }
                } else {
                    onBackToMenu
                },
                dismissText = tr("Закрыть", "Close"),
                onDismissAction = onBackToMenu
            )
        }

        is CampaignDialogEvent.NewLevelsAdded -> {
            CampaignModalFrame(
                pose = MascotPose.REWARD,
                title = tr("Добавлены новые уровни!", "New levels added!"),
                subtitle = tr(
                    "+${event.addedCount} новых (${event.fromLevel}–${event.toLevel})",
                    "+${event.addedCount} new (${event.fromLevel}–${event.toLevel})"
                ),
                body = {
                    Text(
                        text = tr(
                            "Отличные новости для «${track.title}»: добавлено ${event.addedCount} новых уровней (с ${event.fromLevel} по ${event.toLevel}). Весь прогресс сохранён — можно играть дальше!",
                            "Great news for ${track.title}: ${event.addedCount} brand-new levels (#${event.fromLevel}–#${event.toLevel}) have arrived! Your progress is intact — ready to keep playing?"
                        ),
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    )
                },
                confirmText = tr("Играть дальше!", "Keep Playing!"),
                onConfirm = { onAcceptNewLevels(event.resumeLevel) }
            )
        }

        is CampaignDialogEvent.CampaignAllCleared -> {
            CampaignModalFrame(
                pose = MascotPose.WELL_DONE,
                title = tr("Все ${event.totalLevels} уровней пройдены!", "All ${event.totalLevels} levels cleared!"),
                subtitle = tr("Ни одного пропущенного! Браво!", "Not a single one skipped! Bravo!"),
                body = {
                    Text(
                        text = tr(
                            "Вы покорили каждый уровень в «${track.title}»! Как только выйдут новые уровни, я сразу сообщу, и можно будет играть дальше без потери прогресса.",
                            "You conquered every single level in ${track.title}! As soon as new level packs arrive, I’ll notify you right away so you can continue seamlessly."
                        ),
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    )
                },
                confirmText = tr("В меню", "Menu"),
                onConfirm = onBackToMenu,
                dismissText = tr("С 1-го уровня", "Replay #1"),
                onDismissAction = onReplayFromStart
            )
        }
    }
}
