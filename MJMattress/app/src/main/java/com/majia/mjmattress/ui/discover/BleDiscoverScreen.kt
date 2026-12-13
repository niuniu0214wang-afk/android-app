package com.majia.mjmattress.ui.discover

import com.majia.mjmattress.R
import android.Manifest
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.core.content.ContextCompat
import com.majia.mjmattress.app.AppInfo
import com.majia.mjmattress.bluetooth.BleRssiDevice
import com.majia.mjmattress.bluetooth.BluetoothUtils
import com.majia.mjmattress.log.MjLog
import com.majia.mjmattress.ui.theme.MJMattressTheme
import com.majia.mjmattress.session.DeviceSignal
import com.majia.mjmattress.session.DeviceSignals
import com.majia.mjmattress.ui.screen.WifiProvisionScreen
import com.majia.mjmattress.ui.discover.DiscoverViewModel
import kotlinx.coroutines.delay

@Composable
fun BleDiscoverRoute(
    deviceType: String,
    onFinished: () -> Unit,
    viewModel: DiscoverViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    LaunchedEffect(deviceType) { viewModel.start(deviceType) }
    LaunchedEffect(viewModel.wifiDone) {
        if (viewModel.takeWifiDone()) onFinished()
    }

    fun leave() {
        viewModel.abandonPairing()
        DeviceSignals.emit(DeviceSignal.PairCancelled)
        onFinished()
    }

    val gpsTitle = stringResource(R.string.notice)
    val gpsMessage = stringResource(R.string.gps_scan_tip)
    val gpsOk = stringResource(R.string.ok)
    val gpsCancel = stringResource(R.string.cancel)
    val needsLocation = Build.VERSION.SDK_INT < Build.VERSION_CODES.S
    fun afterPermission() {
        if (needsLocation && !BluetoothUtils.isGpsOpen(context)) {
            MjLog.tag("Ble").i("scan blocked, location off")
            AlertDialog.Builder(context)
                .setTitle(gpsTitle)
                .setMessage(gpsMessage)
                .setPositiveButton(gpsOk) { _, _ ->
                    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                }
                .setNegativeButton(gpsCancel, null)
                .show()
        } else {
            viewModel.beginScan()
        }
    }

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
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { granted ->
        val denied = granted.filterValues { !it }.keys
        if (denied.isEmpty()) {
            afterPermission()
        } else {
            MjLog.tag("Ble").i("scan permission denied ${denied.joinToString { it.substringAfterLast('.') }}")
        }
    }
    LaunchedEffect(Unit) {
        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) afterPermission() else permissionLauncher.launch(missing.toTypedArray())
    }

    Scaffold(modifier = Modifier.fillMaxSize(), containerColor = Color.Black) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            if (viewModel.needWifi) {
                WifiProvisionScreen(
                    notice = viewModel.wifiNotice,
                    provisioning = viewModel.provisioning,
                    onBackClick = { leave() },
                    onNextClick = { ssid, pass, _ -> viewModel.provisionWifi(ssid, pass) },
                )
            } else {
                BleDiscoverScreen(
                    scannedDevices = viewModel.devices,
                    isConnectSuccess = viewModel.connected,
                    connectFailed = viewModel.connectFailed,
                    registered = viewModel.registered,
                    bindFailed = viewModel.bindFailed,
                    pairingName = viewModel.pairingName,
                    onBackClick = { leave() },
                    goSettingWifi = viewModel::showWifi,
                    onLeave = onFinished,
                    onPrepareConnect = viewModel::prepareConnect,
                    onConnect = viewModel::connect,
                    onCancelConnect = viewModel::cancelConnect,
                    onBindFailed = viewModel::finishBindFailure,
                )
            }
        }
    }
}



@Composable
fun BleDiscoverScreen(
    scannedDevices: List<BleRssiDevice>, // 接收外部传入的动态数据源
    isConnectSuccess: Boolean, // 🌟 接收外部传入的配对成功同步信号
    connectFailed: Boolean = false,
    registered: Boolean = false,
    bindFailed: Boolean = false,
    pairingName: String = "",
    onBackClick: () -> Unit = {},
    goSettingWifi: () -> Unit,
    onLeave: () -> Unit = {},
    onPrepareConnect: () -> Unit = {},
    onConnect: (BleRssiDevice) -> Unit = {},
    onCancelConnect: () -> Unit = {},
    onBindFailed: () -> Unit = {},
) {
    // 状态管理：控制弹窗显示以及当前正在配对的设备名称
    var showPairingDialog by remember { mutableStateOf(false) }
    var pairingDeviceMac by remember { mutableStateOf("") }

    LaunchedEffect(registered) {
        if (!registered) return@LaunchedEffect
        showPairingDialog = false
        if (AppInfo.usesWifi(pairingName)) goSettingWifi() else onLeave()
    }

    LaunchedEffect(bindFailed) {
        if (!bindFailed) return@LaunchedEffect
        showPairingDialog = false
        onBindFailed()
    }


    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 16.dp)
    ) {
        // 1. 顶部自定义导航栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.go_back),
                tint = Color.White,
                modifier = Modifier
                    .size(24.dp)
                    .clickable { onBackClick() }
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = stringResource(R.string.ble_provision),
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 3. “正在扫描” 雷达动效状态卡片
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0E0E10), RoundedCornerShape(16.dp))
                .border(0.5.dp, Color(0xFF1C1C1E), RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // 带有无限旋转动画的雷达圈
                ScanningRadarContainer()
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(text = stringResource(R.string.scanning_ble_devices), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = stringResource(R.string.keep_phone_close), color = Color(0xFF636366), fontSize = 12.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 4. 扫描发现的设备列表大卡片容器
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0E0E10), RoundedCornerShape(16.dp))
                .border(0.5.dp, Color(0xFF1C1C1E), RoundedCornerShape(16.dp))
        ) {
            LazyColumn {
                itemsIndexed(scannedDevices) { index, device ->
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onPrepareConnect()
                                    pairingDeviceMac = device.bleAddress
                                    showPairingDialog = true
                                }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BleIconContainer()
                                Spacer(modifier = Modifier.width(16.dp))
                                Column {
                                    Text(text = device.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(text = device.bleAddress, color = Color(0xFF636366), fontSize = 12.sp)
                                }
                            }

                            // 自定义阶梯状信号条
                            SignalIndicator(signalLevel = device.rssiLevel)
                        }

                        // 最后一项不画分割线
                        if (index < scannedDevices.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(0.5.dp)
                                    .padding(horizontal = 16.dp)
                                    .background(Color(0xFF1C1C1E))
                            )
                        }
                    }
                }
            }
        }
    }

    // 4. 配对自定义弹窗组件
    if (showPairingDialog) {
        val pairingDevice = scannedDevices.find { it.bleAddress == pairingDeviceMac }
        if (pairingDevice != null) {
            PairingDialog(
                device = pairingDevice,
                isConnectSuccess = isConnectSuccess, // 🌟 传导进入 Dialog
                connectFailed = connectFailed,
                onDismiss = { showPairingDialog = false },
                onCancel = {
                    showPairingDialog = false
                    onCancelConnect()
                },
                onConnect = onConnect,
            )
        }
    }
}

// 提取出来的复用蓝光蓝牙图标组件
@Composable
fun BleIconContainer() {
    Image(
        painter = painterResource(id = R.drawable.ble_discover_1),
        contentDescription = "BLE",
        modifier = Modifier.size(44.dp)
    )
}

// “正在扫描” 雷达动态转圈组件
@Composable
fun ScanningRadarContainer() {
    // 声明一个无限循环的动画状态转换
    val infiniteTransition = rememberInfiniteTransition(label = "RadarAnimation")
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing)
        ),
        label = "Rotation"
    )

    Image(
        painter = painterResource(id = R.drawable.ble_discover_2),
        contentDescription = "Scanning",
        modifier = Modifier
            .size(44.dp)
            .rotate(rotationAngle) // 抵消外层旋转让图标本身保持立正
    )
}

// 自定义阶梯信号指示条 (1~4格)
@Composable
fun SignalIndicator(signalLevel: Int) {

    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        for (i in 1..4) {
            val isActive = i <= signalLevel
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height((4 + (i * 4)).dp) // 高度阶梯增长：8dp, 12dp, 16dp, 20dp
                    .background(
                        color = if (isActive) Color(0xFF00B2FF) else Color(0xFF2C2C2E),
                        shape = RoundedCornerShape(2.dp)
                    )
            )
        }
    }
}
                          
@Composable
fun PairingDialog(device: BleRssiDevice,
                  isConnectSuccess: Boolean,
                  connectFailed: Boolean = false,
                  onDismiss: () -> Unit,
                  onCancel: () -> Unit = onDismiss,
                  onConnect: (BleRssiDevice) -> Unit) {
    LaunchedEffect(device.bleAddress) {
        onConnect(device)
    }

    LaunchedEffect(connectFailed) {
        if (connectFailed) {
            delay(1200)
            onCancel()
        }
    }

    Dialog(
        onDismissRequest = { onCancel() },
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        // 弹窗本体卡片样式
        Column(
            modifier = Modifier
                .width(280.dp)
                .background(Color(0xFF0E0E10), RoundedCornerShape(28.dp)) // 原图的高级圆角大卡片
                .border(0.5.dp, Color(0xFF1C1C1E), RoundedCornerShape(28.dp))
                .padding(vertical = 32.dp, horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // 顶部的经典蓝色科技花瓣式旋转加载动画
            PairingLoadingSpinner()

            Spacer(modifier = Modifier.height(24.dp))

            // “正在配对…” 文本
            Text(
                text = stringResource(if (connectFailed) R.string.connect_failed else R.string.pairing),
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Normal
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 当前连接的设备名
            Text(
                text = device.name,
                color = Color(0xFF636366),
                fontSize = 14.sp
            )
        }
    }
}
                                        
@Composable
fun PairingLoadingSpinner() {
    val infiniteTransition = rememberInfiniteTransition(label = "SpinnerAnimation")
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing)
        ),
        label = "Rotation"
    )

    Box(
        modifier = Modifier
            .size(56.dp)
            .rotate(rotationAngle), // 让整个画布转动起来
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasSize = size.minDimension
            val radius = canvasSize / 2
            val strokeWidth = 3.dp.toPx()
            val lineLength = 10.dp.toPx()

            // 绘制 8 个刻度花瓣
            for (i in 0 until 8) {
                val angleDegrees = i * 45f
                // 根据索引做透明度渐变，模拟高级跑马灯发光掠过的质感
                val alpha = 0.2f + (i / 7f) * 0.8f

                rotate(angleDegrees) {
                    drawLine(
                        color = Color(0xFF00B2FF).copy(alpha = alpha),
                        start = Offset(x = radius, y = 0f + strokeWidth),
                        end = Offset(x = radius, y = 0f + strokeWidth + lineLength),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round // 圆角线段，极佳的视觉精细度
                    )
                }
            }
        }
    }
}
@Preview(showBackground = true, showSystemUi = true)
@Composable
fun BleDiscoverPreview() {
}
