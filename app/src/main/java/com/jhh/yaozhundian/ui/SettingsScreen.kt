package com.jhh.yaozhundian.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(
    notificationGranted: Boolean,
    exactAlarmGranted: Boolean,
    onRequestNotification: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onTestNotification: () -> Unit,
    onTestFullScreenAlarm: () -> Unit,
    onReschedule: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("设置", style = MaterialTheme.typography.headlineSmall)
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("通知权限", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (notificationGranted) "已开启，可以正常显示用药提醒" else "未开启，提醒将无法弹出",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (notificationGranted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                    if (!notificationGranted) {
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onRequestNotification) { Text("开启通知权限") }
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("精确闹钟权限", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (exactAlarmGranted) "已开启，提醒会准时送达" else "未开启，提醒可能延迟数分钟",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (exactAlarmGranted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                    if (!exactAlarmGranted) {
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onRequestExactAlarm) { Text("开启精确闹钟") }
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("提醒自检", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "不确定通知是否正常？发一条测试提醒看看。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onTestNotification) { Text("发送测试提醒") }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onTestFullScreenAlarm) { Text("测试全屏闹钟") }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onReschedule) { Text("重新安排全部提醒") }
                }
            }
        }

        item {
            Text(
                text = "药准点 · 所有数据仅保存在本机，不会上传。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
