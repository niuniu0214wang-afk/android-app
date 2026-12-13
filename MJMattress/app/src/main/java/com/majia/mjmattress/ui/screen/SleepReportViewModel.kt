package com.majia.mjmattress.ui.screen

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.majia.mjmattress.app.DeviceManager
import com.majia.mjmattress.network.NetRepository
import com.majia.mjmattress.network.model.NetworkResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

data class SleepDay(
    val score: Int = 0,
    val qualityPercent: Double = 0.0,
    val comparePercent: Double = 0.0,
    val durationMinutes: Int = 0,
    val autoAdjustCount: Int = 0,
    val restingHeartRate: Int = 0,
    val turnOverCount: Int = 0,
    val sitUpCount: Int = 0,
    val sleepStages: List<Int> = emptyList(),
    val deepSleepPercent: Double = 0.0,
    val backSleepPercent: Double = 0.0,
    val sideSleepPercent: Double = 0.0,
    val snoreMinutes: Int = 0,
    val snoreCount: Int = 0,
    val snorePeakDb: Int = 0,
    val interventionCount: Int = 0,
    val interventionEffectivePercent: Double = 0.0,
)

data class SleepWeek(
    val dailyScores: List<Float> = emptyList(),
    val durationTrend: List<Float> = emptyList(),
    val turnOverTrend: List<Float> = emptyList(),
    val averageScore: Int = 0,
    val averageDurationMinutes: Int = 0,
    val averageTurnOvers: Int = 0,
    val totalAdjustments: Int = 0,
)

data class SleepReportState(
    val loading: Boolean = true,
    val days: List<SleepDay> = emptyList(),
    val week: SleepWeek = SleepWeek(),
    val error: String? = null,
)

@HiltViewModel
class SleepReportViewModel @Inject constructor(private val repository: NetRepository) : ViewModel() {
    var state by mutableStateOf(SleepReportState())
        private set

    fun load(side: Int) {
        if (USE_MOCK_DATA) {
            state = MockSleepReportData.stateFor(side)
            return
        }

        val subDeviceId = DeviceManager.getInstance().deviceInfo?.subDeviceId
        if (subDeviceId.isNullOrBlank()) {
            state = SleepReportState(loading = false, error = "No device selected")
            return
        }
        viewModelScope.launch {
            state = state.copy(loading = true, error = null)
            val daily = async { repository.getSleepList(subDeviceId, side) }
            val weekly = async { repository.getSleepWeekly(subDeviceId, side) }
            val dayResult = daily.await()
            val weekResult = weekly.await()
            val days = (dayResult as? NetworkResult.Success)?.data?.toSleepDays().orEmpty()
            val week = (weekResult as? NetworkResult.Success)?.data?.toSleepWeek() ?: SleepWeek()
            val error = when {
                dayResult is NetworkResult.Error -> dayResult.message
                dayResult is NetworkResult.Exception -> dayResult.e.localizedMessage
                weekResult is NetworkResult.Error -> weekResult.message
                weekResult is NetworkResult.Exception -> weekResult.e.localizedMessage
                days.isEmpty() && week.dailyScores.isEmpty() -> "No sleep data"
                else -> null
            }
            state = SleepReportState(false, days, week, error)
        }
    }

    private companion object {
        // Temporary switch: set to false when the sleep report API is ready.
        const val USE_MOCK_DATA = true
    }
}

private object MockSleepReportData {
    private val leftDays = listOf(
        day(score = 82, quality = 78.0, compare = 3.0, duration = 432, adjustments = 9, heartRate = 61, turns = 18, sitUps = 1, deep = 29.0, back = 48.0, side = 52.0, snore = 24, snoreCount = 11, peakDb = 57, interventions = 5, effective = 80.0),
        day(score = 86, quality = 83.0, compare = 5.0, duration = 461, adjustments = 7, heartRate = 59, turns = 14, sitUps = 0, deep = 32.0, back = 55.0, side = 45.0, snore = 18, snoreCount = 8, peakDb = 54, interventions = 4, effective = 75.0),
        day(score = 79, quality = 74.0, compare = -2.0, duration = 405, adjustments = 12, heartRate = 63, turns = 22, sitUps = 2, deep = 25.0, back = 42.0, side = 58.0, snore = 31, snoreCount = 15, peakDb = 62, interventions = 7, effective = 71.0),
        day(score = 91, quality = 89.0, compare = 8.0, duration = 478, adjustments = 6, heartRate = 57, turns = 11, sitUps = 0, deep = 36.0, back = 51.0, side = 49.0, snore = 12, snoreCount = 5, peakDb = 51, interventions = 3, effective = 100.0),
        day(score = 88, quality = 85.0, compare = 6.0, duration = 452, adjustments = 8, heartRate = 58, turns = 13, sitUps = 1, deep = 34.0, back = 47.0, side = 53.0, snore = 16, snoreCount = 7, peakDb = 53, interventions = 4, effective = 75.0),
        day(score = 84, quality = 81.0, compare = 4.0, duration = 489, adjustments = 10, heartRate = 60, turns = 17, sitUps = 1, deep = 31.0, back = 44.0, side = 56.0, snore = 21, snoreCount = 10, peakDb = 56, interventions = 5, effective = 80.0),
        day(score = 90, quality = 87.0, compare = 7.0, duration = 470, adjustments = 5, heartRate = 56, turns = 10, sitUps = 0, deep = 38.0, back = 53.0, side = 47.0, snore = 9, snoreCount = 4, peakDb = 49, interventions = 2, effective = 100.0),
    )

    fun stateFor(side: Int): SleepReportState {
        val days = if (side == 2) leftDays.mapIndexed { index, value ->
            value.copy(
                score = (value.score - 2 + index % 3).coerceIn(0, 100),
                turnOverCount = value.turnOverCount + 2,
                autoAdjustCount = value.autoAdjustCount + 1,
            )
        } else leftDays
        return SleepReportState(
            loading = false,
            days = days,
            week = SleepWeek(
                dailyScores = days.map { it.score.toFloat() },
                durationTrend = days.map { it.durationMinutes.toFloat() },
                turnOverTrend = days.map { it.turnOverCount.toFloat() },
                averageScore = days.map { it.score }.average().toInt(),
                averageDurationMinutes = days.map { it.durationMinutes }.average().toInt(),
                averageTurnOvers = days.map { it.turnOverCount }.average().toInt(),
                totalAdjustments = days.sumOf { it.autoAdjustCount },
            ),
        )
    }

    private fun day(
        score: Int,
        quality: Double,
        compare: Double,
        duration: Int,
        adjustments: Int,
        heartRate: Int,
        turns: Int,
        sitUps: Int,
        deep: Double,
        back: Double,
        side: Double,
        snore: Int,
        snoreCount: Int,
        peakDb: Int,
        interventions: Int,
        effective: Double,
    ) = SleepDay(
        score = score,
        qualityPercent = quality,
        comparePercent = compare,
        durationMinutes = duration,
        autoAdjustCount = adjustments,
        restingHeartRate = heartRate,
        turnOverCount = turns,
        sitUpCount = sitUps,
        sleepStages = listOf(18, 42, 28, 12),
        deepSleepPercent = deep,
        backSleepPercent = back,
        sideSleepPercent = side,
        snoreMinutes = snore,
        snoreCount = snoreCount,
        snorePeakDb = peakDb,
        interventionCount = interventions,
        interventionEffectivePercent = effective,
    )
}

private fun JsonElement.toSleepDays(): List<SleepDay> {
    val array = when {
        isJsonArray -> asJsonArray
        isJsonObject -> asJsonObject.firstArray("list", "records", "items", "daily", "days")
        else -> null
    } ?: return emptyList()
    return array.mapNotNull { it.takeIf(JsonElement::isJsonObject)?.asJsonObject?.toSleepDay() }
}

private fun JsonObject.toSleepDay() = SleepDay(
    score = number("score", "sleepScore")?.toInt() ?: 0,
    qualityPercent = number("qualityPercent", "quality_percent", "sleepQuality") ?: 0.0,
    comparePercent = number("comparePercent", "compare_percent", "weekOverWeek") ?: 0.0,
    durationMinutes = number("durationMinutes", "totalSleepMinutes", "total_sleep_minutes")?.toInt()
        ?: durationText("durationText", "duration_text"),
    autoAdjustCount = number("autoAdjustCount", "adjustCount", "interventionCount")?.toInt() ?: 0,
    restingHeartRate = number("restingHeartRate", "heartRate")?.toInt() ?: 0,
    turnOverCount = number("turnOverCount", "turns")?.toInt() ?: 0,
    sitUpCount = number("sitUpCount", "sitUps")?.toInt() ?: 0,
    sleepStages = firstArray("sleepStages", "sleep_stages")?.mapNotNull { runCatching { it.asInt }.getOrNull() }.orEmpty(),
    deepSleepPercent = number("deepSleepPercent", "deep_sleep_percent") ?: 0.0,
    backSleepPercent = number("backSleepPercent", "supinePercent") ?: 0.0,
    sideSleepPercent = number("sideSleepPercent", "lateralPercent") ?: 0.0,
    snoreMinutes = number("snoreMinutes", "snoreDurationMinutes")?.toInt() ?: 0,
    snoreCount = number("snoreCount", "snoreFrequency")?.toInt() ?: 0,
    snorePeakDb = number("snorePeakDb", "snorePeak")?.toInt() ?: 0,
    interventionCount = number("interventionCount", "autoAdjustCount")?.toInt() ?: 0,
    interventionEffectivePercent = number("interventionEffectivePercent", "effectiveInterventionRate") ?: 0.0,
)

private fun JsonElement.toSleepWeek(): SleepWeek {
    val o = if (isJsonObject) asJsonObject else return SleepWeek()
    val scores = o.floatList("dailyScores", "scores", "scoreTrend")
    val durations = o.floatList("durationTrend", "durations", "sleepDurationTrend")
    val turns = o.floatList("turnOverTrend", "turnsTrend", "turnOverCounts")
    return SleepWeek(
        dailyScores = scores,
        durationTrend = durations,
        turnOverTrend = turns,
        averageScore = o.number("averageScore", "avgScore")?.toInt() ?: scores.averageOrZero().toInt(),
        averageDurationMinutes = o.number("averageDurationMinutes", "avgDurationMinutes")?.toInt() ?: durations.averageOrZero().toInt(),
        averageTurnOvers = o.number("averageTurnOvers", "avgTurns")?.toInt() ?: turns.averageOrZero().toInt(),
        totalAdjustments = o.number("totalAdjustments", "adjustmentCount")?.toInt() ?: 0,
    )
}

private fun JsonObject.number(vararg keys: String): Double? = keys.firstNotNullOfOrNull { key ->
    get(key)?.takeUnless { it.isJsonNull }?.let { runCatching { it.asDouble }.getOrNull() }
}
private fun JsonObject.firstArray(vararg keys: String) = keys.firstNotNullOfOrNull { get(it)?.takeIf(JsonElement::isJsonArray)?.asJsonArray }
private fun JsonObject.floatList(vararg keys: String) = firstArray(*keys)?.mapNotNull { runCatching { it.asFloat }.getOrNull() }.orEmpty()
private fun List<Float>.averageOrZero() = if (isEmpty()) 0.0 else average()
private fun JsonObject.durationText(vararg keys: String): Int {
    val value = keys.firstNotNullOfOrNull { get(it)?.takeUnless(JsonElement::isJsonNull)?.asString } ?: return 0
    val h = Regex("(\\d+)\\s*h").find(value)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    val m = Regex("(\\d+)\\s*m").find(value)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    return h * 60 + m
}
