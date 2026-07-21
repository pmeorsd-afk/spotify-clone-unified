package com.music.stream.neptune.data.api

import android.content.Context
import android.util.Log
import com.metrolist.spotify.Spotify
import com.metrolist.spotify.SpotifyAuth
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object SpotifyTokenProvider {
    private const val TAG = "SpotifyTokenProvider"
    private val mutex = Mutex()
    private var expiresAtMs: Long = 0L

    suspend fun ensureToken(context: Context): Boolean = mutex.withLock {
        val now = System.currentTimeMillis()
        if (Spotify.accessToken != null && now < expiresAtMs - 60_000L) {
            return@withLock true
        }
        val spDc = SpotifySession.getSpDc(context)
        if (spDc.isNullOrBlank()) {
            Log.w(TAG, "No sp_dc cookie set — Spotify data unavailable")
            return@withLock false
        }
        return@withLock try {
            val tokenResult = SpotifyAuth.fetchAccessToken(spDc)
            val token = tokenResult.getOrNull()
            if (token != null && token.accessToken.isNotBlank()) {
                Spotify.accessToken = token.accessToken
                expiresAtMs = token.accessTokenExpirationTimestampMs
                Log.d(TAG, "Spotify token refreshed successfully")
                true
            } else {
                Log.w(TAG, "Failed to fetch Spotify token (result was null or empty)")
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch Spotify token: ${e.message}")
            false
        }
    }

    fun clearToken() {
        expiresAtMs = 0L
        Spotify.accessToken = null
    }
}
