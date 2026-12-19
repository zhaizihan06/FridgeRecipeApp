package com.example.fridgerecipeapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.fridgerecipeapp.entity.FoodUsedRecord
import com.example.fridgerecipeapp.entity.FridgeFood
import com.example.fridgerecipeapp.entity.ShoppingItem
import com.example.fridgerecipeapp.repository.FridgeRepository
import com.example.fridgerecipeapp.util.ExpiryStatus
import com.example.fridgerecipeapp.util.UrgentDays
import com.example.fridgerecipeapp.util.expiryStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class FoodFilter(val label: String) {
    ALL("全部"),
    URGENT("临期"),
    EXPIRED("已过期"),
    FRESH("新鲜")
}

enum class FoodSort(val label: String) {
    EXPIRY("到期优先"),
    ADDED("最近入库"),
    NAME("名称排序")
}

data class FridgeSummary(
    val total: Int = 0,
    val urgent: Int = 0,
    val expired: Int = 0,
    val fresh: Int = 0
)

class FridgeViewModel(private val repository: FridgeRepository) : ViewModel() {

    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(FoodFilter.ALL)
    private val sort = MutableStateFlow(FoodSort.EXPIRY)
    val currentSort: StateFlow<FoodSort> = sort

    /** 临期判定天数（在「我的」页可调，全局共享，默认 3 天） */
    private val urgentDaysFlow: StateFlow<Int> = UrgentDays.days
    val urgentDays: StateFlow<Int> = urgentDaysFlow

    val foods: StateFlow<List<FridgeFood>> =
        combine(repository.foods, query, filter, urgentDaysFlow, sort) { list, keyword, currentFilter, days, currentSort ->
            val searched = if (keyword.isBlank()) list else list.filter {
                it.foodName.contains(keyword, true) || it.category.contains(keyword, true)
            }
            val filtered = when (currentFilter) {
                FoodFilter.ALL -> searched
                FoodFilter.URGENT -> searched.filter { it.expiryStatus(days) == ExpiryStatus.URGENT }
                FoodFilter.EXPIRED -> searched.filter { it.expiryStatus(days) == ExpiryStatus.EXPIRED }
                FoodFilter.FRESH -> searched.filter { it.expiryStatus(days) == ExpiryStatus.FRESH }
            }
            when (currentSort) {
                FoodSort.EXPIRY -> filtered.sortedBy { it.expireTime }
                FoodSort.ADDED -> filtered.sortedByDescending { it.addedTime }
                FoodSort.NAME -> filtered.sortedBy { it.foodName.lowercase() }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 全部库存（不受搜索/筛选影响），供菜谱匹配使用 */
    val allFoods: StateFlow<List<FridgeFood>> = repository.foods
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val summary: StateFlow<FridgeSummary> =
        combine(repository.foods, urgentDaysFlow) { list, days ->
            FridgeSummary(
                total = list.size,
                urgent = list.count { it.expiryStatus(days) == ExpiryStatus.URGENT },
                expired = list.count { it.expiryStatus(days) == ExpiryStatus.EXPIRED },
                fresh = list.count { it.expiryStatus(days) == ExpiryStatus.FRESH }
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FridgeSummary())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    /** 买菜清单（未买在前） */
    val shoppingItems: StateFlow<List<ShoppingItem>> = repository.shoppingItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun consumeMessage() {
        _message.value = null
    }

    fun setQuery(value: String) {
        query.value = value
    }

    fun setFilter(value: FoodFilter) {
        filter.value = value
    }

    fun cycleSort(): FoodSort {
        val next = when (sort.value) {
            FoodSort.EXPIRY -> FoodSort.ADDED
            FoodSort.ADDED -> FoodSort.NAME
            FoodSort.NAME -> FoodSort.EXPIRY
        }
        sort.value = next
        return next
    }

    fun save(food: FridgeFood, isEdit: Boolean) {
        viewModelScope.launch {
            if (isEdit) {
                repository.update(food)
                _message.value = "已更新「${food.foodName}」"
            } else {
                repository.insert(food)
                _message.value = "已添加「${food.foodName}」"
            }
        }
    }

    /** 新增前查重：冰箱里已有同名食材则返回它（最早到期那条） */
    suspend fun findDuplicate(name: String): FridgeFood? = repository.findDuplicate(name)

    /**
     * 把新买的同名食材并进已有那条：数量相加，到期日取较早的一个，
     * 分类/单位以这次填写的为准。
     */
    fun mergeInto(existing: FridgeFood, adding: FridgeFood) {
        viewModelScope.launch {
            val merged = existing.copy(
                category = adding.category,
                unit = adding.unit,
                stockNum = existing.stockNum + adding.stockNum,
                expireTime = minOf(existing.expireTime, adding.expireTime)
            )
            repository.update(merged)
            _message.value = "已合并：${merged.foodName} 共 ${
                "%.1f".format(merged.stockNum).trimEnd('0').trimEnd('.')
            } ${merged.unit}"
        }
    }

    fun delete(food: FridgeFood) {
        viewModelScope.launch {
            repository.delete(food)
        }
    }

    /** 撤销删除：把原记录原样（含入库/到期时间）写回冰箱 */
    fun restore(food: FridgeFood) {
        viewModelScope.launch {
            repository.insert(food)
            _message.value = "已恢复「${food.foodName}」"
        }
    }

    fun consume(food: FridgeFood, amount: Double) {
        viewModelScope.launch {
            repository.consume(food, amount)
            _message.value = "「${food.foodName}」已记录使用"
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            repository.deleteAll()
            _message.value = "冰箱已清空"
        }
    }

    /** 一键清理已过期食材 */
    fun clearExpired() {
        viewModelScope.launch {
            val removed = repository.deleteExpired()
            _message.value =
                if (removed > 0) "已清理 $removed 项过期食材" else "没有需要清理的过期食材"
        }
    }

    /** 读取一次全部消耗记录（按使用时间倒序），供「使用记录」弹窗展示 */
    suspend fun loadRecords(): List<FoodUsedRecord> = repository.records().first()

    // ---------------- 买菜清单 ----------------

    fun addToShopping(names: List<String>, source: String = "手动添加") {
        if (names.isEmpty()) return
        viewModelScope.launch {
            val added = repository.addShopping(names, source)
            _message.value = if (added > 0) {
                "已加入 $added 项到买菜清单"
            } else {
                "这些食材已经在清单里了"
            }
        }
    }

    fun toggleShopping(item: ShoppingItem) {
        viewModelScope.launch { repository.toggleShopping(item) }
    }

    fun deleteShopping(item: ShoppingItem) {
        viewModelScope.launch {
            repository.deleteShopping(item)
            _message.value = "已从清单移除「${item.name}」"
        }
    }

    fun clearBought() {
        viewModelScope.launch {
            repository.clearBought()
            _message.value = "已清除已买的条目"
        }
    }

    /** 已勾选的食材一键入库，自动带出分类和保质期 */
    fun moveBoughtToFridge() {
        viewModelScope.launch {
            val count = repository.moveBoughtToFridge()
            _message.value =
                if (count > 0) "已把 $count 项买到的东西放进冰箱" else "先勾选已经买到的食材吧"
        }
    }
}
