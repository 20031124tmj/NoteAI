package com.noteai.app.data.ai

import com.google.gson.annotations.SerializedName

/**
 * OpenAI Chat Completions API 请求/响应数据模型
 * 兼容所有 OpenAI 格式的 API（DeepSeek、豆包、Kimi 等）
 */

// ─── 请求 ───

data class ChatRequest(
    val model: String,
    val messages: List<ChatMessage>,
    val temperature: Double = 0.7,
    val maxTokens: Int? = null
) {
    @SerializedName("max_tokens")
    val maxTokensField: Int? = maxTokens
}

data class ChatMessage(
    val role: String,
    val content: String
)

// ─── 响应 ───

data class ChatResponse(
    val id: String? = null,
    val choices: List<ChatChoice> = emptyList(),
    val error: ChatError? = null
)

data class ChatChoice(
    val index: Int = 0,
    val message: ChatMessage? = null,
    @SerializedName("finish_reason")
    val finishReason: String? = null
)

data class ChatError(
    val message: String = "Unknown error",
    val type: String? = null,
    val code: String? = null
)
