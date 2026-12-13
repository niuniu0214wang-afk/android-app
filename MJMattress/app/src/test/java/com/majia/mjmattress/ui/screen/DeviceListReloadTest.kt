package com.majia.mjmattress.ui.screen

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceListReloadTest {

    @Test
    fun reloadsOnlyWhenNetworkComesBack() {
        assertFalse(reloadsOnNetworkGain(wasOnline = true, online = true))
        assertFalse(reloadsOnNetworkGain(wasOnline = false, online = false))
        assertFalse(reloadsOnNetworkGain(wasOnline = true, online = false))
        assertTrue(reloadsOnNetworkGain(wasOnline = false, online = true))
    }
}
