package com.mattress.device.protocol

/**
 * 上行帧 → 领域事件。床垫/枕头必须显式指定，避免把功能码 `0x01` 误判成枕头设备码。
 *
 * 床垫偏移对齐 MJMattress `MainActivity.onDeviceNotify`（原始下标 4 起为 payload[0]）。
 */
object MattressParser {
    fun parse(kind: FrameKind, bytes: ByteArray): DeviceEvent? {
        return when (kind) {
            FrameKind.Mattress -> parseMattress(bytes)
            FrameKind.Pillow -> parsePillow(bytes)
        }
    }

    fun parseMattress(bytes: ByteArray): DeviceEvent? {
        val frame = FrameCodec.decodeMattress(bytes)
        if (frame == null) {
            Logger.e(TAG, "mattress frame rejected bytes=${bytes.size} head=${bytes.headHex()}")
            return null
        }
        if (!frame.uplink) {
            Logger.e(TAG, "mattress frame is downlink function=${frame.functionCode.hex2()}")
            return null
        }
        return finish("mattress", frame, parseMattressFrame(frame))
    }

    fun parsePillow(bytes: ByteArray): DeviceEvent? {
        val frame = FrameCodec.decodePillow(bytes)
        if (frame == null) {
            Logger.e(TAG, "pillow frame rejected bytes=${bytes.size} head=${bytes.headHex()}")
            return null
        }
        if (!frame.uplink) {
            Logger.e(TAG, "pillow frame is downlink function=${frame.functionCode.hex2()}")
            return null
        }
        return finish("pillow", frame, parsePillowFrame(frame))
    }

    fun parseMattressFrame(frame: ProtocolFrame): DeviceEvent {
        val p = frame.payload
        return when (frame.functionCode) {
            MattressFunction.QUERY_WORK_MODE -> DeviceEvent.WorkModeReported(
                leftMode = p.getOrElse(0) { 0 },
                rightMode = p.getOrElse(1) { 0 },
            )
            MattressFunction.SET_WORK_MODE -> {
                when (p.size) {
                    2 -> DeviceEvent.WorkModeSetAck(side = p[0], mode = p[1], inProgress = false)
                    3 -> DeviceEvent.WorkModeSetAck(
                        side = p[0],
                        mode = p[1],
                        inProgress = p[2] == 0x00,
                    )
                    else -> DeviceEvent.Unparsed(frame)
                }
            }
            MattressFunction.QUERY_BODY_LEVELS -> {
                if (p.size != 9) {
                    DeviceEvent.Unparsed(frame)
                } else {
                    DeviceEvent.FirmnessReported(
                        side = p[0],
                        channels = p.subList(1, 9).map { if (it == 0xFF) null else it },
                    )
                }
            }
            MattressFunction.PRESSURE_LIST -> parsePressure(frame)
            MattressFunction.AUTO_ADJUST_PRESSURE -> {
                if (p.size != 9) {
                    DeviceEvent.Unparsed(frame)
                } else {
                    DeviceEvent.AirbagAdjustingReported(side = p[0], channels = p.subList(1, 9))
                }
            }
            MattressFunction.SET_BODY_OR_HEAD -> DeviceEvent.AdjustFinished(
                success = p.getOrElse(0) { 1 } == MattressFunction.SUCCESS,
            )
            MattressFunction.HEART_RATE -> parseVitals(frame)
            MattressFunction.QUERY_DEVICE_INFO -> parseDeviceInfo(frame)
            MattressFunction.QUERY_BMI,
            MattressFunction.UPDATE_ERROR -> parseFault(frame)
            MattressFunction.SET_HEAT -> {
                if (p.size != 2) {
                    DeviceEvent.Unparsed(frame)
                } else {
                    DeviceEvent.HeatSetAck(side = p[0], gear = p[1])
                }
            }
            MattressFunction.QUERY_HEAT -> {
                if (p.size != 2) {
                    DeviceEvent.Unparsed(frame)
                } else {
                    DeviceEvent.HeatLevelsReported(left = p[0], right = p[1])
                }
            }
            MattressFunction.SET_WIFI -> DeviceEvent.WifiProvisionAck(
                success = p.getOrElse(0) { 1 } == MattressFunction.SUCCESS,
            )
            MattressFunction.QUERY_USER -> parseUserReport(p) ?: DeviceEvent.Unparsed(frame)
            MattressFunction.ADD_USER,
            MattressFunction.MODIFY_USER -> DeviceEvent.DeviceUserAck(
                functionCode = frame.functionCode,
                userId = p.getOrNull(1),
                errorCode = p.getOrElse(0) { 0 },
            )
            MattressFunction.QUERY_AI_STRATEGY -> DeviceEvent.AiStrategyReported(
                side = p.getOrElse(0) { 0 },
                feel = p.getOrElse(1) { 0 },
                stopSnoring = p.getOrElse(2) { 0 } == 0x01,
                bodyAdaptive = p.getOrElse(3) { 0 } == 0x01,
                headAdaptive = p.getOrElse(4) { 0 } == 0x01,
            )
            MattressFunction.QUERY_HEAD_HEIGHT -> DeviceEvent.HeadHeightReported(
                height = p.getOrElse(2) { 0 },
            )
            MattressFunction.QUERY_AUTO_LEVEL -> {
                if (p.size != 2) {
                    DeviceEvent.Unparsed(frame)
                } else {
                    DeviceEvent.AutoIntensityReported(side = p[0], level = p[1])
                }
            }
            MattressFunction.SET_AUTO_LEVEL -> {
                when (p.size) {
                    2 -> DeviceEvent.AutoIntensitySetAck(
                        side = p[0],
                        level = p[1],
                        success = p[1] != 0x00,
                    )
                    7 -> DeviceEvent.AutoFunctionStatusReported(
                        side = p[0],
                        function = p[1],
                        state = p[2],
                        intensity = p[3],
                        remainingMinutes = (p[4] shl 8) or p[5],
                        success = p[6] == MattressFunction.SUCCESS,
                    )
                    else -> DeviceEvent.Unparsed(frame)
                }
            }
            else -> DeviceEvent.Unparsed(frame)
        }
    }

    /**
     * presence 是 UTF-8 JSON，`event` 为 ONLINE 或 OFFLINE。空 retained 忽略。
     */
    fun parsePresencePayload(text: String): DeviceEvent.PresenceChanged? {
        if (text.isBlank()) {
            Logger.i(TAG, "presence empty ignored")
            return null
        }
        return when (val event = jsonStringField(text, "event")) {
            "ONLINE" -> DeviceEvent.PresenceChanged(true).also { Logger.i(TAG, "presence ONLINE") }
            "OFFLINE" -> DeviceEvent.PresenceChanged(false).also { Logger.i(TAG, "presence OFFLINE") }
            else -> {
                Logger.e(TAG, "presence unrecognized event=$event")
                null
            }
        }
    }

    /** session 是 UTF-8 JSON，非 retained。只认 `LOGGED_OUT`。 */
    fun parseSessionPayload(text: String): DeviceEvent.SessionLoggedOut? {
        if (text.isBlank()) return null
        if (jsonStringField(text, "event") != "LOGGED_OUT") {
            Logger.e(TAG, "session unrecognized")
            return null
        }
        val reason = jsonStringField(text, "reason").orEmpty()
        val version = jsonIntField(text, "invalidateBelowVersion")
        Logger.i(TAG, "session LOGGED_OUT reason=$reason version=$version")
        return DeviceEvent.SessionLoggedOut(reason = reason, invalidateBelowVersion = version)
    }

    private fun finish(kind: String, frame: ProtocolFrame, event: DeviceEvent): DeviceEvent {
        val line = "$kind ${event.javaClass.simpleName} function=${frame.functionCode.hex2()} bytes=${frame.payload.size}"
        if (event is DeviceEvent.Unparsed) Logger.e(TAG, line) else Logger.i(TAG, line)
        return event
    }

    private fun ByteArray.headHex(): String {
        val count = minOf(size, 8)
        return buildString(count * 2) {
            for (index in 0 until count) {
                append("%02x".format(this@headHex[index].toInt() and 0xFF))
            }
        }
    }

    private fun Int.hex2(): String = "0x%02X".format(this and 0xFF)

    private const val TAG = "Protocol"

    private fun jsonStringField(text: String, name: String): String? {
        return Regex(""""$name"\s*:\s*"([^"\\]*)"""").find(text)?.groupValues?.get(1)
    }

    private fun jsonIntField(text: String, name: String): Int? {
        return Regex(""""$name"\s*:\s*(-?\d+)""").find(text)?.groupValues?.get(1)?.toIntOrNull()
    }

    private fun parsePillowFrame(frame: ProtocolFrame): DeviceEvent {
        return when (frame.functionCode) {
            MattressFunction.SET_WIFI -> DeviceEvent.WifiProvisionAck(
                success = frame.payload.getOrElse(0) { 1 } == MattressFunction.SUCCESS,
            )
            PillowFunction.PART_ADJUST -> DeviceEvent.PillowPartAdjusted(
                part = frame.payload.getOrElse(0) { 0 },
                pressure = frame.payload.getOrNull(1),
            )
            0xE6, 0xE7, 0xF1, 0xF2, 0xF4, 0xF6, 0xF8, 0xF9, 0xFD ->
                DeviceEvent.PillowReport(frame.functionCode, frame.payload)
            else -> DeviceEvent.Unparsed(frame)
        }
    }

    private fun parsePressure(frame: ProtocolFrame): DeviceEvent {
        val p = frame.payload
        if (p.size != 18) return DeviceEvent.Unparsed(frame)
        val channels = (0 until MattressLayout.CHANNEL_COUNT).map { index ->
            PressureWord(high = p[2 + index * 2], low = p[3 + index * 2])
        }
        return DeviceEvent.PressureReported(userId = p[0], side = p[1], channels = channels)
    }

    private fun parseVitals(frame: ProtocolFrame): DeviceEvent {
        val p = frame.payload
        if (p.size != 6) return DeviceEvent.Unparsed(frame)
        return DeviceEvent.VitalsReported(
            leftInBed = p[0],
            leftBreath = p[1],
            leftHeartRate = p[2],
            rightInBed = p[3],
            rightBreath = p[4],
            rightHeartRate = p[5],
        )
    }

    private fun parseDeviceInfo(frame: ProtocolFrame): DeviceEvent {
        val p = frame.payload
        if (p.size != 18) return DeviceEvent.Unparsed(frame)
        return DeviceEvent.DeviceInfoReported(
            imageType = p.subList(0, 2),
            vendorId = p.subList(2, 4),
            hardwareVersion = p.subList(4, 8),
            softwareVersion = p.subList(8, 12),
            wifiMac = p.subList(12, 18),
        )
    }

    private fun parseFault(frame: ProtocolFrame): DeviceEvent {
        val p = frame.payload
        if (p.size != 4) return DeviceEvent.Unparsed(frame)
        return DeviceEvent.FaultReported(
            functionCode = frame.functionCode,
            side = p[0],
            code = p.subList(1, 4),
        )
    }

    private fun parseUserReport(p: List<Int>): DeviceEvent.DeviceUserReported? {
        if (p.size < 6) return null
        return DeviceEvent.DeviceUserReported(
            userId = p[0],
            isMale = p[1] == 0x01,
            age = p[2],
            height = p[3],
            weight = p[4],
            side = p[5],
            nickname = p.drop(6).protocolCharsToString(),
        )
    }
}
