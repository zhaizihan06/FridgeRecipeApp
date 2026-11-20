package com.example.module_reminder

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * 提醒调度器：使用 WorkManager 每天固定时间巡检一次。
 */
object ReminderScheduler {

    private const val WORK_NAME = "expiry_reminder_daily"

    fun scheduleDaily(context: Context, hourOfDay: Int = 9) {
        val delay = delayToNext(hourOfDay)
        val request = PeriodicWorkRequestBuilder<ExpiryReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    /** 立即跑一次巡检，用于演示/测试通知（模拟器上可直接验证） */
    fun runOnceNow(context: Context) {
        val request = androidx.work.OneTimeWorkRequestBuilder<ExpiryReminderWorker>()
            .build()
        WorkManager.getInstance(context).enqueue(request)
    }

    private fun delayToNext(hourOfDay: Int): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hourOfDay)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (!target.after(now)) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }
        return target.timeInMillis - now.timeInMillis
    }
}
