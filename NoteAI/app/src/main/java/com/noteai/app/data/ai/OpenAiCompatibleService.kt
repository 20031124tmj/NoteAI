package com.noteai.app.data.ai

import android.util.Log
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * OpenAI 兼容 API 服务实现
 *
 * 兼容的 API 提供商：
 * - DeepSeek:  https://api.deepseek.com/v1
 * - 豆包/火山:  https://ark.cn-beijing.volces.com/api/v3
 * - Kimi:      https://api.moonshot.cn/v1
 * - OpenAI:    https://api.openai.com/v1
 * - 自部署:    用户自定义 URL
 */
class OpenAiCompatibleService(
    private val apiKey: String,
    private val baseUrl: String,
    private val model: String
) : AiService {

    companion object {
        private const val TAG = "OpenAiCompatibleService"
        private const val CHAT_ENDPOINT = "/chat/completions"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)   // AI 生成可能较慢
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()

    override fun isConfigured(): Boolean {
        return apiKey.isNotBlank() && baseUrl.isNotBlank() && model.isNotBlank()
    }

    override suspend fun execute(
        actionType: AiService.ActionType,
        content: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(IllegalStateException("AI 服务未配置，请先在设置中填写 API Key 和 Base URL"))
        }

        val systemPrompt = AiPromptBuilder.buildSystemPrompt(actionType)
        val userPrompt = AiPromptBuilder.buildUserPrompt(actionType, content)

        val request = ChatRequest(
            model = model,
            messages = listOf(
                ChatMessage(role = "system", content = systemPrompt),
                ChatMessage(role = "user", content = userPrompt)
            ),
            temperature = AiPromptBuilder.getTemperature(actionType),
            maxTokens = AiPromptBuilder.getMaxTokens(actionType)
        )

        try {
            val url = baseUrl.trimEnd('/') + CHAT_ENDPOINT
            val jsonBody = gson.toJson(request)

            Log.d(TAG, "AI request: url=$url, model=$model, action=$actionType")

            val httpRequest = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")
                .post(jsonBody.toRequestBody(JSON_MEDIA_TYPE))
                .build()

            val response = client.newCall(httpRequest).execute()
            val responseBody = response.body?.string()

            if (!response.isSuccessful || responseBody.isNullOrBlank()) {
                val errorMsg = "HTTP ${response.code}: ${responseBody?.take(200) ?: "Empty response"}"
                Log.e(TAG, errorMsg)
                return@withContext Result.failure(Exception(errorMsg))
            }

            val chatResponse = gson.fromJson(responseBody, ChatResponse::class.java)

            // 检查 API 级别错误
            chatResponse.error?.let { error ->
                val msg = "API Error: ${error.message}"
                Log.e(TAG, msg)
                return@withContext Result.failure(Exception(msg))
            }

            // 提取结果
            val resultText = chatResponse.choices
                .firstOrNull()?.message?.content?.trim()

            if (resultText.isNullOrBlank()) {
                return@withContext Result.failure(Exception("AI 返回了空内容"))
            }

            Log.d(TAG, "AI response received: ${resultText.take(100)}...")
            Result.success(resultText)
        } catch (e: Exception) {
            Log.e(TAG, "AI request failed", e)
            Result.failure(e)
        }
    }
}
