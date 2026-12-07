package com.jhh.yaozhundian.ui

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jhh.yaozhundian.data.DoseKey
import com.jhh.yaozhundian.data.Medication

private data class DoseUi(
    val medication: Medication,
    val time: String,
    val key: String,
    val taken: Boolean,
    val takenAtMillis: Long?,
    val past: Boolean,
    val overdue: String?,
    val isNext: Boolean,
)

@Composable
fun TodayScreen(
    medications: List<Medication>,
    takenKeys: Set<String>,
    takenAt: Map<String, Long>,
    today: String,
    currentTime: String,
    onToggle: (String) -> Unit,
    onGoToMedications: () -> Unit,
) {
    val doses = remember(medications, takenKeys, takenAt, today, currentTime) {
        val items = medications
            .filter { it.enabled }
            .flatMap { medication ->
                medication.times.map { time ->
                    val key = DoseKey.of(today, medication.id, time)
                    val taken = key in takenKeys
                    DoseUi(
                        medication = medication,
                        time = time,
                        key = key,
                        taken = taken,
                        takenAtMillis = takenAt[key],
                        past = time < currentTime,
                        overdue = if (taken) null else DoseKey.formatOverdue(time, currentTime),
                        isNext = false,
                    )
                }
            }
            .sortedBy { it.time }

        // 最近一个还没到点且未服用的任务，标记为「下一次」
        val nextKey = items.firstOrNull { !it.taken && !it.past }?.key
        items.map { if (it.key == nextKey) it.copy(isNext = true) else it }
    }
    val takenCount = doses.count { it.taken }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("今天的用药计划", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "$takenCount / ${doses.size} 已服用",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { if (doses.isEmpty()) 0f else takenCount.toFloat() / doses.size },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        if (doses.isEmpty()) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("今天还没有用药安排", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onGoToMedications) { Text("去添加药品") }
                }
            }
        }

        items(doses, key = { it.key }) { dose ->
            DoseCard(dose = dose, onToggle = onToggle)
        }
    }
}

@Composable
private fun DoseCard(dose: DoseUi, onToggle: (String) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = if (dose.isNext) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        } else {
            CardDefaults.cardColors()
        },
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = dose.time,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = dose.medication.name,
                    style = MaterialTheme.typography.titleMedium,
                )
                if (dose.isNext) {
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(4.dp),
                    ) {
                        Text(
                            text = " 下一次 ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
                val detail = buildString {
                    if (dose.medication.dosage.isNotBlank()) append(dose.medication.dosage)
                    if (dose.medication.note.isNotBlank()) {
                        if (isNotBlank()) append(" · ")
                        append(dose.medication.note)
                    }
                }
                if (detail.isNotBlank()) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (dose.taken && dose.takenAtMillis != null) {
                    Text(
                        text = "已于 ${DoseKey.formatTakenAt(dose.takenAtMillis)} 服用",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (dose.overdue != null) {
                    Text(
                        text = dose.overdue,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            if (dose.taken) {
                FilledTonalButton(onClick = { onToggle(dose.key) }) { Text("已服用") }
            } else {
                OutlinedButton(onClick = { onToggle(dose.key) }) { Text("标记服用") }
            }
        }
    }
}
