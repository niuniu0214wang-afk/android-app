package com.majia.mjmattress.network.model

data class AppUpdateDto(
    val hasUpdate: Boolean = false,
    val versionName: String? = null,
    val versionCode: Int? = null,
    val releaseNotes: String? = null,
    val fileSize: Long? = null,
    val downloadUrl: String? = null,
)

data class AppUpdateInfo(
    val versionName: String,
    val versionCode: Int,
    val releaseNotes: String,
    val fileSize: Long?,
    val downloadUrl: String,
)

internal fun AppUpdateDto.toUpdateInfo(downloadUrl: String) = AppUpdateInfo(
    versionName = versionName?.trim().orEmpty().ifEmpty { versionCode?.toString().orEmpty() },
    versionCode = versionCode ?: 0,
    releaseNotes = releaseNotes?.trim().orEmpty(),
    fileSize = fileSize?.takeIf { it > 0L },
    downloadUrl = downloadUrl,
)
