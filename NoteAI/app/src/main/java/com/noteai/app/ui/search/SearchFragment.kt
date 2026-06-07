package com.noteai.app.ui.search

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.core.widget.doOnTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.noteai.app.R
import com.noteai.app.databinding.FragmentSearchBinding
import com.noteai.app.ui.adapter.NoteAdapter
import com.noteai.app.ui.adapter.TagSearchAdapter
import kotlinx.coroutines.launch

/**
 * 搜索页面
 *
 * 交互优化：
 * 1. 实时搜索 + 300ms 防抖（ViewModel 层处理）
 * 2. 键盘 IME_ACTION_SEARCH 触发搜索
 * 3. 搜索中显示加载进度条
 * 4. 空结果友好提示
 * 5. 搜索结果可点击跳转
 */
class SearchFragment : Fragment() {

    private var _binding: FragmentSearchBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SearchViewModel by viewModels()
    private lateinit var noteAdapter: NoteAdapter
    private lateinit var tagSearchAdapter: TagSearchAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSearchBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupSearchInput()
        setupAdapters()
        observeViewModel()
    }

    private fun setupSearchInput() {
        // 实时搜索：输入变化即触发（ViewModel 层 300ms 防抖）
        binding.searchView.doOnTextChanged { text, _, _, _ ->
            viewModel.updateQuery(text.toString())
        }

        // 键盘搜索按钮
        binding.searchView.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                viewModel.updateQuery(binding.searchView.text.toString())
                true
            } else {
                false
            }
        }

        // 获取焦点并弹出键盘
        binding.searchView.requestFocus()
    }

    private fun setupAdapters() {
        noteAdapter = NoteAdapter(
            onClick = { note ->
                val bundle = Bundle().apply { putLong("noteId", note.id) }
                findNavController().navigate(R.id.navigation_note_edit, bundle)
            },
            onLongClick = { false }
        )
        tagSearchAdapter = TagSearchAdapter()

        binding.recyclerViewSearchResults.apply {
            adapter = noteAdapter
            layoutManager = LinearLayoutManager(requireContext())
        }

        binding.recyclerViewTagResults.apply {
            adapter = tagSearchAdapter
            layoutManager = LinearLayoutManager(
                requireContext(),
                LinearLayoutManager.HORIZONTAL,
                false
            )
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                // 搜索结果
                launch {
                    viewModel.searchResults.collect { notes ->
                        noteAdapter.submitList(notes)
                        updateEmptyState()
                    }
                }
                // 标签结果
                launch {
                    viewModel.tagResults.collect { tags ->
                        tagSearchAdapter.submitList(tags)
                        binding.textViewTagResults.visibility = if (tags.isEmpty()) View.GONE else View.VISIBLE
                        binding.recyclerViewTagResults.visibility = if (tags.isEmpty()) View.GONE else View.VISIBLE
                        updateEmptyState()
                    }
                }
                // 搜索中状态
                launch {
                    viewModel.isSearching.collect { isSearching ->
                        binding.progressBar.visibility = if (isSearching) View.VISIBLE else View.GONE
                    }
                }
            }
        }
    }

    /**
     * 更新空状态显示
     *
     * 三种情况：
     * 1. 未搜索 → 隐藏空状态提示
     * 2. 搜索中 → 显示进度条
     * 3. 搜索完成无结果 → 显示"未找到匹配结果"
     */
    private fun updateEmptyState() {
        val hasQuery = viewModel.searchQuery.value.isNotEmpty()
        val hasResults = viewModel.searchResults.value.isNotEmpty() || viewModel.tagResults.value.isNotEmpty()
        val isSearching = viewModel.isSearching.value

        binding.emptyView.visibility = if (hasQuery && !hasResults && !isSearching) {
            View.VISIBLE
        } else {
            View.GONE
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
