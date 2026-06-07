package com.noteai.app.ui.note

import android.graphics.Canvas
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.noteai.app.R
import com.noteai.app.databinding.FragmentNoteListBinding
import com.noteai.app.ui.adapter.NoteAdapter
import kotlinx.coroutines.launch

class NoteListFragment : Fragment() {

    private var _binding: FragmentNoteListBinding? = null
    private val binding get() = _binding!!

    private val viewModel: NoteViewModel by viewModels()
    private lateinit var noteAdapter: NoteAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentNoteListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupSwipeToDelete()
        setupFab()
        observeViewModel()
    }

    private fun setupRecyclerView() {
        noteAdapter = NoteAdapter(
            onClick = { note ->
                if (viewModel.isMultiSelectMode.value) {
                    viewModel.toggleNoteSelection(note.id)
                } else {
                    val bundle = Bundle().apply { putLong("noteId", note.id) }
                    findNavController().navigate(
                        R.id.navigation_note_edit,
                        bundle
                    )
                }
            },
            onLongClick = { note ->
                if (!viewModel.isMultiSelectMode.value) {
                    viewModel.enterMultiSelectMode(note.id)
                }
                true
            }
        )
        binding.recyclerViewNotes.apply {
            adapter = noteAdapter
            layoutManager = LinearLayoutManager(requireContext())
        }
    }

    private fun setupSwipeToDelete() {
        val swipeCallback = object : ItemTouchHelper.SimpleCallback(
            0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT
        ) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean = false

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.bindingAdapterPosition
                val note = noteAdapter.currentList.getOrNull(position) ?: return

                // 软删除笔记
                viewModel.softDeleteNote(note.id)

                // 显示 Snackbar 提供撤销操作
                Snackbar.make(binding.root, R.string.note_deleted, Snackbar.LENGTH_LONG)
                    .setAction(R.string.undo) {
                        viewModel.restoreNote(note.id)
                    }
                    .show()
            }

            override fun onChildDraw(
                canvas: Canvas,
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                dX: Float,
                dY: Float,
                actionState: Int,
                isCurrentlyActive: Boolean
            ) {
                // 绘制红色删除背景
                val itemView = viewHolder.itemView
                val paint = android.graphics.Paint().apply {
                    color = Color.parseColor("#F44336")
                }
                if (dX > 0) {
                    canvas.drawRect(
                        itemView.left.toFloat(),
                        itemView.top.toFloat(),
                        dX,
                        itemView.bottom.toFloat(),
                        paint
                    )
                } else {
                    canvas.drawRect(
                        dX + itemView.right,
                        itemView.top.toFloat(),
                        itemView.right.toFloat(),
                        itemView.bottom.toFloat(),
                        paint
                    )
                }
                super.onChildDraw(canvas, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive)
            }
        }

        ItemTouchHelper(swipeCallback).attachToRecyclerView(binding.recyclerViewNotes)
    }

    private fun setupFab() {
        binding.fabAddNote.setOnClickListener {
            findNavController().navigate(R.id.navigation_note_edit)
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.notes.collect { notes ->
                        noteAdapter.submitList(notes)
                        binding.emptyView.visibility = if (notes.isEmpty()) View.VISIBLE else View.GONE
                    }
                }
                launch {
                    viewModel.isMultiSelectMode.collect { isMultiSelect ->
                        if (isMultiSelect) {
                            binding.fabAddNote.hide()
                            binding.bottomBarMultiSelect.visibility = View.VISIBLE
                        } else {
                            binding.fabAddNote.show()
                            binding.bottomBarMultiSelect.visibility = View.GONE
                        }
                    }
                }
                launch {
                    viewModel.selectedNoteIds.collect { ids ->
                        noteAdapter.setSelectedIds(ids)
                    }
                }
            }
        }

        binding.btnDeleteSelected.setOnClickListener {
            val count = viewModel.selectedNoteIds.value.size
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.confirm_delete)
                .setMessage(getString(R.string.confirm_delete_notes_message, count))
                .setPositiveButton(R.string.delete) { _, _ ->
                    viewModel.batchDeleteSelectedNotes()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }

        binding.btnCancelSelect.setOnClickListener {
            viewModel.exitMultiSelectMode()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
