package com.majia.mjmattress.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.res.stringResource
import com.majia.mjmattress.R

@Composable
fun BluetoothPermissionDialog(
    appName: String = stringResource(R.string.app_name),
    toAppSettings: Boolean = false,
    onDismiss: () -> Unit,
    onGoToSettings: () -> Unit = {},
) {
    val context = LocalContext.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false // 禁用默认边距，实现纯粹的自定义宽度
        )
    ) {
        // 卡片整体容器（仿 iOS 浅灰白色背景卡片）
        Column(
            modifier = Modifier
                .width(280.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xF2F2F2F2)) // iOS 风格微透灰色背景
                .padding(top = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. 标题
            Text(
                text = stringResource(R.string.ble_new_connection_request, appName),
                color = Color.Black,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                lineHeight = 22.sp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(6.dp))

            // 2. 副标题提示语
            Text(
                text = stringResource(R.string.ble_allow_in_settings),
                color = Color(0xFF666666),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // 细灰色横分割线
            HorizontalDivider(
                thickness = 0.5.dp,
                color = Color(0xFFD1D1D6)
            )

            // 3. 底部双按钮（“设置” 和 “关闭”）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                // 左侧 “设置” 按钮
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable {
                            onGoToSettings()
                            if (toAppSettings) openAppDetails(context) else openBluetoothSettings(context)
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.settings),
                        color = Color(0xFF007AFF), // iOS 经典蓝色
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Normal
                    )
                }

                // 中间竖直分割线
                VerticalDivider(
                    thickness = 0.5.dp,
                    color = Color(0xFFD1D1D6)
                )

                // 右侧 “关闭” 按钮
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.close),
                        color = Color(0xFF007AFF), // iOS 经典蓝色
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * 跳转到 Android 系统蓝牙设置页面
 */
private fun openAppDetails(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
    context.startActivity(intent)
}

private fun openBluetoothSettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        // 兜底跳转到系统设置首页
        val intent = Intent(Settings.ACTION_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    }
}