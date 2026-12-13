package com.majia.mjmattress.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.majia.mjmattress.ui.screen.DeviceDetailsScreen
import com.majia.mjmattress.ui.screen.DeviceDetailsViewModel

@Composable
fun DeviceSettingsRoute(
    side: Int,
    onBack: () -> Unit,
    onAlarm: (Int) -> Unit,
    onOta: (String) -> Unit,
    onWifiProvision: () -> Unit,
    viewModel: DeviceDetailsViewModel = hiltViewModel(),
) {
    LaunchedEffect(side) { viewModel.start(side) }
    Scaffold { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            DeviceDetailsScreen(
                side = side,
                workLevel = viewModel.workLevel,
                onBackClick = onBack,
                onIntensity = viewModel::setIntensity,
                onAlarmClick = { onAlarm(side) },
                onOtaClick = onOta,
                onWifiProvisionClick = onWifiProvision,
                viewModel = viewModel,
            )
        }
    }
}
