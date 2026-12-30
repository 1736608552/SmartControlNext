package com.smartcontrol.next

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.smartcontrol.next.ui.SmartControlViewModel
import com.smartcontrol.next.ui.screens.AddDeviceScreen
import com.smartcontrol.next.ui.screens.MainDashboardScreen
import com.smartcontrol.next.ui.screens.SettingsScreen
import com.smartcontrol.next.ui.theme.SmartControlTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as SmartControlApp
        setContent {
            val vm: SmartControlViewModel = viewModel(
                factory = SmartControlViewModel.Factory(app.repository)
            )
            val settings by vm.settings.collectAsStateWithLifecycle()
            SmartControlTheme(
                themeMode = settings.themeMode,
                dynamicColor = settings.dynamicColor
            ) {
                SmartControlRoot(vm)
            }
        }
    }
}

@Composable
private fun SmartControlRoot(vm: SmartControlViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val homeState by vm.homeState.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val discovered by vm.discoveredDevices.collectAsStateWithLifecycle()
    val isScanning by vm.isScanning.collectAsStateWithLifecycle()
    val notice by vm.notice.collectAsStateWithLifecycle()

    LaunchedEffect(notice) {
        val msg = notice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearNotice()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            NavHost(
                navController = navController,
                startDestination = "dashboard"
            ) {
                composable("dashboard") {
                    val activeMac = homeState.devices
                        .firstOrNull { it.entity.mac == settings.selectedDeviceMac }?.entity?.mac
                        ?: homeState.devices.firstOrNull()?.entity?.mac
                    val historyFlow = remember(activeMac) {
                        if (activeMac != null) vm.observePowerHistory(activeMac)
                        else kotlinx.coroutines.flow.flowOf(emptyList())
                    }
                    val history by historyFlow.collectAsStateWithLifecycle(initialValue = emptyList())

                    MainDashboardScreen(
                        state = homeState,
                        selectedDeviceMac = activeMac,
                        powerHistory = history,
                        onSelectDevice = vm::selectDevice,
                        onRefreshDevice = { vm.refreshDevice(it.entity) },
                        onQueryAdvancedSettings = { vm.queryAdvancedSettings(it.entity) },
                        onQueryTasks = { item, idx -> vm.queryPlugTasks(item.entity, idx) },
                        onTogglePlug = { item, idx, on -> vm.togglePlug(item.entity, idx, on) },
                        onToggleAll = { item, on -> vm.toggleAllPlugs(item.entity, on) },
                        onRenamePlug = { item, idx, name -> vm.renamePlug(item.entity, idx, name) },
                        onSaveTask = { item, idx, task -> vm.savePlugTask(item.entity, idx, task) },
                        onSetFirmwareName = { item, name -> vm.setFirmwareDeviceName(item.entity, name) },
                        onUpdateMeta = { item, name, room -> vm.updateDeviceMeta(item.entity, name, room) },
                        onSetLedLock = { item, on -> vm.setLedLock(item.entity, on) },
                        onSetChildLock = { item, on -> vm.setChildLock(item.entity, on) },
                        onSetInterval = { item, sec -> vm.setReportInterval(item.entity, sec) },
                        onSetCalibration = { item, coef -> vm.setPowerCalibration(item.entity, coef) },
                        onActivate = { item, code -> vm.activateDevice(item.entity, code) },
                        onRestart = { vm.restartDevice(it.entity) },
                        onOtaUpgrade = { item, url -> vm.startOtaUpgrade(item.entity, url) },
                        onSyncMqtt = { vm.syncMqttConfig(it.entity) },
                        onPublishHaDiscovery = { vm.publishHaDiscovery(it.entity) },
                        onDeleteDevice = vm::deleteDevice,
                        onAddDevice = { navController.navigate("add") },
                        onOpenSettings = { navController.navigate("settings") },
                        onAddDemo = vm::addDemoDevices
                    )
                }

                composable("add") {
                    AddDeviceScreen(
                        discovered = discovered,
                        isScanning = isScanning,
                        onStartScan = vm::startLanScan,
                        onStopScan = vm::stopLanScan,
                        onAddDevice = { mac, name, type, room ->
                            vm.addDevice(mac, name, type, room)
                            vm.selectDevice(com.smartcontrol.next.data.protocol.ProtocolCodec.normalizeMac(mac))
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable("settings") {
                    SettingsScreen(
                        settings = settings,
                        mqttStatus = homeState.mqttStatus,
                        onSaveMqtt = vm::saveMqttSettings,
                        onReconnectMqtt = vm::reconnectMqtt,
                        onSaveAppearance = vm::saveAppearance,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
