package com.example.fridgerecipeapp.repository

import com.example.fridgerecipeapp.dao.FoodUsedRecordDao
import com.example.fridgerecipeapp.dao.FridgeFoodDao
import com.example.fridgerecipeapp.entity.FoodUsedRecord
import com.example.fridgerecipeapp.entity.FridgeFood
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

class FridgeRepository(
    private val fridgeFoodDao: FridgeFoodDao,
    private val recordDao: FoodUsedRecordDao
) {

    val foods: Flow<List<FridgeFood>> = fridgeFoodDao.observeAll()

    fun search(keyword: String): Flow<List<FridgeFood>> =
        if (keyword.isBlank()) foods.flatMapLatest { flowOf(it) } else fridgeFoodDao.search(keyword)

    suspend fun insert(food: FridgeFood): Long = fridgeFoodDao.insert(food)

    suspend fun update(food: FridgeFood) = fridgeFoodDao.update(food)

    suspend fun delete(food: FridgeFood) = fridgeFoodDao.delete(food)

    suspend fun deleteAll() = fridgeFoodDao.deleteAll()

    suspend fun getAllOnce(): List<FridgeFood> = fridgeFoodDao.getAllOnce()

    suspend fun getExpiringBefore(deadline: Long): List<FridgeFood> =
        fridgeFoodDao.getExpiringBefore(deadline)

    /** 使用/吃掉一部分：库存减少，减到 0 就移除并写入消耗记录 */
    suspend fun consume(food: FridgeFood, amount: Double) {
        val remain = (food.stockNum - amount).coerceAtLeast(0.0)
        if (remain <= 0.0) {
            fridgeFoodDao.delete(food)
        } else {
            fridgeFoodDao.updateStock(food.id, remain)
        }
        recordDao.addRecord(
            FoodUsedRecord(
                foodId = food.id,
                foodName = food.foodName,
                useNum = amount,
                remark = if (remain <= 0.0) "已用完" else "剩余 ${"%.1f".format(remain)}"
            )
        )
    }

    fun records(): Flow<List<FoodUsedRecord>> = recordDao.getAllRecord()
}
