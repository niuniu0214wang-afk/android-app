package com.mattress.device.protocol

/**
 * 把 BLE 通知里的分片拼回完整帧。床垫/枕头必须指定 [kind]，不要靠字节猜测。
 */
class FrameAssembler(
    private val kind: FrameKind,
    private val maxBufferBytes: Int = 2048,
) {
    private val lock = Any()
    private val buffer = ArrayList<Byte>(256)

    fun push(chunk: ByteArray): List<ByteArray> {
        if (chunk.isEmpty()) return emptyList()
        synchronized(lock) {
            chunk.forEach { buffer.add(it) }
            if (buffer.size > maxBufferBytes) {
                val overflow = buffer.size - maxBufferBytes
                repeat(overflow) { buffer.removeAt(0) }
            }
            return extractLocked()
        }
    }

    fun reset() {
        synchronized(lock) { buffer.clear() }
    }

    private fun extractLocked(): List<ByteArray> {
        val frames = ArrayList<ByteArray>()
        val data = buffer.toByteArray()
        var offset = 0
        while (offset < data.size) {
            val header = indexOfHeader(data, offset)
            if (header < 0) {
                offset = (data.size - 1).coerceAtLeast(0)
                break
            }
            offset = header
            val minSize = if (kind == FrameKind.Pillow) 7 else 6
            if (data.size - offset < minSize) break
            if (kind == FrameKind.Pillow &&
                (data[offset + 2].toInt() and 0xFF) != FrameCodec.PILLOW_DEVICE_CODE
            ) {
                offset += 1
                continue
            }
            val lenIndex = if (kind == FrameKind.Pillow) offset + 4 else offset + 3
            if (lenIndex >= data.size) break
            val len = data[lenIndex].toInt() and 0xFF
            val total = lenIndex + 1 + len + 2
            if (data.size < total) break
            val candidate = data.copyOfRange(offset, total)
            if (FrameCodec.decode(candidate, kind) != null) {
                frames.add(candidate)
                offset = total
            } else {
                offset += 1
            }
        }
        if (offset <= 0) return frames
        if (offset >= data.size) {
            buffer.clear()
        } else {
            val rest = data.copyOfRange(offset, data.size)
            buffer.clear()
            rest.forEach { buffer.add(it) }
        }
        return frames
    }

    private fun indexOfHeader(data: ByteArray, start: Int): Int {
        val last = data.size - 2
        var i = start
        while (i <= last) {
            val first = data[i].toInt() and 0xFF
            val second = data[i + 1].toInt() and 0xFF
            val downlink = first == FrameCodec.DOWNLINK_H1 && second == FrameCodec.DOWNLINK_H2
            val uplink = first == FrameCodec.UPLINK_H1 && second == FrameCodec.UPLINK_H2
            if (downlink || uplink) return i
            i++
        }
        return -1
    }
}
