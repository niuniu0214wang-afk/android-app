package com.majia.mjmattress.ui.screen

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.majia.mjmattress.R
import com.majia.mjmattress.app.DeviceManager
import com.majia.mjmattress.app.AppInfo
import com.majia.mjmattress.network.NetRepository
import com.majia.mjmattress.network.model.NetworkResult
import com.google.gson.JsonObject
import com.majia.mjmattress.session.DeviceSession
import com.majia.mjmattress.session.DeviceSignal
import com.majia.mjmattress.session.DeviceSignals
import com.mattress.device.protocol.DeviceEvent
import com.mattress.device.protocol.MattressCommands
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class DeviceDetailsViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val authRepository: NetRepository,
    private val session: DeviceSession,
) : ViewModel() {

    var unbindDeviceResult by mutableStateOf(false)
        private set
    var workLevel by mutableIntStateOf(1)
        private set
    var deviceName by mutableStateOf(DeviceManager.getInstance().deviceInfo?.name.orEmpty())
        private set
    var otaPackages by mutableStateOf<List<JsonObject>>(emptyList())
        private set
    var operationMessage by mutableStateOf<String?>(null)
        private set

    private var side = 1
    private var started = false
    private var unbinding = false

    fun start(bedSide: Int) {
        if (started) return
        started = true
        side = bedSide
        if (AppInfo.controlKind(DeviceManager.getInstance().deviceInfo?.model.orEmpty()) == "pillow") return
        viewModelScope.launch {
            launch {
                session.bleEvents.collect { event -> applyIntensity(event) }
            }
            launch {
                session.mqttEvents.collect { event -> applyIntensity(event) }
            }
            session.sendCmd(MattressCommands.queryAutoIntensity(side))
        }
    }

    fun consumeUnbind(): Boolean {
        if (!unbindDeviceResult) return false
        unbindDeviceResult = false
        return true
    }

    fun setIntensity(index: Int) {
        session.sendCmd(MattressCommands.setAutoIntensity(side, index))
    }

    fun renameDevice(name: String) {
        val deviceId = DeviceManager.getInstance().deviceInfo?.id ?: return
        if (name.isBlank()) return
        viewModelScope.launch {
            when (val result = authRepository.editDevice(deviceId, name)) {
                is NetworkResult.Success -> {
                    deviceName = name.trim()
                    DeviceManager.getInstance().renameCurrent(deviceName)
                    operationMessage = appContext.getString(R.string.ok)
                }
                is NetworkResult.Error -> operationMessage = result.message
                is NetworkResult.Exception -> operationMessage = result.e.localizedMessage
            }
        }
    }

    fun checkFirmware(hardwareVersion: String, softwareVersion: String) {
        val subDeviceId = DeviceManager.getInstance().deviceInfo?.subDeviceId ?: return
        viewModelScope.launch {
            when (val result = authRepository.getOtaPackages(
                subDeviceId,
                hardwareVersion.toIntOrNull() ?: 1,
                softwareVersion.toIntOrNull() ?: 1,
                includeWifiModules = DeviceManager.getInstance().deviceInfo?.model?.let(AppInfo::usesWifi) == true,
            )) {
                is NetworkResult.Success -> {
                    otaPackages = result.data
                    operationMessage = if (result.data.isEmpty()) "No firmware update" else null
                }
                is NetworkResult.Error -> operationMessage = result.message
                is NetworkResult.Exception -> operationMessage = result.e.localizedMessage
            }
        }
    }

    fun performUnbindDevice() {
        if (unbinding) return
        val deviceId = DeviceManager.getInstance().deviceInfo?.id
            ?.takeIf { it.isNotBlank() && it != "0" }
        if (deviceId == null) {
            toast(appContext.getString(R.string.unbind_failed))
            return
        }
        unbinding = true
        unbindDeviceResult = false
        viewModelScope.launch {
            try {
                when (val result = authRepository.unbindDevice(deviceId)) {
                    is NetworkResult.Success -> {
                        DeviceSignals.emit(DeviceSignal.Unbound(deviceId))
                        unbindDeviceResult = true
                    }
                    is NetworkResult.Error -> {
                        toast(result.message.ifBlank { appContext.getString(R.string.unbind_failed) })
                    }
                    is NetworkResult.Exception -> toast(appContext.getString(R.string.network_error))
                }
            } finally {
                unbinding = false
            }
        }
    }

    private fun toast(message: String) {
        Toast.makeText(appContext, message, Toast.LENGTH_SHORT).show()
    }

    private fun applyIntensity(event: DeviceEvent) {
        if (event is DeviceEvent.AutoIntensityReported && event.side == side) {
            workLevel = event.level
        }
    }
}
