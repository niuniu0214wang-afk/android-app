package com.majia.mjmattress.ui.login

import org.junit.Assert.assertEquals
import org.junit.Test

class LoginFormSeedTest {

    @Test
    fun firstLoadCopiesTheSavedAccount() {
        val seeded = seedLoginForm(
            account = "",
            seenAccount = "",
            initialized = false,
            savedAccount = "13800000000",
        )
        assertEquals("13800000000", seeded.account)
        assertEquals(true, seeded.initialized)
    }

    @Test
    fun editedAccountStaysWhenTheSavedAccountDoesNotChange() {
        val seeded = seedLoginForm(
            account = "13900000000",
            seenAccount = "13800000000",
            initialized = true,
            savedAccount = "13800000000",
        )
        assertEquals("13900000000", seeded.account)
    }

    @Test
    fun changedSavedAccountReplacesTheField() {
        val seeded = seedLoginForm(
            account = "13800000000",
            seenAccount = "13800000000",
            initialized = true,
            savedAccount = "13900000000",
        )
        assertEquals("13900000000", seeded.account)
        assertEquals("13900000000", seeded.seenAccount)
    }
}
