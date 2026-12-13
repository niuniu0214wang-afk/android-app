package com.majia.mjmattress.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class DecimalDigitsTest {

    @Test
    fun keepsAsciiDigitsUpToTheLimit() {
        assertEquals("138001", decimalDigits("138-0013 8000", 6))
    }

    @Test
    fun dropsFullwidthAndOtherUnicodeDigits() {
        assertEquals("38", decimalDigits("１38٣", 11))
    }

    @Test
    fun emptyWhenTheLimitIsNotPositive() {
        assertEquals("", decimalDigits("123", 0))
    }
}
