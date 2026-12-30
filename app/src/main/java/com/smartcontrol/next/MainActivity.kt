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
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.smartcontrol.next.ui.SmartControlViewModel
import com.smartcontrol.next.ui.screens.AddDeviceScreen
import com.smartcontrol.next.ui.screens.DeviceDetailScreen
import com.smartcontrol.next.ui.screens.HomeScreen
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
                startDestination = "home"
            ) {
                composable("home") {
                    HomeScreen(
                        state = homeState,
                        onOpenDevice = { mac -> navController.navigate("device/$mac") },
                        onToggleDeviceAll = { item, target -> vm.toggleAllPlugs(item.entity, target) },
                        onRefreshAll = vm::refreshAllDevices,
                        onAddDevice = { navController.navigate("add") },
                        onOpenSettings = { navController.navigate("settings") },
                        onAddDemo = vm::addDemoDevices
                    )
                }

                composable(
                    route = "device/{mac}",
                    arguments = listOf(navArgument("mac") { type = NavType.StringType })
                ) { entry ->
                    val mac = entry.arguments?.getString("mac") ?: return@composable
                    val item = homeState.devices.firstOrNull { it.entity.mac == mac }
                    if (item == null) {
                        LaunchedEffect(Unit) { navController.popBackStack() }
                        return@composable
                    }
                    val historyFlow = remember(mac) { vm.observePowerHistory(mac) }
                    val history by historyFlow.collectAsStateWithLifecycle(initialValue = emptyList())

                    DeviceDetailScreen(
                        item = item,
                        powerHistory = history,
                        onBack = { navController.popBackStack() },
                        onRefresh = { vm.refreshDevice(item.entity) },
                        onQueryTasks = { idx -> vm.queryPlugTasks(item.entity, idx) },
                        onTogglePlug = { idx, on -> vm.togglePlug(item.entity, idx, on) },
                        onToggleAll = { on -> vm.toggleAllPlugs(item.entity, on) },
                        onRenamePlug = { idx, name -> vm.renamePlug(item.entity, idx, name) },
                        onSaveTask = { idx, task -> vm.savePlugTask(item.entity, idx, task) },
                        onSyncMqtt = { vm.syncMqttConfig(item.entity) },
                        onUpdateMeta = { name, room -> vm.updateDeviceMeta(item.entity, name, room) },
                        onDelete = { vm.deleteDevice(item.entity.mac) }
                    )
                }

                composable("add") {
                    AddDeviceScreen(
                        discovered = discovered,
                        isScanning = isScanning,
                        onStartScan = vm::startLanScan,
                        onStopScan = vm::stopLanScan,
                        onAddDevice = vm::addDevice,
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
