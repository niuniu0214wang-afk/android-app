package com.majia.mjmattress.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.majia.mjmattress.log.MjLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** 正在丢失的那张网、以及没有互联网能力的网，都不能算手机还有网。 */
fun phoneNetworkOn(hasActive: Boolean, activeIsLost: Boolean, hasInternet: Boolean): Boolean {
    if (!hasActive || activeIsLost) return false
    return hasInternet
}

/** 记下刚丢失的网。之后的能力回调如果还指着它，不能当成网络恢复。 */
class LostNetwork {
    private var id: Any? = null

    fun noteLost(networkId: Any) {
        id = networkId
    }

    fun noteAvailable(networkId: Any) {
        if (id == networkId) id = null
    }

    fun isLost(activeId: Any?): Boolean = id != null && activeId == id
}

/**
 * 进程里一份手机网络状态。应用启动时开始听，任何页面都可以读 [online]。
 */
object AppNetwork {
    private const val TAG = "Network"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val state = MutableStateFlow(true)
    private val lost = LostNetwork()
    private var started = false

    val online: StateFlow<Boolean> = state.asStateFlow()

    fun start(context: Context) {
        if (started) return
        val manager = context.applicationContext.getSystemService(ConnectivityManager::class.java) ?: return
        publish(current(manager))
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                lost.noteAvailable(network)
                publish(current(manager))
            }

            override fun onLost(network: Network) {
                lost.noteLost(network)
                publish(current(manager))
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                publish(current(manager, reported = network, reportedInternet = networkCapabilities.hasInternet()))
            }
        }
        try {
            manager.registerDefaultNetworkCallback(callback)
            started = true
        } catch (error: RuntimeException) {
            MjLog.tag(TAG).e("network callback failed", error)
        }
    }

    private fun current(
        manager: ConnectivityManager,
        reported: Network? = null,
        reportedInternet: Boolean? = null,
    ): Boolean {
        val active = manager.activeNetwork
        val lostNow = lost.isLost(active)
        val internet = when {
            lostNow || active == null -> false
            reported != null && active == reported && reportedInternet != null -> reportedInternet
            else -> manager.getNetworkCapabilities(active)?.hasInternet() == true
        }
        return phoneNetworkOn(hasActive = active != null, activeIsLost = lostNow, hasInternet = internet)
    }

    private fun publish(on: Boolean) {
        scope.launch {
            if (state.value == on) return@launch
            state.value = on
            MjLog.tag(TAG).i("network ${if (on) "on" else "off"}")
        }
    }
}

private fun NetworkCapabilities.hasInternet(): Boolean =
    hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
