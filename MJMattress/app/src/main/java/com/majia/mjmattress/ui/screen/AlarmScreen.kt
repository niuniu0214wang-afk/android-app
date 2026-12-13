package com.majia.mjmattress.ui.screen

import com.majia.mjmattress.R
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapLayoutInfoProvider
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.majia.mjmattress.ui.theme.MJMattressTheme
import androidx.hilt.navigation.compose.hiltViewModel


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmScreen(
    bedSide: Int = 1,
    onBackClick: () -> Unit = {},
    viewModel: AlarmViewModel = hiltViewModel(),
) {
    val scrollState = rememberScrollState()

    // 严谨复刻原图的暗黑配色
    val bgColor = Color.Black
    val cardBg = Color(0xFF0E0E10)
    val textMain = Color.White
    val textSecondary = Color(0xFF8E8E93)
    val accentCyan = Color(0xFF00B2FF)
    val unselectedDayBg = Color(0xFF1C1C1E)

    // 业务逻辑状态管理
    val state = viewModel.state
    LaunchedEffect(bedSide) { viewModel.load(bedSide) }
    val isAlarmEnabled = state.enabled
    val sunday = stringResource(R.string.sun)
    val thursday = stringResource(R.string.thu)
    val friday = stringResource(R.string.fri)
    val saturday = stringResource(R.string.sat)
    val dayLabels = listOf(sunday, stringResource(R.string.mon), stringResource(R.string.tue), stringResource(R.string.wed), thursday, friday, saturday)
    val selectedDays = state.days.mapNotNull { dayLabels.getOrNull(it) }.toSet()

    // 🌟 新增：时间选择器弹窗控制状态与时间状态
    var showTimePicker by remember { mutableStateOf(false) }
    val alarmHour = state.hour.toString().padStart(2, '0')
    val alarmMinute = state.minute.toString().padStart(2, '0')

    val daysOfWeek = listOf(stringResource(R.string.sun), stringResource(R.string.mon), stringResource(R.string.tue), stringResource(R.string.wed), stringResource(R.string.thu), stringResource(R.string.fri), stringResource(R.string.sat))

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .padding(horizontal = 16.dp)
                .verticalScroll(scrollState)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // 1. 顶部导航
            Row(
                modifier = Modifier.fillMaxWidth().height(56.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.go_back),
                    tint = textMain,
                    modifier = Modifier.size(24.dp).clickable { onBackClick() }
                )
                Spacer(modifier = Modifier.width(16.dp))
                Text(text = stringResource(R.string.sensory_alarm), color = textMain, fontSize = 20.sp, fontWeight = FontWeight.Medium)
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 2. 主体设置卡片
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cardBg, RoundedCornerShape(24.dp))
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = stringResource(R.string.wake), color = textMain, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                    Switch(
                        checked = isAlarmEnabled,
                        onCheckedChange = { viewModel.update(enabled = it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            uncheckedThumbColor = Color.White,
                            checkedTrackColor = Color(0xFF34C759),
                            uncheckedTrackColor = Color.Gray,

                            )
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // 🌟 时间显示大卡片 -> 点击激活弹窗
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .background(Color(0xFF1C1C1E), RoundedCornerShape(14.dp))
                        .clickable { if (isAlarmEnabled) showTimePicker = true }, // 仅开启时可点
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$alarmHour:$alarmMinute",
                        color = if (isAlarmEnabled) textMain else textSecondary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                // 重复文本
                val repeatText = if (selectedDays.isEmpty()) stringResource(R.string.no_repeat) else stringResource(R.string.repeat) + daysOfWeek.filter { selectedDays.contains(it) }.joinToString("、")
                Text(text = repeatText, color = textSecondary, fontSize = 14.sp)

                Spacer(modifier = Modifier.height(12.dp))

                // 星期多选矩阵
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    daysOfWeek.forEachIndexed { dayIndex, day ->
                        val isSelected = selectedDays.contains(day)
                        val borderModifier = if (isSelected && isAlarmEnabled) Modifier.border(1.dp, accentCyan, RoundedCornerShape(10.dp)) else Modifier
                        val textColor by animateColorAsState(targetValue = if (isSelected && isAlarmEnabled) accentCyan else textSecondary, label = "")

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .padding(horizontal = 2.dp)
                                .background(unselectedDayBg, RoundedCornerShape(10.dp))
                                .then(borderModifier)
                                .clickable {
                                    val days = if (isSelected) state.days - dayIndex else state.days + dayIndex
                                    viewModel.update(days = days)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = day, color = textColor, fontSize = 12.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = viewModel::save,
                    enabled = !state.loading && !state.saving,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (state.saving) "…" else stringResource(R.string.ok))
                }
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = stringResource(R.string.wake_method), color = textSecondary, fontSize = 14.sp)
                    Text(text = stringResource(R.string.wake), color = textSecondary, fontSize = 14.sp)
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = stringResource(R.string.wake_description),
                color = Color(0xFF48484A), fontSize = 13.sp, lineHeight = 20.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // 🌟 3. 完美复刻原图底部的「唤醒时间选择器」弹窗
        // 🌟 3. 真正可滚动选择的「唤醒时间选择器」弹窗
        if (showTimePicker) {
            // 生成 24 小时和 60 分钟的数据源
            val hours = remember { (0..23).map { it.toString().padStart(2, '0') } }
            val minutes = remember { (0..59).map { it.toString().padStart(2, '0') } }

            // 临时记录滚轮的选择，点击确定时再同步给主卡片
            var tempHour by remember { mutableStateOf(alarmHour) }
            var tempMinute by remember { mutableStateOf(alarmMinute) }

            // 计算初次展开时应该滚动到哪个位置
            val initialHourIndex = remember { hours.indexOf(alarmHour).coerceAtLeast(0) }
            val initialMinuteIndex = remember { minutes.indexOf(alarmMinute).coerceAtLeast(0) }

            ModalBottomSheet(
                onDismissRequest = { showTimePicker = false },
                containerColor = Color(0xFFE5E5EA), // 浅灰卡片底色
                dragHandle = null,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // 弹窗标题
                    Text(
                        text = stringResource(R.string.wake_time),
                        color = Color(0xFF3A3A3C),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )

                    // 时间滚轮交互区域
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp), // 44.dp * 5
                        contentAlignment = Alignment.Center
                    ) {
                        // 中央高亮选中框
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .background(Color(0xFF3A3A3C).copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                        )

                        // 真正的双列滚轮
                        Row(
                            modifier = Modifier.fillMaxWidth(0.6f),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // 🌟 小时滚轮
                            TimeWheelPicker(
                                items = hours,
                                initialIndex = initialHourIndex,
                                onItemSelected = { tempHour = it },
                                modifier = Modifier.weight(1f)
                            )

                            // 🌟 分钟滚轮
                            TimeWheelPicker(
                                items = minutes,
                                initialIndex = initialMinuteIndex,
                                onItemSelected = { tempMinute = it },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // 确定按钮
                    Text(
                        text = stringResource(R.string.ok),
                        color = Color(0xFF007AFF),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White, RoundedCornerShape(14.dp))
                            .clickable {
                                // 点击确定，将滚轮选中的数据落盘到页面主状态上
                                viewModel.update(hour = tempHour.toInt(), minute = tempMinute.toInt())
                                showTimePicker = false
                            }
                            .padding(vertical = 14.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // 取消按钮
                    Text(
                        text = stringResource(R.string.cancel),
                        color = Color(0xFF007AFF),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White, RoundedCornerShape(14.dp))
                            .clickable { showTimePicker = false }
                            .padding(vertical = 14.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
fun TimeWheelPicker(
    items: List<String>,
    initialIndex: Int,
    onItemSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val itemHeight = 44.dp
    // 为了让目标居中，前后各垫 2 个空白项（总共显示 5 行）
    val displayItems = remember(items) { listOf("", "") + items + listOf("", "") }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)

    // 🌟 1.12.x / Compose 1.7+ 稳定标准的吸附写法
    val snapLayoutInfoProvider = remember(listState) {
        SnapLayoutInfoProvider(lazyListState = listState)
    }
    // 使用 Compose 原生的 SnapFlingerBehavior 实现丝滑吸附
    val flingBehavior = rememberSnapFlingBehavior(snapLayoutInfoProvider)

    // 监听滚动停止，高精度回调当前选中的索引
    LaunchedEffect(listState.isScrollInProgress) {
        if (!listState.isScrollInProgress) {
            val centerIndex = listState.firstVisibleItemIndex
            if (centerIndex in items.indices) {
                onItemSelected(items[centerIndex])
            }
        }
    }

    LazyColumn(
        state = listState,
        flingBehavior = flingBehavior,
        modifier = modifier.height(itemHeight * 5), // 刚好容纳 5 个 item 的高度
        contentPadding = PaddingValues(vertical = 0.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        items(displayItems.size) { index ->
            val itemText = displayItems[index]
            // 计算当前项是否被居中选中
            val isSelected = index == listState.firstVisibleItemIndex + 2

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = itemText,
                    color = if (isSelected) Color.Black else Color(0xFF8E8E93).copy(alpha = if (itemText.isEmpty()) 0f else if (Math.abs(index - (listState.firstVisibleItemIndex + 2)) == 1) 1f else 0.5f),
                    fontSize = if (isSelected) 24.sp else 20.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun AlarmScreenPreview() {
    MJMattressTheme {
        AlarmScreen()
    }
}
