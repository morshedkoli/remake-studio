package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "youtube_videos")
data class YouTubeVideo(
    @PrimaryKey val id: String,
    val url: String,
    val videoId: String?,
    val title: String,
    val thumbnailUrl: String,
    val channelName: String?,
    val folderId: String?,
    val status: String,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
