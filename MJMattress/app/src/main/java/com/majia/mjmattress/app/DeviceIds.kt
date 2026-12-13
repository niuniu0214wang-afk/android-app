package com.majia.mjmattress.app

/** 服务端设备号在 JSON 里是 Number，发给接口和做比较时用同一套十进制文本。 */
object DeviceIds {
    fun text(value: Number): String {
        val raw = value.toString().removeSuffix(".0")
        raw.toLongOrNull()?.let { return it.toString() }
        val asDouble = value.toDouble()
        if (asDouble.isFinite()) {
            val asLong = asDouble.toLong()
            if (asLong.toDouble() == asDouble) return asLong.toString()
        }
        return raw
    }

    fun matches(value: Number, deviceId: String): Boolean = text(value) == deviceId
}
