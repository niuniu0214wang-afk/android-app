package com.majia.mjmattress.ui.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.majia.mjmattress.R
import com.majia.mjmattress.app.DeviceManager
import com.majia.mjmattress.app.AppInfo
import com.majia.mjmattress.log.MjLog
import com.majia.mjmattress.session.ControlRoute
import com.majia.mjmattress.session.DeviceLink
import com.majia.mjmattress.session.DeviceSession
import com.majia.mjmattress.ui.discover.wifiFrame
import com.mattress.device.protocol.DeviceEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield

@HiltViewModel
class WifiReprovisionViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val session: DeviceSession,
) : ViewModel() {
    var notice by mutableStateOf<String?>(null)
        private set
    var provisioning by mutableStateOf(false)
        private set
    var completed by mutableStateOf(false)
        private set

    private var job: Job? = null

    fun connect() {
        val device = DeviceManager.getInstance().deviceInfo ?: return
        session.ensureBle(device.mac, device.model)
    }

    fun provision(ssid: String, password: String) {
        val isPillow = AppInfo.controlKind(DeviceManager.getInstance().deviceInfo?.model.orEmpty()) == "pillow"
        val frame = wifiFrame(ssid, password, isPillow)
        if (frame == null) {
            val tooLong = ssid.trim().toByteArray().size + password.toByteArray().size + 2 > 255
            notice = context.getString(if (tooLong) R.string.wifi_password_too_long else R.string.wifi_ssid_invalid)
            return
        }
        val device = DeviceManager.getInstance().deviceInfo
        if (device == null) {
            notice = context.getString(R.string.device_unavailable)
            return
        }
        job?.cancel()
        notice = null
        provisioning = true
        job = viewModelScope.launch {
            session.ensureBle(device.mac, device.model)
            val connected = withTimeoutOrNull(BLE_CONNECT_TIMEOUT_MS) {
                session.channels.first { it.ble is DeviceLink.Up }
            } != null
            if (!connected) {
                provisioning = false
                notice = context.getString(R.string.wifi_ble_connecting)
                return@launch
            }
            var sendFailed = false
            val ack = withTimeoutOrNull(PROVISION_TIMEOUT_MS) {
                val waiting = async { session.bleEvents.filterIsInstance<DeviceEvent.WifiProvisionAck>().first() }
                yield()
                if (session.sendOn(ControlRoute.Ble, frame).isFailure) {
                    sendFailed = true
                    waiting.cancel()
                    return@withTimeoutOrNull null
                }
                waiting.await()
            }
            if (ack?.success == true) {
                MjLog.tag(TAG).i("wifi reprovision ack ok")
                completed = true
                return@launch
            }
            provisioning = false
            notice = context.getString(
                when {
                    ack != null -> R.string.wifi_provision_rejected
                    sendFailed -> R.string.wifi_provision_failed
                    else -> R.string.wifi_provision_timeout
                },
            )
        }
    }

    override fun onCleared() {
        job?.cancel()
        super.onCleared()
    }

    private companion object {
        const val TAG = "WifiProvision"
        const val BLE_CONNECT_TIMEOUT_MS = 10_000L
        const val PROVISION_TIMEOUT_MS = 30_000L
    }
}
