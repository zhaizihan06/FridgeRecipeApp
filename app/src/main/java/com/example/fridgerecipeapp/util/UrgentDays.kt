package com.example.fridgerecipeapp.util

import android.content.Context
import com.example.module_reminder.ReminderRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 全局的「临期判定天数」。
 * 放在单例里，冰箱页和「我的」页的 ViewModel 共用同一个 StateFlow，改完立刻全局生效。
 */
object UrgentDays {

    private const val DEFAULT = 3
    private val RANGE = 1..7

    private val _days = MutableStateFlow(DEFAULT)
    val days: StateFlow<Int> = _days

    fun init(value: Int) {
        _days.value = value.coerceIn(RANGE)
    }

    /** 保存到 Prefs、同步给通知模块，并通知所有界面 */
    fun set(context: Context, value: Int) {
        val days = value.coerceIn(RANGE)
        Prefs.setUrgentDays(context, days)
        ReminderRegistry.warnDays = days
        _days.value = days
    }
}
