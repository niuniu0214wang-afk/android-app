package com.majia.mjmattress.ui.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.majia.mjmattress.R
import com.majia.mjmattress.app.AppInfo
import com.majia.mjmattress.app.DeviceManager
import com.majia.mjmattress.ui.theme.MJMattressTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.hilt.navigation.compose.hiltViewModel


// 模拟每天不同的健康报告实体数据
data class DailyData(
    val score: Int,
    val quality: String,
    val ratio: String,
    val duration: String,
    val adjustCount: Int,
    val desc: String
)

@Composable
fun SleepReportScreen(
    selectedBedSide: Int = 1,
    onBedSideChange: (Int) -> Unit = {},
    sampleReportModel: String? = null,
    viewModel: SleepReportViewModel = hiltViewModel(),
) {
    val cachedModel = sampleReportModel ?: DeviceManager.getInstance().lastEnteredControlModel
    val showSampleBanner = cachedModel.isNullOrBlank() || AppInfo.showsSampleSleepReport(cachedModel)
    var isWeeklyReport by remember { mutableStateOf(true) } // true: 周报, false: 日报
    var selectedDayIndex by remember { mutableStateOf(3) }   // 默认选中“周四”（索引3）
    val scrollState = rememberScrollState()
    val reportState = viewModel.state
    LaunchedEffect(selectedBedSide) { viewModel.load(selectedBedSide) }

    // 调色盘规范 (同步你的暗黑科技风)
    val bgColor = Color.Black
    val cardBg = Color(0xFF0E0E10)
    val textSecondary = Color(0xFF8E8E93)
    val accentCyan = Color(0xFF00B2FF)
    val accentGreen = Color(0xFF4CD964)
    val accentOrange = Color(0xFFFF9500)

    val weekDays = listOf(stringResource(R.string.mon), stringResource(R.string.tue), stringResource(R.string.wed), stringResource(R.string.thu), stringResource(R.string.fri), stringResource(R.string.sat), stringResource(R.string.sun))

    // 模拟周一到周日不同的卡片数据（用于数据联动切换）
    val liveDays = reportState.days
    val liveDay = liveDays.getOrNull(selectedDayIndex) ?: liveDays.lastOrNull() ?: SleepDay()
    val currentData = DailyData(
        liveDay.score,
        "${liveDay.qualityPercent.toInt()}%",
        "${liveDay.comparePercent.toInt()}%",
        "${liveDay.durationMinutes / 60}h ${liveDay.durationMinutes % 60}m",
        liveDay.autoAdjustCount,
        "",
    )
    val week = reportState.week

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .verticalScroll(scrollState)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // 1. 顶部标题栏 + 右侧状态标签
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.sleep_report),
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            BedSideSwitch(
                selectedSide = selectedBedSide,
                onSelect = onBedSideChange,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 2. 日报 / 周报 滑块选择器
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(Color(0xFF1C1C1E), RoundedCornerShape(14.dp))
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(if (!isWeeklyReport) Color(0xFF2C2C2E) else Color.Transparent, RoundedCornerShape(10.dp))
                    .clickable { isWeeklyReport = false },
                contentAlignment = Alignment.Center
            ) {
                Text(text = stringResource(R.string.daily), color = if (!isWeeklyReport) Color.White else textSecondary, fontSize = 15.sp)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(if (isWeeklyReport) Color(0xFF2C2C2E) else Color.Transparent, RoundedCornerShape(10.dp))
                    .clickable { isWeeklyReport = true },
                contentAlignment = Alignment.Center
            ) {
                Text(text = stringResource(R.string.weekly), color = if (isWeeklyReport) Color.White else textSecondary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        reportState.error?.let { Text(it, color = Color(0xFFFF453A), fontSize = 12.sp) }

        if (isWeeklyReport) {
            // ==================== 周报视图布局 ====================
            // 3. 四个核心指标网格卡片
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricCard(modifier = Modifier.weight(1f), title = stringResource(R.string.avg_score), value = week.averageScore.toString(), unit = "", cardBg = cardBg)
                MetricCard(modifier = Modifier.weight(1f), title = stringResource(R.string.avg_duration), value = "%.1f".format(week.averageDurationMinutes / 60f), unit = "h", cardBg = cardBg)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricCard(modifier = Modifier.weight(1f), title = stringResource(R.string.avg_turns), value = week.averageTurnOvers.toString(), unit = "", cardBg = cardBg)
                MetricCard(modifier = Modifier.weight(1f), title = stringResource(R.string.total_adjustments), value = week.totalAdjustments.toString(), unit = "", cardBg = cardBg)
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 4. 动态走势折线图组
            ChartCard(title = stringResource(R.string.score_trend), cardBg = cardBg) {
                PureLineChart(
                    data = week.dailyScores,
                    lineColor = Color.White
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            ChartCard(title = stringResource(R.string.duration_trend), cardBg = cardBg) {
                PureLineChart(
                    data = week.durationTrend,
                    lineColor = accentGreen
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            ChartCard(title = stringResource(R.string.turns_trend), cardBg = cardBg) {
                PureLineChart(
                    data = week.turnOverTrend,
                    lineColor = accentOrange
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 5. 本周总结大卡片
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cardBg, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Text(text = stringResource(R.string.weekly_summary), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(12.dp))
                val summaryPoints = listOf(
                    stringResource(R.string.weekly_summary_1),
                    stringResource(R.string.weekly_summary_2),
                    stringResource(R.string.weekly_summary_3),
                )
                summaryPoints.forEach { point ->
                    Text(
                        text = point,
                        color = Color(0xFFD1D1D6),
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
            }

        } else {
            // ==================== 日报视图布局 ====================
            // 3. 周一到周日滚动/平铺选择器 (精确对齐图 IMG_0141_2.PNG)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                weekDays.forEachIndexed { index, day ->
                    val isSelected = selectedDayIndex == index
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(30.dp)
                            .background(if (isSelected) Color.White else Color.Transparent, CircleShape)
                            .clickable { selectedDayIndex = index },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = day,
                            color = if (isSelected) Color.Black else textSecondary,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            // 4. 中间健康评分大圆环 (圆环扫过角度与分数联动)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(220.dp)) {
                    // 底色深灰圈轨道
                    drawArc(
                        color = Color(0xFF1C1C1E),
                        startAngle = 140f,
                        sweepAngle = 260f,
                        useCenter = false,
                        style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                    )
                    // 白色进度动画轨 (根据当前分数动态计算弧度)
                    val sweepAngleCalculated = (currentData.score / 100f) * 260f
                    drawArc(
                        color = Color.White,
                        startAngle = 140f,
                        sweepAngle = sweepAngleCalculated,
                        useCenter = false,
                        style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = currentData.score.toString(), color = Color.White, fontSize = 68.sp, fontWeight = FontWeight.Light)
                    Text(text = stringResource(R.string.sleep_score), color = textSecondary, fontSize = 12.sp)
                }
            }

            // 5. 三项睡眠基本微观指标
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniMetric(title = stringResource(R.string.sleep_quality), value = currentData.quality)
                MiniMetric(title = stringResource(R.string.weekly_change), value = currentData.ratio)
                MiniMetric(title = stringResource(R.string.sleep_duration), value = currentData.duration)
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 6. 🌟 增加：自动调节回顾卡片
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cardBg, RoundedCornerShape(16.dp))
                    .border(0.5.dp, Color(0xFF1C1C1E), RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // 绿色小呼吸指示圆点
                    Box(modifier = Modifier.size(8.dp).background(accentGreen, CircleShape))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.auto_adjust_review), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.auto_adjust_review_desc, currentData.adjustCount, currentData.desc),
                    color = Color(0xFFD1D1D6),
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 7. 🌟 增加：健康检查一栏 (带圈绿色对勾排列)
            Text(text = stringResource(R.string.health_check), color = textSecondary, fontSize = 13.sp, modifier = Modifier.padding(bottom = 12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val checkItems = listOf(stringResource(R.string.heart_rate), stringResource(R.string.sit_up_count), stringResource(R.string.turn_count), stringResource(R.string.sleep_stages), stringResource(R.string.breath))
                checkItems.forEach { label ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        // 带有微暗底绿色的对勾背景圈
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(Color(0xFF0F2A1A), CircleShape) // 极暗绿底
                                .border(1.dp, Color(0xFF1E6334), CircleShape), // 深绿边框
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Passed",
                                tint = accentGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(text = label, color = textSecondary, fontSize = 11.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 8. 原始底部的生理指标和睡眠阶段图
            Text(text = stringResource(R.string.vitals), color = textSecondary, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Column(modifier = Modifier.height(150.dp).fillMaxWidth().background(cardBg, RoundedCornerShape(16.dp)).padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.resting_hr), color = Color.White, fontSize = 14.sp)
                    Text("61 bpm", color = textSecondary, fontSize = 14.sp)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.turn_count), color = Color.White, fontSize = 14.sp)
                    Text(stringResource(R.string.times_value, 16), color = textSecondary, fontSize = 14.sp)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.sit_up_count), color = Color.White, fontSize = 14.sp)
                    Text(stringResource(R.string.times_value, 3), color = textSecondary, fontSize = 14.sp)
                }
            }


            Spacer(modifier = Modifier.height(24.dp))

            // 睡眠阶段多色柱状图
            ChartCard(title = stringResource(R.string.sleep_stages), cardBg = cardBg) {
                SleepStageBarChart()
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 睡姿时间轴 24h 饼状环
            ChartCard(title = stringResource(R.string.posture_timeline), cardBg = cardBg) {
                Box(modifier = Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                    SleepPositionDonutChart()
                }
            }
        }
        Spacer(modifier = Modifier.height(100.dp)) // 预留底部导航空隙
    }
        if (showSampleBanner) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                SampleReportRibbon()
            }
        }
    }
}

// --- 复用基础组件 1：四格数据指标卡片 ---
@Composable
fun MetricCard(modifier: Modifier = Modifier, title: String, value: String, unit: String, cardBg: Color) {
    Column(
        modifier = modifier
            .background(cardBg, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text(text = title, color = Color(0xFF636366), fontSize = 12.sp)
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(text = value, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            if (unit.isNotEmpty()) {
                Spacer(modifier = Modifier.width(2.dp))
                Text(text = unit, color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(bottom = 3.dp))
            }
        }
    }
}

// --- 复用基础组件 2：图表卡片外壳 ---
@Composable
fun ChartCard(title: String, cardBg: Color, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(cardBg, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text(text = title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Spacer(modifier = Modifier.height(16.dp))

        content()
    }
}

// --- 纯代码 Canvas 绘制：平滑折线图 ---
@Composable
fun PureLineChart(data: List<Float>, lineColor: Color) {
    val days = listOf(stringResource(R.string.mon), stringResource(R.string.tue), stringResource(R.string.wed), stringResource(R.string.thu), stringResource(R.string.fri), stringResource(R.string.sat), stringResource(R.string.sun))
    val chartData = data.take(days.size)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
    ) {
        if (chartData.isEmpty()) return@Canvas

        val minObserved = chartData.minOrNull() ?: 0f
        val maxObserved = chartData.maxOrNull() ?: 1f
        val minimumRange = maxOf(maxObserved.coerceAtLeast(1f) * 0.1f, 1f)
        val valueRange = (maxObserved - minObserved).coerceAtLeast(minimumRange)
        val minVal = (minObserved - valueRange * 0.15f).coerceAtLeast(0f)
        val maxVal = maxObserved + valueRange * 0.15f
        val verticalPadding = 6.dp.toPx()
        val chartHeight = size.height - verticalPadding * 2
        val daySlotWidth = size.width / days.size
        val points = chartData.mapIndexed { index, value ->
            val x = daySlotWidth * (index + 0.5f)
            val normalized = ((value - minVal) / (maxVal - minVal)).coerceIn(0f, 1f)
            val y = verticalPadding + (1f - normalized) * chartHeight
            Offset(x, y)
        }

        // 1. 连线
        val path = Path().apply {
            if (points.isNotEmpty()) {
                moveTo(points.first().x, points.first().y)
                for (i in 1 until points.size) {
                    lineTo(points[i].x, points[i].y)
                }
            }
        }
        drawPath(path = path, color = lineColor, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))

        // 2. 绘制转折白点
        points.forEach { pt ->
            drawCircle(color = Color.White, radius = 5.dp.toPx(), center = pt)
            drawCircle(color = lineColor, radius = 2.dp.toPx(), center = pt)
        }
    }
    // 底部星期坐标轴
    Row(modifier = Modifier.fillMaxWidth()) {
        days.forEach { day ->
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(text = day, color = Color(0xFF48484A), fontSize = 11.sp)
            }
        }
    }
}

// --- 纯代码 Canvas 绘制：睡眠阶段多色混合柱状图 ---
@Composable
fun SleepStageBarChart() {
    val colors = listOf(Color(0xFF5AC8FA), Color(0xFF007AFF), Color(0xFFFFCC00)) // 深睡、浅睡、清醒
    Canvas(modifier = Modifier.fillMaxWidth().height(100.dp)) {
        val barCount = 20
        val barWidth = size.width / barCount - 4.dp.toPx()

        for (i in 0 until barCount) {
            val randomHeight = (40..90).random().toFloat().dp.toPx()
            val color = colors[i % colors.size]
            drawRect(
                color = color,
                topLeft = Offset(x = i * (barWidth + 4.dp.toPx()), y = size.height - randomHeight),
                size = Size(width = barWidth, height = randomHeight)
            )
        }
    }
}

// --- 纯代码 Canvas 绘制：睡姿时间轴 24小时彩色环 ---
@Composable
fun SleepPositionDonutChart() {
    Canvas(modifier = Modifier.size(160.dp)) {
        // 多种睡姿分配比例：仰卧(紫)、左侧卧(浅蓝)、右侧卧(黄)、俯卧(深蓝)
        val segments = listOf(
            Pair(Color(0xFFBF5AF2), 120f),
            Pair(Color(0xFF5AC8FA), 80f),
            Pair(Color(0xFFFF9500), 60f),
            Pair(Color(0xFF007AFF), 100f)
        )
        var startAngle = 0f
        segments.forEach { (color, sweepAngle) ->
            drawArc(
                color = color,
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                style = Stroke(width = 18.dp.toPx())
            )
            startAngle += sweepAngle
        }
    }
    // 环绕轴刻度标签
    Box(modifier = Modifier.fillMaxSize()) {
        Text("12:00am", color = Color(0xFF8E8E93), fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterEnd))
        Text("6:00am", color = Color(0xFF8E8E93), fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterStart))
        Text("9:00pm", color = Color(0xFF8E8E93), fontSize = 11.sp, modifier = Modifier.align(Alignment.TopCenter))
        Text("3:00am", color = Color(0xFF8E8E93), fontSize = 11.sp, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun SampleReportRibbon() {
    Box(
        modifier = Modifier
            .fillMaxWidth(0.96f)
            .rotate(20f)
            .background(Color(0x3C2B8C9D), RoundedCornerShape(8.dp))
            .border(1.dp, Color(0xFFD56666), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.sample_report_banner),
            color = Color(0xFFD56666),
            fontSize = 12.sp,
            lineHeight = 16.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun MiniMetric(title: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = title, color = Color(0xFF636366), fontSize = 12.sp)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = value, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun SleepReportPreview() {
    var side by remember { mutableIntStateOf(1) }
    MJMattressTheme {
        SleepReportScreen(
            selectedBedSide = side,
            onBedSideChange = { side = it },
            sampleReportModel = "MJ-01",
        )
    }
}
