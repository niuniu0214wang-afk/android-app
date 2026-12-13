package com.majia.mjmattress.ui.screen

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.majia.mjmattress.R
import com.majia.mjmattress.ui.MjTextField
import com.majia.mjmattress.ui.mjTextFieldColors
import com.majia.mjmattress.ui.theme.MJMattressTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun WifiProvisionScreen(
    notice: String? = null,
    provisioning: Boolean = false,
    onBackClick: () -> Unit = {},
    onHelpClick: () -> Unit = {},
    onNextClick: (ssid: String, pass: String, remember: Boolean) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val passwordFocusRequester = remember { FocusRequester() }

    // 严谨还原原图暗黑配色
    val bgColor = Color(0xFF09090A)          // 页面整体暗黑背景
    val inputCardBg = Color(0xFF121214)      // 输入框卡片深灰底色
    val textMain = Color.White
    val textSecondary = Color(0xFF8E8E93)
    val cyanText = Color(0xFF00B2FF)         // 切换网络蓝色

    // 2.4GHz 提醒卡片专属配色
    val warningBg = Color(0xFF231F14)
    val warningBorder = Color(0xFF4B3D1B)
    val warningYellow = Color(0xFFFFC107)

    var ssid by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isRememberPassword by remember { mutableStateOf(true) }
    var wifiNetworks by remember { mutableStateOf(emptyList<WifiNetwork>()) }
    var showWifiNetworks by remember { mutableStateOf(true) }
    var scanningWifi by remember { mutableStateOf(false) }
    var scanMessage by remember { mutableStateOf<String?>(null) }
    var scanRequest by remember { mutableIntStateOf(0) }
    val wifiManager = remember(context) {
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    }
    val locationManager = remember(context) {
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) scanRequest++ else scanMessage = context.getString(R.string.wifi_scan_permission_denied)
    }

    fun publishScanResults() {
        wifiNetworks = runCatching {
            wifiManager.scanResults
                .asSequence()
                .filter { it.SSID.isNotBlank() && is24GhzFrequency(it.frequency) }
                .groupBy { it.SSID }
                .map { (name, accessPoints) -> WifiNetwork(name, accessPoints.maxOf { it.level }) }
                .sortedByDescending { it.level }
        }.getOrElse { emptyList() }
        showWifiNetworks = wifiNetworks.isNotEmpty()
        scanningWifi = false
        scanMessage = if (wifiNetworks.isEmpty()) context.getString(R.string.wifi_scan_empty) else null
    }

    DisposableEffect(context, wifiManager) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context?, intent: Intent?) {
                if (intent?.action == WifiManager.SCAN_RESULTS_AVAILABLE_ACTION) publishScanResults()
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    LaunchedEffect(scanRequest) {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            return@LaunchedEffect
        }
        if (!locationManager.isLocationEnabled) {
            scanMessage = context.getString(R.string.wifi_scan_location_off)
            return@LaunchedEffect
        }
        scanMessage = null
        scanningWifi = true
        if (!runCatching { wifiManager.startScan() }.getOrDefault(false)) publishScanResults()
    }
    val fieldColors = mjTextFieldColors(
        container = inputCardBg,
        focusedBorder = Color.Transparent,
        unfocusedBorder = Color.Transparent,
    )

    if (provisioning) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.Center,   // 垂直居中
            horizontalAlignment = Alignment.CenterHorizontally // 水平居中
        ) {
            Icon(
                painter = painterResource(id = R.drawable.icon_wifi_2,),
                tint = Color(0xFFA855F7),
                contentDescription = "wifi",
                modifier = Modifier
                    .size(160.dp)
                    .clickable { onBackClick() }
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.device_standby),
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.connecting_via_wifi),
                color = Color.Gray,
                fontSize = 18.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(60.dp))
        }
    }else{
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .padding(horizontal = 16.dp)
                .imePadding()
                .verticalScroll(scrollState)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // 1. 顶部 Header (返回按键 + 居中标题 + 帮助图标)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.go_back),
                    tint = textMain,
                    modifier = Modifier
                        .size(24.dp)
                        .align(Alignment.CenterStart)
                        .clickable { onBackClick() }
                )
                Text(
                    text = stringResource(R.string.wifi_provision),
                    color = textMain,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 2. 2.4GHz 提醒黄框卡片
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(warningBg, RoundedCornerShape(16.dp))
                    .border(1.dp, warningBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.wifi_24g_only),
                        color = warningYellow,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.wifi_24g_tip),
                        color = warningYellow.copy(alpha = 0.8f),
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.view_provision_help),
                        color = warningYellow,
                        fontSize = 13.sp,
                        modifier = Modifier.clickable { onHelpClick() }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 3. 网络名称 Section
            Text(
                text = stringResource(R.string.network_name),
                color = textSecondary,
                fontSize = 14.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )

            MjTextField(
                value = ssid,
                onValueChange = { ssid = it },
                placeholder = stringResource(R.string.enter_wifi_name),
                placeholderSize = 15.sp,
                leadingIcon = {
                    Icon(
                        painter = painterResource(id = R.drawable.icon_wifi),
                        contentDescription = null,
                        tint = textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                },
                colors = fieldColors,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(
                        if (scanningWifi) R.string.wifi_scanning else R.string.wifi_select_24g,
                    ),
                    color = textSecondary,
                    fontSize = 13.sp,
                )
                TextButton(
                    enabled = !scanningWifi,
                    onClick = {
                        showWifiNetworks = true
                        scanRequest++
                    },
                ) {
                    if (scanningWifi) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = cyanText,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(stringResource(R.string.wifi_rescan), color = cyanText)
                }
            }

            if (showWifiNetworks && wifiNetworks.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(inputCardBg, RoundedCornerShape(16.dp))
                        .border(1.dp, Color(0xFF2C2C2E), RoundedCornerShape(16.dp)),
                ) {
                    wifiNetworks.forEachIndexed { index, network ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    ssid = network.ssid
                                    showWifiNetworks = false
                                    passwordFocusRequester.requestFocus()
                                }
                                .background(if (ssid == network.ssid) Color(0xFF1C2730) else Color.Transparent)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Wifi,
                                contentDescription = null,
                                tint = if (ssid == network.ssid) cyanText else textSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = network.ssid,
                                color = textMain,
                                fontSize = 15.sp,
                                modifier = Modifier.weight(1f),
                            )
                            Text(network.signalLabel(), color = textSecondary, fontSize = 12.sp)
                        }
                        if (index < wifiNetworks.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 48.dp),
                                color = Color(0xFF2C2C2E),
                            )
                        }
                    }
                }
            }

            scanMessage?.let { message ->
                Text(
                    text = message,
                    color = warningYellow,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                )
            }


            Spacer(modifier = Modifier.height(20.dp))

            // 4. 密码输入 Section
            Text(
                text = stringResource(R.string.password),
                color = textSecondary,
                fontSize = 14.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )

            MjTextField(
                value = password,
                onValueChange = { password = it },
                placeholder = stringResource(R.string.enter_wifi_password),
                placeholderSize = 15.sp,
                password = true,
                leadingIcon = {
                    Icon(
                        painter = painterResource(id = R.drawable.login_pw_icon),
                        contentDescription = null,
                        tint = textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                colors = fieldColors,
                modifier = Modifier
                    .focusRequester(passwordFocusRequester)
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            coroutineScope.launch {
                                // Wait for the IME inset to settle before calculating the visible area.
                                delay(250)
                                scrollState.animateScrollTo(scrollState.maxValue)
                            }
                        }
                    },
            )

            Spacer(modifier = Modifier.height(20.dp))

            if (notice != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = notice,
                    color = Color(0xFFFF453A),
                    fontSize = 14.sp,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = { onNextClick(ssid, password, isRememberPassword) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(R.string.next),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.Black
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

internal data class WifiNetwork(val ssid: String, val level: Int) {
    fun signalLabel(): String = when {
        level >= -55 -> "●●●"
        level >= -70 -> "●●○"
        else -> "●○○"
    }
}

internal fun is24GhzFrequency(frequencyMhz: Int): Boolean = frequencyMhz in 2400..2500

@Preview(showBackground = true)
@Composable
fun WifiProvisionScreenPreview() {
    MJMattressTheme {
        WifiProvisionScreen()
    }
}
