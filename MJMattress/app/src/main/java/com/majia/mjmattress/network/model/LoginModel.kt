package com.majia.mjmattress.network.model

data class LoginRequest(
    val account: String,
    val password: String
)

data class LoginCodeRequest(
    val account: String,
    val verificationCode: String
)

data class UserDto(
    val token: String? = null,
    val userId: Long? = null,
    val phone: String? = null,
    val email: String? = null,
    val registerChannel: String? = null,
    val nickname: String? = null,
    val avatar: String? = null,
    val gender: Int? = null,
    val age: Int? = null,
    val height: Int? = null,
    val weight: Int? = null,
    val sleepPreference: Int? = null,
    val neckCircumference: Int? = null,
    val shoulderWidth: Int? = null,
    val backWidth: Int? = null,
    val mattressFirmness: Int? = null,
    val sideSleepHeight: Int? = null,
    val backSleepHeight: Int? = null,
    val createdAt: String? = null
)

data class DeleteAccountRequest(
    val password: String
)

data class EditUserInfoRequest(
    val nickname: String,
    val avatar: String,
    val gender: Int,
    val age: Int,
    val height: Int,
    val weight: Int,
    val sleepPreference: Int,
    val neckCircumference: Int,
    val shoulderWidth: Int,
    val backWidth: Int,
    val mattressFirmness: Int,
    val sideSleepHeight: Int,
    val backSleepHeight: Int
)