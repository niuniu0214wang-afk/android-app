package com.majia.mjmattress.network

/** 总长度未知时返回 null，界面用不确定进度。 */
internal fun downloadPercent(bytesRead: Long, totalBytes: Long): Int? {
    if (totalBytes <= 0L) return null
    return ((bytesRead.coerceAtLeast(0) * 100) / totalBytes).toInt().coerceIn(0, 100)
}

/** 勾选不再提示后，同一个 versionCode 不再自动弹出。更高版本仍会提示。 */
internal fun shouldPromptUpdate(skippedVersion: Int, offeredVersion: Int): Boolean {
    return offeredVersion > 0 && offeredVersion != skippedVersion
}

/** 把检查更新返回的地址补成可下载的绝对 URL。 */
internal fun resolveDownloadUrl(baseUrl: String, raw: String?): String? {
    val url = raw?.trim().orEmpty()
    if (url.isEmpty()) return null
    if (url.startsWith("http://") || url.startsWith("https://")) return url
    val root = baseUrl.trimEnd('/')
    return if (url.startsWith("/")) root + url else "$root/$url"
}
