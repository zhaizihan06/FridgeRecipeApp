package com.example.fridgerecipeapp.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 冰箱食材库存。
 * inTime：入库日期；expireTime：过期日期（由入库日期 + 保质期推算）。
 */
@Entity(tableName = "fridge_food")
data class FridgeFood(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val foodName: String,
    val category: String = "其他",
    val stockNum: Double = 1.0,
    val unit: String = "份",
    val inTime: Long = System.currentTimeMillis(),
    val expireTime: Long = System.currentTimeMillis(),
    val remark: String = "",
    val addedTime: Long = System.currentTimeMillis()
)
