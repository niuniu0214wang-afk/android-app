package com.majia.mjmattress.network.model

data class GetRecentDeviceDto (
    val deviceId:Number,
    val deviceName:String,
    val role:String,
    val productKey:String,
    val model:String,
    val lastUsedAt:String,
    val lastUsedSubDeviceId:Number,
    val lastUsedSubDeviceName:String,
    val subDevices:List<GetRecentSubDeviceDto>
)

data class GetRecentSubDeviceDto (
    val subDeviceId:Number,
    val mac:String,
    val imgType:String,
    val manufacturerId:String,
    val onlineStatus: Int? = null,
)



data class AddDeviceRequest (
    val mac:String,
    val deviceName:String,
    val model:String,
    val imgType:String,
    val hardwareVersion:Number,
    val softwareVersion:Number,
    val manufacturerId:String,
    val productKey:String,
)

data class AddDeviceDto (
    val deviceId:Number,
    val deviceName:String,
    val role:String,
    val productKey:String,
    val model:String,
    val subDevices:List<GetRecentSubDeviceDto>
)


data class BedPressurePlan(
    val plan: List<Int>,
    val planName: String = "",
)

data class SaveBedDeviceSettingPressureDto (
    val bedParmar: List<BedPressurePlan>,
)

data class getBedDeviceSettingPressureDto (
    val subDeviceId:Number,
    val type:String,
    val updatedAt:String,
    val payload:SaveBedDeviceSettingPressureDto,
)
