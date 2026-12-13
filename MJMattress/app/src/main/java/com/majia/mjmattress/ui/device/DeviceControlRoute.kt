package com.majia.mjmattress.ui.device

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavBackStackEntry
import com.majia.mjmattress.R
import com.majia.mjmattress.app.AppInfo
import com.majia.mjmattress.app.DeviceManager
import com.majia.mjmattress.log.MjLog
import com.majia.mjmattress.session.DeviceLink
import com.majia.mjmattress.session.DeviceSession
import com.majia.mjmattress.session.ScanSighting
import com.majia.mjmattress.session.bleNearby
import com.majia.mjmattress.session.sameMac
import com.majia.mjmattress.session.shouldSeekBle
import com.majia.mjmattress.ui.BleAccessPrompt
import com.majia.mjmattress.session.recoveryPlan
import com.majia.mjmattress.ui.screen.bleScanPermitted
import com.majia.mjmattress.ui.home.MainContainerScreen
import com.majia.mjmattress.ui.home.DummyScreen
import com.majia.mjmattress.ui.home.HomeViewModel
import com.majia.mjmattress.ui.screen.HomeMattressScreen
import com.majia.mjmattress.ui.screen.HomePillowScreen
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "Mattress"
private const val RECOVERY_MS = 2_000L
private const val APPROACH_LISTEN_MS = 10_000L
private const val APPROACH_PAUSE_MS = 30_000L
private const val APPROACH_RETRY_MS = 30_000L

@Composable
fun DeviceControlRoute(
    homeEntry: NavBackStackEntry,
    onBack: () -> Unit,
    onSettings: (Int) -> Unit,
    onConnectionHelp: () -> Unit,
    onLoggedOut: () -> Unit,
    profileContent: @Composable (onLogout: () -> Unit) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(homeEntry),
) {
    // 设置页盖住控制页时这里会退出组合，但路由还在，不能在 onDispose 里断开。
    val controlLifetime = hiltViewModel<DeviceControlViewModel>()
    DisposableEffect(controlLifetime, viewModel) {
        viewModel.attachControlRoute(discardReadings = controlLifetime.openVisit())
        controlLifetime.bindRouteCleared(viewModel::detachControlRoute)
        onDispose { }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val model = DeviceManager.getInstance().deviceInfo?.model.orEmpty()
    BleAccessPrompt(onGranted = {
        val current = DeviceManager.getInstance().deviceInfo?.model.orEmpty()
        if (current.isEmpty()) return@BleAccessPrompt
        val ble = DeviceSession.channels.value.ble
        if (ble is DeviceLink.Up || ble is DeviceLink.Connecting) return@BleAccessPrompt
        viewModel.reconnectCurrentBle()
    })
    val pleaseConnect = stringResource(R.string.please_connect_device)
    val kind = AppInfo.controlKind(model)
    LaunchedEffect(model) {
        DeviceManager.getInstance().markControlEntered(model)
    }

    LaunchedEffect(viewModel.sessionEnded) {
        if (viewModel.sessionEnded) onLoggedOut()
    }
    LaunchedEffect(viewModel.isDeviceBound) {
        if (!viewModel.isDeviceBound) onBack()
    }
    LaunchedEffect(lifecycleOwner, viewModel, context) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.setScreenResumed(true)
            try {
                coroutineScope {
                    launch { watchForNearbyBle(context, viewModel) }
                    var blePending: Job? = null
                    var mqttPending: Job? = null
                    var bleArmed = false
                    var mqttArmed = false
                    DeviceSession.channels.collect { board ->
                        viewModel.onBoard(board)
                        val plan = recoveryPlan(board, DeviceSession.radioOn.value)
                        if (!plan.ble) {
                            blePending?.cancel()
                            blePending = null
                            bleArmed = false
                        } else if (!bleArmed) {
                            bleArmed = true
                            blePending?.cancel()
                            blePending = launch {
                                delay(RECOVERY_MS)
                                if (!recoveryPlan(DeviceSession.channels.value, DeviceSession.radioOn.value).ble) return@launch
                                MjLog.tag(TAG).i("recover ble")
                                viewModel.reconnectCurrentBle()
                            }
                        }
                        if (!plan.mqtt) {
                            mqttPending?.cancel()
                            mqttPending = null
                            mqttArmed = false
                        } else if (!mqttArmed) {
                            mqttArmed = true
                            mqttPending?.cancel()
                            mqttPending = launch {
                                delay(RECOVERY_MS)
                                if (!recoveryPlan(DeviceSession.channels.value, DeviceSession.radioOn.value).mqtt) return@launch
                                MjLog.tag(TAG).i("recover mqtt")
                                DeviceSession.reconnectMqtt()
                            }
                        }
                    }
                }
            } finally {
                viewModel.setScreenResumed(false)
            }
        }
    }

    MainContainerScreen(
        controlKind = kind.orEmpty(),
        selectedBedSide = viewModel.selectedBedSide,
        onBedSideChange = viewModel::adjustBedSide,
        profileContent = {
            profileContent {
                viewModel.logout()
                onLoggedOut()
            }
        },
        controlContent = {
            when (kind) {
                "basic", "pro" -> HomeMattressScreen(
                    viewType = kind,
                    isAutoMode = viewModel.isAutoMode,
                    titleSettingClick = { onSettings(viewModel.selectedBedSide) },
                    selectedBedSide = viewModel.selectedBedSide,
                    bedPressureData = viewModel.bedDevicePressureData,
                    bedAutoAdjustPressureData = viewModel.bedAutoAdjustPressureData,
                    pinAndHuxi = viewModel.pinAndHuxi,
                    adjustBedPressure = viewModel::adjustBedPressure,
                    applyBedPressurePlan = viewModel::applyBedPressurePlan,
                    adjustBedAllPressure = viewModel::adjustBedAllPressure,
                    adjustWorkModel = viewModel::adjustWorkModel,
                    autoAdjustTipText = viewModel.autoAdjustTipText,
                    cancelOtherWorkModel = viewModel::cancelOtherWorkModel,
                    adjustBedSide = viewModel::adjustBedSide,
                    onBack = onBack,
                    showConnectingBanner = viewModel.showConnectingBanner,
                    showDisconnectedBanner = viewModel.showBleDisconnectedBanner,
                    onConnectionHelp = onConnectionHelp,
                    channelStatus = viewModel.channelStatus,
                )
                "pillow" -> HomePillowScreen(
                    state = viewModel.pillow,
                    selectMode = viewModel::selectPillowMode,
                    setFeature = viewModel::setPillowFeature,
                    dismissMemoryNotice = viewModel::dismissMemoryNotice,
                    setMemory = viewModel::setPillowMemory,
                    setTraction = viewModel::setPillowTraction,
                    adjustPillowPressure = viewModel::adjustPillowPressure,
                    onSettings = { onSettings(1) },
                    onReconnectBluetooth = viewModel::reconnectCurrentBle,
                    onBack = onBack,
                    showConnectingBanner = viewModel.showConnectingBanner,
                    showDisconnectedBanner = viewModel.showBleDisconnectedBanner,
                    onConnectionHelp = onConnectionHelp,
                    channelStatus = viewModel.channelStatus,
                )
                else -> DummyScreen(pleaseConnect)
            }
        },
    )

    if (viewModel.showAdjustingDialog) {
        AdjustingDeviceDialog(onDismiss = viewModel::dismissAdjusting, timeoutMs = if (viewModel.pillow.learningPosture != null) 35_000L else 50_000L)
    }
}

/**
 * 和设备列表一样：平衡扫描 10 秒，停 30 秒。
 * 扫到这台设备且信号好于最弱档就去连，连上后信号仍好于进入线就立刻把发令切到蓝牙。
 * 离开控制页或退到后台时这段扫描会停。
 */
private suspend fun watchForNearbyBle(context: Context, viewModel: HomeViewModel) {
    var ownsScan = false
    var generation = 0
    var phase = ""
    fun mark(next: String) {
        if (phase == next) return
        phase = next
        MjLog.tag(TAG).i("approach $next")
    }
    try {
        while (true) {
            val radio = DeviceSession.radioOn.value
            val board = DeviceSession.channels.value
            if (!bleScanPermitted(context) || !shouldSeekBle(board, radio)) {
                if (ownsScan) DeviceSession.stopScan(generation)
                ownsScan = false
                mark("wait radio=$radio permit=${bleScanPermitted(context)} ble=${board.ble}")
                delay(1_000)
                continue
            }
            val mac = DeviceManager.getInstance().deviceInfo?.mac.orEmpty()
            if (mac.isBlank()) {
                mark("wait no mac")
                delay(1_000)
                continue
            }
            if (!ownsScan) {
                val started = DeviceSession.startScan(listOf(mac), aggressive = false)
                if (!started) {
                    mark("scan skipped ${mac.takeLast(4)}")
                    delay(APPROACH_RETRY_MS)
                    continue
                }
                ownsScan = true
                generation = DeviceSession.scanGeneration()
                mark("scan ${mac.takeLast(4)}")
            }
            val near = awaitNearby(mac)
            if (ownsScan) DeviceSession.stopScan(generation)
            ownsScan = false
            if (!shouldSeekBle(DeviceSession.channels.value, DeviceSession.radioOn.value)) {
                mark("stop ble=${DeviceSession.channels.value.ble}")
                continue
            }
            if (near == null) {
                mark("pause")
                delay(APPROACH_PAUSE_MS)
                continue
            }
            mark("connect rssi=${near.rssi}")
            viewModel.reconnectCurrentBle()
            delay(500)
            if (shouldSeekBle(DeviceSession.channels.value, DeviceSession.radioOn.value)) {
                mark("connect did not start")
                delay(APPROACH_RETRY_MS)
            }
        }
    } finally {
        if (ownsScan) DeviceSession.stopScan(generation)
        MjLog.tag(TAG).i("approach end")
    }
}

private suspend fun awaitNearby(mac: String): ScanSighting? {
    val deadline = System.currentTimeMillis() + APPROACH_LISTEN_MS
    while (System.currentTimeMillis() < deadline) {
        if (!shouldSeekBle(DeviceSession.channels.value, DeviceSession.radioOn.value)) return null
        if (!DeviceSession.isScanning()) return null
        val slice = minOf(1_000L, deadline - System.currentTimeMillis())
        if (slice <= 0) return null
        val sight = withTimeoutOrNull(slice) {
            DeviceSession.scans.first { sameMac(it.address, mac) }
        }
        if (sight != null && bleNearby(sight.rssi)) return sight
    }
    return null
}
