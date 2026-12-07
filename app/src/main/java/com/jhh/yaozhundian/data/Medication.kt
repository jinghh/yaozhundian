package com.jhh.yaozhundian.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 一条药品配置。times 使用 "HH:mm" 24 小时制，存为字符串便于持久化和比较。
 */
data class Medication(
    val id: Long,
    val name: String,
    val dosage: String,
    val times: List<String>,
    val note: String = "",
    val enabled: Boolean = true,
    /** 漏服补提醒间隔（分钟），0 表示关闭。 */
    val followUpMinutes: Int = 0,
) {
    companion object {
        fun create(
            name: String,
            dosage: String,
            times: List<String>,
            note: String,
            followUpMinutes: Int = 0,
        ): Medication = Medication(
            id = System.currentTimeMillis(),
            name = name.trim(),
            dosage = dosage.trim(),
            times = times.distinct().sorted(),
            note = note.trim(),
            followUpMinutes = followUpMinutes.takeIf { it in ReminderPolicy.FOLLOW_UP_OPTIONS } ?: 0,
        )
    }
}

object ReminderPolicy {
    /** 允许的补提醒间隔，0 表示不补提醒。 */
    val FOLLOW_UP_OPTIONS = listOf(0, 15, 30, 60)

    /** 一次计划时间最多补提醒次数。 */
    const val MAX_FOLLOW_UPS = 2

    /** 服药记录保留天数。 */
    const val TAKEN_KEY_RETENTION_DAYS = 90
}

object DoseKey {
    val timePattern = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")
    private const val DATE_LENGTH = 10
    private val CLOCK_WITH_SECONDS: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

    /** 实际服用时刻，精确到秒，使用设备本地时区。 */
    fun formatTakenAt(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalTime().format(CLOCK_WITH_SECONDS)

    fun today(): String = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)

    /** 计算已过期时长，未过期或时间格式非法时返回 null。 */
    fun formatOverdue(planTime: String, currentTime: String): String? {
        val plan = toMinutes(planTime) ?: return null
        val now = toMinutes(currentTime) ?: return null
        val overdueMinutes = now - plan
        if (overdueMinutes <= 0) return null

        val hours = overdueMinutes / 60
        val minutes = overdueMinutes % 60
        return when {
            hours == 0 -> "已过期 $minutes 分钟"
            minutes == 0 -> "已过期 $hours 小时"
            else -> "已过期 ${hours}小时${minutes}分钟"
        }
    }

    private fun toMinutes(value: String): Int? {
        if (!timePattern.matches(value)) return null
        val parts = value.split(":")
        return parts[0].toIntOrNull()?.let { hour ->
            parts[1].toIntOrNull()?.let { minute -> hour * 60 + minute }
        }
    }

    fun of(date: String, medicationId: Long, time: String): String = "$date|$medicationId|$time"

    /** 从记录键中安全取出日期前缀，非法键返回 null。 */
    fun dateOf(key: String): String? =
        key.takeIf { it.length > DATE_LENGTH && it[DATE_LENGTH] == '|' }
            ?.substring(0, DATE_LENGTH)
            ?.takeIf { runCatching { LocalDate.parse(it) }.isSuccess }
}
