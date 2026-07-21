package com.music.stream.neptune.di

import android.content.Context
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.music.stream.neptune.data.stream.AudioStreamResolver
import kotlinx.coroutines.*
import java.util.concurrent.ConcurrentHashMap

object SongPlayer {
    private const val TAG = "SongPlayer"
    private var player: ExoPlayer? = null
    val audioStreamResolver = AudioStreamResolver()
    private var currentResolveJob: Job? = null
    private val streamCache = ConcurrentHashMap<String, String>()

    fun buildSpotifyPlayQuery(spotifyTrackId: String, title: String, artist: String): String =
        "spotify:track:$spotifyTrackId|$title|$artist"

    private fun parsePlayKey(url: String): Triple<String?, String, String> {
        // Returns (spotifyTrackId, title, artist)
        if (url.startsWith("spotify:track:")) {
            val afterPrefix = url.removePrefix("spotify:track:")
            val parts = afterPrefix.split("|")
            val trackId = parts.getOrNull(0) ?: ""
            val title = parts.getOrNull(1) ?: ""
            val artist = parts.getOrNull(2) ?: ""
            return Triple(trackId, title, artist)
        }
        return Triple(null, "", "")
    }

    fun playSong(url: String, context: Context) {
        // Cancel previous resolution
        currentResolveJob?.cancel()

        // Direct URL (already resolved or googlevideo)
        if (url.startsWith("http://") || url.startsWith("https://")) {
            if (url.contains("googlevideo.com") || url.contains("googleusercontent.com")) {
                startPlayback(url, context)
                return
            }
        }

        // Check cache first
        val cached = streamCache[url]
        if (cached != null) {
            startPlayback(cached, context)
            return
        }

        // Parse structured play key
        val (trackId, title, artist) = parsePlayKey(url)

        if (title.isBlank() && artist.isBlank() && trackId.isNullOrBlank()) {
            // Can't resolve without metadata
            Log.w(TAG, "Cannot resolve: no title/artist/trackId in url: $url")
            if (url.startsWith("http")) {
                startPlayback(url, context)
            }
            return
        }

        currentResolveJob = CoroutineScope(Dispatchers.IO).launch {
            try {
                val resolvedUrl = audioStreamResolver.resolveStreamUrl(
                    title = title,
                    artist = artist,
                    spotifyTrackId = trackId
                )
                if (resolvedUrl != null) {
                    streamCache[url] = resolvedUrl
                    withContext(Dispatchers.Main) {
                        if (isActive) {
                            startPlayback(resolvedUrl, context)
                        }
                    }
                } else {
                    Log.w(TAG, "Resolution failed for: $title - $artist")
                }
            } catch (e: CancellationException) {
                // Expected when user taps another song
            } catch (t: Throwable) {
                Log.e(TAG, "Error resolving stream: ${t.message}")
            }
        }
    }

    private fun startPlayback(url: String, context: Context) {
        try {
            ensurePlayer(context)
            player?.let { p ->
                val mediaItem = MediaItem.fromUri(url)
                p.setMediaItem(mediaItem)
                p.prepare()
                p.playWhenReady = true
            }
        } catch (t: Throwable) {
            Log.e(TAG, "startPlayback error: ${t.message}")
        }
    }

    private fun ensurePlayer(context: Context) {
        if (player == null) {
            val dataSourceFactory = DefaultHttpDataSource.Factory()
                .setUserAgent("Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36")
                .setDefaultRequestProperties(mapOf(
                    "Referer" to "https://music.youtube.com/",
                    "Origin" to "https://music.youtube.com"
                ))
            val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
            player = ExoPlayer.Builder(context.applicationContext)
                .setMediaSourceFactory(mediaSourceFactory)
                .build()
        }
    }

    fun prefetchList(urls: List<String>, context: Context, count: Int = 3) {
        CoroutineScope(Dispatchers.IO).launch {
            urls.take(count).forEach { url ->
                if (streamCache.containsKey(url)) return@forEach
                val (trackId, title, artist) = parsePlayKey(url)
                if (title.isNotBlank() || artist.isNotBlank()) {
                    try {
                        val resolved = audioStreamResolver.resolveStreamUrl(title, artist, trackId)
                        if (resolved != null) {
                            streamCache[url] = resolved
                        }
                    } catch (_: Exception) {}
                }
            }
        }
    }

    fun isPlaying(): Boolean = player?.isPlaying ?: false
    fun play() { player?.play() }
    fun pause() { player?.playWhenReady = false }
    fun stop() { player?.stop() }
    fun seekTo(position: Long) { player?.seekTo(position) }
    fun release() { player?.release(); player = null }
    fun getDuration(): Long = player?.duration ?: 0L
    fun getCurrentPosition(): Long = player?.currentPosition ?: 0L
    fun isPrepared(): Boolean {
        val s = player?.playbackState
        return s != null && s != ExoPlayer.STATE_IDLE && s != ExoPlayer.STATE_ENDED
    }
}
