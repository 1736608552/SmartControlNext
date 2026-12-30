package com.smartcontrol.next.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.smartcontrol.next.data.SmartControlRepository
import com.smartcontrol.next.data.db.DeviceEntity
import com.smartcontrol.next.data.prefs.AppSettings
import com.smartcontrol.next.data.prefs.ThemeMode
import com.smartcontrol.next.data.protocol.DeviceRuntimeState
import com.smartcontrol.next.data.protocol.DeviceType
import com.smartcontrol.next.data.protocol.DiscoveredDevice
import com.smartcontrol.next.data.protocol.MqttStatus
import com.smartcontrol.next.data.protocol.PlugTask
import com.smartcontrol.next.data.protocol.PowerPoint
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DeviceUiItem(
    val entity: DeviceEntity,
    val type: DeviceType,
    val state: DeviceRuntimeState
) {
    val isAnyPlugOn: Boolean
        get() = when {
            type == DeviceType.MOPS -> state.singleSwitchOn
            state.plugs.isNotEmpty() -> state.plugs.values.any { it.isOn }
            else -> false
        }

    val activePlugCount: Int
        get() = when {
            type == DeviceType.MOPS -> if (state.singleSwitchOn) 1 else 0
            else -> state.plugs.values.count { it.isOn }
        }
}

data class HomeUiState(
    val devices: List<DeviceUiItem> = emptyList(),
    val rooms: List<String> = emptyList(),
    val totalPowerWatts: Double = 0.0,
    val onlineCount: Int = 0,
    val activePlugTotal: Int = 0,
    val mqttStatus: MqttStatus = MqttStatus()
)

class SmartControlViewModel(
    private val repository: SmartControlRepository
) : ViewModel() {

    val settings: StateFlow<AppSettings> = repository.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AppSettings()
    )

    val discoveredDevices: StateFlow<List<DiscoveredDevice>> = repository.discoveredDevices
    val isScanning: StateFlow<Boolean> = repository.isScanning
    val notice: StateFlow<String?> = repository.notice

    val homeState: StateFlow<HomeUiState> = combine(
        repository.devicesFlow,
        repository.runtimeStates,
        repository.mqttStatus
    ) { entities, states, mqtt ->
        val items = entities.map { entity ->
            val type = DeviceType.fromCode(entity.typeCode)
            val runtime = states[entity.mac] ?: DeviceRuntimeState(mac = entity.mac)
            DeviceUiItem(entity = entity, type = type, state = runtime)
        }
        val rooms = items.map { it.entity.room }.distinct()
        val totalPower = items
            .filter { it.state.online && !it.state.powerError }
            .sumOf { it.state.powerWatts ?: 0.0 }
        val online = items.count { it.state.online }
        val activePlugs = items.sumOf { it.activePlugCount }
        HomeUiState(
            devices = items,
            rooms = rooms,
            totalPowerWatts = totalPower,
            onlineCount = online,
            activePlugTotal = activePlugs,
            mqttStatus = mqtt
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        HomeUiState()
    )

    fun observePowerHistory(mac: String): Flow<List<PowerPoint>> =
        repository.observeTodayPowerSamples(mac)

    fun clearNotice() = repository.clearNotice()

    fun refreshAllDevices() {
        homeState.value.devices.forEach { repository.queryDeviceState(it.entity) }
    }

    fun refreshDevice(entity: DeviceEntity) = repository.queryDeviceState(entity)

    fun queryAdvancedSettings(entity: DeviceEntity) = repository.queryAdvancedSettings(entity)

    fun setLedLock(entity: DeviceEntity, enabled: Boolean) = repository.setLedLock(entity, enabled)

    fun setChildLock(entity: DeviceEntity, enabled: Boolean) = repository.setChildLock(entity, enabled)

    fun setReportInterval(entity: DeviceEntity, seconds: Int) =
        repository.setReportInterval(entity, seconds)

    fun setPowerCalibration(entity: DeviceEntity, coefficient: Double) =
        repository.setPowerCalibration(entity, coefficient)

    fun setFirmwareDeviceName(entity: DeviceEntity, newName: String) =
        repository.setFirmwareDeviceName(entity, newName)

    fun restartDevice(entity: DeviceEntity) = repository.restartDevice(entity)

    fun activateDevice(entity: DeviceEntity, code: String) = repository.activateDevice(entity, code)

    fun startOtaUpgrade(entity: DeviceEntity, url: String) = repository.startOtaUpgrade(entity, url)

    fun publishHaDiscovery(entity: DeviceEntity) = repository.publishHaDiscovery(entity)

    fun selectDevice(mac: String?) {
        viewModelScope.launch { repository.saveSelectedDeviceMac(mac) }
    }

    fun queryPlugTasks(entity: DeviceEntity, plugIndex: Int) =
        repository.queryPlugTasks(entity, plugIndex)

    fun togglePlug(entity: DeviceEntity, plugIndex: Int, targetOn: Boolean) =
        repository.togglePlug(entity, plugIndex, targetOn)

    fun toggleAllPlugs(entity: DeviceEntity, targetOn: Boolean) =
        repository.toggleAllPlugs(entity, targetOn)

    fun renamePlug(entity: DeviceEntity, plugIndex: Int, newName: String) =
        repository.renamePlug(entity, plugIndex, newName)

    fun savePlugTask(entity: DeviceEntity, plugIndex: Int, task: PlugTask) =
        repository.savePlugTask(entity, plugIndex, task)

    fun syncMqttConfig(entity: DeviceEntity) =
        repository.syncMqttConfigToDevice(entity)

    fun startLanScan() = repository.startLanScan()

    fun stopLanScan() = repository.stopLanScan()

    fun addDevice(mac: String, name: String, type: DeviceType, room: String) {
        viewModelScope.launch { repository.addDevice(mac, name, type, room) }
    }

    fun addDemoDevices() {
        viewModelScope.launch { repository.addDemoDevices() }
    }

    fun updateDeviceMeta(entity: DeviceEntity, newName: String, newRoom: String) {
        viewModelScope.launch { repository.updateDeviceMeta(entity, newName, newRoom) }
    }

    fun deleteDevice(mac: String) {
        viewModelScope.launch { repository.deleteDevice(mac) }
    }

    fun saveMqttSettings(
        host: String,
        port: Int,
        useTls: Boolean,
        user: String,
        password: String,
        clientId: String
    ) {
        viewModelScope.launch {
            repository.saveMqttSettings(host, port, useTls, user, password, clientId)
        }
    }

    fun reconnectMqtt() = repository.reconnectMqtt()

    fun saveAppearance(themeMode: ThemeMode, dynamicColor: Boolean) {
        viewModelScope.launch { repository.saveAppearance(themeMode, dynamicColor) }
    }

    class Factory(private val repository: SmartControlRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SmartControlViewModel(repository) as T
        }
    }
}
