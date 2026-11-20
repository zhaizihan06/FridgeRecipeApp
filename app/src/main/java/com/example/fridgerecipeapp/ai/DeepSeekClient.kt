package com.example.fridgerecipeapp.ai

import com.example.fridgerecipeapp.entity.Recipe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * DeepSeek 大模型接入（OpenAI 兼容的 chat/completions 接口）。
 * 只用 HttpURLConnection + org.json，不额外引入网络库，减少依赖风险。
 */
class DeepSeekClient {

    suspend fun recommendRecipes(
        apiKey: String,
        foods: List<String>,
        preference: String = ""
    ): List<Recipe> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            throw IOException("还没有配置 DeepSeek API Key，请到「我的 → AI 设置」里填写")
        }
        if (foods.isEmpty()) {
            throw IOException("冰箱里还没有食材，先添加几样再来推荐吧")
        }

        val connection = (URL(API_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 60000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Authorization", "Bearer $apiKey")
        }

        val requestBody = JSONObject().apply {
            put("model", MODEL)
            put("temperature", 0.6)
            put("max_tokens", 2000)
            put("stream", false)
            put("messages", JSONArray().apply {
                put(message("system", SYSTEM_PROMPT))
                put(message("user", buildPrompt(foods, preference)))
            })
        }

        try {
            connection.outputStream.use { it.write(requestBody.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val text = (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (code !in 200..299) {
                val reason = runCatching {
                    JSONObject(text).getJSONObject("error").optString("message")
                }.getOrNull().orEmpty()
                throw IOException("DeepSeek 请求失败（HTTP $code）：${reason.ifBlank { text.take(160) }}")
            }
            val content = JSONObject(text)
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .optString("content")
            parseRecipes(content)
        } finally {
            connection.disconnect()
        }
    }

    private fun message(role: String, content: String) =
        JSONObject().apply {
            put("role", role)
            put("content", content)
        }

    private fun buildPrompt(foods: List<String>, preference: String): String = buildString {
        append("我冰箱里现在有这些食材：")
        append(foods.joinToString("、"))
        append("。请推荐 3 道现在就能做的家常菜。")
        if (preference.isNotBlank()) {
            append("口味偏好：")
            append(preference)
            append("。")
        }
        append("要求：只返回 JSON 数组，不要任何多余文字；每项包含 name（菜名）、")
        append("category（分类）、ingredients（主料字符串数组，尽量使用我列出的食材名）、")
        append("amounts（用量一句话）、steps（步骤字符串数组，3-5 步）、minutes（整数分钟）、")
        append("difficulty（简单/中等/较难）、reason（一句话推荐理由）。")
    }

    private fun parseRecipes(content: String): List<Recipe> {
        var text = content.trim()
        if (text.contains("```")) {
            text = text.replace("```json", "```").let {
                if (it.indexOf("```") >= 0) it.substring(it.indexOf("```") + 3) else it
            }
            if (text.contains("```")) text = text.substring(0, text.indexOf("```"))
            text = text.trim()
        }
        val start = text.indexOf('[')
        val end = text.lastIndexOf(']')
        if (start < 0 || end <= start) throw IOException("AI 返回内容无法解析：${content.take(120)}")
        val array = JSONArray(text.substring(start, end + 1))
        val result = mutableListOf<Recipe>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val name = item.optString("name").trim()
            if (name.isBlank()) continue
            result.add(
                Recipe(
                    id = 0,
                    name = name,
                    category = item.optString("category", "AI 推荐"),
                    ingredients = item.optJSONArray("ingredients").toStringList(),
                    amounts = item.optString("amounts"),
                    steps = item.optJSONArray("steps").toStringList(),
                    minutes = item.optInt("minutes", 20),
                    difficulty = item.optString("difficulty", "简单"),
                    fromAi = true,
                    aiReason = item.optString("reason")
                )
            )
        }
        if (result.isEmpty()) throw IOException("AI 没有返回可用的菜谱，请稍后重试")
        return result
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until length()) {
            val value = optString(i).trim()
            if (value.isNotBlank()) list.add(value)
        }
        return list
    }

    companion object {
        private const val API_URL = "https://api.deepseek.com/chat/completions"
        private const val MODEL = "deepseek-chat"

        private const val SYSTEM_PROMPT =
            "你是一位懂中餐家常菜、也懂冰箱食材管理的厨房助手。" +
                "回答必须是纯 JSON，不能包含解释性文字或 Markdown 代码块标记。"
    }
}
