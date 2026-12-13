package com.majia.mjmattress.utils

import java.security.MessageDigest
import java.security.NoSuchAlgorithmException

object Md5Utils {

    /**
     * 字符串 MD5 加密，返回 32位 小写密文
     */
    fun md5Encode(str: String): String {
        return try {
            val digest = MessageDigest.getInstance("MD5")
            val bytes = digest.digest(str.toByteArray(Charsets.UTF_8))
            bytesToHex(bytes)
        } catch (e: NoSuchAlgorithmException) {
            e.printStackTrace()
            ""
        }
    }

    /**
     * 字节数组转 16进制字符串
     */
    private fun bytesToHex(bytes: ByteArray): String {
        val sb = StringBuilder()
        for (b in bytes) {
            val hex = (b.toInt() and 0xFF).toString(16)
            if (hex.length == 1) {
                sb.append("0")
            }
            sb.append(hex)
        }
        return sb.toString()
    }

    /**
     * 返回 32位 大写 MD5
     */
    fun md5EncodeUpper(str: String): String {
        return md5Encode(str).uppercase()
    }
}