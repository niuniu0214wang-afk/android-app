package com.mattress.device.ble

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GattProfilesTest {
    @Test
    fun mj20PrefersFff2ForNotificationsAndWrites() {
        val services = listOf(GattServiceView("FFF0", listOf(
            GattCharacteristicView("FFF1", canNotify = true, canWrite = false),
            GattCharacteristicView("FFF2", canNotify = true, canWrite = true),
        )))
        assertEquals("FFF2", selectGattBinding(services, pillow = true)?.notifyUuid)
        assertEquals("FFF1", selectGattBinding(services)?.notifyUuid)
    }

    @Test
    fun prefersFff0NotifyAndWrite() {
        val binding = selectGattBinding(
            listOf(
                service(
                    "0000fff0-0000-1000-8000-00805f9b34fb",
                    char("0000fff1-0000-1000-8000-00805f9b34fb", notify = true),
                    char("0000fff2-0000-1000-8000-00805f9b34fb", write = true),
                ),
                service(
                    "8653000a-43e6-47b7-9cb0-5fc21d4ae340",
                    char("8653000b-43e6-47b7-9cb0-5fc21d4ae340", notify = true),
                    char("8653000c-43e6-47b7-9cb0-5fc21d4ae340", write = true),
                ),
            ),
        )
        assertEquals("fff0", binding?.profileId)
        assertEquals("0000fff1-0000-1000-8000-00805f9b34fb", binding?.notifyUuid)
        assertEquals("0000fff2-0000-1000-8000-00805f9b34fb", binding?.writeUuid)
    }

    @Test
    fun fff0FallsBackWhenNotifyAndWriteShareFff2() {
        val binding = selectGattBinding(
            listOf(
                service(
                    "FFF0",
                    char("0000FFF2-0000-1000-8000-00805F9B34FB", notify = true, write = true),
                ),
            ),
        )
        assertEquals("fff0", binding?.profileId)
        assertEquals("0000FFF2-0000-1000-8000-00805F9B34FB", binding?.notifyUuid)
        assertEquals("0000FFF2-0000-1000-8000-00805F9B34FB", binding?.writeUuid)
    }

    @Test
    fun uses8653WhenFff0IsAbsent() {
        val binding = selectGattBinding(
            listOf(
                service(
                    "8653000A-43E6-47B7-9CB0-5FC21D4AE340",
                    char("8653000B-43E6-47B7-9CB0-5FC21D4AE340", notify = true),
                    char("8653000C-43E6-47B7-9CB0-5FC21D4AE340", write = true),
                ),
            ),
        )
        assertEquals("8653", binding?.profileId)
    }

    @Test
    fun ignoresDfuService() {
        val binding = selectGattBinding(
            listOf(
                service(
                    "0000fe59-0000-1000-8000-00805f9b34fb",
                    char("8ec90001-f315-4f60-9fb8-838830daea50", write = true),
                ),
            ),
        )
        assertNull(binding)
    }
}

private fun service(uuid: String, vararg characteristics: GattCharacteristicView) =
    GattServiceView(uuid, characteristics.toList())

private fun char(uuid: String, notify: Boolean = false, write: Boolean = false) =
    GattCharacteristicView(uuid, notify, write)
