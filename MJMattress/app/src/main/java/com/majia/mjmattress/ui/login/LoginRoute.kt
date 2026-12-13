package com.majia.mjmattress.ui.login

import com.majia.mjmattress.R
import androidx.compose.ui.res.stringResource
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.majia.mjmattress.ui.login.LoginScreen
import com.majia.mjmattress.bluetooth.BluetoothUtils
import com.majia.mjmattress.session.DeviceSession

@Composable
fun LoginRoute(
    onLoggedIn: () -> Unit,
    onRegister: () -> Unit,
    onResetPassword: () -> Unit,
) {
    val context = LocalContext.current
    var showBluetoothDialog by rememberSaveable { mutableStateOf(false) }
    val needsLocation = Build.VERSION.SDK_INT < Build.VERSION_CODES.S
    val permissions = if (needsLocation) {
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
    val gpsTitle = stringResource(R.string.notice)
    val gpsMessage = stringResource(R.string.gps_scan_tip)
    val gpsOk = stringResource(R.string.ok)
    val gpsCancel = stringResource(R.string.cancel)
    fun afterPermission() {
        DeviceSession.initBluetooth()
        if (!DeviceSession.getBluetoothState()) {
            showBluetoothDialog = true
        } else if (needsLocation && !BluetoothUtils.isGpsOpen(context)) {
            android.app.AlertDialog.Builder(context)
                .setTitle(gpsTitle)
                .setMessage(gpsMessage)
                .setPositiveButton(gpsOk) { _, _ ->
                    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                }
                .setNegativeButton(gpsCancel, null)
                .show()
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { granted ->
        if (granted.values.all { it }) afterPermission()
    }
    LaunchedEffect(Unit) {
        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) afterPermission() else permissionLauncher.launch(missing.toTypedArray())
    }
    Scaffold(modifier = Modifier.fillMaxSize(), containerColor = Color.Black) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            LoginScreen(
                showBluetoothDialog = showBluetoothDialog,
                onRegisterClick = onRegister,
                onRestPwdClick = onResetPassword,
                onDismissBluetooth = { showBluetoothDialog = false },
                loginSuccess = onLoggedIn,
            )
        }
    }
}
