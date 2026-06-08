package com.noteai.app.data.ai

/**
 * AI Prompt 模板构建器
 *
 * 设计原则：
 * 1. 系统提示词 + 用户提示词分离
 * 2. 不同功能使用不同的 temperature 和 maxTokens
 * 3. Prompt 要求 AI 返回结构化文本，便于解析
 */
object AiPromptBuilder {

    /**
     * 构建系统提示词
     */
    fun buildSystemPrompt(actionType: AiService.ActionType): String {
        return when (actionType) {
            AiService.ActionType.SUMMARIZE -> """
                你是一个笔记摘要助手。你的任务是为用户提供的笔记内容生成简洁、准确的摘要。
                要求：
                1. 摘要应抓住核心要点，不遗漏关键信息
                2. 使用简洁的中文表达
                3. 摘要长度为原文的 20%-30%
                4. 直接输出摘要内容，不要加任何前缀说明
            """.trimIndent()

            AiService.ActionType.POLISH -> """
                你是一个笔记润色助手。你的任务是对用户提供的笔记内容进行润色优化。
                要求：
                1. 修正语法错误和不通顺的句子
                2. 优化用词，使表达更加精炼、专业
                3. 保留原文的核心含义和结构，不添加新内容
                4. 保持 Markdown 格式不变（标题、列表、代码块等）
                5. 直接输出润色后的完整内容，不要加任何前缀说明
            """.trimIndent()

            AiService.ActionType.GENERATE_TAGS -> """
                你是一个笔记标签生成助手。你的任务是根据笔记内容生成合适的主题标签。
                要求：
                1. 生成 3-5 个精炼的主题标签
                2. 每个标签 2-4 个字，概括一个核心主题
                3. 标签之间用逗号分隔
                4. 只输出标签，用逗号分隔，不要加序号或其他格式
                示例输出：技术笔记,机器学习,Python,数据分析
            """.trimIndent()

            AiService.ActionType.FIX_ERRORS -> """
                你是一个文字校对助手。你的任务是检查并修正笔记中的错别字和标点错误。
                要求：
                1. 修正所有错别字（包括同音字错误、形近字错误）
                2. 优化标点符号使用（中英文标点混用、缺失标点等）
                3. 不改变原文的任何含义和结构
                4. 保持 Markdown 格式不变
                5. 对每一处修改，用以下格式标注，让用户清楚哪里改了：
                   - 原文错误的词用删除线包裹：~~错误词~~
                   - 修正后的词用加粗包裹：**正确词**
                   - 格式：~~错误词~~→**正确词**
                6. 没有修改的地方保持原样输出
                示例：今天的~~天气~~→**天气**真好，我去公园散步。
                直接输出标注了修改的完整内容，不要加任何前缀说明
            """.trimIndent()
        }
    }

    /**
     * 构建用户提示词
     */
    fun buildUserPrompt(actionType: AiService.ActionType, content: String): String {
        val instruction = when (actionType) {
            AiService.ActionType.SUMMARIZE -> "请为以下笔记内容生成摘要："
            AiService.ActionType.POLISH -> "请润色以下笔记内容："
            AiService.ActionType.GENERATE_TAGS -> "请为以下笔记内容生成主题标签："
            AiService.ActionType.FIX_ERRORS -> "请检查并修正以下笔记内容中的错别字和标点错误，用 ~~删除线~~→**加粗** 标注每一处修改："
        }
        return "$instruction\n\n$content"
    }

    /**
     * 不同功能的 temperature 配置
     * - 摘要/纠错：低 temperature，保证准确性
     * - 润色/标签：适中 temperature，保持创造力
     */
    fun getTemperature(actionType: AiService.ActionType): Double {
        return when (actionType) {
            AiService.ActionType.SUMMARIZE -> 0.3
            AiService.ActionType.POLISH -> 0.7
            AiService.ActionType.GENERATE_TAGS -> 0.5
            AiService.ActionType.FIX_ERRORS -> 0.2
        }
    }

    /**
     * 不同功能的 maxTokens 配置
     */
    fun getMaxTokens(actionType: AiService.ActionType): Int {
        return when (actionType) {
            AiService.ActionType.SUMMARIZE -> 500
            AiService.ActionType.POLISH -> 2048
            AiService.ActionType.GENERATE_TAGS -> 100
            AiService.ActionType.FIX_ERRORS -> 2048
        }
    }
}
