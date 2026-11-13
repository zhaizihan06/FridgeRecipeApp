package com.example.fridgerecipeapp.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "fridge_food")
data class FridgeFood(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val foodName: String,        //食材名
    val stockNum: Int,           //数量
    val inTime: Long,            //入库时间 毫秒
    val shelfDay: Int,           //保质期天数
    val remark: String = ""
)

