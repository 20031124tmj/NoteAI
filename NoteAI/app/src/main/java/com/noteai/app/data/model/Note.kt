package com.noteai.app.data.model

data class Note(
    val id: Long,
    val title: String,
    val content: String,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean,
    val tags: List<Tag> = emptyList()
)
