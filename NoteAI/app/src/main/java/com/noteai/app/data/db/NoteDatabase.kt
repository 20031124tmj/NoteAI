package com.noteai.app.data.db

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.noteai.app.data.db.dao.NoteDao
import com.noteai.app.data.db.dao.TagDao
import com.noteai.app.data.db.entity.NoteEntity
import com.noteai.app.data.db.entity.NoteTagCrossRef
import com.noteai.app.data.db.entity.TagEntity

@Database(
    entities = [
        NoteEntity::class,
        TagEntity::class,
        NoteTagCrossRef::class
    ],
    version = 4,
    exportSchema = false
)
abstract class NoteDatabase : RoomDatabase() {

    abstract fun noteDao(): NoteDao
    abstract fun tagDao(): TagDao

    companion object {
        private const val TAG = "NoteDatabase"

        @Volatile
        private var INSTANCE: NoteDatabase? = null

        fun getInstance(context: Context): NoteDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    NoteDatabase::class.java,
                    "noteai_database"
                )
                    .fallbackToDestructiveMigration()
                    .addCallback(object : RoomDatabase.Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            createFtsTables(db)
                        }

                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            ensureFtsTables(db)
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private fun createFtsTables(db: SupportSQLiteDatabase) {
            try {
                db.execSQL(
                    "CREATE VIRTUAL TABLE IF NOT EXISTS notes_fts " +
                            "USING fts5(title, content, content='notes', content_rowid='id')"
                )
                db.execSQL(
                    "CREATE VIRTUAL TABLE IF NOT EXISTS tags_fts " +
                            "USING fts5(name, content='tags', content_rowid='id')"
                )

                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS notes_fts_insert AFTER INSERT ON notes BEGIN " +
                            "INSERT INTO notes_fts(rowid, title, content) VALUES (new.id, new.title, new.content); END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS notes_fts_update AFTER UPDATE ON notes BEGIN " +
                            "INSERT INTO notes_fts(notes_fts, rowid, title, content) VALUES('delete', old.id, old.title, old.content); " +
                            "INSERT INTO notes_fts(rowid, title, content) VALUES (new.id, new.title, new.content); END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS notes_fts_delete AFTER DELETE ON notes BEGIN " +
                            "INSERT INTO notes_fts(notes_fts, rowid, title, content) VALUES('delete', old.id, old.title, old.content); END"
                )

                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS tags_fts_insert AFTER INSERT ON tags BEGIN " +
                            "INSERT INTO tags_fts(rowid, name) VALUES (new.id, new.name); END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS tags_fts_update AFTER UPDATE ON tags BEGIN " +
                            "INSERT INTO tags_fts(tags_fts, rowid, name) VALUES('delete', old.id, old.name); " +
                            "INSERT INTO tags_fts(rowid, name) VALUES (new.id, new.name); END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS tags_fts_delete AFTER DELETE ON tags BEGIN " +
                            "INSERT INTO tags_fts(tags_fts, rowid, name) VALUES('delete', old.id, old.name); END"
                )

                db.execSQL("INSERT INTO notes_fts(rowid, title, content) SELECT id, title, content FROM notes WHERE is_deleted = 0")
                db.execSQL("INSERT INTO tags_fts(rowid, name) SELECT id, name FROM tags")

                Log.d(TAG, "FTS5 tables and triggers created successfully")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to create FTS5 tables, full-text search will use LIKE fallback", e)
            }
        }

        private fun ensureFtsTables(db: SupportSQLiteDatabase) {
            try {
                val cursor = db.query(
                    "SELECT name FROM sqlite_master WHERE type='table' AND name='notes_fts'",
                    emptyArray<Any>()
                )
                val exists = cursor.count > 0
                cursor.close()
                if (!exists) {
                    createFtsTables(db)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to ensure FTS5 tables", e)
            }
        }
    }
}
