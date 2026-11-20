package com.example.fridgerecipeapp.repository

import android.content.Context
import com.example.fridgerecipeapp.dao.FavoriteRecipeDao
import com.example.fridgerecipeapp.dao.RecipeDao
import com.example.fridgerecipeapp.entity.FavoriteRecipe
import com.example.fridgerecipeapp.entity.FridgeFood
import com.example.fridgerecipeapp.entity.Recipe
import com.example.fridgerecipeapp.util.IngredientMatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray

/** 一条菜谱的匹配结果（本地推荐 / AI 推荐都复用这个结构展示） */
data class RecipeMatch(
    val recipe: Recipe,
    val matched: List<String>,
    val missing: List<String>,
    val isFavorite: Boolean = false
) {
    val score: Int
        get() = if (recipe.ingredients.isEmpty()) 100
        else (matched.size * 100) / recipe.ingredients.size

    val canCook: Boolean get() = missing.isEmpty()
}

class RecipeRepository(
    private val recipeDao: RecipeDao,
    private val favoriteDao: FavoriteRecipeDao,
    private val context: Context
) {

    val recipes: Flow<List<Recipe>> = recipeDao.observeAll()
    val favorites: Flow<List<FavoriteRecipe>> = favoriteDao.observeAll()

    /** 首次启动时把内置菜谱导入 Room */
    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (recipeDao.count() > 0) return@withContext
        val list = RecipeSeeder.load(context)
        if (list.isNotEmpty()) recipeDao.insertAll(list)
    }

    fun localMatches(recipes: List<Recipe>, foods: List<FridgeFood>): List<RecipeMatch> =
        recipes.map { recipe ->
            val check = IngredientMatcher.check(recipe.ingredients, foods)
            RecipeMatch(recipe, check.available, check.missing)
        }.sortedWith(
            compareByDescending<RecipeMatch> { it.canCook }
                .thenByDescending { it.score }
                .thenBy { it.recipe.minutes }
        )

    /** AI 推荐结果写入 Room（先清掉上一批 AI 菜谱），这样也能被收藏、被复用 */
    suspend fun replaceAiRecipes(aiRecipes: List<Recipe>) = withContext(Dispatchers.IO) {
        recipeDao.deleteAiRecipes()
        if (aiRecipes.isNotEmpty()) {
            recipeDao.insertAll(aiRecipes.mapIndexed { index, recipe ->
                recipe.copy(id = AI_ID_BASE + index)
            })
        }
    }

    suspend fun toggleFavorite(recipe: Recipe): Boolean {
        return if (favoriteDao.countById(recipe.id) > 0) {
            favoriteDao.delete(recipe.id)
            false
        } else {
            favoriteDao.insert(FavoriteRecipe(recipe.id, recipe.name))
            true
        }
    }

    suspend fun isFavorite(recipeId: Long): Boolean = favoriteDao.countById(recipeId) > 0

    suspend fun findById(id: Long): Recipe? = recipeDao.findById(id)

    private companion object {
        const val AI_ID_BASE = 20_000L
    }
}

/** 内置菜谱 JSON 读取器（assets/recipes.json） */
object RecipeSeeder {

    fun load(context: Context): List<Recipe> {
        val json = runCatching {
            context.assets.open("recipes.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull() ?: return emptyList()

        val array = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        val result = mutableListOf<Recipe>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val name = item.optString("name").trim()
            if (name.isBlank()) continue
            result.add(
                Recipe(
                    id = (i + 1).toLong(),
                    name = name,
                    category = item.optString("category", "家常菜"),
                    ingredients = item.optJSONArray("ingredients").toList(),
                    amounts = item.optString("amounts"),
                    steps = item.optJSONArray("steps").toList(),
                    minutes = item.optInt("minutes", 20),
                    difficulty = item.optString("difficulty", "简单")
                )
            )
        }
        return result
    }

    private fun JSONArray?.toList(): List<String> {
        if (this == null) return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until length()) {
            val value = optString(i).trim()
            if (value.isNotBlank()) list.add(value)
        }
        return list
    }
}
