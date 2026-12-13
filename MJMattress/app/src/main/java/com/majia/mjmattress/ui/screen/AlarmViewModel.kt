package com.majia.mjmattress.ui.screen

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.majia.mjmattress.app.DeviceManager
import com.majia.mjmattress.network.NetRepository
import com.majia.mjmattress.network.model.NetworkResult
import com.majia.mjmattress.network.model.SaveAlarmRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

data class AlarmUiState(
    val loading: Boolean = true,
    val saving: Boolean = false,
    val enabled: Boolean = false,
    val hour: Int = 7,
    val minute: Int = 30,
    val days: Set<Int> = emptySet(),
    val error: String? = null,
    val saved: Boolean = false,
)

@HiltViewModel
class AlarmViewModel @Inject constructor(private val repository: NetRepository) : ViewModel() {
    var state by mutableStateOf(AlarmUiState())
        private set
    private var side = 1

    fun load(bedSide: Int) {
        side = bedSide
        val subDeviceId = DeviceManager.getInstance().deviceInfo?.subDeviceId
        if (subDeviceId.isNullOrBlank()) {
            state = state.copy(loading = false, error = "No device selected")
            return
        }
        viewModelScope.launch {
            state = state.copy(loading = true, error = null)
            state = when (val result = repository.getAlarm(subDeviceId, side)) {
                is NetworkResult.Success -> result.data?.let {
                    AlarmUiState(false, enabled = it.enabled, hour = it.hour, minute = it.minute, days = it.daysOfWeek.toSet())
                } ?: AlarmUiState(loading = false)
                is NetworkResult.Error -> state.copy(loading = false, error = result.message)
                is NetworkResult.Exception -> state.copy(loading = false, error = result.e.localizedMessage)
            }
        }
    }

    fun update(enabled: Boolean = state.enabled, hour: Int = state.hour, minute: Int = state.minute, days: Set<Int> = state.days) {
        state = state.copy(enabled = enabled, hour = hour, minute = minute, days = days, saved = false)
    }

    fun save() {
        val subDeviceId = DeviceManager.getInstance().deviceInfo?.subDeviceId ?: return
        viewModelScope.launch {
            state = state.copy(saving = true, error = null, saved = false)
            state = when (val result = repository.saveAlarm(SaveAlarmRequest(state.enabled, side, state.hour, state.minute, state.days.sorted(), subDeviceId))) {
                is NetworkResult.Success -> state.copy(saving = false, saved = true)
                is NetworkResult.Error -> state.copy(saving = false, error = result.message)
                is NetworkResult.Exception -> state.copy(saving = false, error = result.e.localizedMessage)
            }
        }
    }
}
