package com.noteai.app.data.db.dao

import androidx.room.*
import androidx.sqlite.db.SupportSQLiteQuery
import com.noteai.app.data.db.entity.NoteEntity
import com.noteai.app.data.db.entity.NoteTagCrossRef
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {

    @Query("SELECT * FROM notes WHERE is_deleted = 0 ORDER BY updated_at DESC")
    fun getAllNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id AND is_deleted = 0")
    suspend fun getNoteById(id: Long): NoteEntity?

    @Query("""
        SELECT n.* FROM notes n
        INNER JOIN note_tag_cross_ref nt ON n.id = nt.note_id
        WHERE nt.tag_id = :tagId AND n.is_deleted = 0
        ORDER BY n.updated_at DESC
    """)
    fun getNotesByTag(tagId: Long): Flow<List<NoteEntity>>

    @Query("""
        SELECT * FROM notes
        WHERE is_deleted = 0 AND (title LIKE '%' || :query || '%' OR content LIKE '%' || :query || '%')
        ORDER BY updated_at DESC
    """)
    fun searchNotes(query: String): Flow<List<NoteEntity>>

    @RawQuery
    suspend fun searchNotesFts(query: SupportSQLiteQuery): List<NoteEntity>

    @Insert
    suspend fun insertNote(note: NoteEntity): Long

    @Update
    suspend fun updateNote(note: NoteEntity)

    @Query("UPDATE notes SET is_deleted = 1, updated_at = :updatedAt WHERE id = :id")
    suspend fun softDeleteNote(id: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE notes SET is_deleted = 0, updated_at = :updatedAt WHERE id = :id")
    suspend fun restoreNote(id: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM notes WHERE id IN (:ids)")
    suspend fun deleteNotesByIds(ids: List<Long>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNoteTagCrossRef(crossRef: NoteTagCrossRef)

    @Query("DELETE FROM note_tag_cross_ref WHERE note_id = :noteId")
    suspend fun deleteNoteTagCrossRefs(noteId: Long)

    @Query("DELETE FROM note_tag_cross_ref WHERE note_id = :noteId AND tag_id = :tagId")
    suspend fun deleteNoteTagCrossRef(noteId: Long, tagId: Long)

    @Query("SELECT tag_id FROM note_tag_cross_ref WHERE note_id = :noteId")
    suspend fun getTagIdsForNote(noteId: Long): List<Long>

    @Query("SELECT COUNT(*) FROM notes WHERE is_deleted = 0")
    fun getNoteCount(): Flow<Int>
}
