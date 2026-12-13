package com.majia.mjmattress.ui.screen

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.majia.mjmattress.app.DeviceManager
import com.majia.mjmattress.R
import com.majia.mjmattress.network.NetRepository
import com.majia.mjmattress.network.model.BedPressurePlan
import com.majia.mjmattress.network.model.NetworkResult
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class HomeMattressViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val repository: NetRepository,
) : ViewModel() {
    data class FavoriteState(
        val plans: List<BedPressurePlan> = emptyList(),
        val working: Boolean = false,
        val saved: Boolean = false,
        val error: String? = null,
    )

    var favorites by mutableStateOf(FavoriteState())
        private set
    private var currentKey = ""

    fun load(side: Int) {
        val deviceId = DeviceManager.getInstance().deviceInfo?.subDeviceId ?: return
        val key = "$deviceId:$side"
        if (key == currentKey) return
        currentKey = key
        favorites = FavoriteState(working = true)
        viewModelScope.launch {
            val result = repository.getBedDevicePressureSetting(deviceId, side.type())
            if (currentKey != key) return@launch
            favorites = when (result) {
                is NetworkResult.Success -> FavoriteState(plans = result.data)
                is NetworkResult.Error -> FavoriteState(error = result.message)
                is NetworkResult.Exception -> FavoriteState(error = result.e.localizedMessage)
            }
        }
    }

    fun save(side: Int, readings: List<Float>, viewType: String, name: String) {
        if (favorites.working || favorites.plans.size >= MAX_REMEMBERED_PLANS || name.isBlank()) return
        val next = plansAfterRemember(favorites.plans, readings, viewType, name)
        persist(side, next)
    }

    /** Reload the chosen group from cloud before handing its targets to BLE control. */
    fun apply(side: Int, index: Int, onLoaded: (List<Int>) -> Unit) {
        if (favorites.working || index !in favorites.plans.indices) return
        val deviceId = DeviceManager.getInstance().deviceInfo?.subDeviceId ?: return
        val key = "$deviceId:$side"
        if (currentKey != key) return
        favorites = favorites.copy(working = true, saved = false, error = null)
        viewModelScope.launch {
            val result = repository.getBedDevicePressureSetting(deviceId, side.type())
            if (currentKey != key || DeviceManager.getInstance().deviceInfo?.subDeviceId != deviceId) return@launch
            when (result) {
                is NetworkResult.Success -> {
                    favorites = FavoriteState(plans = result.data)
                    val plan = result.data.getOrNull(index)
                    if (plan == null) {
                        favorites = favorites.copy(error = appContext.getString(R.string.pressure_plan_missing))
                    } else {
                        onLoaded(plan.plan)
                    }
                }
                is NetworkResult.Error -> favorites = favorites.copy(working = false, error = result.message)
                is NetworkResult.Exception -> favorites = favorites.copy(working = false, error = result.e.localizedMessage)
            }
        }
    }

    fun delete(side: Int, index: Int) {
        if (favorites.working || index !in favorites.plans.indices) return
        persist(side, favorites.plans.filterIndexed { i, _ -> i != index })
    }

    private fun persist(side: Int, next: List<BedPressurePlan>) {
        val deviceId = DeviceManager.getInstance().deviceInfo?.subDeviceId ?: return
        val key = "$deviceId:$side"
        currentKey = key
        favorites = favorites.copy(working = true, saved = false, error = null)
        viewModelScope.launch {
            val result = repository.saveBedDevicePressureSetting(deviceId, side.type(), next)
            if (currentKey != key) return@launch
            favorites = when (result) {
                is NetworkResult.Success -> FavoriteState(plans = next, saved = true)
                is NetworkResult.Error -> favorites.copy(working = false, error = result.message)
                is NetworkResult.Exception -> favorites.copy(working = false, error = result.e.localizedMessage)
            }
        }
    }

    private fun Int.type() = if (this == 1) "LEFT" else "RIGHT"
}
