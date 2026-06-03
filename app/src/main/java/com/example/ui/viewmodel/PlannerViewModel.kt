package com.example.ui.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.database.AppDatabase
import com.example.data.model.Folder
import com.example.data.model.YouTubeVideo
import com.example.data.network.FirebaseSyncService
import com.example.data.network.YouTubeMetadataService
import com.example.data.repository.VideoRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.regex.Pattern

sealed interface ShareIntentState {
    object Idle : ShareIntentState
    data class Intercepted(val url: String) : ShareIntentState
    object LoadingMetadata : ShareIntentState
    data class MetadataFetched(
        val url: String, 
        val title: String, 
        val thumbnail: String, 
        val channelName: String?
    ) : ShareIntentState
    data class Success(val message: String) : ShareIntentState
    data class Error(val error: String) : ShareIntentState
}

class PlannerViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val syncService = FirebaseSyncService(application)
    val repository = VideoRepository(db.folderDao(), db.youtubeVideoDao(), syncService)

    // UI state listings
    val rawFolders: StateFlow<List<Folder>> = repository.allFolders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val rawVideos: StateFlow<List<YouTubeVideo>> = repository.allVideos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Selected folder filter card (null mean "All")
    private val _selectedFolderId = MutableStateFlow<String?>(null)
    val selectedFolderId: StateFlow<String?> = _selectedFolderId.asStateFlow()

    // Search queries
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    // Status filter
    private val _selectedStatus = MutableStateFlow<String?>(null)
    val selectedStatus: StateFlow<String?> = _selectedStatus.asStateFlow()

    // Filtered Video Listings (Combining filters)
    val filteredVideos: StateFlow<List<YouTubeVideo>> = combine(
        rawVideos,
        selectedFolderId,
        searchQuery,
        selectedStatus
    ) { videos, folderId, query, status ->
        videos.filter { video ->
            val matchFolder = folderId == null || video.folderId == folderId
            val matchQuery = query.isEmpty() || 
                    video.title.contains(query, ignoreCase = true) || 
                    (video.channelName?.contains(query, ignoreCase = true) ?: false)
            val matchStatus = status == null || video.status.equals(status, ignoreCase = true)
            matchFolder && matchQuery && matchStatus
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Share integration flow
    private val _shareState = MutableStateFlow<ShareIntentState>(ShareIntentState.Idle)
    val shareState: StateFlow<ShareIntentState> = _shareState.asStateFlow()

    // Firebase states
    private val _firebaseUrl = MutableStateFlow(syncService.getDatabaseUrl())
    val firebaseUrl: StateFlow<String> = _firebaseUrl.asStateFlow()

    private val _syncEnabled = MutableStateFlow(syncService.isSyncEnabled())
    val syncEnabled: StateFlow<Boolean> = _syncEnabled.asStateFlow()

    private val _googleSyncEnabled = MutableStateFlow(syncService.isGoogleSyncEnabled())
    val googleSyncEnabled: StateFlow<Boolean> = _googleSyncEnabled.asStateFlow()

    private val _googleEmail = MutableStateFlow(syncService.getGoogleEmail())
    val googleEmail: StateFlow<String> = _googleEmail.asStateFlow()

    private val _googleDisplayName = MutableStateFlow(syncService.getGoogleDisplayName())
    val googleDisplayName: StateFlow<String> = _googleDisplayName.asStateFlow()

    private val _isTestingConnection = MutableStateFlow(false)
    val isTestingConnection: StateFlow<Boolean> = _isTestingConnection.asStateFlow()

    private val _testConnectionResult = MutableStateFlow<Boolean?>(null)
    val testConnectionResult: StateFlow<Boolean?> = _testConnectionResult.asStateFlow()

    init {
        // Pre-create initial default folders if folders are completely empty for a premium out-of-box experience!
        viewModelScope.launch {
            rawFolders.take(2).collect { folders ->
                if (folders.isEmpty()) {
                    repository.addFolder("Tech Reviews", "#FF3B30") // YouTube Red
                    repository.addFolder("Video Essays", "#FF9500") // Warm Orange
                    repository.addFolder("Tutorials", "#34C759") // Green
                    repository.addFolder("Shorts", "#007AFF") // Blue
                }
            }
        }
    }

    // Filter mutators
    fun setFolderFilter(folderId: String?) {
        _selectedFolderId.value = folderId
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setStatusFilter(status: String?) {
        _selectedStatus.value = status
    }

    // Database Actions
    fun createFolder(name: String, colorHex: String) {
        viewModelScope.launch {
            repository.addFolder(name, colorHex)
        }
    }

    fun deleteFolder(folder: Folder) {
        viewModelScope.launch {
            if (_selectedFolderId.value == folder.id) {
                _selectedFolderId.value = null
            }
            repository.deleteFolder(folder)
        }
    }

    fun updateVideoStatus(video: YouTubeVideo, newStatus: String) {
        viewModelScope.launch {
            repository.updateVideoStatus(video.id, newStatus)
        }
    }

    fun deleteVideo(video: YouTubeVideo) {
        viewModelScope.launch {
            repository.deleteVideo(video)
        }
    }

    fun saveVideoNotes(video: YouTubeVideo, notes: String) {
        viewModelScope.launch {
            repository.updateVideo(video.copy(notes = notes))
        }
    }

    // Share url handler
    fun handleSharedText(sharedText: String) {
        val extractedUrl = extractUrl(sharedText)
        if (extractedUrl != null) {
            _shareState.value = ShareIntentState.Intercepted(extractedUrl)
            fetchSharedMetadata(extractedUrl)
        } else {
            _shareState.value = ShareIntentState.Error("No valid YouTube link found in shared text.")
        }
    }

    private fun extractUrl(text: String): String? {
        val pattern = Pattern.compile("https?://[^\\s]+")
        val matcher = pattern.matcher(text)
        if (matcher.find()) {
            val url = matcher.group()
            if (url.contains("youtube.com") || url.contains("youtu.be")) {
                return url
            }
        }
        return null
    }

    private fun fetchSharedMetadata(url: String) {
        viewModelScope.launch {
            _shareState.value = ShareIntentState.LoadingMetadata
            try {
                val metadata = YouTubeMetadataService.fetchMetadata(url)
                _shareState.value = ShareIntentState.MetadataFetched(
                    url = url,
                    title = metadata.title,
                    thumbnail = metadata.thumbnailUrl,
                    channelName = metadata.authorName
                )
            } catch (e: Exception) {
                _shareState.value = ShareIntentState.Error("Failed to fetch video details: ${e.localizedMessage}")
            }
        }
    }

    fun saveSharedVideo(url: String, title: String, thumbnail: String, channel: String?, folderId: String?, status: String) {
        viewModelScope.launch {
            _shareState.value = ShareIntentState.LoadingMetadata
            try {
                val videoId = YouTubeMetadataService.extractVideoId(url)
                val newVideo = YouTubeVideo(
                    id = java.util.UUID.randomUUID().toString(),
                    url = url,
                    videoId = videoId,
                    title = title,
                    thumbnailUrl = thumbnail,
                    channelName = channel,
                    folderId = folderId,
                    status = status,
                    notes = "",
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis()
                )
                repository.insertVideoDirect(newVideo)
                _shareState.value = ShareIntentState.Success("Video added successfully!")
            } catch (e: Exception) {
                _shareState.value = ShareIntentState.Error("Could not save video: ${e.localizedMessage}")
            }
        }
    }

    fun dismissShareState() {
        _shareState.value = ShareIntentState.Idle
    }

    // Manual add
    fun addVideoManual(url: String, folderId: String?, status: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val res = repository.addVideo(url, folderId, status)
            if (res.isSuccess) {
                onResult(true, "Video added to queue")
            } else {
                onResult(false, res.exceptionOrNull()?.localizedMessage ?: "Error adding video")
            }
        }
    }

    // Firebase state edits
    fun updateFirebaseUrl(url: String) {
        syncService.setDatabaseUrl(url)
        _firebaseUrl.value = syncService.getDatabaseUrl()
    }

    fun updateSyncEnabled(enabled: Boolean) {
        syncService.setSyncEnabled(enabled)
        _syncEnabled.value = syncService.isSyncEnabled()
        if (enabled) {
            // Silently run a full sync
            repository.forceSyncAll { }
        }
    }

    fun updateGoogleSyncEnabled(enabled: Boolean) {
        syncService.setGoogleSyncEnabled(enabled)
        _googleSyncEnabled.value = syncService.isGoogleSyncEnabled()
        _syncEnabled.value = syncService.isSyncEnabled()
        // Refresh base url dynamically
        _firebaseUrl.value = syncService.getDatabaseUrl()
        if (enabled) {
            // Force a backup sync automatically!
            repository.forceSyncAll { }
        }
    }

    fun updateGoogleProfile(email: String, name: String) {
        syncService.setGoogleEmail(email)
        syncService.setGoogleDisplayName(name)
        _googleEmail.value = syncService.getGoogleEmail()
        _googleDisplayName.value = syncService.getGoogleDisplayName()
        _firebaseUrl.value = syncService.getDatabaseUrl()
    }

    fun testFirebaseConnection(testUrl: String) {
        viewModelScope.launch {
            _isTestingConnection.value = true
            _testConnectionResult.value = null
            val success = syncService.testConnection(testUrl)
            _testConnectionResult.value = success
            _isTestingConnection.value = false
        }
    }

    fun resetConnectionResult() {
        _testConnectionResult.value = null
    }

    fun manualForceSync(onComplete: (Boolean) -> Unit) {
        repository.forceSyncAll(onComplete)
    }
}

class PlannerViewModelFactory(private val application: Application) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(PlannerViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return PlannerViewModel(application) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
