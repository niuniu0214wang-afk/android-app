package com.mattress.device.protocol

/**
 * 床垫/枕头二进制帧。
 *
 * 下行 App→设备：`A5 A5 | CMD | LEN | DATA[LEN] | CHECKSUM | 5E`
 * 上行 设备→App：`B5 B5 | CMD | LEN | DATA[LEN] | CHECKSUM | 5E`
 *
 * 枕头在 CMD 前多一个设备码 `0x01`。床垫与枕头必须用不同 decode，不能靠字节猜测。
 * CHECKSUM = (从设备码或功能码起，到 DATA 末) 累加 & 0xFF。
 */
enum class FrameKind {
    Mattress,
    Pillow,
}

data class ProtocolFrame(
    val kind: FrameKind,
    val uplink: Boolean,
    val functionCode: Int,
    val payload: List<Int>,
)

object FrameCodec {
    const val DOWNLINK_H1 = 0xA5
    const val DOWNLINK_H2 = 0xA5
    const val UPLINK_H1 = 0xB5
    const val UPLINK_H2 = 0xB5
    const val TAIL = 0x5E
    const val PILLOW_DEVICE_CODE = 0x01

    fun encodeMattress(functionCode: Int, data: List<Int>): ByteArray {
        return encode(FrameKind.Mattress, functionCode, data)
    }

    fun encodePillow(functionCode: Int, data: List<Int>): ByteArray {
        return encode(FrameKind.Pillow, functionCode, data)
    }

    fun encode(kind: FrameKind, functionCode: Int, data: List<Int>): ByteArray {
        require(functionCode in 0..255) { "functionCode out of byte range: $functionCode" }
        require(data.size <= 255) { "frame payload length ${data.size} exceeds 255" }
        val body = mutableListOf<Int>()
        if (kind == FrameKind.Pillow) body.add(PILLOW_DEVICE_CODE)
        body.add(functionCode)
        body.add(data.size)
        body.addAll(data.map { it and 0xFF })
        var checksum = 0
        for (b in body) checksum = (checksum + b) and 0xFF
        body.add(checksum)

        val packet = ArrayList<Byte>(body.size + 3)
        packet.add(DOWNLINK_H1.toByte())
        packet.add(DOWNLINK_H2.toByte())
        body.forEach { packet.add(it.toByte()) }
        packet.add(TAIL.toByte())
        return packet.toByteArray()
    }

    fun isUplink(bytes: ByteArray): Boolean {
        return bytes.size >= 4 &&
            (bytes[0].toInt() and 0xFF) == UPLINK_H1 &&
            (bytes[1].toInt() and 0xFF) == UPLINK_H2
    }

    fun asUplink(encodedDownlink: ByteArray): ByteArray {
        val copy = encodedDownlink.copyOf()
        copy[0] = UPLINK_H1.toByte()
        copy[1] = UPLINK_H2.toByte()
        return copy
    }

    fun looksLikeCompleteMattressUplink(bytes: ByteArray): Boolean {
        if (!isUplink(bytes) || bytes.size < 6) return false
        val len = bytes[3].toInt() and 0xFF
        return len == bytes.size - 6
    }

    fun decodeMattress(bytes: ByteArray): ProtocolFrame? = decode(bytes, FrameKind.Mattress)

    fun decodePillow(bytes: ByteArray): ProtocolFrame? = decode(bytes, FrameKind.Pillow)

    fun decode(bytes: ByteArray, kind: FrameKind): ProtocolFrame? {
        if (bytes.size < 6) return null
        val h1 = bytes[0].toInt() and 0xFF
        val h2 = bytes[1].toInt() and 0xFF
        val uplink = h1 == UPLINK_H1 && h2 == UPLINK_H2
        val downlink = h1 == DOWNLINK_H1 && h2 == DOWNLINK_H2
        if (!uplink && !downlink) return null
        if ((bytes[bytes.lastIndex].toInt() and 0xFF) != TAIL) return null

        val cmdIndex: Int
        val bodyStart = 2
        if (kind == FrameKind.Pillow) {
            if (bytes.size < 7) return null
            if ((bytes[2].toInt() and 0xFF) != PILLOW_DEVICE_CODE) return null
            cmdIndex = 3
        } else {
            cmdIndex = 2
        }
        val lenIndex = cmdIndex + 1
        if (bytes.size <= lenIndex + 1) return null

        val functionCode = bytes[cmdIndex].toInt() and 0xFF
        val len = bytes[lenIndex].toInt() and 0xFF
        val dataStart = lenIndex + 1
        val dataEnd = dataStart + len
        val checksumIndex = dataEnd
        val tailIndex = checksumIndex + 1
        if (tailIndex != bytes.lastIndex) return null

        val payload = (dataStart until dataEnd).map { bytes[it].toInt() and 0xFF }
        var checksum = 0
        for (i in bodyStart until checksumIndex) {
            checksum = (checksum + (bytes[i].toInt() and 0xFF)) and 0xFF
        }
        val actual = bytes[checksumIndex].toInt() and 0xFF
        // MJ-20 legacy uplinks omit the last body byte when computing the checksum.
        val legacyChecksum = (checksum - (bytes[checksumIndex - 1].toInt() and 0xFF)) and 0xFF
        if (actual != checksum && !(kind == FrameKind.Pillow && uplink && actual == legacyChecksum)) return null

        return ProtocolFrame(
            kind = kind,
            uplink = uplink,
            functionCode = functionCode,
            payload = payload,
        )
    }
}
