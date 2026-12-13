package com.mattress.device.mqtt

/**
 * 同一功能码的上行帧按间隔记一次。功能码一变就立刻记，切换后的第一帧不会被丢掉。
 * 返回 null 表示这次不写日志。
 */
internal class InboundLogGate(
    private val intervalMs: Long = REPEAT_INTERVAL_MS,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private var function: Int? = null
    private var loggedAt = 0L
    private var skipped = 0

    fun admit(function: Int?): Int? {
        if (function == null) return 0
        val time = now()
        if (function != this.function) {
            this.function = function
            loggedAt = time
            skipped = 0
            return 0
        }
        if (time - loggedAt >= intervalMs) {
            val omitted = skipped
            loggedAt = time
            skipped = 0
            return omitted
        }
        skipped++
        return null
    }

    private companion object {
        const val REPEAT_INTERVAL_MS = 5_000L
    }
}

/** 上行帧功能码。不是 A5/B5 帧时返回 null，调用方应原样记录。 */
internal fun inboundFunction(payload: ByteArray): Int? {
    if (payload.size < 3) return null
    val head = payload[0].toInt() and 0xFF
    val next = payload[1].toInt() and 0xFF
    if ((head != 0xA5 && head != 0xB5) || next != head) return null
    return payload[2].toInt() and 0xFF
}
