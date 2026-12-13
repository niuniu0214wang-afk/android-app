package com.mattress.device.protocol

/**
 * 床垫下行命令。userId / side 由 App 传入，core 不保存全局用户。
 *
 * 语义对齐 MJMattress `MattressCommands` 与 iot_mattress `ble_command_utils.dart`。
 */
object MattressCommands {
    fun addUser(
        isMale: Boolean,
        age: Int,
        height: Int,
        weight: Int,
        nickname: String,
        location: Int,
    ): ByteArray {
        val data = mutableListOf(
            if (isMale) 0x01 else 0x02,
            age.coerceIn(18, 99),
            height.coerceIn(150, 220),
            weight.coerceIn(40, 150),
            location,
        )
        data.addAll(nickname.toProtocolChars())
        return FrameCodec.encodeMattress(MattressFunction.ADD_USER, data)
    }

    fun queryUser(id: Int): ByteArray {
        return FrameCodec.encodeMattress(MattressFunction.QUERY_USER, listOf(id))
    }

    fun modifyUser(
        id: Int,
        isMale: Boolean,
        age: Int,
        height: Int,
        weight: Int,
        nickname: String,
        location: Int,
    ): ByteArray {
        val data = mutableListOf(
            id,
            if (isMale) 0x01 else 0x02,
            age.coerceIn(18, 99),
            height.coerceIn(150, 220),
            weight.coerceIn(40, 150),
            location,
        )
        data.addAll(nickname.toProtocolChars())
        return FrameCodec.encodeMattress(MattressFunction.MODIFY_USER, data)
    }

    /** F3。控制盒 V2.3 只带床侧。用户 ID 在上行第 1 字节。 */
    fun queryPressure(side: Int): ByteArray {
        return FrameCodec.encodeMattress(MattressFunction.PRESSURE_LIST, listOf(side))
    }

    fun setHeadHeight(userId: Int, side: Int, position: Int, height: Int): ByteArray {
        val data = listOf(
            userId,
            side,
            position,
            height.coerceIn(0, 100),
            0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF,
        )
        return FrameCodec.encodeMattress(MattressFunction.SET_BODY_OR_HEAD, data)
    }

    fun setBodyPartLevel(side: Int, part: Int, value: Int): ByteArray {
        val channels = MutableList(8) { 0xFF }
        require(part in 0..7) { "part must be 0..7" }
        channels[part] = value.coerceIn(0, 255)
        return FrameCodec.encodeMattress(MattressFunction.SET_BODY_OR_HEAD, listOf(side) + channels)
    }

    fun setAllBodyLevels(side: Int, value: Int): ByteArray {
        val v = value.coerceIn(0, 255)
        return FrameCodec.encodeMattress(MattressFunction.SET_BODY_OR_HEAD, listOf(side) + List(8) { v })
    }

    /**
     * F7 quick firmness preset. Keep channels without an airbag at FF, matching the
     * iOS controlBedQuick command and the control-box protocol.
     */
    fun setQuickFirmness(side: Int, value: Int, pro: Boolean): ByteArray {
        val v = value.coerceIn(0, 100)
        val channels = if (pro) {
            listOf(0xFF, v, v, v, v, v, v, 0xFF)
        } else {
            listOf(0xFF, v, 0xFF, v, v, 0xFF, 0xFF, 0xFF)
        }
        return setFirmness(side, channels)
    }

    fun setBodyLevels(side: Int, levels: List<Int>): ByteArray {
        return FrameCodec.encodeMattress(
            MattressFunction.SET_BODY_OR_HEAD,
            listOf(side) + levels.map { it.coerceIn(0, 255) },
        )
    }

    fun setAiStrategy(
        userId: Int,
        side: Int,
        feel: Int,
        stopSnoring: Boolean,
        bodyAdaptive: Boolean,
        headAdaptive: Boolean,
    ): ByteArray {
        return FrameCodec.encodeMattress(
            MattressFunction.SET_AI_STRATEGY,
            listOf(
                userId,
                side,
                feel.coerceIn(1, 5),
                if (stopSnoring) 0x01 else 0x00,
                if (bodyAdaptive) 0x01 else 0x00,
                if (headAdaptive) 0x01 else 0x00,
            ),
        )
    }

    fun queryAiStrategy(userId: Int, side: Int): ByteArray {
        return FrameCodec.encodeMattress(MattressFunction.QUERY_AI_STRATEGY, listOf(userId, side))
    }

    fun queryHeadHeight(userId: Int, side: Int): ByteArray {
        return FrameCodec.encodeMattress(MattressFunction.QUERY_HEAD_HEIGHT, listOf(userId, side))
    }

    fun queryBodyLevels(side: Int): ByteArray {
        return FrameCodec.encodeMattress(MattressFunction.QUERY_BODY_LEVELS, listOf(side))
    }

    /** F7。8 路，0–100；没有气囊的通道传 null 或 `FF`。 */
    fun setFirmness(side: Int, levels: List<Int?>): ByteArray {
        require(levels.size == MattressLayout.CHANNEL_COUNT) {
            "firmness needs ${MattressLayout.CHANNEL_COUNT} channels"
        }
        val channels = levels.map { level ->
            when {
                level == null || level == 0xFF -> 0xFF
                level in 0..100 -> level
                else -> throw IllegalArgumentException("firmness $level is outside 0..100")
            }
        }
        return FrameCodec.encodeMattress(MattressFunction.SET_BODY_OR_HEAD, listOf(side) + channels)
    }

    fun setWorkMode(side: Int, mode: Int): ByteArray {
        return FrameCodec.encodeMattress(MattressFunction.SET_WORK_MODE, listOf(side, mode))
    }

    fun queryWorkMode(): ByteArray {
        return FrameCodec.encodeMattress(MattressFunction.QUERY_WORK_MODE, listOf(0x55))
    }

    fun queryAutoIntensity(side: Int): ByteArray {
        return FrameCodec.encodeMattress(MattressFunction.QUERY_AUTO_LEVEL, listOf(side))
    }

    /** E4 + SIDE。与两字节的设置强度命令通过 payload 长度区分。 */
    fun queryAutoFunctionStatus(side: Int): ByteArray {
        return FrameCodec.encodeMattress(MattressFunction.SET_AUTO_LEVEL, listOf(side))
    }

    fun setAutoIntensity(side: Int, level: Int): ByteArray {
        return FrameCodec.encodeMattress(MattressFunction.SET_AUTO_LEVEL, listOf(side, level))
    }

    fun setWifi(ssid: String, password: String): ByteArray {
        val ssidBytes = ssid.utf8Bytes()
        val pwdBytes = password.utf8Bytes()
        require(ssidBytes.size in 1..30) { "ssid length ${ssidBytes.size} is outside 1..30" }
        require(ssid.all { it in '0'..'9' || it in 'A'..'Z' || it in 'a'..'z' || it == '_' || it == '-' }) {
            "ssid allows digits, letters, _ and -"
        }
        require(pwdBytes.size <= 255) { "password is longer than 255 bytes" }
        val data = mutableListOf<Int>()
        data.add(ssidBytes.size)
        data.add(pwdBytes.size)
        data.addAll(ssidBytes)
        data.addAll(pwdBytes)
        return FrameCodec.encodeMattress(MattressFunction.SET_WIFI, data)
    }

    /** E8。下行固定 `55`。 */
    fun queryDeviceInfo(): ByteArray {
        return FrameCodec.encodeMattress(MattressFunction.QUERY_DEVICE_INFO, listOf(0x55))
    }

    /** E9。下行固定 `55`。上行是异常侧和异常码，文档没有 BMI 字段。 */
    fun queryBmi(): ByteArray {
        return FrameCodec.encodeMattress(MattressFunction.QUERY_BMI, listOf(0x55))
    }

    /** EA。档位 `00` 关，`01` 50%，`02` 75%，`03` 100%。 */
    fun setHeat(side: Int, gear: Int): ByteArray {
        require(gear in 0..3) { "heat gear $gear is outside 0..3" }
        return FrameCodec.encodeMattress(MattressFunction.SET_HEAT, listOf(side, gear))
    }

    /** EB。下行固定 `FF`，上行先左床再右床。 */
    fun queryHeat(): ByteArray {
        return FrameCodec.encodeMattress(MattressFunction.QUERY_HEAT, listOf(0xFF))
    }
}

object PillowCommands {
    fun mode(manual: Boolean) = FrameCodec.encodePillow(0xF7, listOf(if (manual) 1 else 2))
    fun pressures() = FrameCodec.encodePillow(0xF2, emptyList())
    fun features() = FrameCodec.encodePillow(0xE7, emptyList())
    fun feature(id: Int, enabled: Boolean) = FrameCodec.encodePillow(0xE7, listOf(id, if (enabled) 1 else 0))
    fun setWifi(ssid: String, password: String): ByteArray {
        val name = ssid.trim()
        val ssidBytes = name.toByteArray(Charsets.UTF_8)
        val passwordBytes = password.toByteArray(Charsets.UTF_8)
        require(ssidBytes.size in 1..32) { "ssid length ${ssidBytes.size} is outside 1..32" }
        require(ssidBytes.size + passwordBytes.size + 2 <= 255) { "wifi credentials are too long" }
        return FrameCodec.encodePillow(
            MattressFunction.SET_WIFI,
            listOf(ssidBytes.size, passwordBytes.size) +
                ssidBytes.map { it.toInt() and 0xFF } +
                passwordBytes.map { it.toInt() and 0xFF },
        )
    }
    fun traction(start: Boolean, cycles: Int) = FrameCodec.encodePillow(0xFD, listOf(if (start) 1 else 0, cycles))
    fun targets() = FrameCodec.encodePillow(0xE6, listOf(3))
    fun memory(posture: Int, target: Int?) = FrameCodec.encodePillow(
        0xE6, listOf(if (target == null) 4 else 1, posture, target ?: 0),
    )

    fun adjustPartPressure(part: Int, value: Int): ByteArray {
        return FrameCodec.encodePillow(PillowFunction.PART_ADJUST, listOf(part, value))
    }

    fun adjustAreaPressure(area: Int, value: Int): ByteArray {
        return FrameCodec.encodePillow(PillowFunction.AREA_ADJUST, listOf(area, value))
    }
}
