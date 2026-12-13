package com.majia.mjmattress.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.majia.mjmattress.R
import com.majia.mjmattress.bluetooth.BluetoothUtils
import com.majia.mjmattress.log.MjLog
import com.majia.mjmattress.session.DeviceSession
import com.majia.mjmattress.session.bleRadioPrompt
import com.majia.mjmattress.session.showsRadioPrompt

/**
 * 进入页面时查一次蓝牙权限。已授权只在系统蓝牙或定位开关没开时引导。
 * 关掉蓝牙引导后，这次停留不再重复弹。蓝牙保持关闭时换页面也不再弹。
 * 本页已经关掉引导后蓝牙再次关闭，只占名额，返回其它页不再弹。
 * [onGranted] 在这次补齐权限或开关后调用，用来补扫或补连。已经就绪时不调用。
 */
@Composable
fun BleAccessPrompt(onGranted: () -> Unit = {}) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val needsLocation = Build.VERSION.SDK_INT < Build.VERSION_CODES.S
    var showRadio by remember { mutableStateOf(false) }
    var showGps by remember { mutableStateOf(false) }
    var showAppSettings by remember { mutableStateOf(false) }
    var notifyWhenReady by remember { mutableStateOf(false) }
    var radioDismissed by remember { mutableStateOf(false) }
    var gpsDismissed by remember { mutableStateOf(false) }

    fun requiredPermissions(): Array<String> = if (needsLocation) {
        arrayOf(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION,
        )
    } else {
        arrayOf(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN,
        )
    }

    fun missing(): List<String> = requiredPermissions().filter {
        ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
    }

    fun blockedBySwitch(): Boolean {
        if (!DeviceSession.getBluetoothState()) {
            showGps = false
            if (showsRadioPrompt(radioDismissed)) showRadio = true
            return true
        }
        showRadio = false
        bleRadioPrompt.claim(radioOn = true)
        if (needsLocation && !BluetoothUtils.isGpsOpen(context)) {
            if (!gpsDismissed) showGps = true
            return true
        }
        showGps = false
        return false
    }

    fun publishReady() {
        if (!notifyWhenReady || missing().isNotEmpty() || blockedBySwitch()) return
        notifyWhenReady = false
        onGranted()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        val denied = missing()
        if (denied.isEmpty()) {
            publishReady()
            return@rememberLauncherForActivityResult
        }
        val host = activity
        val permanent = host != null && denied.all { !host.shouldShowRequestPermissionRationale(it) }
        MjLog.tag("Ble").i("permission denied ${denied.joinToString { it.substringAfterLast('.') }} permanent=$permanent")
        if (permanent) showAppSettings = true
    }

    LaunchedEffect(Unit) {
        val need = missing()
        if (need.isEmpty()) {
            if (blockedBySwitch()) notifyWhenReady = true
        } else {
            notifyWhenReady = true
            permissionLauncher.launch(need.toTypedArray())
        }
    }

    LaunchedEffect(Unit) {
        DeviceSession.radioOn.collect { on ->
            if (on) {
                showRadio = false
                bleRadioPrompt.claim(radioOn = true)
            } else if (radioDismissed) {
                // 打开时 notifyWhenReady 会被清掉，再关闭走不到下面的检查。这里仍要占住这次关闭。
                bleRadioPrompt.claim(radioOn = false)
            }
            publishReady()
        }
    }

    DisposableEffect(lifecycleOwner, notifyWhenReady) {
        val observer = LifecycleEventObserver { _, event ->
            if (event != Lifecycle.Event.ON_RESUME) return@LifecycleEventObserver
            if (DeviceSession.getBluetoothState()) {
                showRadio = false
                bleRadioPrompt.claim(radioOn = true)
            }
            if (!needsLocation || BluetoothUtils.isGpsOpen(context)) showGps = false
            publishReady()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (showRadio) {
        BluetoothPermissionDialog(onDismiss = {
            showRadio = false
            radioDismissed = true
        })
    }
    if (showAppSettings) {
        BluetoothPermissionDialog(
            toAppSettings = true,
            onDismiss = { showAppSettings = false },
        )
    }
    if (showGps) {
        AlertDialog(
            onDismissRequest = {
                showGps = false
                gpsDismissed = true
            },
            title = { Text(stringResource(R.string.notice)) },
            text = { Text(stringResource(R.string.gps_scan_tip)) },
            confirmButton = {
                TextButton(onClick = {
                    showGps = false
                    gpsDismissed = true
                    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                }) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showGps = false
                    gpsDismissed = true
                }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

private fun Context.findActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
