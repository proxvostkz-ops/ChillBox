package com.chill.box.core

import android.bluetooth.BluetoothAdapter
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.widget.Toast
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
fun DuelLobbyOverlay(
    hubVm: HubSettingsViewModel,
    initialGame: HubGame? = null,
    onOpenPremium: () -> Unit = {},
    onClose: () -> Unit
) {
    val palette = LocalAppPalette.current
    val isPremium = LocalPremium.current
    val settings by hubVm.settings.collectAsState()
    val duel by hubVm.duelState.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Tab 0 = Find / Join Room (Wi-Fi + Bluetooth), Tab 1 = Create / Host Room, Tab 2 = Online (Premium)
    var activeTab by rememberSaveable { mutableIntStateOf(0) }
    var roomNameDraft by rememberSaveable { mutableStateOf("") }
    var manualIpDraft by rememberSaveable { mutableStateOf("") }
    var onlineCodeDraft by rememberSaveable { mutableStateOf("") }
    var showNameDialog by rememberSaveable { mutableStateOf(false) }

    val btPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hubVm.duelManager.refreshRadioStatus()
        if (activeTab == 0 && hubVm.duelState.value.phase == DuelPhase.IDLE) {
            hubVm.duelManager.startScanningAll()
        }
    }

    val btEnableLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        hubVm.duelManager.refreshRadioStatus()
        if (activeTab == 0 && hubVm.duelState.value.phase == DuelPhase.IDLE) {
            hubVm.duelManager.startScanningAll()
        }
    }

    fun openWifiSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_WIFI)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
        }
    }

    fun requestEnableOrPermitBluetooth() {
        if (!hubVm.duelManager.hasBluetoothPermissions()) {
            btPermLauncher.launch(hubVm.duelManager.requiredBluetoothPermissions())
        } else if (!hubVm.duelManager.isBluetoothAvailableAndEnabled()) {
            runCatching {
                btEnableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            }.onFailure {
                runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
            }
        }
    }

    val menuAmbientHook = LocalMenuAmbientHook.current
    DisposableEffect(Unit) {
        menuAmbientHook(true)
        hubVm.duelManager.refreshRadioStatus()
        onDispose {
            menuAmbientHook(false)
            if (hubVm.duelState.value.phase == DuelPhase.IDLE) {
                hubVm.duelManager.stopDiscoveryOnly()
            }
        }
    }

    // Refresh Wi-Fi & Bluetooth status automatically when returning from system settings panel!
    DisposableEffect(lifecycleOwner, activeTab) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hubVm.duelManager.refreshRadioStatus()
                if (activeTab == 0 && hubVm.duelState.value.phase == DuelPhase.IDLE && !hubVm.duelState.value.isScanning) {
                    hubVm.duelManager.startScanningAll()
                }
            } else if (event == Lifecycle.Event.ON_STOP) {
                if (hubVm.duelState.value.phase == DuelPhase.IDLE) {
                    hubVm.duelManager.stopDiscoveryOnly()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(initialGame) {
        if (initialGame != null && duel.phase == DuelPhase.IDLE) {
            hubVm.duelManager.setSelectedGame(initialGame)
        }
    }

    // Automatically scan BOTH enabled transports when entering Find Room tab
    LaunchedEffect(activeTab, duel.phase) {
        if (activeTab == 0 && duel.phase == DuelPhase.IDLE) {
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                !hubVm.duelState.value.isScanning) hubVm.duelManager.startScanningAll()
        } else if (duel.phase == DuelPhase.IDLE) {
            hubVm.duelManager.stopDiscoveryOnly()
        }
    }

    BackHandler(enabled = true) {
        if (duel.phase != DuelPhase.IDLE) {
            hubVm.duelManager.leaveSession()
        } else {
            hubVm.duelManager.stopDiscoveryOnly()
            onClose()
        }
    }

    val wifiReady = duel.isWifiEnabled
    val btReady = duel.isBluetoothSupported && duel.isBluetoothEnabled && duel.hasBluetoothPermission

    TactileBackground {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            val layoutInfo = computeWindowLayout(maxWidth.value, maxHeight.value)
            val isTablet = layoutInfo.isTablet
            val isWideLobby = isTablet || layoutInfo.isLandscapeSplit || maxWidth.value >= 600f
            val isCompactH = layoutInfo.isCompactHeight
            val maxW = if (isWideLobby) 860.dp else 500.dp
            val gameGridCols = if (isWideLobby) 4 else 2

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        horizontal = if (isTablet) 24.dp else 14.dp,
                        vertical = if (isCompactH) 6.dp else 10.dp
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .widthIn(max = maxW)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SharedIconButton(label = "←") {
                        if (duel.phase != DuelPhase.IDLE) {
                            hubVm.duelManager.leaveSession()
                        } else {
                            hubVm.duelManager.stopDiscoveryOnly()
                            onClose()
                        }
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        ChillVectorIcon(
                            type = if (isPremium) ChillIconType.NETWORK_PLAY else ChillIconType.DUEL_VS,
                            size = 20.dp,
                            accent = palette.accentSage
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tr("Сетевая игра", "Multiplayer"),
                            color = palette.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (settings.isGoogleRegistered) {
                        SharedHudPill(onClick = { showNameDialog = true }) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                ChillVectorIcon(type = ChillIconType.USER_EDIT, size = 16.dp)
                                Text(
                                    text = settings.effectivePlayerName,
                                    color = palette.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        // Nameless until registered with Google — no name editing allowed!
                        SharedHudPill {
                            Text(
                                text = tr("Игрок", "Player"),
                                color = palette.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Error Banner if any
                val err = duel.errorText
                if (!err.isNullOrBlank()) {
                    val errShape = palette.shape(14.dp)
                    Row(
                        modifier = Modifier
                            .widthIn(max = maxW)
                            .fillMaxWidth()
                            .clip(errShape)
                            .background(palette.accentRose.copy(alpha = 0.16f))
                            .border(1.6.dp, palette.accentRose, errShape)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = err,
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TactileSecondaryButton(
                            text = "OK",
                            compact = true,
                            onClick = hubVm.duelManager::clearError
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Main Scrollable Content
                Column(
                    modifier = Modifier
                        .widthIn(max = maxW)
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (duel.phase == DuelPhase.IDLE) {
                        // SMART RADIO HINT BANNER — alerts player whenever Wi-Fi or Bluetooth is OFF!
                        if (!wifiReady || (duel.isBluetoothSupported && !btReady)) {
                            RadioHintBanner(
                                wifiReady = wifiReady,
                                btSupported = duel.isBluetoothSupported,
                                btEnabled = duel.isBluetoothEnabled,
                                btPermitted = duel.hasBluetoothPermission,
                                onEnableWifi = ::openWifiSettings,
                                onEnableBluetooth = ::requestEnableOrPermitBluetooth
                            )
                        } else {
                            // Both radios active: show sleek compact dual-channel status strip
                            val dualShape = palette.shape(13.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(dualShape)
                                    .background(palette.accentSageSoft.copy(alpha = 0.55f))
                                    .border(1.4.dp, palette.accentSage, dualShape)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ChillVectorIcon(type = ChillIconType.WIFI, size = 15.dp, accent = palette.accentSage)
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Wi-Fi",
                                    color = palette.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "  +  ",
                                    color = palette.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                ChillVectorIcon(type = ChillIconType.BLUETOOTH, size = 15.dp, accent = palette.accentBlue)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = tr("Bluetooth активны", "Bluetooth Active"),
                                    color = palette.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        // Join (Wi-Fi/BT) vs Create vs Online (Premium) Tabs
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DuelSegmentChip(
                                icon = ChillIconType.SPARKLES,
                                label = tr("Найти", "Find"),
                                selected = activeTab == 0,
                                modifier = Modifier.weight(1f),
                                onClick = { activeTab = 0 }
                            )
                            DuelSegmentChip(
                                icon = ChillIconType.PLAY,
                                label = tr("Создать", "Create"),
                                selected = activeTab == 1,
                                modifier = Modifier.weight(1f),
                                onClick = { activeTab = 1 }
                            )
                            DuelSegmentChip(
                                icon = if (isPremium) ChillIconType.NETWORK_PLAY else ChillIconType.LOCK,
                                label = tr("Онлайн", "Online"),
                                selected = activeTab == 2 && isPremium,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    if (isPremium) {
                                        activeTab = 2
                                    } else {
                                        onOpenPremium()
                                    }
                                }
                            )
                        }

                        if (activeTab == 0) {
                            // --- UNIFIED ROOM BROWSER (WI-FI + BLUETOOTH WITH TRANSPORT BADGES) ---
                            Volumetric3DSurface(
                                modifier = Modifier.fillMaxWidth(),
                                faceTop = palette.surfaceTop,
                                faceBottom = palette.surface,
                                lipColor = palette.surfaceLip,
                                borderColor = palette.border,
                                cornerDp = 20.dp,
                                depthDp = 5.dp,
                                showSpecular = false,
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = tr("Открытые комнаты", "Open Rooms"),
                                                color = palette.textPrimary,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                            Text(
                                                text = duel.statusText ?: tr("Выбери, к кому зайти", "Pick a room to join"),
                                                color = palette.textSecondary,
                                                fontSize = 12.sp
                                            )
                                        }
                                        TactileSecondaryButton(
                                            text = tr("🔄 Поиск", "🔄 Scan"),
                                            compact = true,
                                            onClick = { hubVm.duelManager.startScanningAll() }
                                        )
                                    }

                                    if (duel.discoveredRooms.isEmpty()) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ChillMascotImage(pose = MascotPose.LOADING, size = 82.dp)
                                            Text(
                                                text = tr(
                                                    "Пока тихо. Создай комнату во вкладке «Создать игру» или введи IP друга ниже.",
                                                    "Quiet out here. Tap Create Room or enter your friend’s IP address below."
                                                ),
                                                color = palette.textSecondary,
                                                fontSize = 13.sp,
                                                textAlign = TextAlign.Center,
                                                lineHeight = 18.sp
                                            )
                                        }
                                    } else {
                                        duel.discoveredRooms.forEach { room ->
                                            DiscoveredRoomCard(
                                                room = room,
                                                onJoin = {
                                                    hubVm.duelManager.joinRoom(room, settings.effectivePlayerName)
                                                }
                                            )
                                        }
                                    }

                                    // Manual Wi-Fi IP fallback (for routers blocking UDP broadcast)
                                    if (wifiReady) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = tr("Прямое подключение по IP (Wi-Fi)", "Direct IP Connect (Wi-Fi)"),
                                            color = palette.textSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedTextField(
                                                value = manualIpDraft,
                                                onValueChange = { if (it.length <= 24) manualIpDraft = it },
                                                singleLine = true,
                                                placeholder = { Text("192.168.1.10 (или :45679)", fontSize = 12.sp, color = palette.textSecondary) },
                                                shape = palette.shape(14.dp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = palette.accentSage,
                                                    unfocusedBorderColor = palette.border,
                                                    focusedTextColor = palette.textPrimary,
                                                    unfocusedTextColor = palette.textPrimary
                                                ),
                                                modifier = Modifier.weight(1f)
                                            )
                                            TactileSecondaryButton(
                                                text = tr("Войти", "Join"),
                                                compact = true,
                                                onClick = {
                                                    hubVm.duelManager.joinWifiByManualAddress(
                                                        manualIpDraft,
                                                        settings.effectivePlayerName
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (activeTab == 1) {
                            // --- CREATE / HOST ROOM ---
                            Volumetric3DSurface(
                                modifier = Modifier.fillMaxWidth(),
                                faceTop = palette.surfaceTop,
                                faceBottom = palette.surface,
                                lipColor = palette.surfaceLip,
                                borderColor = palette.border,
                                cornerDp = 20.dp,
                                depthDp = 5.dp,
                                showSpecular = false,
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = tr("1. Тип подключения", "1. Connection Type"),
                                        color = palette.textSecondary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        DuelSegmentChip(
                                            icon = ChillIconType.WIFI,
                                            label = "Wi-Fi",
                                            selected = duel.hostTransport == DuelTransport.WIFI,
                                            modifier = Modifier.weight(1f),
                                            onClick = { hubVm.duelManager.setHostTransport(DuelTransport.WIFI) }
                                        )
                                        DuelSegmentChip(
                                            icon = ChillIconType.BLUETOOTH,
                                            label = "BT",
                                            selected = duel.hostTransport == DuelTransport.BLUETOOTH,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                hubVm.duelManager.setHostTransport(DuelTransport.BLUETOOTH)
                                                if (!hubVm.duelManager.hasBluetoothPermissions()) {
                                                    btPermLauncher.launch(hubVm.duelManager.requiredBluetoothPermissions())
                                                }
                                            }
                                        )
                                        DuelSegmentChip(
                                            icon = if (isPremium) ChillIconType.NETWORK_PLAY else ChillIconType.LOCK,
                                            label = tr("Онлайн", "Online"),
                                            selected = duel.hostTransport == DuelTransport.ONLINE && isPremium,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                if (isPremium) {
                                                    hubVm.duelManager.setHostTransport(DuelTransport.ONLINE)
                                                } else {
                                                    onOpenPremium()
                                                }
                                            }
                                        )
                                    }

                                    Text(
                                        text = tr("2. Название комнаты", "2. Room Name"),
                                        color = palette.textSecondary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    OutlinedTextField(
                                        value = roomNameDraft,
                                        onValueChange = { if (it.length <= 24) roomNameDraft = it },
                                        singleLine = true,
                                        placeholder = {
                                            Text(
                                                "${settings.effectivePlayerName} • ${duel.selectedGame.title}",
                                                color = palette.textSecondary
                                            )
                                        },
                                        shape = palette.shape(14.dp),
                                        keyboardOptions = KeyboardOptions(
                                            capitalization = KeyboardCapitalization.Sentences,
                                            imeAction = ImeAction.Done
                                        ),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = palette.accentSage,
                                            unfocusedBorderColor = palette.border,
                                            focusedTextColor = palette.textPrimary,
                                            unfocusedTextColor = palette.textPrimary
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Text(
                                        text = tr("3. Выбери игру для дуэли", "3. Pick a game for your duel"),
                                        color = palette.textSecondary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )

                                    val rows = HubGame.entries.chunked(gameGridCols)
                                    rows.forEach { pair ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            pair.forEach { game ->
                                                val sel = duel.selectedGame == game
                                                Volumetric3DSurface(
                                                    modifier = Modifier.weight(1f),
                                                    faceTop = if (sel) brightenForCap(palette.accentSageSoft, 0.2f) else palette.surfaceTop,
                                                    faceBottom = if (sel) palette.accentSageSoft else palette.surfaceAlt,
                                                    lipColor = if (sel) palette.accentSageLip else palette.surfaceLip,
                                                    borderColor = if (sel) palette.accentSage else palette.border,
                                                    cornerDp = 14.dp,
                                                    depthDp = 4.dp,
                                                    isAccentFace = sel,
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 7.dp),
                                                    onClick = { hubVm.duelManager.setSelectedGame(game) }
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                                    ) {
                                                        GamePreviewArtwork(game = game, modifier = Modifier.size(30.dp))
                                                        Text(
                                                            text = game.title,
                                                            color = palette.textPrimary,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(2.dp))

                                    TactilePrimaryButton(
                                        text = tr("⚔ Создать комнату", "⚔ Create Room"),
                                        onClick = {
                                            if (duel.hostTransport == DuelTransport.ONLINE && !isPremium) {
                                                onOpenPremium()
                                            } else if (duel.hostTransport == DuelTransport.BLUETOOTH && !hubVm.duelManager.hasBluetoothPermissions()) {
                                                btPermLauncher.launch(hubVm.duelManager.requiredBluetoothPermissions())
                                            } else {
                                                hubVm.duelManager.hostRoom(
                                                    roomNameInput = roomNameDraft,
                                                    playerName = settings.effectivePlayerName,
                                                    game = duel.selectedGame
                                                )
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        } else {
                            // --- ONLINE MULTIPLAYER TAB (PREMIUM) ---
                            Volumetric3DSurface(
                                modifier = Modifier.fillMaxWidth(),
                                faceTop = palette.surfaceTop,
                                faceBottom = palette.surface,
                                lipColor = palette.surfaceLip,
                                borderColor = palette.accentBlue,
                                cornerDp = 20.dp,
                                depthDp = 5.dp,
                                showSpecular = false,
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        ChillVectorIcon(
                                            type = ChillIconType.NETWORK_PLAY,
                                            size = 24.dp,
                                            tint = palette.textPrimary,
                                            accent = palette.accentBlue
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = tr("Онлайн-дуэли через интернет", "Online Internet Duels"),
                                                color = palette.textPrimary,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                            Text(
                                                text = tr("Premium активен • Выбери игру или введи код друга", "Premium active • Pick a game or enter a friend’s code"),
                                                color = palette.textSecondary,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }

                                    if (!isCompactH) {
                                        ChillMascotImage(pose = MascotPose.PLAY_INVITE, size = if (isTablet) 84.dp else 72.dp)
                                    }

                                    val onlineRows = HubGame.entries.chunked(gameGridCols)
                                    onlineRows.forEach { pair ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            pair.forEach { game ->
                                                val sel = duel.selectedGame == game
                                                Volumetric3DSurface(
                                                    modifier = Modifier.weight(1f),
                                                    faceTop = if (sel) brightenForCap(palette.accentBlueSoft, 0.2f) else palette.surfaceTop,
                                                    faceBottom = if (sel) palette.accentBlueSoft else palette.surfaceAlt,
                                                    lipColor = if (sel) palette.accentSageLip else palette.surfaceLip,
                                                    borderColor = if (sel) palette.accentBlue else palette.border,
                                                    cornerDp = 14.dp,
                                                    depthDp = 4.dp,
                                                    isAccentFace = sel,
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 7.dp),
                                                    onClick = { hubVm.duelManager.setSelectedGame(game) }
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                                    ) {
                                                        GamePreviewArtwork(game = game, modifier = Modifier.size(28.dp))
                                                        Text(
                                                            text = game.title,
                                                            color = palette.textPrimary,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    TactilePrimaryButton(
                                        text = tr("🔍 Найти соперника онлайн", "🔍 Quick Online Match"),
                                        onClick = {
                                            hubVm.duelManager.showOnlineStatusMessage(
                                                t(
                                                    "Поиск соперника для «${duel.selectedGame.title}» готов к работе с твоим сервером ChillBoxServer! Как только сервер будет поднят, здесь начнётся подбор.",
                                                    "Online matchmaking for ${duel.selectedGame.title} is ready for your ChillBoxServer! Start your server to go live."
                                                )
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = onlineCodeDraft,
                                            onValueChange = { if (it.length <= 8) onlineCodeDraft = it.uppercase() },
                                            singleLine = true,
                                            placeholder = { Text(tr("Код комнаты (6 симв.)", "Room code (6 chars)"), fontSize = 12.sp, color = palette.textSecondary) },
                                            shape = palette.shape(14.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = palette.accentBlue,
                                                unfocusedBorderColor = palette.border,
                                                focusedTextColor = palette.textPrimary,
                                                unfocusedTextColor = palette.textPrimary
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                        TactileSecondaryButton(
                                            text = tr("Войти", "Join"),
                                            compact = true,
                                            onClick = {
                                                hubVm.duelManager.showOnlineStatusMessage(
                                                    t(
                                                        "Подключение по коду ${onlineCodeDraft.ifBlank { "------" }} активируется после привязки адреса сервера ChillBoxServer.",
                                                        "Joining by code ${onlineCodeDraft.ifBlank { "------" }} activates once your ChillBoxServer URL is connected."
                                                    )
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // --- WAITING / CONNECTED ROOM VIEW ---
                        Volumetric3DSurface(
                            modifier = Modifier.fillMaxWidth(),
                            faceTop = palette.surfaceTop,
                            faceBottom = palette.surface,
                            lipColor = palette.surfaceLip,
                            borderColor = palette.accentSage,
                            cornerDp = 24.dp,
                            depthDp = 6.dp,
                            showSpecular = false,
                            contentPadding = PaddingValues(18.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ChillMascotImage(
                                    pose = if (duel.phase == DuelPhase.CONNECTED_LOBBY) MascotPose.PLAY_INVITE else MascotPose.LOADING,
                                    size = 106.dp
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TransportPillBadge(transport = duel.hostTransport)
                                    Text(
                                        text = duel.roomName.ifBlank { duel.selectedGame.title },
                                        color = palette.textPrimary,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    GamePreviewArtwork(game = duel.selectedGame, modifier = Modifier.size(34.dp))
                                    Text(
                                        text = duel.selectedGame.title,
                                        color = palette.accentSage,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }

                                val slotShape = palette.shape(14.dp)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PlayerSlotBadge(
                                        title = duel.localName.ifBlank { settings.effectivePlayerName },
                                        role = if (duel.isHost) tr("Хост", "Host") else tr("Ты", "You"),
                                        ready = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    PlayerSlotBadge(
                                        title = duel.opponentName.ifBlank { tr("Ждём игрока…", "Waiting for a player…") },
                                        role = if (duel.opponentName.isNotBlank()) tr("Готов", "Ready") else tr("Ожидание", "Waiting"),
                                        ready = duel.opponentName.isNotBlank(),
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                if (duel.isHost && duel.hostTransport == DuelTransport.WIFI && duel.hostIpHint.isNotBlank()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(slotShape)
                                            .background(palette.surfaceAlt)
                                            .border(1.4.dp, palette.border, slotShape)
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = tr("IP: ${duel.hostIpHint}", "IP: ${duel.hostIpHint}"),
                                            color = palette.textPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TactileSecondaryButton(
                                            text = tr("Копировать", "Copy"),
                                            compact = true,
                                            onClick = {
                                                runCatching {
                                                    val cm = context.getSystemService(ClipboardManager::class.java)
                                                    cm?.setPrimaryClip(ClipData.newPlainText("ChillBox IP", duel.hostIpHint))
                                                }
                                                Toast.makeText(
                                                    context,
                                                    t("IP скопирован: ${duel.hostIpHint}", "IP copied: ${duel.hostIpHint}"),
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        )
                                    }
                                }

                                if (duel.isHost && duel.hostTransport == DuelTransport.BLUETOOTH && duel.phase == DuelPhase.HOST_WAITING) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(slotShape)
                                            .background(palette.accentBlueSoft.copy(alpha = 0.6f))
                                            .border(1.4.dp, palette.accentBlue, slotShape)
                                            .padding(horizontal = 12.dp, vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = tr("Твою комнату видно по Bluetooth", "Nearby players can see your room over Bluetooth"),
                                            color = palette.textPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }

                                Text(
                                    text = duel.statusText ?: "",
                                    color = palette.textSecondary,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )

                                if (duel.isHost && duel.phase == DuelPhase.CONNECTED_LOBBY) {
                                    TactilePrimaryButton(
                                        text = tr("▶ Начать дуэль!", "▶ Start Duel!"),
                                        onClick = hubVm.duelManager::startDuelAsHost,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                TactileSecondaryButton(
                                    text = tr("Покинуть комнату", "Leave Room"),
                                    fillWidth = true,
                                    compact = true,
                                    onClick = hubVm.duelManager::leaveSession
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNameDialog && settings.isGoogleRegistered) {
        PlayerNameDialog(
            initialName = settings.playerName,
            requireSelection = false,
            onSave = { chosen ->
                val err = hubVm.saveRegisteredPlayerName(chosen)
                if (err == ProfanityFilter.NameValidationError.NONE) {
                    showNameDialog = false
                }
                err
            },
            onDismiss = { showNameDialog = false }
        )
    }
}

/**
 * Smart Radio Status Banner shown when entering the Duel Lobby if Wi-Fi and/or Bluetooth is off.
 * Explicitly informs the player they can see more games & players by turning on the disabled radio.
 */
@Composable
private fun RadioHintBanner(
    wifiReady: Boolean,
    btSupported: Boolean,
    btEnabled: Boolean,
    btPermitted: Boolean,
    onEnableWifi: () -> Unit,
    onEnableBluetooth: () -> Unit
) {
    val palette = LocalAppPalette.current
    val btMissing = btSupported && (!btEnabled || !btPermitted)
    val bannerShape = palette.shape(16.dp)

    val message = when {
        !wifiReady && btMissing -> tr(
            "Включи Wi-Fi и Bluetooth, и я поищу, кто играет рядом.",
            "Turn on Wi-Fi and Bluetooth and I’ll look for players nearby."
        )
        !wifiReady -> tr(
            "Включи Wi-Fi, чтобы найти игроков в своей сети.",
            "Turn on Wi-Fi to find players on your network."
        )
        !btEnabled -> tr(
            "Включи Bluetooth, и я поищу игроков поблизости.",
            "Turn on Bluetooth and I’ll look for nearby players."
        )
        else -> tr(
            "Разреши доступ к Bluetooth, чтобы я мог найти игроков рядом.",
            "Let me use Bluetooth to find players nearby."
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(bannerShape)
            .background(palette.accentBlueSoft.copy(alpha = if (palette.isHighContrast) 1f else 0.72f))
            .border(palette.frameBorderDp(1.7.dp), palette.accentBlue, bannerShape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChillVectorIcon(
                type = if (!wifiReady) ChillIconType.WIFI else ChillIconType.BLUETOOTH,
                size = 20.dp,
                tint = palette.textPrimary,
                accent = palette.accentBlue
            )
            Text(
                text = message,
                color = palette.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 16.sp,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!wifiReady) {
                TactileSecondaryButton(
                    text = tr("📶 Вкл. Wi-Fi", "📶 Enable Wi-Fi"),
                    compact = true,
                    fillWidth = true,
                    modifier = Modifier.weight(1f),
                    onClick = onEnableWifi
                )
            }
            if (btMissing) {
                TactileSecondaryButton(
                    text = if (!btPermitted) {
                        tr("🔵 Разрешить BT", "🔵 Allow BT")
                    } else {
                        tr("🔵 Вкл. Bluetooth", "🔵 Enable BT")
                    },
                    compact = true,
                    fillWidth = true,
                    modifier = Modifier.weight(1f),
                    onClick = onEnableBluetooth
                )
            }
        }
    }
}

/**
 * Distinct 4-style Wi-Fi / Bluetooth glowing transport badge shown on every discovered game!
 */
@Composable
private fun TransportPillBadge(
    transport: DuelTransport,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current
    val accent = when (transport) {
        DuelTransport.WIFI -> palette.accentSage
        DuelTransport.BLUETOOTH -> palette.accentBlue
        DuelTransport.ONLINE -> palette.accentRose
    }
    val bg = when (transport) {
        DuelTransport.WIFI -> palette.accentSageSoft
        DuelTransport.BLUETOOTH -> palette.accentBlueSoft
        DuelTransport.ONLINE -> palette.accentBlueSoft
    }
    val iconType = when (transport) {
        DuelTransport.WIFI -> ChillIconType.WIFI
        DuelTransport.BLUETOOTH -> ChillIconType.BLUETOOTH
        DuelTransport.ONLINE -> ChillIconType.NETWORK_PLAY
    }
    val labelText = when (transport) {
        DuelTransport.WIFI -> "Wi-Fi"
        DuelTransport.BLUETOOTH -> "BT"
        DuelTransport.ONLINE -> tr("Онлайн", "Online")
    }
    val shape = palette.shape(9.dp)

    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.4.dp, accent, shape)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        ChillVectorIcon(
            type = iconType,
            size = 13.dp,
            tint = palette.textPrimary,
            accent = accent
        )
        Text(
            text = labelText,
            color = palette.textPrimary,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
    }
}

@Composable
private fun DuelSegmentChip(
    icon: ChillIconType,
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalAppPalette.current
    Volumetric3DSurface(
        modifier = modifier,
        faceTop = if (selected) brightenForCap(palette.accentSageSoft, 0.22f) else palette.surfaceTop,
        faceBottom = if (selected) palette.accentSageSoft else palette.surface,
        lipColor = if (selected) palette.accentSageLip else palette.surfaceLip,
        borderColor = if (selected) palette.accentSage else palette.border,
        cornerDp = 15.dp,
        depthDp = 4.5.dp,
        isAccentFace = selected,
        contentPadding = PaddingValues(horizontal = 7.dp, vertical = 9.dp),
        onClick = onClick
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChillVectorIcon(type = icon, size = 16.dp, tint = palette.textPrimary)
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                color = palette.textPrimary,
                fontSize = if (palette.isRetro) 10.sp else 12.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DiscoveredRoomCard(
    room: DiscoveredRoom,
    onJoin: () -> Unit
) {
    val palette = LocalAppPalette.current
    val badgeShape = palette.shape(9.dp)
    val badgeColor = if (room.isFull) palette.accentRose else palette.accentSage
    val transportAccent = if (room.transport == DuelTransport.WIFI) palette.accentSage else palette.accentBlue

    Volumetric3DSurface(
        modifier = Modifier.fillMaxWidth(),
        faceTop = palette.surfaceTop,
        faceBottom = palette.surfaceAlt,
        lipColor = palette.surfaceLip,
        borderColor = if (room.isFull) palette.border else transportAccent,
        cornerDp = 16.dp,
        depthDp = 4.5.dp,
        enabled = !room.isFull,
        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 10.dp),
        onClick = onJoin
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // Game mini-artwork with a crisp corner transport badge
            Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                GamePreviewArtwork(game = room.game, modifier = Modifier.size(38.dp))
                val iconShape = if (palette.isRetro) palette.shape(3.dp) else CircleShape
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(19.dp)
                        .clip(iconShape)
                        .background(transportAccent)
                        .border(1.4.dp, palette.surfaceTop, iconShape),
                    contentAlignment = Alignment.Center
                ) {
                    ChillVectorIcon(
                        type = if (room.transport == DuelTransport.WIFI) ChillIconType.WIFI else ChillIconType.BLUETOOTH,
                        size = 11.dp,
                        tint = if (palette.isHighContrast) Color.Black else Color.White,
                        accent = if (palette.isHighContrast) Color.Black else Color.White
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = room.roomName,
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    TransportPillBadge(transport = room.transport)
                }
                Text(
                    text = if (room.transport == DuelTransport.WIFI) {
                        "${room.game.title} • ${room.hostName}"
                    } else {
                        tr("${room.game.title} • Bluetooth рядом", "${room.game.title} • Bluetooth nearby")
                    },
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .clip(badgeShape)
                    .background(badgeColor)
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (room.isFull) tr("2/2 Мест нет", "2/2 Full") else tr("1/2 Войти", "1/2 Join"),
                    color = if (palette.isHighContrast) Color.Black else Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun PlayerSlotBadge(
    title: String,
    role: String,
    ready: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current
    val shape = palette.shape(14.dp)
    val dotShape = if (palette.isRetro) palette.shape(2.dp) else CircleShape
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (ready) palette.accentSageSoft.copy(alpha = 0.55f) else palette.surfaceAlt)
            .border(1.5.dp, if (ready) palette.accentSage else palette.border, shape)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(dotShape)
                    .background(if (ready) palette.accentSage else palette.textSecondary.copy(alpha = 0.4f))
            )
            Text(
                text = role,
                color = if (ready) palette.accentSage else palette.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun DuelOpponentHudBar(
    duel: DuelState,
    goalHint: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current
    val dotShape = if (palette.isRetro) palette.shape(2.dp) else CircleShape
    val graceSec = duel.reconnectGraceSecondsLeft
    val inGrace = graceSec > 0
    val attackBanner = duel.lastAttackBanner

    val faceTop = when {
        inGrace -> Color(0xFFF59E0B).copy(alpha = if (palette.isDarkSurface) 0.34f else 0.24f)
        attackBanner != null -> palette.accentRose.copy(alpha = if (palette.isDarkSurface) 0.34f else 0.20f)
        else -> palette.surfaceTop
    }
    val lipCol = when {
        inGrace -> Color(0xFFB45309)
        attackBanner != null -> palette.accentRoseLip
        else -> palette.accentSageLip
    }
    val borderCol = when {
        inGrace -> Color(0xFFF59E0B)
        attackBanner != null -> palette.accentRose
        else -> palette.accentSage
    }
    val rightHintColor = when {
        inGrace -> if (palette.isDarkSurface) Color(0xFFFDE68A) else Color(0xFF92400E)
        attackBanner != null -> palette.textPrimary
        else -> palette.accentSage
    }

    Volumetric3DSurface(
        modifier = modifier.fillMaxWidth(),
        faceTop = faceTop,
        faceBottom = palette.surface,
        lipColor = lipCol,
        borderColor = borderCol,
        cornerDp = 15.dp,
        depthDp = 4.dp,
        showSpecular = false,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
    ) {
        if (inGrace) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "⏳ " + (duel.reconnectGraceReason ?: tr("Переподключение…", "Reconnecting…")),
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = tr("${graceSec}с", "${graceSec}s"),
                    color = rightHintColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(dotShape)
                            .background(if (attackBanner != null) palette.accentRose else palette.accentSage)
                    )
                    Text(
                        text = "VS " + duel.opponentName.ifBlank { tr("Соперник", "Rival") } + ":",
                        color = palette.textPrimary.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = duel.opponentProgress.ifBlank { "${duel.opponentScore}" },
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = goalHint,
                    color = rightHintColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun DuelResultDialog(
    duel: DuelState,
    onRematch: () -> Unit,
    onExitDuel: () -> Unit
) {
    val palette = LocalAppPalette.current
    val pose = when (duel.result) {
        DuelResult.WON -> MascotPose.WELL_DONE
        DuelResult.LOST -> MascotPose.TRY_AGAIN
        else -> MascotPose.NOTIFICATION
    }
    val title = when (duel.result) {
        DuelResult.WON -> tr("Дуэль за тобой!", "You won the duel!")
        DuelResult.LOST -> tr("На этот раз победа соперника", "That one goes to your rival")
        DuelResult.OPPONENT_LEFT -> tr("Соперник вышел из игры", "Your rival left the game")
        DuelResult.NONE -> tr("Вот и финиш!", "That’s a wrap!")
    }
    val subtitle = when (duel.result) {
        DuelResult.WON -> tr("Дай лапу! В копилку +${StarEconomy.DUEL_WIN} ⭐", "High paw! +${StarEconomy.DUEL_WIN} ⭐ in the bank")
        DuelResult.LOST -> tr("Вот это гонка! Как насчёт реванша?", "What a race! Up for a rematch?")
        else -> tr("Соединение закрыто. Я рядом!", "The connection closed. I’m still here!")
    }

    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        modifier = TabletDialogModifier(),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textPrimary,
        shape = palette.shape(28.dp),
        title = {
            MascotDialogTitle(
                pose = pose,
                title = title,
                subtitle = subtitle,
                mascotSize = 80.dp
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val cardShape = palette.shape(14.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(palette.surfaceAlt)
                        .border(1.4.dp, palette.border, cardShape)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(duel.localName.ifBlank { tr("Ты", "You") }, fontSize = 12.sp, color = palette.textSecondary)
                        Text(
                            text = duel.localProgress.ifBlank { "${duel.localScore}" },
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.textPrimary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(duel.opponentName.ifBlank { tr("Соперник", "Rival") }, fontSize = 12.sp, color = palette.textSecondary)
                        Text(
                            text = duel.opponentProgress.ifBlank { "${duel.opponentScore}" },
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.accentSage
                        )
                    }
                }
                if (!duel.isHost && duel.result != DuelResult.OPPONENT_LEFT) {
                    Text(
                        text = tr("Реванш запускает хозяин комнаты. Подождём или вернёмся в меню?", "The host can start a rematch. Want to wait or head back to the menu?"),
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            if (duel.isHost && duel.result != DuelResult.OPPONENT_LEFT) {
                TactilePrimaryButton(
                    text = tr("🔄 Реванш", "🔄 Rematch"),
                    onClick = onRematch,
                    modifier = Modifier.widthIn(min = 136.dp)
                )
            } else {
                TactilePrimaryButton(
                    text = tr("В меню", "Exit"),
                    onClick = onExitDuel,
                    modifier = Modifier.widthIn(min = 128.dp)
                )
            }
        },
        dismissButton = if (duel.isHost && duel.result != DuelResult.OPPONENT_LEFT) {
            {
                TactileSecondaryButton(
                    text = tr("Выйти", "Exit"),
                    compact = true,
                    onClick = onExitDuel
                )
            }
        } else {
            null
        }
    )
}

@Composable
fun PlayerNameDialog(
    initialName: String,
    requireSelection: Boolean = false,
    onSave: (String) -> ProfanityFilter.NameValidationError,
    onDismiss: () -> Unit
) {
    val palette = LocalAppPalette.current
    val safePad = rememberSafeDialogPadding()
    val maxW = rememberDialogMaxWidth()
    val shape = palette.shape(28.dp)
    var draft by remember(initialName) { mutableStateOf(initialName) }
    var nameError by remember { mutableStateOf<String?>(null) }

    val trySubmit = {
        val localErr = ProfanityFilter.validatePlayerName(draft)
        val finalErr = if (localErr == ProfanityFilter.NameValidationError.NONE) onSave(draft) else localErr
        nameError = when (finalErr) {
            ProfanityFilter.NameValidationError.NONE -> null
            ProfanityFilter.NameValidationError.TOO_SHORT ->
                t("Слишком короткое имя (минимум 2 символа).", "Name is too short (min 2 characters).")
            ProfanityFilter.NameValidationError.TOO_LONG ->
                t("Слишком длинное имя (максимум 16 символов).", "Name is too long (max 16 characters).")
            ProfanityFilter.NameValidationError.INVALID_CHARS ->
                t("Допустимы только буквы, цифры, пробел, дефис, точка и _.", "Only letters, numbers, spaces, hyphens, dots, and _ are allowed.")
            ProfanityFilter.NameValidationError.PROFANITY ->
                t("Недопустимое имя: обнаружена нецензурная лексика или оскорбление.", "Inappropriate name: profanity or insult detected.")
        }
    }

    AlertDialog(
        onDismissRequest = { if (!requireSelection) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !requireSelection,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        ),
        modifier = Modifier
            .padding(safePad)
            .widthIn(max = maxW)
            .fillMaxWidth()
            .border(palette.frameBorderDp(2.2.dp), palette.border, shape),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textPrimary,
        shape = shape,
        title = {
            MascotDialogTitle(
                pose = MascotPose.GREETING,
                title = if (requireSelection) tr("Выбери имя игрока", "Choose Player Name") else tr("Имя игрока", "Player Name"),
                subtitle = tr("Видно в сетевых играх", "Shown in multiplayer games"),
                mascotSize = 68.dp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (requireSelection) {
                        tr(
                            "Аккаунт Google подключён! Придумай имя игрока (2–16 символов). Ругательства и оскорбления запрещены на кириллице и латинице.",
                            "Google account linked! Pick your player name (2–16 characters). Profanity and insults are blocked in both Cyrillic and Latin."
                        )
                    } else {
                        tr(
                            "Придумай имя игрока (2–16 символов). Ругательства и оскорбления запрещены на кириллице и латинице.",
                            "Choose your player name (2–16 characters). Profanity and insults are blocked in both Cyrillic and Latin."
                        )
                    },
                    color = palette.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 16) { draft = it; nameError = null } },
                    singleLine = true,
                    placeholder = { Text(tr("Например: Fox_Almaty", "e.g. Fox_Player"), color = palette.textSecondary) },
                    shape = palette.shape(16.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { trySubmit() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accentSage,
                        unfocusedBorderColor = palette.border,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        cursorColor = palette.accentSage
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (nameError != null) {
                    Text(
                        text = nameError!!,
                        color = palette.accentRose,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                UniformDialogButton(
                    text = tr("Сохранить имя", "Save Name"),
                    tone = UniformDialogButtonTone.PRIMARY,
                    onClick = { trySubmit() }
                )
                if (!requireSelection) {
                    UniformDialogButton(
                        text = tr("Отмена", "Cancel"),
                        tone = UniformDialogButtonTone.NEUTRAL,
                        onClick = onDismiss
                    )
                }
            }
        },
        confirmButton = {}
    )
}
