package com.example.module_reminder

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 每日巡检 Worker：从注册的数据源读取临期/过期食材，汇总成一条通知。
 */
class ExpiryReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val source = ReminderRegistry.dataSource ?: return@withContext Result.success()
        val warnDays = ReminderRegistry.warnDays.coerceIn(1, 7)

        val foods = runCatching { source.getExpiringFoods(warnDays) }.getOrElse { return@withContext Result.success() }
        if (foods.isEmpty()) {
            ReminderManager(applicationContext).cancel()
            return@withContext Result.success()
        }

        val expired = foods.filter { it.daysLeft < 0 }
        val warning = foods.filter { it.daysLeft in 0..warnDays }
        val names = foods.sortedBy { it.daysLeft }.take(3).joinToString("、") { it.name }
        val title = when {
            expired.isNotEmpty() -> "有 ${expired.size} 种食材已经过期"
            else -> "有 ${warning.size} 种食材即将过期"
        }
        val content = buildString {
            append("已过期 ${expired.size} 项，临期 ${warning.size} 项：")
            append(names)
            append("。打开应用查看详情并及时处理。")
        }

        if (NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()) {
            ReminderManager(applicationContext).showReminderNotification(title, content)
        }
        Result.success()
    }
}
