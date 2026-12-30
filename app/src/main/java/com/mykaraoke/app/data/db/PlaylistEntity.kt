package com.mykaraoke.app.data.db

data class PlaylistEntity(
    val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val sourceUrl: String? = null
)
