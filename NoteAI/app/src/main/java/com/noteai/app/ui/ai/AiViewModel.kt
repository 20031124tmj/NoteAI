package com.noteai.app.ui.ai

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.noteai.app.data.ai.AiService
import com.noteai.app.data.ai.OpenAiCompatibleService
import com.noteai.app.data.preferences.AiPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * AI 功能 ViewModel
 *
 * 管理所有 AI 操作的状态：
 * - 加载中状态
 * - AI 结果
 * - 错误信息
 */
class AiViewModel(application: Application) : AndroidViewModel(application) {

    sealed class AiState {
        object Idle : AiState()
        object Loading : AiState()
        data class Success(val result: String, val actionType: AiService.ActionType) : AiState()
        data class Error(val message: String) : AiState()
    }

    private val _aiState = MutableStateFlow<AiState>(AiState.Idle)
    val aiState: StateFlow<AiState> = _aiState.asStateFlow()

    /**
     * 创建 AI 服务实例
     * 每次调用时从 SharedPreferences 读取最新配置
     */
    private fun createAiService(): AiService {
        val context = getApplication<Application>()
        return OpenAiCompatibleService(
            apiKey = AiPreferences.getApiKey(context),
            baseUrl = AiPreferences.getBaseUrl(context),
            model = AiPreferences.getModel(context)
        )
    }

    /**
     * 执行 AI 操作
     */
    fun executeAction(actionType: AiService.ActionType, content: String) {
        if (content.isBlank()) {
            _aiState.value = AiState.Error("笔记内容为空，无法执行 AI 操作")
            return
        }

        viewModelScope.launch {
            _aiState.value = AiState.Loading

            val service = createAiService()
            if (!service.isConfigured()) {
                _aiState.value = AiState.Error("AI 服务未配置，请先在设置中填写 API Key 和 Base URL")
                return@launch
            }

            val result = service.execute(actionType, content)
            _aiState.value = result.fold(
                onSuccess = { AiState.Success(it, actionType) },
                onFailure = { AiState.Error(it.message ?: "未知错误") }
            )
        }
    }

    /**
     * 重置状态
     */
    fun resetState() {
        _aiState.value = AiState.Idle
    }
}
