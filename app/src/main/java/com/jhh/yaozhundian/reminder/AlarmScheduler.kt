package com.jhh.yaozhundian.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import com.jhh.yaozhundian.data.DoseKey
import com.jhh.yaozhundian.data.Medication
import com.jhh.yaozhundian.data.ReminderPolicy
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * 统一管理所有提醒闹钟。药品列表是唯一数据源：每次变更先取消旧闹钟，再重新安排。
 */
class AlarmScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val notificationManager = NotificationManagerCompat.from(appContext)

    /**
     * @param includeFollowUps 是否取消已排队的补提醒。App 启动恢复时传 false，
     * 避免仅仅打开 App 就把今天的兜底提醒抹掉；药品变更与系统重启时传 true。
     */
    fun rescheduleAll(medications: List<Medication>, includeFollowUps: Boolean = true) {
        cancelAll(medications, includeFollowUps)
        medications.filter { it.enabled }.forEach { medication ->
            medication.times.forEachIndexed { index, time ->
                schedule(
                    medication = medication,
                    timeIndex = index,
                    time = time,
                    isSnoozed = false,
                    trigger = nextOccurrence(time),
                    followUpMinutes = medication.followUpMinutes,
                )
            }
        }
    }

    /** 基础提醒触发后安排下一天，避免同一闹钟在当天重复触发。 */
    fun scheduleNextDay(reminder: ReminderIntent) {
        val medication = Medication(
            id = reminder.medicationId,
            name = reminder.name,
            dosage = reminder.dosage,
            times = listOf(reminder.time),
            followUpMinutes = reminder.followUpMinutes,
        )
        schedule(
            medication = medication,
            timeIndex = reminder.timeIndex,
            time = reminder.time,
            isSnoozed = false,
            trigger = nextOccurrence(reminder.time),
            followUpMinutes = reminder.followUpMinutes,
        )
    }

    /** 用户点击「稍后提醒」：10 分钟后再响，但沿用原计划的日期去记录已服用。 */
    fun snooze(reminder: ReminderIntent) {
        val medication = Medication(
            id = reminder.medicationId,
            name = reminder.name,
            dosage = reminder.dosage,
            times = listOf(reminder.time),
            followUpMinutes = reminder.followUpMinutes,
        )
        val trigger = Occurrence(
            millis = System.currentTimeMillis() + SNOOZE_DELAY_MS,
            date = reminder.date,
        )
        schedule(
            medication = medication,
            timeIndex = reminder.timeIndex,
            time = reminder.time,
            isSnoozed = true,
            trigger = trigger,
            followUpMinutes = reminder.followUpMinutes,
        )
    }

    /** 到点未确认时，按药品配置间隔安排第 sequence 轮补提醒。 */
    fun scheduleFollowUp(reminder: ReminderIntent, sequence: Int) {
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_FOLLOWUP
            putExtra(ReminderReceiver.EXTRA_MEDICATION_ID, reminder.medicationId)
            putExtra(ReminderReceiver.EXTRA_TIME_INDEX, reminder.timeIndex)
            putExtra(ReminderReceiver.EXTRA_MED_NAME, reminder.name)
            putExtra(ReminderReceiver.EXTRA_DOSAGE, reminder.dosage)
            putExtra(ReminderReceiver.EXTRA_TIME, reminder.time)
            putExtra(ReminderReceiver.EXTRA_DATE, reminder.date)
            putExtra(ReminderReceiver.EXTRA_FOLLOW_UP_MINUTES, reminder.followUpMinutes)
            putExtra(ReminderReceiver.EXTRA_FOLLOWUP_INDEX, sequence)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            ReminderReceiver.requestCode(
                reminder.medicationId,
                reminder.timeIndex,
                RequestKind.FOLLOWUP_ALARM,
                sequence,
            ),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        setAlarm(System.currentTimeMillis() + reminder.followUpMinutes * 60_000L, pendingIntent)
        NotificationHelper.createChannel(appContext)
    }

    fun cancelAll(medications: List<Medication>, includeFollowUps: Boolean = true) {
        medications.forEach { medication ->
            medication.times.forEachIndexed { index, _ ->
                cancel(ReminderReceiver.requestCode(medication.id, index, RequestKind.ALARM))
                cancelSnooze(medication.id, index)
                if (includeFollowUps) cancelFollowUps(medication.id, index)
                notificationManager.cancel(notificationId(medication.id, index))
            }
        }
    }

    fun cancelSnooze(medicationId: Long, timeIndex: Int) {
        cancel(ReminderReceiver.requestCode(medicationId, timeIndex, RequestKind.SNOOZE_ALARM))
    }

    fun cancelFollowUps(medicationId: Long, timeIndex: Int) {
        repeat(ReminderPolicy.MAX_FOLLOW_UPS) { sequence ->
            cancel(
                ReminderReceiver.requestCode(
                    medicationId,
                    timeIndex,
                    RequestKind.FOLLOWUP_ALARM,
                    sequence,
                )
            )
        }
    }

    fun canScheduleExactAlarms(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    fun notifyTestReminder() {
        NotificationHelper.show(
            context = appContext,
            medicationId = TEST_MEDICATION_ID,
            name = "测试提醒",
            dosage = "看到这条通知就说明通知权限已开启",
            time = "现在",
            date = DoseKey.today(),
            timeIndex = 0,
            isSnoozed = false,
            isFollowUp = false,
        )
    }

    private fun schedule(
        medication: Medication,
        timeIndex: Int,
        time: String,
        isSnoozed: Boolean,
        trigger: Occurrence,
        followUpMinutes: Int,
    ) {
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_REMIND
            putExtra(ReminderReceiver.EXTRA_MEDICATION_ID, medication.id)
            putExtra(ReminderReceiver.EXTRA_TIME_INDEX, timeIndex)
            putExtra(ReminderReceiver.EXTRA_MED_NAME, medication.name)
            putExtra(ReminderReceiver.EXTRA_DOSAGE, medication.dosage)
            putExtra(ReminderReceiver.EXTRA_TIME, time)
            putExtra(ReminderReceiver.EXTRA_DATE, trigger.date)
            putExtra(ReminderReceiver.EXTRA_IS_SNOOZE, isSnoozed)
            putExtra(ReminderReceiver.EXTRA_FOLLOW_UP_MINUTES, followUpMinutes)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            ReminderReceiver.requestCode(
                medication.id,
                timeIndex,
                if (isSnoozed) RequestKind.SNOOZE_ALARM else RequestKind.ALARM,
            ),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        setAlarm(trigger.millis, pendingIntent)
        NotificationHelper.createChannel(appContext)
    }

    private fun setAlarm(millis: Long, pendingIntent: PendingIntent) {
        if (canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pendingIntent)
        } else {
            // 没有精确闹钟权限时退化为模糊闹钟，仍可在低电耗下送达
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pendingIntent)
        }
    }

    private fun cancel(requestCode: Int) {
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            Intent(appContext, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.cancel(pendingIntent)
    }

    private fun nextOccurrence(time: String): Occurrence {
        val parts = time.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 8
        val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (!calendar.after(Calendar.getInstance())) {
            calendar.add(Calendar.DATE, 1)
        }
        return Occurrence(
            millis = calendar.timeInMillis,
            date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(calendar.time),
        )
    }

    private data class Occurrence(val millis: Long, val date: String)

    data class ReminderIntent(
        val medicationId: Long,
        val name: String,
        val dosage: String,
        val time: String,
        val date: String,
        val timeIndex: Int,
        val followUpMinutes: Int = 0,
    )

    companion object {
        private const val SNOOZE_DELAY_MS = 10 * 60 * 1000L
        private const val TEST_MEDICATION_ID = 9_000_000_000L

        private fun notificationId(medicationId: Long, timeIndex: Int) =
            ReminderReceiver.notificationId(medicationId, timeIndex)
    }
}
