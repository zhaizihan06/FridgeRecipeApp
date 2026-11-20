package com.example.fridgerecipeapp.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.fridgerecipeapp.entity.FoodUsedRecord
import kotlinx.coroutines.flow.Flow

@Dao
interface FoodUsedRecordDao {

    @Insert
    suspend fun addRecord(record: FoodUsedRecord)

    @Query("SELECT * FROM food_used_record ORDER BY useTime DESC")
    fun getAllRecord(): Flow<List<FoodUsedRecord>>

    @Query("SELECT COUNT(*) FROM food_used_record")
    suspend fun count(): Int
}
