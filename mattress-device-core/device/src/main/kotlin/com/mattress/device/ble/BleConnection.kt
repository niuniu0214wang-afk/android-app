package com.mattress.device.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.mattress.device.TransportStatus
import com.mattress.device.internal.AckGate
import com.mattress.device.protocol.Logger
import com.mattress.device.protocol.loggedPreview
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.ArrayDeque
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

/**
 * 一次连接一个实例、一个 callback。关闭后不再复用。
 * 调用方先 [open]，结束后 [shutdown]。不要在同一个对象上再次 open。
 */
class BleConnection(
    private val context: Context,
    private val device: BluetoothDevice,
    private val pillow: Boolean = false,
) {
    private val incomingFlow = MutableSharedFlow<ByteArray>(
        extraBufferCapacity = 32,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private val statusState = MutableStateFlow<TransportStatus>(TransportStatus.Idle)
    private val open = AtomicBoolean(true)
    private val writeReady = AtomicBoolean(false)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val writeMutex = Mutex()
    private val ackGate = AckGate()
    private val cccQueue = ArrayDeque<BluetoothGattDescriptor>()
    private val closed = CompletableDeferred<Unit>()

    @Volatile
    private var gatt: BluetoothGatt? = null

    @Volatile
    private var writeCharacteristic: BluetoothGattCharacteristic? = null

    @Volatile
    private var maxPayload = DEFAULT_ATT_PAYLOAD

    private val rssiState = MutableStateFlow<Int?>(null)
    private val pollRssi = object : Runnable {
        @SuppressLint("MissingPermission")
        override fun run() {
            if (!open.get()) return
            if (writeReady.get()) {
                val current = gatt
                if (current != null) {
                    try {
                        current.readRemoteRssi()
                    } catch (_: SecurityException) {
                    }
                }
            }
            if (open.get()) mainHandler.postDelayed(this, RSSI_POLL_MS)
        }
    }

    val incoming: SharedFlow<ByteArray> = incomingFlow.asSharedFlow()
    val status: StateFlow<TransportStatus> = statusState.asStateFlow()
    val rssi: StateFlow<Int?> = rssiState.asStateFlow()

    private val callback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (!open.get()) {
                if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    closeGatt(gatt)
                }
                return
            }
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                Logger.i(TAG, "gatt connected ${device.address}")
                gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
                if (!gatt.requestMtu(BleUuids.REQUESTED_MTU)) {
                    Logger.i(TAG, "mtu request rejected, discover services")
                    gatt.discoverServices()
                }
                return
            }
            fail("gatt status=$status state=$newState", terminal = statusState.value is TransportStatus.Ready)
        }

        @SuppressLint("MissingPermission")
        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            if (!open.get()) return
            if (status == BluetoothGatt.GATT_SUCCESS) {
                maxPayload = (mtu - ATT_HEADER_BYTES).coerceAtLeast(DEFAULT_ATT_PAYLOAD)
            }
            Logger.i(TAG, "mtu=$mtu status=$status maxPayload=$maxPayload")
            gatt.discoverServices()
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (!open.get()) return
            if (status != BluetoothGatt.GATT_SUCCESS) {
                fail("discoverServices status=$status", terminal = false)
                return
            }
            Logger.i(TAG, "services=${gatt.services.joinToString { it.uuid.toString() }}")
            enableNotifications(gatt)
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            if (!open.get()) return
            if (status != BluetoothGatt.GATT_SUCCESS) {
                Logger.e(TAG, "write ack status=$status uuid=${characteristic.uuid}")
            }
            val result = if (status == BluetoothGatt.GATT_SUCCESS) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("ble write status=$status"))
            }
            ackGate.onCallback(result)
        }

        @SuppressLint("MissingPermission")
        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int,
        ) {
            if (!open.get()) return
            if (status != BluetoothGatt.GATT_SUCCESS) {
                fail("ccc write status=$status", terminal = false)
                return
            }
            writeNextDescriptor(gatt)
        }

        @Deprecated("Deprecated in Java")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU && open.get()) {
                emitIncoming(characteristic.value ?: return)
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            if (open.get()) emitIncoming(value)
        }

        override fun onReadRemoteRssi(gatt: BluetoothGatt, rssi: Int, status: Int) {
            if (!open.get() || status != BluetoothGatt.GATT_SUCCESS) return
            rssiState.value = rssi
        }
    }

    @SuppressLint("MissingPermission")
    fun open() {
        check(open.get()) { "connection already closed" }
        Logger.i(TAG, "connectGatt ${device.address}")
        statusState.value = TransportStatus.Connecting
        mainHandler.post {
            if (!open.get()) {
                markClosed()
                return@post
            }
            gatt = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
                } else {
                    device.connectGatt(context, false, callback)
                }
            } catch (error: SecurityException) {
                Logger.e(TAG, "connectGatt permission missing ${device.address}", error)
                fail("connect permission missing", terminal = false)
                return@post
            }
            if (!open.get()) {
                disconnectAndClose(gatt)
                return@post
            }
            if (gatt == null) {
                fail("connectGatt returned null", terminal = false)
            }
        }
    }

    suspend fun send(payload: ByteArray): Result<Unit> {
        if (!open.get() || !writeReady.get()) {
            Logger.e(TAG, "write rejected, ble not ready bytes=${payload.size}")
            return Result.failure(IllegalStateException("ble not ready"))
        }
        if (payload.size > maxPayload) {
            Logger.e(TAG, "write rejected, bytes=${payload.size} maxPayload=$maxPayload")
            return Result.failure(
                IllegalStateException("ble payload ${payload.size} exceeds mtu write size $maxPayload"),
            )
        }
        return writeMutex.withLock {
            val characteristic = writeCharacteristic
            if (!open.get() || characteristic == null) {
                Logger.e(TAG, "write rejected, characteristic missing")
                return@withLock Result.failure(IllegalStateException("ble not ready"))
            }
            val noResponse = usesNoResponse(characteristic)
            Logger.i(
                TAG,
                "write ${characteristic.uuid} type=${if (noResponse) "noResponse" else "response"} " +
                    "bytes=${payload.size} payload=${payload.loggedPreview()}",
            )
            val result = if (noResponse) {
                enqueue(payload, characteristic, noResponse = true)
            } else {
                writeAndWait(payload, characteristic)
            }
            result.onFailure { Logger.e(TAG, "write failed ${it.message}") }
            result
        }
    }

    @SuppressLint("MissingPermission")
    fun shutdown() {
        if (!open.compareAndSet(true, false)) return
        Logger.i(TAG, "shutdown ${device.address}")
        writeReady.set(false)
        mainHandler.removeCallbacks(pollRssi)
        rssiState.value = null
        ackGate.fail(IllegalStateException("ble closed"))
        disconnectAndClose(gatt)
    }

    suspend fun awaitClosed() {
        closed.await()
    }

    @SuppressLint("MissingPermission")
    private suspend fun writeAndWait(
        payload: ByteArray,
        characteristic: BluetoothGattCharacteristic,
    ): Result<Unit> {
        val ack = ackGate.arm()
        try {
            val queued = writeOnMain(payload, characteristic, noResponse = false)
            if (!queued) {
                ackGate.disarm(ack)
                return Result.failure(IllegalStateException("ble write enqueue failed"))
            }
            val result = withTimeoutOrNull(WRITE_TIMEOUT_MS) { ack.await() }
            if (result != null) return result
            ackGate.expire(ack)
            Logger.e(TAG, "write timeout ${characteristic.uuid}")
            return Result.failure(IllegalStateException("ble write timeout"))
        } catch (cancelled: CancellationException) {
            ackGate.expire(ack)
            throw cancelled
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun enqueue(
        payload: ByteArray,
        characteristic: BluetoothGattCharacteristic,
        noResponse: Boolean,
    ): Result<Unit> {
        val queued = writeOnMain(payload, characteristic, noResponse)
        return if (queued) {
            Result.success(Unit)
        } else {
            Logger.e(TAG, "write enqueue failed ${characteristic.uuid}")
            Result.failure(IllegalStateException("ble write enqueue failed"))
        }
    }

    private suspend fun writeOnMain(
        payload: ByteArray,
        characteristic: BluetoothGattCharacteristic,
        noResponse: Boolean,
    ): Boolean = suspendCancellableCoroutine { cont ->
        val posted = Runnable {
            if (cont.isActive) cont.resume(performWrite(payload, characteristic, noResponse))
        }
        mainHandler.post(posted)
        cont.invokeOnCancellation { mainHandler.removeCallbacks(posted) }
    }

    @SuppressLint("MissingPermission")
    private fun performWrite(
        payload: ByteArray,
        characteristic: BluetoothGattCharacteristic,
        noResponse: Boolean,
    ): Boolean {
        val localGatt = gatt ?: return false
        val type = if (noResponse) {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            when (localGatt.writeCharacteristic(characteristic, payload.copyOf(), type)) {
                BluetoothStatusCodes.SUCCESS -> true
                else -> false
            }
        } else {
            @Suppress("DEPRECATION")
            characteristic.writeType = type
            @Suppress("DEPRECATION")
            characteristic.value = payload.copyOf()
            @Suppress("DEPRECATION")
            localGatt.writeCharacteristic(characteristic)
        }
    }

    private fun emitIncoming(value: ByteArray) {
        Logger.i(TAG, "notify bytes=${value.size} payload=${value.loggedPreview()}")
        incomingFlow.tryEmit(value.copyOf())
    }

    @SuppressLint("MissingPermission")
    private fun enableNotifications(gatt: BluetoothGatt) {
        gatt.services.forEach { service ->
            service.characteristics.forEach { characteristic ->
                Logger.i(TAG, "char ${service.uuid} ${characteristic.uuid} ${propsLabel(characteristic.properties)}")
            }
        }
        val bound = gatt.bindChannels(pillow)
        if (bound == null) {
            fail("mattress gatt characteristics not found", terminal = false)
            return
        }
        val (profileId, notifyChar, writeChar) = bound
        val descriptor = notifyChar.getDescriptor(UUID.fromString(BleUuids.CCC_DESCRIPTOR))
        if (descriptor == null) {
            fail("ccc descriptor missing", terminal = false)
            return
        }
        cccQueue.clear()
        gatt.setCharacteristicNotification(notifyChar, true)
        cccQueue.add(descriptor)
        writeCharacteristic = writeChar
        Logger.i(
            TAG,
            "bound $profileId service=${notifyChar.service.uuid} notify=${notifyChar.uuid} write=${writeChar.uuid} ccc=1",
        )
        writeNextDescriptor(gatt)
    }

    @SuppressLint("MissingPermission")
    private fun writeNextDescriptor(gatt: BluetoothGatt) {
        if (!open.get()) return
        val descriptor = cccQueue.poll()
        if (descriptor == null) {
            if (writeCharacteristic == null) {
                fail("no write characteristic", terminal = false)
                return
            }
            writeReady.set(true)
            Logger.i(TAG, "notify enabled, ready")
            statusState.value = TransportStatus.Ready
            mainHandler.post(pollRssi)
            return
        }
        val started = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            when (gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)) {
                BluetoothStatusCodes.SUCCESS -> true
                else -> false
            }
        } else {
            @Suppress("DEPRECATION")
            descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            @Suppress("DEPRECATION")
            gatt.writeDescriptor(descriptor)
        }
        if (!started) {
            fail("ccc enqueue failed", terminal = false)
        }
    }

    @SuppressLint("MissingPermission")
    private fun fail(message: String, terminal: Boolean) {
        if (!open.compareAndSet(true, false)) return
        Logger.e(TAG, "fail $message terminal=$terminal")
        writeReady.set(false)
        mainHandler.removeCallbacks(pollRssi)
        rssiState.value = null
        ackGate.fail(IllegalStateException(message))
        statusState.value = if (terminal) {
            TransportStatus.Disconnected(message)
        } else {
            TransportStatus.Failed(message)
        }
        disconnectAndClose(gatt)
    }

    @SuppressLint("MissingPermission")
    private fun disconnectAndClose(current: BluetoothGatt?) {
        if (current == null) {
            markClosed()
            return
        }
        try {
            current.disconnect()
        } catch (_: Exception) {
        }
        mainHandler.postDelayed({ closeGatt(current) }, CLOSE_FALLBACK_MS)
    }

    private fun closeGatt(current: BluetoothGatt) {
        try {
            current.close()
        } catch (_: Exception) {
        }
        markClosed()
    }

    private fun markClosed() {
        closed.complete(Unit)
    }

    private fun usesNoResponse(characteristic: BluetoothGattCharacteristic): Boolean {
        val props = characteristic.properties
        return props and BluetoothGattCharacteristic.PROPERTY_WRITE == 0 &&
            props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0
    }

    private fun propsLabel(props: Int): String {
        val names = buildList {
            if (props and BluetoothGattCharacteristic.PROPERTY_READ != 0) add("read")
            if (props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0) add("writeNoResponse")
            if (props and BluetoothGattCharacteristic.PROPERTY_WRITE != 0) add("write")
            if (props and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0) add("notify")
            if (props and BluetoothGattCharacteristic.PROPERTY_INDICATE != 0) add("indicate")
        }
        return names.joinToString("|").ifEmpty { "none" }
    }

    private companion object {
        const val TAG = "Ble"
        const val WRITE_TIMEOUT_MS = 3_000L
        const val CLOSE_FALLBACK_MS = 400L
        const val RSSI_POLL_MS = 2_000L
        const val ATT_HEADER_BYTES = 3
        const val DEFAULT_ATT_PAYLOAD = 20
    }
}

private data class BoundGatt(
    val profileId: String,
    val notify: BluetoothGattCharacteristic,
    val write: BluetoothGattCharacteristic,
)

/**
 * 先 FFF0（FFF1 通知 / FFF2 写入；对不上时用该服务上任意 Notify + Write），
 * 再 8653000A（8653000B 通知 / 8653000C 写入）。
 */
private fun BluetoothGatt.bindChannels(pillow: Boolean): BoundGatt? {
    val views = services.orEmpty().map { service ->
        GattServiceView(
            uuid = service.uuid.toString(),
            characteristics = service.characteristics.orEmpty().map { characteristic ->
                val props = characteristic.properties
                GattCharacteristicView(
                    uuid = characteristic.uuid.toString(),
                    canNotify = (props and (BluetoothGattCharacteristic.PROPERTY_NOTIFY or BluetoothGattCharacteristic.PROPERTY_INDICATE)) != 0,
                    canWrite = (props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ||
                        (props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0,
                )
            },
        )
    }
    val binding = selectGattBinding(views, pillow) ?: return null
    val notify = characteristic(binding.notifyUuid) ?: return null
    val write = characteristic(binding.writeUuid) ?: return null
    return BoundGatt(binding.profileId, notify, write)
}

private fun BluetoothGatt.characteristic(uuid: String): BluetoothGattCharacteristic? {
    return services.orEmpty()
        .flatMap { it.characteristics.orEmpty() }
        .firstOrNull { it.uuid.toString().equals(uuid, ignoreCase = true) }
}

