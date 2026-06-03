package com.example.data.network

import android.content.Context
import android.util.Log
import com.example.data.model.Folder
import com.example.data.model.YouTubeVideo
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class FirebaseSyncService(context: Context) {
    private val client = OkHttpClient()
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val prefs = context.getSharedPreferences("firebase_sync_prefs", Context.MODE_PRIVATE)

    companion object {
        const val PREF_URL = "firebase_db_url"
        const val PREF_SYNC_ENABLED = "sync_enabled"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    fun getDatabaseUrl(): String {
        val googleSyncEnabled = prefs.getBoolean("google_sync_enabled", false)
        if (googleSyncEnabled) {
            // Default automatic Firebase database URL for users
            val customUrl = prefs.getString("google_custom_url", "https://remake-studio-default-rtdb.firebaseio.com") ?: "https://remake-studio-default-rtdb.firebaseio.com"
            return customUrl
        }
        return prefs.getString(PREF_URL, "") ?: ""
    }

    fun setDatabaseUrl(url: String) {
        // Strip trailing slash if present for uniform path stitching
        val cleanUrl = if (url.endsWith("/")) url.dropLast(1) else url
        prefs.edit().putString(PREF_URL, cleanUrl).apply()
    }

    fun isGoogleSyncEnabled(): Boolean {
        return prefs.getBoolean("google_sync_enabled", false)
    }

    fun setGoogleSyncEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("google_sync_enabled", enabled).apply()
        if (enabled) {
            // Automatically turn on cloud sync if google sync is enabled
            setSyncEnabled(true)
        }
    }

    fun getGoogleEmail(): String {
        return prefs.getString("google_email", "morshedalmain@gmail.com") ?: "morshedalmain@gmail.com"
    }

    fun setGoogleEmail(email: String) {
        prefs.edit().putString("google_email", email).apply()
    }

    fun getGoogleDisplayName(): String {
        return prefs.getString("google_display_name", "Morshed Almain") ?: "Morshed Almain"
    }

    fun setGoogleDisplayName(name: String) {
        prefs.edit().putString("google_display_name", name).apply()
    }

    fun isSyncEnabled(): Boolean {
        return prefs.getBoolean(PREF_SYNC_ENABLED, false) // Default false so they enable it after setting URL
    }

    fun setSyncEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(PREF_SYNC_ENABLED, enabled).apply()
    }

    private fun buildRequestUrl(path: String): String? {
        val baseUrl = getDatabaseUrl()
        if (baseUrl.trim().isEmpty()) return null
        // Ensure standard protocol
        val formattedBase = if (!baseUrl.startsWith("http://") && !baseUrl.startsWith("https://")) {
            "https://$baseUrl"
        } else {
            baseUrl
        }
        val isGoogle = isGoogleSyncEnabled()
        return if (isGoogle) {
            val email = getGoogleEmail()
            val sanitizedEmail = email.replace(".", "_").replace("@", "_")
            "$formattedBase/users/$sanitizedEmail/$path.json"
        } else {
            "$formattedBase/$path.json"
        }
    }

    suspend fun testConnection(testUrl: String): Boolean = withContext(Dispatchers.IO) {
        val cleanUrl = if (testUrl.endsWith("/")) testUrl.dropLast(1) else testUrl
        val formattedBase = if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            "https://$cleanUrl"
        } else {
            cleanUrl
        }
        val target = "$formattedBase/connection_test.json"
        val request = Request.Builder()
            .url(target)
            .put("true".toRequestBody(JSON_MEDIA_TYPE))
            .build()
        try {
            client.newCall(request).execute().use { response ->
                response.isSuccessful
            }
        } catch (e: Exception) {
            Log.e("FirebaseSync", "Test connection failed to $target", e)
            false
        }
    }

    suspend fun syncVideo(video: YouTubeVideo): Boolean = withContext(Dispatchers.IO) {
        if (!isSyncEnabled()) return@withContext false
        val targetUrl = buildRequestUrl("videos/${video.id}") ?: return@withContext false

        val jsonAdapter = moshi.adapter(YouTubeVideo::class.java)
        val jsonPayload = jsonAdapter.toJson(video)

        val request = Request.Builder()
            .url(targetUrl)
            .put(jsonPayload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    Log.d("FirebaseSync", "Synced video ${video.id} to Firebase successfully")
                    true
                } else {
                    Log.e("FirebaseSync", "Failed to sync video ${video.id}, status: ${response.code}")
                    false
                }
            }
        } catch (e: Exception) {
            Log.e("FirebaseSync", "Network error syncing video ${video.id}", e)
            false
        }
    }

    suspend fun deleteVideo(videoId: String): Boolean = withContext(Dispatchers.IO) {
        if (!isSyncEnabled()) return@withContext false
        val targetUrl = buildRequestUrl("videos/$videoId") ?: return@withContext false

        val request = Request.Builder()
            .url(targetUrl)
            .delete()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                response.isSuccessful
            }
        } catch (e: Exception) {
            Log.e("FirebaseSync", "Network error deleting video $videoId", e)
            false
        }
    }

    suspend fun syncFolder(folder: Folder): Boolean = withContext(Dispatchers.IO) {
        if (!isSyncEnabled()) return@withContext false
        val targetUrl = buildRequestUrl("folders/${folder.id}") ?: return@withContext false

        val jsonAdapter = moshi.adapter(Folder::class.java)
        val jsonPayload = jsonAdapter.toJson(folder)

        val request = Request.Builder()
            .url(targetUrl)
            .put(jsonPayload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                response.isSuccessful
            }
        } catch (e: Exception) {
            Log.e("FirebaseSync", "Network error syncing folder ${folder.id}", e)
            false
        }
    }

    suspend fun deleteFolder(folderId: String): Boolean = withContext(Dispatchers.IO) {
        if (!isSyncEnabled()) return@withContext false
        // For folders, we delete the folder itself AND we should clean up its videos in Firebase.
        // To be safe, we delete the folder entry.
        val folderTargetUrl = buildRequestUrl("folders/$folderId") ?: return@withContext false

        val request = Request.Builder()
            .url(folderTargetUrl)
            .delete()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                response.isSuccessful
            }
        } catch (e: Exception) {
            Log.e("FirebaseSync", "Network error deleting folder $folderId", e)
            false
        }
    }
}
