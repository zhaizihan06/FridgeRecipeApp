package com.example.fridgerecipeapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.fridgerecipeapp.entity.FoodUsedRecord
import com.example.fridgerecipeapp.entity.FridgeFood
import com.example.fridgerecipeapp.repository.FridgeRepository
import com.example.fridgerecipeapp.util.ExpiryStatus
import com.example.fridgerecipeapp.util.expiryStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class FoodFilter(val label: String) {
    ALL("全部"),
    URGENT("临期"),
    EXPIRED("已过期"),
    FRESH("新鲜")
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

    val foods: StateFlow<List<FridgeFood>> =
        combine(repository.foods, query, filter) { list, keyword, currentFilter ->
            val searched = if (keyword.isBlank()) list else list.filter {
                it.foodName.contains(keyword, true) || it.category.contains(keyword, true)
            }
            when (currentFilter) {
                FoodFilter.ALL -> searched
                FoodFilter.URGENT -> searched.filter { it.expiryStatus() == ExpiryStatus.URGENT }
                FoodFilter.EXPIRED -> searched.filter { it.expiryStatus() == ExpiryStatus.EXPIRED }
                FoodFilter.FRESH -> searched.filter { it.expiryStatus() == ExpiryStatus.FRESH }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val summary: StateFlow<FridgeSummary> = repository.foods
        .map { list ->
            FridgeSummary(
                total = list.size,
                urgent = list.count { it.expiryStatus() == ExpiryStatus.URGENT },
                expired = list.count { it.expiryStatus() == ExpiryStatus.EXPIRED },
                fresh = list.count { it.expiryStatus() == ExpiryStatus.FRESH }
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FridgeSummary())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    fun consumeMessage() {
        _message.value = null
    }

    fun setQuery(value: String) {
        query.value = value
    }

    fun setFilter(value: FoodFilter) {
        filter.value = value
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

    fun delete(food: FridgeFood) {
        viewModelScope.launch {
            repository.delete(food)
            _message.value = "已删除「${food.foodName}」"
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

    /** 读取一次全部消耗记录（按使用时间倒序），供「使用记录」弹窗展示 */
    suspend fun loadRecords(): List<FoodUsedRecord> = repository.records().first()
}
