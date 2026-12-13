package com.majia.mjmattress.session

import org.junit.Assert.assertEquals
import org.junit.Test

class BleMacTest {

    @Test
    fun serverMacBecomesABluetoothAddress() {
        assertEquals("66:38:31:24:36:61", bleMac("663831243661"))
        assertEquals("AA:BB:CC:DD:EE:FF", bleMac("aa:bb:cc:dd:ee:ff"))
        assertEquals("not-a-mac", bleMac("not-a-mac"))
    }
}
