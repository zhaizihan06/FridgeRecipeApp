package com.example.fridgerecipeapp.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "food_used_record")
data class FoodUsedRecord(
    @PrimaryKey(autoGenerate = true) val recordId: Long = 0,
    val foodName: String,
    val useNum: Int,
    val useTime: Long,
    val remark: String = ""
)

