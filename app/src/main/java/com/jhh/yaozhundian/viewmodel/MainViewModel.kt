package com.jhh.yaozhundian.viewmodel

import android.content.SharedPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhh.yaozhundian.data.Medication
import com.jhh.yaozhundian.data.MedicationStore
import com.jhh.yaozhundian.data.ReminderPolicy
import com.jhh.yaozhundian.reminder.AlarmScheduler
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainViewModel(
    private val store: MedicationStore,
    private val scheduler: AlarmScheduler,
) : ViewModel() {
    private val _medications = MutableStateFlow(store.loadMedications())
    val medications: StateFlow<List<Medication>> = _medications.asStateFlow()

    private val _takenKeys = MutableStateFlow(store.loadTakenKeys())
    val takenKeys: StateFlow<Set<String>> = _takenKeys.asStateFlow()

    private val _takenAt = MutableStateFlow(store.loadTakenAt())
    val takenAt: StateFlow<Map<String, Long>> = _takenAt.asStateFlow()

    private val _message = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val message: SharedFlow<String> = _message.asSharedFlow()

    private val clockFormat = SimpleDateFormat("HH:mm", Locale.US)
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    // 每分钟推进一次，界面跨过午夜后也能显示正确的日期与「已过计划时间」
    private val _today = MutableStateFlow(formatNow(dateFormat))
    val today: StateFlow<String> = _today.asStateFlow()

    private val _currentTime = MutableStateFlow(formatNow(clockFormat))
    val currentTime: StateFlow<String> = _currentTime.asStateFlow()

    private fun formatNow(format: SimpleDateFormat): String =
        format.format(Date(System.currentTimeMillis()))

    // 通知按钮在后台写入 SharedPreferences，用监听器让界面同步刷新
    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == MedicationStore.KEY_TAKEN) {
            _takenKeys.value = store.loadTakenKeys()
            _takenAt.value = store.loadTakenAt()
        }
    }

    init {
        store.addListener(prefsListener)
        store.pruneTakenKeys(ReminderPolicy.TAKEN_KEY_RETENTION_DAYS)
        if (_medications.value.isNotEmpty()) {
            scheduler.rescheduleAll(_medications.value, includeFollowUps = false)
        }
        viewModelScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                _today.value = dateFormat.format(Date(now))
                _currentTime.value = clockFormat.format(Date(now))
                delay(30_000)
            }
        }
    }

    override fun onCleared() {
        store.removeListener(prefsListener)
        super.onCleared()
    }

    fun addMedication(medication: Medication) {
        persist(_medications.value + medication)
        _message.tryEmit("已添加「${medication.name}」的提醒")
    }

    fun updateMedication(medication: Medication) {
        persist(_medications.value.map { if (it.id == medication.id) medication else it })
        _message.tryEmit("已保存修改")
    }

    fun deleteMedication(id: Long) {
        val target = _medications.value.firstOrNull { it.id == id } ?: return
        persist(_medications.value.filterNot { it.id == id })
        _message.tryEmit("已删除「${target.name}」")
    }

    fun setEnabled(id: Long, enabled: Boolean) {
        persist(_medications.value.map { if (it.id == id) it.copy(enabled = enabled) else it })
    }

    fun toggleTaken(key: String) {
        val taken = _takenKeys.value.contains(key)
        store.setTaken(key, !taken, System.currentTimeMillis())
        _takenKeys.value = store.loadTakenKeys()
        _takenAt.value = store.loadTakenAt()
        // 标记已服用后，排队中的补提醒和稍后提醒都不该再响
        if (!taken) cancelPendingFor(key)
    }

    private fun cancelPendingFor(key: String) {
        val parts = key.split('|')
        if (parts.size != 3) return
        val medicationId = parts[1].toLongOrNull() ?: return
        val medication = _medications.value.firstOrNull { it.id == medicationId } ?: return
        val timeIndex = medication.times.indexOf(parts[2])
        if (timeIndex < 0) return
        scheduler.cancelFollowUps(medicationId, timeIndex)
        scheduler.cancelSnooze(medicationId, timeIndex)
    }

    fun rescheduleAll() {
        scheduler.rescheduleAll(_medications.value)
        viewModelScope.launch { _message.emit("已重新安排全部提醒") }
    }

    fun testNotification() {
        scheduler.notifyTestReminder()
    }

    private fun persist(medications: List<Medication>) {
        // 先按旧列表取消，确保被删除药品的闹钟和通知也被清掉
        scheduler.cancelAll(_medications.value)
        store.saveMedications(medications)
        _medications.value = medications
        scheduler.rescheduleAll(medications)
    }
}
