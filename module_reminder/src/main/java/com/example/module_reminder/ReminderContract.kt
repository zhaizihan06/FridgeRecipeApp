package com.example.module_reminder

/**
 * 提醒中心对外暴露的唯一数据契约。
 * 宿主 app 只需要把自己的数据源注册进来，本模块不反向依赖 app，避免循环依赖。
 */
data class ExpiringFood(
    val name: String,
    val expireTimeMillis: Long,
    val daysLeft: Int
)

interface ReminderDataSource {
    suspend fun getExpiringFoods(withinDays: Int): List<ExpiringFood>
}

object ReminderRegistry {
    @Volatile
    var dataSource: ReminderDataSource? = null

    fun clear() {
        dataSource = null
    }
}
