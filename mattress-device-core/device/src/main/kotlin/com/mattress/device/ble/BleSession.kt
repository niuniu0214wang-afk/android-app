package com.mattress.device.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.Context
import com.mattress.device.ConnectionState
import com.mattress.device.FrameTrace
import com.mattress.device.LinkEvent
import com.mattress.device.TransportStatus
import com.mattress.device.internal.Epoch
import com.mattress.device.internal.LinkSignals
import com.mattress.device.protocol.DeviceEvent
import com.mattress.device.protocol.FrameAssembler
import com.mattress.device.protocol.FrameKind
import com.mattress.device.protocol.Logger
import com.mattress.device.protocol.MattressParser
import com.mattress.device.protocol.loggedPreview
import com.mattress.device.protocol.MattressTelemetry
import com.mattress.device.protocol.TelemetryReducer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BleSession(
    private val context: Context,
    private val parentScope: CoroutineScope,
    private val adapter: BluetoothAdapter?,
) {
    private val trace = FrameTrace()
    val frames = trace.frames
    private val signals = LinkSignals()
    private val epoch = Epoch()
    private val lock = Any()
    private val telemetryState = MutableStateFlow(MattressTelemetry())
    private val protocolEvents = MutableSharedFlow<DeviceEvent>(extraBufferCapacity = 64)

    private val rssiState = MutableStateFlow<Int?>(null)

    val connection: StateFlow<ConnectionState> = signals.connection
    val rssi: StateFlow<Int?> = rssiState.asStateFlow()
    val telemetry: StateFlow<MattressTelemetry> = telemetryState.asStateFlow()
    val events: SharedFlow<DeviceEvent> = protocolEvents.asSharedFlow()
    val linkEvents: SharedFlow<LinkEvent> = signals.linkEvents

    private var active: Active? = null

    private class Active(
        val epoch: Int,
        val address: String,
        val connection: BleConnection,
        val job: Job,
        val kind: FrameKind,
    )

    @SuppressLint("MissingPermission")
    fun connect(address: String, kind: FrameKind = FrameKind.Mattress) {
        val previous: Active?
        val issued: Int
        val connection: BleConnection
        val job: Job
        synchronized(lock) {
            previous = active
            retireLocked(reason = "replaced", byUser = false)
            telemetryState.value = MattressTelemetry()
            rssiState.value = null
            if (adapter == null) {
                Logger.e(TAG, "connect $address rejected: bluetooth unavailable")
                signals.publish(
                    ConnectionState.Failed(address, "bluetooth unavailable"),
                    LinkEvent.ConnectFailed(address, "bluetooth unavailable"),
                )
                return
            }
            if (!adapter.isEnabled) {
                Logger.e(TAG, "connect $address rejected: bluetooth disabled")
                signals.publish(
                    ConnectionState.Failed(address, "bluetooth disabled"),
                    LinkEvent.ConnectFailed(address, "bluetooth disabled"),
                )
                return
            }
            val device = try {
                adapter.getRemoteDevice(address)
            } catch (_: IllegalArgumentException) {
                null
            }
            if (device == null) {
                Logger.e(TAG, "connect $address rejected: invalid address")
                signals.publish(
                    ConnectionState.Failed(address, "invalid ble address"),
                    LinkEvent.ConnectFailed(address, "invalid ble address"),
                )
                return
            }
            issued = epoch.issue()
            Logger.i(TAG, "connecting $address")
            signals.publish(ConnectionState.Connecting(address), LinkEvent.Connecting(address))
            job = SupervisorJob(parentScope.coroutineContext[Job])
            connection = BleConnection(context, device, pillow = kind == FrameKind.Pillow)
            active = Active(issued, address, connection, job, kind)
        }
        val scope = CoroutineScope(parentScope.coroutineContext + job)
        scope.launch {
            connection.status.collect { status -> onStatus(issued, address, connection, status) }
        }
        scope.launch {
            connection.rssi.collect { value ->
                if (!epoch.matches(issued)) return@collect
                rssiState.value = value
            }
        }
        scope.launch {
            val assembler = FrameAssembler(kind)
            connection.incoming.collect { chunk ->
                if (!epoch.matches(issued)) return@collect
                for (frame in assembler.push(chunk)) {
                    trace.record(address, sent = false, bytes = frame)
                    val event = MattressParser.parse(kind, frame)
                    if (event == null) {
                        Logger.e(TAG, "unparsed ${frame.loggedPreview()}")
                        continue
                    }
                    protocolEvents.tryEmit(event)
                    telemetryState.update { TelemetryReducer.reduce(it, event) }
                }
            }
        }
        scope.launch {
            if (previous != null) {
                previous.connection.awaitClosed()
                delay(GATT_SETTLE_MS)
            }
            if (!epoch.matches(issued)) return@launch
            connection.open()
            delay(CONNECT_TIMEOUT_MS)
            failIfConnecting(issued, address, connection, "ble connect timeout")
        }
    }

    suspend fun send(command: ByteArray): Result<Unit> {
        val current = synchronized(lock) { active }
        if (current == null || signals.connection.value !is ConnectionState.Connected) {
            Logger.e(TAG, "send rejected, not connected bytes=${command.size}")
            val result = Result.failure<Unit>(IllegalStateException("ble not connected"))
            signals.emitSend(result, command.size)
            return result
        }
        val result = current.connection.send(command)
        if (result.isSuccess) trace.record(current.address, sent = true, bytes = command)
        signals.emitSend(result, command.size)
        return result
    }

    fun disconnect() {
        synchronized(lock) {
            retireLocked(reason = "disconnected by user", byUser = true)
            telemetryState.value = MattressTelemetry()
            rssiState.value = null
        }
    }

    private fun onStatus(
        issued: Int,
        address: String,
        connection: BleConnection,
        status: TransportStatus,
    ) {
        if (!epoch.matches(issued)) return
        when (status) {
            TransportStatus.Idle, TransportStatus.Connecting -> Unit
            TransportStatus.Ready -> {
                Logger.i(TAG, "ready $address")
                signals.publish(
                    ConnectionState.Connected(address),
                    LinkEvent.Connected(address),
                )
            }
            is TransportStatus.Failed -> {
                rssiState.value = null
                failIfConnecting(issued, address, connection, status.message)
            }
            is TransportStatus.Disconnected -> {
                rssiState.value = null
                if (!markTerminal(issued, signals.connection.value is ConnectionState.Connected)) return
                Logger.i(TAG, "disconnected $address ${status.message}")
                signals.publish(
                    ConnectionState.Disconnected(address, status.message),
                    LinkEvent.Disconnected(address, status.message, byUser = false),
                )
                finishActive(issued, connection)
            }
        }
    }

    private fun failIfConnecting(
        issued: Int,
        address: String,
        connection: BleConnection,
        message: String,
    ) {
        if (!markTerminal(issued, signals.connection.value is ConnectionState.Connecting)) return
        if (message == "ble connect timeout") {
            Logger.e(TAG, "connect timeout $address")
        }
        signals.publish(
            ConnectionState.Failed(address, message),
            LinkEvent.ConnectFailed(address, message),
        )
        finishActive(issued, connection)
    }

    private fun finishActive(issued: Int, connection: BleConnection) {
        synchronized(lock) {
            val current = active
            if (current != null && current.epoch == issued) {
                active = null
                connection.shutdown()
                current.job.cancel()
            } else {
                connection.shutdown()
            }
        }
    }

    private fun markTerminal(issued: Int, allowed: Boolean): Boolean {
        synchronized(epoch) {
            if (!epoch.matches(issued) || !allowed) return false
            epoch.bump()
            return true
        }
    }

    private fun retireLocked(reason: String, byUser: Boolean) {
        val previous = active
        active = null
        val wasLive = signals.connection.value is ConnectionState.Connecting ||
            signals.connection.value is ConnectionState.Connected
        epoch.bump()
        previous?.job?.cancel()
        previous?.connection?.shutdown()
        rssiState.value = null
        if (previous != null && wasLive) {
            Logger.i(TAG, "disconnect ${previous.address} $reason")
            signals.publish(
                ConnectionState.Disconnected(previous.address, reason),
                LinkEvent.Disconnected(previous.address, reason, byUser),
            )
        }
    }

    private companion object {
        const val TAG = "Ble"
        const val CONNECT_TIMEOUT_MS = 15_000L
        const val GATT_SETTLE_MS = 200L
    }
}

