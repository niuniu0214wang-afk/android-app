package com.majia.mjmattress.ui

/** Keeps ASCII digits only, at most [maxLength] characters. */
internal fun decimalDigits(input: String, maxLength: Int): String {
    if (maxLength <= 0) return ""
    val out = StringBuilder()
    for (ch in input) {
        if (ch !in '0'..'9') continue
        out.append(ch)
        if (out.length == maxLength) break
    }
    return out.toString()
}
