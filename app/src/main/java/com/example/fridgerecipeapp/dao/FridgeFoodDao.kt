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
    suspend fun insert(food: FridgeFood): Long

    @Update
    suspend fun update(food: FridgeFood)

    @Delete
    suspend fun delete(food: FridgeFood)

    @Query("SELECT * FROM fridge_food ORDER BY expireTime ASC")
    fun observeAll(): Flow<List<FridgeFood>>

    @Query("SELECT * FROM fridge_food WHERE foodName LIKE '%' || :keyword || '%' ORDER BY expireTime ASC")
    fun search(keyword: String): Flow<List<FridgeFood>>

    @Query("SELECT * FROM fridge_food ORDER BY expireTime ASC")
    suspend fun getAllOnce(): List<FridgeFood>

    @Query("SELECT * FROM fridge_food WHERE expireTime <= :deadline ORDER BY expireTime ASC")
    suspend fun getExpiringBefore(deadline: Long): List<FridgeFood>

    @Query("UPDATE fridge_food SET stockNum = :stock WHERE id = :id")
    suspend fun updateStock(id: Long, stock: Double)

    @Query("SELECT COUNT(*) FROM fridge_food")
    suspend fun count(): Int

    @Query("DELETE FROM fridge_food")
    suspend fun deleteAll()
}
