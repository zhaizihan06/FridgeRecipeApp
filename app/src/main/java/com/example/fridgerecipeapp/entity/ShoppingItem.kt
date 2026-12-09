package com.example.fridgerecipeapp.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 买菜清单条目。
 * done = true 表示已经买到，可以从清单一键放入冰箱。
 */
@Entity(tableName = "shopping_item")
data class ShoppingItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val done: Boolean = false,
    val source: String = "手动添加",
    val addedTime: Long = System.currentTimeMillis()
)
