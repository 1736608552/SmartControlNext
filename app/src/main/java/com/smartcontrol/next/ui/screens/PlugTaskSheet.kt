package com.smartcontrol.next.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smartcontrol.next.data.protocol.PlugTask
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlugTaskSheet(
    plugIndex: Int,
    plugName: String,
    allowRename: Boolean,
    tasks: List<PlugTask>,
    onRename: (String) -> Unit,
    onSaveTask: (PlugTask) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var renameText by remember(plugName) { mutableStateOf(plugName) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = if (allowRename) "$plugName · 重命名与定时" else "定时与倒计时",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (allowRename) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        label = { Text("插孔名称") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Button(
                        onClick = { onRename(renameText) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("保存")
                    }
                }
            }

            // Quick countdown section
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "快捷倒计时（自动生成单次定时任务）",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val presets = listOf(15 to "15分钟", 30 to "30分钟", 60 to "1小时", 120 to "2小时")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { (minutes, label) ->
                        OutlinedButton(
                            onClick = {
                                val cal = Calendar.getInstance().apply {
                                    add(Calendar.MINUTE, minutes)
                                }
                                val slot = (0..4).firstOrNull { idx ->
                                    tasks.none { it.index == idx && it.enabled }
                                } ?: 4
                                onSaveTask(
                                    PlugTask(
                                        index = slot,
                                        hour = cal.get(Calendar.HOUR_OF_DAY),
                                        minute = cal.get(Calendar.MINUTE),
                                        repeatMask = 0,
                                        action = 0,
                                        enabled = true
                                    )
                                )
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("${label}后关")
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 5 firmware task slots
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "定时任务（5 组固件槽位）",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val taskByIndex = tasks.associateBy { it.index }
                for (slot in 0..4) {
                    val task = taskByIndex[slot] ?: PlugTask(index = slot)
                    val isEditing = editingIndex == slot
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = task.formattedTime(),
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${if (task.action == 1) "开启" else "关闭"} · ${task.repeatSummary()}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = {
                                        editingIndex = if (isEditing) null else slot
                                    }) {
                                        Text(if (isEditing) "收起" else "编辑")
                                    }
                                    Switch(
                                        checked = task.enabled,
                                        onCheckedChange = { enabled ->
                                            onSaveTask(task.copy(enabled = enabled))
                                        }
                                    )
                                }
                            }

                            if (isEditing) {
                                Spacer(Modifier.height(10.dp))
                                TaskEditorInline(
                                    initial = task,
                                    onSave = { updated ->
                                        onSaveTask(updated)
                                        editingIndex = null
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TaskEditorInline(
    initial: PlugTask,
    onSave: (PlugTask) -> Unit
) {
    var hourText by remember(initial) { mutableStateOf(initial.hour.toString().padStart(2, '0')) }
    var minuteText by remember(initial) { mutableStateOf(initial.minute.toString().padStart(2, '0')) }
    var action by remember(initial) { mutableIntStateOf(initial.action) }
    var repeatMask by remember(initial) { mutableIntStateOf(initial.repeatMask) }

    val weekLabels = listOf("一", "二", "三", "四", "五", "六", "日")

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = hourText,
                onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) hourText = it },
                label = { Text("时 (0-23)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            )
            OutlinedTextField(
                value = minuteText,
                onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) minuteText = it },
                label = { Text("分 (0-59)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            )
        }

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = action == 1,
                onClick = { action = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
            ) { Text("开启") }
            SegmentedButton(
                selected = action == 0,
                onClick = { action = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
            ) { Text("关闭") }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            weekLabels.forEachIndexed { idx, label ->
                val bit = 1 shl idx
                val selected = (repeatMask and bit) != 0
                FilterChip(
                    selected = selected,
                    onClick = {
                        repeatMask = if (selected) repeatMask and bit.inv() else repeatMask or bit
                    },
                    label = { Text(label) }
                )
            }
            TextButton(onClick = {
                repeatMask = if ((repeatMask and 0x7F) == 0x7F) 0 else 0x7F
            }) {
                Text(if ((repeatMask and 0x7F) == 0x7F) "改为单次" else "每天")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Button(
                onClick = {
                    val h = (hourText.toIntOrNull() ?: initial.hour).coerceIn(0, 23)
                    val m = (minuteText.toIntOrNull() ?: initial.minute).coerceIn(0, 59)
                    onSave(
                        initial.copy(
                            hour = h,
                            minute = m,
                            action = action,
                            repeatMask = repeatMask,
                            enabled = true
                        )
                    )
                },
                shape = RoundedCornerShape(12.dp)
            ) {
                Spacer(Modifier.width(4.dp))
                Text("保存并启用")
                Spacer(Modifier.width(4.dp))
            }
        }
    }
}
