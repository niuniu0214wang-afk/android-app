package com.mattress.device.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameCodecTest {
    @Test
    fun encodeThenDecodeWorkModeQuery() {
        val encoded = MattressCommands.queryWorkMode()
        val expectedHeader = byteArrayOf(0xA5.toByte(), 0xA5.toByte())
        assertArrayEquals(expectedHeader, encoded.copyOfRange(0, 2))
        assertEquals(0x5E, encoded.last().toInt() and 0xFF)

        val decoded = FrameCodec.decodeMattress(encoded)
        requireNotNull(decoded)
        assertEquals(MattressFunction.QUERY_WORK_MODE, decoded.functionCode)
        assertEquals(listOf(0x55), decoded.payload)
        assertEquals(false, decoded.uplink)
    }

    @Test
    fun mattressFunction01IsNotDecodedAsPillow() {
        val encoded = FrameCodec.encodeMattress(0x01, listOf(0x02, 0x03))
        val uplink = FrameCodec.asUplink(encoded)
        val mattress = FrameCodec.decodeMattress(uplink)
        val pillow = FrameCodec.decodePillow(uplink)
        requireNotNull(mattress)
        assertEquals(0x01, mattress.functionCode)
        assertEquals(listOf(0x02, 0x03), mattress.payload)
        assertNull(pillow)
    }

    @Test
    fun downlinkWifiIsRedactedAndUplinkAckIsVisible() {
        val downlink = MattressCommands.setWifi("ab", "cd")
        assertEquals("redacted", downlink.loggedPreview())

        val ok = FrameCodec.asUplink(FrameCodec.encodeMattress(MattressFunction.SET_WIFI, listOf(0x00)))
        assertEquals("b5b5e50100e65e", ok.loggedPreview())

        val failed = FrameCodec.asUplink(FrameCodec.encodeMattress(MattressFunction.SET_WIFI, listOf(0x01)))
        assertEquals("b5b5e50101e75e", failed.loggedPreview())
    }

    @Test
    fun wifiPacketContainsSsidAndPasswordUtf8() {
        val packet = MattressCommands.setWifi("ab", "cd")
        val frame = FrameCodec.decodeMattress(packet)
        requireNotNull(frame)
        assertEquals(MattressFunction.SET_WIFI, frame.functionCode)
        assertEquals(listOf(2, 2, 'a'.code, 'b'.code, 'c'.code, 'd'.code), frame.payload)
    }

    @Test
    fun nicknameMatchesSennixSingleByteChars() {
        val ascii = MattressCommands.addUser(true, 30, 170, 60, "AB", 1)
        val asciiFrame = FrameCodec.decodeMattress(ascii)!!
        assertEquals(listOf(0x01, 30, 170, 60, 1, 0x41, 0x42), asciiFrame.payload)

        val chinese = MattressCommands.addUser(true, 30, 170, 60, "床", 1)
        val chineseFrame = FrameCodec.decodeMattress(chinese)!!
        assertEquals("床".first().code and 0xFF, chineseFrame.payload.last())
        assertTrue(chineseFrame.payload.last() <= 0xFF)
    }

    @Test
    fun mj20SnoreReportAcceptsBothControllerChecksums() {
        val frame = byteArrayOf(0xB5.toByte(), 0xB5.toByte(), 1, 0xF8.toByte(), 1, 1, 0, 0x5E)
        for (checksum in listOf(0xFA, 0xFB)) {
            frame[6] = checksum.toByte()
            val assembled = FrameAssembler(FrameKind.Pillow).push(frame).single()
            assertEquals(DeviceEvent.PillowReport(0xF8, listOf(1)), MattressParser.parsePillow(assembled))
        }
        frame[6] = 0
        assertNull(FrameCodec.decodePillow(frame))
    }

    @Test
    fun badChecksumRejected() {
        val encoded = MattressCommands.queryWorkMode()
        encoded[encoded.size - 2] = (encoded[encoded.size - 2] + 1).toByte()
        assertNull(FrameCodec.decodeMattress(encoded))
    }

    @Test(expected = IllegalArgumentException::class)
    fun encodeRejectsPayloadLongerThan255() {
        FrameCodec.encodeMattress(MattressFunction.SET_WIFI, List(256) { 0x01 })
    }
}
