package com.noteai.app.ui.tag

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.noteai.app.R
import com.noteai.app.databinding.FragmentTagManageBinding
import com.noteai.app.ui.adapter.TagAdapter
import kotlinx.coroutines.launch

class TagManageFragment : Fragment() {

    private var _binding: FragmentTagManageBinding? = null
    private val binding get() = _binding!!

    private val viewModel: TagViewModel by viewModels()
    private lateinit var tagAdapter: TagAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTagManageBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupFab()
        observeViewModel()
    }

    private fun setupRecyclerView() {
        tagAdapter = TagAdapter(
            onClick = { tag ->
                if (viewModel.isMultiSelectMode.value) {
                    viewModel.toggleTagSelection(tag.id)
                } else {
                    showEditTagDialog(tag.id, tag.name, tag.color)
                }
            },
            onLongClick = { tag ->
                if (!viewModel.isMultiSelectMode.value) {
                    viewModel.enterMultiSelectMode(tag.id)
                }
                true
            }
        )
        binding.recyclerViewTags.apply {
            adapter = tagAdapter
            layoutManager = LinearLayoutManager(requireContext())
        }
    }

    private fun setupFab() {
        binding.fabAddTag.setOnClickListener {
            showCreateTagDialog()
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.tags.collect { tags ->
                        tagAdapter.submitList(tags)
                        binding.emptyView.visibility = if (tags.isEmpty()) View.VISIBLE else View.GONE
                    }
                }
                launch {
                    viewModel.isMultiSelectMode.collect { isMultiSelect ->
                        if (isMultiSelect) {
                            binding.fabAddTag.hide()
                            binding.bottomBarMultiSelect.visibility = View.VISIBLE
                        } else {
                            binding.fabAddTag.show()
                            binding.bottomBarMultiSelect.visibility = View.GONE
                        }
                    }
                }
                launch {
                    viewModel.selectedTagIds.collect { ids ->
                        tagAdapter.setSelectedIds(ids)
                    }
                }
            }
        }

        binding.btnDeleteSelected.setOnClickListener {
            val count = viewModel.selectedTagIds.value.size
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.confirm_delete)
                .setMessage(getString(R.string.confirm_delete_tags_message, count))
                .setPositiveButton(R.string.delete) { _, _ ->
                    viewModel.batchDeleteSelectedTags()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }

        binding.btnCancelSelect.setOnClickListener {
            viewModel.exitMultiSelectMode()
        }
    }

    private fun showCreateTagDialog() {
        val input = EditText(requireContext()).apply {
            hint = getString(R.string.hint_tag_name)
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.create_tag)
            .setView(input)
            .setPositiveButton(R.string.save) { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    viewModel.createTag(name)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showEditTagDialog(tagId: Long, currentName: String, currentColor: String) {
        val input = EditText(requireContext()).apply {
            setText(currentName)
            setSelection(currentName.length)
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.edit_tag)
            .setView(input)
            .setPositiveButton(R.string.save) { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    viewModel.updateTag(tagId, name, currentColor)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .setNeutralButton(R.string.delete) { _, _ ->
                viewModel.deleteTag(tagId)
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
