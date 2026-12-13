package com.mattress.device

import com.mattress.device.protocol.frameDisplayHex
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

data class DeviceFrame(
    val target: String,
    val sent: Boolean,
    val timestamp: Long,
    val hex: String,
)

internal class FrameTrace {
    private val events = MutableSharedFlow<DeviceFrame>(
        extraBufferCapacity = 128,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val frames = events.asSharedFlow()

    fun record(target: String, sent: Boolean, bytes: ByteArray) {
        if (events.subscriptionCount.value == 0) return
        events.tryEmit(DeviceFrame(target, sent, System.currentTimeMillis(), bytes.frameDisplayHex()))
    }
}
