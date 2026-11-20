package com.example.fridgerecipeapp.util

import android.content.Context

/** 应用设置（DeepSeek Key / 提醒开关） */
object Prefs {

    private const val FILE = "fridge_settings"
    const val KEY_API = "deepseek_api_key"
    const val KEY_REMINDER = "reminder_enabled"
    const val KEY_HOUR = "reminder_hour"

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
}
