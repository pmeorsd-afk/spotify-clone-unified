package com.music.stream.neptune.data.stream

import android.util.Log
import com.metrolist.innertube.NewPipeExtractor
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.SongItem
import com.metrolist.innertube.models.YouTubeClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AudioStreamResolver {
    companion object {
        private const val TAG = "AudioStreamResolver"
    }

    suspend fun resolveStreamUrl(
        title: String,
        artist: String,
        spotifyTrackId: String? = null
    ): String? = withContext(Dispatchers.IO) {
        try {
            val searchQuery = "$title $artist".trim()
            if (searchQuery.isBlank()) {
                Log.w(TAG, "Empty search query")
                return@withContext null
            }

            Log.d(TAG, "Searching YouTube Music for: $searchQuery")
            val searchResult = YouTube.search(
                query = searchQuery,
                filter = YouTube.SearchFilter.FILTER_SONG
            ).getOrNull()

            val firstSong = searchResult?.items?.firstOrNull { it is SongItem } as? SongItem
            val videoId = firstSong?.id

            if (videoId == null) {
                Log.w(TAG, "No YouTube video found for: $searchQuery")
                return@withContext null
            }

            Log.d(TAG, "Found video: $videoId, resolving stream...")

            // Try 1: Direct player response
            val playerResponse = YouTube.player(
                videoId,
                client = YouTubeClient.WEB_REMIX
            ).getOrNull()

            if (playerResponse != null) {
                // Try direct URL from best audio format
                val audioFormat = playerResponse.streamingData?.adaptiveFormats
                    ?.filter { it.mimeType.startsWith("audio") }
                    ?.maxByOrNull { it.bitrate ?: 0 }

                val directUrl = audioFormat?.url ?: playerResponse.streamingData?.formats?.firstOrNull()?.url
                if (directUrl != null) {
                    Log.d(TAG, "Got direct URL for $videoId")
                    return@withContext directUrl
                }

                // Try NewPipe deobfuscation for signatureCipher
                if (audioFormat?.signatureCipher != null) {
                    Log.d(TAG, "Trying NewPipe cipher deobfuscation for $videoId")
                    try {
                        val deobfuscatedUrl = NewPipeExtractor.getStreamUrl(audioFormat, videoId)
                        if (deobfuscatedUrl != null) {
                            Log.d(TAG, "NewPipe deobfuscated URL for $videoId")
                            return@withContext deobfuscatedUrl
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "NewPipe getStreamUrl failed: ${e.message}")
                    }
                }
            }

            // Try 2: Full NewPipe extraction as last resort
            try {
                Log.d(TAG, "Trying full NewPipe extraction for $videoId")
                val streams = NewPipeExtractor.newPipePlayer(videoId)
                // Prefer audio itags (140=m4a 128kbps, 251=opus 160kbps, 141=m4a 256kbps)
                val audioItags = listOf(141, 251, 140, 250, 249, 139)
                for (itag in audioItags) {
                    val match = streams.find { it.first == itag }
                    if (match != null) {
                        Log.d(TAG, "Got NewPipe stream URL for $videoId (itag=$itag)")
                        return@withContext match.second
                    }
                }
                // Fall back to any audio stream
                val anyAudio = streams.firstOrNull()
                if (anyAudio != null) {
                    Log.d(TAG, "Got NewPipe fallback stream for $videoId")
                    return@withContext anyAudio.second
                }
            } catch (e: Exception) {
                Log.w(TAG, "Full NewPipe extraction failed: ${e.message}")
            }

            Log.e(TAG, "All resolution methods failed for $videoId")
            null
        } catch (e: Exception) {
            Log.e(TAG, "resolveStreamUrl error: ${e.message}")
            null
        }
    }
}
