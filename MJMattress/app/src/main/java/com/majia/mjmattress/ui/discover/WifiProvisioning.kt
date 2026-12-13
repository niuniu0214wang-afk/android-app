package com.majia.mjmattress.ui.discover

import com.mattress.device.protocol.MattressCommands
import com.mattress.device.protocol.PillowCommands

internal fun wifiFrame(ssid: String, password: String, pillow: Boolean = false): ByteArray? {
    val name = ssid.trim()
    val ssidBytes = name.toByteArray(Charsets.UTF_8)
    val passwordBytes = password.toByteArray(Charsets.UTF_8)
    if (ssidBytes.size !in 1..32 || ssidBytes.size + passwordBytes.size + 2 > 255) return null
    return runCatching {
        if (pillow) PillowCommands.setWifi(name, password) else MattressCommands.setWifi(name, password)
    }.getOrNull()
}
