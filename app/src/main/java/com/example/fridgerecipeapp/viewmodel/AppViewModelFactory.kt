package com.example.fridgerecipeapp.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.fridgerecipeapp.database.AppDatabase
import com.example.fridgerecipeapp.repository.FridgeRepository
import com.example.fridgerecipeapp.repository.RecipeRepository

class AppViewModelFactory(private val application: Application) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val db = AppDatabase.getInstance(application)
        val fridgeRepository = FridgeRepository(
            db.fridgeFoodDao(),
            db.foodUsedRecordDao(),
            db.shoppingDao()
        )
        val recipeRepository =
            RecipeRepository(db.recipeDao(), db.favoriteRecipeDao(), application)

        @Suppress("UNCHECKED_CAST")
        return when {
            modelClass.isAssignableFrom(FridgeViewModel::class.java) ->
                FridgeViewModel(fridgeRepository) as T

            modelClass.isAssignableFrom(RecipeViewModel::class.java) ->
                RecipeViewModel(recipeRepository, fridgeRepository) as T

            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
