package com.mattress.device.internal

import kotlinx.coroutines.CompletableDeferred

/**
 * 一次只挂一个 GATT 写确认。
 * 超时后下一次回调视为过期，不能完成下一条写请求。
 */
internal class AckGate {
    private val lock = Any()
    private var pending: CompletableDeferred<Result<Unit>>? = null
    private var dropNextCallback = false

    fun arm(): CompletableDeferred<Result<Unit>> {
        val ack = CompletableDeferred<Result<Unit>>()
        synchronized(lock) {
            check(pending == null) { "write already in flight" }
            pending = ack
        }
        return ack
    }

    fun disarm(ack: CompletableDeferred<Result<Unit>>) {
        synchronized(lock) {
            if (pending === ack) pending = null
        }
    }

    fun expire(ack: CompletableDeferred<Result<Unit>>) {
        synchronized(lock) {
            if (pending === ack) {
                pending = null
                dropNextCallback = true
            }
        }
    }

    fun onCallback(result: Result<Unit>) {
        val ack = synchronized(lock) {
            if (dropNextCallback) {
                dropNextCallback = false
                return
            }
            val current = pending
            pending = null
            current
        }
        ack?.complete(result)
    }

    fun fail(error: Throwable) {
        val ack = synchronized(lock) {
            dropNextCallback = false
            val current = pending
            pending = null
            current
        }
        ack?.complete(Result.failure(error))
    }
}
