package com.majia.mjmattress.ui.screen

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.majia.mjmattress.session.DeviceSession
import com.mattress.device.protocol.MattressCommands
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

data class AutoSettingsState(
    val mode: MattressMode = MattressMode.STANDARD,
    val dndEnabled: Boolean = false,
    val startMinutes: Int = 22 * 60,
    val endMinutes: Int = 6 * 60,
)

@HiltViewModel
class AutoModeSettingsViewModel @Inject constructor(
    @ApplicationContext context: Context,
    private val session: DeviceSession,
) : ViewModel() {
    private val prefs = context.getSharedPreferences("device_settings", Context.MODE_PRIVATE)
    var state by mutableStateOf(AutoSettingsState())
        private set
    private var side = 1

    fun load(bedSide: Int) {
        side = bedSide
        state = AutoSettingsState(
            mode = MattressMode.entries.getOrElse(prefs.getInt("auto_mode_$side", 1)) { MattressMode.STANDARD },
            dndEnabled = prefs.getBoolean("dnd_enabled_$side", false),
            startMinutes = prefs.getInt("dnd_start_$side", 22 * 60),
            endMinutes = prefs.getInt("dnd_end_$side", 6 * 60),
        )
        session.sendCmd(MattressCommands.queryAutoIntensity(side))
    }

    fun setMode(mode: MattressMode) {
        state = state.copy(mode = mode)
        prefs.edit().putInt("auto_mode_$side", mode.ordinal).apply()
        session.sendCmd(MattressCommands.setAutoIntensity(side, mode.ordinal + 1))
    }

    fun setDnd(enabled: Boolean) {
        state = state.copy(dndEnabled = enabled)
        prefs.edit().putBoolean("dnd_enabled_$side", enabled).apply()
    }

    fun setTime(start: Boolean, hour: Int, minute: Int) {
        val value = hour * 60 + minute
        state = if (start) state.copy(startMinutes = value) else state.copy(endMinutes = value)
        prefs.edit().putInt(if (start) "dnd_start_$side" else "dnd_end_$side", value).apply()
    }
}
