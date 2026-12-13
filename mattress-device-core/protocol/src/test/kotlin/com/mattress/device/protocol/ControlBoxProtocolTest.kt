package com.mattress.device.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ControlBoxProtocolTest {
    @Test
    fun workModeIncludesEonOnly09() {
        assertEquals(8, WorkMode.WAKE.code)
        assertEquals(9, WorkMode.ANTI_STATIC.code)
        assertEquals(WorkMode.ANTI_STATIC, WorkMode.from(9))
    }

    @Test
    fun eonLastZoneIsCalfAndDefaultLastZoneIsFoot() {
        assertEquals(AirbagZone.CALF, MattressLayout.EON_FLAGSHIP.zones.last())
        assertEquals(AirbagZone.FOOT, MattressLayout.DEFAULT.zones.last())
        assertNull(MattressLayout.DUAL_BOX.zones.first())
        assertEquals(AirbagZone.SHOULDER_1, MattressLayout.DUAL_BOX.zones[1])
    }

    @Test
    fun queryPressureSendsSideOnly() {
        val frame = FrameCodec.decodeMattress(MattressCommands.queryPressure(BedSide.RIGHT.code))
        requireNotNull(frame)
        assertEquals(MattressFunction.PRESSURE_LIST, frame.functionCode)
        assertEquals(listOf(BedSide.RIGHT.code), frame.payload)
    }

    @Test
    fun pressureKeepsEmptyChannelAndHighByteFirst() {
        val channels = MutableList(18) { 0 }
        channels[0] = 7
        channels[1] = BedSide.LEFT.code
        channels[2] = 0x03
        channels[3] = 0xE8
        channels[16] = 0xFF
        channels[17] = 0xFF
        val event = uplink(MattressFunction.PRESSURE_LIST, channels) as DeviceEvent.PressureReported
        assertEquals(7, event.userId)
        assertEquals(0x03E8, event.channels[0].highByteFirst)
        assertFalse(event.channels[0].empty)
        assertTrue(event.channels[7].empty)
    }

    @Test
    fun firmnessMapsMissingAirbagToNull() {
        val event = uplink(
            MattressFunction.QUERY_BODY_LEVELS,
            listOf(1, 0xFF, 20, 0xFF, 40, 0xFF, 0xFF, 0xFF, 0xFF),
        ) as DeviceEvent.FirmnessReported
        assertNull(event.channels[0])
        assertEquals(20, event.channels[1])
    }

    @Test
    fun setFirmnessWritesEightChannels() {
        val levels = MattressLayout.EON_FLAGSHIP.channels(mapOf(AirbagZone.HEAD to 20, AirbagZone.CALF to 80))
        val frame = FrameCodec.decodeMattress(MattressCommands.setFirmness(1, levels))
        requireNotNull(frame)
        assertEquals(MattressFunction.SET_BODY_OR_HEAD, frame.functionCode)
        assertEquals(listOf(1, 20, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 80), frame.payload)
    }

    @Test
    fun quickFirmnessMatchesIosChannelLayouts() {
        val basic = FrameCodec.decodeMattress(MattressCommands.setQuickFirmness(1, 15, pro = false))
        val pro = FrameCodec.decodeMattress(MattressCommands.setQuickFirmness(2, 100, pro = true))

        requireNotNull(basic)
        requireNotNull(pro)
        assertEquals(listOf(1, 0xFF, 15, 0xFF, 15, 15, 0xFF, 0xFF, 0xFF), basic.payload)
        assertEquals(listOf(2, 0xFF, 100, 100, 100, 100, 100, 100, 0xFF), pro.payload)
    }

    @Test
    fun airbagAdjustingAndFirmnessAck() {
        val adjusting = uplink(
            MattressFunction.AUTO_ADJUST_PRESSURE,
            listOf(2, 0x01, 0x00, 0xFF, 0x00, 0x00, 0x00, 0x00, 0x00),
        ) as DeviceEvent.AirbagAdjustingReported
        assertEquals(AdjustFlag.ADJUSTING, AdjustFlag.from(adjusting.channels[0]))
        assertEquals(AdjustFlag.IDLE, AdjustFlag.from(adjusting.channels[1]))
        assertEquals(AdjustFlag.ABSENT, AdjustFlag.from(adjusting.channels[2]))

        val failed = uplink(MattressFunction.SET_BODY_OR_HEAD, listOf(0x01)) as DeviceEvent.AdjustFinished
        assertFalse(failed.success)
    }

    @Test
    fun autoIntensityFailureIsNotALevel() {
        val event = uplink(MattressFunction.SET_AUTO_LEVEL, listOf(1, 0x00)) as DeviceEvent.AutoIntensitySetAck
        assertFalse(event.success)
        val ok = uplink(MattressFunction.SET_AUTO_LEVEL, listOf(1, 0x02)) as DeviceEvent.AutoIntensitySetAck
        assertTrue(ok.success)
        assertEquals(AutoIntensity.STANDARD.code, ok.level)
    }

    @Test
    fun e4UsesPayloadLengthToSeparateQueryAndSet() {
        val query = FrameCodec.decodeMattress(
            MattressCommands.queryAutoFunctionStatus(BedSide.RIGHT.code),
        )
        val set = FrameCodec.decodeMattress(
            MattressCommands.setAutoIntensity(BedSide.RIGHT.code, AutoIntensity.STANDARD.code),
        )
        requireNotNull(query)
        requireNotNull(set)
        assertEquals(MattressFunction.SET_AUTO_LEVEL, query.functionCode)
        assertEquals(listOf(BedSide.RIGHT.code), query.payload)
        assertEquals(listOf(BedSide.RIGHT.code, AutoIntensity.STANDARD.code), set.payload)
    }

    @Test
    fun e4SevenByteStatusReportsRightWaveMode() {
        val event = uplink(
            MattressFunction.SET_AUTO_LEVEL,
            listOf(0x02, 0x04, 0x01, 0x02, 0x00, 0x0F, 0x00),
        ) as DeviceEvent.AutoFunctionStatusReported

        assertEquals(BedSide.RIGHT.code, event.side)
        assertEquals(WorkMode.WAVE.code, event.workMode)
        assertTrue(event.running)
        assertEquals(AutoIntensity.STANDARD.code, event.intensity)
        assertEquals(15, event.remainingMinutes)
        assertTrue(event.success)

        val telemetry = TelemetryReducer.reduce(MattressTelemetry(), event)
        assertEquals(WorkMode.WAVE.code, telemetry.rightMode)
    }

    @Test
    fun deviceInfoTreatsAllFfMacAsNoWifi() {
        val payload = List(12) { 0x01 } + List(6) { 0xFF }
        val event = uplink(MattressFunction.QUERY_DEVICE_INFO, payload) as DeviceEvent.DeviceInfoReported
        assertEquals(listOf(0x01, 0x01), event.imageType)
        assertTrue(event.wifiMacAbsent)
    }

    @Test
    fun bmiAndFaultShareTheUplinkShape() {
        val bmi = uplink(MattressFunction.QUERY_BMI, listOf(0x03, 0x01, 0x00, 0x00)) as DeviceEvent.FaultReported
        assertEquals(0x03, bmi.side)
        assertEquals(listOf(0x01, 0x00, 0x00), bmi.code)
        val fault = uplink(MattressFunction.UPDATE_ERROR, listOf(0x01, 0x02, 0x00, 0x00)) as DeviceEvent.FaultReported
        assertEquals(MattressFunction.UPDATE_ERROR, fault.functionCode)
        assertEquals(0x02, fault.code[0])
    }

    @Test
    fun heatSetAndQuery() {
        val down = FrameCodec.decodeMattress(MattressCommands.setHeat(BedSide.LEFT.code, HeatGear.DUTY_75.code))
        requireNotNull(down)
        assertEquals(listOf(1, HeatGear.DUTY_75.code), down.payload)
        val query = FrameCodec.decodeMattress(MattressCommands.queryHeat())
        requireNotNull(query)
        assertEquals(listOf(0xFF), query.payload)
        val levels = uplink(MattressFunction.QUERY_HEAT, listOf(0x00, 0x03)) as DeviceEvent.HeatLevelsReported
        assertEquals(HeatGear.OFF.code, levels.left)
        assertEquals(HeatGear.DUTY_100.code, levels.right)
    }

    @Test
    fun ssidRejectsUnsupportedCharacters() {
        assertThrows { MattressCommands.setWifi("a b", "secret") }
        assertThrows { MattressCommands.setWifi("a".repeat(31), "secret") }
    }

    @Test
    fun documentedAddendsChecksumToLowByte2b() {
        val body = listOf(0xF0, 0x08, 0x01, 0x1B, 0xAF, 0x37, 0x01, 0x54, 0x6F, 0x6D)
        val encoded = FrameCodec.encodeMattress(body[0], body.drop(2))
        assertEquals(0x2B, encoded[encoded.size - 2].toInt() and 0xFF)
    }

    @Test
    fun presenceAndSessionUseTheDocumentedJson() {
        val online = MattressParser.parsePresencePayload(
            """{"event":"ONLINE","mac":"aabbccddeeff","subDeviceId":21,"at":"2026-07-31 21:42:00"}""",
        )
        assertEquals(true, (online as DeviceEvent.PresenceChanged).online)
        val offline = MattressParser.parsePresencePayload(
            """{"event":"OFFLINE","mac":"aabbccddeeff","subDeviceId":21,"at":"2026-07-31 21:45:00","reason":"keepalive_timeout"}""",
        )
        assertEquals(false, (offline as DeviceEvent.PresenceChanged).online)
        assertNull(MattressParser.parsePresencePayload(""))
        assertNull(MattressParser.parsePresencePayload("   "))

        val kicked = MattressParser.parseSessionPayload(
            """{"event":"LOGGED_OUT","reason":"LOGIN_ELSEWHERE","invalidateBelowVersion":2}""",
        ) as DeviceEvent.SessionLoggedOut
        assertEquals("LOGIN_ELSEWHERE", kicked.reason)
        assertEquals(2, kicked.invalidateBelowVersion)
        val changed = MattressParser.parseSessionPayload(
            """{"event":"LOGGED_OUT","reason":"PASSWORD_CHANGED","invalidateBelowVersion":3}""",
        ) as DeviceEvent.SessionLoggedOut
        assertEquals("PASSWORD_CHANGED", changed.reason)
        assertNull(MattressParser.parseSessionPayload(""))
        val bare = MattressParser.parseSessionPayload(
            """{"event":"LOGGED_OUT","reason":"LOGIN_ELSEWHERE"}""",
        ) as DeviceEvent.SessionLoggedOut
        assertEquals("LOGIN_ELSEWHERE", bare.reason)
        assertNull(bare.invalidateBelowVersion)
        assertNull(MattressParser.parseSessionPayload("""{"event":"PING"}"""))
    }

    @Test
    fun echoedWorkModeSetAckCarriesSideAndMode() {
        val event = uplink(MattressFunction.SET_WORK_MODE, listOf(1, 3))
        assertEquals(DeviceEvent.WorkModeSetAck(side = 1, mode = 3, inProgress = false), event)
    }

    @Test
    fun framePayloadIsLowercaseHexAscii() {
        val raw = byteArrayOf(0xA5.toByte(), 0xA5.toByte(), 0xE0.toByte(), 0x01, 0x55, 0x36, 0x5E)
        val hex = raw.toHexAscii()
        assertEquals("a5a5e00155365e", hex.toString(Charsets.US_ASCII))
        assertEquals(raw.size, hex.toFrameBytes().size)
        assertEquals(0xA5, hex.toFrameBytes()[0].toInt() and 0xFF)
    }

    @Test
    fun hexAsciiTelemetryBecomesAFrame() {
        val raw = FrameCodec.encodeMattress(MattressFunction.QUERY_WORK_MODE, listOf(1, 2))
        val hex = raw.joinToString("") { "%02x".format(it) }.toByteArray(Charsets.US_ASCII)
        val decoded = hex.toFrameBytes()
        assertEquals(raw.size, decoded.size)
        assertEquals(0xA5, decoded[0].toInt() and 0xFF)
        assertEquals(0xE0, decoded[2].toInt() and 0xFF)
    }

    @Test
    fun previewKeepsShortPayloadAndMarksRemainder() {
        assertEquals("""{"event":"ONLINE"}""", """{"event":"ONLINE"}""".toByteArray(Charsets.US_ASCII).preview())
        val binary = byteArrayOf(0xB5.toByte(), 0xB5.toByte(), 0xE0.toByte())
        assertEquals("b5b5e0", binary.preview())
        assertEquals("111111…(+3)", ByteArray(6) { 0x11 }.preview(limit = 3))
    }

    @Test
    fun frameBytesKeepsBinaryAndNonHex() {
        val binary = byteArrayOf(0xB5.toByte(), 0xB5.toByte(), 0xE0.toByte(), 0x01, 0x02, 0x5E)
        assertTrue(binary.toFrameBytes() === binary)
        val odd = "a5a5e00155365".toByteArray(Charsets.US_ASCII)
        assertTrue(odd.toFrameBytes() === odd)
        val text = "zzzzzzzzzzzz".toByteArray(Charsets.US_ASCII)
        assertTrue(text.toFrameBytes() === text)
    }

    private fun uplink(functionCode: Int, payload: List<Int>): DeviceEvent {
        val bytes = FrameCodec.asUplink(FrameCodec.encodeMattress(functionCode, payload))
        return MattressParser.parseMattress(bytes)!!
    }

    private fun assertThrows(block: () -> Unit) {
        try {
            block()
        } catch (_: IllegalArgumentException) {
            return
        }
        throw AssertionError("expected IllegalArgumentException")
    }
}
