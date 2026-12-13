package com.majia.mjmattress.log

import com.google.gson.Gson
import java.io.File
import java.util.Locale

internal const val LOG_REMARK_LIMIT = 200
internal const val LOG_UPLOAD_LIMIT_BYTES = 20L * 1024 * 1024

internal fun clipLogRemark(raw: String): String = raw.trim().take(LOG_REMARK_LIMIT)

/** 手机信息，字段由客户端自定，服务端只要求是 JSON 对象。 */
internal fun phoneInfoJson(manufacturer: String, brand: String, model: String, sdk: Int): String {
    return Gson().toJson(
        mapOf(
            "manufacturer" to manufacturer,
            "brand" to brand,
            "model" to model,
            "sdk" to sdk,
        )
    )
}

internal fun formatByteSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
    return String.format(Locale.US, "%.1f MB", kb / 1024.0)
}

internal fun looksLikeZip(file: File): Boolean {
    if (!file.isFile || file.length() < 4L) return false
    return file.inputStream().use { input ->
        val header = ByteArray(2)
        input.read(header) == 2 && header[0] == 'P'.code.toByte() && header[1] == 'K'.code.toByte()
    }
}
