package com.majia.mjmattress.session

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BindAttemptTest {

    @Test
    fun onlyTheActiveAttemptCanContinue() {
        assertTrue(isCurrentBind(activeAttempt = 3, resultAttempt = 3))
    }

    @Test
    fun staleResultIsIgnored() {
        assertFalse(isCurrentBind(activeAttempt = 4, resultAttempt = 3))
    }

    @Test
    fun cancelledAttemptIsIgnored() {
        assertFalse(isCurrentBind(activeAttempt = 0, resultAttempt = 3))
    }
}
