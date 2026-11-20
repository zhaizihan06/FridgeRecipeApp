package com.example.fridgerecipeapp.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.fridgerecipeapp.dao.FavoriteRecipeDao
import com.example.fridgerecipeapp.dao.FoodUsedRecordDao
import com.example.fridgerecipeapp.dao.FridgeFoodDao
import com.example.fridgerecipeapp.dao.RecipeDao
import com.example.fridgerecipeapp.entity.FavoriteRecipe
import com.example.fridgerecipeapp.entity.FoodUsedRecord
import com.example.fridgerecipeapp.entity.FridgeFood
import com.example.fridgerecipeapp.entity.Recipe

@Database(
    entities = [FridgeFood::class, Recipe::class, FavoriteRecipe::class, FoodUsedRecord::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun fridgeFoodDao(): FridgeFoodDao
    abstract fun recipeDao(): RecipeDao
    abstract fun favoriteRecipeDao(): FavoriteRecipeDao
    abstract fun foodUsedRecordDao(): FoodUsedRecordDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "fridge_recipe.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
