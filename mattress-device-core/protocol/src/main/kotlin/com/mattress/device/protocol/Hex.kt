package com.mattress.device.protocol

object Hex {
    fun toHex(bytes: ByteArray, separator: String = " "): String {
        return bytes.joinToString(separator) { b ->
            (b.toInt() and 0xFF).toString(16).padStart(2, '0').uppercase()
        }
    }

    fun fromHex(hex: String): ByteArray {
        val cleaned = hex.replace(" ", "")
        require(cleaned.length % 2 == 0) { "hex length must be even" }
        return ByteArray(cleaned.length / 2) { i ->
            cleaned.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }
}

fun String.utf8Bytes(): List<Int> = toByteArray(Charsets.UTF_8).map { it.toInt() and 0xFF }

/**
 * 日志用的载荷前缀。JSON、十六进制文本原样截取，二进制打成小写十六进制。
 * 超出 [limit] 时标出没打印的字节数。
 */
fun ByteArray.preview(limit: Int = 128): String {
    if (isEmpty() || limit <= 0) return ""
    val shown = minOf(size, limit)
    val text = (0 until shown).all { index -> this[index].isPreviewText() }
    val body = if (text) {
        String(this, 0, shown, Charsets.US_ASCII)
    } else {
        copyOf(shown).toHexAscii().toString(Charsets.US_ASCII)
    }
    return if (size > shown) "$body…(+${size - shown})" else body
}

/**
 * 下行 E5 的数据域是 SSID 和密码，日志整帧写成 redacted。
 * 上行 E5 只有 1 字节结果，按普通帧打印。
 */
fun ByteArray.loggedPreview(): String {
    if (isDownlinkWifi()) return "redacted"
    return preview()
}

fun ByteArray.frameDisplayHex(): String = if (isDownlinkWifi()) "redacted" else Hex.toHex(this)

private fun ByteArray.isDownlinkWifi(): Boolean {
    if (size < 3) return false
    val head = this[0].toInt() and 0xFF
    val next = this[1].toInt() and 0xFF
    val func = this[2].toInt() and 0xFF
    return head == FrameCodec.DOWNLINK_H1 &&
        next == FrameCodec.DOWNLINK_H2 &&
        func == MattressFunction.SET_WIFI
}

private fun Byte.isPreviewText(): Boolean {
    val value = toInt() and 0xFF
    return value == '\t'.code || value == '\n'.code || value == '\r'.code || value in 0x20..0x7E
}

/** 文档默认的帧载荷：无分隔小写十六进制 ASCII。 */
fun ByteArray.toHexAscii(): ByteArray {
    val digits = "0123456789abcdef".toByteArray(Charsets.US_ASCII)
    val out = ByteArray(size * 2)
    for (index in indices) {
        val value = this[index].toInt() and 0xFF
        out[index * 2] = digits[value ushr 4]
        out[index * 2 + 1] = digits[value and 0x0F]
    }
    return out
}

/** 遥测和 OTA 可能是原始帧，也可能是十六进制 ASCII。presence / session 的 JSON 不会被当成帧。 */
fun ByteArray.toFrameBytes(): ByteArray {
    if (size >= 2) {
        val b0 = this[0].toInt() and 0xFF
        val b1 = this[1].toInt() and 0xFF
        val binary = (b0 == 0xB5 && b1 == 0xB5) || (b0 == 0xA5 && b1 == 0xA5)
        if (binary) return this
    }
    val text = String(this, Charsets.US_ASCII).trim()
    if (text.length < 12 || text.length % 2 != 0) return this
    if (!text.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }) return this
    return Hex.fromHex(text)
}

/**
 * 与现网 Sennix `Char.code` 再写入一字节一致：每字符取低 8 位。
 * ASCII 与 UTF-8 相同；非 ASCII 不要改成多字节 UTF-8，固件按单字节解析。
 */
fun String.toProtocolChars(): List<Int> = map { it.code and 0xFF }

fun List<Int>.protocolCharsToString(): String {
    return map { it.toByte() }.toByteArray().toString(Charsets.ISO_8859_1).trim('\u0000', ' ')
}
