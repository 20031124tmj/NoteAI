package com.noteai.app.data.preferences

import android.content.Context
import android.content.SharedPreferences

/**
 * AI 配置管理
 *
 * 存储用户的 AI API 配置：
 * - API Key
 * - Base URL（支持 DeepSeek、豆包、Kimi、OpenAI 等）
 * - Model 名称
 */
object AiPreferences {

    private const val PREFS_NAME = "ai_preferences"
    private const val KEY_API_KEY = "api_key"
    private const val KEY_BASE_URL = "base_url"
    private const val KEY_MODEL = "model"

    // 预设服务商
    data class ProviderPreset(
        val name: String,
        val baseUrl: String,
        val defaultModel: String
    )

    val PRESETS = listOf(
        ProviderPreset("DeepSeek", "https://api.deepseek.com/v1", "deepseek-chat"),
        ProviderPreset("豆包/火山引擎", "https://ark.cn-beijing.volces.com/api/v3", "doubao-pro-4k"),
        ProviderPreset("Kimi", "https://api.moonshot.cn/v1", "moonshot-v1-8k"),
        ProviderPreset("OpenAI", "https://api.openai.com/v1", "gpt-4o-mini"),
        ProviderPreset("自定义", "", "")
    )

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getApiKey(context: Context): String {
        return getPrefs(context).getString(KEY_API_KEY, "") ?: ""
    }

    fun setApiKey(context: Context, key: String) {
        getPrefs(context).edit().putString(KEY_API_KEY, key).apply()
    }

    fun getBaseUrl(context: Context): String {
        return getPrefs(context).getString(KEY_BASE_URL, "") ?: ""
    }

    fun setBaseUrl(context: Context, url: String) {
        getPrefs(context).edit().putString(KEY_BASE_URL, url).apply()
    }

    fun getModel(context: Context): String {
        return getPrefs(context).getString(KEY_MODEL, "") ?: ""
    }

    fun setModel(context: Context, model: String) {
        getPrefs(context).edit().putString(KEY_MODEL, model).apply()
    }

    /**
     * 检查是否已完成基本配置
     */
    fun isConfigured(context: Context): Boolean {
        return getApiKey(context).isNotBlank()
                && getBaseUrl(context).isNotBlank()
                && getModel(context).isNotBlank()
    }
}
