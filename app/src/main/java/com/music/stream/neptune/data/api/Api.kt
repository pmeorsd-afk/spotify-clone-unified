package com.music.stream.neptune.data.api

import android.content.Context
import android.util.Log
import com.metrolist.spotify.Spotify
import com.music.stream.neptune.data.entity.AlbumsModel
import com.music.stream.neptune.data.entity.ArtistsModel
import com.music.stream.neptune.data.entity.SongsModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class Api(private val context: Context) {
    private val TAG = "SpotifyApi"

    // Process-level caching
    private var cachedAlbums: List<AlbumsModel>? = null
    private var cachedArtists: List<ArtistsModel>? = null
    private var cachedSongs: List<SongsModel>? = null

    init {
        // Any initialization
    }

    private suspend fun ensureAuth(): Boolean {
        return SpotifyTokenProvider.ensureToken(context) != null
    }

    private fun buildPlayKey(spotifyTrackId: String, title: String, artist: String): String =
        "spotify:track:$spotifyTrackId|$title|$artist"

    suspend fun getAlbums(): Flow<Response<List<AlbumsModel>>> = flow {
        emit(Response.Loading())
        if (cachedAlbums != null) {
            emit(Response.Success(cachedAlbums!!))
            return@flow
        }
        try {
            if (!ensureAuth()) {
                Log.w(TAG, "Auth failed or missing sp_dc cookie")
            }
            val result = Spotify.newReleases(limit = 20)
            val items = result.getOrThrow().albums?.items.orEmpty()
            val albums = items.map { it ->
                AlbumsModel(
                    id = it.id.hashCode(),
                    artists = it.artists.joinToString(", ") { artist -> artist.name },
                    coverUri = it.images.maxByOrNull { img -> img.width ?: 0 }?.url ?: "",
                    name = it.name,
                    time = it.releaseDate ?: "",
                    spotifyAlbumId = it.id
                )
            }
            cachedAlbums = albums
            emit(Response.Success(albums))
        } catch (e: Exception) {
            emit(Response.Error(e.message ?: "Unknown error"))
        }
    }

    suspend fun getArtists(): Flow<Response<List<ArtistsModel>>> = flow {
        emit(Response.Loading())
        if (cachedArtists != null) {
            emit(Response.Success(cachedArtists!!))
            return@flow
        }
        try {
            if (!ensureAuth()) {
                Log.w(TAG, "Auth failed or missing sp_dc cookie")
            }
            val result = Spotify.topArtists(limit = 20)
            val artists = result.getOrThrow().items.map { it ->
                ArtistsModel(
                    name = it.name,
                    coverUri = it.images.maxByOrNull { img -> img.width ?: 0 }?.url ?: "",
                    id = it.id
                )
            }
            cachedArtists = artists
            emit(Response.Success(artists))
        } catch (e: Exception) {
            emit(Response.Error(e.message ?: "Unknown error"))
        }
    }

    suspend fun getSongs(): Flow<Response<List<SongsModel>>> = flow {
        emit(Response.Loading())
        if (cachedSongs != null) {
            emit(Response.Success(cachedSongs!!))
            return@flow
        }
        try {
            if (!ensureAuth()) {
                Log.w(TAG, "Auth failed or missing sp_dc cookie")
            }
            val result = Spotify.topTracks(limit = 20)
            val songs = result.getOrThrow().items.map { it ->
                val artistName = it.artists.firstOrNull()?.name ?: ""
                SongsModel(
                    id = it.id.hashCode(),
                    title = it.name,
                    album = it.album?.name ?: "",
                    singer = artistName,
                    coverUri = it.album?.images?.maxByOrNull { img -> img.width ?: 0 }?.url ?: "",
                    url = buildPlayKey(it.id, it.name, artistName),
                    spotifyTrackId = it.id,
                    explicit = false,
                    durationMs = it.durationMs.toLong()
                )
            }
            cachedSongs = songs
            emit(Response.Success(songs))
        } catch (e: Exception) {
            emit(Response.Error(e.message ?: "Unknown error"))
        }
    }

    suspend fun searchTracks(query: String): Flow<Response<List<SongsModel>>> = flow {
        emit(Response.Loading())
        try {
            if (!ensureAuth()) {
                Log.w(TAG, "Auth failed or missing sp_dc cookie")
            }
            val result = Spotify.search(query, listOf("track"), limit = 20)
            val items = result.getOrThrow().tracks?.items.orEmpty()
            val songs = items.map { it ->
                val artistName = it.artists.firstOrNull()?.name ?: ""
                SongsModel(
                    id = it.id.hashCode(),
                    title = it.name,
                    album = it.album?.name ?: "",
                    singer = artistName,
                    coverUri = it.album?.images?.maxByOrNull { img -> img.width ?: 0 }?.url ?: "",
                    url = buildPlayKey(it.id, it.name, artistName),
                    spotifyTrackId = it.id,
                    explicit = false,
                    durationMs = it.durationMs.toLong()
                )
            }
            emit(Response.Success(songs))
        } catch (e: Exception) {
            emit(Response.Error(e.message ?: "Unknown error"))
        }
    }

    suspend fun getAlbumSongs(albumName: String): Flow<Response<List<SongsModel>>> = flow {
        emit(Response.Loading())
        try {
            if (!ensureAuth()) {
                Log.w(TAG, "Auth failed or missing sp_dc cookie")
            }
            val searchResult = Spotify.search(albumName, listOf("album"), limit = 1)
            val albumId = searchResult.getOrThrow().albums?.items?.firstOrNull()?.id
            if (albumId == null) {
                emit(Response.Error("Album not found"))
                return@flow
            }
            val albumData = Spotify.album(albumId).getOrThrow()
            val coverUri = albumData.images.maxByOrNull { img -> img.width ?: 0 }?.url ?: ""
            val items = albumData.tracks?.items.orEmpty()
            val songs = items.map { it ->
                val artistName = it.artists.firstOrNull()?.name ?: ""
                SongsModel(
                    id = it.id.hashCode(),
                    title = it.name,
                    album = albumData.name,
                    singer = artistName,
                    coverUri = coverUri,
                    url = buildPlayKey(it.id, it.name, artistName),
                    spotifyTrackId = it.id,
                    explicit = false,
                    durationMs = it.durationMs.toLong()
                )
            }
            emit(Response.Success(songs))
        } catch (e: Exception) {
            emit(Response.Error(e.message ?: "Unknown error"))
        }
    }

    suspend fun getArtistSongs(artistName: String): Flow<Response<List<SongsModel>>> = flow {
        emit(Response.Loading())
        try {
            if (!ensureAuth()) {
                Log.w(TAG, "Auth failed or missing sp_dc cookie")
            }
            val searchResult = Spotify.search(artistName, listOf("artist"), limit = 1)
            val artistId = searchResult.getOrThrow().artists?.items?.firstOrNull()?.id
            if (artistId == null) {
                emit(Response.Error("Artist not found"))
                return@flow
            }
            val tracksResponse = Spotify.artistTopTracks(artistId).getOrThrow()
            val songs = tracksResponse.tracks.map { it ->
                val artName = it.artists.firstOrNull()?.name ?: ""
                SongsModel(
                    id = it.id.hashCode(),
                    title = it.name,
                    album = it.album?.name ?: "",
                    singer = artName,
                    coverUri = it.album?.images?.maxByOrNull { img -> img.width ?: 0 }?.url ?: "",
                    url = buildPlayKey(it.id, it.name, artName),
                    spotifyTrackId = it.id,
                    explicit = false,
                    durationMs = it.durationMs.toLong()
                )
            }
            emit(Response.Success(songs))
        } catch (e: Exception) {
            emit(Response.Error(e.message ?: "Unknown error"))
        }
    }
}