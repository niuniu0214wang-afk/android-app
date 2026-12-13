package com.majia.mjmattress.app

import com.majia.mjmattress.network.model.GetRecentDeviceDto
import com.majia.mjmattress.network.model.GetRecentSubDeviceDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceIdsTest {

    @Test
    fun integerTextDropsDecimalSuffixAndScientificNotation() {
        assertEquals("18", DeviceIds.text(18))
        assertEquals("18", DeviceIds.text(18.0))
        assertEquals("10000000", DeviceIds.text(1.0E7))
        assertEquals("3000000000", DeviceIds.text(3_000_000_000L))
        assertEquals("0", DeviceIds.text(0.0))
    }

    @Test
    fun listRemovalMatchesNormalizedIdAndLeavesOthers() {
        val devices = listOf(device(18.0, "a"), device(19, "b"))
        val left = devices.withoutDevice("18")
        assertEquals(listOf("b"), left.map { it.deviceName })
        assertEquals(devices, devices.withoutDevice("0"))
    }

    @Test
    fun selectedDeviceKeepsFullIdAndClearDropsStaleInt() {
        val manager = DeviceManager.getInstance()
        manager.clear()
        AppDeviceInfo.appDeviceId = 7
        manager.saveDeviceInfo(device(3_000_000_000L, "bed", subId = 9.0))
        assertEquals("3000000000", manager.deviceInfo?.id)
        assertEquals("9", manager.deviceInfo?.subDeviceId)
        manager.saveDeviceInfo(device(4, "other").copy(subDevices = emptyList()))
        assertEquals("3000000000", manager.deviceInfo?.id)
        manager.clear()
        assertNull(manager.deviceInfo)
        assertEquals(0, AppDeviceInfo.appDeviceId)
    }

    private fun device(id: Number, name: String, subId: Number = 1): GetRecentDeviceDto {
        return GetRecentDeviceDto(
            deviceId = id,
            deviceName = name,
            role = "",
            productKey = "",
            model = "MJ-01",
            lastUsedAt = "",
            lastUsedSubDeviceId = subId,
            lastUsedSubDeviceName = "",
            subDevices = listOf(
                GetRecentSubDeviceDto(
                    subDeviceId = subId,
                    mac = "aa",
                    imgType = "",
                    manufacturerId = "",
                ),
            ),
        )
    }
}
