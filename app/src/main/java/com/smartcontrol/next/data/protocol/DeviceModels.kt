package com.smartcontrol.next.data.protocol

data class PlugTask(
    val index: Int,
    val hour: Int = 8,
    val minute: Int = 0,
    val repeatMask: Int = 0, // bit0 = Mon ... bit6 = Sun, 0 = once, 127 = everyday
    val action: Int = 1,     // 1 = on, 0 = off
    val enabled: Boolean = false
) {
    val isEveryday: Boolean get() = (repeatMask and 0x7F) == 0x7F
    val isOnce: Boolean get() = (repeatMask and 0x7F) == 0

    fun formattedTime(): String = "%02d:%02d".format(hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    fun repeatSummary(): String = when {
        isOnce -> "单次"
        isEveryday -> "每天"
        (repeatMask and 0x7F) == 0b0011111 -> "工作日"
        (repeatMask and 0x7F) == 0b1100000 -> "周末"
        else -> {
            val labels = listOf("一", "二", "三", "四", "五", "六", "日")
            val active = labels.filterIndexed { idx, _ -> (repeatMask and (1 shl idx)) != 0 }
            "周" + active.joinToString("、")
        }
    }
}

data class PlugChannel(
    val index: Int,
    val name: String,
    val isOn: Boolean = false,
    val tasks: List<PlugTask> = emptyList()
)

data class DeviceRuntimeState(
    val mac: String,
    val online: Boolean = false,
    val lastSeenMs: Long = 0L,
    val lastTransport: TransportKind = TransportKind.NONE,
    val firmwareVersion: String? = null,
    val ssid: String? = null,
    val powerWatts: Double? = null,
    val powerError: Boolean = false,
    val voltageVolts: Double? = null,
    val currentAmps: Double? = null,
    val totalTimeSeconds: Long? = null,
    val ledLock: Boolean? = null,
    val childLock: Boolean? = null,
    val reportIntervalSeconds: Int? = null,
    val powerCalibration: Double? = null,
    val isActivated: Boolean? = null,
    val otaProgress: Int? = null,
    val singleSwitchOn: Boolean = false,
    val plugs: Map<Int, PlugChannel> = emptyMap(),
    val singleTasks: List<PlugTask> = emptyList(),
    val statusNote: String? = null
)

enum class TransportKind {
    NONE, MQTT, UDP, DEMO
}

data class DiscoveredDevice(
    val mac: String,
    val name: String,
    val type: DeviceType,
    val ip: String
)

data class PowerPoint(
    val timestampMs: Long,
    val powerWatts: Double
)

enum class MqttConnectionStatus {
    UNCONFIGURED, DISCONNECTED, CONNECTING, CONNECTED, ERROR
}

data class MqttStatus(
    val status: MqttConnectionStatus = MqttConnectionStatus.UNCONFIGURED,
    val detail: String = "未配置 MQTT 服务器"
)
