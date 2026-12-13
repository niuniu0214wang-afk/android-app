package com.majia.mjmattress.network.model


object MessageCodePurpose{
    const val REGISTER = "REGISTER"
    const val RESET_PWD = "RESET_PASSWORD"
    const val LOGIN = "LOGIN"
}

data class MessageCodeRequest(
    val channel: String,
    val account: String,
    val purpose: String
)

data class MessageCodeDto(
    val account: String,
)