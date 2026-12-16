package com.example.fridgerecipeapp.repository

import com.example.fridgerecipeapp.dao.FoodUsedRecordDao
import com.example.fridgerecipeapp.dao.FridgeFoodDao
import com.example.fridgerecipeapp.dao.ShoppingDao
import com.example.fridgerecipeapp.entity.FoodUsedRecord
import com.example.fridgerecipeapp.entity.FridgeFood
import com.example.fridgerecipeapp.entity.ShoppingItem
import com.example.fridgerecipeapp.util.DateUtils
import com.example.fridgerecipeapp.util.ShelfLife
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

class FridgeRepository(
    private val fridgeFoodDao: FridgeFoodDao,
    private val recordDao: FoodUsedRecordDao,
    private val shoppingDao: ShoppingDao
) {

    val foods: Flow<List<FridgeFood>> = fridgeFoodDao.observeAll()

    fun search(keyword: String): Flow<List<FridgeFood>> =
        if (keyword.isBlank()) foods.flatMapLatest { flowOf(it) } else fridgeFoodDao.search(keyword)

    suspend fun insert(food: FridgeFood): Long = fridgeFoodDao.insert(food)

    suspend fun update(food: FridgeFood) = fridgeFoodDao.update(food)

    suspend fun delete(food: FridgeFood) = fridgeFoodDao.delete(food)

    suspend fun deleteAll() = fridgeFoodDao.deleteAll()

    /** 一键清理已过期食材，返回清理条数 */
    suspend fun deleteExpired(): Int = fridgeFoodDao.deleteExpired(DateUtils.todayStart())

    suspend fun getAllOnce(): List<FridgeFood> = fridgeFoodDao.getAllOnce()

    /** 入库前查重：冰箱里是否已有同名食材（返回最早到期那条） */
    suspend fun findDuplicate(name: String): FridgeFood? =
        fridgeFoodDao.findByName(name.trim())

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

    // ---------------- 买菜清单 ----------------

    val shoppingItems: Flow<List<ShoppingItem>> = shoppingDao.observeAll()

    /** 批量加入清单，自动跳过已在清单里的同名食材，返回真正新增的条数 */
    suspend fun addShopping(names: List<String>, source: String = "手动添加"): Int {
        var added = 0
        names.map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .forEach { name ->
                if (shoppingDao.findByName(name) == null) {
                    shoppingDao.insert(ShoppingItem(name = name, source = source))
                    added++
                }
            }
        return added
    }

    suspend fun toggleShopping(item: ShoppingItem) =
        shoppingDao.update(item.copy(done = !item.done))

    suspend fun deleteShopping(item: ShoppingItem) = shoppingDao.delete(item)

    suspend fun clearBought() = shoppingDao.deleteDone()

    /**
     * 把已勾选（已买到）的食材放进冰箱：按名称自动推断分类和保质期天数，然后从清单移除。
     * 返回入库条数。
     */
    suspend fun moveBoughtToFridge(): Int {
        val bought = shoppingDao.getAllOnce().filter { it.done }
        if (bought.isEmpty()) return 0
        val inTime = DateUtils.todayStart()
        bought.forEach { item ->
            val days = ShelfLife.defaultDays(item.name)
            fridgeFoodDao.insert(
                FridgeFood(
                    foodName = item.name,
                    category = ShelfLife.guessCategory(item.name),
                    stockNum = 1.0,
                    unit = "份",
                    inTime = inTime,
                    expireTime = DateUtils.expireFromShelves(inTime, days),
                    remark = "买菜清单购入"
                )
            )
            shoppingDao.delete(item)
        }
        return bought.size
    }
}
