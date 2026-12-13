package com.example.fridgerecipeapp.util

import android.content.Context

/** 应用设置（DeepSeek Key / 提醒开关） */
object Prefs {

    private const val FILE = "fridge_settings"
    const val KEY_API = "deepseek_api_key"
    const val KEY_REMINDER = "reminder_enabled"
    const val KEY_HOUR = "reminder_hour"
    const val KEY_URGENT = "urgent_days"

    /** 临期判定天数，默认 3 天，允许 1~7 天 */
    private const val DEFAULT_URGENT_DAYS = 3
    private val URGENT_RANGE = 1..7

    private fun prefs(context: Context) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun apiKey(context: Context): String {
        val saved = prefs(context).getString(KEY_API, "").orEmpty().trim()
        return saved.ifBlank { com.example.fridgerecipeapp.BuildConfig.DEEPSEEK_API_KEY.trim() }
    }

    fun saveApiKey(context: Context, key: String) {
        prefs(context).edit().putString(KEY_API, key.trim()).apply()
    }

    fun reminderEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_REMINDER, true)

    fun setReminderEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_REMINDER, enabled).apply()
    }

    fun reminderHour(context: Context): Int = prefs(context).getInt(KEY_HOUR, 9)

    fun urgentDays(context: Context): Int =
        prefs(context).getInt(KEY_URGENT, DEFAULT_URGENT_DAYS).coerceIn(URGENT_RANGE)

    fun setUrgentDays(context: Context, days: Int) {
        prefs(context).edit().putInt(KEY_URGENT, days.coerceIn(URGENT_RANGE)).apply()
    }
}
