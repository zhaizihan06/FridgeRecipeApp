import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.dao.FridgeFoodDao
import com.example.dao.FoodUsedRecordDao
import com.example.entity.FridgeFood
import com.example.entity.FoodUsedRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow

class FridgeViewModel(
    private val fridgeFoodDao: FridgeFoodDao,
    private val recordDao: FoodUsedRecordDao
) : ViewModel() {

    // 拿到所有食材（自动更新）
    val allFoodList: Flow<List<FridgeFood>> = fridgeFoodDao.getAllFood()

    // 拿到所有使用记录
    val allRecordList: Flow<List<FoodUsedRecord>> = recordDao.getAllRecord()

    // 添加食材
    fun addFood(food: FridgeFood) {
        viewModelScope.launch(Dispatchers.IO) {
            fridgeFoodDao.insertFood(food)
        }
    }

    // 修改食材
    fun updateFood(food: FridgeFood) {
        viewModelScope.launch(Dispatchers.IO) {
            fridgeFoodDao.updateFood(food)
        }
    }

    // 删除食材
    fun deleteFood(food: FridgeFood) {
        viewModelScope.launch(Dispatchers.IO) {
            fridgeFoodDao.deleteFood(food)
        }
    }

    // 添加使用记录
    fun addRecord(record: FoodUsedRecord) {
        viewModelScope.launch(Dispatchers.IO) {
            recordDao.insertRecord(record)
        }
    }
}
