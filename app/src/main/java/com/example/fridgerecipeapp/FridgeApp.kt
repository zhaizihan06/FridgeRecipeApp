package com.example.fridgerecipeapp

import android.app.Application
import com.example.fridgerecipeapp.database.AppDatabase
import com.example.fridgerecipeapp.repository.FridgeRepository
import com.example.fridgerecipeapp.util.DateUtils
import com.example.fridgerecipeapp.util.Prefs
import com.example.fridgerecipeapp.util.UrgentDays
import com.example.module_reminder.ExpiringFood
import com.example.module_reminder.ReminderDataSource
import com.example.module_reminder.ReminderRegistry
import com.example.module_reminder.ReminderScheduler

class FridgeApp : Application() {

    override fun onCreate() {
        super.onCreate()

        val db = AppDatabase.getInstance(this)
        val repository = FridgeRepository(
            db.fridgeFoodDao(),
            db.foodUsedRecordDao(),
            db.shoppingDao()
        )

        // 把数据源注册给「通知提醒中心」模块，模块本身不依赖 app，避免循环依赖
        ReminderRegistry.dataSource = object : ReminderDataSource {
            override suspend fun getExpiringFoods(withinDays: Int): List<ExpiringFood> {
                val deadline = DateUtils.todayStart() + withinDays.toLong() * DateUtils.DAY_MILLIS
                return repository.getExpiringBefore(deadline).map {
                    ExpiringFood(
                        name = it.foodName,
                        expireTimeMillis = it.expireTime,
                        daysLeft = DateUtils.daysLeft(it.expireTime)
                    )
                }
            }
        }

        UrgentDays.init(Prefs.urgentDays(this))
        ReminderRegistry.warnDays = Prefs.urgentDays(this)

        if (Prefs.reminderEnabled(this)) {
            ReminderScheduler.scheduleDaily(this, Prefs.reminderHour(this))
        }
    }
}
