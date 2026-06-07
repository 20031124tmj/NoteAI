package com.noteai.app.ui.adapter

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.noteai.app.data.model.Tag
import com.noteai.app.databinding.ItemTagBinding

class TagSearchAdapter : ListAdapter<Tag, TagSearchAdapter.TagSearchViewHolder>(TagDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TagSearchViewHolder {
        val binding = ItemTagBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return TagSearchViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TagSearchViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class TagSearchViewHolder(
        private val binding: ItemTagBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(tag: Tag) {
            binding.textViewTagName.text = tag.name
            try {
                binding.viewTagColor.setBackgroundColor(Color.parseColor(tag.color))
            } catch (_: Exception) {
                binding.viewTagColor.setBackgroundColor(Color.parseColor("#6200EE"))
            }
            binding.checkBoxSelected.visibility = android.view.View.GONE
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
