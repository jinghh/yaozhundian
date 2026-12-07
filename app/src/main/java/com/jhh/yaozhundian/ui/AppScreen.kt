package com.jhh.yaozhundian.ui

import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jhh.yaozhundian.data.Medication
import com.jhh.yaozhundian.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScreen(
    viewModel: MainViewModel,
    notificationGranted: Boolean,
    exactAlarmGranted: Boolean,
    onRequestNotification: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onTestFullScreenAlarm: () -> Unit,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Medication?>(null) }

    val medications by viewModel.medications.collectAsStateWithLifecycle()
    val takenKeys by viewModel.takenKeys.collectAsStateWithLifecycle()
    val takenAt by viewModel.takenAt.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
    val currentTime by viewModel.currentTime.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val fab: @Composable () -> Unit = if (selectedTab == 1) {
        {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "添加药品")
            }
        }
    } else {
        {}
    }

    LaunchedEffect(Unit) {
        viewModel.message.collect { text ->
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("药准点", fontWeight = FontWeight.Bold) },
                actions = {
                    if (!notificationGranted || !exactAlarmGranted) {
                        IconButton(onClick = onRequestNotification) {
                            Icon(Icons.Default.Notifications, contentDescription = "开启提醒权限")
                        }
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Home, contentDescription = null) },
                    label = { Text("今日") },
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                    label = { Text("药品") },
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Check, contentDescription = null) },
                    label = { Text("记录") },
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("设置") },
                )
            }
        },
        floatingActionButton = fab,
    ) { innerPadding ->
        Surface(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            color = MaterialTheme.colorScheme.background,
        ) {
            when (selectedTab) {
                0 -> TodayScreen(
                    medications = medications,
                    takenKeys = takenKeys,
                    takenAt = takenAt,
                    today = today,
                    currentTime = currentTime,
                    onToggle = viewModel::toggleTaken,
                    onGoToMedications = { selectedTab = 1 },
                )

                1 -> MedicationsScreen(
                    medications = medications,
                    onAdd = { showAddDialog = true },
                    onEdit = { editing = it },
                    onDelete = viewModel::deleteMedication,
                    onEnabledChange = viewModel::setEnabled,
                )

                2 -> HistoryScreen(
                    medications = medications,
                    takenKeys = takenKeys,
                    takenAt = takenAt,
                    today = today,
                )

                3 -> SettingsScreen(
                    notificationGranted = notificationGranted,
                    exactAlarmGranted = exactAlarmGranted,
                    onRequestNotification = onRequestNotification,
                    onRequestExactAlarm = onRequestExactAlarm,
                    onTestNotification = viewModel::testNotification,
                    onTestFullScreenAlarm = onTestFullScreenAlarm,
                    onReschedule = viewModel::rescheduleAll,
                )
            }
        }
    }

    if (showAddDialog) {
        AddMedicationDialog(
            onDismiss = { showAddDialog = false },
            onSave = { medication ->
                viewModel.addMedication(medication)
                showAddDialog = false
            },
        )
    }

    editing?.let { medication ->
        AddMedicationDialog(
            medication = medication,
            onDismiss = { editing = null },
            onSave = { updated ->
                viewModel.updateMedication(updated)
                editing = null
            },
        )
    }
}
