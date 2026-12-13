package com.mattress.device.protocol

sealed class DeviceEvent {
    data class WorkModeReported(val leftMode: Int, val rightMode: Int) : DeviceEvent()

    data class WorkModeSetAck(
        val side: Int,
        val mode: Int,
        val inProgress: Boolean,
    ) : DeviceEvent()

    data class FirmnessReported(
        val side: Int,
        val channels: List<Int?>,
    ) : DeviceEvent()

    data class PressureReported(
        val userId: Int,
        val side: Int,
        val channels: List<PressureWord>,
    ) : DeviceEvent()

    data class AirbagAdjustingReported(
        val side: Int,
        val channels: List<Int>,
    ) : DeviceEvent()

    data class AdjustFinished(val success: Boolean) : DeviceEvent()

    data class VitalsReported(
        val leftInBed: Int,
        val leftBreath: Int,
        val leftHeartRate: Int,
        val rightInBed: Int,
        val rightBreath: Int,
        val rightHeartRate: Int,
    ) : DeviceEvent() {
        val leftInBedState: InBedState? get() = inBedOrNull(leftInBed)
        val rightInBedState: InBedState? get() = inBedOrNull(rightInBed)
        val leftBreathOrNull: Int? get() = leftBreath.takeUnless { it == INVALID }
        val leftHeartRateOrNull: Int? get() = leftHeartRate.takeUnless { it == INVALID }
        val rightBreathOrNull: Int? get() = rightBreath.takeUnless { it == INVALID }
        val rightHeartRateOrNull: Int? get() = rightHeartRate.takeUnless { it == INVALID }

        private companion object {
            const val INVALID = 0xFF

            fun inBedOrNull(raw: Int): InBedState? {
                return if (raw == INVALID) null else InBedState.from(raw)
            }
        }
    }

    data class WifiProvisionAck(val success: Boolean) : DeviceEvent()

    data class DeviceUserReported(
        val userId: Int,
        val isMale: Boolean,
        val age: Int,
        val height: Int,
        val weight: Int,
        val side: Int,
        val nickname: String,
    ) : DeviceEvent()

    data class DeviceUserAck(
        val functionCode: Int,
        val userId: Int?,
        val errorCode: Int,
    ) : DeviceEvent()

    data class AiStrategyReported(
        val side: Int,
        val feel: Int,
        val stopSnoring: Boolean,
        val bodyAdaptive: Boolean,
        val headAdaptive: Boolean,
    ) : DeviceEvent()

    data class HeadHeightReported(val height: Int) : DeviceEvent()

    data class AutoIntensityReported(val side: Int, val level: Int) : DeviceEvent()

    /** E4。`level == 0` 是设置失败，其余是设置成功的力度。 */
    data class AutoIntensitySetAck(
        val side: Int,
        val level: Int,
        val success: Boolean,
    ) : DeviceEvent()

    /** E4 七字节上行：自动功能的当前运行状态。 */
    data class AutoFunctionStatusReported(
        val side: Int,
        val function: Int,
        val state: Int,
        val intensity: Int,
        val remainingMinutes: Int,
        val success: Boolean,
    ) : DeviceEvent() {
        /** E4 的 FUNCTION 编号与 E0/E1 的工作模式编号并不相同。 */
        val workMode: Int?
            get() = when (function) {
                0x00 -> WorkMode.ADAPTIVE.code
                0x01 -> WorkMode.TRACTION.code
                0x02 -> WorkMode.RELAX.code
                0x03 -> WorkMode.EMBRACE.code
                0x04 -> WorkMode.WAVE.code
                0x05 -> WorkMode.WAKE.code
                else -> null
            }

        val running: Boolean get() = state == 0x01
    }

    data class DeviceInfoReported(
        val imageType: List<Int>,
        val vendorId: List<Int>,
        val hardwareVersion: List<Int>,
        val softwareVersion: List<Int>,
        val wifiMac: List<Int>,
    ) : DeviceEvent() {
        val wifiMacAbsent: Boolean get() = wifiMac.all { it == 0xFF }
    }

    /** E9 与 FC 的上行。异常码原文只举例，不是封闭枚举。 */
    data class FaultReported(
        val functionCode: Int,
        val side: Int,
        val code: List<Int>,
    ) : DeviceEvent()

    data class HeatSetAck(val side: Int, val gear: Int) : DeviceEvent()

    data class HeatLevelsReported(val left: Int, val right: Int) : DeviceEvent()

    data class PillowReport(val command: Int, val data: List<Int>) : DeviceEvent()
    data class PillowPartAdjusted(val part: Int, val pressure: Int? = null) : DeviceEvent()

    data class PresenceChanged(val online: Boolean) : DeviceEvent()

    /** `mattress/user/{userId}/session` 的 `LOGGED_OUT`。App 只订不发。 */
    data class SessionLoggedOut(
        val reason: String,
        val invalidateBelowVersion: Int?,
    ) : DeviceEvent()

    data class Unparsed(val frame: ProtocolFrame) : DeviceEvent()
}

data class MattressTelemetry(
    val leftMode: Int? = null,
    val rightMode: Int? = null,
    val firmnessSide: Int? = null,
    val firmness: List<Int?> = emptyList(),
    val pressureUserId: Int? = null,
    val pressureSide: Int? = null,
    val pressure: List<PressureWord> = emptyList(),
    val adjustingSide: Int? = null,
    val adjusting: List<Int> = emptyList(),
    val leftInBed: Int? = null,
    val leftBreath: Int? = null,
    val leftHeartRate: Int? = null,
    val rightInBed: Int? = null,
    val rightBreath: Int? = null,
    val rightHeartRate: Int? = null,
    val leftHeat: Int? = null,
    val rightHeat: Int? = null,
)

object TelemetryReducer {
    fun reduce(current: MattressTelemetry, event: DeviceEvent): MattressTelemetry {
        return when (event) {
            is DeviceEvent.WorkModeReported -> current.copy(
                leftMode = event.leftMode,
                rightMode = event.rightMode,
            )
            is DeviceEvent.WorkModeSetAck -> when {
                event.inProgress -> current
                event.side == BedSide.LEFT.code -> current.copy(leftMode = event.mode)
                event.side == BedSide.RIGHT.code -> current.copy(rightMode = event.mode)
                else -> current
            }
            is DeviceEvent.AutoFunctionStatusReported -> when {
                !event.success || !event.running || event.workMode == null -> current
                event.side == BedSide.LEFT.code -> current.copy(leftMode = event.workMode)
                event.side == BedSide.RIGHT.code -> current.copy(rightMode = event.workMode)
                else -> current
            }
            is DeviceEvent.FirmnessReported -> current.copy(
                firmnessSide = event.side,
                firmness = event.channels,
            )
            is DeviceEvent.PressureReported -> current.copy(
                pressureUserId = event.userId,
                pressureSide = event.side,
                pressure = event.channels,
            )
            is DeviceEvent.AirbagAdjustingReported -> current.copy(
                adjustingSide = event.side,
                adjusting = event.channels,
            )
            is DeviceEvent.VitalsReported -> current.copy(
                leftInBed = event.leftInBed,
                leftBreath = event.leftBreathOrNull,
                leftHeartRate = event.leftHeartRateOrNull,
                rightInBed = event.rightInBed,
                rightBreath = event.rightBreathOrNull,
                rightHeartRate = event.rightHeartRateOrNull,
            )
            is DeviceEvent.HeatLevelsReported -> current.copy(
                leftHeat = event.left,
                rightHeat = event.right,
            )
            is DeviceEvent.HeatSetAck -> when (event.side) {
                BedSide.LEFT.code -> current.copy(leftHeat = event.gear)
                BedSide.RIGHT.code -> current.copy(rightHeat = event.gear)
                else -> current
            }
            else -> current
        }
    }
}
