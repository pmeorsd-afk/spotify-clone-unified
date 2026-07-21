package com.music.stream.neptune.di

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.metrolist.flac.FlacAudioResolver
import com.music.stream.neptune.data.stream.AudioStreamResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object SongPlayer {
    private var player: ExoPlayer? = null
    val audioStreamResolver = AudioStreamResolver(FlacAudioResolver())

    fun playSong(song: String, context: Context, title: String = "", singer: String = "") {
        if (player == null) {
            player = ExoPlayer.Builder(context).build()
        }

        if (song.startsWith("http://") || song.startsWith("https://") && song.contains("googlevideo.com")) {
            startPlayback(song)
        } else {
            CoroutineScope(Dispatchers.IO).launch {
                val resolvedUrl = audioStreamResolver.resolveStreamUrl(
                    title = title,
                    artist = singer,
                    spotifyTrackId = if (song.length in 15..30 && !song.contains(" ")) song else null
                )
                withContext(Dispatchers.Main) {
                    if (resolvedUrl != null) {
                        startPlayback(resolvedUrl)
                    } else if (song.startsWith("http")) {
                        startPlayback(song)
                    }
                }
            }
        }
    }

    private fun startPlayback(url: String) {
        player?.let { p ->
            val mediaItem = MediaItem.fromUri(url)
            p.setMediaItem(mediaItem)
            p.prepare()
            p.playWhenReady = true
        }
    }

    fun isPlaying(): Boolean {
        return player?.isPlaying ?: false
    }

    fun play() {
        player?.play()
    }

    fun pause() {
        player?.playWhenReady = false
    }

    fun stop() {
        player?.stop()
    }

    fun seekTo(position: Long) {
        player?.seekTo(position)
    }

    fun release() {
        player?.release()
        player = null
    }

    fun getDuration(): Long {
        return player?.duration ?: 0L
    }

    fun getCurrentPosition(): Long {
        return player?.currentPosition ?: 0L
    }

    fun isPrepared(): Boolean {
        val playerState = player?.playbackState
        return playerState != null && playerState != ExoPlayer.STATE_IDLE && playerState != ExoPlayer.STATE_ENDED
    }
}
