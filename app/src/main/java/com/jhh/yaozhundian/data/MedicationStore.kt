package com.jhh.yaozhundian.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * 药品配置与服药记录持久化。数据量很小，使用 SharedPreferences + JSON 即可，
 * 避免为几张表引入 Room/KSP 带来的构建复杂度。
 * 所有写入使用 commit()：闹钟触发后进程可能被系统立即回收，apply() 有丢数据风险。
 */
class MedicationStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadMedications(): List<Medication> {
        val raw = prefs.getString(KEY_MEDICATIONS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optLong("id", 0L)
                    val name = obj.optString("name", "")
                    if (id <= 0L || name.isBlank()) continue

                    val timesArray = obj.optJSONArray("times")
                    val times = if (timesArray != null) {
                        (0 until timesArray.length()).mapNotNull { index ->
                            timesArray.optString(index, null)
                                ?.takeIf { DoseKey.timePattern.matches(it) }
                        }
                    } else {
                        emptyList()
                    }

                    add(
                        Medication(
                            id = id,
                            name = name,
                            dosage = obj.optString("dosage", ""),
                            times = times.distinct().sorted(),
                            note = obj.optString("note", ""),
                            enabled = obj.optBoolean("enabled", true),
                            followUpMinutes = obj.optInt("followUpMinutes", 0)
                                .takeIf { it in ReminderPolicy.FOLLOW_UP_OPTIONS } ?: 0,
                        )
                    )
                }
            }
        } catch (_: JSONException) {
            emptyList()
        }
    }

    fun saveMedications(medications: List<Medication>) {
        val array = JSONArray()
        medications.forEach { medication ->
            val times = JSONArray()
            medication.times.forEach(times::put)
            array.put(
                JSONObject()
                    .put("id", medication.id)
                    .put("name", medication.name)
                    .put("dosage", medication.dosage)
                    .put("times", times)
                    .put("note", medication.note)
                    .put("enabled", medication.enabled)
                    .put("followUpMinutes", medication.followUpMinutes)
            )
        }
        prefs.edit().putString(KEY_MEDICATIONS, array.toString()).commit()
    }

    fun loadTakenKeys(): Set<String> = prefs.getStringSet(KEY_TAKEN, null) ?: emptySet()

    /** key -> 实际点击「已服用」的时间戳（毫秒）。老版本数据没有该字段，返回空映射。 */
    fun loadTakenAt(): Map<String, Long> {
        val raw = prefs.getString(KEY_TAKEN_AT, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            buildMap {
                for (key in obj.keys()) {
                    put(key, obj.optLong(key, 0L))
                }
            }
        } catch (_: JSONException) {
            emptyMap()
        }
    }

    fun hasTaken(key: String): Boolean = key in loadTakenKeys()

    fun setTaken(key: String, taken: Boolean, atMillis: Long = System.currentTimeMillis()) {
        // getStringSet 返回的是副本，但仍显式 toMutableSet，避免未来实现变化导致崩溃
        val keys = loadTakenKeys().toMutableSet()
        val times = loadTakenAt().toMutableMap()
        if (taken) {
            keys.add(key)
            times[key] = atMillis
        } else {
            keys.remove(key)
            times.remove(key)
        }
        prefs.edit()
            .putStringSet(KEY_TAKEN, keys)
            .putString(KEY_TAKEN_AT, encodeTakenAt(times))
            .commit()
    }

    /** 清理超过保留期的服药记录，返回被清理的条数。非法键一并清理。 */
    fun pruneTakenKeys(daysToKeep: Int): Int {
        val cutoff = LocalDate.now().minusDays(daysToKeep.toLong())
            .format(DateTimeFormatter.ISO_LOCAL_DATE)
        val keys = loadTakenKeys()
        val times = loadTakenAt()
        val keptKeys = keys.filter { key ->
            val date = DoseKey.dateOf(key) ?: return@filter false
            date >= cutoff
        }
        val keptTimes = times.filter { (key, _) ->
            val date = DoseKey.dateOf(key) ?: return@filter false
            date >= cutoff
        }
        if (keptKeys.size == keys.size && keptTimes.size == times.size) return 0
        prefs.edit()
            .putStringSet(KEY_TAKEN, keptKeys.toSet())
            .putString(KEY_TAKEN_AT, encodeTakenAt(keptTimes))
            .commit()
        return keys.size - keptKeys.size
    }

    private fun encodeTakenAt(times: Map<String, Long>): String {
        val obj = JSONObject()
        times.forEach { (key, millis) -> obj.put(key, millis) }
        return obj.toString()
    }

    fun addListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.registerOnSharedPreferenceChangeListener(listener)

    fun removeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(listener)

    companion object {
        private const val PREFS_NAME = "yaozhundian_prefs"
        private const val KEY_MEDICATIONS = "medications"
        const val KEY_TAKEN = "taken_keys"
        private const val KEY_TAKEN_AT = "taken_at"
    }
}
