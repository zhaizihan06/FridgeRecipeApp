package com.example.fridgerecipeapp.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateUtils {

    const val DAY_MILLIS = 24L * 60 * 60 * 1000

    fun startOfDay(timeMillis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timeMillis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun todayStart(): Long = startOfDay(System.currentTimeMillis())

    /** 距离过期还有多少天：0 表示今天到期，负数表示已过期 */
    fun daysLeft(expireTime: Long, now: Long = System.currentTimeMillis()): Int =
        ((startOfDay(expireTime) - startOfDay(now)) / DAY_MILLIS).toInt()

    fun format(timeMillis: Long, pattern: String = "yyyy-MM-dd"): String =
        SimpleDateFormat(pattern, Locale.CHINA).format(Date(timeMillis))

    fun formatShort(timeMillis: Long): String =
        SimpleDateFormat("MM-dd", Locale.CHINA).format(Date(timeMillis))

    /** 入库日期 + 保质期天数 → 过期日期（按当天结束时刻算） */
    fun expireFromShelves(inTime: Long, shelfDays: Int): Long =
        startOfDay(inTime) + shelfDays * DAY_MILLIS

    fun shelfDaysBetween(inTime: Long, expireTime: Long): Int =
        ((startOfDay(expireTime) - startOfDay(inTime)) / DAY_MILLIS).toInt().coerceAtLeast(0)
}
