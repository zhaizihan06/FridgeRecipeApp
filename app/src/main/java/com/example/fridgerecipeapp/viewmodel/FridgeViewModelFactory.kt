import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.dao.FridgeFoodDao
import com.example.dao.FoodUsedRecordDao

class FridgeViewModelFactory(
    private val fridgeFoodDao: FridgeFoodDao,
    private val recordDao: FoodUsedRecordDao
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(FridgeViewModel::class.java)) {
            return FridgeViewModel(fridgeFoodDao, recordDao) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
