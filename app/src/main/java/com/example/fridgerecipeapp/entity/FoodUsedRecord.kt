package com.example.fridgerecipeapp.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 食材使用记录：做菜/用完时写入，便于统计消耗 */
@Entity(tableName = "food_used_record")
data class FoodUsedRecord(
    @PrimaryKey(autoGenerate = true) val recordId: Long = 0,
    val foodId: Long = 0,
    val foodName: String,
    val useNum: Double = 1.0,
    val useTime: Long = System.currentTimeMillis(),
    val remark: String = ""
)
