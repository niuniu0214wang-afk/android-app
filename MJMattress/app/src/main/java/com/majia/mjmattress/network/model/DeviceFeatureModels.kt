package com.majia.mjmattress.network.model

import com.google.gson.JsonElement

data class AlarmDto(
    val enabled: Boolean = false,
    val bedSide: Int = 1,
    val hour: Int = 7,
    val minute: Int = 30,
    val daysOfWeek: List<Int> = emptyList(),
    val subDeviceId: Number? = null,
)

data class SaveAlarmRequest(
    val enabled: Boolean,
    val bedSide: Int,
    val hour: Int,
    val minute: Int,
    val daysOfWeek: List<Int>,
    val subDeviceId: String,
)

data class EditDeviceRequest(val deviceName: String, val timezone: String)
data class OtaModuleRequest(val obj: Int, val hardwareVersion: Int, val currentSoftwareVersion: Int)
data class OtaPackageRequest(val subDeviceId: String, val modules: List<OtaModuleRequest>)

data class OtaPackageDto(
    val obj: Int = 0,
    val version: String? = null,
    val softwareVersion: String? = null,
    val url: String? = null,
    val downloadUrl: String? = null,
    val description: String? = null,
)

/** The sleep response is still evolving server-side; normalize this wire object in the feature layer. */
typealias SleepPayload = JsonElement
