package com.majia.mjmattress.ui.screen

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import com.majia.mjmattress.R
import com.majia.mjmattress.ui.AppDialog
import com.majia.mjmattress.app.AppDeviceInfo
import com.majia.mjmattress.app.AppInfo
import com.majia.mjmattress.ui.screen.DeviceDetailsViewModel

// 模式数据定义
enum class DeviceAutoMode(val titleRes: Int, val descRes: Int, val index:Int) {
    LIGHT(R.string.gentle, R.string.for_light_sleepers,1),
    STANDARD(R.string.standard, R.string.for_most_users,2),
    STRONG(R.string.boost, R.string.stronger_support,3)
}

@Composable
fun DeviceDetailsScreen(
    side:Int,
    workLevel:Int,
    deviceName: String = stringResource(R.string.device_settings),
    firmwareVersion: String = "1234",
    softwareVersion: String = "5678",
    onBackClick: () -> Unit = {},
    onUnbindClick: () -> Unit = {},
    onIntensity: (Int) -> Unit = {},
    onAlarmClick: () -> Unit = {},
    onOtaClick: (String) -> Unit = {},
    onWifiProvisionClick: () -> Unit = {},
    viewModel: DeviceDetailsViewModel = hiltViewModel(),
    alarmViewModel: AlarmViewModel = hiltViewModel(),
) {
    val scrollState = rememberScrollState()

    // 严谨还原原图配色
    val bgColor = Color.Black
    val cardBg = Color(0xFF121214)
    val textMain = Color.White
    val textSecondary = Color(0xFF8E8E93)
    val textSectionTitle = Color(0xFF8E8E93)
    val unbindRed = Color(0xFFFF453A)
    val unbindBorderRed = Color(0xFF522323)

    // 状态管理：当前的自动调节模式 (单选逻辑)
    var selectedMode by remember { mutableStateOf<DeviceAutoMode?>(null) }

    // 确认解绑弹窗控制
    var showUnbindDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var pendingName by remember { mutableStateOf(deviceName) }
    val deviceModel = com.majia.mjmattress.app.DeviceManager.getInstance().deviceInfo?.model.orEmpty()
    val isPillow = AppInfo.controlKind(deviceModel) == "pillow"
    val showsWifiFeatures = AppInfo.usesWifi(deviceModel)
    LaunchedEffect(workLevel) {
        selectedMode = DeviceAutoMode.entries.getOrNull(workLevel - 1)
    }

    LaunchedEffect(viewModel.unbindDeviceResult) {
        if (viewModel.consumeUnbind()) onBackClick()
    }
    LaunchedEffect(side, showsWifiFeatures) {
        if (showsWifiFeatures) alarmViewModel.load(side)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .padding(horizontal = 16.dp)
            .verticalScroll(scrollState)
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        // 1. 顶部 Header (返回按钮 + 居中标题)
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
                text = viewModel.deviceName.ifBlank { deviceName },
                color = textMain,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { pendingName = viewModel.deviceName.ifBlank { deviceName }; showRenameDialog = true }) { Text("Edit name") }
            TextButton(onClick = { viewModel.checkFirmware(firmwareVersion, softwareVersion) }) { Text("OTA") }
        }
        viewModel.operationMessage?.let { Text(it, color = textSecondary, fontSize = 12.sp) }
        viewModel.otaPackages.forEach { update ->
            val version = listOf("softwareVersion", "version", "packageVersion").firstNotNullOfOrNull {
                update.get(it)?.takeUnless { value -> value.isJsonNull }?.asString
            }.orEmpty()
            val module = when (update.get("obj")?.asInt) {
                1 -> "Wi-Fi"
                2 -> stringResource(R.string.firmware_ver)
                3 -> "AI"
                else -> "OTA"
            }
            TextButton(onClick = { onOtaClick(update.toString()) }) {
                Text("$module $version · Upgrade", color = Color(0xFF00B2FF), fontSize = 13.sp)
            }
            update.get("description")?.takeUnless { it.isJsonNull }?.asString?.let { Text(it, color = textSecondary, fontSize = 12.sp) }
        }

        if (showsWifiFeatures) {
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(cardBg, RoundedCornerShape(16.dp))
                    .clickable(onClick = onWifiProvisionClick),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.reconfigure_wifi),
                    color = Color(0xFF00B2FF),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            InlineAlarmCard(viewModel = alarmViewModel)
        }

        if (!isPillow) {
            // 2. 自动调节模式 Section
            Text(
                text = stringResource(R.string.auto_adjust),
                color = textMain,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 4.dp, bottom = 12.dp)
            )

            // 三个独立的模式开关卡片
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DeviceAutoMode.values().forEach { mode ->
                val isChecked = selectedMode == mode

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(width = 1.dp,
                            color = if (isChecked) Color.White else Color.Transparent, RoundedCornerShape(18.dp))
                        .background(cardBg, RoundedCornerShape(18.dp))
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                        .clickable {
                            onIntensity(mode.index)
                            selectedMode = if (selectedMode == mode) null else mode
                        }
                    ,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(mode.titleRes),
                            color = textMain,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(mode.descRes),
                            color = textSecondary,
                            fontSize = 13.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))


                }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
        }

        // 3. 设备信息 Section
        Text(
            text = stringResource(R.string.device_info),
            color = textMain,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp, bottom = 12.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardBg, RoundedCornerShape(18.dp))
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Column {
                Text(
                    text = stringResource(R.string.device_model),
                    color = textMain,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = deviceModel, color = textSecondary, fontSize = 13.sp)
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = Color(0xFF2C2C2E), thickness = 0.5.dp)
            Spacer(modifier = Modifier.height(16.dp))

            // 固件版本
            Column {
                Text(
                    text = stringResource(R.string.firmware_ver),
                    color = textMain,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = firmwareVersion,
                    color = textSecondary,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 细分割线
            HorizontalDivider(
                color = Color(0xFF2C2C2E),
                thickness = 0.5.dp
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 软件版本
            Column {
                Text(
                    text = stringResource(R.string.app_version),
                    color = textMain,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = softwareVersion,
                    color = textSecondary,
                    fontSize = 13.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(36.dp))

        // 4. 解绑此设备按钮
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(Color(0xFF1C1213), RoundedCornerShape(16.dp)) // 暗红微底色
                .border(1.dp, unbindBorderRed, RoundedCornerShape(16.dp))
                .clickable { showUnbindDialog = true },
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.device_unbind_ic),
                    contentDescription = stringResource(R.string.unbind_short),
                    tint = unbindRed,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.unbind_device_title),
                    color = unbindRed,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    // 解绑二次确认 Dialog
    if (showUnbindDialog) {
        AppDialog(
            title = stringResource(R.string.confirm_unbind),
            onDismissRequest = { showUnbindDialog = false },
            confirmText = stringResource(R.string.unbind_short),
            onConfirm = {
                showUnbindDialog = false
                onUnbindClick()
                viewModel.performUnbindDevice()
            },
            dismissText = stringResource(R.string.cancel),
            confirmColor = unbindRed,
            dismissColor = Color(0xFF007AFF),
        ) {
            Text(text = stringResource(R.string.unbind_warning), color = textSecondary, fontSize = 14.sp)
        }
    }
    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            text = { OutlinedTextField(value = pendingName, onValueChange = { pendingName = it }, singleLine = true) },
            confirmButton = { TextButton(onClick = { viewModel.renameDevice(pendingName); showRenameDialog = false }) { Text(stringResource(R.string.ok)) } },
            dismissButton = { TextButton(onClick = { showRenameDialog = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
