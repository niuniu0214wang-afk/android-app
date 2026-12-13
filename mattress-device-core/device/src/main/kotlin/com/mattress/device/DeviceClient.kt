package com.mattress.device

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import com.mattress.device.ble.BleScanner
import com.mattress.device.ble.BleSession
import com.mattress.device.mqtt.MqttSession
import com.mattress.device.mqtt.MqttTopicLayout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/**
 * 硬件入口：扫描 + 互相独立的 BLE / MQTT 会话。
 * 两条通道不会互相抢 send、也不会因为另一条失败而关掉。
 * 由 App 决定近场走 [ble]、远程走 [mqtt]。
 *
 * [parentScope] 建议传 `viewModelScope`；[close] 或父 scope cancel 时释放会话。
 */
class DeviceClient(
    context: Context,
    parentScope: CoroutineScope,
    nameFilter: (String?) -> Boolean = { true },
    topics: MqttTopicLayout = MqttTopicLayout.Default,
) : AutoCloseable {

    private val appContext = context.applicationContext
    private val job = SupervisorJob(parentScope.coroutineContext[Job])
    private val scope = CoroutineScope(parentScope.coroutineContext + job)

    private val adapter: BluetoothAdapter? =
        (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter

    val scanner = BleScanner(appContext, nameFilter)
    val ble = BleSession(appContext, scope, adapter)
    val mqtt = MqttSession(scope, topics)

    override fun close() {
        ble.disconnect()
        mqtt.disconnect()
        scope.cancel()
    }
}
