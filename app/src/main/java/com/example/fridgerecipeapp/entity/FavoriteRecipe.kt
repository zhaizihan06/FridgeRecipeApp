package com.example.fridgerecipeapp.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 菜谱收藏（特色功能 A） */
@Entity(tableName = "favorite_recipe")
data class FavoriteRecipe(
    @PrimaryKey val recipeId: Long,
    val recipeName: String,
    val savedAt: Long = System.currentTimeMillis()
)
