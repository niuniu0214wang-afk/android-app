package com.majia.mjmattress.ui.screen

import com.majia.mjmattress.R
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.majia.mjmattress.ui.theme.MJMattressTheme
import androidx.hilt.navigation.compose.hiltViewModel

// 模拟模式枚举
enum class MattressMode(val titleRes: Int, val descRes: Int, val percentage: String) {
    LIGHT(R.string.gentle, R.string.for_light_sleepers, "30%"),
    STANDARD(R.string.standard, R.string.for_most_users, "50%"),
    STRONG(R.string.boost, R.string.stronger_support, "70%")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoModeSettingsScreen(
    bedSide: Int = 1,
    onBackClick: () -> Unit = {},
    viewModel: AutoModeSettingsViewModel = hiltViewModel(),
) {
    val scrollState = rememberScrollState()

    // 严谨还原原图调色盘
    val bgColor = Color.Black
    val cardBg = Color(0xFF0E0E10)
    val textMain = Color.White
    val textSecondary = Color(0xFF8E8E93)
    val textDim = Color(0xFF636366)
    val itemSelectedBorder = Color(0xFF1C1C1E) // 默认深色边框或背景
    val timeCardBg = Color(0xFF1C1C1E)

    // 业务状态管理
    LaunchedEffect(bedSide) { viewModel.load(bedSide) }
    val settings = viewModel.state
    val currentMode = settings.mode
    val isDoNotDisturbEnabled = settings.dndEnabled
    val startTime = "%02d:%02d".format(settings.startMinutes / 60, settings.startMinutes % 60)
    val endTime = "%02d:%02d".format(settings.endMinutes / 60, settings.endMinutes % 60)
    var editingStart by remember { mutableStateOf<Boolean?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .padding(horizontal = 16.dp)
            .verticalScroll(scrollState)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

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
                tint = textMain,
                modifier = Modifier
                    .size(24.dp)
                    .clickable { onBackClick() }
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = stringResource(R.string.auto_adjust_setting),
                color = textMain,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 2. 自动调节模式区块标题
        Text(
            text = stringResource(R.string.auto_adjust),
            color = textDim,
            fontSize = 14.sp,
            modifier = Modifier.padding(start = 4.dp, bottom = 12.dp)
        )

        // 模式单选列表卡片
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardBg, RoundedCornerShape(24.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MattressMode.values().forEach { mode ->
                val isSelected = currentMode == mode

                // 动态高亮选中边框效果（原图标准模式右侧带有药丸背景高亮）
                val borderModifier = if (isSelected) {
                    Modifier.border(1.dp, Color(0xFF3A3A3C), RoundedCornerShape(16.dp))
                } else Modifier

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(76.dp)
                        .background(Color(0xFF1C1C1E).copy(alpha = if (isSelected) 0.4f else 0.1f), RoundedCornerShape(16.dp))
                        .then(borderModifier)
                        .clickable { viewModel.setMode(mode) }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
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

                    // 右侧百分比药丸组件
                    Box(
                        modifier = Modifier
                            .background(
                                color = if (isSelected) Color.White else Color(0xFF2C2C2E),
                                shape = RoundedCornerShape(50)
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = mode.percentage,
                            color = if (isSelected) Color.Black else textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 3. 勿扰模式区块标题
        Text(
            text = stringResource(R.string.do_not_disturb_mode),
            color = textDim,
            fontSize = 14.sp,
            modifier = Modifier.padding(start = 4.dp, bottom = 12.dp)
        )

        // 勿扰模式大设置卡片
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardBg, RoundedCornerShape(24.dp))
                .padding(20.dp)
        ) {
            // 开关行
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.enable_do_not_disturb),
                        color = textMain,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.dnd_description),
                        color = textSecondary,
                        fontSize = 13.sp
                    )
                }
                Switch(
                    checked = isDoNotDisturbEnabled,
                    onCheckedChange = viewModel::setDnd,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        uncheckedThumbColor = Color.White,
                        checkedTrackColor = Color(0xFF34C759),
                        uncheckedTrackColor = Color.Gray,
                    )
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 时间段双卡片横向排列
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 开始时间卡片
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.start),
                        color = textSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .background(timeCardBg, RoundedCornerShape(12.dp))
                            .clickable(enabled = isDoNotDisturbEnabled) {
                                editingStart = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = startTime,
                            color = if (isDoNotDisturbEnabled) textMain else textSecondary.copy(alpha = 0.5f),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // 结束时间卡片
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.end),
                        color = textSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .background(timeCardBg, RoundedCornerShape(12.dp))
                            .clickable(enabled = isDoNotDisturbEnabled) {
                                editingStart = false
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = endTime,
                            color = if (isDoNotDisturbEnabled) textMain else textSecondary.copy(alpha = 0.5f),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(40.dp))
    }

    editingStart?.let { start ->
        val minutes = if (start) settings.startMinutes else settings.endMinutes
        val pickerState = rememberTimePickerState(
            initialHour = minutes / 60,
            initialMinute = minutes % 60,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { editingStart = null },
            confirmButton = { TextButton(onClick = {
                viewModel.setTime(start, pickerState.hour, pickerState.minute)
                editingStart = null
            }) { Text(stringResource(R.string.ok)) } },
            dismissButton = { TextButton(onClick = { editingStart = null }) { Text(stringResource(R.string.cancel)) } },
            text = { TimePicker(state = pickerState) },
        )
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun AutoModeSettingsScreenPreview() {
    MJMattressTheme {
        AutoModeSettingsScreen()
    }
}
