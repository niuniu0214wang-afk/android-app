package com.majia.mjmattress.ui.screen

import com.majia.mjmattress.network.model.BedPressurePlan
import com.mattress.device.protocol.FrameCodec
import com.mattress.device.protocol.MattressCommands
import com.mattress.device.protocol.MattressFunction
import org.junit.Assert.assertEquals
import org.junit.Test

class PressurePlansTest {

    @Test
    fun basicPresetUsesThreeIndividualCommands() {
        val targets = pressurePlanTargets(listOf(20, 40, 60), pro = false)
        assertEquals(listOf(1 to 20, 3 to 40, 4 to 60), targets)
        targets.forEach { (part, value) ->
            val frame = FrameCodec.decodeMattress(MattressCommands.setBodyPartLevel(1, part, value))!!
            assertEquals(MattressFunction.SET_BODY_OR_HEAD, frame.functionCode)
            assertEquals(1, frame.payload[0])
            assertEquals(value, frame.payload[part + 1])
            assertEquals(1, frame.payload.drop(1).count { it != 0xFF })
        }
    }

    @Test
    fun proPresetUsesSixIndividualCommands() {
        val targets = pressurePlanTargets(listOf(15, 25, 35, 45, 55, 65), pro = true)
        assertEquals(listOf(1 to 15, 2 to 25, 3 to 35, 4 to 45, 5 to 55, 6 to 65), targets)
        targets.forEach { (part, value) ->
            val frame = FrameCodec.decodeMattress(MattressCommands.setBodyPartLevel(2, part, value))!!
            assertEquals(MattressFunction.SET_BODY_OR_HEAD, frame.functionCode)
            assertEquals(2, frame.payload[0])
            assertEquals(value, frame.payload[part + 1])
            assertEquals(1, frame.payload.drop(1).count { it != 0xFF })
        }
    }

    @Test
    fun basicKeepsShoulderWaistAndHip() {
        val next = plansAfterRemember(emptyList(), readings(10, 21, 22, 33, 44, 55, 66, 77), "basic", "睡前")
        assertEquals(listOf(BedPressurePlan(plan = listOf(21, 33, 44), planName = "睡前")), next)
    }

    @Test
    fun proKeepsSixZones() {
        val next = plansAfterRemember(emptyList(), readings(10, 21, 22, 33, 44, 55, 66, 77), "pro", "午休")
        assertEquals(listOf(BedPressurePlan(plan = listOf(21, 22, 33, 44, 55, 66), planName = "午休")), next)
    }

    @Test
    fun appendsUntilTheCap() {
        val current = plans(2)
        val next = plansAfterRemember(current, readings(0, 19, 0, 28, 37, 0, 0, 0), "basic", "新方案")
        assertEquals(3, next.size)
        assertEquals(current, next.dropLast(1))
        assertEquals(listOf(19, 28, 37), next.last().plan)
    }

    @Test
    fun rejectsFourthPlan() {
        var rejected = false
        try {
            plansAfterRemember(plans(3), readings(0, 15, 25, 35, 45, 55, 65, 75), "pro", "第四组")
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertEquals(true, rejected)
    }

    @Test
    fun leavesTheCurrentListUntouched() {
        val current = plans(2)
        plansAfterRemember(current, readings(0, 15, 0, 25, 35, 0, 0, 0), "basic", "新方案")
        assertEquals(plans(2), current)
    }

    private fun plans(count: Int): List<BedPressurePlan> =
        List(count) { index -> BedPressurePlan(plan = listOf(index), planName = "p$index") }

    private fun readings(vararg values: Int): List<Float> = values.map { it.toFloat() }
}
