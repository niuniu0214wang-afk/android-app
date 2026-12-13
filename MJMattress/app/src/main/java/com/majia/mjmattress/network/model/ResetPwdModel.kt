package com.majia.mjmattress.network.model

data class ResetPwdRequest(
    val account: String,
    val verificationCode: String,
    val newPassword: String,
)

data class ResetPwdDto(
    val account: String,
)