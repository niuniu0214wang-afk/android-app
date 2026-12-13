package com.majia.mjmattress.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.JsonParser
import com.majia.mjmattress.app.AppInfo
import com.majia.mjmattress.app.DeviceManager
import com.majia.mjmattress.session.DeviceSession
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

data class OtaUiState(
    val ready: Boolean = false,
    val upgrading: Boolean = false,
    val complete: Boolean = false,
    val message: String = "",
)

@HiltViewModel
class DeviceOtaViewModel @Inject constructor(private val session: DeviceSession) : ViewModel() {
    var state by mutableStateOf(OtaUiState())
        private set
    private var packageJson = ""
    private var started = false

    fun start(json: String) {
        if (started) return
        started = true
        packageJson = json
        val device = DeviceManager.getInstance().deviceInfo
        if (device == null) {
            state = OtaUiState(message = "No device selected")
            return
        }
        if (!AppInfo.usesWifi(device.model)) {
            state = OtaUiState(message = "Bluetooth firmware transfer is not supported yet")
            return
        }
        if (json.isBlank()) {
            state = OtaUiState(message = "No firmware package selected")
            return
        }
        session.connectMqtt(device.mac)
        state = OtaUiState(ready = true, message = "New firmware is ready")
        viewModelScope.launch {
            session.otaMessages.collect { payload -> applyStatus(payload.toString(Charsets.UTF_8)) }
        }
    }

    fun upgrade() {
        if (!state.ready || state.upgrading) return
        viewModelScope.launch {
            state = state.copy(upgrading = true, message = "Starting firmware upgrade…")
            session.sendOta(packageJson.toByteArray()).fold(
                onSuccess = { state = state.copy(message = "Firmware upgrade in progress…") },
                onFailure = { state = state.copy(upgrading = false, message = it.localizedMessage ?: "Upgrade command failed") },
            )
        }
    }

    private fun applyStatus(json: String) {
        val objectValue = runCatching { JsonParser().parse(json).asJsonObject }.getOrNull() ?: return
        val status = runCatching { objectValue.get("status").asInt }.getOrNull() ?: return
        val step = runCatching { objectValue.get("step").asInt }.getOrDefault(0)
        state = when {
            status == 0 && step == 5 -> OtaUiState(complete = true, message = "Firmware upgrade complete")
            status == 0 -> state.copy(upgrading = true, message = "Firmware upgrade in progress… (step $step/5)")
            else -> OtaUiState(ready = true, message = OTA_ERRORS.getOrNull(status - 1) ?: "Firmware upgrade failed ($status)")
        }
    }

    companion object {
        private val OTA_ERRORS = listOf(
            "Firmware size mismatch",
            "Invalid upgrade target",
            "Invalid image type",
            "Firmware verification failed",
            "Firmware update failed",
        )
    }
}

@Composable
fun DeviceOtaScreen(
    packageJson: String,
    onBack: () -> Unit,
    viewModel: DeviceOtaViewModel = androidx.hilt.navigation.compose.hiltViewModel(),
) {
    LaunchedEffect(packageJson) { viewModel.start(packageJson) }
    val state = viewModel.state
    Column(
        modifier = Modifier.fillMaxSize().background(Color.Black).padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        androidx.compose.foundation.layout.Row(
            Modifier.fillMaxWidth().height(64.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = if (state.upgrading) Color(0xFF636366) else Color.White,
                modifier = Modifier.clickable(enabled = !state.upgrading, onClick = onBack),
            )
            Text("Firmware upgrade", color = Color.White, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Spacer(Modifier.padding(12.dp))
        }
        Spacer(Modifier.height(44.dp))
        Box(
            Modifier.padding(12.dp).background(Color(0xFF111111), CircleShape)
                .border(1.dp, Color(0xFF27272A), CircleShape).padding(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            when {
                state.complete -> Icon(Icons.Default.Check, null, tint = Color(0xFF34C759))
                state.ready && state.message.contains("failed", true) -> Icon(Icons.Default.Close, null, tint = Color(0xFFFF453A))
                else -> CircularProgressIndicator(color = Color.White)
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(state.message, color = if (state.complete) Color(0xFF34C759) else Color.White)
        Spacer(Modifier.height(8.dp))
        Text(
            if (state.upgrading) "Keep the device powered and the network stable. The upgrade takes about five minutes."
            else "The device and app may be temporarily unavailable during the upgrade.",
            color = Color(0xB3FFFFFF),
            modifier = Modifier.padding(horizontal = 12.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(55.dp))
        if (state.ready && !state.complete) {
            Button(
                onClick = viewModel::upgrade,
                enabled = !state.upgrading,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text(if (state.upgrading) "Upgrading…" else "Upgrade")
            }
        }
    }
}
