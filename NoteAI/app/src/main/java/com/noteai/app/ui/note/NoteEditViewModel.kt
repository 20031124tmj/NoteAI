package com.noteai.app.ui.note

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.noteai.app.NoteAIApplication
import com.noteai.app.data.model.Tag
import com.noteai.app.data.repository.NoteRepository
import com.noteai.app.data.repository.TagRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class NoteEditViewModel(application: Application) : AndroidViewModel(application) {

    private val noteRepository: NoteRepository
    private val tagRepository: TagRepository

    init {
        val database = (application as NoteAIApplication).database
        noteRepository = NoteRepository(database.noteDao(), database.tagDao())
        tagRepository = TagRepository(database.tagDao())
    }

    private val _allTags = MutableStateFlow<List<Tag>>(emptyList())
    val allTags: StateFlow<List<Tag>> = _allTags.asStateFlow()

    private val _selectedTagIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedTagIds: StateFlow<Set<Long>> = _selectedTagIds.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _isDeleting = MutableStateFlow(false)
    val isDeleting: StateFlow<Boolean> = _isDeleting.asStateFlow()

    private var editingNoteId: Long? = null

    init {
        loadTags()
    }

    private fun loadTags() {
        viewModelScope.launch {
            tagRepository.getAllTags().collect { _allTags.value = it }
        }
    }

    fun setEditingNote(noteId: Long) {
        editingNoteId = noteId
        viewModelScope.launch {
            val tags = noteRepository.getTagsForNote(noteId)
            _selectedTagIds.value = tags.map { it.id }.toSet()
        }
    }

    fun toggleTagSelection(tagId: Long) {
        val current = _selectedTagIds.value.toMutableSet()
        if (current.contains(tagId)) {
            current.remove(tagId)
        } else {
            current.add(tagId)
        }
        _selectedTagIds.value = current
    }

    fun saveNote(title: String, content: String, onComplete: (Long) -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            val noteId = if (editingNoteId != null) {
                noteRepository.updateNote(
                    id = editingNoteId!!,
                    title = title,
                    content = content,
                    tagIds = _selectedTagIds.value.toList()
                )
                editingNoteId!!
            } else {
                noteRepository.createNote(
                    title = title,
                    content = content,
                    tagIds = _selectedTagIds.value.toList()
                )
            }
            _isSaving.value = false
            onComplete(noteId)
        }
    }

    fun deleteNote(onComplete: () -> Unit) {
        val noteId = editingNoteId ?: return
        viewModelScope.launch {
            _isDeleting.value = true
            noteRepository.softDeleteNote(noteId)
            _isDeleting.value = false
            onComplete()
        }
    }

    /**
     * 将 AI 生成的标签应用到当前笔记
     *
     * 流程：解析逗号分隔标签 → 查找已有/创建新标签 → 关联到笔记
     */
    fun applyAiTags(tagsString: String, onComplete: (addedCount: Int) -> Unit) {
        viewModelScope.launch {
            val tagNames = tagsString.split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() }

            val addedIds = mutableSetOf<Long>()
            for (name in tagNames) {
                try {
                    // 查找已有标签，不存在则创建
                    val existing = tagRepository.getTagByName(name)
                    val tagId = if (existing != null) {
                        existing.id
                    } else {
                        tagRepository.createTag(name)
                    }
                    addedIds.add(tagId)
                } catch (e: Exception) {
                    Log.w("NoteEditVM", "Failed to create tag: $name", e)
                }
            }

            // 合并到已选标签
            val current = _selectedTagIds.value.toMutableSet()
            current.addAll(addedIds)
            _selectedTagIds.value = current

            // 如果笔记已保存，立即写入数据库关联
            if (editingNoteId != null) {
                for (tagId in addedIds) {
                    try {
                        noteRepository.addTagToNote(editingNoteId!!, tagId)
                    } catch (e: Exception) {
                        Log.w("NoteEditVM", "Failed to link tag $tagId to note", e)
                    }
                }
            }

            onComplete(addedIds.size)
        }
    }
}
