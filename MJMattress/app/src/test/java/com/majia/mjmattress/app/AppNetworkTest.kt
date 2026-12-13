package com.majia.mjmattress.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppNetworkTest {

    @Test
    fun lostNetworkStaysOfflineUntilADifferentNetworkArrives() {
        val lost = LostNetwork()
        lost.noteLost("old")
        assertTrue(lost.isLost("old"))
        assertFalse(lost.isLost(null))
        assertFalse(lost.isLost("new"))
        assertFalse(phoneNetworkOn(hasActive = true, activeIsLost = lost.isLost("old"), hasInternet = true))
        lost.noteAvailable("new")
        assertTrue(lost.isLost("old"))
        lost.noteAvailable("old")
        assertFalse(lost.isLost("old"))
        assertTrue(phoneNetworkOn(hasActive = true, activeIsLost = lost.isLost("new"), hasInternet = true))
    }
}
