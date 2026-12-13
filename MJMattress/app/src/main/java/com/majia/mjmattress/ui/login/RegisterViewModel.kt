package com.majia.mjmattress.ui.login

import com.majia.mjmattress.KApplication
import com.majia.mjmattress.R
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.majia.mjmattress.network.NetRepository
import com.majia.mjmattress.network.model.MessageCodePurpose
import com.majia.mjmattress.network.model.NetworkResult
import com.majia.mjmattress.utils.Md5Utils
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@HiltViewModel
class RegisterViewModel @Inject constructor(
    private val authRepository: NetRepository,
) : ViewModel() {
    // UI 响应式状态管理
    var isLoading by mutableStateOf(false)
    // UI 响应式状态管理
    var registerSuccess by mutableStateOf(false)
        private set

    var getCodeTime by mutableStateOf(0)
        private set

    var showTipToastString by mutableStateOf("")
        private set

    fun performGetMessageCode(account: String) {
        if (account.isBlank()) {
            viewModelScope.launch { showTipToastString = KApplication.getInstance().getString(R.string.enter_phone) }
            return
        }
        viewModelScope.launch {
            // 调用模块化的 Repository
            when (val result = authRepository.getRegisterMessageCode(account, MessageCodePurpose.REGISTER)) {
                is NetworkResult.Success -> {
                    startCountDown(60)
                }
                is NetworkResult.Error -> {
                    showTipToastString = result.message
                }
                is NetworkResult.Exception -> {
                    showTipToastString = KApplication.getInstance().getString(R.string.network_error)
                }
            }
        }
    }

    fun performRegisterAccount(account: String,pwd:String,pwd2:String ,code:String) {
        if (account.isBlank()) {
            viewModelScope.launch { showTipToastString = KApplication.getInstance().getString(R.string.enter_phone) }
            return
        }
        if (pwd.isBlank()|| pwd2 != pwd) {
            viewModelScope.launch { showTipToastString = KApplication.getInstance().getString(R.string.enter_valid_password) }
            return
        }
        if (code.isBlank()) {
            viewModelScope.launch { showTipToastString = KApplication.getInstance().getString(R.string.enter_code) }
            return
        }
        isLoading =true
        viewModelScope.launch {
            // 调用模块化的 Repository
            when (val result = authRepository.registerAccount(account, pwd,code)) {
                is NetworkResult.Success -> {
                    isLoading =false
                    registerSuccess =true
                }
                is NetworkResult.Error -> {
                    isLoading =false
                    showTipToastString = result.message

                }
                is NetworkResult.Exception -> {
                    isLoading =false
                    showTipToastString = KApplication.getInstance().getString(R.string.network_error)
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

    fun clearTipMessage(){
        showTipToastString =""
    }
}
