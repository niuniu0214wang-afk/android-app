package com.majia.mjmattress.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.hilt.navigation.compose.hiltViewModel
import com.majia.mjmattress.ui.BleAccessPrompt
import com.majia.mjmattress.ui.screen.WifiProvisionScreen

@Composable
fun WifiReprovisionRoute(
    onBack: () -> Unit,
    onFinished: () -> Unit,
    viewModel: WifiReprovisionViewModel = hiltViewModel(),
) {
    BleAccessPrompt(onGranted = viewModel::connect)
    LaunchedEffect(Unit) { viewModel.connect() }
    LaunchedEffect(viewModel.completed) {
        if (viewModel.completed) onFinished()
    }
    WifiProvisionScreen(
        notice = viewModel.notice,
        provisioning = viewModel.provisioning,
        onBackClick = onBack,
        onNextClick = { ssid, password, _ -> viewModel.provision(ssid, password) },
    )
}
