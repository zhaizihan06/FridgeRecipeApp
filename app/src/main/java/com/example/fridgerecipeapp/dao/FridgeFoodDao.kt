package com.example.fridgerecipeapp.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.fridgerecipeapp.entity.FridgeFood
import kotlinx.coroutines.flow.Flow

@Dao
interface FridgeFoodDao {
    @Insert
    suspend fun insertFood(food: FridgeFood)

    @Update
    suspend fun updateFood(food: FridgeFood)

    @Delete
    suspend fun deleteFood(food: FridgeFood)

    @Query("SELECT * FROM fridge_food ORDER BY inTime DESC")
    fun getAllFood(): Flow<List<FridgeFood>>

    @Query("SELECT * FROM fridge_food WHERE id = :foodId")
    suspend fun getFoodById(foodId: Long): FridgeFood?
}

