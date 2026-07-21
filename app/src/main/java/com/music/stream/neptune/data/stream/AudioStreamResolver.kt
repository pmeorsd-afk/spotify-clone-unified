package com.music.stream.neptune.data.stream

import android.content.Context
import android.net.ConnectivityManager
import android.util.Log
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.SongItem
import com.metrolist.music.constants.AudioQuality
import com.metrolist.music.utils.YTPlayerUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AudioStreamResolver(private val context: Context) {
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

            val songItem = searchResult?.items?.filterIsInstance<SongItem>()?.firstOrNull()
            var videoId = songItem?.id

            if (videoId == null) {
                // Try searching general videos if song search yielded no results
                val videoResult = YouTube.search(
                    query = searchQuery,
                    filter = YouTube.SearchFilter.FILTER_VIDEO
                ).getOrNull()
                videoId = videoResult?.items?.filterIsInstance<SongItem>()?.firstOrNull()?.id
            }

            if (videoId == null) {
                Log.w(TAG, "No YouTube video ID found for: $searchQuery")
                return@withContext null
            }

            Log.d(TAG, "Found videoId: $videoId, resolving via YTPlayerUtils...")
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

            val playbackResult = YTPlayerUtils.playerResponseForPlayback(
                videoId = videoId,
                audioQuality = AudioQuality.HIGH,
                connectivityManager = cm
            ).getOrNull()

            if (playbackResult != null && playbackResult.streamUrl.isNotBlank()) {
                Log.d(TAG, "Successfully resolved stream URL via YTPlayerUtils for $videoId")
                return@withContext playbackResult.streamUrl
            }

            Log.e(TAG, "YTPlayerUtils failed to return streamUrl for $videoId")
            null
        } catch (t: Throwable) {
            Log.e(TAG, "AudioStreamResolver exception: ${t.message}", t)
            null
        }
    }
}
