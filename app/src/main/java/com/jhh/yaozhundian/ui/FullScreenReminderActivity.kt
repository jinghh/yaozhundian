package com.jhh.yaozhundian.ui

import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhh.yaozhundian.data.DoseKey
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * 全屏提醒页。当前仅作为测试入口，用来预览全屏闹钟的实际效果；
 * 正式到点提醒仍然是通知栏提醒。
 */
class FullScreenReminderActivity : ComponentActivity() {
    private var ringtone: Ringtone? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 锁屏时显示并点亮屏幕，尽量接近系统闹钟的体验
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }

        playAlarmSound()

        val isTest = intent.getBooleanExtra(EXTRA_IS_TEST, false)
        val name = intent.getStringExtra(EXTRA_NAME).orEmpty().ifBlank { "测试提醒" }
        val dosage = intent.getStringExtra(EXTRA_DOSAGE).orEmpty()
        val time = intent.getStringExtra(EXTRA_TIME).orEmpty().ifBlank { "现在" }

        setContent {
            YaoZhunDianTheme {
                FullScreenReminderScreen(
                    isTest = isTest,
                    name = name,
                    dosage = dosage,
                    time = time,
                    onClose = ::finish,
                )
            }
        }
    }

    private fun playAlarmSound() {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val ringtone = RingtoneManager.getRingtone(this, uri) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ringtone.isLooping = true
        }
        ringtone.play()
        this.ringtone = ringtone
    }

    override fun onStop() {
        ringtone?.stop()
        super.onStop()
    }

    override fun onDestroy() {
        ringtone?.stop()
        ringtone = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_IS_TEST = "is_test"
        const val EXTRA_NAME = "name"
        const val EXTRA_DOSAGE = "dosage"
        const val EXTRA_TIME = "time"
    }
}

@Composable
private fun FullScreenReminderScreen(
    isTest: Boolean,
    name: String,
    dosage: String,
    time: String,
    onClose: () -> Unit,
) {
    var now by remember { mutableStateOf(DoseKey.formatTakenAt(System.currentTimeMillis())) }
    LaunchedEffect(Unit) {
        while (isActive) {
            now = DoseKey.formatTakenAt(System.currentTimeMillis())
            delay(1_000)
        }
    }

    val onPrimary = MaterialTheme.colorScheme.onPrimary
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (isTest) {
                Text(
                    text = "测试模式",
                    style = MaterialTheme.typography.labelLarge,
                    color = onPrimary.copy(alpha = 0.75f),
                )
                Spacer(Modifier.height(24.dp))
            }

            Text(
                text = now,
                fontSize = 64.sp,
                fontWeight = FontWeight.Light,
                color = onPrimary,
            )
            Spacer(Modifier.height(48.dp))
            Text("该吃药啦", style = MaterialTheme.typography.headlineMedium, color = onPrimary)
            Spacer(Modifier.height(12.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = onPrimary,
            )
            if (dosage.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(dosage, style = MaterialTheme.typography.titleMedium, color = onPrimary)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "计划时间 $time",
                style = MaterialTheme.typography.bodyMedium,
                color = onPrimary.copy(alpha = 0.8f),
            )

            Spacer(Modifier.height(64.dp))
            Button(
                onClick = onClose,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = onPrimary,
                    contentColor = MaterialTheme.colorScheme.primary,
                ),
            ) { Text("已服用", style = MaterialTheme.typography.titleMedium) }

            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onClose,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = onPrimary),
            ) { Text("稍后 10 分钟再提醒", style = MaterialTheme.typography.titleMedium) }
        }
    }
}
