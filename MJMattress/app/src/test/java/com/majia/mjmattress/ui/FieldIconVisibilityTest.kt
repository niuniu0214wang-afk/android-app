package com.majia.mjmattress.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FieldIconVisibilityTest {

    @Test
    fun clearIconShowsOnlyWhileFocusedAndNotEmpty() {
        assertFalse(showFieldClearIcon(focused = false, value = "abc"))
        assertFalse(showFieldClearIcon(focused = true, value = ""))
        assertTrue(showFieldClearIcon(focused = true, value = "abc"))
    }

    @Test
    fun passwordToggleShowsOnlyWhileAPasswordFieldIsFocused() {
        assertFalse(showFieldPasswordToggle(focused = false, password = true))
        assertFalse(showFieldPasswordToggle(focused = true, password = false))
        assertTrue(showFieldPasswordToggle(focused = true, password = true))
    }

    @Test
    fun revealedPasswordIsMaskedAgainAfterFocusLeaves() {
        assertTrue(revealFieldPassword(focused = true, passwordVisible = true))
        assertFalse(revealFieldPassword(focused = false, passwordVisible = true))
        assertFalse(revealFieldPassword(focused = true, passwordVisible = false))
    }
}
