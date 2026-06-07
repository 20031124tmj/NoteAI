package com.noteai.app.ui.tag

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.noteai.app.NoteAIApplication
import com.noteai.app.data.model.Tag
import com.noteai.app.data.repository.TagRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class TagViewModel(application: Application) : AndroidViewModel(application) {

    private val tagRepository: TagRepository

    init {
        val database = (application as NoteAIApplication).database
        tagRepository = TagRepository(database.tagDao())
    }

    private val _tags = MutableStateFlow<List<Tag>>(emptyList())
    val tags: StateFlow<List<Tag>> = _tags.asStateFlow()

    private val _selectedTagIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedTagIds: StateFlow<Set<Long>> = _selectedTagIds.asStateFlow()

    private val _isMultiSelectMode = MutableStateFlow(false)
    val isMultiSelectMode: StateFlow<Boolean> = _isMultiSelectMode.asStateFlow()

    init {
        loadTags()
    }

    private fun loadTags() {
        viewModelScope.launch {
            tagRepository.getAllTags().collect { _tags.value = it }
        }
    }

    fun createTag(name: String, color: String = "#6200EE") {
        viewModelScope.launch {
            tagRepository.createTag(name, color)
        }
    }

    fun updateTag(id: Long, name: String, color: String) {
        viewModelScope.launch {
            tagRepository.updateTag(id, name, color)
        }
    }

    fun deleteTag(id: Long) {
        viewModelScope.launch {
            tagRepository.deleteTag(id)
        }
    }

    fun batchDeleteSelectedTags() {
        viewModelScope.launch {
            tagRepository.batchDeleteTags(_selectedTagIds.value.toList())
            exitMultiSelectMode()
        }
    }

    fun toggleTagSelection(id: Long) {
        val current = _selectedTagIds.value.toMutableSet()
        if (current.contains(id)) {
            current.remove(id)
        } else {
            current.add(id)
        }
        _selectedTagIds.value = current
        if (current.isEmpty()) {
            _isMultiSelectMode.value = false
        }
    }

    fun enterMultiSelectMode(firstId: Long) {
        _isMultiSelectMode.value = true
        _selectedTagIds.value = setOf(firstId)
    }

    fun exitMultiSelectMode() {
        _isMultiSelectMode.value = false
        _selectedTagIds.value = emptySet()
    }
}
