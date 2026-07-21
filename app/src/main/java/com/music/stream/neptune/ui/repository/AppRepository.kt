package com.music.stream.neptune.ui.repository

import com.music.stream.neptune.data.api.Api
import com.music.stream.neptune.data.api.Response
import com.music.stream.neptune.data.entity.AlbumsModel
import com.music.stream.neptune.data.entity.ArtistsModel
import com.music.stream.neptune.data.entity.SongsModel
import com.music.stream.neptune.data.spotify.SpotifyAuthManager
import com.music.stream.neptune.data.spotify.SpotifyRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class AppRepository @Inject constructor(
    private val api: Api,
    private val spotifyRepository: SpotifyRepository,
    private val spotifyAuthManager: SpotifyAuthManager
) {

    suspend fun provideAlbums(): Flow<Response<List<AlbumsModel>>> {
        return if (spotifyAuthManager.isLoggedIn.value) {
            spotifyRepository.getUserPlaylists()
        } else {
            api.getAlbums()
        }
    }

    suspend fun provideArtists(): Flow<Response<List<ArtistsModel>>> {
        return api.getArtists()
    }

    suspend fun provideSongs(): Flow<Response<List<SongsModel>>> {
        return if (spotifyAuthManager.isLoggedIn.value) {
            spotifyRepository.getLikedSongs()
        } else {
            api.getSongs()
        }
    }

    suspend fun searchSongs(query: String): Flow<Response<List<SongsModel>>> {
        return if (spotifyAuthManager.isLoggedIn.value) {
            spotifyRepository.searchSongs(query)
        } else {
            api.getSongs()
        }
    }
}