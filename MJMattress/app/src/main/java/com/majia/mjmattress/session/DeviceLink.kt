package com.majia.mjmattress.session

import com.mattress.device.ConnectionState

/** 这台设备当前走哪条通道。断线不改通道。 */
enum class ControlRoute {
    None,
    Ble,
    Mqtt,
}

/** 链路没起来的原因。 */
enum class LinkDown {
    RadioOff,
    Dropped,
    Failed,
}

sealed class DeviceLink {
    data object Idle : DeviceLink()
    data class Connecting(val route: ControlRoute) : DeviceLink()
    data class Up(val route: ControlRoute) : DeviceLink()
    data class Down(val route: ControlRoute, val cause: LinkDown) : DeviceLink()
}

/** 两条通道各自要不要补一次重连。失败的蓝牙、以及还在自动重连的云端，都不补。 */
data class RecoveryPlan(
    val ble: Boolean = false,
    val mqtt: Boolean = false,
)

/** 离开蓝牙发令，或让出后再抢回，需要连续保持的时间。 */
const val CHANNEL_HOLD_MS = 3_000L

/** 好于这一档才把发令切到蓝牙，对应发现页 2 格起。小于等于视为最弱。 */
const val BLE_WEAK_DBM = -80

/** 差于这一档并持续 [CHANNEL_HOLD_MS]，才把发令让回 MQTT。 */
const val BLE_LEAVE_DBM = -90

/**
 * 控制页同时看到的两条链路，以及当前发令通道。
 * 断线不代表这条传输没开过。
 */
data class ChannelBoard(
    val ble: DeviceLink = DeviceLink.Idle,
    val mqtt: DeviceLink = DeviceLink.Idle,
    val presenceOnline: Boolean? = null,
    val bleRssi: Int? = null,
    val active: ControlRoute = ControlRoute.None,
    val supportsBle: Boolean = false,
    val supportsWifi: Boolean = false,
    val networkOn: Boolean = true,
) {
    val busy: Boolean
        get() = ble !is DeviceLink.Idle || mqtt !is DeviceLink.Idle
}

/**
 * 同一台设备且需要的链路已经在连接或已连上时，不必重连。
 * 断线后通道类型仍保留，所以不能用通道是否为 None 来判断。
 */
fun shouldReconnect(currentMac: String?, selectedMac: String, board: ChannelBoard, wifi: Boolean): Boolean {
    if (!sameMac(currentMac, selectedMac)) return true
    val bleReady = board.ble is DeviceLink.Up || board.ble is DeviceLink.Connecting
    val mqttReady = !wifi || board.mqtt is DeviceLink.Up || board.mqtt is DeviceLink.Connecting
    return !(bleReady && mqttReady)
}

/**
 * 连接只跟着控制页路由。设置页盖在上面时路由还在，连接保持。
 * 路由弹出，以及人在列表或发现页时，都不保持。
 */
fun keepsDeviceLink(controlRouteOnStack: Boolean): Boolean = controlRouteOnStack

/**
 * 一次控制页路由只在第一次显示时丢掉读数。
 * 设置页、连接帮助盖住控制页，或旋转屏幕，都会让界面重新进入组合，但不是新的一次进入。
 */
class ControlVisit {
    private var shown = false

    fun onShown(): Boolean {
        if (shown) return false
        shown = true
        return true
    }
}

fun sameMac(left: String?, right: String?): Boolean {
    if (left.isNullOrBlank() || right.isNullOrBlank()) return false
    val a = left.filter { it != ':' && it != '-' }
    val b = right.filter { it != ':' && it != '-' }
    return a.equals(b, ignoreCase = true)
}

/**
 * 蓝牙还没连上时，控制页用和设备列表一样的间歇扫描去找它。
 * 已经连上后掉线仍交给 [recoveryPlan]，不在这里重扫。
 */
fun shouldSeekBle(board: ChannelBoard, radioOn: Boolean): Boolean {
    if (!board.supportsBle || !radioOn) return false
    return when (val ble = board.ble) {
        is DeviceLink.Up, is DeviceLink.Connecting -> false
        is DeviceLink.Down -> ble.cause == LinkDown.Failed
        DeviceLink.Idle -> true
    }
}

/** 扫描到的信号好于最弱档，才值得发起连接。连上后是否抢走发令，看连接上的信号。 */
fun bleNearby(rssi: Int): Boolean = rssi > BLE_WEAK_DBM

fun recoveryPlan(board: ChannelBoard, radioOn: Boolean): RecoveryPlan {
    val bleDown = board.ble as? DeviceLink.Down
    val mqttDown = board.mqtt as? DeviceLink.Down
    return RecoveryPlan(
        ble = board.supportsBle && bleDown?.cause == LinkDown.Dropped && radioOn,
        mqtt = board.supportsWifi && board.networkOn && mqttDown?.cause == LinkDown.Failed,
    )
}

/** 控制页在没有发令通道时给的提示。连接中和未连接互斥。 */
enum class ControlPrompt {
    None,
    Connecting,
    Unavailable,
}

/**
 * 还没有能用的通道时才提示。蓝牙正在连接或刚断开即将重连，显示连接中。
 * MQTT 断开后库会在后台自己重连，界面直接显示未连接，避免关网后先停在“正在连接”。
 * 手机没有网络时，MQTT 正在发起的连接也不算连接中。
 */
fun controlPrompt(board: ChannelBoard): ControlPrompt {
    if (board.active != ControlRoute.None) return ControlPrompt.None
    if (!board.supportsBle && !board.supportsWifi) return ControlPrompt.None
    return if (linkSettling(board)) ControlPrompt.Connecting else ControlPrompt.Unavailable
}

fun showConnectingBanner(board: ChannelBoard): Boolean = controlPrompt(board) == ControlPrompt.Connecting

fun showBleDisconnectBanner(board: ChannelBoard): Boolean = controlPrompt(board) == ControlPrompt.Unavailable

private fun linkSettling(board: ChannelBoard): Boolean {
    if (board.supportsBle && settling(board.ble)) return true
    if (board.supportsBle && board.ble is DeviceLink.Up && board.bleRssi == null) return true
    if (board.supportsWifi && board.networkOn && board.mqtt is DeviceLink.Connecting) return true
    return false
}

private fun settling(link: DeviceLink): Boolean {
    return when (link) {
        is DeviceLink.Connecting -> true
        is DeviceLink.Down -> link.cause == LinkDown.Dropped
        else -> false
    }
}

/**
 * 通道、蓝牙开关、底层连接，合成界面用的链路。
 * 同一次 [DeviceLink.Up] 不会因为还在 [ConnectionState.Connecting] 被提前当成已连接。
 */
fun deviceLink(route: ControlRoute, radioOn: Boolean, connection: ConnectionState?): DeviceLink {
    return when (route) {
        ControlRoute.None -> DeviceLink.Idle
        ControlRoute.Ble -> if (radioOn) phase(route, connection) else DeviceLink.Down(route, LinkDown.RadioOff)
        ControlRoute.Mqtt -> phase(route, connection)
    }
}

/** 还没发起连接时保持空闲，不要把 Idle 显示成失败。 */
fun openedTransport(route: ControlRoute, radioOn: Boolean, connection: ConnectionState?): DeviceLink {
    if (connection == null || connection is ConnectionState.Idle) {
        return if (route == ControlRoute.Ble && !radioOn) {
            DeviceLink.Down(route, LinkDown.RadioOff)
        } else {
            DeviceLink.Idle
        }
    }
    return deviceLink(route, radioOn, connection)
}

/**
 * 蓝牙发令偏好。两条都能用时才看它；MQTT 不可用时仍然走蓝牙。
 * 连上时信号已经好于 [BLE_WEAK_DBM] 就立刻偏好蓝牙。
 * 差于 [BLE_LEAVE_DBM] 要连续 [CHANNEL_HOLD_MS] 才让出。
 * 让出之后，或一开始就不够好，要连续好于 [BLE_WEAK_DBM] 满 [CHANNEL_HOLD_MS] 才回来。
 * 两条线之间保持当前选择。还没有 RSSI 时不改变。
 */
data class BlePrefer(
    val held: Boolean = false,
    val recover: Boolean = false,
    val leaveAt: Long? = null,
    val recoverAt: Long? = null,
)

fun nextBlePrefer(
    current: BlePrefer,
    rssi: Int?,
    now: Long,
    holdMs: Long = CHANNEL_HOLD_MS,
): BlePrefer {
    if (rssi == null) return current
    val good = rssi > BLE_WEAK_DBM
    val leaving = rssi < BLE_LEAVE_DBM
    if (current.held) {
        if (!leaving) return current.copy(leaveAt = null)
        val since = current.leaveAt ?: now
        if (now - since >= holdMs) return BlePrefer(recover = true)
        return current.copy(leaveAt = since)
    }
    if (!good) return BlePrefer(recover = true)
    if (!current.recover) return BlePrefer(held = true)
    val since = current.recoverAt ?: now
    if (now - since >= holdMs) return BlePrefer(held = true)
    return BlePrefer(recover = true, recoverAt = since)
}

/**
 * 这次蓝牙还没有 RSSI 时，先不要改走 MQTT。
 * 正在连接，或刚连上还没有读数，从进入该状态起超过 [holdMs] 才放行。
 * 刚断开时同样守 [holdMs]，用来盖住控制页 2 秒后的自动重连。失败和空闲不守。
 */
fun shouldDeferMqtt(
    supportsBle: Boolean,
    sawBleRssi: Boolean,
    ble: DeviceLink,
    phaseForMs: Long,
    holdMs: Long = CHANNEL_HOLD_MS,
): Boolean {
    if (!supportsBle || sawBleRssi || phaseForMs >= holdMs) return false
    return when (ble) {
        is DeviceLink.Connecting, is DeviceLink.Up -> true
        is DeviceLink.Down -> ble.cause == LinkDown.Dropped
        DeviceLink.Idle -> false
    }
}

/**
 * [defer] 时保持上一次发令通道，不把刚连上的 MQTT 当成一次切换。
 * 上一次是蓝牙但链路已经不在连接中，改成空，避免往断开的蓝牙发令。
 */
fun deferMqttForFirstBleRssi(
    decided: ControlRoute,
    previous: ControlRoute,
    defer: Boolean,
    bleUp: Boolean,
): ControlRoute {
    if (!defer || decided != ControlRoute.Mqtt) return decided
    if (previous == ControlRoute.Ble && !bleUp) return ControlRoute.None
    return previous
}

/**
 * 只有一条可用时就用那一条。蓝牙很弱但 MQTT 没连上，仍然走蓝牙。
 */
fun activeRoute(
    supportsBle: Boolean,
    supportsWifi: Boolean,
    bleUp: Boolean,
    blePreferred: Boolean,
    mqttUsable: Boolean,
): ControlRoute {
    val bleReady = supportsBle && bleUp
    val mqttReady = supportsWifi && mqttUsable
    if (bleReady && mqttReady) {
        return if (blePreferred) ControlRoute.Ble else ControlRoute.Mqtt
    }
    if (bleReady) return ControlRoute.Ble
    if (mqttReady) return ControlRoute.Mqtt
    return ControlRoute.None
}

/**
 * 手机连上 broker 只说明云端会话在。设备 presence 明确 ONLINE 才算 WiFi 可用，
 * 才能点亮图标并作为发令通道。还没收到，或已经 OFFLINE，都不是在线。
 */
fun mqttUsable(link: DeviceLink, presenceOnline: Boolean?): Boolean {
    return link is DeviceLink.Up && presenceOnline == true
}

/** 发现页同一套分档：4 格最好，1 格最弱。 */
fun bleRssiLevel(rssi: Int): Int = when {
    rssi > -55 -> 4
    rssi > -67 -> 3
    rssi > -80 -> 2
    else -> 1
}

data class ChannelMark(
    val shown: Boolean = false,
    val up: Boolean = false,
    val level: Int = 0,
    val active: Boolean = false,
)

data class ChannelMarks(
    val bluetooth: ChannelMark = ChannelMark(),
    val wifi: ChannelMark = ChannelMark(),
) {
    companion object {
        val None = ChannelMarks()
    }
}

fun channelMarks(board: ChannelBoard): ChannelMarks {
    val bleUp = board.ble is DeviceLink.Up
    val wifiUp = board.networkOn && mqttUsable(board.mqtt, board.presenceOnline)
    return ChannelMarks(
        bluetooth = ChannelMark(
            shown = board.supportsBle,
            up = bleUp,
            level = if (bleUp && board.bleRssi != null) bleRssiLevel(board.bleRssi) else 0,
            active = bleUp && board.active == ControlRoute.Ble,
        ),
        wifi = ChannelMark(
            shown = board.supportsWifi,
            up = wifiUp,
            active = wifiUp && board.active == ControlRoute.Mqtt,
        ),
    )
}

private fun phase(route: ControlRoute, connection: ConnectionState?): DeviceLink {
    return when (connection) {
        is ConnectionState.Connected -> DeviceLink.Up(route)
        is ConnectionState.Connecting -> DeviceLink.Connecting(route)
        is ConnectionState.Disconnected -> DeviceLink.Down(route, LinkDown.Dropped)
        null, ConnectionState.Idle, is ConnectionState.Failed -> DeviceLink.Down(route, LinkDown.Failed)
    }
}
