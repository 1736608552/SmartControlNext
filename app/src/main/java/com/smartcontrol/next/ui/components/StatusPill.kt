package com.smartcontrol.next.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.smartcontrol.next.data.protocol.MqttConnectionStatus
import com.smartcontrol.next.data.protocol.MqttStatus
import com.smartcontrol.next.ui.theme.AmberWarn

@Composable
fun MqttStatusPill(
    status: MqttStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (dotColor, label) = when (status.status) {
        MqttConnectionStatus.CONNECTED -> MaterialTheme.colorScheme.primary to "MQTT 已连接"
        MqttConnectionStatus.CONNECTING -> AmberWarn to "连接中..."
        MqttConnectionStatus.DISCONNECTED -> Color(0xFF8A97A5) to "已断开"
        MqttConnectionStatus.ERROR -> MaterialTheme.colorScheme.error to "连接异常"
        MqttConnectionStatus.UNCONFIGURED -> Color(0xFF8A97A5) to "未配置 MQTT"
    }
    val animatedDot by animateColorAsState(dotColor, label = "mqttDot")

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(animatedDot)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun OnlineDot(
    online: Boolean,
    modifier: Modifier = Modifier
) {
    val color by animateColorAsState(
        targetValue = if (online) MaterialTheme.colorScheme.primary else Color(0xFF9AA5B1),
        label = "onlineDot"
    )
    Box(
        modifier = modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color)
    )
}
