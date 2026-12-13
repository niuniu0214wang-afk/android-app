package com.mattress.device.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MattressParserTest {
    @Test
    fun parseWorkModeE0() {
        val uplink = FrameCodec.asUplink(
            FrameCodec.encodeMattress(MattressFunction.QUERY_WORK_MODE, listOf(1, 2)),
        )
        val event = MattressParser.parseMattress(uplink)
        assertTrue(event is DeviceEvent.WorkModeReported)
        event as DeviceEvent.WorkModeReported
        assertEquals(1, event.leftMode)
        assertEquals(2, event.rightMode)
    }

    @Test
    fun parseBodyPressureF6NineBytes() {
        val payload = listOf(1, 10, 20, 30, 40, 50, 60, 70, 80)
        val uplink = FrameCodec.asUplink(
            FrameCodec.encodeMattress(MattressFunction.QUERY_BODY_LEVELS, payload),
        )
        val event = MattressParser.parseMattress(uplink) as DeviceEvent.FirmnessReported
        assertEquals(1, event.side)
        assertEquals(listOf(10, 20, 30, 40, 50, 60, 70, 80), event.channels)
    }

    @Test
    fun parseAdjustFinishedF7() {
        val uplink = FrameCodec.asUplink(
            FrameCodec.encodeMattress(MattressFunction.SET_BODY_OR_HEAD, listOf(0)),
        )
        val event = MattressParser.parseMattress(uplink) as DeviceEvent.AdjustFinished
        assertEquals(true, event.success)
    }

    @Test
    fun parseVitalsE7() {
        val uplink = FrameCodec.asUplink(
            FrameCodec.encodeMattress(
                MattressFunction.HEART_RATE,
                listOf(0x01, 15, 70, 0xFF, 0xFF, 0xFF),
            ),
        )
        val event = MattressParser.parseMattress(uplink) as DeviceEvent.VitalsReported
        assertEquals(InBedState.SUPINE, event.leftInBedState)
        assertEquals(15, event.leftBreathOrNull)
        assertEquals(70, event.leftHeartRateOrNull)
        assertNull(event.rightInBedState)
        assertNull(event.rightBreathOrNull)
        assertNull(event.rightHeartRateOrNull)
    }

    @Test
    fun parseAiStrategyF8DocumentedFrame() {
        val uplink = Hex.fromHex("B5 B5 F8 05 01 00 00 00 00 FE 5E")
        val event = MattressParser.parseMattress(uplink) as DeviceEvent.AiStrategyReported
        assertEquals(1, event.side)
        assertEquals(0, event.feel)
        assertEquals(false, event.stopSnoring)
    }

    @Test
    fun parseUserF1() {
        val payload = listOf(3, 0x01, 28, 175, 70, 1) + "AB".toProtocolChars()
        val uplink = FrameCodec.asUplink(
            FrameCodec.encodeMattress(MattressFunction.QUERY_USER, payload),
        )
        val event = MattressParser.parseMattress(uplink) as DeviceEvent.DeviceUserReported
        assertEquals(3, event.userId)
        assertEquals(true, event.isMale)
        assertEquals("AB", event.nickname)
        assertEquals(1, event.side)
    }

    @Test
    fun parsePillowPartAdjust() {
        val uplink = FrameCodec.asUplink(PillowCommands.adjustPartPressure(5, 40))
        val event = MattressParser.parsePillow(uplink) as DeviceEvent.PillowPartAdjusted
        assertEquals(5, event.part)
        assertNull(MattressParser.parseMattress(uplink))
    }

    @Test
    fun pillowWifiUsesPillowFrameAndParsesAck() {
        val command = PillowCommands.setWifi("Home_24G", "secret")
        val downlink = FrameCodec.decodePillow(command)!!
        assertEquals(MattressFunction.SET_WIFI, downlink.functionCode)

        val ack = FrameCodec.asUplink(FrameCodec.encodePillow(MattressFunction.SET_WIFI, listOf(0)))
        assertEquals(DeviceEvent.WifiProvisionAck(true), MattressParser.parsePillow(ack))
    }

    @Test
    fun presenceOnlyExplicitOnlineOffline() {
        assertEquals(
            false,
            MattressParser.parsePresencePayload("""{"event":"OFFLINE","mac":"aabbccddeeff"}""")?.online,
        )
        assertEquals(
            true,
            MattressParser.parsePresencePayload("""{"event":"ONLINE","mac":"aabbccddeeff"}""")?.online,
        )
        assertNull(MattressParser.parsePresencePayload(""))
        assertNull(MattressParser.parsePresencePayload("hello"))
        assertNull(MattressParser.parsePresencePayload("ONLINE"))
    }

    @Test
    fun workModeSetAckUpdatesThatSide() {
        val start = MattressTelemetry(leftMode = 2, rightMode = 2)
        val started = TelemetryReducer.reduce(
            start,
            DeviceEvent.WorkModeSetAck(side = BedSide.LEFT.code, mode = 1, inProgress = true),
        )
        assertEquals(start, started)
        val manual = TelemetryReducer.reduce(
            start,
            DeviceEvent.WorkModeSetAck(side = BedSide.LEFT.code, mode = 1, inProgress = false),
        )
        assertEquals(1, manual.leftMode)
        assertEquals(2, manual.rightMode)
    }

    @Test
    fun telemetryReducerIgnoresAdjustFinished() {
        val start = MattressTelemetry(leftMode = 1)
        val reduced = TelemetryReducer.reduce(start, DeviceEvent.AdjustFinished(success = false))
        assertEquals(start, reduced)
    }
}
