package com.noteai.app.ui.note

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.noteai.app.R
import com.noteai.app.data.ai.AiService
import com.noteai.app.data.preferences.AiPreferences
import com.noteai.app.databinding.FragmentNoteEditBinding
import com.noteai.app.ui.adapter.TagChipAdapter
import com.noteai.app.ui.ai.AiResultDialog
import com.noteai.app.ui.ai.AiViewModel
import com.noteai.app.ui.widget.ImagePasteEditText
import com.noteai.app.util.ImageStorageHelper
import com.noteai.app.util.MarkwonHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NoteEditFragment : Fragment() {

    companion object {
        private const val TAG = "NoteEditFragment"
    }

    private var _binding: FragmentNoteEditBinding? = null
    private val binding get() = _binding!!

    private val viewModel: NoteEditViewModel by viewModels()
    private val aiViewModel: AiViewModel by viewModels()
    private lateinit var tagChipAdapter: TagChipAdapter
    private var isPreviewMode = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentNoteEditBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupViews()
        setupTagChips()
        setupEditPreviewToggle()
        setupImagePaste()
        observeViewModel()

        val noteId = arguments?.getLong("noteId", 0L) ?: 0L
        if (noteId != 0L) {
            viewModel.setEditingNote(noteId)
            loadNoteData(noteId)
        }

        // 默认选中编辑模式
        binding.toggleEditPreview.check(R.id.btn_edit_mode)
    }

    private fun setupViews() {
        binding.toolbarEdit.setNavigationOnClickListener {
            findNavController().navigateUp()
        }

        binding.toolbarEdit.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.action_save -> {
                    saveNote()
                    true
                }
                R.id.action_delete -> {
                    showDeleteConfirmDialog()
                    true
                }
                R.id.action_ai_summarize -> {
                    executeAiAction(AiService.ActionType.SUMMARIZE)
                    true
                }
                R.id.action_ai_polish -> {
                    executeAiAction(AiService.ActionType.POLISH)
                    true
                }
                R.id.action_ai_tags -> {
                    executeAiAction(AiService.ActionType.GENERATE_TAGS)
                    true
                }
                R.id.action_ai_fix -> {
                    executeAiAction(AiService.ActionType.FIX_ERRORS)
                    true
                }
                R.id.action_ai_settings -> {
                    findNavController().navigate(R.id.navigation_ai_settings)
                    true
                }
                else -> false
            }
        }

        // 新建笔记时隐藏删除按钮
        updateDeleteMenuVisibility()
    }

    // ─── AI 功能 ───

    private fun executeAiAction(actionType: AiService.ActionType) {
        val content = binding.editContent.text.toString().trim()
        if (content.isBlank()) {
            Toast.makeText(requireContext(), R.string.ai_content_empty, Toast.LENGTH_SHORT).show()
            return
        }

        if (!AiPreferences.isConfigured(requireContext())) {
            // 未配置，跳转设置页
            Toast.makeText(requireContext(), R.string.ai_not_configured, Toast.LENGTH_LONG).show()
            findNavController().navigate(R.id.navigation_ai_settings)
            return
        }

        // 重置状态并发起请求
        aiViewModel.resetState()
        aiViewModel.executeAction(actionType, content)

        // 展示结果对话框
        val dialog = AiResultDialog.newInstance(actionType)
        dialog.onApplyResult = { result, type ->
            applyAiResult(result, type)
        }
        dialog.show(childFragmentManager, "ai_result")
    }

    /**
     * 应用 AI 结果到编辑区
     */
    private fun applyAiResult(result: String, actionType: AiService.ActionType) {
        when (actionType) {
            AiService.ActionType.SUMMARIZE -> {
                // 摘要追加到文末
                val current = binding.editContent.text.toString()
                val newContent = "$current\n\n---\n**AI 摘要**\n$result"
                binding.editContent.setText(newContent)
            }
            AiService.ActionType.POLISH -> {
                // 润色替换正文
                binding.editContent.setText(result)
            }
            AiService.ActionType.FIX_ERRORS -> {
                // 纠错：去除标注标记，只保留修正后的内容
                val cleaned = result
                    .replace(Regex("~~([^~]+)~~→\\*\\*([^*]+)\\*\\*"), "$2")
                    .replace(Regex("~~([^~]+)~~"), "") // 兜底：无修正词的删除线
                    .replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1") // 兜底：残留的加粗
                binding.editContent.setText(cleaned)
            }
            AiService.ActionType.GENERATE_TAGS -> {
                // AI 标签自动保存到数据库
                viewModel.applyAiTags(result) { addedCount ->
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.ai_tags_applied, addedCount),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    // ─── 图片粘贴 ───

    private fun setupImagePaste() {
        binding.editContent.onImagePasted = { source ->
            viewLifecycleOwner.lifecycleScope.launch {
                val context = context ?: return@launch
                val relativePath = when (source) {
                    is ImagePasteEditText.ImageSource.FromUri -> {
                        ImageStorageHelper.saveFromUri(context, source.uri)
                    }
                    is ImagePasteEditText.ImageSource.FromBitmap -> {
                        ImageStorageHelper.saveBitmap(context, source.bitmap)
                    }
                }

                if (relativePath != null) {
                    insertImageMarkdown(relativePath)
                } else {
                    Toast.makeText(context, R.string.image_save_failed, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun insertImageMarkdown(relativePath: String) {
        val editText = binding.editContent
        val markdown = "![]($relativePath)"

        val start = editText.selectionStart
        val end = editText.selectionEnd
        val editable = editText.text ?: return

        if (start >= 0 && end >= 0) {
            editable.replace(start, end, markdown)
            editText.setSelection(start + markdown.length)
        } else {
            editable.append(markdown)
            editText.setSelection(editable.length)
        }
    }

    // ─── 删除功能 ───

    private fun updateDeleteMenuVisibility() {
        val deleteItem = binding.toolbarEdit.menu.findItem(R.id.action_delete)
        deleteItem?.isVisible = arguments?.getLong("noteId", 0L) != 0L
    }

    private fun showDeleteConfirmDialog() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.confirm_delete)
            .setMessage(R.string.confirm_delete_note_message)
            .setPositiveButton(R.string.delete) { _, _ ->
                deleteNote()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun deleteNote() {
        viewModel.deleteNote {
            findNavController().navigateUp()
        }
    }

    // ─── 标签 ───

    private fun setupTagChips() {
        tagChipAdapter = TagChipAdapter { tagId ->
            viewModel.toggleTagSelection(tagId)
        }
        binding.chipGroupTags.apply {
            adapter = tagChipAdapter
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        }
    }

    // ─── 编辑/预览切换 ───

    private fun setupEditPreviewToggle() {
        binding.toggleEditPreview.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            when (checkedId) {
                R.id.btn_edit_mode -> switchToEditMode()
                R.id.btn_preview_mode -> switchToPreviewMode()
            }
        }
    }

    private fun switchToEditMode() {
        isPreviewMode = false
        binding.layoutEditContent.visibility = View.VISIBLE
        binding.layoutPreviewContent.visibility = View.GONE
    }

    private fun switchToPreviewMode() {
        isPreviewMode = true
        binding.layoutEditContent.visibility = View.GONE
        binding.layoutPreviewContent.visibility = View.VISIBLE
        renderPreview()
    }

    private fun renderPreview() {
        val markdown = binding.editContent.text.toString()
        MarkwonHelper.renderAsync(binding.textViewPreview, markdown)
    }

    // ─── 数据加载 ───

    private fun loadNoteData(noteId: Long) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val app = requireActivity().application as com.noteai.app.NoteAIApplication
                val note = com.noteai.app.data.repository.NoteRepository(
                    app.database.noteDao(),
                    app.database.tagDao()
                ).getNoteById(noteId)
                note?.let {
                    binding.editTitle.setText(it.title)
                    binding.editContent.setText(it.content)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load note data", e)
            }
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.allTags.collect { tags ->
                        tagChipAdapter.submitList(tags)
                    }
                }
                launch {
                    viewModel.selectedTagIds.collect { ids ->
                        tagChipAdapter.setSelectedIds(ids)
                    }
                }
            }
        }
    }

    private fun saveNote() {
        val title = binding.editTitle.text.toString().trim()
        val content = binding.editContent.text.toString().trim()

        if (title.isEmpty()) {
            binding.editTitle.error = getString(R.string.error_title_empty)
            return
        }

        viewModel.saveNote(title, content) {
            findNavController().navigateUp()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
