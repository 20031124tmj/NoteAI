package com.noteai.app.data.repository

import androidx.sqlite.db.SimpleSQLiteQuery
import com.noteai.app.data.db.dao.TagDao
import com.noteai.app.data.db.entity.TagEntity
import com.noteai.app.data.model.Tag
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class TagRepository(private val tagDao: TagDao) {

    fun getAllTags(): Flow<List<Tag>> {
        return tagDao.getAllTags().map { entities -> entities.map { it.toModel() } }
    }

    suspend fun getTagById(id: Long): Tag? = tagDao.getTagById(id)?.toModel()

    suspend fun getTagByName(name: String): Tag? = tagDao.getTagByName(name)?.toModel()

    fun searchTags(query: String): Flow<List<Tag>> {
        return tagDao.searchTags(query).map { entities -> entities.map { it.toModel() } }
    }

    fun searchTagsFts(query: String): Flow<List<Tag>> {
        val sql = """
            SELECT t.* FROM tags t
            INNER JOIN tags_fts fts ON t.id = fts.rowid
            WHERE tags_fts MATCH ?
            ORDER BY bm25(tags_fts)
        """.trimIndent()
        val rawQuery = SimpleSQLiteQuery(sql, arrayOf(query.trim()))
        return flow {
            try {
                val results = tagDao.searchTagsFts(rawQuery)
                emit(results.map { it.toModel() })
            } catch (e: Exception) {
                tagDao.searchTags(query).collect { emit(it.map { entity -> entity.toModel() }) }
            }
        }
    }

    fun getTagsForNote(noteId: Long): Flow<List<Tag>> {
        return tagDao.getTagsForNote(noteId).map { entities -> entities.map { it.toModel() } }
    }

    suspend fun createTag(name: String, color: String = "#6200EE"): Long {
        return tagDao.insertTag(TagEntity(name = name, color = color))
    }

    suspend fun updateTag(id: Long, name: String, color: String) {
        val existing = tagDao.getTagById(id) ?: return
        tagDao.updateTag(existing.copy(name = name, color = color))
    }

    suspend fun deleteTag(id: Long) {
        val existing = tagDao.getTagById(id) ?: return
        tagDao.deleteTag(existing)
    }

    suspend fun batchDeleteTags(ids: List<Long>) { tagDao.deleteTagsByIds(ids) }

    private fun TagEntity.toModel() = Tag(id=id, name=name, color=color)
}
