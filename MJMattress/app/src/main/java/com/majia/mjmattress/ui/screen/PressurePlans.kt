package com.majia.mjmattress.ui.screen

import com.majia.mjmattress.network.model.BedPressurePlan

internal const val MAX_REMEMBERED_PLANS = 3

/** Each saved target becomes one BLE command for its physical airbag channel. */
internal fun pressurePlanTargets(values: List<Int>, pro: Boolean): List<Pair<Int, Int>> {
    val positions = if (pro) listOf(1, 2, 3, 4, 5, 6) else listOf(1, 3, 4)
    require(values.size == positions.size && values.all { it in 15..100 })
    return positions.zip(values)
}

/**
 * Next plan list after a successful remember.
 * Pro stores six zones; basic stores shoulder, waist, and hip.
 * Saving a fourth group requires deleting one of the existing groups first.
 */
internal fun plansAfterRemember(
    current: List<BedPressurePlan>,
    readings: List<Float>,
    viewType: String,
    name: String,
): List<BedPressurePlan> {
    require(current.size < MAX_REMEMBERED_PLANS)
    require(name.isNotBlank())
    val plan = if (viewType == "pro") {
        listOf(
            readings[1].toInt(),
            readings[2].toInt(),
            readings[3].toInt(),
            readings[4].toInt(),
            readings[5].toInt(),
            readings[6].toInt(),
        )
    } else {
        listOf(readings[1].toInt(), readings[3].toInt(), readings[4].toInt())
    }
    return current + BedPressurePlan(plan = plan, planName = name.trim())
}
