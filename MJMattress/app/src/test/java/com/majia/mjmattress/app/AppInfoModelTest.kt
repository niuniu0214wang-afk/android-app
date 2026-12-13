package com.majia.mjmattress.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppInfoModelTest {
    @Test
    fun mattressZonesFollowProductTier() {
        assertEquals("basic", AppInfo.controlKind("MJ-01"))
        assertEquals("basic", AppInfo.controlKind("MJ-02"))
        assertEquals("pro", AppInfo.controlKind("MJ-06"))
        assertEquals("pro", AppInfo.controlKind("MJ-08"))
        assertNull(AppInfo.controlKind("MJ-05"))
    }
}
