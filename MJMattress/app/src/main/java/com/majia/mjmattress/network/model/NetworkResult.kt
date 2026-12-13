package com.majia.mjmattress.network.model

sealed class NetworkResult<out T> {
    data class Success<out T>(val data: T) : NetworkResult<T>()
    data class Error(val code: Int, val message: String) : NetworkResult<Nothing>()
    data class Exception(val e: Throwable) : NetworkResult<Nothing>()
}

data class BaseResponse<T>(
    val code: Int,
    val message: String,
    val data: T?
)