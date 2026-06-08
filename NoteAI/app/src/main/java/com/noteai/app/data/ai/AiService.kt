package com.noteai.app.data.ai

/**
 * AI 服务接口
 *
 * 设计原则：与具体 AI 提供商解耦
 * - OpenAI Compatible：DeepSeek、豆包、Kimi、OpenAI 等均走此实现
 * - 后续可扩展本地模型实现
 */
interface AiService {

    /**
     * AI 功能类型
     */
    enum class ActionType {
        SUMMARIZE,       // 生成摘要
        POLISH,          // 润色内容
        GENERATE_TAGS,   // 生成主题标签
        FIX_ERRORS       // 错别字/标点纠错
    }

    /**
     * 执行 AI 请求
     *
     * @param actionType 功能类型
     * @param content    笔记内容
     * @return AI 处理结果
     */
    suspend fun execute(actionType: ActionType, content: String): Result<String>

    /**
     * 检查服务是否已配置（API Key 是否已设置）
     */
    fun isConfigured(): Boolean
}
