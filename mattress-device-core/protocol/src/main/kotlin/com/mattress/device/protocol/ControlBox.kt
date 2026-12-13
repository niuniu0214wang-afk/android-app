package com.mattress.device.protocol

/** 八路气囊。空通道在机型表里没有部位。宜奥最后一路是小腿，默认机型最后一路是脚。 */
enum class AirbagZone {
    HEAD,
    SHOULDER,
    SHOULDER_1,
    SHOULDER_2,
    BACK,
    WAIST,
    WAIST_1,
    WAIST_2,
    HIP,
    HIP_1,
    HIP_2,
    HIP_3,
    HIP_4,
    THIGH,
    CALF,
    FOOT,
}

enum class MattressLayout(val zones: List<AirbagZone?>) {
    DUAL_BOX(
        listOf(
            null,
            AirbagZone.SHOULDER_1,
            AirbagZone.SHOULDER_2,
            AirbagZone.WAIST_1,
            AirbagZone.WAIST_2,
            AirbagZone.HIP_1,
            AirbagZone.HIP_2,
            null,
        ),
    ),
    SINGLE_BOX(
        listOf(
            null,
            AirbagZone.SHOULDER,
            null,
            AirbagZone.WAIST,
            AirbagZone.HIP,
            null,
            null,
            null,
        ),
    ),
    EON_FLAGSHIP(
        listOf(
            AirbagZone.HEAD,
            AirbagZone.SHOULDER,
            AirbagZone.WAIST,
            AirbagZone.HIP_1,
            AirbagZone.HIP_2,
            AirbagZone.HIP_3,
            AirbagZone.HIP_4,
            AirbagZone.CALF,
        ),
    ),
    DEFAULT(
        listOf(
            AirbagZone.HEAD,
            AirbagZone.SHOULDER,
            AirbagZone.BACK,
            AirbagZone.WAIST,
            AirbagZone.HIP,
            AirbagZone.THIGH,
            AirbagZone.CALF,
            AirbagZone.FOOT,
        ),
    ),
    ;

    init {
        require(zones.size == 8)
    }

    /** 按该机型的通道顺序排 8 路。没有的部位是 null，下发时写成 `FF`。 */
    fun channels(values: Map<AirbagZone, Int>): List<Int?> {
        return zones.map { zone -> zone?.let(values::get) }
    }

    companion object {
        const val CHANNEL_COUNT = 8
    }
}

/**
 * F3 的一路压力。文档写单位 kPa、范围 0–10、三位小数，空为 `FFFF`，没写两个字节的编码。
 * [high] 是通道的第一个字节。
 */
data class PressureWord(val high: Int, val low: Int) {
    val empty: Boolean get() = high == 0xFF && low == 0xFF

    /** 文档没写字节序。按高字节在前拼，这样 `FFFF` 仍然是空。 */
    val highByteFirst: Int get() = ((high and 0xFF) shl 8) or (low and 0xFF)
}

/** E2：`01` 正在调整，`00` 没在调整，`FF` 没有这个气囊。 */
enum class AdjustFlag {
    IDLE,
    ADJUSTING,
    ABSENT,
    ;

    companion object {
        fun from(raw: Int): AdjustFlag? = when (raw) {
            0x00 -> IDLE
            0x01 -> ADJUSTING
            0xFF -> ABSENT
            else -> null
        }
    }
}
