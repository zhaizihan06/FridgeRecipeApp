package com.example.fridgerecipeapp.repository

import com.example.fridgerecipeapp.dao.FridgeFoodDao
import com.example.fridgerecipeapp.dao.FoodUsedRecordDao
import com.example.fridgerecipeapp.entity.FridgeFood
import com.example.fridgerecipeapp.entity.FoodUsedRecord
import kotlinx.coroutines.flow.Flow

class FoodRepository(
    private val fridgeFoodDao: FridgeFoodDao,
    private val recordDao: FoodUsedRecordDao
) {
    fun getAllFood(): Flow<List<FridgeFood>> = fridgeFoodDao.getAllFood()
    suspend fun insertFood(food: FridgeFood) = fridgeFoodDao.insertFood(food)
    suspend fun updateFood(food: FridgeFood) = fridgeFoodDao.updateFood(food)
    suspend fun deleteFood(food: FridgeFood) = fridgeFoodDao.deleteFood(food)
    suspend fun getFoodById(id: Long): FridgeFood? = fridgeFoodDao.getFoodById(id)

    fun getAllRecord(): Flow<List<FoodUsedRecord>> = recordDao.getAllRecord()
    suspend fun addRecord(record: FoodUsedRecord) = recordDao.addRecord(record)
}

