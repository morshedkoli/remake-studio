package com.example.data.network

import android.util.Log
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.Request
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.regex.Pattern

data class YouTubeMetadata(
    val title: String,
    val thumbnailUrl: String,
    val authorName: String?
)

object YouTubeMetadataService {
    private val client = OkHttpClient()
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()

    // Regex patterns for YouTube video ids
    private val videoIdPatterns = listOf(
        Pattern.compile("(?<=watch\\?v=|/videos/|embed/|shorts/)[^#&?]*"),
        Pattern.compile("(?<=youtu.be/)[^#&?]*")
    )

    fun extractVideoId(url: String): String? {
        for (pattern in videoIdPatterns) {
            val matcher = pattern.matcher(url)
            if (matcher.find()) {
                val id = matcher.group()
                if (id.length == 11) {
                    return id
                }
            }
        }
        // Fallback for general text or if query parameters are different
        val uri = android.net.Uri.parse(url)
        val vParam = uri.getQueryParameter("v")
        if (vParam != null && vParam.length == 11) {
            return vParam
        }
        return null
    }

    suspend fun fetchMetadata(url: String): YouTubeMetadata = withContext(Dispatchers.IO) {
        val videoId = extractVideoId(url)
        val defaultThumbnail = if (videoId != null) {
            "https://img.youtube.com/vi/$videoId/hqdefault.jpg"
        } else {
            "https://images.unsplash.com/photo-1611162617213-7d7a39e9b1d7?w=500" // video placeholder
        }

        val cleanUrl = if (videoId != null) "https://www.youtube.com/watch?v=$videoId" else url

        // We use the oembed endpoint to get title and high-res details
        val oEmbedUrl = "https://www.youtube.com/oembed?url=${android.net.Uri.encode(cleanUrl)}&format=json"

        val request = Request.Builder()
            .url(oEmbedUrl)
            .header("User-Agent", "Mozilla/5.0")
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w("MetadataService", "Failed to fetch metadata, HTTP: ${response.code}")
                    return@withContext YouTubeMetadata(
                        title = "YouTube Video (${videoId ?: "Link"})",
                        thumbnailUrl = defaultThumbnail,
                        authorName = "Unknown Creator"
                    )
                }

                val bodyString = response.body?.string() ?: throw IOException("Empty response body")
                val jsonAdapter = moshi.adapter(Map::class.java)
                val jsonMap = jsonAdapter.fromJson(bodyString)

                val title = jsonMap?.get("title")?.toString() ?: "YouTube Video"
                val author = jsonMap?.get("author_name")?.toString() ?: "Unknown Creator"
                // Prefer high res if available, or fall back to oembed thumbnail
                val oembedThumb = jsonMap?.get("thumbnail_url")?.toString() ?: defaultThumbnail

                YouTubeMetadata(
                    title = title,
                    thumbnailUrl = oembedThumb,
                    authorName = author
                )
            }
        } catch (e: Exception) {
            Log.e("MetadataService", "Error reading YouTube metadata", e)
            YouTubeMetadata(
                title = "YouTube Video (${videoId ?: "Link"})",
                thumbnailUrl = defaultThumbnail,
                authorName = "Unknown Creator"
            )
        }
    }
}
