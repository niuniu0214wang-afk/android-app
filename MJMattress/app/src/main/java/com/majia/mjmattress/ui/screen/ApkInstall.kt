package com.majia.mjmattress.ui.screen

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.majia.mjmattress.R
import com.majia.mjmattress.ui.AppDialog
import java.io.File

internal fun canInstallPackages(context: Context): Boolean {
    return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
        context.packageManager.canRequestPackageInstalls()
}

internal fun unknownSourcesSettings(context: Context): Intent {
    return Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        Uri.parse("package:${context.packageName}"),
    )
}

/**
 * 安装包先留在 [file]。没有安装权限时去系统设置，返回后若已允许就直接安装，不再下载。
 */
@Composable
internal fun InstallReadyApk(
    file: File?,
    onInstalled: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val onInstalledState = rememberUpdatedState(onInstalled)
    val failedMsg = stringResource(R.string.check_update_install_failed)
    val waitForPermission = remember(file) { mutableStateOf(false) }
    val offerInstall = remember(file) { mutableStateOf(false) }
    val openedSettings = remember(file) { mutableStateOf(false) }
    val openedInstaller = remember(file) { mutableStateOf(false) }
    val dismissed = remember(file) { mutableStateOf(false) }
    DisposableEffect(file, lifecycleOwner) {
        if (file == null) return@DisposableEffect onDispose {}
        fun tryInstall() {
            if (!file.exists()) {
                onInstalledState.value()
                return
            }
            if (canInstallPackages(context)) {
                waitForPermission.value = false
                if (!openedInstaller.value) {
                    openedInstaller.value = true
                    if (!installDownloadedApk(context, file)) {
                        openedInstaller.value = false
                        if (!dismissed.value) offerInstall.value = true
                        Toast.makeText(context, failedMsg, Toast.LENGTH_SHORT).show()
                    }
                    return
                }
                if (!dismissed.value) offerInstall.value = true
                return
            }
            offerInstall.value = false
            if (dismissed.value) return
            waitForPermission.value = true
            if (!openedSettings.value) {
                openedSettings.value = true
                context.startActivity(unknownSourcesSettings(context))
            }
        }
        val decor = (context as? Activity)?.window?.decorView
        val resumeInstall = Runnable {
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                tryInstall()
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event != Lifecycle.Event.ON_RESUME) return@LifecycleEventObserver
            if (decor == null) {
                tryInstall()
                return@LifecycleEventObserver
            }
            // addObserver 在界面画出之前就会同步派发 ON_RESUME，推迟到下一帧再打开安装器。
            decor.removeCallbacks(resumeInstall)
            decor.post(resumeInstall)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            decor?.removeCallbacks(resumeInstall)
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    if (file != null && !dismissed.value && (waitForPermission.value || offerInstall.value)) {
        val needsPermission = waitForPermission.value
        AppDialog(
            title = stringResource(R.string.check_update_ready),
            onDismissRequest = {
                dismissed.value = true
                waitForPermission.value = false
                offerInstall.value = false
                onInstalledState.value()
            },
            confirmText = stringResource(
                if (needsPermission) R.string.check_update_allow else R.string.check_update_install,
            ),
            onConfirm = {
                if (needsPermission || !canInstallPackages(context)) {
                    openedSettings.value = true
                    context.startActivity(unknownSourcesSettings(context))
                } else if (!installDownloadedApk(context, file)) {
                    Toast.makeText(context, failedMsg, Toast.LENGTH_SHORT).show()
                }
            },
            dismissText = stringResource(R.string.check_update_later),
        ) {
            Text(
                text = stringResource(
                    if (needsPermission) {
                        R.string.check_update_install_permission
                    } else {
                        R.string.check_update_install_ready
                    },
                ),
                color = Color(0xFF8E8E93),
                fontSize = 14.sp,
            )
        }
    }
}

internal fun installDownloadedApk(context: Context, file: File): Boolean {
    return runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            clipData = ClipData.newRawUri("apk", uri)
            // 安装器单独一个任务栈。和本应用挤在一起时，覆盖安装会杀掉进程，完成后点「打开」拉不起来。
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }.isSuccess
}
