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
    private var cachedToken: String? = null
    private var tokenExpiresAt: Long = 0L

    suspend fun ensureToken(context: Context): String? = mutex.withLock {
        // Return cached token if still valid (with 60s buffer)
        if (cachedToken != null && System.currentTimeMillis() < tokenExpiresAt - 60_000) {
            return@withLock cachedToken
        }

        val spDc = SpotifySession.getSpDc(context) ?: run {
            Log.w(TAG, "No sp_dc cookie stored")
            return@withLock null
        }
        val spKey = SpotifySession.getSpKey(context).orEmpty()

        return@withLock try {
            val tokenResult = SpotifyAuth.fetchAccessToken(spDc, spKey)
            val token = tokenResult.getOrThrow()
            cachedToken = token.accessToken
            tokenExpiresAt = token.accessTokenExpirationTimestampMs
            // Set the token on the Spotify API client
            Spotify.accessToken = token.accessToken
            Log.d(TAG, "Token refreshed, expires at ${tokenExpiresAt}")
            cachedToken
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch token: ${e.message}")
            cachedToken = null
            tokenExpiresAt = 0
            null
        }
    }

    fun clearToken() {
        cachedToken = null
        tokenExpiresAt = 0
        Spotify.accessToken = null
    }
}
