package com.majia.mjmattress.ui.discover

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.majia.mjmattress.R
import com.majia.mjmattress.app.AppSetting
import com.majia.mjmattress.app.AppInfo
import com.majia.mjmattress.log.MjLog
import com.majia.mjmattress.bluetooth.BleRssiDevice
import com.majia.mjmattress.session.ControlRoute
import com.majia.mjmattress.session.DeviceSession
import com.majia.mjmattress.session.DeviceSignal
import com.majia.mjmattress.session.DeviceSignals
import com.majia.mjmattress.session.bleMac
import com.majia.mjmattress.session.isCurrentBind
import com.mattress.device.LinkEvent
import com.mattress.device.protocol.DeviceEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield

@HiltViewModel
class DiscoverViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val session: DeviceSession,
) : ViewModel() {

    val devices = mutableStateListOf<BleRssiDevice>()
    var connected by mutableStateOf(false)
    var connectFailed by mutableStateOf(false)
        private set
    var registered by mutableStateOf(false)
        private set
    var bindFailed by mutableStateOf(false)
        private set
    var needWifi by mutableStateOf(false)
    var wifiNotice by mutableStateOf<String?>(null)
    var provisioning by mutableStateOf(false)
    var wifiDone by mutableStateOf(false)
        private set
    var pairingName by mutableStateOf("")
        private set

    private var deviceType = ""
    private var pairing: BleRssiDevice? = null
    private var bindAttempt = 0L
    private var registerDispatched = false
    private var registerJob: Job? = null
    private var provisionJob: Job? = null
    private var listening = false
    private val skippedScan = LinkedHashSet<String>()

    fun start(type: String) {
        if (listening) return
        listening = true
        deviceType = type
        viewModelScope.launch { session.scans.collect { acceptScan(it.address, it.name, it.rssi) } }
        viewModelScope.launch { session.bleLinkEvents.collect { onLink(it) } }
        viewModelScope.launch { DeviceSignals.events.collect { onBindSignal(it) } }
    }

    fun beginScan() {
        session.initBluetooth()
        if (!session.getBluetoothState()) {
            MjLog.tag("Ble").i("scan skipped, bluetooth off")
            return
        }
        MjLog.tag("Ble").i("scan request want=$deviceType")
        session.disConnectAll()
        session.startScan()
    }

    fun prepareConnect() {
        dropPendingRegister()
        connected = false
        connectFailed = false
        registered = false
        bindFailed = false
        pairing = null
        pairingName = ""
        DeviceSignals.emit(DeviceSignal.BindAborted)
    }

    fun finishBindFailure() {
        bindFailed = false
        registered = false
        connected = false
        connectFailed = false
        pairing = null
        pairingName = ""
        session.startScan()
    }

    fun connect(device: BleRssiDevice) {
        dropPendingRegister()
        bindAttempt += 1
        registerDispatched = false
        pairing = device
        pairingName = device.name
        connected = false
        connectFailed = false
        registered = false
        bindFailed = false
        session.connectDevice(device.bleAddress, device.name)
    }

    fun cancelConnect() {
        if (registered) return
        dropPendingRegister()
        connected = false
        connectFailed = false
        registered = false
        bindFailed = false
        pairing = null
        pairingName = ""
        DeviceSignals.emit(DeviceSignal.BindAborted)
        session.disConnectAll()
        session.startScan()
    }

    fun abandonPairing() {
        dropPendingRegister()
        provisionJob?.cancel()
    }

    fun showWifi() {
        needWifi = true
    }

    fun cancelProvision() {
        provisionJob?.cancel()
    }

    fun takeWifiDone(): Boolean {
        if (!wifiDone) return false
        wifiDone = false
        return true
    }

    fun provisionWifi(ssid: String, password: String) {
        val frame = wifiFrame(ssid, password, AppInfo.controlKind(deviceType) == "pillow")
        if (frame == null) {
            val tooLong = ssid.trim().toByteArray().size + password.toByteArray().size + 2 > 255
            wifiNotice = appContext.getString(if (tooLong) R.string.wifi_password_too_long else R.string.wifi_ssid_invalid)
            MjLog.tag(TAG).i(if (tooLong) "wifi frame too long" else "wifi ssid rejected")
            provisioning = false
            return
        }
        wifiNotice = null
        provisioning = true
        provisionJob?.cancel()
        provisionJob = viewModelScope.launch {
            var sendFailed = false
            val ack = withTimeoutOrNull(PROVISION_TIMEOUT_MS) {
                val waiting = async {
                    session.bleEvents.filterIsInstance<DeviceEvent.WifiProvisionAck>().first()
                }
                yield()
                val sent = session.sendOn(ControlRoute.Ble, frame)
                if (sent.isFailure) {
                    sendFailed = true
                    waiting.cancel()
                    return@withTimeoutOrNull null
                }
                waiting.await()
            }
            if (ack?.success == true) {
                MjLog.tag(TAG).i("wifi ack ok")
                wifiDone = true
                return@launch
            }
            provisioning = false
            wifiNotice = appContext.getString(
                when {
                    ack != null -> R.string.wifi_provision_rejected
                    sendFailed -> R.string.wifi_provision_failed
                    else -> R.string.wifi_provision_timeout
                },
            )
            MjLog.tag(TAG).e("wifi provision failed sendFailed=$sendFailed ack=${ack?.success}")
        }
    }

    override fun onCleared() {
        registerJob?.cancel()
        provisionJob?.cancel()
        session.disConnectAll()
    }

    private fun acceptScan(address: String, name: String, rssi: Int) {
        val alias = deviceType.equals("MJ-01", ignoreCase = true) && name.equals("MJ-10", ignoreCase = true)
        if (!name.equals(deviceType, ignoreCase = true) && !alias) {
            if (skippedScan.size < SKIP_LOG_LIMIT && skippedScan.add(address)) {
                MjLog.tag("Ble").i("scan skip $name addr=$address want=$deviceType rssi=$rssi")
            }
            return
        }
        if (devices.any { it.bleAddress == address }) return
        devices.add(BleRssiDevice(rssi = rssi, displayName = name, displayAddress = address))
        MjLog.tag("Ble").i("scan add $name addr=$address rssi=$rssi")
    }

    private fun onBindSignal(signal: DeviceSignal) {
        val device = pairing ?: return
        when (signal) {
            is DeviceSignal.BindSucceeded -> if (isCurrentBind(bindAttempt, signal.attempt)) {
                savePairPrefs(device)
                registered = true
            }
            is DeviceSignal.BindFailed -> if (isCurrentBind(bindAttempt, signal.attempt)) {
                bindFailed = true
            }
            else -> Unit
        }
    }

    private fun savePairPrefs(device: BleRssiDevice) {
        appContext.getSharedPreferences(AppSetting.AppPrefsName, Context.MODE_PRIVATE)
            .edit { putBoolean(AppSetting.isDeviceBound, true) }
        appContext.getSharedPreferences(AppSetting.AppBluetoothDevicePrefs, Context.MODE_PRIVATE)
            .edit {
                putString(AppSetting.AppPrefsBluetoothName, device.name)
                putString(AppSetting.AppPrefsBluetoothMac, device.bleAddress)
            }
    }

    private fun onLink(event: LinkEvent) {
        if (pairing == null) return
        if (event is LinkEvent.ConnectFailed) {
            MjLog.tag("Ble").i("ble connect failed ${event.message}")
            connectFailed = true
            return
        }
        if (event !is LinkEvent.Connected) return
        val device = pairing ?: return
        if (!bleMac(event.target).equals(bleMac(device.bleAddress), ignoreCase = true)) return
        session.onBleConnected(event.target)
        MjLog.tag(TAG).i("ble connected ${event.target}")
        connected = true
        val attempt = bindAttempt
        registerJob?.cancel()
        registerJob = viewModelScope.launch {
            delay(500)
            registerPairing(attempt)
        }
    }

    private fun registerPairing(attempt: Long) {
        val device = pairing ?: return
        if (registerDispatched || !isCurrentBind(bindAttempt, attempt)) return
        registerDispatched = true
        DeviceSignals.emit(DeviceSignal.Paired(device.name, device.bleAddress, attempt))
    }

    private fun dropPendingRegister() {
        registerJob?.cancel()
        bindAttempt += 1
        registerDispatched = true
    }

    private companion object {
        const val TAG = "Mattress"
        const val PROVISION_TIMEOUT_MS = 30_000L
        const val SKIP_LOG_LIMIT = 20
    }
}

