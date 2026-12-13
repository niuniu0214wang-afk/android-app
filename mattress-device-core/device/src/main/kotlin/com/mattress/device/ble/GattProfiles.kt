package com.mattress.device.ble

/**
 * 绑定顺序与 mattress-mp `gattProfiles` 相同：先 FFF0，再 8653000A。
 * FE59 是 DFU，F000 没有 Notify，都不作业务口。
 */
internal data class GattProfile(
    val id: String,
    val serviceUuid: String,
    val notifyUuid: String,
    val writeUuid: String,
)

internal data class GattCharacteristicView(
    val uuid: String,
    val canNotify: Boolean,
    val canWrite: Boolean,
)

internal data class GattServiceView(
    val uuid: String,
    val characteristics: List<GattCharacteristicView>,
)

internal data class GattBinding(
    val profileId: String,
    val notifyUuid: String,
    val writeUuid: String,
)

internal val gattProfiles = listOf(
    GattProfile(
        id = "fff0",
        serviceUuid = "0000FFF0-0000-1000-8000-00805F9B34FB",
        notifyUuid = "0000FFF1-0000-1000-8000-00805F9B34FB",
        writeUuid = "0000FFF2-0000-1000-8000-00805F9B34FB",
    ),
    GattProfile(
        id = "8653",
        serviceUuid = "8653000A-43E6-47B7-9CB0-5FC21D4AE340",
        notifyUuid = "8653000B-43E6-47B7-9CB0-5FC21D4AE340",
        writeUuid = "8653000C-43E6-47B7-9CB0-5FC21D4AE340",
    ),
)

internal fun selectGattBinding(services: List<GattServiceView>, pillow: Boolean = false): GattBinding? {
    for (profile in gattProfiles) {
        val service = services.firstOrNull { uuidMatch(it.uuid, profile.serviceUuid) } ?: continue
        val notify = service.characteristics.firstOrNull {
            uuidMatch(it.uuid, profile.notifyUuid) && it.canNotify
        }
        val write = service.characteristics.firstOrNull {
            uuidMatch(it.uuid, profile.writeUuid) && it.canWrite
        }
        // MJ-20 uses FFF2 for both notifications and writes.
        if (pillow && profile.id == "fff0" && write?.canNotify == true) {
            return GattBinding(profile.id, write.uuid, write.uuid)
        }
        if (notify != null && write != null) {
            return GattBinding(profile.id, notify.uuid, write.uuid)
        }
        if (profile.id == "fff0") {
            val anyNotify = service.characteristics.firstOrNull { it.canNotify } ?: continue
            val anyWrite = service.characteristics.firstOrNull { it.canWrite } ?: continue
            return GattBinding(profile.id, anyNotify.uuid, anyWrite.uuid)
        }
    }
    return null
}

internal fun uuidMatch(a: String, b: String): Boolean {
    val left = normalizeUuid(a)
    val right = normalizeUuid(b)
    if (left.isEmpty() || right.isEmpty()) return false
    if (left == right || left.endsWith(right) || right.endsWith(left)) return true
    return uuid16(left) == uuid16(right)
}

private fun normalizeUuid(uuid: String): String = uuid.replace("-", "").uppercase()

/** 16-bit 与 Bluetooth Base 128-bit 互认。 */
private fun uuid16(normalized: String): String {
    if (normalized.length == 4) return normalized
    if (
        normalized.length == 32 &&
        normalized.startsWith("0000") &&
        normalized.substring(8) == BLUETOOTH_BASE_UUID
    ) {
        return normalized.substring(4, 8)
    }
    return normalized
}

private const val BLUETOOTH_BASE_UUID = "00001000800000805F9B34FB"
