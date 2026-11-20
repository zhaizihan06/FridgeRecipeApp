package com.example.fridgerecipeapp.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.fridgerecipeapp.entity.Recipe
import kotlinx.coroutines.flow.Flow

@Dao
interface RecipeDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<Recipe>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: Recipe)

    @Query("SELECT COUNT(*) FROM recipe")
    suspend fun count(): Int

    @Query("SELECT * FROM recipe ORDER BY name ASC")
    fun observeAll(): Flow<List<Recipe>>

    @Query("SELECT * FROM recipe WHERE id = :id")
    suspend fun findById(id: Long): Recipe?

    @Query("DELETE FROM recipe WHERE fromAi = 1")
    suspend fun deleteAiRecipes()
}
