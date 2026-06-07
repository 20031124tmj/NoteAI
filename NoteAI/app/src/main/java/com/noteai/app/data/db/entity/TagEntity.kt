package com.noteai.app.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tags")
data class TagEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val color: String = "#6200EE",
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)
