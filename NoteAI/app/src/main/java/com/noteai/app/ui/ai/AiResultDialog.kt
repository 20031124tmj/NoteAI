package com.noteai.app.ui.ai

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.noteai.app.R
import com.noteai.app.data.ai.AiService
import com.noteai.app.ui.ai.AiViewModel.AiState
import com.noteai.app.util.MarkwonHelper
import kotlinx.coroutines.launch

/**
 * AI 结果展示对话框
 *
 * 功能：
 * 1. 展示 AI 处理结果
 * 2. 加载中状态
 * 3. 错误状态
 * 4. 用户可选择"应用"（替换/追加内容）或"取消"
 */
class AiResultDialog : DialogFragment() {

    private var _resultView: View? = null
    private val resultView get() = _resultView!!

    private val viewModel: AiViewModel by viewModels({ requireParentFragment() })

    /** 用户点击"应用"后的回调 */
    var onApplyResult: ((String, AiService.ActionType) -> Unit)? = null

    private var currentResult: String? = null
    private var currentActionType: AiService.ActionType? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val actionName = arguments?.getString(ARG_ACTION_NAME) ?: "AI"
        val actionType = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            arguments?.getSerializable(ARG_ACTION_TYPE, AiService.ActionType::class.java)
        } else {
            @Suppress("DEPRECATION")
            arguments?.getSerializable(ARG_ACTION_TYPE) as? AiService.ActionType
        } ?: AiService.ActionType.SUMMARIZE

        _resultView = LayoutInflater.from(requireContext())
            .inflate(R.layout.dialog_ai_result, null)

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(actionName)
            .setView(resultView)
            .setPositiveButton(R.string.apply) { _, _ ->
                val result = currentResult
                val type = currentActionType
                if (result != null && type != null) {
                    onApplyResult?.invoke(result, type)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .create()

        // 初始状态：禁用"应用"按钮，等 AI 返回后启用
        dialog.setOnShowListener {
            (it as? AlertDialog)?.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled = false
        }

        observeState()

        return dialog
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.aiState.collect { state ->
                    val textResult = _resultView?.findViewById<TextView>(R.id.text_ai_result) ?: return@collect
                    val progress = _resultView?.findViewById<View>(R.id.progress_ai) ?: return@collect
                    val textError = _resultView?.findViewById<TextView>(R.id.text_ai_error) ?: return@collect
                    val dialog = dialog ?: return@collect

                    val alertDialog = dialog as? AlertDialog ?: return@collect

                    when (state) {
                        is AiState.Idle -> {
                            progress.visibility = View.GONE
                            textResult.visibility = View.VISIBLE
                            textResult.text = getString(R.string.ai_preparing)
                            textError.visibility = View.GONE
                        }
                        is AiState.Loading -> {
                            progress.visibility = View.VISIBLE
                            textResult.visibility = View.GONE
                            textError.visibility = View.GONE
                            alertDialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = false
                        }
                        is AiState.Success -> {
                            progress.visibility = View.GONE
                            textResult.visibility = View.VISIBLE
                            textError.visibility = View.GONE

                            currentResult = state.result
                            currentActionType = state.actionType

                            // 标签结果直接文本展示，其他用 Markdown 渲染
                            if (state.actionType == AiService.ActionType.GENERATE_TAGS) {
                                textResult.text = state.result
                            } else {
                                MarkwonHelper.renderAsync(textResult, state.result)
                            }

                            alertDialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = true
                        }
                        is AiState.Error -> {
                            progress.visibility = View.GONE
                            textResult.visibility = View.GONE
                            textError.visibility = View.VISIBLE
                            textError.text = state.message
                            alertDialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = false
                        }
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _resultView = null
    }

    companion object {
        private const val ARG_ACTION_NAME = "action_name"
        private const val ARG_ACTION_TYPE = "action_type"

        fun newInstance(actionType: AiService.ActionType): AiResultDialog {
            val actionName = when (actionType) {
                AiService.ActionType.SUMMARIZE -> "AI 摘要"
                AiService.ActionType.POLISH -> "AI 润色"
                AiService.ActionType.GENERATE_TAGS -> "AI 标签"
                AiService.ActionType.FIX_ERRORS -> "AI 纠错"
            }
            return AiResultDialog().apply {
                arguments = Bundle().apply {
                    putString(ARG_ACTION_NAME, actionName)
                    putSerializable(ARG_ACTION_TYPE, actionType)
                }
            }
        }
    }
}
