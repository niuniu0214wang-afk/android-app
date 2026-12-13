package com.mattress.device.mqtt

import com.mattress.device.TransportStatus
import com.mattress.device.protocol.Logger
import com.mattress.device.internal.CompletionAcks
import com.mattress.device.protocol.loggedPreview
import com.mattress.device.protocol.preview
import com.mattress.device.protocol.toHexAscii
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.IMqttToken
import org.eclipse.paho.client.mqttv3.MqttAsyncClient
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * 一次连接一个实例。失败只写 [status]，不向外抛，避免会话层再报一次。
 *
 * 不使用已停更的 Paho Android `MqttService`。保活/切后台由 App 的前台服务负责。
 * 断线后由 Paho 的 automaticReconnect 重连，这里不再听系统网络。
 */
class MqttConnection(
    private val mac: String,
    private val auth: MqttAuth,
    private val topics: MqttTopicLayout = MqttTopicLayout.Default,
    private val scope: CoroutineScope,
) {
    private val telemetryFlow = MutableSharedFlow<ByteArray>(
        extraBufferCapacity = 32,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private val presenceFlow = MutableSharedFlow<ByteArray>(
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private val otaFlow = MutableSharedFlow<ByteArray>(
        extraBufferCapacity = 32,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private val sessionFlow = MutableSharedFlow<ByteArray>(
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private val statusState = MutableStateFlow<TransportStatus>(TransportStatus.Idle)
    private val acks = CompletionAcks<IMqttDeliveryToken>()
    private val open = AtomicBoolean(true)
    private val clientRef = AtomicReference<MqttAsyncClient?>(null)
    private val inFlight = AtomicReference<MqttAsyncClient?>(null)

    val telemetry: SharedFlow<ByteArray> = telemetryFlow.asSharedFlow()
    val presence: SharedFlow<ByteArray> = presenceFlow.asSharedFlow()
    val ota: SharedFlow<ByteArray> = otaFlow.asSharedFlow()
    val session: SharedFlow<ByteArray> = sessionFlow.asSharedFlow()
    val status: StateFlow<TransportStatus> = statusState.asStateFlow()

    fun isOpen(): Boolean = open.get()

    fun open() {
        if (!open.get()) return
        if (auth.brokerUri.startsWith("tcp://", ignoreCase = true) && !auth.allowCleartext) {
            statusState.value = TransportStatus.Failed(
                "cleartext mqtt refused; use ssl:// or set allowCleartext",
            )
            return
        }
        statusState.value = TransportStatus.Connecting
        Logger.i(TAG, "connecting ${auth.brokerUri} clientId=${auth.clientId} user=${auth.username}")
        val mqtt = try {
            MqttAsyncClient(auth.brokerUri, auth.clientId, MemoryPersistence())
        } catch (t: Throwable) {
            if (open.get()) {
                statusState.value = TransportStatus.Failed(t.message ?: "mqtt client create failed")
            }
            return
        }
        inFlight.set(mqtt)
        val sessionTopic = auth.userId?.takeIf { it.isNotBlank() }?.let(topics::sessionTopic)
        val telemetryTopic = topics.telemetryTopic(mac)
        val otaTopic = topics.otaTopic(mac)
        val presenceTopic = topics.presenceTopic(mac)
        val subscriptions = listOfNotNull(sessionTopic, telemetryTopic, otaTopic, presenceTopic)
        mqtt.setCallback(object : MqttCallbackExtended {
            override fun connectComplete(reconnect: Boolean, serverURI: String?) {
                if (!open.get() || !reconnect) return
                scope.launch(Dispatchers.IO) {
                    onReconnect(mqtt, subscriptions)
                }
            }

            override fun connectionLost(cause: Throwable?) {
                if (!open.get()) return
                acks.failAll(IllegalStateException("mqtt connection lost"))
                statusState.value = TransportStatus.Disconnected(cause?.message ?: "connection lost")
                if (!auth.automaticReconnect) {
                    teardownAfterLoss()
                }
            }

            override fun messageArrived(topic: String?, message: MqttMessage?) {
                val payload = message?.payload?.copyOf() ?: return
                logInbound(topic, payload)
                when (topic) {
                    telemetryTopic -> telemetryFlow.tryEmit(payload)
                    otaTopic -> otaFlow.tryEmit(payload)
                    presenceTopic -> presenceFlow.tryEmit(payload)
                    sessionTopic -> if (sessionTopic != null) sessionFlow.tryEmit(payload)
                }
            }

            override fun deliveryComplete(token: IMqttDeliveryToken?) {
                token ?: return
                acks.onComplete(token)
            }
        })
        val options = MqttConnectOptions().apply {
            isCleanSession = auth.cleanSession
            userName = auth.username
            password = auth.password.toCharArray()
            keepAliveInterval = auth.keepAliveSeconds
            isAutomaticReconnect = auth.automaticReconnect
            connectionTimeout = auth.connectTimeoutSeconds
        }
        try {
            if (!stillOpen(mqtt)) return
            mqtt.connect(options).waitForCompletion(auth.connectTimeoutSeconds * 1000L)
            if (!stillOpen(mqtt)) return
            Logger.i(TAG, "connected ${auth.brokerUri} clientId=${auth.clientId}")
            subscriptions.forEach { topic ->
                try {
                    subscribeOne(mqtt, topic)
                } catch (t: Throwable) {
                    Logger.e(TAG, "subscribe failed topic=$topic ${t.message}")
                    throw t
                }
            }
            if (!stillOpen(mqtt)) return
            clientRef.set(mqtt)
            inFlight.compareAndSet(mqtt, null)
            if (mqtt.isConnected && open.get()) {
                statusState.value = TransportStatus.Ready
            }
        } catch (t: Throwable) {
            Logger.e(TAG, "connect failed ${t.message}")
            release(mqtt)
            if (open.get()) {
                statusState.value = TransportStatus.Failed(t.message ?: "mqtt connect failed")
            }
        }
    }

    suspend fun send(payload: ByteArray): Result<Unit> = publish(topics.commandTopic(mac), payload)

    suspend fun sendOta(payload: ByteArray): Result<Unit> = publish(topics.otaCommandTopic(mac), payload)

    private suspend fun publish(topic: String, payload: ByteArray): Result<Unit> {
        val mqtt = clientRef.get()
        if (!open.get() || mqtt == null || !mqtt.isConnected) {
            return Result.failure(IllegalStateException("mqtt not connected"))
        }
        val body = when (auth.payloadFormat) {
            MqttPayloadFormat.HEX_ASCII -> payload.toHexAscii()
            MqttPayloadFormat.BINARY -> payload
        }
        val ack = CompletableDeferred<Result<Unit>>()
        val func = payload.getOrNull(2)?.toInt()?.and(0xFF)
        val detail = payload.loggedPreview()
        Logger.i(
            TAG,
            "publish topic=$topic func=${func?.let { "0x%02X".format(it) } ?: "-"} bytes=${payload.size} payload=$detail",
        )
        val token = try {
            mqtt.publish(topic, MqttMessage(body).apply { qos = 1 })
        } catch (t: Throwable) {
            Logger.e(TAG, "publish failed topic=$topic ${t.message}")
            return Result.failure(t)
        }
        acks.observe(token, ack, alreadyDone = token.isComplete)
        val result = withTimeoutOrNull(PUBLISH_TIMEOUT_MS) { ack.await() }
        if (result != null) {
            result.onFailure { Logger.e(TAG, "publish failed topic=$topic ${it.message}") }
            return result
        }
        if (ack.isCompleted) return ack.getCompletion()
        acks.abandon(token)
        return if (ack.isCompleted) ack.getCompletion()
        else {
            Logger.e(TAG, "publish timeout topic=$topic")
            Result.failure(IllegalStateException("mqtt publish timeout"))
        }
    }

    fun shutdown() {
        if (!open.compareAndSet(true, false)) return
        acks.failAll(IllegalStateException("mqtt closed"))
        closeAway(clientRef.getAndSet(null), inFlight.getAndSet(null))
    }

    private fun teardownAfterLoss() {
        if (!open.compareAndSet(true, false)) return
        closeAway(clientRef.getAndSet(null), inFlight.getAndSet(null))
    }

    /** socket 关闭可能卡住。从主线程进来的 shutdown 不能在这里等。 */
    private fun closeAway(current: MqttAsyncClient?, starting: MqttAsyncClient?) {
        if (current == null && starting == null) return
        closeExecutor.execute {
            closeQuietly(current)
            if (starting !== current) closeQuietly(starting)
        }
    }

    private fun stillOpen(mqtt: MqttAsyncClient): Boolean {
        if (open.get()) return true
        release(mqtt)
        return false
    }

    private fun release(mqtt: MqttAsyncClient) {
        inFlight.compareAndSet(mqtt, null)
        if (clientRef.get() === mqtt) clientRef.set(null)
        closeAway(mqtt, null)
    }

    private fun onReconnect(
        mqtt: MqttAsyncClient,
        subscriptions: List<String>,
    ) {
        if (!open.get()) return
        try {
            subscriptions.forEach { subscribeIgnoringExisting(mqtt, it) }
        } catch (t: Throwable) {
            if (!open.get()) return
            statusState.value = TransportStatus.Disconnected(t.message ?: "mqtt resubscribe failed")
            return
        }
        if (open.get() && mqtt.isConnected) {
            statusState.value = TransportStatus.Ready
        }
    }

    private fun subscribeOne(mqtt: MqttAsyncClient, topic: String) {
        val token: IMqttToken = mqtt.subscribe(topic, 1)
        token.waitForCompletion(SUBSCRIBE_TIMEOUT_MS)
        val granted = token.grantedQos?.firstOrNull()
        if (granted == null || granted == 0x80) {
            throw SubscribeRejectedException(topic, granted ?: -1)
        }
        Logger.i(TAG, "subscribe ok topic=$topic qos=$granted")
    }

    private fun subscribeIgnoringExisting(mqtt: MqttAsyncClient, topic: String) {
        try {
            subscribeOne(mqtt, topic)
        } catch (t: SubscribeRejectedException) {
            Logger.e(TAG, t.message ?: "subscribe rejected")
            throw t
        } catch (t: Throwable) {
            Logger.e(TAG, "subscribe failed topic=$topic ${t.message}")
            if (!mqtt.isConnected) throw t
        }
    }

    private fun closeQuietly(mqtt: MqttAsyncClient?) {
        if (mqtt == null) return
        try {
            // 单参数 disconnectForcibly(timeout) 实际是 quiesce(30秒) 再等断开包。
            // 还有没完成的 connect token 时，调用线程会停在 quiesceLock.wait。
            // 返回列表时 disConnectAll 在主线程，这一等就是 ANR。
            mqtt.disconnectForcibly(0L, QUIET_DISCONNECT_MS, false)
        } catch (_: Exception) {
        }
        try {
            mqtt.close()
        } catch (_: Exception) {
        }
    }

    private class SubscribeRejectedException(topic: String, granted: Int) :
        IllegalStateException("subscribe rejected topic=$topic granted=$granted")

    private val inboundLog = InboundLogGate()

    private fun logInbound(topic: String?, payload: ByteArray) {
        val skipped = inboundLog.admit(inboundFunction(payload)) ?: return
        val omitted = if (skipped > 0) " skipped=$skipped" else ""
        Logger.i(TAG, "message topic=$topic bytes=${payload.size} payload=${payload.preview()}$omitted")
    }

    private companion object {
        const val TAG = "Mqtt"
        const val PUBLISH_TIMEOUT_MS = 5_000L
        const val SUBSCRIBE_TIMEOUT_MS = 5_000L
        const val QUIET_DISCONNECT_MS = 200L
        val closeExecutor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "mqtt-close").apply { isDaemon = true }
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun <T> CompletableDeferred<T>.getCompletion(): T = getCompleted()
