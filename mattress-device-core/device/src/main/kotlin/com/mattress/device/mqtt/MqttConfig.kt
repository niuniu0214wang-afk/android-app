package com.mattress.device.mqtt

import com.mattress.device.protocol.MacAddress

/**
 * MQTT 连接参数全部由 App 注入。
 * `ssl://` 走 TLS。`tcp://` 是明文，必须显式 [allowCleartext]，否则拒绝连接。
 * Android 9+ 还要在 App 的 `networkSecurityConfig` 里允许该 broker 的明文，库无法代配。
 *
 * 不使用 Paho Android `MqttService`：官方组件停更、依赖旧 Support 库。
 * 进程保活由 App 前台服务负责；断线重连用 mqttv3 的 automaticReconnect。
 */
data class MqttAuth(
    val brokerUri: String,
    val clientId: String,
    val username: String,
    val password: String,
    val keepAliveSeconds: Int = 90,
    val connectTimeoutSeconds: Int = 15,
    val automaticReconnect: Boolean = true,
    val cleanSession: Boolean = false,
    val allowCleartext: Boolean = false,
    /** 会话 topic `mattress/user/{userId}/session` 用。空则不订。 */
    val userId: String? = null,
    /** 文档默认帧是十六进制 ASCII。presence / session 仍是 JSON，不走这项。 */
    val payloadFormat: MqttPayloadFormat = MqttPayloadFormat.HEX_ASCII,
)

enum class MqttPayloadFormat {
    HEX_ASCII,
    BINARY,
}

data class MqttTopicLayout(
    val command: (normalizedMac: String) -> String = { mac -> "mattress/device/$mac/command" },
    val telemetry: (normalizedMac: String) -> String = { mac -> "mattress/device/$mac/telemetry" },
    val presence: (normalizedMac: String) -> String = { mac -> "mattress/device/$mac/presence" },
    val ota: (normalizedMac: String) -> String = { mac -> "mattress/device/$mac/ota" },
    val otaCommand: (normalizedMac: String) -> String = { mac -> "mattress/device/$mac/ota-command" },
    val session: (userId: String) -> String = { userId -> "mattress/user/$userId/session" },
) {
    companion object {
        val Default = MqttTopicLayout()
    }
}

fun MqttTopicLayout.commandTopic(mac: String): String = command(MacAddress.normalize(mac))
fun MqttTopicLayout.telemetryTopic(mac: String): String = telemetry(MacAddress.normalize(mac))
fun MqttTopicLayout.presenceTopic(mac: String): String = presence(MacAddress.normalize(mac))
fun MqttTopicLayout.otaTopic(mac: String): String = ota(MacAddress.normalize(mac))
fun MqttTopicLayout.otaCommandTopic(mac: String): String = otaCommand(MacAddress.normalize(mac))
fun MqttTopicLayout.sessionTopic(userId: String): String = session(userId)
