package com.noteai.app.data.db.dao

import androidx.room.*
import androidx.sqlite.db.SupportSQLiteQuery
import com.noteai.app.data.db.entity.TagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {

    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun getAllTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags WHERE id = :id")
    suspend fun getTagById(id: Long): TagEntity?

    @Query("SELECT * FROM tags WHERE name = :name LIMIT 1")
    suspend fun getTagByName(name: String): TagEntity?

    @Query("SELECT * FROM tags WHERE name LIKE '%' || :query || '%' ORDER BY name ASC")
    fun searchTags(query: String): Flow<List<TagEntity>>

    @RawQuery
    suspend fun searchTagsFts(query: SupportSQLiteQuery): List<TagEntity>

    @Insert
    suspend fun insertTag(tag: TagEntity): Long

    @Update
    suspend fun updateTag(tag: TagEntity)

    @Delete
    suspend fun deleteTag(tag: TagEntity)

    @Query("DELETE FROM tags WHERE id IN (:ids)")
    suspend fun deleteTagsByIds(ids: List<Long>)

    @Query("""
        SELECT t.* FROM tags t
        INNER JOIN note_tag_cross_ref nt ON t.id = nt.tag_id
        WHERE nt.note_id = :noteId
        ORDER BY t.name ASC
    """)
    fun getTagsForNote(noteId: Long): Flow<List<TagEntity>>

    @Query("SELECT COUNT(*) FROM tags")
    fun getTagCount(): Flow<Int>
}
