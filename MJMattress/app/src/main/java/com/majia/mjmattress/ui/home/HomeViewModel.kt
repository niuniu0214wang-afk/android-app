package com.majia.mjmattress.ui.home

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.majia.mjmattress.BuildConfig
import com.majia.mjmattress.KApplication
import com.majia.mjmattress.R
import com.majia.mjmattress.app.AppDeviceInfo
import com.majia.mjmattress.app.AppInfo
import com.majia.mjmattress.app.AppSetting
import com.majia.mjmattress.app.DeviceIds
import com.majia.mjmattress.app.DeviceManager
import com.majia.mjmattress.app.UserManager
import com.majia.mjmattress.bluetooth.BleRssiDeviceSP
import com.majia.mjmattress.log.MjLog
import com.majia.mjmattress.log.looksLikeZip
import com.majia.mjmattress.network.NetRepository
import com.majia.mjmattress.network.NetworkClient
import com.majia.mjmattress.network.model.AddDeviceRequest
import com.majia.mjmattress.network.model.AppUpdateInfo
import com.majia.mjmattress.network.model.toUpdateInfo
import com.majia.mjmattress.ui.screen.restorePendingInstall
import com.majia.mjmattress.ui.screen.savePendingInstall
import com.majia.mjmattress.ui.screen.clearPendingInstall
import com.majia.mjmattress.ui.screen.pressurePlanTargets
import com.majia.mjmattress.network.downloadPercent
import com.majia.mjmattress.network.resolveDownloadUrl
import com.majia.mjmattress.network.shouldPromptUpdate
import com.majia.mjmattress.network.model.GetRecentDeviceDto
import com.majia.mjmattress.network.model.NetworkResult
import com.majia.mjmattress.session.ChannelBoard
import com.majia.mjmattress.session.ChannelMarks
import com.majia.mjmattress.session.ControlPrompt
import com.majia.mjmattress.session.ControlRoute
import com.majia.mjmattress.session.channelMarks
import com.majia.mjmattress.session.controlPrompt
import com.majia.mjmattress.session.keepsDeviceLink
import com.majia.mjmattress.session.shouldReconnect
import com.majia.mjmattress.session.DeviceSession
import com.majia.mjmattress.session.DeviceSignal
import com.majia.mjmattress.session.DeviceSignals
import com.majia.mjmattress.session.isCurrentBind
import com.majia.mjmattress.session.DeviceLink
import com.mattress.device.protocol.DeviceEvent
import com.mattress.device.protocol.MattressCommands
import com.mattress.device.protocol.PillowCommands
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val session: DeviceSession,
    private val repository: NetRepository,
) : ViewModel() {

    var channelStatus by mutableStateOf(ChannelMarks.None)
        private set
    var showConnectingBanner by mutableStateOf(false)
        private set
    var showBleDisconnectedBanner by mutableStateOf(false)
        private set
    var showAdjustingDialog by mutableStateOf(false)
    var isDeviceBound by mutableStateOf(false)
    var autoAdjustTipText by mutableStateOf(appContext.getString(R.string.auto_adjusting))
    var isAutoMode by mutableIntStateOf(1)
    var selectedBedSide by mutableIntStateOf(1)
    var bedDevicePressureData by mutableStateOf(byteArrayOf(0x0F, 0x0F, 0x0F, 0x0F, 0x0F, 0x0F, 0x0F, 0x0F))
    var bedAutoAdjustPressureData by mutableStateOf(byteArrayOf(0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00))
    var pinAndHuxi by mutableStateOf(listOf("--", "--"))
    var reconnectDevice: BleRssiDeviceSP? = null
    var sessionEnded by mutableStateOf(false)
        private set
    var offeredUpdate by mutableStateOf<AppUpdateInfo?>(null)
        private set
    var isDownloadingUpdate by mutableStateOf(false)
        private set
    var downloadProgress by mutableStateOf<Int?>(null)
        private set

    private var updateChecked = false
    private var progressGeneration = 0
    private var downloadJob: Job? = null
    private var appliedRoute = ControlRoute.None
    private var screenResumed = false
    private var controlRouteOnStack = false
    private var bodyLevelsPending = false
    private var activeBindAttempt = 0L

    init {
        restoreSelectedDevice()
        viewModelScope.launch { session.bleEvents.collect { onDeviceEvent(it, ControlRoute.Ble) } }
        viewModelScope.launch { session.mqttEvents.collect { onDeviceEvent(it, ControlRoute.Mqtt) } }
        viewModelScope.launch { DeviceSignals.events.collect { onDeviceSignal(it) } }
    }

    fun setScreenResumed(resumed: Boolean) {
        screenResumed = resumed
        if (resumed) sendPendingBodyLevels()
    }

    fun attachControlRoute(discardReadings: Boolean = false) {
        controlRouteOnStack = true
        if (discardReadings) {
            discardControlReadings()
            channelStatus = channelMarks(session.channels.value)
        }
    }

    fun detachControlRoute() {
        controlRouteOnStack = false
        showConnectingBanner = false
        showBleDisconnectedBanner = false
        discardControlReadings()
    }

    fun onBoard(board: ChannelBoard) {
        val prompt = controlPrompt(board)
        showConnectingBanner = prompt == ControlPrompt.Connecting
        showBleDisconnectedBanner = prompt == ControlPrompt.Unavailable
        channelStatus = channelMarks(board)
        if (board.active != ControlRoute.None && board.active != appliedRoute) {
            appliedRoute = board.active
            if (AppInfo.controlKind(DeviceManager.getInstance().deviceInfo?.model.orEmpty()) == "pillow") {
                syncPillowState()
            } else {
                querySelectedBedMode()
            }
        } else if (board.active == ControlRoute.None) {
            if (appliedRoute != ControlRoute.None && AppInfo.controlKind(DeviceManager.getInstance().deviceInfo?.model.orEmpty()) == "pillow") {
                resetPillow()
                showAdjustingDialog = false
            }
            appliedRoute = ControlRoute.None
        }
    }

    fun adjustBedPressure(part: Int, value: Int) {
        showAdjustingDialog = true
        session.sendCmd(MattressCommands.setBodyPartLevel(selectedBedSide, part, value))
    }

    fun applyBedPressurePlan(values: List<Int>, pro: Boolean) {
        val targets = runCatching { pressurePlanTargets(values, pro) }.getOrElse {
            MjLog.tag(TAG).e("invalid pressure preset", it)
            Toast.makeText(appContext, R.string.pressure_plan_send_failed, Toast.LENGTH_SHORT).show()
            return
        }
        val side = selectedBedSide
        viewModelScope.launch {
            MjLog.tag(TAG).i("apply pressure preset side=$side route=Ble targets=$targets")
            for ((index, target) in targets.withIndex()) {
                if (selectedBedSide != side || session.channels.value.ble !is DeviceLink.Up) {
                    MjLog.tag(TAG).i("apply pressure preset stopped: ble unavailable or side changed")
                    Toast.makeText(appContext, R.string.pressure_plan_send_failed, Toast.LENGTH_SHORT).show()
                    return@launch
                }
                val (part, value) = target
                val result = session.sendOn(ControlRoute.Ble, MattressCommands.setBodyPartLevel(side, part, value))
                if (result.isFailure) {
                    MjLog.tag(TAG).e("apply pressure preset failed part=$part route=Ble", result.exceptionOrNull())
                    Toast.makeText(appContext, R.string.pressure_plan_send_failed, Toast.LENGTH_SHORT).show()
                    return@launch
                }
                if (index < targets.lastIndex) delay(250L)
            }
            showAdjustingDialog = true
        }
    }

    fun adjustBedAllPressure(value: Int, viewType: String) {
        showAdjustingDialog = true
        session.sendCmd(
            MattressCommands.setQuickFirmness(
                side = selectedBedSide,
                value = value,
                pro = viewType == "pro",
            ),
        )
    }

    fun adjustWorkModel(value: Int) {
        session.sendCmd(MattressCommands.setWorkMode(selectedBedSide, value))
        if (value == 1) session.sendCmd(MattressCommands.queryBodyLevels(selectedBedSide))
        else bodyLevelsPending = false
    }

    fun cancelOtherWorkModel() {
        bedAutoAdjustPressureData = ByteArray(8)
        bodyLevelsPending = false
        viewModelScope.launch {
            session.sendCmd(MattressCommands.setWorkMode(1, 2))
            delay(500L)
            session.sendCmd(MattressCommands.setWorkMode(2, 2))
        }
        isAutoMode = 2
    }

    fun adjustBedSide(side: Int) {
        AppDeviceInfo.appBedSide = side
        selectedBedSide = side
        querySelectedBedMode()
    }

    var pillow by mutableStateOf(PillowState())
        private set
    private var pillowSync: Job? = null
    private var snoreIdle: Job? = null
    private var tractionTimeout: Job? = null

    fun selectPillowMode(manual: Boolean) {
        pillow = pillow.copy(manual = manual)
        pillowSync?.cancel()
        pillowSync = viewModelScope.launch {
            if (session.send(PillowCommands.mode(manual)).isFailure) return@launch
            delay(200)
            if (!manual) {
                session.send(PillowCommands.features())
                delay(150)
            }
            session.send(PillowCommands.pressures())
            if (!manual) {
                delay(150)
                session.send(PillowCommands.targets())
            }
        }
    }

    private fun syncPillowState(manual: Boolean = pillow.manual) {
        pillowSync?.cancel()
        pillowSync = viewModelScope.launch {
            if (!manual) {
                session.send(PillowCommands.features())
                delay(150)
            }
            session.send(PillowCommands.pressures())
            if (!manual) {
                delay(150)
                session.send(PillowCommands.targets())
            }
        }
    }

    fun adjustPillowPressure(index: Int, value: Int) {
        val command = if (index == -1) PillowCommands.adjustAreaPressure(1, value)
            else PillowCommands.adjustPartPressure(5 - index, value)
        showAdjustingDialog = true
        viewModelScope.launch {
            if (session.send(command).isFailure) showAdjustingDialog = false
        }
    }

    fun setPillowFeature(id: Int, enabled: Boolean) {
        session.sendCmd(PillowCommands.feature(id, enabled))
    }

    fun setPillowMemory(posture: Int, value: Int?) {
        if (posture !in 1..3 || pillow.learningPosture != null) return
        val previous = pillow.targets
        val targets = previous.toMutableList().also { it[posture - 1] = value }
        pillow = pillow.copy(targets = targets, learningPosture = posture.takeIf { value != null })
        showAdjustingDialog = value != null
        viewModelScope.launch {
            if (session.send(PillowCommands.memory(posture, value)).isFailure && pillow.targets === targets) {
                pillow = pillow.copy(targets = previous)
                dismissAdjusting()
            }
        }
    }

    fun dismissMemoryNotice() {
        pillow = pillow.copy(alreadyMemorized = null)
    }

    fun setPillowTraction(start: Boolean, cycles: Int) {
        // Allow a stop even while waiting for the start acknowledgement.
        pillow = pillow.copy(traction = true, cycles = cycles)
        viewModelScope.launch {
            if (session.send(PillowCommands.traction(start, cycles)).isFailure && start) {
                pillow = pillow.copy(traction = false)
            }
        }
    }

    private fun pillowReport(command: Int, data: List<Int>) {
        val first = data.firstOrNull()
        when (command) {
            0xE7 -> if (data.size == 2) {
                val enabled = first != 0
                if (!enabled) snoreIdle?.cancel()
                pillow = pillow.copy(snoreEnabled = enabled, adaptive = data[1] != 0,
                    snoring = if (enabled) pillow.snoring else null)
            }
            0xF8 -> if (data.size == 1 && pillow.snoreEnabled != false) {
                if (first == 0) {
                    if (pillow.snoring != false && snoreIdle?.isActive != true) snoreIdle = viewModelScope.launch {
                        delay(3000)
                        pillow = pillow.copy(snoring = false)
                    }
                } else {
                    snoreIdle?.cancel()
                    pillow = pillow.copy(snoring = if (first == 1) true else null)
                }
            }
            0xF1, 0xF2 -> {
                if (data.size == 5) pillow = pillow.copy(pressures = data.reversed().map { it.takeIf { p -> p <= 100 } })
                else if (command == 0xF1 && data.size == 2) updatePillowPart(data[0], data[1])
                if (command == 0xF1) dismissAdjusting()
            }
            0xF4 -> if (data.size == 2 && first == 1 && data[1] <= 100) {
                pillow = pillow.copy(pressures = List(5) { data[1] })
                dismissAdjusting()
            }
            0xF6 -> if (data.size == 5) {
                pillow = pillow.copy(tuning = data.reversed().map { it != 0 })
                if (data.all { it == 0 } && showAdjustingDialog) {
                    dismissAdjusting()
                    session.sendCmd(PillowCommands.pressures())
                }
            }
            0xF9 -> if (data.size in 1..2) {
                pillow = pillow.copy(posture = first ?: 0, onPillow = when (data.getOrNull(1)) {
                    0 -> false
                    1 -> true
                    else -> pillow.onPillow
                })
            } else dismissAdjusting()
            0xFD -> if (first == 0 || first == 1) {
                tractionTimeout?.cancel()
                val cycles = data.getOrNull(1)?.coerceIn(1, 15) ?: pillow.cycles
                pillow = pillow.copy(traction = first == 1, cycles = cycles)
                if (first == 1) tractionTimeout = viewModelScope.launch {
                    delay(cycles * 30_000L)
                    pillow = pillow.copy(traction = false)
                }
            }
            0xE6 -> if (first == 3 && data.size >= 4) {
                pillow = pillow.copy(targets = data.subList(1, 4).map { it.takeIf { p -> p <= 100 } })
            } else if (first == 1 && data.size >= 4) {
                val id = pillow.learningPosture
                if (id != null && data[1] == 0 && data[3] == 0 && (data[2] and (1 shl (id - 1))) != 0) {
                    dismissAdjusting()
                    pillow = pillow.copy(alreadyMemorized = id)
                }
            }
        }
    }

    private fun updatePillowPart(part: Int, pressure: Int?) {
        if (part !in 1..5 || pressure == null || pressure !in 0..100) return
        pillow = pillow.copy(pressures = pillow.pressures.toMutableList().also { it[5 - part] = pressure })
    }

    private fun resetPillow() {
        pillowSync?.cancel()
        snoreIdle?.cancel()
        tractionTimeout?.cancel()
        pillow = PillowState()
    }

    fun connectNamed(name: String, mac: String) {
        val wifi = AppInfo.usesWifi(name)
        reconnectDevice = BleRssiDeviceSP(name, mac, true)
        session.initBluetooth()
        session.openControls(name, mac, wifi = wifi, connectBle = canConnectBle())
    }

    fun changeDevice(device: GetRecentDeviceDto) {
        discardControlReadings()
        val sub = device.subDevices.firstOrNull() ?: return
        val currentMac = DeviceManager.getInstance().deviceInfo?.mac
        isDeviceBound = true
        if (shouldReconnect(currentMac, sub.mac, session.channels.value, AppInfo.usesWifi(device.model))) {
            connectNamed(device.model, sub.mac)
        }
        DeviceManager.getInstance().saveDeviceInfo(device)
        viewModelScope.launch {
            repository.updateRecentUseDevice(DeviceIds.text(device.deviceId), DeviceIds.text(sub.subDeviceId))
        }
    }

    fun reconnectCurrentBle() {
        if (sessionEnded || !canConnectBle()) return
        val pending = reconnectDevice
        if (pending != null) session.ensureBle(pending.mac, pending.name)
        else session.reconnectBle()
    }

    fun dismissAdjusting() {
        if (pillow.learningPosture != null) pillow = pillow.copy(learningPosture = null)
        showAdjustingDialog = false
    }

    fun logout() {
        session.disConnectAll()
        DeviceManager.getInstance().clear()
        UserManager.logout()
    }

    private fun canConnectBle(): Boolean {
        if (!session.getBluetoothState()) return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.BLUETOOTH_CONNECT,
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun restoreSelectedDevice() {
        val info = DeviceManager.getInstance().deviceInfo ?: return
        isDeviceBound = true
        reconnectDevice = BleRssiDeviceSP(info.model, info.mac, true)
    }

    private fun onDeviceSignal(signal: DeviceSignal) {
        when (signal) {
            DeviceSignal.PairCancelled -> {
                MjLog.tag(TAG).i("pair cancelled")
                activeBindAttempt = 0L
                if (keepsDeviceLink(controlRouteOnStack)) {
                    reconnectDevice?.let { reconnectCurrentBle() }
                }
            }
            DeviceSignal.BindAborted -> activeBindAttempt = 0L
            is DeviceSignal.Paired -> {
                activeBindAttempt = signal.attempt
                bindPairedDevice(signal.name, signal.mac, signal.attempt)
            }
            is DeviceSignal.BindSucceeded, is DeviceSignal.BindFailed -> Unit
            is DeviceSignal.Unbound -> {
                MjLog.tag(TAG).i("unbind ${signal.deviceId}")
                clearBoundDevice()
                session.disConnectAll()
                UserManager.removeDevice(signal.deviceId)
            }
        }
    }

    private fun bindPairedDevice(name: String, mac: String, attempt: Long) {
        MjLog.tag(TAG).i("pair saved")
        viewModelScope.launch {
            val bleMac = mac.replace(":", "").lowercase(Locale.getDefault())
            var bleName = name
            if (bleName.equals("MJ-10", ignoreCase = true)) bleName = "MJ-01"
            val result = repository.addDevice(
                AddDeviceRequest(
                    bleMac, bleMac.takeLast(4), bleName, AppInfo.deviceImageType(bleName),
                    1, 10, "001", AppInfo.deviceProductKey(bleName),
                ),
            )
            if (!isCurrentBind(activeBindAttempt, attempt)) return@launch
            when (result) {
                is NetworkResult.Success -> {
                    isDeviceBound = true
                    reconnectDevice = BleRssiDeviceSP(name, mac, true)
                    DeviceSignals.emit(DeviceSignal.BindSucceeded(attempt))
                    UserManager.loadDevices()
                }
                is NetworkResult.Error -> failBind(result.message, attempt)
                is NetworkResult.Exception -> failBind(appContext.getString(R.string.add_failed), attempt)
            }
        }
    }

    private fun onDeviceEvent(event: DeviceEvent, source: ControlRoute) {
        if (event is DeviceEvent.SessionLoggedOut) {
            if (source == ControlRoute.Mqtt) endSession()
            return
        }
        if (!controlRouteOnStack) return
        if (source != session.channels.value.active) return
        when (event) {
            is DeviceEvent.PillowPartAdjusted -> {
                updatePillowPart(event.part, event.pressure)
                dismissAdjusting()
            }
            is DeviceEvent.PillowReport -> pillowReport(event.command, event.data)
            is DeviceEvent.AdjustFinished -> if (event.success) showAdjustingDialog = false
            is DeviceEvent.PresenceChanged -> Unit
            is DeviceEvent.WorkModeReported -> {
                isAutoMode = if (selectedBedSide == 1) event.leftMode else event.rightMode
                autoAdjustTipText = workModeTip(isAutoMode)
                if (isAutoMode != 1) {
                    bodyLevelsPending = false
                } else if (screenResumed) {
                    session.sendCmd(MattressCommands.queryBodyLevels(selectedBedSide))
                } else {
                    bodyLevelsPending = true
                }
            }
            is DeviceEvent.WorkModeSetAck -> {
                if (event.side != selectedBedSide) return
                val modelText = when (event.mode) {
                    0x02 -> appContext.getString(R.string.auto_mode)
                    0x03 -> appContext.getString(R.string.relax_mode)
                    0x04 -> appContext.getString(R.string.stretch_mode)
                    0x05 -> appContext.getString(R.string.waist_mode)
                    0x06 -> appContext.getString(R.string.wave_mode)
                    0x07 -> appContext.getString(R.string.hug_mode)
                    else -> appContext.getString(R.string.auto_adjust)
                }
                autoAdjustTipText = appContext.getString(
                    if (event.inProgress) R.string.mode_adjusting else R.string.mode_adjusted,
                    modelText,
                )
            }
            is DeviceEvent.AutoFunctionStatusReported -> {
                if (event.side != selectedBedSide || !event.success || !event.running) return
                val mode = event.workMode ?: return
                isAutoMode = mode
                autoAdjustTipText = workModeTip(mode)
                bodyLevelsPending = false
            }
            is DeviceEvent.FirmnessReported -> {
                if (event.side != selectedBedSide) return
                val next = bedDevicePressureData.copyOf()
                event.channels.forEachIndexed { index, level ->
                    if (index >= next.size) return@forEachIndexed
                    next[index] = if (level == null) 0xFF.toByte() else level.coerceIn(0, 255).toByte()
                }
                bedDevicePressureData = next
            }
            is DeviceEvent.AirbagAdjustingReported -> {
                if (event.side != selectedBedSide) return
                bedAutoAdjustPressureData = ByteArray(8) { index ->
                    event.channels.getOrElse(index) { 0 }.toByte()
                }
            }
            is DeviceEvent.VitalsReported -> {
                pinAndHuxi = if (selectedBedSide == 1) {
                    listOf(
                        AppInfo.pinAndHuxi(event.leftBreath.toUByte()),
                        AppInfo.pinAndHuxi(event.leftHeartRate.toUByte()),
                    )
                } else {
                    listOf(
                        AppInfo.pinAndHuxi(event.rightBreath.toUByte()),
                        AppInfo.pinAndHuxi(event.rightHeartRate.toUByte()),
                    )
                }
            }
            else -> Unit
        }
    }

    /** 从列表进入和离开控制页时丢掉。设置页返回、旋转不算新的一次进入。 */
    private fun discardControlReadings() {
        resetPillow()
        bedAutoAdjustPressureData = ByteArray(8)
        bedDevicePressureData = ByteArray(8) { 0x0F.toByte() }
        pinAndHuxi = listOf("--", "--")
        isAutoMode = 1
        autoAdjustTipText = appContext.getString(R.string.auto_adjusting)
        showAdjustingDialog = false
        appliedRoute = ControlRoute.None
        bodyLevelsPending = false
    }

    private fun sendPendingBodyLevels() {
        if (!bodyLevelsPending || !screenResumed || !controlRouteOnStack) return
        bodyLevelsPending = false
        session.sendCmd(MattressCommands.queryBodyLevels(selectedBedSide))
    }

    private fun querySelectedBedMode() {
        session.sendCmd(MattressCommands.queryWorkMode())
        session.sendCmd(MattressCommands.queryAutoFunctionStatus(selectedBedSide))
    }

    /** 进入主页后只查一次。没有更新或已勾选不再提示时不打扰。 */
    fun checkUpdateOnce() {
        if (updateChecked) return
        updateChecked = true
        val pending = restorePendingInstall(appContext, BuildConfig.VERSION_CODE)
        if (pending != null) {
            updateReady = pending
            return
        }
        viewModelScope.launch {
            val result = repository.checkAppUpdate(BuildConfig.VERSION_CODE)
            if (result !is NetworkResult.Success || !result.data.hasUpdate) return@launch
            val url = resolveDownloadUrl(NetworkClient.BASE_URL, result.data.downloadUrl) ?: return@launch
            val update = result.data.toUpdateInfo(url)
            val skipped = appContext
                .getSharedPreferences(AppSetting.AppPrefsName, Context.MODE_PRIVATE)
                .getInt(AppSetting.skippedUpdateVersion, 0)
            if (!shouldPromptUpdate(skipped, update.versionCode)) return@launch
            offeredUpdate = update
        }
    }

    fun dismissUpdate(skip: Boolean) {
        val update = offeredUpdate
        if (skip && update != null) {
            appContext.getSharedPreferences(AppSetting.AppPrefsName, Context.MODE_PRIVATE)
                .edit { putInt(AppSetting.skippedUpdateVersion, update.versionCode) }
        }
        downloadJob?.cancel()
        offeredUpdate = null
    }

    fun downloadOfferedUpdate() {
        val update = offeredUpdate ?: return
        if (isDownloadingUpdate) return
        isDownloadingUpdate = true
        downloadProgress = null
        val generation = ++progressGeneration
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            val dir = File(appContext.cacheDir, "updates")
            val dest = File(dir, "update-${update.versionCode}.apk")
            try {
                withContext(Dispatchers.IO) {
                    dir.mkdirs()
                    dir.listFiles().orEmpty().forEach { it.delete() }
                }
                when (val result = repository.downloadFile(update.downloadUrl, dest) { read, total ->
                    reportDownload(generation, read, total)
                }) {
                    is NetworkResult.Success -> {
                        val apk = withContext(Dispatchers.IO) { looksLikeZip(dest) }
                        if (apk) {
                            savePendingInstall(appContext, update.versionCode)
                            offeredUpdate = null
                            updateReady = dest
                        } else {
                            dest.delete()
                            downloadFailed = true
                        }
                    }
                    else -> {
                        dest.delete()
                        downloadFailed = true
                    }
                }
            } catch (cancelled: CancellationException) {
                dest.delete()
                throw cancelled
            } finally {
                progressGeneration++
                isDownloadingUpdate = false
                downloadProgress = null
            }
        }
    }

    private fun reportDownload(generation: Int, bytesRead: Long, totalBytes: Long) {
        val next = downloadPercent(bytesRead, totalBytes)
        viewModelScope.launch(Dispatchers.Main.immediate) {
            if (generation != progressGeneration) return@launch
            downloadProgress = next
        }
    }

    var updateReady by mutableStateOf<File?>(null)
        private set
    var downloadFailed by mutableStateOf(false)
        private set

    fun consumeUpdateReady() {
        clearPendingInstall(appContext)
        updateReady = null
    }

    fun consumeDownloadFailed() {
        downloadFailed = false
    }

    private fun endSession() {
        if (sessionEnded) return
        sessionEnded = true
        session.disConnectAll()
        DeviceManager.getInstance().clear()
        UserManager.logout()
        Toast.makeText(appContext, appContext.getString(R.string.session_ended), Toast.LENGTH_SHORT).show()
    }

    private fun failBind(message: String, attempt: Long) {
        if (!isCurrentBind(activeBindAttempt, attempt)) return
        activeBindAttempt = 0L
        session.disConnectAll()
        Toast.makeText(appContext, message, Toast.LENGTH_SHORT).show()
        DeviceSignals.emit(DeviceSignal.BindFailed(attempt))
    }

    private fun clearBoundDevice() {
        AppDeviceInfo.appDeviceId = 0
        DeviceManager.getInstance().clear()
        isDeviceBound = false
        val prefs = KApplication.getInstance()
        prefs.getSharedPreferences(AppSetting.AppPrefsName, Context.MODE_PRIVATE)
            .edit { putBoolean(AppSetting.isDeviceBound, false) }
        prefs.getSharedPreferences(AppSetting.AppBluetoothDevicePrefs, Context.MODE_PRIVATE)
            .edit {
                putString(AppSetting.AppPrefsBluetoothName, "")
                putString(AppSetting.AppPrefsBluetoothMac, "")
            }
    }

    private fun workModeTip(mode: Int): String {
        val name = when (mode) {
            6 -> R.string.wave_mode
            4 -> R.string.stretch_mode
            3 -> R.string.relax_mode
            7 -> R.string.hug_mode
            else -> return appContext.getString(R.string.auto_mode)
        }
        return appContext.getString(R.string.mode_adjusting, appContext.getString(name))
    }

    private companion object {
        const val TAG = "Mattress"
    }
}


data class PillowState(
    val manual: Boolean = true,
    val pressures: List<Int?> = List(5) { null },
    val tuning: List<Boolean> = List(5) { false },
    val snoreEnabled: Boolean? = null,
    val adaptive: Boolean? = null,
    val snoring: Boolean? = null,
    val onPillow: Boolean? = null,
    val posture: Int = 0,
    val learningPosture: Int? = null,
    val alreadyMemorized: Int? = null,
    val traction: Boolean = false,
    val cycles: Int = 8,
    val targets: List<Int?> = List(3) { null },
)
