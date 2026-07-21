package com.music.stream.neptune.data.api

import android.content.Context
import android.util.Log
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.AlbumItem
import com.metrolist.innertube.models.ArtistItem
import com.metrolist.innertube.models.SongItem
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
        return SpotifyTokenProvider.ensureToken(context)
    }

    private fun buildPlayKey(spotifyTrackId: String, title: String, artist: String): String =
        "spotify:track:$spotifyTrackId|$title|$artist"

    suspend fun getAlbums(): Flow<Response<List<AlbumsModel>>> = flow {
        emit(Response.Loading())
        if (cachedAlbums != null) {
            emit(Response.Success(cachedAlbums!!))
            return@flow
        }
        // 1. Try Spotify new releases first
        try {
            if (ensureAuth()) {
                val result = Spotify.newReleases(limit = 20)
                val items = result.getOrNull()?.albums?.items.orEmpty()
                if (items.isNotEmpty()) {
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
                    return@flow
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Spotify newReleases failed: ${e.message}")
        }

        // 2. Fallback to YouTube Music albums
        try {
            val ytResult = YouTube.search("Top Albums", YouTube.SearchFilter.FILTER_ALBUM).getOrNull()
            val albums = ytResult?.items?.filterIsInstance<AlbumItem>()?.map { item ->
                AlbumsModel(
                    id = item.browseId.hashCode(),
                    artists = item.artists?.joinToString(", ") { it.name } ?: "",
                    coverUri = item.thumbnail ?: "",
                    name = item.title,
                    time = item.year?.toString() ?: "",
                    spotifyAlbumId = item.browseId
                )
            }.orEmpty()
            cachedAlbums = albums
            emit(Response.Success(albums))
        } catch (e: Exception) {
            Log.e(TAG, "YouTube albums fallback failed: ${e.message}")
            emit(Response.Error(e.message ?: "Failed to load albums"))
        }
    }

    suspend fun getArtists(): Flow<Response<List<ArtistsModel>>> = flow {
        emit(Response.Loading())
        if (cachedArtists != null) {
            emit(Response.Success(cachedArtists!!))
            return@flow
        }
        // 1. Try Spotify top artists first
        try {
            if (ensureAuth()) {
                val result = Spotify.topArtists(limit = 20)
                val items = result.getOrNull()?.items.orEmpty()
                if (items.isNotEmpty()) {
                    val artists = items.map { it ->
                        ArtistsModel(
                            name = it.name,
                            coverUri = it.images.maxByOrNull { img -> img.width ?: 0 }?.url ?: "",
                            id = it.id
                        )
                    }
                    cachedArtists = artists
                    emit(Response.Success(artists))
                    return@flow
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Spotify topArtists failed: ${e.message}")
        }

        // 2. Fallback to YouTube Music artists
        try {
            val ytResult = YouTube.search("Popular Artists", YouTube.SearchFilter.FILTER_ARTIST).getOrNull()
            val artists = ytResult?.items?.filterIsInstance<ArtistItem>()?.map { item ->
                ArtistsModel(
                    name = item.title,
                    coverUri = item.thumbnail ?: "",
                    id = item.browseId
                )
            }.orEmpty()
            cachedArtists = artists
            emit(Response.Success(artists))
        } catch (e: Exception) {
            Log.e(TAG, "YouTube artists fallback failed: ${e.message}")
            emit(Response.Error(e.message ?: "Failed to load artists"))
        }
    }

    suspend fun getSongs(): Flow<Response<List<SongsModel>>> = flow {
        emit(Response.Loading())
        if (cachedSongs != null) {
            emit(Response.Success(cachedSongs!!))
            return@flow
        }
        // 1. Try Spotify top tracks first
        try {
            if (ensureAuth()) {
                val result = Spotify.topTracks(limit = 20)
                val items = result.getOrNull()?.items.orEmpty()
                if (items.isNotEmpty()) {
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
                    cachedSongs = songs
                    emit(Response.Success(songs))
                    return@flow
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Spotify topTracks failed: ${e.message}")
        }

        // 2. Fallback to YouTube Music top hits
        try {
            val ytResult = YouTube.search("Top Hits 2026", YouTube.SearchFilter.FILTER_SONG).getOrNull()
            val songs = ytResult?.items?.filterIsInstance<SongItem>()?.map { song ->
                val artistName = song.artists?.joinToString(", ") { it.name } ?: ""
                SongsModel(
                    id = song.id.hashCode(),
                    title = song.title,
                    album = song.album?.name ?: "Single",
                    singer = artistName,
                    coverUri = song.thumbnail ?: "",
                    url = buildPlayKey(song.id, song.title, artistName),
                    spotifyTrackId = song.id,
                    explicit = song.explicit ?: false,
                    durationMs = song.duration?.toLong() ?: 0L
                )
            }.orEmpty()
            cachedSongs = songs
            emit(Response.Success(songs))
        } catch (e: Exception) {
            Log.e(TAG, "YouTube songs fallback failed: ${e.message}")
            emit(Response.Error(e.message ?: "Failed to load songs"))
        }
    }

    suspend fun searchTracks(query: String): Flow<Response<List<SongsModel>>> = flow {
        emit(Response.Loading())
        if (query.isBlank()) {
            emit(Response.Success(emptyList()))
            return@flow
        }

        // 1. Try Spotify search first if authenticated
        try {
            if (ensureAuth()) {
                val result = Spotify.search(query, listOf("track"), limit = 20)
                val items = result.getOrNull()?.tracks?.items.orEmpty()
                if (items.isNotEmpty()) {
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
                    return@flow
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Spotify search failed, falling back to YouTube: ${e.message}")
        }

        // 2. Fallback to YouTube Music search (100% guaranteed to work without Spotify auth!)
        try {
            val ytResult = YouTube.search(query, YouTube.SearchFilter.FILTER_SONG).getOrNull()
            val songs = ytResult?.items?.filterIsInstance<SongItem>()?.map { song ->
                val artistName = song.artists?.joinToString(", ") { it.name } ?: ""
                SongsModel(
                    id = song.id.hashCode(),
                    title = song.title,
                    album = song.album?.name ?: "Single",
                    singer = artistName,
                    coverUri = song.thumbnail ?: "",
                    url = buildPlayKey(song.id, song.title, artistName),
                    spotifyTrackId = song.id,
                    explicit = song.explicit ?: false,
                    durationMs = song.duration?.toLong() ?: 0L
                )
            }.orEmpty()

            emit(Response.Success(songs))
        } catch (e: Exception) {
            Log.e(TAG, "YouTube search fallback failed: ${e.message}")
            emit(Response.Error(e.message ?: "Search failed"))
        }
    }

    suspend fun getAlbumSongs(albumName: String): Flow<Response<List<SongsModel>>> = flow {
        emit(Response.Loading())
        try {
            if (ensureAuth()) {
                val searchResult = Spotify.search(albumName, listOf("album"), limit = 1)
                val albumId = searchResult.getOrNull()?.albums?.items?.firstOrNull()?.id
                if (albumId != null) {
                    val albumData = Spotify.album(albumId).getOrNull()
                    if (albumData != null) {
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
                        return@flow
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Spotify getAlbumSongs failed: ${e.message}")
        }

        // Fallback to YouTube Music album search
        try {
            val ytResult = YouTube.search(albumName, YouTube.SearchFilter.FILTER_SONG).getOrNull()
            val songs = ytResult?.items?.filterIsInstance<SongItem>()?.map { song ->
                val artistName = song.artists?.joinToString(", ") { it.name } ?: ""
                SongsModel(
                    id = song.id.hashCode(),
                    title = song.title,
                    album = song.album?.name ?: albumName,
                    singer = artistName,
                    coverUri = song.thumbnail ?: "",
                    url = buildPlayKey(song.id, song.title, artistName),
                    spotifyTrackId = song.id,
                    explicit = song.explicit ?: false,
                    durationMs = song.duration?.toLong() ?: 0L
                )
            }.orEmpty()
            emit(Response.Success(songs))
        } catch (e: Exception) {
            emit(Response.Error(e.message ?: "Failed to load album songs"))
        }
    }

    suspend fun getArtistSongs(artistName: String): Flow<Response<List<SongsModel>>> = flow {
        emit(Response.Loading())
        try {
            if (ensureAuth()) {
                val searchResult = Spotify.search(artistName, listOf("artist"), limit = 1)
                val artistId = searchResult.getOrNull()?.artists?.items?.firstOrNull()?.id
                if (artistId != null) {
                    val tracksResponse = Spotify.artistTopTracks(artistId).getOrNull()
                    if (tracksResponse != null) {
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
                        return@flow
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Spotify getArtistSongs failed: ${e.message}")
        }

        // Fallback to YouTube Music artist search
        try {
            val ytResult = YouTube.search(artistName, YouTube.SearchFilter.FILTER_SONG).getOrNull()
            val songs = ytResult?.items?.filterIsInstance<SongItem>()?.map { song ->
                val artName = song.artists?.joinToString(", ") { it.name } ?: artistName
                SongsModel(
                    id = song.id.hashCode(),
                    title = song.title,
                    album = song.album?.name ?: "",
                    singer = artName,
                    coverUri = song.thumbnail ?: "",
                    url = buildPlayKey(song.id, song.title, artName),
                    spotifyTrackId = song.id,
                    explicit = song.explicit ?: false,
                    durationMs = song.duration?.toLong() ?: 0L
                )
            }.orEmpty()
            emit(Response.Success(songs))
        } catch (e: Exception) {
            emit(Response.Error(e.message ?: "Failed to load artist songs"))
        }
    }
}