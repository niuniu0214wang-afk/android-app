package com.mattress.device.protocol

object MattressFunction {
    const val ADD_USER = 0xF0
    const val QUERY_USER = 0xF1
    const val MODIFY_USER = 0xF2
    const val PRESSURE_LIST = 0xF3
    const val QUERY_HEAD_HEIGHT = 0xF4
    const val QUERY_BODY_LEVELS = 0xF6
    const val SET_BODY_OR_HEAD = 0xF7
    const val QUERY_AI_STRATEGY = 0xF8
    const val SET_AI_STRATEGY = 0xF9
    const val OTA_PROGRESS = 0xFA
    const val UPDATE_ERROR = 0xFC

    const val QUERY_WORK_MODE = 0xE0
    const val SET_WORK_MODE = 0xE1
    const val AUTO_ADJUST_PRESSURE = 0xE2
    const val QUERY_AUTO_LEVEL = 0xE3
    const val SET_AUTO_LEVEL = 0xE4
    const val SET_WIFI = 0xE5
    const val HEART_RATE = 0xE7
    const val QUERY_DEVICE_INFO = 0xE8
    const val QUERY_BMI = 0xE9
    const val SET_HEAT = 0xEA
    const val QUERY_HEAT = 0xEB

    const val OTA_CHECK_VERSION = 0xA1
    const val OTA_START_UPDATE = 0xA3
    const val OTA_INFO_ACK = 0xA4
    const val OTA_SEND_INFO = 0xA5
    const val OTA_DATA_ACK = 0xA6
    const val OTA_SEND_CONTENT = 0xA7
    const val OTA_TRANSFER_DONE = 0xA8
    const val OTA_END = 0xA9

    const val SUCCESS = 0x00
}

object PillowFunction {
    const val PART_ADJUST = 0xF3
    const val AREA_ADJUST = 0xF4
    const val AUTO_ADJUST = 0xF5
    const val CLOCK_ADJUST = 0xF7
}

enum class BedSide(val code: Int) {
    LEFT(1),
    RIGHT(2);

    companion object {
        fun from(code: Int): BedSide? = entries.firstOrNull { it.code == code }
    }
}

/**
 * 模式编号左右床相同。`01` 手动、`02` 自适应两边一致。
 * `03`–`08` 默认名称和宜奥名称不同，`09` 只有宜奥。
 * 宜奥：03 深海潮汐浮浪，04 肌活·臀腿净排，05 云柔全身速舒SPA，06 浅澜速眠，
 * 07 一键体验仓，08 唤醒模式，09 防静力损伤（原文如此）。
 */
enum class WorkMode(val code: Int) {
    MANUAL(1),
    ADAPTIVE(2),
    RELAX(3),
    TRACTION(4),
    WAIST(5),
    WAVE(6),
    EMBRACE(7),
    WAKE(8),
    ANTI_STATIC(9);

    companion object {
        fun from(code: Int): WorkMode? = entries.firstOrNull { it.code == code }
    }
}

enum class AutoIntensity(val code: Int) {
    GENTLE(1),
    STANDARD(2),
    STRONG(3);

    companion object {
        fun from(code: Int): AutoIntensity? = entries.firstOrNull { it.code == code }
    }
}

enum class LiePosition(val code: Int) {
    SUPINE(1),
    SIDE(2),
}

/** E7 在床状态。`FF` 是无效，不进这个枚举。 */
enum class InBedState(val code: Int) {
    SUPINE(1),
    LEFT_SIDE(2),
    RIGHT_SIDE(3),
    SITTING(4),
    OUT_OF_BED(5);

    companion object {
        fun from(code: Int): InBedState? = entries.firstOrNull { it.code == code }
    }
}

enum class HeatGear(val code: Int) {
    OFF(0),
    DUTY_50(1),
    DUTY_75(2),
    DUTY_100(3);

    companion object {
        fun from(code: Int): HeatGear? = entries.firstOrNull { it.code == code }
    }
}

object MacAddress {
    fun normalize(mac: String): String = mac.replace(":", "").lowercase()
}
