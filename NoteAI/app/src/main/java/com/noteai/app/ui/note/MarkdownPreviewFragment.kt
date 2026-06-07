package com.noteai.app.ui.note

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.noteai.app.R
import com.noteai.app.databinding.FragmentMarkdownPreviewBinding
import com.noteai.app.util.MarkwonHelper

class MarkdownPreviewFragment : Fragment() {

    companion object {
        private const val TAG = "MarkdownPreviewFragment"
    }

    private var _binding: FragmentMarkdownPreviewBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMarkdownPreviewBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.toolbarPreview.setNavigationOnClickListener {
            findNavController().navigateUp()
        }

        val markdown = arguments?.getString("markdown") ?: ""
        val title = arguments?.getString("title") ?: getString(R.string.preview)
        binding.toolbarPreview.title = title

        // 使用 MarkwonHelper 异步渲染，优化长文档性能
        MarkwonHelper.renderAsync(binding.textViewMarkdown, markdown)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
