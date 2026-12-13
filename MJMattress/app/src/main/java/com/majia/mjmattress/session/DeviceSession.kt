package com.majia.mjmattress.session

import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import com.majia.mjmattress.app.AppNetwork
import com.majia.mjmattress.app.UserManager
import com.majia.mjmattress.log.MjLog
import com.majia.mjmattress.bluetooth.BleRssiDevice
import com.mattress.device.ConnectionState
import com.mattress.device.DeviceClient
import com.mattress.device.LinkEvent
import com.mattress.device.mqtt.MqttAuth
import com.mattress.device.mqtt.MqttPayloadFormat
import com.mattress.device.protocol.DeviceEvent
import com.mattress.device.protocol.FrameKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * 进程里一份 [DeviceClient]，界面共用这一份连接。
 * 近场和云端可以同时连着。信号已经较好就走蓝牙，变差让出后要重新保持才回来；MQTT 不可用时仍走蓝牙。
 * 要不要再连，由正在前台的界面决定。
 */
object DeviceSession {

    private const val TAG = "Ble"
    private const val BROKER = "tcp://47.107.92.138:11883"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var client: DeviceClient? = null
    private var scanJob: Job? = null
    private val scansFlow = MutableSharedFlow<ScanSighting>(extraBufferCapacity = 64)
    private val scanFailuresFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private var scanKey: String? = null
    private var scanToken = 0
    private val radioState = MutableStateFlow(false)
    private val channelState = MutableStateFlow(ChannelBoard())

    private var mqttMac: String? = null
    private var bleAddress: String = ""
    private var bleName: String = ""
    private var supportsBle = false
    private var supportsWifi = false
    private var latestRssi: Int? = null
    private var blePrefer = BlePrefer()
    private var sawBleRssi = false
    private var awaitBleSince: Long? = null
    private var droppedSince: Long? = null
    private var holdJob: Job? = null
    private var holdDue: Long? = null
    private var routeLog = ""

    var route: ControlRoute = ControlRoute.None
        private set
    var controllingDevice: BleRssiDevice? = null
        private set

    val scans: SharedFlow<ScanSighting> = scansFlow.asSharedFlow()
    val scanFailures: SharedFlow<Unit> = scanFailuresFlow.asSharedFlow()
    val radioOn: StateFlow<Boolean> = radioState.asStateFlow()
    val channels: StateFlow<ChannelBoard> = channelState.asStateFlow()
    val bleFrames get() = requireClient().ble.frames
    val mqttFrames get() = requireClient().mqtt.frames
    val bleEvents: SharedFlow<DeviceEvent>
        get() = requireClient().ble.events
    val bleLinkEvents: SharedFlow<LinkEvent>
        get() = requireClient().ble.linkEvents
    val mqttEvents: SharedFlow<DeviceEvent>
        get() = requireClient().mqtt.events
    val mqttLinkEvents: SharedFlow<LinkEvent>
        get() = requireClient().mqtt.linkEvents
    val otaMessages: SharedFlow<ByteArray>
        get() = requireClient().mqtt.otaMessages

    fun initializeContext(context: Context) {
        if (client != null) return
        val appContext = context.applicationContext
        val device = DeviceClient(appContext, scope)
        client = device
        radioState.value = getBluetoothState()
        scope.launch {
            radioState.collect { on ->
                if (on) bleRadioPrompt.claim(radioOn = true)
            }
        }
        registerBluetoothReceiver(appContext)
        scope.launch { device.ble.connection.collect { publishBoard() } }
        scope.launch { device.ble.rssi.collect { latestRssi = it; publishBoard() } }
        scope.launch { device.mqtt.link.collect { publishBoard() } }
        scope.launch { AppNetwork.online.collect { publishBoard() } }
        publishBoard()
    }

    fun initBluetooth() {
        // DeviceClient 在 initializeContext 里创建。这里保留给登录页的权限回调。
    }

    fun getBluetoothState(): Boolean = client?.scanner?.isBluetoothEnabled == true

    /**
     * [addresses] 为空时不过滤，发现页靠这个找新设备，并使用低延迟。
     * 设备列表传入 MAC 后按这些地址过滤；[aggressive] 为假时用平衡模式。
     * 同参数的扫描已在进行时不会重开，避免触发系统的频繁扫描限制。
     */
    fun startScan(addresses: List<String> = emptyList(), aggressive: Boolean = addresses.isEmpty()): Boolean {
        val device = client
        if (device == null) {
            MjLog.tag(TAG).i("scan skipped, client missing")
            return false
        }
        if (!device.scanner.isBluetoothEnabled) {
            MjLog.tag(TAG).i("scan skipped, bluetooth off")
            return false
        }
        val filters = scanFilterMacs(addresses)
        if (addresses.isNotEmpty() && filters.isEmpty()) {
            MjLog.tag(TAG).i("scan skipped, no mac")
            return false
        }
        val key = "${if (aggressive) "fast" else "balanced"}|${filters.joinToString()}"
        if (scanJob?.isActive == true && scanKey == key) {
            MjLog.tag(TAG).i("scan already running")
            return true
        }
        stopScan()
        scanKey = key
        val token = scanToken
        val requireName = filters.isEmpty()
        scanJob = scope.launch {
            var seen = 0
            var named = 0
            val dropped = HashSet<String>()
            var failed = false
            try {
                device.scanner.scan(filters, aggressive).collect { found ->
                    seen++
                    val name = found.name?.takeIf { it.isNotBlank() }
                    if (name == null && requireName) {
                        if (dropped.add(found.address)) {
                            MjLog.tag(TAG).i("scan drop no name ${found.address} rssi=${found.rssi}")
                        }
                        return@collect
                    }
                    if (name != null) named++
                    scansFlow.emit(ScanSighting(found.address, name.orEmpty(), found.rssi))
                }
                failed = true
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Throwable) {
                failed = true
                MjLog.tag(TAG).e("scan failed", error)
            } finally {
                MjLog.tag(TAG).i("scan ended seen=$seen named=$named")
                if (failed && token == scanToken) scanFailuresFlow.tryEmit(Unit)
            }
        }
        return true
    }

    fun isScanning(): Boolean = scanJob?.isActive == true

    fun scanGeneration(): Int = scanToken

    fun stopScan() {
        scanToken += 1
        scanKey = null
        scanJob?.cancel()
        scanJob = null
    }

    /** 只停指定那一次。期间若已换成新扫描，则留下新的。 */
    fun stopScan(generation: Int) {
        if (generation != scanToken) return
        stopScan()
    }

    fun connectDevice(address: String, name: String = "") {
        val device = client ?: return
        stopScan()
        val mac = bleMac(address)
        if (bleAddress.isNotBlank() && !sameMac(bleAddress, mac)) {
            device.mqtt.disconnect()
            mqttMac = null
            supportsWifi = false
        } else if (mqttMac != null && !sameMac(mqttMac, mac)) {
            device.mqtt.disconnect()
            mqttMac = null
            supportsWifi = false
        }
        supportsBle = true
        bleAddress = mac
        if (name.isNotBlank()) bleName = name
        MjLog.tag(TAG).i("open ble $mac kind=${frameKind()}")
        device.ble.connect(mac, frameKind())
        publishBoard()
    }

    /**
     * 控制页按型号把支持的通道都打开。蓝牙和 MQTT 互不断开。
     * [connectBle] 为假时仍显示蓝牙图标，只是这次不发起连接。
     */
    fun openControls(name: String, mac: String, wifi: Boolean, connectBle: Boolean) {
        val device = client ?: return
        val formatted = bleMac(mac)
        val switching = (bleAddress.isNotBlank() && !sameMac(bleAddress, formatted)) ||
            (mqttMac != null && !sameMac(mqttMac, mac))
        val connected = !switching && device.ble.connection.value is ConnectionState.Connected
        if (switching) {
            device.ble.disconnect()
            device.mqtt.disconnect()
            blePrefer = BlePrefer()
            latestRssi = null
        }
        if (!connected) {
            sawBleRssi = false
            awaitBleSince = null
            droppedSince = null
        }
        supportsBle = true
        supportsWifi = wifi
        bleAddress = formatted
        if (name.isNotBlank()) bleName = name
        MjLog.tag(TAG).i("controls $name wifi=$wifi connectBle=$connectBle switch=$switching")
        if (wifi) {
            ensureMqtt(mac, force = false)
        } else if (mqttMac != null) {
            MjLog.tag(TAG).i("mqtt release, model has no wifi")
            device.mqtt.disconnect()
            mqttMac = null
        }
        if (connectBle) ensureBle() else {
            MjLog.tag(TAG).i("ble skipped, not permitted")
            publishBoard()
        }
    }

    fun connectMqtt(mac: String) {
        ensureMqtt(mac, force = true)
    }

    fun reconnectMqtt() {
        val mac = mqttMac
        if (mac == null) {
            MjLog.tag(TAG).i("mqtt reconnect skipped, no session")
            return
        }
        ensureMqtt(mac, force = true)
    }

    fun reconnectBle() {
        if (bleAddress.isBlank()) {
            MjLog.tag(TAG).i("ble reconnect skipped, no address")
            return
        }
        ensureBle(force = true)
    }

    fun ensureBle(address: String = bleAddress, name: String = bleName, force: Boolean = false) {
        val device = client ?: return
        if (address.isBlank()) {
            MjLog.tag(TAG).i("ble skipped, no address")
            return
        }
        supportsBle = true
        bleAddress = bleMac(address)
        if (name.isNotBlank()) bleName = name
        if (!device.scanner.isBluetoothEnabled) {
            MjLog.tag(TAG).i("ble skipped, radio off")
            publishBoard()
            return
        }
        if (!force && liveTarget(device.ble.connection.value)?.let { sameMac(it, bleAddress) } == true) {
            MjLog.tag(TAG).i("ble keep ${bleAddress.takeLast(5)}")
            publishBoard()
            return
        }
        stopScan()
        MjLog.tag(TAG).i("open ble ${bleAddress.takeLast(5)} kind=${frameKind()}")
        device.ble.connect(bleAddress, frameKind())
        publishBoard()
    }

    suspend fun send(value: ByteArray): Result<Unit> = sendOn(route, value)

    suspend fun sendOn(channel: ControlRoute, value: ByteArray): Result<Unit> {
        val device = client ?: return Result.failure(IllegalStateException("device client missing"))
        return when (channel) {
            ControlRoute.Ble -> device.ble.send(value)
            ControlRoute.Mqtt -> device.mqtt.send(value)
            ControlRoute.None -> Result.failure(IllegalStateException("no control route"))
        }
    }

    fun sendCmd(value: ByteArray) {
        scope.launch {
            send(value).onFailure { MjLog.tag(TAG).e("send failed route=$route", it) }
        }
    }

    suspend fun sendOta(payload: ByteArray): Result<Unit> {
        val device = client ?: return Result.failure(IllegalStateException("device client missing"))
        return device.mqtt.sendOta(payload)
    }

    fun disConnectAll() {
        MjLog.tag(TAG).i("release route=$route")
        stopScan()
        holdJob?.cancel()
        holdDue = null
        routeLog = ""
        route = ControlRoute.None
        supportsBle = false
        supportsWifi = false
        mqttMac = null
        bleAddress = ""
        bleName = ""
        latestRssi = null
        blePrefer = BlePrefer()
        sawBleRssi = false
        awaitBleSince = null
        droppedSince = null
        client?.ble?.disconnect()
        client?.mqtt?.disconnect()
        controllingDevice = null
        publishBoard()
    }

    fun onBleConnected(address: String) {
        if (bleAddress.isBlank() || !sameMac(bleAddress, address)) return
        controllingDevice = BleRssiDevice(
            rssi = latestRssi ?: 0,
            displayName = bleName,
            displayAddress = address,
        )
    }

    private fun ensureMqtt(mac: String, force: Boolean) {
        val device = client ?: return
        val live = liveTarget(device.mqtt.link.value.connection)
        if (!force && mqttMac != null && sameMac(mqttMac, mac) && live != null && sameMac(live, mac)) {
            MjLog.tag(TAG).i("mqtt keep ${mac.takeLast(4)}")
            publishBoard()
            return
        }
        MjLog.tag(TAG).i("open mqtt ${mac.takeLast(4)}")
        mqttMac = mac
        val user = UserManager.current
        val pool = ('a'..'z') + ('A'..'Z') + ('0'..'9')
        val suffix = (1..8).map { pool.random(Random) }.joinToString("")
        device.mqtt.connect(
            mac = mac,
            auth = MqttAuth(
                brokerUri = BROKER,
                clientId = "app-${user.userId}-$suffix",
                username = "app-${user.userId}",
                password = user.token,
                allowCleartext = true,
                userId = user.userId.ifBlank { null },
                payloadFormat = MqttPayloadFormat.BINARY,
            ),
        )
        publishBoard()
    }

    private fun publishBoard() {
        val now = SystemClock.elapsedRealtime()
        val device = client
        val bleLink = if (!supportsBle || bleAddress.isBlank()) {
            DeviceLink.Idle
        } else {
            openedTransport(ControlRoute.Ble, radioState.value, device?.ble?.connection?.value)
        }
        val mqttLink = if (!supportsWifi || mqttMac.isNullOrBlank()) {
            DeviceLink.Idle
        } else {
            openedTransport(ControlRoute.Mqtt, radioOn = true, device?.mqtt?.link?.value?.connection)
        }
        val presence = if (supportsWifi) device?.mqtt?.link?.value?.presenceOnline else null
        val bleUp = bleLink is DeviceLink.Up
        val rssi = if (bleUp) latestRssi else null
        syncHold(bleUp, rssi, now)
        if (bleUp && rssi != null) sawBleRssi = true else if (!bleUp) sawBleRssi = false
        val dropped = bleLink is DeviceLink.Down && bleLink.cause == LinkDown.Dropped
        val waitingRssi = bleLink is DeviceLink.Connecting || (bleUp && !sawBleRssi)
        if (waitingRssi) {
            if (awaitBleSince == null) awaitBleSince = now
        } else {
            awaitBleSince = null
        }
        if (dropped) {
            if (droppedSince == null) droppedSince = now
        } else {
            droppedSince = null
        }
        val phaseFor = awaitBleSince?.let { now - it } ?: droppedSince?.let { now - it } ?: 0L
        val deferMqtt = shouldDeferMqtt(supportsBle, sawBleRssi, bleLink, phaseFor)
        val preferred = bleUp && blePrefer.held
        val decided = activeRoute(
            supportsBle = supportsBle,
            supportsWifi = supportsWifi,
            bleUp = bleUp,
            blePreferred = preferred,
            mqttUsable = AppNetwork.online.value && mqttUsable(mqttLink, presence),
        )
        val active = deferMqttForFirstBleRssi(decided, route, deferMqtt, bleUp)
        route = active
        if (bleUp && bleAddress.isNotBlank()) {
            controllingDevice = BleRssiDevice(
                rssi = rssi ?: 0,
                displayName = bleName,
                displayAddress = bleAddress,
            )
        }
        val board = ChannelBoard(
            ble = bleLink,
            mqtt = mqttLink,
            presenceOnline = presence,
            bleRssi = rssi,
            active = active,
            supportsBle = supportsBle,
            supportsWifi = supportsWifi,
            networkOn = AppNetwork.online.value,
        )
        scheduleHold(now)
        logRoute(active, preferred, bleLink, mqttLink, presence, rssi, bleUp)
        if (channelState.value == board) return
        channelState.value = board
    }

    /** 只在通道、偏好或信号档位变化时记一条，避免 RSSI 每 2 秒刷一次。 */
    private fun logRoute(
        active: ControlRoute,
        preferred: Boolean,
        bleLink: DeviceLink,
        mqttLink: DeviceLink,
        presence: Boolean?,
        rssi: Int?,
        bleUp: Boolean,
    ) {
        val up = when {
            !bleUp -> "down"
            blePrefer.held && blePrefer.leaveAt != null -> "leaving"
            blePrefer.held -> "held"
            blePrefer.recoverAt != null -> "recovering"
            else -> "wait"
        }
        val band = when {
            rssi == null -> "none"
            rssi > BLE_WEAK_DBM -> "ok"
            rssi >= BLE_LEAVE_DBM -> "mid"
            else -> "leave"
        }
        val net = if (AppNetwork.online.value) "on" else "off"
        val key = "$active|$preferred|$bleLink|$mqttLink|$supportsWifi|$presence|$up|$band|$net"
        if (key == routeLog) return
        routeLog = key
        MjLog.tag(TAG).i(
            "route active=$active prefer=$preferred ble=$bleLink mqtt=$mqttLink " +
                "wifi=$supportsWifi presence=$presence rssi=$rssi up=$up band=$band net=$net",
        )
    }

    private fun syncHold(bleUp: Boolean, rssi: Int?, now: Long) {
        if (!bleUp) {
            latestRssi = null
            blePrefer = BlePrefer()
            return
        }
        blePrefer = nextBlePrefer(blePrefer, rssi, now)
    }

    private fun scheduleHold(now: Long) {
        val due = listOfNotNull(
            blePrefer.leaveAt?.plus(CHANNEL_HOLD_MS),
            blePrefer.recoverAt?.plus(CHANNEL_HOLD_MS),
            awaitBleSince?.plus(CHANNEL_HOLD_MS),
            droppedSince?.plus(CHANNEL_HOLD_MS),
        ).filter { it > now }.minOrNull()
        if (due == null) {
            holdJob?.cancel()
            holdDue = null
            return
        }
        if (holdDue == due && holdJob?.isActive == true) return
        holdJob?.cancel()
        holdDue = due
        holdJob = scope.launch {
            val wait = due - SystemClock.elapsedRealtime()
            if (wait > 0) delay(wait)
            holdDue = null
            publishBoard()
        }
    }

    private fun liveTarget(state: ConnectionState): String? {
        return when (state) {
            is ConnectionState.Connected -> state.target
            is ConnectionState.Connecting -> state.target
            else -> null
        }
    }

    private fun frameKind(): FrameKind {
        return if (bleName.equals("MJ-20", ignoreCase = true)) FrameKind.Pillow else FrameKind.Mattress
    }

    private fun requireClient(): DeviceClient {
        return checkNotNull(client) { "DeviceSession.initializeContext was not called" }
    }

    private fun registerBluetoothReceiver(context: Context) {
        val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
        context.registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action != BluetoothAdapter.ACTION_STATE_CHANGED) return
                when (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)) {
                    BluetoothAdapter.STATE_OFF -> {
                        radioState.value = false
                        MjLog.tag(TAG).i("bluetooth off")
                        stopScan()
                        client?.ble?.disconnect()
                        publishBoard()
                    }
                    BluetoothAdapter.STATE_ON -> {
                        radioState.value = true
                        MjLog.tag(TAG).i("bluetooth on")
                        publishBoard()
                    }
                }
            }
        }, filter)
    }
}

/** 蓝牙只接受 AA:BB:CC:DD:EE:FF。服务端存的是去掉冒号的 12 位。 */
fun bleMac(raw: String): String {
    val hex = raw.filter { it != ':' && it != '-' }
    if (hex.length != 12 || hex.any { it.digitToIntOrNull(16) == null }) return raw
    return hex.uppercase().chunked(2).joinToString(":")
}

/** 扫描过滤只用合法 MAC，同一地址只留一个。非法项丢掉。 */
fun scanFilterMacs(raw: Iterable<String>): List<String> {
    val unique = LinkedHashSet<String>()
    for (item in raw) {
        val formatted = bleMac(item)
        val hex = formatted.filter { it != ':' && it != '-' }
        if (hex.length != 12 || hex.any { it.digitToIntOrNull(16) == null }) continue
        unique += formatted
    }
    return unique.toList()
}

data class ScanSighting(
    val address: String,
    val name: String,
    val rssi: Int,
)
