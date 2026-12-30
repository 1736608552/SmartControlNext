package com.smartcontrol.next.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ElectricalServices
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartcontrol.next.data.protocol.DeviceType
import com.smartcontrol.next.data.protocol.PlugChannel
import com.smartcontrol.next.data.protocol.PlugTask
import com.smartcontrol.next.data.protocol.PowerPoint
import com.smartcontrol.next.data.protocol.ProtocolCodec
import com.smartcontrol.next.data.protocol.TransportKind
import com.smartcontrol.next.ui.DeviceUiItem
import com.smartcontrol.next.ui.HomeUiState
import com.smartcontrol.next.ui.components.ModernPlugCard
import com.smartcontrol.next.ui.components.MqttStatusPill
import com.smartcontrol.next.ui.components.OnlineDot
import com.smartcontrol.next.ui.components.PowerTrendCard
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainDashboardScreen(
    state: HomeUiState,
    selectedDeviceMac: String?,
    powerHistory: List<PowerPoint>,
    onSelectDevice: (String) -> Unit,
    onRefreshDevice: (DeviceUiItem) -> Unit,
    onQueryAdvancedSettings: (DeviceUiItem) -> Unit,
    onQueryTasks: (DeviceUiItem, Int) -> Unit,
    onTogglePlug: (DeviceUiItem, Int, Boolean) -> Unit,
    onToggleAll: (DeviceUiItem, Boolean) -> Unit,
    onRenamePlug: (DeviceUiItem, Int, String) -> Unit,
    onSaveTask: (DeviceUiItem, Int, PlugTask) -> Unit,
    onSetFirmwareName: (DeviceUiItem, String) -> Unit,
    onUpdateMeta: (DeviceUiItem, String, String) -> Unit,
    onSetLedLock: (DeviceUiItem, Boolean) -> Unit,
    onSetChildLock: (DeviceUiItem, Boolean) -> Unit,
    onSetInterval: (DeviceUiItem, Int) -> Unit,
    onSetCalibration: (DeviceUiItem, Double) -> Unit,
    onActivate: (DeviceUiItem, String) -> Unit,
    onRestart: (DeviceUiItem) -> Unit,
    onOtaUpgrade: (DeviceUiItem, String) -> Unit,
    onSyncMqtt: (DeviceUiItem) -> Unit,
    onPublishHaDiscovery: (DeviceUiItem) -> Unit,
    onDeleteDevice: (String) -> Unit,
    onAddDevice: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddDemo: () -> Unit
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val activeItem = remember(state.devices, selectedDeviceMac) {
        state.devices.firstOrNull { it.entity.mac == selectedDeviceMac }
            ?: state.devices.firstOrNull()
    }

    var activeTaskPlugIndex by remember { mutableStateOf<Int?>(null) }
    var showDeviceSettings by remember { mutableStateOf(false) }

    LaunchedEffect(activeItem?.entity?.mac) {
        activeItem?.let {
            onRefreshDevice(it)
            if (it.type == DeviceType.TC1) onQueryAdvancedSettings(it)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.width(300.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = "智控插座",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    MqttStatusPill(
                        status = state.mqttStatus,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onOpenSettings()
                        }
                    )

                    Spacer(Modifier.height(14.dp))

                    // Total power summary chip inside drawer
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "全屋总功率",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Text(
                                text = String.format(Locale.US, "%.1f W", state.totalPowerWatts),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "我的设备（${state.devices.size}）",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(state.devices, key = { it.entity.mac }) { dev ->
                            val selected = dev.entity.mac == activeItem?.entity?.mac
                            val icon = when (dev.type) {
                                DeviceType.TC1, DeviceType.DC1 -> Icons.Rounded.ElectricalServices
                                DeviceType.MOPS -> Icons.Rounded.Power
                                else -> Icons.Rounded.TouchApp
                            }
                            NavigationDrawerItem(
                                selected = selected,
                                onClick = {
                                    onSelectDevice(dev.entity.mac)
                                    scope.launch { drawerState.close() }
                                },
                                icon = { Icon(icon, contentDescription = null) },
                                label = {
                                    Column {
                                        Text(
                                            text = dev.entity.name,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            OnlineDot(dev.state.online)
                                            val sub = buildString {
                                                append(dev.entity.room)
                                                if (dev.type.supportsPower && dev.state.powerWatts != null) {
                                                    append(" · ")
                                                    append(String.format(Locale.US, "%.1f W", dev.state.powerWatts))
                                                } else if (dev.type.plugCount > 1) {
                                                    append(" · ${dev.activePlugCount}/${dev.type.plugCount}路")
                                                }
                                            }
                                            Text(
                                                text = sub,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    NavigationDrawerItem(
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onAddDevice()
                        },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        label = { Text("添加设备") },
                        shape = RoundedCornerShape(16.dp)
                    )
                    NavigationDrawerItem(
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onOpenSettings()
                        },
                        icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                        label = { Text("MQTT 与主题设置") },
                        shape = RoundedCornerShape(16.dp)
                    )
                }
            }
        }
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Rounded.Menu, contentDescription = "打开设备列表")
                        }
                    },
                    title = {
                        if (activeItem == null) {
                            Text("智控插座", style = MaterialTheme.typography.titleLarge)
                        } else {
                            Column {
                                Text(
                                    text = activeItem.entity.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    OnlineDot(activeItem.state.online)
                                    val transportText = when (activeItem.state.lastTransport) {
                                        TransportKind.MQTT -> "MQTT"
                                        TransportKind.UDP -> "UDP"
                                        TransportKind.DEMO -> "示例"
                                        TransportKind.NONE -> "待连接"
                                    }
                                    Text(
                                        text = buildString {
                                            append(activeItem.entity.room)
                                            append(" · ")
                                            append(transportText)
                                            activeItem.state.firmwareVersion?.let { append(" · $it") }
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        if (activeItem != null) {
                            IconButton(onClick = { onRefreshDevice(activeItem) }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "刷新状态")
                            }
                            IconButton(onClick = {
                                if (activeItem.type == DeviceType.TC1) {
                                    onQueryAdvancedSettings(activeItem)
                                }
                                showDeviceSettings = true
                            }) {
                                Icon(Icons.Rounded.Tune, contentDescription = "设备与固件设置")
                            }
                        } else {
                            IconButton(onClick = onAddDevice) {
                                Icon(Icons.Rounded.Add, contentDescription = "添加设备")
                            }
                            IconButton(onClick = onOpenSettings) {
                                Icon(Icons.Rounded.Settings, contentDescription = "设置")
                            }
                        }
                    }
                )
            }
        ) { padding ->
            if (activeItem == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(16.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    DashboardEmptyCard(
                        onAddDevice = onAddDevice,
                        onAddDemo = onAddDemo
                    )
                }
            } else {
                val isAnyOn = activeItem.isAnyPlugOn
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Plugs first right under compact power summary so all switches are visible immediately!
                    item {
                        CompactPowerHero(
                            item = activeItem,
                            isAnyOn = isAnyOn,
                            onMasterToggle = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (activeItem.type.isFullMvp) {
                                    onToggleAll(activeItem, !isAnyOn)
                                }
                            }
                        )
                    }

                    // Multi-plug direct control grid right on the main screen!
                    when (activeItem.type) {
                        DeviceType.TC1, DeviceType.DC1 -> {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "分插孔控制（${activeItem.activePlugCount}/${activeItem.type.plugCount} 开启）",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                        Text(
                                            text = "点击开关 · 长按或点右上角图标改名/定时",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilledTonalButton(
                                            onClick = { onToggleAll(activeItem, true) },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                        ) { Text("全开", style = MaterialTheme.typography.labelMedium) }
                                        FilledTonalButton(
                                            onClick = { onToggleAll(activeItem, false) },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                        ) { Text("全关", style = MaterialTheme.typography.labelMedium) }
                                    }
                                }
                            }

                            val plugs = (0 until activeItem.type.plugCount).map { idx ->
                                activeItem.state.plugs[idx] ?: PlugChannel(
                                    idx,
                                    ProtocolCodec.defaultPlugName(activeItem.type, idx)
                                )
                            }
                            plugs.chunked(2).forEach { pair ->
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        pair.forEach { plug ->
                                            ModernPlugCard(
                                                plug = plug,
                                                onToggle = { onTogglePlug(activeItem, plug.index, it) },
                                                onOpenSettings = {
                                                    activeTaskPlugIndex = plug.index
                                                    onQueryTasks(activeItem, plug.index)
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        DeviceType.MOPS -> {
                            item {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(22.dp))
                                        .clickable {
                                            activeTaskPlugIndex = 0
                                            onQueryTasks(activeItem, 0)
                                        },
                                    shape = RoundedCornerShape(22.dp),
                                    color = MaterialTheme.colorScheme.surface
                                ) {
                                    Row(
                                        modifier = Modifier.padding(18.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(42.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Schedule,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            Column {
                                                Text("定时与倒计时", style = MaterialTheme.typography.titleMedium)
                                                val count = activeItem.state.singleTasks.count { it.enabled }
                                                Text(
                                                    text = if (count > 0) "已启用 $count 组任务" else "点击配置 5 组定时或快捷倒计时",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Text(
                                            text = "管理",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        else -> {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(20.dp)) {
                                        Text(
                                            text = "${activeItem.type.displayName}（扩展预留）",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "已订阅在线状态并保留 Topic ${activeItem.type.sendTopic(activeItem.entity.mac) ?: "-"}。",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Power trend card below switches for fast one-handed access
                    if (activeItem.type.supportsPower) {
                        item {
                            PowerTrendCard(samples = powerHistory)
                        }
                    }
                }
            }
        }
    }

    if (activeItem != null && activeTaskPlugIndex != null) {
        val idx = activeTaskPlugIndex!!
        val plugName = if (activeItem.type == DeviceType.MOPS) {
            activeItem.entity.name
        } else {
            activeItem.state.plugs[idx]?.name ?: ProtocolCodec.defaultPlugName(activeItem.type, idx)
        }
        val tasks = if (activeItem.type == DeviceType.MOPS) {
            activeItem.state.singleTasks
        } else {
            activeItem.state.plugs[idx]?.tasks.orEmpty()
        }
        PlugTaskSheet(
            plugIndex = idx,
            plugName = plugName,
            allowRename = activeItem.type != DeviceType.MOPS,
            tasks = tasks,
            onRename = { onRenamePlug(activeItem, idx, it) },
            onSaveTask = { onSaveTask(activeItem, idx, it) },
            onDismiss = { activeTaskPlugIndex = null }
        )
    }

    if (activeItem != null && showDeviceSettings) {
        DeviceSettingsSheet(
            item = activeItem,
            onSetFirmwareName = { onSetFirmwareName(activeItem, it) },
            onUpdateMeta = { name, room -> onUpdateMeta(activeItem, name, room) },
            onSetLedLock = { onSetLedLock(activeItem, it) },
            onSetChildLock = { onSetChildLock(activeItem, it) },
            onSetInterval = { onSetInterval(activeItem, it) },
            onSetCalibration = { onSetCalibration(activeItem, it) },
            onActivate = { onActivate(activeItem, it) },
            onRestart = { onRestart(activeItem) },
            onOtaUpgrade = { onOtaUpgrade(activeItem, it) },
            onSyncMqtt = { onSyncMqtt(activeItem) },
            onPublishHaDiscovery = { onPublishHaDiscovery(activeItem) },
            onDelete = { onDeleteDevice(activeItem.entity.mac) },
            onDismiss = { showDeviceSettings = false }
        )
    }
}

@Composable
private fun CompactPowerHero(
    item: DeviceUiItem,
    isAnyOn: Boolean,
    onMasterToggle: () -> Unit
) {
    val brush = if (isAnyOn) {
        Brush.linearGradient(listOf(Color(0xFF00A870), Color(0xFF0A8E9D)))
    } else {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceVariant,
                MaterialTheme.colorScheme.surfaceVariant
            )
        )
    }
    val textColor by animateColorAsState(
        targetValue = if (isAnyOn) Color.White else MaterialTheme.colorScheme.onSurface,
        label = "heroText"
    )
    val subColor by animateColorAsState(
        targetValue = if (isAnyOn) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "heroSub"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(brush)
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (item.type.supportsPower) "整排实时总功率" else "设备状态",
                    style = MaterialTheme.typography.labelMedium,
                    color = subColor
                )
                if (item.type.supportsPower) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        val valText = when {
                            item.state.powerError -> "异常"
                            item.state.powerWatts != null -> String.format(Locale.US, "%.1f", item.state.powerWatts)
                            else -> "--"
                        }
                        Text(
                            text = valText,
                            fontSize = 38.sp,
                            lineHeight = 42.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor,
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontFeatureSettings = "tnum"
                            )
                        )
                        if (!item.state.powerError) {
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "W",
                                fontSize = 18.sp,
                                color = subColor,
                                modifier = Modifier.padding(bottom = 5.dp)
                            )
                        }
                    }
                } else {
                    Text(
                        text = if (isAnyOn) "已开启" else "已关闭",
                        style = MaterialTheme.typography.headlineMedium,
                        color = textColor
                    )
                }

                val metaText = when {
                    item.type.supportsVoltageCurrent -> {
                        val v = item.state.voltageVolts?.let { String.format(Locale.US, "%.1fV", it) } ?: "--V"
                        val a = item.state.currentAmps?.let { String.format(Locale.US, "%.2fA", it) } ?: "--A"
                        "$v · $a"
                    }
                    item.state.totalTimeSeconds != null && item.state.totalTimeSeconds > 0 -> {
                        "运行 ${formatCompactDuration(item.state.totalTimeSeconds)}"
                    }
                    item.state.ssid != null -> "Wi-Fi: ${item.state.ssid}"
                    else -> "MAC ${item.entity.mac.uppercase(Locale.US)}"
                }
                Text(text = metaText, style = MaterialTheme.typography.labelMedium, color = subColor)
            }

            Surface(
                shape = CircleShape,
                color = if (isAnyOn) Color.White.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .size(66.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onMasterToggle)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = "一键总开关",
                        tint = if (isAnyOn) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardEmptyCard(
    onAddDevice: () -> Unit,
    onAddDemo: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.WifiFind,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
            Text("还没有添加智能设备", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "添加后主界面直接显示全部插孔开关与功率趋势，多设备统一收在左侧隐藏菜单中。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(22.dp))
            Button(
                onClick = onAddDevice,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("扫描或添加设备")
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onAddDemo,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("添加示例设备预览 UI")
            }
        }
    }
}

private fun formatCompactDuration(totalSeconds: Long): String {
    val days = totalSeconds / 86400
    val hours = (totalSeconds % 86400) / 3600
    val minutes = (totalSeconds % 3600) / 60
    return buildString {
        if (days > 0) append("${days}天")
        if (hours > 0) append("${hours}时")
        append("${minutes}分")
    }
}
