package com.jhh.yaozhundian.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.jhh.yaozhundian.data.Medication
import com.jhh.yaozhundian.data.ReminderPolicy
import java.util.Locale

@Composable
fun AddMedicationDialog(
    medication: Medication? = null,
    onDismiss: () -> Unit,
    onSave: (Medication) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(medication?.name.orEmpty()) }
    var dosage by rememberSaveable { mutableStateOf(medication?.dosage.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(medication?.note.orEmpty()) }
    // 时间列表是普通可变列表，不需要跨进程保存，用 remember 即可
    var times by remember { mutableStateOf(medication?.times ?: emptyList()) }
    var followUpMinutes by rememberSaveable { mutableIntStateOf(medication?.followUpMinutes ?: 0) }
    var error by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    fun showTimePicker(index: Int) {
        val parts = times.getOrNull(index)?.split(":")
        val hour = parts?.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 8
        val minute = parts?.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        TimePickerDialog(
            context,
            { _, selectedHour, selectedMinute ->
                val value = String.format(Locale.US, "%02d:%02d", selectedHour, selectedMinute)
                times = if (index < times.size) {
                    times.mapIndexed { i, current -> if (i == index) value else current }
                        .distinct()
                        .sorted()
                } else {
                    (times + value).distinct().sorted()
                }
                error = null
            },
            hour,
            minute,
            true,
        ).show()
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            // 限制最大高度，避免内容多时把按钮顶出屏幕
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.9f),
        ) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    text = if (medication == null) "添加药品" else "编辑药品",
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(12.dp))

                // 只有表单区滚动，标题和底部按钮始终固定可见
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; error = null },
                        label = { Text("药品名称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = dosage,
                        onValueChange = { dosage = it; error = null },
                        label = { Text("用量，例如：1 片") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(16.dp))

                    Text("提醒时间（可添加多个）", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))

                    times.forEachIndexed { index, time ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = time,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { showTimePicker(index) }) { Text("修改") }
                            IconButton(onClick = { times = times.filterIndexed { i, _ -> i != index } }) {
                                Icon(Icons.Default.Close, contentDescription = "删除时间")
                            }
                        }
                    }

                    TextButton(onClick = { showTimePicker(times.size) }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("添加时间")
                    }
                    Spacer(Modifier.height(8.dp))

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it; error = null },
                        label = { Text("备注（选填）") },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(Modifier.height(16.dp))
                    Text("漏服补提醒", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "到点未确认时，按间隔最多再提醒 2 次",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReminderPolicy.FOLLOW_UP_OPTIONS.forEach { minutes ->
                            val label = if (minutes == 0) "关闭" else "$minutes 分钟"
                            if (followUpMinutes == minutes) {
                                Button(onClick = { followUpMinutes = minutes }) { Text(label) }
                            } else {
                                OutlinedButton(onClick = { followUpMinutes = minutes }) { Text(label) }
                            }
                        }
                    }
                }

                // 错误提示固定在按钮上方，校验失败时一定能看到
                error?.let { message ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) { Text("取消") }
                    Button(
                        onClick = {
                            when {
                                name.isBlank() -> error = "请填写药品名称"
                                times.isEmpty() -> error = "请至少添加一个提醒时间"
                                else -> {
                                    val result = if (medication == null) {
                                        Medication.create(name, dosage, times, note, followUpMinutes)
                                    } else {
                                        medication.copy(
                                            name = name.trim(),
                                            dosage = dosage.trim(),
                                            times = times.distinct().sorted(),
                                            note = note.trim(),
                                            followUpMinutes = followUpMinutes,
                                        )
                                    }
                                    onSave(result)
                                }
                            }
                        },
                    ) { Text("保存") }
                }
            }
        }
    }
}
