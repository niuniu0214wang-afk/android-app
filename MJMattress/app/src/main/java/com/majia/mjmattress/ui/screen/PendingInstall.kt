package com.majia.mjmattress.ui.screen

import android.content.Context
import androidx.core.content.edit
import com.majia.mjmattress.app.AppSetting
import com.majia.mjmattress.log.looksLikeZip
import java.io.File

/** 已下载且比当前安装版本新，才在回到应用后续装。 */
internal fun shouldResumeInstall(savedVersion: Int, installedVersion: Int): Boolean {
    return savedVersion > installedVersion
}

internal fun pendingApkFile(cacheDir: File, versionCode: Int): File {
    return File(cacheDir, "updates/update-$versionCode.apk")
}

internal fun savePendingInstall(context: Context, versionCode: Int) {
    context.getSharedPreferences(AppSetting.AppPrefsName, Context.MODE_PRIVATE)
        .edit { putInt(AppSetting.pendingInstallVersion, versionCode) }
}

internal fun clearPendingInstall(context: Context) {
    val prefs = context.getSharedPreferences(AppSetting.AppPrefsName, Context.MODE_PRIVATE)
    val saved = prefs.getInt(AppSetting.pendingInstallVersion, 0)
    if (saved > 0) pendingApkFile(context.cacheDir, saved).delete()
    prefs.edit { remove(AppSetting.pendingInstallVersion) }
}

/** 只判断，不删文件。进程被系统拉起时用来跳过启动页。 */
internal fun hasPendingInstall(context: Context, installedVersion: Int): Boolean {
    return validPendingFile(context, installedVersion) != null
}

internal fun restorePendingInstall(context: Context, installedVersion: Int): File? {
    validPendingFile(context, installedVersion)?.let { return it }
    val prefs = context.getSharedPreferences(AppSetting.AppPrefsName, Context.MODE_PRIVATE)
    val saved = prefs.getInt(AppSetting.pendingInstallVersion, 0)
    if (saved <= 0) return null
    pendingApkFile(context.cacheDir, saved).delete()
    prefs.edit { remove(AppSetting.pendingInstallVersion) }
    return null
}

private fun validPendingFile(context: Context, installedVersion: Int): File? {
    val saved = context.getSharedPreferences(AppSetting.AppPrefsName, Context.MODE_PRIVATE)
        .getInt(AppSetting.pendingInstallVersion, 0)
    if (!shouldResumeInstall(saved, installedVersion)) return null
    val file = pendingApkFile(context.cacheDir, saved)
    if (!looksLikeZip(file)) return null
    return file
}
