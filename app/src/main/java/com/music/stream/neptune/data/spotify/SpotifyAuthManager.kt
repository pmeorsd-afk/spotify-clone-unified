package com.music.stream.neptune.data.spotify

import android.content.Context
import com.metrolist.spotify.Spotify
import com.metrolist.spotify.SpotifyAuth
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SpotifyAuthManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs = context.getSharedPreferences("spotify_auth_prefs", Context.MODE_PRIVATE)

    private val _isLoggedIn = MutableStateFlow(false)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _userDisplayName = MutableStateFlow<String?>(null)
    val userDisplayName: StateFlow<String?> = _userDisplayName.asStateFlow()

    init {
        val savedSpDc = getSpDcCookie()
        if (!savedSpDc.isNullOrEmpty()) {
            _isLoggedIn.value = true
            CoroutineScope(Dispatchers.IO).launch {
                refreshSpotifyToken(savedSpDc)
            }
        }
    }

    fun saveSpDcCookie(spDc: String) {
        prefs.edit().putString("sp_dc", spDc).apply()
        _isLoggedIn.value = true
        CoroutineScope(Dispatchers.IO).launch {
            refreshSpotifyToken(spDc)
        }
    }

    fun getSpDcCookie(): String? {
        return prefs.getString("sp_dc", null)
    }

    suspend fun refreshSpotifyToken(spDc: String = getSpDcCookie() ?: ""): Boolean {
        if (spDc.isBlank()) return false
        return try {
            val result = SpotifyAuth.fetchAccessToken(spDc)
            result.getOrNull()?.let { token ->
                Spotify.accessToken = token.accessToken
                _isLoggedIn.value = true
                true
            } ?: run {
                _isLoggedIn.value = false
                false
            }
        } catch (e: Exception) {
            e.printStackTrace()
            _isLoggedIn.value = false
            false
        }
    }

    fun logout() {
        prefs.edit().clear().apply()
        Spotify.accessToken = null
        _isLoggedIn.value = false
        _userDisplayName.value = null
    }
}
