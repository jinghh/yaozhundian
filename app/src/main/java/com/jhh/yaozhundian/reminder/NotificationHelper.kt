package com.jhh.yaozhundian.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.jhh.yaozhundian.MainActivity
import com.jhh.yaozhundian.R

object NotificationHelper {
    private const val CHANNEL_ID = "medication_reminder"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notification_channel_description)
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun show(
        context: Context,
        medicationId: Long,
        name: String,
        dosage: String,
        time: String,
        date: String,
        timeIndex: Int,
        isSnoozed: Boolean,
        isFollowUp: Boolean,
    ) {
        createChannel(context)

        val content = buildString {
            append(name)
            if (dosage.isNotBlank()) append(" · ").append(dosage)
        }
        val title = when {
            isFollowUp -> "还没服用吗？"
            isSnoozed -> "该吃药啦（稍后提醒）"
            else -> "该吃药啦"
        }

        val openApp = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            openApp,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(content)
            .setSubText("计划时间 $time")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .addAction(0, "已服用", actionIntent(context, ReminderReceiver.ACTION_TAKEN, medicationId, name, dosage, time, date, timeIndex))
            .addAction(0, "10 分钟后再提醒", actionIntent(context, ReminderReceiver.ACTION_SNOOZE, medicationId, name, dosage, time, date, timeIndex))
            .build()

        NotificationManagerCompat.from(context)
            .notify(ReminderReceiver.notificationId(medicationId, timeIndex), notification)
    }

    private fun actionIntent(
        context: Context,
        action: String,
        medicationId: Long,
        name: String,
        dosage: String,
        time: String,
        date: String,
        timeIndex: Int,
    ): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            this.action = action
            putExtra(ReminderReceiver.EXTRA_MEDICATION_ID, medicationId)
            putExtra(ReminderReceiver.EXTRA_TIME_INDEX, timeIndex)
            putExtra(ReminderReceiver.EXTRA_MED_NAME, name)
            putExtra(ReminderReceiver.EXTRA_DOSAGE, dosage)
            putExtra(ReminderReceiver.EXTRA_TIME, time)
            putExtra(ReminderReceiver.EXTRA_DATE, date)
        }
        return PendingIntent.getBroadcast(
            context,
            ReminderReceiver.requestCode(
                medicationId,
                timeIndex,
                if (action == ReminderReceiver.ACTION_SNOOZE) {
                    RequestKind.SNOOZE_ACTION
                } else {
                    RequestKind.TAKEN_ACTION
                },
            ),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
