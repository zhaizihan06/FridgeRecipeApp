package com.example.fridgerecipeapp.util

/**
 * 按食材名称推断分类和默认保质期天数，买菜清单入库时自动带出。
 */
object ShelfLife {

    private val dairy = listOf("牛奶", "酸奶", "奶酪", "黄油", "淡奶油", "炼乳")
    private val meat = listOf("猪", "牛", "羊", "鸡", "鸭", "肉", "排骨", "培根", "香肠", "火腿")
    private val seafood = listOf("鱼", "虾", "蟹", "贝", "鱿鱼", "蛤")
    private val staple = listOf("米", "面", "粉", "馒头", "年糕", "挂面")
    private val egg = listOf("蛋")
    private val fruit = listOf("苹果", "香蕉", "橙", "梨", "葡萄", "草莓", "西瓜", "桃", "柠檬", "芒果", "蓝莓")
    private val veg = listOf(
        "菜", "瓜", "椒", "茄", "豆", "葱", "蒜", "姜", "萝卜", "土豆", "番茄",
        "西红柿", "洋葱", "芹", "菇", "笋", "藕", "菠菜", "生菜"
    )
    private val frozen = listOf("速冻", "冻")

    fun guessCategory(name: String): String {
        val n = name.trim()
        return when {
            frozen.any { n.contains(it) } -> "冷冻"
            dairy.any { n.contains(it) } -> "乳制品"
            egg.any { n.contains(it) } -> "蛋类"
            seafood.any { n.contains(it) } -> "水产"
            meat.any { n.contains(it) } -> "肉类"
            fruit.any { n.contains(it) } -> "水果"
            veg.any { n.contains(it) } -> "蔬菜"
            staple.any { n.contains(it) } -> "主食"
            else -> "其他"
        }
    }

    fun defaultDays(name: String): Int {
        val n = name.trim()
        return when {
            frozen.any { n.contains(it) } -> 90
            staple.containsMatch(n) -> 180
            egg.any { n.contains(it) } -> 30
            dairy.any { n.contains(it) } -> 7
            seafood.any { n.contains(it) } -> 2
            meat.any { n.contains(it) } -> 3
            fruit.any { n.contains(it) } -> 7
            veg.any { n.contains(it) } -> 5
            else -> 7
        }
    }

    private fun List<String>.containsMatch(name: String) = any { name.contains(it) }

    /** 按分类给出建议保质期天数；识别不了返回 null */
    fun daysForCategory(category: String): Int? {
        val c = category.trim()
        if (c.isEmpty()) return null
        return when {
            c.contains("蔬菜") || c.contains("菜") -> 5
            c.contains("肉") -> 3
            c.contains("水产") || c.contains("海鲜") || c.contains("鱼") -> 2
            c.contains("蛋") || c.contains("奶") || c.contains("乳") -> 7
            c.contains("水果") -> 7
            c.contains("主食") || c.contains("米") || c.contains("面") -> 180
            c.contains("调料") -> 180
            c.contains("冷冻") || c.contains("冻") -> 90
            else -> null
        }
    }
}
