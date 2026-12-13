package com.majia.mjmattress.network

import com.majia.mjmattress.network.model.NetworkResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UnbindResultTest {

    @Test
    fun successIgnoresNullData() {
        assertTrue(unbindOutcome(0, null) is NetworkResult.Success)
    }

    @Test
    fun businessErrorKeepsServerMessage() {
        val result = unbindOutcome(40052, "未绑定该设备")
        assertTrue(result is NetworkResult.Error)
        result as NetworkResult.Error
        assertEquals(40052, result.code)
        assertEquals("未绑定该设备", result.message)
    }

    @Test
    fun blankOrNullMessageDoesNotCrash() {
        val blank = unbindOutcome(40052, "  ") as NetworkResult.Error
        val missing = unbindOutcome(40052, null) as NetworkResult.Error
        assertEquals("", blank.message)
        assertEquals("", missing.message)
    }
}
