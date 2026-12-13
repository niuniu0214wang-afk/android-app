package com.majia.mjmattress.ui.login

import com.majia.mjmattress.R
import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.majia.mjmattress.KApplication
import com.majia.mjmattress.app.UserManager
import com.majia.mjmattress.app.AppSetting
import com.majia.mjmattress.app.DeviceManager
import com.majia.mjmattress.network.NetRepository
import com.majia.mjmattress.network.model.MessageCodePurpose
import com.majia.mjmattress.network.model.NetworkResult
import com.majia.mjmattress.network.model.UserDto
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: NetRepository,
) : ViewModel() {

    // UI 响应式状态管理
    var isLoading by mutableStateOf(false)
        private set

    var getCodeTime by mutableStateOf(0)
        private set

    // 🌟 核心改动：定义一个单次事件管道（Channel）
    sealed class LoginUiEvent {
        data class ShowToast(val message: String) : LoginUiEvent()
        object NavigateToHome : LoginUiEvent()
    }

    private val _uiEventChannel = Channel<LoginUiEvent>()
    val uiEventFlow = _uiEventChannel.receiveAsFlow() // 暴露给 UI 层的流

    fun performLogin(user: String, pass: String) {
        if (user.isBlank() || pass.isBlank()) {
            viewModelScope.launch { _uiEventChannel.send(LoginUiEvent.ShowToast(KApplication.getInstance().getString(R.string.account_or_password_empty))) }
            return
        }
        viewModelScope.launch {
            isLoading = true
            // 调用模块化的 Repository
            when (val result = authRepository.login(user, pass)) {
                is NetworkResult.Success -> {
                    splitData(result, user)

                }
                is NetworkResult.Error -> {
                    isLoading = false
                    // 🌟 即使连续两次错误信息完全一样，Channel 也会精准送达
                    _uiEventChannel.send(LoginUiEvent.ShowToast(result.message))
                }
                is NetworkResult.Exception -> {
                    isLoading = false
                    _uiEventChannel.send(LoginUiEvent.ShowToast(KApplication.getInstance().getString(R.string.network_error)))
                }
            }
        }
    }

    fun performLoginCode(user: String, code: String) {
        if (user.isBlank() || code.isBlank()) {
            viewModelScope.launch { _uiEventChannel.send(LoginUiEvent.ShowToast(KApplication.getInstance().getString(R.string.account_or_code_empty))) }
            return
        }
        viewModelScope.launch {
            isLoading = true
            // 调用模块化的 Repository
            when (val result = authRepository.loginCode(user, code)) {
                is NetworkResult.Success -> {
                    splitData(result, user)
                }
                is NetworkResult.Error -> {
                    isLoading = false
                    // 🌟 即使连续两次错误信息完全一样，Channel 也会精准送达
                    _uiEventChannel.send(LoginUiEvent.ShowToast(result.message))
                }
                is NetworkResult.Exception -> {
                    isLoading = false
                    _uiEventChannel.send(LoginUiEvent.ShowToast(KApplication.getInstance().getString(R.string.network_error)))
                }
            }
        }
    }

    private suspend fun splitData(
        result: NetworkResult.Success<UserDto>,
        user: String,
    ) {
        UserManager.saveLogin(result.data)
        UserManager.loadDevices()

        val sp = KApplication.getInstance()
            .getSharedPreferences(AppSetting.AppPrefsName, Context.MODE_PRIVATE)
        sp.edit() {
            putString(AppSetting.loginAccount, user)
            remove(AppSetting.loginPwd)
        }
        cleanOldData()
        isLoading = false
        _uiEventChannel.send(LoginUiEvent.NavigateToHome)
    }

    private fun cleanOldData(){
        val sp = KApplication.getInstance()
            .getSharedPreferences(AppSetting.AppPrefsName, Context.MODE_PRIVATE)
        sp.edit() { putBoolean(AppSetting.isDeviceBound, false) }

        val spBed = KApplication.getInstance().getSharedPreferences(
            AppSetting.AppBluetoothDevicePrefs,
            Context.MODE_PRIVATE
        )
        spBed.edit() {
            putString(
                AppSetting.AppPrefsBluetoothName,
                ""
            )
        }
        spBed.edit() {
            putString(
                AppSetting.AppPrefsBluetoothMac,
                ""
            )
        }
        DeviceManager.getInstance().clear()
    }

    fun performGetMessageCode(account: String) {
        if (account.isBlank()) {
            viewModelScope.launch { _uiEventChannel.send(LoginUiEvent.ShowToast(KApplication.getInstance().getString(R.string.enter_phone))) }
            return
        }
        viewModelScope.launch {
            // 调用模块化的 Repository
            when (val result = authRepository.getRegisterMessageCode(account, MessageCodePurpose.LOGIN)) {
                is NetworkResult.Success -> {
                    startCountDown(60)
                }
                is NetworkResult.Error -> {
                    viewModelScope.launch { _uiEventChannel.send(LoginUiEvent.ShowToast(result.message)) }
                }
                is NetworkResult.Exception -> {
                    viewModelScope.launch { _uiEventChannel.send(LoginUiEvent.ShowToast(KApplication.getInstance().getString(R.string.network_error))) }
                }
            }
        }
    }


                                                              
    private fun startCountDown(totalTime: Int) {
        viewModelScope.launch {
            getCodeTime = totalTime
            while (getCodeTime > 0) {
                delay(1000) // 延迟1秒
                getCodeTime--
            }
        }
    }

}
