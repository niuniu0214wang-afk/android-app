package com.majia.mjmattress.ui.screen

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.majia.mjmattress.app.UserManager
import com.majia.mjmattress.network.NetRepository
import com.majia.mjmattress.network.model.NetworkResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class EditProfileViewModel @Inject constructor(
    private val repository: NetRepository,
) : ViewModel() {

    var saving by mutableStateOf(false)
        private set
    var saved by mutableStateOf<Boolean?>(null)
        private set

    fun takeSaved(): Boolean? {
        val value = saved
        saved = null
        return value
    }

    fun save(nickname: String, height: Int, weight: Int, age: Int, gender: Int, sleepStyle: Int) {
        if (saving) return
        saving = true
        UserManager.updateProfile {
            it.copy(
                nickname = nickname,
                height = height,
                weight = weight,
                age = age,
                gender = gender,
                sleepStyle = sleepStyle,
            )
        }
        viewModelScope.launch {
            val result = repository.editUserInfo(UserManager.editRequest())
            saving = false
            saved = result is NetworkResult.Success
        }
    }
}
