package com.chill.box.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Marks menu / lobby screens (Mode Menu, Duel Lobby) as outside active gameplay,
 * so music only transitions when actually entering or exiting a game.
 */
val LocalMenuAmbientHook = staticCompositionLocalOf<(Boolean) -> Unit> { {} }

private enum class ActiveMusicChannel {
    NONE,
    MENU_AMBIENT,
    GAMEPLAY
}

data class MusicPlaybackInfo(
    val gameTrackCount: Int = 0,
    val hasMenuAmbient: Boolean = false,
    val currentTrackNumber: Int = 0,
    val isAmbientActive: Boolean = false,
    val isPlaying: Boolean = false
) {
    val hasTracks: Boolean get() = gameTrackCount > 0 || hasMenuAmbient
    val canSkipTrack: Boolean get() = gameTrackCount > 0
    val shortLabel: String?
        get() = when {
            !hasTracks -> null
            isAmbientActive && gameTrackCount > 0 -> t("Эмбиент • Трек", "Ambient • Skip")
            isAmbientActive -> null
            currentTrackNumber > 0 -> t("Трек $currentTrackNumber/$gameTrackCount", "Track $currentTrackNumber/$gameTrackCount")
            else -> t("Треки ($gameTrackCount)", "Tracks ($gameTrackCount)")
        }
}

/**
 * Lightweight, 100% offline background soundtrack player for ChillBox.
 *
 * Track-switching rules:
 * - Switching windows, opening/closing Settings, Rules, Pause, Tour, or Mode Menus
 *   NEVER interrupts or switches the currently playing track.
 * - Music ONLY switches automatically when:
 *     1. Entering active gameplay (false -> true): smoothly transitions to the next
 *        gameplay track (`bgm_01.ogg` .. `bgm_08.ogg`).
 *     2. Exiting active gameplay (true -> false): smoothly transitions to the menu
 *        ambient (`bgm_09.ogg`) — or to the next track if `bgm_09.ogg` is not bundled.
 *     3. Current gameplay track finishes naturally: automatically starts the next
 *        track in a shuffled non-repeating rotation.
 * - Full Android AudioFocus handling (pause on call/external music, duck on navigation).
 */
class ChillMusicPlayer(context: Context) {

    companion object {
        private const val MUSIC_DIR = "music"
        private const val MENU_AMBIENT_BASE_NAME = "bgm_09"
        private const val GAME_TARGET_VOLUME = 0.28f
        private const val AMBIENT_TARGET_VOLUME = 0.24f
        private const val DUCK_VOLUME = 0.07f
        private val SUPPORTED_EXTS = setOf("ogg", "m4a", "mp3", "wav")
    }

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val audioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private val menuAmbientPath: String?
    private val gameTrackPaths: List<String>

    init {
        val (ambient, gameTracks) = discoverTracks()
        menuAmbientPath = ambient
        gameTrackPaths = gameTracks
    }

    private val playOrder: MutableList<Int> = mutableListOf()
    private var orderCursor: Int = -1
    private var currentGameTrackIdx: Int = -1
    private var savedAmbientPositionMs: Int = 0

    // Only a prepared player is exposed to pause/volume/currentPosition calls.
    private var player: MediaPlayer? = null
    private var preparing: MediaPlayer? = null
    private var idleRelease: Job? = null
    private data class Bookmark(val channel: ActiveMusicChannel, val position: Int, val inGame: Boolean)
    private var bookmark: Bookmark? = null
    private var activeChannel: ActiveMusicChannel = ActiveMusicChannel.NONE
    private var fadeJob: Job? = null
    private var switchJob: Job? = null
    private var contextSyncJob: Job? = null
    private var currentVolume: Float = 0f

    private var musicEnabled: Boolean = true
    private var isForeground: Boolean = false
    private var isGameHostActive: Boolean = false
    private var menuScreenCount: Int = 0
    private var lastEffectiveInGame: Boolean? = null

    private var isDucked: Boolean = false
    private var hasAudioFocus: Boolean = false
    private var resumeOnFocusGain: Boolean = false
    private var isReleased: Boolean = false

    private val _info = MutableStateFlow(
        MusicPlaybackInfo(
            gameTrackCount = gameTrackPaths.size,
            hasMenuAmbient = menuAmbientPath != null
        )
    )
    val info: StateFlow<MusicPlaybackInfo> = _info.asStateFlow()

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        scope.launch {
            if (isReleased) return@launch
            when (change) {
                AudioManager.AUDIOFOCUS_GAIN -> {
                    hasAudioFocus = true
                    isDucked = false
                    if (musicEnabled && isForeground) {
                        val mp = player
                        if (mp != null && resumeOnFocusGain) {
                            resumeOnFocusGain = false
                            runCatching {
                                if (!mp.isPlaying) mp.start()
                            }
                            fadeVolumeTo(targetVolumeFor(activeChannel), 320L)
                            publishInfo(isPlaying = true)
                        } else if (mp != null && mp.isPlaying) {
                            fadeVolumeTo(targetVolumeFor(activeChannel), 260L)
                        }
                    }
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    isDucked = true
                    if (player?.isPlaying == true) {
                        fadeVolumeTo(DUCK_VOLUME, 180L)
                    }
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    if (preparing != null) {
                        resumeOnFocusGain = true
                        hasAudioFocus = false
                    } else if (player?.isPlaying == true) {
                        resumeOnFocusGain = true
                        pauseInternal(abandonFocus = false)
                    }
                }
                AudioManager.AUDIOFOCUS_LOSS -> {
                    hasAudioFocus = false
                    cancelPreparation()
                    resumeOnFocusGain = false
                    pauseInternal(abandonFocus = true)
                }
            }
        }
    }

    private val focusRequest: AudioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(audioAttributes)
        .setAcceptsDelayedFocusGain(false)
        .setWillPauseWhenDucked(false)
        .setOnAudioFocusChangeListener(focusChangeListener)
        .build()

    private fun discoverTracks(): Pair<String?, List<String>> {
        val rawList = runCatching { appContext.assets.list(MUSIC_DIR) }.getOrNull() ?: return null to emptyList()
        var ambient: String? = null
        val gameTracks = mutableListOf<String>()
        val sorted = rawList
            .filter { name ->
                val ext = name.substringAfterLast('.', "").lowercase()
                ext in SUPPORTED_EXTS
            }
            .sortedWith(compareBy { it.lowercase() })

        for (name in sorted) {
            val baseName = name.substringBeforeLast('.').lowercase()
            val fullPath = "$MUSIC_DIR/$name"
            if (baseName == MENU_AMBIENT_BASE_NAME && ambient == null) {
                ambient = fullPath
            } else {
                gameTracks.add(fullPath)
            }
        }
        return ambient to gameTracks
    }

    private fun isEffectivelyInGame(): Boolean = isGameHostActive && menuScreenCount == 0

    private fun targetVolumeFor(channel: ActiveMusicChannel): Float {
        if (isDucked) return DUCK_VOLUME
        return when (channel) {
            ActiveMusicChannel.MENU_AMBIENT -> AMBIENT_TARGET_VOLUME
            ActiveMusicChannel.GAMEPLAY -> GAME_TARGET_VOLUME
            ActiveMusicChannel.NONE -> 0f
        }
    }

    fun setInGameplay(inGameplay: Boolean) {
        scope.launch {
            if (isReleased) return@launch
            if (isGameHostActive == inGameplay) return@launch
            isGameHostActive = inGameplay
            scheduleContextSync()
        }
    }

    fun setMenuScreenOpen(open: Boolean) {
        scope.launch {
            if (isReleased) return@launch
            menuScreenCount = (menuScreenCount + if (open) 1 else -1).coerceAtLeast(0)
            scheduleContextSync()
        }
    }

    fun setEnabled(enabled: Boolean) {
        scope.launch {
            if (isReleased) return@launch
            if (musicEnabled == enabled) return@launch
            musicEnabled = enabled
            if (!enabled) {
                resumeOnFocusGain = false
                switchJob?.cancel()
                contextSyncJob?.cancel()
                cancelPreparation()
                fadeOutAndPause(abandonFocus = true)
                releaseAfterIdle()
            } else if (isForeground && (menuAmbientPath != null || gameTrackPaths.isNotEmpty())) {
                resumeOrEnsurePlaying()
            }
        }
    }

    fun onForegrounded() {
        scope.launch {
            if (isReleased) return@launch
            if (isForeground) return@launch
            isForeground = true
            if (musicEnabled && (menuAmbientPath != null || gameTrackPaths.isNotEmpty())) {
                resumeOrEnsurePlaying()
            }
        }
    }

    fun onBackgrounded() {
        scope.launch {
            if (isReleased) return@launch
            isForeground = false
            resumeOnFocusGain = false
            switchJob?.cancel()
            contextSyncJob?.cancel()
            saveAmbientPositionIfActive()
            cancelPreparation()
            pauseInternal(abandonFocus = true)
            releaseAfterIdle()
        }
    }

    fun skipToNext() {
        scope.launch {
            if (isReleased || gameTrackPaths.isEmpty()) return@launch
            if (!musicEnabled || !isForeground) {
                currentGameTrackIdx = advanceGameCursor()
                publishInfo(isPlaying = false)
                return@launch
            }
            switchJob?.cancel()
            contextSyncJob?.cancel()
            saveAmbientPositionIfActive()
            playGameTrack(trackIdx = advanceGameCursor(), fadeInMs = 340L)
        }
    }

    private fun scheduleContextSync() {
        contextSyncJob?.cancel()
        contextSyncJob = scope.launch {
            // 90ms debounce coalesces simultaneous Hub <-> ModeMenu transitions without spurious switches
            delay(90L)
            handleGameBoundaryTransition()
        }
    }

    /**
     * Called ONLY when foregrounded or when effective in-game status settles.
     * Switches track ONLY on real game entry (false -> true) or game exit (true -> false).
     * Never interrupts a playing track for Settings, dialogs, or menu navigation!
     */
    private fun handleGameBoundaryTransition() {
        if (isReleased || !musicEnabled || !isForeground) return
        if (menuAmbientPath == null && gameTrackPaths.isEmpty()) return

        val nowInGame = isEffectivelyInGame()
        val prevInGame = lastEffectiveInGame

        // No game entry/exit occurred -> do NOT switch or interrupt the playing track!
        if (prevInGame != null && prevInGame == nowInGame) {
            if (player == null && preparing == null) {
                startInitialPlayback(nowInGame)
            }
            return
        }

        lastEffectiveInGame = nowInGame
        if (prevInGame == null) {
            startInitialPlayback(nowInGame)
            return
        }

        // Genuine game entry (false -> true) or game exit (true -> false)!
        if (nowInGame) {
            // Entered a game -> smoothly switch to the next gameplay track
            if (gameTrackPaths.isNotEmpty()) {
                transitionTo {
                    saveAmbientPositionIfActive()
                    playGameTrack(trackIdx = advanceGameCursor(), fadeInMs = 380L)
                }
            }
        } else {
            // Exited a game -> smoothly switch back to menu ambient (or next track if no ambient)
            if (menuAmbientPath != null) {
                if (activeChannel != ActiveMusicChannel.MENU_AMBIENT || player == null) {
                    transitionTo {
                        playMenuAmbient(seekMs = savedAmbientPositionMs, fadeInMs = 400L)
                    }
                }
            } else if (gameTrackPaths.size > 1) {
                transitionTo {
                    playGameTrack(trackIdx = advanceGameCursor(), fadeInMs = 380L)
                }
            }
        }
    }

    private fun startInitialPlayback(inGame: Boolean) {
        if (inGame) {
            if (gameTrackPaths.isNotEmpty()) {
                playGameTrack(trackIdx = advanceGameCursor(), fadeInMs = 420L)
            } else {
                playMenuAmbient(seekMs = savedAmbientPositionMs, fadeInMs = 420L)
            }
        } else {
            if (menuAmbientPath != null) {
                playMenuAmbient(seekMs = savedAmbientPositionMs, fadeInMs = 420L)
            } else {
                playGameTrack(trackIdx = advanceGameCursor(), fadeInMs = 420L)
            }
        }
    }

    private fun resumeOrEnsurePlaying() {
        if (isReleased || !musicEnabled || !isForeground) return
        idleRelease?.cancel()
        if (preparing != null) return
        val saved = bookmark
        val existing = player
        if (lastEffectiveInGame != null && lastEffectiveInGame != isEffectivelyInGame()) {
            lastEffectiveInGame = isEffectivelyInGame()
            startInitialPlayback(isEffectivelyInGame())
            return
        }
        if (existing == null && saved != null && saved.inGame == isEffectivelyInGame()) {
            lastEffectiveInGame = saved.inGame
            if (saved.channel == ActiveMusicChannel.MENU_AMBIENT) {
                playMenuAmbient(saved.position, 360L)
            } else {
                playGameTrack(currentGameTrackIdx, 360L, saved.position)
            }
            return
        }
        if (existing != null) {
            if (existing.isPlaying) {
                fadeVolumeTo(targetVolumeFor(activeChannel), 220L)
                publishInfo(isPlaying = true)
                return
            }
            if (!requestAudioFocus()) return
            runCatching {
                setPlayerVolume(0f)
                existing.start()
                fadeVolumeTo(targetVolumeFor(activeChannel), 360L)
                publishInfo(isPlaying = true)
            }.onFailure {
                releasePlayerOnly()
                lastEffectiveInGame = isEffectivelyInGame()
                startInitialPlayback(isEffectivelyInGame())
            }
        } else {
            lastEffectiveInGame = isEffectivelyInGame()
            startInitialPlayback(isEffectivelyInGame())
        }
    }

    private fun transitionTo(action: () -> Unit) {
        switchJob?.cancel()
        val existing = player
        val hasPlaying = existing != null && runCatching { existing.isPlaying }.getOrDefault(false)
        if (!hasPlaying) {
            action()
            return
        }
        switchJob = scope.launch {
            fadeJob?.cancel()
            val startVol = currentVolume
            val steps = 10
            for (i in 1..steps) {
                setPlayerVolume(startVol * (1f - i / steps.toFloat()))
                delay(24L)
            }
            action()
        }
    }

    private fun saveAmbientPositionIfActive() {
        val mp = player ?: return
        if (activeChannel == ActiveMusicChannel.MENU_AMBIENT) {
            savedAmbientPositionMs = runCatching { mp.currentPosition.coerceAtLeast(0) }.getOrDefault(0)
        }
    }

    private fun advanceGameCursor(): Int {
        if (gameTrackPaths.isEmpty()) return -1
        if (playOrder.isEmpty() || orderCursor + 1 >= playOrder.size) {
            val prevTrack = if (orderCursor in playOrder.indices) playOrder[orderCursor] else currentGameTrackIdx
            playOrder.clear()
            playOrder.addAll(gameTrackPaths.indices.shuffled())
            if (playOrder.size > 1 && playOrder.first() == prevTrack) {
                val swapped = playOrder.removeAt(0)
                playOrder.add(swapped)
            }
            orderCursor = 0
        } else {
            orderCursor++
        }
        return playOrder[orderCursor]
    }

    private fun releaseAfterIdle() {
        idleRelease?.cancel()
        if (player == null) return
        idleRelease = scope.launch {
            delay(60_000L)
            if (isForeground && musicEnabled) return@launch
            val mp = player ?: return@launch
            val pos = runCatching { mp.currentPosition }.getOrDefault(0)
            bookmark = Bookmark(activeChannel, pos, lastEffectiveInGame ?: isEffectivelyInGame())
            releasePlayerOnly()
        }
    }

    private fun cancelPreparation() {
        val mp = preparing ?: return
        preparing = null
        runCatching { mp.release() }
    }

    private fun playMenuAmbient(seekMs: Int, fadeInMs: Long) {
        val path = menuAmbientPath ?: return
        prepare(path, ActiveMusicChannel.MENU_AMBIENT, seekMs, fadeInMs)
    }

    private fun playGameTrack(trackIdx: Int, fadeInMs: Long, seekMs: Int = 0) {
        val path = gameTrackPaths.getOrNull(trackIdx) ?: return
        prepare(path, ActiveMusicChannel.GAMEPLAY, seekMs, fadeInMs, trackIdx)
    }

    private fun prepare(
        path: String, channel: ActiveMusicChannel, seekMs: Int, fadeInMs: Long,
        trackIdx: Int = -1
    ) {
        if (isReleased || !musicEnabled || !isForeground || !requestAudioFocus()) return
        idleRelease?.cancel()
        releasePlayerOnly()
        if (trackIdx >= 0) currentGameTrackIdx = trackIdx
        bookmark = Bookmark(channel, seekMs, isEffectivelyInGame())
        val mp = MediaPlayer()
        preparing = mp
        fun failed() {
            if (preparing !== mp && player !== mp) return
            releasePlayerOnly()
            abandonAudioFocus()
            publishInfo(isPlaying = false)
        }
        mp.setOnErrorListener { _, _, _ -> failed(); true }
        mp.setOnCompletionListener {
            if (player === mp && !isReleased && musicEnabled && isForeground &&
                channel == ActiveMusicChannel.GAMEPLAY && gameTrackPaths.size > 1) {
                playGameTrack(advanceGameCursor(), 360L)
            }
        }
        mp.setOnPreparedListener {
            // Skip, mute, background and route changes invalidate older callbacks.
            if (preparing !== mp || isReleased || !musicEnabled || !isForeground) return@setOnPreparedListener
            preparing = null
            player = mp
            activeChannel = channel
            bookmark = null
            runCatching {
                if (seekMs > 250 && seekMs + 500 < mp.duration) mp.seekTo(seekMs)
                setPlayerVolume(0f)
                if (hasAudioFocus) {
                    resumeOnFocusGain = false
                    mp.start()
                    fadeVolumeTo(targetVolumeFor(channel), fadeInMs)
                }
                publishInfo(isPlaying = hasAudioFocus)
            }.onFailure { failed() }
        }
        runCatching {
            appContext.assets.openFd(path).use { afd ->
                mp.setAudioAttributes(audioAttributes)
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
            mp.isLooping = channel == ActiveMusicChannel.MENU_AMBIENT || gameTrackPaths.size == 1
            mp.prepareAsync()
        }.onFailure { failed() }
    }

    private fun fadeOutAndPause(abandonFocus: Boolean) {
        fadeJob?.cancel()
        val mp = player
        if (mp == null || !runCatching { mp.isPlaying }.getOrDefault(false)) {
            if (abandonFocus) abandonAudioFocus()
            publishInfo(isPlaying = false)
            return
        }
        fadeJob = scope.launch {
            val startVol = currentVolume
            val steps = 10
            for (i in 1..steps) {
                val v = startVol * (1f - i / steps.toFloat())
                setPlayerVolume(v)
                delay(22L)
            }
            saveAmbientPositionIfActive()
            pauseInternal(abandonFocus = abandonFocus)
        }
    }

    private fun pauseInternal(abandonFocus: Boolean) {
        fadeJob?.cancel()
        player?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.pause()
            }
        }
        setPlayerVolume(0f)
        if (abandonFocus) abandonAudioFocus()
        publishInfo(isPlaying = false)
    }

    private fun fadeVolumeTo(target: Float, durationMs: Long) {
        fadeJob?.cancel()
        val start = currentVolume
        if (durationMs <= 20L) {
            setPlayerVolume(target)
            return
        }
        fadeJob = scope.launch {
            val steps = 12
            val stepMs = (durationMs / steps).coerceAtLeast(16L)
            for (i in 1..steps) {
                val frac = i / steps.toFloat()
                setPlayerVolume(start + (target - start) * frac)
                delay(stepMs)
            }
        }
    }

    private fun setPlayerVolume(vol: Float) {
        val clamped = vol.coerceIn(0f, 1f)
        currentVolume = clamped
        player?.let { mp ->
            runCatching { mp.setVolume(clamped, clamped) }
        }
    }

    private fun requestAudioFocus(): Boolean {
        if (hasAudioFocus) return true
        val res = runCatching { audioManager.requestAudioFocus(focusRequest) }
            .getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        hasAudioFocus = (res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        return hasAudioFocus
    }

    private fun abandonAudioFocus() {
        if (!hasAudioFocus) return
        runCatching { audioManager.abandonAudioFocusRequest(focusRequest) }
        hasAudioFocus = false
    }

    private fun publishInfo(isPlaying: Boolean) {
        val trackNum = if (currentGameTrackIdx in gameTrackPaths.indices) currentGameTrackIdx + 1 else 0
        _info.value = MusicPlaybackInfo(
            gameTrackCount = gameTrackPaths.size,
            hasMenuAmbient = menuAmbientPath != null,
            currentTrackNumber = trackNum,
            isAmbientActive = activeChannel == ActiveMusicChannel.MENU_AMBIENT,
            isPlaying = isPlaying
        )
    }

    private fun releasePlayerOnly() {
        cancelPreparation()
        fadeJob?.cancel()
        player?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
            }
            runCatching { mp.release() }
        }
        player = null
        activeChannel = ActiveMusicChannel.NONE
        currentVolume = 0f
    }

    fun release() {
        isReleased = true
        idleRelease?.cancel()
        switchJob?.cancel()
        contextSyncJob?.cancel()
        releasePlayerOnly()
        abandonAudioFocus()
        scope.cancel()
    }
}
