package com.jhh.yaozhundian.core

import com.jhh.yaozhundian.data.DoseKey
import com.jhh.yaozhundian.data.Medication
import com.jhh.yaozhundian.data.ReminderPolicy
import com.jhh.yaozhundian.reminder.ReminderReceiver
import com.jhh.yaozhundian.reminder.RequestKind
import org.junit.Assert.assertEquals
import java.time.Instant
import java.util.TimeZone
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 覆盖闹钟编码、服药记录键与时间格式这些纯逻辑，防止后续改动引入静默覆盖。 */
class ReminderLogicTest {

    @Test
    fun doseKey_canRoundTripDate() {
        val key = DoseKey.of("2026-12-05", 123456L, "08:30")
        assertEquals("2026-12-05|123456|08:30", key)
        assertEquals("2026-12-05", DoseKey.dateOf(key))
    }

    @Test
    fun doseKey_rejectsMalformedKeys() {
        assertNull(DoseKey.dateOf("garbage"))
        assertNull(DoseKey.dateOf("2026-13-99|1|08:30"))
        assertNull(DoseKey.dateOf("2026-12-05 1 08:30"))
    }

    @Test
    fun timePattern_acceptsOnlyValid24HourTimes() {
        assertTrue(DoseKey.timePattern.matches("00:00"))
        assertTrue(DoseKey.timePattern.matches("09:05"))
        assertTrue(DoseKey.timePattern.matches("23:59"))
        assertFalse(DoseKey.timePattern.matches("24:00"))
        assertFalse(DoseKey.timePattern.matches("9:05"))
        assertFalse(DoseKey.timePattern.matches("12:60"))
    }

    @Test
    fun requestCodes_areDistinctBetweenPurposes() {
        val medicationId = 1_760_000_000_000L
        val timeIndex = 3
        val codes = RequestKind.entries.map {
            ReminderReceiver.requestCode(medicationId, timeIndex, it)
        }
        assertEquals("五种 PendingIntent 用途不能共用 requestCode", codes.size, codes.toSet().size)
    }

    @Test
    fun requestCodes_areDistinctBetweenFollowUpRounds() {
        val medicationId = 1_760_000_000_000L
        val timeIndex = 1
        val codes = (0 until ReminderPolicy.MAX_FOLLOW_UPS).map { sequence ->
            ReminderReceiver.requestCode(medicationId, timeIndex, RequestKind.FOLLOWUP_ALARM, sequence)
        }
        assertEquals(codes.size, codes.toSet().size)
        assertFalse(codes.contains(ReminderReceiver.requestCode(medicationId, timeIndex, RequestKind.ALARM)))
    }

    @Test
    fun medication_normalizesTimesAndFollowUpMinutes() {
        val medication = Medication.create(
            name = "  维生素  ",
            dosage = " 1 片 ",
            times = listOf("20:00", "08:00", "20:00"),
            note = " 饭后 ",
            followUpMinutes = 45,
        )
        assertEquals("维生素", medication.name)
        assertEquals(listOf("08:00", "20:00"), medication.times)
        assertEquals(0, medication.followUpMinutes)

        val withFollowUp = medication.copy(followUpMinutes = 30)
        assertTrue(withFollowUp.followUpMinutes in ReminderPolicy.FOLLOW_UP_OPTIONS)
    }

    @Test
    fun takenAt_isFormattedToSecondsInLocalTime() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("GMT+08:00"))
            val millis = Instant.parse("2026-12-05T00:34:56Z").toEpochMilli()
            assertEquals("08:34:56", DoseKey.formatTakenAt(millis))
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun overdueTime_isFormattedWithHoursAndMinutes() {
        assertEquals("已过期 34 分钟", DoseKey.formatOverdue("12:00", "12:34"))
        assertEquals("已过期 2小时5分钟", DoseKey.formatOverdue("08:00", "10:05"))
        assertEquals("已过期 3 小时", DoseKey.formatOverdue("08:00", "11:00"))
        assertNull(DoseKey.formatOverdue("08:00", "07:59"))
        assertNull(DoseKey.formatOverdue("08:00", "08:00"))
        assertNull(DoseKey.formatOverdue("bad", "08:00"))
    }
}
