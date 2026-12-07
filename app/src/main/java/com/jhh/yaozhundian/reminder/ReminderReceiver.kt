package com.jhh.yaozhundian.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.jhh.yaozhundian.data.DoseKey
import com.jhh.yaozhundian.data.MedicationStore
import com.jhh.yaozhundian.data.ReminderPolicy

/**
 * 同一药品同一时间的几种 PendingIntent 用途，掩码的高位互不相同。
 * 若共用 requestCode，FLAG_UPDATE_CURRENT 会覆盖已排好的闹钟。
 */
enum class RequestKind(val mask: Int) {
    ALARM(0),
    SNOOZE_ALARM(Int.MIN_VALUE),
    FOLLOWUP_ALARM(0x20000000),
    TAKEN_ACTION(0x40000000),
    SNOOZE_ACTION(0x60000000),
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val medicationId = intent.getLongExtra(EXTRA_MEDICATION_ID, -1L)
        val timeIndex = intent.getIntExtra(EXTRA_TIME_INDEX, -1)
        val time = intent.getStringExtra(EXTRA_TIME).orEmpty()
        val date = intent.getStringExtra(EXTRA_DATE).orEmpty()
        if (medicationId <= 0L || timeIndex < 0 || time.isBlank() || date.isBlank()) return

        val name = intent.getStringExtra(EXTRA_MED_NAME).orEmpty()
        val dosage = intent.getStringExtra(EXTRA_DOSAGE).orEmpty()
        val followUpMinutes = intent.getIntExtra(EXTRA_FOLLOW_UP_MINUTES, 0)
        val notificationId = notificationId(medicationId, timeIndex)
        val notificationManager = NotificationManagerCompat.from(app)
        val store = MedicationStore(app)
        val scheduler = AlarmScheduler(app)
        val takenKey = DoseKey.of(date, medicationId, time)
        val reminder = AlarmScheduler.ReminderIntent(
            medicationId = medicationId,
            name = name,
            dosage = dosage,
            time = time,
            date = date,
            timeIndex = timeIndex,
            followUpMinutes = followUpMinutes,
        )

        when (intent.action) {
            ACTION_TAKEN -> {
                store.setTaken(takenKey, true, System.currentTimeMillis())
                // 已确认服用，取消排队中的补提醒和稍后提醒
                scheduler.cancelFollowUps(medicationId, timeIndex)
                scheduler.cancelSnooze(medicationId, timeIndex)
                notificationManager.cancel(notificationId)
            }

            ACTION_SNOOZE -> {
                scheduler.snooze(reminder)
                // 用户选择稍后再说，不再发补提醒；新的稍后闹钟刚排好，不能取消
                scheduler.cancelFollowUps(medicationId, timeIndex)
                notificationManager.cancel(notificationId)
            }

            ACTION_REMIND -> {
                val isSnoozed = intent.getBooleanExtra(EXTRA_IS_SNOOZE, false)
                val alreadyTaken = store.hasTaken(takenKey)
                if (!alreadyTaken) {
                    NotificationHelper.show(
                        context = app,
                        medicationId = medicationId,
                        name = name,
                        dosage = dosage,
                        time = time,
                        date = date,
                        timeIndex = timeIndex,
                        isSnoozed = isSnoozed,
                        isFollowUp = false,
                    )
                }
                // 稍后提醒由基础闹钟负责安排次日，这里不再重复安排
                if (!isSnoozed) {
                    scheduler.scheduleNextDay(reminder)
                    if (!alreadyTaken && followUpMinutes > 0) {
                        scheduler.scheduleFollowUp(reminder, sequence = 0)
                    }
                }
            }

            ACTION_FOLLOWUP -> {
                if (store.hasTaken(takenKey)) {
                    notificationManager.cancel(notificationId)
                    return
                }
                val sequence = intent.getIntExtra(EXTRA_FOLLOWUP_INDEX, 0)
                NotificationHelper.show(
                    context = app,
                    medicationId = medicationId,
                    name = name,
                    dosage = dosage,
                    time = time,
                    date = date,
                    timeIndex = timeIndex,
                    isSnoozed = false,
                    isFollowUp = true,
                )
                if (sequence + 1 < ReminderPolicy.MAX_FOLLOW_UPS && followUpMinutes > 0) {
                    scheduler.scheduleFollowUp(reminder, sequence + 1)
                }
            }
        }
    }

    companion object {
        const val ACTION_REMIND = "com.jhh.yaozhundian.action.REMIND"
        const val ACTION_SNOOZE = "com.jhh.yaozhundian.action.SNOOZE"
        const val ACTION_TAKEN = "com.jhh.yaozhundian.action.TAKEN"
        const val ACTION_FOLLOWUP = "com.jhh.yaozhundian.action.FOLLOWUP"

        const val EXTRA_MEDICATION_ID = "medication_id"
        const val EXTRA_TIME_INDEX = "time_index"
        const val EXTRA_MED_NAME = "medication_name"
        const val EXTRA_DOSAGE = "dosage"
        const val EXTRA_TIME = "time"
        const val EXTRA_DATE = "date"
        const val EXTRA_IS_SNOOZE = "is_snooze"
        const val EXTRA_FOLLOW_UP_MINUTES = "follow_up_minutes"
        const val EXTRA_FOLLOWUP_INDEX = "followup_index"

        /**
         * sequence 只参与低位编码，四种用途的高位掩码不同，因此即使补提醒有多轮
         * 也不会和普通闹钟、通知按钮的 PendingIntent 冲突。
         */
        fun requestCode(
            medicationId: Long,
            timeIndex: Int,
            kind: RequestKind,
            sequence: Int = 0,
        ): Int = (baseCode(medicationId, timeIndex) xor kind.mask) xor (sequence and 0x0F)

        fun notificationId(medicationId: Long, timeIndex: Int): Int = baseCode(medicationId, timeIndex)

        private fun baseCode(medicationId: Long, timeIndex: Int): Int =
            medicationId.toInt() * MAX_TIMES_PER_DAY + timeIndex

        private const val MAX_TIMES_PER_DAY = 16
    }
}
