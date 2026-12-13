package com.majia.mjmattress.network.model

data class RegisterRequest(
    val channel: String,
    val account: String,
    val password: String,
    val verificationCode: String
)

data class RegisterDto(
    val account: String,
)