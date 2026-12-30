package com.smartcontrol.next.data

import com.smartcontrol.next.data.db.AppDatabase
import com.smartcontrol.next.data.db.DeviceEntity
import com.smartcontrol.next.data.db.PowerSampleEntity
import com.smartcontrol.next.data.network.MqttClientManager
import com.smartcontrol.next.data.network.UdpLanClient
import com.smartcontrol.next.data.prefs.AppSettings
import com.smartcontrol.next.data.prefs.SettingsStore
import com.smartcontrol.next.data.prefs.ThemeMode
import com.smartcontrol.next.data.protocol.DeviceRuntimeState
import com.smartcontrol.next.data.protocol.DeviceType
import com.smartcontrol.next.data.protocol.DiscoveredDevice
import com.smartcontrol.next.data.protocol.MqttStatus
import com.smartcontrol.next.data.protocol.PlugChannel
import com.smartcontrol.next.data.protocol.PlugTask
import com.smartcontrol.next.data.protocol.PowerPoint
import com.smartcontrol.next.data.protocol.ProtocolCodec
import com.smartcontrol.next.data.protocol.TransportKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.sin

class SmartControlRepository(
    private val database: AppDatabase,
    private val settingsStore: SettingsStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val deviceDao = database.deviceDao()
    private val sampleDao = database.powerSampleDao()
    private val mqttManager = MqttClientManager(scope)
    private val udpClient = UdpLanClient(scope)

    val devicesFlow: Flow<List<DeviceEntity>> = deviceDao.observeAll()
    val settingsFlow: Flow<AppSettings> = settingsStore.settingsFlow
    val mqttStatus: StateFlow<MqttStatus> = mqttManager.status

    private val _runtimeStates = MutableStateFlow<Map<String, DeviceRuntimeState>>(emptyMap())
    val runtimeStates: StateFlow<Map<String, DeviceRuntimeState>> = _runtimeStates.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<DiscoveredDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<DiscoveredDevice>> = _discoveredDevices.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    @Volatile
    private var cachedDevices: List<DeviceEntity> = emptyList()

    private val lastSavedSample = mutableMapOf<String, Pair<Long, Double>>()

    init {
        udpClient.startListening()

        scope.launch {
            val sevenDaysAgo = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
            runCatching { sampleDao.deleteOlderThan(sevenDaysAgo) }
        }

        scope.launch {
            devicesFlow.collect { list ->
                cachedDevices = list
                val topics = list
                    .filter { !it.isDemo }
                    .flatMap { DeviceType.fromCode(it.typeCode).subscribeTopics(it.mac) }
                    .toSet()
                mqttManager.updateDesiredSubscriptions(topics)

                _runtimeStates.update { current ->
                    val next = current.toMutableMap()
                    for (entity in list) {
                        if (entity.mac !in next) {
                            next[entity.mac] = initialRuntimeState(entity)
                        }
                    }
                    next
                }
            }
        }

        scope.launch {
            settingsFlow.collect { settings ->
                if (settings.isMqttConfigured) {
                    mqttManager.connect(settings)
                }
            }
        }

        scope.launch {
            mqttManager.messages.collect { incoming ->
                handleIncomingMessage(
                    ip = null,
                    topic = incoming.topic,
                    payload = incoming.payload,
                    transport = TransportKind.MQTT
                )
            }
        }

        scope.launch {
            udpClient.packets.collect { packet ->
                ProtocolCodec.parseDiscoveredDevice(packet.ip, packet.payload)?.let { discovered ->
                    if (cachedDevices.none { it.mac == discovered.mac }) {
                        _discoveredDevices.update { list ->
                            if (list.any { it.mac == discovered.mac }) list else list + discovered
                        }
                    }
                }
                handleIncomingMessage(
                    ip = packet.ip,
                    topic = null,
                    payload = packet.payload,
                    transport = TransportKind.UDP
                )
            }
        }

        // Gentle live waveform ticker for demo devices only
        scope.launch {
            var tick = 0
            while (true) {
                delay(3000)
                tick++
                val demoDevices = cachedDevices.filter { it.isDemo }
                if (demoDevices.isEmpty()) continue
                val now = System.currentTimeMillis()
                demoDevices.forEach { entity ->
                    val type = DeviceType.fromCode(entity.typeCode)
                    if (!type.supportsPower) return@forEach
                    val state = _runtimeStates.value[entity.mac] ?: return@forEach
                    val activeCount = state.plugs.values.count { it.isOn }
                    val newPower = if (activeCount == 0) {
                        0.4
                    } else {
                        val base = when (type) {
                            DeviceType.TC1 -> activeCount * 28.5
                            DeviceType.DC1 -> activeCount * 36.0
                            else -> 12.0
                        }
                        val wave = sin((tick + entity.typeCode) * 0.65) * 4.2
                        ((base + wave).coerceAtLeast(0.5) * 10).toInt() / 10.0
                    }
                    _runtimeStates.update { map ->
                        val cur = map[entity.mac] ?: return@update map
                        val next = cur.copy(
                            powerWatts = newPower,
                            voltageVolts = if (type.supportsVoltageCurrent) {
                                ((221.0 + sin(tick * 0.4) * 1.6) * 10).toInt() / 10.0
                            } else cur.voltageVolts,
                            currentAmps = if (type.supportsVoltageCurrent) {
                                ((newPower / 221.0) * 100).toInt() / 100.0
                            } else cur.currentAmps,
                            totalTimeSeconds = (cur.totalTimeSeconds ?: 0L) + 3L,
                            lastSeenMs = now
                        )
                        map + (entity.mac to next)
                    }
                    recordPowerSample(entity.mac, newPower, now)
                }
            }
        }
    }

    private fun initialRuntimeState(entity: DeviceEntity): DeviceRuntimeState {
        val type = DeviceType.fromCode(entity.typeCode)
        val plugs = (0 until type.plugCount).associateWith { idx ->
            PlugChannel(index = idx, name = ProtocolCodec.defaultPlugName(type, idx))
        }
        return DeviceRuntimeState(
            mac = entity.mac,
            online = entity.isDemo,
            lastTransport = if (entity.isDemo) TransportKind.DEMO else TransportKind.NONE,
            plugs = plugs
        )
    }

    private fun handleIncomingMessage(
        ip: String?,
        topic: String?,
        payload: String,
        transport: TransportKind
    ) {
        val now = System.currentTimeMillis()
        val targetDevice = when {
            topic != null -> cachedDevices.firstOrNull { topic.contains("/${it.mac}/") }
            else -> {
                val regex = Regex("\"mac\"\\s*:\\s*\"([0-9a-fA-F:]+)\"")
                val mac = regex.find(payload)?.groupValues?.get(1)?.let(ProtocolCodec::normalizeMac)
                cachedDevices.firstOrNull { it.mac == mac }
            }
        } ?: return

        val type = DeviceType.fromCode(targetDevice.typeCode)
        val current = _runtimeStates.value[targetDevice.mac] ?: initialRuntimeState(targetDevice)
        val updated = ProtocolCodec.parseIncomingState(current, type, transport, topic, payload, now)
            ?: return

        _runtimeStates.update { it + (targetDevice.mac to updated) }
        updated.statusNote?.let { _notice.value = it }

        val power = updated.powerWatts
        if (power != null && !updated.powerError) {
            scope.launch { recordPowerSample(targetDevice.mac, power, now) }
        }
    }

    private suspend fun recordPowerSample(mac: String, powerWatts: Double, nowMs: Long) {
        val prev = lastSavedSample[mac]
        if (prev != null && nowMs - prev.first < 3000L && abs(powerWatts - prev.second) < 0.5) {
            return
        }
        lastSavedSample[mac] = nowMs to powerWatts
        runCatching {
            sampleDao.insert(PowerSampleEntity(mac = mac, timestampMs = nowMs, powerWatts = powerWatts))
        }
    }

    fun observeTodayPowerSamples(mac: String): Flow<List<PowerPoint>> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return sampleDao.observeSince(mac, cal.timeInMillis).map { list ->
            list.map { PowerPoint(it.timestampMs, it.powerWatts) }
        }
    }

    fun clearNotice() {
        _notice.value = null
    }

    private fun emitNotice(msg: String) {
        _notice.value = msg
    }

    fun reconnectMqtt() {
        scope.launch {
            val s = settingsFlow.first()
            mqttManager.connect(s, forceReconnect = true)
        }
    }

    suspend fun saveMqttSettings(
        host: String,
        port: Int,
        useTls: Boolean,
        user: String,
        password: String,
        clientId: String
    ) {
        settingsStore.saveMqtt(host, port, useTls, user, password, clientId)
        emitNotice("已保存 MQTT 配置")
    }

    suspend fun saveAppearance(themeMode: ThemeMode, dynamicColor: Boolean) {
        settingsStore.saveAppearance(themeMode, dynamicColor)
    }

    suspend fun saveSelectedDeviceMac(mac: String?) {
        settingsStore.saveSelectedDeviceMac(mac)
    }

    fun startLanScan() {
        _discoveredDevices.value = emptyList()
        _isScanning.value = true
        udpClient.startListening()
        scope.launch {
            repeat(4) {
                udpClient.sendBroadcast(ProtocolCodec.UDP_REPORT_CMD)
                delay(1500)
            }
            _isScanning.value = false
        }
    }

    fun stopLanScan() {
        _isScanning.value = false
    }

    suspend fun addDevice(mac: String, name: String, type: DeviceType, room: String = "客厅") {
        val normalized = ProtocolCodec.normalizeMac(mac)
        if (!ProtocolCodec.isValidMac(normalized)) {
            emitNotice("MAC 地址需要是 12 位十六进制字符")
            return
        }
        val entity = DeviceEntity(
            mac = normalized,
            name = name.ifBlank { type.displayName },
            typeCode = type.code,
            room = room.ifBlank { "默认房间" },
            sortOrder = cachedDevices.size,
            isDemo = false
        )
        deviceDao.upsert(entity)
        _discoveredDevices.update { list -> list.filterNot { it.mac == normalized } }
        emitNotice("已添加 ${entity.name}")
        queryDeviceState(entity)
    }

    suspend fun updateDeviceMeta(entity: DeviceEntity, newName: String, newRoom: String) {
        val updated = entity.copy(
            name = newName.trim().ifBlank { entity.name },
            room = newRoom.trim().ifBlank { entity.room }
        )
        deviceDao.update(updated)
        emitNotice("已更新设备信息")
    }

    suspend fun deleteDevice(mac: String) {
        deviceDao.deleteByMac(mac)
        sampleDao.deleteByMac(mac)
        _runtimeStates.update { it - mac }
        emitNotice("已移除设备")
    }

    suspend fun addDemoDevices() {
        val now = System.currentTimeMillis()
        val demos = listOf(
            DeviceEntity("aa11bb22cc01", "书桌排插 · zTC1", DeviceType.TC1.code, "书房", 0, true),
            DeviceEntity("aa11bb22cc02", "影音排插 · zDC1", DeviceType.DC1.code, "客厅", 1, true),
            DeviceEntity("aa11bb22cc03", "台灯插座 · zMOPS", DeviceType.MOPS.code, "卧室", 2, true)
        )
        demos.forEach { deviceDao.upsert(it) }

        val tc1Plugs = mapOf(
            0 to PlugChannel(0, "显示器", true, listOf(PlugTask(0, 9, 0, 0b0011111, 1, true))),
            1 to PlugChannel(1, "台式主机", true),
            2 to PlugChannel(2, "快充头", true),
            3 to PlugChannel(3, "NAS 电源", false),
            4 to PlugChannel(4, "音响", false),
            5 to PlugChannel(5, "备用插孔", false)
        )
        val dc1Plugs = mapOf(
            0 to PlugChannel(0, "总开关", true),
            1 to PlugChannel(1, "电视机", true),
            2 to PlugChannel(2, "游戏机", false),
            3 to PlugChannel(3, "氛围灯", true)
        )

        _runtimeStates.update { map ->
            map + mapOf(
                "aa11bb22cc01" to DeviceRuntimeState(
                    mac = "aa11bb22cc01",
                    online = true,
                    lastSeenMs = now,
                    lastTransport = TransportKind.DEMO,
                    firmwareVersion = "v1.13.0",
                    powerWatts = 86.4,
                    totalTimeSeconds = 452380L,
                    plugs = tc1Plugs
                ),
                "aa11bb22cc02" to DeviceRuntimeState(
                    mac = "aa11bb22cc02",
                    online = true,
                    lastSeenMs = now,
                    lastTransport = TransportKind.DEMO,
                    firmwareVersion = "v1.8.2",
                    powerWatts = 112.8,
                    voltageVolts = 221.4,
                    currentAmps = 0.51,
                    plugs = dc1Plugs
                ),
                "aa11bb22cc03" to DeviceRuntimeState(
                    mac = "aa11bb22cc03",
                    online = true,
                    lastSeenMs = now,
                    lastTransport = TransportKind.DEMO,
                    firmwareVersion = "v1.3.0",
                    singleSwitchOn = true,
                    singleTasks = listOf(PlugTask(0, 23, 30, 0x7F, 0, true))
                )
            )
        }

        // Seed 24 smooth historical points so the curve chart looks alive immediately
        listOf("aa11bb22cc01" to 82.0, "aa11bb22cc02" to 108.0).forEach { (mac, base) ->
            for (i in 24 downTo 1) {
                val ts = now - i * 150_000L
                val p = ((base + sin(i * 0.55) * 18.0).coerceAtLeast(1.0) * 10).toInt() / 10.0
                sampleDao.insert(PowerSampleEntity(mac = mac, timestampMs = ts, powerWatts = p))
            }
        }
        emitNotice("已添加 3 台示例设备，可随时在详情页移除")
    }

    private fun sendCommand(entity: DeviceEntity, payload: String) {
        if (entity.isDemo) return
        val type = DeviceType.fromCode(entity.typeCode)
        val topic = type.sendTopic(entity.mac)
        val sentByMqtt = topic != null && mqttManager.publish(topic, payload)
        if (!sentByMqtt) {
            udpClient.sendBroadcast(payload)
        }
    }

    fun queryDeviceState(entity: DeviceEntity) {
        if (entity.isDemo) return
        val type = DeviceType.fromCode(entity.typeCode)
        sendCommand(entity, ProtocolCodec.buildQueryState(type, entity.mac))
    }

    fun queryAdvancedSettings(entity: DeviceEntity) {
        if (entity.isDemo) return
        sendCommand(entity, ProtocolCodec.buildQueryAdvancedSettings(entity.mac))
    }

    fun setLedLock(entity: DeviceEntity, enabled: Boolean) {
        _runtimeStates.update { map ->
            val cur = map[entity.mac] ?: initialRuntimeState(entity)
            map + (entity.mac to cur.copy(ledLock = enabled))
        }
        sendCommand(entity, ProtocolCodec.buildSetLedLock(entity.mac, enabled))
    }

    fun setChildLock(entity: DeviceEntity, enabled: Boolean) {
        _runtimeStates.update { map ->
            val cur = map[entity.mac] ?: initialRuntimeState(entity)
            map + (entity.mac to cur.copy(childLock = enabled))
        }
        sendCommand(entity, ProtocolCodec.buildSetChildLock(entity.mac, enabled))
    }

    fun setReportInterval(entity: DeviceEntity, seconds: Int) {
        val s = seconds.coerceIn(1, 3600)
        _runtimeStates.update { map ->
            val cur = map[entity.mac] ?: initialRuntimeState(entity)
            map + (entity.mac to cur.copy(reportIntervalSeconds = s))
        }
        sendCommand(entity, ProtocolCodec.buildSetInterval(entity.mac, s))
        emitNotice("已设置功率上报间隔为 ${s}s")
    }

    fun setPowerCalibration(entity: DeviceEntity, coefficient: Double) {
        if (coefficient.isNaN() || !coefficient.isFinite() || coefficient <= 0.0) {
            emitNotice("校准系数必须为大于 0 的数字")
            return
        }
        _runtimeStates.update { map ->
            val cur = map[entity.mac] ?: initialRuntimeState(entity)
            map + (entity.mac to cur.copy(powerCalibration = coefficient))
        }
        sendCommand(entity, ProtocolCodec.buildSetPowerCalibration(entity.mac, coefficient))
        emitNotice("已下发功率校准系数 $coefficient")
    }

    fun setFirmwareDeviceName(entity: DeviceEntity, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        scope.launch { deviceDao.update(entity.copy(name = trimmed)) }
        sendCommand(entity, ProtocolCodec.buildSetDeviceName(entity.mac, trimmed))
        emitNotice("已同步设备名称到固件")
    }

    fun restartDevice(entity: DeviceEntity) {
        if (entity.isDemo) {
            emitNotice("示例设备无需重启")
            return
        }
        sendCommand(entity, ProtocolCodec.buildRestartDevice(entity.mac))
        emitNotice("已发送重启指令到 ${entity.name}")
    }

    fun activateDevice(entity: DeviceEntity, code: String) {
        val trimmed = code.trim()
        if (trimmed.isEmpty()) return
        sendCommand(entity, ProtocolCodec.buildActivateDevice(entity.mac, trimmed))
        emitNotice("已下发激活码")
    }

    fun startOtaUpgrade(entity: DeviceEntity, url: String) {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            emitNotice("请输入有效的 http(s):// OTA 固件地址")
            return
        }
        _runtimeStates.update { map ->
            val cur = map[entity.mac] ?: initialRuntimeState(entity)
            map + (entity.mac to cur.copy(otaProgress = 0))
        }
        sendCommand(entity, ProtocolCodec.buildOtaUpgrade(entity.mac, trimmed))
        emitNotice("已发送 OTA 升级指令，升级期间请勿断电")
    }

    fun publishHaDiscovery(entity: DeviceEntity) {
        if (entity.isDemo) {
            emitNotice("示例设备无需推送 Home Assistant")
            return
        }
        val state = _runtimeStates.value[entity.mac] ?: initialRuntimeState(entity)
        val payloads = ProtocolCodec.buildTc1HaDiscovery(entity.name, entity.mac, state.plugs)
        var okCount = 0
        payloads.forEach { (topic, json) ->
            if (mqttManager.publish(topic, json, retained = true)) okCount++
        }
        emitNotice(
            if (okCount > 0) "已推送 $okCount 条 Home Assistant 自动发现配置"
            else "推送失败：请先确保 MQTT 已连接"
        )
    }

    fun queryPlugTasks(entity: DeviceEntity, plugIndex: Int) {
        if (entity.isDemo) return
        val type = DeviceType.fromCode(entity.typeCode)
        if (type == DeviceType.MOPS) {
            sendCommand(entity, ProtocolCodec.buildQueryState(type, entity.mac))
        } else {
            sendCommand(entity, ProtocolCodec.buildQueryPlugTasks(entity.mac, plugIndex))
        }
    }

    fun togglePlug(entity: DeviceEntity, plugIndex: Int, targetOn: Boolean) {
        val type = DeviceType.fromCode(entity.typeCode)
        // Optimistic update for snappy UI
        _runtimeStates.update { map ->
            val cur = map[entity.mac] ?: initialRuntimeState(entity)
            val next = if (type == DeviceType.MOPS) {
                cur.copy(singleSwitchOn = targetOn)
            } else {
                val plug = cur.plugs[plugIndex]
                    ?: PlugChannel(plugIndex, ProtocolCodec.defaultPlugName(type, plugIndex))
                cur.copy(plugs = cur.plugs + (plugIndex to plug.copy(isOn = targetOn)))
            }
            map + (entity.mac to next)
        }
        sendCommand(entity, ProtocolCodec.buildSetPlugOn(type, entity.mac, plugIndex, targetOn))
    }

    fun toggleAllPlugs(entity: DeviceEntity, targetOn: Boolean) {
        val type = DeviceType.fromCode(entity.typeCode)
        _runtimeStates.update { map ->
            val cur = map[entity.mac] ?: initialRuntimeState(entity)
            val next = if (type == DeviceType.MOPS) {
                cur.copy(singleSwitchOn = targetOn)
            } else {
                val updated = (0 until type.plugCount).associateWith { idx ->
                    val existing = cur.plugs[idx]
                        ?: PlugChannel(idx, ProtocolCodec.defaultPlugName(type, idx))
                    existing.copy(isOn = targetOn)
                }
                cur.copy(plugs = updated)
            }
            map + (entity.mac to next)
        }
        sendCommand(entity, ProtocolCodec.buildSetAllPlugsOn(type, entity.mac, targetOn))
    }

    fun renamePlug(entity: DeviceEntity, plugIndex: Int, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        _runtimeStates.update { map ->
            val cur = map[entity.mac] ?: initialRuntimeState(entity)
            val existing = cur.plugs[plugIndex] ?: PlugChannel(plugIndex, trimmed)
            map + (entity.mac to cur.copy(plugs = cur.plugs + (plugIndex to existing.copy(name = trimmed))))
        }
        sendCommand(entity, ProtocolCodec.buildRenamePlug(entity.name, entity.mac, plugIndex, trimmed))
        emitNotice("已重命名插口为「$trimmed」")
    }

    fun savePlugTask(entity: DeviceEntity, plugIndex: Int, task: PlugTask) {
        val type = DeviceType.fromCode(entity.typeCode)
        _runtimeStates.update { map ->
            val cur = map[entity.mac] ?: initialRuntimeState(entity)
            val next = if (type == DeviceType.MOPS) {
                val merged = cur.singleTasks.associateBy { it.index }.toMutableMap()
                merged[task.index] = task
                cur.copy(singleTasks = merged.values.sortedBy { it.index })
            } else {
                val plug = cur.plugs[plugIndex]
                    ?: PlugChannel(plugIndex, ProtocolCodec.defaultPlugName(type, plugIndex))
                val merged = plug.tasks.associateBy { it.index }.toMutableMap()
                merged[task.index] = task
                cur.copy(
                    plugs = cur.plugs + (plugIndex to plug.copy(tasks = merged.values.sortedBy { it.index }))
                )
            }
            map + (entity.mac to next)
        }
        sendCommand(entity, ProtocolCodec.buildSetPlugTask(type, entity.mac, plugIndex, task))
        emitNotice("已下发定时任务 ${task.formattedTime()}")
    }

    fun syncMqttConfigToDevice(entity: DeviceEntity) {
        if (entity.isDemo) {
            emitNotice("示例设备无需同步 MQTT 配置")
            return
        }
        scope.launch {
            val s = settingsFlow.first()
            if (!s.isMqttConfigured) {
                emitNotice("请先在设置中配置 MQTT 服务器")
                return@launch
            }
            val payload = ProtocolCodec.buildSyncMqttConfig(
                deviceName = entity.name,
                mac = entity.mac,
                mqttHost = s.mqttHost,
                mqttPort = s.mqttPort,
                mqttUser = s.mqttUser,
                mqttPassword = s.mqttPassword
            )
            udpClient.sendBroadcast(payload)
            emitNotice("已通过局域网向 ${entity.name} 发送 MQTT 配置")
        }
    }

    companion object {
        /** Trapezoidal integration of recorded power samples into kWh. */
        fun estimateKwh(points: List<PowerPoint>): Double {
            if (points.size < 2) return 0.0
            var wattHours = 0.0
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val cur = points[i]
                val dtHours = ((cur.timestampMs - prev.timestampMs).coerceIn(0L, 3_600_000L)) / 3_600_000.0
                wattHours += ((prev.powerWatts + cur.powerWatts) / 2.0) * dtHours
            }
            return wattHours / 1000.0
        }
    }
}
