package com.mattress.device.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import com.mattress.device.ScannedDevice
import com.mattress.device.protocol.Logger
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class BleScanner(
    context: Context,
    private val nameFilter: (String?) -> Boolean = { true },
) {
    private val adapter: BluetoothAdapter? =
        (context.applicationContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter

    val isBluetoothEnabled: Boolean
        get() = adapter?.isEnabled == true

    /**
     * [addresses] 为空时扫全部广播，供发现新设备。
     * 非空时只让系统上报这些 MAC，地址须是 AA:BB:CC:DD:EE:FF。
     * [aggressive] 为真时用低延迟；否则用平衡模式，占空比更低。
     */
    @SuppressLint("MissingPermission")
    fun scan(addresses: List<String> = emptyList(), aggressive: Boolean = addresses.isEmpty()): Flow<ScannedDevice> = callbackFlow {
        val scanner = adapter?.bluetoothLeScanner
        if (scanner == null || !adapter.isEnabled) {
            Logger.e(TAG, "scan rejected, bluetooth unavailable")
            close(IllegalStateException("bluetooth unavailable"))
            return@callbackFlow
        }
        val seen = HashSet<String>()
        fun note(source: String, result: ScanResult, name: String?) {
            val line = synchronized(seen) {
                if (!seen.add(result.device.address)) return@synchronized null
                when {
                    seen.size <= LOG_LIMIT ->
                        "scan $source ${result.device.address} name=${name ?: "-"} rssi=${result.rssi}"
                    seen.size == LOG_LIMIT + 1 -> "scan further results not logged"
                    else -> null
                }
            }
            if (line != null) Logger.i(TAG, line)
        }
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val name = result.loggedName()
                note("adv", result, name)
                if (!nameFilter(name)) return
                trySend(ScannedDevice(result.device.address, name, result.rssi))
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                results.forEach { result ->
                    val name = result.loggedName()
                    note("batch", result, name)
                    if (!nameFilter(name)) return@forEach
                    trySend(ScannedDevice(result.device.address, name, result.rssi))
                }
            }

            override fun onScanFailed(errorCode: Int) {
                Logger.e(TAG, "scan failed errorCode=$errorCode")
                close(IllegalStateException("ble scan failed: $errorCode"))
            }
        }
        val settings = ScanSettings.Builder()
            .setScanMode(if (aggressive) ScanSettings.SCAN_MODE_LOW_LATENCY else ScanSettings.SCAN_MODE_BALANCED)
            .setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES)
            .setMatchMode(ScanSettings.MATCH_MODE_AGGRESSIVE)
            .build()
        val filters = addresses.map { ScanFilter.Builder().setDeviceAddress(it).build() }
        Logger.i(TAG, "scan start mode=${if (aggressive) "fast" else "balanced"} filters=${filters.size}")
        try {
            if (filters.isEmpty()) scanner.startScan(null, settings, callback)
            else scanner.startScan(filters, settings, callback)
        } catch (error: SecurityException) {
            Logger.e(TAG, "scan permission missing", error)
            close(error)
            return@callbackFlow
        }
        awaitClose {
            Logger.i(TAG, "scan stop")
            scanner.stopScan(callback)
        }
    }

    private companion object {
        const val TAG = "Ble"
        const val LOG_LIMIT = 40
    }
}

@SuppressLint("MissingPermission")
private fun ScanResult.loggedName(): String? {
    val advertised = runCatching { scanRecord?.deviceName?.takeIf { it.isNotBlank() } }.getOrNull()
    if (advertised != null) return advertised
    return runCatching { device.name?.takeIf { it.isNotBlank() } }.getOrElse { error ->
        Logger.e("Ble", "scan name ${device.address}", error)
        null
    }
}
