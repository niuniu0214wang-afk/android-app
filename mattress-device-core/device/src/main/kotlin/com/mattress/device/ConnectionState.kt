package com.mattress.device

import com.mattress.device.protocol.DeviceEvent

sealed class ConnectionState {
    data object Idle : ConnectionState()
    data class Connecting(val target: String) : ConnectionState()
    data class Connected(val target: String) : ConnectionState()
    data class Failed(val target: String?, val message: String) : ConnectionState()
    data class Disconnected(val target: String?, val message: String? = null) : ConnectionState()
}

/**
 * 一次性链路事件。StateFlow 适合 Compose 订阅当前态；
 * 同样的失败如果状态没变（连续两次 Failed），仍靠这里弹出提示。
 */
sealed class LinkEvent {
    data class Connecting(val target: String) : LinkEvent()
    data class Connected(val target: String) : LinkEvent()
    data class ConnectFailed(val target: String?, val message: String) : LinkEvent()
    data class Disconnected(
        val target: String?,
        val message: String?,
        val byUser: Boolean,
    ) : LinkEvent()
    data class SendSucceeded(val bytes: Int) : LinkEvent()
    data class SendFailed(val message: String) : LinkEvent()
}

sealed class TransportStatus {
    data object Idle : TransportStatus()
    data object Connecting : TransportStatus()
    data object Ready : TransportStatus()
    data class Failed(val message: String) : TransportStatus()
    data class Disconnected(val message: String?) : TransportStatus()
}

data class ScannedDevice(
    val address: String,
    val name: String?,
    val rssi: Int,
)

data class MqttLinkState(
    val connection: ConnectionState = ConnectionState.Idle,
    val presenceOnline: Boolean? = null,
    /** 最近一次 `LOGGED_OUT`。重连或主动断开时清空。 */
    val loggedOut: DeviceEvent.SessionLoggedOut? = null,
)
