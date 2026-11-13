package com.example.fridgerecipeapp.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.fridgerecipeapp.dao.FridgeFoodDao
import com.example.fridgerecipeapp.dao.FoodUsedRecordDao
import com.example.fridgerecipeapp.entity.FridgeFood
import com.example.fridgerecipeapp.entity.FoodUsedRecord

@Database(
    entities = [FridgeFood::class, FoodUsedRecord::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun fridgeFoodDao(): FridgeFoodDao
    abstract fun recordDao(): FoodUsedRecordDao

    companion object {
        // 单例，后面ViewModel/Repository用
        @Volatile
        private var INSTANCE: AppDatabase? = null
    }
}

