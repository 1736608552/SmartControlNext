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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartcontrol.next.data.protocol.DeviceType
import com.smartcontrol.next.data.protocol.PlugChannel
import com.smartcontrol.next.data.protocol.PlugTask
import com.smartcontrol.next.data.protocol.PowerPoint
import com.smartcontrol.next.data.protocol.ProtocolCodec
import com.smartcontrol.next.data.protocol.TransportKind
import com.smartcontrol.next.ui.DeviceUiItem
import com.smartcontrol.next.ui.components.ModernPlugCard
import com.smartcontrol.next.ui.components.OnlineDot
import com.smartcontrol.next.ui.components.PowerTrendCard
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceDetailScreen(
    item: DeviceUiItem,
    powerHistory: List<PowerPoint>,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onQueryTasks: (Int) -> Unit,
    onTogglePlug: (Int, Boolean) -> Unit,
    onToggleAll: (Boolean) -> Unit,
    onRenamePlug: (Int, String) -> Unit,
    onSaveTask: (Int, PlugTask) -> Unit,
    onSyncMqtt: () -> Unit,
    onUpdateMeta: (String, String) -> Unit,
    onDelete: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var showMenu by remember { mutableStateOf(false) }
    var showEditMetaDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var activeTaskPlugIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(item.entity.mac) {
        onRefresh()
    }

    val isAnyOn = item.isAnyPlugOn

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = item.entity.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            OnlineDot(item.state.online)
                            val transportText = when (item.state.lastTransport) {
                                TransportKind.MQTT -> "MQTT"
                                TransportKind.UDP -> "UDP 局域网"
                                TransportKind.DEMO -> "示例模式"
                                TransportKind.NONE -> "待连接"
                            }
                            Text(
                                text = buildString {
                                    append(item.entity.room)
                                    append(" · ")
                                    append(transportText)
                                    item.state.firmwareVersion?.let { append(" · $it") }
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "刷新状态")
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "更多选项")
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("修改名称与房间") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                onClick = {
                                    showMenu = false
                                    showEditMetaDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("同步 MQTT 配置到设备") },
                                leadingIcon = { Icon(Icons.Rounded.CloudSync, null) },
                                onClick = {
                                    showMenu = false
                                    onSyncMqtt()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("移除设备", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    showDeleteDialog = true
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Big hero control dial
            item {
                HeroControlPanel(
                    item = item,
                    isAnyOn = isAnyOn,
                    onMasterToggle = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (item.type.isFullMvp) {
                            onToggleAll(!isAnyOn)
                        }
                    }
                )
            }

            // Metrics strip (TC1 / DC1)
            if (item.type.supportsPower) {
                item {
                    MetricsStrip(item = item)
                }
                item {
                    PowerTrendCard(samples = powerHistory)
                }
            }

            // Plug channels or MOPS schedule entry
            when (item.type) {
                DeviceType.TC1, DeviceType.DC1 -> {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "分插孔控制（${item.activePlugCount}/${item.type.plugCount} 开启）",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    onClick = { onToggleAll(true) },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) { Text("全开", style = MaterialTheme.typography.labelMedium) }
                                FilledTonalButton(
                                    onClick = { onToggleAll(false) },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) { Text("全关", style = MaterialTheme.typography.labelMedium) }
                            }
                        }
                    }

                    val plugs = (0 until item.type.plugCount).map { idx ->
                        item.state.plugs[idx] ?: PlugChannel(
                            idx,
                            ProtocolCodec.defaultPlugName(item.type, idx)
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
                                        onToggle = { onTogglePlug(plug.index, it) },
                                        onOpenSettings = {
                                            activeTaskPlugIndex = plug.index
                                            onQueryTasks(plug.index)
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
                                    onQueryTasks(0)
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
                                        val count = item.state.singleTasks.count { it.enabled }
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
                                    text = "${item.type.displayName}（扩展预留）",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "已注册 MQTT 主题 ${item.type.sendTopic(item.entity.mac) ?: "-"} 并保留在线状态监听。当前 MVP 优先完成 zTC1 / zDC1 / zMOPS 专属控制面板。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Device info footer
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        InfoLine("设备类型", item.type.displayName)
                        InfoLine("MAC 地址", item.entity.mac.uppercase(Locale.US))
                        item.type.sendTopic(item.entity.mac)?.let {
                            InfoLine("控制 Topic", it)
                        }
                    }
                }
            }
        }
    }

    activeTaskPlugIndex?.let { idx ->
        val plugName = if (item.type == DeviceType.MOPS) {
            item.entity.name
        } else {
            item.state.plugs[idx]?.name ?: ProtocolCodec.defaultPlugName(item.type, idx)
        }
        val tasks = if (item.type == DeviceType.MOPS) {
            item.state.singleTasks
        } else {
            item.state.plugs[idx]?.tasks.orEmpty()
        }
        PlugTaskSheet(
            plugIndex = idx,
            plugName = plugName,
            allowRename = item.type != DeviceType.MOPS,
            tasks = tasks,
            onRename = { onRenamePlug(idx, it) },
            onSaveTask = { onSaveTask(idx, it) },
            onDismiss = { activeTaskPlugIndex = null }
        )
    }

    if (showEditMetaDialog) {
        var nameInput by remember(item.entity.name) { mutableStateOf(item.entity.name) }
        var roomInput by remember(item.entity.room) { mutableStateOf(item.entity.room) }
        AlertDialog(
            onDismissRequest = { showEditMetaDialog = false },
            title = { Text("编辑设备信息") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("设备名称") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                    OutlinedTextField(
                        value = roomInput,
                        onValueChange = { roomInput = it },
                        label = { Text("所属房间") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateMeta(nameInput, roomInput)
                    showEditMetaDialog = false
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showEditMetaDialog = false }) { Text("取消") }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("移除设备") },
            text = { Text("确定要从本地列表移除「${item.entity.name}」吗？对应的功率历史记录也会一并清除。") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    onDelete()
                    onBack()
                }) {
                    Text("移除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun HeroControlPanel(
    item: DeviceUiItem,
    isAnyOn: Boolean,
    onMasterToggle: () -> Unit
) {
    val surfaceColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surface,
        label = "heroSurface"
    )
    val dialBrush = if (isAnyOn) {
        Brush.linearGradient(listOf(Color(0xFF00A870), Color(0xFF0D94A3)))
    } else {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceVariant,
                MaterialTheme.colorScheme.surfaceVariant
            )
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = surfaceColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 26.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(144.dp)
                    .clip(CircleShape)
                    .background(
                        if (isAnyOn) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        else Color.Transparent
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .clip(CircleShape)
                        .background(dialBrush)
                        .clickable(onClick = onMasterToggle),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = "总电源开关",
                        tint = if (isAnyOn) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(48.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            if (item.type.supportsPower) {
                val display = when {
                    item.state.powerError -> "传感器异常"
                    item.state.powerWatts != null -> String.format(Locale.US, "%.1f", item.state.powerWatts)
                    else -> "--"
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = display,
                        fontSize = if (item.state.powerError) 26.sp else 38.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (item.state.powerError) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontFeatureSettings = "tnum"
                        )
                    )
                    if (!item.state.powerError) {
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "W",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                }
                Text(
                    text = if (isAnyOn) "点击圆钮一键全关" else "已全部关闭 · 点击开启",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = if (isAnyOn) "已开启" else "已关闭",
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (isAnyOn) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MetricsStrip(item: DeviceUiItem) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (item.type.supportsVoltageCurrent) {
            MetricTile(
                label = "电压",
                value = item.state.voltageVolts?.let { String.format(Locale.US, "%.1f V", it) } ?: "-- V",
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "电流",
                value = item.state.currentAmps?.let { String.format(Locale.US, "%.2f A", it) } ?: "-- A",
                modifier = Modifier.weight(1f)
            )
        } else {
            MetricTile(
                label = "累计运行",
                value = formatDuration(item.state.totalTimeSeconds),
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "开启插孔",
                value = "${item.activePlugCount} / ${item.type.plugCount}",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun formatDuration(totalSeconds: Long?): String {
    if (totalSeconds == null || totalSeconds <= 0) return "--"
    val days = totalSeconds / 86400
    val hours = (totalSeconds % 86400) / 3600
    val minutes = (totalSeconds % 3600) / 60
    return buildString {
        if (days > 0) append("${days}天 ")
        if (hours > 0) append("${hours}时 ")
        append("${minutes}分")
    }.trim()
}
