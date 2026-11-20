package com.example.fridgerecipeapp.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.fridgerecipeapp.ai.DeepSeekClient
import com.example.fridgerecipeapp.entity.Recipe
import com.example.fridgerecipeapp.repository.FridgeRepository
import com.example.fridgerecipeapp.repository.RecipeMatch
import com.example.fridgerecipeapp.repository.RecipeRepository
import com.example.fridgerecipeapp.util.IngredientMatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AiState {
    data object Idle : AiState
    data object Loading : AiState
    data class Success(val count: Int) : AiState
    data class Error(val message: String) : AiState
}

class RecipeViewModel(
    private val recipeRepository: RecipeRepository,
    private val fridgeRepository: FridgeRepository
) : ViewModel() {

    private val onlyCookable = MutableStateFlow(false)

    val matches: StateFlow<List<RecipeMatch>> =
        combine(
            fridgeRepository.foods,
            recipeRepository.recipes,
            recipeRepository.favorites,
            onlyCookable
        ) { foods, recipes, favorites, cookableOnly ->
            val favoriteIds = favorites.map { it.recipeId }.toSet()
            recipeRepository.localMatches(recipes, foods)
                .map { it.copy(isFavorite = favoriteIds.contains(it.recipe.id)) }
                .filter { !cookableOnly || it.canCook }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteRecipes: StateFlow<List<Recipe>> =
        combine(recipeRepository.recipes, recipeRepository.favorites) { recipes, favorites ->
            val map = recipes.associateBy { it.id }
            favorites.mapNotNull { map[it.recipeId] }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteMatches: StateFlow<List<RecipeMatch>> =
        combine(
            fridgeRepository.foods,
            recipeRepository.recipes,
            recipeRepository.favorites
        ) { foods, recipes, favorites ->
            val map = recipes.associateBy { it.id }
            favorites.mapNotNull { favorite ->
                val recipe = map[favorite.recipeId] ?: return@mapNotNull null
                val check = IngredientMatcher.check(recipe.ingredients, foods)
                RecipeMatch(recipe, check.available, check.missing, isFavorite = true)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recipes: StateFlow<List<Recipe>> = recipeRepository.recipes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _aiState = MutableStateFlow<AiState>(AiState.Idle)
    val aiState: StateFlow<AiState> = _aiState.asStateFlow()

    init {
        viewModelScope.launch { recipeRepository.ensureSeeded() }
    }

    fun setOnlyCookable(value: Boolean) {
        onlyCookable.value = value
    }

    fun toggleFavorite(recipe: Recipe) {
        viewModelScope.launch { recipeRepository.toggleFavorite(recipe) }
    }

    fun requestAiRecommendation(apiKey: String, preference: String) {
        if (_aiState.value is AiState.Loading) return
        viewModelScope.launch {
            _aiState.value = AiState.Loading
            _aiState.value = try {
                val foods = fridgeRepository.getAllOnce().map { it.foodName }
                val aiRecipes = DeepSeekClient().recommendRecipes(apiKey, foods, preference)
                recipeRepository.replaceAiRecipes(aiRecipes)
                AiState.Success(aiRecipes.size)
            } catch (e: Exception) {
                AiState.Error(e.message ?: "AI 推荐失败，请稍后重试")
            }
        }
    }

    fun resetAiState() {
        _aiState.value = AiState.Idle
    }
}
