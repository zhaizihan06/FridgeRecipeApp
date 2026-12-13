package com.example.fridgerecipeapp.util

import com.example.fridgerecipeapp.entity.FridgeFood

/** 过期状态标记：过期 / 临期（3 天内）/ 新鲜 */
enum class ExpiryStatus(val label: String) {
    EXPIRED("已过期"),
    URGENT("临期"),
    FRESH("新鲜")
}

fun FridgeFood.daysLeft(): Int = DateUtils.daysLeft(expireTime)

fun FridgeFood.expiryStatus(urgentDays: Int = URGENT_DAYS): ExpiryStatus {
    val days = daysLeft()
    return when {
        days < 0 -> ExpiryStatus.EXPIRED
        days <= urgentDays -> ExpiryStatus.URGENT
        else -> ExpiryStatus.FRESH
    }
}

fun FridgeFood.expiryLabel(): String {
    val days = daysLeft()
    return when {
        days < 0 -> "已过期 ${-days} 天"
        days == 0 -> "今天到期"
        days == 1 -> "明天到期"
        else -> "还剩 $days 天"
    }
}

const val URGENT_DAYS = 3
