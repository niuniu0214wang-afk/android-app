package com.majia.mjmattress.session

/**
 * 蓝牙一直关着时，开关引导只出现一次。
 * 蓝牙重新打开时清掉，下一次关闭可以再提示。
 */
internal class BleRadioPrompt {
    private var claimedWhileOff = false

    fun claim(radioOn: Boolean): Boolean {
        if (radioOn) {
            claimedWhileOff = false
            return false
        }
        if (claimedWhileOff) return false
        claimedWhileOff = true
        return true
    }
}

internal val bleRadioPrompt = BleRadioPrompt()

/** 本页已经关掉引导时不再弹，但这次关闭仍然记上。 */
internal fun showsRadioPrompt(
    dismissedOnThisStay: Boolean,
    prompt: BleRadioPrompt = bleRadioPrompt,
): Boolean {
    val firstForThisOff = prompt.claim(radioOn = false)
    return !dismissedOnThisStay && firstForThisOff
}
