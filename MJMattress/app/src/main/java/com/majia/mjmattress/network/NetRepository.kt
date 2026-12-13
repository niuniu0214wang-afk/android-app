package com.majia.mjmattress.network

import com.majia.mjmattress.app.DeviceManager
import com.majia.mjmattress.log.MjLog
import com.majia.mjmattress.network.model.AddDeviceDto
import com.majia.mjmattress.network.model.AppLogUploadDto
import com.majia.mjmattress.network.model.AppUpdateDto
import com.majia.mjmattress.network.model.AddDeviceRequest
import com.majia.mjmattress.network.model.DeleteAccountRequest
import com.majia.mjmattress.network.model.EditUserInfoRequest
import com.majia.mjmattress.network.model.GetRecentDeviceDto
import com.majia.mjmattress.network.model.LoginCodeRequest
import com.majia.mjmattress.network.model.LoginRequest
import com.majia.mjmattress.network.model.MessageCodeDto
import com.majia.mjmattress.network.model.MessageCodePurpose
import com.majia.mjmattress.network.model.MessageCodeRequest
import com.majia.mjmattress.network.model.NetworkResult
import com.majia.mjmattress.network.model.RegisterDto
import com.majia.mjmattress.network.model.RegisterRequest
import com.majia.mjmattress.network.model.ResetPwdDto
import com.majia.mjmattress.network.model.ResetPwdRequest
import com.majia.mjmattress.network.model.BedPressurePlan
import com.majia.mjmattress.network.model.SaveBedDeviceSettingPressureDto
import com.majia.mjmattress.network.model.UserDto
import com.majia.mjmattress.network.model.AlarmDto
import com.majia.mjmattress.network.model.EditDeviceRequest
import com.majia.mjmattress.network.model.OtaModuleRequest
import com.majia.mjmattress.network.model.OtaPackageDto
import com.majia.mjmattress.network.model.OtaPackageRequest
import com.majia.mjmattress.network.model.SaveAlarmRequest
import com.majia.mjmattress.network.model.SleepPayload
import java.io.File
import java.io.InterruptedIOException
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody

@Singleton
class NetRepository @Inject constructor() {

    // 动态注入或获取属于该模块的 ApiService
    private val apiService = NetworkClient.createService(ApiService::class.java)

    suspend fun getSleepList(subDeviceId: String, bedSide: Int): NetworkResult<SleepPayload> =
        requestData { apiService.getSleepList(subDeviceId, bedSide) }

    suspend fun getSleepWeekly(subDeviceId: String, bedSide: Int): NetworkResult<SleepPayload> =
        requestData { apiService.getSleepWeekly(subDeviceId, bedSide) }

    suspend fun getAlarm(subDeviceId: String, bedSide: Int): NetworkResult<AlarmDto?> =
        when (val result = requestData { apiService.getAlarms(subDeviceId) }) {
            is NetworkResult.Success -> NetworkResult.Success(result.data.firstOrNull { it.bedSide == bedSide })
            is NetworkResult.Error -> result
            is NetworkResult.Exception -> result
        }

    suspend fun saveAlarm(request: SaveAlarmRequest): NetworkResult<Unit> = requestUnit {
        apiService.saveAlarm(request)
    }

    suspend fun editDevice(deviceId: String, name: String): NetworkResult<Unit> = requestUnit {
        apiService.editDevice(deviceId, EditDeviceRequest(name.trim(), TimeZone.getDefault().id))
    }

    suspend fun getOtaPackages(
        subDeviceId: String,
        hardwareVersion: Int,
        softwareVersion: Int,
        includeWifiModules: Boolean = false,
    ): NetworkResult<List<com.google.gson.JsonObject>> = requestData {
        val modules = buildList {
            add(OtaModuleRequest(2, hardwareVersion, softwareVersion))
            if (includeWifiModules) {
                add(OtaModuleRequest(1, 1, 1))
                add(OtaModuleRequest(3, 1, 1))
            }
        }
        apiService.getOtaPackages(
            OtaPackageRequest(
                subDeviceId,
                modules,
            )
        )
    }

    /**
     * 异步登录业务请求
     */
    suspend fun login(username: String, password: String): NetworkResult<UserDto> {
        return withContext(Dispatchers.IO) { // 强制切换至 I/O 密集型线程池执行
            try {
                val response = apiService.login(LoginRequest(username, password))
                if (response.code == 0 && response.data != null) {
                    NetworkResult.Success(response.data)
                } else {
                    NetworkResult.Error(response.code, response.message)
                }
            } catch (e: Exception) {
                // 捕获无网、超时、DNS解析失败等物理物理异常
                NetworkResult.Exception(e)
            }
        }
    }

    /**
     * 异步登录业务请求
     */
    suspend fun loginCode(username: String, code: String): NetworkResult<UserDto> {
        return withContext(Dispatchers.IO) { // 强制切换至 I/O 密集型线程池执行
            try {
                val response = apiService.loginCode(LoginCodeRequest(username, code))
                if (response.code == 0 && response.data != null) {
                    NetworkResult.Success(response.data)
                } else {
                    NetworkResult.Error(response.code, response.message)
                }
            } catch (e: Exception) {
                // 捕获无网、超时、DNS解析失败等物理物理异常
                NetworkResult.Exception(e)
            }
        }
    }


    /**
     * 获取注册短信验证码
     */
    suspend fun getRegisterMessageCode(username: String , purpose: String): NetworkResult<MessageCodeDto> {
        return withContext(Dispatchers.IO) { // 强制切换至 I/O 密集型线程池执行
            try {
                val response = apiService.getRegisterMessageCode(MessageCodeRequest(account = username, channel = "PHONE", purpose = purpose))
                if (response.code == 0) {
                    NetworkResult.Success(MessageCodeDto(username))
                } else {
                    NetworkResult.Error(response.code, response.message)
                }
            } catch (e: Exception) {
                // 捕获无网、超时、DNS解析失败等物理物理异常
                NetworkResult.Exception(e)
            }
        }
    }

    /**
     * 注册账户信息
     */
    suspend fun registerAccount(account: String,pwd:String,code:String): NetworkResult<RegisterDto> {
        return withContext(Dispatchers.IO) { // 强制切换至 I/O 密集型线程池执行
            try {
                val response = apiService.registerAccount(RegisterRequest(account = account, password = pwd, channel = "PHONE", verificationCode = code))
                if (response.code == 200 && response.data != null) {
                    NetworkResult.Success(response.data)
                } else {
                    NetworkResult.Error(response.code, response.message)
                }
            } catch (e: Exception) {
                // 捕获无网、超时、DNS解析失败等物理物理异常
                NetworkResult.Exception(e)
            }
        }
    }

    /**
     * reset pwd
     */
    suspend fun resetLoginPwd(account: String,pwd:String,code:String): NetworkResult<ResetPwdDto> {
        return withContext(Dispatchers.IO) { // 强制切换至 I/O 密集型线程池执行
            try {
                val response = apiService.resetPassword(ResetPwdRequest(account = account, newPassword = pwd, verificationCode = code))
                if (response.code == 200 && response.data != null) {
                    NetworkResult.Success(response.data)
                } else {
                    NetworkResult.Error(response.code, response.message)
                }
            } catch (e: Exception) {
                // 捕获无网、超时、DNS解析失败等物理物理异常
                NetworkResult.Exception(e)
            }
        }
    }

    /**
     * 获取最近使用设备
     */
    suspend fun getRecentDevice( ): NetworkResult<GetRecentDeviceDto> {
        return withContext(Dispatchers.IO) { // 强制切换至 I/O 密集型线程池执行
            try {
                val response = apiService.getRecentDevice()
                if (response.code == 0 && response.data != null) {
                    DeviceManager.getInstance().saveDeviceInfo(response.data)
                    NetworkResult.Success(response.data)
                } else {
                    NetworkResult.Error(response.code, response.message)
                }
            } catch (e: Exception) {
                MjLog.tag("Net").e("request failed", e)
                // 捕获无网、超时、DNS解析失败等物理物理异常
                NetworkResult.Exception(e)

            }
        }
    }


    /**
     * 获取 设备 列表
     */
    suspend fun getDeviceList( ): NetworkResult<List<GetRecentDeviceDto>> {
        return withContext(Dispatchers.IO) { // 强制切换至 I/O 密集型线程池执行
            try {
                val response = apiService.getDeviceList()
                if (response.code == 0 && response.data != null) {
                    NetworkResult.Success(response.data)
                } else {
                    NetworkResult.Error(response.code, response.message)
                }
            } catch (e: Exception) {
                // 捕获无网、超时、DNS解析失败等物理物理异常
                NetworkResult.Exception(e)

            }
        }
    }


    /**
     * add new device
     */
    suspend fun addDevice( request: AddDeviceRequest): NetworkResult<AddDeviceDto> {
        return withContext(Dispatchers.IO) { // 强制切换至 I/O 密集型线程池执行
            try {
                val response = apiService.addDBluetoothDevice(request)
                if (response.code == 0 && response.data != null) {
                    DeviceManager.getInstance().updateDeviceInfo(response.data)
                    NetworkResult.Success(response.data)
                } else {
                    NetworkResult.Error(response.code, response.message)
                }
            } catch (e: Exception) {
                MjLog.tag("Net").e("request failed", e)
                // 捕获无网、超时、DNS解析失败等物理物理异常
                NetworkResult.Exception(e)
            }
        }
    }

    /**
     *解绑  device
     */
    suspend fun unbindDevice(deviceId: String): NetworkResult<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.unbindDevice(deviceId)
                unbindOutcome(response.code, response.message)
            } catch (e: Exception) {
                MjLog.tag("Net").e("request failed", e)
                NetworkResult.Exception(e)
            }
        }
    }

    /**
     *解绑  device
     */
    suspend fun saveBedDevicePressureSetting(deiceId :String,side :String ,data:List<BedPressurePlan>): NetworkResult<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.saveBedDevicePressureSetting(deiceId,side, SaveBedDeviceSettingPressureDto(bedParmar = data))
                if (response.code == 0) NetworkResult.Success(Unit)
                else NetworkResult.Error(response.code, response.message)
            } catch (e: Exception) {
                MjLog.tag("Net").e("request failed", e)
                NetworkResult.Exception(e)
            }
        }
    }

    /**
     *  device
     */
    suspend fun getBedDevicePressureSetting(deiceId: String, side: String): NetworkResult<List<BedPressurePlan>> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.getBedDevicePressureSetting(deiceId, side)
                val saved = response.data
                when {
                    response.code != 0 -> NetworkResult.Error(response.code, response.message)
                    saved == null -> NetworkResult.Success(emptyList())
                    else -> NetworkResult.Success(saved.payload.bedParmar)
                }
            } catch (e: Exception) {
                MjLog.tag("Net").e("request failed", e)
                NetworkResult.Exception(e)
            }
        }
    }

    /**
     * 编辑个人信息
     */
    suspend fun editUserInfo(request: EditUserInfoRequest): NetworkResult<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.editUserInfo(request)
                if (response.code == 0) {
                    NetworkResult.Success(Unit)
                } else {
                    NetworkResult.Error(response.code, response.message)
                }
            } catch (e: Exception) {
                NetworkResult.Exception(e)
            }
        }
    }

    /**
     * 注销账号
     */
    suspend fun deleteAccount(password: String): NetworkResult<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.deleteAccount(DeleteAccountRequest(password))
                if (response.code == 0) {
                    NetworkResult.Success(Unit)
                } else {
                    NetworkResult.Error(response.code, response.message)
                }
            } catch (e: Exception) {
                NetworkResult.Exception(e)
            }
        }
    }

    /**
     * 更新最近使用设备
     */
    suspend fun updateRecentUseDevice(deviceId: String, subDeviceId: String): NetworkResult<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.updateRecentUseDevice(deviceId, subDeviceId)
                if (response.code == 0) {
                    NetworkResult.Success(Unit)
                } else {
                    NetworkResult.Error(response.code, response.message)
                }
            } catch (e: Exception) {
                NetworkResult.Exception(e)
            }
        }
    }

    suspend fun checkAppUpdate(versionCode: Int): NetworkResult<AppUpdateDto> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.checkAppUpdate(versionCode)
                val data = response.data
                if (response.code == 0 && data != null) {
                    NetworkResult.Success(data)
                } else {
                    NetworkResult.Error(response.code, response.message)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                MjLog.tag("Net").e("check update failed", e)
                NetworkResult.Exception(e)
            }
        }
    }

    suspend fun uploadAppLog(
        file: File,
        phoneInfo: String,
        appVersion: String,
        platform: String,
        osVersion: String,
        remark: String,
    ): NetworkResult<AppLogUploadDto> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.uploadAppLog(
                    file = MultipartBody.Part.createFormData(
                        "file",
                        file.name,
                        file.asRequestBody("application/zip".toMediaType()),
                    ),
                    phoneInfo = formField("phoneInfo", phoneInfo),
                    appVersion = formField("appVersion", appVersion),
                    platform = formField("platform", platform),
                    osVersion = formField("osVersion", osVersion),
                    remark = formField("remark", remark),
                )
                if (response.code == 0) {
                    NetworkResult.Success(response.data ?: AppLogUploadDto())
                } else {
                    NetworkResult.Error(response.code, response.message)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                MjLog.tag("Net").e("upload log failed", e)
                NetworkResult.Exception(e)
            }
        }
    }

    suspend fun downloadFile(
        url: String,
        destination: File,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ): NetworkResult<File> {
        return withContext(Dispatchers.IO) {
            try {
                runInterruptible {
                    NetworkClient.downloadTo(url, destination, onProgress)
                }
                NetworkResult.Success(destination)
            } catch (e: CancellationException) {
                throw e
            } catch (e: InterruptedException) {
                throw CancellationException("download cancelled", e)
            } catch (e: InterruptedIOException) {
                throw CancellationException("download cancelled", e)
            } catch (e: Exception) {
                MjLog.tag("Net").e("download failed", e)
                NetworkResult.Exception(e)
            }
        }
    }
}

private fun formField(name: String, value: String): MultipartBody.Part {
    val body = value.toRequestBody("text/plain; charset=utf-8".toMediaType())
    return MultipartBody.Part.createFormData(name, null, body)
}

private suspend fun <T> requestData(
    call: suspend () -> com.majia.mjmattress.network.model.BaseResponse<T>,
): NetworkResult<T> = withContext(Dispatchers.IO) {
    try {
        val response = call()
        val data = response.data
        if (response.code == 0 && data != null) NetworkResult.Success(data)
        else NetworkResult.Error(response.code, response.message)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        MjLog.tag("Net").e("request failed", e)
        NetworkResult.Exception(e)
    }
}

private suspend fun requestUnit(
    call: suspend () -> com.majia.mjmattress.network.model.BaseResponse<*>,
): NetworkResult<Unit> = withContext(Dispatchers.IO) {
    try {
        val response = call()
        if (response.code == 0) NetworkResult.Success(Unit)
        else NetworkResult.Error(response.code, response.message)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        MjLog.tag("Net").e("request failed", e)
        NetworkResult.Exception(e)
    }
}

internal fun unbindOutcome(code: Int, message: String?): NetworkResult<Unit> {
    if (code == 0) return NetworkResult.Success(Unit)
    return NetworkResult.Error(code, message?.trim().orEmpty())
}
