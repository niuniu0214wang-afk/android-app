package com.majia.mjmattress.ui.device

import androidx.lifecycle.ViewModel
import com.majia.mjmattress.session.ControlVisit
import com.majia.mjmattress.session.DeviceSession
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/**
 * 跟控制页路由同生共死。
 * 设置页盖在上面时这条路由还在，连接保留；返回离开控制页时才断开。
 */
@HiltViewModel
class DeviceControlViewModel @Inject constructor(
    private val session: DeviceSession,
) : ViewModel() {

    private val visit = ControlVisit()
    private var onRouteCleared: (() -> Unit)? = null

    /** 这次路由第一次显示才返回 true。设置页返回和旋转都是 false。 */
    fun openVisit(): Boolean = visit.onShown()

    fun bindRouteCleared(action: () -> Unit) {
        onRouteCleared = action
    }

    override fun onCleared() {
        onRouteCleared?.invoke()
        session.disConnectAll()
    }
}
