package com.mattress.device.internal

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AckGateTest {
    @Test
    fun callbackCompletesArmedWrite() = runBlocking {
        val gate = AckGate()
        val ack = gate.arm()
        gate.onCallback(Result.success(Unit))
        assertTrue(ack.await().isSuccess)
    }

    @Test
    fun expiredCallbackDoesNotCompleteNextWrite() = runBlocking {
        val gate = AckGate()
        val first = gate.arm()
        gate.expire(first)
        gate.onCallback(Result.success(Unit))

        val second = gate.arm()
        assertTrue(second.isActive)
        gate.onCallback(Result.failure(IllegalStateException("status=5")))
        assertEquals("status=5", second.await().exceptionOrNull()?.message)
    }

    @Test
    fun failClearsExpiredCallbackFlag() = runBlocking {
        val gate = AckGate()
        val first = gate.arm()
        gate.expire(first)
        gate.fail(IllegalStateException("closed"))

        val second = gate.arm()
        gate.onCallback(Result.success(Unit))
        assertTrue(second.await().isSuccess)
    }
}
