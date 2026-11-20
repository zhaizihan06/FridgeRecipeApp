package com.example.fridgerecipeapp.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 菜谱。ingredients 为规范化后的食材名（用于和库存做匹配），
 * amounts 为带用量的展示文案，steps 为步骤列表。
 */
@Entity(tableName = "recipe")
data class Recipe(
    @PrimaryKey val id: Long,
    val name: String,
    val category: String = "家常菜",
    val ingredients: List<String> = emptyList(),
    val amounts: String = "",
    val steps: List<String> = emptyList(),
    val minutes: Int = 20,
    val difficulty: String = "简单",
    val fromAi: Boolean = false,
    val aiReason: String = ""
) {
    /** 有几种主料 */
    val ingredientCount: Int get() = ingredients.size
}
