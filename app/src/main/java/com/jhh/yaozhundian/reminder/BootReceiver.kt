package com.jhh.yaozhundian.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jhh.yaozhundian.data.MedicationStore

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val medications = MedicationStore(app).loadMedications()
        AlarmScheduler(app).rescheduleAll(medications)
    }
}
