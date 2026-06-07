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
import com.noteai.app.databinding.FragmentNoteEditBinding
import com.noteai.app.ui.adapter.TagChipAdapter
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
                else -> false
            }
        }

        // 新建笔记时隐藏删除按钮
        updateDeleteMenuVisibility()

        // 配置图片粘贴
        setupImagePaste()
    }

    /**
     * 配置图片粘贴功能
     * 当用户在编辑区粘贴图片时：
     * 1. 将图片保存到内部存储
     * 2. 在光标位置插入 Markdown 图片语法
     */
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

    /**
     * 在光标位置插入 Markdown 图片语法
     */
    private fun insertImageMarkdown(relativePath: String) {
        val editText = binding.editContent
        val markdown = "![]($relativePath)"

        val start = editText.selectionStart
        val end = editText.selectionEnd
        val editable = editText.text ?: return

        if (start >= 0 && end >= 0) {
            editable.replace(start, end, markdown)
            // 将光标移到图片语法后方
            editText.setSelection(start + markdown.length)
        } else {
            editable.append(markdown)
            editText.setSelection(editable.length)
        }
    }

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

    private fun setupTagChips() {
        tagChipAdapter = TagChipAdapter { tagId ->
            viewModel.toggleTagSelection(tagId)
        }
        binding.chipGroupTags.apply {
            adapter = tagChipAdapter
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        }
    }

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

    /**
     * 渲染 Markdown 预览
     *
     * 长文档优化策略：
     * 1. 使用 MarkwonHelper 共享实例，避免重复创建
     * 2. toMarkdown() 在 IO 线程执行（Markwon 内部处理）
     * 3. 图片通过 Coil 异步加载，不阻塞文本渲染
     * 4. ScrollView 硬件加速层保证滚动流畅
     */
    private fun renderPreview() {
        val markdown = binding.editContent.text.toString()
        MarkwonHelper.renderAsync(binding.textViewPreview, markdown)
    }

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
