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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.majia.mjmattress.ui.theme.MJMattressTheme
import com.majia.mjmattress.R
import androidx.compose.runtime.LaunchedEffect
import androidx.hilt.navigation.compose.hiltViewModel

@Composable
fun PillowSleepReportScreen(
    bedSide: Int = 1,
    viewModel: SleepReportViewModel = hiltViewModel(),
) {
    var isWeeklyReport by remember { mutableStateOf(false) }
    LaunchedEffect(bedSide) { viewModel.load(bedSide) }
    val report = viewModel.state
    val day = report.days.lastOrNull() ?: SleepDay()
    val week = report.week
    val scrollState = rememberScrollState()

    // 科技暗黑风配色
    val bgColor = Color.Black
    val cardBg = Color(0xFF0E0E10)
    val textSecondary = Color(0xFF8E8E93)
    val accentCyan = Color(0xFF00B2FF)
    val accentPurple = Color(0xFFBF5AF2)
    val accentOrange = Color(0xFFFF9500)
    val accentRed = Color(0xFFFF3B30)
    val accentGreen = Color(0xFF4CD964)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .padding(horizontal = 16.dp)
            .verticalScroll(scrollState)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // 1. 顶部标题
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = stringResource(R.string.smart_pillow_full), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(text = stringResource(R.string.sleep_sound_intervention), color = textSecondary, fontSize = 12.sp)
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 2. 日报 / 周报 切换
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .background(Color(0xFF1C1C1E), RoundedCornerShape(12.dp))
                .padding(3.dp),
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
                Text(text = stringResource(R.string.daily), color = if (!isWeeklyReport) Color.White else textSecondary, fontSize = 14.sp)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(if (isWeeklyReport) Color(0xFF2C2C2E) else Color.Transparent, RoundedCornerShape(10.dp))
                    .clickable { isWeeklyReport = true },
                contentAlignment = Alignment.Center
            ) {
                Text(text = stringResource(R.string.weekly), color = if (isWeeklyReport) Color.White else textSecondary, fontSize = 14.sp)
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        report.error?.let { Text(it, color = Color(0xFFFF453A), fontSize = 12.sp) }


        if (isWeeklyReport){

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

        }  else{
            // 3. 睡眠得分蓝色半弧
            Box(modifier = Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.size(160.dp)) {
                    drawArc(
                        color = Color(0xFF1C1C1E),
                        startAngle = 150f,
                        sweepAngle = 240f,
                        useCenter = false,
                        style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = accentCyan,
                        startAngle = 150f,
                        sweepAngle = day.score.coerceIn(0, 100) / 100f * 240f,
                        useCenter = false,
                        style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = day.score.toString(), color = Color.White, fontSize = 48.sp, fontWeight = FontWeight.SemiBold)
                    Text(text = stringResource(R.string.sleep_score), color = textSecondary, fontSize = 12.sp)
                }
            }

            CenterText(text = stringResource(R.string.past_12h_report), color = textSecondary)

            Spacer(modifier = Modifier.height(24.dp))

            // 4. 睡姿时段分布条
            Text(text = stringResource(R.string.sleep_position_distribution), color = textSecondary, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(8.dp))
            PillowDurationBar(accentCyan, accentPurple)

            Spacer(modifier = Modifier.height(24.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SimpleGridItem(Modifier.weight(1f),stringResource(R.string.turn_count), day.turnOverCount.toString(), cardBg)
                    SimpleGridItem(Modifier.weight(1f),stringResource(R.string.deep_sleep_share), "${day.deepSleepPercent.toInt()}%", cardBg)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SimpleGridItem(Modifier.weight(1f),stringResource(R.string.back_sleep_share), "${day.backSleepPercent.toInt()}%", cardBg)
                    SimpleGridItem(Modifier.weight(1f),stringResource(R.string.side_sleep_share), "${day.sideSleepPercent.toInt()}%", cardBg)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 6. 鼾声分析核心卡片组
            Text(text = stringResource(R.string.snore_analysis), color = textSecondary, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillowMetricCard(Modifier.weight(1f), "${day.snoreMinutes} min", stringResource(R.string.snore_total_duration), cardBg)
                    PillowMetricCard(Modifier.weight(1f), day.snoreCount.toString(), stringResource(R.string.snore_frequency), cardBg)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillowMetricCard(Modifier.weight(1f), "${day.snorePeakDb} dB", stringResource(R.string.snore_peak), cardBg)
                    PillowMetricCard(Modifier.weight(1f), day.interventionCount.toString(), stringResource(R.string.intervention_count), cardBg)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 7. 有效干预率条
            Column(modifier = Modifier.fillMaxWidth().background(cardBg).border(0.5.dp, Color(0xFF1C1C1E),RoundedCornerShape(12.dp)).padding(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.effective_intervention_rate), color = Color.White, fontSize = 14.sp)
                    Text("${day.interventionEffectivePercent.toInt()}%", color = accentCyan, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Box(modifier = Modifier.fillMaxWidth().height(6.dp).background(Color(0xFF1C1C1E), CircleShape)) {
                    Box(modifier = Modifier.fillMaxWidth((day.interventionEffectivePercent / 100f).toFloat().coerceIn(0f, 1f)).fillMaxHeight().background(accentCyan, CircleShape))
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 8. 鼾声干预时间轴 (彩块矩阵)
            Text(text = stringResource(R.string.snore_intervention_timeline), color = textSecondary, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(10.dp))
            Column(modifier = Modifier.fillMaxWidth().background(cardBg).border(0.5.dp, Color(0xFF1C1C1E),RoundedCornerShape(12.dp)).padding(16.dp)) {
                InterventionTimelineCanvas(accentGreen, accentOrange, accentRed)
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("22:00", color = Color(0xFF48484A), fontSize = 10.sp)
                    Text("00:00", color = Color(0xFF48484A), fontSize = 10.sp)
                    Text("02:00", color = Color(0xFF48484A), fontSize = 10.sp)
                    Text("04:00", color = Color(0xFF48484A), fontSize = 10.sp)
                    Text("06:00", color = Color(0xFF48484A), fontSize = 10.sp)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 9. 历史对比
            Text(text = stringResource(R.string.history_comparison), color = textSecondary, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(10.dp))
            HistoryCompareSection(cardBg, accentCyan, accentGreen)

            Spacer(modifier = Modifier.height(24.dp))

            Spacer(modifier = Modifier.height(100.dp))
        }

    }
}

@Composable
fun PillowDurationBar(cyan: Color, purple: Color) {
    Column (modifier = Modifier.border(0.5.dp, Color(0xFF1C1C1E),RoundedCornerShape(12.dp)).padding(14.dp)){
        Row(modifier = Modifier.fillMaxWidth().height(16.dp).background(Color(0xFF1C1C1E), CircleShape)) {
            Box(modifier = Modifier.weight(0.3f).fillMaxHeight().background(cyan))
            Box(modifier = Modifier.weight(0.58f).fillMaxHeight().background(purple))
            Box(modifier = Modifier.weight(0.12f).fillMaxHeight().background(Color(0xFF3A3A3C)))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            LegendItem("2h 24m", stringResource(R.string.posture_supine), cyan)
            LegendItem("4h 38m", stringResource(R.string.posture_side), purple)
            LegendItem("58 min", stringResource(R.string.off_pillow), Color(0xFF3A3A3C))
        }
    }
}

@Composable
fun LegendItem(time: String, label: String, color: Color) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(6.dp).background(color, CircleShape))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = time, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Text(text = label, color = Color(0xFF636366), fontSize = 10.sp, modifier = Modifier.padding(start = 12.dp))
    }
}

@Composable
fun SimpleGridItem(modifier: Modifier, title: String, value: String, bg: Color) {
    Row (modifier = modifier.background(bg).border(0.5.dp, Color(0xFF1C1C1E),RoundedCornerShape(12.dp)).padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text = title, color = Color(0xFF636366), fontSize = 11.sp)
        Text(text = value, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun PillowMetricCard(modifier: Modifier, value: String, label: String, bg: Color) {
    Column(modifier = modifier.background(bg).border(0.5.dp, Color(0xFF1C1C1E),RoundedCornerShape(12.dp)).padding(14.dp)) {
        Text(text = value, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = label, color = Color(0xFF636366), fontSize = 11.sp)
    }
}

@Composable
fun InterventionTimelineCanvas(green: Color, orange: Color, red: Color) {
    Canvas(modifier = Modifier.fillMaxWidth().height(30.dp)) {
        val blocks = 24
        val blockWidth = size.width / blocks - 2.dp.toPx()
        val blockHeight = size.height

        for (i in 0 until blocks) {
            val color = when (i) {
                4, 5, 14, 15, 20 -> green
                8, 12 -> orange
                11 -> red
                else -> Color(0xFF1C1C1E) // 平静无打鼾
            }
            drawRect(
                color = color,
                topLeft = Offset(i * (blockWidth + 2.dp.toPx()), 0f),
                size = Size(blockWidth, blockHeight)
            )
        }
    }
}

@Composable
fun HistoryCompareSection(bg: Color, cyan: Color, green: Color) {
    Column(modifier = Modifier.fillMaxWidth().background(bg).border(0.5.dp, Color(0xFF1C1C1E),RoundedCornerShape(12.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CompareRow(stringResource(R.string.snore_duration), "42min", stringResource(R.string.avg_minutes, 51), "18%", false, cyan)
        CompareRow(stringResource(R.string.intervention_count), stringResource(R.string.times_value, 8), stringResource(R.string.avg_times, 11), "27%", false, cyan)
        CompareRow(stringResource(R.string.effective_intervention_rate), "83%", stringResource(R.string.avg_percent, 71), "17%", true, green)
    }
}

@Composable
fun CompareRow(label: String, cur: String, avg: String, percent: String, isUp: Boolean, color: Color) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column {
            Text(label, color = Color.White, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(2.dp))
            Box(modifier = Modifier.width(100.dp).height(4.dp).background(Color(0xFF1C1C1E), CircleShape)) {
                Box(modifier = Modifier.fillMaxWidth(if(isUp) 0.8f else 0.5f).fillMaxHeight().background(color, CircleShape))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = "$cur  ", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(text = "$avg  ", color = Color(0xFF636366), fontSize = 12.sp)
            Text(
                text = if (isUp) "↑$percent" else "↓$percent",
                color = if (isUp) Color(0xFF4CD964) else Color(0xFFFF3B30),
                fontSize = 12.sp
            )
        }
    }
}

// 模拟绘制枕头正中央高级热力图辐射圈
fun androidx.compose.ui.graphics.drawscope.DrawScope.drawOversizedHeatmap() {
    val centerOffset = Offset(size.width / 2, size.height / 2)

    // 从内到外：红 -> 橘 -> 黄 -> 暗蓝渐变消失
    drawOversizedOval(centerOffset, 90.dp.toPx(), 45.dp.toPx(), Color(0xFFFF3B30))
    drawOversizedOval(centerOffset, 150.dp.toPx(), 65.dp.toPx(), Color(0xFFFF9500).copy(alpha = 0.6f))
    drawOversizedOval(centerOffset, 240.dp.toPx(), 85.dp.toPx(), Color(0xFFFFCC00).copy(alpha = 0.3f))
}

fun androidx.compose.ui.graphics.drawscope.DrawScope.drawOversizedOval(center: Offset, w: Float, h: Float, color: Color) {
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(color, Color.Transparent),
            center = center,
            radius = w / 2
        ),
        topLeft = Offset(center.x - w / 2, center.y - h / 2),
        size = Size(w, h)
    )
}

@Composable
fun CenterText(text: String, color: Color) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(text = text, color = color, fontSize = 11.sp)
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun PillowReportPreview() {
    MJMattressTheme {
        PillowSleepReportScreen()
    }
}
