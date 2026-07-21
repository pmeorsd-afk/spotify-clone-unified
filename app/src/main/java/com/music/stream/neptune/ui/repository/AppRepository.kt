package com.music.stream.neptune.ui.repository

import com.music.stream.neptune.data.api.Api
import javax.inject.Inject

class AppRepository @Inject constructor(
    private val api: Api
) {
    suspend fun provideAlbums() = api.getAlbums()
    suspend fun provideArtists() = api.getArtists()
    suspend fun provideSongs() = api.getSongs()
    suspend fun searchSongs(query: String) = api.searchTracks(query)
    suspend fun getAlbumSongs(albumName: String) = api.getAlbumSongs(albumName)
    suspend fun getArtistSongs(artistName: String) = api.getArtistSongs(artistName)
}