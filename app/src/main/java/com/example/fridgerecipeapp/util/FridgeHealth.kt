package com.example.fridgerecipeapp.util

/**
 * 冰箱健康度：把在库 / 临期 / 过期三个数量折算成一个 0~100 的分数，
 * 给用户一个"现在冰箱状态怎么样"的直观结论，并顺带给下一步建议。
 */
object FridgeHealth {

    data class Result(
        val score: Int,
        val label: String,
        val tip: String
    )

    private const val PENALTY_EXPIRED = 20
    private const val PENALTY_URGENT = 8

    fun of(total: Int, urgent: Int, expired: Int): Result {
        if (total <= 0) {
            return Result(0, "冰箱空空", "添加食材后开始打分")
        }
        val score = (100 - expired * PENALTY_EXPIRED - urgent * PENALTY_URGENT)
            .coerceIn(0, 100)
        return when {
            score >= 90 -> Result(score, "状态良好", "继续保持，优先吃掉快到期的")
            score >= 70 -> Result(score, "基本正常", "有 $urgent 样临期，这两天安排掉")
            score >= 50 -> Result(score, "该清理了", "有 $expired 样已过期，去「我的」清理")
            else -> Result(score, "情况不妙", "过期 $expired 样、临期 $urgent 样，先清理再补货")
        }
    }
}
