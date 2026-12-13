package com.mattress.device.internal

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

class CompletionAcksTest {
    @Test
    fun completionBeforeObserveStillSucceeds() = runBlocking {
        val acks = CompletionAcks<Int>()
        acks.onComplete(7)
        val ack = CompletableDeferred<Result<Unit>>()
        acks.observe(7, ack, alreadyDone = false)
        assertTrue(ack.await().isSuccess)
    }

    @Test
    fun abandonedCompletionIsIgnored() = runBlocking {
        val acks = CompletionAcks<Int>()
        val ack = CompletableDeferred<Result<Unit>>()
        acks.observe(3, ack, alreadyDone = false)
        acks.abandon(3)
        acks.onComplete(3)
        assertTrue(ack.isActive)
    }

    @Test
    fun oldestEarlyCompletionIsDroppedAtCapacity() = runBlocking {
        val acks = CompletionAcks<Int>()
        for (i in 0 until 65) acks.onComplete(i)

        val oldest = CompletableDeferred<Result<Unit>>()
        acks.observe(0, oldest, alreadyDone = false)
        assertTrue(oldest.isActive)

        val newest = CompletableDeferred<Result<Unit>>()
        acks.observe(64, newest, alreadyDone = false)
        assertTrue(newest.await().isSuccess)
    }
}
