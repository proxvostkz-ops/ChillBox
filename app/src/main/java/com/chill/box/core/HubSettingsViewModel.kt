package com.chill.box.core

import android.app.Application
import com.chill.box.city.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Calendar

class HubSettingsViewModel(app: Application) : AndroidViewModel(app) {

    private val settingsPrefs = app.getSharedPreferences("chillbox_settings", Context.MODE_PRIVATE)
    val soundEngine = ChillSoundEngine(app)
    val musicPlayer = ChillMusicPlayer(app)
    val duelManager = LocalDuelManager(app)
    val duelState: StateFlow<DuelState> = duelManager.state
    val musicInfo: StateFlow<MusicPlaybackInfo> = musicPlayer.info
    private var activeGameSaveHook: (() -> Unit)? = null

    fun registerSaveHook(hook: (() -> Unit)?) {
        activeGameSaveHook = hook
    }

    fun onAppForegrounded() {
        refreshDailyBonusAvailability()
        townStore.restore()
        musicPlayer.setEnabled(_settings.value.isMusicEnabled)
        musicPlayer.onForegrounded()
        duelManager.onAppForegrounded()
    }

    fun onAppBackgrounded() {
        activeGameSaveHook?.invoke()
        soundEngine.stopAll()
        musicPlayer.onBackgrounded()
        duelManager.onAppBackgrounded()
        if (townStore.access.unlocked) DriveSave.auto(getApplication())
    }

    private val defaultTabletMode: Boolean =
        app.resources.configuration.smallestScreenWidthDp >= 500

    private val _settings = MutableStateFlow(
        HubSettingsState(
            isSoundEnabled = settingsPrefs.getBoolean("sound_enabled", true),
            isMusicEnabled = settingsPrefs.getBoolean("music_enabled", true),
            isHapticEnabled = settingsPrefs.getBoolean("haptic_enabled", true),
            powerProfile = PowerProfile.load(settingsPrefs.getString("power_profile", null),
                settingsPrefs.getBoolean("high_refresh_enabled", true)),
            isTabletModeEnabled = settingsPrefs.getBoolean("tablet_mode_enabled", defaultTabletMode),
            visualStyle = runCatching {
                VisualStyle.valueOf(
                    settingsPrefs.getString("visual_style", VisualStyle.CARTOON.name)
                        ?: VisualStyle.CARTOON.name
                )
            }.getOrDefault(VisualStyle.CARTOON),
            areEffectsEnabled = settingsPrefs.getBoolean("effects_enabled", true),
            theme = runCatching {
                GameTheme.valueOf(
                    settingsPrefs.getString("game_theme", GameTheme.PASTEL.name)
                        ?: GameTheme.PASTEL.name
                )
            }.getOrDefault(GameTheme.PASTEL),
            language = runCatching {
                AppLanguage.valueOf(
                    settingsPrefs.getString("app_language", AppLanguage.RU.name)
                        ?: AppLanguage.RU.name
                )
            }.getOrDefault(AppLanguage.RU),
            isGoogleRegistered = settingsPrefs.getBoolean("google_registered", false) || DriveSave.linked(app),
            playerName = if (settingsPrefs.getBoolean("google_registered", false) || DriveSave.linked(app)) {
                (settingsPrefs.getString("player_name", "") ?: "")
                    .let { ProfanityFilter.sanitizeName(it, 16) }
                    .takeIf { it.length >= 2 && !ProfanityFilter.containsProfanity(it) }
                    .orEmpty()
            } else {
                ""
            },
            isMascotWidgetVisible = settingsPrefs.getBoolean("mascot_widget_visible", true),
            mascotWidgetX = settingsPrefs.getFloat("mascot_widget_x", 0.96f).coerceIn(0f, 1f),
            mascotWidgetY = settingsPrefs.getFloat("mascot_widget_y", 0.90f).coerceIn(0f, 1f)
        )
    )

    init {
        ChillLocale.current = _settings.value.language
    }
    val settings: StateFlow<HubSettingsState> = _settings.asStateFlow()

    private val _stars = MutableStateFlow(settingsPrefs.getInt("chillbox_stars", 500).coerceAtLeast(0))
    val stars: StateFlow<Int> = _stars.asStateFlow()

    private fun currentLocalDayKey(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }

    private fun computeNextDailyStreak(): Int {
        val today = currentLocalDayKey()
        val lastDay = settingsPrefs.getInt("daily_bonus_last_day", -1)
        val savedStreak = settingsPrefs.getInt("daily_bonus_streak", 0).coerceAtLeast(0)
        if (lastDay == today) return savedStreak.coerceAtLeast(1)
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterday = cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
        return if (lastDay == yesterday) savedStreak + 1 else 1
    }

    private val _dailyBonusAvailable = MutableStateFlow(
        settingsPrefs.getInt("daily_bonus_last_day", -1) != currentLocalDayKey()
    )
    val dailyBonusAvailable: StateFlow<Boolean> = _dailyBonusAvailable.asStateFlow()

    fun refreshDailyBonusAvailability(): Boolean {
        val available = settingsPrefs.getInt("daily_bonus_last_day", -1) != currentLocalDayKey()
        _dailyBonusAvailable.value = available
        return available
    }

    fun currentDailyStreakDay(): Int = computeNextDailyStreak()

    fun dailyBonusRewardStars(): Int {
        val step = ((computeNextDailyStreak() - 1) % 5)
        return StarEconomy.dailyGift(step + 1)
    }

    fun prefsReadOnlyUpdateCheck(currentTotalLevels: Int): Boolean {
        val lastKnown = settingsPrefs.getInt("hexa_classic_last_known_total_levels", currentTotalLevels)
        return currentTotalLevels > lastKnown
    }

    fun claimDailyBonus(): Int {
        val today = currentLocalDayKey()
        if (settingsPrefs.getInt("daily_bonus_last_day", -1) == today) {
            _dailyBonusAvailable.value = false
            return 0
        }
        val nextStreak = computeNextDailyStreak()
        val reward = StarEconomy.dailyGift(nextStreak)
        settingsPrefs.edit()
            .putInt("daily_bonus_last_day", today)
            .putInt("daily_bonus_streak", nextStreak)
            .apply()
        addStars(reward)
        playVictoryChime()
        _dailyBonusAvailable.value = false
        return reward
    }

    private val storeRef = lazy { Store(getApplication()) }
    val townStore: TownStore get() = storeRef.value
    fun visitTown() {
        settingsPrefs.edit().putBoolean("town_visited",true).apply()
        townStore.restore()
    }
    private val _townName = MutableStateFlow(
        settingsPrefs.getString("town_name", "ChillTown")
            ?.let { ProfanityFilter.sanitizeName(it, 24) }
            ?.takeIf { it.length >= 2 && !ProfanityFilter.containsProfanity(it) }
            ?: "ChillTown"
    )
    val townName: StateFlow<String> = _townName.asStateFlow()

    fun setTownName(raw: String): ProfanityFilter.NameValidationError {
        val err = ProfanityFilter.validateCityName(raw)
        if (err != ProfanityFilter.NameValidationError.NONE) return err
        val clean = ProfanityFilter.sanitizeName(raw, 24)
        settingsPrefs.edit().putString("town_name", clean).apply()
        _townName.value = clean
        DriveSave.townChanged(getApplication())
        return ProfanityFilter.NameValidationError.NONE
    }

    fun readTown(): Town {
        val raw = settingsPrefs.getString("town_v1",null)
        return if (raw == null) Town() else TownCode.load(raw)
    }
    suspend fun commitTown(before: Town, next: Trade): Boolean {
        if (!townStore.access.unlocked) return false
        return withContext(Dispatchers.IO) {
            synchronized(this@HubSettingsViewModel) {
                val raw = settingsPrefs.getString("town_v1",null)
                if (raw != null && raw != TownCode.save(before)) return@synchronized false
                val bank = _stars.value - next.spend
                if (bank !in 0..999999 || !townStore.access.unlocked) return@synchronized false
                val oldBank = _stars.value
                val saved = settingsPrefs.edit().putString("town_v1",TownCode.save(next.town))
                    .putInt("chillbox_stars",bank).commit()
                if (saved) { _stars.value = bank; DriveSave.townChanged(getApplication()) }
                else settingsPrefs.edit().putString("town_v1",raw).putInt("chillbox_stars",oldBank).commit()
                saved
            }
        }
    }

    @Synchronized fun addStars(amount: Int) {
        if (amount <= 0) return
        val next = (_stars.value + amount).coerceAtMost(999_999)
        settingsPrefs.edit().putInt("chillbox_stars", next).apply()
        _stars.value = next
    }

    @Synchronized fun claimPremiumWelcomeStars(): Boolean {
        if (settingsPrefs.getBoolean("premium_welcome_stars_claimed", false)) return false
        settingsPrefs.edit().putBoolean("premium_welcome_stars_claimed", true).apply()
        addStars(StarEconomy.PREMIUM_GIFT)
        playVictoryChime()
        return true
    }

    @Synchronized fun trySpendStars(cost: Int): Boolean {
        if (cost <= 0) return true
        if (_stars.value < cost) return false
        val next = (_stars.value - cost).coerceAtLeast(0)
        settingsPrefs.edit().putInt("chillbox_stars", next).apply()
        _stars.value = next
        return true
    }

    private val _summary = MutableStateFlow(readProgressSummary())
    val summary: StateFlow<HubProgressSummary> = _summary.asStateFlow()

    fun refreshSummary() {
        _summary.value = readProgressSummary()
    }

    private fun readProgressSummary(): HubProgressSummary {
        val app = getApplication<Application>()
        val hexaPrefs = app.getSharedPreferences("chill_hex_prefs_v3", Context.MODE_PRIVATE)
        val bbPrefs = app.getSharedPreferences("chillbox_blockblast", Context.MODE_PRIVATE)
        val wsPrefs = app.getSharedPreferences("chillbox_watersort", Context.MODE_PRIVATE)
        val tetrisPrefs = app.getSharedPreferences("chillbox_tetris", Context.MODE_PRIVATE)
        val arPrefs = app.getSharedPreferences("chillbox_arrows", Context.MODE_PRIVATE)
        val g2048Prefs = app.getSharedPreferences("chillbox_2048", Context.MODE_PRIVATE)
        val match3Prefs = app.getSharedPreferences("chillbox_match3", Context.MODE_PRIVATE)
        val linesPrefs = app.getSharedPreferences("chillbox_lines98", Context.MODE_PRIVATE)

        return HubProgressSummary(
            hexaLevel = hexaPrefs.getInt("classic_max_unlocked", 1).coerceAtLeast(1),
            hexaInfinityBest = hexaPrefs.getInt("infinity_best_score", 0),
            blockBlastBest = bbPrefs.getInt("best_score", 0),
            waterSortLevel = wsPrefs.getInt("level_number", 1).coerceAtLeast(1),
            tetrisBest = tetrisPrefs.getInt("best_score", 0),
            arrowsLevel = arPrefs.getInt("level_number", 1).coerceAtLeast(1),
            game2048Best = g2048Prefs.getInt("best_score", 0),
            match3Best = match3Prefs.getInt("best_score", 0),
            lines98Best = linesPrefs.getInt("best_score", 0)
        )
    }

    // --- ONBOARDING, FIRST-LAUNCH MODE CONFIRMATION & VERSION WHAT'S NEW ---

    private fun hasExistingUserProgress(): Boolean {
        if (settingsPrefs.contains("game_theme") || settingsPrefs.contains("visual_style") || settingsPrefs.contains("chillbox_stars")) {
            return true
        }
        val s = _summary.value
        return s.hexaLevel > 1 || s.hexaInfinityBest > 0 || s.blockBlastBest > 0 ||
            s.waterSortLevel > 1 || s.tetrisBest > 0 || s.arrowsLevel > 1 ||
            s.game2048Best > 0 || s.match3Best > 0 || s.lines98Best > 0
    }

    fun isFirstLaunchOnboardingNeeded(): Boolean =
        !settingsPrefs.getBoolean("onboarding_completed", false) && !hasExistingUserProgress()

    fun isWhatsNewNeeded(): Boolean {
        if (isFirstLaunchOnboardingNeeded()) return false
        val lastSeen = settingsPrefs.getInt("last_seen_version_code", 0)
        return lastSeen < ChillVersionInfo.CURRENT_VERSION_CODE
    }

    fun markOnboardingCompleted() {
        settingsPrefs.edit()
            .putBoolean("onboarding_completed", true)
            .putInt("last_seen_version_code", ChillVersionInfo.CURRENT_VERSION_CODE)
            .apply()
    }

    fun markWhatsNewSeen() {
        settingsPrefs.edit()
            .putBoolean("onboarding_completed", true)
            .putInt("last_seen_version_code", ChillVersionInfo.CURRENT_VERSION_CODE)
            .apply()
    }

    // --- PER-GAME TUTORIAL PERSISTENCE ---

    fun shouldShowTutorial(game: HubGame): Boolean =
        !settingsPrefs.getBoolean("tutorial_hidden_${game.name}", false)

    fun setTutorialHidden(game: HubGame, hidden: Boolean) {
        settingsPrefs.edit().putBoolean("tutorial_hidden_${game.name}", hidden).apply()
    }

    // --- SHARED SETTINGS ---

    fun setSoundEnabled(enabled: Boolean) {
        settingsPrefs.edit().putBoolean("sound_enabled", enabled).apply()
        _settings.update { it.copy(isSoundEnabled = enabled) }
        if (enabled) soundEngine.warmUp(false) else soundEngine.stopAll()
    }

    fun setMusicEnabled(enabled: Boolean) {
        settingsPrefs.edit().putBoolean("music_enabled", enabled).apply()
        _settings.update { it.copy(isMusicEnabled = enabled) }
        musicPlayer.setEnabled(enabled)
    }

    fun nextMusicTrack() {
        musicPlayer.skipToNext()
    }

    fun setInGameplay(inGameplay: Boolean) {
        if (_settings.value.isSoundEnabled) soundEngine.warmUp(inGameplay)
        musicPlayer.setInGameplay(inGameplay)
    }

    fun setMenuScreenOpen(open: Boolean) {
        musicPlayer.setMenuScreenOpen(open)
    }


    fun setHapticEnabled(enabled: Boolean) {
        settingsPrefs.edit().putBoolean("haptic_enabled", enabled).apply()
        _settings.update { it.copy(isHapticEnabled = enabled) }
    }

    fun setPowerProfile(profile: PowerProfile) {
        settingsPrefs.edit().putString("power_profile", profile.name)
            .putBoolean("high_refresh_enabled", profile != PowerProfile.ECO).apply()
        _settings.update { it.copy(powerProfile = profile) }
    }

    fun setTabletModeEnabled(enabled: Boolean) {
        settingsPrefs.edit().putBoolean("tablet_mode_enabled", enabled).apply()
        _settings.update { it.copy(isTabletModeEnabled = enabled) }
    }

    fun setVisualStyle(style: VisualStyle) {
        settingsPrefs.edit().putString("visual_style", style.name).apply()
        _settings.update { it.copy(visualStyle = style) }
    }

    fun setEffectsEnabled(enabled: Boolean) {
        settingsPrefs.edit().putBoolean("effects_enabled", enabled).apply()
        _settings.update { it.copy(areEffectsEnabled = enabled) }
    }

    fun setTheme(theme: GameTheme) {
        settingsPrefs.edit().putString("game_theme", theme.name).apply()
        _settings.update { it.copy(theme = theme) }
    }

    fun setLanguage(language: AppLanguage) {
        ChillLocale.current = language
        settingsPrefs.edit().putString("app_language", language.name).apply()
        _settings.update { it.copy(language = language) }
    }

    fun markGoogleRegistered() {
        settingsPrefs.edit().putBoolean("google_registered", true).apply()
        _settings.update { it.copy(isGoogleRegistered = true) }
    }

    fun saveRegisteredPlayerName(raw: String): ProfanityFilter.NameValidationError {
        if (!_settings.value.isGoogleRegistered) return ProfanityFilter.NameValidationError.INVALID_CHARS
        val err = ProfanityFilter.validatePlayerName(raw)
        if (err != ProfanityFilter.NameValidationError.NONE) return err
        val clean = ProfanityFilter.sanitizeName(raw, 16)
        settingsPrefs.edit()
            .putBoolean("google_registered", true)
            .putString("player_name", clean)
            .apply()
        _settings.update { it.copy(isGoogleRegistered = true, playerName = clean) }
        DriveSave.townChanged(getApplication())
        return ProfanityFilter.NameValidationError.NONE
    }

    fun setPlayerName(name: String) {
        saveRegisteredPlayerName(name)
    }

    internal val foxPraise = FoxPraise()

    internal fun loadGameFox(slot: String, fallback: FoxAnchor) = FoxAnchor(
        settingsPrefs.getFloat(slot + "_x", fallback.x).coerceIn(0f, 1f),
        settingsPrefs.getFloat(slot + "_y", fallback.y).coerceIn(0f, 1f)
    )

    internal fun saveGameFox(slot: String, position: FoxAnchor) {
        settingsPrefs.edit()
            .putFloat(slot + "_x", position.x)
            .putFloat(slot + "_y", position.y)
            .apply()
    }

    fun setMascotWidgetVisible(visible: Boolean) {
        settingsPrefs.edit().putBoolean("mascot_widget_visible", visible).apply()
        _settings.update { it.copy(isMascotWidgetVisible = visible) }
    }

    fun setMascotWidgetPosition(xFrac: Float, yFrac: Float) {
        val cx = xFrac.coerceIn(0f, 1f)
        val cy = yFrac.coerceIn(0f, 1f)
        settingsPrefs.edit()
            .putFloat("mascot_widget_x", cx)
            .putFloat("mascot_widget_y", cy)
            .apply()
        _settings.update { it.copy(mascotWidgetX = cx, mascotWidgetY = cy) }
    }

    fun playTileTick(stepIndex: Int) {
        val st = _settings.value
        soundEngine.playTileTick(stepIndex, st.isSoundEnabled, st.isHapticEnabled)
    }

    fun playPlaceThud() {
        val st = _settings.value
        soundEngine.playPlaceThud(st.isSoundEnabled, st.isHapticEnabled)
    }

    fun playClearPop() {
        val st = _settings.value
        soundEngine.playClearPop(st.isSoundEnabled, st.isHapticEnabled)
    }

    fun playBlockedBump() {
        val st = _settings.value
        soundEngine.playBlockedBump(st.isSoundEnabled, st.isHapticEnabled)
    }

    fun playButtonClick() {
        val st = _settings.value
        soundEngine.playButtonClick(st.isSoundEnabled, st.isHapticEnabled)
    }

    fun playVictoryChime() {
        val st = _settings.value
        soundEngine.playVictoryChime(st.isSoundEnabled, st.isHapticEnabled)
    }

    fun playRotateTick() {
        val st = _settings.value
        soundEngine.playRotateTick(st.isSoundEnabled, st.isHapticEnabled)
    }

    fun playWaterPour() {
        val st = _settings.value
        soundEngine.playWaterPour(st.isSoundEnabled, st.isHapticEnabled)
    }

    fun playUndoWhoosh() {
        val st = _settings.value
        soundEngine.playUndoWhoosh(st.isSoundEnabled, st.isHapticEnabled)
    }

    fun playDeadlock() {
        val st = _settings.value
        soundEngine.playDeadlock(st.isSoundEnabled, st.isHapticEnabled)
    }

    override fun onCleared() {
        if (storeRef.isInitialized()) storeRef.value.close()
        super.onCleared()
        soundEngine.release()
        musicPlayer.release()
        duelManager.release()
    }
}
