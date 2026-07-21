package com.music.stream.neptune.data.spotify

import com.metrolist.spotify.Spotify
import com.music.stream.neptune.data.api.Response
import com.music.stream.neptune.data.entity.AlbumsModel
import com.music.stream.neptune.data.entity.ArtistsModel
import com.music.stream.neptune.data.entity.SongsModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SpotifyRepository @Inject constructor(
    private val authManager: SpotifyAuthManager
) {

    fun getUserPlaylists(): Flow<Response<List<AlbumsModel>>> = flow {
        emit(Response.Loading())
        try {
            if (Spotify.accessToken == null) {
                authManager.refreshSpotifyToken()
            }

            val playlistsResult = Spotify.myPlaylists().getOrNull()
            if (playlistsResult != null) {
                val albums = playlistsResult.items.mapIndexed { index, playlist ->
                    AlbumsModel(
                        id = index + 1,
                        artists = playlist.owner?.displayName ?: "Spotify User",
                        coverUri = playlist.images.firstOrNull()?.url ?: "",
                        name = playlist.name,
                        time = "${playlist.tracks?.total ?: 0} tracks"
                    )
                }
                emit(Response.Success(albums))
            } else {
                emit(Response.Error("Failed to load Spotify playlists"))
            }
        } catch (e: Exception) {
            emit(Response.Error(e.localizedMessage ?: "Error loading playlists"))
        }
    }

    fun getLikedSongs(): Flow<Response<List<SongsModel>>> = flow {
        emit(Response.Loading())
        try {
            if (Spotify.accessToken == null) {
                authManager.refreshSpotifyToken()
            }

            val savedTracksResult = Spotify.likedSongs().getOrNull()
            if (savedTracksResult != null) {
                val songs = savedTracksResult.items.mapIndexed { index, savedTrack ->
                    val track = savedTrack.track
                    SongsModel(
                        id = index + 1,
                        title = track.name,
                        album = track.album?.name ?: "Single",
                        singer = track.artists.joinToString(", ") { it.name },
                        coverUri = track.album?.images?.firstOrNull()?.url ?: "",
                        url = track.id
                    )
                }
                emit(Response.Success(songs))
            } else {
                emit(Response.Error("Failed to fetch Liked Songs"))
            }
        } catch (e: Exception) {
            emit(Response.Error(e.localizedMessage ?: "Error fetching Liked Songs"))
        }
    }

    fun searchSongs(query: String): Flow<Response<List<SongsModel>>> = flow {
        emit(Response.Loading())
        try {
            val searchResult = Spotify.search(query).getOrNull()
            val tracksList = searchResult?.tracks?.items
            if (tracksList != null) {
                val songs = tracksList.mapIndexed { index, track ->
                    SongsModel(
                        id = index + 1,
                        title = track.name,
                        album = track.album?.name ?: "",
                        singer = track.artists.joinToString(", ") { it.name },
                        coverUri = track.album?.images?.firstOrNull()?.url ?: "",
                        url = track.id
                    )
                }
                emit(Response.Success(songs))
            } else {
                emit(Response.Error("No search results found"))
            }
        } catch (e: Exception) {
            emit(Response.Error(e.localizedMessage ?: "Search failed"))
        }
    }
}
