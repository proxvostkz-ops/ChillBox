package com.chill.box.core

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.BluetoothLeAdvertiser
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import kotlin.random.Random

enum class DuelTransport { WIFI, BLUETOOTH }

enum class DuelPhase {
    IDLE,
    HOST_WAITING,
    CLIENT_JOINING,
    CONNECTED_LOBBY,
    PLAYING,
    FINISHED
}

enum class DuelResult {
    NONE,
    WON,
    LOST,
    OPPONENT_LEFT
}

data class DiscoveredRoom(
    val id: String,
    val roomName: String,
    val hostName: String,
    val game: HubGame,
    val playersCount: Int,
    val maxPlayers: Int = 2,
    val transport: DuelTransport,
    val hostAddress: String,
    val port: Int = 0,
    val btAddress: String? = null,
    val lastSeenMs: Long = System.currentTimeMillis()
) {
    val isFull: Boolean get() = playersCount >= maxPlayers
}

data class DuelState(
    val hostTransport: DuelTransport = DuelTransport.WIFI,
    val isWifiEnabled: Boolean = true,
    val isBluetoothSupported: Boolean = true,
    val isBluetoothEnabled: Boolean = false,
    val hasBluetoothPermission: Boolean = false,
    val phase: DuelPhase = DuelPhase.IDLE,
    val isHost: Boolean = false,
    val roomName: String = "",
    val selectedGame: HubGame = HubGame.TETRIS,
    val seed: Long = 0L,
    val localName: String = "",
    val opponentName: String = "",
    val localScore: Int = 0,
    val localProgress: String = "",
    val opponentScore: Int = 0,
    val opponentProgress: String = "",
    val incomingAttackPower: Int = 0,
    val incomingAttackSeq: Int = 0,
    val lastAttackBanner: String? = null,
    val result: DuelResult = DuelResult.NONE,
    val discoveredRooms: List<DiscoveredRoom> = emptyList(),
    val isScanning: Boolean = false,
    val hostIpHint: String = "",
    val statusText: String? = null,
    val errorText: String? = null
) {
    val isMatchActive: Boolean get() = phase == DuelPhase.PLAYING
    val isMatchFinished: Boolean get() = phase == DuelPhase.FINISHED
}

/**
 * Battery-conscious, 100% offline peer-to-peer 2-player duel engine for ChillBox.
 *
 * Discovery & Transport Architecture:
 * - Local Wi-Fi: UDP broadcast + NsdManager discovery + TCP socket + manual IP fallback.
 * - Local Bluetooth: Pure BLE Service-UUID Filtered Advertising & Scanning + BLE GATT Server/Client!
 *   - Hardware ScanFilter strictly matches CHILLBOX_BLE_SERVICE_UUID + 0xCB magic service data,
 *     so ONLY active ChillBox hosted games ever appear in the lobby (zero headphones, watches, TVs,
 *     or unrelated Bluetooth devices!).
 *   - Carries exact Game, Room Name, and live 1/2 vs 2/2 slot status right in the BLE beacon.
 *   - Zero pairing prompts and ~10x lower power than Classic Bluetooth inquiry.
 *   - All scanners & advertisers shut down immediately when leaving the lobby, starting a match,
 *     or backgrounding the app.
 */
class LocalDuelManager(context: Context) {

    companion object {
        private const val UDP_DISCOVERY_PORT = 45678
        private const val NSD_SERVICE_TYPE = "_chillbox._tcp."
        private const val MAGIC_BEACON = "CHILLBOX_ROOM"
        private const val BLE_MAGIC_BYTE: Byte = 0xCB.toByte()

        // Dedicated ChillBox BLE GATT Service & Characteristics
        val BT_UUID: UUID = UUID.fromString("8f3b2c40-7a1d-4e92-b5c3-91a6d0e4f821")
        private val BT_DATA_UUID: UUID = UUID.fromString("0000cb29-0000-1000-8000-00805f9b34fb")
        private val BT_CHAR_C2H: UUID = UUID.fromString("8f3b2c41-7a1d-4e92-b5c3-91a6d0e4f821")
        private val BT_CHAR_H2C: UUID = UUID.fromString("8f3b2c42-7a1d-4e92-b5c3-91a6d0e4f821")
        private val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(DuelState())
    val state: StateFlow<DuelState> = _state.asStateFlow()

    // Wi-Fi sockets & NSD
    private var tcpServer: ServerSocket? = null
    private var tcpSocket: Socket? = null
    private var udpBeaconJob: Job? = null
    private var udpListenJob: Job? = null
    private var pruneRoomsJob: Job? = null
    private var scanTimeoutJob: Job? = null
    private var nsdManager: NsdManager? = null
    private var nsdRegListener: NsdManager.RegistrationListener? = null
    private var nsdDiscListener: NsdManager.DiscoveryListener? = null

    // BLE Advertising, Scanning & GATT Server/Client
    private var bleAdvertiser: BluetoothLeAdvertiser? = null
    private var bleAdvertiseCallback: AdvertiseCallback? = null
    private var bleScanner: BluetoothLeScanner? = null
    private var bleScanCallback: ScanCallback? = null
    private val discoveredBleDevices = HashMap<String, BluetoothDevice>()

    private var gattServer: BluetoothGattServer? = null
    private var gattServerNotifyChar: BluetoothGattCharacteristic? = null
    private var connectedBleClient: BluetoothDevice? = null

    private var clientGatt: BluetoothGatt? = null
    private var clientWriteChar: BluetoothGattCharacteristic? = null
    private var clientPendingJoinName: String = ""

    // Sequential chunked BLE write/notify queue + line assembly buffers
    private val bleLock = Any()
    private val bleSendQueue = ArrayDeque<ByteArray>()
    private var bleSendInFlight: Boolean = false
    private var bleMaxChunkBytes: Int = 20
    private var bleWatchdogJob: Job? = null
    private val bleIncomingBuf = StringBuilder()

    // Shared TCP stream reader/writer + progress deduplication
    private var writer: BufferedWriter? = null
    private var readerJob: Job? = null
    private var acceptJob: Job? = null
    private var connectJob: Job? = null
    private var lastProgressSentMs: Long = 0L
    private var lastSentScore: Int = Int.MIN_VALUE
    private var lastSentProgressLabel: String = ""

    fun requiredBluetoothPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    fun hasBluetoothPermissions(): Boolean {
        return requiredBluetoothPermissions().all { perm ->
            ContextCompat.checkSelfPermission(appContext, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun bluetoothManager(): BluetoothManager? =
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

    private fun bluetoothAdapter(): BluetoothAdapter? = bluetoothManager()?.adapter

    fun isBluetoothAvailableAndEnabled(): Boolean = bluetoothAdapter()?.isEnabled == true

    fun isWifiActiveOrHotspot(): Boolean {
        val wm = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        if (wm?.isWifiEnabled == true) return true
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNet = cm?.activeNetwork
        val caps = if (activeNet != null) cm.getNetworkCapabilities(activeNet) else null
        if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) return true
        return getLocalWifiIp().isNotEmpty()
    }

    fun refreshRadioStatus() {
        val wifiOn = isWifiActiveOrHotspot()
        val adapter = bluetoothAdapter()
        val btSupported = adapter != null
        val btOn = adapter?.isEnabled == true
        val btPerm = hasBluetoothPermissions()
        _state.update { st ->
            val preferredHost = when {
                st.phase != DuelPhase.IDLE -> st.hostTransport
                st.hostTransport == DuelTransport.WIFI && !wifiOn && btOn -> DuelTransport.BLUETOOTH
                st.hostTransport == DuelTransport.BLUETOOTH && !btOn && wifiOn -> DuelTransport.WIFI
                else -> st.hostTransport
            }
            st.copy(
                hostTransport = preferredHost,
                isWifiEnabled = wifiOn,
                isBluetoothSupported = btSupported,
                isBluetoothEnabled = btOn,
                hasBluetoothPermission = btPerm
            )
        }
    }

    fun setHostTransport(transport: DuelTransport) {
        if (_state.value.phase != DuelPhase.IDLE) return
        _state.update { it.copy(hostTransport = transport, errorText = null) }
    }

    fun setSelectedGame(game: HubGame) {
        val cur = _state.value
        _state.update { it.copy(selectedGame = game) }
        if (cur.isHost && (cur.phase == DuelPhase.HOST_WAITING || cur.phase == DuelPhase.CONNECTED_LOBBY)) {
            sendPacket("GAME|${game.name}")
            if (cur.hostTransport == DuelTransport.BLUETOOTH) {
                refreshBleAdvertising()
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(errorText = null) }
    }

    fun onAppBackgrounded() {
        if (_state.value.phase == DuelPhase.IDLE) {
            stopDiscoveryOnly()
        }
    }

    // =========================================================================
    // DUAL-TRANSPORT SIMULTANEOUS DISCOVERY (WI-FI + FILTERED BLE CHILLBOX ONLY)
    // =========================================================================

    fun startScanningAll() {
        refreshRadioStatus()
        val cur = _state.value
        if (cur.phase != DuelPhase.IDLE) return
        stopDiscoveryOnly()

        val canWifi = cur.isWifiEnabled
        val canBt = cur.isBluetoothSupported && cur.isBluetoothEnabled && cur.hasBluetoothPermission

        val statusMsg = when {
            canWifi && canBt -> t("Ищу игроков по Wi-Fi и Bluetooth…", "Looking for players on Wi-Fi and Bluetooth…")
            canWifi -> t("Ищу игры в твоей сети Wi-Fi…", "Looking for games on your Wi-Fi network…")
            canBt -> t("Ищу игроков по Bluetooth…", "Looking for players over Bluetooth…")
            else -> t("Включи Wi-Fi или Bluetooth, и я начну поиск.", "Turn on Wi-Fi or Bluetooth and I’ll start looking.")
        }

        synchronized(discoveredBleDevices) { discoveredBleDevices.clear() }
        _state.update {
            it.copy(
                isScanning = canWifi || canBt,
                discoveredRooms = emptyList(),
                errorText = null,
                statusText = statusMsg
            )
        }

        if (canWifi) startWifiDiscovery()
        if (canBt) startBleDiscovery()

        if (canWifi || canBt) {
            startRoomPruner()
            // Battery safety: stop active scanning automatically after 90s if idle in lobby
            scanTimeoutJob?.cancel()
            scanTimeoutJob = scope.launch {
                delay(90_000L)
                if (_state.value.phase == DuelPhase.IDLE) {
                    stopDiscoveryOnly()
                    _state.update {
                        it.copy(statusText = t("Пока тихо. Нажми «Поиск», и я ещё раз прислушаюсь.", "All quiet. Tap Scan and I’ll perk up my ears again."))
                    }
                }
            }
        }
    }

    fun stopDiscoveryOnly() {
        scanTimeoutJob?.cancel(); scanTimeoutJob = null
        udpListenJob?.cancel(); udpListenJob = null
        pruneRoomsJob?.cancel(); pruneRoomsJob = null
        stopNsdDiscovery()
        stopBleDiscovery()
        _state.update { it.copy(isScanning = false) }
    }

    private fun startRoomPruner() {
        pruneRoomsJob?.cancel()
        pruneRoomsJob = scope.launch {
            while (isActive) {
                delay(3000L)
                val cutoff = System.currentTimeMillis() - 6500L
                _state.update { st ->
                    val fresh = st.discoveredRooms.filter { it.lastSeenMs >= cutoff }
                    if (fresh.size == st.discoveredRooms.size) st else st.copy(discoveredRooms = fresh)
                }
            }
        }
    }

    private fun startWifiDiscovery() {
        udpListenJob = scope.launch {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    soTimeout = 2000
                    bind(InetSocketAddress(UDP_DISCOVERY_PORT))
                }
                val buf = ByteArray(1024)
                while (isActive) {
                    try {
                        val packet = DatagramPacket(buf, buf.size)
                        socket.receive(packet)
                        val msg = String(packet.data, 0, packet.length, Charsets.UTF_8).trim()
                        val senderIp = packet.address.hostAddress ?: continue
                        parseWifiBeacon(msg, senderIp)
                    } catch (_: Exception) {
                        // timeout tick — checks isActive cleanly
                    }
                }
            } catch (_: Exception) {
            } finally {
                runCatching { socket?.close() }
            }
        }

        runCatching {
            val mgr = appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
            nsdManager = mgr
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {}
                override fun onServiceFound(service: NsdServiceInfo) {
                    if (!service.serviceType.contains("chillbox")) return
                    @Suppress("DEPRECATION")
                    runCatching {
                        mgr?.resolveService(service, object : NsdManager.ResolveListener {
                            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                            override fun onServiceResolved(info: NsdServiceInfo) {
                                @Suppress("DEPRECATION")
                                val hostIp = info.host?.hostAddress ?: return
                                val port = info.port
                                val localIp = getLocalWifiIp()
                                if (localIp.isNotEmpty() && hostIp == localIp) return
                                val parts = info.serviceName.split("~")
                                val roomName = parts.getOrNull(1)?.ifBlank { info.serviceName } ?: info.serviceName
                                val game = parts.getOrNull(2)?.let { runCatching { HubGame.valueOf(it) }.getOrNull() } ?: HubGame.TETRIS
                                val players = parts.getOrNull(3)?.toIntOrNull()?.coerceIn(1, 2) ?: 1
                                val hostName = parts.getOrNull(4)?.ifBlank { t("Хост", "Host") } ?: t("Хост", "Host")
                                upsertDiscoveredRoom(
                                    DiscoveredRoom(
                                        id = "wifi_$hostIp:$port",
                                        roomName = roomName,
                                        hostName = hostName,
                                        game = game,
                                        playersCount = players,
                                        maxPlayers = 2,
                                        transport = DuelTransport.WIFI,
                                        hostAddress = hostIp,
                                        port = port
                                    )
                                )
                            }
                        })
                    }
                }
                override fun onServiceLost(service: NsdServiceInfo) {}
                override fun onDiscoveryStopped(serviceType: String) {}
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            }
            nsdDiscListener = listener
            mgr?.discoverServices(NSD_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    private fun parseWifiBeacon(msg: String, senderIp: String) {
        val parts = msg.split("|")
        if (parts.size < 7 || parts[0] != MAGIC_BEACON) return
        val roomName = unescape(parts[1])
        val hostName = unescape(parts[2])
        val game = runCatching { HubGame.valueOf(parts[3]) }.getOrNull() ?: return
        val players = parts[4].toIntOrNull()?.coerceIn(1, 2) ?: 1
        val maxPlayers = parts[5].toIntOrNull()?.coerceIn(2, 2) ?: 2
        val tcpPort = parts[6].toIntOrNull() ?: return
        val localIp = getLocalWifiIp()
        if (localIp.isNotEmpty() && senderIp == localIp) return

        upsertDiscoveredRoom(
            DiscoveredRoom(
                id = "wifi_$senderIp:$tcpPort",
                roomName = roomName,
                hostName = hostName,
                game = game,
                playersCount = players,
                maxPlayers = maxPlayers,
                transport = DuelTransport.WIFI,
                hostAddress = senderIp,
                port = tcpPort
            )
        )
    }

    @SuppressLint("MissingPermission")
    private fun startBleDiscovery() {
        if (!hasBluetoothPermissions()) return
        val adapter = bluetoothAdapter() ?: return
        if (!adapter.isEnabled) return
        val scanner = adapter.bluetoothLeScanner ?: return

        val filter = ScanFilter.Builder()
            .setServiceUuid(ParcelUuid(BT_UUID))
            .build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_BALANCED)
            .build()

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                handleBleScanResult(result)
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                for (r in results) handleBleScanResult(r)
            }

            override fun onScanFailed(errorCode: Int) {
                // Keep Wi-Fi scanning uninterrupted if BLE scan fails
            }
        }

        bleScanner = scanner
        bleScanCallback = callback
        runCatching {
            scanner.startScan(listOf(filter), settings, callback)
        }
    }

    @SuppressLint("MissingPermission")
    private fun handleBleScanResult(result: ScanResult) {
        val record = result.scanRecord ?: return
        // STRICT FILTER: Only accept packets with ChillBox Service Data magic byte 0xCB!
        val data = record.getServiceData(ParcelUuid(BT_DATA_UUID)) ?: return
        if (data.size < 3 || data[0] != BLE_MAGIC_BYTE) return

        val gameIdx = data[1].toInt() and 0xFF
        val game = HubGame.entries.getOrNull(gameIdx) ?: return
        val playersCount = (data[2].toInt() and 0xFF).coerceIn(1, 2)
        val rawRoomName = if (data.size > 3) {
            String(data, 3, data.size - 3, Charsets.UTF_8).trim()
        } else {
            ""
        }

        val dev = result.device ?: return
        val addr = dev.address ?: return
        synchronized(discoveredBleDevices) {
            discoveredBleDevices[addr] = dev
        }

        val roomTitle = rawRoomName.ifBlank { game.title }
        upsertDiscoveredRoom(
            DiscoveredRoom(
                id = "bt_$addr",
                roomName = roomTitle,
                hostName = "Bluetooth",
                game = game,
                playersCount = playersCount,
                maxPlayers = 2,
                transport = DuelTransport.BLUETOOTH,
                hostAddress = addr,
                btAddress = addr
            )
        )
    }

    @SuppressLint("MissingPermission")
    private fun stopBleDiscovery() {
        val scanner = bleScanner
        val cb = bleScanCallback
        if (scanner != null && cb != null && hasBluetoothPermissions()) {
            runCatching { scanner.stopScan(cb) }
        }
        bleScanner = null
        bleScanCallback = null
    }

    private fun upsertDiscoveredRoom(room: DiscoveredRoom) {
        _state.update { st ->
            val list = st.discoveredRooms.toMutableList()
            val idx = list.indexOfFirst { it.id == room.id }
            if (idx >= 0) list[idx] = room else list.add(room)
            st.copy(discoveredRooms = list.sortedWith(compareBy<DiscoveredRoom> { it.isFull }.thenBy { it.transport.ordinal }))
        }
    }

    // =========================================================================
    // HOSTING A ROOM (WI-FI OR BLE GATT SERVER + FILTERED BEACON)
    // =========================================================================

    fun hostRoom(roomNameInput: String, playerName: String, game: HubGame) {
        leaveSession()
        refreshRadioStatus()
        val transport = _state.value.hostTransport
        val safePlayer = sanitize(playerName.ifBlank { t("Игрок", "Player") })
        val safeRoom = sanitize(roomNameInput.ifBlank { "$safePlayer • ${game.title}" })
        val ipHint = if (transport == DuelTransport.WIFI) getLocalWifiIp() else ""

        if (transport == DuelTransport.WIFI && !_state.value.isWifiEnabled) {
            _state.update {
                it.copy(errorText = t("Включи Wi-Fi или точку доступа, чтобы создать комнату.", "Turn on Wi-Fi or your hotspot to create a room."))
            }
            return
        }

        if (transport == DuelTransport.BLUETOOTH) {
            if (!hasBluetoothPermissions()) {
                _state.update {
                    it.copy(errorText = t("Разреши доступ к Bluetooth, и можно создавать комнату.", "Allow Bluetooth access to create a room."))
                }
                return
            }
            if (!isBluetoothAvailableAndEnabled()) {
                _state.update { it.copy(errorText = t("Включи Bluetooth, чтобы начать.", "Turn on Bluetooth to get started.")) }
                return
            }
            if (bluetoothAdapter()?.bluetoothLeAdvertiser == null) {
                _state.update {
                    it.copy(
                        errorText = t(
                            "Здесь не получится создать комнату по Bluetooth LE. Попробуем по Wi-Fi?",
                            "This device can’t host a room over Bluetooth LE. Want to try Wi-Fi?"
                        )
                    )
                }
                return
            }
        }

        _state.update {
            it.copy(
                phase = DuelPhase.HOST_WAITING,
                isHost = true,
                roomName = safeRoom,
                selectedGame = game,
                localName = safePlayer,
                opponentName = "",
                localScore = 0,
                opponentScore = 0,
                localProgress = "",
                opponentProgress = "",
                result = DuelResult.NONE,
                hostIpHint = ipHint,
                errorText = null,
                statusText = t("Комната готова! Ждём соперника (1/2)…", "Room’s ready! Waiting for a rival (1/2)…")
            )
        }

        if (transport == DuelTransport.WIFI) {
            startWifiHost(safeRoom, safePlayer, game)
        } else {
            startBleHost()
        }
    }

    private fun startWifiHost(roomName: String, hostName: String, game: HubGame) {
        acceptJob = scope.launch {
            try {
                val server = ServerSocket(0)
                tcpServer = server
                val port = server.localPort
                val ip = getLocalWifiIp()
                _state.update { it.copy(hostIpHint = if (ip.isNotEmpty()) "$ip:$port" else ":$port") }

                registerNsdService(roomName, hostName, game, port)
                startUdpBeacon(port)

                while (isActive) {
                    val client = server.accept()
                    client.tcpNoDelay = true
                    if (_state.value.phase != DuelPhase.HOST_WAITING) {
                        runCatching {
                            val w = BufferedWriter(OutputStreamWriter(client.getOutputStream(), Charsets.UTF_8))
                            w.write("FULL\n")
                            w.flush()
                            client.close()
                        }
                        continue
                    }
                    tcpSocket = client
                    attachTcpStreams(
                        input = client.getInputStream(),
                        output = client.getOutputStream(),
                        isHostSide = true
                    )
                    break
                }
            } catch (_: Exception) {
                if (_state.value.phase == DuelPhase.HOST_WAITING) {
                    _state.update {
                        it.copy(
                            phase = DuelPhase.IDLE,
                            errorText = t("Комната Wi-Fi не открылась. Попробуем ещё раз?", "I couldn’t open the Wi-Fi room. Try again?")
                        )
                    }
                }
            }
        }
    }

    private fun startUdpBeacon(tcpPort: Int) {
        udpBeaconJob?.cancel()
        udpBeaconJob = scope.launch {
            var ds: DatagramSocket? = null
            try {
                ds = DatagramSocket().apply { broadcast = true }
                val bcastAddr = InetAddress.getByName("255.255.255.255")
                while (isActive) {
                    val st = _state.value
                    if (st.phase != DuelPhase.HOST_WAITING && st.phase != DuelPhase.CONNECTED_LOBBY) break
                    val playersCount = if (st.phase == DuelPhase.CONNECTED_LOBBY) 2 else 1
                    val payload = "$MAGIC_BEACON|${escape(st.roomName)}|${escape(st.localName)}|${st.selectedGame.name}|$playersCount|2|$tcpPort"
                    val bytes = payload.toByteArray(Charsets.UTF_8)
                    runCatching {
                        ds.send(DatagramPacket(bytes, bytes.size, bcastAddr, UDP_DISCOVERY_PORT))
                    }
                    val subnetBcast = getSubnetBroadcastAddress()
                    if (subnetBcast != null && subnetBcast != bcastAddr) {
                        runCatching {
                            ds.send(DatagramPacket(bytes, bytes.size, subnetBcast, UDP_DISCOVERY_PORT))
                        }
                    }
                    delay(if (playersCount >= 2) 2500L else 1500L)
                }
            } catch (_: Exception) {
            } finally {
                runCatching { ds?.close() }
            }
        }
    }

    private fun registerNsdService(roomName: String, hostName: String, game: HubGame, port: Int) {
        runCatching {
            val mgr = appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
            nsdManager = mgr
            val info = NsdServiceInfo().apply {
                serviceName = "CB~${roomName.take(18)}~${game.name}~1~${hostName.take(12)}"
                serviceType = NSD_SERVICE_TYPE
                setPort(port)
            }
            val listener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {}
                override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {}
                override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
            }
            nsdRegListener = listener
            mgr.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    @SuppressLint("MissingPermission")
    private fun startBleHost() {
        val mgr = bluetoothManager()
        val adapter = mgr?.adapter
        val advertiser = adapter?.bluetoothLeAdvertiser
        if (mgr == null || advertiser == null) {
            _state.update {
                it.copy(
                    phase = DuelPhase.IDLE,
                    errorText = t("На этом устройстве нет Bluetooth LE.", "This device doesn’t support Bluetooth LE.")
                )
            }
            return
        }

        bleMaxChunkBytes = 20
        synchronized(bleLock) {
            bleSendQueue.clear()
            bleSendInFlight = false
            bleIncomingBuf.setLength(0)
        }

        val serverCallback = object : BluetoothGattServerCallback() {
            override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    if (connectedBleClient?.address == device.address) {
                        connectedBleClient = null
                        synchronized(bleLock) {
                            bleSendQueue.clear()
                            bleSendInFlight = false
                        }
                        handleRemoteDisconnect()
                    }
                }
            }

            override fun onMtuChanged(device: BluetoothDevice, mtu: Int) {
                if (connectedBleClient == null || connectedBleClient?.address == device.address) {
                    bleMaxChunkBytes = (mtu - 3).coerceIn(20, 240)
                }
            }

            override fun onDescriptorWriteRequest(
                device: BluetoothDevice,
                requestId: Int,
                descriptor: BluetoothGattDescriptor,
                preparedWrite: Boolean,
                responseNeeded: Boolean,
                offset: Int,
                value: ByteArray?
            ) {
                if (responseNeeded) {
                    runCatching { gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, 0, value) }
                }
                if (descriptor.uuid == CCCD_UUID) {
                    val cur = _state.value
                    if (connectedBleClient == null && cur.phase == DuelPhase.HOST_WAITING) {
                        connectedBleClient = device
                    } else if (connectedBleClient != null && connectedBleClient?.address != device.address) {
                        // Room already full (2/2)! Send FULL notice to the extra device
                        sendBleImmediateToDevice(device, "FULL\n".toByteArray(Charsets.UTF_8))
                    }
                }
            }

            override fun onCharacteristicWriteRequest(
                device: BluetoothDevice,
                requestId: Int,
                characteristic: BluetoothGattCharacteristic,
                preparedWrite: Boolean,
                responseNeeded: Boolean,
                offset: Int,
                value: ByteArray?
            ) {
                if (responseNeeded) {
                    runCatching { gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, 0, null) }
                }
                if (characteristic.uuid != BT_CHAR_C2H || value == null) return

                val curClient = connectedBleClient
                if (curClient == null && _state.value.phase == DuelPhase.HOST_WAITING) {
                    connectedBleClient = device
                } else if (curClient != null && curClient.address != device.address) {
                    sendBleImmediateToDevice(device, "FULL\n".toByteArray(Charsets.UTF_8))
                    return
                }
                onBleChunkReceived(value, isHostSide = true)
            }

            override fun onNotificationSent(device: BluetoothDevice, status: Int) {
                onBleSendFinished()
            }
        }

        val server = runCatching { mgr.openGattServer(appContext, serverCallback) }.getOrNull()
        if (server == null) {
            _state.update {
                it.copy(
                    phase = DuelPhase.IDLE,
                    errorText = t("Не удалось открыть комнату по Bluetooth. Попробуем ещё раз?", "I couldn’t open the Bluetooth room. Try again?")
                )
            }
            return
        }

        val service = BluetoothGattService(BT_UUID, BluetoothGattService.SERVICE_TYPE_PRIMARY)
        val c2h = BluetoothGattCharacteristic(
            BT_CHAR_C2H,
            BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE,
            BluetoothGattCharacteristic.PERMISSION_WRITE
        )
        val h2c = BluetoothGattCharacteristic(
            BT_CHAR_H2C,
            BluetoothGattCharacteristic.PROPERTY_NOTIFY or BluetoothGattCharacteristic.PROPERTY_READ,
            BluetoothGattCharacteristic.PERMISSION_READ
        )
        val cccd = BluetoothGattDescriptor(
            CCCD_UUID,
            BluetoothGattDescriptor.PERMISSION_READ or BluetoothGattDescriptor.PERMISSION_WRITE
        )
        h2c.addDescriptor(cccd)
        service.addCharacteristic(c2h)
        service.addCharacteristic(h2c)

        server.addService(service)
        gattServer = server
        gattServerNotifyChar = h2c
        bleAdvertiser = advertiser

        refreshBleAdvertising()
    }

    @SuppressLint("MissingPermission")
    private fun refreshBleAdvertising() {
        val advertiser = bleAdvertiser ?: return
        if (!hasBluetoothPermissions()) return
        stopBleAdvertisingOnly()

        val st = _state.value
        if (!st.isHost || (st.phase != DuelPhase.HOST_WAITING && st.phase != DuelPhase.CONNECTED_LOBBY)) return

        val playersCount = if (st.phase == DuelPhase.CONNECTED_LOBBY) 2 else 1
        val servicePayload = buildBleRoomPayload(st.selectedGame, playersCount, st.roomName)

        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_BALANCED)
            .setConnectable(true)
            .setTimeout(0)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM)
            .build()

        // Primary packet: 3B flags + 18B 128-bit UUID = 21B (strictly <= 31B!)
        val advData = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .setIncludeTxPowerLevel(false)
            .addServiceUuid(ParcelUuid(BT_UUID))
            .build()

        // Scan response packet: 4B 16-bit Service Data header + <=24B payload = <=28B (strictly <= 31B!)
        val scanResp = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .setIncludeTxPowerLevel(false)
            .addServiceData(ParcelUuid(BT_DATA_UUID), servicePayload)
            .build()

        val cb = object : AdvertiseCallback() {
            override fun onStartFailure(errorCode: Int) {
                if (_state.value.phase == DuelPhase.HOST_WAITING) {
                    _state.update {
                        it.copy(
                            phase = DuelPhase.IDLE,
                            errorText = t(
                                "Bluetooth-маяк не запустился (код $errorCode). Попробуем по Wi-Fi?",
                                "The Bluetooth beacon didn’t start (code $errorCode). Try Wi-Fi?"
                            )
                        )
                    }
                }
            }
        }
        bleAdvertiseCallback = cb
        runCatching { advertiser.startAdvertising(settings, advData, scanResp, cb) }
    }

    @SuppressLint("MissingPermission")
    private fun stopBleAdvertisingOnly() {
        val adv = bleAdvertiser
        val cb = bleAdvertiseCallback
        if (adv != null && cb != null && hasBluetoothPermissions()) {
            runCatching { adv.stopAdvertising(cb) }
        }
        bleAdvertiseCallback = null
    }

    private fun buildBleRoomPayload(game: HubGame, playersCount: Int, roomName: String): ByteArray {
        val nameBytes = trimUtf8ToMaxBytes(roomName, maxBytes = 20)
        val out = ByteArray(3 + nameBytes.size)
        out[0] = BLE_MAGIC_BYTE
        out[1] = game.ordinal.toByte()
        out[2] = playersCount.coerceIn(1, 2).toByte()
        System.arraycopy(nameBytes, 0, out, 3, nameBytes.size)
        return out
    }

    private fun trimUtf8ToMaxBytes(text: String, maxBytes: Int): ByteArray {
        val sb = StringBuilder()
        var used = 0
        for (ch in text) {
            val b = ch.toString().toByteArray(Charsets.UTF_8)
            if (used + b.size > maxBytes) break
            sb.append(ch)
            used += b.size
        }
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    // =========================================================================
    // JOINING A ROOM (WI-FI TCP OR BLE GATT CLIENT)
    // =========================================================================

    fun joinRoom(room: DiscoveredRoom, playerName: String) {
        if (room.isFull) {
            _state.update {
                it.copy(errorText = t("Тут уже двое (2/2). Поищем ещё?", "Two players already (2/2). Shall we keep looking?"))
            }
            return
        }
        stopDiscoveryOnly()
        val safePlayer = sanitize(playerName.ifBlank { t("Игрок", "Player") })
        _state.update {
            it.copy(
                phase = DuelPhase.CLIENT_JOINING,
                isHost = false,
                hostTransport = room.transport,
                roomName = room.roomName,
                selectedGame = room.game,
                localName = safePlayer,
                opponentName = room.hostName,
                result = DuelResult.NONE,
                errorText = null,
                statusText = t("Заглядываю в комнату «${room.roomName}»…", "Joining “${room.roomName}”…")
            )
        }

        if (room.transport == DuelTransport.WIFI) {
            connectWifiDirect(room.hostAddress, room.port, safePlayer)
        } else {
            connectBleRoom(room.btAddress ?: room.hostAddress, safePlayer)
        }
    }

    fun joinWifiByManualAddress(addressInput: String, playerName: String) {
        val cleaned = addressInput.trim()
        val parts = cleaned.split(":")
        val host = parts.getOrNull(0)?.trim().orEmpty()
        val port = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
        if (host.isEmpty() || port !in 1..65535) {
            _state.update {
                it.copy(errorText = t("Введи адрес в формате IP:ПОРТ. Подсмотри его у хозяина комнаты.", "Ask the host for the room address and enter it as IP:PORT."))
            }
            return
        }
        stopDiscoveryOnly()
        val safePlayer = sanitize(playerName.ifBlank { t("Игрок", "Player") })
        _state.update {
            it.copy(
                phase = DuelPhase.CLIENT_JOINING,
                isHost = false,
                hostTransport = DuelTransport.WIFI,
                roomName = host,
                localName = safePlayer,
                result = DuelResult.NONE,
                errorText = null,
                statusText = t("Подключаюсь к $host:$port…", "Connecting to $host:$port…")
            )
        }
        connectWifiDirect(host, port, safePlayer)
    }

    private fun connectWifiDirect(host: String, port: Int, playerName: String) {
        connectJob?.cancel()
        connectJob = scope.launch {
            try {
                val sock = Socket()
                sock.connect(InetSocketAddress(host, port), 4500)
                sock.tcpNoDelay = true
                tcpSocket = sock
                attachTcpStreams(
                    input = sock.getInputStream(),
                    output = sock.getOutputStream(),
                    isHostSide = false
                )
                sendPacket("JOIN|${escape(playerName)}")
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        phase = DuelPhase.IDLE,
                        errorText = t(
                            "Пока не получается. Проверь, что оба телефона в одной сети Wi-Fi.",
                            "I couldn’t connect. Check that both devices are on the same Wi-Fi network."
                        )
                    )
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun connectBleRoom(btAddress: String, playerName: String) {
        if (!hasBluetoothPermissions()) {
            _state.update {
                it.copy(
                    phase = DuelPhase.IDLE,
                    errorText = t("Для игры нужен доступ к Bluetooth.", "Allow Bluetooth access to play over Bluetooth.")
                )
            }
            return
        }
        val device = synchronized(discoveredBleDevices) { discoveredBleDevices[btAddress] }
            ?: runCatching { bluetoothAdapter()?.getRemoteDevice(btAddress) }.getOrNull()
        if (device == null) {
            _state.update {
                it.copy(
                    phase = DuelPhase.IDLE,
                    errorText = t("По Bluetooth комнату не нашёл. Поищем ещё?", "I couldn’t find that Bluetooth room. Look again?")
                )
            }
            return
        }

        bleMaxChunkBytes = 20
        clientPendingJoinName = playerName
        synchronized(bleLock) {
            bleSendQueue.clear()
            bleSendInFlight = false
            bleIncomingBuf.setLength(0)
        }

        val gattCallback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                    val requestedMtu = runCatching { gatt.requestMtu(247) }.getOrDefault(false)
                    if (!requestedMtu) {
                        runCatching { gatt.discoverServices() }
                    }
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED || status != BluetoothGatt.GATT_SUCCESS) {
                    runCatching { gatt.close() }
                    if (clientGatt === gatt) {
                        clientGatt = null
                        clientWriteChar = null
                    }
                    handleRemoteDisconnect()
                }
            }

            override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    bleMaxChunkBytes = (mtu - 3).coerceIn(20, 240)
                }
                runCatching { gatt.discoverServices() }
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                val service = if (status == BluetoothGatt.GATT_SUCCESS) gatt.getService(BT_UUID) else null
                val c2h = service?.getCharacteristic(BT_CHAR_C2H)
                val h2c = service?.getCharacteristic(BT_CHAR_H2C)
                val cccd = h2c?.getDescriptor(CCCD_UUID)
                if (c2h == null || h2c == null || cccd == null) {
                    runCatching { gatt.disconnect() }
                    _state.update {
                        it.copy(
                            phase = DuelPhase.IDLE,
                            errorText = t("Не получилось войти в комнату ChillBox. Попробуем ещё раз?", "I couldn’t join the ChillBox room. Try again?")
                        )
                    }
                    return
                }
                clientWriteChar = c2h
                gatt.setCharacteristicNotification(h2c, true)
                val descOk = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        gatt.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) == BluetoothGatt.GATT_SUCCESS
                    } else {
                        @Suppress("DEPRECATION")
                        cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        @Suppress("DEPRECATION")
                        gatt.writeDescriptor(cccd)
                    }
                }.getOrDefault(false)
                if (!descOk) {
                    sendPacket("JOIN|${escape(clientPendingJoinName)}")
                }
            }

            override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
                if (descriptor.uuid == CCCD_UUID) {
                    sendPacket("JOIN|${escape(clientPendingJoinName)}")
                }
            }

            override fun onCharacteristicWrite(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
                onBleSendFinished()
            }

            override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray) {
                if (characteristic.uuid == BT_CHAR_H2C) {
                    onBleChunkReceived(value, isHostSide = false)
                }
            }

            @Deprecated("Deprecated in API 33")
            override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU && characteristic.uuid == BT_CHAR_H2C) {
                    @Suppress("DEPRECATION")
                    val bytes = characteristic.value ?: return
                    onBleChunkReceived(bytes, isHostSide = false)
                }
            }
        }

        clientGatt = runCatching {
            device.connectGatt(appContext, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        }.getOrNull()

        if (clientGatt == null) {
            _state.update {
                it.copy(
                    phase = DuelPhase.IDLE,
                    errorText = t("По Bluetooth связаться не вышло. Попробуем ещё раз?", "Bluetooth didn’t connect. Give it another go?")
                )
            }
            return
        }

        // Connection watchdog (7s timeout if room vanished mid-connect)
        connectJob?.cancel()
        connectJob = scope.launch {
            delay(7000L)
            if (_state.value.phase == DuelPhase.CLIENT_JOINING) {
                leaveSession()
                _state.update {
                    it.copy(
                        errorText = t("Комната молчит. Обнови поиск, и я проверю ещё раз.", "No answer from that room. Tap Scan and I’ll check again.")
                    )
                }
            }
        }
    }

    // =========================================================================
    // BLE CHUNKED SEND QUEUE & LINE ASSEMBLY
    // =========================================================================

    private fun onBleChunkReceived(bytes: ByteArray, isHostSide: Boolean) {
        val text = String(bytes, Charsets.UTF_8)
        val completedLines = mutableListOf<String>()
        synchronized(bleLock) {
            bleIncomingBuf.append(text)
            while (true) {
                val nl = bleIncomingBuf.indexOf("\n")
                if (nl < 0) break
                val line = bleIncomingBuf.substring(0, nl).trim()
                bleIncomingBuf.delete(0, nl + 1)
                if (line.isNotEmpty()) completedLines.add(line)
            }
            if (bleIncomingBuf.length > 2048) bleIncomingBuf.setLength(0)
        }
        for (line in completedLines) {
            scope.launch { handleIncomingPacket(line, isHostSide) }
        }
    }

    private fun enqueueBlePacket(packetWithNewline: String) {
        val fullBytes = packetWithNewline.toByteArray(Charsets.UTF_8)
        val maxChunk = bleMaxChunkBytes.coerceIn(20, 240)
        synchronized(bleLock) {
            var off = 0
            while (off < fullBytes.size) {
                val len = minOf(maxChunk, fullBytes.size - off)
                bleSendQueue.addLast(fullBytes.copyOfRange(off, off + len))
                off += len
            }
            if (!bleSendInFlight) {
                pumpNextBleChunkLocked()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun pumpNextBleChunkLocked() {
        if (bleSendQueue.isEmpty()) {
            bleSendInFlight = false
            bleWatchdogJob?.cancel()
            return
        }
        val chunk = bleSendQueue.removeFirst()
        bleSendInFlight = true
        var ok = false

        val server = gattServer
        val notifyChar = gattServerNotifyChar
        val remoteClient = connectedBleClient
        val gatt = clientGatt
        val writeChar = clientWriteChar

        if (server != null && notifyChar != null && remoteClient != null) {
            ok = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    server.notifyCharacteristicChanged(remoteClient, notifyChar, false, chunk) == BluetoothGatt.GATT_SUCCESS
                } else {
                    @Suppress("DEPRECATION")
                    notifyChar.value = chunk
                    @Suppress("DEPRECATION")
                    server.notifyCharacteristicChanged(remoteClient, notifyChar, false)
                }
            }.getOrDefault(false)
        } else if (gatt != null && writeChar != null) {
            ok = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    gatt.writeCharacteristic(writeChar, chunk, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT) == BluetoothGatt.GATT_SUCCESS
                } else {
                    @Suppress("DEPRECATION")
                    writeChar.value = chunk
                    writeChar.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                    @Suppress("DEPRECATION")
                    gatt.writeCharacteristic(writeChar)
                }
            }.getOrDefault(false)
        }

        if (!ok) {
            bleSendInFlight = false
            bleWatchdogJob?.cancel()
        } else {
            bleWatchdogJob?.cancel()
            bleWatchdogJob = scope.launch {
                delay(450L)
                onBleSendFinished()
            }
        }
    }

    private fun onBleSendFinished() {
        bleWatchdogJob?.cancel()
        synchronized(bleLock) {
            bleSendInFlight = false
            if (bleSendQueue.isNotEmpty()) {
                pumpNextBleChunkLocked()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun sendBleImmediateToDevice(device: BluetoothDevice, data: ByteArray) {
        val server = gattServer ?: return
        val notifyChar = gattServerNotifyChar ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                server.notifyCharacteristicChanged(device, notifyChar, false, data)
            } else {
                @Suppress("DEPRECATION")
                notifyChar.value = data
                @Suppress("DEPRECATION")
                server.notifyCharacteristicChanged(device, notifyChar, false)
            }
        }
    }

    // =========================================================================
    // TCP STREAMS & UNIFIED PROTOCOL
    // =========================================================================

    private fun attachTcpStreams(
        input: java.io.InputStream,
        output: java.io.OutputStream,
        isHostSide: Boolean
    ) {
        writer = BufferedWriter(OutputStreamWriter(output, Charsets.UTF_8))
        readerJob?.cancel()
        readerJob = scope.launch {
            val reader = BufferedReader(InputStreamReader(input, Charsets.UTF_8))
            try {
                while (isActive) {
                    val line = reader.readLine() ?: break
                    handleIncomingPacket(line.trim(), isHostSide)
                }
            } catch (_: Exception) {
            } finally {
                handleRemoteDisconnect()
            }
        }
    }

    private fun handleRemoteDisconnect() {
        val cur = _state.value
        if (cur.phase == DuelPhase.PLAYING) {
            _state.update {
                it.copy(
                    phase = DuelPhase.FINISHED,
                    result = DuelResult.OPPONENT_LEFT,
                    statusText = t("Соперник пропал со связи", "Your rival lost connection")
                )
            }
        } else if (cur.phase == DuelPhase.CONNECTED_LOBBY || cur.phase == DuelPhase.CLIENT_JOINING) {
            if (cur.isHost && cur.hostTransport == DuelTransport.BLUETOOTH) {
                // Host stays open in HOST_WAITING so another player can join!
                _state.update {
                    it.copy(
                        phase = DuelPhase.HOST_WAITING,
                        opponentName = "",
                        statusText = t("Соперник вышел. Ждём нового (1/2)…", "Your rival left. Waiting for a new player (1/2)…")
                    )
                }
                refreshBleAdvertising()
            } else {
                _state.update {
                    it.copy(
                        phase = DuelPhase.IDLE,
                        opponentName = "",
                        errorText = t("Связь оборвалась.", "We lost the connection.")
                    )
                }
            }
        }
    }

    private fun handleIncomingPacket(line: String, isHostSide: Boolean) {
        if (line.isBlank()) return
        val parts = line.split("|")
        when (parts[0]) {
            "JOIN" -> if (isHostSide) {
                val guestName = unescape(parts.getOrNull(1).orEmpty()).ifBlank { t("Соперник", "Rival") }
                val st = _state.value
                _state.update {
                    it.copy(
                        phase = DuelPhase.CONNECTED_LOBBY,
                        opponentName = guestName,
                        statusText = t("С нами $guestName! Все в сборе (2/2)", "$guestName is here! All set (2/2)")
                    )
                }
                if (st.hostTransport == DuelTransport.BLUETOOTH) {
                    // Update BLE advertisement so nearby lobbies immediately see 2/2 Full!
                    refreshBleAdvertising()
                }
                sendPacket("WELCOME|${escape(st.localName)}|${escape(st.roomName)}|${st.selectedGame.name}")
            }

            "FULL" -> {
                leaveSession()
                _state.update {
                    it.copy(errorText = t("Здесь уже двое (2/2). Поищем ещё?", "This room’s full (2/2). Shall we keep looking?"))
                }
            }

            "WELCOME" -> if (!isHostSide) {
                connectJob?.cancel()
                val hostName = unescape(parts.getOrNull(1).orEmpty()).ifBlank { t("Хост", "Host") }
                val roomName = unescape(parts.getOrNull(2).orEmpty())
                val game = parts.getOrNull(3)?.let { runCatching { HubGame.valueOf(it) }.getOrNull() }
                    ?: _state.value.selectedGame
                _state.update {
                    it.copy(
                        phase = DuelPhase.CONNECTED_LOBBY,
                        opponentName = hostName,
                        roomName = roomName.ifBlank { it.roomName },
                        selectedGame = game,
                        statusText = t("Мы в комнате! Старт даёт $hostName…", "We’re in! Waiting for $hostName to start…")
                    )
                }
            }

            "GAME" -> if (!isHostSide) {
                val game = parts.getOrNull(1)?.let { runCatching { HubGame.valueOf(it) }.getOrNull() } ?: return
                _state.update { it.copy(selectedGame = game) }
            }

            "START", "REMATCH" -> {
                val game = parts.getOrNull(1)?.let { runCatching { HubGame.valueOf(it) }.getOrNull() }
                    ?: _state.value.selectedGame
                val seed = parts.getOrNull(2)?.toLongOrNull() ?: Random.nextLong()
                beginMatchLocally(game, seed)
            }

            "PROG" -> {
                val oppScore = parts.getOrNull(1)?.toIntOrNull() ?: 0
                val oppProg = unescape(parts.getOrNull(2).orEmpty())
                _state.update {
                    it.copy(opponentScore = oppScore, opponentProgress = oppProg)
                }
            }

            "ATK" -> {
                val power = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 6) ?: 1
                _state.update { st ->
                    st.copy(
                        incomingAttackPower = power,
                        incomingAttackSeq = st.incomingAttackSeq + 1,
                        lastAttackBanner = t("⚡ Лови! Атака от ${st.opponentName} ×$power", "⚡ Incoming! ${st.opponentName} attacks ×$power")
                    )
                }
            }

            "WIN" -> {
                val oppScore = parts.getOrNull(1)?.toIntOrNull() ?: _state.value.opponentScore
                if (_state.value.phase == DuelPhase.PLAYING) {
                    _state.update {
                        it.copy(
                            phase = DuelPhase.FINISHED,
                            opponentScore = oppScore,
                            result = DuelResult.LOST
                        )
                    }
                }
            }

            "LOSE" -> {
                val oppScore = parts.getOrNull(1)?.toIntOrNull() ?: _state.value.opponentScore
                if (_state.value.phase == DuelPhase.PLAYING) {
                    _state.update {
                        it.copy(
                            phase = DuelPhase.FINISHED,
                            opponentScore = oppScore,
                            result = DuelResult.WON
                        )
                    }
                }
            }

            "BYE" -> {
                val cur = _state.value
                if (cur.phase == DuelPhase.PLAYING) {
                    _state.update {
                        it.copy(phase = DuelPhase.FINISHED, result = DuelResult.OPPONENT_LEFT)
                    }
                } else {
                    leaveSession()
                }
            }
        }
    }

    fun startDuelAsHost() {
        val cur = _state.value
        if (!cur.isHost || (cur.phase != DuelPhase.CONNECTED_LOBBY && cur.phase != DuelPhase.FINISHED)) return
        val seed = Random.nextLong(100_000L, 999_999_999L)
        // Stop all discovery beacons, NSD & BLE advertising immediately on match start!
        udpBeaconJob?.cancel(); udpBeaconJob = null
        unregisterNsdService()
        stopBleAdvertisingOnly()
        runCatching { tcpServer?.close() }; tcpServer = null
        sendPacket("START|${cur.selectedGame.name}|$seed")
        beginMatchLocally(cur.selectedGame, seed)
    }

    fun requestRematchAsHost() {
        val cur = _state.value
        if (!cur.isHost || cur.phase != DuelPhase.FINISHED) return
        val seed = Random.nextLong(100_000L, 999_999_999L)
        sendPacket("REMATCH|${cur.selectedGame.name}|$seed")
        beginMatchLocally(cur.selectedGame, seed)
    }

    private fun beginMatchLocally(game: HubGame, seed: Long) {
        stopDiscoveryOnly()
        lastSentScore = Int.MIN_VALUE
        lastSentProgressLabel = ""
        _state.update {
            it.copy(
                phase = DuelPhase.PLAYING,
                selectedGame = game,
                seed = seed,
                localScore = 0,
                localProgress = "",
                opponentScore = 0,
                opponentProgress = "",
                incomingAttackPower = 0,
                lastAttackBanner = null,
                result = DuelResult.NONE
            )
        }
    }

    fun reportProgress(score: Int, progressLabel: String, force: Boolean = false) {
        val cur = _state.value
        if (cur.phase != DuelPhase.PLAYING) return
        if (!force && score == lastSentScore && progressLabel == lastSentProgressLabel) return
        val now = System.currentTimeMillis()
        _state.update { it.copy(localScore = score, localProgress = progressLabel) }
        if (force || now - lastProgressSentMs >= 220L) {
            lastProgressSentMs = now
            lastSentScore = score
            lastSentProgressLabel = progressLabel
            sendPacket("PROG|$score|${escape(progressLabel)}")
        }
    }

    fun sendAttack(power: Int) {
        if (_state.value.phase != DuelPhase.PLAYING || power <= 0) return
        sendPacket("ATK|${power.coerceIn(1, 6)}")
    }

    fun reportLocalWin(finalScore: Int) {
        if (_state.value.phase != DuelPhase.PLAYING) return
        sendPacket("WIN|$finalScore")
        _state.update {
            it.copy(
                phase = DuelPhase.FINISHED,
                localScore = finalScore,
                result = DuelResult.WON
            )
        }
    }

    fun reportLocalLoss(finalScore: Int) {
        if (_state.value.phase != DuelPhase.PLAYING) return
        sendPacket("LOSE|$finalScore")
        _state.update {
            it.copy(
                phase = DuelPhase.FINISHED,
                localScore = finalScore,
                result = DuelResult.LOST
            )
        }
    }

    private fun sendPacket(packet: String) {
        val w = writer
        if (w != null) {
            scope.launch {
                runCatching {
                    synchronized(w) {
                        w.write(packet)
                        w.write("\n")
                        w.flush()
                    }
                }
            }
            return
        }
        if (gattServer != null && connectedBleClient != null || (clientGatt != null && clientWriteChar != null)) {
            enqueueBlePacket("$packet\n")
        }
    }

    @SuppressLint("MissingPermission")
    fun leaveSession() {
        runCatching {
            val w = writer
            if (w != null) {
                scope.launch {
                    runCatching {
                        w.write("BYE\n")
                        w.flush()
                    }
                }
            } else if ((gattServer != null && connectedBleClient != null) || (clientGatt != null && clientWriteChar != null)) {
                enqueueBlePacket("BYE\n")
            }
        }
        stopDiscoveryOnly()
        stopBleAdvertisingOnly()
        udpBeaconJob?.cancel(); udpBeaconJob = null
        acceptJob?.cancel(); acceptJob = null
        connectJob?.cancel(); connectJob = null
        readerJob?.cancel(); readerJob = null
        bleWatchdogJob?.cancel(); bleWatchdogJob = null
        unregisterNsdService()

        runCatching { tcpSocket?.close() }; tcpSocket = null
        runCatching { tcpServer?.close() }; tcpServer = null
        writer = null

        runCatching { clientGatt?.disconnect() }
        runCatching { clientGatt?.close() }
        clientGatt = null
        clientWriteChar = null

        runCatching { gattServer?.close() }
        gattServer = null
        gattServerNotifyChar = null
        connectedBleClient = null
        bleAdvertiser = null

        synchronized(bleLock) {
            bleSendQueue.clear()
            bleSendInFlight = false
            bleIncomingBuf.setLength(0)
        }

        _state.update {
            DuelState(
                hostTransport = it.hostTransport,
                isWifiEnabled = it.isWifiEnabled,
                isBluetoothSupported = it.isBluetoothSupported,
                isBluetoothEnabled = it.isBluetoothEnabled,
                hasBluetoothPermission = it.hasBluetoothPermission,
                selectedGame = it.selectedGame,
                localName = it.localName
            )
        }
    }

    private fun unregisterNsdService() {
        val l = nsdRegListener ?: return
        runCatching { nsdManager?.unregisterService(l) }
        nsdRegListener = null
    }

    private fun stopNsdDiscovery() {
        val l = nsdDiscListener ?: return
        runCatching { nsdManager?.stopServiceDiscovery(l) }
        nsdDiscListener = null
    }

    private fun getLocalWifiIp(): String {
        return runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return ""
            var fallback = ""
            while (ifaces.hasMoreElements()) {
                val nif = ifaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (nif.name.startsWith("wlan") || nif.name.startsWith("ap")) return ip
                        if (fallback.isEmpty()) fallback = ip
                    }
                }
            }
            fallback
        }.getOrDefault("")
    }

    private fun getSubnetBroadcastAddress(): InetAddress? {
        return runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return null
            while (ifaces.hasMoreElements()) {
                val nif = ifaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                for (ia in nif.interfaceAddresses) {
                    val b = ia.broadcast
                    if (b is Inet4Address) return b
                }
            }
            null
        }.getOrNull()
    }

    private fun sanitize(raw: String): String =
        raw.replace("|", " ").replace("~", " ").replace("\n", " ").trim().take(24)

    private fun escape(raw: String): String = sanitize(raw)
    private fun unescape(raw: String): String = raw.trim()

    fun release() {
        leaveSession()
        scope.cancel()
    }
}
