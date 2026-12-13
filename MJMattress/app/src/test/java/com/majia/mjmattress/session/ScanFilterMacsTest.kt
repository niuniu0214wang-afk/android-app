package com.majia.mjmattress.session

import org.junit.Assert.assertEquals
import org.junit.Test

class ScanFilterMacsTest {

    @Test
    fun keepsOneColonFormPerAddress() {
        assertEquals(
            listOf("AA:BB:CC:DD:EE:FF"),
            scanFilterMacs(listOf("aa:bb:cc:dd:ee:ff", "AABBCCDDEEFF", "aa-bb-cc-dd-ee-ff")),
        )
    }

    @Test
    fun dropsBlankAndShortValues() {
        assertEquals(emptyList<String>(), scanFilterMacs(listOf("", "xyz", "AA:BB")))
    }
}
