package com.example.data.repository

import com.example.data.database.FolderDao
import com.example.data.database.YouTubeVideoDao
import com.example.data.model.Folder
import com.example.data.model.YouTubeVideo
import com.example.data.network.FirebaseSyncService
import com.example.data.network.YouTubeMetadataService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.util.UUID

class VideoRepository(
    private val folderDao: FolderDao,
    private val videoDao: YouTubeVideoDao,
    val syncService: FirebaseSyncService
) {
    private val repositoryScope = CoroutineScope(Dispatchers.IO)

    // Flow listings
    val allFolders: Flow<List<Folder>> = folderDao.getAllFolders()
    val allVideos: Flow<List<YouTubeVideo>> = videoDao.getAllVideos()

    fun getVideosByFolder(folderId: String): Flow<List<YouTubeVideo>> {
        return videoDao.getVideosByFolder(folderId)
    }

    // Metadata extraction and insertion helper
    suspend fun addVideo(url: String, folderId: String?, initialStatus: String = "selected"): Result<YouTubeVideo> {
        try {
            val videoId = YouTubeMetadataService.extractVideoId(url)
            val metadata = YouTubeMetadataService.fetchMetadata(url)

            val newVideo = YouTubeVideo(
                id = UUID.randomUUID().toString(),
                url = url,
                videoId = videoId,
                title = metadata.title,
                thumbnailUrl = metadata.thumbnailUrl,
                channelName = metadata.authorName,
                folderId = folderId,
                status = initialStatus,
                notes = "",
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )

            videoDao.insertVideo(newVideo)
            triggerVideoSync(newVideo)
            return Result.success(newVideo)
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    suspend fun insertVideoDirect(video: YouTubeVideo) {
        videoDao.insertVideo(video)
        triggerVideoSync(video)
    }

    suspend fun updateVideo(video: YouTubeVideo) {
        val updated = video.copy(updatedAt = System.currentTimeMillis())
        videoDao.updateVideo(updated)
        triggerVideoSync(updated)
    }

    suspend fun deleteVideo(video: YouTubeVideo) {
        videoDao.deleteVideo(video)
        repositoryScope.launch {
            syncService.deleteVideo(video.id)
        }
    }

    suspend fun updateVideoStatus(videoId: String, newStatus: String) {
        val video = videoDao.getVideoById(videoId)
        if (video != null) {
            val updated = video.copy(status = newStatus, updatedAt = System.currentTimeMillis())
            videoDao.updateVideo(updated)
            triggerVideoSync(updated)
        }
    }

    suspend fun addFolder(name: String, colorHex: String): Folder {
        val newFolder = Folder(
            id = UUID.randomUUID().toString(),
            name = name,
            colorHex = colorHex,
            createdAt = System.currentTimeMillis()
        )
        folderDao.insertFolder(newFolder)
        triggerFolderSync(newFolder)
        return newFolder
    }

    suspend fun updateFolder(folder: Folder) {
        folderDao.updateFolder(folder)
        triggerFolderSync(folder)
    }

    suspend fun deleteFolder(folder: Folder) {
        // First delete videos inside this folder as per design
        videoDao.deleteVideosByFolder(folder.id)
        folderDao.deleteFolder(folder)
        
        repositoryScope.launch {
            syncService.deleteFolder(folder.id)
            // Note: videos inside the deleted folder in Firebase will technically remain but become uncategorized 
            // of folder association. If desired we can also query all videos and delete them in Firebase.
        }
    }

    // Silent background sync triggers
    private fun triggerVideoSync(video: YouTubeVideo) {
        repositoryScope.launch {
            if (syncService.isSyncEnabled()) {
                syncService.syncVideo(video)
            }
        }
    }

    private fun triggerFolderSync(folder: Folder) {
        repositoryScope.launch {
            if (syncService.isSyncEnabled()) {
                syncService.syncFolder(folder)
            }
        }
    }

    // Force full sync of all local data to Firebase
    fun forceSyncAll(onComplete: (Boolean) -> Unit) {
        repositoryScope.launch {
            if (!syncService.isSyncEnabled()) {
                onComplete(false)
                return@launch
            }
            try {
                // Read all current lists
                folderDao.getAllFolders().collect { folders ->
                    folders.forEach { syncService.syncFolder(it) }
                }
                videoDao.getAllVideos().collect { videos ->
                    videos.forEach { syncService.syncVideo(it) }
                }
                onComplete(true)
            } catch (e: Exception) {
                onComplete(false)
            }
        }
    }
}
