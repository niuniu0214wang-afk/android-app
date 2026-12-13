package com.majia.mjmattress.ui

import com.majia.mjmattress.session.BleRadioPrompt
import com.majia.mjmattress.session.showsRadioPrompt
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BleRadioPromptTest {

    @Test
    fun onePromptWhileRadioStaysOff() {
        val prompt = BleRadioPrompt()
        assertTrue(prompt.claim(radioOn = false))
        assertFalse(prompt.claim(radioOn = false))
    }

    @Test
    fun radioOnClearsThePromptForTheNextOff() {
        val prompt = BleRadioPrompt()
        assertTrue(prompt.claim(radioOn = false))
        assertFalse(prompt.claim(radioOn = true))
        assertTrue(prompt.claim(radioOn = false))
    }

    @Test
    fun dismissedStayStillHoldsTheNextOff() {
        val prompt = BleRadioPrompt()
        assertTrue(showsRadioPrompt(dismissedOnThisStay = false, prompt))
        prompt.claim(radioOn = true)
        prompt.claim(radioOn = false)
        assertFalse(showsRadioPrompt(dismissedOnThisStay = false, prompt))
    }
}
