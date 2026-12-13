package com.majia.mjmattress.app

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateListOf
import androidx.core.content.edit
import com.majia.mjmattress.network.NetRepository
import com.majia.mjmattress.network.model.EditUserInfoRequest
import com.majia.mjmattress.network.model.GetRecentDeviceDto
import com.majia.mjmattress.network.model.NetworkResult
import com.majia.mjmattress.network.model.UserDto
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class UserProfile(
    val userId: String = "",
    val token: String = "",
    val account: String = "",
    val nickname: String = "",
    val avatar: String = "",
    val height: Int = 0,
    val weight: Int = 0,
    val age: Int = 0,
    val gender: Int = 0,
    val sleepStyle: Int = 0,
    val neckCircumference: Int = 0,
    val shoulderWidth: Int = 0,
    val backWidth: Int = 0,
    val mattressFirmness: Int = 0,
    val sideSleepHeight: Int = 0,
    val backSleepHeight: Int = 0
) {
    val isLoggedIn: Boolean get() = token.isNotEmpty()
    val displayName: String get() = nickname.ifEmpty { account }
}

internal fun List<GetRecentDeviceDto>.withoutDevice(deviceId: String): List<GetRecentDeviceDto> =
    filterNot { DeviceIds.matches(it.deviceId, deviceId) }

object UserManager {

    private const val KEY_NICKNAME = "user_nickname"
    private const val KEY_AVATAR = "user_avatar"
    private const val KEY_HEIGHT = "user_height"
    private const val KEY_WEIGHT = "user_weight"
    private const val KEY_AGE = "user_age"
    private const val KEY_GENDER = "user_gender"
    private const val KEY_SLEEP_STYLE = "user_sleep_style"
    private const val KEY_NECK = "user_neck"
    private const val KEY_SHOULDER_WIDTH = "user_shoulder_width"
    private const val KEY_BACK_WIDTH = "user_back_width"
    private const val KEY_MATTRESS_FIRMNESS = "user_mattress_firmness"
    private const val KEY_SIDE_SLEEP_HEIGHT = "user_side_sleep_height"
    private const val KEY_BACK_SLEEP_HEIGHT = "user_back_sleep_height"

    private val _profile = MutableStateFlow(UserProfile())
    val profile: StateFlow<UserProfile> = _profile.asStateFlow()

    private val _listDevices = MutableStateFlow<List<GetRecentDeviceDto>>(emptyList())
    val listDevices: StateFlow<List<GetRecentDeviceDto>> = _listDevices.asStateFlow()

    private val _unauthorized = MutableStateFlow(false)
    val unauthorized: StateFlow<Boolean> = _unauthorized.asStateFlow()

    private lateinit var repository: NetRepository

    private val deviceListLoadGeneration = AtomicInteger(0)

    /**
     * 拉取用户设备列表。后发起的请求返回时，忽略更早的请求结果。
     * @return 这次请求仍是最新一次且失败时返回 false。
     */
    suspend fun loadDevices(): Boolean {
        val generation = deviceListLoadGeneration.incrementAndGet()
        val result = repository.getDeviceList()
        if (generation != deviceListLoadGeneration.get()) return true
        return when (result) {
            is NetworkResult.Success -> {
                _listDevices.value = result.data
                true
            }
            is NetworkResult.Error -> false
            is NetworkResult.Exception -> false
        }
    }


    fun removeDevice(deviceId: String) {
        _listDevices.value = _listDevices.value.withoutDevice(deviceId)
    }



    val current: UserProfile get() = _profile.value
    val isLoggedIn: Boolean get() = current.isLoggedIn

    private var prefs: SharedPreferences? = null

    fun init(context: Context, repository: NetRepository) {
        this.repository = repository
        val sp = context.applicationContext
            .getSharedPreferences(AppSetting.AppPrefsName, Context.MODE_PRIVATE)
        prefs = sp
        sp.edit { remove(AppSetting.loginPwd) }
        _profile.value = UserProfile(
            userId = sp.getString(AppSetting.loginUserId, "") ?: "",
            token = sp.getString(AppSetting.loginUserToken, "") ?: "",
            account = sp.getString(AppSetting.loginAccount, "") ?: "",
            nickname = sp.getString(KEY_NICKNAME, "") ?: "",
            avatar = sp.getString(KEY_AVATAR, "") ?: "",
            height = sp.getInt(KEY_HEIGHT, 0),
            weight = sp.getInt(KEY_WEIGHT, 0),
            age = sp.getInt(KEY_AGE, 0),
            gender = sp.getInt(KEY_GENDER, 0),
            sleepStyle = sp.getInt(KEY_SLEEP_STYLE, 0),
            neckCircumference = sp.getInt(KEY_NECK, 0),
            shoulderWidth = sp.getInt(KEY_SHOULDER_WIDTH, 0),
            backWidth = sp.getInt(KEY_BACK_WIDTH, 0),
            mattressFirmness = sp.getInt(KEY_MATTRESS_FIRMNESS, 0),
            sideSleepHeight = sp.getInt(KEY_SIDE_SLEEP_HEIGHT, 0),
            backSleepHeight = sp.getInt(KEY_BACK_SLEEP_HEIGHT, 0)
        )
    }

    fun saveLogin(user: UserDto) {
        _unauthorized.value = false
        prefs?.edit {
            putString(AppSetting.loginUserId, user.userId?.toString() ?: "")
            putString(AppSetting.loginUserToken, user.token ?: "")
        }
        _profile.value = current.copy(
            userId = user.userId?.toString() ?: "",
            token = user.token ?: "",
            nickname = user.nickname ?: current.nickname,
            avatar = user.avatar ?: current.avatar,
            gender = user.gender ?: current.gender,
            age = user.age ?: current.age,
            height = user.height ?: current.height,
            weight = user.weight ?: current.weight,
            sleepStyle = user.sleepPreference ?: current.sleepStyle,
            neckCircumference = user.neckCircumference ?: current.neckCircumference,
            shoulderWidth = user.shoulderWidth ?: current.shoulderWidth,
            backWidth = user.backWidth ?: current.backWidth,
            mattressFirmness = user.mattressFirmness ?: current.mattressFirmness,
            sideSleepHeight = user.sideSleepHeight ?: current.sideSleepHeight,
            backSleepHeight = user.backSleepHeight ?: current.backSleepHeight
        )
    }

    fun updateProfile(transform: (UserProfile) -> UserProfile) {
        val p = transform(current)
        prefs?.edit {
            putString(KEY_NICKNAME, p.nickname)
            putString(KEY_AVATAR, p.avatar)
            putInt(KEY_HEIGHT, p.height)
            putInt(KEY_WEIGHT, p.weight)
            putInt(KEY_AGE, p.age)
            putInt(KEY_GENDER, p.gender)
            putInt(KEY_SLEEP_STYLE, p.sleepStyle)
            putInt(KEY_NECK, p.neckCircumference)
            putInt(KEY_SHOULDER_WIDTH, p.shoulderWidth)
            putInt(KEY_BACK_WIDTH, p.backWidth)
            putInt(KEY_MATTRESS_FIRMNESS, p.mattressFirmness)
            putInt(KEY_SIDE_SLEEP_HEIGHT, p.sideSleepHeight)
            putInt(KEY_BACK_SLEEP_HEIGHT, p.backSleepHeight)
        }
        _profile.value = p
    }

    fun editRequest(p: UserProfile = current): EditUserInfoRequest = EditUserInfoRequest(
        nickname = p.nickname,
        avatar = p.avatar,
        gender = p.gender,
        age = p.age,
        height = p.height,
        weight = p.weight,
        sleepPreference = p.sleepStyle,
        neckCircumference = p.neckCircumference,
        shoulderWidth = p.shoulderWidth,
        backWidth = p.backWidth,
        mattressFirmness = p.mattressFirmness,
        sideSleepHeight = p.sideSleepHeight,
        backSleepHeight = p.backSleepHeight
    )

    fun logout() {
        prefs?.edit {
            putString(AppSetting.loginUserId, "")
            putString(AppSetting.loginUserToken, "")
        }
        _profile.value = current.copy(userId = "", token = "")
        _listDevices.value = emptyList()
    }

    /** 受保护接口返回 HTTP 401 时清登录态。登录、注册接口不会走到这里。 */
    fun onUnauthorized() {
        if (!isLoggedIn) return
        logout()
        _unauthorized.value = true
    }
}
