package com.noteai.app.data.repository

import androidx.sqlite.db.SimpleSQLiteQuery
import com.noteai.app.data.db.dao.NoteDao
import com.noteai.app.data.db.dao.TagDao
import com.noteai.app.data.db.entity.NoteEntity
import com.noteai.app.data.db.entity.NoteTagCrossRef
import com.noteai.app.data.db.entity.TagEntity
import com.noteai.app.data.model.Note
import com.noteai.app.data.model.Tag
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class NoteRepository(
    private val noteDao: NoteDao,
    private val tagDao: TagDao
) {

    fun getAllNotes(): Flow<List<Note>> {
        return noteDao.getAllNotes().map { entities ->
            entities.map { it.toModel() }
        }
    }

    suspend fun getNoteById(id: Long): Note? {
        return noteDao.getNoteById(id)?.toModel()
    }

    suspend fun getTagsForNote(noteId: Long): List<Tag> {
        val tagIds = noteDao.getTagIdsForNote(noteId)
        return tagIds.mapNotNull { tagId -> tagDao.getTagById(tagId)?.let { it.toTagModel() } }
    }

    fun getNotesByTag(tagId: Long): Flow<List<Note>> {
        return noteDao.getNotesByTag(tagId).map { entities ->
            entities.map { it.toModel() }
        }
    }

    fun searchNotes(query: String): Flow<List<Note>> {
        return noteDao.searchNotes(query).map { entities ->
            entities.map { it.toModel() }
        }
    }

    fun searchNotesFts(query: String): Flow<List<Note>> {
        val ftsQuery = buildFtsQuery(query)
        val sql = """
            SELECT n.* FROM notes n
            INNER JOIN notes_fts fts ON n.id = fts.rowid
            WHERE notes_fts MATCH ? AND n.is_deleted = 0
            ORDER BY bm25(notes_fts)
        """.trimIndent()
        val rawQuery = SimpleSQLiteQuery(sql, arrayOf(ftsQuery))
        return flow {
            try {
                val results = noteDao.searchNotesFts(rawQuery)
                emit(results.map { it.toModel() })
            } catch (e: Exception) {
                noteDao.searchNotes(query).collect { emit(it.map { entity -> entity.toModel() }) }
            }
        }
    }

    private fun buildFtsQuery(query: String): String {
        val terms = query.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return if (terms.size > 1) terms.joinToString(" AND ") else query.trim()
    }

    suspend fun createNote(title: String, content: String, tagIds: List<Long> = emptyList()): Long {
        val noteId = noteDao.insertNote(NoteEntity(title = title, content = content))
        tagIds.forEach { tagId ->
            noteDao.insertNoteTagCrossRef(NoteTagCrossRef(noteId = noteId, tagId = tagId))
        }
        return noteId
    }

    suspend fun updateNote(id: Long, title: String, content: String, tagIds: List<Long> = emptyList()) {
        val existing = noteDao.getNoteById(id) ?: return
        noteDao.updateNote(existing.copy(title = title, content = content, updatedAt = System.currentTimeMillis()))
        noteDao.deleteNoteTagCrossRefs(id)
        tagIds.forEach { tagId ->
            noteDao.insertNoteTagCrossRef(NoteTagCrossRef(noteId = id, tagId = tagId))
        }
    }

    suspend fun softDeleteNote(id: Long) { noteDao.softDeleteNote(id) }

    suspend fun restoreNote(id: Long) { noteDao.restoreNote(id) }

    suspend fun batchDeleteNotes(ids: List<Long>) { noteDao.deleteNotesByIds(ids) }

    suspend fun addTagToNote(noteId: Long, tagId: Long) {
        noteDao.insertNoteTagCrossRef(NoteTagCrossRef(noteId = noteId, tagId = tagId))
    }

    suspend fun removeTagFromNote(noteId: Long, tagId: Long) {
        noteDao.deleteNoteTagCrossRef(noteId, tagId)
    }

    private fun NoteEntity.toModel() = Note(id=id,title=title,content=content,createdAt=createdAt,updatedAt=updatedAt,isDeleted=isDeleted)
    private fun TagEntity.toTagModel() = Tag(id=id,name=name,color=color)
}
