package com.mattress.device.mqtt

import com.mattress.device.ConnectionState
import com.mattress.device.FrameTrace
import com.mattress.device.LinkEvent
import com.mattress.device.MqttLinkState
import com.mattress.device.TransportStatus
import com.mattress.device.internal.Epoch
import com.mattress.device.internal.LinkSignals
import com.mattress.device.protocol.DeviceEvent
import com.mattress.device.protocol.FrameKind
import com.mattress.device.protocol.MattressParser
import com.mattress.device.protocol.MattressTelemetry
import com.mattress.device.protocol.TelemetryReducer
import com.mattress.device.protocol.toFrameBytes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MqttSession(
    parentScope: CoroutineScope,
    private val topics: MqttTopicLayout = MqttTopicLayout.Default,
) {
    private val trace = FrameTrace()
    val frames = trace.frames
    private val signals = LinkSignals()
    private val epoch = Epoch()
    private val lock = Any()
    private val presence = MutableStateFlow<Boolean?>(null)
    private val loggedOut = MutableStateFlow<DeviceEvent.SessionLoggedOut?>(null)
    private val telemetryState = MutableStateFlow(MattressTelemetry())
    private val protocolEvents = MutableSharedFlow<DeviceEvent>(extraBufferCapacity = 64)
    private val otaMessagesFlow = MutableSharedFlow<ByteArray>(extraBufferCapacity = 32)
    private val scope = CoroutineScope(parentScope.coroutineContext + SupervisorJob(parentScope.coroutineContext[Job]))

    val link: StateFlow<MqttLinkState> = combine(
        signals.connection,
        presence,
        loggedOut,
    ) { connection, online, session ->
        MqttLinkState(connection, online, session)
    }.stateIn(scope, SharingStarted.Eagerly, MqttLinkState())

    val telemetry: StateFlow<MattressTelemetry> = telemetryState.asStateFlow()
    val events: SharedFlow<DeviceEvent> = protocolEvents.asSharedFlow()
    /** Raw JSON status messages published by the controller on its OTA topic. */
    val otaMessages: SharedFlow<ByteArray> = otaMessagesFlow.asSharedFlow()
    val linkEvents: SharedFlow<LinkEvent> = signals.linkEvents

    private var active: Active? = null

    private class Active(
        val epoch: Int,
        val mac: String,
        val connection: MqttConnection,
        val job: Job,
        val kind: FrameKind,
    )

    fun connect(mac: String, auth: MqttAuth, kind: FrameKind = FrameKind.Mattress) {
        val issued: Int
        val connection: MqttConnection
        val job: Job
        val child: CoroutineScope
        synchronized(lock) {
            retireLocked(reason = "replaced", byUser = false)
            presence.value = null
            loggedOut.value = null
            telemetryState.value = MattressTelemetry()
            issued = epoch.issue()
            signals.publish(ConnectionState.Connecting(mac), LinkEvent.Connecting(mac))
            job = SupervisorJob(scope.coroutineContext[Job])
            child = CoroutineScope(scope.coroutineContext + job)
            connection = MqttConnection(mac, auth, topics, child)
            active = Active(issued, mac, connection, job, kind)
        }
        child.launch {
            connection.status.collect { status -> onStatus(issued, mac, connection, status) }
        }
        child.launch {
            connection.telemetry.collect { bytes ->
                if (!epoch.matches(issued)) return@collect
                val frame = bytes.toFrameBytes()
                trace.record(mac, sent = false, bytes = frame)
                val event = MattressParser.parse(kind, frame) ?: return@collect
                protocolEvents.tryEmit(event)
                telemetryState.update { TelemetryReducer.reduce(it, event) }
            }
        }
        child.launch {
            connection.ota.collect { bytes ->
                if (!epoch.matches(issued)) return@collect
                otaMessagesFlow.tryEmit(bytes)
            }
        }
        child.launch {
            connection.presence.collect { payload ->
                if (!epoch.matches(issued)) return@collect
                val event = MattressParser.parsePresencePayload(payload.toString(Charsets.UTF_8)) ?: return@collect
                protocolEvents.tryEmit(event)
                presence.value = event.online
            }
        }
        child.launch {
            connection.session.collect { payload ->
                if (!epoch.matches(issued)) return@collect
                val event = MattressParser.parseSessionPayload(payload.toString(Charsets.UTF_8)) ?: return@collect
                loggedOut.value = event
                protocolEvents.tryEmit(event)
            }
        }
        child.launch(Dispatchers.IO) { connection.open() }
    }

    suspend fun send(command: ByteArray): Result<Unit> {
        val current = synchronized(lock) { active }
        if (current == null || signals.connection.value !is ConnectionState.Connected) {
            val result = Result.failure<Unit>(IllegalStateException("mqtt not connected"))
            signals.emitSend(result, command.size)
            return result
        }
        val result = current.connection.send(command)
        if (result.isSuccess) trace.record(current.mac, sent = true, bytes = command)
        signals.emitSend(result, command.size)
        return result
    }

    suspend fun sendOta(command: ByteArray): Result<Unit> {
        val current = synchronized(lock) { active?.connection }
        if (current == null || signals.connection.value !is ConnectionState.Connected) {
            val result = Result.failure<Unit>(IllegalStateException("mqtt not connected"))
            signals.emitSend(result, command.size)
            return result
        }
        val result = current.sendOta(command)
        signals.emitSend(result, command.size)
        return result
    }

    fun disconnect() {
        synchronized(lock) {
            retireLocked(reason = "disconnected by user", byUser = true)
            presence.value = null
            loggedOut.value = null
            telemetryState.value = MattressTelemetry()
        }
    }

    private fun onStatus(
        issued: Int,
        mac: String,
        connection: MqttConnection,
        status: TransportStatus,
    ) {
        if (!epoch.matches(issued)) return
        when (status) {
            TransportStatus.Idle, TransportStatus.Connecting -> Unit
            TransportStatus.Ready -> {
                if (signals.connection.value is ConnectionState.Connected) return
                signals.publish(ConnectionState.Connected(mac), LinkEvent.Connected(mac))
            }
            is TransportStatus.Failed -> {
                if (!markIf(issued) { signals.connection.value is ConnectionState.Connecting }) return
                signals.publish(
                    ConnectionState.Failed(mac, status.message),
                    LinkEvent.ConnectFailed(mac, status.message),
                )
                finishActive(issued, connection)
            }
            is TransportStatus.Disconnected -> {
                if (signals.connection.value !is ConnectionState.Connected) return
                signals.publish(
                    ConnectionState.Disconnected(mac, status.message),
                    LinkEvent.Disconnected(mac, status.message, byUser = false),
                )
                if (!connection.isOpen()) {
                    finishActive(issued, connection)
                }
            }
        }
    }

    private fun finishActive(issued: Int, connection: MqttConnection) {
        synchronized(lock) {
            val current = active
            if (current != null && current.epoch == issued) {
                active = null
                current.connection.shutdown()
                current.job.cancel()
            } else {
                connection.shutdown()
            }
        }
    }

    private fun markIf(issued: Int, allowed: () -> Boolean): Boolean {
        synchronized(epoch) {
            if (!epoch.matches(issued) || !allowed()) return false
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
        if (previous != null && wasLive) {
            signals.publish(
                ConnectionState.Disconnected(previous.mac, reason),
                LinkEvent.Disconnected(previous.mac, reason, byUser),
            )
        }
    }
}
