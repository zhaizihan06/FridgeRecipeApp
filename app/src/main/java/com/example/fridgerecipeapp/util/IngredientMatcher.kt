package com.example.fridgerecipeapp.util

import com.example.fridgerecipeapp.entity.FridgeFood

/**
 * 本地智能推荐的核心：把菜谱主料和冰箱库存做匹配。
 * 支持常见同义词（西红柿/番茄、土豆/马铃薯…），常备调料默认视为可用。
 */
object IngredientMatcher {

    private val pantry = setOf(
        "盐", "食盐", "油", "食用油", "糖", "白糖", "生抽", "老抽", "酱油", "醋", "料酒",
        "淀粉", "水", "蒜", "大蒜", "蒜末", "姜", "生姜", "姜片", "葱", "小葱", "大葱",
        "香菜", "胡椒", "花椒", "豆瓣酱", "蚝油", "鸡精", "味精", "香油", "辣椒油"
    )

    private val synonymGroups = listOf(
        setOf("番茄", "西红柿"),
        setOf("土豆", "马铃薯", "洋芋"),
        setOf("鸡蛋", "蛋", "土鸡蛋", "鸡蛋液"),
        setOf("青椒", "尖椒", "柿子椒"),
        setOf("包菜", "卷心菜", "圆白菜", "甘蓝"),
        setOf("黄瓜", "青瓜"),
        setOf("西葫芦", "角瓜"),
        setOf("花菜", "菜花", "花椰菜"),
        setOf("西兰花", "青花菜"),
        setOf("四季豆", "豆角", "芸豆"),
        setOf("木耳", "黑木耳"),
        setOf("香菇", "冬菇")
    )

    fun isPantry(ingredient: String): Boolean = pantry.contains(ingredient.trim())

    fun matchIngredient(ingredient: String, foodName: String): Boolean {
        val a = ingredient.trim()
        val b = foodName.trim()
        if (a.isEmpty() || b.isEmpty()) return false
        if (a.contains(b) || b.contains(a)) return true
        val group = synonymGroups.firstOrNull { g -> g.any { it == a } } ?: return false
        return group.any { b.contains(it) }
    }

    data class CheckResult(
        val available: List<String>,
        val missing: List<String>
    )

    fun check(ingredients: List<String>, foods: List<FridgeFood>): CheckResult {
        val names = foods.map { it.foodName }
        val available = mutableListOf<String>()
        val missing = mutableListOf<String>()
        ingredients.forEach { ingredient ->
            when {
                isPantry(ingredient) -> available.add(ingredient)
                names.any { matchIngredient(ingredient, it) } -> available.add(ingredient)
                else -> missing.add(ingredient)
            }
        }
        return CheckResult(available, missing)
    }
}
