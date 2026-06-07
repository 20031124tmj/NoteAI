package com.noteai.app.ui.note

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.noteai.app.NoteAIApplication
import com.noteai.app.data.db.entity.NoteEntity
import com.noteai.app.data.model.Note
import com.noteai.app.data.model.Tag
import com.noteai.app.data.repository.NoteRepository
import com.noteai.app.data.repository.TagRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class NoteViewModel(application: Application) : AndroidViewModel(application) {

    private val noteRepository: NoteRepository
    private val tagRepository: TagRepository

    init {
        val database = (application as NoteAIApplication).database
        noteRepository = NoteRepository(database.noteDao(), database.tagDao())
        tagRepository = TagRepository(database.tagDao())
    }

    private val _notes = MutableStateFlow<List<Note>>(emptyList())
    val notes: StateFlow<List<Note>> = _notes.asStateFlow()

    private val _selectedNoteIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedNoteIds: StateFlow<Set<Long>> = _selectedNoteIds.asStateFlow()

    private val _isMultiSelectMode = MutableStateFlow(false)
    val isMultiSelectMode: StateFlow<Boolean> = _isMultiSelectMode.asStateFlow()

    private val _currentFilterTagId = MutableStateFlow<Long?>(null)
    val currentFilterTagId: StateFlow<Long?> = _currentFilterTagId.asStateFlow()

    private val _allTags = MutableStateFlow<List<Tag>>(emptyList())
    val allTags: StateFlow<List<Tag>> = _allTags.asStateFlow()

    init {
        loadAllNotes()
        loadTags()
    }

    private fun loadTags() {
        viewModelScope.launch {
            tagRepository.getAllTags().collect { _allTags.value = it }
        }
    }

    fun loadAllNotes() {
        _currentFilterTagId.value = null
        viewModelScope.launch {
            noteRepository.getAllNotes().collect { _notes.value = it }
        }
    }

    fun loadNotesByTag(tagId: Long) {
        _currentFilterTagId.value = tagId
        viewModelScope.launch {
            noteRepository.getNotesByTag(tagId).collect { _notes.value = it }
        }
    }

    fun softDeleteNote(id: Long) {
        viewModelScope.launch {
            noteRepository.softDeleteNote(id)
        }
    }

    fun restoreNote(id: Long) {
        viewModelScope.launch {
            noteRepository.restoreNote(id)
        }
    }

    fun batchDeleteSelectedNotes() {
        viewModelScope.launch {
            noteRepository.batchDeleteNotes(_selectedNoteIds.value.toList())
            exitMultiSelectMode()
        }
    }

    fun toggleNoteSelection(id: Long) {
        val current = _selectedNoteIds.value.toMutableSet()
        if (current.contains(id)) {
            current.remove(id)
        } else {
            current.add(id)
        }
        _selectedNoteIds.value = current
        if (current.isEmpty()) {
            _isMultiSelectMode.value = false
        }
    }

    fun enterMultiSelectMode(firstId: Long) {
        _isMultiSelectMode.value = true
        _selectedNoteIds.value = setOf(firstId)
    }

    fun exitMultiSelectMode() {
        _isMultiSelectMode.value = false
        _selectedNoteIds.value = emptySet()
    }
}
