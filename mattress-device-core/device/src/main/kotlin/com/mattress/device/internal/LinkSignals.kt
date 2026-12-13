package com.mattress.device.internal

import com.mattress.device.ConnectionState
import com.mattress.device.LinkEvent
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

internal class LinkSignals {
    private val connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Idle)
    private val events = MutableSharedFlow<LinkEvent>(
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    val connection: StateFlow<ConnectionState> = connectionState.asStateFlow()
    val linkEvents: SharedFlow<LinkEvent> = events.asSharedFlow()

    fun publish(state: ConnectionState, event: LinkEvent) {
        connectionState.value = state
        events.tryEmit(event)
    }

    fun emitSend(result: Result<Unit>, bytes: Int) {
        val event = if (result.isSuccess) {
            LinkEvent.SendSucceeded(bytes)
        } else {
            LinkEvent.SendFailed(result.exceptionOrNull()?.message ?: "send failed")
        }
        events.tryEmit(event)
    }
}

internal class Epoch {
    private var token = 0

    fun issue(): Int = synchronized(this) { ++token }

    fun matches(issued: Int): Boolean = synchronized(this) { token == issued }

    fun bump() {
        synchronized(this) { token++ }
    }
}
