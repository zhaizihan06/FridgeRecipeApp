package com.example.fridgerecipeapp.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.fridgerecipeapp.entity.FavoriteRecipe
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteRecipeDao {

    @Query("SELECT * FROM favorite_recipe ORDER BY savedAt DESC")
    fun observeAll(): Flow<List<FavoriteRecipe>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(favorite: FavoriteRecipe)

    @Query("DELETE FROM favorite_recipe WHERE recipeId = :recipeId")
    suspend fun delete(recipeId: Long)

    @Query("SELECT COUNT(*) FROM favorite_recipe WHERE recipeId = :recipeId")
    suspend fun countById(recipeId: Long): Int
}
