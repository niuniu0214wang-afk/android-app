package com.majia.mjmattress.network

private val secretFields = Regex(
    """"(password|pwd|token|appMqttPassword|verificationCode|newPassword|account|phone)"\s*:\s*"[^"]*"""",
    RegexOption.IGNORE_CASE,
)

private val phoneQuery = Regex("""([?&]phone=)[^&\s]*""", RegexOption.IGNORE_CASE)

/** 日志里抹掉口令、验证码、token 和手机号。查询串里的 phone 单独处理。 */
fun redactHttpLog(message: String): String {
    val body = secretFields.replace(message) { "\"${it.groupValues[1]}\":\"***\"" }
    return phoneQuery.replace(body) { "${it.groupValues[1]}***" }
}
