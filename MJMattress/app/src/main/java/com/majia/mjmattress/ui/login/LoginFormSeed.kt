package com.majia.mjmattress.ui.login

internal data class LoginFormSeed(
    val account: String,
    val seenAccount: String,
    val initialized: Boolean,
)

/**
 * Fills the phone number from the saved account once, then again only when
 * that saved account changes. The password is never stored or restored.
 */
internal fun seedLoginForm(
    account: String,
    seenAccount: String,
    initialized: Boolean,
    savedAccount: String,
): LoginFormSeed {
    if (!initialized) {
        return LoginFormSeed(
            account = savedAccount,
            seenAccount = savedAccount,
            initialized = true,
        )
    }
    return LoginFormSeed(
        account = if (savedAccount != seenAccount) savedAccount else account,
        seenAccount = savedAccount,
        initialized = true,
    )
}
