package com.jhh.yaozhundian.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jhh.yaozhundian.data.DoseKey
import com.jhh.yaozhundian.data.Medication
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private data class DoseHistoryItem(
    val time: String,
    val name: String,
    val taken: Boolean,
    val takenAtMillis: Long?,
)

private data class DayHistory(
    val date: String,
    val label: String,
    val taken: Int,
    val total: Int,
    val items: List<DoseHistoryItem>,
)

@Composable
fun HistoryScreen(
    medications: List<Medication>,
    takenKeys: Set<String>,
    takenAt: Map<String, Long>,
    today: String,
) {
    var expandedDate by remember { mutableStateOf<String?>(null) }

    val days = remember(medications, takenKeys, takenAt, today) {
        val base = runCatching { LocalDate.parse(today) }.getOrElse { LocalDate.now() }
        (0 downTo -6).map { offset ->
            val date = base.plusDays(offset.toLong())
            val dateString = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
            val items = medications
                .filter { it.enabled }
                .flatMap { medication ->
                    medication.times.map { time ->
                        val key = DoseKey.of(dateString, medication.id, time)
                        DoseHistoryItem(
                            time = time,
                            name = medication.name,
                            taken = key in takenKeys,
                            takenAtMillis = takenAt[key],
                        )
                    }
                }
                .sortedBy { it.time }

            DayHistory(
                date = dateString,
                label = if (offset == 0) {
                    "今天"
                } else {
                    "${date.monthValue}/${date.dayOfMonth} " +
                        date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                },
                taken = items.count { it.taken },
                total = items.size,
                items = items,
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text("用药记录", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "最近 7 天，点击某天查看明细",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        items(days, key = { it.date }) { day ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        expandedDate = if (expandedDate == day.date) null else day.date
                    },
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(
                            text = day.label,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${day.taken}/${day.total}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { if (day.total == 0) 0f else day.taken.toFloat() / day.total },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (expandedDate == day.date) {
                        Spacer(Modifier.height(12.dp))
                        if (day.items.isEmpty()) {
                            Text(
                                text = "当天没有用药安排",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            day.items.forEach { item ->
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                    Text(
                                        text = item.time,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(0.25f),
                                    )
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = if (!item.taken) {
                                            "未服用"
                                        } else if (item.takenAtMillis != null) {
                                            "已服用 ${DoseKey.formatTakenAt(item.takenAtMillis)}"
                                        } else {
                                            "已服用"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (item.taken) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
