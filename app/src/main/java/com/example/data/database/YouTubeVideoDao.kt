package com.example.data.database

import androidx.room.*
import com.example.data.model.YouTubeVideo
import kotlinx.coroutines.flow.Flow

@Dao
interface YouTubeVideoDao {
    @Query("SELECT * FROM youtube_videos ORDER BY createdAt DESC")
    fun getAllVideos(): Flow<List<YouTubeVideo>>

    @Query("SELECT * FROM youtube_videos WHERE folderId = :folderId ORDER BY createdAt DESC")
    fun getVideosByFolder(folderId: String): Flow<List<YouTubeVideo>>

    @Query("SELECT * FROM youtube_videos WHERE id = :id")
    suspend fun getVideoById(id: String): YouTubeVideo?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideo(video: YouTubeVideo)

    @Update
    suspend fun updateVideo(video: YouTubeVideo)

    @Delete
    suspend fun deleteVideo(video: YouTubeVideo)

    @Query("DELETE FROM youtube_videos WHERE folderId = :folderId")
    suspend fun deleteVideosByFolder(folderId: String)
}
