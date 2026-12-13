package com.mattress.device.internal

import kotlinx.coroutines.CompletableDeferred
import java.util.LinkedHashSet

/**
 * 发布确认。回调可能发生在 [observe] 之前，超时后的迟到回调必须丢掉。
 */
internal class CompletionAcks<K : Any> {
    private val pending = LinkedHashMap<K, CompletableDeferred<Result<Unit>>>()
    private val early = BoundedSet<K>(MAX_TRACKED)
    private val abandoned = BoundedSet<K>(MAX_TRACKED)
    private val lock = Any()

    fun onComplete(key: K) {
        val ack = synchronized(lock) {
            if (abandoned.remove(key)) return
            pending.remove(key) ?: run {
                early.add(key)
                return
            }
        }
        ack.complete(Result.success(Unit))
    }

    fun observe(key: K, ack: CompletableDeferred<Result<Unit>>, alreadyDone: Boolean) {
        synchronized(lock) {
            if (abandoned.contains(key)) return
            if (alreadyDone || early.remove(key)) {
                ack.complete(Result.success(Unit))
                return
            }
            pending[key] = ack
            if (early.remove(key)) {
                pending.remove(key)
                ack.complete(Result.success(Unit))
            }
        }
    }

    fun abandon(key: K) {
        synchronized(lock) {
            pending.remove(key)
            abandoned.add(key)
        }
    }

    fun failAll(error: Throwable) {
        val waiting = synchronized(lock) {
            val current = pending.values.toList()
            pending.clear()
            early.clear()
            abandoned.clear()
            current
        }
        waiting.forEach { it.complete(Result.failure(error)) }
    }

    private companion object {
        const val MAX_TRACKED = 64
    }
}

internal class BoundedSet<T : Any>(private val max: Int) {
    private val items = LinkedHashSet<T>()

    fun add(value: T) {
        if (!items.add(value)) return
        if (items.size > max) {
            val oldest = items.first()
            items.remove(oldest)
        }
    }

    fun remove(value: T): Boolean = items.remove(value)

    fun contains(value: T): Boolean = items.contains(value)

    fun clear() = items.clear()

    fun size(): Int = items.size
}
