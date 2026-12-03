package com.example.fridgerecipeapp.util

import com.example.fridgerecipeapp.entity.FoodUsedRecord
import java.util.Calendar

/** 消耗统计：今日消耗次数、本周消耗次数、最常消耗的食材 */
data class UsageStats(
    val todayCount: Int = 0,
    val weekCount: Int = 0,
    val topFood: String? = null,
    val topFoodCount: Int = 0
)

fun List<FoodUsedRecord>.usageStats(now: Long = System.currentTimeMillis()): UsageStats {
    val todayStart = DateUtils.todayStart()
    val weekStart = weekStart(now)
    val top = groupBy { it.foodName }
        .maxByOrNull { it.value.size }
    return UsageStats(
        todayCount = count { it.useTime >= todayStart },
        weekCount = count { it.useTime >= weekStart },
        topFood = top?.key,
        topFoodCount = top?.value?.size ?: 0
    )
}

/** 本周一 00:00 的时间戳 */
private fun weekStart(now: Long): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
    val offset = if (dayOfWeek == Calendar.SUNDAY) 6 else dayOfWeek - Calendar.MONDAY
    cal.add(Calendar.DAY_OF_MONTH, -offset)
    return cal.timeInMillis
}
