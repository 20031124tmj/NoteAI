package com.noteai.app.ui.adapter

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.noteai.app.data.model.Tag
import com.noteai.app.databinding.ItemTagBinding

class TagAdapter(
    private val onClick: (Tag) -> Unit,
    private val onLongClick: (Tag) -> Boolean
) : ListAdapter<Tag, TagAdapter.TagViewHolder>(TagDiffCallback()) {

    private var selectedIds: Set<Long> = emptySet()

    fun setSelectedIds(ids: Set<Long>) {
        selectedIds = ids
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TagViewHolder {
        val binding = ItemTagBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return TagViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TagViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class TagViewHolder(
        private val binding: ItemTagBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(tag: Tag) {
            binding.textViewTagName.text = tag.name
            try {
                binding.viewTagColor.setBackgroundColor(Color.parseColor(tag.color))
            } catch (_: Exception) {
                binding.viewTagColor.setBackgroundColor(Color.parseColor("#6200EE"))
            }

            val isSelected = selectedIds.contains(tag.id)
            binding.root.isActivated = isSelected
            binding.checkBoxSelected.visibility = if (selectedIds.isNotEmpty()) {
                android.view.View.VISIBLE
            } else {
                android.view.View.GONE
            }
            binding.checkBoxSelected.isChecked = isSelected

            binding.root.setOnClickListener { onClick(tag) }
            binding.root.setOnLongClickListener { onLongClick(tag) }
        }
    }

    class TagDiffCallback : DiffUtil.ItemCallback<Tag>() {
        override fun areItemsTheSame(oldItem: Tag, newItem: Tag): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Tag, newItem: Tag): Boolean {
            return oldItem == newItem
        }
    }
}
