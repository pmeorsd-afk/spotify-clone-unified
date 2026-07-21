package com.music.stream.neptune.data.stream

import com.metrolist.flac.FlacAudioResolver
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.SongItem
import com.metrolist.innertube.models.YouTubeClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AudioStreamResolver @Inject constructor(
    private val flacResolver: FlacAudioResolver
) {

    var enableFlacQuality: Boolean = false

    suspend fun resolveStreamUrl(title: String, artist: String, spotifyTrackId: String? = null): String? = withContext(Dispatchers.IO) {
        // 1. Try FLAC resolution if enabled and spotifyTrackId is present
        if (enableFlacQuality && !spotifyTrackId.isNullOrEmpty()) {
            val flacUrl = flacResolver.resolveFlacStreamUrl(spotifyTrackId)
            if (!flacUrl.isNullOrEmpty()) {
                return@withContext flacUrl
            }
        }

        // 2. Resolve YouTube Music audio stream via InnerTube
        try {
            val searchQuery = "$title $artist".trim()
            val searchResult = YouTube.search(query = searchQuery, filter = YouTube.SearchFilter.FILTER_SONG).getOrNull()
            val firstSong = searchResult?.items?.firstOrNull { it is SongItem } as? SongItem

            val videoId = firstSong?.id

            if (videoId != null) {
                val playerResponse = YouTube.player(videoId, client = YouTubeClient.WEB_REMIX).getOrNull()
                val format = playerResponse?.streamingData?.adaptiveFormats
                    ?.filter { it.mimeType.startsWith("audio") }
                    ?.maxByOrNull { it.bitrate ?: 0 }

                val directUrl = format?.url ?: playerResponse?.streamingData?.formats?.firstOrNull()?.url
                if (directUrl != null) {
                    return@withContext directUrl
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        null
    }
}
