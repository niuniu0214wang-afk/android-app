package com.majia.mjmattress.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.majia.mjmattress.network.model.AddDeviceDto
import com.majia.mjmattress.network.model.GetRecentDeviceDto

data class DeviceNetInfo(
    val id: String,
    val name: String,
    val model: String,
    val mac: String,
    val subDeviceId: String,
)

/** 当前选中设备的服务端资料。连接和指令走 DeviceSession。 */
class DeviceManager private constructor() {

    var deviceInfo: DeviceNetInfo? = null
        private set

    /** 本次进程最后进入控制页的型号。只留在内存里，未进入控制页时为空。 */
    var lastEnteredControlModel by mutableStateOf<String?>(null)
        private set

    fun markControlEntered(model: String) {
        if (model.isNotBlank()) lastEnteredControlModel = model
    }

    fun renameCurrent(name: String) {
        val current = deviceInfo ?: return
        deviceInfo = current.copy(name = name)
    }

    fun saveDeviceInfo(device: GetRecentDeviceDto) {
        val sub = device.subDevices.firstOrNull() ?: return
        deviceInfo = DeviceNetInfo(
            DeviceIds.text(device.deviceId),
            device.deviceName,
            device.model,
            sub.mac,
            DeviceIds.text(sub.subDeviceId),
        )
    }

    fun clear() {
        deviceInfo = null
        lastEnteredControlModel = null
        AppDeviceInfo.appDeviceId = 0
    }

    fun updateDeviceInfo(device: AddDeviceDto) {
        val sub = device.subDevices.firstOrNull() ?: return
        deviceInfo = DeviceNetInfo(
            DeviceIds.text(device.deviceId),
            device.deviceName,
            device.model,
            sub.mac,
            DeviceIds.text(sub.subDeviceId),
        )
    }

    companion object {
        @Volatile
        private var instance: DeviceManager? = null

        fun getInstance(): DeviceManager {
            return instance ?: synchronized(this) {
                instance ?: DeviceManager().also { instance = it }
            }
        }
    }
}
