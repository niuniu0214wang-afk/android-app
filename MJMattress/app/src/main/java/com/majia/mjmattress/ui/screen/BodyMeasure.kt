package com.majia.mjmattress.ui.screen

import com.majia.mjmattress.ui.decimalDigits

internal object BodyMeasure {
    const val HEIGHT_MIN = 50
    const val HEIGHT_MAX = 250
    const val WEIGHT_MIN = 10
    const val WEIGHT_MAX = 300
    const val AGE_MIN = 1
    const val AGE_MAX = 120
}

/**
 * Integer text for a body field. Keeps digits, drops a fractional part, and
 * refuses a value above [max]. Empty input stays empty so the field can be cleared.
 */
internal fun wholeNumberInput(input: String, max: Int): String? {
    if (max < 0) return null
    val whole = input.takeWhile { it != '.' && it != ',' && it != '，' }
    val digits = decimalDigits(whole, max.toString().length)
    if (digits.isEmpty()) return ""
    val normalized = digits.trimStart('0').ifEmpty { "0" }
    val value = normalized.toIntOrNull() ?: return null
    if (value > max) return null
    return normalized
}

/** Blank means unset. Any other text must be an integer inside [min]..[max]. */
internal fun bodyMeasure(text: String, min: Int, max: Int): Int? {
    if (text.isBlank()) return 0
    val value = text.toIntOrNull() ?: return null
    if (value !in min..max) return null
    return value
}
