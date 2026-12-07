package com.jhh.yaozhundian

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.jhh.yaozhundian.data.MedicationStore
import com.jhh.yaozhundian.reminder.AlarmScheduler
import com.jhh.yaozhundian.ui.AppScreen
import com.jhh.yaozhundian.ui.FullScreenReminderActivity
import com.jhh.yaozhundian.ui.YaoZhunDianTheme
import com.jhh.yaozhundian.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    private val store by lazy { MedicationStore(applicationContext) }
    private val scheduler by lazy { AlarmScheduler(applicationContext) }

    private val notificationGranted = mutableStateOf(true)
    private val exactAlarmGranted = mutableStateOf(true)

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            notificationGranted.value = granted
        }

    private val viewModel: MainViewModel by lazy {
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MainViewModel(store, scheduler) as T
            }
        }
        ViewModelProvider(this, factory)[MainViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        notificationGranted.value = hasNotificationPermission()
        exactAlarmGranted.value = scheduler.canScheduleExactAlarms()

        setContent {
            YaoZhunDianTheme {
                AppScreen(
                    viewModel = viewModel,
                    notificationGranted = notificationGranted.value,
                    exactAlarmGranted = exactAlarmGranted.value,
                    onRequestNotification = ::requestNotification,
                    onRequestExactAlarm = ::requestExactAlarm,
                    onTestFullScreenAlarm = ::openFullScreenReminderTest,
                )
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission()) {
            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onResume() {
        super.onResume()
        notificationGranted.value = hasNotificationPermission()
        exactAlarmGranted.value = scheduler.canScheduleExactAlarms()
    }

    private fun hasNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED

    private fun requestNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission()) {
            // 被永久拒绝后系统不会再弹权限框，直接引导到应用设置页
            if (shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                openNotificationSettings()
            }
        } else {
            openNotificationSettings()
        }
    }

    private fun openFullScreenReminderTest() {
        startActivity(
            Intent(this, FullScreenReminderActivity::class.java).apply {
                putExtra(FullScreenReminderActivity.EXTRA_IS_TEST, true)
                putExtra(FullScreenReminderActivity.EXTRA_NAME, "测试药品")
                putExtra(FullScreenReminderActivity.EXTRA_DOSAGE, "1 片")
                putExtra(FullScreenReminderActivity.EXTRA_TIME, "现在")
            },
        )
    }

    private fun openNotificationSettings() {
        startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            },
        )
    }

    private fun requestExactAlarm() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || scheduler.canScheduleExactAlarms()) return
        try {
            startActivity(
                Intent(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:$packageName"),
                ),
            )
        } catch (_: ActivityNotFoundException) {
            startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:$packageName"),
                ),
            )
        }
    }
}
