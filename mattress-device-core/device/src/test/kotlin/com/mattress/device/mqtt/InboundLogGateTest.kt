package com.mattress.device.mqtt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InboundLogGateTest {
    @Test
    fun sameFunctionWaitsThenCountsSkips() {
        var time = 0L
        val gate = InboundLogGate(intervalMs = 5_000L) { time }
        assertEquals(0, gate.admit(0xF6))
        time = 500
        assertNull(gate.admit(0xF6))
        time = 1_000
        assertNull(gate.admit(0xF6))
        time = 5_000
        assertEquals(2, gate.admit(0xF6))
    }

    @Test
    fun functionChangeLogsImmediately() {
        var time = 0L
        val gate = InboundLogGate(intervalMs = 5_000L) { time }
        gate.admit(0xF6)
        time = 200
        assertNull(gate.admit(0xF6))
        assertEquals(0, gate.admit(0xE1))
        assertEquals(0, gate.admit(0xF6))
    }

    @Test
    fun nonFrameIsNeverHeld() {
        val gate = InboundLogGate(intervalMs = 5_000L) { 0L }
        assertEquals(0, gate.admit(null))
        assertEquals(0, gate.admit(null))
        assertNull(inboundFunction(byteArrayOf(0x7B, 0x22)))
        assertEquals(0xF6, inboundFunction(byteArrayOf(0xB5.toByte(), 0xB5.toByte(), 0xF6.toByte())))
    }
}
