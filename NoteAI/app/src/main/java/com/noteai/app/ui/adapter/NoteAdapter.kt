package com.noteai.app.ui.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.noteai.app.data.model.Note
import com.noteai.app.databinding.ItemNoteBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NoteAdapter(
    private val onClick: (Note) -> Unit,
    private val onLongClick: (Note) -> Boolean
) : ListAdapter<Note, NoteAdapter.NoteViewHolder>(NoteDiffCallback()) {

    private var selectedIds: Set<Long> = emptySet()

    fun setSelectedIds(ids: Set<Long>) {
        selectedIds = ids
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NoteViewHolder {
        val binding = ItemNoteBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return NoteViewHolder(binding)
    }

    override fun onBindViewHolder(holder: NoteViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class NoteViewHolder(
        private val binding: ItemNoteBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

        fun bind(note: Note) {
            binding.textViewTitle.text = note.title

            // 内容预览：去除 Markdown 标记，展示纯文本
            val previewText = stripMarkdown(note.content)
            binding.textViewContent.text = previewText

            binding.textViewDate.text = dateFormat.format(Date(note.updatedAt))

            val isSelected = selectedIds.contains(note.id)
            binding.root.isActivated = isSelected
            binding.checkBoxSelected.visibility = if (selectedIds.isNotEmpty()) {
                android.view.View.VISIBLE
            } else {
                android.view.View.GONE
            }
            binding.checkBoxSelected.isChecked = isSelected

            binding.root.setOnClickListener { onClick(note) }
            binding.root.setOnLongClickListener { onLongClick(note) }
        }

        /**
         * 去除 Markdown 标记，提取纯文本预览
         * 只处理最常见的 Markdown 语法，不做完整解析
         */
        private fun stripMarkdown(content: String): String {
            return content
                // 代码块 → 简略提示
                .replace(Regex("```[\\s\\S]*?```"), "[代码块]")
                // 行内代码
                .replace(Regex("`([^`]+)`"), "$1")
                // 图片
                .replace(Regex("!\\[([^]]*)]\\([^)]+\\)"), "[图片: $1]")
                // 链接
                .replace(Regex("\\[([^]]+)]\\([^)]+\\)"), "$1")
                // 标题
                .replace(Regex("^#{1,6}\\s+", RegexOption.MULTILINE), "")
                // 粗体/斜体
                .replace(Regex("\\*{1,3}([^*]+)\\*{1,3}"), "$1")
                .replace(Regex("_{1,3}([^_]+)_{1,3}"), "$1")
                // 删除线
                .replace(Regex("~~([^~]+)~~"), "$1")
                // 引用
                .replace(Regex("^>\\s+", RegexOption.MULTILINE), "")
                // 列表
                .replace(Regex("^[*+-]\\s+", RegexOption.MULTILINE), "• ")
                .replace(Regex("^\\d+\\.\\s+", RegexOption.MULTILINE), "")
                // 分隔线
                .replace(Regex("^---+\\s*$", RegexOption.MULTILINE), "—")
                .trim()
                .take(200) // 限制预览长度
        }
    }

    class NoteDiffCallback : DiffUtil.ItemCallback<Note>() {
        override fun areItemsTheSame(oldItem: Note, newItem: Note): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Note, newItem: Note): Boolean {
            return oldItem == newItem
        }
    }
}
