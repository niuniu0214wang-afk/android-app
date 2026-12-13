package com.mattress.device.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameAssemblerTest {
    @Test
    fun reassemblesChunkedUplink() {
        val frame = FrameCodec.asUplink(MattressCommands.queryWorkMode())
        val assembler = FrameAssembler(FrameKind.Mattress)
        assertTrue(assembler.push(frame.copyOfRange(0, 3)).isEmpty())
        val complete = assembler.push(frame.copyOfRange(3, frame.size))
        assertEquals(1, complete.size)
        assertArrayEquals(frame, complete.single())
    }

    @Test
    fun extractsTwoFramesFromOneChunk() {
        val first = FrameCodec.asUplink(
            FrameCodec.encodeMattress(MattressFunction.QUERY_WORK_MODE, listOf(1, 2)),
        )
        val second = FrameCodec.asUplink(
            FrameCodec.encodeMattress(MattressFunction.HEART_RATE, listOf(0, 70, 15, 0, 72, 16)),
        )
        val assembler = FrameAssembler(FrameKind.Mattress)
        val frames = assembler.push(first + second)
        assertEquals(2, frames.size)
        assertArrayEquals(first, frames[0])
        assertArrayEquals(second, frames[1])
    }

    @Test
    fun skipsJunkBeforeHeader() {
        val frame = FrameCodec.asUplink(MattressCommands.queryWorkMode())
        val assembler = FrameAssembler(FrameKind.Mattress)
        val frames = assembler.push(byteArrayOf(0x00, 0x11) + frame)
        assertEquals(1, frames.size)
        assertArrayEquals(frame, frames.single())
    }

    @Test
    fun pillowAssemblerDoesNotAcceptMattressFrame() {
        val mattress = FrameCodec.asUplink(MattressCommands.queryWorkMode())
        val assembler = FrameAssembler(FrameKind.Pillow)
        assertTrue(assembler.push(mattress).isEmpty())
    }

    @Test
    fun reassemblesHeaderSplitAcrossChunks() {
        val frame = FrameCodec.asUplink(MattressCommands.queryWorkMode())
        val assembler = FrameAssembler(FrameKind.Mattress)
        assertTrue(assembler.push(byteArrayOf(frame[0])).isEmpty())
        val complete = assembler.push(frame.copyOfRange(1, frame.size))
        assertEquals(1, complete.size)
        assertArrayEquals(frame, complete.single())
    }
}
