package com.majia.mjmattress.network

import com.majia.mjmattress.network.model.AddDeviceDto
import com.majia.mjmattress.network.model.AddDeviceRequest
import com.majia.mjmattress.network.model.AppLogUploadDto
import com.majia.mjmattress.network.model.AppUpdateDto
import com.majia.mjmattress.network.model.BaseResponse
import com.majia.mjmattress.network.model.DeleteAccountRequest
import com.majia.mjmattress.network.model.EditUserInfoRequest
import com.majia.mjmattress.network.model.GetRecentDeviceDto
import com.majia.mjmattress.network.model.LoginCodeRequest
import com.majia.mjmattress.network.model.LoginRequest
import com.majia.mjmattress.network.model.MessageCodeDto
import com.majia.mjmattress.network.model.UserDto
import com.majia.mjmattress.network.model.MessageCodeRequest
import com.majia.mjmattress.network.model.RegisterDto
import com.majia.mjmattress.network.model.RegisterRequest
import com.majia.mjmattress.network.model.ResetPwdDto
import com.majia.mjmattress.network.model.ResetPwdRequest
import com.majia.mjmattress.network.model.SaveBedDeviceSettingPressureDto
import com.majia.mjmattress.network.model.getBedDeviceSettingPressureDto
import com.majia.mjmattress.network.model.AlarmDto
import com.majia.mjmattress.network.model.EditDeviceRequest
import com.majia.mjmattress.network.model.OtaPackageDto
import com.majia.mjmattress.network.model.OtaPackageRequest
import com.majia.mjmattress.network.model.SaveAlarmRequest
import com.majia.mjmattress.network.model.SleepPayload
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Query

interface ApiService {

    @POST("api/user/login")
    suspend fun login(
        @Body request: LoginRequest
    ): BaseResponse<UserDto>

    @POST("api/user/login/code")
    suspend fun loginCode(
        @Body request: LoginCodeRequest
    ): BaseResponse<UserDto>

    @POST("api/user/verification/send")
    suspend fun getRegisterMessageCode(
        @Body request: MessageCodeRequest
    ): BaseResponse<MessageCodeDto>

    @POST("api/user/register")
    suspend fun registerAccount(
        @Body request: RegisterRequest
    ): BaseResponse<RegisterDto>

    @POST("api/user/password/reset")
    suspend fun resetPassword(
        @Body request: ResetPwdRequest
    ): BaseResponse<ResetPwdDto>

    @GET("api/device/recent")
    suspend fun getRecentDevice(): BaseResponse<GetRecentDeviceDto>

    @GET("/api/device/list")
    suspend fun getDeviceList(): BaseResponse<List<GetRecentDeviceDto>>

    @GET("/api/device/sleep/list")
    suspend fun getSleepList(
        @Query("subDeviceId") subDeviceId: String,
        @Query("bedSide") bedSide: Int,
    ): BaseResponse<SleepPayload>

    @GET("/api/device/sleep/weekly")
    suspend fun getSleepWeekly(
        @Query("subDeviceId") subDeviceId: String,
        @Query("bedSide") bedSide: Int,
    ): BaseResponse<SleepPayload>

    @GET("/api/device/alarm")
    suspend fun getAlarms(@Query("subDeviceId") subDeviceId: String): BaseResponse<List<AlarmDto>>

    @POST("/api/device/alarm")
    suspend fun saveAlarm(@Body request: SaveAlarmRequest): BaseResponse<Unit>

    @POST("/api/device/edit")
    suspend fun editDevice(
        @Query("deviceId") deviceId: String,
        @Body request: EditDeviceRequest,
    ): BaseResponse<Unit>

    @POST("/api/ota/newpackage")
    suspend fun getOtaPackages(@Body request: OtaPackageRequest): BaseResponse<List<com.google.gson.JsonObject>>


    @POST("api/device/register")
    suspend fun addDBluetoothDevice(
        @Body request: AddDeviceRequest
    ): BaseResponse<AddDeviceDto>

    @POST("/api/device/unbind")
    suspend fun unbindDevice(
        @Query("deviceId") deviceId: String
    ): BaseResponse<AddDeviceDto>


    @POST("api/device/sub-device/favorite")
    suspend fun saveBedDevicePressureSetting(
        @Query("subDeviceId") deviceId: String,
        @Query("type") type: String,
        @Body request: SaveBedDeviceSettingPressureDto
    ): BaseResponse<Unit>

    @GET("/api/device/sub-device/favorite")
    suspend fun getBedDevicePressureSetting(
        @Query("subDeviceId") deviceId: String,
        @Query("type") type: String // LEFT RIGHT
    ): BaseResponse<getBedDeviceSettingPressureDto>

    @POST("api/user/info/edit")
    suspend fun editUserInfo(
        @Body request: EditUserInfoRequest
    ): BaseResponse<Unit>

    // 预留：注销账号（URL 以服务端实际接口为准）
    @POST("api/user/account/delete")
    suspend fun deleteAccount(
        @Body request: DeleteAccountRequest
    ): BaseResponse<Unit>

    @POST("/api/device/recent/use")
    suspend fun updateRecentUseDevice(
        @Query("deviceId") deviceId: String,
        @Query("subDeviceId") subDeviceId: String,
    ): BaseResponse<Unit>

    @GET("api/app/update")
    suspend fun checkAppUpdate(
        @Query("versionCode") versionCode: Int,
    ): BaseResponse<AppUpdateDto>

    @Multipart
    @POST("api/app/log")
    suspend fun uploadAppLog(
        @Part file: MultipartBody.Part,
        @Part phoneInfo: MultipartBody.Part,
        @Part appVersion: MultipartBody.Part,
        @Part platform: MultipartBody.Part,
        @Part osVersion: MultipartBody.Part,
        @Part remark: MultipartBody.Part,
    ): BaseResponse<AppLogUploadDto>
}
