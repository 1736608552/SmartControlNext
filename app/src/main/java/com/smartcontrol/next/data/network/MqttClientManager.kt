package com.smartcontrol.next.data.network

import com.smartcontrol.next.data.prefs.AppSettings
import com.smartcontrol.next.data.protocol.MqttConnectionStatus
import com.smartcontrol.next.data.protocol.MqttStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.eclipse.paho.client.mqttv3.IMqttActionListener
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.IMqttToken
import org.eclipse.paho.client.mqttv3.MqttAsyncClient
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import java.nio.charset.StandardCharsets

data class MqttIncomingMessage(
    val topic: String,
    val payload: String
)

class MqttClientManager(private val scope: CoroutineScope) {

    private val _status = MutableStateFlow(MqttStatus())
    val status: StateFlow<MqttStatus> = _status.asStateFlow()

    private val _messages = MutableSharedFlow<MqttIncomingMessage>(extraBufferCapacity = 128)
    val messages: SharedFlow<MqttIncomingMessage> = _messages.asSharedFlow()

    @Volatile
    private var client: MqttAsyncClient? = null

    @Volatile
    private var subscribedTopics: Set<String> = emptySet()

    @Volatile
    private var activeSettings: AppSettings? = null

    val isConnected: Boolean
        get() = client?.isConnected == true

    fun updateDesiredSubscriptions(topics: Set<String>) {
        val old = subscribedTopics
        subscribedTopics = topics
        val currentClient = client ?: return
        if (!currentClient.isConnected) return

        val toRemove = (old - topics).toTypedArray()
        val toAdd = (topics - old).toTypedArray()
        scope.launch(Dispatchers.IO) {
            runCatching {
                if (toRemove.isNotEmpty()) currentClient.unsubscribe(toRemove)
                if (toAdd.isNotEmpty()) currentClient.subscribe(toAdd, IntArray(toAdd.size) { 0 })
            }
        }
    }

    fun connect(settings: AppSettings, forceReconnect: Boolean = false) {
        if (!settings.isMqttConfigured) {
            disconnectInternal()
            _status.value = MqttStatus(
                MqttConnectionStatus.UNCONFIGURED,
                "未配置 MQTT 服务器"
            )
            return
        }

        if (!forceReconnect && activeSettings == settings && client?.isConnected == true) {
            return
        }

        activeSettings = settings
        scope.launch(Dispatchers.IO) {
            disconnectInternal()
            _status.value = MqttStatus(
                MqttConnectionStatus.CONNECTING,
                "正在连接 ${settings.mqttHost}:${settings.mqttPort}"
            )
            try {
                val mqttClient = MqttAsyncClient(
                    settings.brokerUri,
                    settings.mqttClientId,
                    MemoryPersistence()
                )
                mqttClient.setCallback(object : MqttCallbackExtended {
                    override fun connectComplete(reconnect: Boolean, serverURI: String?) {
                        if (client !== mqttClient) return
                        _status.value = MqttStatus(
                            MqttConnectionStatus.CONNECTED,
                            if (reconnect) "已重新连接" else "已连接"
                        )
                        resubscribeAll(mqttClient)
                    }

                    override fun connectionLost(cause: Throwable?) {
                        if (client !== mqttClient) return
                        _status.value = MqttStatus(
                            MqttConnectionStatus.DISCONNECTED,
                            formatMqttError(cause)
                        )
                    }

                    override fun messageArrived(topic: String, message: MqttMessage) {
                        if (client !== mqttClient) return
                        val payload = String(message.payload, StandardCharsets.UTF_8)
                        _messages.tryEmit(MqttIncomingMessage(topic, payload))
                    }

                    override fun deliveryComplete(token: IMqttDeliveryToken?) = Unit
                })

                val options = MqttConnectOptions().apply {
                    isCleanSession = true
                    isAutomaticReconnect = true
                    connectionTimeout = 8
                    keepAliveInterval = 30
                    if (settings.mqttUser.isNotBlank()) userName = settings.mqttUser
                    if (settings.mqttPassword.isNotBlank()) {
                        password = settings.mqttPassword.toCharArray()
                    }
                }

                client = mqttClient
                mqttClient.connect(options, null, object : IMqttActionListener {
                    override fun onSuccess(asyncActionToken: IMqttToken?) {
                        if (client !== mqttClient) return
                        _status.value = MqttStatus(MqttConnectionStatus.CONNECTED, "已连接")
                        resubscribeAll(mqttClient)
                    }

                    override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) {
                        if (client !== mqttClient) return
                        _status.value = MqttStatus(
                            MqttConnectionStatus.ERROR,
                            formatMqttError(exception)
                        )
                    }
                })
            } catch (e: Exception) {
                _status.value = MqttStatus(
                    MqttConnectionStatus.ERROR,
                    formatMqttError(e)
                )
            }
        }
    }

    private fun formatMqttError(error: Throwable?): String {
        if (error == null) return "连接已断开，等待重连"
        if (error is org.eclipse.paho.client.mqttv3.MqttException) {
            val causeMsg = error.cause?.localizedMessage ?: error.cause?.message
            val detail = when (error.reasonCode) {
                1 -> "协议版本不兼容 (1)"
                2 -> "Client ID 被拒绝 (2)"
                3 -> "服务器不可用 (3)"
                4, 5 -> "用户名或密码错误 (${error.reasonCode})"
                32103 -> "无法连接服务器，请检查地址/端口或是否误开 TLS (32103)"
                32109 -> "连接已断开 (32109)"
                32000 -> "连接超时 (32000)"
                else -> "错误码 ${error.reasonCode}"
            }
            return if (!causeMsg.isNullOrBlank()) "$detail：$causeMsg" else detail
        }
        return error.localizedMessage ?: error.javaClass.simpleName
    }

    private fun resubscribeAll(mqttClient: MqttAsyncClient) {
        val topics = subscribedTopics.toTypedArray()
        if (topics.isEmpty() || !mqttClient.isConnected) return
        runCatching {
            mqttClient.subscribe(topics, IntArray(topics.size) { 0 })
        }
    }

    fun publish(topic: String, payload: String, retained: Boolean = false): Boolean {
        val mqttClient = client ?: return false
        if (!mqttClient.isConnected) return false
        return runCatching {
            val message = MqttMessage(payload.toByteArray(StandardCharsets.UTF_8)).apply {
                qos = 0
                isRetained = retained
            }
            mqttClient.publish(topic, message)
            true
        }.getOrDefault(false)
    }

    fun disconnect() {
        scope.launch(Dispatchers.IO) {
            disconnectInternal()
            _status.value = MqttStatus(MqttConnectionStatus.DISCONNECTED, "已手动断开")
        }
    }

    private fun disconnectInternal() {
        val existing = client
        client = null
        if (existing != null) {
            runCatching { existing.setCallback(null) }
            runCatching {
                if (existing.isConnected) existing.disconnectForcibly(500, 500)
            }
            runCatching { existing.close() }
        }
    }
}
