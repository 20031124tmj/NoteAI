package com.noteai.app.ui.search

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.noteai.app.NoteAIApplication
import com.noteai.app.data.model.Note
import com.noteai.app.data.model.Tag
import com.noteai.app.data.repository.NoteRepository
import com.noteai.app.data.repository.TagRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.launch

/**
 * 搜索 ViewModel
 *
 * 设计要点：
 * 1. 防抖搜索：用户连续输入时 300ms 防抖，避免频繁数据库查询
 * 2. FTS5 优先 + LIKE 降级：FTS5 索引命中时走全文搜索，失败时自动降级到 LIKE
 * 3. 并行搜索：笔记和标签并行搜索，互不阻塞
 * 4. 搜索状态管理：loading / empty / results 三态切换
 */
@OptIn(FlowPreview::class)
class SearchViewModel(application: Application) : AndroidViewModel(application) {

    private val noteRepository: NoteRepository
    private val tagRepository: TagRepository

    init {
        val database = (application as NoteAIApplication).database
        noteRepository = NoteRepository(database.noteDao(), database.tagDao())
        tagRepository = TagRepository(database.tagDao())
    }

    // ─── 搜索输入 ──────────────────────────────
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    // ─── 搜索结果 ──────────────────────────────
    private val _searchResults = MutableStateFlow<List<Note>>(emptyList())
    val searchResults: StateFlow<List<Note>> = _searchResults.asStateFlow()

    private val _tagResults = MutableStateFlow<List<Tag>>(emptyList())
    val tagResults: StateFlow<List<Tag>> = _tagResults.asStateFlow()

    // ─── 搜索状态 ──────────────────────────────
    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _hasSearched = MutableStateFlow(false)
    val hasSearched: StateFlow<Boolean> = _hasSearched.asStateFlow()

    // ─── FTS5 可用标志 ──────────────────────────
    private var fts5Available = true

    init {
        // 防抖搜索：300ms 延迟 + 去重
        viewModelScope.launch {
            _searchQuery
                .debounce(SEARCH_DEBOUNCE_MS)
                .distinctUntilChanged()
                .collect { query ->
                    if (query.isBlank()) {
                        _searchResults.value = emptyList()
                        _tagResults.value = emptyList()
                        _isSearching.value = false
                        _hasSearched.value = false
                    } else {
                        performSearch(query)
                    }
                }
        }
    }

    fun updateQuery(query: String) {
        _searchQuery.value = query
        if (query.isNotBlank()) {
            _isSearching.value = true
            _hasSearched.value = true
        }
    }

    /**
     * 执行搜索
     *
     * 策略：FTS5 优先 → 失败降级到 LIKE
     * 并行搜索笔记和标签，提高响应速度
     */
    private fun performSearch(query: String) {
        viewModelScope.launch {
            _isSearching.value = true

            // 并行搜索笔记和标签
            launch { searchNotes(query) }
            launch { searchTags(query) }

            _isSearching.value = false
        }
    }

    /**
     * 搜索笔记：FTS5 优先，LIKE 降级
     */
    private suspend fun searchNotes(query: String) {
        try {
            if (fts5Available) {
                noteRepository.searchNotesFts(query).collect { _searchResults.value = it }
            } else {
                noteRepository.searchNotes(query).collect { _searchResults.value = it }
            }
        } catch (e: Exception) {
            // FTS5 不可用时标记并降级
            fts5Available = false
            try {
                noteRepository.searchNotes(query).collect { _searchResults.value = it }
            } catch (e2: Exception) {
                _searchResults.value = emptyList()
            }
        }
    }

    /**
     * 搜索标签：FTS5 优先，LIKE 降级
     */
    private suspend fun searchTags(query: String) {
        try {
            if (fts5Available) {
                tagRepository.searchTagsFts(query).collect { _tagResults.value = it }
            } else {
                tagRepository.searchTags(query).collect { _tagResults.value = it }
            }
        } catch (e: Exception) {
            fts5Available = false
            try {
                tagRepository.searchTags(query).collect { _tagResults.value = it }
            } catch (e2: Exception) {
                _tagResults.value = emptyList()
            }
        }
    }

    companion object {
        private const val SEARCH_DEBOUNCE_MS = 300L
    }
}
