package com.majia.mjmattress.session

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed interface DeviceSignal {
    data object PairCancelled : DeviceSignal
    data class Paired(val name: String, val mac: String, val attempt: Long) : DeviceSignal
    data class BindSucceeded(val attempt: Long) : DeviceSignal
    data class BindFailed(val attempt: Long) : DeviceSignal
    data object BindAborted : DeviceSignal
    data class Unbound(val deviceId: String) : DeviceSignal
}

/** 只接受当前这一次配对的注册结果。0 表示已经取消，或还没有开始。 */
fun isCurrentBind(activeAttempt: Long, resultAttempt: Long): Boolean {
    return activeAttempt != 0L && activeAttempt == resultAttempt
}

/** 配网和解绑通知主页。进程里一份，替代 EventBus。 */
object DeviceSignals {
    private val sink = MutableSharedFlow<DeviceSignal>(extraBufferCapacity = 8)
    val events: SharedFlow<DeviceSignal> = sink.asSharedFlow()

    fun emit(signal: DeviceSignal) {
        sink.tryEmit(signal)
    }
}
